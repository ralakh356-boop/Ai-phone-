package com.vijay.aiphone.core.security

/**
 * Redacts likely sensitive secrets (OTP, PIN, MPIN, password, CVV, PAN, Aadhaar-like ID,
 * card numbers, and Hindi secret keywords) before storing text in audit logs or opt-in memory.
 */
object SensitiveDataRedactor {
    private val patterns: List<Regex> = listOf(
        Regex("\\b[A-Z]{5}[0-9]{4}[A-Z]\\b"), // Indian PAN
        Regex("\\b\\d{4}[-\\s]?\\d{4}[-\\s]?\\d{4}\\b"), // Aadhaar-like / 12-digit ID
        Regex("\\b\\d{13,19}\\b"), // Payment card numbers
        Regex("(?i)\\b(otp|mpin|upi\\s*pin|pin|password|passcode|cvv|secret|api[_-]?key|token)\\b(?:\\s*[:=]\\s*|\\s+(?:is|hai|was)\\s+|\\s+)\\S+"),
        Regex("(ओटीपी|एमपिन|पिन|पासवर्ड|सीवीवी|गुप्त\\s*कोड)(?:\\s*[:=]\\s*|\\s+(?:है)\\s+|\\s+)\\S+"),
    )

    fun containsSensitiveData(text: String): Boolean =
        patterns.any { it.containsMatchIn(text) }

    fun redact(text: String): String {
        var result = text
        for (pattern in patterns) {
            result = pattern.replace(result, "[REDACTED]")
        }
        return result
    }
}
