package com.example.data.repository

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.local.SafeVaultDao
import com.example.data.local.SafeVaultItemEntity
import com.example.data.local.TrashDao
import com.example.data.local.TrashItemEntity
import com.example.data.model.CloudService
import com.example.data.model.FileCategory
import com.example.data.model.FileEntry
import com.example.data.model.SortDirection
import com.example.data.model.SortOption
import com.example.data.model.StorageInfo
import com.example.util.guessMimeType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

class StorageRepository(
    private val context: Context,
    private val trashDao: TrashDao,
    private val safeVaultDao: SafeVaultDao
) {
    val trashDir: File = File(context.filesDir, "kg_trash").apply { mkdirs() }
    val safeVaultDir: File = File(context.filesDir, "kg_safe_vault").apply { mkdirs() }

    val trashItemsFlow: Flow<List<TrashItemEntity>> = trashDao.observeAll()
    val safeVaultItemsFlow: Flow<List<SafeVaultItemEntity>> = safeVaultDao.observeAll()

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun getPrimaryStorageRoot(): File = Environment.getExternalStorageDirectory()

    fun getDisplayRootPath(): String = "~/storage/shared"

    fun getInternalStorageInfo(): StorageInfo {
        val root = Environment.getExternalStorageDirectory()
        return runCatching {
            val stat = StatFs(root.path)
            val total = stat.totalBytes
            val free = stat.availableBytes
            StorageInfo(
                name = "Penyimpanan Internal",
                path = root.absolutePath,
                usedBytes = (total - free).coerceAtLeast(0L),
                totalBytes = total,
                isAvailable = true,
                isRemovable = false
            )
        }.getOrElse {
            StorageInfo("Penyimpanan Internal", root.absolutePath, 0L, 0L, isAvailable = false)
        }
    }

    fun getSdCardInfo(): StorageInfo {
        return runCatching {
            val dirs = context.getExternalFilesDirs(null)
            val removableDir = dirs.drop(1).firstOrNull { dir ->
                dir != null && Environment.isExternalStorageRemovable(dir) &&
                    Environment.getExternalStorageState(dir) == Environment.MEDIA_MOUNTED
            }
            if (removableDir != null) {
                val stat = StatFs(removableDir.path)
                val total = stat.totalBytes
                val free = stat.availableBytes
                val rootPath = removableDir.absolutePath.substringBefore("/Android/data")
                StorageInfo(
                    name = "Kartu SD",
                    path = rootPath,
                    usedBytes = (total - free).coerceAtLeast(0L),
                    totalBytes = total,
                    isAvailable = true,
                    isRemovable = true
                )
            } else {
                StorageInfo("Kartu SD", "", 0L, 0L, isAvailable = false, isRemovable = true)
            }
        }.getOrElse {
            StorageInfo("Kartu SD", "", 0L, 0L, isAvailable = false, isRemovable = true)
        }
    }

    fun getCloudServices(): List<CloudService> {
        val specs = listOf(
            Triple("Google Drive", "Penyimpanan awan Google", "com.google.android.apps.docs" to "https://drive.google.com"),
            Triple("OneDrive", "Microsoft Cloud", "com.microsoft.skydrive" to "https://onedrive.live.com"),
            Triple("Box", "Arsip & kerja tim", "com.box.android" to "https://app.box.com"),
            Triple("Dropbox", "Sinkronisasi file cepat", "com.dropbox.android" to "https://www.dropbox.com"),
            Triple("MEGA", "Cloud terenkripsi", "mega.privacy.android.app" to "https://mega.nz")
        )
        val pm = context.packageManager
        return specs.map { (name, subtitle, pkgAndUrl) ->
            val installed = pm.getLaunchIntentForPackage(pkgAndUrl.first) != null
            CloudService(
                name = name,
                subtitle = subtitle,
                packageName = pkgAndUrl.first,
                fallbackUrl = pkgAndUrl.second,
                isInstalled = installed
            )
        }
    }

    suspend fun listDirectory(
        path: String,
        showHidden: Boolean,
        sortOption: SortOption,
        sortDirection: SortDirection
    ): Result<List<FileEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(path)
            if (!dir.exists() || !dir.isDirectory) return@runCatching emptyList()
            val files = dir.listFiles() ?: return@runCatching emptyList()
            val mapped = files
                .filter { showHidden || !it.name.startsWith(".") }
                .map { file ->
                    val count = if (file.isDirectory) {
                        file.list()?.count { showHidden || !it.startsWith(".") } ?: 0
                    } else 0
                    FileEntry(
                        id = file.absolutePath,
                        name = file.name,
                        path = file.absolutePath,
                        isDirectory = file.isDirectory,
                        sizeBytes = if (file.isDirectory) 0L else file.length(),
                        lastModified = file.lastModified(),
                        mimeType = if (file.isDirectory) DocumentsContract.Document.MIME_TYPE_DIR else guessMimeType(file.name),
                        childCount = count
                    )
                }
            sortEntries(mapped, sortOption, sortDirection)
        }
    }

    suspend fun listSafDirectory(
        treeUriString: String,
        parentDocumentUriString: String?,
        showHidden: Boolean,
        sortOption: SortOption,
        sortDirection: SortDirection
    ): Result<List<FileEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val treeUri = Uri.parse(treeUriString)
            val parentDocId = if (parentDocumentUriString != null) {
                DocumentsContract.getDocumentId(Uri.parse(parentDocumentUriString))
            } else {
                DocumentsContract.getTreeDocumentId(treeUri)
            }
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )
            val entries = ArrayList<FileEntry>()
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(idIdx)
                    val name = cursor.getString(nameIdx) ?: "Item"
                    if (!showHidden && name.startsWith(".")) continue
                    val mime = cursor.getString(mimeIdx) ?: guessMimeType(name)
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val size = if (cursor.isNull(sizeIdx) || isDir) 0L else cursor.getLong(sizeIdx)
                    val modified = if (cursor.isNull(modIdx)) 0L else cursor.getLong(modIdx)
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    entries.add(
                        FileEntry(
                            id = docUri.toString(),
                            name = name,
                            path = docUri.toString(),
                            isDirectory = isDir,
                            sizeBytes = size,
                            lastModified = modified,
                            mimeType = mime,
                            isSaf = true,
                            safTreeUri = treeUriString
                        )
                    )
                }
            }
            sortEntries(entries, sortOption, sortDirection)
        }
    }

    suspend fun getRecentImages(limit: Int = 12): List<FileEntry> = withContext(Dispatchers.IO) {
        if (!hasAllFilesAccess()) return@withContext emptyList()
        val result = ArrayList<FileEntry>()
        val uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATA,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.MIME_TYPE
        )
        runCatching {
            context.contentResolver.query(
                uri,
                projection,
                null,
                null,
                "${MediaStore.Images.Media.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val dataIdx = cursor.getColumnIndex(MediaStore.Images.Media.DATA)
                val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val dateIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
                val mimeIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
                while (cursor.moveToNext() && result.size < limit) {
                    val mediaId = cursor.getLong(idIdx)
                    val name = cursor.getString(nameIdx) ?: "Gambar"
                    val rawPath = if (dataIdx >= 0) cursor.getString(dataIdx) else null
                    val contentUri = ContentUris.withAppendedId(uri, mediaId).toString()
                    val path = if (!rawPath.isNullOrBlank() && File(rawPath).exists()) rawPath else contentUri
                    result.add(
                        FileEntry(
                            id = contentUri,
                            name = name,
                            path = path,
                            isDirectory = false,
                            sizeBytes = cursor.getLong(sizeIdx),
                            lastModified = cursor.getLong(dateIdx) * 1000L,
                            mimeType = cursor.getString(mimeIdx) ?: "image/jpeg",
                            isSaf = path.startsWith("content://")
                        )
                    )
                }
            }
        }
        result
    }

    suspend fun queryCategory(
        category: FileCategory,
        showHidden: Boolean,
        sortOption: SortOption,
        sortDirection: SortDirection
    ): List<FileEntry> = withContext(Dispatchers.IO) {
        if (!hasAllFilesAccess()) return@withContext emptyList()
        val found = LinkedHashMap<String, FileEntry>()
        when (category) {
            FileCategory.IMAGES -> queryMediaStore(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, category, found)
            FileCategory.VIDEOS -> queryMediaStore(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, category, found)
            FileCategory.AUDIO -> queryMediaStore(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, category, found)
            else -> scanCategoryRecursive(getPrimaryStorageRoot(), category, showHidden, found)
        }
        sortEntries(found.values.toList(), sortOption, sortDirection)
    }

    private fun queryMediaStore(
        collectionUri: Uri,
        category: FileCategory,
        target: MutableMap<String, FileEntry>
    ) {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.MIME_TYPE
        )
        runCatching {
            context.contentResolver.query(
                collectionUri,
                projection,
                null,
                null,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val dataIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val dateIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                while (cursor.moveToNext() && target.size < 400) {
                    val name = cursor.getString(nameIdx) ?: continue
                    val mediaId = cursor.getLong(idIdx)
                    val contentUri = ContentUris.withAppendedId(collectionUri, mediaId).toString()
                    val rawPath = if (dataIdx >= 0) cursor.getString(dataIdx) else null
                    val path = if (!rawPath.isNullOrBlank() && File(rawPath).exists()) rawPath else contentUri
                    target[path] = FileEntry(
                        id = path,
                        name = name,
                        path = path,
                        isDirectory = false,
                        sizeBytes = cursor.getLong(sizeIdx),
                        lastModified = cursor.getLong(dateIdx) * 1000L,
                        mimeType = cursor.getString(mimeIdx) ?: guessMimeType(name),
                        isSaf = path.startsWith("content://")
                    )
                }
            }
        }
        if (target.isEmpty()) {
            scanCategoryRecursive(getPrimaryStorageRoot(), category, false, target)
        }
    }

    private fun scanCategoryRecursive(
        rootDir: File,
        category: FileCategory,
        showHidden: Boolean,
        target: MutableMap<String, FileEntry>,
        maxItems: Int = 300
    ) {
        val stack = ArrayDeque<File>()
        if (rootDir.exists() && rootDir.canRead()) stack.add(rootDir)
        while (stack.isNotEmpty() && target.size < maxItems) {
            val dir = stack.removeLast()
            if (dir.name == "Android" && dir.parentFile == rootDir) continue
            val children = dir.listFiles() ?: continue
            for (item in children) {
                if (!showHidden && item.name.startsWith(".")) continue
                if (item.isDirectory) {
                    stack.add(item)
                } else if (item.extension.lowercase() in category.extensions) {
                    target[item.absolutePath] = FileEntry(
                        id = item.absolutePath,
                        name = item.name,
                        path = item.absolutePath,
                        isDirectory = false,
                        sizeBytes = item.length(),
                        lastModified = item.lastModified(),
                        mimeType = guessMimeType(item.name)
                    )
                    if (target.size >= maxItems) break
                }
            }
        }
    }

    suspend fun searchFiles(
        query: String,
        showHidden: Boolean,
        maxResults: Int = 100
    ): List<FileEntry> = withContext(Dispatchers.IO) {
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty() || !hasAllFilesAccess()) return@withContext emptyList()
        val root = getPrimaryStorageRoot()
        val results = ArrayList<FileEntry>()
        val stack = ArrayDeque<File>()
        stack.add(root)
        var visited = 0
        while (stack.isNotEmpty() && results.size < maxResults && visited < 6000) {
            val dir = stack.removeLast()
            if (dir.name == "Android" && dir.parentFile == root) continue
            val list = dir.listFiles() ?: continue
            for (item in list) {
                visited++
                if (!showHidden && item.name.startsWith(".")) continue
                if (item.name.lowercase().contains(trimmed)) {
                    results.add(
                        FileEntry(
                            id = item.absolutePath,
                            name = item.name,
                            path = item.absolutePath,
                            isDirectory = item.isDirectory,
                            sizeBytes = if (item.isDirectory) 0L else item.length(),
                            lastModified = item.lastModified(),
                            mimeType = if (item.isDirectory) DocumentsContract.Document.MIME_TYPE_DIR else guessMimeType(item.name)
                        )
                    )
                }
                if (item.isDirectory) stack.add(item)
                if (results.size >= maxResults) break
            }
        }
        results
    }

    suspend fun createFolder(parentPath: String, folderName: String, isSaf: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = folderName.trim()
                require(safeName.isNotEmpty()) { "Nama folder tidak boleh kosong" }
                if (isSaf) {
                    DocumentsContract.createDocument(
                        context.contentResolver,
                        Uri.parse(parentPath),
                        DocumentsContract.Document.MIME_TYPE_DIR,
                        safeName
                    ) ?: error("Gagal membuat folder")
                } else {
                    val target = File(parentPath, safeName)
                    check(!target.exists()) { "Folder sudah ada" }
                    check(target.mkdirs()) { "Gagal membuat folder" }
                }
                Unit
            }
        }

    suspend fun renameEntry(entry: FileEntry, newName: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = newName.trim()
                require(safeName.isNotEmpty()) { "Nama tidak boleh kosong" }
                if (entry.isSaf) {
                    DocumentsContract.renameDocument(context.contentResolver, Uri.parse(entry.path), safeName)
                        ?: error("Gagal mengganti nama")
                } else {
                    val src = File(entry.path)
                    val dst = File(src.parentFile, safeName)
                    check(!dst.exists()) { "Nama sudah digunakan" }
                    check(src.renameTo(dst)) { "Gagal mengganti nama file" }
                }
                Unit
            }
        }

    suspend fun copyOrMoveToDirectory(
        entries: List<FileEntry>,
        targetDirPath: String,
        move: Boolean
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val targetDir = File(targetDirPath)
            check(targetDir.exists() && targetDir.isDirectory) { "Folder tujuan tidak valid" }
            var count = 0
            for (entry in entries) {
                val dest = uniqueFile(targetDir, entry.name)
                if (entry.isSaf) {
                    if (!entry.isDirectory) {
                        context.contentResolver.openInputStream(Uri.parse(entry.path))?.use { input ->
                            FileOutputStream(dest).use { output -> input.copyTo(output) }
                        }
                        if (move) {
                            runCatching {
                                DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(entry.path))
                            }
                        }
                        count++
                    }
                } else {
                    val src = File(entry.path)
                    if (!src.exists()) continue
                    if (move && src.renameTo(dest)) {
                        count++
                    } else {
                        if (src.isDirectory) src.copyRecursively(dest, overwrite = false)
                        else src.copyTo(dest, overwrite = false)
                        if (move) src.deleteRecursively()
                        count++
                    }
                }
            }
            count
        }
    }

    suspend fun moveToTrash(entries: List<FileEntry>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var moved = 0
            for (entry in entries) {
                val storedName = "${UUID.randomUUID()}_${entry.name}"
                val storedFile = File(trashDir, storedName)
                var size = entry.sizeBytes
                if (entry.isSaf) {
                    if (entry.isDirectory) {
                        runCatching {
                            DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(entry.path))
                        }
                        continue
                    }
                    context.contentResolver.openInputStream(Uri.parse(entry.path))?.use { input ->
                        FileOutputStream(storedFile).use { output -> input.copyTo(output) }
                    } ?: continue
                    size = storedFile.length()
                    runCatching {
                        DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(entry.path))
                    }
                } else {
                    val src = File(entry.path)
                    if (!src.exists()) continue
                    size = if (src.isDirectory) folderSize(src) else src.length()
                    if (!src.renameTo(storedFile)) {
                        if (src.isDirectory) src.copyRecursively(storedFile, overwrite = true)
                        else src.copyTo(storedFile, overwrite = true)
                        src.deleteRecursively()
                    }
                }
                trashDao.insert(
                    TrashItemEntity(
                        originalName = entry.name,
                        originalPath = entry.path,
                        storedFileName = storedName,
                        sizeBytes = size,
                        mimeType = entry.mimeType,
                        isDirectory = entry.isDirectory
                    )
                )
                moved++
            }
            moved
        }
    }

    suspend fun restoreFromTrash(item: TrashItemEntity): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val storedFile = File(trashDir, item.storedFileName)
            check(storedFile.exists()) { "File sampah tidak ditemukan" }
            val fallbackDir = File(getPrimaryStorageRoot(), Environment.DIRECTORY_DOWNLOADS).apply { mkdirs() }
            val targetDir = if (!item.originalPath.startsWith("content://")) {
                File(item.originalPath).parentFile?.takeIf { it.exists() || it.mkdirs() } ?: fallbackDir
            } else fallbackDir
            val dest = uniqueFile(targetDir, item.originalName)
            if (!storedFile.renameTo(dest)) {
                if (storedFile.isDirectory) storedFile.copyRecursively(dest, overwrite = true)
                else storedFile.copyTo(dest, overwrite = true)
                storedFile.deleteRecursively()
            }
            trashDao.deleteById(item.id)
            dest.absolutePath
        }
    }

    suspend fun deleteTrashPermanently(item: TrashItemEntity): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            File(trashDir, item.storedFileName).deleteRecursively()
            trashDao.deleteById(item.id)
        }
    }

    suspend fun emptyTrash(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            trashDao.getAll().forEach { item ->
                File(trashDir, item.storedFileName).deleteRecursively()
            }
            trashDao.clearAll()
        }
    }

    suspend fun moveToSafeVault(entries: List<FileEntry>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var count = 0
            for (entry in entries) {
                if (entry.isDirectory) continue
                val storedName = "vault_${UUID.randomUUID()}_${entry.name}"
                val storedFile = File(safeVaultDir, storedName)
                if (entry.isSaf) {
                    context.contentResolver.openInputStream(Uri.parse(entry.path))?.use { input ->
                        FileOutputStream(storedFile).use { output -> input.copyTo(output) }
                    } ?: continue
                    runCatching {
                        DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(entry.path))
                    }
                } else {
                    val src = File(entry.path)
                    if (!src.exists()) continue
                    if (!src.renameTo(storedFile)) {
                        src.copyTo(storedFile, overwrite = true)
                        src.delete()
                    }
                }
                safeVaultDao.insert(
                    SafeVaultItemEntity(
                        displayName = entry.name,
                        originalPath = entry.path,
                        storedFileName = storedName,
                        sizeBytes = storedFile.length(),
                        mimeType = entry.mimeType
                    )
                )
                count++
            }
            count
        }
    }

    suspend fun restoreFromSafeVault(item: SafeVaultItemEntity): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val storedFile = File(safeVaultDir, item.storedFileName)
            check(storedFile.exists()) { "File brankas tidak ditemukan" }
            val fallbackDir = File(getPrimaryStorageRoot(), Environment.DIRECTORY_DOWNLOADS).apply { mkdirs() }
            val targetDir = if (!item.originalPath.startsWith("content://")) {
                File(item.originalPath).parentFile?.takeIf { it.exists() || it.mkdirs() } ?: fallbackDir
            } else fallbackDir
            val dest = uniqueFile(targetDir, item.displayName)
            if (!storedFile.renameTo(dest)) {
                storedFile.copyTo(dest, overwrite = true)
                storedFile.delete()
            }
            safeVaultDao.deleteById(item.id)
            dest.absolutePath
        }
    }

    suspend fun deleteVaultItem(item: SafeVaultItemEntity): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            File(safeVaultDir, item.storedFileName).delete()
            safeVaultDao.deleteById(item.id)
        }
    }

    fun readTextPreview(entry: FileEntry, maxBytes: Int = 128 * 1024): Result<String> = runCatching {
        val stream = if (entry.isSaf) {
            context.contentResolver.openInputStream(Uri.parse(entry.path))
                ?: error("Tidak dapat membaca file")
        } else {
            FileInputStream(File(entry.path))
        }
        stream.use { input ->
            val bytes = ByteArray(maxBytes)
            val read = input.read(bytes)
            if (read <= 0) "(File kosong)" else String(bytes, 0, read, Charsets.UTF_8)
        }
    }

    fun getUriForEntry(entry: FileEntry): Uri {
        return if (entry.isSaf) {
            Uri.parse(entry.path)
        } else {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(entry.path))
        }
    }

    fun openWithSystem(entry: FileEntry): Boolean = runCatching {
        val uri = getUriForEntry(entry)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, entry.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Buka dengan...").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    fun openExternalEditor(entry: FileEntry): Boolean = runCatching {
        val uri = getUriForEntry(entry)
        val editIntent = Intent(Intent.ACTION_EDIT).apply {
            setDataAndType(uri, entry.mimeType.ifBlank { "*/*" })
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_ACTIVITY_NEW_TASK
            )
        }
        if (editIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(
                Intent.createChooser(editIntent, "Sunting dengan...")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        } else {
            openWithSystem(entry)
        }
    }.getOrDefault(false)

    fun shareEntries(entries: List<FileEntry>): Boolean = runCatching {
        if (entries.isEmpty()) return false
        val uris = ArrayList(entries.filter { !it.isDirectory }.map { getUriForEntry(it) })
        if (uris.isEmpty()) return false
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = entries.first().mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, uris.first())
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            }
        }.apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan file").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    fun sortEntries(
        list: List<FileEntry>,
        sortOption: SortOption,
        sortDirection: SortDirection
    ): List<FileEntry> {
        val comparator = when (sortOption) {
            SortOption.NAME -> compareBy<FileEntry> { it.name.lowercase() }
            SortOption.DATE -> compareBy<FileEntry> { it.lastModified }
            SortOption.SIZE -> compareBy<FileEntry> { it.sizeBytes }
            SortOption.TYPE -> compareBy<FileEntry> { it.extension }.thenBy { it.name.lowercase() }
        }
        val directed = if (sortDirection == SortDirection.ASC) comparator else comparator.reversed()
        return list.sortedWith(compareByDescending<FileEntry> { it.isDirectory }.then(directed))
    }

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val base = name.substringBeforeLast('.', name)
        val ext = if (name.contains('.')) ".${name.substringAfterLast('.')}" else ""
        var index = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($index)$ext")
            index++
        }
        return candidate
    }

    private fun folderSize(dir: File): Long {
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
