package com.vijay.aiphone.domain.contract

import com.vijay.aiphone.core.model.AppLanguage
import com.vijay.aiphone.core.model.AppResult
import com.vijay.aiphone.domain.model.ActionPlan
import com.vijay.aiphone.domain.model.ActionType
import com.vijay.aiphone.domain.model.AuditEvent
import com.vijay.aiphone.domain.model.BatterySnapshot
import com.vijay.aiphone.domain.model.CallerLookupResult
import com.vijay.aiphone.domain.model.DeviceInfoSnapshot
import com.vijay.aiphone.domain.model.ExecutionResult
import com.vijay.aiphone.domain.model.MemoryEntry
import com.vijay.aiphone.domain.model.PermissionStatus
import com.vijay.aiphone.domain.model.RiskLevel
import com.vijay.aiphone.domain.model.SettingsPanelType
import com.vijay.aiphone.domain.model.ValidationOutcome
import com.vijay.aiphone.domain.model.WhatsAppDraft
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface AiIntentProvider {
    val providerName: String
    suspend fun interpret(
        userText: String,
        language: AppLanguage,
        requestId: String,
        memoryContext: List<String> = emptyList(),
    ): AppResult<ActionPlan>
}

interface ActionValidator {
    fun validate(plan: ActionPlan, rawInput: String): ValidationOutcome
}

interface RiskClassifier {
    fun classify(action: ActionType): RiskLevel
}

interface PermissionChecker {
    fun isPermissionGrantedFor(action: ActionType): Boolean
    fun missingPermissionExplanation(action: ActionType): String?
    fun getAllPermissionStatuses(): List<PermissionStatus>
}

interface ActionDispatcher {
    suspend fun dispatch(plan: ActionPlan): ExecutionResult
}

interface AuditLogger {
    suspend fun log(event: AuditEvent)
    fun observeRecent(limit: Int = 50): Flow<List<AuditEvent>>
    suspend fun clearAll()
}

interface MemoryRepository {
    fun observeMemories(): Flow<List<MemoryEntry>>
    suspend fun saveIfAllowed(category: String, key: String, value: String): AppResult<Unit>
    suspend fun updateMemory(entry: MemoryEntry): AppResult<Unit>
    suspend fun deleteMemory(id: Long)
    suspend fun deleteExpired(nowMs: Long)
    suspend fun clearAll()
    suspend fun getContextSummaries(limit: Int = 5): List<String>
}

interface DeviceInfoProvider {
    fun getBatteryStatus(): AppResult<BatterySnapshot>
    fun getDeviceInfo(): DeviceInfoSnapshot
}

interface AppLauncher {
    fun findLaunchableApp(query: String): InstalledAppInfo?
    fun launchPackage(packageName: String): AppResult<String>
}

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
)

interface SettingsPanelOpener {
    fun openPanel(panelType: SettingsPanelType, targetPackage: String? = null): AppResult<String>
}

interface ScreenLockController {
    fun isLockEnabled(): Boolean
    fun lockScreenNow(): AppResult<String>
    fun openEnableAdminScreen(): AppResult<String>
}

interface CallStateProvider {
    fun getLastCallerStatus(): CallerLookupResult
}

interface ContactsFinder {
    fun findContactByName(query: String): AppResult<List<ContactMatch>>
}

data class ContactMatch(
    val displayName: String,
    val phoneNumber: String,
)

interface WhatsAppHandoff {
    fun isWhatsAppInstalled(): Boolean
    fun openDraftInWhatsApp(draft: WhatsAppDraft): AppResult<String>
}

interface ScreenVisionController {
    val isCapturing: StateFlow<Boolean>
    fun stopSession()
    fun statusSummary(): String
}

interface FloatingOverlayController {
    val isRunning: StateFlow<Boolean>
    fun canDrawOverlays(): Boolean
    fun startOverlay(): AppResult<Unit>
    fun stopOverlay()
}

interface KillSwitchController {
    val stopAllSignal: StateFlow<Long>
    fun triggerStopAll(reason: String = "User pressed STOP ALL")
}

interface VoiceRecognitionEngine {
    val state: StateFlow<VoiceUiState>
    fun startListening(language: AppLanguage)
    fun stopListening()
    fun cancel()
}

sealed interface VoiceUiState {
    data object Idle : VoiceUiState
    data object Listening : VoiceUiState
    data class Partial(val text: String) : VoiceUiState
    data class FinalResult(val text: String) : VoiceUiState
    data class Error(val message: String, val isRecoverable: Boolean = true) : VoiceUiState
}

interface TextToSpeechEngine {
    fun speak(text: String, language: AppLanguage)
    fun stop()
    fun shutdown()
}
