package com.example.data.repository

import com.example.data.model.ArchiveCompressionLevel
import com.example.data.model.ArchiveCreateOptions
import com.example.data.model.ArchiveEncryptionMode
import com.example.data.model.FileEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionLevel
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.File

/**
 * Pure-Java Zip4j archive engine supporting compression levels (Store..Ultra),
 * password encryption (ZipCrypto, AES-128, AES-256), real split ZIP volumes (.z01/.zip),
 * separate archives per source item, and optional source deletion after success.
 */
object Zip4jArchiveEngine {

    private fun mapCompressionLevel(level: ArchiveCompressionLevel): Pair<CompressionMethod, CompressionLevel> =
        when (level) {
            ArchiveCompressionLevel.STORE -> CompressionMethod.STORE to CompressionLevel.FASTEST
            ArchiveCompressionLevel.FASTEST -> CompressionMethod.DEFLATE to CompressionLevel.FASTEST
            ArchiveCompressionLevel.FAST -> CompressionMethod.DEFLATE to CompressionLevel.FAST
            ArchiveCompressionLevel.NORMAL -> CompressionMethod.DEFLATE to CompressionLevel.NORMAL
            ArchiveCompressionLevel.MAXIMUM -> CompressionMethod.DEFLATE to CompressionLevel.MAXIMUM
            ArchiveCompressionLevel.ULTRA -> CompressionMethod.DEFLATE to CompressionLevel.MAXIMUM
        }

    private fun buildZipParameters(options: ArchiveCreateOptions): ZipParameters {
        val (method, level) = mapCompressionLevel(options.compressionLevel)
        return ZipParameters().apply {
            compressionMethod = method
            if (method == CompressionMethod.DEFLATE) {
                compressionLevel = level
            }
            when (options.encryptionMode) {
                ArchiveEncryptionMode.NONE -> {
                    isEncryptFiles = false
                }
                ArchiveEncryptionMode.ZIP_CRYPTO -> {
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.ZIP_STANDARD
                }
                ArchiveEncryptionMode.AES_128 -> {
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.AES
                    aesKeyStrength = AesKeyStrength.KEY_STRENGTH_128
                }
                ArchiveEncryptionMode.AES_256 -> {
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.AES
                    aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                }
            }
        }
    }

    private fun uniqueZipFile(dir: File, rawName: String): File {
        val stem = rawName.trim()
            .removeSuffix(".zip")
            .removeSuffix(".ZIP")
            .ifBlank { "Arsip_KG" }
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
        var candidate = File(dir, "$stem.zip")
        var idx = 1
        while (candidate.exists()) {
            candidate = File(dir, "${stem}_$idx.zip")
            idx++
        }
        return candidate
    }

    private fun collectFilesForSplit(sources: List<File>): List<File> {
        val out = mutableListOf<File>()
        for (src in sources) {
            if (src.isFile) {
                out.add(src)
            } else if (src.isDirectory) {
                src.walkTopDown().filter { it.isFile }.forEach { out.add(it) }
            }
        }
        return out
    }

    suspend fun createArchives(
        sources: List<FileEntry>,
        options: ArchiveCreateOptions
    ): Result<List<File>> = withContext(Dispatchers.IO) {
        runCatching {
            val realFiles = sources.map { File(it.path) }.filter { it.exists() }
            require(realFiles.isNotEmpty()) { "File sumber tidak ditemukan." }

            val needsPassword = options.encryptionMode != ArchiveEncryptionMode.NONE
            if (needsPassword && options.password.isEmpty()) {
                error("Masukkan kata sandi terlebih dahulu untuk enkripsi.")
            }

            val destDir = options.destinationDir
            if (!destDir.exists() && !destDir.mkdirs()) {
                error("Gagal membuat folder tujuan arsip.")
            }

            val params = buildZipParameters(options)
            val passwordChars = if (needsPassword) options.password.toCharArray() else null
            val createdArchives = mutableListOf<File>()
            val isSplit = options.splitSizeBytes >= 65_536L

            if (options.separateArchives && realFiles.size > 1) {
                for (src in realFiles) {
                    val stem = if (src.isDirectory) src.name else src.nameWithoutExtension.ifBlank { src.name }
                    val targetZip = uniqueZipFile(destDir, stem)
                    writeSingleArchive(targetZip, listOf(src), params, passwordChars, isSplit, options.splitSizeBytes)
                    createdArchives.add(targetZip)
                }
            } else {
                val targetZip = uniqueZipFile(destDir, options.archiveName)
                writeSingleArchive(targetZip, realFiles, params, passwordChars, isSplit, options.splitSizeBytes)
                createdArchives.add(targetZip)
            }

            if (options.deleteSourcesAfter && createdArchives.isNotEmpty()) {
                for (src in realFiles) {
                    // Never delete the newly created archive itself
                    if (createdArchives.any { it.canonicalPath == src.canonicalPath }) continue
                    if (src.isDirectory) src.deleteRecursively() else src.delete()
                }
            }

            createdArchives
        }
    }

    private fun writeSingleArchive(
        targetZip: File,
        sources: List<File>,
        params: ZipParameters,
        password: CharArray?,
        isSplit: Boolean,
        splitSizeBytes: Long
    ) {
        val zipFile = if (password != null) ZipFile(targetZip, password) else ZipFile(targetZip)
        if (isSplit) {
            if (sources.size == 1 && sources[0].isDirectory) {
                zipFile.createSplitZipFileFromFolder(sources[0], params, true, splitSizeBytes)
            } else {
                val flatFiles = collectFilesForSplit(sources)
                require(flatFiles.isNotEmpty()) { "Folder kosong tidak dapat dipecah menjadi volume." }
                zipFile.createSplitZipFile(flatFiles, params, true, splitSizeBytes)
            }
        } else {
            for (src in sources) {
                if (src.isDirectory) {
                    zipFile.addFolder(src, params)
                } else {
                    zipFile.addFile(src, params)
                }
            }
        }
    }

    fun isEncryptedZip(file: File): Boolean = runCatching {
        if (!file.exists() || !file.name.lowercase().endsWith(".zip")) return false
        ZipFile(file).isEncrypted
    }.getOrDefault(false)

    suspend fun extractZipWithPassword(
        file: File,
        targetDir: File,
        password: String?
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (!targetDir.exists()) targetDir.mkdirs()
            val zipFile = if (!password.isNullOrEmpty()) {
                ZipFile(file, password.toCharArray())
            } else {
                ZipFile(file)
            }
            zipFile.extractAll(targetDir.absolutePath)
            targetDir
        }
    }
}
