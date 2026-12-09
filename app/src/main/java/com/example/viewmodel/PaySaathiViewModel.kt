package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.evidence.EvidenceFileHelper
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.TextSizeOption
import com.example.core.security.AppLockSettings
import com.example.core.security.PrivacyMasker
import com.example.core.security.SecureSessionStore
import com.example.core.share.SharedMessageError
import com.example.data.ai.SaathiAiRepository
import com.example.data.preferences.UserAccessibilityPrefs
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.PaySaathiBackendRepository
import com.example.domain.model.AuthSession
import com.example.domain.model.DataUiState
import com.example.domain.model.EvidenceValidationReportResult
import com.example.domain.model.FraudPatternCount
import com.example.domain.model.IdentifierType
import com.example.domain.model.IncidentReportRecord
import com.example.domain.model.MessageAnalysisRecord
import com.example.domain.model.MessageExplanationResult
import com.example.domain.model.PayGuardAssessment
import com.example.domain.model.PaymentCheckRecord
import com.example.domain.model.PressureFlag
import com.example.domain.model.SaathiChatMessage
import com.example.domain.model.ScamGymProgressRecord
import com.example.domain.model.ScamReputationRecord
import com.example.domain.model.SelectedEvidenceItem
import com.example.domain.model.ValidationFieldError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface ReputationLookupState {
    data object Idle : ReputationLookupState
    data object Loading : ReputationLookupState
    data class Found(val record: ScamReputationRecord) : ReputationLookupState
    data class NotReported(val searchedQuery: String) : ReputationLookupState
    data class Error(val message: String) : ReputationLookupState
}

sealed interface OperationUiState<out T> {
    data object Idle : OperationUiState<Nothing>
    data object Loading : OperationUiState<Nothing>
    data class Success<T>(val data: T) : OperationUiState<T>
    data class Error(val message: String) : OperationUiState<Nothing>
}

data class ExplainerDraftState(
    val text: String = "",
    val isImportedFromMessages: Boolean = false,
    val shareError: SharedMessageError? = null
)

