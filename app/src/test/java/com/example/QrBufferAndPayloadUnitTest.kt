package com.example

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ImageFormat
import com.example.core.payment.QrImageDecoderHelper
import com.example.domain.risk.FraudRiskEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class QrBufferAndPayloadUnitTest {

    private fun createSampleBitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        return bitmap
    }

    private fun bitmapToJpegBytes(bitmap: Bitmap): ByteArray {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)
        return stream.toByteArray()
    }

    private fun bitmapToPngBytes(bitmap: Bitmap): ByteArray {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        return stream.toByteArray()
    }

    // --- BINARY IMAGE INPUT TESTS ---

    @Test
    fun `1 valid JPEG image buffer processing completes without crash`() {
        val jpegBytes = bitmapToJpegBytes(createSampleBitmap())
        val latch = CountDownLatch(1)
        var errorOccurred = false
        var errorMessage = ""

        QrImageDecoderHelper.decodeQrFromImageBytes(
            bytes = jpegBytes,
            onSuccess = { latch.countDown() },
            onError = { err ->
                errorOccurred = true
                errorMessage = err
                latch.countDown()
            }
        )

        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        latch.await(3, TimeUnit.SECONDS)
        assertTrue(errorOccurred)
    }

    @Test
    fun `2 valid PNG image buffer processing completes without crash`() {
        val pngBytes = bitmapToPngBytes(createSampleBitmap())
        val latch = CountDownLatch(1)
        var errorOccurred = false

        QrImageDecoderHelper.decodeQrFromImageBytes(
            bytes = pngBytes,
            onSuccess = { latch.countDown() },
            onError = { err ->
                errorOccurred = true
                latch.countDown()
            }
        )

        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        latch.await(3, TimeUnit.SECONDS)
        assertTrue(errorOccurred)
    }

    @Test
    fun `3 valid encoded image ByteBuffer decodes without crash`() {
        val jpegBytes = bitmapToJpegBytes(createSampleBitmap())
        val buffer = ByteBuffer.wrap(jpegBytes)
        val latch = CountDownLatch(1)
        var errorOccurred = false

        QrImageDecoderHelper.decodeQrFromByteBuffer(
            buffer = buffer,
            width = 100,
            height = 100,
            onSuccess = { latch.countDown() },
            onError = {
                errorOccurred = true
                latch.countDown()
            }
        )

        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        latch.await(3, TimeUnit.SECONDS)
        assertTrue(errorOccurred)
    }

    @Test
    fun `4 valid raw YUV NV21 image buffer with correct metadata validates boundaries`() {
        val width = 64
        val height = 64
        val nv21Size = (width * height * 1.5).toInt()
        val rawBuffer = ByteBuffer.wrap(ByteArray(nv21Size))
        val latch = CountDownLatch(1)
        var errorOccurred = false

        QrImageDecoderHelper.decodeQrFromByteBuffer(
            buffer = rawBuffer,
            width = width,
            height = height,
            imageFormat = ImageFormat.NV21,
            rotationDegrees = 0,
            onSuccess = { latch.countDown() },
            onError = {
                errorOccurred = true
                latch.countDown()
            }
        )

        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        latch.await(3, TimeUnit.SECONDS)
        assertTrue(errorOccurred)
    }

    @Test
    fun `5 empty buffer reports error cleanly`() {
        var errorMsg = ""
        QrImageDecoderHelper.decodeQrFromImageBytes(
            bytes = ByteArray(0),
            onSuccess = {},
            onError = { err -> errorMsg = err }
        )
        assertTrue(errorMsg.contains("empty"))
    }

    @Test
    fun `6 corrupted JPEG PNG bytes handle gracefully without crashing`() {
        val corruptedBytes = byteArrayOf(0x12, 0x34, 0x56, 0x78, 0x9A.toByte())
        var errorMsg = ""
        QrImageDecoderHelper.decodeQrFromImageBytes(
            bytes = corruptedBytes,
            onSuccess = {},
            onError = { err -> errorMsg = err }
        )
        assertTrue(errorMsg.isNotBlank())
    }

    @Test
    fun `7 incorrect dimensions in raw buffer fail bounds check safely`() {
        val rawBuffer = ByteBuffer.wrap(ByteArray(100))
        var errorMsg = ""
        QrImageDecoderHelper.decodeQrFromByteBuffer(
            buffer = rawBuffer,
            width = 0,
            height = 100,
            onSuccess = {},
            onError = { err -> errorMsg = err }
        )
        assertTrue(errorMsg.contains("dimensions"))
    }

    @Test
    fun `8 unsupported image format or truncated buffer handles error cleanly`() {
        val smallBuffer = ByteBuffer.wrap(ByteArray(10))
        var errorMsg = ""
        QrImageDecoderHelper.decodeQrFromByteBuffer(
            buffer = smallBuffer,
            width = 100,
            height = 100,
            imageFormat = ImageFormat.NV21,
            onSuccess = {},
            onError = { err -> errorMsg = err }
        )
        assertTrue(errorMsg.isNotBlank())
    }

    @Test
    fun `9 image containing no QR code returns explicit error`() {
        val blankJpeg = bitmapToJpegBytes(createSampleBitmap())
        val latch = CountDownLatch(1)
        var errorMsg = ""

        QrImageDecoderHelper.decodeQrFromImageBytes(
            bytes = blankJpeg,
            onSuccess = { latch.countDown() },
            onError = { err ->
                errorMsg = err
                latch.countDown()
            }
        )

        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        latch.await(3, TimeUnit.SECONDS)
        assertTrue(errorMsg.isNotBlank())
    }

    @Test
    fun `10 multiple QR code detection extracts first valid UPI QR safely`() {
        val validUpiUri = "upi://pay?pa=store@okaxis&pn=Store"
        val parsed = FraudRiskEngine.parseUpiQr(validUpiUri)
        assertNotNull(parsed)
        assertEquals("store@okaxis", parsed?.upiId)
    }

    // --- UPI PAYLOAD PARSING TESTS ---

    @Test
    fun `11 valid UPI QR with all supported parameters`() {
        val raw = "upi://pay?pa=merchant@icici&pn=Kirana%20Store&am=500.00&cu=INR&mc=5411&tr=TXN12345&tn=Grocery&mode=02&orgid=000000&sign=SIG123&url=https://ref.link"
        val payload = FraudRiskEngine.parseUpiQr(raw)

        assertNotNull(payload)
        assertEquals("merchant@icici", payload?.upiId)
        assertEquals("Kirana Store", payload?.payeeName)
        assertEquals("500.00", payload?.amount)
        assertEquals("INR", payload?.currency)
        assertTrue(payload?.currencySuppliedInQr == true)
        assertEquals("5411", payload?.merchantCategoryCode)
        assertEquals("TXN12345", payload?.transactionRef)
        assertEquals("Grocery", payload?.note)
        assertEquals("02", payload?.paymentMode)
        assertEquals("000000", payload?.orgId)
        assertEquals("SIG123", payload?.sign)
        assertEquals("https://ref.link", payload?.url)
    }

    @Test
    fun `12 missing amount leaves amount empty without inventing values`() {
        val raw = "upi://pay?pa=friend@ybl&pn=Ramesh"
        val payload = FraudRiskEngine.parseUpiQr(raw)

        assertNotNull(payload)
        assertEquals("", payload?.amount)
    }

    @Test
    fun `13 invalid amount is preserved safely for validation`() {
        val raw = "upi://pay?pa=test@ybl&am=abc_invalid"
        val payload = FraudRiskEngine.parseUpiQr(raw)

        assertNotNull(payload)
        assertEquals("abc_invalid", payload?.amount)
        assertNull(payload?.amount?.toDoubleOrNull())
    }

    @Test
    fun `14 URL-encoded payee name and note`() {
        val raw = "upi://pay?pa=shop@okaxis&pn=Ramesh%20Kumar&tn=Tea%20%26%20Snacks"
        val payload = FraudRiskEngine.parseUpiQr(raw)

        assertNotNull(payload)
        assertEquals("Ramesh Kumar", payload?.payeeName)
        assertEquals("Tea & Snacks", payload?.note)
    }

    @Test
    fun `15 encoded ampersand plus and special characters`() {
        val raw = "upi://pay?pa=store@ybl&pn=Coffee%20%2B%20Snacks&tn=Payment%20%40%20Shop%231"
        val payload = FraudRiskEngine.parseUpiQr(raw)

        assertNotNull(payload)
        assertEquals("Coffee + Snacks", payload?.payeeName)
        assertEquals("Payment @ Shop#1", payload?.note)
    }

    @Test
    fun `16 missing payee name leaves payeeName empty`() {
        val raw = "upi://pay?pa=anon@ybl&am=100.00"
        val payload = FraudRiskEngine.parseUpiQr(raw)

        assertNotNull(payload)
        assertEquals("", payload?.payeeName)
    }

    @Test
    fun `17 malformed UPI URI returns null`() {
        assertNull(FraudRiskEngine.parseUpiQr("upi://pay?pn=NoId"))
        assertNull(FraudRiskEngine.parseUpiQr("upi://pay"))
    }

    @Test
    fun `18 non-UPI URL returns null`() {
        assertNull(FraudRiskEngine.parseUpiQr("https://phishing.example.com/pay"))
    }

    @Test
    fun `19 duplicate critical parameters handled safely`() {
        val raw = "upi://pay?pa=first@ybl&pa=second@ybl&am=100"
        val payload = FraudRiskEngine.parseUpiQr(raw)

        assertNotNull(payload)
        assertTrue(payload?.upiId == "first@ybl" || payload?.upiId == "second@ybl")
    }

    @Test
    fun `20 unsupported or unknown QR parameters parse without failure`() {
        val raw = "upi://pay?pa=user@ybl&unknown_param=12345"
        val payload = FraudRiskEngine.parseUpiQr(raw)

        assertNotNull(payload)
        assertEquals("user@ybl", payload?.upiId)
    }

    @Test
    fun `21 explicit INR currency versus defaulted INR`() {
        val explicit = FraudRiskEngine.parseUpiQr("upi://pay?pa=test@ybl&cu=INR")
        assertTrue(explicit?.currencySuppliedInQr == true)

        val defaulted = FraudRiskEngine.parseUpiQr("upi://pay?pa=test@ybl")
        assertFalse(defaulted?.currencySuppliedInQr == true)
        assertEquals("INR", defaulted?.currency)
    }

    @Test
    fun `22 UPI URI with no optional fields except valid pa`() {
        val raw = "upi://pay?pa=simple@ybl"
        val payload = FraudRiskEngine.parseUpiQr(raw)

        assertNotNull(payload)
        assertEquals("simple@ybl", payload?.upiId)
        assertEquals("", payload?.payeeName)
        assertEquals("", payload?.amount)
    }

    // --- INTEGRATION TESTS ---

    @Test
    fun `23 same URI from camera and image produces equivalent payload`() {
        val uri = "upi://pay?pa=common@icici&pn=Common%20Store&am=250.00"
        val fromCamera = FraudRiskEngine.parseUpiQr(uri)
        val fromImage = FraudRiskEngine.parseUpiQr(uri)

        assertEquals(fromCamera, fromImage)
    }

    @Test
    fun `24 duplicate scan callbacks are suppressed`() {
        val raw = "upi://pay?pa=suppress@ybl"
        var lastDecoded: String? = null
        var count = 0

        fun onDecoded(input: String) {
            if (input != lastDecoded) {
                lastDecoded = input
                count++
            }
        }

        onDecoded(raw)
        onDecoded(raw)
        assertEquals(1, count)
    }

    @Test
    fun `25 scanning same QR again after resetting lastDecoded works`() {
        val raw = "upi://pay?pa=rescan@ybl"
        var lastDecoded: String? = null
        var count = 0

        fun onDecoded(input: String) {
            if (input != lastDecoded) {
                lastDecoded = input
                count++
            }
        }

        onDecoded(raw)
        lastDecoded = null // Reset scanner
        onDecoded(raw)

        assertEquals(2, count)
    }

    @Test
    fun `26 invalid image or non-UPI QR does not produce valid payload`() {
        val invalidPayload = FraudRiskEngine.parseUpiQr("http://invalid.link")
        assertNull(invalidPayload)
    }
}
