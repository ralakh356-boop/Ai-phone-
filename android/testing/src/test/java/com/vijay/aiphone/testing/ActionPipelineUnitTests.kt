package com.vijay.aiphone.testing

import com.vijay.aiphone.ai.ActionPlanJsonParser
import com.vijay.aiphone.ai.OfflineRuleBasedIntentProvider
import com.vijay.aiphone.core.model.AppError
import com.vijay.aiphone.core.model.AppLanguage
import com.vijay.aiphone.core.model.AppResult
import com.vijay.aiphone.core.security.SensitiveDataRedactor
import com.vijay.aiphone.domain.contract.ContactMatch
import com.vijay.aiphone.domain.model.ActionPlan
import com.vijay.aiphone.domain.model.ActionType
import com.vijay.aiphone.domain.model.AuditStatus
import com.vijay.aiphone.domain.model.RiskLevel
import com.vijay.aiphone.domain.model.ValidationOutcome
import com.vijay.aiphone.domain.usecase.ExecuteAssistantRequestUseCase
import com.vijay.aiphone.domain.usecase.PipelineResult
import com.vijay.aiphone.security.DefaultRiskClassifier
import com.vijay.aiphone.security.StrictActionValidator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit test suite for VIJAY AI PHONE security & action pipeline.
 * NOTE: Not executed inside this web-only container (no JDK/Gradle present).
 * Run locally with: ./gradlew :testing:testDebugUnitTest
 */
class ActionPipelineUnitTests {

    private val validator = StrictActionValidator()
    private val riskClassifier = DefaultRiskClassifier()

    @Test
    fun `offline parser handles hindi and hinglish commands`() = runTest {
        val provider = OfflineRuleBasedIntentProvider()

        val batteryHi = provider.interpret("मेरी बैटरी कितनी है", AppLanguage.HINDI, "req-1")
        assertTrue(batteryHi is AppResult.Success)
        assertEquals(ActionType.GET_BATTERY_STATUS, (batteryHi as AppResult.Success).data.action)

        val batterySettings = provider.interpret("open battery settings", AppLanguage.ENGLISH, "req-1b")
        assertTrue(batterySettings is AppResult.Success)
        assertEquals(ActionType.OPEN_SETTINGS_PANEL, (batterySettings as AppResult.Success).data.action)
        assertEquals("BATTERY", batterySettings.data.parameters["panel"])

        val youtubeHinglish = provider.interpret("YouTube kholo", AppLanguage.HINGLISH, "req-2")
        assertEquals(ActionType.LAUNCH_APP, (youtubeHinglish as AppResult.Success).data.action)
        assertEquals("YouTube", youtubeHinglish.data.parameters["appName"])

        val powerOff = provider.interpret("phone switch off karo", AppLanguage.HINGLISH, "req-3")
        assertEquals(ActionType.UNSUPPORTED_POWER_OFF, (powerOff as AppResult.Success).data.action)

        val permHi = provider.interpret("परमिशन डैशबोर्ड खोलो", AppLanguage.HINDI, "req-4")
        assertEquals(ActionType.OPEN_PERMISSION_DASHBOARD, (permHi as AppResult.Success).data.action)

        val waHi = provider.interpret("राहुल को व्हाट्सएप करो नमस्ते", AppLanguage.HINDI, "req-5")
        assertEquals(ActionType.WHATSAPP_DRAFT_AND_HANDOFF, (waHi as AppResult.Success).data.action)
        assertEquals("राहुल", waHi.data.parameters["recipient"])
        assertEquals("नमस्ते", waHi.data.parameters["message"])

        val chatter = provider.interpret("Please tell me how to open mindedly discuss apps", AppLanguage.ENGLISH, "req-6")
        assertEquals(ActionType.CONVERSATIONAL_REPLY, (chatter as AppResult.Success).data.action)
    }

    @Test
    fun `json parser rejects malformed json unknown actions and strips null parameters`() {
        val malformed = ActionPlanJsonParser.parse("{bad json", "req-bad", "test")
        assertTrue(malformed is AppResult.Failure)

        val unknown = ActionPlanJsonParser.parse(
            """{"action":"RUN_SHELL_COMMAND","parameters":{},"userFacingMessage":"x","spokenReply":"x","confidence":1.0}""",
            "req-unk",
            "test",
        )
        assertTrue(unknown is AppResult.Failure)

        val nullableParams = ActionPlanJsonParser.parse(
            """{"action":"OPEN_SETTINGS_PANEL","parameters":{"panel":"WIFI","packageName":null},"userFacingMessage":"Open Wi-Fi","spokenReply":"Opening Wi-Fi","confidence":0.95}""",
            "req-null",
            "gemini",
        )
        assertTrue(nullableParams is AppResult.Success)
        val plan = (nullableParams as AppResult.Success).data
        assertEquals("WIFI", plan.parameters["panel"])
        assertFalse(plan.parameters.containsKey("packageName"))
    }

