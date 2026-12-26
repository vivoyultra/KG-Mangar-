package com.example.ui.screens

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.model.ServerStatus
import com.example.ui.components.GlassCard
import com.example.ui.theme.CatEmerald
import com.example.ui.theme.LocalGlassTokens

@Composable
fun AboutScreen(
    versionName: String,
    rootPathDisplay: String,
    serverStatus: ServerStatus,
    onServerClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.about_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = tokens.textPrimary
                )
            }

            // Info card matching Screenshot_20261226-201707
            item {
                GlassCard(
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        AboutInfoRow(
                            label = stringResource(R.string.about_version),
                            value = versionName
                        )
                        GlassDivider()
                        AboutInfoRow(
                            label = stringResource(R.string.about_root),
                            value = rootPathDisplay
                        )
                        GlassDivider()
                        AboutInfoRow(
                            label = stringResource(R.string.about_server),
                            value = serverStatus.shortAddress,
                            valueColor = if (serverStatus.isRunning) CatEmerald else tokens.textPrimary,
                            onClick = onServerClick,
                            testTag = "about_server_row"
                        )
                    }
                }
            }

            // Developer Hero Banner ("Kagoru Studio") with looping video backdrop & user avatar
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .shadow(14.dp, RoundedCornerShape(26.dp), ambientColor = Color(0x40000000))
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color.Black)
                ) {
                    // Static poster fallback shown instantaneously before first video frame renders
                    Image(
                        painter = painterResource(id = R.drawable.kagoru_banner),
                        contentDescription = stringResource(R.string.cd_kagoru_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Seamless center-cropped looping muted video using TextureView (clips cleanly in RoundedCornerShape)
                    LoopingVideoBackground(
                        rawResId = R.raw.kagoru_banner_video,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Subtle dark scrim for guaranteed white text readability
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x18000000), Color(0xA6080B14))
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
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 24.sp
                                ),
                                color = Color.White
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.about_developer_role),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                color = Color(0xFFE5ECFF)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(112.dp)
                                .clip(CircleShape)
                                .background(Color.Black)
                                .border(2.dp, Color(0xB3FFFFFF), CircleShape)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.kagoru_emblem),
                                contentDescription = stringResource(R.string.cd_kagoru_emblem),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        // Slightly zoom so the avatar's inner glowing ring hugs the circular edge cleanly
                                        scaleX = 1.09f
                                        scaleY = 1.09f
                                    }
                            )
                        }
                    }
                }
            }

            // Penjelasan section
            item {
                Text(
                    text = stringResource(R.string.about_description_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = tokens.textPrimary
                )
            }
            item {
                GlassCard(
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = 20.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.about_description_body),
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                        color = tokens.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutInfoRow(
    label: String,
    value: String,
    valueColor: Color? = null,
    onClick: (() -> Unit)? = null,
    testTag: String? = null
) {
    val tokens = LocalGlassTokens.current
    val mod = Modifier
        .fillMaxWidth()
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = 20.dp, vertical = 18.dp)

    Row(
        modifier = mod,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            color = tokens.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = valueColor ?: tokens.textPrimary
        )
    }
}

@Composable
private fun LoopingVideoBackground(
    rawResId: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var surfaceRef by remember { mutableStateOf<Surface?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> runCatching { mediaPlayerRef?.pause() }
                Lifecycle.Event.ON_RESUME -> runCatching {
                    val mp = mediaPlayerRef
                    if (mp != null && !mp.isPlaying) mp.start()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching {
                mediaPlayerRef?.stop()
                mediaPlayerRef?.release()
                surfaceRef?.release()
            }
            mediaPlayerRef = null
            surfaceRef = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                val textureView = this
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        val videoUri = Uri.parse("android.resource://${context.packageName}/$rawResId")
                        runCatching {
                            val videoSurface = Surface(surfaceTexture)
                            surfaceRef = videoSurface
                            val mp = MediaPlayer().apply {
                                setDataSource(context, videoUri)
                                setSurface(videoSurface)
                                isLooping = true
                                setVolume(0f, 0f)
                                setOnPreparedListener { player ->
                                    applyCenterCropTransform(
                                        textureView = textureView,
                                        videoWidth = player.videoWidth,
                                        videoHeight = player.videoHeight
                                    )
                                    player.start()
                                }
                                prepareAsync()
                            }
                            mediaPlayerRef = mp
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        val mp = mediaPlayerRef ?: return
                        applyCenterCropTransform(textureView, mp.videoWidth, mp.videoHeight)
                    }

                    override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                        runCatching {
                            mediaPlayerRef?.stop()
                            mediaPlayerRef?.release()
                            surfaceRef?.release()
                        }
                        mediaPlayerRef = null
                        surfaceRef = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                }
            }
        }
    )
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
