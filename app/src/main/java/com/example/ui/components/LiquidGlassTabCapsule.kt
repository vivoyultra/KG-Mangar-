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

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.ui.theme.GlassTokens
import kotlin.math.abs

/**
 * Mutable, reusable capsule geometry container to eliminate per-frame allocations
 * during high-frequency scrubbing and spring settling.
 */
internal class CapsuleMetrics {
    var left: Float = 0f
    var top: Float = 0f
    var right: Float = 0f
    var bottom: Float = 0f
    var width: Float = 1f
    var height: Float = 1f
    var centerX: Float = 0f
    var centerY: Float = 0f
    var cornerRadius: Float = 1f
}

/**
 * Pre-allocated reusable brushes, strokes, and geometry helpers for the Liquid Glass bar & capsule.
 * Note: NO unclipped RenderEffect blur is applied to the track pill so there is never a dark
 * blurred rectangular box behind the navigation bar.
 */
internal class LiquidGlassDrawCache(
    val isDark: Boolean,
    val restBorderPx: Float,
    val liftedBorderPx: Float,
    val innerRimPx: Float,
    val innerRimInsetPx: Float,
    val trackBorderPx: Float
) {
    val metrics = CapsuleMetrics()
    val baseClipPath = Path()
    val activeClipPath = Path()

    val restFillColor: Color = if (isDark) {
        Color(0x3D8FA4CC)
    } else {
        Color(0x4DFFFFFF)
    }

    private var cachedTop: Float = Float.NaN
    private var cachedBottom: Float = Float.NaN
    private var cachedLiftedFillBrush: Brush? = null
    private var cachedRimRestBrush: Brush? = null
    private var cachedRimLiftedBrush: Brush? = null
    private var cachedInnerFresnelBrush: Brush? = null
    private var cachedInsetTop: Float = Float.NaN
    private var cachedInsetBottom: Float = Float.NaN

    // Unit-space radial highlights used strictly on filled roundRect (no Stroke distortion)
    val leftMeniscusBrush: Brush = Brush.radialGradient(
        colorStops = arrayOf(
            0.0f to Color.White.copy(alpha = 0.22f),
            0.55f to Color.White.copy(alpha = 0.06f),
            1.0f to Color.Transparent
        ),
        center = Offset(0.14f, 0.5f),
        radius = 0.42f
    )

    val rightMeniscusBrush: Brush = Brush.radialGradient(
        colorStops = arrayOf(
            0.0f to Color.White.copy(alpha = 0.22f),
            0.55f to Color.White.copy(alpha = 0.06f),
            1.0f to Color.Transparent
        ),
        center = Offset(0.86f, 0.5f),
        radius = 0.42f
    )

    val restBorderStroke = Stroke(width = restBorderPx)
    val liftedBorderStroke = Stroke(width = liftedBorderPx)
    val innerRimStroke = Stroke(width = innerRimPx)
    val trackBorderStroke = Stroke(width = trackBorderPx)
    val hairlineColor = Color(0x241A2B52)
    val shadowColor = if (isDark) Color(0x30000000) else Color(0x1C0E1B3A)
    val trackBrightenBase = Color.White

    private fun ensureVerticalBrushes(top: Float, bottom: Float) {
        if (cachedLiftedFillBrush != null &&
            abs(top - cachedTop) < 1.5f &&
            abs(bottom - cachedBottom) < 1.5f
        ) {
            return
        }
        cachedTop = top
        cachedBottom = bottom
        cachedLiftedFillBrush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = if (isDark) 0.16f else 0.28f),
                0.28f to Color.White.copy(alpha = if (isDark) 0.04f else 0.09f),
                0.72f to Color.White.copy(alpha = if (isDark) 0.02f else 0.05f),
                1.0f to Color.White.copy(alpha = if (isDark) 0.12f else 0.22f)
            ),
            startY = top,
            endY = bottom
        )
        cachedRimRestBrush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = if (isDark) 0.44f else 0.72f),
                0.48f to Color.White.copy(alpha = if (isDark) 0.14f else 0.26f),
                1.0f to Color.White.copy(alpha = if (isDark) 0.30f else 0.56f)
            ),
            startY = top,
            endY = bottom
        )
        cachedRimLiftedBrush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = if (isDark) 0.96f else 1.0f),
                0.48f to Color.White.copy(alpha = if (isDark) 0.38f else 0.54f),
                1.0f to Color.White.copy(alpha = if (isDark) 0.88f else 0.96f)
            ),
            startY = top,
            endY = bottom
        )
    }

    fun liftedFillBrush(top: Float, bottom: Float): Brush {
        ensureVerticalBrushes(top, bottom)
        return cachedLiftedFillBrush!!
    }

    fun rimRestBrush(top: Float, bottom: Float): Brush {
        ensureVerticalBrushes(top, bottom)
        return cachedRimRestBrush!!
    }

    fun rimLiftedBrush(top: Float, bottom: Float): Brush {
        ensureVerticalBrushes(top, bottom)
        return cachedRimLiftedBrush!!
    }

    fun innerFresnelBrush(top: Float, bottom: Float): Brush {
        if (cachedInnerFresnelBrush == null ||
            abs(top - cachedInsetTop) >= 1.5f ||
            abs(bottom - cachedInsetBottom) >= 1.5f
        ) {
            cachedInsetTop = top
            cachedInsetBottom = bottom
            cachedInnerFresnelBrush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = 0.52f),
                    0.35f to Color.Transparent,
                    0.65f to Color.Transparent,
                    1.0f to Color.White.copy(alpha = 0.34f)
                ),
                startY = top,
                endY = bottom
            )
        }
        return cachedInnerFresnelBrush!!
    }
}

