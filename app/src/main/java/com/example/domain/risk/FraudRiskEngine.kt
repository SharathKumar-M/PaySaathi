package com.example.domain.risk

import com.example.domain.model.PayGuardAssessment
import com.example.domain.model.PressureFlag
import com.example.domain.model.RiskLevel
import com.example.domain.model.ScamReputationRecord
import com.example.domain.model.UpiQrPayload
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Parses standard NPCI UPI QR URIs (upi://pay?pa=...&pn=...&am=...&tn=...)
 * and evaluates payment fraud risk using a transparent feature-weighted logistic
 * model combined with live community Scam Reputation Database lookup.
 *
 * STRICT DATA INTEGRITY RULE:
 * Never labels an unreported payee as "safe". Unreported payees with zero risk flags
 * explicitly carry `unreportedPayee = true` and caution guidance to verify the recipient.
 */
object FraudRiskEngine {

    private val upiRegex = Regex("^[a-zA-Z0-9._\\-]{2,256}@[a-zA-Z]{2,64}$")
    private val suspiciousHandleKeywords = listOf(
        "kyc", "refund", "cashback", "lottery", "reward", "helpline", "support",
        "customercare", "electricity", "bescom", "cbi", "police", "rbi", "pension",
        "claim", "prize", "win", "offer", "verify", "urgent"
    )

    fun parseUpiQr(rawValue: String): UpiQrPayload? {
        val trimmed = rawValue.trim()
        if (trimmed.isBlank()) return null

        val lower = trimmed.lowercase()
        val hasUpiScheme = lower.startsWith("upi://") || lower.startsWith("upi:") || lower.startsWith("payto://")
        val hasPaParam = lower.contains("pa=") || lower.contains("payeeaddress=") || lower.contains("vpa=")

        if (!hasUpiScheme && !hasPaParam) return null

        val queryString = if (trimmed.contains('?')) {
            trimmed.substring(trimmed.indexOf('?') + 1)
        } else if (trimmed.contains('/')) {
            val idx = trimmed.indexOf("pay/")
            if (idx != -1) trimmed.substring(idx + 4) else trimmed
        } else {
            trimmed
        }

        val params = mutableMapOf<String, String>()
        val delimiters = charArrayOf('&', ';', ',')
        queryString.split(*delimiters).forEach { pair ->
            val parts = pair.split("=", limit = 2)
            if (parts.size == 2) {
                val key = parts[0].trim().lowercase()
                val rawVal = parts[1].trim()
                val decodedVal = try {
                    java.net.URLDecoder.decode(rawVal, "UTF-8")
                } catch (_: Exception) {
                    rawVal
                }
                params[key] = decodedVal
            }
        }

        val pa = params["pa"]?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: params["payeeaddress"]?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: params["vpa"]?.trim()
            ?.takeIf { it.isNotBlank() }
            .orEmpty()

        if (pa.isBlank()) return null

        val rawCu = params["cu"]?.trim() ?: params["currency"]?.trim().orEmpty()
        val currencySupplied = rawCu.isNotBlank()
        val currencyVal = if (currencySupplied) rawCu.uppercase() else "INR"

        return UpiQrPayload(
            upiId = pa,
            payeeName = params["pn"]?.trim() ?: params["payeename"]?.trim().orEmpty(),
            amount = params["am"]?.trim() ?: params["amount"]?.trim().orEmpty(),
            currency = currencyVal,
            currencySuppliedInQr = currencySupplied,
            merchantCategoryCode = params["mc"]?.trim() ?: params["merchantcode"]?.trim().orEmpty(),
            transactionRef = params["tr"]?.trim() ?: params["transactionref"]?.trim().orEmpty(),
            note = params["tn"]?.trim() ?: params["note"]?.trim() ?: params["transactionnote"]?.trim().orEmpty(),
            paymentMode = params["mode"]?.trim().orEmpty(),
            orgId = params["orgid"]?.trim() ?: params["org_id"]?.trim().orEmpty(),
            sign = params["sign"]?.trim().orEmpty(),
            url = params["url"]?.trim().orEmpty(),
            rawUri = trimmed
        )
    }

    fun isValidUpiFormat(upiId: String): Boolean = upiRegex.matches(upiId.trim())

    fun evaluate(
        upiId: String,
        payeeName: String,
        amountInr: Double,
        inputMode: String,
        pressureFlags: List<PressureFlag>,
        reputationRecord: ScamReputationRecord?
    ): PayGuardAssessment {
        val cleanUpi = upiId.trim().lowercase()
        val reasons = mutableListOf<String>()

        // Feature weights matching the FastAPI Logistic Regression + Random Forest risk model
        var logit = -1.65

        val communityReports = reputationRecord?.reportCount ?: 0L
        val unreported = communityReports == 0L

        if (communityReports >= 1L) {
            logit += 3.8 + (communityReports.coerceAtMost(10L) * 0.25)
            reasons.add(
                "Reported $communityReports time(s) in PaySaathi Community Scam Database (${reputationRecord?.primaryCategory ?: "FRAUD"})."
            )
        }

        if (PressureFlag.RECEIVE_PIN_TRAP in pressureFlags) {
            logit += 4.2
            reasons.add("Critical Scam Rule: You NEVER need to enter your UPI PIN or scan a QR code to RECEIVE money.")
        }

        if (PressureFlag.REMOTE_ACCESS_APP in pressureFlags) {
            logit += 4.0
            reasons.add("Screen-sharing apps (AnyDesk / TeamViewer / QuickSupport) let scammers steal your banking OTPs and money.")
        }

        if (PressureFlag.AUTHORITY_THREAT in pressureFlags) {
            logit += 3.4
            reasons.add("Government, Police, CBI, Banks, and Electricity Boards never demand immediate UPI transfers on a phone call.")
        }

        if (PressureFlag.URGENCY_CALL in pressureFlags) {
            logit += 2.2
            reasons.add("Urgency on an active phone call is a classic social-engineering pressure tactic. Hang up and take a calm breath.")
        }

        if (PressureFlag.UNKNOWN_COLLECT_REQUEST in pressureFlags) {
            logit += 2.5
            reasons.add("Approving a UPI Collect Request ALWAYS deducts money from your bank account.")
        }

        val matchedKeywords = suspiciousHandleKeywords.filter { kw ->
            cleanUpi.contains(kw) || payeeName.lowercase().contains(kw)
        }
        if (matchedKeywords.isNotEmpty()) {
            logit += 1.9
            reasons.add("Payee handle or name contains high-risk impersonation wording (${matchedKeywords.take(3).joinToString(", ")}).")
        }

        if (!isValidUpiFormat(cleanUpi)) {
            logit += 1.4
            reasons.add("Identifier does not match a standard verified UPI VPA format (name@bank).")
        }

        if (amountInr >= 10000.0) {
            logit += 0.95
            reasons.add("Higher payment amount (₹${amountInr.roundToInt()}): double-check the recipient with a trusted family member.")
        } else if (amountInr >= 2000.0) {
            logit += 0.35
        }

        val probability = 1.0 / (1.0 + exp(-logit))
        val score = (probability * 100.0).roundToInt().coerceIn(5, 99)

        val riskLevel = when {
            communityReports >= 1L ||
                PressureFlag.RECEIVE_PIN_TRAP in pressureFlags ||
                PressureFlag.REMOTE_ACCESS_APP in pressureFlags ||
                PressureFlag.AUTHORITY_THREAT in pressureFlags ||
                score >= 65 -> RiskLevel.RED

            pressureFlags.isNotEmpty() ||
                matchedKeywords.isNotEmpty() ||
                !isValidUpiFormat(cleanUpi) ||
                amountInr >= 5000.0 ||
                score >= 35 -> RiskLevel.AMBER

            else -> RiskLevel.GREEN
        }

        if (unreported) {
            reasons.add("No community reports found yet. Unreported does NOT mean safe — always confirm the real recipient name.")
        }

        val guidance = when (riskLevel) {
            RiskLevel.RED -> "STOP immediately. Do NOT enter your UPI PIN, do NOT approve any collect request, and end the call."
            RiskLevel.AMBER -> "Pause and verify. Call the person or official organization using a trusted saved number before paying."
            RiskLevel.GREEN -> "No scam reports or pressure signals detected. Still confirm the exact payee name before paying on your UPI app."
        }

        return PayGuardAssessment(
            upiId = cleanUpi,
            payeeName = payeeName.trim(),
            amountInr = amountInr.coerceAtLeast(0.0),
            inputMode = inputMode,
            pressureFlags = pressureFlags,
            riskLevel = riskLevel,
            riskScore = score,
            reasons = reasons.take(10),
            communityReports = communityReports,
            unreportedPayee = unreported,
            recommendedGuidance = guidance,
            sourceEngine = "PaySaathi Risk Model + Live Community Reputation DB"
        )
    }
}
