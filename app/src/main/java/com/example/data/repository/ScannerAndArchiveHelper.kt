package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.model.DuplicateGroup
import com.example.data.model.FileCategory
import com.example.data.model.FileEntry
import com.example.data.model.ScannerResult
import com.example.util.guessMimeType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ScannerAndArchiveHelper {

    suspend fun zipFiles(
        context: Context,
        entries: List<FileEntry>,
        outputZipFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outputZipFile))).use { zos ->
                entries.forEach { entry ->
                    if (entry.isSaf) {
                        val uri = Uri.parse(entry.path)
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            zos.putNextEntry(ZipEntry(entry.name))
                            input.copyTo(zos)
                            zos.closeEntry()
                        }
                    } else {
                        val file = File(entry.path)
                        if (file.exists()) {
                            addFileToZip(zos, file, file.name)
                        }
                    }
                }
            }
            outputZipFile
        }
    }

    private fun addFileToZip(zos: ZipOutputStream, file: File, entryPath: String) {
        if (file.isDirectory) {
            val children = file.listFiles() ?: return
            if (children.isEmpty()) {
                zos.putNextEntry(ZipEntry("$entryPath/"))
                zos.closeEntry()
            } else {
                children.forEach { child ->
                    addFileToZip(zos, child, "$entryPath/${child.name}")
                }
            }
        } else {
            BufferedInputStream(FileInputStream(file)).use { bis ->
                zos.putNextEntry(ZipEntry(entryPath))
                bis.copyTo(zos)
                zos.closeEntry()
            }
        }
    }

    suspend fun extractZip(
        context: Context,
        entry: FileEntry,
        targetDir: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (!targetDir.exists()) targetDir.mkdirs()
            val canonicalTarget = targetDir.canonicalPath + File.separator
            val inputStream = if (entry.isSaf) {
                context.contentResolver.openInputStream(Uri.parse(entry.path))
                    ?: error("Tidak dapat membuka file arsip")
            } else {
                FileInputStream(File(entry.path))
            }
            inputStream.use { raw ->
                ZipInputStream(BufferedInputStream(raw)).use { zis ->
                    var ze = zis.nextEntry
                    while (ze != null) {
                        val outFile = File(targetDir, ze.name)
                        // Prevent Zip Slip path traversal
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
                        zis.closeEntry()
                        ze = zis.nextEntry
                    }
                }
            }
            targetDir
        }
    }

    suspend fun scanDirectory(
        rootDir: File,
        largeThresholdBytes: Long = 50L * 1024L * 1024L,
        maxFiles: Int = 8000
    ): ScannerResult = withContext(Dispatchers.IO) {
        val allFiles = ArrayList<File>(512)
        val stack = ArrayDeque<File>()
        if (rootDir.exists() && rootDir.canRead()) {
            stack.add(rootDir)
        }

        while (stack.isNotEmpty() && allFiles.size < maxFiles) {
            val dir = stack.removeLast()
            val name = dir.name
            if (name == "Android" && dir.parentFile == rootDir) {
                // Skip restricted Android/data/obb trees for fast reliable scanning
                continue
            }
            val list = dir.listFiles() ?: continue
            for (item in list) {
                if (item.name.startsWith(".")) continue
                if (item.isDirectory) {
                    stack.add(item)
                } else if (item.isFile && item.length() > 0L) {
                    allFiles.add(item)
                    if (allFiles.size >= maxFiles) break
                }
            }
        }

        val largeFiles = allFiles
            .filter { it.length() >= largeThresholdBytes }
            .sortedByDescending { it.length() }
            .take(50)
            .map { it.toEntry() }

        val oldApks = allFiles
            .filter { it.extension.lowercase() in FileCategory.APPS.extensions }
            .sortedByDescending { it.length() }
            .take(50)
            .map { it.toEntry() }

        val sizeBuckets = allFiles
            .filter { it.length() >= 1024L * 10L } // Skip tiny files < 10 KB
            .groupBy { it.length() }
            .filter { it.value.size > 1 }

        val duplicateGroups = ArrayList<DuplicateGroup>()
        for ((size, candidates) in sizeBuckets) {
            val hashBuckets = candidates.groupBy { computeQuickOrFullHash(it) }
            for ((hash, dupFiles) in hashBuckets) {
                if (hash != null && dupFiles.size > 1) {
                    duplicateGroups.add(
                        DuplicateGroup(
                            hash = hash,
                            sizeBytes = size,
                            files = dupFiles.map { it.toEntry() }
                        )
                    )
                }
            }
            if (duplicateGroups.size >= 40) break
        }

        ScannerResult(
            largeFiles = largeFiles,
            duplicateGroups = duplicateGroups.sortedByDescending { it.wastedBytes },
            oldApks = oldApks,
            scannedFilesCount = allFiles.size,
            isScanning = false,
            hasScanned = true
        )
    }

    private fun computeQuickOrFullHash(file: File): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buffer = ByteArray(16 * 1024)
            var totalRead = 0L
            val maxSample = 1024L * 1024L // Sample up to 1 MB for snappy UX
            while (totalRead < maxSample) {
                val read = fis.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
                totalRead += read
            }
            // Mix in exact file size so distinct sizes never collide
            digest.update(file.length().toString().toByteArray())
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    private fun File.toEntry(): FileEntry = FileEntry(
        id = absolutePath,
        name = name,
        path = absolutePath,
        isDirectory = isDirectory,
        sizeBytes = length(),
        lastModified = lastModified(),
        mimeType = guessMimeType(name)
    )
}
