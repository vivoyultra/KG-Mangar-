/*
 * Adapted from AndroidLiquidGlass by Kyant0
 * https://github.com/Kyant0/AndroidLiquidGlass (app/src/commonMain)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.R
import com.example.data.model.AppMotionLevel
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalMotionLevel
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private class JellyPhysicsState {
    var velocity: Float = 0f
}

/**
 * Provides the active lens magnification scale factor read strictly inside `graphicsLayer`
 * blocks of [LiquidBottomTab], modeled after Kyant0/AndroidLiquidGlass `LocalLiquidBottomTabScale`.
 */
val LocalLiquidBottomTabScale = compositionLocalOf<() -> Float> { { 1f } }

/**
 * Describes a single navigation tab rendered inside [LiquidBottomTabs].
 */
data class LiquidTabSpec(
    val label: String,
    val outlinedIcon: ImageVector,
    val filledIcon: ImageVector,
    val testTag: String
)

/**
 * Individual tab item modeled after Kyant0/AndroidLiquidGlass `LiquidBottomTab` (Apache-2.0).
 * Reads scale strictly inside `graphicsLayer` so parent drags cause zero recompositions.
 */
@Composable
fun LiquidBottomTab(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val tabScale = LocalLiquidBottomTabScale.current
    Box(
        modifier = modifier.fillMaxHeight(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.graphicsLayer {
                val s = tabScale()
                scaleX = s
                scaleY = s
            },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            content = content
        )
    }
}

/**
 * Liquid Glass bottom navigation tabs modeled after Kyant0/AndroidLiquidGlass `LiquidBottomTabs`
 * (Apache-2.0), preserving KG Manager's existing tabs, icons, colors, scroll-collapse, and search
 * button.
 *
 * Capsule physics (single source of truth, zero double scale/translation):
 * - `position`: capsule position in tab units (Animatable, spring 1.0 / 1000)
 * - `press`: 0..1 lift state (Animatable, spring 1.0 / 1000)
 * - `pressed`: true while finger is touching the track
 * - `jelly`: derived live from `position` speed (tab/s) via `withFrameNanos`, clamped to -0.2..0.2
 *   and animated with `spring(0.5f, 300f)`
 * - Capsule transform:
 *     val lift = lerp(1f, 78f / 56f, press.value)
 *     translationX = position.value * tabWidthPx
 *     scaleX = lift * (1f - jelly.value)
 *     scaleY = lift * (1f + jelly.value)
 * - Unclipped above & below the bar so the lifted capsule protrudes cleanly.
 * - No unclipped blur/shadow dark box behind the bar.
 */
