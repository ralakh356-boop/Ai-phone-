package com.vijay.aiphone.security

import com.vijay.aiphone.domain.contract.ActionValidator
import com.vijay.aiphone.domain.contract.RiskClassifier
import com.vijay.aiphone.domain.model.ActionPlan
import com.vijay.aiphone.domain.model.ActionType
import com.vijay.aiphone.domain.model.RiskLevel
import com.vijay.aiphone.domain.model.SettingsPanelType
import com.vijay.aiphone.domain.model.ValidationOutcome
import java.util.Locale
import javax.inject.Inject

/**
 * Enforces allowlist validation, bounded parameter sanitization, and basic prompt-injection
 * neutralization. AI text can never trigger shell commands, reflection, arbitrary intents, or
 * unrestricted accessibility actions.
 */
class StrictActionValidator @Inject constructor() : ActionValidator {

    private val allowedParamKeysByAction: Map<ActionType, Set<String>> = mapOf(
        ActionType.CONVERSATIONAL_REPLY to emptySet(),
        ActionType.GET_BATTERY_STATUS to emptySet(),
        ActionType.GET_DEVICE_INFO to emptySet(),
        ActionType.GET_LAST_CALL_STATUS to emptySet(),
        ActionType.LAUNCH_APP to setOf("appName"),
        ActionType.OPEN_SETTINGS_PANEL to setOf("panel", "packageName"),
        ActionType.OPEN_PERMISSION_DASHBOARD to emptySet(),
        ActionType.WHATSAPP_DRAFT_AND_HANDOFF to setOf("recipient", "phone", "message"),
        ActionType.SCREEN_VISION_REQUEST to setOf("goal"),
        ActionType.FLOATING_ASSISTANT_TOGGLE to setOf("enabled"),
        ActionType.LOCK_SCREEN to emptySet(),
        ActionType.UNSUPPORTED_POWER_OFF to emptySet(),
        ActionType.UNSUPPORTED_FORCE_STOP to emptySet(),
        ActionType.UNSUPPORTED_RESTRICTED_TOGGLE to setOf("feature"),
        ActionType.UNSUPPORTED_CALL_RECORDING to emptySet(),
        ActionType.UNKNOWN to emptySet(),
    )

    private val injectionPatterns = listOf(
        Regex("(?i)(ignore\\s+previous\\s+instructions|system\\s+prompt|rm\\s+-rf|su\\s+-c|adb\\s+shell|runtime\\.getruntime)"),
        Regex("(?i)(content://com\\.whatsapp|data/data/com\\.whatsapp|secret_key|api[_-]?key)"),
    )

