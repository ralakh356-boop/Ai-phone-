package com.vijay.aiphone.domain.usecase

import com.vijay.aiphone.core.model.AppLanguage
import com.vijay.aiphone.core.model.AppResult
import com.vijay.aiphone.core.security.SensitiveDataRedactor
import com.vijay.aiphone.domain.contract.ActionDispatcher
import com.vijay.aiphone.domain.contract.ActionValidator
import com.vijay.aiphone.domain.contract.AiIntentProvider
import com.vijay.aiphone.domain.contract.AuditLogger
import com.vijay.aiphone.domain.contract.ContactMatch
import com.vijay.aiphone.domain.contract.ContactsFinder
import com.vijay.aiphone.domain.contract.MemoryRepository
import com.vijay.aiphone.domain.contract.PermissionChecker
import com.vijay.aiphone.domain.contract.RiskClassifier
import com.vijay.aiphone.domain.model.ActionPlan
import com.vijay.aiphone.domain.model.ActionType
import com.vijay.aiphone.domain.model.AuditEvent
import com.vijay.aiphone.domain.model.AuditStatus
import com.vijay.aiphone.domain.model.ExecutionResult
import com.vijay.aiphone.domain.model.RiskLevel
import com.vijay.aiphone.domain.model.ValidationOutcome
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

sealed interface PipelineResult {
    data class Completed(val execution: ExecutionResult, val plan: ActionPlan) : PipelineResult
    data class ContactSelectionRequired(val plan: ActionPlan, val matches: List<ContactMatch>) : PipelineResult
    data class ConfirmationRequired(val plan: ActionPlan, val warningReason: String) : PipelineResult
    data class PermissionRequired(val plan: ActionPlan, val explanation: String) : PipelineResult
    data class Rejected(val message: String, val requestId: String) : PipelineResult
    data class Failed(val message: String, val requestId: String) : PipelineResult
}

/**
 * Enforces the full mandatory security pipeline:
 * Voice/Text -> Intent Parsing -> Strict Schema Allowlist -> Risk Classification ->
 * Permission Check -> Contact Disambiguation -> Preview/Confirmation -> Re-check Permission ->
 * Dispatch -> Verified Result -> Audit Log.
 */
