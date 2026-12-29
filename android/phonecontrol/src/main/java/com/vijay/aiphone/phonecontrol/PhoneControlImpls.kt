package com.vijay.aiphone.phonecontrol

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import com.vijay.aiphone.core.model.AppError
import com.vijay.aiphone.core.model.AppResult
import com.vijay.aiphone.domain.contract.AppLauncher
import com.vijay.aiphone.domain.contract.DeviceInfoProvider
import com.vijay.aiphone.domain.contract.InstalledAppInfo
import com.vijay.aiphone.domain.contract.ScreenLockController
import com.vijay.aiphone.domain.contract.SettingsPanelOpener
import com.vijay.aiphone.domain.model.BatterySnapshot
import com.vijay.aiphone.domain.model.DeviceInfoSnapshot
import com.vijay.aiphone.domain.model.SettingsPanelType
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Documented DeviceAdminReceiver strictly for user-enabled explicit screen lock.
 * Never claims silent power-off or arbitrary device policy enforcement.
 */
class VijayDeviceAdminReceiver : DeviceAdminReceiver()

@Singleton
class AndroidAppLauncher @Inject constructor(
    @ApplicationContext private val context: Context,
) : AppLauncher {

    private val commonAliases = mapOf(
        "youtube" to listOf("com.google.android.youtube"),
        "यूट्यूब" to listOf("com.google.android.youtube"),
        "whatsapp" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "व्हाट्सएप" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "chrome" to listOf("com.android.chrome"),
        "क्रोम" to listOf("com.android.chrome"),
        "camera" to listOf("com.android.camera"),
        "कैमरा" to listOf("com.android.camera"),
        "settings" to listOf("com.android.settings"),
        "सेटिंग्स" to listOf("com.android.settings"),
        "maps" to listOf("com.google.android.apps.maps"),
        "google maps" to listOf("com.google.android.apps.maps"),
        "gmail" to listOf("com.google.android.gm"),
        "calculator" to listOf("com.miui.calculator", "com.google.android.calculator"),
        "gallery" to listOf("com.miui.gallery", "com.google.android.apps.photos"),
        "phone" to listOf("com.google.android.dialer", "com.android.dialer"),
        "dialer" to listOf("com.google.android.dialer", "com.android.dialer"),
    )

    override fun findLaunchableApp(query: String): InstalledAppInfo? {
        val normalized = query.trim().lowercase(Locale.ROOT)
        val pm = context.packageManager

        val aliasPackages = commonAliases[normalized].orEmpty()
        for (aliasPackage in aliasPackages) {
            if (pm.getLaunchIntentForPackage(aliasPackage) != null) {
                val realLabel = try {
                    val info = pm.getApplicationInfo(aliasPackage, 0)
                    pm.getApplicationLabel(info).toString()
                } catch (_: Exception) {
                    query.trim()
                }
                return InstalledAppInfo(aliasPackage, realLabel)
            }
        }

        // Respects Android package visibility (<queries> in AndroidManifest.xml)
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val candidates = pm.queryIntentActivities(launcherIntent, 0)
        val best = candidates.firstOrNull { resolveInfo ->
            val label = resolveInfo.loadLabel(pm).toString().lowercase(Locale.ROOT)
            val pkg = resolveInfo.activityInfo.packageName.lowercase(Locale.ROOT)
            label == normalized || label.contains(normalized) || pkg.contains(normalized)
        } ?: return null

        return InstalledAppInfo(
            packageName = best.activityInfo.packageName,
            label = best.loadLabel(pm).toString(),
        )
    }

    override fun launchPackage(packageName: String): AppResult<String> {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return AppResult.Failure(
                AppError.PlatformFailure("App '$packageName' is not installed or has no launchable activity."),
            )
        return try {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            AppResult.Success("Launched $packageName.")
        } catch (e: Exception) {
            AppResult.Failure(
                AppError.PlatformFailure("Could not launch '$packageName': ${e.localizedMessage}", e.javaClass.simpleName),
            )
        }
    }
}

