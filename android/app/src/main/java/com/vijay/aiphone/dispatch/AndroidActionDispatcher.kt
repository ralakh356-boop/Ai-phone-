package com.vijay.aiphone.dispatch

import com.vijay.aiphone.core.model.AppResult
import com.vijay.aiphone.domain.contract.ActionDispatcher
import com.vijay.aiphone.domain.contract.AppLauncher
import com.vijay.aiphone.domain.contract.CallStateProvider
import com.vijay.aiphone.domain.contract.DeviceInfoProvider
import com.vijay.aiphone.domain.contract.FloatingOverlayController
import com.vijay.aiphone.domain.contract.ScreenLockController
import com.vijay.aiphone.domain.contract.ScreenVisionController
import com.vijay.aiphone.domain.contract.SettingsPanelOpener
import com.vijay.aiphone.domain.contract.WhatsAppHandoff
import com.vijay.aiphone.domain.model.ActionPlan
import com.vijay.aiphone.domain.model.ActionType
import com.vijay.aiphone.domain.model.CallerLookupResult
import com.vijay.aiphone.domain.model.ExecutionResult
import com.vijay.aiphone.domain.model.SettingsPanelType
import com.vijay.aiphone.domain.model.WhatsAppDraft
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Executes ONLY allowlisted, validated Android actions and always reports the real outcome.
 * Never fabricates success or runs shell commands / reflection / arbitrary intents.
 */
