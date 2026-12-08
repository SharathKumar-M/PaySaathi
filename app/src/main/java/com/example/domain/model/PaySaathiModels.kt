package com.example.domain.model

enum class RiskLevel {
    GREEN,
    AMBER,
    RED;

    companion object {
        fun fromRaw(raw: String?): RiskLevel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AMBER
    }
}

enum class IdentifierType {
    UPI,
    PHONE,
    HANDLE;

    companion object {
        fun fromRaw(raw: String?): IdentifierType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UPI

        /** Phase 9 automated evidence validation strictly supports UPI and PHONE. */
        val reportSupportedTypes: List<IdentifierType> = listOf(UPI, PHONE)
    }
}

enum class EvidenceKind(val code: String, val label: String) {
    UPI_QR("UPI_QR", "UPI QR Image"),
    PAYMENT_RECEIPT("PAYMENT_RECEIPT", "Payment Receipt"),
    CHAT_SCREENSHOT("CHAT_SCREENSHOT", "WhatsApp / Chat Screenshot"),
    SMS_SCREENSHOT("SMS_SCREENSHOT", "SMS Screenshot"),
    CALL_LOG_SCREENSHOT("CALL_LOG_SCREENSHOT", "Call Log Screenshot"),
    OTHER("OTHER", "Other Supporting Image");

