package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.CategorySortMode
import com.example.data.model.CloudService
import com.example.data.model.FileCategory
import com.example.data.model.FileEntry
import com.example.data.repository.BackupUiState
import com.example.data.repository.CloudBackupItem
import com.example.data.repository.MediaAndArchiveEngine
import com.example.data.repository.findActivity
import com.example.ui.components.FileContextMenuHost
import com.example.ui.components.FileGridCard
import com.example.ui.components.FileMenuActions
import com.example.ui.components.FileRowCard
import com.example.ui.components.GlassBackHeader
import com.example.ui.components.GlassCard
import com.example.ui.components.fileVisualFor
import com.example.ui.components.focusedGlassBorderBrush
import com.example.ui.components.focusedGlassShadowColor
import com.example.ui.components.focusedGlassSurfaceColor
import com.example.ui.components.rememberFileContextMenuController
import com.example.ui.components.LocalBottomBarClearance
import com.example.ui.components.softEntrance
import com.example.ui.theme.CatAmber
import com.example.ui.theme.CatBlue
import com.example.ui.theme.CatEmerald
import com.example.ui.theme.CatPurple
import com.example.ui.theme.CatRed
import com.example.ui.theme.gsapTextReveal
import com.example.data.model.AppMotionLevel
import com.example.ui.theme.KgMotion
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalMotionLevel
import com.example.ui.theme.gsapReveal
import com.example.ui.theme.gsapScrollReveal
import com.example.util.formatDateGroupHeader
import com.example.util.formatFileSize
import com.example.util.formatTimestamp
import com.example.util.isTextLikeFile
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun CategoryBrowserScreen(
    category: FileCategory,
    files: List<FileEntry>,
    sortMode: CategorySortMode,
    isLoading: Boolean,
    hasAllFilesAccess: Boolean,
    isGridMode: Boolean,
    onBack: () -> Unit,
    onChangeSortMode: (CategorySortMode) -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onEntryClick: (FileEntry) -> Unit,
    fileMenuActions: FileMenuActions,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val tokens = LocalGlassTokens.current
    val menuController = rememberFileContextMenuController()
    var showSortPopup by remember { mutableStateOf(false) }

    // Group files by date header ("Hari ini", "Kemarin", "26 Des") when sorted by date
    val showDateGroups = sortMode == CategorySortMode.NEWEST_FIRST || sortMode == CategorySortMode.OLDEST_FIRST
    val groupedFiles = remember(files, showDateGroups) {
        if (showDateGroups) {
            files.groupBy { formatDateGroupHeader(it.lastModified) }
        } else {
            mapOf("" to files)
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
            GlassBackHeader(
                title = category.title,
                onBack = onBack,
                trailing = {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(tokens.cardSurface)
                            .border(1.dp, tokens.cardBorderTop, RoundedCornerShape(18.dp))
                            .clickable { showSortPopup = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("category_sort_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Urutkan menurut",
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Urutkan",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.textPrimary
                        )
                    }
                }
            )

            // Active sort indicator chip
            Text(
                text = "Diurutkan: ${sortMode.label}",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 2.dp)
            )

            if (!hasAllFilesAccess) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Izinkan akses semua file untuk menelusuri kategori ${category.title} secara otomatis.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = onRequestAllFilesAccess,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                    ) {
                        Text("Izinkan Akses Semua File")
                    }
                }
            } else if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = tokens.accent)
                }
            } else if (files.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Belum ada file ${category.title.lowercase()} ditemukan.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.textSecondary
                    )
                }
            } else if (isGridMode || category == FileCategory.IMAGES) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 148.dp),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = LocalBottomBarClearance.current),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    groupedFiles.forEach { (header, groupItems) ->
                        if (header.isNotEmpty()) {
                            item(
                                key = "grid_hdr_$header",
                                contentType = "date_header",
                                span = { GridItemSpan(maxLineSpan) }
                            ) {
                                Text(
                                    text = header,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.textPrimary,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp).gsapScrollReveal(index = 0, slideYDp = 8.dp)
                                )
                            }
                        }
                        gridItemsIndexed(
                            items = groupItems,
                            key = { _, it -> it.id },
                            contentType = { _, _ -> "file_grid" }
                        ) { idx, entry ->
                            FileGridCard(
                                entry = entry,
                                isSelected = false,
                                onClick = {
                                    if (MediaAndArchiveEngine.isZipContainer(entry)) {
                                        menuController.openSingleTap(entry)
                                    } else {
                                        onEntryClick(entry)
                                    }
                                },
                                onLongClick = { menuController.openLongPress(entry) },
                                onMoreClick = { menuController.openLongPress(entry) },
                                modifier = Modifier.gsapScrollReveal(index = idx)
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = LocalBottomBarClearance.current),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    groupedFiles.forEach { (header, groupItems) ->
                        if (header.isNotEmpty()) {
                            item(key = "list_hdr_$header", contentType = "date_header") {
                                Text(
                                    text = header,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.textPrimary,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp).gsapScrollReveal(index = 0, slideYDp = 8.dp)
                                )
                            }
                        }
                        itemsIndexed(
                            items = groupItems,
                            key = { _, it -> it.id },
                            contentType = { _, _ -> "file_row" }
                        ) { idx, entry ->
                            FileRowCard(
                                entry = entry,
                                isSelected = false,
                                isSelectionMode = false,
                                onClick = {
                                    if (MediaAndArchiveEngine.isZipContainer(entry)) {
                                        menuController.openSingleTap(entry)
                                    } else {
                                        onEntryClick(entry)
                                    }
                                },
                                onLongClick = { menuController.openLongPress(entry) },
                                onMoreClick = { menuController.openLongPress(entry) },
                                modifier = Modifier.gsapScrollReveal(index = idx)
                            )
                        }
                    }
                }
            }
        }

        // Liquid Glass Sort Popup Overlay
        val motionLevel = LocalMotionLevel.current
        AnimatedVisibility(
            visible = showSortPopup,
            enter = fadeIn(tween(KgMotion.durationFor(motionLevel, 240), easing = KgMotion.Power3Out)),
            exit = fadeOut(tween(KgMotion.durationFor(motionLevel, 150), easing = KgMotion.Power2Out)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Transparent)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showSortPopup = false }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 28.dp)
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .animateEnterExit(
                            enter = scaleIn(
                                initialScale = if (motionLevel == AppMotionLevel.OFF) 1f else 0.90f,
                                animationSpec = tween(KgMotion.durationFor(motionLevel, 280), easing = KgMotion.ExpoOut)
                            ),
                            exit = scaleOut(
                                targetScale = if (motionLevel == AppMotionLevel.OFF) 1f else 0.94f,
                                animationSpec = tween(KgMotion.durationFor(motionLevel, 160), easing = KgMotion.Power2Out)
                            )
                        )
                        .shadow(
                            elevation = 24.dp,
                            shape = RoundedCornerShape(28.dp),
                            ambientColor = focusedGlassShadowColor(tokens.isDark),
                            spotColor = focusedGlassShadowColor(tokens.isDark)
                        )
                        .clip(RoundedCornerShape(28.dp))
                        .background(focusedGlassSurfaceColor(tokens.isDark))
                        .border(
                            width = 1.2.dp,
                            brush = focusedGlassBorderBrush(tokens.isDark),
                            shape = RoundedCornerShape(28.dp)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .padding(20.dp)
                        .testTag("liquid_glass_sort_popup")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Urutkan menurut",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = tokens.textPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                        CategorySortMode.entries.forEach { mode ->
                            val selected = mode == sortMode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (selected) tokens.accent.copy(alpha = if (tokens.isDark) 0.24f else 0.14f)
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        onChangeSortMode(mode)
                                        showSortPopup = false
                                    }
                                    .padding(horizontal = 14.dp, vertical = 13.dp)
                                    .testTag("sort_option_${mode.name.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) tokens.accent else tokens.textPrimary
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Aktif",
                                        tint = tokens.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FileContextMenuHost(
            controller = menuController,
            actions = fileMenuActions
        )
    }
}

