package com.example.ui.screens

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.components.AdminReleaseDialog
import com.example.ui.components.AppUpdateCard
import com.example.ui.components.AppUpdateUiState
import com.example.ui.components.ChromaKeyVideoOverlay
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalBottomBarClearance
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.gsapReveal
import com.example.ui.theme.gsapTextReveal

@Composable
fun AboutScreen(
    versionName: String,
    versionCode: Int,
    isAdminSignedIn: Boolean,
    savedGithubUrl: String,
    updateState: AppUpdateUiState,
    onCheckUpdateClick: () -> Unit,
    onAdminClick: () -> Unit,
    onDismissAdminDialog: () -> Unit,
    onFetchFromGithub: (String) -> Unit,
    onInspectApkAndAi: (apkUrl: String, roughNotes: String) -> Unit,
    onPolishChangelogWithAi: (versionName: String, versionCode: String, apkUrl: String, rawNotes: String) -> Unit,
    onPublishRelease: (versionName: String, versionCode: Int, changelog: String, apkUrl: String, releasePageUrl: String, fileName: String, sizeBytes: Long) -> Unit,
    onClearPublishedRelease: () -> Unit,
    onOpenAvailableUpdateDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val context = LocalContext.current
    var showAvatarAnimation by remember { mutableStateOf(false) }

    // Load density-matched Lanczos emblem with mipmaps + high filtering for razor-sharp edges at 94.dp
    val crispEmblemPainter = remember(context) {
        val opts = BitmapFactory.Options().apply {
            inScaled = true
            inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
        }
        val bmp = BitmapFactory.decodeResource(context.resources, R.drawable.kagoru_emblem, opts)
        bmp?.let {
            it.setHasMipMap(true)
            it.prepareToDraw()
            BitmapPainter(it.asImageBitmap(), filterQuality = FilterQuality.High)
        }
    }

    // Blend color for seamless bottom edge of developer banner
    val blendBg = if (tokens.isDark) tokens.orbMid else Color.Transparent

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
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "about_heading") {
                Text(
                    text = stringResource(R.string.about_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = tokens.textPrimary,
                    modifier = Modifier.gsapTextReveal(index = 0)
                )
            }

            // Version & In-App Update Card (zero-link for users; shield unlocks Admin panel)
            item(key = "about_version_card") {
                Box(modifier = Modifier.gsapReveal(index = 1)) {
                    AppUpdateCard(
                        versionName = versionName,
                        isAdminSignedIn = isAdminSignedIn,
                        updateState = updateState,
                        onCheckClick = onCheckUpdateClick,
                        onAdminClick = onAdminClick,
                        onOpenAvailableUpdate = onOpenAvailableUpdateDialog
                    )
                }
            }

            // Taller Developer Hero Banner ("Kagoru Studio") with frame-0 video poster & seamless dark fade
            item(key = "about_dev_banner") {
                var startVideo by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    // Wait for cascading tab/banner animation to finish so decoder init never drops frames
                    delay(420L)
                    startVideo = true
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(252.dp)
                        .gsapReveal(index = 2, slideYDp = 20.dp, startScale = 0.968f)
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                        .background(Color.Black)
                ) {
                    // Instant frame-0 poster extracted from the 16:9 widescreen black hole video
                    Image(
                        painter = painterResource(id = R.drawable.kagoru_banner),
                        contentDescription = stringResource(R.string.cd_kagoru_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (startVideo) {
                        // Full-bleed looping muted widescreen black hole video using TextureView
                        LoopingVideoBackground(
                            rawResId = R.raw.kagoru_banner_video,
                            isPaused = showAvatarAnimation,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    // Minimal bottom readability scrim only — keeps full black hole crisp & bright
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Transparent,
                                        0.62f to Color.Transparent,
                                        1.0f to Color(0x88000000)
                                    )
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Text(
                                text = stringResource(R.string.about_developer_name),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 24.sp,
                                    letterSpacing = (-0.4).sp
                                ),
                                color = Color.White
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.about_developer_role),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color(0xFFE5ECFF)
                            )
                        }
                        Image(
                            painter = crispEmblemPainter ?: painterResource(id = R.drawable.kagoru_emblem),
                            contentDescription = stringResource(R.string.cd_kagoru_avatar_play),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(94.dp)
                                .testTag("kagoru_avatar_button")
                                .clip(CircleShape)
                                .semantics { role = Role.Button }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.28f)),
                                    onClick = { showAvatarAnimation = true }
                                )
                        )
                    }
                }
            }

            // Penjelasan section
            item(key = "about_desc_title") {
                Text(
                    text = stringResource(R.string.about_description_title),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = tokens.textPrimary,
                    modifier = Modifier.gsapTextReveal(index = 3)
                )
            }
            item(key = "about_desc_card") {
                GlassCard(
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = 20.dp,
                    modifier = Modifier.fillMaxWidth().gsapReveal(index = 4)
                ) {
                    Text(
                        text = stringResource(R.string.about_description_body),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 24.sp
                        ),
                        color = tokens.textPrimary
                    )
                }
            }
        }

        if (updateState.showAdminDialog && isAdminSignedIn) {
            AdminReleaseDialog(
                currentVersionName = versionName,
                currentVersionCode = versionCode,
                existingRelease = updateState.availableRelease,
                savedGithubUrl = savedGithubUrl,
                fetchedDraft = updateState.fetchedAdminDraft,
                isBusy = updateState.isAdminBusy,
                feedbackMessage = updateState.adminFeedback,
                feedbackIsError = updateState.adminFeedbackIsError,
                onFetchFromGithub = onFetchFromGithub,
                onInspectApkAndAi = onInspectApkAndAi,
                onPolishChangelogWithAi = onPolishChangelogWithAi,
                onPublish = onPublishRelease,
                onClearRelease = onClearPublishedRelease,
                onDismiss = onDismissAdminDialog
            )
        }
        if (showAvatarAnimation) {
            ChromaKeyVideoOverlay(
                rawResId = R.raw.kagoru_avatar_anim,
                contentDescription = stringResource(R.string.cd_kagoru_emblem),
                onDismiss = { showAvatarAnimation = false }
            )
        }
    }
}

