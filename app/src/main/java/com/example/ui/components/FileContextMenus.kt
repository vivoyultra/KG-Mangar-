package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FileEntry
import com.example.data.repository.ArchiveTestResult
import com.example.data.repository.MediaAndArchiveEngine
import com.example.ui.screens.FolderPickerDialog
import com.example.ui.screens.TextInputDialog
import com.example.ui.theme.CatEmerald
import com.example.ui.theme.CatRed
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.gsapReveal
import com.example.util.formatFileSize
import com.example.util.formatTimestamp
import java.io.File

/**
 * Shared real callbacks powering both ZArchiver-style single-tap (APK & archive)
 * and long-press (all files & folders) floating Liquid Glass cards.
 */
class FileMenuActions(
    val primaryStorageRoot: File,
    val onInstallApk: (FileEntry) -> Unit,
    val onViewArchive: (FileEntry) -> Unit,
    val onExtractHere: (FileEntry) -> Unit,
    val onExtractToSubfolder: (FileEntry) -> Unit,
    val onExtractToFolder: (FileEntry, File) -> Unit,
    val onTestArchive: (FileEntry, (ArchiveTestResult) -> Unit) -> Unit,
    val onQuickZip: (FileEntry) -> Unit,
    val onCustomZip: (FileEntry, String) -> Unit,
    val onRename: (FileEntry, String) -> Unit,
    val onDeleteToTrash: (FileEntry) -> Unit,
    val onShare: (FileEntry) -> Unit,
    val onStageCopy: ((FileEntry) -> Unit)? = null,
    val onStageCut: ((FileEntry) -> Unit)? = null,
    val onCopyToFolder: ((FileEntry, File) -> Unit)? = null,
    val onMoveToFolder: ((FileEntry, File) -> Unit)? = null,
    val onToggleSelect: ((FileEntry) -> Unit)? = null
)

class FileContextMenuController {
    var singleTapEntry by mutableStateOf<FileEntry?>(null)
    var longPressEntry by mutableStateOf<FileEntry?>(null)
    var infoEntry by mutableStateOf<FileEntry?>(null)
    var renameEntry by mutableStateOf<FileEntry?>(null)
    var compressEntry by mutableStateOf<FileEntry?>(null)
    var extractPickerEntry by mutableStateOf<FileEntry?>(null)
    var copyPickerEntry by mutableStateOf<FileEntry?>(null)
    var movePickerEntry by mutableStateOf<FileEntry?>(null)
    var testTargetName by mutableStateOf<String?>(null)
    var testInProgress by mutableStateOf(false)
    var testResult by mutableStateOf<ArchiveTestResult?>(null)

    fun openSingleTap(entry: FileEntry) {
        singleTapEntry = entry
    }

    fun openLongPress(entry: FileEntry) {
        longPressEntry = entry
    }

    fun dismissTestDialog() {
        testTargetName = null
        testInProgress = false
        testResult = null
    }
}

@Composable
fun rememberFileContextMenuController(): FileContextMenuController {
    return remember { FileContextMenuController() }
}

/**
 * Renders the single-tap card (APK & archive), long-press card (all files),
 * and every real follow-up dialog (Info, Rename, Compress, Extract picker, Copy/Move picker, Archive Test).
 */
