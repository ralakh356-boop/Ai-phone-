package com.vijay.aiphone.di

import android.content.Context
import androidx.room.Room
import com.vijay.aiphone.ai.ResilientAiIntentRouter
import com.vijay.aiphone.calls.AndroidCallStateProvider
import com.vijay.aiphone.data.local.AuditEventDao
import com.vijay.aiphone.data.local.MemoryDao
import com.vijay.aiphone.data.local.VijayDatabase
import com.vijay.aiphone.data.repository.RoomAuditLogger
import com.vijay.aiphone.data.repository.RoomMemoryRepository
import com.vijay.aiphone.dispatch.AndroidActionDispatcher
import com.vijay.aiphone.domain.contract.ActionDispatcher
import com.vijay.aiphone.domain.contract.ActionValidator
import com.vijay.aiphone.domain.contract.AiIntentProvider
import com.vijay.aiphone.domain.contract.AppLauncher
import com.vijay.aiphone.domain.contract.AuditLogger
import com.vijay.aiphone.domain.contract.CallStateProvider
import com.vijay.aiphone.domain.contract.ContactsFinder
import com.vijay.aiphone.domain.contract.DeviceInfoProvider
import com.vijay.aiphone.domain.contract.FloatingOverlayController
import com.vijay.aiphone.domain.contract.KillSwitchController
import com.vijay.aiphone.domain.contract.MemoryRepository
import com.vijay.aiphone.domain.contract.PermissionChecker
import com.vijay.aiphone.domain.contract.RiskClassifier
import com.vijay.aiphone.domain.contract.ScreenLockController
import com.vijay.aiphone.domain.contract.ScreenVisionController
import com.vijay.aiphone.domain.contract.SettingsPanelOpener
import com.vijay.aiphone.domain.contract.TextToSpeechEngine
import com.vijay.aiphone.domain.contract.VoiceRecognitionEngine
import com.vijay.aiphone.domain.contract.WhatsAppHandoff
import com.vijay.aiphone.domain.usecase.ExecuteAssistantRequestUseCase
import com.vijay.aiphone.floatingassistant.AndroidFloatingOverlayController
import com.vijay.aiphone.messaging.AndroidContactsFinder
import com.vijay.aiphone.messaging.AndroidWhatsAppHandoff
import com.vijay.aiphone.phonecontrol.AndroidAppLauncher
import com.vijay.aiphone.phonecontrol.AndroidDeviceInfoProvider
import com.vijay.aiphone.phonecontrol.AndroidSettingsPanelOpener
import com.vijay.aiphone.phonecontrol.DeviceAdminScreenLockController
import com.vijay.aiphone.screenvision.MediaProjectionScreenVisionController
import com.vijay.aiphone.security.AndroidPermissionChecker
import com.vijay.aiphone.security.DefaultKillSwitchController
import com.vijay.aiphone.security.DefaultRiskClassifier
import com.vijay.aiphone.security.StrictActionValidator
import com.vijay.aiphone.voice.AndroidSpeechRecognizerEngine
import com.vijay.aiphone.voice.AndroidTextToSpeechEngine
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppBindingsModule {
    @Binds @Singleton abstract fun bindAiProvider(impl: ResilientAiIntentRouter): AiIntentProvider
    @Binds @Singleton abstract fun bindValidator(impl: StrictActionValidator): ActionValidator
    @Binds @Singleton abstract fun bindRiskClassifier(impl: DefaultRiskClassifier): RiskClassifier
    @Binds @Singleton abstract fun bindPermissionChecker(impl: AndroidPermissionChecker): PermissionChecker
    @Binds @Singleton abstract fun bindDispatcher(impl: AndroidActionDispatcher): ActionDispatcher
    @Binds @Singleton abstract fun bindAuditLogger(impl: RoomAuditLogger): AuditLogger
    @Binds @Singleton abstract fun bindMemoryRepo(impl: RoomMemoryRepository): MemoryRepository
    @Binds @Singleton abstract fun bindAppLauncher(impl: AndroidAppLauncher): AppLauncher
    @Binds @Singleton abstract fun bindSettingsOpener(impl: AndroidSettingsPanelOpener): SettingsPanelOpener
    @Binds @Singleton abstract fun bindDeviceInfo(impl: AndroidDeviceInfoProvider): DeviceInfoProvider
    @Binds @Singleton abstract fun bindScreenLock(impl: DeviceAdminScreenLockController): ScreenLockController
    @Binds @Singleton abstract fun bindCallState(impl: AndroidCallStateProvider): CallStateProvider
    @Binds @Singleton abstract fun bindContacts(impl: AndroidContactsFinder): ContactsFinder
    @Binds @Singleton abstract fun bindWhatsApp(impl: AndroidWhatsAppHandoff): WhatsAppHandoff
    @Binds @Singleton abstract fun bindScreenVision(impl: MediaProjectionScreenVisionController): ScreenVisionController
    @Binds @Singleton abstract fun bindOverlay(impl: AndroidFloatingOverlayController): FloatingOverlayController
    @Binds @Singleton abstract fun bindKillSwitch(impl: DefaultKillSwitchController): KillSwitchController
    @Binds @Singleton abstract fun bindVoice(impl: AndroidSpeechRecognizerEngine): VoiceRecognitionEngine
    @Binds @Singleton abstract fun bindTts(impl: AndroidTextToSpeechEngine): TextToSpeechEngine
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): VijayDatabase =
        Room.databaseBuilder(context, VijayDatabase::class.java, "vijay_ai_phone.db")
            .fallbackToDestructiveMigration(false)
            .build()

    @Provides fun provideAuditDao(db: VijayDatabase): AuditEventDao = db.auditEventDao()
    @Provides fun provideMemoryDao(db: VijayDatabase): MemoryDao = db.memoryDao()

    @Provides
    @Singleton
    fun provideExecuteUseCase(
        aiProvider: AiIntentProvider,
        validator: ActionValidator,
        riskClassifier: RiskClassifier,
        permissionChecker: PermissionChecker,
        dispatcher: ActionDispatcher,
        auditLogger: AuditLogger,
        memoryRepository: MemoryRepository,
        contactsFinder: ContactsFinder,
    ): ExecuteAssistantRequestUseCase = ExecuteAssistantRequestUseCase(
        aiIntentProvider = aiProvider,
        actionValidator = validator,
        riskClassifier = riskClassifier,
        permissionChecker = permissionChecker,
        actionDispatcher = dispatcher,
        auditLogger = auditLogger,
        memoryRepository = memoryRepository,
        contactsFinder = contactsFinder,
    )
}
