package com.example.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.CubicBezierEasing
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
import com.example.ui.theme.GlassTokens

internal val CapsuleEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

internal data class CapsuleMetrics(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val width: Float,
    val height: Float,
    val centerX: Float,
    val centerY: Float,
    val cornerRadius: Float
)

/**
 * Computes capsule bounds in track-local pixel coordinates from a single lift progress [0..1]
 * and exact finger-tracked center X. At lift = 1.0, capsule scales to 1.37x so it protrudes
 * smoothly above and below the floating navigation bar.
 */
internal fun computeCapsuleMetrics(
    centerX: Float,
    trackHeightPx: Float,
    tabWidthPx: Float,
    restInsetPx: Float,
    lift: Float
): CapsuleMetrics {
    val clampedLift = lift.coerceIn(0f, 1f)
    val restWidth = (tabWidthPx - restInsetPx).coerceAtLeast(1f)
    val scale = 1f + 0.37f * clampedLift
    val width = restWidth * scale
    val height = trackHeightPx * scale
    val centerY = trackHeightPx / 2f
    val left = centerX - width / 2f
    val top = centerY - height / 2f
    return CapsuleMetrics(
        left = left,
        top = top,
        right = left + width,
        bottom = top + height,
        width = width,
        height = height,
        centerX = centerX,
        centerY = centerY,
        cornerRadius = height / 2f
    )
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
 * Draws the translucent capsule body behind the active icon/label layer.
 * Transitions seamlessly from a dim resting oval to a clearer lifted liquid-glass lens.
 */
internal fun DrawScope.drawLiquidGlassCapsuleFill(
    m: CapsuleMetrics,
    lift: Float,
    alpha: Float,
    tokens: GlassTokens,
    shadowColor: Color
) {
    if (alpha <= 0.005f) return
    val corner = CornerRadius(m.cornerRadius, m.cornerRadius)
    val topLeft = Offset(m.left, m.top)
    val rectSize = Size(m.width, m.height)

    // Subtle lift shadow so the floating glass capsule detaches cleanly from the bar
    if (lift > 0.02f) {
        val shadowLift = 4f * lift
        drawRoundRect(
            color = shadowColor.copy(alpha = shadowColor.alpha * (0.55f * lift) * alpha),
            topLeft = Offset(m.left, m.top + shadowLift),
            size = rectSize,
            cornerRadius = corner
        )
    }

    // Resting dim translucent pill fill fading into a clearer crystal glass tint when lifted
    val restAlpha = (1f - lift).coerceIn(0f, 1f) * alpha
    if (restAlpha > 0.01f) {
        val restBase = if (tokens.isDark) {
            Color(0xFF8FA4CC).copy(alpha = 0.24f * restAlpha)
        } else {
            Color(0xFFFFFFFF).copy(alpha = 0.30f * restAlpha)
        }
        drawRoundRect(
            color = restBase,
            topLeft = topLeft,
            size = rectSize,
            cornerRadius = corner
        )
    }

    val liftedAlpha = lift.coerceIn(0f, 1f) * alpha
    if (liftedAlpha > 0.01f) {
        val glassBrush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = (if (tokens.isDark) 0.14f else 0.26f) * liftedAlpha),
                0.28f to Color.White.copy(alpha = (if (tokens.isDark) 0.03f else 0.08f) * liftedAlpha),
                0.72f to Color.White.copy(alpha = (if (tokens.isDark) 0.02f else 0.05f) * liftedAlpha),
                1.0f to Color.White.copy(alpha = (if (tokens.isDark) 0.10f else 0.20f) * liftedAlpha)
            ),
            startY = m.top,
            endY = m.bottom
        )
        drawRoundRect(
            brush = glassBrush,
            topLeft = topLeft,
            size = rectSize,
            cornerRadius = corner
        )
    }
}

/**
 * Draws the crisp specular rim, inner Fresnel bevel, and subtle edge refraction sheen
 * on top of the active layer so the capsule reads like lifted liquid glass on all APIs.
 */
