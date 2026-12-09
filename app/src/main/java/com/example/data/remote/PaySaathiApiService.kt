package com.example.data.remote

import com.example.BuildConfig
import com.example.core.security.SessionTokenStorage
import com.example.domain.model.AuthSession
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import okhttp3.Route
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

// --- Auth DTOs ---

@JsonClass(generateAdapter = true)
data class FirebaseExchangeBody(
    @Json(name = "id_token") val idToken: String,
    @Json(name = "display_name") val displayName: String? = null,
    @Json(name = "preferred_language") val preferredLanguage: String = "en",
    @Json(name = "device_label") val deviceLabel: String = "Android Device"
)

@JsonClass(generateAdapter = true)
data class UserProfileDto(
    @Json(name = "id") val id: String,
    @Json(name = "firebase_uid") val firebaseUid: String? = null,
    @Json(name = "email") val email: String? = null,
    @Json(name = "phone_e164") val phoneE164: String? = null,
    @Json(name = "country_iso") val countryIso: String = "IN",
    @Json(name = "display_name") val displayName: String = "PaySaathi Member",
    @Json(name = "preferred_language") val preferredLanguage: String = "en",
    @Json(name = "is_phone_verified") val isPhoneVerified: Boolean = true
)

@JsonClass(generateAdapter = true)
data class AuthTokenResponse(
    @Json(name = "access_token") val accessToken: String,
    @Json(name = "refresh_token") val refreshToken: String,
    @Json(name = "token_type") val tokenType: String,
    @Json(name = "expires_in_seconds") val expiresInSeconds: Int,
    @Json(name = "is_new_user") val isNewUser: Boolean = false,
    @Json(name = "user") val user: UserProfileDto
)

@JsonClass(generateAdapter = true)
data class RefreshTokenBody(
    @Json(name = "refresh_token") val refreshToken: String,
    @Json(name = "device_label") val deviceLabel: String = "Android Device"
)

@JsonClass(generateAdapter = true)
data class LogoutBody(
    @Json(name = "refresh_token") val refreshToken: String
)

@JsonClass(generateAdapter = true)
data class UserProfileUpdateBody(
    @Json(name = "display_name") val displayName: String? = null,
    @Json(name = "preferred_language") val preferredLanguage: String? = null
)

@JsonClass(generateAdapter = true)
data class DemoOtpRequestQuery(
    @Json(name = "phone_e164") val phoneE164: String
)

@JsonClass(generateAdapter = true)
data class DemoOtpRequestResponse(
    @Json(name = "status") val status: String,
    @Json(name = "demo_otp") val demoOtp: String? = null,
    @Json(name = "phone_e164") val phoneE164: String
)

@JsonClass(generateAdapter = true)
data class DemoOtpVerifyBody(
    @Json(name = "phone_e164") val phoneE164: String,
    @Json(name = "otp") val otp: String,
    @Json(name = "display_name") val displayName: String? = null,
    @Json(name = "preferred_language") val preferredLanguage: String = "en",
    @Json(name = "device_label") val deviceLabel: String = "Android Device"
)

// --- Domain DTOs ---

@JsonClass(generateAdapter = true)
data class RemoteRiskRequest(
    @Json(name = "upi_id") val upiId: String,
    @Json(name = "payee_name") val payeeName: String,
    @Json(name = "amount_inr") val amountInr: Double,
    @Json(name = "input_mode") val inputMode: String,
    @Json(name = "pressure_flags") val pressureFlags: List<String>,
    @Json(name = "scan_timestamp") val scanTimestamp: String? = null
)

@JsonClass(generateAdapter = true)
data class RemoteRiskResponse(
    @Json(name = "risk_level") val riskLevel: String,
    @Json(name = "risk_score") val riskScore: Int,
    @Json(name = "community_reports") val communityReports: Long,
    @Json(name = "unreported_payee") val unreportedPayee: Boolean,
    @Json(name = "reasons") val reasons: List<String>,
    @Json(name = "guidance") val guidance: String,
    @Json(name = "model_version") val modelVersion: String,
    @Json(name = "ml_applicable") val mlApplicable: Boolean? = false,
    @Json(name = "ml_probability") val mlProbability: Float? = null,
    @Json(name = "unique_reporters") val uniqueReporters: Long? = null,
    @Json(name = "report_risk_level") val reportRiskLevel: String? = null
)

@JsonClass(generateAdapter = true)
data class PaymentCheckSaveBody(
    @Json(name = "upi_id") val upiId: String,
    @Json(name = "payee_name") val payeeName: String,
    @Json(name = "amount_inr") val amountInr: Double,
    @Json(name = "input_mode") val inputMode: String,
    @Json(name = "pressure_flags") val pressureFlags: List<String>,
    @Json(name = "risk_level") val riskLevel: String,
    @Json(name = "risk_score") val riskScore: Int,
    @Json(name = "reasons") val reasons: List<String>
)

