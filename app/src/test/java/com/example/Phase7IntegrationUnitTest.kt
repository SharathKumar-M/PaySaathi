package com.example

import com.example.core.payment.UpiPaymentIntentHelper
import com.example.data.remote.RemoteRiskRequest
import com.example.data.remote.RemoteRiskResponse
import com.example.domain.model.PressureFlag
import com.example.domain.model.RiskLevel
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class Phase7IntegrationUnitTest {

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    @Test
    fun `1 RemoteRiskRequest serializes all required fields including ISO scan timestamp`() {
        val adapter = moshi.adapter(RemoteRiskRequest::class.java)
        val request = RemoteRiskRequest(
            upiId = "merchant.store@okaxis",
            payeeName = "Kirana Store",
            amountInr = 250.0,
            inputMode = "QR",
            pressureFlags = listOf("RECEIVE_PIN_TRAP", "REMOTE_ACCESS_APP"),
            scanTimestamp = "2026-12-02T23:00:00+05:30"
        )

        val json = adapter.toJson(request)
        assertTrue(json.contains("\"upi_id\":\"merchant.store@okaxis\""))
        assertTrue(json.contains("\"amount_inr\":250.0"))
        assertTrue(json.contains("\"input_mode\":\"QR\""))
        assertTrue(json.contains("\"scan_timestamp\":\"2026-12-02T23:00:00+05:30\""))
        assertTrue(json.contains("RECEIVE_PIN_TRAP"))
    }

    @Test
    fun `2 RemoteRiskResponse deserializes nullable ML probability and applicability fields`() {
        val adapter = moshi.adapter(RemoteRiskResponse::class.java)

        val jsonP2P = """
            {
                "risk_level": "RED",
                "risk_score": 95,
                "community_reports": 4,
                "unreported_payee": false,
                "reasons": ["Reported 4 times in Scam DB", "Critical Scam Rule"],
                "guidance": "STOP immediately",
                "model_version": "PaySaathi-Calibrated-v1.0",
                "ml_applicable": true,
                "ml_probability": 0.8542
            }
        """.trimIndent()

        val respP2P = adapter.fromJson(jsonP2P)
        assertNotNull(respP2P)
        assertEquals("RED", respP2P?.riskLevel)
        assertEquals(95, respP2P?.riskScore)
        assertEquals(true, respP2P?.mlApplicable)
        assertEquals(0.8542f, respP2P?.mlProbability)

        val jsonMerchant = """
            {
                "risk_level": "GREEN",
                "risk_score": 5,
                "community_reports": 0,
                "unreported_payee": true,
                "reasons": ["No community reports found yet"],
                "guidance": "Lower detected risk signals",
                "model_version": "PaySaathi-Calibrated-v1.0",
                "ml_applicable": false,
                "ml_probability": null
            }
        """.trimIndent()

        val respMerchant = adapter.fromJson(jsonMerchant)
        assertNotNull(respMerchant)
        assertEquals("GREEN", respMerchant?.riskLevel)
        assertEquals(false, respMerchant?.mlApplicable)
        assertNull(respMerchant?.mlProbability)
    }

    @Test
    fun `3 RiskLevel enum maps GREEN AMBER RED correctly with fallback to AMBER`() {
        assertEquals(RiskLevel.GREEN, RiskLevel.fromRaw("GREEN"))
        assertEquals(RiskLevel.GREEN, RiskLevel.fromRaw("green"))
        assertEquals(RiskLevel.AMBER, RiskLevel.fromRaw("AMBER"))
        assertEquals(RiskLevel.RED, RiskLevel.fromRaw("RED"))
        assertEquals(RiskLevel.AMBER, RiskLevel.fromRaw("UNKNOWN_STATUS"))
        assertEquals(RiskLevel.AMBER, RiskLevel.fromRaw(null))
    }

    @Test
    fun `4 pressure flag enum codes map accurately for request payloads`() {
        assertEquals("URGENCY_CALL", PressureFlag.URGENCY_CALL.code)
        assertEquals("RECEIVE_PIN_TRAP", PressureFlag.RECEIVE_PIN_TRAP.code)
        assertEquals("AUTHORITY_THREAT", PressureFlag.AUTHORITY_THREAT.code)
        assertEquals("REMOTE_ACCESS_APP", PressureFlag.REMOTE_ACCESS_APP.code)
        assertEquals("UNKNOWN_COLLECT_REQUEST", PressureFlag.UNKNOWN_COLLECT_REQUEST.code)
    }

    @Test
    fun `5 UpiPaymentIntentHelper validates empty or blank upiId`() {
        var errorMsg = ""
        UpiPaymentIntentHelper.launchUpiIntent(
            context = androidx.test.core.app.ApplicationProvider.getApplicationContext(),
            upiId = "   ",
            payeeName = "Test",
            amountText = "100",
            note = "Note",
            onError = { err -> errorMsg = err }
        )
        assertTrue(errorMsg.contains("blank"))
    }
}
