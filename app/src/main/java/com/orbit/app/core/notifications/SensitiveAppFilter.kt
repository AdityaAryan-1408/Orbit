package com.orbit.app.core.notifications

/**
 * Default sensitive-app filter per PRD Section 2.2:
 * Banking, payments, authenticator, and OTP-style apps are excluded by default
 * unless the user explicitly opts them in via AppNotificationRuleEntity.
 */
object SensitiveAppFilter {

    private val defaultExcludedPackages = setOf(
        "com.google.android.apps.authenticator2",
        "com.authy.authy",
        "com.azure.authenticator",
        "com.okta.android.auth",
        "com.duo.security.duo",
        "com.google.android.apps.nbu.paisa.user", // Google Pay
        "com.phonepe.app",
        "net.one97.paytm",
        "in.org.npci.upiapp",
        "com.paypal.android.p2pmobile",
        "com.venmo"
    )

    private val sensitivePackageTokens = listOf(
        "authenticator",
        "bank",
        "banking",
        "wallet",
        "pay",
        "upi",
        "otp",
        "2fa",
        "passcode",
        "bitwarden",
        "1password",
        "lastpass",
        "keepass"
    )

    fun isSelfPackage(packageName: String): Boolean =
        packageName.startsWith("com.orbit.app")

    fun isDefaultExcluded(packageName: String): Boolean {
        val normalized = packageName.lowercase()
        if (isSelfPackage(normalized)) return true
        if (normalized in defaultExcludedPackages) return true
        return sensitivePackageTokens.any { token -> normalized.contains(token) }
    }
}