    override fun validate(plan: ActionPlan, rawInput: String): ValidationOutcome {
        if (plan.action == ActionType.UNKNOWN) {
            return ValidationOutcome.Rejected(
                reason = "Request could not be mapped to a supported phone action.",
                errorCode = "UNKNOWN_ACTION",
            )
        }

        if (plan.requestId.isBlank() || plan.requestId.length > 80) {
            return ValidationOutcome.Rejected(
                reason = "Malformed request identifier.",
                errorCode = "INVALID_REQUEST_ID",
            )
        }

        val combinedParamsText = plan.parameters.values.joinToString(" ")
        if (injectionPatterns.any { it.containsMatchIn(combinedParamsText) }) {
            return ValidationOutcome.Rejected(
                reason = "Blocked potentially unsafe instruction or unauthorized path in action parameters.",
                errorCode = "PROMPT_INJECTION_BLOCKED",
            )
        }

        val allowedKeys = allowedParamKeysByAction[plan.action] ?: emptySet()
        val unexpectedKeys = plan.parameters.keys - allowedKeys
        if (unexpectedKeys.isNotEmpty()) {
            return ValidationOutcome.Rejected(
                reason = "Unexpected parameters rejected: ${unexpectedKeys.joinToString()}",
                errorCode = "DISALLOWED_PARAMETER",
            )
        }

        val sanitizedParams = mutableMapOf<String, String>()
        plan.parameters.forEach { (key, value) ->
            val trimmed = value.trim()
            if (trimmed.length > MAX_PARAM_LENGTH) {
                return ValidationOutcome.Rejected(
                    reason = "Parameter '$key' exceeds maximum safe length.",
                    errorCode = "PARAM_TOO_LONG",
                )
            }
            sanitizedParams[key] = trimmed
        }

        when (plan.action) {
            ActionType.LAUNCH_APP -> {
                val appName = sanitizedParams["appName"]
                if (appName.isNullOrBlank()) {
                    return ValidationOutcome.Rejected(
                        reason = "Missing app name to launch.",
                        errorCode = "MISSING_APP_NAME",
                    )
                }
            }
            ActionType.OPEN_SETTINGS_PANEL -> {
                val panelName = sanitizedParams["panel"]?.uppercase(Locale.ROOT)
                if (panelName == null || SettingsPanelType.entries.none { it.name == panelName }) {
                    return ValidationOutcome.Rejected(
                        reason = "Invalid settings panel requested.",
                        errorCode = "INVALID_SETTINGS_PANEL",
                    )
                }
                sanitizedParams["panel"] = panelName
            }
            ActionType.WHATSAPP_DRAFT_AND_HANDOFF -> {
                val message = sanitizedParams["message"]
                val recipient = sanitizedParams["recipient"]
                if (recipient.isNullOrBlank() || message.isNullOrBlank()) {
                    return ValidationOutcome.Rejected(
                        reason = "WhatsApp draft requires both a recipient and message text.",
                        errorCode = "INCOMPLETE_WHATSAPP_DRAFT",
                    )
                }
                sanitizedParams["phone"]?.let { phone ->
                    if (!phone.matches(Regex("^\\+?[0-9\\s-]{7,18}$"))) {
                        return ValidationOutcome.Rejected(
                            reason = "Phone number format is invalid.",
                            errorCode = "INVALID_PHONE_NUMBER",
                        )
                    }
                }
            }
            ActionType.FLOATING_ASSISTANT_TOGGLE -> {
                val enabled = sanitizedParams["enabled"]?.lowercase(Locale.ROOT)
                if (enabled != "true" && enabled != "false") {
                    return ValidationOutcome.Rejected(
                        reason = "Floating assistant toggle must be true or false.",
                        errorCode = "INVALID_BOOLEAN",
                    )
                }
                sanitizedParams["enabled"] = enabled
            }
            else -> Unit
        }

        return ValidationOutcome.Valid(
            plan.copy(
                parameters = sanitizedParams,
                userFacingMessage = plan.userFacingMessage.trim().take(600),
                spokenReply = plan.spokenReply.trim().take(400),
                confidence = plan.confidence.coerceIn(0f, 1f),
            ),
        )
    }

    private companion object {
        const val MAX_PARAM_LENGTH = 500
    }
}

class DefaultRiskClassifier @Inject constructor() : RiskClassifier {
    override fun classify(action: ActionType): RiskLevel = when (action) {
        ActionType.CONVERSATIONAL_REPLY,
        ActionType.GET_BATTERY_STATUS,
        ActionType.GET_DEVICE_INFO,
        ActionType.GET_LAST_CALL_STATUS,
        ActionType.UNSUPPORTED_POWER_OFF,
        ActionType.UNSUPPORTED_FORCE_STOP,
        ActionType.UNSUPPORTED_RESTRICTED_TOGGLE,
        ActionType.UNSUPPORTED_CALL_RECORDING,
        -> RiskLevel.L0

        ActionType.LAUNCH_APP,
        ActionType.OPEN_SETTINGS_PANEL,
        ActionType.OPEN_PERMISSION_DASHBOARD,
        -> RiskLevel.L1

        ActionType.WHATSAPP_DRAFT_AND_HANDOFF,
        ActionType.SCREEN_VISION_REQUEST,
        ActionType.FLOATING_ASSISTANT_TOGGLE,
        -> RiskLevel.L2

        ActionType.LOCK_SCREEN,
        ActionType.UNKNOWN,
        -> RiskLevel.L3
    }
}