@Composable
fun CloudScreen(
    services: List<CloudService>,
    currentUser: FirebaseUser?,
    backupState: BackupUiState,
    isAuthLoading: Boolean,
    autoBackupEnabled: Boolean,
    isBackupSyncing: Boolean,
    backupStatusMessage: String?,
    onToggleAutoBackup: (Boolean) -> Unit,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onBackupAll: () -> Unit,
    onDeleteBackup: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val tokens = LocalGlassTokens.current
    val palette = listOf(CatBlue, CatBlue, CatEmerald, CatPurple, CatRed)

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 640.dp)) {
            GlassBackHeader(title = "Penyimpanan Cloud", onBack = onBack)
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Optional Google Account & Backup section (NOT forced at launch!)
                item(key = "google_backup_card") {
                    GlassCard(
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = 18.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .softEntrance(0)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(CatBlue.copy(alpha = if (tokens.isDark) 0.24f else 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountCircle,
                                        contentDescription = "Akun Google",
                                        tint = CatBlue,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (currentUser != null) {
                                            currentUser.displayName?.ifBlank { "Akun Google" } ?: "Akun Google"
                                        } else {
                                            "Cadangan Akun Google"
                                        },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = currentUser?.email ?: "Opsional · Tidak wajib login",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (currentUser != null) CatEmerald else tokens.textSecondary
                                    )
                                }
                                if (currentUser != null) {
                                    TextButton(
                                        onClick = onSignOut,
                                        modifier = Modifier.testTag("google_sign_out_button")
                                    ) {
                                        Icon(Icons.Rounded.Logout, contentDescription = "Keluar", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Keluar")
                                    }
                                }
                            }

                            Text(
                                text = "Login Google bersifat opsional. Tanpa login, seluruh fitur pengelola file tetap berfungsi penuh. Masuk hanya jika kamu ingin menyimpan dan menyinkronkan daftar cadangan foto, video, audio, dan file antar perangkat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )

                            if (currentUser == null) {
                                Button(
                                    onClick = {
                                        if (context.findActivity() != null) onSignInWithGoogle()
                                    },
                                    enabled = !isAuthLoading,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("google_sign_in_button")
                                ) {
                                    if (isAuthLoading) {
                                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                    } else {
                                        Text("Masuk dengan Google (Opsional)", color = Color.White)
                                    }
                                }
                            } else {
                                key(currentUser.uid) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(tokens.textSecondary.copy(alpha = if (tokens.isDark) 0.14f else 0.08f))
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Cadangkan Otomatis",
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = tokens.textPrimary
                                                )
                                                Text(
                                                    text = "Sinkron otomatis semua kategori saat membuka aplikasi",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = tokens.textSecondary
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Switch(
                                                checked = autoBackupEnabled,
                                                onCheckedChange = onToggleAutoBackup,
                                                colors = SwitchDefaults.colors(checkedTrackColor = tokens.accent),
                                                modifier = Modifier.testTag("cloud_auto_backup_switch")
                                            )
                                        }

                                        Button(
                                            onClick = onBackupAll,
                                            enabled = !isBackupSyncing,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("cloud_backup_all_button")
                                        ) {
                                            if (isBackupSyncing) {
                                                CircularProgressIndicator(
                                                    color = Color.White,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text("Mencadangkan…", color = Color.White)
                                            } else {
                                                Icon(
                                                    Icons.Rounded.Backup,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text("Cadangkan Semua", color = Color.White, fontWeight = FontWeight.SemiBold)
                                            }
                                        }

                                        if (!backupStatusMessage.isNullOrBlank()) {
                                            Text(
                                                text = backupStatusMessage,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                color = tokens.accent,
                                                modifier = Modifier.gsapTextReveal(0)
                                            )
                                        }

                                        Text(
                                            text = "Catatan: Fitur ini menyinkronkan katalog metadata cadangan (gambar, video, musik, dokumen, arsip) ke akun Google secara otomatis tanpa duplikat.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Synced backup list when signed in
                if (currentUser != null) {
                    when (backupState) {
                        BackupUiState.Loading -> {
                            item(key = "backup_loading") {
                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = tokens.accent, modifier = Modifier.size(26.dp))
                                }
                            }
                        }
                        is BackupUiState.Error -> {
                            item(key = "backup_error") {
                                Text(backupState.message, color = CatRed, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        is BackupUiState.Ready -> {
                            if (backupState.items.isNotEmpty()) {
                                item(key = "backup_list_title") {
                                    Text(
                                        text = "Riwayat Cadangan (${backupState.items.size})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = tokens.textPrimary,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                itemsIndexed(backupState.items, key = { _, it -> it.id }) { idx, item: CloudBackupItem ->
                                    GlassCard(
                                        shape = RoundedCornerShape(18.dp),
                                        contentPadding = 12.dp,
                                        modifier = Modifier.fillMaxWidth().gsapScrollReveal(index = idx)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.fileName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = tokens.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${item.category} · ${formatFileSize(item.sizeBytes)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = tokens.textSecondary
                                                )
                                            }
                                            IconButton(onClick = { onDeleteBackup(item.id) }) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Hapus catatan",
                                                    tint = CatRed,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        BackupUiState.SignedOut -> Unit
                    }
                }

                item(key = "cloud_apps_header") {
                    Text(
                        text = "Pintasan Aplikasi Cloud",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = tokens.textPrimary,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                itemsIndexed(services, key = { _, it -> it.packageName }) { idx, service ->
                    val tint = palette[idx % palette.size]
                    GlassCard(
                        shape = RoundedCornerShape(22.dp),
                        contentPadding = 16.dp,
                        onClick = {
                            val launch = context.packageManager.getLaunchIntentForPackage(service.packageName)
                            if (launch != null) {
                                context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } else {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(service.fallbackUrl))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().gsapScrollReveal(index = idx).testTag("cloud_${service.name}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(tint.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Cloud, contentDescription = service.name, tint = tint, modifier = Modifier.size(26.dp))
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(service.name, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                Text(
                                    text = if (service.isInstalled) "${service.subtitle} · Terpasang" else "${service.subtitle} · Buka web",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (service.isInstalled) CatEmerald else tokens.textSecondary
                                )
                            }
                            Icon(Icons.Rounded.OpenInNew, contentDescription = "Buka", tint = tokens.textSecondary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchScreen(
    query: String,
    results: List<FileEntry>,
    isSearching: Boolean,
    hasAllFilesAccess: Boolean,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onEntryClick: (FileEntry) -> Unit,
    fileMenuActions: FileMenuActions,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val tokens = LocalGlassTokens.current
    val menuController = rememberFileContextMenuController()

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
            GlassBackHeader(title = "Cari File", onBack = onBack)
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Ketik nama file atau folder...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Hapus pencarian")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .testTag("search_input")
            )
            when {
                !hasAllFilesAccess -> {
                    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Aktifkan izin Akses Semua File untuk mencari file di seluruh perangkat.",
                            color = tokens.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                isSearching -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = tokens.accent)
                    }
                }
                query.trim().length < 2 -> {
                    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Masukkan minimal 2 karakter untuk mulai mencari.",
                            color = tokens.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                results.isEmpty() -> {
                    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("Tidak ditemukan hasil untuk \"$query\".", color = tokens.textSecondary)
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(results, key = { _, it -> it.id }) { idx, entry ->
                            FileRowCard(
                                entry = entry,
                                isSelected = false,
                                isSelectionMode = false,
                                onClick = {
                                    if (MediaAndArchiveEngine.isZipContainer(entry)) {
                                        menuController.openSingleTap(entry)
                                    } else {
                                        onEntryClick(entry)
                                    }
                                },
                                onLongClick = { menuController.openLongPress(entry) },
                                onMoreClick = { menuController.openLongPress(entry) },
                                modifier = Modifier.gsapScrollReveal(index = idx)
                            )
                        }
                    }
                }
            }
        }

        FileContextMenuHost(
            controller = menuController,
            actions = fileMenuActions
        )
    }
}

@Composable
fun FilePreviewScreen(
    entry: FileEntry,
    readTextPreview: (FileEntry) -> Result<String>,
    onBack: () -> Unit,
    onOpenWithSystem: (FileEntry) -> Unit,
    onShare: (FileEntry) -> Unit,
    onMoveToSafeVault: (FileEntry) -> Unit,
    onMoveToTrash: (FileEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val tokens = LocalGlassTokens.current
    val context = LocalContext.current
    val (icon, tint) = fileVisualFor(entry)
    val isText = remember(entry) { isTextLikeFile(entry.name, entry.mimeType) }
    val textContent by remember(entry) {
        mutableStateOf(if (isText) readTextPreview(entry).getOrElse { "Gagal membaca isi file." } else "")
    }
    val previewScope = rememberCoroutineScope()
    val scaleAnim = remember { Animatable(1f) }
    val offsetXAnim = remember { Animatable(0f) }
    val offsetYAnim = remember { Animatable(0f) }
    var previewSize by remember { mutableStateOf(IntSize.Zero) }
    val previewSpring = remember { spring<Float>(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow) }
    val motionLevel = LocalMotionLevel.current

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
            GlassBackHeader(
                title = entry.name,
                onBack = onBack,
                trailing = {
                    IconButton(onClick = { onShare(entry) }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Bagikan", tint = tokens.textPrimary)
                    }
                }
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                when {
                    entry.isImage -> {
                        val model: Any = if (entry.path.startsWith("content://")) entry.path else File(entry.path)
                        GlassCard(
                            shape = RoundedCornerShape(24.dp),
                            contentPadding = 6.dp,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context).data(model).crossfade(true).build(),
                                contentDescription = entry.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(20.dp))
                                    .onSizeChanged { previewSize = it }
                                    .pointerInput(entry.id) {
                                        detectTapGestures(
                                            onDoubleTap = { tapOffset ->
                                                previewScope.launch {
                                                    if (scaleAnim.targetValue > 1.05f || scaleAnim.value > 1.05f) {
                                                        if (motionLevel == AppMotionLevel.OFF) {
                                                            scaleAnim.snapTo(1f)
                                                            offsetXAnim.snapTo(0f)
                                                            offsetYAnim.snapTo(0f)
                                                        } else {
                                                            launch { scaleAnim.animateTo(1f, previewSpring) }
                                                            launch { offsetXAnim.animateTo(0f, previewSpring) }
                                                            launch { offsetYAnim.animateTo(0f, previewSpring) }
                                                        }
                                                    } else {
                                                        val targetScale = 2.6f
                                                        val w = previewSize.width.toFloat().coerceAtLeast(1f)
                                                        val h = previewSize.height.toFloat().coerceAtLeast(1f)
                                                        val maxX = ((w * targetScale) - w) / 2f
                                                        val maxY = ((h * targetScale) - h) / 2f
                                                        val targetX = ((w / 2f - tapOffset.x) * (targetScale - 1f)).coerceIn(-maxX, maxX)
                                                        val targetY = ((h / 2f - tapOffset.y) * (targetScale - 1f)).coerceIn(-maxY, maxY)
                                                        if (motionLevel == AppMotionLevel.OFF) {
                                                            scaleAnim.snapTo(targetScale)
                                                            offsetXAnim.snapTo(targetX)
                                                            offsetYAnim.snapTo(targetY)
                                                        } else {
                                                            launch { scaleAnim.animateTo(targetScale, previewSpring) }
                                                            launch { offsetXAnim.animateTo(targetX, previewSpring) }
                                                            launch { offsetYAnim.animateTo(targetY, previewSpring) }
                                                        }
                                                    }
                                                }
                                            }
                                        )
                                    }
                                    .pointerInput(entry.id) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            val nextScale = (scaleAnim.value * zoom).coerceIn(1f, 4f)
                                            val w = previewSize.width.toFloat().coerceAtLeast(1f)
                                            val h = previewSize.height.toFloat().coerceAtLeast(1f)
                                            val maxX = ((w * nextScale) - w) / 2f
                                            val maxY = ((h * nextScale) - h) / 2f
                                            val nextX = if (nextScale > 1.02f) (offsetXAnim.value + pan.x).coerceIn(-maxX, maxX) else 0f
                                            val nextY = if (nextScale > 1.02f) (offsetYAnim.value + pan.y).coerceIn(-maxY, maxY) else 0f
                                            previewScope.launch {
                                                scaleAnim.snapTo(nextScale)
                                                offsetXAnim.snapTo(nextX)
                                                offsetYAnim.snapTo(nextY)
                                            }
                                        }
                                    }
                                    .graphicsLayer {
                                        val s = scaleAnim.value
                                        scaleX = s
                                        scaleY = s
                                        translationX = offsetXAnim.value
                                        translationY = offsetYAnim.value
                                    }
                            )
                        }
                    }
                    isText -> {
                        GlassCard(
                            shape = RoundedCornerShape(24.dp),
                            contentPadding = 16.dp,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                                Text(
                                    text = textContent,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = tokens.textPrimary
                                )
                            }
                        }
                    }
                    else -> {
                        GlassCard(
                            shape = RoundedCornerShape(24.dp),
                            contentPadding = 28.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(88.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(tint.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(icon, contentDescription = entry.name, tint = tint, modifier = Modifier.size(48.dp))
                                }
                                Spacer(Modifier.height(16.dp))
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "${formatFileSize(entry.sizeBytes)} · ${entry.mimeType}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Diubah: ${formatTimestamp(entry.lastModified)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Bottom action strip
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                contentPadding = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onOpenWithSystem(entry) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Buka", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            onMoveToSafeVault(entry)
                            onBack()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = CatAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Amankan", color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = {
                        onMoveToTrash(entry)
                        onBack()
                    }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus ke Sampah", tint = CatRed)
                    }
                }
            }
        }
    }
}