    @Test
    fun `sensitive data redactor blocks otp mpin pan aadhaar and hindi secrets`() {
        assertTrue(SensitiveDataRedactor.containsSensitiveData("My OTP is 482910"))
        assertTrue(SensitiveDataRedactor.containsSensitiveData("मेरा एमपिन 1234 है"))
        assertTrue(SensitiveDataRedactor.containsSensitiveData("PAN ABCDE1234F"))
        assertTrue(SensitiveDataRedactor.containsSensitiveData("1234 5678 9012"))
        assertFalse(SensitiveDataRedactor.containsSensitiveData("Preferred language is Hinglish"))

        val redacted = SensitiveDataRedactor.redact("Share otp: 482910 and PAN ABCDE1234F")
        assertFalse(redacted.contains("482910"))
        assertFalse(redacted.contains("ABCDE1234F"))
        assertTrue(redacted.contains("[REDACTED]"))
    }

    @Test
    fun `validator blocks prompt injection and disallowed parameters`() {
        val injected = ActionPlan(
            requestId = "req-inj",
            action = ActionType.LAUNCH_APP,
            parameters = mapOf("appName" to "rm -rf / && adb shell reboot"),
            userFacingMessage = "Launch",
            spokenReply = "Launch",
        )
        val outcome = validator.validate(injected, "open app")
        assertTrue(outcome is ValidationOutcome.Rejected)
        assertEquals("PROMPT_INJECTION_BLOCKED", (outcome as ValidationOutcome.Rejected).errorCode)

        val extraParam = ActionPlan(
            requestId = "req-extra",
            action = ActionType.GET_BATTERY_STATUS,
            parameters = mapOf("cmd" to "whoami"),
            userFacingMessage = "Battery",
            spokenReply = "Battery",
        )
        assertTrue(validator.validate(extraParam, "battery") is ValidationOutcome.Rejected)
    }

    @Test
    fun `pipeline requires contact selection for multiple whatsapp matches and enriches single match`() = runTest {
        val contactsFinder = FakeContactsFinder(
            AppResult.Success(
                listOf(
                    ContactMatch("Rahul Sharma", "+91 9876543210"),
                    ContactMatch("Rahul Verma", "+91 9123456789"),
                ),
            ),
        )
        val useCase = ExecuteAssistantRequestUseCase(
            aiIntentProvider = OfflineRuleBasedIntentProvider(),
            actionValidator = validator,
            riskClassifier = riskClassifier,
            permissionChecker = FakePermissionChecker(),
            actionDispatcher = FakeActionDispatcher(),
            auditLogger = FakeAuditLogger(),
            memoryRepository = FakeMemoryRepository(),
            contactsFinder = contactsFinder,
        )

        val multiResult = useCase.planRequest("WhatsApp Rahul saying Namaste", AppLanguage.ENGLISH, "req-wa-multi")
        assertTrue(multiResult is PipelineResult.ContactSelectionRequired)
        assertEquals(2, (multiResult as PipelineResult.ContactSelectionRequired).matches.size)

        contactsFinder.nextResult = AppResult.Success(listOf(ContactMatch("Rahul Sharma", "+919876543210")))
        val singleResult = useCase.planRequest("WhatsApp Rahul saying Namaste", AppLanguage.ENGLISH, "req-wa-single")
        assertTrue(singleResult is PipelineResult.ConfirmationRequired)
        val singlePlan = (singleResult as PipelineResult.ConfirmationRequired).plan
        assertEquals("Rahul Sharma", singlePlan.parameters["recipient"])
        assertEquals("+919876543210", singlePlan.parameters["phone"])

        contactsFinder.nextResult = AppResult.Success(emptyList())
        val noMatchResult = useCase.planRequest("WhatsApp Ghost saying Hi", AppLanguage.ENGLISH, "req-wa-none")
        assertTrue(noMatchResult is PipelineResult.ConfirmationRequired)
        assertTrue((noMatchResult as PipelineResult.ConfirmationRequired).warningReason.contains("share picker", ignoreCase = true))
    }

    @Test
    fun `pipeline requires confirmation for L2 whatsapp draft and prevents duplicate execution`() = runTest {
        val dispatcher = FakeActionDispatcher()
        val audit = FakeAuditLogger()
        val useCase = ExecuteAssistantRequestUseCase(
            aiIntentProvider = OfflineRuleBasedIntentProvider(),
            actionValidator = validator,
            riskClassifier = riskClassifier,
            permissionChecker = FakePermissionChecker(),
            actionDispatcher = dispatcher,
            auditLogger = audit,
            memoryRepository = FakeMemoryRepository(),
        )

        val planned = useCase.planRequest("WhatsApp Rahul saying Namaste", AppLanguage.ENGLISH, "req-wa")
        assertTrue(planned is PipelineResult.ConfirmationRequired)
        assertEquals(RiskLevel.L2, (planned as PipelineResult.ConfirmationRequired).plan.riskLevel)
        assertEquals(0, dispatcher.dispatchedPlans.size)

        val firstRun = useCase.executeConfirmedPlan(planned.plan)
        assertTrue(firstRun is PipelineResult.Completed)
        assertEquals(1, dispatcher.dispatchedPlans.size)

        val duplicateRun = useCase.executeConfirmedPlan(planned.plan)
        assertTrue(duplicateRun is PipelineResult.Rejected)
        assertEquals(1, dispatcher.dispatchedPlans.size)
    }

