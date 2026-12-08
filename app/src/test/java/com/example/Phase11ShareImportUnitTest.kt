package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.BadParcelableException
import android.os.Bundle
import android.os.Parcel
import android.os.Parcelable
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalizedStrings
import com.example.core.security.PrivacyMasker
import com.example.core.security.SecureSessionStore
import com.example.core.security.SessionTokenStorage
import com.example.core.share.MAX_SHARED_MESSAGE_LENGTH
import com.example.core.share.SharedMessageError
import com.example.core.share.SharedMessageImportCoordinator
import com.example.core.share.SharedMessageImportHelper
import com.example.core.share.SharedMessageParseResult
import com.example.data.ai.SaathiAiRepository
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.PaySaathiApiClient
import com.example.data.repository.PaySaathiBackendRepository
import com.example.domain.model.AuthSession
import com.example.domain.model.DataUiState
import com.example.domain.model.MessageExplanationResult
import com.example.domain.model.RiskLevel
import com.example.ui.navigation.PaySaathiAppShell
import com.example.ui.screens.MessageExplainerScreen
import com.example.viewmodel.OperationUiState
import com.example.viewmodel.PaySaathiViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

private class Phase11FakeTokenStorage(
    private var accessToken: String? = "phase11-test-jwt",
    private var refreshToken: String? = null
) : SessionTokenStorage {
    override fun getAccessToken(): String? = accessToken
    override fun getRefreshToken(): String? = refreshToken
    override fun saveAuthenticatedSession(accessToken: String, refreshToken: String, session: AuthSession) {
        this.accessToken = accessToken
        this.refreshToken = refreshToken
    }

    override fun updateSessionProfile(session: AuthSession) = Unit

    override fun clearSession() {
        accessToken = null
        refreshToken = null
    }
}

private class RecordingFakeAiRepository : SaathiAiRepository() {
    val calls = CopyOnWriteArrayList<Pair<String, AppLanguage>>()

    override suspend fun explainMessage(
        rawMessage: String,
        screenshot: Bitmap?,
        language: AppLanguage
    ): Result<MessageExplanationResult> {
        calls.add(rawMessage to language)
        val masked = PrivacyMasker.maskSensitiveText(rawMessage)
        return Result.success(
            MessageExplanationResult(
                maskedExcerpt = masked.maskedText,
                sourceType = if (screenshot != null) "SCREENSHOT" else "TEXT",
                riskLevel = RiskLevel.RED,
                fraudPattern = "PHISHING_LINK",
                summary = "Suspicious link and urgency detected.",
                redFlags = listOf("Urgency", "Unknown link"),
                recommendedAction = "Do not tap any link or share your OTP.",
                maskedCount = masked.maskedCount
            )
        )
    }
}

private data class Phase11HttpCall(
    val method: String,
    val path: String,
    val bodyUtf8: String
)

private class Phase11LocalServer {
    val recordedCalls = CopyOnWriteArrayList<Phase11HttpCall>()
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
            val requestLine = readLine(input) ?: return
            val parts = requestLine.split(" ")
            val method = parts.getOrNull(0).orEmpty()
            val path = parts.getOrNull(1).orEmpty().substringBefore("?")

