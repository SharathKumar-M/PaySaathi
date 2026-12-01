package com.example.viewmodel

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.i18n.AppLanguage
import com.example.core.phone.CountryOption
import com.example.core.phone.InternationalPhoneHelper
import com.example.core.phone.PhoneValidationResult
import com.example.data.preferences.UserAccessibilityPrefs
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.PaySaathiBackendRepository
import com.example.domain.model.AuthSession
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

enum class PhoneAuthStep {
    PHONE_ENTRY,
    OTP_VERIFICATION
}

data class PhoneAuthUiState(
    val step: PhoneAuthStep = PhoneAuthStep.PHONE_ENTRY,
    val selectedCountry: CountryOption = InternationalPhoneHelper.findByIso("IN"),
    val phoneInput: String = "",
    val displayNameInput: String = "",
    val validation: PhoneValidationResult = PhoneValidationResult(isValid = false),
    val verificationId: String = "",
    val resendToken: PhoneAuthProvider.ForceResendingToken? = null,
    val verifiedE164: String = "",
    val maskedPhone: String = "",
    val otpCode: String = "",
    val isSendingOtp: Boolean = false,
    val isVerifyingOtp: Boolean = false,
    val isSigningInWithGoogle: Boolean = false,
    val resendSecondsRemaining: Int = 0,
    val expiresSecondsRemaining: Int = 0,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

class AuthViewModel(
    private val repository: PaySaathiBackendRepository,
    private val prefsRepository: UserPreferencesRepository
) : ViewModel() {

    val preferences: StateFlow<UserAccessibilityPrefs> = prefsRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserAccessibilityPrefs()
        )

    private val _uiState = MutableStateFlow(PhoneAuthUiState())
    val uiState: StateFlow<PhoneAuthUiState> = _uiState.asStateFlow()

    private var resendTimerJob: Job? = null
    private var expiresTimerJob: Job? = null

    val fastApiBaseUrl: String get() = preferences.value.fastApiBaseUrl

    fun selectLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefsRepository.setLanguage(language)
        }
    }

    fun saveBackendUrl(url: String) {
        viewModelScope.launch {
            prefsRepository.setFastApiBaseUrl(url)
        }
    }

    fun selectCountry(country: CountryOption) {
        _uiState.update { current ->
            val updatedValidation = InternationalPhoneHelper.validateAndFormat(current.phoneInput, country.isoCode)
            current.copy(
                selectedCountry = country,
                validation = updatedValidation
            )
        }
    }

    fun onPhoneInputChanged(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(15)
        val currentCountry = _uiState.value.selectedCountry
        val validation = InternationalPhoneHelper.validateAndFormat(digits, currentCountry.isoCode)
        _uiState.update {
            it.copy(
                phoneInput = digits,
                validation = validation,
                errorMessage = null
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun onDisplayNameChanged(name: String) {
        _uiState.update { it.copy(displayNameInput = name.take(60)) }
    }

    fun onOtpChanged(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(6)
        _uiState.update {
            it.copy(
                otpCode = digits,
                errorMessage = null
            )
        }
    }

    fun signInWithGoogle(activity: Activity?, onAuthenticated: (AuthSession) -> Unit) {
        if (activity == null) {
            _uiState.update { it.copy(errorMessage = "Activity reference lost. Please try again.") }
            return
        }
        val state = _uiState.value
        if (state.isSendingOtp || state.isVerifyingOtp || state.isSigningInWithGoogle) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSigningInWithGoogle = true, errorMessage = null, infoMessage = null) }
            try {
                val webClientId = try {
                    activity.getString(com.example.R.string.default_web_client_id)
                } catch (_: Exception) {
                    val resId = activity.resources.getIdentifier("default_web_client_id", "string", activity.packageName)
                    if (resId != 0) activity.getString(resId) else ""
                }

                if (webClientId.isBlank()) {
                    _uiState.update {
                        it.copy(
                            isSigningInWithGoogle = false,
                            errorMessage = "Google Web Client ID resource not found. Ensure google-services.json is present."
                        )
                    }
                    return@launch
                }

                val credentialManager = CredentialManager.create(activity)

                // Discover ALL Google accounts on device (do NOT restrict to previously authorized accounts)
                val allAccountsOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(webClientId)
                    .setAutoSelectEnabled(false)
                    .build()

                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(allAccountsOption)
                    .build()

                val result = credentialManager.getCredential(
                    request = request,
                    context = activity
                )

                val googleCredential = GoogleIdTokenCredential.createFrom(result.credential.data)
                val googleIdToken = googleCredential.idToken

                if (googleIdToken.isBlank()) {
                    _uiState.update {
                        it.copy(
                            isSigningInWithGoogle = false,
                            errorMessage = "Failed to retrieve Google ID token."
                        )
                    }
                    return@launch
                }

                val authCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
                val authResult = FirebaseAuth.getInstance().signInWithCredential(authCredential).await()
                val firebaseUser = authResult.user

                if (firebaseUser == null) {
                    _uiState.update {
                        it.copy(
                            isSigningInWithGoogle = false,
                            errorMessage = "Google authentication failed. Could not retrieve Firebase user."
                        )
                    }
                    return@launch
                }

                val tokenResult = firebaseUser.getIdToken(true).await()
                val firebaseIdToken = tokenResult.token

                if (firebaseIdToken.isNullOrBlank()) {
                    _uiState.update {
                        it.copy(
                            isSigningInWithGoogle = false,
                            errorMessage = "Could not retrieve Firebase ID token after Google Sign-In."
                        )
                    }
                    return@launch
                }

                val exchangeResult = repository.exchangeFirebaseToken(
                    idToken = firebaseIdToken,
                    displayName = firebaseUser.displayName ?: state.displayNameInput.trim().ifBlank { null },
                    preferredLanguage = preferences.value.language.code
                )

                exchangeResult.fold(
                    onSuccess = { session ->
                        _uiState.update { it.copy(isSigningInWithGoogle = false, errorMessage = null) }
                        onAuthenticated(session)
                    },
                    onFailure = { error ->
                        _uiState.update {
                            it.copy(
                                isSigningInWithGoogle = false,
                                errorMessage = error.localizedMessage ?: "Backend authentication exchange failed."
                            )
                        }
                    }
                )
            } catch (e: GetCredentialCancellationException) {
                // User dismissed account picker bottom sheet - reset loading state quietly
                _uiState.update { it.copy(isSigningInWithGoogle = false) }
            } catch (e: GetCredentialInterruptedException) {
                _uiState.update { it.copy(isSigningInWithGoogle = false) }
            } catch (e: NoCredentialException) {
                _uiState.update {
                    it.copy(
                        isSigningInWithGoogle = false,
                        errorMessage = "No Google accounts found or account selection was cancelled. Please check that a Google account is added in Android Settings and tap Retry."
                    )
                }
            } catch (e: GetCredentialProviderConfigurationException) {
                _uiState.update {
                    it.copy(
                        isSigningInWithGoogle = false,
                        errorMessage = "Google Play Services is not configured or needs an update on this device."
                    )
                }
            } catch (e: GetCredentialException) {
                _uiState.update {
                    it.copy(
                        isSigningInWithGoogle = false,
                        errorMessage = e.localizedMessage ?: "Google Sign-In credential request failed. Please try again."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSigningInWithGoogle = false,
                        errorMessage = e.localizedMessage ?: "An unexpected error occurred during Google Sign-In."
                    )
                }
            }
        }
    }

    fun requestOtp(activity: Activity?, onAuthenticated: (AuthSession) -> Unit) {
        if (activity == null) {
            _uiState.update { it.copy(errorMessage = "Activity reference lost. Please try again.") }
            return
        }
        val state = _uiState.value
        if (!state.validation.isValid) {
            _uiState.update { it.copy(errorMessage = state.validation.errorMessage ?: "Enter a valid phone number.") }
            return
        }

        val e164 = state.validation.e164 ?: return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSendingOtp = true,
                    errorMessage = null,
                    infoMessage = null,
                    verifiedE164 = e164,
                    maskedPhone = maskPhone(e164)
                )
            }

            val options = PhoneAuthOptions.newBuilder(FirebaseAuth.getInstance())
                .setPhoneNumber(e164)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                    override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                        viewModelScope.launch {
                            signInWithCredentialAndExchange(credential, onAuthenticated)
                        }
                    }

                    override fun onVerificationFailed(e: FirebaseException) {
                        _uiState.update {
                            it.copy(
                                isSendingOtp = false,
                                errorMessage = parseFirebasePhoneAuthError(e)
                            )
                        }
                    }

                    override fun onCodeSent(
                        verificationId: String,
                        token: PhoneAuthProvider.ForceResendingToken
                    ) {
                        _uiState.update {
                            it.copy(
                                isSendingOtp = false,
                                verificationId = verificationId,
                                resendToken = token,
                                step = PhoneAuthStep.OTP_VERIFICATION,
                                infoMessage = "SMS verification code sent to ${it.maskedPhone}"
                            )
                        }
                        startCountdowns(60, 300)
                    }
                })
                .build()

            PhoneAuthProvider.verifyPhoneNumber(options)
        }
    }

    fun resendOtp(activity: Activity?, onAuthenticated: (AuthSession) -> Unit) {
        if (activity == null) {
            _uiState.update { it.copy(errorMessage = "Activity reference lost. Please try again.") }
            return
        }
        val state = _uiState.value
        if (state.verifiedE164.isBlank() || state.resendToken == null) {
            _uiState.update { it.copy(errorMessage = "Cannot resend OTP. Please go back and enter phone number again.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSendingOtp = true, errorMessage = null) }

            val options = PhoneAuthOptions.newBuilder(FirebaseAuth.getInstance())
                .setPhoneNumber(state.verifiedE164)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(activity)
                .setForceResendingToken(state.resendToken)
                .setCallbacks(object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                    override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                        viewModelScope.launch {
                            signInWithCredentialAndExchange(credential, onAuthenticated)
                        }
                    }

                    override fun onVerificationFailed(e: FirebaseException) {
                        _uiState.update {
                            it.copy(
                                isSendingOtp = false,
                                errorMessage = parseFirebasePhoneAuthError(e)
                            )
                        }
                    }

                    override fun onCodeSent(
                        verificationId: String,
                        token: PhoneAuthProvider.ForceResendingToken
                    ) {
                        _uiState.update {
                            it.copy(
                                isSendingOtp = false,
                                verificationId = verificationId,
                                resendToken = token,
                                infoMessage = "Resent SMS verification code."
                            )
                        }
                        startCountdowns(60, 300)
                    }
                })
                .build()

            PhoneAuthProvider.verifyPhoneNumber(options)
        }
    }

    fun verifyOtp(onAuthenticated: (AuthSession) -> Unit) {
        val state = _uiState.value
        if (state.verificationId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Verification session expired. Request a new SMS code.") }
            return
        }
        if (state.otpCode.length != 6) {
            _uiState.update { it.copy(errorMessage = "Please enter the complete 6-digit SMS code.") }
            return
        }
        if (state.expiresSecondsRemaining <= 0 && state.expiresTimerJobActive) {
            _uiState.update { it.copy(errorMessage = "This OTP has expired. Tap Resend OTP for a new code.") }
            return
        }

        val credential = PhoneAuthProvider.getCredential(state.verificationId, state.otpCode)
        viewModelScope.launch {
            _uiState.update { it.copy(isVerifyingOtp = true, errorMessage = null) }
            signInWithCredentialAndExchange(credential, onAuthenticated)
        }
    }

    private val PhoneAuthUiState.expiresTimerJobActive: Boolean
        get() = expiresTimerJob?.isActive == true

    fun goBackToPhoneEntry() {
        resendTimerJob?.cancel()
        expiresTimerJob?.cancel()
        _uiState.update {
            it.copy(
                step = PhoneAuthStep.PHONE_ENTRY,
                otpCode = "",
                verificationId = "",
                resendToken = null,
                isSendingOtp = false,
                isVerifyingOtp = false,
                errorMessage = null,
                infoMessage = null
            )
        }
    }

    private suspend fun signInWithCredentialAndExchange(
        credential: PhoneAuthCredential,
        onAuthenticated: (AuthSession) -> Unit
    ) {
        try {
            val authResult = FirebaseAuth.getInstance().signInWithCredential(credential).await()
            val firebaseUser = authResult.user

            if (firebaseUser == null) {
                _uiState.update {
                    it.copy(
                        isSendingOtp = false,
                        isVerifyingOtp = false,
                        errorMessage = "Phone authentication failed. Could not retrieve Firebase user."
                    )
                }
                return
            }

            val tokenResult = firebaseUser.getIdToken(true).await()
            val firebaseIdToken = tokenResult.token

            if (firebaseIdToken.isNullOrBlank()) {
                _uiState.update {
                    it.copy(
                        isSendingOtp = false,
                        isVerifyingOtp = false,
                        errorMessage = "Could not retrieve Firebase ID token after phone verification."
                    )
                }
                return
            }

            val exchangeResult = repository.exchangeFirebaseToken(
                idToken = firebaseIdToken,
                displayName = _uiState.value.displayNameInput.trim().ifBlank { null },
                preferredLanguage = preferences.value.language.code
            )

            exchangeResult.fold(
                onSuccess = { session ->
                    _uiState.update {
                        it.copy(
                            isSendingOtp = false,
                            isVerifyingOtp = false,
                            errorMessage = null
                        )
                    }
                    onAuthenticated(session)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSendingOtp = false,
                            isVerifyingOtp = false,
                            errorMessage = error.localizedMessage ?: "Backend authentication exchange failed."
                        )
                    }
                }
            )
        } catch (e: Exception) {
            _uiState.update {
                it.copy(
                    isSendingOtp = false,
                    isVerifyingOtp = false,
                    errorMessage = e.localizedMessage ?: "Authentication failed. Please verify your SMS code and try again."
                )
            }
        }
    }

    private fun parseFirebasePhoneAuthError(e: Throwable): String {
        val msg = e.localizedMessage ?: ""
        return when {
            msg.contains("TOO_MANY_REQUESTS", ignoreCase = true) -> "Too many SMS requests. Please wait a few minutes and try again."
            msg.contains("INVALID_PHONE_NUMBER", ignoreCase = true) -> "Invalid phone number format."
            msg.contains("CAPTCHA_CHECK_FAILED", ignoreCase = true) -> "reCAPTCHA verification failed. Please try again."
            else -> msg.ifBlank { "SMS verification failed. Please try again." }
        }
    }

    private fun maskPhone(phoneE164: String): String =
        if (phoneE164.length >= 8) {
            phoneE164.take(3) + "•••••" + phoneE164.takeLast(3)
        } else phoneE164

    private fun startCountdowns(resendSeconds: Int, expireSeconds: Int) {
        resendTimerJob?.cancel()
        expiresTimerJob?.cancel()

        resendTimerJob = viewModelScope.launch {
            var remaining = resendSeconds
            while (remaining >= 0) {
                _uiState.update { it.copy(resendSecondsRemaining = remaining) }
                delay(1000L)
                remaining--
            }
        }

        expiresTimerJob = viewModelScope.launch {
            var remaining = expireSeconds
            while (remaining >= 0) {
                _uiState.update { it.copy(expiresSecondsRemaining = remaining) }
                delay(1000L)
                remaining--
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        resendTimerJob?.cancel()
        expiresTimerJob?.cancel()
    }
}
