package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.data.model.AppFilterMode
import com.example.data.model.CategorySortMode
import com.example.data.repository.InstalledAppInfo
import com.example.ui.components.FocusedGlassDialog
import com.example.ui.components.FocusedGlassDropdownMenu
import com.example.ui.components.FocusedGlassMenuItem
import com.example.ui.components.GlassBackHeader
import com.example.ui.components.GlassCard
import com.example.ui.theme.CatBlue
import com.example.ui.theme.CatEmerald
import com.example.ui.theme.CatRed
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.gsapPressScale
import com.example.ui.theme.gsapReveal
import com.example.ui.theme.gsapScrollReveal
import com.example.ui.theme.gsapTextReveal
import com.example.util.formatFileSize

/**
 * Displays real installed apps on the device (not .apk files) with Pengguna / Semua / Sistem
 * filter chips, sorting, original app icons, and working action popup card.
 */
@Composable
fun InstalledAppsScreen(
    apps: List<InstalledAppInfo>,
    isLoading: Boolean,
    filterMode: AppFilterMode,
    sortMode: CategorySortMode,
    onChangeFilter: (AppFilterMode) -> Unit,
    onChangeSortMode: (CategorySortMode) -> Unit,
    onRefresh: () -> Unit,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onExtractApk: (InstalledAppInfo) -> Unit,
    onShareApk: (InstalledAppInfo) -> Unit,
    onOpenAppInfo: (InstalledAppInfo) -> Unit,
    onUninstallApp: (InstalledAppInfo) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val tokens = LocalGlassTokens.current
    var showSortMenu by remember { mutableStateOf(false) }
    var selectedApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

    val visibleApps = remember(apps, filterMode, sortMode) {
        val filtered = when (filterMode) {
            AppFilterMode.USER -> apps.filter { !it.isSystemApp }
            AppFilterMode.ALL -> apps
            AppFilterMode.SYSTEM -> apps.filter { it.isSystemApp }
        }
        when (sortMode) {
            CategorySortMode.NAME_ASC -> filtered.sortedBy { it.appName.lowercase() }
            CategorySortMode.NAME_DESC -> filtered.sortedByDescending { it.appName.lowercase() }
            CategorySortMode.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
            CategorySortMode.SIZE_ASC -> filtered.sortedBy { it.sizeBytes }
            CategorySortMode.NEWEST_FIRST -> filtered.sortedByDescending { it.lastUpdateTime }
            CategorySortMode.OLDEST_FIRST -> filtered.sortedBy { it.lastUpdateTime }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
            GlassBackHeader(
                title = "Aplikasi Terinstal",
                onBack = onBack,
                trailing = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(tokens.cardSurface)
                                .border(1.dp, tokens.cardBorderTop, RoundedCornerShape(16.dp))
                                .clickable(enabled = !isLoading, onClick = onRefresh)
                                .testTag("apps_refresh_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Segarkan daftar aplikasi",
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Box {
                            Row(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(tokens.cardSurface)
                                    .border(1.dp, tokens.cardBorderTop, RoundedCornerShape(16.dp))
                                    .clickable { showSortMenu = true }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("apps_sort_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = "Urutkan aplikasi",
                                    tint = tokens.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Urutkan",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = tokens.textPrimary
                                )
                            }
                            FocusedGlassDropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                CategorySortMode.entries.forEach { mode ->
                                    FocusedGlassMenuItem(
                                        label = mode.label,
                                        selected = mode == sortMode,
                                        onClick = {
                                            showSortMenu = false
                                            onChangeSortMode(mode)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            )

            // Filter chips: Pengguna / Semua / Sistem
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppFilterMode.entries.forEachIndexed { idx, mode ->
                    val active = mode == filterMode
                    val bg = if (active) tokens.accent else tokens.cardSurface
                    val fg = if (active) Color.White else tokens.textPrimary
                    Box(
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .gsapReveal(index = idx, slideYDp = 8.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(bg)
                            .border(
                                width = 1.dp,
                                color = if (active) tokens.accent else tokens.cardBorderTop,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable { onChangeFilter(mode) }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("apps_filter_${mode.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = fg
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${visibleApps.size} app",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textSecondary,
                    modifier = Modifier.gsapTextReveal(0)
                )
            }

            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = tokens.accent)
                        Text(
                            text = "Memuat aplikasi terinstal…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                    }
                }
            } else if (visibleApps.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Tidak ada aplikasi ditemukan untuk filter ${filterMode.label}.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.textSecondary
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(
                        items = visibleApps,
                        key = { _, app -> app.packageName }
                    ) { idx, app ->
                        InstalledAppRow(
                            app = app,
                            index = idx,
                            onClick = { selectedApp = app }
                        )
                    }
                }
            }
        }

        selectedApp?.let { app ->
            FocusedGlassDialog(
                onDismissRequest = { selectedApp = null },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppIconBadge(app = app, size = 40.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.appName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "v${app.versionName} · ${formatFileSize(app.sizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                    }
                },
                content = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        AppActionRow(
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            label = "Buka Aplikasi",
                            tint = CatEmerald,
                            index = 0,
                            onClick = {
                                selectedApp = null
                                onLaunchApp(app)
                            }
                        )
                        AppActionRow(
                            icon = Icons.Rounded.Download,
                            label = "Ekstrak APK ke Download",
                            index = 1,
                            onClick = {
                                selectedApp = null
                                onExtractApk(app)
                            }
                        )
                        AppActionRow(
                            icon = Icons.AutoMirrored.Rounded.Send,
                            label = "Bagikan APK",
                            index = 2,
                            onClick = {
                                selectedApp = null
                                onShareApk(app)
                            }
                        )
                        AppActionRow(
                            icon = Icons.Rounded.Info,
                            label = "Info Aplikasi",
                            index = 3,
                            onClick = {
                                selectedApp = null
                                onOpenAppInfo(app)
                            }
                        )
                        if (!app.isSystemApp) {
                            HorizontalDivider(color = tokens.divider, modifier = Modifier.padding(vertical = 4.dp))
                            AppActionRow(
                                icon = Icons.Rounded.DeleteOutline,
                                label = "Copot Pemasangan",
                                tint = CatRed,
                                index = 4,
                                onClick = {
                                    selectedApp = null
                                    onUninstallApp(app)
                                }
                            )
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun InstalledAppRow(
    app: InstalledAppInfo,
    index: Int,
    onClick: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    GlassCard(
        shape = RoundedCornerShape(20.dp),
        contentPadding = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .gsapScrollReveal(index = index)
            .gsapPressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = tokens.accent.copy(alpha = 0.2f)),
                onClick = onClick
            )
            .testTag("installed_app_${app.packageName}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppIconBadge(app = app, size = 46.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (app.isSystemApp) {
                        Text(
                            text = "Sistem",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = CatBlue,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(CatBlue.copy(alpha = if (tokens.isDark) 0.24f else 0.14f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "v${app.versionName} · ${formatFileSize(app.sizeBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary
                )
            }
        }
    }
}

@Composable
private fun AppIconBadge(app: InstalledAppInfo, size: androidx.compose.ui.unit.Dp) {
    val tokens = LocalGlassTokens.current
    if (app.icon != null) {
        Image(
            painter = rememberAsyncImagePainter(model = app.icon),
            contentDescription = app.appName,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
                .background(CatEmerald.copy(alpha = if (tokens.isDark) 0.25f else 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Android,
                contentDescription = app.appName,
                tint = CatEmerald,
                modifier = Modifier.size(size * 0.56f)
            )
        }
    }
}

@Composable
private fun AppActionRow(
    icon: ImageVector,
    label: String,
    index: Int,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val fg = tint ?: tokens.textPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .gsapReveal(index = index, slideYDp = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = fg, modifier = Modifier.size(21.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
            color = fg
        )
    }
}
