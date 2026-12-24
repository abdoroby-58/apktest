package com.example

import com.example.core.security.InputValidator
import com.example.core.security.UrlValidator
import com.example.core.tap.SpeedPreset
import com.example.core.tap.TapSafetyLimits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MindTapCoreUnitTest {

    @Test
    fun tapSafetyLimits_clampsUnsafeIntervals() {
        assertEquals(TapSafetyLimits.MIN_INTERVAL_MS, TapSafetyLimits.clampInterval(1L))
        assertEquals(TapSafetyLimits.MIN_INTERVAL_MS, TapSafetyLimits.clampInterval(-50L))
        assertEquals(TapSafetyLimits.MAX_INTERVAL_MS, TapSafetyLimits.clampInterval(9999L))
        assertEquals(220L, TapSafetyLimits.clampInterval(220L))
    }

    @Test
    fun speedPresets_haveDistinctSafeIntervals() {
        assertTrue(SpeedPreset.FAST.defaultIntervalMs < SpeedPreset.MEDIUM.defaultIntervalMs)
        assertTrue(SpeedPreset.MEDIUM.defaultIntervalMs < SpeedPreset.SLOW.defaultIntervalMs)
        SpeedPreset.entries.forEach { preset ->
            assertTrue(preset.defaultIntervalMs in TapSafetyLimits.MIN_INTERVAL_MS..TapSafetyLimits.MAX_INTERVAL_MS)
        }
    }

    @Test
    fun urlValidator_acceptsSafeHttpsAndBlocksUnsafeUrls() {
        assertTrue(UrlValidator.isSafeHttpsUrl("https://mindtap-admin.pages.dev"))
        assertTrue(UrlValidator.isSafeHttpsUrl("https://example.com/app/release.apk"))

        assertFalse(UrlValidator.isSafeHttpsUrl("http://mindtap-admin.pages.dev"))
        assertFalse(UrlValidator.isSafeHttpsUrl("javascript:alert(1)"))
        assertFalse(UrlValidator.isSafeHttpsUrl("data:text/html,hi"))
        assertFalse(UrlValidator.isSafeHttpsUrl("https://user:pass@example.com"))
        assertFalse(UrlValidator.isSafeHttpsUrl("https://localhost/api"))
        assertFalse(UrlValidator.isSafeHttpsUrl("https://127.0.0.1/api"))
        assertFalse(UrlValidator.isSafeHttpsUrl("https://192.168.1.10/api"))
        assertFalse(UrlValidator.isSafeHttpsUrl("https://169.254.169.254/latest/meta-data"))
        assertNull(UrlValidator.normalizeApiBaseUrl(""))
        assertEquals(
            "https://mindtap.example.com/",
            UrlValidator.normalizeApiBaseUrl("https://mindtap.example.com")
        )
    }

    @Test
    fun inputValidator_validatesRegistrationFieldsProperly() {
        assertTrue(InputValidator.validateName("أحمد علي").isValid)
        assertFalse(InputValidator.validateName("أ").isValid)

        assertTrue(InputValidator.validateUsername("mind_user_1").isValid)
        assertFalse(InputValidator.validateUsername("ab").isValid)
        assertFalse(InputValidator.validateUsername("bad user!").isValid)

        assertTrue(InputValidator.validateEmail("user@example.com").isValid)
        assertFalse(InputValidator.validateEmail("not-an-email").isValid)

        assertTrue(InputValidator.validatePhone("+966501234567").isValid)
        assertFalse(InputValidator.validatePhone("123").isValid)

        assertTrue(InputValidator.validatePassword("Pass1234").isValid)
        assertFalse(InputValidator.validatePassword("short1").isValid)
        assertFalse(InputValidator.validatePassword("onlyletters").isValid)
        assertFalse(InputValidator.validatePassword("1234567890").isValid)
    }
}
