package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Environment
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.rememberAsyncImagePainter
import com.example.data.model.FileCategory
import com.example.data.model.FileEntry
import com.example.data.model.ServerStatus
import com.example.data.repository.InstalledAppInfo
import com.example.data.repository.InstalledAppsRepository
import com.example.data.repository.StorageRepository
import com.example.ui.components.GlassBackHeader
import com.example.ui.components.GlassCard
import com.example.ui.components.fileVisualFor
import com.example.ui.components.softEntrance
import com.example.ui.theme.CatBlue
import com.example.ui.theme.CatEmerald
import com.example.ui.theme.CatPink
import com.example.ui.theme.CatPurple
import com.example.ui.theme.CatRed
import com.example.data.model.AppMotionLevel
import com.example.ui.theme.KgMotion
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalMotionLevel
import com.example.ui.theme.gsapReveal
import com.example.ui.theme.gsapScrollReveal
import com.example.util.QrHelper
import com.example.util.formatFileSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

private enum class ShareTab {
    MENU, SEND, RECEIVE
}

private data class ReceivedFileState(
    val name: String,
    val status: String,
    val progress: Float
)

@Composable
fun ShareScreen(
    storageRepo: StorageRepository,
    serverStatus: ServerStatus,
    hasAllFilesAccess: Boolean,
    onRequestAllFilesAccess: () -> Unit,
    onStartSelectionShare: (List<FileEntry>) -> Unit,
    onStopServer: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenWifiBrowser: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeMode by remember { mutableStateOf(ShareTab.MENU) }

    BackHandler {
        if (activeMode != ShareTab.MENU) {
            if (activeMode == ShareTab.SEND && serverStatus.isRunning && serverStatus.rootPath == "QR_SHARE") {
                onStopServer()
            }
            activeMode = ShareTab.MENU
        } else {
            onBack()
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 660.dp)
        ) {
            GlassBackHeader(
                title = when (activeMode) {
                    ShareTab.MENU -> "Berbagi File"
                    ShareTab.SEND -> "Kirim via QR"
                    ShareTab.RECEIVE -> "Terima via QR"
                },
                onBack = {
                    if (activeMode != ShareTab.MENU) {
                        if (activeMode == ShareTab.SEND && serverStatus.isRunning && serverStatus.rootPath == "QR_SHARE") {
                            onStopServer()
                        }
                        activeMode = ShareTab.MENU
                    } else {
                        onBack()
                    }
                }
            )

            val motionLevel = LocalMotionLevel.current
            AnimatedContent(
                targetState = activeMode,
                transitionSpec = {
                    if (motionLevel == AppMotionLevel.OFF) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        val enterMs = KgMotion.durationFor(motionLevel, 320)
                        val exitMs = KgMotion.durationFor(motionLevel, 170)
                        (fadeIn(tween(enterMs, easing = KgMotion.Power3Out)) +
                            slideInVertically(tween(enterMs, easing = KgMotion.ExpoOut)) { it / 14 }) togetherWith
                            (fadeOut(tween(exitMs, easing = KgMotion.Power2Out)) +
                                slideOutVertically(tween(exitMs, easing = KgMotion.Power2Out)) { -it / 22 })
                    }
                },
                label = "share_mode_anim",
                modifier = Modifier.weight(1f)
            ) { mode ->
                when (mode) {
                    ShareTab.MENU -> ShareMenuContent(
                        onSendClick = { activeMode = ShareTab.SEND },
                        onReceiveClick = { activeMode = ShareTab.RECEIVE },
                        onOpenScanner = onOpenScanner,
                        onOpenWifiBrowser = onOpenWifiBrowser
                    )
                    ShareTab.SEND -> ShareSendContent(
                        storageRepo = storageRepo,
                        serverStatus = serverStatus,
                        hasAllFilesAccess = hasAllFilesAccess,
                        onRequestAllFilesAccess = onRequestAllFilesAccess,
                        onStartShare = onStartSelectionShare,
                        onStopShare = onStopServer
                    )
                    ShareTab.RECEIVE -> ShareReceiveContent(
                        storageRepo = storageRepo
                    )
                }
            }
        }
    }
}

