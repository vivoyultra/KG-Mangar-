package com.example.data.model

import androidx.compose.runtime.Immutable
import java.io.File

enum class NavTab(val label: String) {
    HOME("Beranda"),
    FILES("File"),
    SETTINGS("Setelan"),
    ABOUT("Tentang")
}

enum class FileCategory(
    val title: String,
    val extensions: Set<String>
) {
    IMAGES("Gambar", setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")),
    VIDEOS("Video", setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "flv", "wmv")),
    AUDIO("Music", setOf("mp3", "wav", "ogg", "flac", "m4a", "aac", "opus", "wma")),
    DOCUMENTS("Dokumen", setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "rtf", "odt", "json", "xml")),
    ARCHIVES("Arsip", setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "iso")),
    APPS("Aplikasi", setOf("apk", "xapk", "apks", "aab"))
}

enum class AppFilterMode(val label: String) {
    USER("Pengguna"),
    ALL("Semua"),
    SYSTEM("Sistem")
}

enum class ArchiveCompressionLevel(val label: String) {
    STORE("Tanpa kompresi"),
    FASTEST("Tercepat"),
    FAST("Cepat"),
    NORMAL("Normal"),
    MAXIMUM("Maksimum"),
    ULTRA("Ultra")
}

enum class ArchiveEncryptionMode(val label: String) {
    NONE("Tidak ada"),
    ZIP_CRYPTO("ZipCrypto"),
    AES_128("AES-128"),
    AES_256("Data (AES-256)")
}

@Immutable
data class ArchiveCreateOptions(
    val archiveName: String,
    val destinationDir: File,
    val compressionLevel: ArchiveCompressionLevel = ArchiveCompressionLevel.NORMAL,
    val encryptionMode: ArchiveEncryptionMode = ArchiveEncryptionMode.NONE,
    val password: String = "",
    val splitSizeBytes: Long = 0L,
    val deleteSourcesAfter: Boolean = false,
    val separateArchives: Boolean = false
)

enum class SortOption(val label: String) {
    NAME("Nama"),
    DATE("Tanggal"),
    SIZE("Ukuran"),
    TYPE("Tipe")
}

enum class SortDirection {
    ASC, DESC
}

enum class CategorySortMode(
    val label: String,
    val option: SortOption,
    val direction: SortDirection
) {
    NEWEST_FIRST("Tanggal terbaru", SortOption.DATE, SortDirection.DESC),
    OLDEST_FIRST("Tanggal terlama", SortOption.DATE, SortDirection.ASC),
    NAME_ASC("Nama A ke Z", SortOption.NAME, SortDirection.ASC),
    NAME_DESC("Nama Z ke A", SortOption.NAME, SortDirection.DESC),
    SIZE_DESC("Ukuran terbesar", SortOption.SIZE, SortDirection.DESC),
    SIZE_ASC("Ukuran terkecil", SortOption.SIZE, SortDirection.ASC)
}

enum class AppThemeMode(val key: String, val label: String) {
    SYSTEM("system", "Sistem"),
    LIGHT("light", "Terang"),
    DARK("dark", "Gelap");

    companion object {
        fun fromKey(key: String?): AppThemeMode = entries.find { it.key == key } ?: SYSTEM
    }
}

enum class AppFontStyle(val key: String, val label: String, val subtitle: String) {
    DEFAULT("default", "Default", "Plus Jakarta Sans"),
    MODERN("modern", "Modern", "Outfit"),
    TECH("tech", "Teknis", "Space Grotesk"),
    MONO("mono", "Mono", "JetBrains Mono");

    companion object {
        fun fromKey(key: String): AppFontStyle = entries.find { it.key == key } ?: DEFAULT
    }
}

enum class AppMotionLevel(val key: String, val label: String, val subtitle: String) {
    LUXURY("luxury", "Mewah", "Cascading slide-up & fade-in halus 400ms"),
    SMOOTH("smooth", "Halus", "Cascading lebih ringkas dan hemat baterai"),
    OFF("off", "Mati", "Perpindahan instan tanpa animasi");

    companion object {
        fun fromKey(key: String?): AppMotionLevel = entries.find { it.key == key } ?: LUXURY
    }
}

enum class PendingClipboardMode {
    COPY, MOVE
}

@Immutable
data class FileEntry(
    val id: String,
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val mimeType: String,
    val childCount: Int = 0,
    val isSaf: Boolean = false,
    val safTreeUri: String? = null
) {
    val isHidden: Boolean get() = name.startsWith(".")
    val extension: String get() = name.substringAfterLast('.', "").lowercase()
    val isImage: Boolean get() = !isDirectory && (mimeType.startsWith("image/") || extension in FileCategory.IMAGES.extensions)
    val isVideo: Boolean get() = !isDirectory && (mimeType.startsWith("video/") || extension in FileCategory.VIDEOS.extensions)
    val isAudio: Boolean get() = !isDirectory && (mimeType.startsWith("audio/") || extension in FileCategory.AUDIO.extensions)
    val isArchive: Boolean get() = !isDirectory && extension in FileCategory.ARCHIVES.extensions
    val isApk: Boolean get() = !isDirectory && extension in FileCategory.APPS.extensions
}

