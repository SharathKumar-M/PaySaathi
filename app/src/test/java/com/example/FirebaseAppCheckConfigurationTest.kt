package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.core.security.configureAppCheck
import com.example.core.security.resetAppCheckInstallerForTests
import com.example.data.ai.SaathiAiRepository
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.internal.DefaultFirebaseAppCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirebaseAppCheckConfigurationTest {

    @Test
    fun `application initializes FirebaseApp with valid paysaathi projectId and debug App Check provider`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(
            "Expected PaySaathiApplication to be registered and instantiated",
            context is PaySaathiApplication
        )

        val projectId = context.getString(R.string.project_id)
        assertEquals("paysaathi-5e3b3", projectId)
        assertFalse("project_id must not contain trailing whitespace", projectId.any { it.isWhitespace() })
        assertFalse("project_id must not be a mobilesdk_app_id", projectId.startsWith("1:"))

        val firebaseApp = FirebaseApp.getInstance()
        assertEquals("paysaathi-5e3b3", firebaseApp.options.projectId)
        assertEquals("1:612065053550:android:5aee599f2382ae6977cf7f", firebaseApp.options.applicationId)

        val appCheck = FirebaseAppCheck.getInstance() as? DefaultFirebaseAppCheck
        assertNotNull("Expected DefaultFirebaseAppCheck instance", appCheck)
        val installedFactory = appCheck?.getInstalledAppCheckProviderFactory()
        assertTrue(
            "Expected DebugAppCheckProviderFactory to be installed on startup in debug builds",
            installedFactory is DebugAppCheckProviderFactory
        )
    }

    @Test
    fun `debug intent extra stores debug secret synchronously before provider creation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        resetAppCheckInstallerForTests()

        val testToken = "00000000-0000-0000-0000-000000000001"
        val intent = Intent().apply {
            putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", testToken)
        }
        configureAppCheck(context, intent)

        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val prefs = context.getSharedPreferences(
            "com.google.firebase.appcheck.debug.store.$persistenceKey",
            Context.MODE_PRIVATE
        )
        assertEquals(
            testToken,
            prefs.getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null)
        )
    }

    @Test
    fun `debug App Check dependency and source files are strictly separated from main and release`() {
        val appDir = listOf(File("."), File("app")).firstOrNull {
            File(it, "build.gradle.kts").exists() && File(it, "src/main").exists()
        } ?: error("Could not locate app module directory from ${File(".").absolutePath}")

        val gradleText = File(appDir, "build.gradle.kts").readText()
        assertTrue(
            "firebase-appcheck-debug must be configured with debugImplementation",
            gradleText.contains("debugImplementation(libs.firebase.appcheck.debug)")
        )
        assertFalse(
            "firebase-appcheck-debug must never use implementation or releaseImplementation",
            gradleText.contains("implementation(libs.firebase.appcheck.debug)") ||
                gradleText.contains("releaseImplementation(libs.firebase.appcheck.debug)")
        )
        assertTrue(
            "firebase-appcheck-recaptcha must be configured with releaseImplementation",
            gradleText.contains("releaseImplementation(libs.firebase.appcheck.recaptcha)")
        )

        val mainAndReleaseKotlinFiles = listOf("src/main", "src/release")
            .flatMap { relative ->
                File(appDir, relative)
                    .walkTopDown()
                    .filter { it.isFile && it.extension == "kt" }
                    .toList()
            }

        assertTrue("Expected Kotlin source files in main and release", mainAndReleaseKotlinFiles.isNotEmpty())
        mainAndReleaseKotlinFiles.forEach { file ->
            val content = file.readText()
            assertFalse(
                "${file.path} must not reference DebugAppCheckProviderFactory",
                content.contains("DebugAppCheckProviderFactory")
            )
            assertFalse(
                "${file.path} must not import com.google.firebase.appcheck.debug",
                content.contains("com.google.firebase.appcheck.debug")
            )
            assertFalse(
                "${file.path} must not reference FIREBASE_APPCHECK_DEBUG_TOKEN",
                content.contains("FIREBASE_APPCHECK_DEBUG_TOKEN")
            )
        }

        val releaseInstaller = File(
            appDir,
            "src/release/java/com/example/core/security/AppCheckProviderInstaller.kt"
        ).readText()
        assertTrue(
            "Release installer must configure RecaptchaAppCheckProviderFactory",
            releaseInstaller.contains("RecaptchaAppCheckProviderFactory")
        )
    }

    @Test
    fun `saathi ai repository redacts secrets from exception messages`() {
        val repo = SaathiAiRepository()
        val raw = "Failed for key AIzaSyFakeKeyValue123456789012345 with Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.sig"
        val sanitized = repo.sanitizeExceptionMessage(raw)

        assertFalse(sanitized.contains("AIzaSyFakeKeyValue123456789012345"))
        assertFalse(sanitized.contains("eyJhbGciOiJIUzI1NiJ9"))
        assertTrue(sanitized.contains("[REDACTED_KEY]"))
        assertTrue(sanitized.contains("Bearer [REDACTED]"))
    }
}
