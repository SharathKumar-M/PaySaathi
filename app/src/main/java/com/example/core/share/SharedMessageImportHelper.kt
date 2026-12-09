package com.example.core.share

import android.content.Intent
import android.os.BadParcelableException
import android.os.Bundle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.security.MessageDigest
import java.util.UUID

const val MAX_SHARED_MESSAGE_LENGTH = 10_000

enum class SharedMessageError {
    UNSUPPORTED_MIME_TYPE,
    MISSING_EXTRA_TEXT,
    EMPTY_MESSAGE,
    OVERSIZED_MESSAGE,
    MALFORMED_CONTENT
}

sealed interface SharedMessageParseResult {
    data object NotAShareIntent : SharedMessageParseResult
    data class Imported(val text: String) : SharedMessageParseResult
    data class Rejected(val error: SharedMessageError) : SharedMessageParseResult
}

data class PendingShareOutcome(
    val id: String,
    val result: SharedMessageParseResult
)

/**
 * Parses and sanitizes incoming Android ACTION_SEND (text/plain) intents
 * without ever reading the SMS inbox or logging raw message contents.
 */
object SharedMessageImportHelper {

    fun parseShareIntent(intent: Intent?): SharedMessageParseResult {
        if (intent == null) return SharedMessageParseResult.NotAShareIntent

        // Ignore intents re-delivered from Recents / system history
        if ((intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) {
            return SharedMessageParseResult.NotAShareIntent
        }

        if (intent.action != Intent.ACTION_SEND) {
            return SharedMessageParseResult.NotAShareIntent
        }

        val mimeType = safeNormalizedMimeType(intent)
            ?: return SharedMessageParseResult.Rejected(SharedMessageError.UNSUPPORTED_MIME_TYPE)

        if (mimeType == MALFORMED_MIME_SENTINEL) {
            return SharedMessageParseResult.Rejected(SharedMessageError.MALFORMED_CONTENT)
        }

        if (mimeType != "text/plain") {
            return SharedMessageParseResult.Rejected(SharedMessageError.UNSUPPORTED_MIME_TYPE)
        }

        val rawText = try {
            val extras = intent.extras
                ?: return SharedMessageParseResult.Rejected(SharedMessageError.MISSING_EXTRA_TEXT)
            if (!extras.containsKey(Intent.EXTRA_TEXT)) {
                return SharedMessageParseResult.Rejected(SharedMessageError.MISSING_EXTRA_TEXT)
            }
            @Suppress("DEPRECATION")
            val rawExtra = extras.get(Intent.EXTRA_TEXT)
                ?: return SharedMessageParseResult.Rejected(SharedMessageError.MISSING_EXTRA_TEXT)
            if (rawExtra !is CharSequence) {
                return SharedMessageParseResult.Rejected(SharedMessageError.MALFORMED_CONTENT)
            }
            rawExtra.toString()
        } catch (_: BadParcelableException) {
            return SharedMessageParseResult.Rejected(SharedMessageError.MALFORMED_CONTENT)
        } catch (_: RuntimeException) {
            return SharedMessageParseResult.Rejected(SharedMessageError.MALFORMED_CONTENT)
        }

        val withoutNullBytes = rawText.replace("\u0000", "")
        if (containsDisallowedControlChars(withoutNullBytes)) {
            return SharedMessageParseResult.Rejected(SharedMessageError.MALFORMED_CONTENT)
        }

        val cleanText = withoutNullBytes
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()

        if (cleanText.isEmpty()) {
            return SharedMessageParseResult.Rejected(SharedMessageError.EMPTY_MESSAGE)
        }

        if (cleanText.length > MAX_SHARED_MESSAGE_LENGTH) {
            return SharedMessageParseResult.Rejected(SharedMessageError.OVERSIZED_MESSAGE)
        }

        val finalText = appendRelevantSubjectIfPresent(intent, cleanText)
        return SharedMessageParseResult.Imported(finalText)
    }

    internal fun safeNormalizedMimeType(intent: Intent): String? {
        return try {
            intent.type?.substringBefore(';')?.trim()?.lowercase()
        } catch (_: RuntimeException) {
            MALFORMED_MIME_SENTINEL
        }
    }

    private fun appendRelevantSubjectIfPresent(intent: Intent, cleanText: String): String {
        return try {
            val subjectRaw = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString().orEmpty()
            val cleanSubject = subjectRaw
                .replace("\u0000", "")
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .trim()

            if (
                cleanSubject.isNotEmpty() &&
                !containsDisallowedControlChars(cleanSubject) &&
                cleanSubject.length <= MAX_SUBJECT_LENGTH &&
                !cleanText.contains(cleanSubject, ignoreCase = true) &&
                cleanSubject.length + 1 + cleanText.length <= MAX_SHARED_MESSAGE_LENGTH
            ) {
                "$cleanSubject\n$cleanText"
            } else {
                cleanText
            }
        } catch (_: RuntimeException) {
            cleanText
        }
    }

    private fun containsDisallowedControlChars(text: String): Boolean {
        return text.any { ch ->
            (ch.code < 0x20 && ch != '\t' && ch != '\n' && ch != '\r') || ch.code == 0x7F
        }
    }

    private const val MAX_SUBJECT_LENGTH = 200
    private const val MALFORMED_MIME_SENTINEL = "__malformed_mime__"
}

/**
 * Buffers one-time share outcomes across authentication, app-lock, and Compose initialization,
 * preventing duplicate imports on recomposition, rotation, or duplicate intent delivery.
 */
class SharedMessageImportCoordinator {
    private val _pendingOutcome = MutableStateFlow<PendingShareOutcome?>(null)
    val pendingOutcome: StateFlow<PendingShareOutcome?> = _pendingOutcome.asStateFlow()