@Composable
private fun LoopingVideoBackground(
    rawResId: Int,
    isPaused: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val controller = remember(context, rawResId) {
        LoopingVideoController(context, rawResId)
    }

    LaunchedEffect(controller, isPaused) {
        if (isPaused) {
            controller.pause()
        } else if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            controller.resume()
        }
    }

    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> controller.pause()
                Lifecycle.Event.ON_RESUME -> if (!isPaused) controller.resume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.release()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        controller.attach(
                            textureView = this@apply,
                            surfaceTexture = surfaceTexture,
                            lifecycle = lifecycleOwner.lifecycle
                        )
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        controller.updateTransform(this@apply)
                    }

                    override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                        controller.release()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                }
            }
        },
        onRelease = { view ->
            view.surfaceTextureListener = null
            controller.release()
        }
    )
}

private class LoopingVideoController(
    private val context: Context,
    private val rawResId: Int
) {
    private var mediaPlayer: MediaPlayer? = null
    private var surface: Surface? = null
    private var isPrepared = false
    private var isDisposed = false
    private var videoWidth = 0
    private var videoHeight = 0

    fun attach(
        textureView: TextureView,
        surfaceTexture: SurfaceTexture,
        lifecycle: Lifecycle
    ) {
        release()
        isDisposed = false

        val videoSurface = runCatching { Surface(surfaceTexture) }.getOrNull() ?: return
        if (!videoSurface.isValid) {
            runCatching { videoSurface.release() }
            return
        }
        surface = videoSurface

        val videoUri = Uri.parse("android.resource://${context.packageName}/$rawResId")
        val mp = MediaPlayer()
        mediaPlayer = mp

        runCatching {
            mp.setDataSource(context, videoUri)
            mp.setSurface(videoSurface)
            mp.isLooping = true
            mp.setVolume(0f, 0f)
            mp.setOnPreparedListener { player ->
                if (isDisposed || mediaPlayer !== player || surface?.isValid != true) {
                    release()
                    return@setOnPreparedListener
                }
                isPrepared = true
                videoWidth = player.videoWidth
                videoHeight = player.videoHeight
                applyCenterCropTransform(
                    textureView = textureView,
                    videoWidth = videoWidth,
                    videoHeight = videoHeight
                )
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    runCatching { player.start() }
                }
            }
            mp.setOnErrorListener { player, _, _ ->
                if (mediaPlayer === player) {
                    release()
                }
                true
            }
            mp.prepareAsync()
        }.onFailure {
            release()
        }
    }

    fun pause() {
        val mp = mediaPlayer ?: return
        if (!isPrepared) return
        runCatching {
            if (mp.isPlaying) mp.pause()
        }
    }

    fun resume() {
        val mp = mediaPlayer ?: return
        if (!isPrepared || isDisposed || surface?.isValid != true) return
        runCatching {
            if (!mp.isPlaying) mp.start()
        }
    }

    fun updateTransform(textureView: TextureView) {
        if (!isPrepared || isDisposed) return
        applyCenterCropTransform(textureView, videoWidth, videoHeight)
    }

    fun release() {
        val wasPrepared = isPrepared
        isDisposed = true
        isPrepared = false
        videoWidth = 0
        videoHeight = 0

        val mp = mediaPlayer
        val surf = surface
        mediaPlayer = null
        surface = null

        if (mp != null) {
            runCatching { mp.setOnPreparedListener(null) }
            runCatching { mp.setOnErrorListener(null) }
            runCatching { mp.setOnVideoSizeChangedListener(null) }
            if (wasPrepared) {
                runCatching { if (mp.isPlaying) mp.pause() }
            }
            // Detach MediaPlayer producer from the Surface BufferQueue before teardown.
            runCatching { mp.setSurface(null) }
            if (wasPrepared) {
                runCatching { mp.stop() }
            }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
        if (surf != null) {
            runCatching { surf.release() }
        }
    }
}

private fun applyCenterCropTransform(
    textureView: TextureView,
    videoWidth: Int,
    videoHeight: Int
) {
    val viewWidth = textureView.width.toFloat()
    val viewHeight = textureView.height.toFloat()
    if (viewWidth <= 0f || viewHeight <= 0f || videoWidth <= 0 || videoHeight <= 0) return

    val videoRatio = videoWidth.toFloat() / videoHeight.toFloat()
    val viewRatio = viewWidth / viewHeight
    val scaleX: Float
    val scaleY: Float
    if (videoRatio > viewRatio) {
        scaleX = videoRatio / viewRatio
        scaleY = 1f
    } else {
        scaleX = 1f
        scaleY = viewRatio / videoRatio
    }

    val matrix = Matrix().apply {
        setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    }
    textureView.setTransform(matrix)
}
