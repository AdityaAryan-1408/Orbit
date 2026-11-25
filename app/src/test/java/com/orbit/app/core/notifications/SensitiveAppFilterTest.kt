package com.orbit.app.core.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SensitiveAppFilterTest {

    @Test
    fun excludesBankingAuthenticatorsAndSelfByDefault() {
        assertTrue(SensitiveAppFilter.isDefaultExcluded("com.google.android.apps.authenticator2"))
        assertTrue(SensitiveAppFilter.isDefaultExcluded("com.example.mybank.mobile"))
        assertTrue(SensitiveAppFilter.isDefaultExcluded("com.phonepe.app"))
        assertTrue(SensitiveAppFilter.isDefaultExcluded("com.orbit.app.debug"))
    }

    @Test
    fun allowsRegularMessagingAndProductivityApps() {
        assertFalse(SensitiveAppFilter.isDefaultExcluded("com.whatsapp"))
        assertFalse(SensitiveAppFilter.isDefaultExcluded("com.google.android.gm"))
        assertFalse(SensitiveAppFilter.isDefaultExcluded("com.slack"))
    }
}