            val headers = linkedMapOf<String, String>()
            while (true) {
                val line = readLine(input) ?: break
                if (line.isEmpty()) break
                val idx = line.indexOf(':')
                if (idx > 0) {
                    headers[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
                }
            }
            val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
            val bodyBytes = if (contentLength > 0) readExact(input, contentLength) else ByteArray(0)
            val bodyStr = bodyBytes.toString(Charsets.UTF_8)
            recordedCalls.add(Phase11HttpCall(method, path, bodyStr))

            val jsonBody = when {
                method == "POST" && path == "/api/v1/messages" -> """
                    {
                      "id": "msg-saved-1",
                      "masked_excerpt": "masked",
                      "source_type": "TEXT",
                      "risk_level": "RED",
                      "fraud_pattern": "PHISHING_LINK",
                      "summary": "Suspicious link.",
                      "red_flags": ["Urgency"],
                      "recommended_action": "Ignore",
                      "masked_count": 1,
                      "created_at": "2026-12-04T12:00:00Z"
                    }
                """.trimIndent()
                path.startsWith("/api/v1/fraud-patterns") -> """{"items":[]}"""
                else -> "[]"
            }
            val outBytes = jsonBody.toByteArray(Charsets.UTF_8)
            val respHeader = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${outBytes.size}\r\nConnection: close\r\n\r\n"
            sock.getOutputStream().apply {
                write(respHeader.toByteArray(Charsets.US_ASCII))
                write(outBytes)
                flush()
            }
        }
    }

    private fun readLine(input: InputStream): String? {
        val baos = ByteArrayOutputStream()
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) return if (baos.size() == 0) null else baos.toString(Charsets.US_ASCII.name())
            if (b == '\n'.code) {
                val bytes = baos.toByteArray()
                val len = if (prev == '\r'.code && bytes.isNotEmpty()) bytes.size - 1 else bytes.size
                return String(bytes, 0, len, Charsets.US_ASCII)
            }
            baos.write(b)
            prev = b
        }
    }

    private fun readExact(input: InputStream, count: Int): ByteArray {
        val buf = ByteArray(count)
        var off = 0
        while (off < count) {
            val r = input.read(buf, off, count - off)
            if (r == -1) break
            off += r
        }
        return if (off == count) buf else buf.copyOf(off)
    }

    fun stop() {
        running.set(false)
        runCatching { socket.close() }
        runCatching { acceptThread.join(500) }
    }
}

private class ThrowingParcelable : Parcelable {
    override fun describeContents(): Int = 0
    override fun writeToParcel(dest: Parcel, flags: Int) = Unit

    companion object {
        @Suppress("unused")
        @JvmField
        val CREATOR: Parcelable.Creator<ThrowingParcelable> = object : Parcelable.Creator<ThrowingParcelable> {
            override fun createFromParcel(source: Parcel): ThrowingParcelable {
                throw BadParcelableException("Simulated corrupt parcelable")
            }

            override fun newArray(size: Int): Array<ThrowingParcelable?> = arrayOfNulls(size)
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase11ShareImportUnitTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var server: Phase11LocalServer
    private lateinit var fakeAi: RecordingFakeAiRepository
    private lateinit var prefsRepository: UserPreferencesRepository
    private lateinit var sessionStore: SecureSessionStore
    private lateinit var backendRepository: PaySaathiBackendRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        server = Phase11LocalServer()
        fakeAi = RecordingFakeAiRepository()
        prefsRepository = UserPreferencesRepository(context)
        runBlocking {
            prefsRepository.setFastApiBaseUrl("http://127.0.0.1:${server.port}/")
            prefsRepository.setLanguage(AppLanguage.ENGLISH)
        }
        sessionStore = SecureSessionStore(context)
        backendRepository = PaySaathiBackendRepository(
            apiClient = PaySaathiApiClient(Phase11FakeTokenStorage()),
            sessionStore = sessionStore,
            prefsRepository = prefsRepository
        )
    }

    @After
    fun tearDown() {
        server.stop()
    }

    private fun createViewModel(): PaySaathiViewModel {
        return PaySaathiViewModel(
            repository = backendRepository,
            aiRepository = fakeAi,
            prefsRepository = prefsRepository,
            sessionStore = sessionStore,
            session = AuthSession(userId = "user-phase11", displayName = "Ramesh")
        )
    }

    private fun createShareIntent(
        text: String? = "Dear customer, your KYC is expired. Share OTP 482910.",
        mimeType: String? = "text/plain",
        action: String? = Intent.ACTION_SEND,
        includeExtraKey: Boolean = true
    ): Intent {
        return Intent(action).apply {
            type = mimeType
            if (includeExtraKey) {
                putExtra(Intent.EXTRA_TEXT, text)
            }
        }
    }

    // 1. ACTION_SEND text/plain reception
    @Test
    fun `1 ACTION_SEND text plain including charset parameter is accepted`() {
        val intent = createShareIntent(
            text = "Electricity bill due tonight. Click http://pay-now.example",
            mimeType = "TEXT/PLAIN; charset=utf-8"
        )
        val result = SharedMessageImportHelper.parseShareIntent(intent)
        assertTrue(result is SharedMessageParseResult.Imported)
        assertEquals(
            "Electricity bill due tonight. Click http://pay-now.example",
            (result as SharedMessageParseResult.Imported).text
        )
    }

    // 2. EXTRA_TEXT extraction, null byte stripping, trimming, HTML treated as plain text
    @Test
    fun `2 EXTRA_TEXT extraction strips null bytes trims whitespace and keeps HTML as plain text`() {
        val intent = createShareIntent(
            text = "  \u0000<b>Urgent</b> <script>alert(1)</script> Pay via link\u0000  \n"
        )
        val result = SharedMessageImportHelper.parseShareIntent(intent)
        assertTrue(result is SharedMessageParseResult.Imported)
        assertEquals(
            "<b>Urgent</b> <script>alert(1)</script> Pay via link",
            (result as SharedMessageParseResult.Imported).text
        )
    }

    // 3. Empty message rejection
    @Test
    fun `3 empty or whitespace only shared message is rejected safely`() {
        val whitespaceIntent = createShareIntent(text = "  \u0000\n\t  ")
        val result = SharedMessageImportHelper.parseShareIntent(whitespaceIntent)
        assertEquals(SharedMessageParseResult.Rejected(SharedMessageError.EMPTY_MESSAGE), result)
    }

    // 4. Null / missing EXTRA_TEXT and malformed extras handling
    @Test
    fun `4 missing or null EXTRA_TEXT and malformed parcelable extras are rejected without crashing`() {
        val missingExtra = createShareIntent(includeExtraKey = false)
        assertEquals(
            SharedMessageParseResult.Rejected(SharedMessageError.MISSING_EXTRA_TEXT),
            SharedMessageImportHelper.parseShareIntent(missingExtra)
        )

        val nullExtra = createShareIntent(text = null, includeExtraKey = true)
        assertEquals(
            SharedMessageParseResult.Rejected(SharedMessageError.MISSING_EXTRA_TEXT),
            SharedMessageImportHelper.parseShareIntent(nullExtra)
        )

        val controlCharExtra = createShareIntent(text = "Bad\u0007bell\u0002content")
        assertEquals(
            SharedMessageParseResult.Rejected(SharedMessageError.MALFORMED_CONTENT),
            SharedMessageImportHelper.parseShareIntent(controlCharExtra)
        )

        val badParcel = Parcel.obtain()
        val corruptIntent = try {
            val bundle = Bundle()
            bundle.putParcelable(Intent.EXTRA_TEXT, ThrowingParcelable())
            bundle.writeToParcel(badParcel, 0)
            badParcel.setDataPosition(0)
            val unparceledBundle = Bundle.CREATOR.createFromParcel(badParcel)
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                replaceExtras(unparceledBundle)
            }
        } finally {
            badParcel.recycle()
        }
        assertEquals(
            SharedMessageParseResult.Rejected(SharedMessageError.MALFORMED_CONTENT),
            SharedMessageImportHelper.parseShareIntent(corruptIntent)
        )
    }

