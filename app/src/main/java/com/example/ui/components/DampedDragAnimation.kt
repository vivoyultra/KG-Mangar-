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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Stable
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Physics-driven, interruptible spring drag controller modeled after Kyant0/AndroidLiquidGlass
 * `DampedDragAnimation` (Apache-2.0).
 *
 * Anti-lag design:
 * - All animated fields are backed by [Animatable]s read ONLY inside `graphicsLayer` or `draw`
 *   lambdas, guaranteeing zero recompositions during drag or spring settle.
 * - Independent spring channels preserve position and velocity across mid-flight interruptions
 *   with zero jumps.
 * - No infinite coroutines or idle frame loops: every launched coroutine exits as soon as its
 *   spring settles.
 */
@Stable
class DampedDragAnimation(
    private val animationScope: CoroutineScope,
    initialValue: Float,
    private val valueRange: ClosedFloatingPointRange<Float>,
    private val visibilityThreshold: Float = 0.001f,
    private val initialScale: Float = 1f,
    private val pressedScale: Float = 1f,
    private val onDragStarted: (positionX: Float) -> Unit = {},
    private val onDragStopped: (targetValue: Float) -> Unit = {},
    private val onDrag: (size: IntSize, dragAmountX: Float) -> Unit = { _, _ -> }
) {
    // Exact user-specified spring constants:
    // - Position & press: damping = 1.0, stiffness = 1000
    // - Width scale (scaleX): damping = 0.6, stiffness = 250
    // - Height scale (scaleY): damping = 0.7, stiffness = 250
    // - Velocity: damping = 0.5, stiffness = 300
    private val valueAnimationSpec = spring(
        dampingRatio = 1.0f,
        stiffness = 1000f,
        visibilityThreshold = visibilityThreshold
    )
    private val pressAnimationSpec = spring(
        dampingRatio = 1.0f,
        stiffness = 1000f,
        visibilityThreshold = 0.001f
    )
    private val scaleXAnimationSpec = spring(
        dampingRatio = 0.6f,
        stiffness = 250f,
        visibilityThreshold = 0.0005f
    )
    private val scaleYAnimationSpec = spring(
        dampingRatio = 0.7f,
        stiffness = 250f,
        visibilityThreshold = 0.0005f
    )
    private val velocityAnimationSpec = spring(
        dampingRatio = 0.5f,
        stiffness = 300f,
        visibilityThreshold = 1f
    )

    private val valueAnimation = Animatable(initialValue, visibilityThreshold)
    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val scaleXAnimation = Animatable(initialScale, 0.0005f)
    private val scaleYAnimation = Animatable(initialScale, 0.0005f)
    private val velocityAnimation = Animatable(0f, 1f)
    private val edgePullAnimation = Animatable(0f, 0.1f)

    private var valueJob: Job? = null
    private var pressJob: Job? = null
    private var scaleXJob: Job? = null
    private var scaleYJob: Job? = null
    private var velocityJob: Job? = null
    private var edgePullJob: Job? = null
    private var idleDecayJob: Job? = null

    private var targetValueInternal: Float = initialValue
    private var lastAppliedTargetScaleX: Float = initialScale
    private var lastAppliedTargetScaleY: Float = initialScale
    private var lastAppliedTargetVelocity: Float = 0f

    /** Current tab-space value (e.g. 0f..3f). Read ONLY inside draw / graphicsLayer. */
    val value: Float
        get() = valueAnimation.value

    /** Current press / lift progress in [0f..1f]. Read ONLY inside draw / graphicsLayer. */
    val pressProgress: Float
        get() = pressProgressAnimation.value

    /** Current horizontal deformation scale in [0.83f..1.25f]. Read ONLY inside draw / graphicsLayer. */
    val scaleX: Float
        get() = scaleXAnimation.value.coerceIn(MIN_SCALE_X, MAX_SCALE_X)

    /** Current vertical deformation scale in [0.80f..1.20f]. Read ONLY inside draw / graphicsLayer. */
    val scaleY: Float
        get() = scaleYAnimation.value.coerceIn(MIN_SCALE_Y, MAX_SCALE_Y)

    /** Smoothed horizontal drag velocity in px/s. Read ONLY inside draw / graphicsLayer. */
    val velocity: Float
        get() = velocityAnimation.value

    /** Rubber-band horizontal offset for the track pill when pulling past ends. */
    val edgePullX: Float
        get() = edgePullAnimation.value

    val targetValue: Float
        get() = targetValueInternal

    val isAnimatingValue: Boolean
        get() = valueJob?.isActive == true

    /**
     * Immediately snaps the indicator to [value] (used during initialization, OFF motion mode,
     * or layout resize when not actively dragging).
     */
    fun snapTo(value: Float) {
        val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
        targetValueInternal = clamped
        valueJob?.cancel()
        valueJob = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            valueAnimation.snapTo(clamped)
        }
    }

    /**
     * Interruptibly updates position during 1:1 finger dragging with zero perceptible lag.
     */
    fun updateValue(value: Float) {
        val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
        targetValueInternal = clamped
        valueJob?.cancel()
        valueJob = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            valueAnimation.snapTo(clamped)
        }
    }

    /**
     * Updates edge rubber-band offset 1:1 during overscroll drag.
     */
    fun updateEdgePull(pullPx: Float) {
        edgePullJob?.cancel()
        edgePullJob = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            edgePullAnimation.snapTo(pullPx)
        }
    }

    /**
     * Updates horizontal velocity and drives the directional squash-and-stretch springs:
     * - Dragging LEFT (velocity < 0): wider & flatter (scaleX -> 1.25f, scaleY -> 0.80f).
     * - Dragging RIGHT (velocity > 0): slimmer & taller (scaleX -> 0.83f, scaleY -> 1.20f).
     * - Stopped (velocity == 0): relaxes smoothly back to (1.0f, 1.0f).
     */
    fun updateVelocity(
        velocityPxPerSec: Float,
        referenceSpeedPx: Float,
        animateScale: Boolean = true
    ) {
        val clampedVel = velocityPxPerSec.coerceIn(-MAX_VELOCITY_PX, MAX_VELOCITY_PX)
        if (abs(clampedVel - lastAppliedTargetVelocity) > 8f || (clampedVel == 0f && lastAppliedTargetVelocity != 0f)) {
            lastAppliedTargetVelocity = clampedVel
            velocityJob?.cancel()
            velocityJob = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                velocityAnimation.animateTo(
                    targetValue = clampedVel,
                    animationSpec = velocityAnimationSpec,
                    initialVelocity = velocityAnimation.velocity
                )
            }
        }

        if (animateScale) {
            val safeRef = referenceSpeedPx.coerceAtLeast(180f)
            val norm = clampedVel / safeRef
            // Smooth saturating response: (-1f..1f) without harsh clipping
            val curved = norm / (1f + abs(norm))

            val targetX: Float
            val targetY: Float
            if (curved < 0f) {
                // Drag LEFT => wider (up to 1.25x) and flatter (down to 0.80x)
                val f = (-curved).coerceIn(0f, 1f)
                targetX = (1f + (MAX_SCALE_X - 1f) * f).coerceIn(MIN_SCALE_X, MAX_SCALE_X)
                targetY = (1f - (1f - MIN_SCALE_Y) * f).coerceIn(MIN_SCALE_Y, MAX_SCALE_Y)
            } else if (curved > 0f) {
                // Drag RIGHT => slimmer (down to 0.83x) and taller (up to 1.20x)
                val f = curved.coerceIn(0f, 1f)
                targetX = (1f - (1f - MIN_SCALE_X) * f).coerceIn(MIN_SCALE_X, MAX_SCALE_X)
                targetY = (1f + (MAX_SCALE_Y - 1f) * f).coerceIn(MIN_SCALE_Y, MAX_SCALE_Y)
            } else {
                targetX = initialScale
                targetY = initialScale
            }
            animateScaleTargets(targetX, targetY)
        }

        // Schedule a finite idle decay so holding the finger still relaxes the capsule back to normal
        idleDecayJob?.cancel()
        if (abs(clampedVel) > 12f) {
            idleDecayJob = animationScope.launch {
                delay(IDLE_DECAY_DELAY_MS)
                relaxDeformation()
            }
        }
    }

    /**
     * Smoothly relaxes velocity and scaleX/scaleY back to neutral resting shape (1f, 1f).
     */
    fun relaxDeformation() {
        idleDecayJob?.cancel()
        if (lastAppliedTargetVelocity != 0f || abs(velocityAnimation.value) > 1f) {
            lastAppliedTargetVelocity = 0f
            velocityJob?.cancel()
            velocityJob = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                velocityAnimation.animateTo(
                    targetValue = 0f,
                    animationSpec = velocityAnimationSpec,
                    initialVelocity = velocityAnimation.velocity
                )
            }
        }
        animateScaleTargets(initialScale, initialScale)
    }

    private fun animateScaleTargets(targetX: Float, targetY: Float) {
        val clampedX = targetX.coerceIn(MIN_SCALE_X, MAX_SCALE_X)
        val clampedY = targetY.coerceIn(MIN_SCALE_Y, MAX_SCALE_Y)
        if (abs(clampedX - lastAppliedTargetScaleX) > 0.004f ||
            (clampedX == initialScale && lastAppliedTargetScaleX != initialScale)
        ) {
            lastAppliedTargetScaleX = clampedX
            scaleXJob?.cancel()
            scaleXJob = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                scaleXAnimation.animateTo(
                    targetValue = clampedX,
                    animationSpec = scaleXAnimationSpec,
                    initialVelocity = scaleXAnimation.velocity
                )
            }
        }
        if (abs(clampedY - lastAppliedTargetScaleY) > 0.004f ||
            (clampedY == initialScale && lastAppliedTargetScaleY != initialScale)
        ) {
            lastAppliedTargetScaleY = clampedY
            scaleYJob?.cancel()
            scaleYJob = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                scaleYAnimation.animateTo(
                    targetValue = clampedY,
                    animationSpec = scaleYAnimationSpec,
                    initialVelocity = scaleYAnimation.velocity
                )
            }
        }
    }

    /**
     * Springs pressProgress to 1.0 (lifted liquid lens) using damping = 1.0 / stiffness = 1000.
     */
    fun press() {
        pressJob?.cancel()
        pressJob = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            pressProgressAnimation.animateTo(
                targetValue = 1f,
                animationSpec = pressAnimationSpec,
                initialVelocity = pressProgressAnimation.velocity
            )
        }
    }

    /**
     * Interruptibly animates position to [value] (preserving current velocity).
     * When [tabStepVelocityPxPerSec] is supplied, also applies the directional squash-and-stretch
     * deformation during tap transitions (left = wider-flatter, right = slimmer-taller).
     */
    fun animateToValue(
        value: Float,
        initialValueVelocity: Float = valueAnimation.velocity,
        deformationVelocityPxPerSec: Float? = null,
        referenceSpeedPx: Float = 900f
    ) {
        val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
        targetValueInternal = clamped
        valueJob?.cancel()
        valueJob = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            valueAnimation.animateTo(
                targetValue = clamped,
                animationSpec = valueAnimationSpec,
                initialVelocity = initialValueVelocity
            )
        }

        if (deformationVelocityPxPerSec != null && abs(deformationVelocityPxPerSec) > 15f) {
            updateVelocity(
                velocityPxPerSec = deformationVelocityPxPerSec,
                referenceSpeedPx = referenceSpeedPx,
                animateScale = true
            )
        }
    }

    /**
     * Springs pressProgress back to 0.0, edge pull back to 0.0, and relaxes shape back to normal.
     * When [preserveDeformationImpulse] is true, the finite idle-decay job scheduled by
     * [updateVelocity] smoothly relaxes velocity and scaleX/scaleY right after the impulse peak.
     */
    fun release(preserveDeformationImpulse: Boolean = false) {
        pressJob?.cancel()
        pressJob = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            pressProgressAnimation.animateTo(
                targetValue = 0f,
                animationSpec = pressAnimationSpec,
                initialVelocity = pressProgressAnimation.velocity
            )
        }
        edgePullJob?.cancel()
        edgePullJob = animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            edgePullAnimation.animateTo(
                targetValue = 0f,
                animationSpec = valueAnimationSpec,
                initialVelocity = edgePullAnimation.velocity
            )
        }
        if (!preserveDeformationImpulse) {
            relaxDeformation()
        }
    }

    /**
     * Immediately resets all animation channels to resting state (e.g., on scroll collapse or OFF motion).
     */
    fun snapAllToRest(restValue: Float = targetValueInternal) {
        val clamped = restValue.coerceIn(valueRange.start, valueRange.endInclusive)
        targetValueInternal = clamped
        lastAppliedTargetVelocity = 0f
        lastAppliedTargetScaleX = initialScale
        lastAppliedTargetScaleY = initialScale
        idleDecayJob?.cancel()
        valueJob?.cancel()
        pressJob?.cancel()
        scaleXJob?.cancel()
        scaleYJob?.cancel()
        velocityJob?.cancel()
        edgePullJob?.cancel()
        animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            valueAnimation.snapTo(clamped)
            pressProgressAnimation.snapTo(0f)
            scaleXAnimation.snapTo(initialScale)
            scaleYAnimation.snapTo(initialScale)
            velocityAnimation.snapTo(0f)
            edgePullAnimation.snapTo(0f)
        }
    }

    fun handleDragStart(positionX: Float) {
        onDragStarted(positionX)
    }

    fun handleDragDelta(size: IntSize, dragAmountX: Float) {
        onDrag(size, dragAmountX)
    }

    fun handleDragStop(targetIndex: Int) {
        onDragStopped(targetIndex.toFloat())
    }

    fun resolveNearestIndex(value: Float = valueAnimation.value, maxIndex: Int): Int {
        return value.roundToInt().coerceIn(0, maxIndex)
    }

    companion object {
        const val MIN_SCALE_X = 0.83f
        const val MAX_SCALE_X = 1.25f
        const val MIN_SCALE_Y = 0.80f
        const val MAX_SCALE_Y = 1.20f
        private const val MAX_VELOCITY_PX = 4200f
        private const val IDLE_DECAY_DELAY_MS = 90L

        /**
         * Default spring used for gentle settling when motion requires non-bouncy damping.
         */
        val DefaultSettlingSpring = spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 1000f
        )
    }
}
