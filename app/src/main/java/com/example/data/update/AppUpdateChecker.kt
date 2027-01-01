package com.example.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder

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

@Immutable
data class ApkInspectResult(
    val versionName: String,
    val versionCode: Int,
    val packageName: String,
    val appLabel: String,
    val fileName: String,
    val sizeBytes: Long,
    val releaseNotesHint: String,
    val readFromManifest: Boolean,
    val resolvedUrl: String,
    val releasePageUrl: String?,
    val note: String? = null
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

    const val DEFAULT_GITHUB_REPO_URL = "https://github.com/vivoyultra/KG-Mangar-"

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val MAX_REDIRECTS = 5
    private const val MAX_JSON_BYTES = 512 * 1024
    private const val MAX_CHANGELOG_BYTES = 128 * 1024
    private const val MAX_APK_BYTES = 250L * 1024L * 1024L
    private const val DEFAULT_CHANGELOG_FALLBACK =
        "• Pembaruan performa dan stabilitas aplikasi\n• Penyempurnaan animasi dan pengalaman pengguna"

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
            val resolvedChangelog = parsed.changelog.ifBlank {
                fetchReleaseNotesFallback(
                    sourceUrl = normalizedUrl,
                    targetVersion = parsed.versionName,
                    currentVersion = currentVersionName
                )
            }.ifBlank {
                DEFAULT_CHANGELOG_FALLBACK
            }
            UpdateCheckResult.Success(parsed.copy(changelog = resolvedChangelog))
        } catch (e: CancellationException) {
            throw e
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
                        currentCoroutineContext().ensureActive()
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
        } catch (e: CancellationException) {
            runCatching { targetFile.delete() }
            throw e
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
     * Inspects an HTTPS APK URL by downloading it temporarily to read real manifest metadata
     * (versionName, versionCode, packageName, appLabel) via PackageManager.getPackageArchiveInfo.
     * For GitHub Release asset links, also fetches raw release body text as AI context.
     * Falls back cleanly to filename/URL version parsing if the server blocks direct download
     * or serves an HTML landing page.
     */
    suspend fun inspectApkUrl(
        context: Context,
        rawApkUrl: String
    ): Result<ApkInspectResult> = withContext(Dispatchers.IO) {
        val trimmed = rawApkUrl.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Masukkan link unduhan APK (HTTPS) terlebih dahulu."))
        }
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val parsedUri = runCatching { Uri.parse(withScheme) }.getOrNull()
            ?: return@withContext Result.failure(IllegalArgumentException("Format tautan APK tidak valid."))
        if (!parsedUri.scheme.equals("https", ignoreCase = true) || parsedUri.host.isNullOrBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Link unduhan APK harus menggunakan HTTPS yang valid."))
        }

        // Optional GitHub release asset metadata lookup (best-effort)
        val ghHint = fetchGithubAssetReleaseHint(parsedUri)
        val fallbackFileName = extractFileNameFromUrl(withScheme)
        val urlVersionFallback = extractVersionFromText(withScheme)

        val tmpFile = File(context.cacheDir, "inspect_tmp_${System.currentTimeMillis()}.apk")
        var conn: HttpURLConnection? = null
        try {
            conn = openHttpsWithRedirects(withScheme, accept = "application/vnd.android.package-archive, */*")
            val status = conn.responseCode
            val resolvedUrl = conn.url?.toString()?.takeIf { it.startsWith("https://", ignoreCase = true) } ?: withScheme
            val headerFileName = extractFileNameFromContentDisposition(conn.getHeaderField("Content-Disposition"))
            val fileName = headerFileName
                ?.takeIf { it.isNotBlank() }
                ?: fallbackFileName.ifBlank { "update.apk" }
            val contentLength = conn.contentLengthLong.coerceAtLeast(0L)

            if (status !in 200..299) {
                if (status == 404) {
                    return@withContext Result.failure(
                        IllegalStateException("File APK tidak ditemukan di server (404). Periksa kembali tautan HTTPS.")
                    )
                }
                val partialVersion = ghHint.tagVersion.ifBlank { urlVersionFallback }
                return@withContext Result.success(
                    ApkInspectResult(
                        versionName = partialVersion,
                        versionCode = 0,
                        packageName = "",
                        appLabel = "",
                        fileName = fileName,
                        sizeBytes = contentLength,
                        releaseNotesHint = ghHint.notesBody,
                        readFromManifest = false,
                        resolvedUrl = resolvedUrl,
                        releasePageUrl = ghHint.htmlUrl ?: withScheme,
                        note = "Server menolak akses langsung ($status), versi diperkirakan dari tautan."
                    )
                )
            }

            var downloaded = 0L
            BufferedInputStream(conn.inputStream).use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        downloaded += read
                        if (downloaded > MAX_APK_BYTES) {
                            throw IllegalStateException("Ukuran file melebihi batas aman (250 MB).")
                        }
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }

            val actualSize = if (downloaded > 0L) downloaded else contentLength
            if (!isValidApkHeader(tmpFile)) {
                val partialVersion = ghHint.tagVersion.ifBlank {
                    extractVersionFromText(fileName).ifBlank { urlVersionFallback }
                }
                return@withContext Result.success(
                    ApkInspectResult(
                        versionName = partialVersion,
                        versionCode = 0,
                        packageName = "",
                        appLabel = "",
                        fileName = fileName,
                        sizeBytes = actualSize,
                        releaseNotesHint = ghHint.notesBody,
                        readFromManifest = false,
                        resolvedUrl = resolvedUrl,
                        releasePageUrl = ghHint.htmlUrl ?: withScheme,
                        note = "Tautan mengarah ke halaman web/non-APK, manifest tidak dapat dibaca langsung."
                    )
                )
            }

            val pm = context.packageManager
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    tmpFile.absolutePath,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(tmpFile.absolutePath, 0)
            }

            if (pkgInfo != null) {
                val appInfo = pkgInfo.applicationInfo
                val appLabel = if (appInfo != null) {
                    appInfo.sourceDir = tmpFile.absolutePath
                    appInfo.publicSourceDir = tmpFile.absolutePath
                    runCatching { appInfo.loadLabel(pm).toString() }.getOrDefault("")
                } else {
                    ""
                }
                val versionName = pkgInfo.versionName?.trim().orEmpty()
                val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pkgInfo.longVersionCode.toInt()
                } else {
                    @Suppress("DEPRECATION")
                    pkgInfo.versionCode
                }
                return@withContext Result.success(
                    ApkInspectResult(
                        versionName = versionName.ifBlank { ghHint.tagVersion.ifBlank { extractVersionFromText(fileName) } },
                        versionCode = versionCode,
                        packageName = pkgInfo.packageName.orEmpty(),
                        appLabel = appLabel,
                        fileName = fileName,
                        sizeBytes = actualSize,
                        releaseNotesHint = ghHint.notesBody,
                        readFromManifest = versionName.isNotBlank() || versionCode > 0,
                        resolvedUrl = resolvedUrl,
                        releasePageUrl = ghHint.htmlUrl ?: withScheme,
                        note = null
                    )
                )
            }

            val fallbackVer = ghHint.tagVersion.ifBlank {
                extractVersionFromText(fileName).ifBlank { urlVersionFallback }
            }
            Result.success(
                ApkInspectResult(
                    versionName = fallbackVer,
                    versionCode = 0,
                    packageName = "",
                    appLabel = "",
                    fileName = fileName,
                    sizeBytes = actualSize,
                    releaseNotesHint = ghHint.notesBody,
                    readFromManifest = false,
                    resolvedUrl = resolvedUrl,
                    releasePageUrl = ghHint.htmlUrl ?: withScheme,
                    note = "File APK terunduh, tetapi info manifest tidak dapat dibaca."
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: java.net.UnknownHostException) {
            Result.failure(Exception("Tidak ada koneksi internet atau domain tautan tidak ditemukan."))
        } catch (_: java.net.SocketTimeoutException) {
            Result.failure(Exception("Waktu tunggu habis saat membaca tautan APK."))
        } catch (t: Throwable) {
            Result.failure(Exception(t.localizedMessage ?: "Gagal membaca metadata APK dari tautan HTTPS."))
        } finally {
            runCatching { conn?.disconnect() }
            runCatching { tmpFile.delete() }
        }
    }

    private data class GithubAssetHint(
        val tagVersion: String = "",
        val notesBody: String = "",
        val htmlUrl: String? = null
    )

    private fun fetchGithubAssetReleaseHint(uri: Uri): GithubAssetHint {
        val host = uri.host?.lowercase() ?: return GithubAssetHint()
        if (host != "github.com" && host != "www.github.com") return GithubAssetHint()
        val segs = uri.pathSegments.filter { it.isNotBlank() }
        // Pattern: /<owner>/<repo>/releases/download/<tag>/<asset>
        if (segs.size < 6 || segs[2] != "releases" || segs[3] != "download") return GithubAssetHint()
        val owner = segs[0]
        val repo = segs[1].removeSuffix(".git")
        val tag = segs[4]
        val tagVersion = extractVersionFromText(tag)
        var conn: HttpURLConnection? = null
        return try {
            val apiUrl = "https://api.github.com/repos/$owner/$repo/releases/tags/${Uri.encode(tag)}"
            conn = openHttpsWithRedirects(apiUrl, accept = "application/vnd.github+json")
            if (conn.responseCode !in 200..299) {
                return GithubAssetHint(tagVersion = tagVersion)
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
            val notes = sanitizeChangelog(json.optString("body"))
            val html = json.optString("html_url").takeIf { it.startsWith("https://", ignoreCase = true) }
            GithubAssetHint(
                tagVersion = extractVersionFromText(json.optString("tag_name")).ifBlank { tagVersion },
                notesBody = notes,
                htmlUrl = html
            )
        } catch (_: Throwable) {
            GithubAssetHint(tagVersion = tagVersion)
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun extractFileNameFromContentDisposition(header: String?): String? {
        if (header.isNullOrBlank()) return null
        val utf8Match = Regex("""filename\*\s*=\s*UTF-8''([^;\r\n]+)""", RegexOption.IGNORE_CASE).find(header)
        if (utf8Match != null) {
            return runCatching { URLDecoder.decode(utf8Match.groupValues[1].trim(), "UTF-8") }.getOrNull()
        }
        val plainMatch = Regex("""filename\s*=\s*"?([^";\r\n]+)"?""", RegexOption.IGNORE_CASE).find(header)
        return plainMatch?.groupValues?.getOrNull(1)?.trim()
    }

    private fun extractFileNameFromUrl(url: String): String {
        val clean = url.substringBefore('?').substringBefore('#')
        val segment = clean.substringAfterLast('/').trim()
        return runCatching { URLDecoder.decode(segment, "UTF-8") }.getOrDefault(segment)
    }

    private fun extractVersionFromText(text: String): String {
        val match = Regex("""(?:^|[^0-9a-zA-Z])v?(\d+\.\d+(?:\.\d+)*)""").find(text)
        return match?.groupValues?.getOrNull(1).orEmpty()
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
        val rawChangelog = sequenceOf(
            json.optString("body"),
            json.optString("changelog"),
            json.optString("notes")
        ).firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        val changelog = sanitizeChangelog(rawChangelog)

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

    private fun fetchReleaseNotesFallback(
        sourceUrl: String,
        targetVersion: String,
        currentVersion: String
    ): String {
        val (owner, repo) = extractGithubOwnerRepo(sourceUrl) ?: return ""
        val notesUrl = "https://raw.githubusercontent.com/$owner/$repo/main/RELEASE_NOTES.md"
        var conn: HttpURLConnection? = null
        return try {
            conn = openHttpsWithRedirects(notesUrl, accept = "text/plain, text/markdown, */*")
            if (conn.responseCode !in 200..299) return ""
            val markdown = conn.inputStream.use { stream ->
                val out = StringBuilder()
                val buf = ByteArray(4096)
                var total = 0
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_CHANGELOG_BYTES) break
                    out.append(String(buf, 0, read, Charsets.UTF_8))
                }
                out.toString()
            }
            extractReleaseNotesForRange(markdown, targetVersion, currentVersion)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            ""
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun extractGithubOwnerRepo(url: String): Pair<String, String>? {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        val segs = uri.pathSegments.filter { it.isNotBlank() }
        return when {
            host == "api.github.com" && segs.size >= 3 && segs[0] == "repos" ->
                segs[1] to segs[2].removeSuffix(".git")
            (host == "github.com" || host == "www.github.com") && segs.size >= 2 ->
                segs[0] to segs[1].removeSuffix(".git")
            else -> null
        }
    }

    internal fun extractReleaseNotesForRange(
        markdown: String,
        targetVersion: String,
        currentVersion: String
    ): String {
        val normalized = markdown.replace("\r\n", "\n").replace('\r', '\n')
        val sections = mutableListOf<Pair<String, String>>()
        var currentHeader: String? = null
        val buffer = StringBuilder()

        fun flushSection() {
            val header = currentHeader ?: return
            val cleaned = sanitizeChangelog(buffer.toString())
            if (cleaned.isNotBlank()) {
                val version = extractVersionFromText(header).ifBlank {
                    header.removePrefix("v").removePrefix("V").trim()
                }
                sections += version to cleaned
            }
        }

        for (line in normalized.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.startsWith("## ") && !trimmed.startsWith("### ")) {
                flushSection()
                currentHeader = trimmed.removePrefix("## ").trim()
                buffer.clear()
            } else if (currentHeader != null) {
                buffer.append(line).append('\n')
            }
        }
        flushSection()

        if (sections.isEmpty()) return sanitizeChangelog(normalized)

        val targetSegs = extractNumericSegments(targetVersion)
        val currentSegs = extractNumericSegments(currentVersion)

        if (targetSegs.isNotEmpty() && currentSegs.isNotEmpty() && isRemoteVersionNewer(targetVersion, currentVersion)) {
            val inRange = sections.filter { (ver, _) ->
                val segs = extractNumericSegments(ver)
                segs.isNotEmpty() &&
                    !isRemoteVersionNewer(ver, targetVersion) &&
                    isRemoteVersionNewer(ver, currentVersion)
            }
            if (inRange.size == 1) {
                return inRange.first().second
            }
            if (inRange.size > 1) {
                return inRange.joinToString("\n\n") { (ver, body) ->
                    "v${ver.removePrefix("v").removePrefix("V")}:\n$body"
                }
            }
        }

        val exact = sections.firstOrNull { (ver, _) ->
            extractNumericSegments(ver).isNotEmpty() &&
                extractNumericSegments(ver) == targetSegs &&
                targetSegs.isNotEmpty()
        }
        return exact?.second ?: sections.first().second
    }

    internal fun sanitizeChangelog(raw: String): String {
        if (raw.isBlank()) return ""
        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
        val fullChangelogRegex = Regex("""^\*{0,2}full\s+changelog\*{0,2}\s*:.*$""", RegexOption.IGNORE_CASE)
        val compareUrlOnlyRegex = Regex("""^https?://github\.com/[^/\s]+/[^/\s]+/compare/\S+$""", RegexOption.IGNORE_CASE)
        val mdLinkRegex = Regex("""\[([^\]]+)\]\((https?://[^)]+)\)""")
        val emptyHeadingRegex = Regex("""^(what'?s\s+changed|changelog|release\s+notes|catatan\s+pembaruan|pembaruan|new\s+contributors)\s*:?$""", RegexOption.IGNORE_CASE)
        val versionOnlyRegex = Regex("""^v?\d+\.\d+(?:\.\d+)*$""", RegexOption.IGNORE_CASE)
        val separatorRegex = Regex("""^[-*_]{3,}$""")
        val bulletPrefixRegex = Regex("""^[-*+]\s+""")

        val cleanedLines = mutableListOf<String>()
        for (rawLine in normalized.lineSequence()) {
            var line = rawLine.trim()
            if (line.isEmpty()) {
                if (cleanedLines.isNotEmpty() && cleanedLines.last().isNotEmpty()) {
                    cleanedLines += ""
                }
                continue
            }
            if (fullChangelogRegex.matches(line)) continue
            if (compareUrlOnlyRegex.matches(line)) continue
            if (separatorRegex.matches(line)) continue

            // Strip markdown heading hashes and inline emphasis
            line = line.replace(Regex("""^#{1,6}\s+"""), "")
            line = mdLinkRegex.replace(line, "$1")
            line = line.replace("**", "").replace("__", "").trim()

            if (line.isEmpty()) continue
            if (emptyHeadingRegex.matches(line)) continue
            if (versionOnlyRegex.matches(line)) continue

            if (bulletPrefixRegex.containsMatchIn(line)) {
                line = "• " + line.replaceFirst(bulletPrefixRegex, "").trim()
            }
            // Drop standalone "by @user in https://..." auto-generated attribution tails
            line = line.replace(Regex("""\s+by\s+@\S+\s+in\s+https?://\S+$""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\s+in\s+https?://github\.com/\S+/pull/\d+$""", RegexOption.IGNORE_CASE), "")
                .trim()

            if (line.isNotEmpty() && line != "•") {
                cleanedLines += line
            }
        }

        while (cleanedLines.firstOrNull()?.isEmpty() == true) cleanedLines.removeAt(0)
        while (cleanedLines.lastOrNull()?.isEmpty() == true) cleanedLines.removeAt(cleanedLines.lastIndex)
        return cleanedLines.joinToString("\n").trim()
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
