package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.FileEntry
import com.example.data.repository.ArchiveItem
import com.example.data.repository.CropPreset
import com.example.data.repository.MediaAndArchiveEngine
import com.example.data.repository.PhotoEditFilter
import com.example.ui.components.FocusedGlassDialog
import com.example.ui.components.GlassBackHeader
import com.example.ui.components.GlassCard
import com.example.ui.theme.CatAmber
import com.example.ui.theme.CatBlue
import com.example.ui.theme.CatEmerald
import com.example.ui.theme.CatRed
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.gsapReveal
import com.example.ui.theme.gsapScrollReveal
import com.example.util.formatFileSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun ArchiveBrowserScreen(
    entry: FileEntry,
    autoExtract: Boolean,
    primaryStorageRoot: File,
    onBack: () -> Unit,
    onOpenExtractedFolder: (File) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val tokens = LocalGlassTokens.current
    val scope = rememberCoroutineScope()

    var items by remember { mutableStateOf<List<ArchiveItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isExtracting by remember { mutableStateOf(false) }
    var extractedCount by remember { mutableIntStateOf(0) }
    var currentFileLabel by remember { mutableStateOf("") }
    var extractedTargetDir by remember { mutableStateOf<File?>(null) }
    var showDestPicker by remember { mutableStateOf(false) }

    val startExtraction: (File, Set<String>?) -> Unit = { dest, subset ->
        if (!isExtracting) {
            isExtracting = true
            extractedCount = 0
            currentFileLabel = "Menyiapkan..."
            scope.launch {
                MediaAndArchiveEngine.extractArchive(
                    context = context,
                    entry = entry,
                    targetDir = dest,
                    selectedPaths = subset,
                    onProgress = { count, label ->
                        extractedCount = count
                        currentFileLabel = label
                    }
                ).onSuccess { outDir ->
                    isExtracting = false
                    extractedTargetDir = outDir
                    onMessage("Berhasil diekstrak ke ${outDir.name}")
                }.onFailure { err ->
                    isExtracting = false
                    errorMessage = err.localizedMessage ?: "Gagal mengekstrak arsip"
                    onMessage(errorMessage ?: "Gagal mengekstrak arsip")
                }
            }
        }
    }

    LaunchedEffect(entry.id) {
        isLoading = true
        errorMessage = null
        MediaAndArchiveEngine.listArchiveEntries(context, entry)
            .onSuccess { list ->
                items = list
                isLoading = false
                if (autoExtract) {
                    val dest = MediaAndArchiveEngine.defaultExtractFolder(entry, primaryStorageRoot)
                    startExtraction(dest, null)
                }
            }
            .onFailure { err ->
                isLoading = false
                errorMessage = err.localizedMessage ?: "Tidak dapat membaca isi arsip"
                if (autoExtract) {
                    val dest = MediaAndArchiveEngine.defaultExtractFolder(entry, primaryStorageRoot)
                    startExtraction(dest, null)
                }
            }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
            GlassBackHeader(
                title = entry.name,
                onBack = onBack
            )

            // Action summary card
            GlassCard(
                shape = RoundedCornerShape(22.dp),
                contentPadding = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .gsapReveal(index = 0)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(CatEmerald.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.FolderZip, contentDescription = null, tint = CatEmerald)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${items.size} item · ${formatFileSize(entry.sizeBytes)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = tokens.textPrimary
                            )
                            Text(
                                text = if (selectedPaths.isNotEmpty()) "${selectedPaths.size} item dipilih" else "Format didukung: ZIP, TAR, GZ",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                    }

                    if (isExtracting) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = CatEmerald
                        )
                        Text(
                            text = "Mengekstrak ($extractedCount): $currentFileLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (extractedTargetDir != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = CatEmerald, modifier = Modifier.size(20.dp))
                            Text(
                                text = "Tersimpan di: ${extractedTargetDir?.name}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = CatEmerald,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Button(
                                onClick = { extractedTargetDir?.let(onOpenExtractedFolder) },
                                colors = ButtonDefaults.buttonColors(containerColor = CatEmerald),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("archive_open_extracted_button")
                            ) {
                                Text("Buka Folder", color = Color.White, maxLines = 1)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val dest = MediaAndArchiveEngine.defaultExtractFolder(entry, primaryStorageRoot)
                                    val subset = selectedPaths.takeIf { it.isNotEmpty() }
                                    startExtraction(dest, subset)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("archive_extract_all_button")
                            ) {
                                Icon(Icons.Rounded.Unarchive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (selectedPaths.isNotEmpty()) "Ekstrak Pilihan" else "Ekstrak di Sini",
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = { showDestPicker = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("archive_choose_dest_button")
                            ) {
                                Text("Pilih Tujuan", color = tokens.textPrimary, maxLines = 1)
                            }
                        }
                    }
                }
            }

            when {
                isLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = tokens.accent)
                    }
                }
                errorMessage != null && items.isEmpty() -> {
                    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(errorMessage ?: "Gagal membuka arsip", color = CatRed, textAlign = TextAlign.Center)
                    }
                }
                items.isEmpty() -> {
                    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("Arsip kosong.", color = tokens.textSecondary)
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 36.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(items, key = { _, it -> it.path }) { idx, item ->
                            val checked = item.path in selectedPaths
                            GlassCard(
                                shape = RoundedCornerShape(18.dp),
                                contentPadding = 10.dp,
                                onClick = {
                                    selectedPaths = if (checked) selectedPaths - item.path else selectedPaths + item.path
                                },
                                modifier = Modifier.fillMaxWidth().gsapScrollReveal(index = idx)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            selectedPaths = if (isChecked) selectedPaths + item.path else selectedPaths - item.path
                                        }
                                    )
                                    Icon(
                                        imageVector = if (item.isDirectory) Icons.Rounded.Folder else Icons.AutoMirrored.Rounded.InsertDriveFile,
                                        contentDescription = null,
                                        tint = if (item.isDirectory) CatAmber else CatBlue,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (item.isDirectory) "Folder" else "${formatFileSize(item.sizeBytes)} · ${item.path}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDestPicker) {
        FolderPickerDialog(
            title = "Pilih Folder Ekstrak",
            initialDir = primaryStorageRoot,
            confirmLabel = "Ekstrak ke Sini",
            onDismiss = { showDestPicker = false },
            onFolderPicked = { dest ->
                showDestPicker = false
                val subset = selectedPaths.takeIf { it.isNotEmpty() }
                startExtraction(dest, subset)
            }
        )
    }
}

