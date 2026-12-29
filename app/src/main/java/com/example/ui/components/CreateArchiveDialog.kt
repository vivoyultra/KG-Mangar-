package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.data.model.ArchiveCompressionLevel
import com.example.data.model.ArchiveCreateOptions
import com.example.data.model.ArchiveEncryptionMode
import com.example.data.model.FileEntry
import com.example.ui.screens.FolderPickerDialog
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.gsapPopupEntrance
import com.example.ui.theme.gsapTextReveal
import java.io.File

private val VOLUME_OPTIONS: List<Pair<String, Long>> = listOf(
    "Tidak ada" to 0L,
    "10 MB" to 10L * 1024L * 1024L,
    "25 MB" to 25L * 1024L * 1024L,
    "50 MB" to 50L * 1024L * 1024L,
    "100 MB" to 100L * 1024L * 1024L,
    "500 MB" to 500L * 1024L * 1024L,
    "700 MB" to 700L * 1024L * 1024L,
    "1 GB" to 1024L * 1024L * 1024L
)

/**
 * Full-featured ZArchiver-inspired "Buat Arsip" card styled in Liquid Glass
 * with unified fast GSAP popup entrance.
 */
@Composable
fun CreateArchiveDialog(
    targets: List<FileEntry>,
    defaultDestinationDir: File,
    primaryStorageRoot: File,
    isCompressing: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (ArchiveCreateOptions) -> Unit
) {
    val tokens = LocalGlassTokens.current
    val first = targets.firstOrNull()
    val defaultStem = remember(targets) {
        when {
            targets.size > 1 -> "Arsip_KG"
            first == null -> "Arsip_KG"
            first.isDirectory -> first.name
            else -> first.name.substringBeforeLast('.').ifBlank { first.name }
        }
    }

    var archiveName by remember(defaultStem) { mutableStateOf("$defaultStem.zip") }
    var destinationDir by remember(defaultDestinationDir) { mutableStateOf(defaultDestinationDir) }
    var compressionLevel by remember { mutableStateOf(ArchiveCompressionLevel.NORMAL) }
    var encryptionMode by remember { mutableStateOf(ArchiveEncryptionMode.NONE) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var splitSizeBytes by remember { mutableLongStateOf(0L) }
    var deleteSources by remember { mutableStateOf(false) }
    var separateArchives by remember { mutableStateOf(false) }
    var showFolderPicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val cardShape = RoundedCornerShape(26.dp)
    val needsPassword = encryptionMode != ArchiveEncryptionMode.NONE
    val volumeLabel = remember(splitSizeBytes) {
        VOLUME_OPTIONS.firstOrNull { it.second == splitSizeBytes }?.first ?: "Tidak ada"
    }

    Dialog(
        onDismissRequest = { if (!isCompressing) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val view = LocalView.current
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window
            window?.setDimAmount(0.32f)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 430.dp)
                .gsapPopupEntrance()
                .shadow(
                    elevation = 24.dp,
                    shape = cardShape,
                    ambientColor = focusedGlassShadowColor(tokens.isDark),
                    spotColor = focusedGlassShadowColor(tokens.isDark)
                )
                .clip(cardShape)
                .background(focusedGlassSurfaceColor(tokens.isDark))
                .border(1.2.dp, focusedGlassBorderBrush(tokens.isDark), cardShape)
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Buat Arsip",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = tokens.textPrimary,
                    modifier = Modifier.gsapTextReveal(0)
                )

                // Arsip filename + folder picker "..." button
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Arsip:",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = archiveName,
                            onValueChange = {
                                archiveName = it
                                validationError = null
                            },
                            singleLine = true,
                            enabled = !isCompressing && !separateArchives,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("archive_name_input")
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(tokens.textSecondary.copy(alpha = if (tokens.isDark) 0.22f else 0.12f))
                                .clickable(enabled = !isCompressing) { showFolderPicker = true }
                                .testTag("archive_pick_folder_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = "Pilih folder tujuan",
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = "Tujuan: ${destinationDir.absolutePath}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Format arsip & Level Kompresi side-by-side
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ArchiveDropdownField(
                        label = "Format arsip:",
                        selectedLabel = "zip",
                        options = listOf("zip"),
                        onSelected = {},
                        enabled = false,
                        modifier = Modifier.weight(0.9f)
                    )
                    ArchiveDropdownField(
                        label = "Level Kompresi:",
                        selectedLabel = compressionLevel.label,
                        options = ArchiveCompressionLevel.entries.map { it.label },
                        onSelected = { idx ->
                            compressionLevel = ArchiveCompressionLevel.entries[idx]
                        },
                        enabled = !isCompressing,
                        modifier = Modifier.weight(1.3f)
                    )
                }

                // Enkripsi
                ArchiveDropdownField(
                    label = "Enkripsi:",
                    selectedLabel = encryptionMode.label,
                    options = ArchiveEncryptionMode.entries.map { it.label },
                    onSelected = { idx ->
                        encryptionMode = ArchiveEncryptionMode.entries[idx]
                        validationError = null
                    },
                    enabled = !isCompressing,
                    modifier = Modifier.fillMaxWidth()
                )

                // Kata sandi with show/hide eye toggle
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Kata sandi:",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (needsPassword) tokens.textSecondary else tokens.textSecondary.copy(alpha = 0.55f)
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            validationError = null
                        },
                        placeholder = {
                            Text(if (needsPassword) "Masukkan password" else "Pilih enkripsi dulu")
                        },
                        singleLine = true,
                        enabled = !isCompressing && needsPassword,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { showPassword = !showPassword },
                                enabled = needsPassword
                            ) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPassword) "Sembunyikan sandi" else "Tampilkan sandi",
                                    tint = if (needsPassword) tokens.accent else tokens.textSecondary.copy(alpha = 0.4f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("archive_password_input")
                    )
                }

                // Bagi menjadi Volume
                ArchiveDropdownField(
                    label = "Bagi menjadi Volume:",
                    selectedLabel = volumeLabel,
                    options = VOLUME_OPTIONS.map { it.first },
                    onSelected = { idx -> splitSizeBytes = VOLUME_OPTIONS[idx].second },
                    enabled = !isCompressing,
                    modifier = Modifier.fillMaxWidth()
                )

                // Checkboxes matching reference card
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                enabled = !isCompressing,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { deleteSources = !deleteSources },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = deleteSources,
                            onCheckedChange = { deleteSources = it },
                            enabled = !isCompressing,
                            colors = CheckboxDefaults.colors(checkedColor = tokens.accent)
                        )
                        Text(
                            text = "Hapus File sumber setelah kompresi",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                enabled = !isCompressing && targets.size > 1,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { separateArchives = !separateArchives },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = separateArchives,
                            onCheckedChange = { separateArchives = it },
                            enabled = !isCompressing && targets.size > 1,
                            colors = CheckboxDefaults.colors(checkedColor = tokens.accent)
                        )
                        Text(
                            text = "Buat arsip terpisah",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (targets.size > 1) tokens.textPrimary else tokens.textSecondary.copy(alpha = 0.5f),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFDC2626)
                    )
                }

                Spacer(Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isCompressing,
                        modifier = Modifier.testTag("archive_cancel_button")
                    ) {
                        Text("Batal", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(6.dp))
                    TextButton(
                        onClick = {
                            if (needsPassword && password.isEmpty()) {
                                validationError = "Kata sandi wajib diisi untuk mode enkripsi ini."
                                return@TextButton
                            }
                            val finalName = archiveName.trim().ifBlank { "$defaultStem.zip" }
                            onConfirm(
                                ArchiveCreateOptions(
                                    archiveName = finalName,
                                    destinationDir = destinationDir,
                                    compressionLevel = compressionLevel,
                                    encryptionMode = encryptionMode,
                                    password = password,
                                    splitSizeBytes = splitSizeBytes,
                                    deleteSourcesAfter = deleteSources,
                                    separateArchives = separateArchives && targets.size > 1
                                )
                            )
                        },
                        enabled = !isCompressing,
                        modifier = Modifier.testTag("archive_confirm_button")
                    ) {
                        if (isCompressing) {
                            CircularProgressIndicator(
                                color = tokens.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Mengompres…")
                        } else {
                            Text("Oke", fontWeight = FontWeight.Bold, color = tokens.accent)
                        }
                    }
                }
            }
        }
    }

    if (showFolderPicker) {
        FolderPickerDialog(
            title = "Pilih Folder Tujuan",
            initialDir = if (destinationDir.exists()) destinationDir else primaryStorageRoot,
            confirmLabel = "Pilih",
            onDismiss = { showFolderPicker = false },
            onFolderPicked = { picked ->
                destinationDir = picked
                showFolderPicker = false
            }
        )
    }
}

@Composable
private fun ArchiveDropdownField(
    label: String,
    selectedLabel: String,
    options: List<String>,
    onSelected: (Int) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = enabled && options.size > 1) { expanded = true }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = selectedLabel,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = if (enabled) tokens.textPrimary else tokens.textSecondary.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = null,
                    tint = if (enabled && options.size > 1) tokens.textPrimary else tokens.textSecondary.copy(alpha = 0.45f)
                )
            }
            HorizontalDivider(color = tokens.divider)
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEachIndexed { idx, optLabel ->
                DropdownMenuItem(
                    text = { Text(optLabel) },
                    onClick = {
                        expanded = false
                        onSelected(idx)
                    }
                )
            }
        }
    }
}
