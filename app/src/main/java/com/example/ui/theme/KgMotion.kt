package com.example.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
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
 * Soft, GPU-accelerated Staggered / Cascading animation system for KG Manager.
 * Every heading, category tile, card, button, icon, image, and list item floats
 * upward (slide up + fade in) sequentially with a 40–60ms stagger and smooth
 * CubicBezierEasing(0.22f, 1f, 0.36f, 1f) over 350–450ms for consistent 60fps.
 */
object KgMotion {
    val CascadeOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val NaturalOut = FastOutSlowInEasing
    val Power2Out = CubicBezierEasing(0.25f, 0.46f, 0.45f, 0.94f)
    val Power3Out = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1.0f)
    val Power4Out = CascadeOut
    val ExpoOut = CascadeOut
    val ExpoIn = CubicBezierEasing(0.7f, 0.0f, 0.84f, 0.0f)
    val ExpoInOut = CubicBezierEasing(0.87f, 0.0f, 0.13f, 1.0f)

    // Unified cascading durations (350ms–450ms) and stagger (40ms–60ms)
    const val REVEAL_MS = 400
    const val SCROLL_MS = 380
    const val TEXT_MS = 360
    const val POPUP_MS = 380
    const val STAGGER_MS = 48L
    const val SCROLL_STAGGER_MS = 45L
    const val TEXT_STAGGER_MS = 42L

    fun durationFor(level: AppMotionLevel, baseMs: Int): Int = when (level) {
        AppMotionLevel.LUXURY -> baseMs.coerceIn(350, 450)
        AppMotionLevel.SMOOTH -> (baseMs * 0.86f).toInt().coerceIn(280, 360)
        AppMotionLevel.OFF -> 0
    }

    fun exitDurationFor(level: AppMotionLevel, baseMs: Int): Int = when (level) {
        AppMotionLevel.LUXURY -> baseMs.coerceIn(160, 260)
        AppMotionLevel.SMOOTH -> (baseMs * 0.78f).toInt().coerceIn(120, 200)
        AppMotionLevel.OFF -> 0
    }

    fun staggerFor(level: AppMotionLevel, baseStaggerMs: Long): Long = when (level) {
        AppMotionLevel.LUXURY -> baseStaggerMs.coerceIn(40L, 60L)
        AppMotionLevel.SMOOTH -> (baseStaggerMs * 0.75f).toLong().coerceIn(24L, 40L)
        AppMotionLevel.OFF -> 0L
    }

    fun slideScaleFor(level: AppMotionLevel): Float = when (level) {
        AppMotionLevel.LUXURY -> 1f
        AppMotionLevel.SMOOTH -> 0.70f
        AppMotionLevel.OFF -> 0f
    }
}

val LocalMotionLevel = staticCompositionLocalOf { AppMotionLevel.LUXURY }

@Composable
fun gsapDuration(baseMs: Int): Int {
    return KgMotion.durationFor(LocalMotionLevel.current, baseMs)
}

/**
 * Floating bottom-to-top cascading entrance (slide up + fade in) for headings,
 * category tiles, cards, images, icons, and buttons.
 * Runs exclusively inside graphicsLayer { } for steady 60fps performance.
 */
@Composable
fun Modifier.gsapReveal(
    index: Int = 0,
    slideYDp: Dp = 18.dp,
    startScale: Float = 0.972f,
    durationMs: Int = KgMotion.REVEAL_MS,
    staggerMs: Long = KgMotion.STAGGER_MS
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
        val cappedSlot = index.coerceIn(0, 12)
        val delayMs = cappedSlot * KgMotion.staggerFor(level, staggerMs)
        if (delayMs > 0L) delay(delayMs)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = KgMotion.durationFor(level, durationMs),
                easing = KgMotion.CascadeOut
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
 * Soft cascading text entrance for titles, section labels, and subtitles.
 */
@Composable
fun Modifier.gsapTextReveal(
    index: Int = 0,
    slideYDp: Dp = 12.dp
): Modifier = this.gsapReveal(
    index = index,
    slideYDp = slideYDp,
    startScale = 0.99f,
    durationMs = KgMotion.TEXT_MS,
    staggerMs = KgMotion.TEXT_STAGGER_MS
)

/**
 * Lightweight 60fps cascading scroll reveal for LazyColumn & LazyVerticalGrid rows/tiles.
 * Initial visible items cascade cleanly (0..6 * 45ms); deeper items wave lightly (0..2 * 45ms)
 * so fast scrolling stays buttery smooth on mid/low-end phones without stalling.
 */
@Composable
fun Modifier.gsapScrollReveal(
    index: Int = 0,
    slideYDp: Dp = 14.dp,
    startScale: Float = 0.98f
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
        val slot = if (index < 7) index.coerceAtLeast(0) else (index % 3)
        val delayMs = slot * KgMotion.staggerFor(level, KgMotion.SCROLL_STAGGER_MS)
        if (delayMs > 0L) delay(delayMs)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = KgMotion.durationFor(level, KgMotion.SCROLL_MS),
                easing = KgMotion.CascadeOut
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
 * Smooth bottom-up floating entrance for dialogs, context menus, and popup cards.
 */
@Composable
fun Modifier.gsapPopupEntrance(
    slideYDp: Dp = 18.dp,
    startScale: Float = 0.945f,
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
                easing = KgMotion.CascadeOut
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
 * Tactile press-down micro-feedback (snappy down, gentle damped spring release).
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
        if (level == AppMotionLevel.SMOOTH) 1f - (1f - pressedScale) * 0.65f else pressedScale
    } else 1f
    val scale by animateFloatAsState(
        targetValue = target,
        animationSpec = if (isPressed) {
            tween(
                durationMillis = 90,
                easing = KgMotion.NaturalOut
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