internal fun DrawScope.drawLiquidGlassCapsuleRim(
    m: CapsuleMetrics,
    lift: Float,
    alpha: Float,
    tokens: GlassTokens,
    restBorderPx: Float,
    liftedBorderPx: Float,
    innerRimPx: Float,
    innerRimInsetPx: Float
) {
    if (alpha <= 0.005f) return

    // Soft side meniscus refraction highlight along the curved left & right caps when lifted
    if (lift > 0.04f) {
        val edgeAlpha = lift * alpha
        val capR = m.height * 0.42f
        val leftGlow = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.20f * edgeAlpha),
                0.55f to Color.White.copy(alpha = 0.05f * edgeAlpha),
                1.0f to Color.Transparent
            ),
            center = Offset(m.left + capR * 0.28f, m.centerY),
            radius = capR
        )
        val rightGlow = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.20f * edgeAlpha),
                0.55f to Color.White.copy(alpha = 0.05f * edgeAlpha),
                1.0f to Color.Transparent
            ),
            center = Offset(m.right - capR * 0.28f, m.centerY),
            radius = capR
        )
        val corner = CornerRadius(m.cornerRadius, m.cornerRadius)
        drawRoundRect(
            brush = leftGlow,
            topLeft = Offset(m.left, m.top),
            size = Size(m.width, m.height),
            cornerRadius = corner
        )
        drawRoundRect(
            brush = rightGlow,
            topLeft = Offset(m.left, m.top),
            size = Size(m.width, m.height),
            cornerRadius = corner
        )
    }

    // Subtle dark hairline outside the bright glass edge in light mode for crisp separation
    if (!tokens.isDark && lift > 0.04f) {
        val hairlineStroke = Stroke(width = innerRimPx)
        drawRoundRect(
            color = Color(0xFF1A2B52).copy(alpha = 0.14f * lift * alpha),
            topLeft = Offset(m.left, m.top),
            size = Size(m.width, m.height),
            cornerRadius = CornerRadius(m.cornerRadius, m.cornerRadius),
            style = hairlineStroke
        )
    }

    // Primary specular glass border (dimmer at rest, bright crisp rim when lifted)
    val strokeWidth = restBorderPx + (liftedBorderPx - restBorderPx) * lift
    val topAlpha = (if (tokens.isDark) 0.42f + 0.56f * lift else 0.72f + 0.28f * lift) * alpha
    val midAlpha = (if (tokens.isDark) 0.12f + 0.26f * lift else 0.25f + 0.28f * lift) * alpha
    val bottomAlpha = (if (tokens.isDark) 0.30f + 0.58f * lift else 0.55f + 0.42f * lift) * alpha
    val borderBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to Color.White.copy(alpha = topAlpha),
            0.48f to Color.White.copy(alpha = midAlpha),
            1.0f to Color.White.copy(alpha = bottomAlpha)
        ),
        startY = m.top,
        endY = m.bottom
    )
    val halfStroke = strokeWidth / 2f
    val borderCorner = (m.cornerRadius - halfStroke).coerceAtLeast(1f)
    drawRoundRect(
        brush = borderBrush,
        topLeft = Offset(m.left + halfStroke, m.top + halfStroke),
        size = Size((m.width - strokeWidth).coerceAtLeast(1f), (m.height - strokeWidth).coerceAtLeast(1f)),
        cornerRadius = CornerRadius(borderCorner, borderCorner),
        style = Stroke(width = strokeWidth)
    )

    // Secondary inner Fresnel highlight ring when lifted
    if (lift > 0.05f) {
        val inset = innerRimInsetPx
        val inW = (m.width - inset * 2f).coerceAtLeast(1f)
        val inH = (m.height - inset * 2f).coerceAtLeast(1f)
        val innerBrush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.52f * lift * alpha),
                0.35f to Color.Transparent,
                0.65f to Color.Transparent,
                1.0f to Color.White.copy(alpha = 0.32f * lift * alpha)
            ),
            startY = m.top + inset,
            endY = m.bottom - inset
        )
        drawRoundRect(
            brush = innerBrush,
            topLeft = Offset(m.left + inset, m.top + inset),
            size = Size(inW, inH),
            cornerRadius = CornerRadius((inH / 2f).coerceAtLeast(1f), (inH / 2f).coerceAtLeast(1f)),
            style = Stroke(width = innerRimPx)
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
 * Optional API 33+ AGSL edge-refraction effect holder. Safely falls back to null on older
 * devices or if shader compilation fails, leaving the bright specular glass rim active.
 */
internal class CapsuleRefractionEffect {
    private val shader: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching { RuntimeShader(LIQUID_CAPSULE_REFRACTION_AGSL) }.getOrNull()
    } else {
        null
    }

    fun build(
        metrics: CapsuleMetrics,
        lift: Float,
        maxStrengthPx: Float
    ): androidx.compose.ui.graphics.RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        if (lift <= 0.06f) return null
        val runtimeShader = shader as? RuntimeShader ?: return null
        return runCatching {
            runtimeShader.setFloatUniform("center", metrics.centerX, metrics.centerY)
            runtimeShader.setFloatUniform("halfSize", metrics.width / 2f, metrics.height / 2f)
            runtimeShader.setFloatUniform("cornerRadius", metrics.cornerRadius)
            runtimeShader.setFloatUniform("strength", maxStrengthPx * lift)
            runtimeShader.setFloatUniform("bezelWidth", (metrics.height * 0.30f).coerceAtLeast(10f))
            RenderEffect.createRuntimeShaderEffect(runtimeShader, "content").asComposeRenderEffect()
        }.getOrNull()
    }
}

@Composable
internal fun rememberCapsuleRefractionEffect(): CapsuleRefractionEffect =
    remember { CapsuleRefractionEffect() }
