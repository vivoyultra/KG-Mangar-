package com.example.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.AppMotionLevel
import kotlinx.coroutines.delay

/**
 * Unified GSAP-inspired Power & Expo motion system for KG Manager.
 * All screens, headings, cards, scroll items, and popup dialogs share one
 * fast, silky tempo executed purely inside GPU graphicsLayer { }.
 */
object KgMotion {
    val Power2Out = CubicBezierEasing(0.25f, 0.46f, 0.45f, 0.94f)
    val Power3Out = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1.0f)
    val Power4Out = CubicBezierEasing(0.165f, 0.84f, 0.44f, 1.0f)
    val ExpoOut = CubicBezierEasing(0.16f, 1.0f, 0.3f, 1.0f)
    val ExpoIn = CubicBezierEasing(0.7f, 0.0f, 0.84f, 0.0f)
    val ExpoInOut = CubicBezierEasing(0.87f, 0.0f, 0.13f, 1.0f)

    // Unified fast & silky base durations (in ms for LUXURY mode)
    const val REVEAL_MS = 280
    const val SCROLL_MS = 230
    const val TEXT_MS = 240
    const val POPUP_MS = 220

    fun durationFor(level: AppMotionLevel, luxuryMs: Int): Int = when (level) {
        AppMotionLevel.LUXURY -> luxuryMs.coerceAtMost(320)
        AppMotionLevel.SMOOTH -> (luxuryMs * 0.64f).toInt().coerceIn(90, 210)
        AppMotionLevel.OFF -> 0
    }

    fun staggerFor(level: AppMotionLevel, baseStaggerMs: Long): Long = when (level) {
        AppMotionLevel.LUXURY -> baseStaggerMs.coerceAtMost(22L)
        AppMotionLevel.SMOOTH -> (baseStaggerMs * 0.5f).toLong().coerceIn(6L, 12L)
        AppMotionLevel.OFF -> 0L
    }

    fun slideScaleFor(level: AppMotionLevel): Float = when (level) {
        AppMotionLevel.LUXURY -> 1f
        AppMotionLevel.SMOOTH -> 0.55f
        AppMotionLevel.OFF -> 0f
    }
}

val LocalMotionLevel = staticCompositionLocalOf { AppMotionLevel.LUXURY }

@Composable
fun gsapDuration(luxuryMs: Int): Int {
    return KgMotion.durationFor(LocalMotionLevel.current, luxuryMs)
}

/**
 * Unified fast & silky GSAP Expo Out entrance for screen sections, cards, and banners.
 * Caps stagger at 4 slots so no card ever sits frozen waiting to enter.
 */
@Composable
fun Modifier.gsapReveal(
    index: Int = 0,
    slideYDp: Dp = 12.dp,
    startScale: Float = 0.976f,
    durationMs: Int = KgMotion.REVEAL_MS,
    staggerMs: Long = 18L
): Modifier {
    val level = LocalMotionLevel.current
    if (level == AppMotionLevel.OFF) return this

    val progress = remember { Animatable(0f) }
    val density = LocalDensity.current
    val slidePx = remember(density, slideYDp, level) {
        with(density) { (slideYDp * KgMotion.slideScaleFor(level)).toPx() }
    }
    val effectiveScale = remember(startScale, level) {
        1f - (1f - startScale) * KgMotion.slideScaleFor(level)
    }

    LaunchedEffect(level) {
        val delayMs = index.coerceIn(0, 4) * KgMotion.staggerFor(level, staggerMs)
        if (delayMs > 0L) delay(delayMs)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = KgMotion.durationFor(level, durationMs),
                easing = KgMotion.ExpoOut
            )
        )
    }

    return this.graphicsLayer {
        val v = progress.value
        alpha = (0.16f + 0.84f * v).coerceIn(0f, 1f)
        translationY = (1f - v) * slidePx
        val s = effectiveScale + (1f - effectiveScale) * v
        scaleX = s
        scaleY = s
    }
}