@Composable
fun FileContextMenuHost(
    controller: FileContextMenuController,
    actions: FileMenuActions
) {
    val tokens = LocalGlassTokens.current

    // 1. Single-tap action card (APK & Archive — matches Screenshot 1)
    controller.singleTapEntry?.let { entry ->
        val folderStem = remember(entry.name) {
            entry.name
                .removeSuffix(".tar.gz")
                .removeSuffix(".TAR.GZ")
                .substringBeforeLast('.')
                .ifBlank { entry.name }
        }
        val isApk = entry.isApk || MediaAndArchiveEngine.isApkPackage(entry.name)
        FocusedGlassDialog(
            onDismissRequest = { controller.singleTapEntry = null },
            title = {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = tokens.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    var rowIdx = 0
                    if (isApk) {
                        PopupMenuActionRow(
                            icon = Icons.Rounded.InstallMobile,
                            label = "Instal",
                            tint = CatEmerald,
                            testTag = "tap_action_install",
                            index = rowIdx++,
                            onClick = {
                                controller.singleTapEntry = null
                                actions.onInstallApk(entry)
                            }
                        )
                    }
                    PopupMenuActionRow(
                        icon = Icons.Rounded.Visibility,
                        label = "Lihat",
                        testTag = "tap_action_view",
                        index = rowIdx++,
                        onClick = {
                            controller.singleTapEntry = null
                            actions.onViewArchive(entry)
                        }
                    )
                    PopupMenuActionRow(
                        icon = Icons.Rounded.Unarchive,
                        label = "Ekstrak disini",
                        testTag = "tap_action_extract_here",
                        index = rowIdx++,
                        onClick = {
                            controller.singleTapEntry = null
                            actions.onExtractHere(entry)
                        }
                    )
                    PopupMenuActionRow(
                        icon = Icons.Rounded.Unarchive,
                        label = "Ekstrak ke ./$folderStem/",
                        testTag = "tap_action_extract_subfolder",
                        index = rowIdx++,
                        onClick = {
                            controller.singleTapEntry = null
                            actions.onExtractToSubfolder(entry)
                        }
                    )
                    PopupMenuActionRow(
                        icon = Icons.Rounded.Unarchive,
                        label = "Ekstrak...",
                        testTag = "tap_action_extract_pick",
                        index = rowIdx++,
                        onClick = {
                            controller.singleTapEntry = null
                            controller.extractPickerEntry = entry
                        }
                    )
                    PopupMenuActionRow(
                        icon = Icons.Rounded.FactCheck,
                        label = "Coba",
                        testTag = "tap_action_test",
                        index = rowIdx++,
                        onClick = {
                            controller.singleTapEntry = null
                            controller.testTargetName = entry.name
                            controller.testInProgress = true
                            controller.testResult = null
                            actions.onTestArchive(entry) { result ->
                                controller.testInProgress = false
                                controller.testResult = result
                            }
                        }
                    )
                    HorizontalDivider(
                        color = tokens.divider,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    PopupMenuActionRow(
                        icon = Icons.Rounded.FolderZip,
                        label = "Kompres ke *.zip",
                        testTag = "tap_action_quick_zip",
                        index = rowIdx++,
                        onClick = {
                            controller.singleTapEntry = null
                            actions.onQuickZip(entry)
                        }
                    )
                    PopupMenuActionRow(
                        icon = Icons.Rounded.Archive,
                        label = "Kompres...",
                        testTag = "tap_action_custom_zip",
                        index = rowIdx++,
                        onClick = {
                            controller.singleTapEntry = null
                            controller.compressEntry = entry
                        }
                    )
                }
            }
        )
    }

    // 2. Long-press action card (ALL files & folders — matches Screenshot 2)
    controller.longPressEntry?.let { entry ->
        FocusedGlassDialog(
            onDismissRequest = { controller.longPressEntry = null },
            title = {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = tokens.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    var rowIdx = 0
                    if (actions.onToggleSelect != null) {
                        PopupMenuActionRow(
                            icon = Icons.Rounded.CheckBoxOutlineBlank,
                            label = "Pilih",
                            tint = tokens.accent,
                            testTag = "hold_action_select",
                            index = rowIdx++,
                            onClick = {
                                controller.longPressEntry = null
                                actions.onToggleSelect.invoke(entry)
                            }
                        )
                    }
                    PopupMenuActionRow(
                        icon = Icons.Rounded.Archive,
                        label = "Kompres",
                        testTag = "hold_action_compress",
                        index = rowIdx++,
                        onClick = {
                            controller.longPressEntry = null
                            controller.compressEntry = entry
                        }
                    )
                    PopupMenuActionRow(
                        icon = Icons.Rounded.Info,
                        label = "Informasi",
                        testTag = "hold_action_info",
                        index = rowIdx++,
                        onClick = {
                            controller.longPressEntry = null
                            controller.infoEntry = entry
                        }
                    )
                    PopupMenuActionRow(
                        icon = Icons.Rounded.ContentCopy,
                        label = "Salin",
                        testTag = "hold_action_copy",
                        index = rowIdx++,
                        onClick = {
                            controller.longPressEntry = null
                            if (actions.onStageCopy != null) {
                                actions.onStageCopy.invoke(entry)
                            } else {
                                controller.copyPickerEntry = entry
                            }
                        }
                    )
                    PopupMenuActionRow(
                        icon = Icons.Rounded.ContentCut,
                        label = "Potong",
                        testTag = "hold_action_cut",
                        index = rowIdx++,
                        onClick = {
                            controller.longPressEntry = null
                            if (actions.onStageCut != null) {
                                actions.onStageCut.invoke(entry)
                            } else {
                                controller.movePickerEntry = entry
                            }
                        }
                    )
                    PopupMenuActionRow(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Hapus",
                        tint = CatRed,
                        testTag = "hold_action_delete",
                        index = rowIdx++,
                        onClick = {
                            controller.longPressEntry = null
                            actions.onDeleteToTrash(entry)
                        }
                    )
                    PopupMenuActionRow(
                        icon = Icons.Rounded.DriveFileRenameOutline,
                        label = "Ubah nama",
                        testTag = "hold_action_rename",
                        index = rowIdx++,
                        onClick = {
                            controller.longPressEntry = null
                            controller.renameEntry = entry
                        }
                    )
                    if (!entry.isDirectory) {
                        PopupMenuActionRow(
                            icon = Icons.AutoMirrored.Rounded.Send,
                            label = "Bagikan",
                            testTag = "hold_action_share",
                            index = rowIdx++,
                            onClick = {
                                controller.longPressEntry = null
                                actions.onShare(entry)
                            }
                        )
                    }
                }
            }
        )
    }

    // 3. Real Info Dialog
    controller.infoEntry?.let { item ->
        FocusedGlassDialog(
            onDismissRequest = { controller.infoEntry = null },
            title = { Text("Informasi File") },
            content = {
                ContextInfoLine("Nama", item.name)
                ContextInfoLine(
                    "Ukuran",
                    if (item.isDirectory) "${item.childCount} item" else formatFileSize(item.sizeBytes)
                )
                ContextInfoLine("Tipe", item.mimeType)
                ContextInfoLine("Diubah", formatTimestamp(item.lastModified))
                ContextInfoLine("Lokasi", item.path)
            },
            confirmButton = {
                TextButton(onClick = { controller.infoEntry = null }) {
                    Text("Tutup")
                }
            }
        )
    }

    // 4. Real Rename Dialog
    controller.renameEntry?.let { target ->
        TextInputDialog(
            title = "Ubah Nama",
            initialValue = target.name,
            placeholder = "Nama baru",
            confirmLabel = "Simpan",
            onDismiss = { controller.renameEntry = null },
            onConfirm = { newName ->
                controller.renameEntry = null
                actions.onRename(target, newName)
            }
        )
    }

    // 5. Real Compress (custom ZIP name) Dialog
    controller.compressEntry?.let { target ->
        val defaultName = if (target.isDirectory) target.name else target.name.substringBeforeLast('.').ifBlank { "Arsip_KG" }
        var zipName by remember(target.id) { mutableStateOf(defaultName) }
        FocusedGlassDialog(
            onDismissRequest = { controller.compressEntry = null },
            title = { Text("Kompres ke ZIP") },
            content = {
                Text(
                    text = "Buat arsip ZIP asli untuk \"${target.name}\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = zipName,
                    onValueChange = { zipName = it },
                    placeholder = { Text("Nama arsip") },
                    suffix = { Text(".zip") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = zipName.trim()
                        if (trimmed.isNotEmpty()) {
                            controller.compressEntry = null
                            actions.onCustomZip(target, trimmed)
                        }
                    },
                    enabled = zipName.isNotBlank()
                ) {
                    Text("Kompres")
                }
            },
            dismissButton = {
                TextButton(onClick = { controller.compressEntry = null }) {
                    Text("Batal")
                }
            }
        )
    }

    // 6. Real Extract Folder Picker Dialog
    controller.extractPickerEntry?.let { target ->
        val initial = remember(target.id) {
            MediaAndArchiveEngine.parentExtractFolder(target, actions.primaryStorageRoot)
        }
        FolderPickerDialog(
            title = "Ekstrak ke Folder",
            initialDir = initial,
            confirmLabel = "Ekstrak di Sini",
            onDismiss = { controller.extractPickerEntry = null },
            onFolderPicked = { dest ->
                controller.extractPickerEntry = null
                actions.onExtractToFolder(target, dest)
            }
        )
    }

    // 7. Copy / Move Folder Picker (used in CategoryBrowser & SearchScreen)
    controller.copyPickerEntry?.let { target ->
        FolderPickerDialog(
            title = "Salin ke Folder",
            initialDir = actions.primaryStorageRoot,
            confirmLabel = "Salin di Sini",
            onDismiss = { controller.copyPickerEntry = null },
            onFolderPicked = { dest ->
                controller.copyPickerEntry = null
                actions.onCopyToFolder?.invoke(target, dest)
            }
        )
    }

    controller.movePickerEntry?.let { target ->
        FolderPickerDialog(
            title = "Pindahkan ke Folder",
            initialDir = actions.primaryStorageRoot,
            confirmLabel = "Pindah di Sini",
            onDismiss = { controller.movePickerEntry = null },
            onFolderPicked = { dest ->
                controller.movePickerEntry = null
                actions.onMoveToFolder?.invoke(target, dest)
            }
        )
    }

    // 8. Real Archive Integrity Test Dialog ("Coba")
    controller.testTargetName?.let { fileName ->
        FocusedGlassDialog(
            onDismissRequest = {
                if (!controller.testInProgress) controller.dismissTestDialog()
            },
            title = { Text("Uji Arsip") },
            content = {
                if (controller.testInProgress) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = tokens.accent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Memeriksa keutuhan \"$fileName\"...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textPrimary
                        )
                    }
                } else {
                    val result = controller.testResult
                    val isOk = result?.isValid == true
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isOk) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = if (isOk) CatEmerald else CatRed,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = if (isOk) "Arsip Utuh" else "Gagal / Rusak",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isOk) CatEmerald else CatRed
                            )
                        }
                        Text(
                            text = fileName,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (result != null) {
                            Text(
                                text = result.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                            if (result.entryCount > 0) {
                                Text(
                                    text = "${result.entryCount} item diperiksa · ${formatFileSize(result.totalBytes)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = tokens.textPrimary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (!controller.testInProgress) {
                    TextButton(onClick = { controller.dismissTestDialog() }) {
                        Text("Tutup")
                    }
                }
            }
        )
    }
}

@Composable
private fun PopupMenuActionRow(
    icon: ImageVector,
    label: String,
    testTag: String,
    tint: Color? = null,
    index: Int = 0,
    onClick: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val fg = tint ?: tokens.textPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .gsapReveal(index = index, slideYDp = 8.dp, startScale = 0.98f, durationMs = 260, staggerMs = 22L)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = tokens.accent.copy(alpha = 0.22f)),
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fg,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            ),
            color = fg,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ContextInfoLine(label: String, value: String) {
    val tokens = LocalGlassTokens.current
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = tokens.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textPrimary
        )
    }
}