class PaySaathiViewModel(
    private val repository: PaySaathiBackendRepository,
    private val aiRepository: SaathiAiRepository,
    private val prefsRepository: UserPreferencesRepository,
    private val sessionStore: SecureSessionStore,
    val session: AuthSession
) : ViewModel() {

    val currentUserId: String = session.userId
    val userDisplayName: String = session.displayName.ifBlank { "PaySaathi Member" }
    val userPhoneE164: String = session.phoneE164

    val preferences: StateFlow<UserAccessibilityPrefs> = prefsRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UserAccessibilityPrefs()
        )

    val appLockSettings: StateFlow<AppLockSettings> = sessionStore.appLockSettings

    private val _paymentChecks = MutableStateFlow<DataUiState<List<PaymentCheckRecord>>>(DataUiState.Loading)
    val paymentChecks: StateFlow<DataUiState<List<PaymentCheckRecord>>> = _paymentChecks.asStateFlow()

    private val _messageAnalyses = MutableStateFlow<DataUiState<List<MessageAnalysisRecord>>>(DataUiState.Loading)
    val messageAnalyses: StateFlow<DataUiState<List<MessageAnalysisRecord>>> = _messageAnalyses.asStateFlow()

    private val _incidentReports = MutableStateFlow<DataUiState<List<IncidentReportRecord>>>(DataUiState.Loading)
    val incidentReports: StateFlow<DataUiState<List<IncidentReportRecord>>> = _incidentReports.asStateFlow()

    private val _scamGymProgress = MutableStateFlow<DataUiState<List<ScamGymProgressRecord>>>(DataUiState.Loading)
    val scamGymProgress: StateFlow<DataUiState<List<ScamGymProgressRecord>>> = _scamGymProgress.asStateFlow()

    private val _communityReputation = MutableStateFlow<DataUiState<List<ScamReputationRecord>>>(DataUiState.Loading)
    val communityReputation: StateFlow<DataUiState<List<ScamReputationRecord>>> = _communityReputation.asStateFlow()

    private val _fraudPatterns = MutableStateFlow<List<FraudPatternCount>>(emptyList())
    val fraudPatterns: StateFlow<List<FraudPatternCount>> = _fraudPatterns.asStateFlow()

    // Pay Guard State
    private val _payGuardState = MutableStateFlow<OperationUiState<PayGuardAssessment>>(OperationUiState.Idle)
    val payGuardState: StateFlow<OperationUiState<PayGuardAssessment>> = _payGuardState.asStateFlow()

    private val _payGuardSaved = MutableStateFlow(false)
    val payGuardSaved: StateFlow<Boolean> = _payGuardSaved.asStateFlow()

    private val _isSavingCheck = MutableStateFlow(false)
    val isSavingCheck: StateFlow<Boolean> = _isSavingCheck.asStateFlow()

    // Message Explainer State
    private val _explainerDraft = MutableStateFlow(ExplainerDraftState())
    val explainerDraft: StateFlow<ExplainerDraftState> = _explainerDraft.asStateFlow()

    private val _explainerState = MutableStateFlow<OperationUiState<MessageExplanationResult>>(OperationUiState.Idle)
    val explainerState: StateFlow<OperationUiState<MessageExplanationResult>> = _explainerState.asStateFlow()

    private val _explainerSaved = MutableStateFlow(false)
    val explainerSaved: StateFlow<Boolean> = _explainerSaved.asStateFlow()

    // After Kit Report Submission & Automated Evidence Validation State
    private val _isSubmittingReport = MutableStateFlow(false)
    val isSubmittingReport: StateFlow<Boolean> = _isSubmittingReport.asStateFlow()

    private val _evidenceValidationState =
        MutableStateFlow<OperationUiState<EvidenceValidationReportResult>>(OperationUiState.Idle)
    val evidenceValidationState: StateFlow<OperationUiState<EvidenceValidationReportResult>> =
        _evidenceValidationState.asStateFlow()

    // Reputation Lookup State
    private val _reputationLookup = MutableStateFlow<ReputationLookupState>(ReputationLookupState.Idle)
    val reputationLookup: StateFlow<ReputationLookupState> = _reputationLookup.asStateFlow()

    // Floating Saathi Assistant Chat State
    private val _saathiMessages = MutableStateFlow<List<SaathiChatMessage>>(emptyList())
    val saathiMessages: StateFlow<List<SaathiChatMessage>> = _saathiMessages.asStateFlow()

    private val _isSaathiStreaming = MutableStateFlow(false)
    val isSaathiStreaming: StateFlow<Boolean> = _isSaathiStreaming.asStateFlow()

    private val _saathiError = MutableStateFlow<String?>(null)
    val saathiError: StateFlow<String?> = _saathiError.asStateFlow()

    private val _lastCompletedSaathiReply = MutableStateFlow<String?>(null)
    val lastCompletedSaathiReply: StateFlow<String?> = _lastCompletedSaathiReply.asStateFlow()

    init {
        refreshAllData()
    }

    fun refreshAllData() {
        viewModelScope.launch {
            val checksDeferred = async { repository.fetchPaymentChecks() }
            val messagesDeferred = async { repository.fetchMessageAnalyses() }
            val reportsDeferred = async { repository.fetchIncidentReports() }
            val gymDeferred = async { repository.fetchScamGymProgress() }
            val repDeferred = async { repository.fetchCommunityReputation() }
            val patternsDeferred = async { repository.fetchFraudPatterns() }

            _paymentChecks.value = checksDeferred.await().toDataUiState("Failed to load payment checks")
            _messageAnalyses.value = messagesDeferred.await().toDataUiState("Failed to load message history")
            _incidentReports.value = reportsDeferred.await().toDataUiState("Failed to load incident reports")
            _scamGymProgress.value = gymDeferred.await().toDataUiState("Failed to load Scam Gym progress")
            _communityReputation.value = repDeferred.await().toDataUiState("Failed to load community scam database")
            patternsDeferred.await().onSuccess { _fraudPatterns.value = it }
        }
    }

    private fun <T> Result<T>.toDataUiState(fallback: String): DataUiState<T> = fold(
        onSuccess = { DataUiState.Success(it) },
        onFailure = { DataUiState.Error(it.localizedMessage ?: fallback) }
    )

    // --- SETTINGS & APP SECURITY ---

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefsRepository.setLanguage(language)
            repository.updateProfile(preferredLanguage = language.code)
        }
    }

    fun setTextSize(option: TextSizeOption) {
        viewModelScope.launch { prefsRepository.setTextSize(option) }
    }

    fun setAutoReadSaathi(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setAutoReadSaathi(enabled) }
    }

    fun setSlowVoice(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setSlowVoice(enabled) }
    }

    fun setFastApiBaseUrl(url: String) {
        viewModelScope.launch {
            prefsRepository.setFastApiBaseUrl(url)
            refreshAllData()
        }
    }

    fun enableAppPin(fourDigitPin: String) {
        sessionStore.setAppPin(fourDigitPin)
    }

    fun disableAppPin() {
        sessionStore.disableAppPin()
    }

    fun setBiometricUnlock(enabled: Boolean) {
        sessionStore.setBiometricEnabled(enabled)
    }

    fun signOut(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.logout()
            onComplete()
        }
    }

    // --- PAY GUARD & PRESSURE DETECTOR (FASTAPI + POSTGRESQL AUTHORITATIVE) ---

    fun evaluatePaymentSafety(
        upiId: String,
        payeeName: String,
        amountText: String,
        inputMode: String,
        pressureFlags: List<PressureFlag>
    ) {
        val cleanUpi = upiId.trim()
        if (cleanUpi.isBlank()) {
            _payGuardState.value = OperationUiState.Error("Please scan a UPI QR code or enter a UPI ID first.")
            return
        }
        val parsedAmount = amountText.trim().toDoubleOrNull() ?: 0.0
        if (_payGuardState.value is OperationUiState.Loading) return

        viewModelScope.launch {
            _payGuardState.value = OperationUiState.Loading
            _payGuardSaved.value = false

            val result = repository.evaluatePaymentRisk(
                upiId = cleanUpi,
                payeeName = payeeName,
                amountInr = parsedAmount,
                inputMode = inputMode,
                pressureFlags = pressureFlags
            )
            result.fold(
                onSuccess = { assessment ->
                    _payGuardState.value = OperationUiState.Success(assessment)
                },
                onFailure = { error ->
                    _payGuardState.value = OperationUiState.Error(
                        error.localizedMessage ?: "Could not reach PaySaathi FastAPI server to assess risk."
                    )
                }
            )
        }
    }

    fun saveCurrentPayGuardCheck() {
        val current = (_payGuardState.value as? OperationUiState.Success)?.data ?: return
        if (_isSavingCheck.value || _payGuardSaved.value) return
        viewModelScope.launch {
            _isSavingCheck.value = true
            val result = repository.savePaymentCheck(current)
            _isSavingCheck.value = false
            if (result.isSuccess) {
                _payGuardSaved.value = true
                repository.fetchPaymentChecks().onSuccess { _paymentChecks.value = DataUiState.Success(it) }
            }
        }
    }

    fun resetPayGuard() {
        _payGuardState.value = OperationUiState.Idle
        _payGuardSaved.value = false
    }

    // --- MESSAGE EXPLAINER (TEXT + SCREENSHOT VIA GEMINI VISION + POSTGRESQL HISTORY) ---

    fun explainSuspiciousMessage(rawText: String, screenshot: Bitmap?) {
        if (rawText.isBlank() && screenshot == null) {
            _explainerState.value = OperationUiState.Error("Please paste a suspicious message or attach a screenshot.")
            return
        }
        if (_explainerState.value is OperationUiState.Loading) return

        viewModelScope.launch {
            _explainerState.value = OperationUiState.Loading
            _explainerSaved.value = false
            val result = aiRepository.explainMessage(
                rawMessage = rawText,
                screenshot = screenshot,
                language = preferences.value.language
            )
            result.fold(
                onSuccess = { explanation ->
                    _explainerState.value = OperationUiState.Success(explanation)
                    val saveRes = repository.saveMessageAnalysis(explanation)
                    _explainerSaved.value = saveRes.isSuccess
                    if (saveRes.isSuccess) {
                        repository.fetchMessageAnalyses().onSuccess { _messageAnalyses.value = DataUiState.Success(it) }
                        repository.fetchFraudPatterns().onSuccess { _fraudPatterns.value = it }
                    }
                },
                onFailure = { error ->
                    _explainerState.value = OperationUiState.Error(
                        error.localizedMessage ?: "Could not analyze message."
                    )
                }
            )
        }
    }

    fun applyImportedMessage(message: String) {
        _explainerDraft.value = ExplainerDraftState(
            text = message,
            isImportedFromMessages = true,
            shareError = null
        )
        resetMessageExplainer()
    }

    fun updateExplainerText(newText: String) {
        _explainerDraft.update { current ->
            current.copy(
                text = newText,
                isImportedFromMessages = current.isImportedFromMessages && newText.isNotBlank(),
                shareError = null
            )
        }
        resetMessageExplainer()
    }

    fun clearExplainerText() {
        _explainerDraft.update { current ->
            current.copy(
                text = "",
                isImportedFromMessages = false,
                shareError = null
            )
        }
        resetMessageExplainer()
    }

    fun showShareImportError(error: SharedMessageError) {
        _explainerDraft.update { current ->
            current.copy(shareError = error)
        }
    }

    fun dismissShareImportError() {
        _explainerDraft.update { current ->
            current.copy(shareError = null)
        }
    }

    fun resetMessageExplainer() {
        _explainerState.value = OperationUiState.Idle
        _explainerSaved.value = false
    }

    // --- SCAM GYM (SYNTHETIC PRACTICE ISOLATED IN POSTGRESQL) ---

    fun recordScamGymAnswer(scenarioId: String, selectedChoiceId: String, safeChoice: Boolean) {
        viewModelScope.launch {
            val res = repository.saveScamGymProgress(
                scenarioId = scenarioId,
                selectedChoice = selectedChoiceId,
                correct = safeChoice
            )
            if (res.isSuccess) {
                repository.fetchScamGymProgress().onSuccess { _scamGymProgress.value = DataUiState.Success(it) }
            }
        }
    }

    // --- AFTER KIT INCIDENT REPORTING (PHASE 10 AUTOMATED EVIDENCE VALIDATION) ---

    fun submitValidatedIncidentReport(
        context: Context,
        suspectIdentifier: String,
        identifierType: IdentifierType,
        scamCategory: String,
        incidentDatetimeIso: String?,
        rawDescription: String,
        paymentMade: Boolean,
        amountLostText: String,
        transactionReference: String,
        shareToReputation: Boolean,
        evidenceItems: List<SelectedEvidenceItem>,
        onSuccess: () -> Unit
    ) {
        if (_isSubmittingReport.value) return

        val cleanId = suspectIdentifier.trim()
        if (cleanId.isBlank()) {
            _evidenceValidationState.value = OperationUiState.Success(
                EvidenceValidationReportResult(
                    validationPassed = false,
                    reportSaved = false,
                    errors = listOf(
                        ValidationFieldError(
                            field = "suspect_identifier",
                            code = "MISSING_IDENTIFIER",
                            message = "Please enter the suspicious UPI ID or phone number."
                        )
                    )
                )
            )
            return
        }

        if (identifierType != IdentifierType.UPI && identifierType != IdentifierType.PHONE) {
            _evidenceValidationState.value = OperationUiState.Success(
                EvidenceValidationReportResult(
                    validationPassed = false,
                    reportSaved = false,
                    errors = listOf(
                        ValidationFieldError(
                            field = "identifier_type",
                            code = "INVALID_IDENTIFIER_TYPE",
                            message = "Identifier type must be UPI or PHONE."
                        )
                    )
                )
            )
            return
        }

        val parsedAmount: Double? = if (paymentMade) {
            val amt = amountLostText.trim().toDoubleOrNull()
            if (amt == null || amt <= 0.0) {
                _evidenceValidationState.value = OperationUiState.Success(
                    EvidenceValidationReportResult(
                        validationPassed = false,
                        reportSaved = false,
                        errors = listOf(
                            ValidationFieldError(
                                field = "amount_lost_inr",
                                code = "INVALID_AMOUNT",
                                message = "Enter the positive amount lost in INR for a completed payment."
                            )
                        )
                    )
                )
                return
            }
            amt
        } else {
            amountLostText.trim().takeIf { it.isNotBlank() }?.toDoubleOrNull()
        }

        if (evidenceItems.isEmpty()) {
            _evidenceValidationState.value = OperationUiState.Success(
                EvidenceValidationReportResult(
                    validationPassed = false,
                    reportSaved = false,
                    errors = listOf(
                        ValidationFieldError(
                            field = "evidence_file",
                            code = "MISSING_EVIDENCE_FILE",
                            message = if (paymentMade) {
                                "Please attach a payment receipt or UPI QR image."
                            } else {
                                "Please attach at least one supporting evidence image (QR, chat, SMS, or call screenshot)."
                            }
                        )
                    )
                )
            )
            return
        }

        val appContext = context.applicationContext
        viewModelScope.launch {
            _isSubmittingReport.value = true
            _evidenceValidationState.value = OperationUiState.Loading

            val preparedRes = withContext(Dispatchers.IO) {
                EvidenceFileHelper.prepareUploadFiles(appContext, evidenceItems)
            }

            if (preparedRes.isFailure) {
                _isSubmittingReport.value = false
                val msg = preparedRes.exceptionOrNull()?.localizedMessage
                    ?: "Could not prepare selected evidence images for upload."
                _evidenceValidationState.value = OperationUiState.Error(msg)
                return@launch
            }

            val preparedUploads = preparedRes.getOrThrow()
            val res = withContext(Dispatchers.IO) {
                repository.validateAndSubmitIncident(
                    suspectIdentifier = cleanId,
                    identifierType = identifierType,
                    scamCategory = scamCategory,
                    incidentDatetimeIso = incidentDatetimeIso,
                    rawDescription = rawDescription,
                    paymentMade = paymentMade,
                    amountLostInr = parsedAmount,
                    transactionReference = transactionReference,
                    shareToReputation = shareToReputation,
                    preparedUploads = preparedUploads
                )
            }

            _isSubmittingReport.value = false
            res.fold(
                onSuccess = { validationResult ->
                    _evidenceValidationState.value = OperationUiState.Success(validationResult)
                    if (validationResult.validationPassed && validationResult.reportSaved) {
                        evidenceItems.forEach { item ->
                            EvidenceFileHelper.deleteCaptureUriIfPrivateCache(appContext, item.uriString)
                        }
                        onSuccess()
                        repository.fetchIncidentReports().onSuccess { _incidentReports.value = DataUiState.Success(it) }
                        repository.fetchCommunityReputation().onSuccess { _communityReputation.value = DataUiState.Success(it) }
                        repository.fetchFraudPatterns().onSuccess { _fraudPatterns.value = it }
                        val currentLookup = _reputationLookup.value
                        if (currentLookup is ReputationLookupState.Found || currentLookup is ReputationLookupState.NotReported) {
                            searchScamReputation(cleanId)
                        }
                    }
                },
                onFailure = { err ->
                    _evidenceValidationState.value = OperationUiState.Error(
                        err.localizedMessage ?: "Failed to validate and submit report."
                    )
                }
            )
        }
    }

    fun markIncidentResolved(reportId: String) {
        viewModelScope.launch {
            if (repository.markIncidentResolved(reportId).isSuccess) {
                repository.fetchIncidentReports().onSuccess { _incidentReports.value = DataUiState.Success(it) }
            }
        }
    }

    fun clearEvidenceValidationState() {
        _evidenceValidationState.value = OperationUiState.Idle
    }

    // --- REPUTATION DATABASE LOOKUP ---

    fun searchScamReputation(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) {
            _reputationLookup.value = ReputationLookupState.Error("Enter a UPI ID or phone number to check.")
            return
        }
        viewModelScope.launch {
            _reputationLookup.value = ReputationLookupState.Loading
            val res = repository.lookupReputation(clean)
            res.fold(
                onSuccess = { record ->
                    _reputationLookup.value = if (record != null) {
                        ReputationLookupState.Found(record)
                    } else {
                        ReputationLookupState.NotReported(clean)
                    }
                },
                onFailure = { err ->
                    _reputationLookup.value = ReputationLookupState.Error(
                        err.localizedMessage ?: "Could not search reputation database."
                    )
                }
            )
        }
    }

    // --- FLOATING SAATHI AI VOICE & CHAT ASSISTANT ---

    fun askSaathi(question: String) {
        val trimmed = question.trim()
        if (trimmed.isBlank() || _isSaathiStreaming.value) return

        val masked = PrivacyMasker.maskSensitiveText(trimmed)
        val userMsg = SaathiChatMessage(
            id = UUID.randomUUID().toString(),
            fromUser = true,
            text = masked.maskedText,
            maskedCount = masked.maskedCount
        )
        val replyId = UUID.randomUUID().toString()
        val recentHistory = _saathiMessages.value.map { it.fromUser to it.text }

        _saathiError.value = null
        _saathiMessages.update {
            it + userMsg + SaathiChatMessage(
                id = replyId,
                fromUser = false,
                text = "",
                streaming = true
            )
        }
        _isSaathiStreaming.value = true

        viewModelScope.launch {
            var latestReply = ""
            try {
                aiRepository.streamSaathiReply(
                    userQuestion = masked.maskedText,
                    recentContext = recentHistory,
                    language = preferences.value.language
                ).collect { partial ->
                    latestReply = partial
                    _saathiMessages.update { list ->
                        list.map { msg ->
                            if (msg.id == replyId) msg.copy(text = partial, streaming = true) else msg
                        }
                    }
                }
                _saathiMessages.update { list ->
                    list.map { msg ->
                        if (msg.id == replyId) msg.copy(streaming = false) else msg
                    }
                }
                if (latestReply.isNotBlank()) {
                    _lastCompletedSaathiReply.value = latestReply
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Saathi assistant error", e)
                _saathiMessages.update { list -> list.filterNot { it.id == replyId && it.text.isBlank() } }
                _saathiError.value = e.localizedMessage ?: "Saathi could not answer right now. Please try again."
            } finally {
                _isSaathiStreaming.value = false
            }
        }
    }

    fun consumeLastSaathiReply() {
        _lastCompletedSaathiReply.value = null
    }

    fun clearSaathiError() {
        _saathiError.value = null
    }

    private companion object {
        const val TAG = "PaySaathiVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
