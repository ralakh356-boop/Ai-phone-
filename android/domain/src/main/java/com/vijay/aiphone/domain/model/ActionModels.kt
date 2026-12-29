package com.vijay.aiphone.domain.model

import kotlinx.serialization.Serializable

/**
 * Strict allowlist of actions VIJAY AI PHONE can plan and execute.
 * Unknown or arbitrary action names are rejected during schema validation.
 */
@Serializable
enum class ActionType {
    // L0: Informational (read-only, zero side effects)
    CONVERSATIONAL_REPLY,
    GET_BATTERY_STATUS,
    GET_DEVICE_INFO,
    GET_LAST_CALL_STATUS,

    // L1: Low-risk navigation / app launch
    LAUNCH_APP,
    OPEN_SETTINGS_PANEL,
    OPEN_PERMISSION_DASHBOARD,

    // L2: External side-effect requiring explicit confirmation
    WHATSAPP_DRAFT_AND_HANDOFF,
    SCREEN_VISION_REQUEST,
    FLOATING_ASSISTANT_TOGGLE,

    // L3: Sensitive system operation (requires strong permission + explicit confirmation or declared unsupported)
    LOCK_SCREEN,

    // Explicitly unsupported operations returned honestly instead of faking execution
    UNSUPPORTED_POWER_OFF,
    UNSUPPORTED_FORCE_STOP,
    UNSUPPORTED_RESTRICTED_TOGGLE,
    UNSUPPORTED_CALL_RECORDING,
    UNKNOWN,
}

@Serializable
enum class RiskLevel(val code: String, val requiresConfirmation: Boolean) {
    L0("L0", false),
    L1("L1", false),
    L2("L2", true),
    L3("L3", true),
}

@Serializable
enum class SettingsPanelType {
    WIFI,
    BLUETOOTH,
    SOUND,
    DISPLAY,
    BATTERY,
    APP_DETAILS,
    SECURITY,
    OVERLAY,
    DEVICE_ADMIN,
    SYSTEM,
}

@Serializable
data class ActionPlan(
    val requestId: String,
    val action: ActionType,
    val parameters: Map<String, String> = emptyMap(),
    val userFacingMessage: String,
    val spokenReply: String,
    val riskLevel: RiskLevel = RiskLevel.L0,
    val confidence: Float = 0.0f,
    val providerSource: String = "unknown",
    val requiresUserConfirmation: Boolean = false,
)

sealed interface ValidationOutcome {
    data class Valid(val sanitizedPlan: ActionPlan) : ValidationOutcome
    data class Rejected(val reason: String, val errorCode: String) : ValidationOutcome
}

data class ExecutionResult(
    val requestId: String,
    val action: ActionType,
    val success: Boolean,
    val message: String,
    val spokenMessage: String = message,
    val limitationNotice: String? = null,
    val timestampMs: Long = System.currentTimeMillis(),
)

enum class AuditStatus {
    PLANNED,
    AWAITING_CONFIRMATION,
    CONFIRMED,
    CANCELLED,
    SUCCEEDED,
    FAILED,
    REJECTED,
    STOPPED_ALL,
}

data class AuditEvent(
    val id: Long = 0,
    val requestId: String,
    val rawInputSummary: String,
    val action: ActionType,
    val riskLevel: RiskLevel,
    val status: AuditStatus,
    val detail: String,
    val providerSource: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class MemoryEntry(
    val id: Long = 0,
    val category: String,
    val key: String,
    val value: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val expiresAtMs: Long? = null,
)

enum class AssistantPhase {
    IDLE,
    LISTENING,
    THINKING,
    CONFIRMING,
    EXECUTING,
    SUCCESS,
    FAILURE,
    CANCELLED,
    OFFLINE_FALLBACK,
}

data class BatterySnapshot(
    val percentage: Int,
    val isCharging: Boolean,
    val chargingSource: String,
    val temperatureCelsius: Float,
    val healthLabel: String,
)

data class DeviceInfoSnapshot(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkInt: Int,
    val isMiuiOrHyperOs: Boolean,
    val securityPatch: String,
)

sealed interface CallerLookupResult {
    data class Identified(
        val displayNumber: String,
        val contactName: String?,
        val callStateLabel: String,
    ) : CallerLookupResult

    data class Unavailable(
        val reason: String,
        val category: CallerUnavailableReason,
    ) : CallerLookupResult
}

enum class CallerUnavailableReason {
    PERMISSION_NOT_GRANTED,
    PRIVATE_OR_RESTRICTED,
    UNKNOWN_BY_OS,
    NO_RECENT_CALL,
}

data class WhatsAppDraft(
    val recipientName: String,
    val phoneNumber: String?,
    val message: String,
)

data class PermissionStatus(
    val key: String,
    val title: String,
    val rationale: String,
    val granted: Boolean,
    val isSpecialAccess: Boolean = false,
    val requiredFor: String,
)
