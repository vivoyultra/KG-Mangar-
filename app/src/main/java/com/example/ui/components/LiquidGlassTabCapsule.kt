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
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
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
 * Pre-allocated reusable brushes, strokes, and geometry helpers for the crystal-clear
 * Liquid Glass capsule with prismatic rainbow chromatic rim.
 *
 * - Zero permanent white fill, zero white glow blobs, zero thick white border, zero blur.
 * - All brushes are pre-allocated once in unit space or cached to guarantee zero per-frame allocations.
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
    val rimOuterPath = Path()
    val rimInnerPath = Path()

    val trackBorderStroke = Stroke(width = trackBorderPx)
    val innerRimStroke = Stroke(width = innerRimPx)
    val shadowColor = if (isDark) Color(0x38000000) else Color(0x220E1B3A)
    val trackBrightenBase = Color.White

    // Seamless 360° unit-space prismatic rainbow gradient for the chromatic glass rim
    val rainbowSweepUnitBrush: Brush = Brush.sweepGradient(
        colorStops = arrayOf(
            0.00f to Color(0xFF00E5FF), // Cyan
            0.14f to Color(0xFF4F8BFF), // Azure blue
            0.29f to Color(0xFFA855F7), // Violet
            0.44f to Color(0xFFFF4DA6), // Rose magenta
            0.58f to Color(0xFFFF8C42), // Coral amber
            0.72f to Color(0xFFFFE066), // Warm gold
            0.86f to Color(0xFF34D399), // Mint emerald
            1.00f to Color(0xFF00E5FF)  // Wrap to cyan
        ),
        center = Offset(0.5f, 0.5f)
    )

    // Subtle unit-space inner shadow gradients (top, bottom, left, right) scaled strictly by press.value
    val innerShadowTopBrush: Brush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to Color.Black.copy(alpha = 0.22f),
            0.30f to Color.Black.copy(alpha = 0.06f),
            0.52f to Color.Transparent
        ),
        startY = 0f,
        endY = 1f
    )

    val innerShadowBottomBrush: Brush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.48f to Color.Transparent,
            0.72f to Color.Black.copy(alpha = 0.05f),
            1.00f to Color.Black.copy(alpha = 0.18f)
        ),
        startY = 0f,
        endY = 1f
    )

    val innerShadowLeftBrush: Brush = Brush.horizontalGradient(
        colorStops = arrayOf(
            0.00f to Color.Black.copy(alpha = 0.14f),
            0.22f to Color.Transparent
        ),
        startX = 0f,
        endX = 1f
    )

    val innerShadowRightBrush: Brush = Brush.horizontalGradient(
        colorStops = arrayOf(
            0.78f to Color.Transparent,
            1.00f to Color.Black.copy(alpha = 0.14f)
        ),
        startX = 0f,
        endX = 1f
    )

    // Crisp chromatic dispersion accents (cyan + warm magenta) on opposite lens edges when lifted
    val chromaticOuterWarmColor: Color = Color(0xFFFF4DA6)
    val chromaticInnerCoolColor: Color = Color(0xFF00E5FF)
    val restTintColor: Color = Color.White.copy(alpha = 0.10f)
    val pressedTintColor: Color = Color.Black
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

internal fun writeCapsulePath(path: Path, m: CapsuleMetrics, insetPx: Float = 0f) {
    path.reset()
    val l = m.left + insetPx
    val t = m.top + insetPx
    val r = (m.right - insetPx).coerceAtLeast(l + 1f)
    val b = (m.bottom - insetPx).coerceAtLeast(t + 1f)
    val cr = ((b - t) * 0.5f).coerceAtLeast(1f)
    path.addRoundRect(
        RoundRect(
            rect = Rect(l, t, r, b),
            cornerRadius = CornerRadius(cr, cr)
        )
    )
}

/**
 * Draws the crystal-clear capsule surface matching:
 * ```kotlin
 * val p = press.value
 * drawRect(Color.White.copy(alpha = 0.1f), alpha = 1f - p)
 * drawRect(Color.Black.copy(alpha = 0.03f * p))
 * ```
 * Zero permanent white fill, zero white glow, zero blur.
 */
internal fun DrawScope.drawCapsuleFillLocal(
    cache: LiquidGlassDrawCache,
    pressProgress: Float,
    alpha: Float
) {
    if (alpha <= 0.005f) return
    val corner = CornerRadius(size.height * 0.5f, size.height * 0.5f)
    val p = pressProgress.coerceIn(0f, 1f)

    val restFactor = (1f - p) * alpha
    if (restFactor > 0.005f) {
        drawRoundRect(
            color = cache.restTintColor,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = corner,
            alpha = restFactor
        )
    }

    val pressedTintAlpha = 0.03f * p * alpha
    if (pressedTintAlpha > 0.001f) {
        drawRoundRect(
            color = cache.pressedTintColor.copy(alpha = pressedTintAlpha),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = corner
        )
    }
}

