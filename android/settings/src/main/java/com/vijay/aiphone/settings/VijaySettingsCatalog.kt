package com.vijay.aiphone.settings

/**
 * Known platform limitations shown honestly inside Settings & Privacy so users never see
 * fake controls or misleading claims.
 */
data class PlatformLimitationItem(
    val title: String,
    val status: String,
    val explanation: String,
)

object VijaySettingsCatalog {
    val retentionDayOptions = listOf(7, 30, 90, 180)

    val knownLimitations = listOf(
        PlatformLimitationItem(
            title = "Direct Power Off / Reboot",
            status = "Unsupported",
            explanation = "Ordinary Android apps cannot shut down the phone without root/system privileges. Use the hardware power button.",
        ),
        PlatformLimitationItem(
            title = "Force-Stop Other Apps",
            status = "Unsupported",
            explanation = "Restricted to system apps. VIJAY AI opens the app's System Info page so you can stop it safely.",
        ),
        PlatformLimitationItem(
            title = "Direct Wi-Fi / Bluetooth Toggle",
            status = "Panel Only",
            explanation = "On Android 10+, ordinary apps open the official Wi-Fi/Bluetooth system panel instead of toggling radios directly.",
        ),
        PlatformLimitationItem(
            title = "Call Recording",
            status = "Not Supported",
            explanation = "Secret call recording is blocked by Android policy and never implemented.",
        ),
        PlatformLimitationItem(
            title = "Always-On Wake Word",
            status = "Off by Default",
            explanation = "V1 uses push-to-talk only to protect privacy and battery life on Redmi Note 10S (MIUI/HyperOS).",
        ),
    )
}
