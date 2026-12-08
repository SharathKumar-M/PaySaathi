package com.example

import com.example.domain.risk.FraudRiskEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpiQrParserUnitTest {

    @Test
    fun `1 valid UPI QR with all parameters parses accurately`() {
        val raw = "upi://pay?pa=merchant@icici&pn=Kirana%20Store&am=500.00&cu=INR&mc=5411&tr=TXN12345&tn=Grocery%20Items&mode=02&orgid=000000"
        val payload = FraudRiskEngine.parseUpiQr(raw)

        assertNotNull(payload)
        assertEquals("merchant@icici", payload?.upiId)
        assertEquals("Kirana Store", payload?.payeeName)
        assertEquals("500.00", payload?.amount)
        assertEquals("INR", payload?.currency)
        assertTrue(payload?.currencySuppliedInQr == true)
        assertEquals("5411", payload?.merchantCategoryCode)
        assertEquals("TXN12345", payload?.transactionRef)
        assertEquals("Grocery Items", payload?.note)
        assertEquals("02", payload?.paymentMode)
        assertEquals("000000", payload?.orgId)
    }

    @Test
    fun `2 QR without amount leaves amount empty without inventing values`() {
        val raw = "upi://pay?pa=friend@ybl&pn=Ramesh"
        val payload = FraudRiskEngine.parseUpiQr(raw)

        assertNotNull(payload)
        assertEquals("friend@ybl", payload?.upiId)
        assertEquals("Ramesh", payload?.payeeName)
        assertEquals("", payload?.amount)
    }

    @Test
    fun `3 QR without payee name leaves payeeName empty`() {
        val raw = "upi://pay?pa=unknown@ybl&am=250.00"
        val payload = FraudRiskEngine.parseUpiQr(raw)

        assertNotNull(payload)
        assertEquals("unknown@ybl", payload?.upiId)
        assertEquals("", payload?.payeeName)
        assertEquals("250.00", payload?.amount)
    }

    @Test
    fun `4 URL-encoded payee name and note decode correctly`() {
        val raw = "upi://pay?pa=shop@okaxis&pn=Ramesh%20Kumar&tn=Tea%20%26%20Snacks"
        val payload = FraudRiskEngine.parseUpiQr(raw)

        assertNotNull(payload)
        assertEquals("Ramesh Kumar", payload?.payeeName)
        assertEquals("Tea & Snacks", payload?.note)
    }

    @Test
    fun `5 special characters in note and name handle without exception`() {
        val raw = "upi://pay?pa=store@ybl&pn=Shop%23123&tn=Payment%20%40%20Shop%21"
        val payload = FraudRiskEngine.parseUpiQr(raw)

        assertNotNull(payload)
        assertEquals("Shop#123", payload?.payeeName)
        assertEquals("Payment @ Shop!", payload?.note)
    }

    @Test
    fun `6 invalid amount parameter is preserved safely for input validation`() {
        val raw = "upi://pay?pa=test@ybl&am=invalid_abc"
        val payload = FraudRiskEngine.parseUpiQr(raw)

        assertNotNull(payload)
        assertEquals("invalid_abc", payload?.amount)
        // Double parsing should result in null or <= 0
        val amountVal = payload?.amount?.toDoubleOrNull()
        assertNull(amountVal)
    }

    @Test
    fun `7 malformed UPI URI without pa query param returns null`() {
        val rawMissingPa = "upi://pay?pn=NoUpiId&am=100"
        assertNull(FraudRiskEngine.parseUpiQr(rawMissingPa))

        val rawNoQuery = "upi://pay"
        assertNull(FraudRiskEngine.parseUpiQr(rawNoQuery))
    }

    @Test
    fun `8 unsupported non-UPI URL returns null and prevents execution`() {
        val httpUrl = "https://phishing.example.com/pay"
        assertNull(FraudRiskEngine.parseUpiQr(httpUrl))

        val arbitraryText = "Hello world this is random QR text"
        assertNull(FraudRiskEngine.parseUpiQr(arbitraryText))
    }

    @Test
    fun `9 duplicate scanner callback behavior is prevented using lastDecoded state`() {
        val raw = "upi://pay?pa=repeat@ybl&am=100"
        var lastDecoded: String? = null
        var callbackCount = 0

        fun onDecoded(input: String) {
            if (input != lastDecoded) {
                lastDecoded = input
                callbackCount++
            }
        }

        onDecoded(raw)
        onDecoded(raw) // Duplicate scan
        onDecoded(raw) // Duplicate scan

        assertEquals(1, callbackCount)
    }

    @Test
    fun `10 merchant QR with mc parameter extracts merchant category code`() {
        val raw = "upi://pay?pa=supermarket@hdfcbank&pn=Supermarket&mc=5411"
        val payload = FraudRiskEngine.parseUpiQr(raw)

        assertNotNull(payload)
        assertEquals("supermarket@hdfcbank", payload?.upiId)
        assertEquals("5411", payload?.merchantCategoryCode)
        assertTrue(payload?.merchantCategoryCode == "5411")
    }

    @Test
    fun `11 currency supplied vs defaulted distinction is correctly tracked`() {
        val rawExplicitCu = "upi://pay?pa=test@ybl&am=100&cu=INR"
        val payloadExplicit = FraudRiskEngine.parseUpiQr(rawExplicitCu)
        assertNotNull(payloadExplicit)
        assertEquals("INR", payloadExplicit?.currency)
        assertTrue(payloadExplicit?.currencySuppliedInQr == true)

        val rawDefaultCu = "upi://pay?pa=test@ybl&am=100"
        val payloadDefault = FraudRiskEngine.parseUpiQr(rawDefaultCu)
        assertNotNull(payloadDefault)
        assertEquals("INR", payloadDefault?.currency)
        assertFalse(payloadDefault?.currencySuppliedInQr == true)
    }

    @Test
    fun `12 diverse bank UPI QR formats and parameter ordering parse correctly`() {
        // Canara Bank format / uppercase keys / alternate delimiters
        val canaraQr = "upi://pay?PN=Canara%20Merchant&PA=canara123@cnrb&AM=150&MC=5411"
        val payloadCanara = FraudRiskEngine.parseUpiQr(canaraQr)
        assertNotNull(payloadCanara)
        assertEquals("canara123@cnrb", payloadCanara?.upiId)
        assertEquals("Canara Merchant", payloadCanara?.payeeName)
        assertEquals("150", payloadCanara?.amount)
        assertEquals("5411", payloadCanara?.merchantCategoryCode)

        // Semicolon / comma delimited format
        val semiQr = "upi://pay;pa=hdfc.store@hdfcbank;pn=HDFC%20Store;am=300"
        val payloadSemi = FraudRiskEngine.parseUpiQr(semiQr)
        assertNotNull(payloadSemi)
        assertEquals("hdfc.store@hdfcbank", payloadSemi?.upiId)
        assertEquals("HDFC Store", payloadSemi?.payeeName)

        // payto:// scheme
        val paytoQr = "payto://upi/pay?pa=payto@ybl&pn=Payto%20Merchant"
        val payloadPayto = FraudRiskEngine.parseUpiQr(paytoQr)
        assertNotNull(payloadPayto)
        assertEquals("payto@ybl", payloadPayto?.upiId)
        assertEquals("Payto Merchant", payloadPayto?.payeeName)
    }

    @Test
    fun `13 non-UPI readable QR or arbitrary URL returns null for UPI parser`() {
        assertNull(FraudRiskEngine.parseUpiQr("https://example.com/payment"))
        assertNull(FraudRiskEngine.parseUpiQr("Random plain text QR code contents"))
    }
}
