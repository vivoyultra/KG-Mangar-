package com.example.data.editor

import android.graphics.ColorMatrix
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.sin

enum class PhotoEditorTab(val label: String) {
    AUTO("Otomatis"),
    CROP("Pangkas"),
    ADJUST("Sesuaikan"),
    TOOLS("Tindakan"),
    MARKUP("Markup"),
    FILTER("Filter"),
    MORE("Lainnya")
}

enum class AutoEnhanceMode(val label: String) {
    ORIGINAL("Asli"),
    ENHANCE("Sempurnakan"),
    DYNAMIC("Dinamis"),
    VIVID("Cerah")
}

enum class AspectRatioPreset(val label: String, val ratio: Float?) {
    FREE("Bebas", null),
    ORIGINAL("Asli", -1f),
    SQUARE("Persegi", 1f),
    R_5_4("5:4", 5f / 4f),
    R_4_3("4:3", 4f / 3f),
    R_3_2("3:2", 3f / 2f),
    R_16_9("16:9", 16f / 9f),
    R_4_5("4:5", 4f / 5f),
    R_3_4("3:4", 3f / 4f),
    R_2_3("2:3", 2f / 3f),
    R_9_16("9:16", 9f / 16f)
}

enum class AdjustTool(
    val label: String,
    val minValue: Int = -100,
    val maxValue: Int = 100
) {
    PORTRAIT_LIGHT("Pencahayaan Potret", 0, 100),
    BRIGHTNESS("Kecerahan", -100, 100),
    CONTRAST("Kontras", -100, 100),
    HDR("Rona", 0, 100),
    WHITE_POINT("Titik putih", -100, 100),
    HIGHLIGHTS("Area terang", -100, 100),
    SHADOWS("Bayangan", -100, 100),
    BLACK_POINT("Titik hitam", -100, 100),
    SATURATION("Saturasi", -100, 100),
    WARMTH("Suhu", -100, 100),
    TINT("Tint", -100, 100),
    SKIN_TONE("Warna kulit", -100, 100),
    BLUE_TONE("Rona biru", -100, 100),
    VIGNETTE("Vinyet", 0, 100)
}

enum class ActionTool(val label: String, val minValue: Int = 0, val maxValue: Int = 100) {
    PORTRAIT_BLUR("Potret blur", 0, 100),
    POP("Pop", 0, 100),
    SHARPEN("Pertajam", 0, 100),
    DENOISE("Kurangi derau", 0, 100)
}

enum class MarkupTool(val label: String) {
    PEN("Pena"),
    HIGHLIGHTER("Penyorot"),
    BLUR_MOSAIC("Samar"),
    TEXT("Teks")
}

enum class FilterSubTab(val label: String) {
    FILTERS("Filter"),
    SKY("Gaya langit")
}