@JsonClass(generateAdapter = true)
data class PaymentCheckDto(
    @Json(name = "id") val id: String,
    @Json(name = "user_id") val userId: String,
    @Json(name = "upi_id") val upiId: String,
    @Json(name = "payee_name") val payeeName: String,
    @Json(name = "amount_inr") val amountInr: Double,
    @Json(name = "input_mode") val inputMode: String,
    @Json(name = "pressure_flags") val pressureFlags: List<String>,
    @Json(name = "risk_level") val riskLevel: String,
    @Json(name = "risk_score") val riskScore: Long,
    @Json(name = "reasons") val reasons: List<String>,
    @Json(name = "created_at") val createdAt: String? = null
)

@JsonClass(generateAdapter = true)
data class MessageAnalysisCreateBody(
    @Json(name = "masked_excerpt") val maskedExcerpt: String,
    @Json(name = "source_type") val sourceType: String,
    @Json(name = "risk_level") val riskLevel: String,
    @Json(name = "fraud_pattern") val fraudPattern: String,
    @Json(name = "summary") val summary: String,
    @Json(name = "red_flags") val redFlags: List<String>,
    @Json(name = "recommended_action") val recommendedAction: String,
    @Json(name = "masked_count") val maskedCount: Int
)

@JsonClass(generateAdapter = true)
data class MessageAnalysisDto(
    @Json(name = "id") val id: String,
    @Json(name = "user_id") val userId: String,
    @Json(name = "masked_excerpt") val maskedExcerpt: String,
    @Json(name = "source_type") val sourceType: String,
    @Json(name = "risk_level") val riskLevel: String,
    @Json(name = "fraud_pattern") val fraudPattern: String,
    @Json(name = "summary") val summary: String,
    @Json(name = "red_flags") val redFlags: List<String>,
    @Json(name = "recommended_action") val recommendedAction: String,
    @Json(name = "masked_count") val maskedCount: Long,
    @Json(name = "created_at") val createdAt: String? = null
)

@JsonClass(generateAdapter = true)
data class ScamGymProgressBody(
    @Json(name = "scenario_id") val scenarioId: String,
    @Json(name = "selected_choice") val selectedChoice: String,
    @Json(name = "correct") val correct: Boolean
)

