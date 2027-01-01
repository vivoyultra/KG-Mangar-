package com.example.data.update

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Firestore-backed remote release feed so every user automatically receives
 * update popups on app launch without ever entering GitHub or JSON links.
 * Writes are locked strictly to the verified admin account both client-side and in firestore.rules.
 */
class AppReleaseRepository(private val context: Context) {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore by lazy {
        val dbId = context.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(dbId)
    }

    private val releaseDoc get() = db.collection("app_config").document("latest_release")

    fun isAdminUser(user: FirebaseUser?): Boolean {
        val email = user?.email?.trim()?.lowercase() ?: return false
        return email == ADMIN_EMAIL && user.isEmailVerified
    }

    suspend fun fetchLatestRelease(
        currentVersionName: String,
        currentVersionCode: Int
    ): Result<UpdateReleaseInfo?> {
        return try {
            val snapshot = try {
                releaseDoc.get(Source.SERVER).await()
            } catch (e: CancellationException) {
                throw e
            } catch (serverError: FirebaseFirestoreException) {
                if (serverError.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                    serverError.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
                ) {
                    val cached = try {
                        releaseDoc.get(Source.CACHE).await()
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        null
                    }
                    cached ?: throw serverError
                } else {
                    throw serverError
                }
            }
            if (!snapshot.exists()) {
                return Result.success(null)
            }
            val rawVersion = snapshot.getString("versionName")?.trim().orEmpty()
            val cleanVersion = rawVersion.removePrefix("v").removePrefix("V").trim()
            val versionCode = (snapshot.get("versionCode") as? Number)?.toInt()?.coerceAtLeast(0)
                ?: snapshot.getString("versionCode")?.trim()?.toIntOrNull()?.coerceAtLeast(0)
                ?: 0
            val changelog = AppUpdateChecker.sanitizeChangelog(snapshot.getString("changelog").orEmpty())
            val apkUrl = snapshot.getString("apkUrl")?.trim()?.takeIf { it.startsWith("https://", ignoreCase = true) }
            val releasePageUrl = snapshot.getString("releasePageUrl")?.trim()?.takeIf { it.startsWith("https://", ignoreCase = true) }
            val apkFileName = snapshot.getString("apkFileName")?.trim()?.takeIf { it.isNotBlank() }
                ?: "KG-Manager-v${cleanVersion.ifBlank { "latest" }}.apk"
            val apkSizeBytes = (snapshot.get("apkSizeBytes") as? Number)?.toLong()?.coerceAtLeast(0L)
                ?: snapshot.getString("apkSizeBytes")?.trim()?.toLongOrNull()?.coerceAtLeast(0L)
                ?: 0L

            val isNewer = when {
                versionCode > 0 && currentVersionCode > 0 && versionCode != currentVersionCode ->
                    versionCode > currentVersionCode
                cleanVersion.isNotBlank() -> AppUpdateChecker.isRemoteVersionNewer(cleanVersion, currentVersionName)
                else -> false
            }

            Result.success(
                UpdateReleaseInfo(
                    versionName = cleanVersion.ifBlank { currentVersionName },
                    versionCode = versionCode,
                    changelog = changelog,
                    apkDownloadUrl = apkUrl,
                    releasePageUrl = releasePageUrl ?: apkUrl,
                    apkFileName = apkFileName,
                    apkSizeBytes = apkSizeBytes,
                    isNewer = isNewer
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            Log.w("AppReleaseRepo", "fetchLatestRelease failed (${e.code}): ${e.message}")
            Result.failure(e)
        } catch (e: Exception) {
            Log.w("AppReleaseRepo", "fetchLatestRelease failed: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun publishRelease(
        versionName: String,
        versionCode: Int,
        changelog: String,
        apkUrl: String,
        releasePageUrl: String = "",
        apkFileName: String = "",
        apkSizeBytes: Long = 0L
    ): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Masuk dengan akun Google admin terlebih dahulu."))
        if (!isAdminUser(user)) {
            return Result.failure(IllegalStateException("Hanya akun admin yang dapat menerbitkan pembaruan."))
        }

        val cleanVersion = versionName.trim().removePrefix("v").removePrefix("V").take(32)
        if (cleanVersion.isEmpty() || !cleanVersion.any(Char::isDigit)) {
            return Result.failure(IllegalArgumentException("Format versi tidak valid (contoh: 2.4.0)."))
        }
        val cleanCode = versionCode.coerceIn(1, 999999)
        val cleanApkUrl = apkUrl.trim().take(1024)
        if (cleanApkUrl.isNotEmpty() && !cleanApkUrl.startsWith("https://", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Tautan APK harus diawali https://"))
        }
        val cleanPageUrl = releasePageUrl.trim().take(1024).let {
            if (it.isNotEmpty() && !it.startsWith("https://", ignoreCase = true)) "" else it
        }
        if (cleanApkUrl.isEmpty() && cleanPageUrl.isEmpty()) {
            return Result.failure(IllegalArgumentException("Isi minimal tautan APK atau tautan halaman rilis HTTPS."))
        }
        val cleanFileName = apkFileName.trim().ifBlank { "KG-Manager-v$cleanVersion.apk" }.take(128)
        val cleanSize = apkSizeBytes.coerceIn(0L, 268435456L)

        val payload = hashMapOf<String, Any>(
            "versionName" to cleanVersion,
            "versionCode" to cleanCode,
            "changelog" to changelog.trim().take(4000),
            "apkUrl" to cleanApkUrl,
            "releasePageUrl" to cleanPageUrl,
            "apkFileName" to cleanFileName,
            "apkSizeBytes" to cleanSize,
            "updatedBy" to user.uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            releaseDoc.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("AppReleaseRepo", "publishRelease failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun clearPublishedRelease(): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Masuk dengan akun Google admin terlebih dahulu."))
        if (!isAdminUser(user)) {
            return Result.failure(IllegalStateException("Hanya akun admin yang dapat menghapus rilis aktif."))
        }
        return try {
            releaseDoc.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("AppReleaseRepo", "clearPublishedRelease failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    companion object {
        const val ADMIN_EMAIL = "kgphonematrla@gmail.com"
    }
}
