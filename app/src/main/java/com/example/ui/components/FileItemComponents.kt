package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.FileEntry
import com.example.ui.theme.CatAmber
import com.example.ui.theme.CatAndroid
import com.example.ui.theme.CatBlue
import com.example.ui.theme.CatEmerald
import com.example.ui.theme.CatPink
import com.example.ui.theme.CatPurple
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.gsapPressScale
import com.example.util.formatFileSize
import com.example.util.formatShortDate
import java.io.File

fun fileVisualFor(entry: FileEntry): Pair<ImageVector, Color> = when {
    entry.isDirectory -> Icons.Rounded.Folder to CatAmber
    entry.isImage -> Icons.Rounded.Image to CatBlue
    entry.isVideo -> Icons.Rounded.VideoFile to CatPurple
    entry.isAudio -> Icons.Rounded.AudioFile to CatPink
    entry.isArchive -> Icons.Rounded.FolderZip to CatEmerald
    entry.isApk -> Icons.Rounded.Android to CatAndroid
    entry.mimeType.startsWith("text/") || entry.extension in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx") ->
        Icons.Rounded.Description to CatAmber
    else -> Icons.Rounded.InsertDriveFile to CatBlue
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileRowCard(
    entry: FileEntry,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val haptic = LocalHapticFeedback.current
    val (icon, tint) = remember(entry.isDirectory, entry.mimeType, entry.extension) { fileVisualFor(entry) }
    val context = LocalContext.current
    val borderColor = if (isSelected) tokens.accent else Color.Transparent
    val rowShape = remember { RoundedCornerShape(20.dp) }
    val thumbShape = remember { RoundedCornerShape(14.dp) }
    val interactionSource = remember { MutableInteractionSource() }

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .gsapPressScale(interactionSource, pressedScale = 0.975f)
            .testTag("file_row_${entry.name}")
            .then(
                if (isSelected) Modifier.border(BorderStroke(1.8.dp, borderColor), rowShape)
                else Modifier
            )
            .clip(rowShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(color = tokens.accent.copy(alpha = 0.25f)),
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            ),
        shape = rowShape,
        contentPadding = 12.dp,
        onClick = null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(thumbShape)
                    .background(tint.copy(alpha = if (tokens.isDark) 0.22f else 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                if (entry.isImage) {
                    val imageRequest = remember(entry.id, entry.path, entry.lastModified) {
                        val model: Any = if (entry.path.startsWith("content://")) entry.path else File(entry.path)
                        ImageRequest.Builder(context)
                            .data(model)
                            .crossfade(false)
                            .size(128)
                            .build()
                    }
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = entry.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = entry.name,
                        tint = tint,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                val subtitle = if (entry.isDirectory) {
                    if (entry.isSaf) "Folder · ${formatShortDate(entry.lastModified)}"
                    else "${entry.childCount} item · ${formatShortDate(entry.lastModified)}"
                } else {
                    "${formatFileSize(entry.sizeBytes)} · ${formatShortDate(entry.lastModified)}"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isSelectionMode || isSelected) {
                IconButton(onClick = onClick) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = if (isSelected) "Terpilih" else "Pilih",
                        tint = if (isSelected) tokens.accent else tokens.textSecondary.copy(alpha = 0.45f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else {
                IconButton(onClick = onMoreClick) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Aksi file",
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileGridCard(
    entry: FileEntry,
    isSelected: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null
) {
    val tokens = LocalGlassTokens.current
    val haptic = LocalHapticFeedback.current
    val (icon, tint) = remember(entry.isDirectory, entry.mimeType, entry.extension) { fileVisualFor(entry) }
    val context = LocalContext.current
    val cardShape = remember { RoundedCornerShape(20.dp) }
    val thumbShape = remember { RoundedCornerShape(14.dp) }
    val interactionSource = remember { MutableInteractionSource() }

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .gsapPressScale(interactionSource, pressedScale = 0.965f)
            .testTag("file_grid_${entry.name}")
            .then(
                if (isSelected) Modifier.border(BorderStroke(1.8.dp, tokens.accent), cardShape)
                else Modifier
            )
            .clip(cardShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(color = tokens.accent.copy(alpha = 0.25f)),
                onClick = onClick,
                onLongClick = onLongClick?.let { cb ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        cb()
                    }
                }
            ),
        shape = cardShape,
        contentPadding = 10.dp,
        onClick = null
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.15f)
                    .clip(thumbShape)
                    .background(tint.copy(alpha = if (tokens.isDark) 0.22f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                if (entry.isImage) {
                    val imageRequest = remember(entry.id, entry.path, entry.lastModified) {
                        val model: Any = if (entry.path.startsWith("content://")) entry.path else File(entry.path)
                        ImageRequest.Builder(context)
                            .data(model)
                            .crossfade(false)
                            .size(220)
                            .build()
                    }
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = entry.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = entry.name,
                        tint = tint,
                        modifier = Modifier.size(38.dp)
                    )
                }
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Terpilih",
                            tint = tokens.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Start
                    )
                    Text(
                        text = if (entry.isDirectory) "${entry.childCount} item" else formatFileSize(entry.sizeBytes),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true),
                            onClick = onMoreClick
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Opsi",
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
