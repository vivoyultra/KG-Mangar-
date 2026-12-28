package com.example.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class GeneratedReleaseDraft(
    val changelog: String,
    val versionName: String,
    val versionCode: Int
)

/**
 * Generates clean, honest Indonesian release notes and optional version suggestions
 * via Firebase AI Logic (App Check attested — no API key required).
 */
object ReleaseNotesAiGenerator {

    private const val TAG = "ReleaseNotesAiGen"
    private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L

    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded"
    )

    private val releaseDraftSchema = Schema.obj(
        properties = mapOf(
            "changelog" to Schema.string(
                description = "Catatan pembaruan yang jelas dan rapi dalam bahasa Indonesia, terdiri dari 3 sampai 5 poin singkat. Setiap baris diawali '• ' tanpa markdown bintang atau header."
            ),
            "suggestedVersionName" to Schema.string(
                description = "Nama versi seperti '2.4.0' jika diketahui dari metadata APK, nama file, URL, atau konteks. Isi string kosong jika tidak tersedia."
            ),
            "suggestedVersionCode" to Schema.integer(
                description = "Kode versi bilangan bulat positif yang disarankan (misal lebih besar dari kode saat ini jika ada versi baru). Isi 0 jika tidak yakin."
            )
        ),
        optionalProperties = listOf("suggestedVersionName", "suggestedVersionCode")
    )

    private val sharedSystemInstruction = content {
        text(
            """
            Kamu adalah editor catatan rilis resmi untuk aplikasi Android bernama KG Manager (pengelola file berbahasa Indonesia).
            Tugasmu:
            1. Tulis catatan update bahasa Indonesia yang sangat jelas, singkat, sopan, dan mudah dipahami pengguna biasa.
            2. Gunakan 3 sampai 5 baris poin yang diawali simbol "• " (tanpa markdown **, tanpa #, tanpa emoji berlebihan).
            3. JUJUR: jangan mengarang fitur spesifik yang tidak ada di input. Jika catatan kasar atau catatan GitHub tersedia, rapikan dan perjelas makna aslinya. Jika tidak ada rincian fitur sama sekali, tulis catatan pembaruan umum yang jujur (pembaruan versi terbaru, peningkatan stabilitas, dan perbaikan umum) tanpa mengada-ada.
            4. Jika metadata APK sudah menyediakan versionName dan versionCode asli, gunakan nilai tersebut persis tanpa mengubahnya.
            """.trimIndent()
        )
    }

    private fun createConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = releaseDraftSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400.
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = createConfig(ThinkingLevel.LOW),
            systemInstruction = sharedSystemInstruction
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = createConfig(ThinkingLevel.MINIMAL),
            systemInstruction = sharedSystemInstruction
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateReleaseNotes(
        appName: String,
        currentVersionName: String,
        currentVersionCode: Int,
        detectedVersionName: String,
        detectedVersionCode: Int,
        readFromManifest: Boolean,
        apkFileName: String,
        apkSizeBytes: Long,
        apkUrl: String,
        existingNotesOrKeywords: String,
        githubNotesHint: String
    ): Result<GeneratedReleaseDraft> {
        val sizeText = when {
            apkSizeBytes >= 1024L * 1024L -> String.format("%.1f MB", apkSizeBytes / (1024.0 * 1024.0))
            apkSizeBytes >= 1024L -> String.format("%.0f KB", apkSizeBytes / 1024.0)
            else -> "tidak diketahui"
        }

        val prompt = buildString {
            appendLine("Buatkan catatan pembaruan dan saran versi untuk rilis aplikasi berikut:")
            appendLine("- Nama aplikasi: $appName")
            appendLine("- Versi terpasang saat ini: $currentVersionName (kode $currentVersionCode)")
            appendLine("- Versi terdeteksi: ${detectedVersionName.ifBlank { "tidak terdeteksi" }}")
            appendLine("- Kode versi terdeteksi: ${if (detectedVersionCode > 0) detectedVersionCode.toString() else "tidak terdeteksi"}")
            appendLine("- Sumber metadata versi: ${if (readFromManifest) "dibaca langsung dari manifest APK asli" else "bukan dari manifest APK (URL/nama file)"}")
            appendLine("- Nama file APK: ${apkFileName.ifBlank { "tidak diketahui" }}")
            appendLine("- Ukuran APK: $sizeText")
            appendLine("- Tautan APK: ${apkUrl.ifBlank { "tidak ada" }}")
            if (githubNotesHint.isNotBlank()) {
                appendLine("- Catatan mentah dari rilis GitHub:\n${githubNotesHint.take(2500)}")
            }
            if (existingNotesOrKeywords.isNotBlank()) {
                appendLine("- Catatan/kata kunci kasar dari admin:\n${existingNotesOrKeywords.take(2500)}")
            } else if (githubNotesHint.isBlank()) {
                appendLine("- Tidak ada catatan fitur yang ditulis admin. Tulis catatan rilis yang jujur dan profesional untuk versi ini tanpa mengarang fitur fiktif.")
            }
        }

        return try {
            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("AI mengembalikan respons kosong. Silakan coba lagi."))
            }

            val json = JSONObject(jsonString)
            val changelog = json.optString("changelog").trim()
            if (changelog.isBlank()) {
                return Result.failure(IllegalStateException("AI tidak menghasilkan catatan update. Silakan coba lagi."))
            }

            val aiVersionName = json.optString("suggestedVersionName")
                .trim()
                .removePrefix("v")
                .removePrefix("V")
            val aiVersionCode = json.optInt("suggestedVersionCode", 0)

            val finalVersionName = when {
                readFromManifest && detectedVersionName.isNotBlank() -> detectedVersionName
                detectedVersionName.isNotBlank() -> detectedVersionName
                aiVersionName.isNotBlank() -> aiVersionName
                else -> ""
            }
            val finalVersionCode = when {
                readFromManifest && detectedVersionCode > 0 -> detectedVersionCode
                detectedVersionCode > 0 -> detectedVersionCode
                aiVersionCode > 0 -> aiVersionCode
                else -> 0
            }

            Result.success(
                GeneratedReleaseDraft(
                    changelog = changelog,
                    versionName = finalVersionName,
                    versionCode = finalVersionCode
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Release notes generation timed out", e)
            Result.failure(Exception("Waktu tunggu AI habis. Periksa koneksi lalu coba lagi.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Release notes generation failed", e)
            Result.failure(
                Exception(
                    e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Gagal membuat catatan update dengan AI."
                )
            )
        }
    }
}
