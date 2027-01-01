package com.example.ui.components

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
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

object PhotoEditorPalette {
    val Background = Color(0xFF000000)
    val SurfaceDark = Color(0xFF1A1C1E)
    val SurfaceElevated = Color(0xFF26292D)
    val BorderActive = Color(0xFFE3E6EA)
    val BorderSubtle = Color(0xFF3A3E44)
    val TextPrimary = Color(0xFFF3F4F6)
    val TextMuted = Color(0xFFB4B9C2)
    val ConfirmBlue = Color(0xFFA8C7FA)
    val ConfirmBlueInk = Color(0xFF062E6F)
    val ActiveDot = Color(0xFFA8C7FA)
}

/**
 * Fine tick-mark horizontal ruler slider modeled after Screenshot 2 ("Pembingkaian").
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

    val latestValue by rememberUpdatedState(value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestTrackWidthPx by rememberUpdatedState(trackWidthPx)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(54.dp)
            .clip(RoundedCornerShape(27.dp))
            .background(PhotoEditorPalette.SurfaceDark)
            .padding(start = 16.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = formatValue(value),
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            ),
            color = PhotoEditorPalette.TextPrimary,
            modifier = Modifier.widthIn(min = 34.dp),
            textAlign = TextAlign.Center
        )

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
                val tickCount = 44
                for (i in 0..tickCount) {
                    val f = i.toFloat() / tickCount
                    val x = f * w
                    val isMajor = i % 11 == 0
                    val halfLen = if (isMajor) 14.dp.toPx() else 7.dp.toPx()
                    val dist = abs(f - normalized)
                    val tickColor = if (dist < 0.025f) {
                        Color.White
                    } else if (hasZero && i == tickCount / 2) {
                        Color(0xFFD1D5DB)
                    } else {
                        Color(0xFF6B7280).copy(alpha = (0.85f - dist * 0.55f).coerceIn(0.32f, 0.85f))
                    }
                    drawLine(
                        color = tickColor,
                        start = Offset(x, cy - halfLen),
                        end = Offset(x, cy + halfLen),
                        strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Prominent white indicator needle
                val indicatorX = normalized * w
                drawLine(
                    color = Color.White,
                    start = Offset(indicatorX, cy - 20.dp.toPx()),
                    end = Offset(indicatorX, cy + 20.dp.toPx()),
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

/**
 * Confirmation bar for slider sub-modes: circular Cancel (X), centered label, blue Confirm (✓).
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
                .clip(CircleShape)
                .background(PhotoEditorPalette.SurfaceDark)
                .clickable(onClick = onCancel)
                .testTag("editor_submode_cancel"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Batalkan perubahan",
                tint = PhotoEditorPalette.TextPrimary,
                modifier = Modifier.size(22.dp)
            )
        }

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            color = PhotoEditorPalette.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(CircleShape)
                .background(PhotoEditorPalette.ConfirmBlue)
                .clickable(onClick = onConfirm)
                .testTag("editor_submode_confirm"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Terapkan perubahan",
                tint = PhotoEditorPalette.ConfirmBlueInk,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * Bottom category tab row with active white outline pill (Screenshots 3-11).
 */
@Composable
fun EditorBottomTabBar(
    activeTab: PhotoEditorTab,
    onSelectTab: (PhotoEditorTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PhotoEditorTab.entries.forEach { tab ->
            val isActive = tab == activeTab
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(50))
                    .then(
                        if (isActive) {
                            Modifier
                                .border(1.3.dp, PhotoEditorPalette.BorderActive, RoundedCornerShape(50))
                                .background(Color(0x14FFFFFF))
                        } else {
                            Modifier
                        }
                    )
                    .clickable { onSelectTab(tab) }
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .testTag("editor_tab_${tab.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 14.sp
                    ),
                    color = if (isActive) PhotoEditorPalette.TextPrimary else PhotoEditorPalette.TextMuted,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Dark rounded square tool card with label centered above (Screenshots 3, 5, 6, 8, 9, 10, 11).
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
    Column(
        modifier = modifier
            .widthIn(min = 66.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isActive || hasValue) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 13.sp
            ),
            color = if (isActive || hasValue) PhotoEditorPalette.TextPrimary else PhotoEditorPalette.TextMuted,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 76.dp)
        )
        Box(
            modifier = Modifier
                .size(width = 64.dp, height = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (isActive) PhotoEditorPalette.ConfirmBlue.copy(alpha = 0.22f)
                    else PhotoEditorPalette.SurfaceDark
                )
                .border(
                    width = if (isActive) 1.3.dp else 1.dp,
                    color = when {
                        isActive -> PhotoEditorPalette.ConfirmBlue
                        hasValue -> PhotoEditorPalette.BorderSubtle
                        else -> Color.Transparent
                    },
                    shape = RoundedCornerShape(14.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) PhotoEditorPalette.ConfirmBlue else PhotoEditorPalette.TextPrimary,
                modifier = Modifier.size(22.dp)
            )
            if (hasValue && !isActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(PhotoEditorPalette.ActiveDot)
                )
            }
        }
    }
}

/**
 * Aspect ratio dropdown pill modeled after Screenshot 7 ("Bebas", "Asli", "Persegi", "5:4" ... "9:16").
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
                .background(PhotoEditorPalette.SurfaceDark)
                .border(1.dp, PhotoEditorPalette.BorderSubtle, RoundedCornerShape(50))
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 7.dp)
                .testTag("editor_aspect_ratio_pill"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AspectRatio,
                contentDescription = "Rasio aspek",
                tint = PhotoEditorPalette.TextPrimary,
                modifier = Modifier.size(18.dp)
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = PhotoEditorPalette.TextMuted,
                modifier = Modifier.size(16.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(PhotoEditorPalette.SurfaceElevated)
        ) {
            AspectRatioPreset.entries.forEach { preset ->
                val isSelected = preset == selected
                DropdownMenuItem(
                    text = {
                        Text(
                            text = preset.label,
                            color = PhotoEditorPalette.TextPrimary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Aktif",
                                tint = PhotoEditorPalette.ConfirmBlue,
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
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (selected) 2.5.dp else 1.2.dp,
                        color = if (selected) PhotoEditorPalette.ConfirmBlue else Color(0x88FFFFFF),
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
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(38.dp)
            .clip(CircleShape)
            .background(if (active) PhotoEditorPalette.ConfirmBlue.copy(alpha = 0.24f) else PhotoEditorPalette.SurfaceDark)
            .border(
                width = 1.dp,
                color = if (active) PhotoEditorPalette.ConfirmBlue else PhotoEditorPalette.BorderSubtle,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) PhotoEditorPalette.ConfirmBlue else PhotoEditorPalette.TextPrimary,
            modifier = Modifier.size(18.dp)
        )
    }
}