    // 5. Oversized message (> 10,000 chars) rejection
    @Test
    fun `5 oversized message over 10000 chars is rejected while 10000 chars succeeds`() {
        val exactlyMax = "a".repeat(MAX_SHARED_MESSAGE_LENGTH)
        val okResult = SharedMessageImportHelper.parseShareIntent(createShareIntent(text = exactlyMax))
        assertTrue(okResult is SharedMessageParseResult.Imported)

        val oversized = "a".repeat(MAX_SHARED_MESSAGE_LENGTH + 1)
        val errResult = SharedMessageImportHelper.parseShareIntent(createShareIntent(text = oversized))
        assertEquals(SharedMessageParseResult.Rejected(SharedMessageError.OVERSIZED_MESSAGE), errResult)
    }

    // 6. Unsupported MIME type rejection
    @Test
    fun `6 unsupported MIME types are rejected`() {
        listOf("image/png", "*/*", "text/html", null).forEach { mime ->
            val intent = createShareIntent(text = "hello", mimeType = mime)
            assertEquals(
                "Expected rejection for MIME $mime",
                SharedMessageParseResult.Rejected(SharedMessageError.UNSUPPORTED_MIME_TYPE),
                SharedMessageImportHelper.parseShareIntent(intent)
            )
        }
    }

