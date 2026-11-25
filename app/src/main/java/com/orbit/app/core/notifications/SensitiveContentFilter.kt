package com.orbit.app.core.notifications

/**
 * Detects notifications that appear to contain OTPs, verification codes, or sensitive secrets.
 * Such notifications may still be shown locally in Inbox / Daily Brief,
 * but MUST NEVER be sent to any cloud AI provider (e.g. Groq).
 */
object SensitiveContentFilter {

    private val otpKeywords = listOf(
        "otp",
        "one-time password",
        "one time password",
        "one-time passcode",
        "verification code",
        "security code",
        "login code",
        "auth code",
        "2fa",
        "two-factor",
        "do not share",
        "cvv",
        "mpin",
        "upi pin"
    )

    private val digitCodeRegex = Regex("\\b\\d{4,8}\\b")
    private val codeContextRegex = Regex("\\b(code|otp|pin|verify|verification|password|passcode|login)\\b", RegexOption.IGNORE_CASE)

    fun containsOtpOrSecret(title: String, text: String): Boolean {
        val combined = "$title $text".lowercase()
        if (otpKeywords.any { combined.contains(it) }) return true
        if (digitCodeRegex.containsMatchIn(combined) && codeContextRegex.containsMatchIn(combined)) {
            return true
        }
        return false
    }
}
