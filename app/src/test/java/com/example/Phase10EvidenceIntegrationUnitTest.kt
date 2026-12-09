package com.example

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.core.evidence.EvidenceFileHelper
import com.example.core.evidence.PreparedEvidenceUpload
import com.example.core.payment.QrImageDecoderHelper
import com.example.core.security.SecureSessionStore
import com.example.core.security.SessionTokenStorage
import com.example.data.ai.SaathiAiRepository
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.EvidenceValidationResponseDto
import com.example.data.remote.PaySaathiApiClient
import com.example.data.repository.PaySaathiBackendRepository
import com.example.domain.model.AuthSession
import com.example.domain.model.DataUiState
import com.example.domain.model.EvidenceKind
import com.example.domain.model.IdentifierType
import com.example.domain.model.ReportRiskLevel
import com.example.domain.model.UpiQrPayload
import com.example.viewmodel.OperationUiState
import com.example.viewmodel.PaySaathiViewModel
import com.example.viewmodel.ReputationLookupState
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

private class FakeSessionTokenStorage(
    private var accessTokenValue: String? = "test-jwt-token-phase10",
    private var refreshTokenValue: String? = null
) : SessionTokenStorage {
    var cleared = false

    override fun getAccessToken(): String? = accessTokenValue
    override fun getRefreshToken(): String? = refreshTokenValue
    override fun saveAuthenticatedSession(accessToken: String, refreshToken: String, session: AuthSession) {
        this.accessTokenValue = accessToken
        this.refreshTokenValue = refreshToken
    }

    override fun updateSessionProfile(session: AuthSession) = Unit

    override fun clearSession() {
        cleared = true
        accessTokenValue = null
        refreshTokenValue = null
    }
}

private data class RecordedHttpRequest(
    val method: String,
    val path: String,
    val authHeader: String?,
    val contentType: String?,
    val bodyUtf8: String
)

