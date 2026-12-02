package com.example.data.repository

import android.os.Build
import com.example.core.security.PrivacyMasker
import com.example.core.security.SecureSessionStore
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.FirebaseExchangeBody
import com.example.data.remote.LogoutBody
import com.example.data.remote.MessageAnalysisCreateBody
import com.example.data.remote.PaySaathiApiClient
import com.example.data.remote.PaymentCheckSaveBody
import com.example.data.remote.RemoteIncidentRequest
import com.example.data.remote.RemoteRiskRequest
import com.example.data.remote.ScamGymProgressBody
import com.example.data.remote.UserProfileUpdateBody
import com.example.domain.model.AuthSession
import com.example.domain.model.FraudPatternCount
import com.example.domain.model.IdentifierType
import com.example.domain.model.IncidentReportRecord
import com.example.domain.model.MessageAnalysisRecord
import com.example.domain.model.MessageExplanationResult
import com.example.domain.model.PayGuardAssessment
import com.example.domain.model.PaymentCheckRecord
import com.example.domain.model.PressureFlag
import com.example.domain.model.RiskLevel
import com.example.domain.model.ScamCategories
import com.example.domain.model.ScamGymProgressRecord
import com.example.domain.model.ScamReputationRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import retrofit2.HttpException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Single authoritative repository backed exclusively by FastAPI + PostgreSQL.
 * Never fabricates OTP delivery, fake logins, or silent offline fallbacks.
 */