@Composable
private fun ShareMenuContent(
    onSendClick: () -> Unit,
    onReceiveClick: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenWifiBrowser: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "share_intro") {
            Text(
                text = "Kirim atau terima foto, video, musik, aplikasi, dokumen, dan file langsung lewat kode QR di jaringan Wi-Fi atau hotspot yang sama.",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
                modifier = Modifier.softEntrance(0)
            )
        }
        item(key = "share_actions_row") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .softEntrance(1)
            ) {
                // Kirim (paper plane pointing UP)
                GlassCard(
                    shape = RoundedCornerShape(26.dp),
                    contentPadding = 20.dp,
                    onClick = onSendClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(168.dp)
                        .testTag("share_send_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(CatBlue.copy(alpha = if (tokens.isDark) 0.24f else 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Kirim file",
                                tint = CatBlue,
                                modifier = Modifier
                                    .size(30.dp)
                                    .graphicsLayer { rotationZ = -90f }
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Kirim",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Pilih & tampilkan QR",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Terima (paper plane pointing DOWN)
                GlassCard(
                    shape = RoundedCornerShape(26.dp),
                    contentPadding = 20.dp,
                    onClick = onReceiveClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(168.dp)
                        .testTag("share_receive_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(CatEmerald.copy(alpha = if (tokens.isDark) 0.24f else 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Terima file",
                                tint = CatEmerald,
                                modifier = Modifier
                                    .size(30.dp)
                                    .graphicsLayer { rotationZ = 90f }
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Terima",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Pindai QR pengirim",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        item(key = "share_wifi_browser") {
            GlassCard(
                shape = RoundedCornerShape(22.dp),
                contentPadding = 16.dp,
                onClick = onOpenWifiBrowser,
                modifier = Modifier
                    .fillMaxWidth()
                    .softEntrance(2)
                    .testTag("share_open_wifi_server")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(CatPurple.copy(alpha = if (tokens.isDark) 0.22f else 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Wifi, contentDescription = null, tint = CatPurple, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Server Wi-Fi Browser",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = tokens.textPrimary
                        )
                        Text(
                            "Akses seluruh folder HP dari laptop atau browser",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                }
            }
        }

        // Preserve Pemindai Penyimpanan right inside Share menu (zero feature loss!)
        item(key = "share_storage_scanner") {
            GlassCard(
                shape = RoundedCornerShape(22.dp),
                contentPadding = 16.dp,
                onClick = onOpenScanner,
                modifier = Modifier
                    .fillMaxWidth()
                    .softEntrance(3)
                    .testTag("share_open_storage_scanner")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(CatPink.copy(alpha = if (tokens.isDark) 0.22f else 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.CropFree, contentDescription = null, tint = CatPink, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Pemindai Penyimpanan",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = tokens.textPrimary
                        )
                        Text(
                            "Temukan file besar, duplikat, dan APK lama",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareSendContent(
    storageRepo: StorageRepository,
    serverStatus: ServerStatus,
    hasAllFilesAccess: Boolean,
    onRequestAllFilesAccess: () -> Unit,
    onStartShare: (List<FileEntry>) -> Unit,
    onStopShare: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalGlassTokens.current
    val categories = remember {
        listOf(
            FileCategory.IMAGES,
            FileCategory.VIDEOS,
            FileCategory.AUDIO,
            FileCategory.DOCUMENTS,
            FileCategory.APPS,
            FileCategory.ARCHIVES
        )
    }
    var selectedCategory by remember { mutableStateOf(FileCategory.IMAGES) }
    var availableItems by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var installedAppsCache by remember { mutableStateOf<List<InstalledAppInfo>?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    val selectedMap = remember { mutableStateOf<LinkedHashMap<String, FileEntry>>(LinkedHashMap()) }

    val isSharingActive = serverStatus.isRunning && serverStatus.rootPath == "QR_SHARE"

    val qrBitmap: Bitmap? = remember(serverStatus.displayUrl, isSharingActive) {
        if (isSharingActive) QrHelper.generateQrBitmap(serverStatus.displayUrl, 520) else null
    }

    LaunchedEffect(selectedCategory, hasAllFilesAccess) {
        if (selectedCategory == FileCategory.APPS) {
            if (installedAppsCache == null) {
                isLoading = true
                installedAppsCache = InstalledAppsRepository.loadInstalledApps(context)
                    .filter { app ->
                        !app.isSystemApp &&
                            app.apkSourcePath.isNotBlank() &&
                            runCatching {
                                val f = File(app.apkSourcePath)
                                f.exists() && f.canRead()
                            }.getOrDefault(false)
                    }
                isLoading = false
            }
            return@LaunchedEffect
        }
        if (!hasAllFilesAccess) return@LaunchedEffect
        isLoading = true
        val mode = com.example.data.model.CategorySortMode.NEWEST_FIRST
        availableItems = storageRepo.queryCategory(
            category = selectedCategory,
            showHidden = false,
            sortOption = mode.option,
            sortDirection = mode.direction
        ).filter { !it.isSaf && !it.isDirectory }
        isLoading = false
    }

    if (isSharingActive) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GlassCard(
                shape = RoundedCornerShape(28.dp),
                contentPadding = 20.dp,
                modifier = Modifier.fillMaxWidth().gsapReveal(index = 0)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Pindai QR dari HP Penerima",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = tokens.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${selectedMap.value.size} file siap diterima di jaringan yang sama",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                    Spacer(Modifier.height(16.dp))
                    if (qrBitmap != null) {
                        Box(
                            modifier = Modifier
                                .size(220.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.White)
                                .padding(10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "Kode QR berbagi file",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(120.dp), tint = tokens.accent)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = serverStatus.displayUrl,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = CatEmerald
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Pastikan kedua HP terhubung ke Wi-Fi atau Hotspot yang sama.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Button(
                onClick = onStopShare,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CatRed),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("stop_qr_share_button")
            ) {
                Text("Hentikan Berbagi", color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!hasAllFilesAccess) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Izinkan Akses Semua File agar kamu bisa memilih gambar, video, musik, dokumen, dan APK untuk dikirim.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.textSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onRequestAllFilesAccess,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                ) {
                    Text("Izinkan Akses Semua File")
                }
            }
            return@Column
        }

        // Category pills
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories, key = { it.name }) { cat ->
                val isSelected = cat == selectedCategory
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) tokens.accent else tokens.cardSurface)
                        .border(
                            1.dp,
                            if (isSelected) tokens.accent else tokens.cardBorderTop,
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = cat.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) Color.White else tokens.textPrimary
                    )
                }
            }
        }

        // File list
        Box(modifier = Modifier.weight(1f)) {
            val currentApps = installedAppsCache.orEmpty()
            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = tokens.accent)
                }
            } else if (selectedCategory == FileCategory.APPS && currentApps.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                    Text("Belum ada aplikasi terinstal ditemukan.", color = tokens.textSecondary)
                }
            } else if (selectedCategory == FileCategory.APPS) {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(currentApps, key = { _, app -> "app:${app.packageName}" }) { idx, app ->
                        val entryKey = "app:${app.packageName}"
                        val isPicked = selectedMap.value.containsKey(entryKey)
                        GlassCard(
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = 12.dp,
                            onClick = {
                                val next = LinkedHashMap(selectedMap.value)
                                if (isPicked) next.remove(entryKey) else next[entryKey] = app.toShareFileEntry()
                                selectedMap.value = next
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .gsapScrollReveal(index = idx)
                                .then(
                                    if (isPicked) Modifier.border(1.6.dp, tokens.accent, RoundedCornerShape(18.dp))
                                    else Modifier
                                )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (app.icon != null) {
                                    Image(
                                        painter = rememberAsyncImagePainter(model = app.icon),
                                        contentDescription = app.appName,
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(CatEmerald.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Android,
                                            contentDescription = app.appName,
                                            tint = CatEmerald,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.titleSmall,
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
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = if (isPicked) "Dipilih" else "Pilih",
                                    tint = if (isPicked) tokens.accent else tokens.textSecondary.copy(alpha = 0.35f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            } else if (availableItems.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                    Text("Belum ada ${selectedCategory.title.lowercase()} ditemukan.", color = tokens.textSecondary)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(availableItems, key = { _, it -> it.id }) { idx, entry ->
                        val isPicked = selectedMap.value.containsKey(entry.id)
                        val (icon, tint) = fileVisualFor(entry)
                        GlassCard(
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = 12.dp,
                            onClick = {
                                val next = LinkedHashMap(selectedMap.value)
                                if (isPicked) next.remove(entry.id) else next[entry.id] = entry
                                selectedMap.value = next
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .gsapScrollReveal(index = idx)
                                .then(
                                    if (isPicked) Modifier.border(1.6.dp, tokens.accent, RoundedCornerShape(18.dp))
                                    else Modifier
                                )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(tint.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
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
                                    Text(
                                        text = formatFileSize(entry.sizeBytes),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = if (isPicked) "Dipilih" else "Pilih",
                                    tint = if (isPicked) tokens.accent else tokens.textSecondary.copy(alpha = 0.35f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom send CTA
            if (selectedMap.value.isNotEmpty()) {
                val totalBytes = selectedMap.value.values.sumOf { it.sizeBytes }
                Button(
                    onClick = { onStartShare(selectedMap.value.values.toList()) },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                        .height(52.dp)
                        .testTag("start_qr_send_button")
                ) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Kirim ${selectedMap.value.size} file (${formatFileSize(totalBytes)})",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun ShareReceiveContent(
    storageRepo: StorageRepository
) {
    val context = LocalContext.current
    val tokens = LocalGlassTokens.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var manualUrl by remember { mutableStateOf("") }
    var isDownloading by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    val receivedList = remember { mutableStateListOf<ReceivedFileState>() }
    var detectedUrl by remember { mutableStateOf<String?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    fun startDownloadFromServer(baseUrlRaw: String) {
        val cleanUrl = baseUrlRaw.trim().removeSuffix("/")
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            statusMessage = "Alamat tidak valid. Contoh: http://192.168.1.5:8080"
            return
        }
        if (isDownloading) return
        isDownloading = true
        statusMessage = "Menghubungkan ke pengirim..."
        receivedList.clear()

        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val manifestConn = (URL("$cleanUrl/manifest.json").openConnection() as HttpURLConnection).apply {
                        connectTimeout = 6000
                        readTimeout = 10000
                    }
                    val manifestText = manifestConn.inputStream.bufferedReader().use { it.readText() }
                    manifestConn.disconnect()

                    val json = JSONObject(manifestText)
                    val filesArr = json.getJSONArray("files")
                    val destDir = File(
                        storageRepo.getPrimaryStorageRoot(),
                        "${Environment.DIRECTORY_DOWNLOADS}/KG Manager"
                    ).apply { mkdirs() }

                    for (i in 0 until filesArr.length()) {
                        val item = filesArr.getJSONObject(i)
                        val name = File(item.getString("name")).name.ifBlank { "file_${i + 1}" }
                        val filePath = item.getString("url")
                        val totalSize = item.optLong("size", 0L).coerceAtLeast(1L)

                        withContext(Dispatchers.Main) {
                            receivedList.add(ReceivedFileState(name, "Mengunduh...", 0f))
                        }

                        val fileConn = (URL("$cleanUrl$filePath").openConnection() as HttpURLConnection).apply {
                            connectTimeout = 8000
                            readTimeout = 30000
                        }
                        val destFile = File(destDir, name)
                        fileConn.inputStream.use { input ->
                            FileOutputStream(destFile).use { output ->
                                val buf = ByteArray(16 * 1024)
                                var read: Int
                                var copied = 0L
                                while (input.read(buf).also { read = it } != -1) {
                                    output.write(buf, 0, read)
                                    copied += read
                                    val prog = (copied.toFloat() / totalSize.toFloat()).coerceIn(0f, 1f)
                                    withContext(Dispatchers.Main) {
                                        receivedList[i] = ReceivedFileState(name, "Mengunduh...", prog)
                                    }
                                }
                            }
                        }
                        fileConn.disconnect()

                        withContext(Dispatchers.Main) {
                            receivedList[i] = ReceivedFileState(name, "Tersimpan di Download/KG Manager", 1f)
                        }
                    }
                    filesArr.length()
                }
            }
            isDownloading = false
            result.onSuccess { count ->
                statusMessage = "Selesai! $count file disimpan di Download/KG Manager."
            }.onFailure { err ->
                statusMessage = "Gagal menerima: ${err.localizedMessage ?: "Periksa koneksi Wi-Fi"}"
            }
        }
    }

    LaunchedEffect(detectedUrl) {
        val url = detectedUrl ?: return@LaunchedEffect
        manualUrl = url
        startDownloadFromServer(url)
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "qr_scanner_area") {
            if (hasCameraPermission && !isDownloading && receivedList.isEmpty()) {
                GlassCard(
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.1f)
                            .clip(RoundedCornerShape(18.dp))
                    ) {
                        QrCameraPreview(
                            onQrDetected = { raw ->
                                if (detectedUrl == null && raw.startsWith("http")) {
                                    detectedUrl = raw
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(180.dp)
                                .border(2.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(20.dp))
                        )
                    }
                }
            } else if (!hasCameraPermission) {
                GlassCard(
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = 20.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Icon(
                            Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(46.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Izin Kamera untuk Pindai QR",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = tokens.textPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Atau masukkan alamat dari layar pengirim secara manual di bawah.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { cameraLauncher.launch(Manifest.permission.CAMERA) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                            modifier = Modifier.testTag("grant_camera_qr_button")
                        ) {
                            Text("Izinkan Kamera", color = Color.White)
                        }
                    }
                }
            }
        }

        item(key = "manual_url_card") {
            GlassCard(
                shape = RoundedCornerShape(22.dp),
                contentPadding = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Masukkan Alamat Pengirim",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = tokens.textPrimary
                    )
                    OutlinedTextField(
                        value = manualUrl,
                        onValueChange = { manualUrl = it },
                        placeholder = { Text("http://192.168.1.5:8080") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("receive_manual_url_input")
                    )
                    Button(
                        onClick = {
                            detectedUrl = null
                            startDownloadFromServer(manualUrl)
                        },
                        enabled = !isDownloading && manualUrl.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CatEmerald),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("receive_download_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Terima File", color = Color.White)
                    }
                }
            }
        }

        statusMessage?.let { msg ->
            item(key = "receive_status") {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (msg.startsWith("Selesai")) CatEmerald else tokens.textPrimary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        itemsIndexed(receivedList, key = { _, it -> it.name }) { idx, item ->
            GlassCard(
                shape = RoundedCornerShape(18.dp),
                contentPadding = 14.dp,
                modifier = Modifier.fillMaxWidth().gsapScrollReveal(index = idx)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    LinearProgressIndicator(
                        progress = { item.progress },
                        color = CatEmerald,
                        trackColor = CatEmerald.copy(alpha = 0.16f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Text(item.status, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun QrCameraPreview(
    onQrDetected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            executor.shutdown()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                runCatching {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { imageAnalysis ->
                            imageAnalysis.setAnalyzer(executor) { imageProxy ->
                                val plane = imageProxy.planes.firstOrNull()
                                if (plane != null) {
                                    val buffer = plane.buffer
                                    val bytes = ByteArray(buffer.remaining())
                                    buffer.get(bytes)
                                    val decoded = QrHelper.decodeQrFromYuv(
                                        data = bytes,
                                        width = imageProxy.width,
                                        height = imageProxy.height
                                    )
                                    if (!decoded.isNullOrBlank()) {
                                        ContextCompat.getMainExecutor(context).execute {
                                            onQrDetected(decoded)
                                        }
                                    }
                                }
                                imageProxy.close()
                            }
                        }
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        }
    )
}

private fun InstalledAppInfo.toShareFileEntry(): FileEntry {
    val cleanFileName = "${appName}-v${versionName}"
        .replace(Regex("[^a-zA-Z0-9._-]"), "_")
        .trim('_')
        .ifBlank { packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_") } + ".apk"
    return FileEntry(
        id = "app:$packageName",
        name = cleanFileName,
        path = apkSourcePath,
        isDirectory = false,
        sizeBytes = sizeBytes,
        lastModified = lastUpdateTime,
        mimeType = "application/vnd.android.package-archive",
        isSaf = false
    )
}

