package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FileEntry
import com.example.data.model.PendingClipboardMode
import com.example.data.model.SortDirection
import com.example.data.model.SortOption
import com.example.ui.components.FileGridCard
import com.example.ui.components.FileRowCard
import com.example.ui.components.FocusedGlassDialog
import com.example.ui.components.GlassBackHeader
import com.example.ui.components.GlassCard
import com.example.ui.components.focusedGlassSurfaceColor
import com.example.ui.state.ExplorerUiState
import com.example.ui.theme.CatAmber
import com.example.ui.theme.CatEmerald
import com.example.ui.theme.CatRed
import com.example.ui.theme.LocalGlassTokens
import com.example.util.formatFileSize
import com.example.util.formatTimestamp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExplorerScreen(
    state: ExplorerUiState,
    hasAllFilesAccess: Boolean,
    isGridMode: Boolean,
    showHiddenFiles: Boolean,
    isServerRunning: Boolean,
    onBack: () -> Unit,
    onToggleGrid: (Boolean) -> Unit,
    onToggleHidden: () -> Unit,
    onUpdateSort: (SortOption, SortDirection) -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onPickSafFolder: () -> Unit,
    onJumpBreadcrumb: (Int) -> Unit,
    onEntryClick: (FileEntry) -> Unit,
    onToggleSelect: (FileEntry) -> Unit,
    onClearSelection: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameEntry: (FileEntry, String) -> Unit,
    onCopyEntries: (List<FileEntry>) -> Unit,
    onMoveEntries: (List<FileEntry>) -> Unit,
    onPasteClipboard: () -> Unit,
    onClearClipboard: () -> Unit,
    onTrashEntries: (List<FileEntry>) -> Unit,
    onSafeVaultEntries: (List<FileEntry>) -> Unit,
    onZipEntries: (List<FileEntry>, String) -> Unit,
    onExtractArchive: (FileEntry) -> Unit,
    onShareEntries: (List<FileEntry>) -> Unit,
    onOpenWithSystem: (FileEntry) -> Unit,
    onOpenServerSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    var showSortDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showZipDialog by remember { mutableStateOf<List<FileEntry>?>(null) }
    var actionTarget by remember { mutableStateOf<FileEntry?>(null) }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var infoTarget by remember { mutableStateOf<FileEntry?>(null) }

    val hasContent = hasAllFilesAccess || state.currentPath != null
    val selectedEntries = remember(state.selectedIds, state.entries) {
        state.entries.filter { it.id in state.selectedIds }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            GlassBackHeader(
                title = if (hasContent) state.currentTitle else stringResource(R.string.files_pick_folder),
                onBack = onBack,
                trailing = {
                    if (hasContent && state.selectedIds.isNotEmpty()) {
                        TextButton(onClick = onClearSelection) {
                            Text("${state.selectedIds.size} dipilih", color = tokens.accent)
                        }
                    }
                }
            )

            // Horizontal filter chips row matching screenshot
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterPillChip(
                    label = stringResource(R.string.action_list),
                    icon = Icons.AutoMirrored.Rounded.List,
                    selected = !isGridMode,
                    testTag = "chip_list_mode",
                    onClick = { onToggleGrid(false) }
                )
                FilterPillChip(
                    label = stringResource(R.string.action_grid),
                    icon = Icons.Rounded.GridView,
                    selected = isGridMode,
                    testTag = "chip_grid_mode",
                    onClick = { onToggleGrid(true) }
                )
                FilterPillChip(
                    label = state.sortOption.label,
                    icon = Icons.Rounded.SwapVert,
                    selected = false,
                    testTag = "chip_sort",
                    onClick = { showSortDialog = true }
                )
                FilterPillChip(
                    label = stringResource(R.string.action_hidden),
                    icon = if (showHiddenFiles) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    selected = showHiddenFiles,
                    testTag = "chip_hidden",
                    onClick = onToggleHidden
                )
                if (hasContent) {
                    FilterPillChip(
                        label = "Folder Baru",
                        icon = Icons.Rounded.CreateNewFolder,
                        selected = false,
                        testTag = "chip_new_folder",
                        onClick = { showNewFolderDialog = true }
                    )
                    FilterPillChip(
                        label = if (isServerRunning) "Server Aktif" else "Server",
                        icon = Icons.Rounded.Wifi,
                        selected = isServerRunning,
                        testTag = "chip_server",
                        onClick = onOpenServerSheet
                    )
                }
            }

            if (!hasContent) {
                // Permission / Folder picker prompt matching reference screenshot
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.files_permission_prompt),
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(22.dp))
                    Button(
                        onClick = onPickSafFolder,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(50.dp)
                            .testTag("pick_saf_folder_button")
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.files_pick_saf),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onRequestAllFilesAccess,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(50.dp)
                            .testTag("grant_all_files_button")
                    ) {
                        Text(
                            text = stringResource(R.string.files_grant_all),
                            color = tokens.accent,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            } else {
                // Breadcrumb bar
                if (state.pathStack.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        itemsIndexed(state.pathStack) { index, (_, label) ->
                            val isLast = index == state.pathStack.lastIndex
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isLast) tokens.accent else tokens.textSecondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onJumpBreadcrumb(index) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                            if (!isLast) {
                                Text("/", color = tokens.textSecondary.copy(alpha = 0.5f))
                            }
                        }
                    }
                }

                // Active Clipboard Paste Banner
                state.clipboard?.let { clip ->
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = 12.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${clip.entries.size} item siap ${if (clip.mode == PendingClipboardMode.COPY) "disalin" else "dipindahkan"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onClearClipboard) {
                                Icon(Icons.Rounded.Close, contentDescription = "Batal", tint = tokens.textSecondary)
                            }
                            Button(
                                onClick = onPasteClipboard,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                                modifier = Modifier.testTag("clipboard_paste_button")
                            ) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Tempel")
                            }
                        }
                    }
                }

                // Batch selection bar
                if (selectedEntries.isNotEmpty()) {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            IconButton(onClick = { onCopyEntries(selectedEntries) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Salin", tint = tokens.textPrimary)
                            }
                            IconButton(onClick = { onMoveEntries(selectedEntries) }) {
                                Icon(Icons.Rounded.DriveFileMove, contentDescription = "Pindah", tint = tokens.textPrimary)
                            }
                            IconButton(onClick = { showZipDialog = selectedEntries }) {
                                Icon(Icons.Rounded.Archive, contentDescription = "Kompres ZIP", tint = CatEmerald)
                            }
                            IconButton(onClick = { onSafeVaultEntries(selectedEntries) }) {
                                Icon(Icons.Rounded.Lock, contentDescription = "Folder Aman", tint = CatAmber)
                            }
                            IconButton(onClick = { onShareEntries(selectedEntries) }) {
                                Icon(Icons.Rounded.Share, contentDescription = "Bagikan", tint = tokens.accent)
                            }
                            IconButton(onClick = { onTrashEntries(selectedEntries) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Sampah", tint = CatRed)
                            }
                        }
                    }
                }

                when {
                    state.isLoading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = tokens.accent)
                        }
                    }
                    state.errorMessage != null -> {
                        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                            Text(state.errorMessage, color = CatRed, textAlign = TextAlign.Center)
                        }
                    }
                    state.entries.isEmpty() -> {
                        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Folder ini kosong.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = tokens.textSecondary
                            )
                        }
                    }
                    isGridMode -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 148.dp),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 112.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                items = state.entries,
                                key = { it.id },
                                contentType = { if (it.isDirectory) "dir_grid" else if (it.isImage) "img_grid" else "file_grid" }
                            ) { entry ->
                                val isSelected = entry.id in state.selectedIds
                                FileGridCard(
                                    entry = entry,
                                    isSelected = isSelected,
                                    onClick = {
                                        if (state.selectedIds.isNotEmpty()) onToggleSelect(entry)
                                        else onEntryClick(entry)
                                    },
                                    onMoreClick = { actionTarget = entry }
                                )
                            }
                        }
                    }
                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 112.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                items = state.entries,
                                key = { it.id },
                                contentType = { if (it.isDirectory) "dir_row" else if (it.isImage) "img_row" else "file_row" }
                            ) { entry ->
                                val isSelected = entry.id in state.selectedIds
                                FileRowCard(
                                    entry = entry,
                                    isSelected = isSelected,
                                    isSelectionMode = state.selectedIds.isNotEmpty(),
                                    onClick = {
                                        if (state.selectedIds.isNotEmpty()) onToggleSelect(entry)
                                        else onEntryClick(entry)
                                    },
                                    onLongClick = { onToggleSelect(entry) },
                                    onMoreClick = { actionTarget = entry }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Sort dialog
    if (showSortDialog) {
        SortDialog(
            currentOption = state.sortOption,
            currentDirection = state.sortDirection,
            onDismiss = { showSortDialog = false },
            onApply = { opt, dir ->
                showSortDialog = false
                onUpdateSort(opt, dir)
            }
        )
    }

    // New folder dialog
    if (showNewFolderDialog) {
        TextInputDialog(
            title = "Buat Folder Baru",
            initialValue = "",
            placeholder = "Nama folder",
            confirmLabel = "Buat",
            onDismiss = { showNewFolderDialog = false },
            onConfirm = { name ->
                showNewFolderDialog = false
                onCreateFolder(name)
            }
        )
    }

    // Rename dialog
    renameTarget?.let { target ->
        TextInputDialog(
            title = "Ganti Nama",
            initialValue = target.name,
            placeholder = "Nama baru",
            confirmLabel = "Simpan",
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                renameTarget = null
                onRenameEntry(target, name)
            }
        )
    }

    // ZIP dialog
    showZipDialog?.let { targets ->
        TextInputDialog(
            title = "Kompres ke ZIP",
            initialValue = if (targets.size == 1) targets.first().name.substringBeforeLast('.') else "Arsip_KG",
            placeholder = "Nama file arsip",
            confirmLabel = "Kompres",
            onDismiss = { showZipDialog = null },
            onConfirm = { name ->
                showZipDialog = null
                onZipEntries(targets, name)
            }
        )
    }

    // Info dialog
    infoTarget?.let { item ->
        FocusedGlassDialog(
            onDismissRequest = { infoTarget = null },
            title = { Text("Detail File") },
            content = {
                InfoLine("Nama", item.name)
                InfoLine("Ukuran", if (item.isDirectory) "${item.childCount} item" else formatFileSize(item.sizeBytes))
                InfoLine("Tipe", item.mimeType)
                InfoLine("Diubah", formatTimestamp(item.lastModified))
                InfoLine("Lokasi", item.path)
            },
            confirmButton = {
                TextButton(onClick = { infoTarget = null }) { Text("Tutup") }
            }
        )
    }

    // File action bottom sheet
    actionTarget?.let { entry ->
        val sheetTokens = LocalGlassTokens.current
        ModalBottomSheet(
            onDismissRequest = { actionTarget = null },
            scrimColor = Color.Transparent,
            containerColor = com.example.ui.components.focusedGlassSurfaceColor(sheetTokens.isDark),
            tonalElevation = 0.dp,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                )
                SheetActionRow(Icons.Rounded.Info, "Pilih item ini") {
                    actionTarget = null
                    onToggleSelect(entry)
                }
                if (!entry.isDirectory) {
                    SheetActionRow(Icons.Rounded.FolderOpen, "Buka dengan aplikasi lain") {
                        actionTarget = null
                        onOpenWithSystem(entry)
                    }
                    SheetActionRow(Icons.Rounded.Share, "Bagikan") {
                        actionTarget = null
                        onShareEntries(listOf(entry))
                    }
                }
                SheetActionRow(Icons.Rounded.DriveFileRenameOutline, "Ganti nama") {
                    actionTarget = null
                    renameTarget = entry
                }
                SheetActionRow(Icons.Rounded.ContentCopy, "Salin") {
                    actionTarget = null
                    onCopyEntries(listOf(entry))
                }
                SheetActionRow(Icons.Rounded.DriveFileMove, "Pindahkan") {
                    actionTarget = null
                    onMoveEntries(listOf(entry))
                }
                if (entry.extension == "zip") {
                    SheetActionRow(Icons.Rounded.Unarchive, "Ekstrak ZIP", CatEmerald) {
                        actionTarget = null
                        onExtractArchive(entry)
                    }
                } else {
                    SheetActionRow(Icons.Rounded.Archive, "Kompres ke ZIP", CatEmerald) {
                        actionTarget = null
                        showZipDialog = listOf(entry)
                    }
                }
                if (!entry.isDirectory) {
                    SheetActionRow(Icons.Rounded.Lock, "Pindahkan ke Folder Aman", CatAmber) {
                        actionTarget = null
                        onSafeVaultEntries(listOf(entry))
                    }
                }
                SheetActionRow(Icons.Rounded.Info, "Info detail") {
                    actionTarget = null
                    infoTarget = entry
                }
                SheetActionRow(Icons.Rounded.DeleteOutline, "Pindahkan ke Sampah", CatRed) {
                    actionTarget = null
                    onTrashEntries(listOf(entry))
                }
            }
        }
    }
}

