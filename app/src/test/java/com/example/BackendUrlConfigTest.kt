package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.UserAccessibilityPrefs
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.BackendUrlConfig
import com.example.data.remote.DeviceBuildInfo
import com.example.data.remote.PaySaathiApiClient
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackendUrlConfigTest {

    @Test
    fun `debug BuildConfig defines physical-device and emulator backend URLs`() {
        assertTrue(BuildConfig.DEBUG)
        assertEquals("http://172.30.211.20:8001/", BuildConfig.DEBUG_PHYSICAL_BACKEND_URL)
        assertEquals("http://10.0.2.2:8001/", BuildConfig.DEBUG_EMULATOR_BACKEND_URL)
    }

    @Test
    fun `physical Motorola device resolves to physical device 172_30_211_20 port 8001 debug URL`() {
        val motorolaDevice = DeviceBuildInfo(
            fingerprint = "motorola/cancunf_g_syspq/cancunf:15/V1TDS35H.83-20-5-17/4ce36e-ef49c7:user/release-keys",
            model = "moto g64 5G",
            manufacturer = "motorola",
            brand = "motorola",
            device = "cancunf",
            product = "cancunf_g_syspq",
            hardware = "mt6855"
        )

        assertFalse(BackendUrlConfig.isAndroidEmulator(motorolaDevice))
        assertEquals("http://172.30.211.20:8001/", BackendUrlConfig.resolveDefaultBackendUrl(motorolaDevice))
        assertEquals("http://172.30.211.20:8001/", BackendUrlConfig.resolveEffectiveBaseUrl("", motorolaDevice))
        assertEquals(
            "http://172.30.211.20:8001/",
            BackendUrlConfig.resolveEffectiveBaseUrl("http://10.0.2.2:8000/", motorolaDevice)
        )
        assertEquals(
            "https://staging.paysaathi.example/",
            BackendUrlConfig.resolveEffectiveBaseUrl("https://staging.paysaathi.example/", motorolaDevice)
        )
    }

    @Test
    fun `android emulator resolves to 10_0_2_2 port 8001 debug URL`() {
        val emulatorDevice = DeviceBuildInfo(
            fingerprint = "google/sdk_gphone64_x86_64/emu64xa:15/AE3A.240806.005/12228598:userdebug/dev-keys",
            model = "sdk_gphone64_x86_64",
            manufacturer = "Google",
            brand = "google",
            device = "emu64xa",
            product = "sdk_gphone64_x86_64",
            hardware = "ranchu"
        )

        assertTrue(BackendUrlConfig.isAndroidEmulator(emulatorDevice))
        assertEquals("http://10.0.2.2:8001/", BackendUrlConfig.resolveDefaultBackendUrl(emulatorDevice))
    }

    @Test
    fun `preferences repository defaults to physical-device debug URL and normalizes in ApiClient`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = UserPreferencesRepository(context)
        repo.setFastApiBaseUrl("")

        val prefs = repo.preferencesFlow.first()
        assertEquals("http://172.30.211.20:8001/", UserAccessibilityPrefs.DEFAULT_BACKEND_URL)
        assertEquals("http://172.30.211.20:8001/", prefs.fastApiBaseUrl)

        val apiClient = PaySaathiApiClient(
            sessionStore = com.example.core.security.SecureSessionStore(context)
        )
        assertEquals("http://172.30.211.20:8001/", apiClient.normalizeBaseUrl(prefs.fastApiBaseUrl))
    }

    @Test
    fun `release backend URL configuration uses HTTPS and never localhost`() {
        val appDir = listOf(File("."), File("app")).firstOrNull {
            File(it, "build.gradle.kts").exists() && File(it, "src/release").exists()
        } ?: error("Could not locate app module directory from ${File(".").absolutePath}")

        val gradleText = File(appDir, "build.gradle.kts").readText()
        assertTrue(gradleText.contains("RELEASE_BACKEND_URL"))
        assertTrue(gradleText.contains("https://"))

        val releaseConfig = File(
            appDir,
            "src/release/java/com/example/data/remote/BackendUrlConfig.kt"
        ).readText()
        assertTrue(releaseConfig.contains("BuildConfig.RELEASE_BACKEND_URL"))
        assertFalse(releaseConfig.contains("127.0.0.1"))
        assertFalse(releaseConfig.contains("10.0.2.2"))
        assertFalse(releaseConfig.contains("localhost"))
    }
}
