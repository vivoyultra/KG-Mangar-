package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import com.example.data.model.FileEntry
import com.example.util.guessMimeType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

@Immutable
data class ArchiveItem(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long
)

@Immutable
data class ArchiveTestResult(
    val isValid: Boolean,
    val entryCount: Int,
    val totalBytes: Long,
    val message: String
)

enum class PhotoEditFilter(val label: String) {
    ORIGINAL("Asli"),
    BW("Hitam Putih"),
    WARM("Hangat"),
    COOL("Sejuk"),
    CONTRAST("Kontras"),
    BRIGHT("Cerah")
}

enum class CropPreset(val label: String, val ratio: Float?) {
    FREE("Asli", null),
    SQUARE("1:1", 1f),
    PORTRAIT_4_5("4:5", 4f / 5f),
    LANDSCAPE_16_9("16:9", 16f / 9f)
}

object MediaAndArchiveEngine {

    fun isArchiveFile(name: String, mimeType: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return lower.endsWith(".zip") ||
            lower.endsWith(".tar") ||
            lower.endsWith(".gz") ||
            lower.endsWith(".tgz") ||
            lower.endsWith(".tar.gz") ||
            mimeType in setOf(
                "application/zip",
                "application/x-zip",
                "application/x-zip-compressed",
                "application/x-tar",
                "application/gzip",
                "application/x-gzip",
                "application/x-gtar",
                "multipart/x-zip"
            )
    }

    fun isApkPackage(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return lower.endsWith(".apk") || lower.endsWith(".xapk") || lower.endsWith(".apks")
    }

    fun isZipContainer(entry: FileEntry): Boolean {
        return isArchiveFile(entry.name, entry.mimeType) || isApkPackage(entry.name)
    }

    fun defaultExtractFolder(entry: FileEntry, primaryRoot: File): File {
        val baseName = entry.name
            .removeSuffix(".tar.gz")
            .removeSuffix(".TAR.GZ")
            .substringBeforeLast('.')
            .ifBlank { "Arsip_KG" }
        val parent = parentExtractFolder(entry, primaryRoot)
        return File(parent, baseName)
    }

    fun parentExtractFolder(entry: FileEntry, primaryRoot: File): File {
        return if (!entry.isSaf && !entry.path.startsWith("content://")) {
            File(entry.path).parentFile?.takeIf { it.exists() && it.canWrite() }
        } else {
            null
        } ?: File(primaryRoot, Environment.DIRECTORY_DOWNLOADS).apply { mkdirs() }
    }

    fun defaultOutputDirFor(entry: FileEntry, primaryRoot: File): File {
        if (!entry.isSaf && !entry.path.startsWith("content://")) {
            val parent = File(entry.path).parentFile
            if (parent != null && parent.exists() && parent.canWrite()) {
                return parent
            }
        }
        return File(primaryRoot, "${Environment.DIRECTORY_DOCUMENTS}/KG Manager").apply { mkdirs() }
    }

    fun resolveExternalUriToEntry(
        context: Context,
        uri: Uri,
        fallbackMime: String? = null
    ): FileEntry {
        var displayName = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "file" } ?: "file"
        var sizeBytes = 0L
        var lastMod = System.currentTimeMillis()
        val mime = fallbackMime?.takeIf { it.isNotBlank() && it != "*/*" }
            ?: runCatching { context.contentResolver.getType(uri) }.getOrNull()
            ?: guessMimeType(displayName)

