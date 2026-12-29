package com.vijay.aiphone.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vijay.aiphone.core.model.AppLanguage
import com.vijay.aiphone.core.model.AppResult
import com.vijay.aiphone.data.preferences.UserPreferences
import com.vijay.aiphone.data.preferences.UserPreferencesStore
import com.vijay.aiphone.domain.contract.AuditLogger
import com.vijay.aiphone.domain.contract.ContactMatch
import com.vijay.aiphone.domain.contract.FloatingOverlayController
import com.vijay.aiphone.domain.contract.KillSwitchController
import com.vijay.aiphone.domain.contract.MemoryRepository
import com.vijay.aiphone.domain.contract.PermissionChecker
import com.vijay.aiphone.domain.contract.ScreenVisionController
import com.vijay.aiphone.domain.contract.TextToSpeechEngine
import com.vijay.aiphone.domain.contract.VoiceRecognitionEngine
import com.vijay.aiphone.domain.contract.VoiceUiState
import com.vijay.aiphone.domain.model.ActionPlan
import com.vijay.aiphone.domain.model.AssistantPhase
import com.vijay.aiphone.domain.model.AuditEvent
import com.vijay.aiphone.domain.model.MemoryEntry
import com.vijay.aiphone.domain.model.PermissionStatus
import com.vijay.aiphone.domain.usecase.ExecuteAssistantRequestUseCase
import com.vijay.aiphone.domain.usecase.PipelineResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PendingConfirmation(
    val plan: ActionPlan,
    val warningReason: String,
)

data class PendingContactSelection(
    val plan: ActionPlan,
    val matches: List<ContactMatch>,
)

