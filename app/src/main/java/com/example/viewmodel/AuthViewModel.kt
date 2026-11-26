package com.example.viewmodel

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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
    val challengeId: String = "",
    val verifiedE164: String = "",
    val maskedPhone: String = "",
    val otpCode: String = "",
    val isSendingOtp: Boolean = false,
    val isVerifyingOtp: Boolean = false,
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

    private var timerJob: Job? = null

    init {
        viewModelScope.launch {
            prefsRepository.preferencesFlow.collect { prefs ->
                val remembered = InternationalPhoneHelper.findByIso(prefs.selectedCountryIso)
                _uiState.update { current ->
                    if (current.selectedCountry.isoCode == remembered.isoCode) {
                        current
                    } else {
                        val revalidated = if (current.phoneInput.isNotBlank()) {
                            InternationalPhoneHelper.validateAndFormat(current.phoneInput, remembered.isoCode)
                        } else {
                            PhoneValidationResult(isValid = false)
                        }
                        current.copy(
                            selectedCountry = remembered,
                            validation = revalidated
                        )
                    }
                }
            }
        }
    }

    fun selectLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefsRepository.setLanguage(language)
        }
    }

    fun saveBackendUrl(url: String) {
        viewModelScope.launch {
            prefsRepository.setFastApiBaseUrl(url)
            _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
        }
    }

    fun selectCountry(country: CountryOption) {
        viewModelScope.launch {
            prefsRepository.setSelectedCountryIso(country.isoCode)
        }
        _uiState.update { current ->
            val validation = if (current.phoneInput.isNotBlank()) {
                InternationalPhoneHelper.validateAndFormat(current.phoneInput, country.isoCode)
            } else {
                PhoneValidationResult(isValid = false)
            }
            current.copy(
                selectedCountry = country,
                validation = validation,
                errorMessage = null
            )
        }
    }

    fun onPhoneInputChanged(raw: String) {
        // Keep digits, spaces, hyphens, parentheses, and optional leading '+'
        val filtered = raw.filterIndexed { index, ch ->
            ch.isDigit() || ch == ' ' || ch == '-' || ch == '(' || ch == ')' || (ch == '+' && index == 0)
        }.take(24)

        val currentCountry = _uiState.value.selectedCountry
        val validation = if (filtered.isNotBlank()) {
            InternationalPhoneHelper.validateAndFormat(filtered, currentCountry.isoCode)
        } else {
            PhoneValidationResult(isValid = false)
        }

        // If user pasted a full '+...' number from another country, sync country selector automatically
        val detectedCountry = if (filtered.startsWith("+") && validation.detectedRegionIso.isNotBlank()) {
            InternationalPhoneHelper.findByIso(validation.detectedRegionIso).also { detected ->
                if (detected.isoCode != currentCountry.isoCode) {
                    viewModelScope.launch { prefsRepository.setSelectedCountryIso(detected.isoCode) }
                }
            }
        } else {
            currentCountry
        }

        _uiState.update {
            it.copy(
                phoneInput = filtered,
                selectedCountry = detectedCountry,
                validation = validation,
                errorMessage = null
            )
        }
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

    fun requestOtp() {
        val state = _uiState.value
        if (state.isSendingOtp) return

        val validation = InternationalPhoneHelper.validateAndFormat(
            state.phoneInput,
            state.selectedCountry.isoCode
        )
        if (!validation.isValid) {
            _uiState.update {
                it.copy(
                    validation = validation,
                    errorMessage = validation.errorMessage ?: "Please enter a valid international phone number."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSendingOtp = true, errorMessage = null, infoMessage = null) }
            val result = repository.requestOtp(
                phoneE164 = validation.e164,
                countryIso = validation.detectedRegionIso.ifBlank { state.selectedCountry.isoCode }
            )
            result.fold(
                onSuccess = { response ->
                    val detectedCountry = InternationalPhoneHelper.findByIso(response.countryIso)
                    prefsRepository.setSelectedCountryIso(detectedCountry.isoCode)
                    _uiState.update {
                        it.copy(
                            step = PhoneAuthStep.OTP_VERIFICATION,
                            selectedCountry = detectedCountry,
                            challengeId = response.challengeId,
                            verifiedE164 = response.phoneE164,
                            maskedPhone = response.maskedPhone,
                            otpCode = "",
                            isSendingOtp = false,
                            resendSecondsRemaining = response.resendAfterSeconds,
                            expiresSecondsRemaining = response.expiresInSeconds,
                            errorMessage = null,
                            infoMessage = "Verification code sent via SMS to ${response.phoneE164}"
                        )
                    }
                    startCountdowns(
                        resendSeconds = response.resendAfterSeconds,
                        expireSeconds = response.expiresInSeconds
                    )
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSendingOtp = false,
                            errorMessage = error.localizedMessage
                                ?: "Could not send SMS OTP. Please check your connection and server configuration."
                        )
                    }
                }
            )
        }
    }

    fun resendOtp() {
        val state = _uiState.value
        if (state.isSendingOtp || state.resendSecondsRemaining > 0) return
        val targetPhone = state.verifiedE164.ifBlank { state.validation.e164 }
        if (targetPhone.isBlank()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSendingOtp = true, errorMessage = null, infoMessage = null) }
            val result = repository.requestOtp(
                phoneE164 = targetPhone,
                countryIso = state.selectedCountry.isoCode
            )
            result.fold(
                onSuccess = { response ->
                    _uiState.update {
                        it.copy(
                            challengeId = response.challengeId,
                            verifiedE164 = response.phoneE164,
                            maskedPhone = response.maskedPhone,
                            otpCode = "",
                            isSendingOtp = false,
                            resendSecondsRemaining = response.resendAfterSeconds,
                            expiresSecondsRemaining = response.expiresInSeconds,
                            errorMessage = null,
                            infoMessage = "A fresh 6-digit SMS code was sent to ${response.phoneE164}."
                        )
                    }
                    startCountdowns(
                        resendSeconds = response.resendAfterSeconds,
                        expireSeconds = response.expiresInSeconds
                    )
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSendingOtp = false,
                            errorMessage = error.localizedMessage ?: "Could not resend OTP right now."
                        )
                    }
                }
            )
        }
    }

    fun verifyOtp(onAuthenticated: (AuthSession) -> Unit) {
        val state = _uiState.value
        if (state.isVerifyingOtp) return
        if (state.otpCode.length != 6) {
            _uiState.update { it.copy(errorMessage = "Please enter the complete 6-digit SMS code.") }
            return
        }
        if (state.expiresSecondsRemaining <= 0) {
            _uiState.update { it.copy(errorMessage = "This OTP has expired. Tap Resend OTP for a new code.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isVerifyingOtp = true, errorMessage = null) }
            val result = repository.verifyOtp(
                challengeId = state.challengeId,
                phoneE164 = state.verifiedE164,
                countryIso = state.selectedCountry.isoCode,
                otpCode = state.otpCode,
                displayName = state.displayNameInput.trim().ifBlank { null },
                preferredLanguage = preferences.value.language.code
            )
            result.fold(
                onSuccess = { session ->
                    timerJob?.cancel()
                    _uiState.update { it.copy(isVerifyingOtp = false, errorMessage = null) }
                    onAuthenticated(session)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isVerifyingOtp = false,
                            errorMessage = error.localizedMessage ?: "Verification failed. Please try again."
                        )
                    }
                }
            )
        }
    }

    fun goBackToPhoneEntry() {
        timerJob?.cancel()
        _uiState.update {
            it.copy(
                step = PhoneAuthStep.PHONE_ENTRY,
                otpCode = "",
                errorMessage = null,
                infoMessage = null,
                resendSecondsRemaining = 0,
                expiresSecondsRemaining = 0
            )
        }
    }

    private fun startCountdowns(resendSeconds: Int, expireSeconds: Int) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            var resendLeft = resendSeconds.coerceAtLeast(0)
            var expireLeft = expireSeconds.coerceAtLeast(0)
            while (resendLeft > 0 || expireLeft > 0) {
                delay(1000L)
                if (resendLeft > 0) resendLeft--
                if (expireLeft > 0) expireLeft--
                _uiState.update {
                    it.copy(
                        resendSecondsRemaining = resendLeft,
                        expiresSecondsRemaining = expireLeft
                    )
                }
            }
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }
}
