package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.media.MusicPlayerState
import com.example.data.model.AppMotionLevel
import com.example.ui.theme.CatPink
import com.example.ui.theme.KgMotion
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalMotionLevel
import com.example.ui.theme.gsapReveal

@Composable
fun FloatingMusicPlayerBar(
    state: MusicPlayerState,
    isFavorite: Boolean,
    bottomInset: Dp,
    onBarClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val motionLevel = LocalMotionLevel.current
    AnimatedVisibility(
        visible = state.isVisible && state.currentTrack != null,
        enter = fadeIn(tween(KgMotion.durationFor(motionLevel, 280), easing = KgMotion.Power3Out)) +
            slideInVertically(tween(KgMotion.durationFor(motionLevel, 340), easing = KgMotion.ExpoOut)) { it / 2 } +
            scaleIn(
                initialScale = if (motionLevel == AppMotionLevel.OFF) 1f else 0.94f,
                animationSpec = tween(KgMotion.durationFor(motionLevel, 320), easing = KgMotion.ExpoOut)
            ),
        exit = fadeOut(tween(KgMotion.durationFor(motionLevel, 160), easing = KgMotion.Power2Out)) +
            slideOutVertically(tween(KgMotion.durationFor(motionLevel, 200), easing = KgMotion.Power2Out)) { it / 2 } +
            scaleOut(
                targetScale = if (motionLevel == AppMotionLevel.OFF) 1f else 0.95f,
                animationSpec = tween(KgMotion.durationFor(motionLevel, 180), easing = KgMotion.Power2Out)
            ),
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = bottomInset)
    ) {
        val pillShape = remember { RoundedCornerShape(percent = 50) }
        val artShape = remember { RoundedCornerShape(12.dp) }
        val ambientColor = Color(state.ambientColorArgb)
        val pillBgBrush = remember(state.ambientColorArgb) {
            Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.0f to ambientColor.copy(alpha = 0.94f),
                    0.16f to ambientColor.copy(alpha = 0.62f),
                    0.34f to Color(0xEE171B22),
                    0.65f to Color(0xEE11151B),
                    1.0f to Color(0xF00D1116)
                )
            )
        }
        val pillBorderBrush = remember {
            Brush.verticalGradient(
                colors = listOf(Color(0x9EFFFFFF), Color(0x28FFFFFF), Color(0x62FFFFFF))
            )
        }
        val artBgBrush = remember(state.ambientColorArgb) {
            Brush.linearGradient(listOf(ambientColor, Color(0xFF1D2330)))
        }
        val trackArt = remember(state.currentTrack?.id, state.albumArtBytes) {
            state.albumArtBytes?.let { bytes ->
                runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
            }
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .height(64.dp)
                    .testTag("floating_music_player_pill")
                    .shadow(
                        elevation = 6.dp,
                        shape = pillShape,
                        ambientColor = Color(0x40000000),
                        spotColor = Color(0x40000000)
                    )
                    .clip(pillShape)
                    .background(pillBgBrush)
                    .border(width = 1.dp, brush = pillBorderBrush, shape = pillShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = Color.White.copy(alpha = 0.18f)),
                        onClick = onBarClick
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 10.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Album art thumbnail with overlaid animated blue equalizer badge
                    Box(
                        modifier = Modifier.size(44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(artShape)
                                .background(artBgBrush),
                            contentAlignment = Alignment.Center
                        ) {
                            if (trackArt != null) {
                                Image(
                                    bitmap = trackArt,
                                    contentDescription = state.displayTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = state.displayTitle,
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        EqualizerBadge(
                            isPlaying = state.isPlaying,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 2.dp)
                        )
                    }

                    Spacer(Modifier.width(11.dp))

                    // Title & Artist
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = state.displayTitle,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = state.errorMessage ?: state.displayArtist,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp
                            ),
                            color = if (state.errorMessage != null) Color(0xFFFF8F8F) else Color(0xFFBFC6D2),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Action buttons (Heart, Play/Pause, Next) with clean accessible touch targets
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("music_pill_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (isFavorite) "Hapus dari favorit" else "Tambahkan ke favorit",
                            tint = if (isFavorite) Color(0xFFFF5E7E) else Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("music_pill_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Jeda" else "Putar",
                            tint = Color.White,
                            modifier = Modifier.size(27.dp)
                        )
                    }

                    IconButton(
                        onClick = onNext,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("music_pill_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FastForward,
                            contentDescription = "Lagu berikutnya",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Thin bottom progress line driven strictly in GPU draw layer (zero measure/layout ticks!)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(Color(0x24FFFFFF))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0f, 0.5f)
                                scaleX = state.progress.coerceIn(0f, 1f)
                            }
                            .background(Color(0xCCFFFFFF))
                    )
                }
            }
        }
    }
}