data class AssistantUiState(
    val phase: AssistantPhase = AssistantPhase.IDLE,
    val inputText: String = "",
    val lastReply: String = "Namaste! Tap the voice orb or type a Hindi, Hinglish, or English command.",
    val lastProviderSource: String = "ready",
    val pendingConfirmation: PendingConfirmation? = null,
    val pendingContactSelection: PendingContactSelection? = null,
    val permissionAlert: String? = null,
    val permissionStatuses: List<PermissionStatus> = emptyList(),
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val executeUseCase: ExecuteAssistantRequestUseCase,
    private val voiceEngine: VoiceRecognitionEngine,
    private val ttsEngine: TextToSpeechEngine,
    private val permissionChecker: PermissionChecker,
    private val auditLogger: AuditLogger,
    private val memoryRepository: MemoryRepository,
    private val preferencesStore: UserPreferencesStore,
    private val killSwitchController: KillSwitchController,
    private val overlayController: FloatingOverlayController,
    private val screenVisionController: ScreenVisionController,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AssistantUiState(permissionStatuses = permissionChecker.getAllPermissionStatuses()),
    )
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    val preferences: StateFlow<UserPreferences> = preferencesStore.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val auditEvents: StateFlow<List<AuditEvent>> = auditLogger.observeRecent(50)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryEntry>> = memoryRepository.observeMemories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val overlayRunning: StateFlow<Boolean> = overlayController.isRunning
    val screenVisionCapturing: StateFlow<Boolean> = screenVisionController.isCapturing

    private var activeJob: Job? = null

    init {
        viewModelScope.launch {
            voiceEngine.state.collect { vState ->
                when (vState) {
                    VoiceUiState.Listening -> _uiState.update { it.copy(phase = AssistantPhase.LISTENING) }
                    is VoiceUiState.Partial -> _uiState.update { it.copy(inputText = vState.text) }
                    is VoiceUiState.FinalResult -> {
                        _uiState.update { it.copy(inputText = vState.text) }
                        submitCommand(vState.text)
                    }
                    is VoiceUiState.Error -> _uiState.update {
                        it.copy(phase = AssistantPhase.FAILURE, lastReply = vState.message)
                    }
                    VoiceUiState.Idle -> Unit
                }
            }
        }
    }

    fun onInputChanged(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun startVoiceListening() {
        ttsEngine.stop()
        voiceEngine.startListening(preferences.value.language)
    }

    fun cancelActiveOperation() {
        activeJob?.cancel()
        voiceEngine.cancel()
        ttsEngine.stop()
        _uiState.update {
            it.copy(
                phase = AssistantPhase.CANCELLED,
                pendingConfirmation = null,
                pendingContactSelection = null,
                lastReply = "Cancelled.",
            )
        }
    }

    fun triggerStopAll() {
        killSwitchController.triggerStopAll()
        activeJob?.cancel()
        voiceEngine.cancel()
        ttsEngine.stop()
        overlayController.stopOverlay()
        screenVisionController.stopSession()
        _uiState.update {
            it.copy(
                phase = AssistantPhase.CANCELLED,
                pendingConfirmation = null,
                pendingContactSelection = null,
                permissionAlert = null,
                lastReply = "STOP ALL activated: voice, TTS, overlay, screen vision, and pending actions stopped.",
            )
        }
    }

    fun submitCommand(command: String = _uiState.value.inputText) {
        val text = command.trim()
        if (text.isEmpty()) return

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    phase = AssistantPhase.THINKING,
                    permissionAlert = null,
                    pendingConfirmation = null,
                    pendingContactSelection = null,
                )
            }
            val result = executeUseCase.planRequest(text, preferences.value.language)
            handlePipelineResult(result)
        }
    }

    fun selectWhatsAppContact(match: ContactMatch) {
        val pending = _uiState.value.pendingContactSelection ?: return
        val updatedPlan = pending.plan.copy(
            parameters = pending.plan.parameters.toMutableMap().apply {
                put("recipient", match.displayName)
                put("phone", match.phoneNumber)
            },
            userFacingMessage = "Open WhatsApp draft to ${match.displayName} (${match.phoneNumber})?",
        )
        _uiState.update {
            it.copy(
                phase = AssistantPhase.CONFIRMING,
                pendingContactSelection = null,
                pendingConfirmation = PendingConfirmation(
                    plan = updatedPlan,
                    warningReason = "Verify contact name, exact phone number, and message before opening WhatsApp.",
                ),
                lastReply = updatedPlan.userFacingMessage,
            )
        }
    }

    fun dismissContactSelection() {
        val pending = _uiState.value.pendingContactSelection ?: return
        viewModelScope.launch {
            executeUseCase.recordCancellation(pending.plan)
        }
        _uiState.update {
            it.copy(
                phase = AssistantPhase.CANCELLED,
                pendingContactSelection = null,
                lastReply = "WhatsApp contact selection cancelled.",
            )
        }
    }

    fun confirmPendingAction() {
        val pending = _uiState.value.pendingConfirmation ?: return
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _uiState.update { it.copy(phase = AssistantPhase.EXECUTING, pendingConfirmation = null) }
            val result = executeUseCase.executeConfirmedPlan(pending.plan)
            handlePipelineResult(result)
        }
    }

    fun dismissPendingConfirmation() {
        val pending = _uiState.value.pendingConfirmation ?: return
        viewModelScope.launch {
            executeUseCase.recordCancellation(pending.plan)
        }
        _uiState.update {
            it.copy(
                phase = AssistantPhase.CANCELLED,
                pendingConfirmation = null,
                lastReply = "Action cancelled before execution.",
            )
        }
    }

    fun refreshPermissions() {
        _uiState.update { it.copy(permissionStatuses = permissionChecker.getAllPermissionStatuses()) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { preferencesStore.setLanguage(language) }
    }

    fun setVoiceOutput(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setVoiceOutputEnabled(enabled) }
    }

    fun setMemoryOptIn(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setMemoryOptInEnabled(enabled) }
    }

    fun setRetentionDays(days: Int) {
        viewModelScope.launch { preferencesStore.setMemoryRetentionDays(days) }
    }

    fun saveMemory(category: String, key: String, value: String) {
        viewModelScope.launch {
            when (val res = memoryRepository.saveIfAllowed(category, key, value)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(lastReply = "Saved memory item '$key'.")
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(lastReply = res.error.message)
                }
            }
        }
    }

    fun editMemory(entry: MemoryEntry, newValue: String) {
        viewModelScope.launch {
            when (val res = memoryRepository.updateMemory(entry.copy(value = newValue))) {
                is AppResult.Success -> _uiState.update {
                    it.copy(lastReply = "Updated memory item '${entry.key}'.")
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(lastReply = res.error.message)
                }
            }
        }
    }

    fun toggleFloatingOverlay(enable: Boolean) {
        if (enable) {
            when (val res = overlayController.startOverlay()) {
                is AppResult.Success -> _uiState.update {
                    it.copy(lastReply = "Floating assistant bubble started.")
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(lastReply = res.error.message)
                }
            }
        } else {
            overlayController.stopOverlay()
            _uiState.update { it.copy(lastReply = "Floating assistant bubble stopped.") }
        }
        refreshPermissions()
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { memoryRepository.deleteMemory(id) }
    }

    fun clearAllMemories() {
        viewModelScope.launch { memoryRepository.clearAll() }
    }

    fun clearAuditLogs() {
        viewModelScope.launch { auditLogger.clearAll() }
    }

    private fun handlePipelineResult(result: PipelineResult) {
        when (result) {
            is PipelineResult.Completed -> {
                val exec = result.execution
                val isOffline = result.plan.providerSource == "offline_rules"
                _uiState.update {
                    it.copy(
                        phase = if (exec.success) {
                            if (isOffline) AssistantPhase.OFFLINE_FALLBACK else AssistantPhase.SUCCESS
                        } else {
                            AssistantPhase.FAILURE
                        },
                        lastReply = exec.message,
                        lastProviderSource = result.plan.providerSource,
                    )
                }
                if (preferences.value.voiceOutputEnabled) {
                    ttsEngine.speak(exec.spokenMessage, preferences.value.language)
                }
            }
            is PipelineResult.ContactSelectionRequired -> _uiState.update {
                it.copy(
                    phase = AssistantPhase.CONFIRMING,
                    pendingContactSelection = PendingContactSelection(result.plan, result.matches),
                    lastReply = "Multiple contacts matched. Please choose the exact recipient and phone number.",
                    lastProviderSource = result.plan.providerSource,
                )
            }
            is PipelineResult.ConfirmationRequired -> _uiState.update {
                it.copy(
                    phase = AssistantPhase.CONFIRMING,
                    pendingConfirmation = PendingConfirmation(result.plan, result.warningReason),
                    lastReply = result.plan.userFacingMessage,
                    lastProviderSource = result.plan.providerSource,
                )
            }
            is PipelineResult.PermissionRequired -> _uiState.update {
                it.copy(
                    phase = AssistantPhase.FAILURE,
                    permissionAlert = result.explanation,
                    lastReply = result.explanation,
                )
            }
            is PipelineResult.Rejected -> _uiState.update {
                it.copy(phase = AssistantPhase.FAILURE, lastReply = result.message)
            }
            is PipelineResult.Failed -> _uiState.update {
                it.copy(phase = AssistantPhase.FAILURE, lastReply = result.message)
            }
        }
        refreshPermissions()
    }

    override fun onCleared() {
        voiceEngine.cancel()
        ttsEngine.shutdown()
        super.onCleared()
    }
}
