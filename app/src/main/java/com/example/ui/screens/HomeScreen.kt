package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.FileCategory
import com.example.data.model.FileEntry
import com.example.data.model.StorageInfo
import com.example.ui.components.FocusedGlassDropdownMenu
import com.example.ui.components.FocusedGlassMenuItem
import com.example.ui.components.GlassCard
import com.example.ui.components.softEntrance
import com.example.ui.theme.CatAmber
import com.example.ui.theme.CatAndroid
import com.example.ui.theme.CatBlue
import com.example.ui.theme.CatEmerald
import com.example.ui.theme.CatPink
import com.example.ui.theme.CatPurple
import com.example.ui.theme.CatRed
import com.example.data.model.AppMotionLevel
import com.example.ui.theme.KgMotion
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalMotionLevel
import com.example.ui.components.LocalBottomBarClearance
import com.example.ui.theme.gsapReveal
import com.example.ui.theme.gsapScrollReveal
import com.example.ui.theme.gsapTextReveal
import com.example.util.formatStorageGb
import java.io.File

@Composable
fun HomeScreen(
    internalStorage: StorageInfo,
    sdCardStorage: StorageInfo,
    recentImages: List<FileEntry>,
    trashCount: Int,
    vaultCount: Int,
    onCategoryClick: (FileCategory) -> Unit,
    onRecentImageClick: (FileEntry) -> Unit,
    onInternalStorageClick: () -> Unit,
    onSdCardClick: () -> Unit,
    onCloudClick: () -> Unit,
    onShareClick: () -> Unit,
    onScannerClick: () -> Unit,
    onSafeFolderClick: () -> Unit,
    onTrashClick: () -> Unit,
    onOpenSafPicker: () -> Unit,
    onOpenServerSheet: () -> Unit,
    onEmptyTrash: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val context = LocalContext.current
    var showOtherMenu by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 8.dp,
                bottom = LocalBottomBarClearance.current
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Section: Kategori
            item(key = "home_cat_header", contentType = "header") {
                SectionHeading(
                    text = stringResource(R.string.section_categories),
                    modifier = Modifier.gsapTextReveal(index = 0)
                )
            }
            item(key = "home_cat_grid", contentType = "tile_grid") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LiquidTileCard(
                            icon = Icons.Rounded.Image,
                            iconTint = CatBlue,
                            title = stringResource(R.string.cat_images),
                            subtitle = stringResource(R.string.browse_subtitle),
                            testTag = "category_images",
                            onClick = { onCategoryClick(FileCategory.IMAGES) },
                            modifier = Modifier.weight(1f).gsapReveal(index = 1)
                        )
                        LiquidTileCard(
                            icon = Icons.Rounded.Videocam,
                            iconTint = CatPurple,
                            title = stringResource(R.string.cat_videos),
                            subtitle = stringResource(R.string.browse_subtitle),
                            testTag = "category_videos",
                            onClick = { onCategoryClick(FileCategory.VIDEOS) },
                            modifier = Modifier.weight(1f).gsapReveal(index = 2)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LiquidTileCard(
                            icon = Icons.Rounded.MusicNote,
                            iconTint = CatPink,
                            title = stringResource(R.string.cat_audio),
                            subtitle = stringResource(R.string.browse_subtitle),
                            testTag = "category_audio",
                            onClick = { onCategoryClick(FileCategory.AUDIO) },
                            modifier = Modifier.weight(1f).gsapReveal(index = 3)
                        )
                        LiquidTileCard(
                            icon = Icons.Rounded.Description,
                            iconTint = CatAmber,
                            title = stringResource(R.string.cat_documents),
                            subtitle = stringResource(R.string.browse_subtitle),
                            testTag = "category_documents",
                            onClick = { onCategoryClick(FileCategory.DOCUMENTS) },
                            modifier = Modifier.weight(1f).gsapReveal(index = 4)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LiquidTileCard(
                            icon = Icons.Rounded.FolderZip,
                            iconTint = CatEmerald,
                            title = stringResource(R.string.cat_archives),
                            subtitle = stringResource(R.string.browse_subtitle),
                            testTag = "category_archives",
                            onClick = { onCategoryClick(FileCategory.ARCHIVES) },
                            modifier = Modifier.weight(1f).gsapReveal(index = 5)
                        )
                        LiquidTileCard(
                            icon = Icons.Rounded.Android,
                            iconTint = CatAndroid,
                            title = stringResource(R.string.cat_apps),
                            subtitle = stringResource(R.string.browse_subtitle),
                            testTag = "category_apps",
                            onClick = { onCategoryClick(FileCategory.APPS) },
                            modifier = Modifier.weight(1f).gsapReveal(index = 6)
                        )
                    }
                }
            }

            // Section: Gambar terbaru
            item(key = "home_recent_header", contentType = "header") {
                Column(modifier = Modifier.gsapTextReveal(index = 7)) {
                    Spacer(Modifier.height(6.dp))
                    SectionHeading(stringResource(R.string.section_recent_images))
                }
            }
            item(key = "home_recent_list", contentType = "recent_row") {
                if (recentImages.isEmpty()) {
                    Text(
                        text = stringResource(R.string.recent_images_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.textSecondary,
                        modifier = Modifier.padding(vertical = 10.dp).gsapTextReveal(index = 8)
                    )
                } else {
                    val thumbShape = remember { RoundedCornerShape(18.dp) }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(recentImages, key = { _, it -> it.id }, contentType = { _, _ -> "recent_image" }) { idx, image ->
                            val imageRequest = remember(image.id, image.path, image.lastModified) {
                                val model: Any = if (image.path.startsWith("content://")) image.path else File(image.path)
                                ImageRequest.Builder(context)
                                    .data(model)
                                    .crossfade(false)
                                    .size(200)
                                    .build()
                            }
                            GlassCard(
                                shape = thumbShape,
                                contentPadding = 0.dp,
                                onClick = { onRecentImageClick(image) },
                                modifier = Modifier
                                    .size(width = 88.dp, height = 88.dp)
                                    .gsapScrollReveal(index = idx)
                                    .testTag("recent_image_${image.name}")
                            ) {
                                AsyncImage(
                                    model = imageRequest,
                                    contentDescription = image.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }

            // Section: Penyimpanan
            item(key = "home_storage_header", contentType = "header") {
                Column(modifier = Modifier.gsapTextReveal(index = 8)) {
                    Spacer(Modifier.height(6.dp))
                    SectionHeading(stringResource(R.string.section_storage))
                }
            }
            item(key = "home_storage_grid", contentType = "tile_grid") {
                val internalSubtitle = if (internalStorage.totalBytes > 0L) {
                    "${formatStorageGb(internalStorage.usedBytes)} / ${formatStorageGb(internalStorage.totalBytes)}"
                } else {
                    "Ketuk untuk buka"
                }
                val sdSubtitle = if (sdCardStorage.isAvailable && sdCardStorage.totalBytes > 0L) {
                    "${formatStorageGb(sdCardStorage.usedBytes)} / ${formatStorageGb(sdCardStorage.totalBytes)}"
                } else {
                    stringResource(R.string.storage_sd_empty)
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LiquidTileCard(
                            icon = Icons.Rounded.Smartphone,
                            iconTint = CatBlue,
                            title = stringResource(R.string.storage_internal),
                            subtitle = internalSubtitle,
                            progress = if (internalStorage.totalBytes > 0L) internalStorage.usedFraction else null,
                            testTag = "storage_internal_card",
                            onClick = onInternalStorageClick,
                            modifier = Modifier.weight(1f).gsapReveal(index = 9)
                        )
                        LiquidTileCard(
                            icon = Icons.Rounded.SdStorage,
                            iconTint = CatPurple,
                            title = stringResource(R.string.storage_sd),
                            subtitle = sdSubtitle,
                            progress = if (sdCardStorage.isAvailable && sdCardStorage.totalBytes > 0L) sdCardStorage.usedFraction else null,
                            testTag = "storage_sd_card",
                            onClick = onSdCardClick,
                            modifier = Modifier.weight(1f).gsapReveal(index = 10)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LiquidTileCard(
                            icon = Icons.Rounded.CloudUpload,
                            iconTint = CatEmerald,
                            title = stringResource(R.string.storage_cloud),
                            subtitle = stringResource(R.string.storage_cloud_sub),
                            testTag = "storage_cloud_card",
                            onClick = onCloudClick,
                            modifier = Modifier.weight(1f).gsapReveal(index = 11)
                        )
                        LiquidTileCard(
                            icon = Icons.AutoMirrored.Rounded.Send,
                            iconTint = CatPink,
                            title = stringResource(R.string.storage_scanner),
                            subtitle = stringResource(R.string.storage_scanner_sub),
                            testTag = "storage_share_card",
                            onClick = onShareClick,
                            modifier = Modifier.weight(1f).gsapReveal(index = 12)
                        )
                    }
                }
            }

            // Section: Yang lain
            item {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().gsapTextReveal(index = 0),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionHeading(stringResource(R.string.section_other))
                    Box {
                        IconButton(
                            onClick = { showOtherMenu = true },
                            modifier = Modifier.testTag("other_more_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.cd_more),
                                tint = tokens.textSecondary
                            )
                        }
                        FocusedGlassDropdownMenu(
                            expanded = showOtherMenu,
                            onDismissRequest = { showOtherMenu = false },
                            offsetY = 48.dp,
                            minWidth = 204.dp,
                            modifier = Modifier.testTag("other_more_menu")
                        ) {
                            FocusedGlassMenuItem(
                                label = "Pilih Folder SAF",
                                testTag = "other_menu_saf",
                                onClick = {
                                    showOtherMenu = false
                                    onOpenSafPicker()
                                }
                            )
                            FocusedGlassMenuItem(
                                label = "Pemindai Penyimpanan",
                                testTag = "other_menu_scanner",
                                onClick = {
                                    showOtherMenu = false
                                    onScannerClick()
                                }
                            )
                            FocusedGlassMenuItem(
                                label = "Server Wi-Fi Lokal",
                                testTag = "other_menu_server",
                                onClick = {
                                    showOtherMenu = false
                                    onOpenServerSheet()
                                }
                            )
                            if (trashCount > 0) {
                                FocusedGlassMenuItem(
                                    label = "Kosongkan Sampah ($trashCount)",
                                    testTag = "other_menu_empty_trash",
                                    onClick = {
                                        showOtherMenu = false
                                        onEmptyTrash()
                                    }
                                )
                            }
                        }
                    }
                }
            }
            item(key = "home_other_grid", contentType = "tile_grid") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiquidTileCard(
                        icon = Icons.Rounded.Folder,
                        iconTint = CatAmber,
                        title = stringResource(R.string.other_safe_folder),
                        subtitle = if (vaultCount > 0) "$vaultCount file terkunci" else null,
                        testTag = "other_safe_folder_card",
                        onClick = onSafeFolderClick,
                        modifier = Modifier.weight(1f).gsapReveal(index = 1)
                    )
                    LiquidTileCard(
                        icon = Icons.Rounded.DeleteOutline,
                        iconTint = CatRed,
                        title = stringResource(R.string.other_trash),
                        subtitle = if (trashCount > 0) "$trashCount item" else null,
                        testTag = "other_trash_card",
                        onClick = onTrashClick,
                        modifier = Modifier.weight(1f).gsapReveal(index = 2)
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(text: String, modifier: Modifier = Modifier) {
    val tokens = LocalGlassTokens.current
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = tokens.textPrimary,
        modifier = modifier.padding(vertical = 2.dp)
    )
}

@Composable
private fun LiquidTileCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String?,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    progress: Float? = null
) {
    val tokens = LocalGlassTokens.current
    val tileShape = remember { RoundedCornerShape(22.dp) }
    GlassCard(
        modifier = modifier
            .height(if (progress != null) 80.dp else 72.dp)
            .testTag(testTag),
        shape = tileShape,
        contentPadding = 14.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (progress != null) {
                val motionLevel = LocalMotionLevel.current
                var barStarted by remember { mutableStateOf(motionLevel == AppMotionLevel.OFF) }
                LaunchedEffect(motionLevel) { barStarted = true }
                val animatedProgress by animateFloatAsState(
                    targetValue = if (barStarted) progress.coerceIn(0f, 1f) else 0f,
                    animationSpec = tween(
                        durationMillis = KgMotion.durationFor(motionLevel, 720),
                        delayMillis = if (motionLevel == AppMotionLevel.OFF) 0 else 140,
                        easing = KgMotion.ExpoOut
                    ),
                    label = "storage_bar_fill"
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = iconTint,
                    trackColor = iconTint.copy(alpha = 0.18f)
                )
            }
        }
    }
}