@Singleton
class AndroidSettingsPanelOpener @Inject constructor(
    @ApplicationContext private val context: Context,
) : SettingsPanelOpener {

    override fun openPanel(panelType: SettingsPanelType, targetPackage: String?): AppResult<String> {
        val intent = when (panelType) {
            SettingsPanelType.WIFI -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_WIFI)
                } else {
                    Intent(Settings.ACTION_WIFI_SETTINGS)
                }
            }
            SettingsPanelType.BLUETOOTH -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            SettingsPanelType.SOUND -> Intent(Settings.ACTION_SOUND_SETTINGS)
            SettingsPanelType.DISPLAY -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            SettingsPanelType.BATTERY -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
            SettingsPanelType.SECURITY -> Intent(Settings.ACTION_SECURITY_SETTINGS)
            SettingsPanelType.OVERLAY -> Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            )
            SettingsPanelType.DEVICE_ADMIN -> Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(
                    DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                    ComponentName(context, VijayDeviceAdminReceiver::class.java),
                )
                putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "VIJAY AI PHONE uses this strictly to lock your screen only when you explicitly confirm a Lock Screen action.",
                )
            }
            SettingsPanelType.APP_DETAILS -> Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${targetPackage ?: context.packageName}"),
            )
            SettingsPanelType.SYSTEM -> Intent(Settings.ACTION_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(intent)
            AppResult.Success("Opened ${panelType.name.lowercase(Locale.ROOT).replace('_', ' ')} settings panel.")
        } catch (e: Exception) {
            // Fallback to general Android Settings if OEM (e.g. MIUI/HyperOS) omits a specific panel action
            try {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                AppResult.Success("Specific panel unavailable on this OS build; opened main Settings instead.")
            } catch (fallbackErr: Exception) {
                AppResult.Failure(
                    AppError.PlatformFailure("Unable to open settings panel: ${fallbackErr.localizedMessage}"),
                )
            }
        }
    }
}

@Singleton
class AndroidDeviceInfoProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : DeviceInfoProvider {

    override fun getBatteryStatus(): AppResult<BatterySnapshot> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return AppResult.Failure(AppError.PlatformFailure("Battery status broadcast unavailable."))

        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val source = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Adapter"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "Battery"
        }
        val tempC = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
        val healthLabel = when (intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Degraded"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Unknown"
        }
        return AppResult.Success(
            BatterySnapshot(
                percentage = pct,
                isCharging = isCharging,
                chargingSource = source,
                temperatureCelsius = tempC,
                healthLabel = healthLabel,
            ),
        )
    }

    override fun getDeviceInfo(): DeviceInfoSnapshot {
        val isMiui = Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true) ||
            Build.BRAND.equals("Redmi", ignoreCase = true) ||
            Build.BRAND.equals("POCO", ignoreCase = true)
        return DeviceInfoSnapshot(
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            sdkInt = Build.VERSION.SDK_INT,
            isMiuiOrHyperOs = isMiui,
            securityPatch = Build.VERSION.SECURITY_PATCH ?: "Unknown",
        )
    }
}

@Singleton
class DeviceAdminScreenLockController @Inject constructor(
    @ApplicationContext private val context: Context,
) : ScreenLockController {

    private val dpm: DevicePolicyManager?
        get() = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager

    private val componentName: ComponentName
        get() = ComponentName(context, VijayDeviceAdminReceiver::class.java)

    override fun isLockEnabled(): Boolean =
        dpm?.isAdminActive(componentName) == true

    override fun lockScreenNow(): AppResult<String> {
        val manager = dpm ?: return AppResult.Failure(
            AppError.PlatformFailure("DevicePolicyManager is unavailable on this device."),
        )
        if (!manager.isAdminActive(componentName)) {
            return AppResult.Failure(
                AppError.PermissionDenied(
                    permissionName = "DEVICE_ADMIN",
                    message = "Screen lock requires enabling VIJAY AI PHONE as a Device Admin (lock-only policy).",
                ),
            )
        }
        return try {
            manager.lockNow()
            AppResult.Success("Screen locked via Android DevicePolicyManager.")
        } catch (e: SecurityException) {
            AppResult.Failure(
                AppError.PermissionDenied("DEVICE_ADMIN", "Device Admin permission rejected: ${e.localizedMessage}"),
            )
        }
    }

    override fun openEnableAdminScreen(): AppResult<String> {
        return try {
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, componentName)
                putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "VIJAY AI PHONE uses this strictly to lock your screen only when you explicitly confirm a Lock Screen action.",
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            AppResult.Success("Opened Device Admin consent screen.")
        } catch (e: Exception) {
            AppResult.Failure(
                AppError.PlatformFailure("Could not open Device Admin setup: ${e.localizedMessage}"),
            )
        }
    }
}
