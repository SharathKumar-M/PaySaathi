package com.example

import com.example.core.phone.InternationalPhoneHelper
import com.example.core.security.AppPinBruteForcePolicy
import com.example.data.remote.PaySaathiApiClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthSecurityUnitTest {

    @Test
    fun `token refresh applies to auth me and protected endpoints but never public auth or refresh`() {
        assertTrue(PaySaathiApiClient.shouldAttemptTokenRefresh("/api/v1/auth/me"))
        assertTrue(PaySaathiApiClient.shouldAttemptTokenRefresh("/api/v1/users/me"))
        assertTrue(PaySaathiApiClient.shouldAttemptTokenRefresh("/api/v1/risk/evaluate"))
        assertTrue(PaySaathiApiClient.shouldAttemptTokenRefresh("/api/v1/incidents"))

        assertFalse(PaySaathiApiClient.shouldAttemptTokenRefresh("/api/v1/auth/otp/request"))
        assertFalse(PaySaathiApiClient.shouldAttemptTokenRefresh("/api/v1/auth/otp/verify"))
        assertFalse(PaySaathiApiClient.shouldAttemptTokenRefresh("/api/v1/auth/refresh"))
        assertFalse(PaySaathiApiClient.shouldAttemptTokenRefresh("/api/v1/auth/logout"))
    }

    @Test
    fun `international phone helper validates E164 across multiple countries`() {
        val india = InternationalPhoneHelper.validateAndFormat("9876543210", "IN")
        assertTrue(india.isValid)
        assertEquals("+919876543210", india.e164)
        assertEquals("IN", india.detectedRegionIso)

        val uk = InternationalPhoneHelper.validateAndFormat("7400123456", "GB")
        assertTrue(uk.isValid)
        assertEquals("+447400123456", uk.e164)
        assertEquals("GB", uk.detectedRegionIso)

        val directE164 = InternationalPhoneHelper.validateAndFormat("+16502530000", "IN")
        assertTrue(directE164.isValid)
        assertEquals("+16502530000", directE164.e164)
        assertEquals("US", directE164.detectedRegionIso)

        val invalid = InternationalPhoneHelper.validateAndFormat("12345", "IN")
        assertFalse(invalid.isValid)
    }

    @Test
    fun `country picker includes global countries and supports name, ISO, and dial code search`() {
        val all = InternationalPhoneHelper.getAllCountries()
        assertTrue("Expected > 200 countries from libphonenumber", all.size > 200)

        assertTrue(InternationalPhoneHelper.searchCountries("+44").any { it.isoCode == "GB" })
        assertTrue(InternationalPhoneHelper.searchCountries("Japan").any { it.isoCode == "JP" && it.callingCode == "+81" })
        assertTrue(InternationalPhoneHelper.searchCountries("IN").any { it.isoCode == "IN" && it.callingCode == "+91" })
    }

    @Test
    fun `app PIN brute force policy escalates cooldowns cleanly`() {
        assertEquals(0L, AppPinBruteForcePolicy.cooldownMillisForFailureCount(1))
        assertEquals(0L, AppPinBruteForcePolicy.cooldownMillisForFailureCount(4))
        assertEquals(1, AppPinBruteForcePolicy.attemptsRemainingBeforeCooldown(4))
        assertEquals(30_000L, AppPinBruteForcePolicy.cooldownMillisForFailureCount(5))
        assertEquals(120_000L, AppPinBruteForcePolicy.cooldownMillisForFailureCount(8))
        assertEquals(300_000L, AppPinBruteForcePolicy.cooldownMillisForFailureCount(10))
    }
}