@Composable
private fun EqualizerBadge(
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val barColor = Color(0xFF47B7FF)
    val badgeBg = Color(0xDE090C12)
    if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "eq_bars")
        val h1 = transition.animateFloat(
            initialValue = 0.30f,
            targetValue = 0.90f,
            animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
            label = "eq_b1"
        )
        val h2 = transition.animateFloat(
            initialValue = 0.95f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(tween(360, easing = LinearEasing), RepeatMode.Reverse),
            label = "eq_b2"
        )
        val h3 = transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 0.85f,
            animationSpec = infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse),
            label = "eq_b3"
        )
        Canvas(
            modifier = modifier
                .size(width = 20.dp, height = 13.dp)
        ) {
            drawRoundRect(
                color = badgeBg,
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            val padX = 4.dp.toPx()
            val padY = 2.dp.toPx()
            val barW = 2.5.dp.toPx()
            val gap = 2.dp.toPx()
            val maxH = (size.height - padY * 2f).coerceAtLeast(1f)
            val corner = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())

            val fractions = floatArrayOf(h1.value, h2.value, h3.value)
            for (i in 0..2) {
                val bh = maxH * fractions[i].coerceIn(0.25f, 1f)
                val bx = padX + i * (barW + gap)
                val by = size.height - padY - bh
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(bx, by),
                    size = Size(barW, bh),
                    cornerRadius = corner
                )
            }
        }
    } else {
        Canvas(
            modifier = modifier
                .size(width = 20.dp, height = 13.dp)
        ) {
            drawRoundRect(
                color = badgeBg,
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            val padX = 4.dp.toPx()
            val padY = 2.dp.toPx()
            val barW = 2.5.dp.toPx()
            val gap = 2.dp.toPx()
            val bh = (size.height - padY * 2f) * 0.28f
            val corner = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
            val by = size.height - padY - bh
            for (i in 0..2) {
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(padX + i * (barW + gap), by),
                    size = Size(barW, bh),
                    cornerRadius = corner
                )
            }
        }
    }
}

@Composable
fun FullMusicPlayerDialog(
    state: MusicPlayerState,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onStopAndClose: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val ambientColor = Color(state.ambientColorArgb)
    val trackArt = remember(state.currentTrack?.id, state.albumArtBytes) {
        state.albumArtBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    val sliderValue = if (isScrubbing) scrubFraction else state.progress

    FocusedGlassDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("full_music_player_dialog"),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Sedang Diputar",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = tokens.textPrimary
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup jendela",
                        tint = tokens.textSecondary
                    )
                }
            }
        },
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Album artwork
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .gsapReveal(index = 0, slideYDp = 14.dp, startScale = 0.92f, durationMs = 380)
                        .shadow(16.dp, RoundedCornerShape(24.dp), ambientColor = ambientColor.copy(alpha = 0.5f))
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(ambientColor, Color(0xFF1A2236))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (trackArt != null) {
                        Image(
                            bitmap = trackArt,
                            contentDescription = state.displayTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(64.dp)
                        )
                    }
                }

                // Title & Artist
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.gsapReveal(index = 1, slideYDp = 10.dp, durationMs = 320, staggerMs = 30L)
                ) {
                    Text(
                        text = state.displayTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = tokens.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = state.displayArtist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Progress slider & timestamps
                Column(modifier = Modifier.fillMaxWidth().gsapReveal(index = 2, slideYDp = 10.dp, durationMs = 320, staggerMs = 30L)) {
                    Slider(
                        value = sliderValue,
                        onValueChange = {
                            isScrubbing = true
                            scrubFraction = it
                        },
                        onValueChangeFinished = {
                            isScrubbing = false
                            onSeek((scrubFraction * state.durationMs).toLong())
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = tokens.accent,
                            activeTrackColor = tokens.accent,
                            inactiveTrackColor = tokens.textSecondary.copy(alpha = 0.28f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val shownPos = if (isScrubbing) (scrubFraction * state.durationMs).toLong() else state.positionMs
                        Text(
                            text = formatDurationMs(shownPos),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary
                        )
                        Text(
                            text = formatDurationMs(state.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary
                        )
                    }
                }

                // Playback controls row
                Row(
                    modifier = Modifier.fillMaxWidth().gsapReveal(index = 3, slideYDp = 10.dp, durationMs = 320, staggerMs = 30L),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onToggleShuffle) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Acak",
                            tint = if (state.isShuffle) tokens.accent else tokens.textSecondary
                        )
                    }
                    IconButton(onClick = onPrevious) {
                        Icon(
                            imageVector = Icons.Rounded.FastRewind,
                            contentDescription = "Sebelumnya",
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(tokens.accent)
                            .clickable(onClick = onTogglePlayPause),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Jeda" else "Putar",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    IconButton(onClick = onNext) {
                        Icon(
                            imageVector = Icons.Rounded.FastForward,
                            contentDescription = "Berikutnya",
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    IconButton(onClick = onToggleRepeat) {
                        Icon(
                            imageVector = Icons.Rounded.RepeatOne,
                            contentDescription = "Ulang satu lagu",
                            tint = if (state.isRepeatOne) tokens.accent else tokens.textSecondary
                        )
                    }
                }

                // Footer actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = null,
                            tint = if (isFavorite) CatPink else tokens.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isFavorite) "Difavoritkan" else "Favorit",
                            color = if (isFavorite) CatPink else tokens.textPrimary
                        )
                    }
                    TextButton(
                        onClick = onStopAndClose,
                        modifier = Modifier.testTag("music_stop_and_close_button")
                    ) {
                        Text("Tutup Pemutar", color = tokens.textSecondary)
                    }
                }
            }
        }
    )
}

private fun formatDurationMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