    companion object {
        fun fromRaw(raw: String?): EvidenceKind =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

enum class ReportRiskLevel(val label: String) {
    NO_REPORTS("No Reports"),
    LOW_REPORTS("Low Reports"),
    CAUTION("Caution"),
    HIGH_REPORT_BASED_RISK("High Report-Based Risk");

    companion object {
        fun fromCount(uniqueReporters: Long): ReportRiskLevel = when {
            uniqueReporters >= 5L -> HIGH_REPORT_BASED_RISK
            uniqueReporters >= 3L -> CAUTION
            uniqueReporters >= 1L -> LOW_REPORTS
            else -> NO_REPORTS
        }

        fun fromRaw(raw: String?, fallbackCount: Long = 0L): ReportRiskLevel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fromCount(fallbackCount)
    }
}

enum class PressureFlag(val code: String) {
    URGENCY_CALL("URGENCY_CALL"),
    RECEIVE_PIN_TRAP("RECEIVE_PIN_TRAP"),
    AUTHORITY_THREAT("AUTHORITY_THREAT"),
    REMOTE_ACCESS_APP("REMOTE_ACCESS_APP"),
    UNKNOWN_COLLECT_REQUEST("UNKNOWN_COLLECT_REQUEST")
}

object ScamCategories {
    val all = listOf(
        "UPI_COLLECT_TRAP",
        "QR_SCAM",
        "RECEIVE_PIN_TRAP",
        "KYC_EXPIRED",
        "ELECTRICITY_DISCONNECT",
        "DIGITAL_ARREST",
        "FAKE_REFUND_PIN",
        "LOTTERY_REWARD",
        "IMPERSONATION_FAMILY",
        "REMOTE_ACCESS_SCAM",
        "PHISHING_LINK",
        "OTHER"
    )

    fun displayLabel(code: String): String = when (code) {
        "UPI_COLLECT_TRAP" -> "Fake UPI Collect / Request"
        "QR_SCAM" -> "QR Code Payment Scam"
        "RECEIVE_PIN_TRAP" -> "Enter UPI PIN to Receive Money"
        "KYC_EXPIRED" -> "Bank / SIM KYC Freeze Scam"
        "ELECTRICITY_DISCONNECT" -> "Electricity Bill Cutoff Threat"
        "DIGITAL_ARREST" -> "Fake Police / Digital Arrest"
        "FAKE_REFUND_PIN" -> "Fake Refund (Enter PIN to Receive)"
        "LOTTERY_REWARD" -> "Fake Lottery / Cashback Reward"
        "IMPERSONATION_FAMILY" -> "Fake Relative Emergency"
        "REMOTE_ACCESS_SCAM" -> "Screen-Sharing App Trap"
        "PHISHING_LINK" -> "Suspicious Link / APK"
        "NONE" -> "No Fraud Pattern Detected"
        else -> "Other Suspicious Activity"
    }
}

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

data class AuthSession(
    val userId: String,
    val phoneE164: String = "",
    val email: String? = null,
    val countryIso: String = "IN",
    val displayName: String = "PaySaathi Member",
    val preferredLanguage: String = "en"
)

data class PaymentCheckRecord(
    val id: String = "",
    val userId: String = "",
    val upiId: String = "",
    val payeeName: String = "",
    val amountInr: Double = 0.0,
    val inputMode: String = "MANUAL",
    val pressureFlags: List<String> = emptyList(),
    val riskLevel: String = "AMBER",
    val riskScore: Long = 0L,
    val reasons: List<String> = emptyList(),
    val createdAt: String? = null
)

data class MessageAnalysisRecord(
    val id: String = "",
    val userId: String = "",
    val maskedExcerpt: String = "",
    val sourceType: String = "TEXT",
    val riskLevel: String = "AMBER",
    val fraudPattern: String = "NONE",
    val summary: String = "",
    val redFlags: List<String> = emptyList(),
    val recommendedAction: String = "",
    val maskedCount: Long = 0L,
    val createdAt: String? = null
)

data class IncidentReportRecord(
    val id: String = "",
    val userId: String = "",
    val suspectIdentifier: String = "",
    val identifierType: String = "UPI",
    val scamCategory: String = "OTHER",
    val maskedDescription: String = "",
    val amountLostInr: Double = 0.0,
    val status: String = "SUBMITTED",
    val sharedToReputation: Boolean = true,
    val createdAt: String? = null
)

data class ScamGymProgressRecord(
    val id: String = "",
    val userId: String = "",
    val scenarioId: String = "",
    val selectedChoice: String = "",
    val correct: Boolean = false,
    val completedAt: String? = null
)

data class ScamReputationRecord(
    val id: String = "",
    val identifierDisplay: String = "",
    val identifierType: String = "UPI",
    val primaryCategory: String = "OTHER",
    val reportCount: Long = 0L,
    val uniqueReporters: Long = reportCount,
    val reportRiskLevel: ReportRiskLevel = ReportRiskLevel.fromCount(uniqueReporters)
)

data class UpiQrPayload(
    val upiId: String,
    val payeeName: String = "",
    val amount: String = "",
    val currency: String = "INR",
    val currencySuppliedInQr: Boolean = false,
    val merchantCategoryCode: String = "",
    val transactionRef: String = "",
    val note: String = "",
    val paymentMode: String = "",
    val orgId: String = "",
    val sign: String = "",
    val url: String = "",
    val rawUri: String
)

data class PayGuardAssessment(
    val upiId: String,
    val payeeName: String,
    val amountInr: Double,
    val inputMode: String,
    val pressureFlags: List<PressureFlag>,
    val riskLevel: RiskLevel,
    val riskScore: Int,
    val reasons: List<String>,
    val communityReports: Long,
    val unreportedPayee: Boolean,
    val recommendedGuidance: String,
    val sourceEngine: String,
    val mlApplicable: Boolean = false,
    val mlProbability: Float? = null,
    val uniqueReporters: Long = communityReports,
    val reportRiskLevel: ReportRiskLevel = ReportRiskLevel.fromCount(uniqueReporters)
)

data class SelectedEvidenceItem(
    val id: String,
    val uriString: String,
    val kind: EvidenceKind,
    val mimeType: String,
    val sizeBytes: Long,
    val isFromCamera: Boolean = false
)

data class ValidationFieldError(
    val field: String,
    val code: String,
    val message: String
)

data class EvidenceValidationReportResult(
    val validationPassed: Boolean,
    val reportSaved: Boolean,
    val duplicate: Boolean = false,
    val identifierType: String = "UPI",
    val validationChecks: Map<String, Boolean> = emptyMap(),
    val qrUpiId: String? = null,
    val uniqueReporters: Long = 0L,
    val reportRiskLevel: ReportRiskLevel = ReportRiskLevel.NO_REPORTS,
    val message: String = "",
    val errors: List<ValidationFieldError> = emptyList()
)

data class MessageExplanationResult(
    val maskedExcerpt: String,
    val sourceType: String,
    val riskLevel: RiskLevel,
    val fraudPattern: String,
    val summary: String,
    val redFlags: List<String>,
    val recommendedAction: String,
    val maskedCount: Int
)

data class FraudPatternCount(
    val categoryCode: String,
    val label: String,
    val count: Int
)

data class SaathiChatMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val maskedCount: Int = 0,
    val streaming: Boolean = false
)