enum class FilterPreset(val label: String, val matrixValues: FloatArray?) {
    ORIGINAL("Asli", null),
    VIVID(
        "Vivid",
        floatArrayOf(
            1.16f, -0.06f, -0.04f, 0f, 6f,
            -0.04f, 1.14f, -0.04f, 0f, 6f,
            -0.04f, -0.06f, 1.18f, 0f, 6f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    WEST(
        "Barat",
        floatArrayOf(
            1.14f, 0.04f, -0.04f, 0f, 12f,
            0.02f, 1.02f, -0.02f, 0f, 4f,
            -0.04f, 0f, 0.86f, 0f, -6f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    PALMA(
        "Palma",
        floatArrayOf(
            1.08f, 0.06f, 0f, 0f, 10f,
            0f, 1.12f, 0.02f, 0f, 8f,
            -0.02f, 0.02f, 0.90f, 0f, -4f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    METRO(
        "Metro",
        floatArrayOf(
            0.94f, 0.06f, 0f, 0f, -8f,
            0.02f, 0.96f, 0.04f, 0f, -6f,
            0.02f, 0.06f, 1.08f, 0f, 8f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    EIFFEL(
        "Eiffel",
        floatArrayOf(
            1.04f, 0.02f, 0.02f, 0f, -4f,
            0.02f, 0.98f, 0.02f, 0f, -2f,
            0.02f, 0.02f, 0.94f, 0f, 2f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    BLUSH(
        "Blush",
        floatArrayOf(
            1.10f, 0.04f, 0.04f, 0f, 14f,
            0.02f, 0.98f, 0.02f, 0f, 4f,
            0.04f, 0.02f, 1.04f, 0f, 10f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    MODA(
        "Moda",
        floatArrayOf(
            1.22f, -0.02f, -0.02f, 0f, -18f,
            -0.02f, 1.18f, -0.02f, 0f, -18f,
            -0.02f, -0.02f, 1.24f, 0f, -12f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    REEL(
        "Reel",
        floatArrayOf(
            1.10f, 0.08f, -0.05f, 0f, 10f,
            0.04f, 1.04f, -0.04f, 0f, 6f,
            -0.06f, 0.02f, 0.80f, 0f, -10f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    VOGUE(
        "Vogue",
        floatArrayOf(
            0.40f, 0.50f, 0.14f, 0f, -12f,
            0.36f, 0.54f, 0.14f, 0f, -12f,
            0.34f, 0.50f, 0.20f, 0f, -10f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    BW(
        "Hitam Putih",
        floatArrayOf(
            0.299f, 0.587f, 0.114f, 0f, 0f,
            0.299f, 0.587f, 0.114f, 0f, 0f,
            0.299f, 0.587f, 0.114f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    FILM(
        "Film",
        floatArrayOf(
            0.96f, 0.08f, 0.02f, 0f, 14f,
            0.02f, 0.94f, 0.02f, 0f, 10f,
            -0.02f, 0.04f, 0.88f, 0f, 8f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    WARM(
        "Hangat",
        floatArrayOf(
            1.14f, 0f, 0f, 0f, 12f,
            0f, 1.03f, 0f, 0f, 4f,
            0f, 0f, 0.86f, 0f, -8f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    COOL(
        "Sejuk",
        floatArrayOf(
            0.88f, 0f, 0f, 0f, -6f,
            0f, 1.02f, 0f, 0f, 2f,
            0f, 0f, 1.18f, 0f, 14f,
            0f, 0f, 0f, 1f, 0f
        )
    )
}

enum class SkyPreset(val label: String, val topColor: Color?, val intensity: Float = 0f) {
    ORIGINAL("Asli", null, 0f),
    VIBRANT("Vibrant", Color(0xFF38BDF8), 0.30f),
    LUMINOUS("Bercahaya", Color(0xFFFEF08A), 0.28f),
    EMBER("Ember", Color(0xFFFB923C), 0.36f),
    BLUE("Biru", Color(0xFF2563EB), 0.34f),
    STORM("Badai", Color(0xFF334155), 0.42f),
    AFTERGLOW("Senja", Color(0xFFE879F9), 0.30f)
}

@Immutable
data class CropRectF(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val width: Float get() = (right - left).coerceIn(0.05f, 1f)
    val height: Float get() = (bottom - top).coerceIn(0.05f, 1f)
    val isFull: Boolean get() = left <= 0.002f && top <= 0.002f && right >= 0.998f && bottom >= 0.998f
}

@Immutable
data class MarkupStroke(
    val id: Long,
    val tool: MarkupTool,
    val points: List<Offset>,
    val colorArgb: Int,
    val widthFraction: Float
)

@Immutable
data class MarkupTextItem(
    val id: Long,
    val text: String,
    val xFraction: Float,
    val yFraction: Float,
    val colorArgb: Int,
    val scale: Float = 1f
)

@Immutable
data class PhotoEditState(
    val autoMode: AutoEnhanceMode = AutoEnhanceMode.ORIGINAL,
    val quarterTurns: Int = 0, // 0, 1, 2, 3 (90 deg steps)
    val straightenDegrees: Float = 0f, // -45..45
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val perspectiveX: Float = 0f, // -30..30
    val perspectiveY: Float = 0f, // -30..30
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.FREE,
    val cropRect: CropRectF = CropRectF(),
    val adjustments: Map<AdjustTool, Int> = emptyMap(),
    val actions: Map<ActionTool, Int> = emptyMap(),
    val filter: FilterPreset = FilterPreset.ORIGINAL,
    val filterStrength: Int = 100, // 0..100
    val skyPreset: SkyPreset = SkyPreset.ORIGINAL,
    val strokes: List<MarkupStroke> = emptyList(),
    val textItems: List<MarkupTextItem> = emptyList()
) {
    val totalRotationDegrees: Float get() = (quarterTurns * 90f) + straightenDegrees

    fun getAdjust(tool: AdjustTool): Int = adjustments[tool] ?: 0
    fun getAction(tool: ActionTool): Int = actions[tool] ?: 0

    val isModified: Boolean
        get() = autoMode != AutoEnhanceMode.ORIGINAL ||
            quarterTurns % 4 != 0 ||
            straightenDegrees != 0f ||
            flipHorizontal ||
            flipVertical ||
            perspectiveX != 0f ||
            perspectiveY != 0f ||
            !cropRect.isFull ||
            adjustments.values.any { it != 0 } ||
            actions.values.any { it != 0 } ||
            filter != FilterPreset.ORIGINAL ||
            skyPreset != SkyPreset.ORIGINAL ||
            strokes.isNotEmpty() ||
            textItems.isNotEmpty()

    /**
     * Builds the composite Android ColorMatrix for zero-lag GPU preview & final JPEG export.
     */
    fun buildColorMatrix(): ColorMatrix {
        val result = ColorMatrix()

        // 1. Auto enhance mode baseline
        when (autoMode) {
            AutoEnhanceMode.ORIGINAL -> Unit
            AutoEnhanceMode.ENHANCE -> {
                result.postConcat(contrastBrightnessMatrix(1.10f, 10f))
                result.postConcat(saturationMatrix(1.12f))
            }
            AutoEnhanceMode.DYNAMIC -> {
                result.postConcat(contrastBrightnessMatrix(1.18f, 14f))
                result.postConcat(saturationMatrix(1.26f))
            }
            AutoEnhanceMode.VIVID -> {
                result.postConcat(contrastBrightnessMatrix(1.14f, 8f))
                result.postConcat(saturationMatrix(1.38f))
            }
        }

        // 2. Pop action mild tone punch (combined with spatial unsharp in export)
        val pop = getAction(ActionTool.POP) / 100f
        if (pop > 0f) {
            result.postConcat(contrastBrightnessMatrix(1f + pop * 0.22f, -pop * 4f))
            result.postConcat(saturationMatrix(1f + pop * 0.28f))
        }

        // 3. Adjustment sliders
        val brightness = getAdjust(AdjustTool.BRIGHTNESS) / 100f
        val contrast = getAdjust(AdjustTool.CONTRAST) / 100f
        val hdr = getAdjust(AdjustTool.HDR) / 100f
        val whitePoint = getAdjust(AdjustTool.WHITE_POINT) / 100f
        val highlights = getAdjust(AdjustTool.HIGHLIGHTS) / 100f
        val shadows = getAdjust(AdjustTool.SHADOWS) / 100f
        val blackPoint = getAdjust(AdjustTool.BLACK_POINT) / 100f
        val saturation = getAdjust(AdjustTool.SATURATION) / 100f
        val warmth = getAdjust(AdjustTool.WARMTH) / 100f
        val tint = getAdjust(AdjustTool.TINT) / 100f
        val skinTone = getAdjust(AdjustTool.SKIN_TONE) / 100f
        val blueTone = getAdjust(AdjustTool.BLUE_TONE) / 100f

        val scale = (1f + contrast * 0.55f) *
            (1f + whitePoint * 0.16f) *
            (1f + hdr * 0.10f) *
            (1f - blackPoint * 0.12f)
        val offset = brightness * 70f +
            shadows * 28f +
            highlights * 22f +
            whitePoint * 18f -
            blackPoint * 30f +
            hdr * 8f -
            contrast * 28f

        if (scale != 1f || offset != 0f) {
            result.postConcat(contrastBrightnessMatrix(scale.coerceIn(0.3f, 2.2f), offset))
        }

        if (saturation != 0f || hdr > 0f) {
            val satVal = (1f + saturation * 0.9f + hdr * 0.18f).coerceIn(0f, 2.5f)
            result.postConcat(saturationMatrix(satVal))
        }

        if (warmth != 0f || tint != 0f || skinTone != 0f || blueTone != 0f) {
            val rGain = (1f + warmth * 0.16f + skinTone * 0.12f).coerceIn(0.6f, 1.4f)
            val gGain = (1f - tint * 0.14f + skinTone * 0.04f).coerceIn(0.6f, 1.4f)
            val bGain = (1f - warmth * 0.16f + tint * 0.08f + blueTone * 0.22f).coerceIn(0.6f, 1.4f)
            val rShift = warmth * 14f + skinTone * 10f
            val gShift = -tint * 10f
            val bShift = -warmth * 14f + blueTone * 16f
            result.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        rGain, 0f, 0f, 0f, rShift,
                        0f, gGain, 0f, 0f, gShift,
                        0f, 0f, bGain, 0f, bShift,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        // 4. Filter preset blended by filterStrength
        val presetValues = filter.matrixValues
        if (presetValues != null && filterStrength > 0) {
            val t = (filterStrength / 100f).coerceIn(0f, 1f)
            val identity = ColorMatrix().array
            val blended = FloatArray(20) { i ->
                identity[i] + (presetValues[i] - identity[i]) * t
            }
            result.postConcat(ColorMatrix(blended))
        }

        return result
    }

    private fun contrastBrightnessMatrix(scale: Float, offset: Float): ColorMatrix {
        val shift = (1f - scale) * 128f + offset
        return ColorMatrix(
            floatArrayOf(
                scale, 0f, 0f, 0f, shift,
                0f, scale, 0f, 0f, shift,
                0f, 0f, scale, 0f, shift,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    private fun saturationMatrix(sat: Float): ColorMatrix {
        return ColorMatrix().apply { setSaturation(sat) }
    }
}

val MarkupColorOptions = listOf(
    0xFFFFFFFF.toInt(), // Putih
    0xFF000000.toInt(), // Hitam
    0xFFEF4444.toInt(), // Merah
    0xFFF59E0B.toInt(), // Kuning
    0xFF22C55E.toInt(), // Hijau
    0xFF3B82F6.toInt(), // Biru
    0xFFA855F7.toInt()  // Ungu
)

fun computeStraightenZoomScale(degrees: Float, width: Float, height: Float): Float {
    if (degrees == 0f || width <= 0f || height <= 0f) return 1f
    val rad = Math.toRadians(kotlin.math.abs(degrees).toDouble())
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()
    val sx = (width * cosA + height * sinA) / width
    val sy = (width * sinA + height * cosA) / height
    return maxOf(sx, sy).coerceIn(1f, 2.2f)
}