@Composable
internal fun rememberLiquidGlassDrawCache(
    isDark: Boolean,
    restBorderPx: Float,
    liftedBorderPx: Float,
    innerRimPx: Float,
    innerRimInsetPx: Float,
    trackBorderPx: Float
): LiquidGlassDrawCache = remember(isDark, restBorderPx, liftedBorderPx, innerRimPx, innerRimInsetPx, trackBorderPx) {
    LiquidGlassDrawCache(
        isDark = isDark,
        restBorderPx = restBorderPx,
        liftedBorderPx = liftedBorderPx,
        innerRimPx = innerRimPx,
        innerRimInsetPx = innerRimInsetPx,
        trackBorderPx = trackBorderPx
    )
}

/**
 * Updates [out] in place with the exact transformed capsule bounds matching:
 *   val lift = lerp(1f, 78f / 56f, press.value)
 *   translationX = position.value * tabWidthPx
 *   scaleX = lift * (1f - jelly.value)
 *   scaleY = lift * (1f + jelly.value)
 *
 * No extra lift multipliers or old deformation scales are applied.
 */
internal fun writeCapsuleMetricsFromJelly(
    out: CapsuleMetrics,
    positionTab: Float,
    trackHeightPx: Float,
    tabWidthPx: Float,
    restInsetPx: Float,
    pressValue: Float,
    jellyValue: Float
) {
    val restWidth = (tabWidthPx - restInsetPx).coerceAtLeast(1f)
    val lift = 1f + (78f / 56f - 1f) * pressValue.coerceIn(0f, 1f)
    val sx = (lift * (1f - jellyValue)).coerceAtLeast(0.1f)
    val sy = (lift * (1f + jellyValue)).coerceAtLeast(0.1f)

    val centerX = tabWidthPx * 0.5f + positionTab * tabWidthPx
    val centerY = trackHeightPx * 0.5f
    val width = (restWidth * sx).coerceAtLeast(1f)
    val height = (trackHeightPx * sy).coerceAtLeast(1f)
    val left = centerX - width * 0.5f
    val top = centerY - height * 0.5f

    out.left = left
    out.top = top
    out.right = left + width
    out.bottom = top + height
    out.width = width
    out.height = height
    out.centerX = centerX
    out.centerY = centerY
    out.cornerRadius = height * 0.5f
}

internal fun writeCapsulePath(path: Path, m: CapsuleMetrics) {
    path.reset()
    path.addRoundRect(
        RoundRect(
            rect = Rect(m.left, m.top, m.right, m.bottom),
            cornerRadius = CornerRadius(m.cornerRadius, m.cornerRadius)
        )
    )
}