/**
 * Draws:
 * 1. Outer drop shadow strictly outside the capsule, alpha = press.value (zero at rest).
 * 2. Inner shadow strictly inside the capsule, radius = 8.dp * press.value, alpha = press.value (zero at rest).
 * 3. Uniform-thickness prismatic rainbow chromatic rim around the capsule (subtle hairline at rest,
 *    vivid chromatic aberration edge when pressed). Zero thick white border, zero white glow.
 */
internal fun DrawScope.drawLiquidGlassCapsuleRim(
    cache: LiquidGlassDrawCache,
    m: CapsuleMetrics,
    pressProgress: Float,
    alpha: Float,
    @Suppress("UNUSED_PARAMETER") tokens: GlassTokens,
    innerShadowMaxPx: Float = 8f * density,
    outerShadowMaxPx: Float = 6f * density
) {
    if (alpha <= 0.005f) return
    val p = pressProgress.coerceIn(0f, 1f)

    writeCapsulePath(cache.rimOuterPath, m, insetPx = 0f)

    // 1) Outer shadow strictly OUTSIDE the capsule, scaled by press.value (0 at rest -> no dark box!)
    if (p > 0.01f) {
        val shadowAlpha = p * alpha
        clipPath(path = cache.rimOuterPath, clipOp = ClipOp.Difference) {
            val spreadOuter = outerShadowMaxPx * p
            val spreadMid = spreadOuter * 0.55f
            val spreadTight = spreadOuter * 0.25f
            val yShift = 2.dp.toPx() * p

            drawRoundRect(
                color = Color.Black.copy(alpha = 0.06f * shadowAlpha),
                topLeft = Offset(m.left - spreadOuter, m.top - spreadOuter + yShift),
                size = Size(m.width + spreadOuter * 2f, m.height + spreadOuter * 2f),
                cornerRadius = CornerRadius(m.cornerRadius + spreadOuter, m.cornerRadius + spreadOuter)
            )
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.09f * shadowAlpha),
                topLeft = Offset(m.left - spreadMid, m.top - spreadMid + yShift * 0.7f),
                size = Size(m.width + spreadMid * 2f, m.height + spreadMid * 2f),
                cornerRadius = CornerRadius(m.cornerRadius + spreadMid, m.cornerRadius + spreadMid)
            )
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.11f * shadowAlpha),
                topLeft = Offset(m.left - spreadTight, m.top - spreadTight + yShift * 0.4f),
                size = Size(m.width + spreadTight * 2f, m.height + spreadTight * 2f),
                cornerRadius = CornerRadius(m.cornerRadius + spreadTight, m.cornerRadius + spreadTight)
            )
        }
    }

    // 2) Inner shadow strictly INSIDE the capsule (radius = 8.dp * p, alpha = p)
    if (p > 0.01f) {
        val innerRadius = (innerShadowMaxPx * p).coerceAtLeast(1f)
        val bandScale = (innerRadius / (m.height * 0.5f).coerceAtLeast(1f)).coerceIn(0.08f, 1f)
        val inAlpha = p * alpha * (0.45f + 0.55f * bandScale)

        clipPath(path = cache.rimOuterPath, clipOp = ClipOp.Intersect) {
            withTransform({
                translate(left = m.left, top = m.top)
                scale(scaleX = m.width, scaleY = m.height, pivot = Offset.Zero)
            }) {
                drawRect(brush = cache.innerShadowTopBrush, topLeft = Offset.Zero, size = Size(1f, 1f), alpha = inAlpha)
                drawRect(brush = cache.innerShadowBottomBrush, topLeft = Offset.Zero, size = Size(1f, 1f), alpha = inAlpha)
                drawRect(brush = cache.innerShadowLeftBrush, topLeft = Offset.Zero, size = Size(1f, 1f), alpha = inAlpha)
                drawRect(brush = cache.innerShadowRightBrush, topLeft = Offset.Zero, size = Size(1f, 1f), alpha = inAlpha)
            }
        }
    }

    // 3) Crisp pixel-uniform rainbow chromatic rim (subtle hairline at rest, vibrant prismatic edge when pressed)
    val rimThicknessPx = cache.restBorderPx + (cache.liftedBorderPx - cache.restBorderPx) * p
    val rimAlpha = (0.42f + 0.58f * p) * alpha
    writeCapsulePath(cache.rimInnerPath, m, insetPx = rimThicknessPx)

    clipPath(path = cache.rimOuterPath, clipOp = ClipOp.Intersect) {
        clipPath(path = cache.rimInnerPath, clipOp = ClipOp.Difference) {
            withTransform({
                translate(left = m.left, top = m.top)
                scale(scaleX = m.width, scaleY = m.height, pivot = Offset.Zero)
            }) {
                drawRect(
                    brush = cache.rainbowSweepUnitBrush,
                    topLeft = Offset.Zero,
                    size = Size(1f, 1f),
                    alpha = rimAlpha
                )
            }
        }
    }

    // Delicate chromatic dispersion split on the outer/inner bevel when lifted (Highlight.Default * press.value)
    if (p > 0.04f) {
        val fringeAlpha = 0.52f * p * alpha
        val fringePx = cache.innerRimPx
        val halfFringe = fringePx * 0.5f

        // Outer rose-magenta dispersion thread shifted +0.6px
        val outShift = 0.6f * density * p
        drawRoundRect(
            color = cache.chromaticOuterWarmColor.copy(alpha = fringeAlpha),
            topLeft = Offset(m.left - outShift + halfFringe, m.top + halfFringe),
            size = Size((m.width - fringePx).coerceAtLeast(1f), (m.height - fringePx).coerceAtLeast(1f)),
            cornerRadius = CornerRadius((m.cornerRadius - halfFringe).coerceAtLeast(1f), (m.cornerRadius - halfFringe).coerceAtLeast(1f)),
            style = cache.innerRimStroke
        )

        // Inner cyan dispersion thread shifted -0.6px
        drawRoundRect(
            color = cache.chromaticInnerCoolColor.copy(alpha = fringeAlpha),
            topLeft = Offset(m.left + outShift + halfFringe, m.top + halfFringe),
            size = Size((m.width - fringePx).coerceAtLeast(1f), (m.height - fringePx).coerceAtLeast(1f)),
            cornerRadius = CornerRadius((m.cornerRadius - halfFringe).coerceAtLeast(1f), (m.cornerRadius - halfFringe).coerceAtLeast(1f)),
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
        float bw = max(bezelWidth, 1.0);
        float edge = clamp((d + bw) / bw, 0.0, 1.0);
        float bend = edge * edge * strength;
        float len = max(length(rel), 1.0);
        float2 dir = rel / len;

        // Chromatic aberration RGB lens dispersion along the rounded capsule rim
        half4 sampleR = content.eval(coord - dir * (bend * 1.24));
        half4 sampleG = content.eval(coord - dir * bend);
        half4 sampleB = content.eval(coord - dir * (bend * 0.76));
        half a = max(sampleG.a, max(sampleR.a, sampleB.a));
        return half4(min(sampleR.r, a), min(sampleG.g, a), min(sampleB.b, a), a);
    }
"""

/**
 * Optical lens effect holder:
 * - Android 13+ (API 33+): AGSL lens refraction (`10.dp * p` height, `14.dp * p` amount) with
 *   real RGB chromatic aberration compiled ONCE and reused. Zero blur.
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
    private var lastHeight = Float.NaN
    private var lastAmount = Float.NaN

    fun build(
        metrics: CapsuleMetrics,
        pressProgress: Float,
        refractionHeightPx: Float,
        refractionAmountPx: Float
    ): androidx.compose.ui.graphics.RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        if (pressProgress <= 0.02f) return null
        val runtimeShader = shader as? RuntimeShader ?: return null

        val cx = metrics.centerX
        val cy = metrics.centerY
        val hw = metrics.width * 0.5f
        val hh = metrics.height * 0.5f
        val hPx = (refractionHeightPx * pressProgress).coerceAtLeast(1f)
        val aPx = refractionAmountPx * pressProgress

        if (cachedEffect != null &&
            abs(cx - lastCx) < 0.25f &&
            abs(cy - lastCy) < 0.25f &&
            abs(hw - lastHalfW) < 0.25f &&
            abs(hh - lastHalfH) < 0.25f &&
            abs(hPx - lastHeight) < 0.15f &&
            abs(aPx - lastAmount) < 0.15f
        ) {
            return cachedEffect
        }

        val created = runCatching {
            runtimeShader.setFloatUniform("center", cx, cy)
            runtimeShader.setFloatUniform("halfSize", hw, hh)
            runtimeShader.setFloatUniform("cornerRadius", metrics.cornerRadius)
            runtimeShader.setFloatUniform("strength", aPx)
            runtimeShader.setFloatUniform("bezelWidth", hPx)
            AndroidRenderEffect.createRuntimeShaderEffect(runtimeShader, "content").asComposeRenderEffect()
        }.getOrNull()

        if (created != null) {
            cachedEffect = created
            lastCx = cx
            lastCy = cy
            lastHalfW = hw
            lastHalfH = hh
            lastHeight = hPx
            lastAmount = aPx
        }
        return created
    }
}

@Composable
internal fun rememberCapsuleRefractionEffect(): CapsuleRefractionEffect =
    remember { CapsuleRefractionEffect() }
