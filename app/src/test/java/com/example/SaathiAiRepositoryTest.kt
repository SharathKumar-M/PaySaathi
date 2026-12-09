package com.example

import com.example.data.ai.SaathiAiRepository
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SaathiAiRepositoryTest {

    @Test
    fun `classifyAiException categorizes standard exceptions as non-firebase error`() {
        val repo = SaathiAiRepository()
        assertEquals("NON_FIREBASE_ERROR", repo.classifyAiException(RuntimeException("test")))
    }

    @Test
    fun `classifyAiException correctly identifies 429 quota exhaustion`() {
        val repo = SaathiAiRepository()
        val ex = RuntimeException("HTTP 429: Resource exhausted / quota exceeded")
        assertEquals("RESOURCE_EXHAUSTED (429)", repo.classifyAiException(ex))
    }

    @Test
    fun `classifyAiException correctly identifies 503 service unavailable and overloaded`() {
        val repo = SaathiAiRepository()
        val ex = RuntimeException("Gemini Developer API is overloaded. Please try again later.")
        assertEquals("SERVICE_UNAVAILABLE (503)", repo.classifyAiException(ex))
    }

    @Test
    fun `classifyAiException correctly identifies 403 permission denied`() {
        val repo = SaathiAiRepository()
        val ex = RuntimeException("HTTP 403: Permission denied on the service")
        assertEquals("PERMISSION_MISSING (403)", repo.classifyAiException(ex))
    }

    @Test
    fun `retryTransientAiCalls retries on transient errors up to 2 times and succeeds`() = runTest {
        val repo = SaathiAiRepository()
        var attempts = 0
        val result = repo.retryTransientAiCalls {
            attempts++
            if (attempts < 3) {
                throw RuntimeException("Gemini Developer API is overloaded (503)")
            }
            "Success"
        }
        assertEquals("Success", result)
        assertEquals(3, attempts)
    }

    @Test
    fun `retryTransientAiCalls does not retry on permanent errors like 403`() = runTest {
        val repo = SaathiAiRepository()
        var attempts = 0
        val exception = assertThrows(Exception::class.java) {
            runBlocking {
                repo.retryTransientAiCalls {
                    attempts++
                    throw RuntimeException("HTTP 403 Permission denied")
                }
            }
        }
        assertNotNull(exception)
        assertEquals(1, attempts)
    }

    @Test
    fun `retryTransientAiCalls exhausts retries after initial plus 2 retries and throws`() = runTest {
        val repo = SaathiAiRepository()
        var attempts = 0
        val exception = assertThrows(Exception::class.java) {
            runBlocking {
                repo.retryTransientAiCalls {
                    attempts++
                    throw RuntimeException("HTTP 429 Resource exhausted")
                }
            }
        }
        assertNotNull(exception)
        assertEquals(3, attempts)
    }

    @Test
    fun `sanitizeExceptionMessage removes sensitive keys and tokens`() {
        val repo = SaathiAiRepository()
        val raw = "Error with API key AIzaSyFakeKey123456789012345 and JWT eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.sig"
        val sanitized = repo.sanitizeExceptionMessage(raw)

        assertFalse(sanitized.contains("AIzaSyFakeKey123456789012345"))
        assertFalse(sanitized.contains("eyJhbGciOiJIUzI1NiJ9"))
        assertTrue(sanitized.contains("[REDACTED_KEY]"))
        assertTrue(sanitized.contains("[REDACTED_JWT]"))
    }
}
