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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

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
    val verifiedE164: String = "",
    val maskedPhone: String = "",
    val otpCode: String = "",
    val isRequestingDemoOtp: Boolean = false,
    val isVerifyingDemoOtp: Boolean = false,
    val developmentDemoCode: String? = null,
    val isSigningInWithGoogle: Boolean = false,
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

    fun onDisplayNameChanged(name: String) {
        _uiState.update { it.copy(displayNameInput = name.take(60), errorMessage = null) }
    }

    fun onOtpChanged(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(6)
        _uiState.update { it.copy(otpCode = digits, errorMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun requestDemoOtp(onAuthenticated: (AuthSession) -> Unit) {
        val state = _uiState.value
        if (!state.validation.isValid) {
            _uiState.update { it.copy(errorMessage = state.validation.errorMessage ?: "Enter a valid phone number.") }
            return
        }
        val e164 = state.validation.e164 ?: return
        if (state.isRequestingDemoOtp || state.isVerifyingDemoOtp || state.isSigningInWithGoogle) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRequestingDemoOtp = true,
                    errorMessage = null,
                    infoMessage = null,
                    verifiedE164 = e164,
                    maskedPhone = maskPhone(e164)
                )
            }

            val result = repository.requestDemoOtp(e164)
            result.fold(
                onSuccess = { code ->
                    _uiState.update {
                        it.copy(
                            isRequestingDemoOtp = false,
                            developmentDemoCode = code,
                            step = PhoneAuthStep.OTP_VERIFICATION,
                            infoMessage = "Development Demo OTP generated: $code for ${it.maskedPhone}"
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isRequestingDemoOtp = false,
                            errorMessage = error.localizedMessage ?: "Failed to request development demo OTP."
                        )
                    }
                }
            )
        }
    }

    fun verifyDemoOtp(onAuthenticated: (AuthSession) -> Unit) {
        val state = _uiState.value
        if (state.verifiedE164.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Phone verification session missing. Please request a demo OTP first.") }
            return
        }
        if (state.otpCode.length != 6) {
            _uiState.update { it.copy(errorMessage = "Please enter the complete 6-digit demo OTP.") }
            return
        }
        if (state.isRequestingDemoOtp || state.isVerifyingDemoOtp || state.isSigningInWithGoogle) return

        viewModelScope.launch {
            _uiState.update { it.copy(isVerifyingDemoOtp = true, errorMessage = null) }
            val result = repository.verifyDemoOtp(
                phoneE164 = state.verifiedE164,
                otp = state.otpCode,
                displayName = state.displayNameInput.trim().ifBlank { null },
                preferredLanguage = preferences.value.language.code
            )
            result.fold(
                onSuccess = { session ->
                    _uiState.update { it.copy(isVerifyingDemoOtp = false, errorMessage = null) }
                    onAuthenticated(session)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isVerifyingDemoOtp = false,
                            errorMessage = error.localizedMessage ?: "Invalid verification code."
                        )
                    }
                }
            )
        }
    }

    fun goBackToPhoneEntry() {
        _uiState.update {
            it.copy(
                step = PhoneAuthStep.PHONE_ENTRY,
                otpCode = "",
                isRequestingDemoOtp = false,
                isVerifyingDemoOtp = false,
                errorMessage = null,
                infoMessage = null
            )
        }
    }

    private fun maskPhone(phoneE164: String): String {
        return if (phoneE164.length > 6) {
            "${phoneE164.take(4)}••••${phoneE164.takeLast(4)}"
        } else {
            phoneE164
        }
    }

    fun signInWithGoogle(activity: Activity?, onAuthenticated: (AuthSession) -> Unit) {
        if (activity == null) {
            _uiState.update { it.copy(errorMessage = "Activity reference lost. Please try again.") }
            return
        }
        val state = _uiState.value
        if (state.isRequestingDemoOtp || state.isVerifyingDemoOtp || state.isSigningInWithGoogle) return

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
}