    // 7 & 8. Navigation to MessageExplainerScreen + populating input + badge
    @Test
    fun `7 and 8 share outcome navigates to MessageExplainerScreen populates text and displays badge`() {
        val vm = createViewModel()
        val coordinator = SharedMessageImportCoordinator()
        val sms = "SBI Alert: Your KYC is suspended. Call 9876543210 immediately."
        coordinator.handleIncomingIntent(createShareIntent(text = sms))

        composeRule.setContent {
            PaySaathiAppShell(
                viewModel = vm,
                shareCoordinator = coordinator,
                onSignedOut = {}
            )
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("explainer_lazy_list").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("explainer_lazy_list")
            .performScrollToNode(hasTestTag("imported_from_messages_badge"))
        composeRule.onNodeWithTag("imported_from_messages_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("explainer_lazy_list")
            .performScrollToNode(hasTestTag("explainer_text_input"))
        composeRule.onNodeWithTag("explainer_text_input").assertTextContains(sms)
        assertNull("Pending share outcome must be consumed after delivery", coordinator.pendingOutcome.value)
    }

    // 9. Editing and clearing imported message
    @Test
    fun `9 user can edit and clear imported message on MessageExplainerScreen`() {
        val vm = createViewModel()
        val importedSms = "Imported SMS: Verify PAN ABCDE1234F today."
        vm.applyImportedMessage(importedSms)

        composeRule.setContent {
            val draft by vm.explainerDraft.collectAsStateWithLifecycle()
            val strings = LocalizedStrings.get(AppLanguage.ENGLISH)
            MessageExplainerScreen(
                strings = strings,
                explainerState = OperationUiState.Idle,
                historyState = DataUiState.Success(emptyList()),
                isSpeaking = false,
                draftText = draft.text,
                isImportedFromMessages = draft.isImportedFromMessages,
                shareError = draft.shareError,
                onTextChange = vm::updateExplainerText,
                onClearText = vm::clearExplainerText,
                onDismissShareError = vm::dismissShareImportError,
                onAnalyze = { _, _, _ -> },
                onReset = vm::resetMessageExplainer,
                onSpeak = {},
                onStopSpeak = {}
            )
        }

        composeRule.onNodeWithTag("explainer_lazy_list")
            .performScrollToNode(hasTestTag("explainer_text_input"))
        composeRule.onNodeWithTag("explainer_text_input").performTextReplacement("Edited scam text")
        composeRule.waitForIdle()
        assertEquals("Edited scam text", vm.explainerDraft.value.text)

        composeRule.onNodeWithTag("explainer_lazy_list")
            .performScrollToNode(hasTestTag("explainer_clear_text_button"))
        composeRule.onNodeWithTag("explainer_clear_text_button").performClick()
        composeRule.waitForIdle()
        assertEquals("", vm.explainerDraft.value.text)
        assertFalse(vm.explainerDraft.value.isImportedFromMessages)
    }

    // 10. Duplicate intent not importing twice
    @Test
    fun `10 duplicate intent delivery does not import the same share twice`() {
        val coordinator = SharedMessageImportCoordinator()
        val intent1 = createShareIntent(text = "Same scam SMS text")
        coordinator.handleIncomingIntent(intent1)
        val firstOutcome = coordinator.pendingOutcome.value
        assertNotNull(firstOutcome)
        coordinator.consumeOutcome(firstOutcome!!.id)
        assertNull(coordinator.pendingOutcome.value)

        // Same Intent instance delivered again
        coordinator.handleIncomingIntent(intent1)
        assertNull(coordinator.pendingOutcome.value)

        // New Intent instance with identical payload delivered back-to-back
        val duplicateIntent = createShareIntent(text = "Same scam SMS text")
        coordinator.handleIncomingIntent(duplicateIntent)
        assertNull(coordinator.pendingOutcome.value)
    }

    // 11. Receiving a new share while app is already running (onNewIntent + setIntent)
    @Test
    fun `11 onNewIntent updates activity intent and imports new SMS while app is running`() {
        val launchIntent = Intent(Intent.ACTION_MAIN)
        val controller = Robolectric.buildActivity(MainActivity::class.java, launchIntent).create().start().resume()
        val activity = controller.get()

        assertNull(activity.shareCoordinator.pendingOutcome.value)

        val newSms = "New share: You won Rs 50,000 lottery. Enter UPI PIN to claim."
        val shareIntent = createShareIntent(text = newSms)
        controller.newIntent(shareIntent)

        assertEquals(shareIntent, activity.intent)
        val outcome = activity.shareCoordinator.pendingOutcome.value
        assertNotNull(outcome)
        assertEquals(SharedMessageParseResult.Imported(newSms), outcome?.result)
    }

    // 12. Cold-start intent delivery (and buffering before auth/unlock)
    @Test
    fun `12 cold start ACTION_SEND buffers share intent across MainActivity creation until consumed`() {
        val coldSms = "Cold start SMS: Account blocked, update KYC now."
        val coldIntent = createShareIntent(text = coldSms)

        val controller = Robolectric.buildActivity(MainActivity::class.java, coldIntent).create()
        val activity = controller.get()

        val outcome = activity.shareCoordinator.pendingOutcome.value
        assertNotNull(outcome)
        assertEquals(SharedMessageParseResult.Imported(coldSms), outcome?.result)

        // Simulates user unlocking / signing in later and shell consuming the buffered outcome
        val vm = createViewModel()
        composeRule.setContent {
            PaySaathiAppShell(
                viewModel = vm,
                shareCoordinator = activity.shareCoordinator,
                onSignedOut = {}
            )
        }
        composeRule.waitUntil(5_000) {
            vm.explainerDraft.value.text == coldSms
        }
        assertTrue(vm.explainerDraft.value.isImportedFromMessages)
        assertNull(activity.shareCoordinator.pendingOutcome.value)
    }

    // 13. Activity recreation & Compose recomposition not duplicating imported content
    @Test
    fun `13 activity recreation and Compose recomposition do not reimport or overwrite edited text`() {
        val initialSms = "Initial shared SMS"
        val coldIntent = createShareIntent(text = initialSms)
        val controller = Robolectric.buildActivity(MainActivity::class.java, coldIntent).create().start().resume()
        val activity = controller.get()

        val firstOutcome = activity.shareCoordinator.pendingOutcome.value
        assertNotNull(firstOutcome)
        activity.shareCoordinator.consumeOutcome(firstOutcome!!.id)

        // Recreate activity (configuration change) — savedInstanceState != null must NOT re-import launch intent
        controller.recreate()
        val recreatedActivity = controller.get()
        assertNull(recreatedActivity.shareCoordinator.pendingOutcome.value)

        // History flag also ignored on fresh launch
        val historyIntent = createShareIntent(text = initialSms).apply {
            addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)
        }
        assertEquals(
            SharedMessageParseResult.NotAShareIntent,
            SharedMessageImportHelper.parseShareIntent(historyIntent)
        )

        // Compose recomposition does not overwrite user-edited draft text
        val vm = createViewModel()
        vm.applyImportedMessage(initialSms)
        vm.updateExplainerText("User edited version")
        composeRule.setContent {
            PaySaathiAppShell(
                viewModel = vm,
                shareCoordinator = recreatedActivity.shareCoordinator,
                onSignedOut = {}
            )
        }
        composeRule.waitForIdle()
        assertEquals("User edited version", vm.explainerDraft.value.text)
    }

    // 14. Manifest inspection: ACTION_SEND text/plain present AND zero SMS permissions
    @Test
    fun `14 manifest declares ACTION_SEND text plain on MainActivity and zero SMS permissions`() {
        val pm = context.packageManager
        val packageInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val permissions = packageInfo.requestedPermissions?.toSet().orEmpty()

        assertFalse("READ_SMS must never be declared", permissions.contains("android.permission.READ_SMS"))
        assertFalse("RECEIVE_SMS must never be declared", permissions.contains("android.permission.RECEIVE_SMS"))
        assertFalse("RECEIVE_MMS must never be declared", permissions.contains("android.permission.RECEIVE_MMS"))
        assertFalse("SEND_SMS must never be declared", permissions.contains("android.permission.SEND_SMS"))

        val sendProbe = Intent(Intent.ACTION_SEND).apply {
            setPackage(context.packageName)
            type = "text/plain"
        }
        @Suppress("DEPRECATION")
        val resolved = pm.queryIntentActivities(sendProbe, PackageManager.MATCH_DEFAULT_ONLY)
        assertTrue(
            "MainActivity must resolve ACTION_SEND text/plain",
            resolved.any { it.activityInfo.name == MainActivity::class.java.name }
        )
    }

    // 15. Explicit user action required before AI analysis + PrivacyMasker applied
    @Test
    fun `15 importing SMS never auto-runs AI or backend save until user taps Analyse Message Safety`() {
        val sensitiveSms = "Dear user, OTP is 492817 for account 12345678901234 and UPI PIN 4455. Click http://scam.test"
        val vm = createViewModel()
        val coordinator = SharedMessageImportCoordinator()
        coordinator.handleIncomingIntent(createShareIntent(text = sensitiveSms))

        composeRule.setContent {
            PaySaathiAppShell(
                viewModel = vm,
                shareCoordinator = coordinator,
                onSignedOut = {}
            )
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("explainer_lazy_list").fetchSemanticsNodes().isNotEmpty()
        }

        // Before tapping Analyse: zero AI calls and zero /api/v1/messages saves
        assertEquals(0, fakeAi.calls.size)
        assertFalse(server.recordedCalls.any { it.method == "POST" && it.path == "/api/v1/messages" })

        // Verify PrivacyMasker masks sensitive tokens cleanly
        val maskedPreview = PrivacyMasker.maskSensitiveText(sensitiveSms)
        assertFalse(maskedPreview.maskedText.contains("492817"))
        assertFalse(maskedPreview.maskedText.contains("12345678901234"))
        assertFalse(maskedPreview.maskedText.contains("4455"))
        assertTrue(maskedPreview.maskedCount >= 3)

        // Tap Analyse Message Safety explicitly (scroll history heading into view so button sits squarely in viewport)
        composeRule.onNodeWithTag("explainer_lazy_list")
            .performScrollToNode(hasTestTag("explainer_history_heading"))
        composeRule.onNodeWithTag("explainer_analyze_button").assertIsDisplayed().performClick()

        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline) {
            ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
            composeRule.waitForIdle()
            if (fakeAi.calls.size == 1 &&
                server.recordedCalls.any { it.method == "POST" && it.path == "/api/v1/messages" }
            ) {
                break
            }
            Thread.sleep(25)
        }
        assertEquals(1, fakeAi.calls.size)
        assertTrue(server.recordedCalls.any { it.method == "POST" && it.path == "/api/v1/messages" })

        val savedCall = server.recordedCalls.first { it.method == "POST" && it.path == "/api/v1/messages" }
        assertFalse("Raw OTP must never be persisted to backend", savedCall.bodyUtf8.contains("492817"))
        assertFalse("Raw account number must never be persisted to backend", savedCall.bodyUtf8.contains("12345678901234"))
        assertFalse("Raw UPI PIN must never be persisted to backend", savedCall.bodyUtf8.contains("4455"))
    }