@JsonClass(generateAdapter = true)
data class ScamGymProgressDto(
    @Json(name = "id") val id: String,
    @Json(name = "user_id") val userId: String,
    @Json(name = "scenario_id") val scenarioId: String,
    @Json(name = "selected_choice") val selectedChoice: String,
    @Json(name = "correct") val correct: Boolean,
    @Json(name = "completed_at") val completedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class RemoteReputationResponse(
    @Json(name = "identifier_key") val identifierKey: String,
    @Json(name = "identifier_display") val identifierDisplay: String,
    @Json(name = "identifier_type") val identifierType: String = "UPI",
    @Json(name = "primary_category") val primaryCategory: String,
    @Json(name = "report_count") val reportCount: Long,
    @Json(name = "unique_reporters") val uniqueReporters: Long? = null,
    @Json(name = "report_risk_level") val reportRiskLevel: String? = null,
    @Json(name = "found") val found: Boolean = true
)

@JsonClass(generateAdapter = true)
data class ValidationErrorDto(
    @Json(name = "field") val field: String = "",
    @Json(name = "code") val code: String = "",
    @Json(name = "message") val message: String = ""
)

@JsonClass(generateAdapter = true)
data class EvidenceValidationResponseDto(
    @Json(name = "validation_passed") val validationPassed: Boolean = false,
    @Json(name = "report_saved") val reportSaved: Boolean = false,
    @Json(name = "duplicate") val duplicate: Boolean = false,
    @Json(name = "identifier_type") val identifierType: String? = null,
    @Json(name = "validation_checks") val validationChecks: Map<String, Any>? = null,
    @Json(name = "unique_reporters") val uniqueReporters: Long? = null,
    @Json(name = "report_risk_level") val reportRiskLevel: String? = null,
    @Json(name = "message") val message: String? = null,
    @Json(name = "errors") val errors: List<ValidationErrorDto>? = null
)

@JsonClass(generateAdapter = true)
data class IncidentReportDto(
    @Json(name = "id") val id: String,
    @Json(name = "user_id") val userId: String,
    @Json(name = "suspect_identifier") val suspectIdentifier: String,
    @Json(name = "identifier_type") val identifierType: String,
    @Json(name = "scam_category") val scamCategory: String,
    @Json(name = "masked_description") val maskedDescription: String,
    @Json(name = "amount_lost_inr") val amountLostInr: Double,
    @Json(name = "status") val status: String,
    @Json(name = "shared_to_reputation") val sharedToReputation: Boolean,
    @Json(name = "created_at") val createdAt: String? = null
)

@JsonClass(generateAdapter = true)
data class IdResponse(
    @Json(name = "id") val id: String,
    @Json(name = "status") val status: String? = null
)

@JsonClass(generateAdapter = true)
data class StatusResponse(
    @Json(name = "status") val status: String
)

@JsonClass(generateAdapter = true)
data class FraudPatternDto(
    @Json(name = "category_code") val categoryCode: String,
    @Json(name = "count") val count: Int
)

interface PaySaathiAuthRefreshApi {
    @POST("api/v1/auth/refresh")
    fun refreshBlocking(@Body body: RefreshTokenBody): Call<AuthTokenResponse>
}

interface PaySaathiApiService {
    @POST("api/v1/auth/firebase/exchange")
    suspend fun exchangeFirebaseToken(@Body body: FirebaseExchangeBody): AuthTokenResponse

    @POST("api/v1/auth/demo-otp/request")
    suspend fun requestDemoOtp(@Body body: DemoOtpRequestQuery): DemoOtpRequestResponse

    @POST("api/v1/auth/demo-otp/verify")
    suspend fun verifyDemoOtp(@Body body: DemoOtpVerifyBody): AuthTokenResponse

    @POST("api/v1/auth/logout")
    suspend fun logout(@Body body: LogoutBody): StatusResponse

    @GET("api/v1/auth/me")
    suspend fun getMe(): UserProfileDto

    @PATCH("api/v1/users/me")
    suspend fun updateMe(@Body body: UserProfileUpdateBody): UserProfileDto

    @POST("api/v1/risk/evaluate")
    suspend fun evaluatePaymentRisk(@Body request: RemoteRiskRequest): RemoteRiskResponse

    @GET("api/v1/risk/checks")
    suspend fun listPaymentChecks(): List<PaymentCheckDto>

    @POST("api/v1/risk/checks")
    suspend fun savePaymentCheck(@Body request: PaymentCheckSaveBody): IdResponse

    @GET("api/v1/messages")
    suspend fun listMessageAnalyses(): List<MessageAnalysisDto>

    @POST("api/v1/messages")
    suspend fun saveMessageAnalysis(@Body request: MessageAnalysisCreateBody): IdResponse

    @GET("api/v1/scam-gym/progress")
    suspend fun listScamGymProgress(): List<ScamGymProgressDto>

    @POST("api/v1/scam-gym/progress")
    suspend fun saveScamGymProgress(@Body request: ScamGymProgressBody): IdResponse

    @GET("api/v1/reputation")
    suspend fun listReputation(): List<RemoteReputationResponse>

    @GET("api/v1/reputation/{identifierKey}")
    suspend fun getReputation(@Path("identifierKey") identifierKey: String): RemoteReputationResponse

    @GET("api/v1/incidents")
    suspend fun listIncidents(): List<IncidentReportDto>

    @Multipart
    @POST("api/v1/incidents/validate-and-submit")
    suspend fun validateAndSubmitIncident(
        @Part("suspect_identifier") suspectIdentifier: RequestBody,
        @Part("identifier_type") identifierType: RequestBody,
        @Part("scam_category") scamCategory: RequestBody,
        @Part("incident_datetime") incidentDatetime: RequestBody?,
        @Part("incident_description") incidentDescription: RequestBody,
        @Part("payment_made") paymentMade: RequestBody,
        @Part("amount_lost_inr") amountLostInr: RequestBody?,
        @Part("transaction_reference") transactionReference: RequestBody?,
        @Part("share_to_reputation") shareToReputation: RequestBody,
        @Part("evidence_kind") evidenceKind: RequestBody,
        @Part evidenceKinds: List<MultipartBody.Part>,
        @Part evidenceFiles: List<MultipartBody.Part>
    ): EvidenceValidationResponseDto

    @PATCH("api/v1/incidents/{incidentId}/resolve")
    suspend fun resolveIncident(@Path("incidentId") incidentId: String): IdResponse

    @GET("api/v1/patterns")
    suspend fun getFraudPatterns(): List<FraudPatternDto>
}

/**
 * Single cached Retrofit + OkHttp client with configurable FastAPI URL,
 * Bearer JWT auth header injection, and automatic synchronized token refresh on HTTP 401.
 */
class PaySaathiApiClient(
    private val sessionStore: SessionTokenStorage
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val lock = Any()
    private var cachedBaseUrl: String? = null
    private var cachedService: PaySaathiApiService? = null

    fun normalizeBaseUrl(raw: String): String? {
        val clean = raw.trim()
        if (clean.isBlank()) return null
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) return null
        return if (clean.endsWith("/")) clean else "$clean/"
    }

    fun getService(rawBaseUrl: String): PaySaathiApiService {
        val normalized = normalizeBaseUrl(rawBaseUrl)
            ?: throw IllegalArgumentException(
                "Please enter a valid FastAPI server URL starting with http:// or https://"
            )
        synchronized(lock) {
            val existing = cachedService
            if (existing != null && cachedBaseUrl == normalized) {
                return existing
            }
            val built = buildService(normalized)
            cachedBaseUrl = normalized
            cachedService = built
            return built
        }
    }

    private fun buildService(normalizedUrl: String): PaySaathiApiService {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
            redactHeader("Authorization")
        }

        val refreshClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        val refreshApi = Retrofit.Builder()
            .baseUrl(normalizedUrl)
            .client(refreshClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(PaySaathiAuthRefreshApi::class.java)

        val authHeaderInterceptor = Interceptor { chain ->
            val original = chain.request()
            val path = original.url.encodedPath
            val isPublicAuth = isPublicOrRefreshAuthPath(path)
            val accessToken = sessionStore.getAccessToken()
            val request = if (!isPublicAuth && !accessToken.isNullOrBlank()) {
                original.newBuilder()
                    .header("Authorization", "Bearer $accessToken")
                    .build()
            } else {
                original
            }
            chain.proceed(request)
        }

        val tokenAuthenticator = object : Authenticator {
            private val refreshLock = Any()

            override fun authenticate(route: Route?, response: Response): Request? {
                val path = response.request.url.encodedPath
                if (!shouldAttemptTokenRefresh(path)) return null
                if (responseCount(response) >= 2) return null

                synchronized(refreshLock) {
                    val requestAuthHeader = response.request.header("Authorization")
                    val latestAccess = sessionStore.getAccessToken()
                    if (!latestAccess.isNullOrBlank() && requestAuthHeader != "Bearer $latestAccess") {
                        return response.request.newBuilder()
                            .header("Authorization", "Bearer $latestAccess")
                            .build()
                    }

                    val refreshToken = sessionStore.getRefreshToken()
                    if (refreshToken.isNullOrBlank()) {
                        sessionStore.clearSession()
                        return null
                    }

                    val refreshed = runCatching {
                        refreshApi.refreshBlocking(RefreshTokenBody(refreshToken = refreshToken)).execute()
                    }.getOrNull()

                    if (refreshed != null && refreshed.isSuccessful) {
                        val body = refreshed.body()
                        if (body != null) {
                            sessionStore.saveAuthenticatedSession(
                                accessToken = body.accessToken,
                                refreshToken = body.refreshToken,
                                session = AuthSession(
                                    userId = body.user.id,
                                    phoneE164 = body.user.phoneE164 ?: "",
                                    email = body.user.email,
                                    countryIso = body.user.countryIso,
                                    displayName = body.user.displayName,
                                    preferredLanguage = body.user.preferredLanguage
                                )
                            )
                            return response.request.newBuilder()
                                .header("Authorization", "Bearer ${body.accessToken}")
                                .build()
                        }
                    }

                    sessionStore.clearSession()
                    return null
                }
            }

            private fun responseCount(response: Response): Int {
                var count = 1
                var prior = response.priorResponse
                while (prior != null) {
                    count++
                    prior = prior.priorResponse
                }
                return count
            }
        }

        val okHttp = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(authHeaderInterceptor)
            .addInterceptor(logging)
            .authenticator(tokenAuthenticator)
            .build()

        return Retrofit.Builder()
            .baseUrl(normalizedUrl)
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(PaySaathiApiService::class.java)
    }

    companion object {
        internal fun isPublicOrRefreshAuthPath(path: String): Boolean {
            val normalized = path.trimEnd('/')
            return normalized.endsWith("/api/v1/auth/firebase/exchange") ||
                normalized.endsWith("/api/v1/auth/demo-otp/request") ||
                normalized.endsWith("/api/v1/auth/demo-otp/verify") ||
                normalized.endsWith("/api/v1/auth/refresh") ||
                normalized.endsWith("/api/v1/auth/logout")
        }

        internal fun shouldAttemptTokenRefresh(path: String): Boolean =
            !isPublicOrRefreshAuthPath(path)
    }
}