    @Test
    fun `pipeline allows turning off floating bubble even when overlay permission is missing`() = runTest {
        val perms = FakePermissionChecker(deniedActions = mutableSetOf(ActionType.FLOATING_ASSISTANT_TOGGLE))
        val dispatcher = FakeActionDispatcher()
        val useCase = ExecuteAssistantRequestUseCase(
            aiIntentProvider = FakeAiIntentProvider { _, id ->
                AppResult.Success(
                    ActionPlan(id, ActionType.FLOATING_ASSISTANT_TOGGLE, mapOf("enabled" to "false"), "Stop", "Stop"),
                )
            },
            actionValidator = validator,
            riskClassifier = riskClassifier,
            permissionChecker = perms,
            actionDispatcher = dispatcher,
            auditLogger = FakeAuditLogger(),
            memoryRepository = FakeMemoryRepository(),
        )

        val planned = useCase.planRequest("stop floating bubble", AppLanguage.ENGLISH, "req-ov-off")
        assertTrue(planned is PipelineResult.ConfirmationRequired)
        val executed = useCase.executeConfirmedPlan((planned as PipelineResult.ConfirmationRequired).plan)
        assertTrue(executed is PipelineResult.Completed)
        assertEquals(1, dispatcher.dispatchedPlans.size)
    }

    @Test
    fun `pipeline handles permission revocation right before execution`() = runTest {
        val perms = FakePermissionChecker()
        val dispatcher = FakeActionDispatcher()
        val useCase = ExecuteAssistantRequestUseCase(
            aiIntentProvider = FakeAiIntentProvider { _, id ->
                AppResult.Success(
                    ActionPlan(id, ActionType.FLOATING_ASSISTANT_TOGGLE, mapOf("enabled" to "true"), "Enable", "Enable"),
                )
            },
            actionValidator = validator,
            riskClassifier = riskClassifier,
            permissionChecker = perms,
            actionDispatcher = dispatcher,
            auditLogger = FakeAuditLogger(),
            memoryRepository = FakeMemoryRepository(),
        )

        val planned = useCase.planRequest("enable floating bubble", AppLanguage.ENGLISH, "req-ov")
        assertTrue(planned is PipelineResult.ConfirmationRequired)

        // Revoke overlay permission before user taps Confirm
        perms.deniedActions.add(ActionType.FLOATING_ASSISTANT_TOGGLE)
        val result = useCase.executeConfirmedPlan((planned as PipelineResult.ConfirmationRequired).plan)
        assertTrue(result is PipelineResult.PermissionRequired)
        assertEquals(0, dispatcher.dispatchedPlans.size)
    }

    @Test
    fun `pipeline handles cancellation and network failure cleanly`() = runTest {
        val audit = FakeAuditLogger()
        val dispatcher = FakeActionDispatcher()
        val useCase = ExecuteAssistantRequestUseCase(
            aiIntentProvider = FakeAiIntentProvider { _, id ->
                AppResult.Success(
                    ActionPlan(id, ActionType.LOCK_SCREEN, emptyMap(), "Lock screen?", "Confirm lock"),
                )
            },
            actionValidator = validator,
            riskClassifier = riskClassifier,
            permissionChecker = FakePermissionChecker(),
            actionDispatcher = dispatcher,
            auditLogger = audit,
            memoryRepository = FakeMemoryRepository(),
        )

        val pending = useCase.planRequest("lock screen", AppLanguage.ENGLISH, "req-cancel")
        assertTrue(pending is PipelineResult.ConfirmationRequired)
        useCase.recordCancellation((pending as PipelineResult.ConfirmationRequired).plan)
        assertEquals(AuditStatus.CANCELLED, audit.recorded.last().status)
        val afterCancel = useCase.executeConfirmedPlan(pending.plan)
        assertTrue(afterCancel is PipelineResult.Rejected)
        assertEquals(0, dispatcher.dispatchedPlans.size)

        val failingUseCase = ExecuteAssistantRequestUseCase(
            aiIntentProvider = FakeAiIntentProvider { _, _ ->
                AppResult.Failure(AppError.Network("Offline", isOffline = true))
            },
            actionValidator = validator,
            riskClassifier = riskClassifier,
            permissionChecker = FakePermissionChecker(),
            actionDispatcher = FakeActionDispatcher(),
            auditLogger = audit,
            memoryRepository = FakeMemoryRepository(),
        )

        val failed = failingUseCase.planRequest("hello", AppLanguage.ENGLISH, "req-net")
        assertTrue(failed is PipelineResult.Failed)
        assertEquals(AuditStatus.FAILED, audit.recorded.last().status)
    }
}