/**
 * Crisp GSAP-style text entrance for headings, section labels, and subtitles.
 */
@Composable
fun Modifier.gsapTextReveal(
    index: Int = 0,
    slideYDp: Dp = 8.dp
): Modifier = this.gsapReveal(
    index = index,
    slideYDp = slideYDp,
    startScale = 0.99f,
    durationMs = KgMotion.TEXT_MS,
    staggerMs = 14L
)

/**
 * Silky scroll-friendly GSAP Power4 Out entrance for LazyColumn & LazyVerticalGrid items.
 * Zero heavy delay stalls so fast scrolling stays smooth and consistent.
 */
@Composable
fun Modifier.gsapScrollReveal(
    index: Int = 0,
    slideYDp: Dp = 10.dp,
    startScale: Float = 0.986f
): Modifier {
    val level = LocalMotionLevel.current
    if (level == AppMotionLevel.OFF) return this

    val progress = remember { Animatable(0f) }
    val density = LocalDensity.current
    val slidePx = remember(density, slideYDp, level) {
        with(density) { (slideYDp * KgMotion.slideScaleFor(level)).toPx() }
    }
    val effectiveScale = remember(startScale, level) {
        1f - (1f - startScale) * KgMotion.slideScaleFor(level)
    }

    LaunchedEffect(Unit) {
        val cappedSlot = index.coerceIn(0, 3)
        val delayMs = cappedSlot * KgMotion.staggerFor(level, 12L)
        if (delayMs > 0L) delay(delayMs)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = KgMotion.durationFor(level, KgMotion.SCROLL_MS),
                easing = KgMotion.Power4Out
            )
        )
    }

    return this.graphicsLayer {
        val v = progress.value
        alpha = (0.34f + 0.66f * v).coerceIn(0f, 1f)
        translationY = (1f - v) * slidePx
        val s = effectiveScale + (1f - effectiveScale) * v
        scaleX = s
        scaleY = s
    }
}

/**
 * Silky GSAP Expo Out pop-up card entrance for all dialogs, context menus, and bottom sheets.
 */
@Composable
fun Modifier.gsapPopupEntrance(
    slideYDp: Dp = 14.dp,
    startScale: Float = 0.935f,
    durationMs: Int = KgMotion.POPUP_MS
): Modifier {
    val level = LocalMotionLevel.current
    if (level == AppMotionLevel.OFF) return this

    val progress = remember { Animatable(0f) }
    val density = LocalDensity.current
    val slidePx = remember(density, slideYDp, level) {
        with(density) { (slideYDp * KgMotion.slideScaleFor(level)).toPx() }
    }
    val effectiveScale = remember(startScale, level) {
        1f - (1f - startScale) * KgMotion.slideScaleFor(level)
    }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = KgMotion.durationFor(level, durationMs),
                easing = KgMotion.ExpoOut
            )
        )
    }

    return this.graphicsLayer {
        val v = progress.value
        alpha = v.coerceIn(0f, 1f)
        translationY = (1f - v) * slidePx
        val s = effectiveScale + (1f - effectiveScale) * v
        scaleX = s
        scaleY = s
    }
}

/**
 * Tactile GSAP-like press down scale (Power3Out down, smooth damped spring up).
 */
@Composable
fun Modifier.gsapPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.968f
): Modifier {
    val level = LocalMotionLevel.current
    if (level == AppMotionLevel.OFF) return this

    val isPressed by interactionSource.collectIsPressedAsState()
    val target = if (isPressed) {
        if (level == AppMotionLevel.SMOOTH) 1f - (1f - pressedScale) * 0.6f else pressedScale
    } else 1f
    val scale by animateFloatAsState(
        targetValue = target,
        animationSpec = if (isPressed) {
            tween(
                durationMillis = KgMotion.durationFor(level, 90),
                easing = KgMotion.Power3Out
            )
        } else {
            spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
        },
        label = "gsap_press_scale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