    // 16. Instruction dialog and localized share import error UI
    @Test
    fun `16 Import from Messages button opens 5 step guidance dialog and error card dismisses cleanly`() {
        val vm = createViewModel()
        val strings = LocalizedStrings.get(AppLanguage.ENGLISH)
        vm.showShareImportError(SharedMessageError.OVERSIZED_MESSAGE)

        composeRule.setContent {
            val draft by vm.explainerDraft.collectAsStateWithLifecycle()
            MessageExplainerScreen(
                strings = strings,
                explainerState = OperationUiState.Idle,
                historyState = DataUiState.Success(emptyList()),
                isSpeaking = false,
                draftText = draft.text,
                isImportedFromMessages = draft.isImportedFromMessages,
                shareError = draft.shareError,
                onTextChange = vm::updateExplainerText,
                onClearText = vm::clearExplainerText,
                onDismissShareError = vm::dismissShareImportError,
                onAnalyze = { _, _, _ -> },
                onReset = vm::resetMessageExplainer,
                onSpeak = {},
                onStopSpeak = {}
            )
        }

        composeRule.onNodeWithTag("explainer_lazy_list")
            .performScrollToNode(hasTestTag("share_import_error_card"))
        composeRule.onNodeWithTag("share_import_error_card").assertIsDisplayed()
        composeRule.onNodeWithText(strings.shareErrorOversized).assertIsDisplayed()
        composeRule.onNodeWithTag("share_import_error_dismiss").performClick()
        composeRule.waitForIdle()
        assertNull(vm.explainerDraft.value.shareError)

        composeRule.onNodeWithTag("explainer_lazy_list")
            .performScrollToNode(hasTestTag("explainer_import_messages_button"))
        composeRule.onNodeWithTag("explainer_import_messages_button").performClick()
        composeRule.onNodeWithTag("import_messages_dialog").assertIsDisplayed()
        composeRule.onNodeWithText(strings.importMessagesDialogTitle).assertIsDisplayed()
        composeRule.onNodeWithTag("import_messages_dialog_close").performClick()
    }
}