/**
 * Draws the translucent capsule body inside its own graphicsLayer-transformed bounds
 * (no internal scaling or translation — all motion comes from the capsule's graphicsLayer).
 */
internal fun DrawScope.drawCapsuleFillLocal(
    cache: LiquidGlassDrawCache,
    pressProgress: Float,
    alpha: Float
) {
    if (alpha <= 0.005f) return
    val corner = CornerRadius(size.height * 0.5f, size.height * 0.5f)
    val lift = pressProgress.coerceIn(0f, 1f)

    val restAlpha = (1f - lift).coerceIn(0f, 1f) * alpha
    if (restAlpha > 0.01f) {
        drawRoundRect(
            color = cache.restFillColor.copy(alpha = cache.restFillColor.alpha * restAlpha),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = corner
        )
    }

    val liftedAlpha = lift * alpha
    if (liftedAlpha > 0.01f) {
        drawRoundRect(
            brush = cache.liftedFillBrush(0f, size.height),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = corner,
            alpha = liftedAlpha
        )
    }
}

/**
 * Draws the crisp specular rim, inner Fresnel bevel, and subtle edge meniscus highlights
 * on top of the active white layer with pixel-accurate uniform strokes.
 */
internal fun DrawScope.drawLiquidGlassCapsuleRim(
    cache: LiquidGlassDrawCache,
    m: CapsuleMetrics,
    pressProgress: Float,
    alpha: Float,
    tokens: GlassTokens
) {
    if (alpha <= 0.005f) return
    val lift = pressProgress.coerceIn(0f, 1f)

    if (lift > 0.04f) {
        val edgeAlpha = lift * alpha
        val crx = (m.cornerRadius / m.width.coerceAtLeast(1f)).coerceAtMost(0.5f)
        withTransform({
            translate(left = m.left, top = m.top)
            scale(scaleX = m.width, scaleY = m.height, pivot = Offset.Zero)
        }) {
            val unitCorner = CornerRadius(crx, 0.5f)
            drawRoundRect(
                brush = cache.leftMeniscusBrush,
                topLeft = Offset.Zero,
                size = Size(1f, 1f),
                cornerRadius = unitCorner,
                alpha = edgeAlpha
            )
            drawRoundRect(
                brush = cache.rightMeniscusBrush,
                topLeft = Offset.Zero,
                size = Size(1f, 1f),
                cornerRadius = unitCorner,
                alpha = edgeAlpha
            )
        }
    }

    if (!tokens.isDark && lift > 0.04f) {
        drawRoundRect(
            color = cache.hairlineColor.copy(alpha = cache.hairlineColor.alpha * lift * alpha),
            topLeft = Offset(m.left, m.top),
            size = Size(m.width, m.height),
            cornerRadius = CornerRadius(m.cornerRadius, m.cornerRadius),
            style = cache.innerRimStroke
        )
    }

    val restStrokeAlpha = (1f - lift * 0.65f).coerceIn(0f, 1f) * alpha
    if (restStrokeAlpha > 0.01f) {
        val halfRest = cache.restBorderPx * 0.5f
        val drawW = (m.width - cache.restBorderPx).coerceAtLeast(1f)
        val drawH = (m.height - cache.restBorderPx).coerceAtLeast(1f)
        val cr = (m.cornerRadius - halfRest).coerceAtLeast(1f)
        drawRoundRect(
            brush = cache.rimRestBrush(m.top, m.bottom),
            topLeft = Offset(m.left + halfRest, m.top + halfRest),
            size = Size(drawW, drawH),
            cornerRadius = CornerRadius(cr, cr),
            alpha = restStrokeAlpha,
            style = cache.restBorderStroke
        )
    }

    val liftedStrokeAlpha = lift * alpha
    if (liftedStrokeAlpha > 0.01f) {
        val halfLift = cache.liftedBorderPx * 0.5f
        val drawW = (m.width - cache.liftedBorderPx).coerceAtLeast(1f)
        val drawH = (m.height - cache.liftedBorderPx).coerceAtLeast(1f)
        val cr = (m.cornerRadius - halfLift).coerceAtLeast(1f)
        drawRoundRect(
            brush = cache.rimLiftedBrush(m.top, m.bottom),
            topLeft = Offset(m.left + halfLift, m.top + halfLift),
            size = Size(drawW, drawH),
            cornerRadius = CornerRadius(cr, cr),
            alpha = liftedStrokeAlpha,
            style = cache.liftedBorderStroke
        )
    }

    if (lift > 0.05f) {
        val inset = cache.innerRimInsetPx
        val inTop = m.top + inset
        val inBottom = m.bottom - inset
        val inW = (m.width - inset * 2f).coerceAtLeast(1f)
        val inH = (m.height - inset * 2f).coerceAtLeast(1f)
        val inCr = (inH * 0.5f).coerceAtLeast(1f)
        drawRoundRect(
            brush = cache.innerFresnelBrush(inTop, inBottom),
            topLeft = Offset(m.left + inset, inTop),
            size = Size(inW, inH),
            cornerRadius = CornerRadius(inCr, inCr),
            alpha = lift * alpha,
            style = cache.innerRimStroke
        )
    }
}

