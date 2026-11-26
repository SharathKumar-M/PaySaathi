package com.example.core.security

import java.security.MessageDigest

data class MaskingResult(
    val maskedText: String,
    val maskedCount: Int
)

/**
 * Masks OTPs, Aadhaar numbers, PAN IDs, bank account / card digits, and UPI PINs
 * before any text leaves the device or is saved to cloud storage.
 */
object PrivacyMasker {

    private val aadhaarRegex = Regex("""\b\d{4}[\s-]?\d{4}[\s-]?\d{4}\b""")
    private val cardOrAccountRegex = Regex("""\b(?:\d[\s-]?){12,19}\b""")
    private val panRegex = Regex("""\b[A-Z]{5}\d{4}[A-Z]\b""")
    private val otpContextRegex = Regex(
        pattern = """(?i)(otp|pin|passcode|verification\s*code|cvv|mpin|upi\s*pin)([\s:is=-]{1,12})(\d{3,8})\b"""
    )
    private val standaloneOtpRegex = Regex("""(?i)\b(\d{4,6})\b(?=\s*(?:is\s+your|otp|code|valid|expires))""")

    fun maskSensitiveText(raw: String): MaskingResult {
        var text = raw.trim()
        var count = 0

        text = otpContextRegex.replace(text) { match ->
            count++
            "${match.groupValues[1]}${match.groupValues[2]}[OTP_MASKED]"
        }
        text = standaloneOtpRegex.replace(text) {
            count++
            "[OTP_MASKED]"
        }
        text = panRegex.replace(text) {
            count++
            "[PAN_MASKED]"
        }
        text = aadhaarRegex.replace(text) {
            count++
            "[ID_MASKED]"
        }
        text = cardOrAccountRegex.replace(text) {
            count++
            "[ACCOUNT_MASKED]"
        }

        return MaskingResult(maskedText = text, maskedCount = count)
    }

    /**
     * Generates a deterministic, rules-safe Firestore document ID (^[a-zA-Z0-9_\-]+$)
     * for normalized UPI VPAs, phone numbers, or handles.
     */
    fun normalizeIdentifierKey(rawIdentifier: String): String {
        val normalized = rawIdentifier.trim().lowercase().replace(Regex("\\s+"), "")
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        val hex = digest.take(16).joinToString("") { "%02x".format(it) }
        return "id_$hex"
    }

    fun normalizeIdentifierDisplay(rawIdentifier: String): String {
        val cleaned = rawIdentifier.trim().lowercase().replace(Regex("\\s+"), "")
        // Mask middle digits of 10-digit phone numbers for privacy while keeping UPI handles readable
        val digitsOnly = cleaned.filter { it.isDigit() }
        return if (!cleaned.contains("@") && digitsOnly.length >= 10) {
            val last4 = digitsOnly.takeLast(4)
            "******$last4"
        } else {
            cleaned.take(120)
        }
    }
}
