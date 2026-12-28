package com.example.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

@Immutable
data class UpdateReleaseInfo(
    val versionName: String,
    val versionCode: Int,
    val changelog: String,
    val apkDownloadUrl: String?,
    val releasePageUrl: String?,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val isNewer: Boolean
)

sealed interface UpdateCheckResult {
    data class Success(val release: UpdateReleaseInfo) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

sealed interface ApkDownloadResult {
    data class Success(val file: File) : ApkDownloadResult
    data class Error(val message: String) : ApkDownloadResult
}

/**
 * Lightweight zero-dependency HTTPS updater supporting GitHub Releases API
 * (or pasted github.com/owner/repo links) and custom version JSON manifests.
 * Uses Android's official PackageInstaller via FileProvider (no dynamic code loading).
 */
object AppUpdateChecker {

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val MAX_REDIRECTS = 5
    private const val MAX_JSON_BYTES = 512 * 1024
    private const val MAX_APK_BYTES = 250L * 1024L * 1024L

    fun normalizeUpdateUrl(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val uri = runCatching { Uri.parse(withScheme) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        val host = uri.host?.lowercase() ?: return null

        // Convert plain https://github.com/<owner>/<repo>[/releases...] -> GitHub Releases API URL
        if (host == "github.com" || host == "www.github.com") {
            val segments = uri.pathSegments.filter { it.isNotBlank() }
            if (segments.size >= 2) {
                val owner = segments[0]
                val repo = segments[1].removeSuffix(".git")
                if (owner.isNotBlank() && repo.isNotBlank()) {
                    return "https://api.github.com/repos/$owner/$repo/releases/latest"
                }
            }
        }
        return withScheme
    }

    suspend fun checkForUpdate(
        rawSourceUrl: String,
        currentVersionName: String,
        currentVersionCode: Int
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val normalizedUrl = normalizeUpdateUrl(rawSourceUrl)
            ?: return@withContext UpdateCheckResult.Error(
                "Masukkan tautan HTTPS yang valid (contoh: https://github.com/nama/repo atau URL JSON)."
            )

        var conn: HttpURLConnection? = null
        try {
            conn = openHttpsWithRedirects(normalizedUrl, accept = "application/vnd.github+json, application/json")
            val status = conn.responseCode
            if (status !in 200..299) {
                val hint = when (status) {
                    404 -> "Rilis atau file pembaruan tidak ditemukan (404). Pastikan repo publik dan sudah ada Release."
                    403 -> "Akses dibatasi sementara (403). Coba lagi beberapa saat."
                    else -> "Server mengembalikan kode $status."
                }
                return@withContext UpdateCheckResult.Error(hint)
            }

            val body = conn.inputStream.use { stream ->
                val out = StringBuilder()
                val buf = ByteArray(4096)
                var total = 0
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_JSON_BYTES) break
                    out.append(String(buf, 0, read, Charsets.UTF_8))
                }
                out.toString()
            }

            val json = JSONObject(body)
            val parsed = parseReleaseJson(
                json = json,
                fallbackPageUrl = normalizedUrl,
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode
            )
            UpdateCheckResult.Success(parsed)
        } catch (_: org.json.JSONException) {
            UpdateCheckResult.Error("Format respons bukan JSON pembaruan yang valid.")
        } catch (_: java.net.UnknownHostException) {
            UpdateCheckResult.Error("Tidak ada koneksi internet atau domain tidak ditemukan.")
        } catch (_: java.net.SocketTimeoutException) {
            UpdateCheckResult.Error("Koneksi ke server pembaruan habis waktu.")
        } catch (t: Throwable) {
            UpdateCheckResult.Error(t.localizedMessage ?: "Gagal mengecek pembaruan.")
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    suspend fun downloadApk(
        context: Context,
        release: UpdateReleaseInfo,
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long) -> Unit
    ): ApkDownloadResult = withContext(Dispatchers.IO) {
        val rawUrl = release.apkDownloadUrl?.trim()
            ?: return@withContext ApkDownloadResult.Error("Tautan file APK tidak ditemukan di rilis ini.")
        if (!rawUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext ApkDownloadResult.Error("Tautan unduhan harus menggunakan HTTPS yang aman.")
        }

        val updatesDir = File(context.cacheDir, "updates").apply {
            if (exists()) {
                listFiles()?.forEach { old -> runCatching { old.delete() } }
            }
            mkdirs()
        }
        val safeName = release.apkFileName
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }
        val targetFile = File(updatesDir, safeName)

        var conn: HttpURLConnection? = null
        try {
            conn = openHttpsWithRedirects(rawUrl, accept = "application/vnd.android.package-archive, */*")
            val status = conn.responseCode
            if (status !in 200..299) {
                return@withContext ApkDownloadResult.Error("Gagal mengunduh APK (kode $status).")
            }

            val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
            var downloaded = 0L
            var lastReportMs = 0L

            BufferedInputStream(conn.inputStream).use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        downloaded += read
                        if (downloaded > MAX_APK_BYTES) {
                            throw IllegalStateException("Ukuran APK melebihi batas aman.")
                        }
                        output.write(buffer, 0, read)
                        val now = System.currentTimeMillis()
                        if (now - lastReportMs >= 80L) {
                            lastReportMs = now
                            val frac = if (totalBytes > 0L) (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else -1f
                            onProgress(frac, downloaded, totalBytes)
                        }
                    }
                    output.flush()
                }
            }

