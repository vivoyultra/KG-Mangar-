package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CatEmerald
import com.example.ui.theme.CatRed
import com.example.ui.theme.LocalGlassTokens
import kotlinx.coroutines.delay

enum class PatternVisualState {
    IDLE,
    ERROR,
    SUCCESS
}

/**
 * Interactive 3x3 Liquid Glass pattern lock pad.
 * Supports smooth continuous drag, auto-snapping collinear middle dots,
 * haptic feedback, and clear error/success states.
 */
@Composable
fun VaultPatternPad(
    isError: Boolean,
    isSuccess: Boolean,
    onPatternComplete: (String) -> Unit,
    onInteractionStart: () -> Unit,
    modifier: Modifier = Modifier,
    resetTrigger: Int = 0
) {
    val tokens = LocalGlassTokens.current
    val haptic = LocalHapticFeedback.current
    val selectedDots = remember { mutableStateListOf<Int>() }
    var dragPos by remember { mutableStateOf<Offset?>(null) }
    var padSizePx by remember { mutableStateOf(0f) }

    val latestOnComplete by rememberUpdatedState(onPatternComplete)
    val latestOnStart by rememberUpdatedState(onInteractionStart)

    val visualState = when {
        isError -> PatternVisualState.ERROR
        isSuccess -> PatternVisualState.SUCCESS
        else -> PatternVisualState.IDLE
    }

    LaunchedEffect(resetTrigger) {
        if (resetTrigger > 0) {
            selectedDots.clear()
            dragPos = null
        }
    }

    // Auto-clear pattern trail shortly after showing an error or success flash
    LaunchedEffect(isError, isSuccess) {
        if (isError) {
            delay(550L)
            selectedDots.clear()
            dragPos = null
        } else if (isSuccess) {
            delay(320L)
            selectedDots.clear()
            dragPos = null
        }
    }

    val activeColor = when (visualState) {
        PatternVisualState.ERROR -> CatRed
        PatternVisualState.SUCCESS -> CatEmerald
        PatternVisualState.IDLE -> tokens.accent
    }
    val inactiveDotColor = tokens.textSecondary.copy(alpha = if (tokens.isDark) 0.48f else 0.42f)
    val inactiveRingColor = tokens.textSecondary.copy(alpha = if (tokens.isDark) 0.22f else 0.16f)
    val shape = RoundedCornerShape(28.dp)

    Box(
        modifier = modifier
            .widthIn(max = 288.dp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(shape)
            .background(tokens.cardSurface)
            .border(1.dp, tokens.cardBorderBrush, shape)
            .testTag("pattern_lock_pad")
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        padSizePx = minOf(size.width, size.height).toFloat()
                        val centers = computeGridCenters(size.width.toFloat(), size.height.toFloat())
                        val hitRadius = (padSizePx / 3f) * 0.42f

                        selectedDots.clear()
                        latestOnStart()
                        dragPos = down.position
                        findHitDot(down.position, centers, hitRadius)?.let { dot ->
                            selectedDots.add(dot)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) break

                            dragPos = change.position
                            val hit = findHitDot(change.position, centers, hitRadius)
                            if (hit != null && hit !in selectedDots) {
                                // Auto-connect skipped collinear middle dot (standard Android lock pattern behavior)
                                selectedDots.lastOrNull()?.let { prev ->
                                    middleDotBetween(prev, hit)?.let { mid ->
                                        if (mid !in selectedDots) {
                                            selectedDots.add(mid)
                                        }
                                    }
                                }
                                selectedDots.add(hit)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            change.consume()
                        }

                        dragPos = null
                        if (selectedDots.isNotEmpty()) {
                            val encoded = selectedDots.joinToString("-")
                            latestOnComplete(encoded)
                        }
                    }
                }
        ) {
            val centers = computeGridCenters(size.width, size.height)
            val cellSize = minOf(size.width, size.height) / 3f
            val lineWidth = (cellSize * 0.085f).coerceIn(5.dp.toPx(), 10.dp.toPx())
            val outerRadius = (cellSize * 0.28f).coerceAtLeast(18.dp.toPx())
            val innerDotRadius = (cellSize * 0.095f).coerceAtLeast(6.dp.toPx())

            // Draw connecting lines between selected dots
            if (selectedDots.size >= 2) {
                for (i in 0 until selectedDots.lastIndex) {
                    val start = centers[selectedDots[i]]
                    val end = centers[selectedDots[i + 1]]
                    drawLine(
                        color = activeColor.copy(alpha = 0.78f),
                        start = start,
                        end = end,
                        strokeWidth = lineWidth,
                        cap = StrokeCap.Round
                    )
                }
            }

            // Draw live rubber-band line from last dot to finger
            val liveEnd = dragPos
            if (liveEnd != null && selectedDots.isNotEmpty()) {
                drawLine(
                    color = activeColor.copy(alpha = 0.45f),
                    start = centers[selectedDots.last()],
                    end = liveEnd,
                    strokeWidth = lineWidth * 0.8f,
                    cap = StrokeCap.Round
                )
            }

            // Draw 3x3 glass nodes
            centers.forEachIndexed { idx, center ->
                val isSelected = idx in selectedDots
                if (isSelected) {
                    drawCircle(
                        color = activeColor.copy(alpha = 0.20f),
                        radius = outerRadius,
                        center = center
                    )
                    drawCircle(
                        color = activeColor,
                        radius = outerRadius,
                        center = center,
                        style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round)
                    )
                    drawCircle(
                        color = activeColor,
                        radius = innerDotRadius * 1.15f,
                        center = center
                    )
                } else {
                    drawCircle(
                        color = inactiveRingColor,
                        radius = outerRadius * 0.72f,
                        center = center,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    drawCircle(
                        color = inactiveDotColor,
                        radius = innerDotRadius * 0.85f,
                        center = center
                    )
                }
            }
        }
    }
}

private fun computeGridCenters(width: Float, height: Float): List<Offset> {
    val stepX = width / 3f
    val stepY = height / 3f
    return List(9) { idx ->
        val row = idx / 3
        val col = idx % 3
        Offset(
            x = col * stepX + stepX / 2f,
            y = row * stepY + stepY / 2f
        )
    }
}

private fun findHitDot(pos: Offset, centers: List<Offset>, hitRadius: Float): Int? {
    val rSq = hitRadius * hitRadius
    centers.forEachIndexed { idx, c ->
        val dx = pos.x - c.x
        val dy = pos.y - c.y
        if (dx * dx + dy * dy <= rSq) return idx
    }
    return null
}

private fun middleDotBetween(a: Int, b: Int): Int? {
    val rowA = a / 3
    val colA = a % 3
    val rowB = b / 3
    val colB = b % 3
    val dRow = kotlin.math.abs(rowA - rowB)
    val dCol = kotlin.math.abs(colA - colB)
    return if (dRow % 2 == 0 && dCol % 2 == 0) {
        val midRow = (rowA + rowB) / 2
        val midCol = (colA + colB) / 2
        midRow * 3 + midCol
    } else {
        null
    }
}
