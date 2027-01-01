package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.editor.AspectRatioPreset
import com.example.data.editor.MarkupColorOptions
import com.example.data.editor.PhotoEditorTab
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * KG Studio Liquid Glass palette — deep midnight-indigo obsidian canvas with luminous azure/cyan
 * glass accents so the editor feels unmistakably KG Manager rather than a flat black editor.
 */
object PhotoEditorPalette {
    val Background = Color(0xFF070B16)
    val BackgroundMid = Color(0xFF0D152B)
    val BackgroundEdge = Color(0xFF050811)
    val GlassSheet = Color(0xC8121B33)
    val SurfaceDark = Color(0xA6192442)
    val SurfaceElevated = Color(0xEB1D294A)
    val BorderGlass = Color(0x38DCEBFF)
    val BorderActive = Color(0xCC7AD7FF)
    val BorderSubtle = Color(0x28A7C1EE)
    val TextPrimary = Color(0xFFF0F5FF)
    val TextMuted = Color(0xFF9FB0CE)
    val ConfirmBlue = Color(0xFF5FA8FF)
    val AccentCyan = Color(0xFF6BE0FF)
    val AccentIndigo = Color(0xFF6D7CFF)
    val ConfirmBlueInk = Color(0xFF051329)
    val ActiveDot = Color(0xFF6BE0FF)

    val AccentGradient: Brush = Brush.horizontalGradient(
        colors = listOf(Color(0xFF5F7CFF), Color(0xFF47C5FF))
    )

    val GlassRimBrush: Brush = Brush.verticalGradient(
        colors = listOf(
            Color(0x52FFFFFF),
            Color(0x16B8D4FF),
            Color(0x2C7ECBFF)
        )
    )

    val CanvasBackdropBrush: Brush = Brush.verticalGradient(
        colors = listOf(Background, BackgroundMid, BackgroundEdge)
    )
}

/**
 * KG Studio frosted glass ruler slider with luminous azure→cyan active track fill and
 * silky relative-drag + tap-to-jump touch handling.
 */
