package com.example.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.domain.model.AuthSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import kotlin.math.ceil

data class AppLockSettings(
    val pinEnabled: Boolean = false,
    val biometricEnabled: Boolean = false
) {
    val isAnyLockEnabled: Boolean get() = pinEnabled || biometricEnabled
}

sealed interface PinVerificationResult {
    data object Success : PinVerificationResult
    data class Incorrect(val attemptsRemainingBeforeCooldown: Int) : PinVerificationResult
    data class LockedOut(val remainingSeconds: Long, val failedAttempts: Int) : PinVerificationResult
}

/**
 * Pure brute-force cooldown policy for the 4-digit PaySaathi App PIN.
 * Escalates lockouts progressively and persists timestamps so app restarts cannot bypass cooldowns.
 */
object AppPinBruteForcePolicy {
    const val FIRST_COOLDOWN_THRESHOLD = 5
    const val SECOND_COOLDOWN_THRESHOLD = 8
    const val THIRD_COOLDOWN_THRESHOLD = 10

    fun cooldownMillisForFailureCount(failedAttempts: Int): Long = when {
        failedAttempts >= THIRD_COOLDOWN_THRESHOLD -> 300_000L // 5 minutes
        failedAttempts >= SECOND_COOLDOWN_THRESHOLD -> 120_000L // 2 minutes
        failedAttempts >= FIRST_COOLDOWN_THRESHOLD -> 30_000L // 30 seconds
        else -> 0L
    }

    fun attemptsRemainingBeforeCooldown(failedAttempts: Int): Int =
        (FIRST_COOLDOWN_THRESHOLD - failedAttempts).coerceAtLeast(0)
}

interface SessionTokenStorage {
    fun getAccessToken(): String?
    fun getRefreshToken(): String?
    fun saveAuthenticatedSession(accessToken: String, refreshToken: String, session: AuthSession)
    fun updateSessionProfile(session: AuthSession)
    fun clearSession()
}

/**
 * Hardware-backed Android Keystore (AES-256-GCM) secure storage for PaySaathi JWT tokens,
 * user session metadata, and optional App Lock PIN hash with brute-force cooldown tracking.
 * Excluded from Android cloud backup & device transfer via backup_rules.xml & data_extraction_rules.xml.
 * Never stores plaintext tokens, bank credentials, UPI PINs, or banking OTPs.
 */
class SecureSessionStore(context: Context) : SessionTokenStorage {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    private val _sessionFlow = MutableStateFlow(readSessionInternal())
    val sessionFlow: StateFlow<AuthSession?> = _sessionFlow.asStateFlow()

    private val _appLockSettings = MutableStateFlow(readAppLockSettingsInternal())
    val appLockSettings: StateFlow<AppLockSettings> = _appLockSettings.asStateFlow()

    override fun getAccessToken(): String? = synchronized(lock) {
        decryptString(prefs.getString(KEY_ACCESS_TOKEN, null))
    }

    override fun getRefreshToken(): String? = synchronized(lock) {
        decryptString(prefs.getString(KEY_REFRESH_TOKEN, null))
    }

    fun getCurrentSession(): AuthSession? = _sessionFlow.value

    override fun saveAuthenticatedSession(
        accessToken: String,
        refreshToken: String,
        session: AuthSession
    ) {
        synchronized(lock) {
            val sessionJson = JSONObject().apply {
                put("userId", session.userId)
                put("phoneE164", session.phoneE164)
                put("email", session.email ?: "")
                put("countryIso", session.countryIso)
                put("displayName", session.displayName)
                put("preferredLanguage", session.preferredLanguage)
            }.toString()

            prefs.edit()
                .putString(KEY_ACCESS_TOKEN, encryptString(accessToken))
                .putString(KEY_REFRESH_TOKEN, encryptString(refreshToken))
                .putString(KEY_SESSION_JSON, encryptString(sessionJson))
                .apply()
            _sessionFlow.value = session
        }
    }

