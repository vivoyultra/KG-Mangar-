package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Provides safe bottom content padding for scrollable screens so the last item
 * is never covered by the floating nav bar / mini player (plus gesture bar).
 */
val LocalBottomBarClearance = compositionLocalOf { 112.dp }

/**
 * Single source of truth for the scroll-driven mini player + bottom navigation collapse.
 * Driven by one progress value `p` in [0f, 1f]:
 * - `0f` = expanded (mini player above nav capsule + circular Search button)
 * - `1f` = collapsed (single capsule at nav position: [Home] | cover | title | actions)
 *
 * Uses a critically damped spring (stiffness = 240f, dampingRatio = 1f, mass = 1f => damping ≈ 31)
 * with zero bounce. Scroll only triggers the animation after a 10.dp threshold and never scrubs
 * frame-by-frame with the finger. Reversing mid-flight seamlessly preserves position and velocity.
 */
@Stable
class BottomBarCollapseState(
    private val scope: CoroutineScope,
    private val thresholdPx: Float
) {
    private val anim = Animatable(0f)
    private var targetCollapsed: Boolean = false
    private var scrollAccumulatorPx: Float = 0f

    var isEnabled: Boolean = false
        private set

    var isInstantMode: Boolean = false

    private val collapseSpring = spring<Float>(
        dampingRatio = 1f,
        stiffness = 240f
    )

    val progress: Float
        get() = anim.value

    val isCollapsedTarget: Boolean
        get() = targetCollapsed

    fun updateEnabled(enabled: Boolean) {
        if (isEnabled == enabled) return
        isEnabled = enabled
        if (!enabled) {
            scrollAccumulatorPx = 0f
            targetCollapsed = false
            scope.launch { anim.snapTo(0f) }
        }
    }

    fun collapse() {
        if (!isEnabled) return
        if (targetCollapsed && anim.targetValue == 1f) return
        targetCollapsed = true
        scrollAccumulatorPx = 0f
        scope.launch {
            if (isInstantMode) {
                anim.snapTo(1f)
            } else {
                anim.animateTo(
                    targetValue = 1f,
                    animationSpec = collapseSpring,
                    initialVelocity = anim.velocity
                )
            }
        }
    }

    fun expand(force: Boolean = false) {
        if (!force && !targetCollapsed && anim.targetValue == 0f) return
        targetCollapsed = false
        scrollAccumulatorPx = 0f
        scope.launch {
            if (isInstantMode || force && !isEnabled) {
                anim.snapTo(0f)
            } else {
                anim.animateTo(
                    targetValue = 0f,
                    animationSpec = collapseSpring,
                    initialVelocity = anim.velocity
                )
            }
        }
    }

    fun onListAtTop() {
        if (targetCollapsed || anim.value > 0.001f) {
            expand(force = true)
        }
    }

    val nestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            if (!isEnabled) return Offset.Zero

            // Always expand when the user is pulling down while already at the very top
            if (available.y > 0f && consumed.y == 0f) {
                if (targetCollapsed || anim.value > 0f) {
                    expand()
                }
                scrollAccumulatorPx = 0f
                return Offset.Zero
            }

            val dy = consumed.y
            if (dy == 0f) return Offset.Zero

            // Reset accumulator on direction reversal so tiny jitter never triggers collapse
            if ((dy < 0f && scrollAccumulatorPx > 0f) || (dy > 0f && scrollAccumulatorPx < 0f)) {
                scrollAccumulatorPx = 0f
            }
            scrollAccumulatorPx += dy

            if (scrollAccumulatorPx <= -thresholdPx) {
                collapse()
            } else if (scrollAccumulatorPx >= thresholdPx) {
                expand()
            }
            return Offset.Zero
        }
    }
}

@Composable
fun rememberBottomBarCollapseState(
    triggerThreshold: Dp = 10.dp
): BottomBarCollapseState {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val thresholdPx = remember(density, triggerThreshold) {
        with(density) { triggerThreshold.toPx() }
    }
    return remember(scope, thresholdPx) {
        BottomBarCollapseState(scope = scope, thresholdPx = thresholdPx)
    }
}

/**
 * Shared layout dimensions between the floating navigation bar and mini music player
 * so both align cleanly without hardcoding pixel values.
 */
object DockMetrics {
    val HorizontalPadding: Dp = 16.dp
    val MaxWidth: Dp = 460.dp
    val NavBottomMargin: Dp = 16.dp
    val NavHeight: Dp = 66.dp
    val MiniGapAboveNav: Dp = 10.dp
    val MiniExpandedHeight: Dp = 58.dp // grows ~14% to match NavHeight (66.dp) when collapsed
    val MiniBottomMarginWithNav: Dp = NavBottomMargin + NavHeight + MiniGapAboveNav // 92.dp
    val MiniBottomMarginSolo: Dp = 16.dp
    val SearchButtonGap: Dp = 10.dp
    val SearchButtonSize: Dp = 60.dp
    val CollapsedHomeWidth: Dp = 48.dp
    val CollapsedDividerGap: Dp = 2.dp
    val CollapsedHomeClusterWidth: Dp = CollapsedHomeWidth + CollapsedDividerGap
}