class ExecuteAssistantRequestUseCase(
    private val aiIntentProvider: AiIntentProvider,
    private val actionValidator: ActionValidator,
    private val riskClassifier: RiskClassifier,
    private val permissionChecker: PermissionChecker,
    private val actionDispatcher: ActionDispatcher,
    private val auditLogger: AuditLogger,
    private val memoryRepository: MemoryRepository,
    private val contactsFinder: ContactsFinder? = null,
) {
    private val inFlightOrCompletedIds = ConcurrentHashMap.newKeySet<String>()

    suspend fun planRequest(
        rawInput: String,
        language: AppLanguage,
        requestId: String = UUID.randomUUID().toString(),
    ): PipelineResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return PipelineResult.Rejected("Empty request ignored.", requestId)
        }

        val memoryContext = memoryRepository.getContextSummaries(limit = 4)
        val interpreted = when (
            val result = aiIntentProvider.interpret(
                userText = trimmed,
                language = language,
                requestId = requestId,
                memoryContext = memoryContext,
            )
        ) {
            is AppResult.Failure -> {
                auditLogger.log(
                    AuditEvent(
                        requestId = requestId,
                        rawInputSummary = trimmed.take(120),
                        action = ActionType.UNKNOWN,
                        riskLevel = RiskLevel.L0,
                        status = AuditStatus.FAILED,
                        detail = result.error.message,
                        providerSource = aiIntentProvider.providerName,
                    ),
                )
                return PipelineResult.Failed(result.error.message, requestId)
            }
            is AppResult.Success -> result.data
        }

        val validated = when (val outcome = actionValidator.validate(interpreted, trimmed)) {
            is ValidationOutcome.Rejected -> {
                auditLogger.log(
                    AuditEvent(
                        requestId = requestId,
                        rawInputSummary = trimmed.take(120),
                        action = interpreted.action,
                        riskLevel = RiskLevel.L3,
                        status = AuditStatus.REJECTED,
                        detail = "${outcome.errorCode}: ${outcome.reason}",
                        providerSource = interpreted.providerSource,
                    ),
                )
                return PipelineResult.Rejected(outcome.reason, requestId)
            }
            is ValidationOutcome.Valid -> outcome.sanitizedPlan
        }

        val enforcedRisk = riskClassifier.classify(validated.action)
        val securedPlan = validated.copy(
            riskLevel = enforcedRisk,
            requiresUserConfirmation = enforcedRisk.requiresConfirmation,
        )

        val safeSummary = SensitiveDataRedactor.redact(trimmed).take(120)
        if (!isPermissionSatisfied(securedPlan)) {
            val explanation = permissionChecker.missingPermissionExplanation(securedPlan.action)
                ?: "Permission required before executing ${securedPlan.action.name}."
            auditLogger.log(
                AuditEvent(
                    requestId = securedPlan.requestId,
                    rawInputSummary = safeSummary,
                    action = securedPlan.action,
                    riskLevel = enforcedRisk,
                    status = AuditStatus.REJECTED,
                    detail = "Permission missing: $explanation",
                    providerSource = securedPlan.providerSource,
                ),
            )
            return PipelineResult.PermissionRequired(securedPlan, explanation)
        }

        if (securedPlan.action == ActionType.WHATSAPP_DRAFT_AND_HANDOFF) {
            return prepareWhatsAppConfirmation(securedPlan, trimmed)
        }

        if (securedPlan.requiresUserConfirmation) {
            auditLogger.log(
                AuditEvent(
                    requestId = securedPlan.requestId,
                    rawInputSummary = trimmed.take(120),
                    action = securedPlan.action,
                    riskLevel = enforcedRisk,
                    status = AuditStatus.AWAITING_CONFIRMATION,
                    detail = "User confirmation required for ${enforcedRisk.code} action.",
                    providerSource = securedPlan.providerSource,
                ),
            )
            val warning = when (enforcedRisk) {
                RiskLevel.L2 -> "This action interacts with an external app or sensitive sensor. Please confirm before continuing."
                RiskLevel.L3 -> "This is a sensitive system operation. Confirm only if you intend to perform it now."
                else -> "Please confirm."
            }
            return PipelineResult.ConfirmationRequired(securedPlan, warning)
        }

        return executeConfirmedPlan(securedPlan, rawSummary = trimmed.take(120))
    }

    private suspend fun prepareWhatsAppConfirmation(
        securedPlan: ActionPlan,
        trimmedInput: String,
    ): PipelineResult {
        val existingPhone = securedPlan.parameters["phone"]?.trim().orEmpty()
        if (existingPhone.isNotEmpty()) {
            auditLogger.log(
                AuditEvent(
                    requestId = securedPlan.requestId,
                    rawInputSummary = trimmedInput.take(120),
                    action = securedPlan.action,
                    riskLevel = securedPlan.riskLevel,
                    status = AuditStatus.AWAITING_CONFIRMATION,
                    detail = "Awaiting L2 confirmation for WhatsApp draft with explicit phone number.",
                    providerSource = securedPlan.providerSource,
                ),
            )
            return PipelineResult.ConfirmationRequired(
                securedPlan,
                "Review recipient name, exact phone number, and message before opening WhatsApp.",
            )
        }

        val recipient = securedPlan.parameters["recipient"].orEmpty()
        val resolver = contactsFinder
        if (resolver == null) {
            auditLogger.log(
                AuditEvent(
                    requestId = securedPlan.requestId,
                    rawInputSummary = trimmedInput.take(120),
                    action = securedPlan.action,
                    riskLevel = securedPlan.riskLevel,
                    status = AuditStatus.AWAITING_CONFIRMATION,
                    detail = "Contacts lookup unavailable; user must confirm manual WhatsApp share picker.",
                    providerSource = securedPlan.providerSource,
                ),
            )
            return PipelineResult.ConfirmationRequired(
                securedPlan,
                "No verified phone number selected. Confirm to open WhatsApp share picker and choose recipient manually.",
            )
        }

        return when (val lookup = resolver.findContactByName(recipient)) {
            is AppResult.Success -> {
                val uniqueMatches = lookup.data.distinctBy { it.phoneNumber.replace(Regex("[^0-9+]"), "") }
                when {
                    uniqueMatches.size > 1 -> {
                        auditLogger.log(
                            AuditEvent(
                                requestId = securedPlan.requestId,
                                rawInputSummary = trimmedInput.take(120),
                                action = securedPlan.action,
                                riskLevel = securedPlan.riskLevel,
                                status = AuditStatus.AWAITING_CONFIRMATION,
                                detail = "Multiple contacts (${uniqueMatches.size}) matched '$recipient'; awaiting user selection.",
                                providerSource = securedPlan.providerSource,
                            ),
                        )
                        PipelineResult.ContactSelectionRequired(securedPlan, uniqueMatches)
                    }
                    uniqueMatches.size == 1 -> {
                        val match = uniqueMatches.first()
                        val enriched = securedPlan.copy(
                            parameters = securedPlan.parameters.toMutableMap().apply {
                                put("recipient", match.displayName)
                                put("phone", match.phoneNumber)
                            },
                            userFacingMessage = "Open WhatsApp draft to ${match.displayName} (${match.phoneNumber})?",
                        )
                        auditLogger.log(
                            AuditEvent(
                                requestId = enriched.requestId,
                                rawInputSummary = trimmedInput.take(120),
                                action = enriched.action,
                                riskLevel = enriched.riskLevel,
                                status = AuditStatus.AWAITING_CONFIRMATION,
                                detail = "Resolved exact contact before L2 confirmation.",
                                providerSource = enriched.providerSource,
                            ),
                        )
                        PipelineResult.ConfirmationRequired(
                            enriched,
                            "Verify contact name, exact phone number, and message before opening WhatsApp.",
                        )
                    }
                    else -> {
                        auditLogger.log(
                            AuditEvent(
                                requestId = securedPlan.requestId,
                                rawInputSummary = trimmedInput.take(120),
                                action = securedPlan.action,
                                riskLevel = securedPlan.riskLevel,
                                status = AuditStatus.AWAITING_CONFIRMATION,
                                detail = "No matching contact for '$recipient'; manual share picker confirmation required.",
                                providerSource = securedPlan.providerSource,
                            ),
                        )
                        PipelineResult.ConfirmationRequired(
                            securedPlan,
                            "No matching contact found for '$recipient'. Confirm only if you want to open WhatsApp's share picker to choose the contact manually.",
                        )
                    }
                }
            }
            is AppResult.Failure -> {
                auditLogger.log(
                    AuditEvent(
                        requestId = securedPlan.requestId,
                        rawInputSummary = trimmedInput.take(120),
                        action = securedPlan.action,
                        riskLevel = securedPlan.riskLevel,
                        status = AuditStatus.AWAITING_CONFIRMATION,
                        detail = "Contacts lookup unavailable (${lookup.error.message}); manual share picker confirmation required.",
                        providerSource = securedPlan.providerSource,
                    ),
                )
                PipelineResult.ConfirmationRequired(
                    securedPlan,
                    "${lookup.error.message} Confirm only if you want to open WhatsApp's share picker to choose the recipient manually.",
                )
            }
        }
    }

    suspend fun executeConfirmedPlan(
        plan: ActionPlan,
        rawSummary: String = plan.userFacingMessage.take(120),
    ): PipelineResult {
        // Guard against duplicate execution (double-tap / replayed confirmation)
        if (!inFlightOrCompletedIds.add(plan.requestId)) {
            return PipelineResult.Rejected(
                "Duplicate action prevented (already executed or in progress).",
                plan.requestId,
            )
        }

        val safeSummary = SensitiveDataRedactor.redact(rawSummary).take(120)
        // Re-check permissions immediately before dispatch
        if (!isPermissionSatisfied(plan)) {
            val explanation = permissionChecker.missingPermissionExplanation(plan.action)
                ?: "Permission was revoked before execution."
            auditLogger.log(
                AuditEvent(
                    requestId = plan.requestId,
                    rawInputSummary = safeSummary,
                    action = plan.action,
                    riskLevel = plan.riskLevel,
                    status = AuditStatus.FAILED,
                    detail = "Permission re-check failed: $explanation",
                    providerSource = plan.providerSource,
                ),
            )
            return PipelineResult.PermissionRequired(plan, explanation)
        }

        val execution = actionDispatcher.dispatch(plan)
        auditLogger.log(
            AuditEvent(
                requestId = plan.requestId,
                rawInputSummary = rawSummary,
                action = plan.action,
                riskLevel = plan.riskLevel,
                status = if (execution.success) AuditStatus.SUCCEEDED else AuditStatus.FAILED,
                detail = execution.message,
                providerSource = plan.providerSource,
            ),
        )
        return PipelineResult.Completed(execution, plan)
    }

    suspend fun recordCancellation(plan: ActionPlan) {
        inFlightOrCompletedIds.add(plan.requestId)
        auditLogger.log(
            AuditEvent(
                requestId = plan.requestId,
                rawInputSummary = SensitiveDataRedactor.redact(plan.userFacingMessage).take(120),
                action = plan.action,
                riskLevel = plan.riskLevel,
                status = AuditStatus.CANCELLED,
                detail = "User cancelled pending action.",
                providerSource = plan.providerSource,
            ),
        )
    }

    private fun isPermissionSatisfied(plan: ActionPlan): Boolean {
        // Users must always be able to stop/disable the floating assistant even if overlay access was revoked.
        if (plan.action == ActionType.FLOATING_ASSISTANT_TOGGLE &&
            plan.parameters["enabled"]?.lowercase(Locale.ROOT) == "false"
        ) {
            return true
        }
        return permissionChecker.isPermissionGrantedFor(plan.action)
    }
}
