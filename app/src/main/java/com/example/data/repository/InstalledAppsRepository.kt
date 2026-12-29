package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Int,
    val apkSourcePath: String,
    val sizeBytes: Long,
    val isSystemApp: Boolean,
    val lastUpdateTime: Long,
    val icon: Drawable?
)

/**
 * Queries launchable installed device apps compliantly via <queries> MAIN/LAUNCHER intent
 * (no restricted QUERY_ALL_PACKAGES permission required).
 */
object InstalledAppsRepository {

    suspend fun loadInstalledApps(context: Context): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val seen = HashSet<String>()
        val results = mutableListOf<InstalledAppInfo>()
        for (ri in resolveInfos) {
            val pkgName = ri.activityInfo?.packageName ?: continue
            if (!seen.add(pkgName)) continue

            runCatching {
                val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkgName, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkgName, 0)
                }
                val appInfo = pkgInfo.applicationInfo ?: return@runCatching
                val sourcePath = appInfo.sourceDir.orEmpty()
                val apkFile = if (sourcePath.isNotBlank()) File(sourcePath) else null
                val sizeBytes = apkFile?.takeIf { it.exists() }?.length() ?: 0L
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                val label = runCatching { appInfo.loadLabel(pm).toString() }.getOrDefault(pkgName)
                val icon = runCatching { appInfo.loadIcon(pm) }.getOrNull()
                val verCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pkgInfo.longVersionCode.toInt()
                } else {
                    @Suppress("DEPRECATION")
                    pkgInfo.versionCode
                }

                results.add(
                    InstalledAppInfo(
                        packageName = pkgName,
                        appName = label.ifBlank { pkgName },
                        versionName = pkgInfo.versionName?.trim().orEmpty().ifBlank { "1.0" },
                        versionCode = verCode,
                        apkSourcePath = sourcePath,
                        sizeBytes = sizeBytes,
                        isSystemApp = isSystem,
                        lastUpdateTime = pkgInfo.lastUpdateTime,
                        icon = icon
                    )
                )
            }
        }
        results.sortedBy { it.appName.lowercase() }
    }

    fun launchApp(context: Context, packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(context: Context, packageName: String): Boolean {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun uninstallApp(context: Context, packageName: String): Boolean {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    suspend fun extractApk(app: InstalledAppInfo): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val source = File(app.apkSourcePath)
            require(source.exists() && source.canRead()) {
                "File APK aplikasi tidak dapat diakses pada perangkat ini."
            }
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val outDir = File(downloadsDir, "KG Manager/Apps")
            if (!outDir.exists() && !outDir.mkdirs()) {
                error("Gagal membuat folder tujuan ekstraksi APK.")
            }
            val cleanName = "${app.appName}-v${app.versionName}"
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            var outFile = File(outDir, "$cleanName.apk")
            var idx = 1
            while (outFile.exists()) {
                outFile = File(outDir, "${cleanName}_$idx.apk")
                idx++
            }
            source.copyTo(outFile, overwrite = false)
            outFile
        }
    }

    suspend fun shareAppApk(context: Context, app: InstalledAppInfo): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val source = File(app.apkSourcePath)
            if (!source.exists() || !source.canRead()) return@runCatching false
            val shareDir = File(context.cacheDir, "shared_apks").apply { mkdirs() }
            val cleanName = "${app.appName}-v${app.versionName}.apk"
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val tempApk = File(shareDir, cleanName)
            source.copyTo(tempApk, overwrite = true)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempApk
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Bagikan ${app.appName}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}