    private var lastIntentIdentityHash: Int? = null
    private var lastHandledSignature: String? = null

    fun handleIncomingIntent(
        intent: Intent?,
        isActivityRecreation: Boolean = false
    ) {
        if (isActivityRecreation || intent == null) return

        val identityHash = System.identityHashCode(intent)
        if (lastIntentIdentityHash == identityHash) return

        val parsed = SharedMessageImportHelper.parseShareIntent(intent)
        if (parsed is SharedMessageParseResult.NotAShareIntent) return

        val mime = SharedMessageImportHelper.safeNormalizedMimeType(intent).orEmpty()
        val signature = when (parsed) {
            is SharedMessageParseResult.Imported ->
                "I:${intent.action}:$mime:${sha256Hex(parsed.text)}"
            is SharedMessageParseResult.Rejected ->
                "R:${intent.action}:$mime:${parsed.error.name}"
            SharedMessageParseResult.NotAShareIntent -> return
        }

        if (lastHandledSignature == signature) return

        lastIntentIdentityHash = identityHash
        lastHandledSignature = signature
        _pendingOutcome.value = PendingShareOutcome(
            id = UUID.randomUUID().toString(),
            result = parsed
        )
    }

    fun consumeOutcome(outcomeId: String) {
        _pendingOutcome.update { current ->
            if (current?.id == outcomeId) null else current
        }
    }

    fun saveState(outState: Bundle) {
        lastIntentIdentityHash?.let { outState.putInt(KEY_LAST_INTENT_HASH, it) }
        lastHandledSignature?.let { outState.putString(KEY_LAST_SIGNATURE, it) }
    }

    fun restoreState(savedInstanceState: Bundle?) {
        if (savedInstanceState == null) return
        if (savedInstanceState.containsKey(KEY_LAST_INTENT_HASH)) {
            lastIntentIdentityHash = savedInstanceState.getInt(KEY_LAST_INTENT_HASH)
        }
        lastHandledSignature = savedInstanceState.getString(KEY_LAST_SIGNATURE)
    }

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val KEY_LAST_INTENT_HASH = "paysaathi_last_share_intent_hash"
        const val KEY_LAST_SIGNATURE = "paysaathi_last_share_signature"
    }
}