            // Verify APK/ZIP magic header (PK\x03\x04) so corrupt HTML error pages aren't passed to PackageInstaller
            if (!isValidApkHeader(targetFile)) {
                runCatching { targetFile.delete() }
                return@withContext ApkDownloadResult.Error("File yang diunduh bukan paket APK yang valid.")
            }

            onProgress(1f, downloaded, if (totalBytes > 0L) totalBytes else downloaded)
            ApkDownloadResult.Success(targetFile)
        } catch (_: java.net.SocketTimeoutException) {
            runCatching { targetFile.delete() }
            ApkDownloadResult.Error("Unduhan habis waktu. Periksa koneksi lalu coba lagi.")
        } catch (t: Throwable) {
            runCatching { targetFile.delete() }
            ApkDownloadResult.Error(t.localizedMessage ?: "Gagal mengunduh file APK.")
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    /**
     * Launches Android's official PackageInstaller for the downloaded APK.
     * Returns false if the user still needs to grant "Install unknown apps" permission first.
     */
    fun launchApkInstaller(context: Context, apkFile: File): Result<Boolean> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
                return@runCatching false
            }

            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            true
        }
    }

    private fun openHttpsWithRedirects(startUrl: String, accept: String): HttpURLConnection {
        var currentUrl = startUrl
        repeat(MAX_REDIRECTS) {
            val url = URL(currentUrl)
            if (!url.protocol.equals("https", ignoreCase = true)) {
                throw SecurityException("Hanya tautan HTTPS yang diizinkan.")
            }
            val conn = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", "KGManager-Updater")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirect tidak valid dari server.")
                }
                currentUrl = URL(url, location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Terlalu banyak pengalihan (redirect) dari server.")
    }

    private fun parseReleaseJson(
        json: JSONObject,
        fallbackPageUrl: String,
        currentVersionName: String,
        currentVersionCode: Int
    ): UpdateReleaseInfo {
        val rawVersion = sequenceOf(
            json.optString("tag_name"),
            json.optString("versionName"),
            json.optString("version"),
            json.optString("name")
        ).firstOrNull { it.isNotBlank() && it.any(Char::isDigit) }.orEmpty().trim()

        val cleanVersion = rawVersion.removePrefix("v").removePrefix("V").trim()
        val remoteVersionCode = json.optInt("versionCode", json.optInt("version_code", 0))
        val changelog = sequenceOf(
            json.optString("body"),
            json.optString("changelog"),
            json.optString("notes")
        ).firstOrNull { it.isNotBlank() }?.trim().orEmpty()

        var apkUrl: String? = sequenceOf(
            json.optString("apkUrl"),
            json.optString("downloadUrl"),
            json.optString("apk_url"),
            json.optString("url")
        ).firstOrNull { it.startsWith("https://", ignoreCase = true) && !it.endsWith(".json", ignoreCase = true) }

        var apkFileName = "KG-Manager-v${cleanVersion.ifBlank { "latest" }}.apk"
        var apkSizeBytes = json.optLong("sizeBytes", json.optLong("size", 0L)).coerceAtLeast(0L)

        // GitHub Releases assets[] array
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                val dlUrl = asset.optString("browser_download_url")
                if (name.endsWith(".apk", ignoreCase = true) && dlUrl.startsWith("https://", ignoreCase = true)) {
                    apkUrl = dlUrl
                    apkFileName = name
                    apkSizeBytes = asset.optLong("size", apkSizeBytes).coerceAtLeast(0L)
                    break
                }
            }
        }

        val pageUrl = json.optString("html_url")
            .takeIf { it.startsWith("https://", ignoreCase = true) }
            ?: apkUrl
            ?: fallbackPageUrl.takeIf { !it.contains("api.github.com") }

        val isNewer = when {
            remoteVersionCode > 0 && currentVersionCode > 0 && remoteVersionCode != currentVersionCode ->
                remoteVersionCode > currentVersionCode
            cleanVersion.isNotBlank() -> isRemoteVersionNewer(cleanVersion, currentVersionName)
            else -> false
        }

        return UpdateReleaseInfo(
            versionName = cleanVersion.ifBlank { rawVersion.ifBlank { currentVersionName } },
            versionCode = remoteVersionCode,
            changelog = changelog,
            apkDownloadUrl = apkUrl,
            releasePageUrl = pageUrl,
            apkFileName = apkFileName,
            apkSizeBytes = apkSizeBytes,
            isNewer = isNewer
        )
    }

    internal fun isRemoteVersionNewer(remote: String, current: String): Boolean {
        val remoteParts = extractNumericSegments(remote)
        val currentParts = extractNumericSegments(current)
        if (remoteParts.isEmpty()) return false
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun extractNumericSegments(version: String): List<Int> {
        val core = version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        return core.split('.').mapNotNull { it.trim().toIntOrNull() }
    }

    private fun isValidApkHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        return runCatching {
            file.inputStream().use { stream ->
                val header = ByteArray(4)
                val read = stream.read(header)
                read == 4 &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
            }
        }.getOrDefault(false)
    }
}
