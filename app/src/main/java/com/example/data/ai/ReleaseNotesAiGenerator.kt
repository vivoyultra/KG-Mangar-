package com.example.data.ai

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class GeneratedReleaseDraft(
    val changelog: String,
    val versionName: String,
    val versionCode: Int
)

/**
 * Generates clean, honest Indonesian release notes and optional version suggestions
 * using BuildConfig.GEMINI_API_KEY via the official Gemini REST API (does NOT use
 * the API key inside google-services.json or Firebase App Check).
 */
object ReleaseNotesAiGenerator {

    private const val TAG = "ReleaseNotesAiGen"
    private const val API_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
    private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 25_000

    private val PLACEHOLDER_KEYS = setOf(
        "YOUR_GEMINI_API_KEY",
        "your_gemini_api_key_here",
        "GEMINI_API_KEY_DEFAULT_VALUE"
    )

    private val TRANSIENT_HTTP_CODES = setOf(429, 503, 504)
    private val TRANSIENT_ERROR_PHRASES = listOf(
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

    private val SHARED_SYSTEM_INSTRUCTION = """
        Kamu adalah editor catatan rilis resmi untuk aplikasi Android bernama KG Manager (pengelola file berbahasa Indonesia).
        Tugasmu:
        1. Tulis catatan update bahasa Indonesia yang sangat jelas, singkat, sopan, dan mudah dipahami pengguna biasa.
        2. Gunakan 3 sampai 5 baris poin yang diawali simbol "• " (tanpa markdown **, tanpa #, tanpa emoji berlebihan).
        3. JUJUR: jangan mengarang fitur spesifik yang tidak ada di input. Jika catatan kasar atau catatan GitHub tersedia, rapikan dan perjelas makna aslinya. Jika tidak ada rincian fitur sama sekali, tulis catatan pembaruan umum yang jujur (pembaruan versi terbaru, peningkatan stabilitas, dan perbaikan umum) tanpa mengada-ada.
        4. Jika metadata APK sudah menyediakan versionName dan versionCode asli, gunakan nilai tersebut persis tanpa mengubahnya.
    """.trimIndent()

    private class GeminiHttpException(
        val statusCode: Int,
        val apiStatus: String,
        override val message: String
    ) : Exception(message)

    private fun resolveApiKey(): String? {
        val raw = BuildConfig.GEMINI_API_KEY.trim()
        if (raw.isEmpty() || raw in PLACEHOLDER_KEYS) return null
        return raw
    }

    private fun buildRequestBody(prompt: String, thinkingLevel: String): String {
        val schema = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put(
                        "changelog",
                        JSONObject().apply {
                            put("type", "STRING")
                            put(
                                "description",
                                "Catatan pembaruan yang jelas dan rapi dalam bahasa Indonesia, terdiri dari 3 sampai 5 poin singkat. Setiap baris diawali '• ' tanpa markdown bintang atau header."
                            )
                        }
                    )
                    put(
                        "suggestedVersionName",
                        JSONObject().apply {
                            put("type", "STRING")
                            put(
                                "description",
                                "Nama versi seperti '2.4.0' jika diketahui dari metadata APK, nama file, URL, atau konteks. Isi string kosong jika tidak tersedia."
                            )
                        }
                    )
                    put(
                        "suggestedVersionCode",
                        JSONObject().apply {
                            put("type", "INTEGER")
                            put(
                                "description",
                                "Kode versi bilangan bulat positif yang disarankan (misal lebih besar dari kode saat ini jika ada versi baru). Isi 0 jika tidak yakin."
                            )
                        }
                    )
                }
            )
            put("required", JSONArray().put("changelog"))
        }

        val generationConfig = JSONObject().apply {
            put("responseMimeType", "application/json")
            put("responseSchema", schema)
            put("maxOutputTokens", 4096)
            put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevel))
        }

        val systemInstruction = JSONObject().apply {
            put("parts", JSONArray().put(JSONObject().put("text", SHARED_SYSTEM_INSTRUCTION)))
        }

        val contents = JSONArray().put(
            JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            }
        )

        return JSONObject().apply {
            put("systemInstruction", systemInstruction)
            put("contents", contents)
            put("generationConfig", generationConfig)
        }.toString()
    }

    private suspend fun callGeminiRest(
        apiKey: String,
        modelName: String,
        thinkingLevel: String,
        prompt: String,
        readTimeoutMs: Int
    ): String = withContext(Dispatchers.IO) {
        val url = URL("$API_BASE_URL/$modelName:generateContent")
        var conn: HttpURLConnection? = null
        try {
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = readTimeoutMs
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", apiKey)
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(buildRequestBody(prompt, thinkingLevel))
                writer.flush()
            }

            currentCoroutineContext().ensureActive()

            val statusCode = conn.responseCode
            val stream = if (statusCode in 200..299) conn.inputStream else conn.errorStream
            val responseText = if (stream != null) {
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            } else {
                ""
            }

            if (statusCode !in 200..299) {
                val (apiStatus, apiMessage) = parseApiError(responseText)
                val fallbackMsg = apiMessage.ifBlank { "Permintaan Gemini gagal (HTTP $statusCode)." }
                throw GeminiHttpException(statusCode, apiStatus, fallbackMsg)
            }

            extractCandidateText(responseText)
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun parseApiError(responseText: String): Pair<String, String> {
        return runCatching {
            val errObj = JSONObject(responseText).optJSONObject("error")
            val status = errObj?.optString("status").orEmpty()
            val message = errObj?.optString("message").orEmpty()
            status to message
        }.getOrDefault("" to "")
    }

    private fun extractCandidateText(responseText: String): String {
        val root = JSONObject(responseText)
        val candidates = root.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val content = candidates.optJSONObject(0)?.optJSONObject("content") ?: return ""
        val parts = content.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            // Skip internal thought parts if returned
            if (part.optBoolean("thought", false)) continue
            sb.append(part.optString("text"))
        }
        return sb.toString().trim()
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is GeminiHttpException) {
            if (e.statusCode in listOf(400, 401, 403)) return false
            if (e.statusCode in TRANSIENT_HTTP_CODES) return true
            val lower = "${e.apiStatus} ${e.message}".lowercase()
            return TRANSIENT_ERROR_PHRASES.any { it in lower }
        }
        return e is java.net.SocketTimeoutException
    }

    private fun formatUserError(e: Exception): String {
        if (e is GeminiHttpException) {
            val lower = "${e.apiStatus} ${e.message}".lowercase()
            return when {
                "api_key_invalid" in lower || "api key not valid" in lower ->
                    "GEMINI_API_KEY tidak valid. Periksa kembali secret GEMINI_API_KEY lalu build ulang."
                e.statusCode == 403 || "permission_denied" in lower ->
                    "Akses Gemini ditolak (403): ${e.message}"
                e.statusCode == 429 || "resource_exhausted" in lower || "quota" in lower ->
                    "Kuota Gemini sedang habis atau dibatasi (429). Coba lagi beberapa saat."
                else -> e.message
            }
        }
        return e.localizedMessage?.takeIf { it.isNotBlank() }
            ?: "Gagal membuat catatan update dengan AI."
    }

    private suspend fun runWithFallback(
        apiKey: String,
        prompt: String
    ): String {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                callGeminiRest(
                    apiKey = apiKey,
                    modelName = PRIMARY_MODEL_NAME,
                    thinkingLevel = "LOW",
                    prompt = prompt,
                    readTimeoutMs = PRIMARY_TIMEOUT_MS.toInt()
                )
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            callGeminiRest(
                apiKey = apiKey,
                modelName = FALLBACK_MODEL_NAME,
                thinkingLevel = "MINIMAL",
                prompt = prompt,
                readTimeoutMs = FALLBACK_TIMEOUT_MS.toInt()
            )
        }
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
        val apiKey = resolveApiKey()
            ?: return Result.failure(
                IllegalStateException(
                    "GEMINI_API_KEY belum diatur. Isi secret GEMINI_API_KEY di panel Secrets / GitHub Secrets lalu build ulang aplikasi."
                )
            )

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
            val jsonString = runWithFallback(apiKey = apiKey, prompt = prompt)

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
            Log.e(TAG, "Release notes generation failed: ${e.javaClass.simpleName}", e)
            Result.failure(Exception(formatUserError(e)))
        }
    }
}