    override fun updateSessionProfile(session: AuthSession) {
        synchronized(lock) {
            val sessionJson = JSONObject().apply {
                put("userId", session.userId)
                put("phoneE164", session.phoneE164)
                put("email", session.email ?: "")
                put("countryIso", session.countryIso)
                put("displayName", session.displayName)
                put("preferredLanguage", session.preferredLanguage)
            }.toString()
            prefs.edit()
                .putString(KEY_SESSION_JSON, encryptString(sessionJson))
                .apply()
            _sessionFlow.value = session
        }
    }

    override fun clearSession() {
        synchronized(lock) {
            prefs.edit()
                .remove(KEY_ACCESS_TOKEN)
                .remove(KEY_REFRESH_TOKEN)
                .remove(KEY_SESSION_JSON)
                .remove(KEY_PIN_FAILED_ATTEMPTS)
                .remove(KEY_PIN_LOCKOUT_UNTIL_MS)
                .apply()
            _sessionFlow.value = null
        }
    }

    fun setAppPin(fourDigitPin: String) {
        require(fourDigitPin.length == 4 && fourDigitPin.all { it.isDigit() }) {
            "App lock PIN must be exactly 4 digits."
        }
        synchronized(lock) {
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val hash = pbkdf2Pin(fourDigitPin, salt)
            val payload = "${Base64.encodeToString(salt, Base64.NO_WRAP)}:${Base64.encodeToString(hash, Base64.NO_WRAP)}"
            prefs.edit()
                .putString(KEY_APP_PIN_HASH, encryptString(payload))
                .putBoolean(KEY_APP_PIN_ENABLED, true)
                .putInt(KEY_PIN_FAILED_ATTEMPTS, 0)
                .putLong(KEY_PIN_LOCKOUT_UNTIL_MS, 0L)
                .apply()
            _appLockSettings.value = readAppLockSettingsInternal()
        }
    }

    fun getRemainingPinLockoutSeconds(nowMillis: Long = System.currentTimeMillis()): Long =
        synchronized(lock) {
            val until = prefs.getLong(KEY_PIN_LOCKOUT_UNTIL_MS, 0L)
            if (until <= nowMillis) 0L else ceil((until - nowMillis) / 1000.0).toLong()
        }

    fun resetPinBruteForceState() {
        synchronized(lock) {
            prefs.edit()
                .putInt(KEY_PIN_FAILED_ATTEMPTS, 0)
                .putLong(KEY_PIN_LOCKOUT_UNTIL_MS, 0L)
                .apply()
        }
    }

    fun verifyAppPinProtected(
        candidatePin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): PinVerificationResult = synchronized(lock) {
        val lockoutUntil = prefs.getLong(KEY_PIN_LOCKOUT_UNTIL_MS, 0L)
        val priorFailures = prefs.getInt(KEY_PIN_FAILED_ATTEMPTS, 0)
        if (lockoutUntil > nowMillis) {
            val remaining = ceil((lockoutUntil - nowMillis) / 1000.0).toLong().coerceAtLeast(1L)
            return PinVerificationResult.LockedOut(
                remainingSeconds = remaining,
                failedAttempts = priorFailures
            )
        }

        if (verifyAppPinInternal(candidatePin)) {
            prefs.edit()
                .putInt(KEY_PIN_FAILED_ATTEMPTS, 0)
                .putLong(KEY_PIN_LOCKOUT_UNTIL_MS, 0L)
                .apply()
            return PinVerificationResult.Success
        }

        val updatedFailures = priorFailures + 1
        val cooldownMs = AppPinBruteForcePolicy.cooldownMillisForFailureCount(updatedFailures)
        val nextLockoutUntil = if (cooldownMs > 0L) nowMillis + cooldownMs else 0L
        prefs.edit()
            .putInt(KEY_PIN_FAILED_ATTEMPTS, updatedFailures)
            .putLong(KEY_PIN_LOCKOUT_UNTIL_MS, nextLockoutUntil)
            .apply()

        if (cooldownMs > 0L) {
            PinVerificationResult.LockedOut(
                remainingSeconds = ceil(cooldownMs / 1000.0).toLong(),
                failedAttempts = updatedFailures
            )
        } else {
            PinVerificationResult.Incorrect(
                attemptsRemainingBeforeCooldown =
                    AppPinBruteForcePolicy.attemptsRemainingBeforeCooldown(updatedFailures)
            )
        }
    }

