package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.core.i18n.AppLanguage
import com.example.core.security.PrivacyMasker
import com.example.domain.model.MessageExplanationResult
import com.example.domain.model.RiskLevel
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class SaathiAiRepository {

    private val messageExplainerSchema = Schema.obj(
        properties = mapOf(
            "riskLevel" to Schema.enumeration(
                values = listOf("GREEN", "AMBER", "RED"),
                description = "RED for clear scam/phishing/impersonation, AMBER for unverified or suspicious claims needing verification, GREEN only for clearly benign non-financial informational messages."
            ),
            "fraudPattern" to Schema.enumeration(
                values = listOf(
                    "UPI_COLLECT_TRAP",
                    "KYC_EXPIRED",
                    "ELECTRICITY_DISCONNECT",
                    "DIGITAL_ARREST",
                    "FAKE_REFUND_PIN",
                    "LOTTERY_REWARD",
                    "IMPERSONATION_FAMILY",
                    "REMOTE_ACCESS_SCAM",
                    "PHISHING_LINK",
                    "OTHER",
                    "NONE"
                ),
                description = "Primary detected Indian scam pattern category, or NONE if no fraud indicators."
            ),
            "summary" to Schema.string(
                description = "Warm, clear 2-3 sentence explanation written for an Indian senior citizen in the requested language."
            ),
            "redFlags" to Schema.array(
                items = Schema.string(),
                description = "Up to 5 short bullet warning signs found in the text or screenshot."
            ),
            "recommendedAction" to Schema.string(
                description = "One concrete, calm next step for the senior citizen (never initiate payments)."
            )
        )
    )

    private val explainerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = messageExplainerSchema
            },
            systemInstruction = content {
                text(
                    """
                    You are PaySaathi, a calm, trustworthy anti-scam companion protecting senior citizens in India.
                    Analyze the provided SMS, WhatsApp message, or screenshot for UPI fraud, phishing links, fake KYC,
                    electricity disconnection threats, Digital Arrest calls, screen-sharing app requests, or impersonation.
                    Rules:
                    - Never declare an unverified payee or unknown link as "guaranteed safe".
                    - Never ask for UPI PIN, OTP, Aadhaar, PAN, or bank passwords.
                    - Use simple, respectful, reassuring language with short sentences.
                    - Respond strictly in the user's requested language (English, Hindi, or Kannada).
                    """.trimIndent()
                )
            }
        )
    }

    private val assistantModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content {
                text(
                    """
                    You are Saathi, the warm, patient voice and chat companion inside PaySaathi for senior citizens in India.
                    Strict rules:
                    1. Always reply respectfully in the user's selected language (English, Hindi, or Kannada).
                    2. Keep answers short (3-5 simple sentences), clear, and easy to hear via Text-to-Speech.
                    3. NEVER initiate, authorize, or simulate sending money or UPI transfers.
                    4. Always remind seniors that entering a UPI PIN is ONLY for paying money, NEVER for receiving money.
                    5. Never label an unknown or unreported payee as safe. Encourage verifying via official numbers or family.
                    6. If the user describes active fraud or money loss, calmly suggest calling 1930 (National Cyber Crime Helpline) and opening the After Kit.
                    """.trimIndent()
                )
            }
        )
    }

    suspend fun explainMessage(
        rawMessage: String,
        screenshot: Bitmap?,
        language: AppLanguage
    ): Result<MessageExplanationResult> {
        return try {
            val maskResult = PrivacyMasker.maskSensitiveText(rawMessage)
            val sourceType = if (screenshot != null) "SCREENSHOT" else "TEXT"
            val promptText = buildString {
                appendLine("Respond in ${language.englishName} (${language.nativeName}).")
                appendLine("Analyze this input for Indian UPI/SMS/WhatsApp scam patterns.")
                if (maskResult.maskedText.isNotBlank()) {
                    appendLine("Masked message text:")
                    appendLine(maskResult.maskedText.take(1500))
                } else {
                    appendLine("The user attached a screenshot image of a suspicious message or payment request. Read all visible text and cues carefully.")
                }
            }

            val inputContent = content {
                text(promptText)
                if (screenshot != null) {
                    image(screenshot)
                }
            }

            val response = withTimeout(60_000L) {
                explainerModel.generateContent(inputContent)
            }
            val jsonString = response.text
                ?: throw IllegalStateException("Saathi AI returned an empty response.")

            val json = JSONObject(jsonString)
            val riskLevel = RiskLevel.fromRaw(json.optString("riskLevel", "AMBER"))
            val fraudPattern = json.optString("fraudPattern", "OTHER").take(60)
            val summary = json.optString("summary", "").trim()
                .ifBlank { "Please verify this message carefully before clicking any link or sharing details." }
                .take(1000)
            val flagsJson = json.optJSONArray("redFlags")
            val redFlags = mutableListOf<String>()
            if (flagsJson != null) {
                for (i in 0 until flagsJson.length().coerceAtMost(8)) {
                    val flag = flagsJson.optString(i).trim()
                    if (flag.isNotBlank()) redFlags.add(flag.take(200))
                }
            }
            val recommendedAction = json.optString("recommendedAction", "").trim()
                .ifBlank { "Do not click unknown links or enter your UPI PIN. Verify through an official number." }
                .take(400)

            val excerpt = maskResult.maskedText
                .ifBlank { "[Screenshot analyzed via PaySaathi Vision]" }
                .take(600)

            Result.success(
                MessageExplanationResult(
                    maskedExcerpt = excerpt,
                    sourceType = sourceType,
                    riskLevel = riskLevel,
                    fraudPattern = fraudPattern,
                    summary = summary,
                    redFlags = redFlags,
                    recommendedAction = recommendedAction,
                    maskedCount = maskResult.maskedCount
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Message explanation timed out", e)
            Result.failure(Exception("Analysis timed out after 60 seconds. Please check your connection and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Message explanation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Could not analyze this message right now."))
        }
    }

    fun streamSaathiReply(
        userQuestion: String,
        recentContext: List<Pair<Boolean, String>>,
        language: AppLanguage
    ): Flow<String> = flow {
        val maskedQuestion = PrivacyMasker.maskSensitiveText(userQuestion).maskedText
        val prompt = buildString {
            appendLine("Selected user language: ${language.englishName} (${language.nativeName}). Reply ONLY in this language.")
            if (recentContext.isNotEmpty()) {
                appendLine("Recent conversation:")
                recentContext.takeLast(6).forEach { (fromUser, text) ->
                    appendLine(if (fromUser) "User: $text" else "Saathi: $text")
                }
            }
            appendLine("Current question: $maskedQuestion")
        }

        val accumulated = StringBuilder()
        try {
            withTimeout(60_000L) {
                assistantModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text.orEmpty()
                    if (delta.isNotEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("Saathi returned an empty reply.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Saathi streaming timed out", e)
            throw Exception("Saathi took too long to reply. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Saathi streaming failed", e)
            throw Exception(e.localizedMessage ?: "Saathi could not respond right now.")
        }
    }

    private companion object {
        const val TAG = "SaathiAiRepository"
    }
}
