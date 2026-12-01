package com.example.core.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * AndroidX BiometricPrompt & Device Credential (Fingerprint, Face, Pattern, PIN, Password) Helper.
 * Enables native Android OS authentication for PaySaathi.
 */
object BiometricUnlockHelper {

    // Native System Authenticators: Hardware Biometrics (Fingerprint / Face) + Phone Pattern / PIN / Password
    const val SYSTEM_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    const val BIOMETRIC_ONLY_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK

    /**
     * Checks if Android System Lock (Fingerprint, Face, Pattern, PIN, or Password) is set up and available.
     */
    fun isSystemLockAvailable(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        val status = manager.canAuthenticate(SYSTEM_AUTHENTICATORS)
        return status == BiometricManager.BIOMETRIC_SUCCESS
    }

    /**
     * Checks if hardware biometrics (Fingerprint or Face) specifically are available and enrolled.
     */
    fun isBiometricAvailable(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        val status = manager.canAuthenticate(BIOMETRIC_ONLY_AUTHENTICATORS)
        return status == BiometricManager.BIOMETRIC_SUCCESS
    }

    /**
     * Launches native Android system unlock prompt (Fingerprint, Face, Phone Pattern, PIN, or Password).
     * IMPORTANT: When DEVICE_CREDENTIAL is included, Android prohibits calling setNegativeButtonText().
     */
    fun promptSystemUnlock(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        onError(errString.toString())
                    }
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onError("System authentication failed. Please try again.")
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(SYSTEM_AUTHENTICATORS)
            // DO NOT call setNegativeButtonText() when DEVICE_CREDENTIAL is included!
            .build()

        prompt.authenticate(promptInfo)
    }
}
