package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.update.UpdateReleaseInfo
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.gsapPopupEntrance
import com.example.util.formatFileSize
import java.io.File

@Immutable
data class AppUpdateUiState(
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val statusMessage: String? = null,
    val isUpToDate: Boolean = false,
    val isError: Boolean = false,
    val availableRelease: UpdateReleaseInfo? = null,
    val downloadedApk: File? = null,
    val showUpdateDialog: Boolean = false,
    val showAdminDialog: Boolean = false,
    val isAdminBusy: Boolean = false,
    val adminFeedback: String? = null,
    val adminFeedbackIsError: Boolean = false,
    val fetchedAdminDraft: UpdateReleaseInfo? = null
)

@Composable
fun AppUpdateCard(
    versionName: String,
    isAdminSignedIn: Boolean,
    updateState: AppUpdateUiState,
    onCheckClick: () -> Unit,
    onAdminClick: () -> Unit,
    onOpenAvailableUpdate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val hasNewer = updateState.availableRelease?.isNewer == true

    GlassCard(
        shape = RoundedCornerShape(24.dp),
        contentPadding = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (hasNewer) {
                                Color(0xFF1D6EF5).copy(alpha = 0.16f)
                            } else {
                                tokens.textSecondary.copy(alpha = 0.10f)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            hasNewer -> Icons.Rounded.SystemUpdate
                            updateState.isUpToDate -> Icons.Rounded.CheckCircle
                            updateState.isError -> Icons.Rounded.ErrorOutline
                            else -> Icons.Rounded.Refresh
                        },
                        contentDescription = "Status pembaruan",
                        tint = when {
                            hasNewer -> Color(0xFF1D6EF5)
                            updateState.isUpToDate -> Color(0xFF16A34A)
                            updateState.isError -> Color(0xFFDC2626)
                            else -> tokens.textPrimary
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.size(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pembaruan Aplikasi",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = when {
                        updateState.isChecking -> "Mengecek pembaruan terbaru…"
                        updateState.isDownloading -> {
                            val pct = if (updateState.downloadProgress >= 0f) {
                                "${(updateState.downloadProgress * 100).toInt()}%"
                            } else {
                                formatFileSize(updateState.downloadedBytes)
                            }
                            "Mengunduh pembaruan… $pct"
                        }
                        updateState.statusMessage != null -> updateState.statusMessage
                        else -> "Otomatis mengecek rilis baru saat dibuka"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (updateState.isError) Color(0xFFDC2626) else tokens.textSecondary,
                        maxLines = if (updateState.isError) 6 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onAdminClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("admin_release_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = if (isAdminSignedIn) "Panel Admin Rilis" else "Masuk Admin",
                        tint = if (isAdminSignedIn) Color(0xFF1D6EF5) else tokens.textSecondary.copy(alpha = 0.65f),
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            if (updateState.isDownloading) {
                if (updateState.downloadProgress >= 0f) {
                    LinearProgressIndicator(
                        progress = { updateState.downloadProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = if (hasNewer && !updateState.isChecking) onOpenAvailableUpdate else onCheckClick,
                    enabled = !updateState.isChecking,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (hasNewer) Color(0xFF1D6EF5) else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("check_update_button")
                ) {
                    if (updateState.isChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Mengecek…")
                    } else if (hasNewer) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Update ke v${updateState.availableRelease?.versionName}")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Cek Pembaruan")
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(tokens.textSecondary.copy(alpha = 0.08f))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = if (versionName.startsWith("v", ignoreCase = true)) versionName else "v$versionName",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = tokens.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun AdminReleaseDialog(
    currentVersionName: String,
    currentVersionCode: Int,
    existingRelease: UpdateReleaseInfo?,
    savedGithubUrl: String,
    fetchedDraft: UpdateReleaseInfo?,
    isBusy: Boolean,
    feedbackMessage: String?,
    feedbackIsError: Boolean,
    onFetchFromGithub: (String) -> Unit,
    onInspectApkAndAi: (apkUrl: String, roughNotes: String) -> Unit,
    onPolishChangelogWithAi: (versionName: String, versionCode: String, apkUrl: String, rawNotes: String) -> Unit,
    onPublish: (versionName: String, versionCode: Int, changelog: String, apkUrl: String, releasePageUrl: String, fileName: String, sizeBytes: Long) -> Unit,
    onClearRelease: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val dialogShape = RoundedCornerShape(28.dp)

    var githubInput by remember(savedGithubUrl) { mutableStateOf(savedGithubUrl) }
    var versionName by remember(fetchedDraft, existingRelease) {
        mutableStateOf(
            fetchedDraft?.versionName
                ?: existingRelease?.versionName
                ?: currentVersionName
        )
    }
    var versionCodeText by remember(fetchedDraft, existingRelease) {
        mutableStateOf(
            (fetchedDraft?.versionCode?.takeIf { it > 0 }
                ?: existingRelease?.versionCode?.takeIf { it > 0 }
                ?: (currentVersionCode + 1)).toString()
        )
    }
    var apkUrl by remember(fetchedDraft, existingRelease) {
        mutableStateOf(
            fetchedDraft?.apkDownloadUrl
                ?: existingRelease?.apkDownloadUrl
                ?: ""
        )
    }
    var releasePageUrl by remember(fetchedDraft, existingRelease) {
        mutableStateOf(
            fetchedDraft?.releasePageUrl
                ?: existingRelease?.releasePageUrl
                ?: ""
        )
    }
    var changelog by remember(fetchedDraft, existingRelease) {
        mutableStateOf(
            fetchedDraft?.changelog
                ?: existingRelease?.changelog
                ?: ""
        )
    }
    val draftFileName = fetchedDraft?.apkFileName ?: existingRelease?.apkFileName.orEmpty()
    val draftSizeBytes = fetchedDraft?.apkSizeBytes ?: existingRelease?.apkSizeBytes ?: 0L

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 480.dp)
                .gsapPopupEntrance()
                .clip(dialogShape)
                .background(if (tokens.isDark) Color(0xF2182033) else Color(0xF7F4F7FC))
                .border(width = 1.dp, brush = tokens.cardBorderBrush, shape = dialogShape)
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = null,
                        tint = Color(0xFF1D6EF5)
                    )
                    Column {
                        Text(
                            text = "Panel Admin Rilis",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Terbitkan update agar muncul otomatis di semua HP",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                }

                // Optional helper for Admin to auto-fill from GitHub Releases
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = githubInput,
                        onValueChange = { githubInput = it },
                        label = { Text("Link GitHub (opsional)") },
                        placeholder = { Text("https://github.com/user/repo") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onFetchFromGithub(githubInput.trim()) },
                        enabled = !isBusy && githubInput.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(54.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDownload,
                            contentDescription = "Ambil dari GitHub",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = versionName,
                        onValueChange = { versionName = it },
                        label = { Text("Versi Baru") },
                        placeholder = { Text("2.4.0") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_version_name_input")
                    )
                    OutlinedTextField(
                        value = versionCodeText,
                        onValueChange = { txt -> versionCodeText = txt.filter(Char::isDigit) },
                        label = { Text("Kode Versi") },
                        placeholder = { Text("${currentVersionCode + 1}") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .width(116.dp)
                            .testTag("admin_version_code_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = apkUrl,
                        onValueChange = { apkUrl = it },
                        label = { Text("Link Unduhan APK (HTTPS)") },
                        placeholder = { Text("https://.../KG-Manager.apk") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_apk_url_input")
                    )
                    Button(
                        onClick = { onInspectApkAndAi(apkUrl.trim(), changelog.trim()) },
                        enabled = !isBusy && apkUrl.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("admin_inspect_apk_ai_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Baca APK dan isi otomatis dengan AI",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Penjelasan / Catatan Update",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.textSecondary
                        )
                        TextButton(
                            onClick = {
                                onPolishChangelogWithAi(
                                    versionName.trim(),
                                    versionCodeText.trim(),
                                    apkUrl.trim(),
                                    changelog.trim()
                                )
                            },
                            enabled = !isBusy && (changelog.isNotBlank() || apkUrl.isNotBlank() || versionName.isNotBlank()),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("admin_polish_ai_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Rapikan AI")
                        }
                    }
                    OutlinedTextField(
                        value = changelog,
                        onValueChange = { changelog = it },
                        placeholder = { Text("Tulis poin kasar atau klik ✨ di samping link APK...") },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_changelog_input")
                    )
                }

                if (feedbackMessage != null) {
                    Text(
                        text = feedbackMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (feedbackIsError) Color(0xFFDC2626) else Color(0xFF16A34A)
                    )
                }

                Button(
                    onClick = {
                        val code = versionCodeText.toIntOrNull() ?: (currentVersionCode + 1)
                        onPublish(
                            versionName.trim(),
                            code,
                            changelog.trim(),
                            apkUrl.trim(),
                            releasePageUrl.trim(),
                            draftFileName,
                            draftSizeBytes
                        )
                    },
                    enabled = !isBusy && versionName.isNotBlank() && (apkUrl.isNotBlank() || releasePageUrl.isNotBlank()),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_publish_release_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Memproses…")
                    } else {
                        Icon(Icons.Rounded.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Terbitkan Update")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onClearRelease,
                        enabled = !isBusy && existingRelease != null,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = Color(0xFFDC2626)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Hapus Rilis", color = Color(0xFFDC2626))
                    }
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isBusy,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Tutup")
                    }
                }
            }
        }
    }
}

@Composable
fun UpdateAvailableDialog(
    currentVersionName: String,
    release: UpdateReleaseInfo,
    isDownloading: Boolean,
    downloadProgress: Float,
    downloadedBytes: Long,
    totalBytes: Long,
    downloadedApk: File?,
    errorMessage: String?,
    onDownloadAndInstall: () -> Unit,
    onInstallNow: (File) -> Unit,
    onCancelDownload: () -> Unit,
    onMoveToBackground: () -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val dialogShape = RoundedCornerShape(28.dp)

    Dialog(
        onDismissRequest = { if (isDownloading) onMoveToBackground() else onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 460.dp)
                .gsapPopupEntrance()
                .clip(dialogShape)
                .background(if (tokens.isDark) Color(0xF2182033) else Color(0xF7F4F7FC))
                .border(
                    width = 1.dp,
                    brush = tokens.cardBorderBrush,
                    shape = dialogShape
                )
                .padding(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1D6EF5).copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = Color(0xFF1D6EF5),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Update Baru Tersedia",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = tokens.textPrimary
                        )
                        val cur = if (currentVersionName.startsWith("v", true)) currentVersionName else "v$currentVersionName"
                        val next = if (release.versionName.startsWith("v", true)) release.versionName else "v${release.versionName}"
                        Text(
                            text = buildString {
                                append("$cur  →  $next")
                                if (release.apkSizeBytes > 0L) {
                                    append("  •  ${formatFileSize(release.apkSizeBytes)}")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF1D6EF5)
                        )
                    }
                }

                if (release.changelog.isNotBlank()) {
                    Text(
                        text = "Apa yang baru:",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.textPrimary
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp, max = 180.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(tokens.textSecondary.copy(alpha = 0.08f))
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        Text(
                            text = release.changelog,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                            color = tokens.textPrimary
                        )
                    }
                }

                if (isDownloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (downloadProgress >= 0f) {
                            LinearProgressIndicator(
                                progress = { downloadProgress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                            Text(
                                text = "Mengunduh ${(downloadProgress * 100).toInt()}% (${formatFileSize(downloadedBytes)} / ${formatFileSize(totalBytes)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                            Text(
                                text = "Mengunduh ${formatFileSize(downloadedBytes)}…",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFDC2626)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val browserUrl = release.releasePageUrl ?: release.apkDownloadUrl
                    if (isDownloading) {
                        Button(
                            onClick = onMoveToBackground,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("background_update_button")
                        ) {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Update Latar Belakang",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onCancelDownload,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = Color(0xFFDC2626)
                                ),
                                border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("cancel_update_download_button")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Batal", maxLines = 1)
                            }
                            if (browserUrl != null) {
                                OutlinedButton(
                                    onClick = { onOpenInBrowser(browserUrl) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Buka Link", maxLines = 1)
                                }
                            }
                        }
                    } else {
                        if (downloadedApk != null && downloadedApk.exists()) {
                            Button(
                                onClick = { onInstallNow(downloadedApk) },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("install_downloaded_apk_button")
                            ) {
                                Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Pasang Sekarang")
                            }
                        } else if (release.apkDownloadUrl != null) {
                            Button(
                                onClick = onDownloadAndInstall,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("download_update_apk_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Update Sekarang")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (browserUrl != null) {
                                OutlinedButton(
                                    onClick = { onOpenInBrowser(browserUrl) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Buka Link")
                                }
                            }
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .height(48.dp)
                                    .then(if (browserUrl == null) Modifier.fillMaxWidth() else Modifier)
                            ) {
                                Text("Nanti")
                            }
                        }
                    }
                }
            }
        }
    }
}