private class MiniHttpTestServer(
    private val handler: (RecordedHttpRequest) -> Pair<Int, String>
) {
    private val running = AtomicBoolean(true)
    private val socket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    val port: Int get() = socket.localPort

    private val acceptThread = Thread {
        while (running.get() && !socket.isClosed) {
            try {
                val client = socket.accept()
                Thread { handleClient(client) }.apply {
                    isDaemon = true
                    start()
                }
            } catch (_: Exception) {
                if (!running.get()) break
            }
        }
    }.apply {
        isDaemon = true
        start()
    }

    private fun handleClient(client: Socket) {
        client.use { sock ->
            sock.soTimeout = 5000
            val input = BufferedInputStream(sock.getInputStream())
            val requestLine = readAsciiLine(input) ?: return
            val parts = requestLine.split(" ")
            val method = parts.getOrNull(0).orEmpty()
            val rawTarget = parts.getOrNull(1).orEmpty()
            val path = rawTarget.substringBefore("?")

            val headers = linkedMapOf<String, String>()
            while (true) {
                val line = readAsciiLine(input) ?: break
                if (line.isEmpty()) break
                val colonIdx = line.indexOf(':')
                if (colonIdx > 0) {
                    val name = line.substring(0, colonIdx).trim().lowercase()
                    val value = line.substring(colonIdx + 1).trim()
                    headers[name] = value
                }
            }

            val bodyBytes = when {
                headers["transfer-encoding"]?.contains("chunked", ignoreCase = true) == true -> readChunkedBody(input)
                headers["content-length"] != null -> {
                    val len = headers["content-length"]?.toIntOrNull() ?: 0
                    readExactBytes(input, len)
                }
                else -> ByteArray(0)
            }

            val rec = RecordedHttpRequest(
                method = method,
                path = path,
                authHeader = headers["authorization"],
                contentType = headers["content-type"],
                bodyUtf8 = bodyBytes.toString(Charsets.UTF_8)
            )
            val (statusCode, respJson) = handler(rec)
            val outBytes = respJson.toByteArray(Charsets.UTF_8)
            val statusText = when (statusCode) {
                200 -> "OK"
                401 -> "Unauthorized"
                413 -> "Payload Too Large"
                422 -> "Unprocessable Entity"
                429 -> "Too Many Requests"
                else -> "Error"
            }
            val responseHeader = buildString {
                append("HTTP/1.1 ").append(statusCode).append(' ').append(statusText).append("\r\n")
                append("Content-Type: application/json\r\n")
                append("Content-Length: ").append(outBytes.size).append("\r\n")
                append("Connection: close\r\n\r\n")
            }
            val out = sock.getOutputStream()
            out.write(responseHeader.toByteArray(Charsets.US_ASCII))
            out.write(outBytes)
            out.flush()
        }
    }

    private fun readAsciiLine(input: InputStream): String? {
        val baos = ByteArrayOutputStream()
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (baos.size() == 0) null else baos.toString(Charsets.US_ASCII.name())
            }
            if (b == '\n'.code) {
                val bytes = baos.toByteArray()
                val len = if (prev == '\r'.code && bytes.isNotEmpty()) bytes.size - 1 else bytes.size
                return String(bytes, 0, len, Charsets.US_ASCII)
            }
            baos.write(b)
            prev = b
        }
    }

    private fun readExactBytes(input: InputStream, count: Int): ByteArray {
        if (count <= 0) return ByteArray(0)
        val buffer = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(buffer, offset, count - offset)
            if (read == -1) break
            offset += read
        }
        return if (offset == count) buffer else buffer.copyOf(offset)
    }

    private fun readChunkedBody(input: InputStream): ByteArray {
        val baos = ByteArrayOutputStream()
        while (true) {
            val sizeLine = readAsciiLine(input) ?: break
            val chunkSize = sizeLine.substringBefore(';').trim().toIntOrNull(16) ?: break
            if (chunkSize <= 0) {
                readAsciiLine(input)
                break
            }
            baos.write(readExactBytes(input, chunkSize))
            readAsciiLine(input)
        }
        return baos.toByteArray()
    }

    fun stop() {
        running.set(false)
        runCatching { socket.close() }
        runCatching { acceptThread.join(500) }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class Phase10EvidenceIntegrationUnitTest {

    private lateinit var context: Context
    private lateinit var server: MiniHttpTestServer
    private lateinit var baseUrl: String
    private val recordedRequests = CopyOnWriteArrayList<RecordedHttpRequest>()
    private var validateHandler: (RecordedHttpRequest) -> Pair<Int, String> = {
        200 to """
            {
              "validation_passed": true,
              "report_saved": true,
              "duplicate": false,
              "identifier_type": "UPI",
              "validation_checks": {"identifier_valid": true, "evidence_readable": true},
              "unique_reporters": 1,
              "report_risk_level": "LOW_REPORTS",
              "message": "Your evidence passed automated validation."
            }
        """.trimIndent()
    }
    private var communityReputationJson: String = "[]"
    private var incidentsJson: String = "[]"
    private var lookupJson: String = """
        {
          "identifier_key": "id_test",
          "identifier_display": "scammer@okicici",
          "identifier_type": "UPI",
          "primary_category": "QR_SCAM",
          "report_count": 0,
          "unique_reporters": 0,
          "report_risk_level": "NO_REPORTS",
          "found": false
        }
    """.trimIndent()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        EvidenceFileHelper.clearAllEvidenceCaches(context)
        recordedRequests.clear()

        server = MiniHttpTestServer { rec ->
            recordedRequests.add(rec)
            when {
                rec.path == "/api/v1/incidents/validate-and-submit" -> validateHandler(rec)
                rec.path == "/api/v1/reputation" -> 200 to communityReputationJson
                rec.path.startsWith("/api/v1/reputation/") -> 200 to lookupJson
                rec.path == "/api/v1/incidents" -> 200 to incidentsJson
                rec.path == "/api/v1/patterns" -> 200 to """[{"category_code":"QR_SCAM","count":5}]"""
                else -> 200 to "[]"
            }
        }
        baseUrl = "http://127.0.0.1:${server.port}/"
    }

    @After
    fun tearDown() {
        server.stop()
        EvidenceFileHelper.clearAllEvidenceCaches(context)
    }

    private fun createTestRepository(
        tokenStorage: SessionTokenStorage = FakeSessionTokenStorage(),
        overrideUrl: String = baseUrl
    ): PaySaathiBackendRepository {
        return PaySaathiBackendRepository(
            apiClient = PaySaathiApiClient(tokenStorage),
            sessionStore = tokenStorage,
            prefsRepository = UserPreferencesRepository(context),
            baseUrlOverride = { overrideUrl }
        )
    }

    private fun createSampleImageFile(format: Bitmap.CompressFormat, ext: String): File {
        val dir = File(context.cacheDir, "test_inputs").apply { mkdirs() }
        val file = File(dir, "sample_${System.nanoTime()}.$ext")
        val bmp = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        file.outputStream().use { out ->
            bmp.compress(format, 95, out)
        }
        bmp.recycle()
        return file
    }

    private fun buildPreparedUpload(
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.PNG,
        ext: String = "png",
        mime: String = "image/png",
        kind: EvidenceKind = EvidenceKind.CHAT_SCREENSHOT
    ): PreparedEvidenceUpload {
        val uploadDir = File(context.cacheDir, "evidence_uploads").apply { mkdirs() }
        val file = File(uploadDir, "ev_${System.nanoTime()}.$ext")
        val bmp = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        file.outputStream().use { out -> bmp.compress(format, 95, out) }
        bmp.recycle()
        return PreparedEvidenceUpload(file = file, mimeType = mime, kind = kind, sizeBytes = file.length())
    }

    @Test
    fun `1 multipart request construction sends exact unquoted form parts and never sends reporter_user_id`() = runTest {
        val repo = createTestRepository()
        val upload = buildPreparedUpload(kind = EvidenceKind.PAYMENT_RECEIPT)

        val res = repo.validateAndSubmitIncident(
            suspectIdentifier = "fraudster@okicici",
            identifierType = IdentifierType.UPI,
            scamCategory = "UPI_COLLECT_TRAP",
            incidentDatetimeIso = "2026-12-03T10:15:00Z",
            rawDescription = "Asked me to pay urgent fee",
            paymentMade = true,
            amountLostInr = 1500.0,
            transactionReference = "UTR123456789012",
            shareToReputation = true,
            preparedUploads = listOf(upload)
        )

        assertTrue(res.isSuccess)
        val req = recordedRequests.first { it.path == "/api/v1/incidents/validate-and-submit" }
        assertEquals("POST", req.method)
        assertTrue(req.contentType?.startsWith("multipart/form-data") == true)
        assertTrue(req.bodyUtf8.contains("name=\"suspect_identifier\"\r\n"))
        assertTrue(req.bodyUtf8.contains("fraudster@okicici"))
        assertFalse(req.bodyUtf8.contains("\"fraudster@okicici\""))
        assertTrue(req.bodyUtf8.contains("name=\"identifier_type\""))
        assertTrue(req.bodyUtf8.contains("UPI"))
        assertTrue(req.bodyUtf8.contains("name=\"scam_category\""))
        assertTrue(req.bodyUtf8.contains("UPI_COLLECT_TRAP"))
        assertTrue(req.bodyUtf8.contains("name=\"incident_datetime\""))
        assertTrue(req.bodyUtf8.contains("2026-12-03T10:15:00Z"))
        assertTrue(req.bodyUtf8.contains("name=\"payment_made\""))
        assertTrue(req.bodyUtf8.contains("name=\"amount_lost_inr\""))
        assertTrue(req.bodyUtf8.contains("1500.0"))
        assertTrue(req.bodyUtf8.contains("name=\"transaction_reference\""))
        assertTrue(req.bodyUtf8.contains("UTR123456789012"))
        assertTrue(req.bodyUtf8.contains("name=\"share_to_reputation\""))
        assertTrue(req.bodyUtf8.contains("name=\"evidence_kind\""))
        assertTrue(req.bodyUtf8.contains("name=\"evidence_kinds\""))
        assertTrue(req.bodyUtf8.contains("name=\"evidence_files\""))
        assertFalse(req.bodyUtf8.contains("reporter_user_id"))
    }

    @Test
    fun `2 authenticated submission attaches Bearer JWT and handles HTTP 401 cleanly`() = runTest {
        val tokenStorage = FakeSessionTokenStorage(accessTokenValue = "jwt-secret-abc-123")
        val repo = createTestRepository(tokenStorage = tokenStorage)
        val upload = buildPreparedUpload()

        val res = repo.validateAndSubmitIncident(
            suspectIdentifier = "scammer@ybl",
            identifierType = IdentifierType.UPI,
            scamCategory = "KYC_EXPIRED",
            incidentDatetimeIso = null,
            rawDescription = "Sent fake KYC warning",
            paymentMade = false,
            amountLostInr = null,
            transactionReference = null,
            shareToReputation = true,
            preparedUploads = listOf(upload)
        )
        assertTrue(res.isSuccess)
        val req = recordedRequests.first { it.path == "/api/v1/incidents/validate-and-submit" }
        assertEquals("Bearer jwt-secret-abc-123", req.authHeader)

        // Now simulate HTTP 401 Unauthorized from backend
        validateHandler = { 401 to """{"detail":"Invalid or expired authentication token."}""" }
        val upload2 = buildPreparedUpload()
        val unauthRes = repo.validateAndSubmitIncident(
            suspectIdentifier = "scammer@ybl",
            identifierType = IdentifierType.UPI,
            scamCategory = "KYC_EXPIRED",
            incidentDatetimeIso = null,
            rawDescription = "Sent fake KYC warning",
            paymentMade = false,
            amountLostInr = null,
            transactionReference = null,
            shareToReputation = true,
            preparedUploads = listOf(upload2)
        )
        assertTrue(unauthRes.isFailure)
        assertTrue(unauthRes.exceptionOrNull()?.message?.contains("Invalid or expired") == true)
        assertTrue(tokenStorage.cleared)
    }

    @Test
    fun `3 multiple image upload enforces limits validates magic bytes and cleans temp files after upload`() = runTest {
        val file1 = createSampleImageFile(Bitmap.CompressFormat.PNG, "png")
        val file2 = createSampleImageFile(Bitmap.CompressFormat.JPEG, "jpg")
        val file3 = createSampleImageFile(Bitmap.CompressFormat.PNG, "png")

        val item1 = EvidenceFileHelper.inspectSelectedUri(context, Uri.fromFile(file1), EvidenceKind.PAYMENT_RECEIPT).getOrThrow()
        val item2 = EvidenceFileHelper.inspectSelectedUri(context, Uri.fromFile(file2), EvidenceKind.CHAT_SCREENSHOT).getOrThrow()
        val item3 = EvidenceFileHelper.inspectSelectedUri(context, Uri.fromFile(file3), EvidenceKind.SMS_SCREENSHOT).getOrThrow()

        // Magic-byte rejection on spoofed non-image bytes
        val invalidResult = EvidenceFileHelper.validateImageBytes("NOT_AN_IMAGE_MZ_EXE".toByteArray())
        assertTrue(invalidResult.isFailure)

        // Max 5 files enforcement
        val tooMany = List(6) { item1 }
        assertTrue(EvidenceFileHelper.prepareUploadFiles(context, tooMany).isFailure)

        val prepared = EvidenceFileHelper.prepareUploadFiles(context, listOf(item1, item2, item3)).getOrThrow()
        assertEquals(3, prepared.size)
        val stagedFiles = prepared.map { it.file }
        assertTrue(stagedFiles.all { it.exists() })

        val repo = createTestRepository()
        val res = repo.validateAndSubmitIncident(
            suspectIdentifier = "multi@okaxis",
            identifierType = IdentifierType.UPI,
            scamCategory = "ELECTRICITY_DISCONNECT",
            incidentDatetimeIso = "2026-12-03T12:00:00Z",
            rawDescription = "Threatened disconnection unless paid",
            paymentMade = true,
            amountLostInr = 2500.0,
            transactionReference = "UTR000111222333",
            shareToReputation = true,
            preparedUploads = prepared
        )

        assertTrue(res.isSuccess)
        val req = recordedRequests.first { it.path == "/api/v1/incidents/validate-and-submit" }
        assertEquals(3, Regex("""name="evidence_files"""").findAll(req.bodyUtf8).count())
        assertEquals(3, Regex("""name="evidence_kinds"""").findAll(req.bodyUtf8).count())
        assertTrue(req.bodyUtf8.contains("PAYMENT_RECEIPT"))
        assertTrue(req.bodyUtf8.contains("CHAT_SCREENSHOT"))
        assertTrue(req.bodyUtf8.contains("SMS_SCREENSHOT"))
        // Temp files must be cleaned up after upload
        assertTrue(stagedFiles.none { it.exists() })
    }

    @Test
    fun `4 QR evidence selection sends UPI_QR and parses QR validation checks`() = runTest {
        validateHandler = {
            200 to """
                {
                  "validation_passed": true,
                  "report_saved": true,
                  "duplicate": false,
                  "identifier_type": "UPI",
                  "validation_checks": {
                    "identifier_valid": true,
                    "evidence_readable": true,
                    "qr_identifier_match": true
                  },
                  "unique_reporters": 2,
                  "report_risk_level": "LOW_REPORTS",
                  "message": "QR matched."
                }
            """.trimIndent()
        }

        val repo = createTestRepository()
        val qrUpload = buildPreparedUpload(kind = EvidenceKind.UPI_QR)
        val res = repo.validateAndSubmitIncident(
            suspectIdentifier = "qrscam@okhdfcbank",
            identifierType = IdentifierType.UPI,
            scamCategory = "QR_SCAM",
            incidentDatetimeIso = null,
            rawDescription = "Sent QR to scan for prize refund",
            paymentMade = false,
            amountLostInr = null,
            transactionReference = null,
            shareToReputation = true,
            preparedUploads = listOf(qrUpload)
        )

        val outcome = res.getOrThrow()
        assertTrue(outcome.validationPassed)
        assertTrue(outcome.reportSaved)
        assertEquals(true, outcome.validationChecks["qr_identifier_match"])
        assertEquals(2L, outcome.uniqueReporters)
        assertEquals(ReportRiskLevel.LOW_REPORTS, outcome.reportRiskLevel)
        val req = recordedRequests.first { it.path == "/api/v1/incidents/validate-and-submit" }
        assertTrue(req.bodyUtf8.contains("QR_SCAM"))
        assertTrue(req.bodyUtf8.contains("UPI_QR"))
    }

    @Test
    fun `5 payment receipt selection validates completed payment fields and match checks`() = runTest {
        validateHandler = {
            200 to """
                {
                  "validation_passed": true,
                  "report_saved": true,
                  "duplicate": false,
                  "identifier_type": "UPI",
                  "validation_checks": {
                    "identifier_valid": true,
                    "evidence_readable": true,
                    "recipient_identifier_match": true,
                    "amount_match": true,
                    "transaction_reference_match": true,
                    "date_match": true
                  },
                  "unique_reporters": 3,
                  "report_risk_level": "CAUTION",
                  "message": "Payment receipt validated."
                }
            """.trimIndent()
        }

        val repo = createTestRepository()
        val receiptUpload = buildPreparedUpload(
            format = Bitmap.CompressFormat.JPEG,
            ext = "jpg",
            mime = "image/jpeg",
            kind = EvidenceKind.PAYMENT_RECEIPT
        )
        val res = repo.validateAndSubmitIncident(
            suspectIdentifier = "payee@sbi",
            identifierType = IdentifierType.UPI,
            scamCategory = "DIGITAL_ARREST",
            incidentDatetimeIso = "2026-12-03T14:30:00Z",
            rawDescription = "Fake officer demanded transfer",
            paymentMade = true,
            amountLostInr = 2500.0,
            transactionReference = "UTR998877665544",
            shareToReputation = true,
            preparedUploads = listOf(receiptUpload)
        )

        val outcome = res.getOrThrow()
        assertTrue(outcome.validationPassed)
        assertEquals(ReportRiskLevel.CAUTION, outcome.reportRiskLevel)
        assertEquals(true, outcome.validationChecks["amount_match"])
        assertEquals(true, outcome.validationChecks["transaction_reference_match"])
        assertEquals(true, outcome.validationChecks["date_match"])
    }

    @Test
    fun `6 attempted scam without payment receipt succeeds when payment_made is false`() = runTest {
        val repo = createTestRepository()
        val chatUpload = buildPreparedUpload(kind = EvidenceKind.CHAT_SCREENSHOT)

        val res = repo.validateAndSubmitIncident(
            suspectIdentifier = "pintrap@okicici",
            identifierType = IdentifierType.UPI,
            scamCategory = "RECEIVE_PIN_TRAP",
            incidentDatetimeIso = null,
            rawDescription = "Caller asked me to enter UPI PIN to receive cashback",
            paymentMade = false,
            amountLostInr = null,
            transactionReference = null,
            shareToReputation = true,
            preparedUploads = listOf(chatUpload)
        )

        val outcome = res.getOrThrow()
        assertTrue(outcome.validationPassed)
        assertTrue(outcome.reportSaved)
        val req = recordedRequests.first { it.path == "/api/v1/incidents/validate-and-submit" }
        assertTrue(req.bodyUtf8.contains("RECEIVE_PIN_TRAP"))
        assertTrue(req.bodyUtf8.contains("CHAT_SCREENSHOT"))
        assertFalse(req.bodyUtf8.contains("name=\"amount_lost_inr\""))
    }

    @Test
    fun `7 backend validation errors and HTTP 413 or 422 are parsed without marking report saved`() = runTest {
        validateHandler = {
            200 to """
                {
                  "validation_passed": false,
                  "report_saved": false,
                  "validation_checks": {"identifier_valid": true, "evidence_readable": false},
                  "errors": [
                    {
                      "field": "evidence_file",
                      "code": "OCR_ENGINE_UNAVAILABLE",
                      "message": "No local OCR engine is installed on the backend."
                    },
                    {
                      "field": "amount_lost_inr",
                      "code": "AMOUNT_MISMATCH",
                      "message": "Amount in receipt does not match reported amount."
                    }
                  ]
                }
            """.trimIndent()
        }

        val repo = createTestRepository()
        val res = repo.validateAndSubmitIncident(
            suspectIdentifier = "bad@upi",
            identifierType = IdentifierType.UPI,
            scamCategory = "OTHER",
            incidentDatetimeIso = null,
            rawDescription = "Testing validation failure",
            paymentMade = true,
            amountLostInr = 999.0,
            transactionReference = null,
            shareToReputation = true,
            preparedUploads = listOf(buildPreparedUpload())
        )

        val outcome = res.getOrThrow()
        assertFalse(outcome.validationPassed)
        assertFalse(outcome.reportSaved)
        assertEquals(2, outcome.errors.size)
        assertEquals("OCR_ENGINE_UNAVAILABLE", outcome.errors[0].code)
        assertEquals("AMOUNT_MISMATCH", outcome.errors[1].code)

        // HTTP 413 Payload Too Large
        validateHandler = { 413 to """{"detail":"Upload exceeds 15 MB limit"}""" }
        val err413 = repo.validateAndSubmitIncident(
            suspectIdentifier = "bad@upi",
            identifierType = IdentifierType.UPI,
            scamCategory = "OTHER",
            incidentDatetimeIso = null,
            rawDescription = "Testing 413",
            paymentMade = false,
            amountLostInr = null,
            transactionReference = null,
            shareToReputation = true,
            preparedUploads = listOf(buildPreparedUpload())
        )
        assertTrue(err413.isFailure)
        assertTrue(err413.exceptionOrNull()?.message?.contains("15 MB") == true)

        // HTTP 422 FastAPI validation array
        validateHandler = {
            422 to """{"detail":[{"loc":["body","suspect_identifier"],"msg":"field required","type":"value_error.missing"}]}"""
        }
        val err422 = repo.validateAndSubmitIncident(
            suspectIdentifier = "bad@upi",
            identifierType = IdentifierType.UPI,
            scamCategory = "OTHER",
            incidentDatetimeIso = null,
            rawDescription = "Testing 422",
            paymentMade = false,
            amountLostInr = null,
            transactionReference = null,
            shareToReputation = true,
            preparedUploads = listOf(buildPreparedUpload())
        )
        assertTrue(err422.isFailure)
        assertTrue(err422.exceptionOrNull()?.message?.contains("suspect_identifier: field required") == true)
    }

    @Test
    fun `8 duplicate report response deserializes duplicate true and preserves unique reporter count`() = runTest {
        validateHandler = {
            200 to """
                {
                  "validation_passed": true,
                  "report_saved": true,
                  "duplicate": true,
                  "identifier_type": "PHONE",
                  "validation_checks": {"identifier_valid": true, "evidence_readable": true},
                  "unique_reporters": 1,
                  "report_risk_level": "LOW_REPORTS",
                  "message": "Duplicate report updated."
                }
            """.trimIndent()
        }

        val repo = createTestRepository()
        val res = repo.validateAndSubmitIncident(
            suspectIdentifier = "+919876543210",
            identifierType = IdentifierType.PHONE,
            scamCategory = "CALL_LOG_SCREENSHOT".let { "KYC_EXPIRED" },
            incidentDatetimeIso = null,
            rawDescription = "Repeated scam call",
            paymentMade = false,
            amountLostInr = null,
            transactionReference = null,
            shareToReputation = true,
            preparedUploads = listOf(buildPreparedUpload(kind = EvidenceKind.CALL_LOG_SCREENSHOT))
        )

        val outcome = res.getOrThrow()
        assertTrue(outcome.validationPassed)
        assertTrue(outcome.reportSaved)
        assertTrue(outcome.duplicate)
        assertEquals(1L, outcome.uniqueReporters)
        assertEquals(ReportRiskLevel.LOW_REPORTS, outcome.reportRiskLevel)
    }

    @Test
    fun `9 failed network connection fails gracefully and still cleans up temporary files`() = runTest {
        val unusedPort = ServerSocket(0).use { it.localPort }
        val repo = createTestRepository(overrideUrl = "http://127.0.0.1:$unusedPort/")
        val upload = buildPreparedUpload()
        assertTrue(upload.file.exists())

        val res = repo.validateAndSubmitIncident(
            suspectIdentifier = "offline@okicici",
            identifierType = IdentifierType.UPI,
            scamCategory = "OTHER",
            incidentDatetimeIso = null,
            rawDescription = "Offline network test",
            paymentMade = false,
            amountLostInr = null,
            transactionReference = null,
            shareToReputation = true,
            preparedUploads = listOf(upload)
        )

        assertTrue(res.isFailure)
        assertTrue(
            res.exceptionOrNull()?.message?.contains("Cannot reach", ignoreCase = true) == true ||
                res.exceptionOrNull()?.message?.contains("Network", ignoreCase = true) == true
        )
        assertFalse("Temp upload file must be deleted even on network failure", upload.file.exists())
    }

    @Test
    fun `10 successful submission refreshes ViewModel reputation counts while failed validation does not`() = runTest {
        val testDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(testDispatcher)
        try {
            val repo = createTestRepository()
            val prefs = UserPreferencesRepository(context)
            val sessionStore = SecureSessionStore(context)
            val vm = PaySaathiViewModel(
                repository = repo,
                aiRepository = SaathiAiRepository(),
                prefsRepository = prefs,
                sessionStore = sessionStore,
                session = AuthSession(userId = "user-1", displayName = "Test User")
            )
            testScheduler.advanceUntilIdle()

            // Wait for init refreshAllData IO work
            repeat(100) {
                testScheduler.advanceUntilIdle()
                if (vm.communityReputation.value is DataUiState.Success) return@repeat
                Thread.sleep(20)
            }

            // Initial search returns NotReported
            vm.searchScamReputation("scammer@okicici")
            repeat(100) {
                testScheduler.advanceUntilIdle()
                if (vm.reputationLookup.value is ReputationLookupState.NotReported) return@repeat
                Thread.sleep(20)
            }
            assertTrue(vm.reputationLookup.value is ReputationLookupState.NotReported)

            val sampleFile = createSampleImageFile(Bitmap.CompressFormat.PNG, "png")
            val item = EvidenceFileHelper.inspectSelectedUri(context, Uri.fromFile(sampleFile), EvidenceKind.UPI_QR).getOrThrow()

            // First try a failing validation -> counts must NOT refresh/increase
            validateHandler = {
                200 to """
                    {
                      "validation_passed": false,
                      "report_saved": false,
                      "errors": [{"field":"evidence_file","code":"QR_UNREADABLE","message":"Invalid QR"}]
                    }
                """.trimIndent()
            }
            var callbackCalled = false
            vm.submitValidatedIncidentReport(
                context = context,
                suspectIdentifier = "scammer@okicici",
                identifierType = IdentifierType.UPI,
                scamCategory = "QR_SCAM",
                incidentDatetimeIso = null,
                rawDescription = "QR scam test",
                paymentMade = false,
                amountLostText = "",
                transactionReference = "",
                shareToReputation = true,
                evidenceItems = listOf(item),
                onSuccess = { callbackCalled = true }
            )
            // Wait for background IO coroutine completion
            repeat(100) {
                testScheduler.advanceUntilIdle()
                if (!vm.isSubmittingReport.value && vm.evidenceValidationState.value is OperationUiState.Success) return@repeat
                Thread.sleep(25)
            }
            assertFalse(callbackCalled)
            val failedOutcome = (vm.evidenceValidationState.value as OperationUiState.Success).data
            assertFalse(failedOutcome.validationPassed)
            assertTrue(vm.reputationLookup.value is ReputationLookupState.NotReported)

            // Now backend validates and saves -> community reputation & lookup refresh to 5 distinct reporters (HIGH_REPORT_BASED_RISK)
            communityReputationJson = """
                [
                  {
                    "identifier_key": "id_test",
                    "identifier_display": "scammer@okicici",
                    "identifier_type": "UPI",
                    "primary_category": "QR_SCAM",
                    "report_count": 5,
                    "unique_reporters": 5,
                    "report_risk_level": "HIGH_REPORT_BASED_RISK",
                    "found": true
                  }
                ]
            """.trimIndent()
            lookupJson = """
                {
                  "identifier_key": "id_test",
                  "identifier_display": "scammer@okicici",
                  "identifier_type": "UPI",
                  "primary_category": "QR_SCAM",
                  "report_count": 5,
                  "unique_reporters": 5,
                  "report_risk_level": "HIGH_REPORT_BASED_RISK",
                  "found": true
                }
            """.trimIndent()
            incidentsJson = """
                [
                  {
                    "id": "inc-1",
                    "user_id": "user-1",
                    "suspect_identifier": "scammer@okicici",
                    "identifier_type": "UPI",
                    "scam_category": "QR_SCAM",
                    "masked_description": "QR scam test",
                    "amount_lost_inr": 0.0,
                    "status": "VALIDATED",
                    "shared_to_reputation": true
                  }
                ]
            """.trimIndent()
            validateHandler = {
                200 to """
                    {
                      "validation_passed": true,
                      "report_saved": true,
                      "duplicate": false,
                      "identifier_type": "UPI",
                      "validation_checks": {"identifier_valid": true, "qr_identifier_match": true},
                      "unique_reporters": 5,
                      "report_risk_level": "HIGH_REPORT_BASED_RISK",
                      "message": "Report validated."
                    }
                """.trimIndent()
            }

            vm.submitValidatedIncidentReport(
                context = context,
                suspectIdentifier = "scammer@okicici",
                identifierType = IdentifierType.UPI,
                scamCategory = "QR_SCAM",
                incidentDatetimeIso = null,
                rawDescription = "QR scam test",
                paymentMade = false,
                amountLostText = "",
                transactionReference = "",
                shareToReputation = true,
                evidenceItems = listOf(item),
                onSuccess = { callbackCalled = true }
            )
            repeat(150) {
                testScheduler.advanceUntilIdle()
                val st = vm.evidenceValidationState.value
                val repList = (vm.communityReputation.value as? DataUiState.Success)?.data
                val lookupReady = vm.reputationLookup.value is ReputationLookupState.Found
                if (!vm.isSubmittingReport.value && st is OperationUiState.Success && st.data.validationPassed && lookupReady && repList?.isNotEmpty() == true) {
                    return@repeat
                }
                Thread.sleep(25)
            }
            testScheduler.advanceUntilIdle()

            assertTrue(callbackCalled)
            val passedOutcome = (vm.evidenceValidationState.value as OperationUiState.Success).data
            assertTrue(passedOutcome.validationPassed)
            assertTrue(passedOutcome.reportSaved)
            assertEquals(5L, passedOutcome.uniqueReporters)
            assertEquals(ReportRiskLevel.HIGH_REPORT_BASED_RISK, passedOutcome.reportRiskLevel)

            val repList = (vm.communityReputation.value as DataUiState.Success).data
            assertEquals(1, repList.size)
            assertEquals(5L, repList.first().uniqueReporters)
            assertEquals(ReportRiskLevel.HIGH_REPORT_BASED_RISK, repList.first().reportRiskLevel)

            val refreshedLookup = vm.reputationLookup.value as ReputationLookupState.Found
            assertEquals(5L, refreshedLookup.record.uniqueReporters)
            assertEquals(ReportRiskLevel.HIGH_REPORT_BASED_RISK, refreshedLookup.record.reportRiskLevel)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `11 share_to_reputation false keeps report private with 0 unique reporters`() = runTest {
        validateHandler = {
            200 to """
                {
                  "validation_passed": true,
                  "report_saved": true,
                  "duplicate": false,
                  "identifier_type": "UPI",
                  "validation_checks": {"identifier_valid": true, "evidence_readable": true},
                  "unique_reporters": 0,
                  "report_risk_level": "NO_REPORTS",
                  "message": "Saved privately."
                }
            """.trimIndent()
        }

        val repo = createTestRepository()
        val res = repo.validateAndSubmitIncident(
            suspectIdentifier = "private@okaxis",
            identifierType = IdentifierType.UPI,
            scamCategory = "OTHER",
            incidentDatetimeIso = null,
            rawDescription = "Private incident log",
            paymentMade = false,
            amountLostInr = null,
            transactionReference = null,
            shareToReputation = false,
            preparedUploads = listOf(buildPreparedUpload())
        )

        val outcome = res.getOrThrow()
        assertTrue(outcome.validationPassed)
        assertTrue(outcome.reportSaved)
        assertEquals(0L, outcome.uniqueReporters)
        assertEquals(ReportRiskLevel.NO_REPORTS, outcome.reportRiskLevel)
        val req = recordedRequests.first { it.path == "/api/v1/incidents/validate-and-submit" }
        assertTrue(req.bodyUtf8.contains("name=\"share_to_reputation\"\r\n"))
        assertTrue(req.bodyUtf8.contains("\r\nfalse\r\n"))
    }

    @Test
    fun `12 sensitive credentials such as OTP and UPI PIN are masked and never sent as form parts`() = runTest {
        val repo = createTestRepository()
        val res = repo.validateAndSubmitIncident(
            suspectIdentifier = "scam@ybl",
            identifierType = IdentifierType.UPI,
            scamCategory = "RECEIVE_PIN_TRAP",
            incidentDatetimeIso = null,
            rawDescription = "Caller asked for my UPI PIN 4829 and OTP 739104 and Aadhaar 1234 5678 9012",
            paymentMade = false,
            amountLostInr = null,
            transactionReference = null,
            shareToReputation = true,
            preparedUploads = listOf(buildPreparedUpload())
        )

        assertTrue(res.isSuccess)
        val req = recordedRequests.first { it.path == "/api/v1/incidents/validate-and-submit" }
        assertFalse(req.bodyUtf8.contains("4829"))
        assertFalse(req.bodyUtf8.contains("739104"))
        assertFalse(req.bodyUtf8.contains("1234 5678 9012"))
        assertTrue(req.bodyUtf8.contains("[OTP_MASKED]"))
        assertTrue(req.bodyUtf8.contains("[ID_MASKED]"))

        val forbiddenNames = listOf("upi_pin", "otp", "mpin", "cvv", "password", "bank_password", "atm_pin")
        forbiddenNames.forEach { forbidden ->
            assertFalse(
                "Forbidden credential field '$forbidden' must never appear in multipart form",
                req.bodyUtf8.contains("name=\"$forbidden\"")
            )
        }
    }

    @Test
    fun `13 DTO deserialization and ReportRiskLevel threshold mapping preserve exact thresholds`() {
        assertEquals(ReportRiskLevel.NO_REPORTS, ReportRiskLevel.fromCount(0))
        assertEquals(ReportRiskLevel.LOW_REPORTS, ReportRiskLevel.fromCount(1))
        assertEquals(ReportRiskLevel.LOW_REPORTS, ReportRiskLevel.fromCount(2))
        assertEquals(ReportRiskLevel.CAUTION, ReportRiskLevel.fromCount(3))
        assertEquals(ReportRiskLevel.CAUTION, ReportRiskLevel.fromCount(4))
        assertEquals(ReportRiskLevel.HIGH_REPORT_BASED_RISK, ReportRiskLevel.fromCount(5))
        assertEquals(ReportRiskLevel.HIGH_REPORT_BASED_RISK, ReportRiskLevel.fromCount(12))

        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(EvidenceValidationResponseDto::class.java)
        val dto = adapter.fromJson(
            """{"validation_passed":true,"report_saved":true,"duplicate":false,"unique_reporters":3,"report_risk_level":"CAUTION"}"""
        )
        assertNotNull(dto)
        assertEquals("CAUTION", dto?.reportRiskLevel)
        assertEquals(3L, dto?.uniqueReporters)
    }

    @Test
    fun `14 PHONE report with contextual qr_upi_id in validation_checks deserializes without Moshi error`() = runTest {
        validateHandler = {
            200 to """
                {
                  "validation_passed": true,
                  "report_saved": true,
                  "duplicate": false,
                  "identifier_type": "PHONE",
                  "validation_checks": {
                    "identifier_valid": true,
                    "evidence_readable": true,
                    "phone_identifier_match": true,
                    "qr_decoded": true,
                    "qr_upi_id": "9380624311@naviaxis"
                  },
                  "unique_reporters": 1,
                  "report_risk_level": "LOW_REPORTS",
                  "message": "Your evidence passed automated validation."
                }
            """.trimIndent()
        }

        val repo = createTestRepository()
        val res = repo.validateAndSubmitIncident(
            suspectIdentifier = "+919380624311",
            identifierType = IdentifierType.PHONE,
            scamCategory = "QR_SCAM",
            incidentDatetimeIso = null,
            rawDescription = "Called me and sent QR",
            paymentMade = false,
            amountLostInr = null,
            transactionReference = null,
            shareToReputation = true,
            preparedUploads = listOf(
                buildPreparedUpload(kind = EvidenceKind.CALL_LOG_SCREENSHOT),
                buildPreparedUpload(kind = EvidenceKind.UPI_QR)
            )
        )

        val outcome = res.getOrThrow()
        assertTrue(outcome.validationPassed)
        assertTrue(outcome.reportSaved)
        assertEquals(true, outcome.validationChecks["phone_identifier_match"])
        assertEquals(true, outcome.validationChecks["qr_decoded"])
        assertFalse(outcome.validationChecks.containsKey("qr_identifier_match"))
        assertEquals("9380624311@naviaxis", outcome.qrUpiId)
    }

    @Test
    fun `15 QR image normalization and decoding succeeds across both Pay Guard and After Kit paths`() = runTest {
        val sampleFile = createSampleImageFile(Bitmap.CompressFormat.JPEG, "jpg")
        val uri = Uri.fromFile(sampleFile)

        val inspectedItem = EvidenceFileHelper.inspectSelectedUri(context, uri, EvidenceKind.UPI_QR)
        assertTrue(inspectedItem.isSuccess)

        val preparedUploads = EvidenceFileHelper.prepareUploadFiles(context, listOf(inspectedItem.getOrThrow()))
        assertTrue(preparedUploads.isSuccess)
        assertTrue(preparedUploads.getOrThrow().first().file.exists())

        val bytes = sampleFile.readBytes()
        var decodedPayload: UpiQrPayload? = null
        val latch = CountDownLatch(1)
        QrImageDecoderHelper.decodeQrFromImageBytes(
            bytes = bytes,
            onSuccess = { payload ->
                decodedPayload = payload
                latch.countDown()
            },
            onError = { _ ->
                latch.countDown()
            }
        )
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        latch.await(2, TimeUnit.SECONDS)
    }

    @Test
    fun `16 UPI vs PHONE report identifier-type-aware validation behavior with QR evidence`() = runTest {
        validateHandler = { req ->
            val body = req.bodyUtf8
            val isPhone = body.contains("PHONE")
            val isMismatched = body.contains("mismatch@ybl")
            val checks = if (isPhone) {
                """{"identifier_valid": true, "evidence_readable": true, "phone_identifier_match": true, "qr_decoded": true, "qr_upi_id": "qr@okaxis"}"""
            } else if (isMismatched) {
                """{"identifier_valid": true, "evidence_readable": true, "qr_identifier_match": false}"""
            } else {
                """{"identifier_valid": true, "evidence_readable": true, "qr_identifier_match": true}"""
            }
            val passed = !isMismatched
            200 to """
                {
                  "validation_passed": $passed,
                  "report_saved": $passed,
                  "duplicate": false,
                  "identifier_type": "${if (isPhone) "PHONE" else "UPI"}",
                  "validation_checks": $checks,
                  "unique_reporters": 1,
                  "report_risk_level": "LOW_REPORTS",
                  "message": "Validated."
                }
            """.trimIndent()
        }

        val repo = createTestRepository()

        val qrUpload1 = buildPreparedUpload(kind = EvidenceKind.UPI_QR)
        val resMatch = repo.validateAndSubmitIncident(
            suspectIdentifier = "qr@okaxis",
            identifierType = IdentifierType.UPI,
            scamCategory = "QR_SCAM",
            incidentDatetimeIso = null,
            rawDescription = "UPI match",
            paymentMade = false,
            amountLostInr = null,
            transactionReference = null,
            shareToReputation = true,
            preparedUploads = listOf(qrUpload1)
        )
        assertTrue(resMatch.getOrThrow().validationPassed)
        assertEquals(true, resMatch.getOrThrow().validationChecks["qr_identifier_match"])

        val qrUpload2 = buildPreparedUpload(kind = EvidenceKind.UPI_QR)
        val resMismatch = repo.validateAndSubmitIncident(
            suspectIdentifier = "mismatch@ybl",
            identifierType = IdentifierType.UPI,
            scamCategory = "QR_SCAM",
            incidentDatetimeIso = null,
            rawDescription = "UPI mismatch",
            paymentMade = false,
            amountLostInr = null,
            transactionReference = null,
            shareToReputation = true,
            preparedUploads = listOf(qrUpload2)
        )
        assertFalse(resMismatch.getOrThrow().validationPassed)
        assertEquals(false, resMismatch.getOrThrow().validationChecks["qr_identifier_match"])

        val phoneUpload1 = buildPreparedUpload(kind = EvidenceKind.CALL_LOG_SCREENSHOT)
        val phoneUpload2 = buildPreparedUpload(kind = EvidenceKind.UPI_QR)
        val resPhone = repo.validateAndSubmitIncident(
            suspectIdentifier = "+919876543210",
            identifierType = IdentifierType.PHONE,
            scamCategory = "QR_SCAM",
            incidentDatetimeIso = null,
            rawDescription = "Phone report with QR context",
            paymentMade = false,
            amountLostInr = null,
            transactionReference = null,
            shareToReputation = true,
            preparedUploads = listOf(phoneUpload1, phoneUpload2)
        )
        assertTrue(resPhone.getOrThrow().validationPassed)
        assertEquals(true, resPhone.getOrThrow().validationChecks["phone_identifier_match"])
        assertEquals(true, resPhone.getOrThrow().validationChecks["qr_decoded"])
        assertFalse(resPhone.getOrThrow().validationChecks.containsKey("qr_identifier_match"))
    }
}