        if (uri.scheme == "content") {
            runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                        }
                    }
                }
            }
        } else if (uri.scheme == "file" && uri.path != null) {
            val file = File(uri.path!!)
            if (file.exists()) {
                displayName = file.name
                sizeBytes = file.length()
                lastMod = file.lastModified()
                return FileEntry(
                    id = file.absolutePath,
                    name = displayName,
                    path = file.absolutePath,
                    isDirectory = file.isDirectory,
                    sizeBytes = sizeBytes,
                    lastModified = lastMod,
                    mimeType = if (mime == "application/octet-stream") guessMimeType(displayName) else mime,
                    isSaf = false
                )
            }
        }

        val finalMime = if (mime == "application/octet-stream") guessMimeType(displayName) else mime
        return FileEntry(
            id = uri.toString(),
            name = displayName,
            path = uri.toString(),
            isDirectory = false,
            sizeBytes = sizeBytes,
            lastModified = lastMod,
            mimeType = finalMime,
            isSaf = true
        )
    }

    private fun openStream(context: Context, entry: FileEntry): InputStream {
        return if (entry.isSaf || entry.path.startsWith("content://")) {
            context.contentResolver.openInputStream(Uri.parse(entry.path))
                ?: error("Tidak dapat membuka file sumber")
        } else {
            FileInputStream(File(entry.path))
        }
    }

    suspend fun listArchiveEntries(
        context: Context,
        entry: FileEntry
    ): Result<List<ArchiveItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val lower = entry.name.lowercase(Locale.ROOT)
            val items = mutableListOf<ArchiveItem>()
            when {
                lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> {
                    openStream(context, entry).use { raw ->
                        GZIPInputStream(BufferedInputStream(raw)).use { gz ->
                            readTarStream(gz) { header, _ ->
                                items.add(header)
                            }
                        }
                    }
                }
                lower.endsWith(".tar") -> {
                    openStream(context, entry).use { raw ->
                        readTarStream(BufferedInputStream(raw)) { header, _ ->
                            items.add(header)
                        }
                    }
                }
                lower.endsWith(".gz") -> {
                    val innerName = entry.name.substringBeforeLast('.').ifBlank { "file" }
                    items.add(
                        ArchiveItem(
                            path = innerName,
                            name = innerName,
                            isDirectory = false,
                            sizeBytes = entry.sizeBytes,
                            lastModified = entry.lastModified
                        )
                    )
                }
                else -> {
                    // Default: ZIP
                    openStream(context, entry).use { raw ->
                        ZipInputStream(BufferedInputStream(raw)).use { zis ->
                            var ze = zis.nextEntry
                            while (ze != null) {
                                val normalized = ze.name.trimEnd('/')
                                val shortName = normalized.substringAfterLast('/')
                                items.add(
                                    ArchiveItem(
                                        path = ze.name,
                                        name = shortName.ifBlank { ze.name },
                                        isDirectory = ze.isDirectory,
                                        sizeBytes = ze.size.coerceAtLeast(0L),
                                        lastModified = ze.time.coerceAtLeast(0L)
                                    )
                                )
                                zis.closeEntry()
                                ze = zis.nextEntry
                            }
                        }
                    }
                }
            }
            items.sortedWith(compareByDescending<ArchiveItem> { it.isDirectory }.thenBy { it.path.lowercase() })
        }
    }

    suspend fun extractArchive(
        context: Context,
        entry: FileEntry,
        targetDir: File,
        selectedPaths: Set<String>? = null,
        onProgress: (extractedCount: Int, totalLabel: String) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (!targetDir.exists()) targetDir.mkdirs()
            val canonicalTarget = targetDir.canonicalPath + File.separator
            val lower = entry.name.lowercase(Locale.ROOT)
            var count = 0

            when {
                lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> {
                    openStream(context, entry).use { raw ->
                        GZIPInputStream(BufferedInputStream(raw)).use { gz ->
                            readTarStream(gz, readContent = true) { item, bodyStream ->
                                if (selectedPaths == null || item.path in selectedPaths) {
                                    writeSafeEntry(canonicalTarget, targetDir, item.path, item.isDirectory, bodyStream, item.sizeBytes)
                                    count++
                                    onProgress(count, item.name)
                                } else if (!item.isDirectory && item.sizeBytes > 0L) {
                                    skipFully(bodyStream, item.sizeBytes)
                                }
                            }
                        }
                    }
                }
                lower.endsWith(".tar") -> {
                    openStream(context, entry).use { raw ->
                        readTarStream(BufferedInputStream(raw), readContent = true) { item, bodyStream ->
                            if (selectedPaths == null || item.path in selectedPaths) {
                                writeSafeEntry(canonicalTarget, targetDir, item.path, item.isDirectory, bodyStream, item.sizeBytes)
                                count++
                                onProgress(count, item.name)
                            } else if (!item.isDirectory && item.sizeBytes > 0L) {
                                skipFully(bodyStream, item.sizeBytes)
                            }
                        }
                    }
                }
                lower.endsWith(".gz") -> {
                    val innerName = entry.name.substringBeforeLast('.').ifBlank { "extracted_file" }
                    openStream(context, entry).use { raw ->
                        GZIPInputStream(BufferedInputStream(raw)).use { gz ->
                            val outFile = File(targetDir, innerName)
                            if (!outFile.canonicalPath.startsWith(canonicalTarget)) {
                                throw SecurityException("Jalur arsip tidak aman: $innerName")
                            }
                            BufferedOutputStream(FileOutputStream(outFile)).use { bos ->
                                gz.copyTo(bos)
                            }
                            count = 1
                            onProgress(count, innerName)
                        }
                    }
                }
                else -> {
                    openStream(context, entry).use { raw ->
                        ZipInputStream(BufferedInputStream(raw)).use { zis ->
                            var ze = zis.nextEntry
                            while (ze != null) {
                                val shouldExtract = selectedPaths == null || ze.name in selectedPaths
                                if (shouldExtract) {
                                    val outFile = File(targetDir, ze.name)
                                    if (!outFile.canonicalPath.startsWith(canonicalTarget)) {
                                        throw SecurityException("Jalur arsip tidak aman: ${ze.name}")
                                    }
                                    if (ze.isDirectory) {
                                        outFile.mkdirs()
                                    } else {
                                        outFile.parentFile?.mkdirs()
                                        BufferedOutputStream(FileOutputStream(outFile)).use { bos ->
                                            zis.copyTo(bos)
                                        }
                                    }
                                    count++
                                    onProgress(count, ze.name.substringAfterLast('/'))
                                }
                                zis.closeEntry()
                                ze = zis.nextEntry
                            }
                        }
                    }
                }
            }
            targetDir
        }
    }

    suspend fun testArchiveIntegrity(
        context: Context,
        entry: FileEntry
    ): ArchiveTestResult = withContext(Dispatchers.IO) {
        runCatching {
            val lower = entry.name.lowercase(Locale.ROOT)
            var count = 0
            var totalBytes = 0L
            val scratch = ByteArray(16 * 1024)

            when {
                lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> {
                    openStream(context, entry).use { raw ->
                        GZIPInputStream(BufferedInputStream(raw)).use { gz ->
                            readTarStream(gz, readContent = true) { item, bodyStream ->
                                count++
                                if (!item.isDirectory && item.sizeBytes > 0L) {
                                    var rem = item.sizeBytes
                                    while (rem > 0L) {
                                        val n = bodyStream.read(scratch, 0, minOf(scratch.size.toLong(), rem).toInt())
                                        if (n <= 0) error("Isi TAR.GZ terpotong pada '${item.name}'")
                                        rem -= n
                                        totalBytes += n
                                    }
                                }
                            }
                        }
                    }
                }
                lower.endsWith(".tar") -> {
                    openStream(context, entry).use { raw ->
                        readTarStream(BufferedInputStream(raw), readContent = true) { item, bodyStream ->
                            count++
                            if (!item.isDirectory && item.sizeBytes > 0L) {
                                var rem = item.sizeBytes
                                while (rem > 0L) {
                                    val n = bodyStream.read(scratch, 0, minOf(scratch.size.toLong(), rem).toInt())
                                    if (n <= 0) error("Isi TAR terpotong pada '${item.name}'")
                                    rem -= n
                                    totalBytes += n
                                }
                            }
                        }
                    }
                }
                lower.endsWith(".gz") -> {
                    openStream(context, entry).use { raw ->
                        GZIPInputStream(BufferedInputStream(raw)).use { gz ->
                            while (true) {
                                val n = gz.read(scratch)
                                if (n <= 0) break
                                totalBytes += n
                            }
                            count = 1
                        }
                    }
                }
                else -> {
                    // ZIP / APK / XAPK / APKS: reading every entry triggers CRC32 verification automatically
                    openStream(context, entry).use { raw ->
                        ZipInputStream(BufferedInputStream(raw)).use { zis ->
                            var ze = zis.nextEntry
                            while (ze != null) {
                                count++
                                while (true) {
                                    val n = zis.read(scratch)
                                    if (n <= 0) break
                                    totalBytes += n
                                }
                                zis.closeEntry()
                                ze = zis.nextEntry
                            }
                        }
                    }
                }
            }

            if (count == 0) {
                ArchiveTestResult(
                    isValid = false,
                    entryCount = 0,
                    totalBytes = 0L,
                    message = "File tidak berisi data arsip yang valid atau format belum didukung."
                )
            } else {
                ArchiveTestResult(
                    isValid = true,
                    entryCount = count,
                    totalBytes = totalBytes,
                    message = "Tidak ada kesalahan ditemukan. Arsip utuh dan siap digunakan."
                )
            }
        }.getOrElse { err ->
            ArchiveTestResult(
                isValid = false,
                entryCount = 0,
                totalBytes = 0L,
                message = err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Arsip rusak atau format tidak dapat diuji."
            )
        }
    }

    private fun readTarStream(
        input: InputStream,
        readContent: Boolean = false,
        onEntry: (ArchiveItem, InputStream) -> Unit
    ) {
        val header = ByteArray(512)
        while (true) {
            val read = readExactly(input, header, 512)
            if (read < 512) break
            // End of archive indicated by zeroed block
            if (header.all { it.toInt() == 0 }) break

            val rawName = parseTarString(header, 0, 100)
            val prefix = parseTarString(header, 345, 155)
            val fullPath = if (prefix.isNotEmpty()) "$prefix/$rawName" else rawName
            val size = parseTarOctal(header, 124, 12)
            val mtime = parseTarOctal(header, 136, 12) * 1000L
            val typeFlag = header[156].toInt().toChar()
            val isDir = typeFlag == '5' || fullPath.endsWith("/")
            val item = ArchiveItem(
                path = fullPath,
                name = fullPath.trimEnd('/').substringAfterLast('/').ifBlank { fullPath },
                isDirectory = isDir,
                sizeBytes = if (isDir) 0L else size,
                lastModified = mtime
            )
            onEntry(item, input)
            if (!readContent && !isDir && size > 0L) {
                skipFully(input, size)
            }
            // Advance past 512-byte padding boundary
            val remainder = (512L - (size % 512L)) % 512L
            if (!isDir && remainder > 0L) {
                skipFully(input, remainder)
            }
        }
    }

    private fun writeSafeEntry(
        canonicalTarget: String,
        targetDir: File,
        entryPath: String,
        isDirectory: Boolean,
        input: InputStream,
        sizeBytes: Long
    ) {
        val outFile = File(targetDir, entryPath)
        if (!outFile.canonicalPath.startsWith(canonicalTarget)) {
            throw SecurityException("Jalur arsip tidak aman: $entryPath")
        }
        if (isDirectory) {
            outFile.mkdirs()
            return
        }
        outFile.parentFile?.mkdirs()
        BufferedOutputStream(FileOutputStream(outFile)).use { bos ->
            val buffer = ByteArray(8192)
            var remaining = sizeBytes
            while (remaining > 0L) {
                val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                val n = input.read(buffer, 0, toRead)
                if (n <= 0) break
                bos.write(buffer, 0, n)
                remaining -= n
            }
        }
    }

    private fun readExactly(input: InputStream, buffer: ByteArray, length: Int): Int {
        var total = 0
        while (total < length) {
            val n = input.read(buffer, total, length - total)
            if (n <= 0) break
            total += n
        }
        return total
    }

    private fun skipFully(input: InputStream, count: Long) {
        var remaining = count
        val scratch = ByteArray(4096)
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val n = input.read(scratch, 0, minOf(scratch.size.toLong(), remaining).toInt())
                if (n <= 0) break
                remaining -= n
            }
        }
    }

    private fun parseTarString(buf: ByteArray, offset: Int, len: Int): String {
        var end = offset
        val limit = offset + len
        while (end < limit && buf[end].toInt() != 0) end++
        return String(buf, offset, end - offset, Charsets.UTF_8).trim()
    }

    private fun parseTarOctal(buf: ByteArray, offset: Int, len: Int): Long {
        val text = parseTarString(buf, offset, len).trim()
        if (text.isEmpty()) return 0L
        return runCatching { text.toLong(8) }.getOrDefault(0L)
    }

    // ---- Real PDF conversion (Photo or Video Frame) ----

    suspend fun convertImageToPdf(
        context: Context,
        entry: FileEntry,
        outputDir: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeSampledBitmap(context, entry, maxDim = 2048)
                ?: error("Gagal membaca gambar")
            try {
                writeBitmapToPdf(bitmap, entry.name.substringBeforeLast('.'), outputDir)
            } finally {
                bitmap.recycle()
            }
        }
    }

    suspend fun convertVideoFrameToPdf(
        context: Context,
        entry: FileEntry,
        positionMs: Long,
        outputDir: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val frame = extractVideoFrame(context, entry, positionMs)
                ?: error("Gagal mengambil frame dari video")
            try {
                val base = "${entry.name.substringBeforeLast('.')}_frame"
                writeBitmapToPdf(frame, base, outputDir)
            } finally {
                frame.recycle()
            }
        }
    }

    suspend fun saveVideoFramePng(
        context: Context,
        entry: FileEntry,
        positionMs: Long,
        outputDir: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val frame = extractVideoFrame(context, entry, positionMs)
                ?: error("Gagal mengambil frame dari video")
            try {
                if (!outputDir.exists()) outputDir.mkdirs()
                val base = "${entry.name.substringBeforeLast('.')}_frame_${System.currentTimeMillis() % 10000}"
                val outFile = uniqueFile(outputDir, "$base.png")
                FileOutputStream(outFile).use { fos ->
                    frame.compress(Bitmap.CompressFormat.PNG, 95, fos)
                }
                outFile
            } finally {
                frame.recycle()
            }
        }
    }

    private fun extractVideoFrame(context: Context, entry: FileEntry, positionMs: Long): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            val uri = if (entry.path.startsWith("content://") || entry.path.startsWith("file://")) {
                Uri.parse(entry.path)
            } else {
                Uri.fromFile(File(entry.path))
            }
            retriever.setDataSource(context, uri)
            retriever.getFrameAtTime(positionMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun writeBitmapToPdf(bitmap: Bitmap, baseName: String, outputDir: File): File {
        if (!outputDir.exists()) outputDir.mkdirs()
        val outFile = uniqueFile(outputDir, "${baseName.ifBlank { "dokumen" }}.pdf")
        val doc = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, 1).create()
            val page = doc.startPage(pageInfo)
            page.canvas.drawBitmap(bitmap, 0f, 0f, null)
            doc.finishPage(page)
            FileOutputStream(outFile).use { fos ->
                doc.writeTo(fos)
            }
        } finally {
            doc.close()
        }
        return outFile
    }

    // ---- Lightweight Built-In Photo Editor ----

    suspend fun loadEditorPreviewBitmap(
        context: Context,
        entry: FileEntry,
        maxDim: Int = 1440
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            decodeSampledBitmap(context, entry, maxDim)
                ?: error("Gagal memuat gambar untuk diedit")
        }
    }

    fun applyEdits(
        source: Bitmap,
        rotationDegrees: Float,
        flipHorizontal: Boolean,
        cropPreset: CropPreset,
        filter: PhotoEditFilter
    ): Bitmap {
        val matrix = Matrix().apply {
            if (flipHorizontal) postScale(-1f, 1f, source.width / 2f, source.height / 2f)
            if (rotationDegrees != 0f) postRotate(rotationDegrees)
        }
        val transformed = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        val cropped = cropToRatio(transformed, cropPreset.ratio)
        if (cropped !== transformed && transformed !== source) transformed.recycle()

        if (filter == PhotoEditFilter.ORIGINAL) return cropped

        val out = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(colorMatrixFor(filter))
        }
        canvas.drawBitmap(cropped, 0f, 0f, paint)
        if (cropped !== source) cropped.recycle()
        return out
    }

    fun colorMatrixFor(filter: PhotoEditFilter): ColorMatrix = when (filter) {
        PhotoEditFilter.ORIGINAL -> ColorMatrix()
        PhotoEditFilter.BW -> ColorMatrix().apply { setSaturation(0f) }
        PhotoEditFilter.WARM -> ColorMatrix(
            floatArrayOf(
                1.14f, 0f, 0f, 0f, 12f,
                0f, 1.03f, 0f, 0f, 4f,
                0f, 0f, 0.86f, 0f, -8f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        PhotoEditFilter.COOL -> ColorMatrix(
            floatArrayOf(
                0.88f, 0f, 0f, 0f, -6f,
                0f, 1.02f, 0f, 0f, 2f,
                0f, 0f, 1.18f, 0f, 14f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        PhotoEditFilter.CONTRAST -> ColorMatrix(
            floatArrayOf(
                1.30f, 0f, 0f, 0f, -32f,
                0f, 1.30f, 0f, 0f, -32f,
                0f, 0f, 1.30f, 0f, -32f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        PhotoEditFilter.BRIGHT -> ColorMatrix(
            floatArrayOf(
                1.08f, 0f, 0f, 0f, 26f,
                0f, 1.08f, 0f, 0f, 26f,
                0f, 0f, 1.08f, 0f, 26f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    private fun cropToRatio(bitmap: Bitmap, ratio: Float?): Bitmap {
        if (ratio == null) return bitmap
        val w = bitmap.width
        val h = bitmap.height
        val current = w.toFloat() / h.toFloat()
        return if (current > ratio) {
            val newW = (h * ratio).toInt().coerceIn(1, w)
            val startX = (w - newW) / 2
            Bitmap.createBitmap(bitmap, startX, 0, newW, h)
        } else {
            val newH = (w / ratio).toInt().coerceIn(1, h)
            val startY = (h - newH) / 2
            Bitmap.createBitmap(bitmap, 0, startY, w, newH)
        }
    }

    suspend fun saveEditedImage(
        context: Context,
        entry: FileEntry,
        rotationDegrees: Float,
        flipHorizontal: Boolean,
        cropPreset: CropPreset,
        filter: PhotoEditFilter,
        outputDir: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val source = decodeSampledBitmap(context, entry, maxDim = 2048)
                ?: error("Gagal membaca gambar asli")
            val edited = applyEdits(source, rotationDegrees, flipHorizontal, cropPreset, filter)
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

    private fun decodeSampledBitmap(context: Context, entry: FileEntry, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream(context, entry).use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val largest = maxOf(bounds.outWidth, bounds.outHeight)
        while (largest / sample > maxDim) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return openStream(context, entry).use { BitmapFactory.decodeStream(it, null, opts) }
    }

    private fun uniqueFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val stem = fileName.substringBeforeLast('.')
        val ext = fileName.substringAfterLast('.', "")
        var idx = 1
        while (candidate.exists()) {
            val suffix = if (ext.isNotEmpty()) ".$ext" else ""
            candidate = File(dir, "${stem}_$idx$suffix")
            idx++
        }
        return candidate
    }
}
