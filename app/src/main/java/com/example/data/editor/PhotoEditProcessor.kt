package com.example.data.editor

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.example.data.model.FileEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class ExternalEditorApp(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: Drawable?
)

object PhotoEditProcessor {

    suspend fun loadPreviewBitmap(
        context: Context,
        entry: FileEntry,
        maxDim: Int = 1440
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            decodeSampledBitmap(context, entry, maxDim)
                ?: error("Gagal memuat gambar untuk diedit")
        }
    }

    suspend fun saveEditedImage(
        context: Context,
        entry: FileEntry,
        state: PhotoEditState,
        outputDir: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val source = decodeSampledBitmap(context, entry, maxDim = 2048)
                ?: error("Gagal membaca gambar asli")
            val edited = applyFullEdits(source, state)
            try {
                if (!outputDir.exists()) outputDir.mkdirs()
                val base = "${entry.name.substringBeforeLast('.')}_edit"
                val outFile = uniqueFile(outputDir, "$base.jpg")
                FileOutputStream(outFile).use { fos ->
                    edited.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                }
                outFile
            } finally {
                if (edited !== source) edited.recycle()
                source.recycle()
            }
        }
    }

    fun applyFullEdits(source: Bitmap, state: PhotoEditState): Bitmap {
        // 1. Rotate 90° steps + Flip H/V
        val baseMatrix = Matrix().apply {
            val sx = if (state.flipHorizontal) -1f else 1f
            val sy = if (state.flipVertical) -1f else 1f
            if (sx != 1f || sy != 1f) {
                postScale(sx, sy, source.width / 2f, source.height / 2f)
            }
            if (state.quarterTurns % 4 != 0) {
                postRotate((state.quarterTurns % 4) * 90f)
            }
        }
        var current = Bitmap.createBitmap(source, 0, 0, source.width, source.height, baseMatrix, true)

        // 2. Straighten rotation with auto-zoom so no black corners leak
        if (abs(state.straightenDegrees) > 0.05f) {
            val w = current.width.toFloat()
            val h = current.height.toFloat()
            val zoom = computeStraightenZoomScale(state.straightenDegrees, w, h)
            val straightened = Bitmap.createBitmap(current.width, current.height, Bitmap.Config.ARGB_8888)
            val sc = Canvas(straightened)
            sc.translate(w / 2f, h / 2f)
            sc.scale(zoom, zoom)
            sc.rotate(state.straightenDegrees)
            sc.drawBitmap(current, -w / 2f, -h / 2f, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            if (current !== source) current.recycle()
            current = straightened
        }

        // 3. Perspective keystone warp via Matrix.setPolyToPoly
        if (abs(state.perspectiveX) > 0.2f || abs(state.perspectiveY) > 0.2f) {
            val w = current.width.toFloat()
            val h = current.height.toFloat()
            val dx = (state.perspectiveX / 100f) * w * 0.35f
            val dy = (state.perspectiveY / 100f) * h * 0.35f
            val srcPoly = floatArrayOf(0f, 0f, w, 0f, w, h, 0f, h)
            val dstPoly = floatArrayOf(
                dx.coerceAtLeast(0f), dy.coerceAtLeast(0f),
                w - (-dx).coerceAtLeast(0f), dy.coerceAtLeast(0f),
                w - dx.coerceAtLeast(0f), h - (-dy).coerceAtLeast(0f),
                (-dx).coerceAtLeast(0f), h - dy.coerceAtLeast(0f)
            )
            val perspMatrix = Matrix().apply { setPolyToPoly(srcPoly, 0, dstPoly, 0, 4) }
            val warped = Bitmap.createBitmap(current.width, current.height, Bitmap.Config.ARGB_8888)
            val wc = Canvas(warped)
            wc.drawColor(Color.BLACK)
            wc.drawBitmap(current, perspMatrix, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            if (current !== source) current.recycle()
            current = warped
        }

        // 4. Apply normalized crop rect
        if (!state.cropRect.isFull) {
            val cw = current.width
            val ch = current.height
            val left = (state.cropRect.left * cw).roundToInt().coerceIn(0, cw - 1)
            val top = (state.cropRect.top * ch).roundToInt().coerceIn(0, ch - 1)
            val right = (state.cropRect.right * cw).roundToInt().coerceIn(left + 1, cw)
            val bottom = (state.cropRect.bottom * ch).roundToInt().coerceIn(top + 1, ch)
            val cropped = Bitmap.createBitmap(current, left, top, right - left, bottom - top)
            if (current !== source) current.recycle()
            current = cropped
        }

        // 5. Render ColorMatrix onto mutable ARGB_8888 canvas
        val out = Bitmap.createBitmap(current.width, current.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val colorPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(state.buildColorMatrix())
        }
        canvas.drawBitmap(current, 0f, 0f, colorPaint)
        if (current !== source) current.recycle()

        val w = out.width
        val h = out.height

        // 6. Denoise (mild fast box blur blend)
        val denoise = state.getAction(ActionTool.DENOISE) / 100f
        if (denoise > 0.02f) {
            val blurred = fastDownscaleBlur(out, scaleFactor = 0.35f)
            val p = Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = (denoise * 150f).roundToInt().coerceIn(0, 180) }
            canvas.drawBitmap(blurred, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), p)
            blurred.recycle()
        }

        // 7. Portrait Blur (radial depth-of-field blur keeping center sharp)
        val portraitBlur = state.getAction(ActionTool.PORTRAIT_BLUR) / 100f
        if (portraitBlur > 0.02f) {
            val blurred = fastDownscaleBlur(out, scaleFactor = (0.28f - portraitBlur * 0.16f).coerceIn(0.08f, 0.25f))
            val blurLayer = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val bc = Canvas(blurLayer)
            bc.drawBitmap(blurred, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
            blurred.recycle()
            val eraseCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
                shader = RadialGradient(
                    w / 2f, h * 0.48f, min(w, h) * 0.48f,
                    intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT),
                    floatArrayOf(0f, 0.46f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            bc.drawRect(0f, 0f, w.toFloat(), h.toFloat(), eraseCenter)
            canvas.drawBitmap(
                blurLayer,
                0f,
                0f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    alpha = (portraitBlur * 255f).roundToInt().coerceIn(0, 255)
                }
            )
            blurLayer.recycle()
        }

        // 8. Sharpen + Pop clarity (3x3 unsharp kernel applied on reasonable bitmap sizes)
        val sharpenAmount = (state.getAction(ActionTool.SHARPEN) / 100f) + (state.getAction(ActionTool.POP) / 100f) * 0.35f
        if (sharpenAmount > 0.02f && w * h <= 2048 * 2048) {
            applyUnsharpMask(out, sharpenAmount.coerceIn(0f, 1.35f))
        }

        // 9. Portrait Light (subtle radial fill in center)
        val portraitLight = state.getAdjust(AdjustTool.PORTRAIT_LIGHT) / 100f
        if (portraitLight > 0.01f) {
            val lightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w / 2f, h * 0.42f, max(w, h) * 0.52f,
                    intArrayOf(
                        Color.argb((portraitLight * 85f).roundToInt().coerceIn(0, 95), 255, 248, 236),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), lightPaint)
        }

        // 10. Sky style gradient tint (upper sky-weighted mood wash)
        val skyColor = state.skyPreset.topColor
        if (skyColor != null && state.skyPreset.intensity > 0f) {
            val c = skyColor.toArgb()
            val alphaTop = (state.skyPreset.intensity * 255f).roundToInt().coerceIn(0, 140)
            val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, h * 0.65f,
                    Color.argb(alphaTop, Color.red(c), Color.green(c), Color.blue(c)),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h * 0.65f, skyPaint)
        }

        // 11. Vignette
        val vignette = state.getAdjust(AdjustTool.VIGNETTE) / 100f
        if (vignette > 0.01f) {
            val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w / 2f, h / 2f, max(w, h) * 0.68f,
                    intArrayOf(
                        Color.TRANSPARENT,
                        Color.argb((vignette * 195f).roundToInt().coerceIn(0, 210), 0, 0, 0)
                    ),
                    floatArrayOf(0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), vigPaint)
        }

        // 12. Markup blur/mosaic strokes first (privacy pixelation masked strictly under brush path)
        val mosaicStrokes = state.strokes.filter { it.tool == MarkupTool.BLUR_MOSAIC && it.points.isNotEmpty() }
        if (mosaicStrokes.isNotEmpty()) {
            val blockScale = (0.045f).coerceIn(0.02f, 0.08f)
            val tinyW = (w * blockScale).roundToInt().coerceAtLeast(12)
            val tinyH = (h * blockScale).roundToInt().coerceAtLeast(12)
            val tiny = Bitmap.createScaledBitmap(out, tinyW, tinyH, false)
            val mosaicFull = Bitmap.createScaledBitmap(tiny, w, h, false)
            tiny.recycle()

            val maskLayer = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val mc = Canvas(maskLayer)
            mc.drawBitmap(mosaicFull, 0f, 0f, null)
            mosaicFull.recycle()

            val strokeMask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val smc = Canvas(strokeMask)
            mosaicStrokes.forEach { stroke ->
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    style = Paint.Style.STROKE
                    strokeWidth = (stroke.widthFraction * min(w, h)).coerceAtLeast(14f)
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                smc.drawPath(buildNormalizedPath(stroke, w.toFloat(), h.toFloat()), p)
            }
            mc.drawBitmap(
                strokeMask,
                0f,
                0f,
                Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
            )
            strokeMask.recycle()
            canvas.drawBitmap(maskLayer, 0f, 0f, null)
            maskLayer.recycle()
        }

        // 13. Markup Pen & Highlighter strokes
        state.strokes.forEach { stroke ->
            if (stroke.tool == MarkupTool.PEN || stroke.tool == MarkupTool.HIGHLIGHTER) {
                if (stroke.points.isEmpty()) return@forEach
                val baseColor = stroke.colorArgb
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (stroke.tool == MarkupTool.HIGHLIGHTER) {
                        Color.argb(115, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
                    } else {
                        baseColor
                    }
                    style = Paint.Style.STROKE
                    strokeWidth = (stroke.widthFraction * min(w, h)).coerceAtLeast(3f)
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                canvas.drawPath(buildNormalizedPath(stroke, w.toFloat(), h.toFloat()), paint)
            }
        }

        // 14. Markup Text items
        state.textItems.forEach { item ->
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = item.colorArgb
                textSize = (min(w, h) * 0.068f * item.scale).coerceAtLeast(22f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                setShadowLayer(6f, 0f, 2f, Color.argb(180, 0, 0, 0))
            }
            val tx = item.xFraction * w
            val ty = item.yFraction * h - ((textPaint.descent() + textPaint.ascent()) / 2f)
            canvas.drawText(item.text, tx, ty, textPaint)
        }

        return out
    }

    private fun buildNormalizedPath(stroke: MarkupStroke, width: Float, height: Float): Path {
        val path = Path()
        val pts = stroke.points
        if (pts.isEmpty()) return path
        val first = pts.first()
        path.moveTo(first.x * width, first.y * height)
        if (pts.size == 1) {
            path.lineTo(first.x * width + 0.5f, first.y * height + 0.5f)
        } else {
            for (i in 1 until pts.size) {
                val prev = pts[i - 1]
                val curr = pts[i]
                val midX = (prev.x + curr.x) * 0.5f * width
                val midY = (prev.y + curr.y) * 0.5f * height
                path.quadTo(prev.x * width, prev.y * height, midX, midY)
            }
            val last = pts.last()
            path.lineTo(last.x * width, last.y * height)
        }
        return path
    }

    private fun fastDownscaleBlur(src: Bitmap, scaleFactor: Float): Bitmap {
        val sw = (src.width * scaleFactor).roundToInt().coerceAtLeast(16)
        val sh = (src.height * scaleFactor).roundToInt().coerceAtLeast(16)
        return Bitmap.createScaledBitmap(src, sw, sh, true)
    }

    private fun applyUnsharpMask(bitmap: Bitmap, amount: Float) {
        val w = bitmap.width
        val h = bitmap.height
        val blurredSmall = fastDownscaleBlur(bitmap, 0.5f)
        val blurred = Bitmap.createScaledBitmap(blurredSmall, w, h, true)
        blurredSmall.recycle()

        val origPixels = IntArray(w * h)
        val blurPixels = IntArray(w * h)
        bitmap.getPixels(origPixels, 0, w, 0, 0, w, h)
        blurred.getPixels(blurPixels, 0, w, 0, 0, w, h)
        blurred.recycle()

        val strength = amount * 1.15f
        for (i in origPixels.indices) {
            val op = origPixels[i]
            val bp = blurPixels[i]
            val a = (op ushr 24) and 0xFF
            val r = (((op ushr 16) and 0xFF) + (((op ushr 16) and 0xFF) - ((bp ushr 16) and 0xFF)) * strength).roundToInt().coerceIn(0, 255)
            val g = (((op ushr 8) and 0xFF) + (((op ushr 8) and 0xFF) - ((bp ushr 8) and 0xFF)) * strength).roundToInt().coerceIn(0, 255)
            val b = ((op and 0xFF) + ((op and 0xFF) - (bp and 0xFF)) * strength).roundToInt().coerceIn(0, 255)
            origPixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
        bitmap.setPixels(origPixels, 0, w, 0, 0, w, h)
    }

    fun queryExternalImageEditors(context: Context): List<ExternalEditorApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_EDIT).apply {
            type = "image/*"
        }
        val resolveInfos = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
        }.getOrDefault(emptyList())

        val seen = HashSet<String>()
        return resolveInfos.mapNotNull { ri ->
            val ai = ri.activityInfo ?: return@mapNotNull null
            if (ai.packageName == context.packageName) return@mapNotNull null
            val key = "${ai.packageName}/${ai.name}"
            if (!seen.add(key)) return@mapNotNull null
            val label = runCatching { ri.loadLabel(pm).toString() }.getOrDefault(ai.packageName)
            val icon = runCatching { ri.loadIcon(pm) }.getOrNull()
            ExternalEditorApp(
                packageName = ai.packageName,
                activityName = ai.name,
                label = label.ifBlank { ai.packageName },
                icon = icon
            )
        }.sortedBy { it.label.lowercase() }
    }

    fun launchExternalEditorApp(context: Context, entry: FileEntry, app: ExternalEditorApp): Boolean {
        return runCatching {
            val uri: Uri = if (entry.path.startsWith("content://")) {
                Uri.parse(entry.path)
            } else {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    File(entry.path)
                )
            }
            val intent = Intent(Intent.ACTION_EDIT).apply {
                setDataAndType(uri, entry.mimeType.ifBlank { "image/*" })
                setClassName(app.packageName, app.activityName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun decodeSampledBitmap(context: Context, entry: FileEntry, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream(context, entry).use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val largest = max(bounds.outWidth, bounds.outHeight)
        while (largest / sample > maxDim) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return openStream(context, entry).use { BitmapFactory.decodeStream(it, null, opts) }
    }

    private fun openStream(context: Context, entry: FileEntry) =
        if (entry.path.startsWith("content://") || entry.path.startsWith("file://")) {
            context.contentResolver.openInputStream(Uri.parse(entry.path))
                ?: error("Tidak dapat membuka file")
        } else {
            File(entry.path).inputStream()
        }

    private fun uniqueFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val stem = fileName.substringBeforeLast('.')
        val ext = fileName.substringAfterLast('.', "")
        var idx = 1
        while (candidate.exists()) {
            val next = if (ext.isNotEmpty()) "${stem}_$idx.$ext" else "${stem}_$idx"
            candidate = File(dir, next)
            idx++
        }
        return candidate
    }
}