    fun disableAppPin() {
        synchronized(lock) {
            prefs.edit()
                .remove(KEY_APP_PIN_HASH)
                .putBoolean(KEY_APP_PIN_ENABLED, false)
                .putInt(KEY_PIN_FAILED_ATTEMPTS, 0)
                .putLong(KEY_PIN_LOCKOUT_UNTIL_MS, 0L)
                .apply()
            _appLockSettings.value = readAppLockSettingsInternal()
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        synchronized(lock) {
            prefs.edit()
                .putBoolean(KEY_BIOMETRIC_ENABLED, enabled)
                .apply()
            _appLockSettings.value = readAppLockSettingsInternal()
        }
    }

    private fun verifyAppPinInternal(candidatePin: String): Boolean {
        if (candidatePin.length != 4 || !candidatePin.all { it.isDigit() }) return false
        val stored = decryptString(prefs.getString(KEY_APP_PIN_HASH, null)) ?: return false
        val parts = stored.split(":")
        if (parts.size != 2) return false
        val salt = runCatching { Base64.decode(parts[0], Base64.NO_WRAP) }.getOrNull() ?: return false
        val expected = runCatching { Base64.decode(parts[1], Base64.NO_WRAP) }.getOrNull() ?: return false
        val actual = pbkdf2Pin(candidatePin, salt)
        return MessageDigest.isEqual(actual, expected)
    }

    private fun readSessionInternal(): AuthSession? {
        val raw = decryptString(prefs.getString(KEY_SESSION_JSON, null)) ?: return null
        val access = decryptString(prefs.getString(KEY_ACCESS_TOKEN, null))
        val refresh = decryptString(prefs.getString(KEY_REFRESH_TOKEN, null))
        if (access.isNullOrBlank() || refresh.isNullOrBlank()) return null
        return runCatching {
            val json = JSONObject(raw)
            AuthSession(
                userId = json.getString("userId"),
                phoneE164 = json.optString("phoneE164", ""),
                email = json.optString("email", "").ifBlank { null },
                countryIso = json.optString("countryIso", "IN"),
                displayName = json.optString("displayName", "PaySaathi Member"),
                preferredLanguage = json.optString("preferredLanguage", "en")
            )
        }.getOrNull()
    }

    private fun readAppLockSettingsInternal(): AppLockSettings = AppLockSettings(
        pinEnabled = prefs.getBoolean(KEY_APP_PIN_ENABLED, false) &&
            !prefs.getString(KEY_APP_PIN_HASH, null).isNullOrBlank(),
        biometricEnabled = prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)
    )

    private fun pbkdf2Pin(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 80_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encryptString(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + encrypted.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decryptString(encoded: String?): String? {
        if (encoded.isNullOrBlank()) return null
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size <= GCM_IV_LENGTH) return null
            val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
            val ciphertext = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrNull()
    }

    private companion object {
        const val PREFS_NAME = "paysaathi_secure_session_v1"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "PaySaathiSessionMasterKeyV1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH = 12

        const val KEY_ACCESS_TOKEN = "enc_access_token"
        const val KEY_REFRESH_TOKEN = "enc_refresh_token"
        const val KEY_SESSION_JSON = "enc_session_json"
        const val KEY_APP_PIN_HASH = "enc_app_pin_hash"
        const val KEY_APP_PIN_ENABLED = "app_pin_enabled"
        const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        const val KEY_PIN_FAILED_ATTEMPTS = "pin_failed_attempts"
        const val KEY_PIN_LOCKOUT_UNTIL_MS = "pin_lockout_until_ms"
    }
}