@Composable
private fun FilterPillChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = if (selected) tokens.accent else tokens.cardSurface,
        border = if (selected) null else BorderStroke(1.dp, tokens.cardBorderTop),
        shadowElevation = if (selected) 6.dp else 2.dp,
        modifier = Modifier
            .height(44.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) Color.White else tokens.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.White else tokens.textPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val resolvedTint = tint ?: tokens.textPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = resolvedTint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = resolvedTint)
    }
}

@Composable
private fun SortDialog(
    currentOption: SortOption,
    currentDirection: SortDirection,
    onDismiss: () -> Unit,
    onApply: (SortOption, SortDirection) -> Unit
) {
    var option by remember { mutableStateOf(currentOption) }
    var direction by remember { mutableStateOf(currentDirection) }

    com.example.ui.components.FocusedGlassDialog(
        onDismissRequest = onDismiss,
        title = { Text("Urutkan Berdasarkan") },
        content = {
            SortOption.entries.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { option = item }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = option == item, onClick = { option = item })
                    Text(item.label, style = MaterialTheme.typography.bodyLarge, color = LocalGlassTokens.current.textPrimary)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SortDirection.entries.forEach { dir ->
                    val label = if (dir == SortDirection.ASC) "Naik (A-Z)" else "Turun (Z-A)"
                    OutlinedButton(
                        onClick = { direction = dir },
                        colors = if (direction == dir) ButtonDefaults.outlinedButtonColors(
                            containerColor = LocalGlassTokens.current.accent.copy(alpha = 0.14f)
                        ) else ButtonDefaults.outlinedButtonColors(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(option, direction) }) { Text("Terapkan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun TextInputDialog(
    title: String,
    initialValue: String,
    placeholder: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialValue) }
    com.example.ui.components.FocusedGlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        content = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(placeholder) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (text.isNotBlank()) onConfirm(text.trim()) },
                enabled = text.isNotBlank()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}