private const val LIQUID_CAPSULE_REFRACTION_AGSL = """
    uniform shader content;
    uniform float2 center;
    uniform float2 halfSize;
    uniform float cornerRadius;
    uniform float strength;
    uniform float bezelWidth;

    float sdRoundBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + float2(r);
        return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
    }

    half4 main(float2 coord) {
        float2 rel = coord - center;
        float d = sdRoundBox(rel, halfSize, cornerRadius);
        if (d > 2.0) {
            return half4(0.0);
        }
        float edge = clamp((d + bezelWidth) / max(bezelWidth, 1.0), 0.0, 1.0);
        float bend = edge * edge * strength;
        float len = max(length(rel), 1.0);
        float2 dir = rel / len;
        return content.eval(coord - dir * bend);
    }
"""

/**
 * Optical lens effect holder:
 * - Android 13+ (API 33+): AGSL edge refraction compiled ONCE and reused.
 * - Below Android 13 (API < 33): ALWAYS returns null (no refraction, zero shader allocation).
 */
internal class CapsuleRefractionEffect {
    private val shader: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching { RuntimeShader(LIQUID_CAPSULE_REFRACTION_AGSL) }.getOrNull()
    } else {
        null
    }

    private var cachedEffect: androidx.compose.ui.graphics.RenderEffect? = null
    private var lastCx = Float.NaN
    private var lastCy = Float.NaN
    private var lastHalfW = Float.NaN
    private var lastHalfH = Float.NaN
    private var lastStrength = Float.NaN

    fun build(
        metrics: CapsuleMetrics,
        pressProgress: Float,
        maxStrengthPx: Float,
        enableBlur: Boolean
    ): androidx.compose.ui.graphics.RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        if (!enableBlur || pressProgress <= 0.06f) return null
        val runtimeShader = shader as? RuntimeShader ?: return null

        val cx = metrics.centerX
        val cy = metrics.centerY
        val hw = metrics.width * 0.5f
        val hh = metrics.height * 0.5f
        val strength = maxStrengthPx * pressProgress

        if (cachedEffect != null &&
            abs(cx - lastCx) < 0.25f &&
            abs(cy - lastCy) < 0.25f &&
            abs(hw - lastHalfW) < 0.25f &&
            abs(hh - lastHalfH) < 0.25f &&
            abs(strength - lastStrength) < 0.1f
        ) {
            return cachedEffect
        }

        val created = runCatching {
            runtimeShader.setFloatUniform("center", cx, cy)
            runtimeShader.setFloatUniform("halfSize", hw, hh)
            runtimeShader.setFloatUniform("cornerRadius", metrics.cornerRadius)
            runtimeShader.setFloatUniform("strength", strength)
            runtimeShader.setFloatUniform("bezelWidth", (metrics.height * 0.30f).coerceAtLeast(10f))
            AndroidRenderEffect.createRuntimeShaderEffect(runtimeShader, "content").asComposeRenderEffect()
        }.getOrNull()

        if (created != null) {
            cachedEffect = created
            lastCx = cx
            lastCy = cy
            lastHalfW = hw
            lastHalfH = hh
            lastStrength = strength
        }
        return created
    }
}

@Composable
internal fun rememberCapsuleRefractionEffect(): CapsuleRefractionEffect =
    remember { CapsuleRefractionEffect() }