@Composable
fun EditorRulerSlider(
    value: Float,
    minValue: Float,
    maxValue: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    formatValue: (Float) -> String = { it.roundToInt().toString() }
) {
    val haptic = LocalHapticFeedback.current
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    val range = (maxValue - minValue).coerceAtLeast(1f)
    val normalized = ((value - minValue) / range).coerceIn(0f, 1f)
    val hasZero = minValue < 0f && maxValue > 0f
    val zeroNorm = if (hasZero) ((0f - minValue) / range).coerceIn(0f, 1f) else 0f

    val latestValue by rememberUpdatedState(value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestTrackWidthPx by rememberUpdatedState(trackWidthPx)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(58.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(PhotoEditorPalette.SurfaceDark)
            .border(1.dp, PhotoEditorPalette.BorderGlass, RoundedCornerShape(22.dp))
            .padding(start = 10.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = 48.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(PhotoEditorPalette.ConfirmBlue.copy(alpha = 0.18f))
                .border(1.dp, PhotoEditorPalette.AccentCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = formatValue(value),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                ),
                color = PhotoEditorPalette.AccentCyan,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(minValue, maxValue) {
                    val slop = viewConfiguration.touchSlop * 0.45f
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downX = down.position.x
                        val w = latestTrackWidthPx.coerceAtLeast(1f)
                        val startValue = latestValue
                        var lastEmitted = startValue
                        var isDragging = false

                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break

                            if (!change.pressed) {
                                if (!isDragging) {
                                    // Crisp tap-to-jump when finger lifts without dragging
                                    val frac = (downX / w).coerceIn(0f, 1f)
                                    val raw = minValue + frac * range
                                    val snapped = if (hasZero && abs(raw) < range * 0.008f) 0f else raw
                                    if (snapped == 0f && lastEmitted != 0f) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    latestOnValueChange(snapped)
                                }
                                change.consume()
                                break
                            }

                            val deltaX = change.position.x - downX
                            if (!isDragging && abs(deltaX) > slop) {
                                isDragging = true
                            }
                            if (isDragging) {
                                val currentW = latestTrackWidthPx.coerceAtLeast(1f)
                                val raw = (startValue + (deltaX / currentW) * range)
                                    .coerceIn(minValue, maxValue)
                                val snapped = if (hasZero && abs(raw) < range * 0.004f) 0f else raw
                                if (snapped == 0f && lastEmitted != 0f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                if (snapped != lastEmitted) {
                                    lastEmitted = snapped
                                    latestOnValueChange(snapped)
                                }
                                change.consume()
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val cy = size.height / 2f
                val activeStartX = zeroNorm * w
                val indicatorX = normalized * w

                // Subtle luminous baseline track
                drawLine(
                    color = Color(0x28A7C1EE),
                    start = Offset(0f, cy),
                    end = Offset(w, cy),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Active gradient span from zero (or left) to current needle
                if (abs(indicatorX - activeStartX) > 1f) {
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(PhotoEditorPalette.AccentIndigo, PhotoEditorPalette.AccentCyan),
                            startX = minOf(activeStartX, indicatorX),
                            endX = maxOf(activeStartX, indicatorX)
                        ),
                        start = Offset(activeStartX, cy),
                        end = Offset(indicatorX, cy),
                        strokeWidth = 3.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Precision vertical ruler ticks
                val tickCount = 36
                for (i in 0..tickCount) {
                    val f = i.toFloat() / tickCount
                    val x = f * w
                    val isMajor = i % 9 == 0
                    val isZeroTick = hasZero && i == tickCount / 2
                    val halfLen = when {
                        isZeroTick -> 11.dp.toPx()
                        isMajor -> 9.dp.toPx()
                        else -> 5.dp.toPx()
                    }
                    val inActiveRange = if (indicatorX >= activeStartX) {
                        x in activeStartX..indicatorX
                    } else {
                        x in indicatorX..activeStartX
                    }
                    val tickColor = when {
                        isZeroTick -> Color.White.copy(alpha = 0.85f)
                        inActiveRange -> PhotoEditorPalette.AccentCyan.copy(alpha = 0.88f)
                        else -> Color(0xFF6B81AA).copy(alpha = 0.42f)
                    }
                    drawLine(
                        color = tickColor,
                        start = Offset(x, cy - halfLen),
                        end = Offset(x, cy + halfLen),
                        strokeWidth = if (isMajor || isZeroTick) 1.5.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Glowing liquid orb handle
                drawCircle(
                    color = PhotoEditorPalette.AccentCyan.copy(alpha = 0.24f),
                    radius = 12.dp.toPx(),
                    center = Offset(indicatorX, cy)
                )
                drawCircle(
                    color = Color.White,
                    radius = 6.5.dp.toPx(),
                    center = Offset(indicatorX, cy)
                )
                drawCircle(
                    color = PhotoEditorPalette.ConfirmBlue,
                    radius = 3.2.dp.toPx(),
                    center = Offset(indicatorX, cy)
                )
            }
        }
    }
}

/**
 * KG Studio Liquid Glass confirmation footer with frosted Cancel, luminous pill title, and
 * gradient Confirm button.
 */
@Composable
fun EditorConfirmFooter(
    title: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(PhotoEditorPalette.SurfaceDark)
                .border(1.dp, PhotoEditorPalette.BorderGlass, RoundedCornerShape(16.dp))
                .clickable(onClick = onCancel)
                .testTag("editor_submode_cancel"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Batalkan perubahan",
                tint = PhotoEditorPalette.TextPrimary,
                modifier = Modifier.size(21.dp)
            )
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color(0x1FFFFFFF))
                .border(1.dp, PhotoEditorPalette.BorderSubtle, RoundedCornerShape(50))
                .padding(horizontal = 18.dp, vertical = 8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp
                ),
                color = PhotoEditorPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(PhotoEditorPalette.AccentGradient)
                .border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(16.dp))
                .clickable(onClick = onConfirm)
                .testTag("editor_submode_confirm"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Terapkan perubahan",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * Floating Liquid Glass category tab bar with soft glowing azure→cyan active capsule.
 */
@Composable
fun EditorBottomTabBar(
    activeTab: PhotoEditorTab,
    onSelectTab: (PhotoEditorTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0x990D162C))
            .border(1.dp, PhotoEditorPalette.BorderGlass, RoundedCornerShape(24.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PhotoEditorTab.entries.forEach { tab ->
                val isActive = tab == activeTab
                val textColor by animateColorAsState(
                    targetValue = if (isActive) Color.White else PhotoEditorPalette.TextMuted,
                    animationSpec = tween(durationMillis = 180),
                    label = "editor_tab_text"
                )
                val borderAlpha by animateFloatAsState(
                    targetValue = if (isActive) 0.72f else 0f,
                    animationSpec = tween(durationMillis = 180),
                    label = "editor_tab_border"
                )
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .then(
                            if (isActive) {
                                Modifier.background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            PhotoEditorPalette.AccentIndigo.copy(alpha = 0.72f),
                                            PhotoEditorPalette.ConfirmBlue.copy(alpha = 0.65f)
                                        )
                                    )
                                )
                            } else {
                                Modifier
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = PhotoEditorPalette.AccentCyan.copy(alpha = borderAlpha),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 15.dp, vertical = 9.dp)
                        .testTag("editor_tab_${tab.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.sp
                        ),
                        color = textColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * KG Studio frosted squircle tool tile: icon INSIDE luminous glass capsule ABOVE compact label
 * (distinct from Google Photos' label-above-icon dark rectangle layout).
 */
@Composable
fun EditorToolTile(
    label: String,
    icon: ImageVector,
    isActive: Boolean = false,
    hasValue: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val tileScale by animateFloatAsState(
        targetValue = if (isActive) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "editor_tile_scale"
    )
    val iconColor by animateColorAsState(
        targetValue = when {
            isActive -> Color.White
            hasValue -> PhotoEditorPalette.AccentCyan
            else -> PhotoEditorPalette.TextPrimary
        },
        animationSpec = tween(durationMillis = 160),
        label = "editor_tile_icon"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (isActive) 20.dp else 16.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
        label = "editor_tile_corner"
    )

    Column(
        modifier = modifier
            .widthIn(min = 66.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = tileScale
                    scaleY = tileScale
                }
                .size(50.dp)
                .clip(RoundedCornerShape(cornerRadius))
                .then(
                    if (isActive) {
                        Modifier.background(PhotoEditorPalette.AccentGradient)
                    } else {
                        Modifier.background(PhotoEditorPalette.SurfaceDark)
                    }
                )
                .border(
                    width = if (isActive || hasValue) 1.2.dp else 1.dp,
                    color = when {
                        isActive -> Color(0x99FFFFFF)
                        hasValue -> PhotoEditorPalette.AccentCyan.copy(alpha = 0.65f)
                        else -> PhotoEditorPalette.BorderSubtle
                    },
                    shape = RoundedCornerShape(cornerRadius)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconColor,
                modifier = Modifier.size(22.dp)
            )
            if (hasValue && !isActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(PhotoEditorPalette.ActiveDot)
                        .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isActive || hasValue) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 13.sp
            ),
            color = when {
                isActive -> Color.White
                hasValue -> PhotoEditorPalette.AccentCyan
                else -> PhotoEditorPalette.TextMuted
            },
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 76.dp)
        )
    }
}

/**
 * Glassmorphic aspect ratio selector pill with preset badge label.
 */
@Composable
fun AspectRatioDropdownPill(
    selected: AspectRatioPreset,
    onSelect: (AspectRatioPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = 38.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0x28FFFFFF))
                .border(1.dp, PhotoEditorPalette.BorderGlass, RoundedCornerShape(50))
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 7.dp)
                .testTag("editor_aspect_ratio_pill"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AspectRatio,
                contentDescription = "Rasio aspek",
                tint = PhotoEditorPalette.AccentCyan,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = selected.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp
                ),
                color = PhotoEditorPalette.TextPrimary,
                maxLines = 1
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = PhotoEditorPalette.TextMuted,
                modifier = Modifier.size(15.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .background(PhotoEditorPalette.SurfaceElevated)
                .border(1.dp, PhotoEditorPalette.BorderGlass, RoundedCornerShape(12.dp))
        ) {
            AspectRatioPreset.entries.forEach { preset ->
                val isSelected = preset == selected
                DropdownMenuItem(
                    text = {
                        Text(
                            text = preset.label,
                            color = if (isSelected) PhotoEditorPalette.AccentCyan else PhotoEditorPalette.TextPrimary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Aktif",
                                tint = PhotoEditorPalette.AccentCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelect(preset)
                    }
                )
            }
        }
    }
}

@Composable
fun EditorColorPaletteRow(
    selectedColorArgb: Int,
    onSelectColor: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MarkupColorOptions.forEach { argb ->
            val selected = argb == selectedColorArgb
            val scale by animateFloatAsState(
                targetValue = if (selected) 1.18f else 1f,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
                label = "editor_color_scale"
            )
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (selected) 2.5.dp else 1.2.dp,
                        color = if (selected) PhotoEditorPalette.AccentCyan else Color(0x88FFFFFF),
                        shape = CircleShape
                    )
                    .clickable { onSelectColor(argb) }
            )
        }
    }
}

@Composable
fun EditorQuickCircleIcon(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (active) PhotoEditorPalette.ConfirmBlue.copy(alpha = 0.34f) else Color.Transparent,
        animationSpec = tween(durationMillis = 160),
        label = "editor_quick_bg"
    )
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(38.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(
                width = 1.dp,
                color = if (active) PhotoEditorPalette.AccentCyan.copy(alpha = 0.85f) else Color.Transparent,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) PhotoEditorPalette.AccentCyan else PhotoEditorPalette.TextPrimary,
            modifier = Modifier.size(19.dp)
        )
    }
}
