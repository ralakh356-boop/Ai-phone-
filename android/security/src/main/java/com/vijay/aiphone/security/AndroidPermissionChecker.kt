package com.vijay.aiphone.security

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.vijay.aiphone.domain.contract.KillSwitchController
import com.vijay.aiphone.domain.contract.PermissionChecker
import com.vijay.aiphone.domain.model.ActionType
import com.vijay.aiphone.domain.model.PermissionStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidPermissionChecker @Inject constructor(
    @ApplicationContext private val context: Context,
) : PermissionChecker {

    override fun isPermissionGrantedFor(action: ActionType): Boolean = when (action) {
        ActionType.GET_LAST_CALL_STATUS -> hasPermission(Manifest.permission.READ_PHONE_STATE)
        ActionType.FLOATING_ASSISTANT_TOGGLE -> Settings.canDrawOverlays(context)
        ActionType.LOCK_SCREEN -> {
            // Note: we allow dispatching LOCK_SCREEN to guide the user to Device Admin setup if not yet active.
            true
        }
        else -> true
    }

    override fun missingPermissionExplanation(action: ActionType): String? = when (action) {
        ActionType.GET_LAST_CALL_STATUS ->
            "Phone state permission is required to read OS-provided call state. Enable it in the Permission Dashboard."
        ActionType.FLOATING_ASSISTANT_TOGGLE ->
            "Display over other apps (overlay) permission is required for the optional floating assistant bubble."
        else -> null
    }

    override fun getAllPermissionStatuses(): List<PermissionStatus> {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val isDeviceAdminActive = dpm?.activeAdmins?.any { it.packageName == context.packageName } == true

        return buildList {
            add(
                PermissionStatus(
                    key = Manifest.permission.RECORD_AUDIO,
                    title = "Microphone (Voice Input)",
                    rationale = "Used only when you tap push-to-talk for Hindi, Hinglish, or English commands. No background listening by default.",
                    granted = hasPermission(Manifest.permission.RECORD_AUDIO),
                    requiredFor = "Voice Intelligence",
                ),
            )
            add(
                PermissionStatus(
                    key = Manifest.permission.READ_CONTACTS,
                    title = "Contacts (Optional)",
                    rationale = "Used only when you ask to find a recipient for a WhatsApp draft. Contacts are never uploaded automatically.",
                    granted = hasPermission(Manifest.permission.READ_CONTACTS),
                    requiredFor = "WhatsApp Assistant",
                ),
            )
            add(
                PermissionStatus(
                    key = Manifest.permission.READ_PHONE_STATE,
                    title = "Phone State (Optional)",
                    rationale = "Used only to report legitimate OS-provided call status. Unknown/restricted IDs are handled honestly.",
                    granted = hasPermission(Manifest.permission.READ_PHONE_STATE),
                    requiredFor = "Call Intelligence",
                ),
            )
            add(
                PermissionStatus(
                    key = Manifest.permission.READ_CALL_LOG,
                    title = "Call Log (Optional)",
                    rationale = "Only requested if you want the OS-provided last call entry when idle and permitted by Android.",
                    granted = hasPermission(Manifest.permission.READ_CALL_LOG),
                    requiredFor = "Call Intelligence",
                ),
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(
                    PermissionStatus(
                        key = Manifest.permission.POST_NOTIFICATIONS,
                        title = "Notifications (Optional, Android 13+)",
                        rationale = "Allows visible foreground-service notifications with quick Stop actions for the optional Floating Assistant.",
                        granted = hasPermission(Manifest.permission.POST_NOTIFICATIONS),
                        requiredFor = "Floating Assistant",
                    ),
                )
            }
            add(
                PermissionStatus(
                    key = "SYSTEM_ALERT_WINDOW",
                    title = "Display Over Other Apps",
                    rationale = "Required only for the optional draggable floating assistant bubble. Includes visible hide/stop control.",
                    granted = Settings.canDrawOverlays(context),
                    isSpecialAccess = true,
                    requiredFor = "Floating Assistant",
                ),
            )
            add(
                PermissionStatus(
                    key = "DEVICE_ADMIN",
                    title = "Device Admin (Lock Screen Only)",
                    rationale = "Used strictly for explicit L3 user-confirmed Screen Lock via DevicePolicyManager.lockNow().",
                    granted = isDeviceAdminActive,
                    isSpecialAccess = true,
                    requiredFor = "Screen Lock",
                ),
            )
        }
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

@Singleton
class DefaultKillSwitchController @Inject constructor() : KillSwitchController {
    private val _stopAllSignal = MutableStateFlow(0L)
    override val stopAllSignal: StateFlow<Long> = _stopAllSignal.asStateFlow()

    override fun triggerStopAll(reason: String) {
        _stopAllSignal.value = System.currentTimeMillis()
    }
}