@Composable
fun MediaEditorScreen(
    entry: FileEntry,
    initialVideoPosMs: Long,
    primaryStorageRoot: File,
    onBack: () -> Unit,
    onSavedFile: (File) -> Unit,
    onOpenExternalEditor: (FileEntry) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val tokens = LocalGlassTokens.current
    val scope = rememberCoroutineScope()

    if (entry.isImage) {
        var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
        var rotation by remember { mutableFloatStateOf(0f) }
        var flipH by remember { mutableStateOf(false) }
        var cropPreset by remember { mutableStateOf(CropPreset.FREE) }
        var filter by remember { mutableStateOf(PhotoEditFilter.ORIGINAL) }
        var isSaving by remember { mutableStateOf(false) }

        LaunchedEffect(entry.id) {
            MediaAndArchiveEngine.loadEditorPreviewBitmap(context, entry)
                .onSuccess { sourceBitmap = it }
                .onFailure { onMessage(it.localizedMessage ?: "Gagal membuka foto") }
        }

        DisposableEffect(Unit) {
            onDispose {
                sourceBitmap?.recycle()
                sourceBitmap = null
            }
        }

        val composeColorFilter = remember(filter) {
            if (filter == PhotoEditFilter.ORIGINAL) null
            else {
                val cm = MediaAndArchiveEngine.colorMatrixFor(filter)
                ColorFilter.colorMatrix(ColorMatrix(cm.array))
            }
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFF06080D))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Batal", tint = Color.White)
                }
                Text(
                    text = "Sunting Foto",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Button(
                    onClick = {
                        if (!isSaving) {
                            isSaving = true
                            scope.launch {
                                val outDir = MediaAndArchiveEngine.defaultOutputDirFor(entry, primaryStorageRoot)
                                MediaAndArchiveEngine.saveEditedImage(
                                    context = context,
                                    entry = entry,
                                    rotationDegrees = rotation,
                                    flipHorizontal = flipH,
                                    cropPreset = cropPreset,
                                    filter = filter,
                                    outputDir = outDir
                                ).onSuccess { saved ->
                                    isSaving = false
                                    onSavedFile(saved)
                                }.onFailure { err ->
                                    isSaving = false
                                    onMessage(err.localizedMessage ?: "Gagal menyimpan hasil edit")
                                }
                            }
                        }
                    },
                    enabled = !isSaving && sourceBitmap != null,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("photo_editor_save_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Text("Simpan", color = Color.White)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(20.dp)
                    .gsapReveal(index = 0, startScale = 0.95f),
                contentAlignment = Alignment.Center
            ) {
                val bmp = sourceBitmap
                if (bmp == null) {
                    CircularProgressIndicator(color = tokens.accent)
                } else {
                    val ratio = cropPreset.ratio
                    Box(
                        modifier = Modifier
                            .then(
                                if (ratio != null) Modifier.aspectRatio(ratio)
                                else Modifier.fillMaxSize()
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Pratinjau edit",
                            contentScale = if (ratio != null) ContentScale.Crop else ContentScale.Fit,
                            colorFilter = composeColorFilter,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    rotationZ = rotation
                                    scaleX = if (flipH) -1f else 1f
                                }
                        )
                    }
                }
            }

            // Editor controls deck
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .gsapReveal(index = 1, slideYDp = 22.dp)
                    .background(Color(0xE6111624))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Transform buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { rotation = (rotation + 90f) % 360f },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("editor_rotate_button")
                    ) {
                        Icon(Icons.Rounded.RotateRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Putar 90°", color = Color.White, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { flipH = !flipH },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("editor_flip_button")
                    ) {
                        Icon(Icons.Rounded.Flip, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Balik", color = Color.White, maxLines = 1)
                    }
                }

                // Crop ratio chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Crop, contentDescription = null, tint = Color(0xFFB3BCD1), modifier = Modifier.size(18.dp))
                    CropPreset.entries.forEach { preset ->
                        val active = cropPreset == preset
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (active) Color.White else Color(0xFFB3BCD1),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (active) tokens.accent else Color(0x22FFFFFF))
                                .clickable { cropPreset = preset }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                // Filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PhotoEditFilter.entries.forEach { item ->
                        val active = filter == item
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (active) Color.White else Color(0xFFC5CEE0),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (active) tokens.accent else Color(0x1EFFFFFF))
                                .clickable { filter = item }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    } else {
        // Lightweight Video Editor: Speed Preview + Snapshot PNG + System Editor
        var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
        var mediaPlayerRef by remember { mutableStateOf<android.media.MediaPlayer?>(null) }
        var isPlaying by remember { mutableStateOf(false) }
        var positionMs by remember { mutableLongStateOf(initialVideoPosMs) }
        var durationMs by remember { mutableLongStateOf(0L) }
        var speed by remember { mutableFloatStateOf(1f) }
        var isCapturing by remember { mutableStateOf(false) }

        val videoUri = remember(entry.path) {
            if (entry.path.startsWith("content://") || entry.path.startsWith("file://")) {
                Uri.parse(entry.path)
            } else {
                Uri.fromFile(File(entry.path))
            }
        }

        LaunchedEffect(isPlaying) {
            while (isPlaying) {
                videoViewRef?.let { vv ->
                    positionMs = runCatching { vv.currentPosition.toLong() }.getOrDefault(positionMs)
                }
                delay(250L)
            }
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFF06080D))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = Color.White)
                }
                Text(
                    text = "Sunting Video",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }

            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().gsapReveal(index = 0, startScale = 0.95f),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            videoViewRef = this
                            setVideoURI(videoUri)
                            setOnPreparedListener { mp ->
                                mediaPlayerRef = mp
                                durationMs = mp.duration.toLong().coerceAtLeast(0L)
                                seekTo(initialVideoPosMs.toInt().coerceAtLeast(100))
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                    runCatching { mp.playbackParams = mp.playbackParams.setSpeed(speed) }
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .gsapReveal(index = 1, slideYDp = 22.dp)
                    .background(Color(0xE6111624))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (durationMs > 0L) {
                    Slider(
                        value = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                        onValueChange = { f ->
                            positionMs = (f * durationMs).toLong()
                            runCatching { videoViewRef?.seekTo(positionMs.toInt()) }
                        },
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = tokens.accent)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        val vv = videoViewRef ?: return@IconButton
                        if (vv.isPlaying) {
                            vv.pause()
                            isPlaying = false
                        } else {
                            vv.start()
                            isPlaying = true
                        }
                    }) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Putar atau jeda",
                            tint = Color.White
                        )
                    }
                    listOf(0.5f, 1f, 1.5f, 2f).forEach { sp ->
                        val active = speed == sp
                        Text(
                            text = "${sp}x",
                            color = if (active) Color.White else Color(0xFFB3BCD1),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) tokens.accent else Color(0x22FFFFFF))
                                .clickable {
                                    speed = sp
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                        runCatching {
                                            mediaPlayerRef?.let { mp ->
                                                mp.playbackParams = mp.playbackParams.setSpeed(sp)
                                            }
                                        }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (!isCapturing) {
                                isCapturing = true
                                scope.launch {
                                    val outDir = MediaAndArchiveEngine.defaultOutputDirFor(entry, primaryStorageRoot)
                                    MediaAndArchiveEngine.saveVideoFramePng(context, entry, positionMs, outDir)
                                        .onSuccess {
                                            isCapturing = false
                                            onSavedFile(it)
                                        }
                                        .onFailure {
                                            isCapturing = false
                                            onMessage(it.localizedMessage ?: "Gagal mengambil frame")
                                        }
                                }
                            }
                        },
                        enabled = !isCapturing,
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ambil Frame PNG", color = Color.White, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onOpenExternalEditor(entry) },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("App Lain", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun FolderPickerDialog(
    title: String,
    initialDir: File,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onFolderPicked: (File) -> Unit
) {
    val tokens = LocalGlassTokens.current
    var currentDir by remember { mutableStateOf(initialDir) }
    var showNewFolderInput by remember { mutableStateOf(false) }

    val subFolders = remember(currentDir) {
        currentDir.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()
    }

    FocusedGlassDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                IconButton(onClick = { showNewFolderInput = true }) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Folder baru", tint = tokens.accent)
                }
            }
        },
        content = {
            Text(
                text = currentDir.name.ifBlank { "Penyimpanan Internal" },
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = tokens.accent
            )
            if (currentDir.parentFile != null && currentDir.absolutePath != initialDir.absolutePath) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { currentDir = currentDir.parentFile ?: currentDir }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Naik", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(".. (Kembali ke folder atas)", style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (subFolders.isEmpty()) {
                    item {
                        Text(
                            text = "Tidak ada subfolder di sini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    itemsIndexed(subFolders, key = { _, it -> it.absolutePath }) { idx, dir ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .gsapScrollReveal(index = idx, slideYDp = 8.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { currentDir = dir }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, tint = CatAmber, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = dir.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
        confirmButton = {
            Button(
                onClick = { onFolderPicked(currentDir) },
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(confirmLabel, color = Color.White, maxLines = 1)
            }
        }
    )

    if (showNewFolderInput) {
        TextInputDialog(
            title = "Folder Baru",
            initialValue = "",
            placeholder = "Nama folder",
            confirmLabel = "Buat",
            onDismiss = { showNewFolderInput = false },
            onConfirm = { name ->
                showNewFolderInput = false
                val newDir = File(currentDir, name)
                if (newDir.mkdirs()) {
                    currentDir = newDir
                }
            }
        )
    }
}
