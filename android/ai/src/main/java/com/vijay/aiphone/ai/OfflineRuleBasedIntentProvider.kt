package com.vijay.aiphone.ai

import com.vijay.aiphone.core.model.AppLanguage
import com.vijay.aiphone.core.model.AppResult
import com.vijay.aiphone.domain.contract.AiIntentProvider
import com.vijay.aiphone.domain.model.ActionPlan
import com.vijay.aiphone.domain.model.ActionType
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Deterministic local fallback supporting Hindi, Hinglish, and English V1 commands.
 * Used when offline, before Firebase is configured, or if the cloud provider fails.
 */
@Singleton
class OfflineRuleBasedIntentProvider @Inject constructor() : AiIntentProvider {

    override val providerName: String = "offline_rules"

    override suspend fun interpret(
        userText: String,
        language: AppLanguage,
        requestId: String,
        memoryContext: List<String>,
    ): AppResult<ActionPlan> {
        val text = userText.trim().lowercase(Locale.ROOT)

        // Explicitly unsupported operations — answered honestly
        if (containsAny(text, "power off", "switch off phone", "phone switch off", "turn off phone", "band karo phone", "phone band karo", "फोन बंद", "शट डाउन", "shutdown")) {
            return ok(
                requestId, ActionType.UNSUPPORTED_POWER_OFF, emptyMap(),
                msg(language, "Ordinary Android apps cannot directly power off the device. Use the physical power button.", "सामान्य Android ऐप फ़ोन को सीधे पावर ऑफ़ नहीं कर सकता। पावर बटन का उपयोग करें।"),
                0.98f,
            )
        }
        if (containsAny(text, "force stop", "kill app", "ऐप बंद कर दो जोर से", "force close")) {
            return ok(
                requestId, ActionType.UNSUPPORTED_FORCE_STOP, emptyMap(),
                msg(language, "Ordinary Android apps cannot force-stop other apps. I can open App Info settings instead.", "सामान्य ऐप किसी दूसरे ऐप को फ़ोर्स-स्टॉप नहीं कर सकता। मैं App Info सेटिंग खोल सकता हूँ।"),
                0.95f,
            )
        }
        if (containsAny(text, "record call", "call recording", "कॉल रिकॉर्ड", "chupke call record")) {
            return ok(
                requestId, ActionType.UNSUPPORTED_CALL_RECORDING, emptyMap(),
                msg(language, "Call recording is not supported and secret recording is prohibited.", "कॉल रिकॉर्डिंग समर्थित नहीं है और गुप्त रिकॉर्डिंग वर्जित है।"),
                0.98f,
            )
        }

        // Permission dashboard MUST precede generic "permission" settings panel match
        if (containsAny(text, "permission dashboard", "permissions", "परमिशन डैशबोर्ड", "परमिशन", "अनुमति डैशबोर्ड")) {
            return ok(
                requestId, ActionType.OPEN_PERMISSION_DASHBOARD, emptyMap(),
                msg(language, "Opening Permission Dashboard.", "परमिशन डैशबोर्ड खोल रहा हूँ।"),
                0.93f,
            )
        }

        // Specific "battery settings" MUST precede generic "battery" status match
        if (containsAny(text, "battery settings", "battery optimization", "battery saver settings", "बैटरी सेटिंग", "बैटरी सेटिंग्स")) {
            return ok(
                requestId, ActionType.OPEN_SETTINGS_PANEL, mapOf("panel" to "BATTERY"),
                msg(language, "Opening the Android battery settings panel.", "Android बैटरी सेटिंग पैनल खोल रहा हूँ।"),
                0.94f,
            )
        }

        // Battery status
        if (containsAny(text, "battery", "बैटरी", "charge", "चार्ज")) {
            return ok(
                requestId, ActionType.GET_BATTERY_STATUS, emptyMap(),
                msg(language, "Checking battery status.", "बैटरी स्थिति देख रहा हूँ।"),
                0.95f,
            )
        }

        // Device info
        if (containsAny(text, "device info", "phone info", "model", "android version", "फ़ोन की जानकारी", "फोन जानकारी")) {
            return ok(
                requestId, ActionType.GET_DEVICE_INFO, emptyMap(),
                msg(language, "Reading permitted device details.", "फ़ोन की अनुमति-प्राप्त जानकारी पढ़ रहा हूँ।"),
                0.93f,
            )
        }

        // Last call status
        if (containsAny(text, "last call", "who called", "caller", "आखिरी कॉल", "किसने कॉल किया", "kiska call")) {
            return ok(
                requestId, ActionType.GET_LAST_CALL_STATUS, emptyMap(),
                msg(language, "Checking legitimate OS-provided caller status.", "OS द्वारा उपलब्ध कॉल स्थिति देख रहा हूँ।"),
                0.90f,
            )
        }

        // Lock screen
        if (containsAny(text, "lock screen", "screen lock", "phone lock", "स्क्रीन लॉक", "फ़ोन लॉक", "lock kar do")) {
            return ok(
                requestId, ActionType.LOCK_SCREEN, emptyMap(),
                msg(language, "Screen lock requested. Confirm to lock using Device Admin.", "स्क्रीन लॉक के लिए पुष्टि करें (Device Admin आवश्यक)।"),
                0.92f,
            )
        }

        // Floating assistant toggle
        if (containsAny(text, "floating", "bubble", "overlay", "फ़्लोटिंग", "फ्लोटिंग")) {
            val enable = !containsAny(text, "off", "stop", "hide", "band", "बंद", "हटाओ")
            return ok(
                requestId, ActionType.FLOATING_ASSISTANT_TOGGLE, mapOf("enabled" to enable.toString()),
                msg(
                    language,
                    if (enable) "Confirm to turn on the optional floating assistant bubble." else "Confirm to stop the floating assistant bubble.",
                    if (enable) "फ़्लोटिंग असिस्टेंट बबल चालू करने के लिए पुष्टि करें।" else "फ़्लोटिंग असिस्टेंट बबल बंद करने के लिए पुष्टि करें।",
                ),
                0.90f,
            )
        }

        // Settings panels
        val panelMatch = listOf(
            "wifi" to "WIFI",
            "wi-fi" to "WIFI",
            "वाई-फाई" to "WIFI",
            "वाईफाई" to "WIFI",
            "bluetooth" to "BLUETOOTH",
            "ब्लूटूथ" to "BLUETOOTH",
            "sound" to "SOUND",
            "volume" to "SOUND",
            "आवाज़" to "SOUND",
            "display" to "DISPLAY",
            "brightness" to "DISPLAY",
            "डिस्प्ले" to "DISPLAY",
            "security" to "SECURITY",
            "सुरक्षा" to "SECURITY",
            "app settings" to "APP_DETAILS",
            "app info" to "APP_DETAILS",
            "अनुमति" to "APP_DETAILS",
        ).firstOrNull { (token, _) -> text.contains(token) }

        if (panelMatch != null) {
            return ok(
                requestId, ActionType.OPEN_SETTINGS_PANEL, mapOf("panel" to panelMatch.second),
                msg(
                    language,
                    "Opening the Android ${panelMatch.second.lowercase(Locale.ROOT).replace('_', ' ')} settings panel.",
                    "Android ${panelMatch.second} सेटिंग पैनल खोल रहा हूँ।",
                ),
                0.91f,
            )
        }

        // WhatsApp draft (English / Hinglish / Hindi patterns)
        if (containsAny(text, "whatsapp", "व्हाट्सएप", "message ")) {
            val rawTrimmed = userText.trim()
            val waPatterns = listOf(
                // "WhatsApp Rahul saying Namaste" / "message to Rahul: hello"
                Regex("^(?:whatsapp|message)\\s+(?:to\\s+)?([a-zA-Z\\u0900-\\u097F]+)\\s*(?::|saying|msg|ko)?\\s+(.+)$", RegexOption.IGNORE_CASE),
                // "Rahul ko whatsapp karo Namaste" / "राहुल को व्हाट्सएप करो नमस्ते"
                Regex("^([a-zA-Z\\u0900-\\u097F]+)\\s+(?:ko|को)\\s+(?:whatsapp|व्हाट्सएप)\\s*(?:karo|bhejo|msg|करो|भेजो)?\\s*[:\\-]?\\s*(.+)$", RegexOption.IGNORE_CASE),
            )
            for (pattern in waPatterns) {
                val match = pattern.find(rawTrimmed)
                if (match != null) {
                    val recipient = match.groupValues[1].trim()
                    val body = match.groupValues[2].trim()
                    if (recipient.isNotEmpty() && body.isNotEmpty()) {
                        return ok(
                            requestId,
                            ActionType.WHATSAPP_DRAFT_AND_HANDOFF,
                            mapOf("recipient" to recipient, "message" to body),
                            msg(
                                language,
                                "Prepared WhatsApp draft for $recipient. Contact number will be resolved before confirmation.",
                                "$recipient के लिए WhatsApp ड्राफ़्ट तैयार है। पुष्टि से पहले नंबर जांचा जाएगा।",
                            ),
                            0.85f,
                        )
                    }
                }
            }
        }

        // App launch (anchored English / Hinglish / Hindi patterns to avoid false positives)
        val launchPatterns = listOf(
            Regex("^(?:open|launch|start)\\s+([a-zA-Z0-9][a-zA-Z0-9\\s._-]{0,30})$", RegexOption.IGNORE_CASE),
            Regex("^([a-zA-Z0-9\\u0900-\\u097F]+(?:\\s+[a-zA-Z0-9\\u0900-\\u097F]+)?)\\s+(?:kholo|khol do|open karo|खोलो|खोल दो)$", RegexOption.IGNORE_CASE),
        )
        for (pattern in launchPatterns) {
            val candidate = pattern.find(userText.trim())?.groupValues?.getOrNull(1)?.trim()
            if (!candidate.isNullOrBlank()) {
                return ok(
                    requestId, ActionType.LAUNCH_APP, mapOf("appName" to candidate),
                    msg(language, "Trying to open $candidate.", "$candidate खोलने की कोशिश कर रहा हूँ।"),
                    0.88f,
                )
            }
        }

        // Screen vision request (disabled / Coming Soon in V1.0)
        if (containsAny(text, "read screen", "screen vision", "स्क्रीन पढ़ो", "screen dekho", "screen explain")) {
            return ok(
                requestId, ActionType.SCREEN_VISION_REQUEST, mapOf("goal" to userText.take(200)),
                msg(
                    language,
                    "Screen Vision OCR is Coming Soon and disabled in V1.0.",
                    "Screen Vision OCR अभी Coming Soon है और V1.0 में बंद है।",
                ),
                0.84f,
            )
        }

        return ok(
            requestId,
            ActionType.CONVERSATIONAL_REPLY,
            emptyMap(),
            msg(
                language,
                "Running in offline fallback mode. Try: 'battery status', 'battery settings', 'open YouTube', 'Wi-Fi settings', 'lock screen', or 'WhatsApp Rahul saying Namaste'.",
                "ऑफ़लाइन फ़ॉलबैक मोड में हूँ। आप कह सकते हैं: 'बैटरी बताओ', 'बैटरी सेटिंग', 'YouTube खोलो', 'Wi-Fi सेटिंग', 'स्क्रीन लॉक', या 'राहुल को व्हाट्सएप करो नमस्ते'।",
            ),
            0.70f,
        )
    }

    private fun containsAny(text: String, vararg tokens: String): Boolean =
        tokens.any { text.contains(it) }

    private fun msg(lang: AppLanguage, en: String, hi: String): String =
        if (lang == AppLanguage.HINDI) hi else en

    private fun ok(
        requestId: String,
        action: ActionType,
        params: Map<String, String>,
        reply: String,
        confidence: Float,
    ): AppResult<ActionPlan> = AppResult.Success(
        ActionPlan(
            requestId = requestId,
            action = action,
            parameters = params,
            userFacingMessage = reply,
            spokenReply = reply,
            confidence = confidence,
            providerSource = providerName,
        ),
    )
}
