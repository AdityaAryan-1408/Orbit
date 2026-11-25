package com.orbit.app.core.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SensitiveContentFilterTest {

    @Test
    fun detectsOtpAndVerificationCodes() {
        assertTrue(SensitiveContentFilter.containsOtpOrSecret("Bank Alert", "Your OTP is 482910. Do not share."))
        assertTrue(SensitiveContentFilter.containsOtpOrSecret("Login", "Use verification code 9921 to sign in"))
        assertTrue(SensitiveContentFilter.containsOtpOrSecret("Security", "Your 2FA code: 123456"))
    }

    @Test
    fun allowsNormalMessages() {
        assertFalse(SensitiveContentFilter.containsOtpOrSecret("Alex", "Hey, are we still meeting at 5?"))
        assertFalse(SensitiveContentFilter.containsOtpOrSecret("Calendar", "Design review in 15 minutes"))
    }
}
