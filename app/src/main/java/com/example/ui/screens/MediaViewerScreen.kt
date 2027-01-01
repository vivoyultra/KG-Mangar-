package com.example.ui.screens

import android.net.Uri
import android.widget.VideoView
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.FileEntry
import com.example.ui.components.FocusedGlassDialog
import com.example.data.model.AppMotionLevel
import com.example.ui.theme.CatRed
import com.example.ui.theme.KgMotion
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalMotionLevel
import com.example.ui.theme.gsapReveal
import com.example.util.formatDayMonth
import com.example.util.formatFileSize
import com.example.util.formatHourMinute
import com.example.util.formatTimestamp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun FullscreenMediaViewer(
    entry: FileEntry,
    isFavorite: Boolean,
    primaryStorageRoot: File,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShare: (FileEntry) -> Unit,
    onMoveToTrash: (FileEntry) -> Unit,
    onOpenEditor: (FileEntry, Long) -> Unit,
    onMoveToSafeVault: (FileEntry) -> Unit,
    onRename: (FileEntry, String) -> Unit,
    onCopyToFolder: (FileEntry, File) -> Unit,
    onMoveToFolder: (FileEntry, File) -> Unit,
    onOpenWithSystem: (FileEntry) -> Unit,
    onConvertToPdf: (FileEntry, Long) -> Unit,
    isBusyPdf: Boolean = false,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val tokens = LocalGlassTokens.current
    val motionLevel = LocalMotionLevel.current

    var controlsVisible by remember { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var folderPickerMode by remember { mutableStateOf<String?>(null) } // "copy" or "move"

    // Smooth GPU-animated image zoom/pan state
    val coroutineScope = rememberCoroutineScope()
    val imgScaleAnim = remember { Animatable(1f) }
    val imgOffsetXAnim = remember { Animatable(0f) }
    val imgOffsetYAnim = remember { Animatable(0f) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    // Video playback state
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var isVideoPlaying by remember { mutableStateOf(false) }
    var videoPositionMs by remember { mutableLongStateOf(0L) }
    var videoDurationMs by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    // Poll video position smoothly only while playing
    LaunchedEffect(entry.isVideo, isVideoPlaying) {
        while (entry.isVideo && isVideoPlaying) {
            val vv = videoViewRef
            if (vv != null && !isScrubbing) {
                videoPositionMs = runCatching { vv.currentPosition.toLong() }.getOrDefault(videoPositionMs)
                val d = runCatching { vv.duration.toLong() }.getOrDefault(0L)
                if (d > 0L) videoDurationMs = d
            }
            delay(250L)
        }
    }

    DisposableEffect(entry.id) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
            videoViewRef = null
        }
    }

    val barBg = Color(0xCC111624)
    val viewerText = Color(0xFFF5F7FF)
    val viewerSub = Color(0xFFB3BCD1)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF06080D))
    ) {
        // ---- Fullscreen Media Surface ----
        if (entry.isImage) {
            val model: Any = if (entry.path.startsWith("content://") || entry.path.startsWith("file://")) {
                Uri.parse(entry.path)
            } else {
                File(entry.path)
            }
            val zoomSpring = remember {
                spring<Float>(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { viewportSize = it }
                    .pointerInput(entry.id) {
                        detectTapGestures(
                            onTap = {
                                if (showMoreMenu) {
                                    showMoreMenu = false
                                } else {
                                    controlsVisible = !controlsVisible
                                }
                            },
                            onDoubleTap = { tapOffset ->
                                coroutineScope.launch {
                                    if (imgScaleAnim.targetValue > 1.05f || imgScaleAnim.value > 1.05f) {
                                        if (motionLevel == AppMotionLevel.OFF) {
                                            imgScaleAnim.snapTo(1f)
                                            imgOffsetXAnim.snapTo(0f)
                                            imgOffsetYAnim.snapTo(0f)
                                        } else {
                                            launch { imgScaleAnim.animateTo(1f, zoomSpring) }
                                            launch { imgOffsetXAnim.animateTo(0f, zoomSpring) }
                                            launch { imgOffsetYAnim.animateTo(0f, zoomSpring) }
                                        }
                                    } else {
                                        val targetScale = 2.6f
                                        val w = viewportSize.width.toFloat().coerceAtLeast(1f)
                                        val h = viewportSize.height.toFloat().coerceAtLeast(1f)
                                        val maxX = ((w * targetScale) - w) / 2f
                                        val maxY = ((h * targetScale) - h) / 2f
                                        val targetX = ((w / 2f - tapOffset.x) * (targetScale - 1f)).coerceIn(-maxX, maxX)
                                        val targetY = ((h / 2f - tapOffset.y) * (targetScale - 1f)).coerceIn(-maxY, maxY)
                                        if (motionLevel == AppMotionLevel.OFF) {
                                            imgScaleAnim.snapTo(targetScale)
                                            imgOffsetXAnim.snapTo(targetX)
                                            imgOffsetYAnim.snapTo(targetY)
                                        } else {
                                            launch { imgScaleAnim.animateTo(targetScale, zoomSpring) }
                                            launch { imgOffsetXAnim.animateTo(targetX, zoomSpring) }
                                            launch { imgOffsetYAnim.animateTo(targetY, zoomSpring) }
                                        }
                                    }
                                }
                            }
                        )
                    }
                    .pointerInput(entry.id) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (imgScaleAnim.value * zoom).coerceIn(1f, 4f)
                            val w = viewportSize.width.toFloat().coerceAtLeast(1f)
                            val h = viewportSize.height.toFloat().coerceAtLeast(1f)
                            val maxX = ((w * nextScale) - w) / 2f
                            val maxY = ((h * nextScale) - h) / 2f
                            val nextX = if (nextScale > 1.02f) {
                                (imgOffsetXAnim.value + pan.x).coerceIn(-maxX, maxX)
                            } else 0f
                            val nextY = if (nextScale > 1.02f) {
                                (imgOffsetYAnim.value + pan.y).coerceIn(-maxY, maxY)
                            } else 0f
                            coroutineScope.launch {
                                imgScaleAnim.snapTo(nextScale)
                                imgOffsetXAnim.snapTo(nextX)
                                imgOffsetYAnim.snapTo(nextY)
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(model)
                        .crossfade(true)
                        .build(),
                    contentDescription = entry.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val s = imgScaleAnim.value
                            scaleX = s
                            scaleY = s
                            translationX = imgOffsetXAnim.value
                            translationY = imgOffsetYAnim.value
                        }
                )
            }
        } else {
            // Built-in Video Player Surface
            val videoUri = remember(entry.path) {
                if (entry.path.startsWith("content://") || entry.path.startsWith("file://")) {
                    Uri.parse(entry.path)
                } else {
                    Uri.fromFile(File(entry.path))
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            if (showMoreMenu) {
                                showMoreMenu = false
                            } else {
                                controlsVisible = !controlsVisible
                            }
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            videoViewRef = this
                            setVideoURI(videoUri)
                            setOnPreparedListener { mp ->
                                videoDurationMs = mp.duration.toLong().coerceAtLeast(0L)
                                // Show first frame immediately
                                seekTo(100)
                                mp.setOnCompletionListener {
                                    isVideoPlaying = false
                                    controlsVisible = true
                                    videoPositionMs = videoDurationMs
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Centered Play/Pause Circle Button (matches Screenshot 2)
                AnimatedVisibility(
                    visible = controlsVisible || !isVideoPlaying,
                    enter = fadeIn(tween(KgMotion.durationFor(motionLevel, 240), easing = KgMotion.Power3Out)) +
                        scaleIn(
                            initialScale = if (motionLevel == AppMotionLevel.OFF) 1f else 0.88f,
                            animationSpec = tween(KgMotion.durationFor(motionLevel, 260), easing = KgMotion.ExpoOut)
                        ),
                    exit = fadeOut(tween(KgMotion.durationFor(motionLevel, 160), easing = KgMotion.Power2Out)) +
                        scaleOut(
                            targetScale = if (motionLevel == AppMotionLevel.OFF) 1f else 0.92f,
                            animationSpec = tween(KgMotion.durationFor(motionLevel, 160), easing = KgMotion.Power2Out)
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color(0x993E4350))
                            .border(1.dp, Color(0x55FFFFFF), CircleShape)
                            .testTag("video_center_play_button")
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.25f))
                            ) {
                                val vv = videoViewRef ?: return@clickable
                                if (vv.isPlaying) {
                                    vv.pause()
                                    isVideoPlaying = false
                                } else {
                                    if (videoDurationMs > 0L && videoPositionMs >= videoDurationMs - 300L) {
                                        vv.seekTo(0)
                                    }
                                    vv.start()
                                    isVideoPlaying = true
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isVideoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isVideoPlaying) "Jeda video" else "Putar video",
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
            }
        }

        // ---- Top Overlay Bar (Back, Date + Time, Love, Info) ----
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(KgMotion.durationFor(motionLevel, 260), easing = KgMotion.Power3Out)) +
                slideInVertically(tween(KgMotion.durationFor(motionLevel, 280), easing = KgMotion.ExpoOut)) { -it / 2 },
            exit = fadeOut(tween(KgMotion.durationFor(motionLevel, 170), easing = KgMotion.Power2Out)) +
                slideOutVertically(tween(KgMotion.durationFor(motionLevel, 170), easing = KgMotion.Power2Out)) { -it / 2 },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(barBg)
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("media_viewer_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali",
                        tint = viewerText,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatDayMonth(entry.lastModified),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        ),
                        color = viewerText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatHourMinute(entry.lastModified),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = viewerSub,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("media_viewer_favorite")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isFavorite) "Hapus dari suka" else "Suka",
                        tint = if (isFavorite) Color(0xFFFF5E7E) else viewerText,
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(
                    onClick = { showInfoDialog = true },
                    modifier = Modifier.testTag("media_viewer_info")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "Info detail",
                        tint = viewerText,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // ---- Bottom Overlay Bar (+ Video Timeline when Video) ----
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(KgMotion.durationFor(motionLevel, 260), easing = KgMotion.Power3Out)) +
                slideInVertically(tween(KgMotion.durationFor(motionLevel, 280), easing = KgMotion.ExpoOut)) { it / 2 },
            exit = fadeOut(tween(KgMotion.durationFor(motionLevel, 170), easing = KgMotion.Power2Out)) +
                slideOutVertically(tween(KgMotion.durationFor(motionLevel, 170), easing = KgMotion.Power2Out)) { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(barBg)
                    .navigationBarsPadding()
            ) {
                if (entry.isVideo && videoDurationMs > 0L) {
                    val progress = if (isScrubbing) scrubFraction else {
                        (videoPositionMs.toFloat() / videoDurationMs.toFloat()).coerceIn(0f, 1f)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = formatMediaTime(if (isScrubbing) (scrubFraction * videoDurationMs).toLong() else videoPositionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = viewerText
                        )
                        Slider(
                            value = progress,
                            onValueChange = {
                                isScrubbing = true
                                scrubFraction = it
                            },
                            onValueChangeFinished = {
                                isScrubbing = false
                                val target = (scrubFraction * videoDurationMs).toLong()
                                videoPositionMs = target
                                runCatching { videoViewRef?.seekTo(target.toInt()) }
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color(0x55FFFFFF)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatMediaTime(videoDurationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = viewerSub
                        )
                    }
                }

                // 5 Bottom Action Buttons: Bagikan, Hapus, Sunting, Kunci, Lainnya
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ViewerBottomAction(
                        icon = Icons.Rounded.OpenInNew,
                        label = "Bagikan",
                        testTag = "media_action_share",
                        onClick = { onShare(entry) },
                        modifier = Modifier.weight(1f)
                    )
                    ViewerBottomAction(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Hapus",
                        testTag = "media_action_delete",
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.weight(1f)
                    )
                    ViewerBottomAction(
                        icon = if (entry.isImage) Icons.Rounded.Tune else Icons.Rounded.ContentCut,
                        label = if (entry.isImage) "Edit" else "Sunting",
                        testTag = "media_action_edit",
                        onClick = {
                            runCatching { videoViewRef?.pause() }
                            isVideoPlaying = false
                            onOpenEditor(entry, videoPositionMs)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ViewerBottomAction(
                        icon = Icons.Rounded.Lock,
                        label = "Kunci",
                        testTag = "media_action_lock",
                        onClick = {
                            onMoveToSafeVault(entry)
                            onBack()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ViewerBottomAction(
                        icon = Icons.Rounded.MoreVert,
                        label = "Lainnya",
                        testTag = "media_action_more",
                        onClick = { showMoreMenu = !showMoreMenu },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Transparent dismiss layer + Floating "Lainnya" Card (exact style of Screenshot 3, ZERO background dimming!)
        AnimatedVisibility(
            visible = showMoreMenu && controlsVisible,
            enter = fadeIn(tween(KgMotion.durationFor(motionLevel, 200), easing = KgMotion.Power3Out)),
            exit = fadeOut(tween(KgMotion.durationFor(motionLevel, 140), easing = KgMotion.Power2Out)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Transparent)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showMoreMenu = false }
                    )
            ) {
                val cardShape = RoundedCornerShape(22.dp)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(
                            end = 12.dp,
                            bottom = if (entry.isVideo && videoDurationMs > 0L) 126.dp else 74.dp
                        )
                        .animateEnterExit(
                            enter = scaleIn(
                                initialScale = if (motionLevel == AppMotionLevel.OFF) 1f else 0.90f,
                                transformOrigin = TransformOrigin(0.92f, 0.95f),
                                animationSpec = tween(KgMotion.durationFor(motionLevel, 260), easing = KgMotion.ExpoOut)
                            ) + slideInVertically(
                                animationSpec = tween(KgMotion.durationFor(motionLevel, 260), easing = KgMotion.ExpoOut)
                            ) { it / 8 },
                            exit = scaleOut(
                                targetScale = if (motionLevel == AppMotionLevel.OFF) 1f else 0.94f,
                                transformOrigin = TransformOrigin(0.92f, 0.95f),
                                animationSpec = tween(KgMotion.durationFor(motionLevel, 140), easing = KgMotion.Power2Out)
                            )
                        )
                        .widthIn(min = 216.dp, max = 252.dp)
                        .shadow(22.dp, cardShape, ambientColor = Color(0x66000000))
                        .clip(cardShape)
                        .background(Color(0xF2171D2E))
                        .border(
                            1.dp,
                            Brush.verticalGradient(
                                listOf(Color(0x88FFFFFF), Color(0x28FFFFFF), Color(0x55FFFFFF))
                            ),
                            cardShape
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .padding(vertical = 8.dp)
                        .testTag("media_more_popup_card")
                ) {
                    MoreCardItem(
                        icon = Icons.Rounded.TextFields,
                        label = "Ganti nama",
                        testTag = "more_action_rename",
                        onClick = {
                            showMoreMenu = false
                            showRenameDialog = true
                        }
                    )
                    MoreCardItem(
                        icon = Icons.Rounded.ContentCopy,
                        label = "Salin ke",
                        testTag = "more_action_copy",
                        onClick = {
                            showMoreMenu = false
                            folderPickerMode = "copy"
                        }
                    )
                    MoreCardItem(
                        icon = Icons.Rounded.DriveFileMove,
                        label = "Pindahkan ke",
                        testTag = "more_action_move",
                        onClick = {
                            showMoreMenu = false
                            folderPickerMode = "move"
                        }
                    )
                    MoreCardItem(
                        icon = Icons.Rounded.OpenInNew,
                        label = "Buka dengan",
                        testTag = "more_action_open_with",
                        onClick = {
                            showMoreMenu = false
                            onOpenWithSystem(entry)
                        }
                    )
                    MoreCardItem(
                        icon = Icons.Rounded.PictureAsPdf,
                        label = if (entry.isVideo) "Frame ke PDF" else "Ubah menjadi PDF",
                        testTag = "more_action_to_pdf",
                        onClick = {
                            showMoreMenu = false
                            onConvertToPdf(entry, videoPositionMs)
                        }
                    )
                }
            }
        }

        if (isBusyPdf) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xE6141A29))
                    .padding(horizontal = 24.dp, vertical = 18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = tokens.accent, modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Text("Membuat file PDF...", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }

    // ---- Dialogs (all non-dimmed Focused Liquid Glass!) ----
    if (showInfoDialog) {
        FocusedGlassDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text("Info Media") },
            content = {
                MediaInfoLine("Nama", entry.name)
                MediaInfoLine("Ukuran", formatFileSize(entry.sizeBytes))
                MediaInfoLine("Tipe", entry.mimeType)
                if (entry.isVideo && videoDurationMs > 0L) {
                    MediaInfoLine("Durasi", formatMediaTime(videoDurationMs))
                }
                MediaInfoLine("Tanggal", formatTimestamp(entry.lastModified))
                MediaInfoLine("Lokasi", entry.path)
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) { Text("Tutup") }
            }
        )
    }

    if (showDeleteConfirm) {
        FocusedGlassDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Pindahkan ke Sampah?") },
            content = { Text("File \"${entry.name}\" akan dipindahkan ke Sampah.") },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Batal") }
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onMoveToTrash(entry)
                    onBack()
                }) { Text("Hapus", color = CatRed) }
            }
        )
    }

    if (showRenameDialog) {
        TextInputDialog(
            title = "Ganti Nama",
            initialValue = entry.name,
            placeholder = "Nama file baru",
            confirmLabel = "Simpan",
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                showRenameDialog = false
                onRename(entry, newName)
            }
        )
    }

    folderPickerMode?.let { mode ->
        FolderPickerDialog(
            title = if (mode == "copy") "Salin ke Folder" else "Pindahkan ke Folder",
            initialDir = primaryStorageRoot,
            confirmLabel = if (mode == "copy") "Salin di Sini" else "Pindah di Sini",
            onDismiss = { folderPickerMode = null },
            onFolderPicked = { dest ->
                folderPickerMode = null
                if (mode == "copy") {
                    onCopyToFolder(entry, dest)
                } else {
                    onMoveToFolder(entry, dest)
                    onBack()
                }
            }
        )
    }
}

@Composable
private fun ViewerBottomAction(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = Color.White.copy(alpha = 0.22f)),
                onClick = onClick
            )
            .padding(vertical = 8.dp, horizontal = 2.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color(0xFFF5F7FF),
            modifier = Modifier.size(23.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            ),
            color = Color(0xFFE6ECF7),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MoreCardItem(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = Color.White.copy(alpha = 0.18f)),
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFFF2F5FF),
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.5.sp
            ),
            color = Color(0xFFF5F7FF),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MediaInfoLine(label: String, value: String) {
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

private fun formatMediaTime(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
