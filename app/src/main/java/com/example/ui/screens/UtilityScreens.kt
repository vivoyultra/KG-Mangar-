package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.CloudService
import com.example.data.model.FileCategory
import com.example.data.model.FileEntry
import com.example.ui.components.FileGridCard
import com.example.ui.components.FileRowCard
import com.example.ui.components.GlassBackHeader
import com.example.ui.components.GlassCard
import com.example.ui.components.fileVisualFor
import com.example.ui.theme.CatAmber
import com.example.ui.theme.CatBlue
import com.example.ui.theme.CatEmerald
import com.example.ui.theme.CatPurple
import com.example.ui.theme.CatRed
import com.example.ui.theme.LocalGlassTokens
import com.example.util.formatFileSize
import com.example.util.formatTimestamp
import com.example.util.isTextLikeFile
import java.io.File

@Composable
fun CategoryBrowserScreen(
    category: FileCategory,
    files: List<FileEntry>,
    isLoading: Boolean,
    hasAllFilesAccess: Boolean,
    isGridMode: Boolean,
    onBack: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onEntryClick: (FileEntry) -> Unit,
    onMoveToTrash: (FileEntry) -> Unit,
    onShare: (FileEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val tokens = LocalGlassTokens.current

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
            GlassBackHeader(title = category.title, onBack = onBack)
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
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 36.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(files, key = { it.id }) { entry ->
                        FileGridCard(
                            entry = entry,
                            isSelected = false,
                            onClick = { onEntryClick(entry) },
                            onMoreClick = { onShare(entry) }
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(files, key = { it.id }) { entry ->
                        FileRowCard(
                            entry = entry,
                            isSelected = false,
                            isSelectionMode = false,
                            onClick = { onEntryClick(entry) },
                            onLongClick = {},
                            onMoreClick = { onMoveToTrash(entry) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CloudScreen(
    services: List<CloudService>,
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
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        text = "Buka langsung layanan penyimpanan cloud favorit Anda. Jika aplikasi belum terpasang, versi web resmi akan dibuka.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary
                    )
                }
                items(services) { service ->
                    val tint = palette[services.indexOf(service) % palette.size]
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
                        modifier = Modifier.fillMaxWidth().testTag("cloud_${service.name}")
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
    onMoveToTrash: (FileEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val tokens = LocalGlassTokens.current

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
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 36.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(results, key = { it.id }) { entry ->
                            FileRowCard(
                                entry = entry,
                                isSelected = false,
                                isSelectionMode = false,
                                onClick = { onEntryClick(entry) },
                                onLongClick = {},
                                onMoreClick = { onMoveToTrash(entry) }
                            )
                        }
                    }
                }
            }
        }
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
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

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
                                    .pointerInput(Unit) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            scale = (scale * zoom).coerceIn(1f, 4f)
                                            if (scale > 1f) {
                                                offsetX += pan.x
                                                offsetY += pan.y
                                            } else {
                                                offsetX = 0f
                                                offsetY = 0f
                                            }
                                        }
                                    }
                                    .graphicsLayer(
                                        scaleX = scale,
                                        scaleY = scale,
                                        translationX = offsetX,
                                        translationY = offsetY
                                    )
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