class PaySaathiBackendRepository(
    private val apiClient: PaySaathiApiClient,
    private val sessionStore: SecureSessionStore,
    private val prefsRepository: UserPreferencesRepository
) {
    private suspend fun currentBaseUrl(): String =
        prefsRepository.preferencesFlow.first().fastApiBaseUrl

    private suspend fun service() = apiClient.getService(currentBaseUrl())

    private fun deviceLabel(): String = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(100)

    // --- Firebase Phone Authentication Token Exchange ---

    suspend fun exchangeFirebaseToken(
        idToken: String,
        displayName: String?,
        preferredLanguage: String
    ): Result<AuthSession> = safeApiCall {
        val response = service().exchangeFirebaseToken(
            FirebaseExchangeBody(
                idToken = idToken,
                displayName = displayName?.trim()?.ifBlank { null },
                preferredLanguage = preferredLanguage,
                deviceLabel = deviceLabel()
            )
        )
        val session = AuthSession(
            userId = response.user.id,
            phoneE164 = response.user.phoneE164 ?: "",
            email = response.user.email,
            countryIso = response.user.countryIso,
            displayName = response.user.displayName,
            preferredLanguage = response.user.preferredLanguage
        )
        sessionStore.saveAuthenticatedSession(
            accessToken = response.accessToken,
            refreshToken = response.refreshToken,
            session = session
        )
        session
    }

    suspend fun updateProfile(displayName: String? = null, preferredLanguage: String? = null): Result<AuthSession> =
        safeApiCall {
            val dto = service().updateMe(
                UserProfileUpdateBody(
                    displayName = displayName,
                    preferredLanguage = preferredLanguage
                )
            )
            val updated = AuthSession(
                userId = dto.id,
                phoneE164 = dto.phoneE164 ?: "",
                email = dto.email,
                countryIso = dto.countryIso,
                displayName = dto.displayName,
                preferredLanguage = dto.preferredLanguage
            )
            sessionStore.updateSessionProfile(updated)
            updated
        }

    suspend fun logout() {
        val refreshToken = sessionStore.getRefreshToken()
        if (!refreshToken.isNullOrBlank()) {
            runCatching {
                service().logout(LogoutBody(refreshToken = refreshToken))
            }
        }
        sessionStore.clearSession()
    }

    // --- Pay Guard & Payment Checks ---

    private fun getLocalIsoTimestamp(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            java.time.OffsetDateTime.now().format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        } else {
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", java.util.Locale.US)
            sdf.format(java.util.Date())
        }
    }

    suspend fun evaluatePaymentRisk(
        upiId: String,
        payeeName: String,
        amountInr: Double,
        inputMode: String,
        pressureFlags: List<PressureFlag>
    ): Result<PayGuardAssessment> = safeApiCall {
        val localIsoTime = getLocalIsoTimestamp()
        val remoteRes = service().evaluatePaymentRisk(
            RemoteRiskRequest(
                upiId = upiId,
                payeeName = payeeName.trim(),
                amountInr = amountInr,
                inputMode = inputMode,
                pressureFlags = pressureFlags.map { it.code },
                scanTimestamp = localIsoTime
            )
        )
        PayGuardAssessment(
            upiId = upiId.trim().lowercase(),
            payeeName = payeeName.trim(),
            amountInr = amountInr,
            inputMode = inputMode,
            pressureFlags = pressureFlags,
            riskLevel = RiskLevel.fromRaw(remoteRes.riskLevel),
            riskScore = remoteRes.riskScore.coerceIn(0, 100),
            reasons = remoteRes.reasons,
            communityReports = remoteRes.communityReports,
            unreportedPayee = remoteRes.unreportedPayee,
            recommendedGuidance = remoteRes.guidance,
            sourceEngine = "FastAPI ML Engine (${remoteRes.modelVersion})",
            mlApplicable = remoteRes.mlApplicable ?: false,
            mlProbability = remoteRes.mlProbability
        )
    }

    suspend fun fetchPaymentChecks(): Result<List<PaymentCheckRecord>> = safeApiCall {
        service().listPaymentChecks().map { dto ->
            PaymentCheckRecord(
                id = dto.id,
                userId = dto.userId,
                upiId = dto.upiId,
                payeeName = dto.payeeName,
                amountInr = dto.amountInr,
                inputMode = dto.inputMode,
                pressureFlags = dto.pressureFlags,
                riskLevel = dto.riskLevel,
                riskScore = dto.riskScore,
                reasons = dto.reasons,
                createdAt = dto.createdAt
            )
        }
    }

    suspend fun savePaymentCheck(assessment: PayGuardAssessment): Result<String> = safeApiCall {
        service().savePaymentCheck(
            PaymentCheckSaveBody(
                upiId = assessment.upiId,
                payeeName = assessment.payeeName,
                amountInr = assessment.amountInr,
                inputMode = assessment.inputMode,
                pressureFlags = assessment.pressureFlags.map { it.code },
                riskLevel = assessment.riskLevel.name,
                riskScore = assessment.riskScore,
                reasons = assessment.reasons
            )
        ).id
    }

    // --- Message Analyses ---

    suspend fun fetchMessageAnalyses(): Result<List<MessageAnalysisRecord>> = safeApiCall {
        service().listMessageAnalyses().map { dto ->
            MessageAnalysisRecord(
                id = dto.id,
                userId = dto.userId,
                maskedExcerpt = dto.maskedExcerpt,
                sourceType = dto.sourceType,
                riskLevel = dto.riskLevel,
                fraudPattern = dto.fraudPattern,
                summary = dto.summary,
                redFlags = dto.redFlags,
                recommendedAction = dto.recommendedAction,
                maskedCount = dto.maskedCount,
                createdAt = dto.createdAt
            )
        }
    }

    suspend fun saveMessageAnalysis(result: MessageExplanationResult): Result<String> = safeApiCall {
        service().saveMessageAnalysis(
            MessageAnalysisCreateBody(
                maskedExcerpt = result.maskedExcerpt,
                sourceType = result.sourceType,
                riskLevel = result.riskLevel.name,
                fraudPattern = result.fraudPattern,
                summary = result.summary,
                redFlags = result.redFlags,
                recommendedAction = result.recommendedAction,
                maskedCount = result.maskedCount
            )
        ).id
    }

    // --- Scam Gym Progress (Isolated Synthetic Practice Data) ---

    suspend fun fetchScamGymProgress(): Result<List<ScamGymProgressRecord>> = safeApiCall {
        service().listScamGymProgress().map { dto ->
            ScamGymProgressRecord(
                id = dto.id,
                userId = dto.userId,
                scenarioId = dto.scenarioId,
                selectedChoice = dto.selectedChoice,
                correct = dto.correct,
                completedAt = dto.completedAt
            )
        }
    }

    suspend fun saveScamGymProgress(
        scenarioId: String,
        selectedChoice: String,
        correct: Boolean
    ): Result<String> = safeApiCall {
        service().saveScamGymProgress(
            ScamGymProgressBody(
                scenarioId = scenarioId,
                selectedChoice = selectedChoice,
                correct = correct
            )
        ).id
    }

    // --- After Kit Incident Reports ---

    suspend fun fetchIncidentReports(): Result<List<IncidentReportRecord>> = safeApiCall {
        service().listIncidents().map { dto ->
            IncidentReportRecord(
                id = dto.id,
                userId = dto.userId,
                suspectIdentifier = dto.suspectIdentifier,
                identifierType = dto.identifierType,
                scamCategory = dto.scamCategory,
                maskedDescription = dto.maskedDescription,
                amountLostInr = dto.amountLostInr,
                status = dto.status,
                sharedToReputation = dto.sharedToReputation,
                createdAt = dto.createdAt
            )
        }
    }

    suspend fun submitIncidentReport(
        suspectIdentifier: String,
        identifierType: IdentifierType,
        scamCategory: String,
        rawDescription: String,
        amountLostInr: Double,
        shareToReputation: Boolean
    ): Result<String> = safeApiCall {
        val maskedDesc = PrivacyMasker.maskSensitiveText(rawDescription).maskedText
        service().submitIncident(
            RemoteIncidentRequest(
                suspectIdentifier = suspectIdentifier.trim(),
                identifierType = identifierType.name,
                scamCategory = scamCategory,
                maskedDescription = maskedDesc.ifBlank { "Reported via PaySaathi After Kit" },
                amountLostInr = amountLostInr,
                shareToReputation = shareToReputation
            )
        ).id
    }

    suspend fun markIncidentResolved(reportId: String): Result<Unit> = safeApiCall {
        service().resolveIncident(reportId)
        Unit
    }

    // --- Reputation & Patterns ---

    suspend fun fetchCommunityReputation(): Result<List<ScamReputationRecord>> = safeApiCall {
        service().listReputation().map { dto ->
            ScamReputationRecord(
                id = dto.identifierKey,
                identifierDisplay = dto.identifierDisplay,
                identifierType = dto.identifierType,
                primaryCategory = dto.primaryCategory,
                reportCount = dto.reportCount
            )
        }
    }

    suspend fun lookupReputation(rawIdentifier: String): Result<ScamReputationRecord?> = safeApiCall {
        val normalizedKey = PrivacyMasker.normalizeIdentifierKey(rawIdentifier)
        val dto = service().getReputation(normalizedKey)
        if (!dto.found) {
            null
        } else {
            ScamReputationRecord(
                id = dto.identifierKey,
                identifierDisplay = dto.identifierDisplay,
                identifierType = dto.identifierType,
                primaryCategory = dto.primaryCategory,
                reportCount = dto.reportCount
            )
        }
    }

    suspend fun fetchFraudPatterns(): Result<List<FraudPatternCount>> = safeApiCall {
        service().getFraudPatterns().map { dto ->
            FraudPatternCount(
                categoryCode = dto.categoryCode,
                label = ScamCategories.displayLabel(dto.categoryCode),
                count = dto.count
            )
        }
    }

    private suspend fun <T> safeApiCall(block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            val detail = parseHttpDetail(e)
            Result.failure(Exception(detail))
        } catch (e: SocketTimeoutException) {
            Result.failure(Exception("Server took too long to respond. Please check your FastAPI server and try again."))
        } catch (e: ConnectException) {
            Result.failure(
                Exception("Cannot reach the PaySaathi backend server (${currentBaseUrl()}). Make sure FastAPI is running and reachable.")
            )
        } catch (e: UnknownHostException) {
            Result.failure(
                Exception("Cannot resolve server host (${currentBaseUrl()}). Check your internet connection or FastAPI Server URL.")
            )
        } catch (e: IOException) {
            Result.failure(Exception(e.localizedMessage ?: "Network error while contacting PaySaathi server."))
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Unexpected error communicating with PaySaathi server."))
        }
    }

    private fun parseHttpDetail(e: HttpException): String {
        val rawBody = runCatching { e.response()?.errorBody()?.string() }.getOrNull().orEmpty()
        if (rawBody.isNotBlank()) {
            val parsed = runCatching {
                val json = JSONObject(rawBody)
                json.optString("detail").takeIf { it.isNotBlank() }
            }.getOrNull()
            if (!parsed.isNullOrBlank()) return parsed
        }
        return when (e.code()) {
            401 -> "Your session has expired. Please sign in again."
            429 -> "Too many requests. Please wait a moment before trying again."
            502 -> "The SMS provider could not deliver the verification message. Please check the number and try again."
            503 -> "SMS OTP service is not configured on the backend server yet. Check backend/.env SMS provider settings."
            else -> "Server returned error HTTP ${e.code()}. Please try again."
        }
    }
}