@Immutable
data class StorageInfo(
    val name: String,
    val path: String,
    val usedBytes: Long,
    val totalBytes: Long,
    val isAvailable: Boolean = true,
    val isRemovable: Boolean = false
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

@Immutable
data class CloudService(
    val name: String,
    val subtitle: String,
    val packageName: String,
    val fallbackUrl: String,
    val isInstalled: Boolean
)

@Immutable
data class DuplicateGroup(
    val hash: String,
    val sizeBytes: Long,
    val files: List<FileEntry>
) {
    val wastedBytes: Long get() = sizeBytes * (files.size - 1).coerceAtLeast(0)
}

@Immutable
data class ScannerResult(
    val largeFiles: List<FileEntry> = emptyList(),
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val oldApks: List<FileEntry> = emptyList(),
    val scannedFilesCount: Int = 0,
    val isScanning: Boolean = false,
    val hasScanned: Boolean = false,
    val errorMessage: String? = null
) {
    val duplicateFilesFlat: List<FileEntry> get() = duplicateGroups.flatMap { it.files.drop(1) }
    val totalReclaimableBytes: Long
        get() = largeFiles.sumOf { it.sizeBytes } +
            duplicateGroups.sumOf { it.wastedBytes } +
            oldApks.sumOf { it.sizeBytes }
}

@Immutable
data class ServerStatus(
    val isRunning: Boolean = false,
    val hostIp: String = "127.0.0.1",
    val port: Int = 8080,
    val rootPath: String = "",
    val rootLabel: String = "",
    val errorMessage: String? = null
) {
    val displayUrl: String get() = "http://$hostIp:$port"
    val shortAddress: String get() = "$hostIp:$port"
}

enum class VaultLockType(val key: String, val label: String) {
    PIN("pin", "PIN"),
    PATTERN("pattern", "Pola");

    companion object {
        fun fromKey(key: String?): VaultLockType =
            entries.firstOrNull { it.key == key } ?: PIN
    }
}

@Immutable
data class AppPreferences(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val isDarkMode: Boolean = false,
    val showHiddenFiles: Boolean = false,
    val isGridMode: Boolean = false,
    val enableGlassBlur: Boolean = true,
    val enableSlidingCapsule: Boolean = true,
    val fontStyle: AppFontStyle = AppFontStyle.DEFAULT,
    val motionLevel: AppMotionLevel = AppMotionLevel.LUXURY,
    val safTreeUris: Set<String> = emptySet(),
    val favoriteTrackIds: Set<String> = emptySet(),
    val favoriteMediaIds: Set<String> = emptySet(),
    val serverPort: Int = 8080,
    val pinHash: String = "",
    val pinSalt: String = "",
    val patternHash: String = "",
    val patternSalt: String = "",
    val vaultLockType: VaultLockType = VaultLockType.PIN,
    val vaultBiometricEnabled: Boolean = false,
    val updateSourceUrl: String = "",
    val autoBackupEnabled: Boolean = true
) {
    val isPinConfigured: Boolean get() = pinHash.isNotEmpty() && pinSalt.isNotEmpty()
    val isPatternConfigured: Boolean get() = patternHash.isNotEmpty() && patternSalt.isNotEmpty()
    val isVaultLockConfigured: Boolean get() = isPinConfigured || isPatternConfigured
    val activeVaultLockType: VaultLockType
        get() = when {
            vaultLockType == VaultLockType.PATTERN && isPatternConfigured -> VaultLockType.PATTERN
            isPinConfigured -> VaultLockType.PIN
            isPatternConfigured -> VaultLockType.PATTERN
            else -> vaultLockType
        }
}

@Immutable
data class ClipboardState(
    val entries: List<FileEntry> = emptyList(),
    val mode: PendingClipboardMode = PendingClipboardMode.COPY
)

sealed interface OverlayScreen {
    data class CategoryBrowser(val category: FileCategory) : OverlayScreen
    data object Share : OverlayScreen
    data object Scanner : OverlayScreen
    data object SafeFolder : OverlayScreen
    data object Trash : OverlayScreen
    data object Cloud : OverlayScreen
    data object Search : OverlayScreen
    data class Preview(val entry: FileEntry) : OverlayScreen
    data class ArchiveBrowser(val entry: FileEntry, val autoExtract: Boolean = false) : OverlayScreen
    data class MediaEditor(val entry: FileEntry, val videoPositionMs: Long = 0L) : OverlayScreen
}