@Singleton
class AndroidActionDispatcher @Inject constructor(
    private val appLauncher: AppLauncher,
    private val settingsPanelOpener: SettingsPanelOpener,
    private val deviceInfoProvider: DeviceInfoProvider,
    private val screenLockController: ScreenLockController,
    private val callStateProvider: CallStateProvider,
    private val whatsAppHandoff: WhatsAppHandoff,
    private val screenVisionController: ScreenVisionController,
    private val floatingOverlayController: FloatingOverlayController,
) : ActionDispatcher {

    override suspend fun dispatch(plan: ActionPlan): ExecutionResult = when (plan.action) {
        ActionType.CONVERSATIONAL_REPLY -> ExecutionResult(
            requestId = plan.requestId,
            action = plan.action,
            success = true,
            message = plan.userFacingMessage,
            spokenMessage = plan.spokenReply,
        )

        ActionType.GET_BATTERY_STATUS -> when (val result = deviceInfoProvider.getBatteryStatus()) {
            is AppResult.Success -> {
                val b = result.data
                val state = if (b.isCharging) "charging via ${b.chargingSource}" else "discharging"
                val text = "Battery is ${b.percentage}% ($state), ${b.temperatureCelsius}°C, health: ${b.healthLabel}."
                ExecutionResult(plan.requestId, plan.action, true, text, "Battery ${b.percentage} percent, $state.")
            }
            is AppResult.Failure -> ExecutionResult(plan.requestId, plan.action, false, result.error.message)
        }

        ActionType.GET_DEVICE_INFO -> {
            val info = deviceInfoProvider.getDeviceInfo()
            val miuiNote = if (info.isMiuiOrHyperOs) " (MIUI/HyperOS optimizations may affect background overlays.)" else ""
            val text = "${info.manufacturer} ${info.model} • Android ${info.androidVersion} (API ${info.sdkInt}) • Patch ${info.securityPatch}$miuiNote"
            ExecutionResult(plan.requestId, plan.action, true, text, "Running Android ${info.androidVersion} on ${info.model}.")
        }

        ActionType.GET_LAST_CALL_STATUS -> when (val lookup = callStateProvider.getLastCallerStatus()) {
            is CallerLookupResult.Identified -> {
                val label = lookup.contactName?.let { "$it (${lookup.displayNumber})" } ?: lookup.displayNumber
                ExecutionResult(
                    plan.requestId, plan.action, true,
                    "State: ${lookup.callStateLabel}. Last OS-provided caller: $label.",
                )
            }
            is CallerLookupResult.Unavailable -> ExecutionResult(
                plan.requestId, plan.action, false,
                lookup.reason,
                limitationNotice = lookup.category.name,
            )
        }

        ActionType.LAUNCH_APP -> {
            val query = plan.parameters["appName"].orEmpty()
            val app = appLauncher.findLaunchableApp(query)
                ?: return ExecutionResult(
                    plan.requestId, plan.action, false,
                    "Could not find an installed launchable app matching '$query'.",
                )
            when (val launch = appLauncher.launchPackage(app.packageName)) {
                is AppResult.Success -> ExecutionResult(plan.requestId, plan.action, true, "Opened ${app.label}.")
                is AppResult.Failure -> ExecutionResult(plan.requestId, plan.action, false, launch.error.message)
            }
        }

        ActionType.OPEN_SETTINGS_PANEL -> {
            val panel = SettingsPanelType.entries.firstOrNull { it.name == plan.parameters["panel"] }
                ?: return ExecutionResult(plan.requestId, plan.action, false, "Unsupported settings panel.")
            when (val opened = settingsPanelOpener.openPanel(panel, plan.parameters["packageName"])) {
                is AppResult.Success -> ExecutionResult(plan.requestId, plan.action, true, opened.data)
                is AppResult.Failure -> ExecutionResult(plan.requestId, plan.action, false, opened.error.message)
            }
        }

        ActionType.OPEN_PERMISSION_DASHBOARD -> ExecutionResult(
            plan.requestId, plan.action, true,
            "Open the Permissions tab to review and grant optional permissions.",
        )

        ActionType.WHATSAPP_DRAFT_AND_HANDOFF -> {
            // Contact resolution and user disambiguation happen strictly BEFORE L2 confirmation.
            val recipient = plan.parameters["recipient"].orEmpty()
            val message = plan.parameters["message"].orEmpty()
            val phone = plan.parameters["phone"]?.takeIf { it.isNotBlank() }
            val draft = WhatsAppDraft(recipientName = recipient, phoneNumber = phone, message = message)
            when (val handedOff = whatsAppHandoff.openDraftInWhatsApp(draft)) {
                is AppResult.Success -> ExecutionResult(plan.requestId, plan.action, true, handedOff.data)
                is AppResult.Failure -> ExecutionResult(plan.requestId, plan.action, false, handedOff.error.message)
            }
        }

        ActionType.SCREEN_VISION_REQUEST -> ExecutionResult(
            plan.requestId, plan.action, false,
            "Screen Vision OCR & image understanding is Coming Soon (disabled in V1.0). " + screenVisionController.statusSummary(),
            limitationNotice = "COMING_SOON",
        )

        ActionType.FLOATING_ASSISTANT_TOGGLE -> {
            val enable = plan.parameters["enabled"] == "true"
            if (enable) {
                when (val res = floatingOverlayController.startOverlay()) {
                    is AppResult.Success -> ExecutionResult(plan.requestId, plan.action, true, "Floating assistant bubble started.")
                    is AppResult.Failure -> ExecutionResult(plan.requestId, plan.action, false, res.error.message)
                }
            } else {
                floatingOverlayController.stopOverlay()
                ExecutionResult(plan.requestId, plan.action, true, "Floating assistant bubble stopped.")
            }
        }

        ActionType.LOCK_SCREEN -> {
            if (!screenLockController.isLockEnabled()) {
                screenLockController.openEnableAdminScreen()
                ExecutionResult(
                    plan.requestId, plan.action, false,
                    "Device Admin (lock-only) is not enabled yet. Opened Android's Device Admin screen so you can enable it.",
                    limitationNotice = "DEVICE_ADMIN_REQUIRED",
                )
            } else {
                when (val lock = screenLockController.lockScreenNow()) {
                    is AppResult.Success -> ExecutionResult(plan.requestId, plan.action, true, lock.data)
                    is AppResult.Failure -> ExecutionResult(plan.requestId, plan.action, false, lock.error.message)
                }
            }
        }

        ActionType.UNSUPPORTED_POWER_OFF -> ExecutionResult(
            plan.requestId, plan.action, false,
            "Android blocks ordinary apps from powering off the device. Use the physical power button.",
            limitationNotice = "SYSTEM_PRIVILEGE_ONLY",
        )

        ActionType.UNSUPPORTED_FORCE_STOP -> ExecutionResult(
            plan.requestId, plan.action, false,
            "Android blocks ordinary apps from force-stopping other apps. Ask to open App Info settings instead.",
            limitationNotice = "SYSTEM_PRIVILEGE_ONLY",
        )

        ActionType.UNSUPPORTED_RESTRICTED_TOGGLE -> ExecutionResult(
            plan.requestId, plan.action, false,
            "Direct radio toggles are restricted on modern Android. Ask to open the Wi-Fi or Bluetooth panel instead.",
            limitationNotice = "PANEL_ONLY_ON_ANDROID_10_PLUS",
        )

        ActionType.UNSUPPORTED_CALL_RECORDING -> ExecutionResult(
            plan.requestId, plan.action, false,
            "Call recording is not implemented and secret recording is prohibited.",
            limitationNotice = "POLICY_RESTRICTED",
        )

        ActionType.UNKNOWN -> ExecutionResult(
            plan.requestId, plan.action, false,
            "Unknown action blocked by security policy.",
        )
    }
}