@Composable
fun LiquidBottomTabs(
    tabs: List<LiquidTabSpec>,
    selectedIndex: Int,
    enableSlidingCapsule: Boolean,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    collapseProgress: () -> Float = { 0f },
    onSearchClick: (() -> Unit)? = null
) {
    if (tabs.isEmpty()) return
    val tokens = LocalGlassTokens.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val motionLevel = LocalMotionLevel.current
    val safeSelectedIndex = selectedIndex.coerceIn(0, tabs.lastIndex)
    val lastIndexFloat = tabs.lastIndex.toFloat().coerceAtLeast(0f)

    // Exact Animatable state requested by user
    val position = remember { Animatable(safeSelectedIndex.toFloat()) }
    val press = remember { Animatable(0f) }
    val jelly = remember { Animatable(0f) }
    val dragOffset = remember { Animatable(0f) }
    val jellyPhysics = remember { JellyPhysicsState() }
    var pressed by remember { mutableStateOf(false) }
    var isGliding by remember { mutableStateOf(false) }
    var glideToken by remember { mutableStateOf(0L) }

    var positionJob by remember { mutableStateOf<Job?>(null) }
    var pressJob by remember { mutableStateOf<Job?>(null) }
    var dragOffsetJob by remember { mutableStateOf<Job?>(null) }
    var isInitialized by remember { mutableStateOf(false) }

    // Single frame-driven jelly controller — steps exact spring(0.5f, 300f) directly inside
    // withFrameNanos with ZERO per-frame coroutine launches/cancellations (which previously
    // cancelled jelly.animateTo before it could tick a single frame).
    // Runs only while pressed, gliding, or settling back to 0, then exits cleanly (zero idle loops).
    LaunchedEffect(pressed || isGliding) {
        if (!pressed && !isGliding &&
            abs(jelly.value) < 0.001f &&
            abs(jellyPhysics.velocity) < 0.005f
        ) {
            jelly.snapTo(0f)
            jellyPhysics.velocity = 0f
            return@LaunchedEffect
        }

        val stiffness = 300f
        val dampingRatio = 0.5f
        val damping = 2f * dampingRatio * sqrt(stiffness)

        var lastPos = position.value
        var lastTime = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val rawSeconds = (now - lastTime) / 1e9f
            lastTime = now
            if (rawSeconds <= 0f) continue

            val curPos = position.value
            val speed = (curPos - lastPos) / rawSeconds.coerceAtLeast(0.001f) // tab per detik
            lastPos = curPos

            val targetJelly = if (pressed || isGliding) {
                (speed * 0.05f).coerceIn(-0.2f, 0.2f)
            } else {
                0f
            }

            // Sub-stepped semi-implicit Euler keeps spring(0.5f, 300f) accurate & stable at 60/90/120Hz
            val dtTotal = rawSeconds.coerceIn(0.001f, 0.032f)
            val steps = (dtTotal / 0.004f).toInt().coerceIn(1, 8)
            val dt = dtTotal / steps
            var x = jelly.value
            var v = jellyPhysics.velocity
            repeat(steps) {
                val force = -stiffness * (x - targetJelly) - damping * v
                v += force * dt
                x += v * dt
            }
            jellyPhysics.velocity = v
            jelly.snapTo(x)

            if (!pressed && !isGliding && abs(x) < 0.001f && abs(v) < 0.005f) {
                jelly.snapTo(0f)
                jellyPhysics.velocity = 0f
                break
            }
        }
    }

    val innerPaddingDp = 5.dp
    val restInsetDp = 4.dp
    val innerPaddingPx = remember(density) { with(density) { innerPaddingDp.toPx() } }
    val restInsetPx = remember(density) { with(density) { restInsetDp.toPx() } }
    val iconRecenterYPx = remember(density) { with(density) { 8.dp.toPx() } }
    val trackBorderPx = remember(density) { with(density) { 1.dp.toPx() } }
    val restBorderPx = remember(density) { with(density) { 0.85.dp.toPx() } }
    val liftedBorderPx = remember(density) { with(density) { 1.25.dp.toPx() } }
    val innerRimPx = remember(density) { with(density) { 0.65.dp.toPx() } }
    val innerRimInsetPx = remember(density) { with(density) { 1.2.dp.toPx() } }
    val lensHeightPx = remember(density) { with(density) { 10.dp.toPx() } }
    val lensAmountPx = remember(density) { with(density) { 14.dp.toPx() } }
    val innerShadowMaxPx = remember(density) { with(density) { 8.dp.toPx() } }
    val outerShadowMaxPx = remember(density) { with(density) { 6.dp.toPx() } }

    val drawCache = rememberLiquidGlassDrawCache(
        isDark = tokens.isDark,
        restBorderPx = restBorderPx,
        liftedBorderPx = liftedBorderPx,
        innerRimPx = innerRimPx,
        innerRimInsetPx = innerRimInsetPx,
        trackBorderPx = trackBorderPx
    )
    val refractionEffect = rememberCapsuleRefractionEffect()

    // Sync external tab changes smoothly without hijacking an active press/drag
    LaunchedEffect(safeSelectedIndex, enableSlidingCapsule, motionLevel) {
        val target = safeSelectedIndex.toFloat()
        if (!isInitialized || !enableSlidingCapsule || motionLevel == AppMotionLevel.OFF) {
            glideToken++
            positionJob?.cancel()
            pressJob?.cancel()
            dragOffsetJob?.cancel()
            pressed = false
            isGliding = false
            jellyPhysics.velocity = 0f
            position.snapTo(target)
            press.snapTo(0f)
            jelly.snapTo(0f)
            dragOffset.snapTo(0f)
            isInitialized = true
        } else if (!pressed && abs(position.targetValue - target) > 0.01f) {
            val myToken = ++glideToken
            val distanceTabs = abs(target - position.value)
            val carryVelocity = position.velocity
            isGliding = true
            positionJob?.cancel()
            positionJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    position.animateTo(
                        targetValue = target,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 190f),
                        initialVelocity = carryVelocity
                    )
                } finally {
                    if (glideToken == myToken) isGliding = false
                }
            }
            if (distanceTabs > 0.05f) {
                val liftHoldMs = (140L + (distanceTabs * 45f).toLong()).coerceAtMost(280L)
                pressJob?.cancel()
                pressJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    val liftJob = launch {
                        press.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
                            initialVelocity = press.velocity
                        )
                    }
                    delay(liftHoldMs)
                    liftJob.cancel()
                    press.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.80f, stiffness = 180f),
                        initialVelocity = press.velocity
                    )
                }
            }
        }
    }

    val baseTabScaleProvider = remember { { 1f } }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = DockMetrics.HorizontalPadding)
            .padding(bottom = DockMetrics.NavBottomMargin)
            .graphicsLayer { clip = false },
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = DockMetrics.MaxWidth)
                .fillMaxWidth()
                .height(DockMetrics.NavHeight)
                .graphicsLayer { clip = false }
        ) {
            val totalWidthPx = with(density) { maxWidth.toPx() }
            val navHeightPx = with(density) { DockMetrics.NavHeight.toPx() }
            val trackHeightPx = (navHeightPx - innerPaddingPx * 2f).coerceAtLeast(1f)
            val searchSizePx = with(density) { DockMetrics.SearchButtonSize.toPx() }
            val searchGapPx = with(density) { DockMetrics.SearchButtonGap.toPx() }
            val hasSearch = onSearchClick != null
            val navFullWidthDp = if (hasSearch) {
                maxWidth - DockMetrics.SearchButtonSize - DockMetrics.SearchButtonGap
            } else {
                maxWidth
            }
            val navFullWidthPx = if (hasSearch) {
                (totalWidthPx - searchSizePx - searchGapPx).coerceAtLeast(navHeightPx)
            } else {
                totalWidthPx.coerceAtLeast(navHeightPx)
            }
            val collapsedWidthPx = navHeightPx.coerceAtMost(navFullWidthPx)
            val shrinkDeltaPx = (navFullWidthPx - collapsedWidthPx).coerceAtLeast(0f)

            val trackWidthPx = (navFullWidthPx - innerPaddingPx * 2f).coerceAtLeast(1f)
            val tabWidthPx = (trackWidthPx / tabs.size).coerceAtLeast(1f)
            val tabWidthDp = with(density) { tabWidthPx.toDp() }
            val capsuleRestWidthDp = (tabWidthDp - restInsetDp).coerceAtLeast(1.dp)

            val homeCenterStartPx = innerPaddingPx + tabWidthPx * 0.5f
            val homeCenterEndPx = collapsedWidthPx * 0.5f
            val homeShiftXPx = homeCenterEndPx - homeCenterStartPx

            // Navigation bar container (UNCLIPPED so the lifted capsule protrudes cleanly above & below)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(navFullWidthDp)
                    .height(DockMetrics.NavHeight)
                    .graphicsLayer {
                        clip = false
                        val p = collapseProgress().coerceIn(0f, 1f)
                        if (p <= 0.01f && size.width > 0f) {
                            transformOrigin = TransformOrigin.Center
                            val f = (dragOffset.value / size.width).coerceIn(-1f, 1f)
                            translationX = 4.dp.toPx() * sign(f) * EaseOut.transform(abs(f))
                            val s = lerp(1f, 1f + 16.dp.toPx() / size.width, press.value)
                            scaleX = s
                            scaleY = s
                        } else {
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            translationX = 0f
                            scaleX = 1f
                            scaleY = 1f
                        }
                        alpha = 1f - ((p - 0.88f) / 0.12f).coerceIn(0f, 1f)
                    }
            ) {
                // Clean pill bar surface + crisp border (NO unclipped blur/shadow dark box behind bar)
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            val p = collapseProgress().coerceIn(0f, 1f)
                            val liftVal = if (enableSlidingCapsule && p <= 0.01f) press.value else 0f
                            val currentW = navFullWidthPx - shrinkDeltaPx * p
                            val corner = CornerRadius(size.height * 0.5f, size.height * 0.5f)

                            drawRoundRect(
                                color = tokens.pillBarBackground,
                                topLeft = Offset.Zero,
                                size = Size(currentW, size.height),
                                cornerRadius = corner
                            )
                            if (liftVal > 0.01f) {
                                drawRoundRect(
                                    color = drawCache.trackBrightenBase.copy(
                                        alpha = (if (tokens.isDark) 0.08f else 0.14f) * liftVal
                                    ),
                                    topLeft = Offset.Zero,
                                    size = Size(currentW, size.height),
                                    cornerRadius = corner
                                )
                            }
                            val halfStroke = drawCache.trackBorderPx * 0.5f
                            val borderColor = if (liftVal > 0.01f) {
                                tokens.pillBarBorder.copy(
                                    alpha = (tokens.pillBarBorder.alpha + 0.18f * liftVal).coerceAtMost(1f)
                                )
                            } else {
                                tokens.pillBarBorder
                            }
                            drawRoundRect(
                                color = borderColor,
                                topLeft = Offset(halfStroke, halfStroke),
                                size = Size(
                                    (currentW - drawCache.trackBorderPx).coerceAtLeast(0f),
                                    (size.height - drawCache.trackBorderPx).coerceAtLeast(0f)
                                ),
                                cornerRadius = CornerRadius(
                                    (size.height - drawCache.trackBorderPx) * 0.5f,
                                    (size.height - drawCache.trackBorderPx) * 0.5f
                                ),
                                style = drawCache.trackBorderStroke
                            )
                        }
                )

                // Interactive gesture track (UNCLIPPED)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPaddingDp)
                        .graphicsLayer { clip = false }
                        .pointerInput(
                            enableSlidingCapsule,
                            tabs.size,
                            tabWidthPx,
                            lastIndexFloat,
                            motionLevel
                        ) {
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                if (collapseProgress() > 0.01f) return@awaitEachGesture
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val downX = down.position.x
                                val downTabIndex = ((downX - tabWidthPx * 0.5f) / tabWidthPx)
                                    .roundToInt()
                                    .coerceIn(0, tabs.lastIndex)

                                if (!enableSlidingCapsule || motionLevel == AppMotionLevel.OFF) {
                                    var cancelled = false
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                            ?: event.changes.firstOrNull()
                                        if (change == null) {
                                            cancelled = true
                                            break
                                        }
                                        if (!change.pressed) break
                                        if (abs(change.position.x - downX) > touchSlop) cancelled = true
                                    }
                                    if (!cancelled && collapseProgress() <= 0.01f) {
                                        onTabSelected(downTabIndex)
                                    }
                                    return@awaitEachGesture
                                }

                                var isDragging = false
                                var lastHoverTab = downTabIndex
                                var prevDragX = downX
                                var abortedByCollapse = false
                                var pointerReleased = false

                                pressed = true
                                pressJob?.cancel()
                                pressJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    press.animateTo(
                                        targetValue = 1f,
                                        animationSpec = spring(dampingRatio = 1.0f, stiffness = 1000f)
                                    )
                                }
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        if (collapseProgress() > 0.01f) {
                                            abortedByCollapse = true
                                            break
                                        }
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                            ?: event.changes.firstOrNull()
                                        if (change == null) break
                                        if (!change.pressed) {
                                            pointerReleased = true
                                            break
                                        }

                                        val pointerX = change.position.x
                                        if (!isDragging && abs(pointerX - downX) > touchSlop) {
                                            isDragging = true
                                            prevDragX = pointerX
                                        }

                                        if (isDragging) {
                                            val dragDeltaX = pointerX - prevDragX
                                            prevDragX = pointerX
                                            dragOffsetJob?.cancel()
                                            dragOffsetJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                dragOffset.snapTo(dragOffset.value + dragDeltaX)
                                            }

                                            // Continuously update `position` in tab units following finger 1:1
                                            val targetPos = ((pointerX - tabWidthPx * 0.5f) / tabWidthPx)
                                                .coerceIn(0f, lastIndexFloat)
                                            positionJob?.cancel()
                                            positionJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                position.snapTo(targetPos)
                                            }

                                            val hoverTab = targetPos.roundToInt().coerceIn(0, tabs.lastIndex)
                                            if (hoverTab != lastHoverTab) {
                                                lastHoverTab = hoverTab
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            change.consume()
                                        }
                                    }
                                } finally {
                                    pressed = false
                                    if (abortedByCollapse) {
                                        glideToken++
                                        isGliding = false
                                        jellyPhysics.velocity = 0f
                                        positionJob?.cancel()
                                        pressJob?.cancel()
                                        dragOffsetJob?.cancel()
                                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            position.snapTo(safeSelectedIndex.toFloat())
                                            press.snapTo(0f)
                                            jelly.snapTo(0f)
                                            dragOffset.snapTo(0f)
                                        }
                                    } else {
                                        dragOffsetJob?.cancel()
                                        dragOffsetJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            dragOffset.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = 1f,
                                                    stiffness = 300f,
                                                    visibilityThreshold = 0.5f
                                                ),
                                                initialVelocity = dragOffset.velocity
                                            )
                                        }
                                        val targetTabIndex = if (isDragging) {
                                            position.value.roundToInt().coerceIn(0, tabs.lastIndex)
                                        } else {
                                            downTabIndex
                                        }
                                        val targetPos = targetTabIndex.toFloat()
                                        val distanceTabs = abs(targetPos - position.value)
                                        val carryVelocity = position.velocity
                                        val myToken = ++glideToken

                                        isGliding = distanceTabs > 0.02f
                                        positionJob?.cancel()
                                        positionJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            try {
                                                position.animateTo(
                                                    targetValue = targetPos,
                                                    animationSpec = if (isDragging) {
                                                        spring(dampingRatio = 0.76f, stiffness = 280f)
                                                    } else {
                                                        // Fluid, soft liquid glide on quick tap (e.g. Beranda -> Tentang)
                                                        spring(dampingRatio = 0.72f, stiffness = 190f)
                                                    },
                                                    initialVelocity = carryVelocity
                                                )
                                            } finally {
                                                if (glideToken == myToken) isGliding = false
                                            }
                                        }

                                        pressJob?.cancel()
                                        pressJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            if (!isDragging && distanceTabs > 0.05f) {
                                                // Graceful floating lens arc synced to the glide curve
                                                val liftHoldMs = (140L + (distanceTabs * 45f).toLong()).coerceAtMost(280L)
                                                val liftJob = launch {
                                                    press.animateTo(
                                                        targetValue = 1f,
                                                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
                                                        initialVelocity = press.velocity
                                                    )
                                                }
                                                delay(liftHoldMs)
                                                liftJob.cancel()
                                                press.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 180f),
                                                    initialVelocity = press.velocity
                                                )
                                            } else {
                                                press.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 240f),
                                                    initialVelocity = press.velocity
                                                )
                                            }
                                        }

                                        // Switch page immediately on finger release (never during drag/cancel)
                                        if (pointerReleased && collapseProgress() <= 0.01f) {
                                            onTabSelected(targetTabIndex)
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    // 1) Translucent liquid-glass capsule body using EXACT requested transform (no double scale/translate)
                    Spacer(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = restInsetDp / 2f)
                            .width(capsuleRestWidthDp)
                            .fillMaxHeight()
                            .graphicsLayer {
                                clip = false
                                val lift = lerp(1f, 78f / 56f, press.value)
                                translationX = position.value * tabWidthPx
                                scaleX = lift * (1f - jelly.value)
                                scaleY = lift * (1f + jelly.value)
                            }
                            .drawBehind {
                                val p = collapseProgress().coerceIn(0f, 1f)
                                val capsuleAlpha = (1f - p / 0.30f).coerceIn(0f, 1f)
                                if (capsuleAlpha <= 0.005f) return@drawBehind
                                val pressVal = if (enableSlidingCapsule && p <= 0.01f) press.value else 0f
                                drawCapsuleFillLocal(
                                    cache = drawCache,
                                    pressProgress = pressVal,
                                    alpha = capsuleAlpha
                                )
                            }
                    )

                    // 2) BASE LAYER: Outlined icons + regular labels, clipped strictly OUTSIDE the capsule
                    CompositionLocalProvider(LocalLiquidBottomTabScale provides baseTabScaleProvider) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawWithContent {
                                    val p = collapseProgress().coerceIn(0f, 1f)
                                    if (p <= 0.01f) {
                                        val posVal = if (enableSlidingCapsule) position.value else safeSelectedIndex.toFloat()
                                        val pressVal = if (enableSlidingCapsule) press.value else 0f
                                        val jellyVal = if (enableSlidingCapsule) jelly.value else 0f
                                        writeCapsuleMetricsFromJelly(
                                            out = drawCache.metrics,
                                            positionTab = posVal,
                                            trackHeightPx = size.height,
                                            tabWidthPx = tabWidthPx,
                                            restInsetPx = restInsetPx,
                                            pressValue = pressVal,
                                            jellyValue = jellyVal
                                        )
                                        writeCapsulePath(drawCache.baseClipPath, drawCache.metrics)
                                        clipPath(path = drawCache.baseClipPath, clipOp = ClipOp.Difference) {
                                            this@drawWithContent.drawContent()
                                        }
                                    } else {
                                        this@drawWithContent.drawContent()
                                    }
                                }
                        ) {
                            tabs.forEachIndexed { index, tab ->
                                LiquidBottomTab(
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag(tab.testTag)
                                        .semantics {
                                            role = Role.Tab
                                            selected = index == safeSelectedIndex
                                            onClick(label = tab.label) {
                                                if (collapseProgress() <= 0.01f) {
                                                    onTabSelected(index)
                                                    true
                                                } else false
                                            }
                                        }
                                ) {
                                    Icon(
                                        imageVector = tab.outlinedIcon,
                                        contentDescription = tab.label,
                                        tint = tokens.pillInactiveContent,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .graphicsLayer {
                                                val p = collapseProgress().coerceIn(0f, 1f)
                                                if (index == 0) {
                                                    translationX = homeShiftXPx * p
                                                    translationY = iconRecenterYPx * (p / 0.45f).coerceIn(0f, 1f)
                                                    alpha = 1f - ((p - 0.55f) / 0.25f).coerceIn(0f, 1f)
                                                } else {
                                                    alpha = (1f - p / 0.45f).coerceIn(0f, 1f)
                                                }
                                            }
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = tokens.pillInactiveContent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.graphicsLayer {
                                            val p = collapseProgress().coerceIn(0f, 1f)
                                            alpha = (1f - p / 0.30f).coerceIn(0f, 1f)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // 3) LENS LAYER: Filled WHITE icons + bold WHITE labels clipped strictly INSIDE the capsule
                    CompositionLocalProvider(LocalLiquidBottomTabScale provides baseTabScaleProvider) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .clearAndSetSemantics {}
                                .graphicsLayer {
                                    clip = false
                                    val p = collapseProgress().coerceIn(0f, 1f)
                                    alpha = if (p <= 0.01f) 1f else (1f - (p - 0.01f) / 0.24f).coerceIn(0f, 1f)
                                    val pressVal = if (enableSlidingCapsule && p <= 0.01f) press.value else 0f
                                    renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && pressVal > 0.02f) {
                                        writeCapsuleMetricsFromJelly(
                                            out = drawCache.metrics,
                                            positionTab = position.value,
                                            trackHeightPx = trackHeightPx,
                                            tabWidthPx = tabWidthPx,
                                            restInsetPx = restInsetPx,
                                            pressValue = pressVal,
                                            jellyValue = jelly.value
                                        )
                                        refractionEffect.build(
                                            metrics = drawCache.metrics,
                                            pressProgress = pressVal,
                                            refractionHeightPx = lensHeightPx,
                                            refractionAmountPx = lensAmountPx
                                        )
                                    } else {
                                        null
                                    }
                                }
                                .drawWithContent {
                                    val p = collapseProgress().coerceIn(0f, 1f)
                                    if (p > 0.26f) return@drawWithContent
                                    val posVal = if (enableSlidingCapsule) position.value else safeSelectedIndex.toFloat()
                                    val pressVal = if (enableSlidingCapsule && p <= 0.01f) press.value else 0f
                                    val jellyVal = if (enableSlidingCapsule && p <= 0.01f) jelly.value else 0f
                                    writeCapsuleMetricsFromJelly(
                                        out = drawCache.metrics,
                                        positionTab = posVal,
                                        trackHeightPx = size.height,
                                        tabWidthPx = tabWidthPx,
                                        restInsetPx = restInsetPx,
                                        pressValue = pressVal,
                                        jellyValue = jellyVal
                                    )
                                    writeCapsulePath(drawCache.activeClipPath, drawCache.metrics)
                                    clipPath(path = drawCache.activeClipPath, clipOp = ClipOp.Intersect) {
                                        this@drawWithContent.drawContent()
                                    }
                                }
                        ) {
                            tabs.forEachIndexed { index, tab ->
                                LiquidBottomTab(modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = tab.filledIcon,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .graphicsLayer {
                                                val p = collapseProgress().coerceIn(0f, 1f)
                                                if (index == 0) {
                                                    translationX = homeShiftXPx * p
                                                    translationY = iconRecenterYPx * (p / 0.45f).coerceIn(0f, 1f)
                                                } else {
                                                    alpha = (1f - p / 0.45f).coerceIn(0f, 1f)
                                                }
                                            }
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.graphicsLayer {
                                            val p = collapseProgress().coerceIn(0f, 1f)
                                            alpha = (1f - p / 0.30f).coerceIn(0f, 1f)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // 4) Specular glass rim + Fresnel highlights rendered unclipped around the lifted capsule
                    Spacer(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { clip = false }
                            .drawBehind {
                                val p = collapseProgress().coerceIn(0f, 1f)
                                val capsuleAlpha = (1f - p / 0.30f).coerceIn(0f, 1f)
                                if (capsuleAlpha <= 0.005f) return@drawBehind
                                val posVal = if (enableSlidingCapsule) position.value else safeSelectedIndex.toFloat()
                                val pressVal = if (enableSlidingCapsule && p <= 0.01f) press.value else 0f
                                val jellyVal = if (enableSlidingCapsule && p <= 0.01f) jelly.value else 0f
                                writeCapsuleMetricsFromJelly(
                                    out = drawCache.metrics,
                                    positionTab = posVal,
                                    trackHeightPx = size.height,
                                    tabWidthPx = tabWidthPx,
                                    restInsetPx = restInsetPx,
                                    pressValue = pressVal,
                                    jellyValue = jellyVal
                                )
                                drawLiquidGlassCapsuleRim(
                                    cache = drawCache,
                                    m = drawCache.metrics,
                                    pressProgress = pressVal,
                                    alpha = capsuleAlpha,
                                    tokens = tokens,
                                    innerShadowMaxPx = innerShadowMaxPx,
                                    outerShadowMaxPx = outerShadowMaxPx
                                )
                            }
                    )
                }
            }

            // Separate Circular Search Button anchored to the right edge of the shrinking nav capsule
            if (hasSearch) {
                val searchShape = remember { CircleShape }
                val searchInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(DockMetrics.SearchButtonSize)
                        .minimumInteractiveComponentSize()
                        .testTag("bottom_search_button")
                        .graphicsLayer {
                            val p = collapseProgress().coerceIn(0f, 1f)
                            val t = (p / 0.45f).coerceIn(0f, 1f)
                            translationX = -p * shrinkDeltaPx
                            val s = 1f - 0.25f * t
                            scaleX = s
                            scaleY = s
                            alpha = 1f - t
                        }
                        .shadow(
                            elevation = 4.dp,
                            shape = searchShape,
                            ambientColor = drawCache.shadowColor,
                            spotColor = drawCache.shadowColor
                        )
                        .clip(searchShape)
                        .background(tokens.pillBarBackground)
                        .border(1.dp, tokens.pillBarBorder, searchShape)
                        .pointerInput(onSearchClick) {
                            awaitEachGesture {
                                if (collapseProgress() >= 0.45f) return@awaitEachGesture
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var cancelled = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                    if (change == null) {
                                        cancelled = true
                                        break
                                    }
                                    if (!change.pressed) break
                                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                        cancelled = true
                                    }
                                }
                                if (!cancelled && collapseProgress() < 0.45f) {
                                    onSearchClick.invoke()
                                }
                            }
                        }
                        .clickable(
                            interactionSource = searchInteraction,
                            indication = ripple(bounded = true, color = tokens.accent.copy(alpha = 0.25f)),
                            enabled = false,
                            onClick = {}
                        )
                        .semantics {
                            role = Role.Button
                            contentDescription = "Cari file"
                            onClick(label = "Cari file") {
                                if (collapseProgress() < 0.45f) {
                                    onSearchClick.invoke()
                                    true
                                } else false
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = tokens.textPrimary,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }
        }
    }
}
