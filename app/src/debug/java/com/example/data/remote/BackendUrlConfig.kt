package com.example.data.remote

import android.os.Build
import com.example.BuildConfig

internal data class DeviceBuildInfo(
    val fingerprint: String = Build.FINGERPRINT.orEmpty(),
    val model: String = Build.MODEL.orEmpty(),
    val manufacturer: String = Build.MANUFACTURER.orEmpty(),
    val brand: String = Build.BRAND.orEmpty(),
    val device: String = Build.DEVICE.orEmpty(),
    val product: String = Build.PRODUCT.orEmpty(),
    val hardware: String = Build.HARDWARE.orEmpty()
)

internal object BackendUrlConfig {
    const val PHYSICAL_DEVICE_URL: String = BuildConfig.DEBUG_PHYSICAL_BACKEND_URL
    const val EMULATOR_URL: String = BuildConfig.DEBUG_EMULATOR_BACKEND_URL

    fun defaultBackendUrl(): String = resolveDefaultBackendUrl(DeviceBuildInfo())

    fun resolveEffectiveBaseUrl(savedUrl: String): String =
        resolveEffectiveBaseUrl(savedUrl, DeviceBuildInfo())

    internal fun resolveDefaultBackendUrl(buildInfo: DeviceBuildInfo): String =
        if (isAndroidEmulator(buildInfo)) EMULATOR_URL else PHYSICAL_DEVICE_URL

    internal fun resolveEffectiveBaseUrl(savedUrl: String, buildInfo: DeviceBuildInfo): String {
        val trimmed = savedUrl.trim()
        if (trimmed.isBlank() || shouldMigrateLegacySavedUrl(trimmed, buildInfo)) {
            return resolveDefaultBackendUrl(buildInfo)
        }
        return trimmed
    }

    internal fun shouldMigrateLegacySavedUrl(savedUrl: String, buildInfo: DeviceBuildInfo): Boolean {
        val normalized = savedUrl.trim().trimEnd('/')
        if (normalized.isEmpty()) return false
        return !isAndroidEmulator(buildInfo) && normalized == "http://10.0.2.2:8000"
    }

    internal fun isAndroidEmulator(buildInfo: DeviceBuildInfo = DeviceBuildInfo()): Boolean {
        val fingerprint = buildInfo.fingerprint.lowercase()
        val model = buildInfo.model.lowercase()
        val manufacturer = buildInfo.manufacturer.lowercase()
        val brand = buildInfo.brand.lowercase()
        val device = buildInfo.device.lowercase()
        val product = buildInfo.product.lowercase()
        val hardware = buildInfo.hardware.lowercase()

        return fingerprint.startsWith("generic") ||
            fingerprint.startsWith("unknown") ||
            fingerprint.contains("emulator") ||
            fingerprint.contains("sdk_gphone") ||
            model.contains("google_sdk") ||
            model.contains("emulator") ||
            model.contains("android sdk built for x86") ||
            manufacturer.contains("genymotion") ||
            hardware.contains("goldfish") ||
            hardware.contains("ranchu") ||
            hardware.contains("vbox86") ||
            (brand.startsWith("generic") && device.startsWith("generic")) ||
            product == "sdk" ||
            product == "google_sdk" ||
            product == "sdk_x86" ||
            product == "vbox86p" ||
            product.contains("sdk_gphone") ||
            product.contains("emulator") ||
            product.contains("simulator")
    }
}
