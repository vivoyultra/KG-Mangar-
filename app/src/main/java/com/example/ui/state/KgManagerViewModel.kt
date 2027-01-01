package com.example.ui.state

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.KgManagerApp
import com.example.data.ai.ReleaseNotesAiGenerator
import com.example.data.local.SafeVaultItemEntity
import com.example.data.local.TrashItemEntity
import com.example.data.media.MusicPlaybackService
import com.example.data.media.MusicPlayerState
import com.example.data.model.AppFilterMode
import com.example.data.model.AppFontStyle
import com.example.data.model.AppMotionLevel
import com.example.data.model.AppPreferences
import com.example.data.model.AppThemeMode
import com.example.data.model.ArchiveCreateOptions
import com.example.data.model.CategorySortMode
import com.example.data.model.ClipboardState
import com.example.data.model.CloudService
import com.example.data.model.FileCategory
import com.example.data.model.FileEntry
import com.example.data.model.NavTab
import com.example.data.model.OverlayScreen
import com.example.data.model.PendingClipboardMode
import com.example.data.model.ScannerResult
import com.example.data.model.ServerStatus
import com.example.data.model.SortDirection
import com.example.data.model.SortOption
import com.example.data.model.StorageInfo
import com.example.data.repository.ArchiveTestResult
import com.example.data.repository.BackupUiState
import com.example.data.repository.InstalledAppInfo
import com.example.data.repository.InstalledAppsRepository
import com.example.data.repository.MediaAndArchiveEngine
import com.example.data.repository.ScannerAndArchiveHelper
import com.example.data.repository.Zip4jArchiveEngine
import com.example.data.server.TransferForegroundService
import com.example.data.update.ApkDownloadResult
import com.example.data.update.AppUpdateChecker
import com.example.data.update.UpdateCheckResult
import com.example.data.update.UpdateReleaseInfo
import com.example.ui.components.AppUpdateUiState
import com.example.util.guessMimeType
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

data class ExplorerUiState(
    val currentPath: String? = null,
    val currentTitle: String = "Pilih Folder",
    val isSafMode: Boolean = false,
    val safTreeUri: String? = null,
    val pathStack: List<Pair<String, String>> = emptyList(),
    val entries: List<FileEntry> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val sortOption: SortOption = SortOption.NAME,
    val sortDirection: SortDirection = SortDirection.ASC,
    val selectedIds: Set<String> = emptySet(),
    val clipboard: ClipboardState? = null
)

class KgManagerViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as KgManagerApp).container
    val prefsRepo = container.preferencesRepository
    val storageRepo = container.storageRepository
    val cloudBackupRepo = container.cloudBackupRepository
    val appReleaseRepo = container.appReleaseRepository
    val httpServer = container.localHttpServer
    val musicPlayer = container.musicPlayer

    val preferences: StateFlow<AppPreferences> = prefsRepo.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppPreferences()
    )

    val trashItems: StateFlow<List<TrashItemEntity>> = storageRepo.trashItemsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val safeVaultItems: StateFlow<List<SafeVaultItemEntity>> = storageRepo.safeVaultItemsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val serverStatus: StateFlow<ServerStatus> = httpServer.status
    val musicState: StateFlow<MusicPlayerState> = musicPlayer.state

    private val _showFullMusicPlayer = MutableStateFlow(false)
    val showFullMusicPlayer: StateFlow<Boolean> = _showFullMusicPlayer.asStateFlow()

    private val _currentTab = MutableStateFlow(NavTab.HOME)
    val currentTab: StateFlow<NavTab> = _currentTab.asStateFlow()

    private val _overlayStack = MutableStateFlow<List<OverlayScreen>>(emptyList())
    val overlayStack: StateFlow<List<OverlayScreen>> = _overlayStack.asStateFlow()

    private val _hasAllFilesAccess = MutableStateFlow(storageRepo.hasAllFilesAccess())
    val hasAllFilesAccess: StateFlow<Boolean> = _hasAllFilesAccess.asStateFlow()

    private val _internalStorage = MutableStateFlow(StorageInfo("Penyimpanan Internal", "", 0L, 0L, true))
    val internalStorage: StateFlow<StorageInfo> = _internalStorage.asStateFlow()

    private val _sdCardStorage = MutableStateFlow(StorageInfo("Kartu SD", "", 0L, 0L, false))
    val sdCardStorage: StateFlow<StorageInfo> = _sdCardStorage.asStateFlow()

    private val _recentImages = MutableStateFlow<List<FileEntry>>(emptyList())
    val recentImages: StateFlow<List<FileEntry>> = _recentImages.asStateFlow()

    private val _cloudServices = MutableStateFlow<List<CloudService>>(emptyList())
    val cloudServices: StateFlow<List<CloudService>> = _cloudServices.asStateFlow()

    private val _explorer = MutableStateFlow(ExplorerUiState())
    val explorer: StateFlow<ExplorerUiState> = _explorer.asStateFlow()

    private val _categoryFiles = MutableStateFlow<List<FileEntry>>(emptyList())
    val categoryFiles: StateFlow<List<FileEntry>> = _categoryFiles.asStateFlow()

    private val _categorySortMode = MutableStateFlow(CategorySortMode.NEWEST_FIRST)
    val categorySortMode: StateFlow<CategorySortMode> = _categorySortMode.asStateFlow()

    private val _isCategoryLoading = MutableStateFlow(false)
    val isCategoryLoading: StateFlow<Boolean> = _isCategoryLoading.asStateFlow()

    // Optional Google Auth & Cloud Backup Metadata (gated only inside CloudScreen)
    val authUser: StateFlow<FirebaseUser?> = cloudBackupRepo.observeAuthUser().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = cloudBackupRepo.currentUser
    )

    private val _isAuthLoading = MutableStateFlow(false)
    val isAuthLoading: StateFlow<Boolean> = _isAuthLoading.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val backupState: StateFlow<BackupUiState> = authUser
        .flatMapLatest { user ->
            if (user == null) flowOf(BackupUiState.SignedOut)
            else cloudBackupRepo.observeBackups(user.uid)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = BackupUiState.SignedOut
        )

    private val _scannerResult = MutableStateFlow(ScannerResult())
    val scannerResult: StateFlow<ScannerResult> = _scannerResult.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<FileEntry>>(emptyList())
    val searchResults: StateFlow<List<FileEntry>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _showServerSheet = MutableStateFlow(false)
    val showServerSheet: StateFlow<Boolean> = _showServerSheet.asStateFlow()

    private val _isBusyPdf = MutableStateFlow(false)
    val isBusyPdf: StateFlow<Boolean> = _isBusyPdf.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isInstalledAppsLoading = MutableStateFlow(false)
    val isInstalledAppsLoading: StateFlow<Boolean> = _isInstalledAppsLoading.asStateFlow()

    private val _appFilterMode = MutableStateFlow(AppFilterMode.USER)
    val appFilterMode: StateFlow<AppFilterMode> = _appFilterMode.asStateFlow()

    private val _isBackupSyncing = MutableStateFlow(false)
    val isBackupSyncing: StateFlow<Boolean> = _isBackupSyncing.asStateFlow()

    private val _backupStatusMessage = MutableStateFlow<String?>(null)
    val backupStatusMessage: StateFlow<String?> = _backupStatusMessage.asStateFlow()

    private var autoBackupDoneThisSession = false

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var searchJob: Job? = null
    private var refreshJob: Job? = null
    private var lastRefreshTimeMs: Long = 0L

    init {
        refreshSystemState(force = true)
        viewModelScope.launch {
            // Defer remote update check slightly so first frame and animations stay locked at 60fps
            delay(1200L)
            checkForAppUpdate(isAutoCheck = true)
        }
        viewModelScope.launch {
            // Automatic cloud metadata backup when signed in & enabled
            delay(2600L)
            if (!autoBackupDoneThisSession && authUser.value != null && preferences.value.autoBackupEnabled && storageRepo.hasAllFilesAccess()) {
                autoBackupDoneThisSession = true
                backupAllToCloud(isAuto = true)
            }
        }
    }

    fun refreshSystemState(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastRefreshTimeMs < 4000L && _internalStorage.value.totalBytes > 0L) {
            return
        }
        if (refreshJob?.isActive == true) return
        lastRefreshTimeMs = now
        refreshJob = viewModelScope.launch {
            val snapshot = withContext(Dispatchers.IO) {
                val granted = storageRepo.hasAllFilesAccess()
                val internal = storageRepo.getInternalStorageInfo()
                val sd = storageRepo.getSdCardInfo()
                val clouds = storageRepo.getCloudServices()
                val recent = if (granted) storageRepo.getRecentImages(12) else emptyList()
                val rootPath = if (granted) storageRepo.getPrimaryStorageRoot().absolutePath else null
                SystemRefreshSnapshot(granted, internal, sd, clouds, recent, rootPath)
            }
            if (_hasAllFilesAccess.value != snapshot.granted) {
                _hasAllFilesAccess.value = snapshot.granted
            }
            if (_internalStorage.value != snapshot.internal) {
                _internalStorage.value = snapshot.internal
            }
            if (_sdCardStorage.value != snapshot.sd) {
                _sdCardStorage.value = snapshot.sd
            }
            if (_cloudServices.value != snapshot.clouds) {
                _cloudServices.value = snapshot.clouds
            }
            if (snapshot.granted) {
                if (_recentImages.value != snapshot.recent) {
                    _recentImages.value = snapshot.recent
                }
                if (_explorer.value.currentPath == null && _explorer.value.safTreeUri == null && snapshot.rootPath != null) {
                    openLocalDirectory(snapshot.rootPath, resetStack = true)
                } else if (force && _explorer.value.currentPath != null) {
                    reloadCurrentDirectory()
                }
            }
        }
    }

    private data class SystemRefreshSnapshot(
        val granted: Boolean,
        val internal: StorageInfo,
        val sd: StorageInfo,
        val clouds: List<CloudService>,
        val recent: List<FileEntry>,
        val rootPath: String?
    )

    private fun loadRecentImages() {
        viewModelScope.launch {
            val imgs = withContext(Dispatchers.IO) { storageRepo.getRecentImages(12) }
            if (_recentImages.value != imgs) _recentImages.value = imgs
        }
    }

    fun selectTab(tab: NavTab) {
        if (_overlayStack.value.isNotEmpty()) {
            _overlayStack.value = emptyList()
        }
        if (_currentTab.value != tab) {
            _currentTab.value = tab
        }
        if (tab == NavTab.HOME || tab == NavTab.FILES) {
            // Non-blocking background refresh (throttled) so tab/capsule animation runs at locked 60fps
            refreshSystemState(force = false)
        }
    }

    fun pushOverlay(screen: OverlayScreen) {
        _overlayStack.value = _overlayStack.value + screen
        when (screen) {
            is OverlayScreen.CategoryBrowser -> loadCategory(screen.category)
            OverlayScreen.SafeFolder -> _isVaultUnlocked.value = false
            OverlayScreen.Cloud -> viewModelScope.launch {
                val clouds = withContext(Dispatchers.IO) { storageRepo.getCloudServices() }
                _cloudServices.value = clouds
            }
            else -> Unit
        }
    }

    fun popOverlay() {
        val stack = _overlayStack.value
        if (stack.isNotEmpty()) {
            val popped = stack.last()
            if (popped is OverlayScreen.SafeFolder) _isVaultUnlocked.value = false
            _overlayStack.value = stack.dropLast(1)
        }
    }

    fun setShowServerSheet(show: Boolean) {
        _showServerSheet.value = show
    }

    fun setThemeMode(mode: AppThemeMode) = viewModelScope.launch {
        prefsRepo.setThemeMode(mode)
    }

    fun toggleDarkMode() = viewModelScope.launch {
        prefsRepo.setDarkMode(!preferences.value.isDarkMode)
    }

    fun setDarkMode(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setDarkMode(enabled)
    }

    fun toggleShowHidden() = viewModelScope.launch {
        val next = !preferences.value.showHiddenFiles
        prefsRepo.setShowHidden(next)
        reloadCurrentDirectory(showHiddenOverride = next)
    }

    fun setShowHidden(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setShowHidden(enabled)
        reloadCurrentDirectory(showHiddenOverride = enabled)
    }

    fun setGridMode(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setGridMode(enabled)
    }

    fun setGlassBlur(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setGlassBlur(enabled)
    }

    fun setSlidingCapsule(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setSlidingCapsule(enabled)
    }

    fun setFontStyle(style: AppFontStyle) = viewModelScope.launch {
        prefsRepo.setFontStyle(style)
    }

    fun setMotionLevel(level: AppMotionLevel) = viewModelScope.launch {
        prefsRepo.setMotionLevel(level)
    }

    // Explorer navigation
    fun openLocalDirectory(path: String, resetStack: Boolean = false) {
        val file = File(path)
        val rootPath = storageRepo.getPrimaryStorageRoot().absolutePath
        val title = when {
            path == rootPath -> "Penyimpanan Internal"
            path == _sdCardStorage.value.path && path.isNotBlank() -> "Kartu SD"
            else -> file.name.ifBlank { "Penyimpanan" }
        }
        val currentStack = if (resetStack) emptyList() else _explorer.value.pathStack
        val nextStack = if (resetStack || currentStack.lastOrNull()?.first == path) {
            listOf(path to title)
        } else {
            currentStack + (path to title)
        }
        _explorer.value = _explorer.value.copy(
            currentPath = path,
            currentTitle = title,
            isSafMode = false,
            safTreeUri = null,
            pathStack = if (resetStack) listOf(path to title) else nextStack,
            selectedIds = emptySet()
        )
        reloadCurrentDirectory()
    }

    fun openSafTree(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                getApplication<Application>().contentResolver.takePersistableUriPermission(uri, flags)
            }
            prefsRepo.addSafTreeUri(uri.toString())
            val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrDefault(uri.lastPathSegment ?: "Folder")
            val label = docId.substringAfterLast(':').substringAfterLast('/').ifBlank { "Folder HP" }
            val rootDocUri = runCatching {
                DocumentsContract.buildDocumentUriUsingTree(uri, docId).toString()
            }.getOrNull()
            _explorer.value = _explorer.value.copy(
                currentPath = rootDocUri,
                currentTitle = label,
                isSafMode = true,
                safTreeUri = uri.toString(),
                pathStack = listOf((rootDocUri ?: uri.toString()) to label),
                selectedIds = emptySet()
            )
            reloadCurrentDirectory()
            _messages.tryEmit("Folder '$label' berhasil dibuka")
        }
    }

    fun openEntry(entry: FileEntry) {
        if (entry.isDirectory) {
            if (entry.isSaf && entry.safTreeUri != null) {
                val nextStack = _explorer.value.pathStack + (entry.path to entry.name)
                _explorer.value = _explorer.value.copy(
                    currentPath = entry.path,
                    currentTitle = entry.name,
                    isSafMode = true,
                    safTreeUri = entry.safTreeUri,
                    pathStack = nextStack,
                    selectedIds = emptySet()
                )
                reloadCurrentDirectory()
            } else {
                openLocalDirectory(entry.path)
            }
        } else if (entry.isAudio) {
            playMusic(entry, _explorer.value.entries)
        } else if (MediaAndArchiveEngine.isArchiveFile(entry.name, entry.mimeType)) {
            pushOverlay(OverlayScreen.ArchiveBrowser(entry, autoExtract = false))
        } else {
            pushOverlay(OverlayScreen.Preview(entry))
        }
    }

    fun navigateUpInExplorer(): Boolean {
        val state = _explorer.value
        if (state.pathStack.size <= 1) {
            if (state.isSafMode) {
                // Return to root picker or internal storage if permitted
                if (_hasAllFilesAccess.value) {
                    openLocalDirectory(storageRepo.getPrimaryStorageRoot().absolutePath, resetStack = true)
                } else {
                    _explorer.value = ExplorerUiState()
                }
                return true
            }
            return false
        }
        val popped = state.pathStack.dropLast(1)
        val target = popped.last()
        _explorer.value = state.copy(
            currentPath = target.first,
            currentTitle = target.second,
            pathStack = popped,
            selectedIds = emptySet()
        )
        reloadCurrentDirectory()
        return true
    }

    fun jumpToStackIndex(index: Int) {
        val state = _explorer.value
        if (index !in state.pathStack.indices) return
        val newStack = state.pathStack.take(index + 1)
        val target = newStack.last()
        _explorer.value = state.copy(
            currentPath = target.first,
            currentTitle = target.second,
            pathStack = newStack,
            selectedIds = emptySet()
        )
        reloadCurrentDirectory()
    }

    fun updateSort(option: SortOption, direction: SortDirection) {
        _explorer.value = _explorer.value.copy(sortOption = option, sortDirection = direction)
        reloadCurrentDirectory()
        val top = _overlayStack.value.lastOrNull()
        if (top is OverlayScreen.CategoryBrowser) {
            loadCategory(top.category)
        }
    }

    fun reloadCurrentDirectory(showHiddenOverride: Boolean? = null) {
        val state = _explorer.value
        val showHidden = showHiddenOverride ?: preferences.value.showHiddenFiles
        val path = state.currentPath ?: return
        viewModelScope.launch {
            _explorer.value = _explorer.value.copy(isLoading = true, errorMessage = null)
            val result = if (state.isSafMode && state.safTreeUri != null) {
                storageRepo.listSafDirectory(
                    treeUriString = state.safTreeUri,
                    parentDocumentUriString = path,
                    showHidden = showHidden,
                    sortOption = state.sortOption,
                    sortDirection = state.sortDirection
                )
            } else {
                storageRepo.listDirectory(
                    path = path,
                    showHidden = showHidden,
                    sortOption = state.sortOption,
                    sortDirection = state.sortDirection
                )
            }
            result.onSuccess { list ->
                _explorer.value = _explorer.value.copy(entries = list, isLoading = false)
            }.onFailure { err ->
                _explorer.value = _explorer.value.copy(
                    entries = emptyList(),
                    isLoading = false,
                    errorMessage = err.localizedMessage ?: "Gagal membaca folder"
                )
            }
        }
    }

    fun toggleSelection(entry: FileEntry) {
        val current = _explorer.value.selectedIds
        val updated = if (entry.id in current) current - entry.id else current + entry.id
        _explorer.value = _explorer.value.copy(selectedIds = updated)
    }

    fun clearSelection() {
        _explorer.value = _explorer.value.copy(selectedIds = emptySet())
    }

    fun selectedEntries(): List<FileEntry> {
        val ids = _explorer.value.selectedIds
        return _explorer.value.entries.filter { it.id in ids }
    }

    fun createFolder(name: String) {
        val state = _explorer.value
        val parent = state.currentPath ?: return
        viewModelScope.launch {
            storageRepo.createFolder(parent, name, state.isSafMode)
                .onSuccess {
                    _messages.tryEmit("Folder '$name' dibuat")
                    reloadCurrentDirectory()
                }
                .onFailure {
                    _messages.tryEmit(it.localizedMessage ?: "Gagal membuat folder")
                }
        }
    }

    fun renameEntry(entry: FileEntry, newName: String) {
        viewModelScope.launch {
            storageRepo.renameEntry(entry, newName)
                .onSuccess {
                    val trimmed = newName.trim()
                    val updatedEntry = if (!entry.isSaf) {
                        val newFile = File(File(entry.path).parentFile, trimmed)
                        entry.copy(
                            id = newFile.absolutePath,
                            name = trimmed,
                            path = newFile.absolutePath,
                            mimeType = guessMimeType(trimmed)
                        )
                    } else {
                        entry.copy(
                            name = trimmed,
                            mimeType = guessMimeType(trimmed)
                        )
                    }
                    // Keep active Preview overlay synced with renamed file metadata
                    _overlayStack.value = _overlayStack.value.map { screen ->
                        if (screen is OverlayScreen.Preview && screen.entry.id == entry.id) {
                            OverlayScreen.Preview(updatedEntry)
                        } else {
                            screen
                        }
                    }
                    _messages.tryEmit("Berhasil diganti menjadi '$trimmed'")
                    reloadCurrentDirectory()
                    refreshActiveCategoryIfAny()
                    loadRecentImages()
                }
                .onFailure {
                    _messages.tryEmit(it.localizedMessage ?: "Gagal mengganti nama")
                }
        }
    }

    fun stageClipboard(entries: List<FileEntry>, mode: PendingClipboardMode) {
        if (entries.isEmpty()) return
        _explorer.value = _explorer.value.copy(
            clipboard = ClipboardState(entries = entries, mode = mode),
            selectedIds = emptySet()
        )
        val verb = if (mode == PendingClipboardMode.COPY) "disalin" else "siap dipindahkan"
        _messages.tryEmit("${entries.size} item $verb. Buka folder tujuan lalu ketuk Tempel.")
    }

    fun clearClipboard() {
        _explorer.value = _explorer.value.copy(clipboard = null)
    }

    fun pasteClipboard() {
        val clip = _explorer.value.clipboard ?: return
        val destPath = _explorer.value.currentPath ?: return
        if (_explorer.value.isSafMode) {
            _messages.tryEmit("Tempel langsung tersedia di folder Penyimpanan Internal")
            return
        }
        viewModelScope.launch {
            storageRepo.copyOrMoveToDirectory(
                entries = clip.entries,
                targetDirPath = destPath,
                move = clip.mode == PendingClipboardMode.MOVE
            ).onSuccess { count ->
                _explorer.value = _explorer.value.copy(clipboard = null)
                _messages.tryEmit("$count item berhasil diproses")
                reloadCurrentDirectory()
                _internalStorage.value = storageRepo.getInternalStorageInfo()
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Gagal memproses file")
            }
        }
    }

    fun moveToTrash(entries: List<FileEntry>) {
        if (entries.isEmpty()) return
        viewModelScope.launch {
            storageRepo.moveToTrash(entries)
                .onSuccess { count ->
                    _explorer.value = _explorer.value.copy(selectedIds = emptySet())
                    _messages.tryEmit("$count item dipindahkan ke Sampah")
                    reloadCurrentDirectory()
                    refreshActiveCategoryIfAny()
                    loadRecentImages()
                    _internalStorage.value = storageRepo.getInternalStorageInfo()
                }
                .onFailure {
                    _messages.tryEmit(it.localizedMessage ?: "Gagal memindahkan ke Sampah")
                }
        }
    }

    fun restoreTrashItem(item: TrashItemEntity) = viewModelScope.launch {
        storageRepo.restoreFromTrash(item)
            .onSuccess {
                _messages.tryEmit("'${item.originalName}' dipulihkan")
                reloadCurrentDirectory()
                loadRecentImages()
            }
            .onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Gagal memulihkan file")
            }
    }

    fun deleteTrashItemPermanently(item: TrashItemEntity) = viewModelScope.launch {
        storageRepo.deleteTrashPermanently(item)
            .onSuccess {
                _messages.tryEmit("'${item.originalName}' dihapus permanen")
                _internalStorage.value = storageRepo.getInternalStorageInfo()
            }
    }

    fun emptyTrash() = viewModelScope.launch {
        storageRepo.emptyTrash()
            .onSuccess {
                _messages.tryEmit("Sampah telah dikosongkan")
                _internalStorage.value = storageRepo.getInternalStorageInfo()
            }
    }

    fun moveToSafeVault(entries: List<FileEntry>) {
        val filesOnly = entries.filter { !it.isDirectory }
        if (filesOnly.isEmpty()) {
            _messages.tryEmit("Folder Aman hanya menerima file (bukan folder)")
            return
        }
        viewModelScope.launch {
            storageRepo.moveToSafeVault(filesOnly)
                .onSuccess { count ->
                    _explorer.value = _explorer.value.copy(selectedIds = emptySet())
                    _messages.tryEmit("$count file dipindahkan ke Folder Aman")
                    reloadCurrentDirectory()
                    refreshActiveCategoryIfAny()
                    loadRecentImages()
                }
                .onFailure {
                    _messages.tryEmit(it.localizedMessage ?: "Gagal memindahkan ke Folder Aman")
                }
        }
    }

    fun restoreVaultItem(item: SafeVaultItemEntity) = viewModelScope.launch {
        storageRepo.restoreFromSafeVault(item)
            .onSuccess {
                _messages.tryEmit("'${item.displayName}' dikeluarkan dari Folder Aman")
                reloadCurrentDirectory()
            }
            .onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Gagal mengeluarkan file")
            }
    }

    fun deleteVaultItem(item: SafeVaultItemEntity) = viewModelScope.launch {
        storageRepo.deleteVaultItem(item)
            .onSuccess { _messages.tryEmit("'${item.displayName}' dihapus") }
    }

    fun zipSelectedEntries(
        entries: List<FileEntry>,
        zipName: String,
        targetDirOverride: File? = null
    ) {
        val targetDir = targetDirOverride ?: run {
            val first = entries.firstOrNull()
            when {
                first != null && !first.isSaf && !first.path.startsWith("content://") ->
                    MediaAndArchiveEngine.parentExtractFolder(first, storageRepo.getPrimaryStorageRoot())
                !_explorer.value.isSafMode && _explorer.value.currentPath != null ->
                    File(_explorer.value.currentPath!!)
                else ->
                    File(storageRepo.getPrimaryStorageRoot(), Environment.DIRECTORY_DOWNLOADS).apply { mkdirs() }
            }
        }
        val cleanName = if (zipName.endsWith(".zip", ignoreCase = true)) zipName else "$zipName.zip"
        viewModelScope.launch {
            ScannerAndArchiveHelper.zipFiles(
                context = getApplication(),
                entries = entries,
                outputZipFile = File(targetDir, cleanName)
            ).onSuccess {
                _explorer.value = _explorer.value.copy(selectedIds = emptySet())
                _messages.tryEmit("Arsip '$cleanName' selesai dibuat")
                reloadCurrentDirectory()
                refreshActiveCategoryIfAny()
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Gagal mengompres arsip")
            }
        }
    }

    fun compressEntryQuickZip(entry: FileEntry) {
        val baseName = if (entry.isDirectory) entry.name else entry.name.substringBeforeLast('.').ifBlank { entry.name }
        val targetDir = MediaAndArchiveEngine.parentExtractFolder(entry, storageRepo.getPrimaryStorageRoot())
        zipSelectedEntries(listOf(entry), "$baseName.zip", targetDirOverride = targetDir)
    }

    fun createArchiveWithOptions(sources: List<FileEntry>, options: ArchiveCreateOptions) {
        if (sources.isEmpty()) return
        viewModelScope.launch {
            _messages.tryEmit("Membuat arsip '${options.archiveName}'…")
            Zip4jArchiveEngine.createArchives(sources, options)
                .onSuccess { created ->
                    val summary = when {
                        created.size > 1 -> "${created.size} arsip ZIP berhasil dibuat"
                        options.splitSizeBytes > 0L -> "Arsip volume '${created.first().name}' berhasil dibuat"
                        else -> "Arsip '${created.first().name}' berhasil dibuat"
                    }
                    _messages.tryEmit(summary)
                    clearSelection()
                    reloadCurrentDirectory()
                    refreshActiveCategoryIfAny()
                    _internalStorage.value = storageRepo.getInternalStorageInfo()
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Gagal membuat arsip ZIP")
                }
        }
    }

    fun loadInstalledApps(force: Boolean = false) {
        if (_isInstalledAppsLoading.value) return
        if (!force && _installedApps.value.isNotEmpty()) return
        _isInstalledAppsLoading.value = true
        viewModelScope.launch {
            val loaded = InstalledAppsRepository.loadInstalledApps(getApplication())
            _installedApps.value = loaded
            _isInstalledAppsLoading.value = false
        }
    }

    fun setAppFilterMode(mode: AppFilterMode) {
        _appFilterMode.value = mode
    }

    fun launchInstalledApp(app: InstalledAppInfo) {
        if (!InstalledAppsRepository.launchApp(getApplication(), app.packageName)) {
            _messages.tryEmit("Tidak dapat membuka ${app.appName}")
        }
    }

    fun openInstalledAppInfo(app: InstalledAppInfo) {
        if (!InstalledAppsRepository.openAppInfo(getApplication(), app.packageName)) {
            _messages.tryEmit("Gagal membuka info aplikasi")
        }
    }

    fun uninstallInstalledApp(app: InstalledAppInfo) {
        if (!InstalledAppsRepository.uninstallApp(getApplication(), app.packageName)) {
            _messages.tryEmit("Gagal membuka dialog copot pemasangan")
        }
    }

    fun extractInstalledAppApk(app: InstalledAppInfo) {
        viewModelScope.launch {
            _messages.tryEmit("Mengekstrak APK ${app.appName}…")
            InstalledAppsRepository.extractApk(app)
                .onSuccess { out ->
                    _messages.tryEmit("APK tersimpan di Download/KG Manager/Apps/${out.name}")
                    reloadCurrentDirectory()
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Gagal mengekstrak APK")
                }
        }
    }

    fun shareInstalledAppApk(app: InstalledAppInfo) {
        viewModelScope.launch {
            if (!InstalledAppsRepository.shareAppApk(getApplication(), app)) {
                _messages.tryEmit("Gagal membagikan APK ${app.appName}")
            }
        }
    }

    fun extractArchive(entry: FileEntry) {
        extractArchiveToSubfolder(entry)
    }

    fun extractArchiveHere(entry: FileEntry) {
        val targetDir = MediaAndArchiveEngine.parentExtractFolder(entry, storageRepo.getPrimaryStorageRoot())
        runExtract(entry, targetDir, "Berhasil diekstrak di folder '${targetDir.name}'")
    }

    fun extractArchiveToSubfolder(entry: FileEntry) {
        val targetDir = MediaAndArchiveEngine.defaultExtractFolder(entry, storageRepo.getPrimaryStorageRoot())
        runExtract(entry, targetDir, "Berhasil diekstrak ke '${targetDir.name}/'")
    }

    fun extractArchiveToFolder(entry: FileEntry, targetDir: File) {
        runExtract(entry, targetDir, "Berhasil diekstrak ke '${targetDir.name}'")
    }

    private fun runExtract(entry: FileEntry, targetDir: File, successMessage: String) {
        viewModelScope.launch {
            _messages.tryEmit("Mengekstrak '${entry.name}'...")
            MediaAndArchiveEngine.extractArchive(getApplication(), entry, targetDir)
                .onSuccess {
                    _messages.tryEmit(successMessage)
                    reloadCurrentDirectory()
                    refreshActiveCategoryIfAny()
                    _internalStorage.value = storageRepo.getInternalStorageInfo()
                }
                .onFailure {
                    _messages.tryEmit(it.localizedMessage ?: "Gagal mengekstrak arsip")
                }
        }
    }

    fun viewArchiveContents(entry: FileEntry) {
        pushOverlay(OverlayScreen.ArchiveBrowser(entry, autoExtract = false))
    }

    fun testArchive(entry: FileEntry, onResult: (ArchiveTestResult) -> Unit) {
        viewModelScope.launch {
            val result = MediaAndArchiveEngine.testArchiveIntegrity(getApplication(), entry)
            onResult(result)
        }
    }

    fun installApk(entry: FileEntry) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val localApkResult = withContext(Dispatchers.IO) {
                runCatching {
                    if (!entry.isSaf && !entry.path.startsWith("content://")) {
                        val file = File(entry.path)
                        if (!file.exists()) error("File APK tidak ditemukan")
                        file
                    } else {
                        val installCacheDir = File(ctx.cacheDir, "apk_install").apply {
                            if (exists()) listFiles()?.forEach { old -> runCatching { old.delete() } }
                            mkdirs()
                        }
                        val safeName = entry.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                            .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }
                        val target = File(installCacheDir, safeName)
                        ctx.contentResolver.openInputStream(Uri.parse(entry.path))?.use { input ->
                            target.outputStream().use { out -> input.copyTo(out) }
                        } ?: error("Tidak dapat membaca file APK")
                        target
                    }
                }
            }

            localApkResult.onSuccess { apkFile ->
                AppUpdateChecker.launchApkInstaller(ctx, apkFile)
                    .onSuccess { started ->
                        if (!started) {
                            _messages.tryEmit("Aktifkan izin 'Instal aplikasi tidak dikenal', lalu ketuk Instal lagi")
                        }
                    }
                    .onFailure { err ->
                        _messages.tryEmit(err.localizedMessage ?: "Gagal membuka pemasang APK")
                    }
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "File APK tidak dapat dibuka")
            }
        }
    }

    // Vault Security Management (PIN, Pola, Sidik Jari)
    fun setupVaultPin(pin: String) = viewModelScope.launch {
        prefsRepo.saveVaultPin(pin)
        _isVaultUnlocked.value = true
        _messages.tryEmit("PIN Folder Aman berhasil disimpan")
    }

    fun verifyVaultPin(pin: String, onResult: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = prefsRepo.verifyVaultPin(pin)
        if (ok) _isVaultUnlocked.value = true
        onResult(ok)
    }

    fun setupVaultPattern(pattern: String) = viewModelScope.launch {
        prefsRepo.saveVaultPattern(pattern)
        _isVaultUnlocked.value = true
        _messages.tryEmit("Pola Folder Aman berhasil disimpan")
    }

    fun verifyVaultPattern(pattern: String, onResult: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = prefsRepo.verifyVaultPattern(pattern)
        if (ok) _isVaultUnlocked.value = true
        onResult(ok)
    }

    fun setVaultLockType(type: com.example.data.model.VaultLockType) = viewModelScope.launch {
        prefsRepo.setVaultLockType(type)
    }

    fun setVaultBiometricEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setVaultBiometricEnabled(enabled)
        _messages.tryEmit(
            if (enabled) "Sidik jari Folder Aman diaktifkan" else "Sidik jari Folder Aman dinonaktifkan"
        )
    }

    fun unlockVaultWithBiometric() {
        _isVaultUnlocked.value = true
    }

    fun resetVaultSecurity() = viewModelScope.launch {
        prefsRepo.clearVaultSecurity()
        _isVaultUnlocked.value = false
        _messages.tryEmit("Kunci Folder Aman direset")
    }

    // Categories (defaults to NEWEST_FIRST like a gallery app)
    fun setCategorySortMode(mode: CategorySortMode) {
        _categorySortMode.value = mode
        refreshActiveCategoryIfAny()
    }

    fun loadCategory(category: FileCategory) {
        viewModelScope.launch {
            _isCategoryLoading.value = true
            val mode = _categorySortMode.value
            val list = storageRepo.queryCategory(
                category = category,
                showHidden = preferences.value.showHiddenFiles,
                sortOption = mode.option,
                sortDirection = mode.direction
            )
            _categoryFiles.value = list
            _isCategoryLoading.value = false
        }
    }

    private fun refreshActiveCategoryIfAny() {
        val top = _overlayStack.value.filterIsInstance<OverlayScreen.CategoryBrowser>().lastOrNull()
        if (top != null) loadCategory(top.category)
    }

    // Scanner
    fun runStorageScan() {
        if (!storageRepo.hasAllFilesAccess()) {
            _scannerResult.value = ScannerResult(
                errorMessage = "Berikan izin Akses Semua File agar pemindai dapat memeriksa seluruh penyimpanan."
            )
            return
        }
        viewModelScope.launch {
            _scannerResult.value = ScannerResult(isScanning = true)
            val result = ScannerAndArchiveHelper.scanDirectory(storageRepo.getPrimaryStorageRoot())
            _scannerResult.value = result
        }
    }

    fun moveScannedFilesToTrash(entries: List<FileEntry>) {
        viewModelScope.launch {
            storageRepo.moveToTrash(entries)
                .onSuccess { count ->
                    _messages.tryEmit("$count file dipindahkan ke Sampah")
                    runStorageScan()
                    _internalStorage.value = storageRepo.getInternalStorageInfo()
                }
        }
    }

    // Search
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _searchResults.value = emptyList()
            _isSearching.value = false
            return
        }
        searchJob = viewModelScope.launch {
            delay(250)
            _isSearching.value = true
            _searchResults.value = storageRepo.searchFiles(query, preferences.value.showHiddenFiles)
            _isSearching.value = false
        }
    }

    // Wi-Fi HTTP Server & QR Share (backed by ForegroundService for OS resilience)
    fun toggleHttpServer() {
        val app = getApplication<Application>()
        if (serverStatus.value.isRunning) {
            httpServer.stop()
            TransferForegroundService.stop(app)
            _messages.tryEmit("Server Wi-Fi dihentikan")
        } else {
            val rootDir = if (!_explorer.value.isSafMode && _explorer.value.currentPath != null) {
                File(_explorer.value.currentPath!!).takeIf { it.exists() && it.canRead() }
                    ?: storageRepo.getPrimaryStorageRoot()
            } else {
                storageRepo.getPrimaryStorageRoot()
            }
            httpServer.start(rootDir, preferences.value.serverPort)
            TransferForegroundService.start(
                app,
                "Server Wi-Fi Aktif",
                "Berbagi folder ${rootDir.name.ifBlank { "Penyimpanan" }}"
            )
        }
    }

    fun startQrSelectionShare(entries: List<FileEntry>) {
        val app = getApplication<Application>()
        httpServer.startForSelection(entries, preferences.value.serverPort)
        TransferForegroundService.start(
            app,
            "Berbagi QR Aktif",
            "Mengirim ${entries.size} file melalui Wi-Fi lokal"
        )
    }

    fun stopTransferServer() {
        val app = getApplication<Application>()
        httpServer.stop()
        TransferForegroundService.stop(app)
    }

    // Optional Google Sign-In & Firestore Backup
    fun signInWithGoogle(activity: Activity) = viewModelScope.launch {
        _isAuthLoading.value = true
        cloudBackupRepo.signInWithGoogle(activity)
            .onSuccess { user ->
                _messages.tryEmit("Masuk sebagai ${user.displayName ?: user.email ?: "Google"}")
            }
            .onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Gagal masuk dengan Google")
            }
        _isAuthLoading.value = false
    }

    fun signOutGoogle() = viewModelScope.launch {
        cloudBackupRepo.signOut()
            .onSuccess { _messages.tryEmit("Berhasil keluar dari akun Google") }
    }

    fun setAutoBackupEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setAutoBackupEnabled(enabled)
        _backupStatusMessage.value = if (enabled) {
            "Cadangan otomatis diaktifkan"
        } else {
            "Cadangan otomatis dimatikan"
        }
        if (enabled && authUser.value != null && storageRepo.hasAllFilesAccess()) {
            backupAllToCloud(isAuto = true)
        }
    }

    fun backupRecentToCloud() {
        backupAllToCloud(isAuto = false)
    }

    fun backupAllToCloud(isAuto: Boolean = false) = viewModelScope.launch {
        if (authUser.value == null) {
            if (!isAuto) _messages.tryEmit("Silakan masuk dengan Google terlebih dahulu")
            return@launch
        }
        if (_isBackupSyncing.value) return@launch
        if (!storageRepo.hasAllFilesAccess()) {
            if (!isAuto) _messages.tryEmit("Izinkan akses semua file terlebih dahulu")
            return@launch
        }

        _isBackupSyncing.value = true
        _backupStatusMessage.value = if (isAuto) {
            "Memeriksa cadangan otomatis…"
        } else {
            "Mengumpulkan semua kategori file…"
        }

        try {
            val settled = withTimeoutOrNull(8_000L) {
                backupState.first { it is BackupUiState.Ready || it is BackupUiState.Error }
            }
            val existingPaths = (settled as? BackupUiState.Ready)
                ?.items
                ?.map { it.localPath.trim() }
                ?.toSet()
                .orEmpty()

            val batchCandidates = withContext(Dispatchers.IO) {
                val collected = mutableListOf<Pair<FileEntry, FileCategory?>>()
                val categories = listOf(
                    FileCategory.IMAGES,
                    FileCategory.VIDEOS,
                    FileCategory.AUDIO,
                    FileCategory.DOCUMENTS,
                    FileCategory.ARCHIVES
                )
                for (cat in categories) {
                    val items = storageRepo.queryCategory(
                        category = cat,
                        showHidden = false,
                        sortOption = SortOption.DATE,
                        sortDirection = SortDirection.DESC
                    ).take(40)
                    items.forEach { collected.add(it to cat) }
                }
                collected
            }

            if (batchCandidates.isEmpty()) {
                _backupStatusMessage.value = "Belum ada file ditemukan untuk dicadangkan"
                if (!isAuto) _messages.tryEmit("Belum ada file untuk dicadangkan")
                return@launch
            }

            cloudBackupRepo.recordBackupsBatch(batchCandidates, existingPaths)
                .onSuccess { added ->
                    val msg = if (added > 0) {
                        "$added file baru tersinkron otomatis ke akun Google"
                    } else {
                        "Semua file (${existingPaths.size}) sudah tersinkron di akun Google"
                    }
                    _backupStatusMessage.value = msg
                    if (!isAuto || added > 0) _messages.tryEmit(msg)
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Gagal menyinkronkan cadangan"
                    _backupStatusMessage.value = msg
                    if (!isAuto) _messages.tryEmit(msg)
                }
        } finally {
            _isBackupSyncing.value = false
        }
    }

    fun deleteCloudBackup(backupId: String) = viewModelScope.launch {
        cloudBackupRepo.deleteBackup(backupId)
            .onSuccess { _messages.tryEmit("Catatan cadangan dihapus") }
    }

    fun shareEntries(entries: List<FileEntry>) {
        if (!storageRepo.shareEntries(entries)) {
            _messages.tryEmit("Tidak ada aplikasi untuk membagikan file ini")
        }
    }

    fun openWithSystem(entry: FileEntry) {
        if (!storageRepo.openWithSystem(entry)) {
            _messages.tryEmit("Tidak ada aplikasi yang mendukung file ini")
        }
    }

    fun openExternalEditor(entry: FileEntry) {
        if (!storageRepo.openExternalEditor(entry)) {
            _messages.tryEmit("Tidak ada editor eksternal yang mendukung file ini")
        }
    }

    fun primaryStorageRoot(): File = storageRepo.getPrimaryStorageRoot()

    fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }

    fun toggleFavoriteMedia(mediaId: String) = viewModelScope.launch {
        prefsRepo.toggleFavoriteMedia(mediaId)
    }

    fun copyEntryToFolder(entry: FileEntry, targetDir: File) {
        viewModelScope.launch {
            storageRepo.copyOrMoveToDirectory(listOf(entry), targetDir.absolutePath, move = false)
                .onSuccess { count ->
                    if (count > 0) {
                        _messages.tryEmit("Disalin ke folder '${targetDir.name}'")
                    } else {
                        _messages.tryEmit("File tidak ditemukan untuk disalin")
                    }
                    reloadCurrentDirectory()
                    _internalStorage.value = storageRepo.getInternalStorageInfo()
                }
                .onFailure {
                    _messages.tryEmit(it.localizedMessage ?: "Gagal menyalin file")
                }
        }
    }

    fun moveEntryToFolder(entry: FileEntry, targetDir: File) {
        viewModelScope.launch {
            storageRepo.copyOrMoveToDirectory(listOf(entry), targetDir.absolutePath, move = true)
                .onSuccess { count ->
                    if (count > 0) {
                        _messages.tryEmit("Dipindahkan ke folder '${targetDir.name}'")
                    } else {
                        _messages.tryEmit("File tidak ditemukan untuk dipindahkan")
                    }
                    reloadCurrentDirectory()
                    refreshActiveCategoryIfAny()
                    loadRecentImages()
                    _internalStorage.value = storageRepo.getInternalStorageInfo()
                }
                .onFailure {
                    _messages.tryEmit(it.localizedMessage ?: "Gagal memindahkan file")
                }
        }
    }

    fun convertMediaToPdf(entry: FileEntry, videoPositionMs: Long) {
        if (_isBusyPdf.value) return
        viewModelScope.launch {
            _isBusyPdf.value = true
            val outDir = MediaAndArchiveEngine.defaultOutputDirFor(entry, storageRepo.getPrimaryStorageRoot())
            val result = if (entry.isVideo) {
                MediaAndArchiveEngine.convertVideoFrameToPdf(getApplication(), entry, videoPositionMs, outDir)
            } else {
                MediaAndArchiveEngine.convertImageToPdf(getApplication(), entry, outDir)
            }
            _isBusyPdf.value = false
            result.onSuccess { pdfFile ->
                _messages.tryEmit("PDF tersimpan: ${pdfFile.name} di ${outDir.name}")
                reloadCurrentDirectory()
                _internalStorage.value = storageRepo.getInternalStorageInfo()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Gagal mengubah menjadi PDF")
            }
        }
    }

    fun onMediaSavedFile(saved: File) {
        val newEntry = FileEntry(
            id = saved.absolutePath,
            name = saved.name,
            path = saved.absolutePath,
            isDirectory = false,
            sizeBytes = saved.length(),
            lastModified = saved.lastModified(),
            mimeType = guessMimeType(saved.name),
            isSaf = false
        )
        val stack = _overlayStack.value
        _overlayStack.value = if (stack.lastOrNull() is OverlayScreen.MediaEditor) {
            stack.dropLast(1).dropLastWhile { it is OverlayScreen.Preview } + OverlayScreen.Preview(newEntry)
        } else {
            stack + OverlayScreen.Preview(newEntry)
        }
        reloadCurrentDirectory()
        refreshActiveCategoryIfAny()
        loadRecentImages()
        _internalStorage.value = storageRepo.getInternalStorageInfo()
        _messages.tryEmit("Tersimpan: ${saved.name}")
    }

    fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(MusicPlaybackService.EXTRA_OPEN_MUSIC_PLAYER, false)) {
            if (musicPlayer.state.value.currentTrack != null) {
                setShowFullMusicPlayer(true)
            }
            return
        }
        val action = intent.action ?: return
        if (action != Intent.ACTION_VIEW && action != Intent.ACTION_SEND) return

        val uri: Uri? = when (action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
            }
            else -> null
        }
        if (uri == null) return

        val autoExtract = intent.component?.className?.endsWith("ExtractArchiveAlias") == true
        val entry = MediaAndArchiveEngine.resolveExternalUriToEntry(
            context = getApplication(),
            uri = uri,
            fallbackMime = intent.type
        )
        when {
            autoExtract || MediaAndArchiveEngine.isArchiveFile(entry.name, entry.mimeType) -> {
                pushOverlay(OverlayScreen.ArchiveBrowser(entry, autoExtract = autoExtract))
            }
            entry.isAudio -> {
                playMusic(entry, listOf(entry))
            }
            else -> {
                pushOverlay(OverlayScreen.Preview(entry))
            }
        }
    }

    // Built-in Music Player controls
    fun playMusic(entry: FileEntry, queue: List<FileEntry> = listOf(entry)) {
        musicPlayer.playTrack(entry, queue)
    }

    fun toggleMusicPlayPause() = musicPlayer.togglePlayPause()

    fun playNextMusic() = musicPlayer.playNext()

    fun playPreviousMusic() = musicPlayer.playPrevious()

    fun seekMusic(positionMs: Long) = musicPlayer.seekTo(positionMs)

    fun toggleMusicShuffle() = musicPlayer.toggleShuffle()

    fun toggleMusicRepeatOne() = musicPlayer.toggleRepeatOne()

    fun setShowFullMusicPlayer(show: Boolean) {
        _showFullMusicPlayer.value = show
    }

    fun stopAndDismissMusic() {
        _showFullMusicPlayer.value = false
        musicPlayer.stopAndDismiss()
    }

    fun toggleFavoriteCurrentTrack() {
        val trackId = musicState.value.currentTrack?.id ?: return
        viewModelScope.launch {
            prefsRepo.toggleFavoriteTrack(trackId)
        }
    }

    // Zero-link Firestore In-App Updater + Admin Release Panel
    private val _updateState = MutableStateFlow(AppUpdateUiState())
    val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()
    private var updateDownloadJob: Job? = null

    val isAdminUser: StateFlow<Boolean> = authUser.map { user ->
        appReleaseRepo.isAdminUser(user)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = appReleaseRepo.isAdminUser(cloudBackupRepo.currentUser)
    )

    fun openAdminReleasePanel(activity: Activity) {
        val curUser = cloudBackupRepo.currentUser
        if (curUser != null) {
            if (appReleaseRepo.isAdminUser(curUser)) {
                _updateState.value = _updateState.value.copy(
                    showAdminDialog = true,
                    adminFeedback = null,
                    adminFeedbackIsError = false
                )
            } else {
                _messages.tryEmit("Akun ini bukan admin rilis KG Manager")
            }
            return
        }
        viewModelScope.launch {
            _messages.tryEmit("Silakan masuk dengan akun Google admin…")
            val result = cloudBackupRepo.signInWithGoogle(activity)
            result.onSuccess { signedUser ->
                if (appReleaseRepo.isAdminUser(signedUser)) {
                    _updateState.value = _updateState.value.copy(
                        showAdminDialog = true,
                        adminFeedback = null,
                        adminFeedbackIsError = false
                    )
                } else {
                    _messages.tryEmit("Akun ${signedUser.email ?: ""} bukan admin rilis")
                }
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Login admin dibatalkan")
            }
        }
    }

    fun dismissAdminDialog() {
        if (!_updateState.value.isAdminBusy) {
            _updateState.value = _updateState.value.copy(
                showAdminDialog = false,
                adminFeedback = null,
                adminFeedbackIsError = false,
                fetchedAdminDraft = null
            )
        }
    }

    fun dismissUpdateDialog() {
        if (!_updateState.value.isDownloading) {
            _updateState.value = _updateState.value.copy(showUpdateDialog = false)
        }
    }

    fun moveUpdateDownloadToBackground() {
        if (!_updateState.value.isDownloading) return
        _updateState.value = _updateState.value.copy(showUpdateDialog = false)
        _messages.tryEmit("Mengunduh pembaruan di latar belakang…")
    }

    fun cancelUpdateDownload() {
        val job = updateDownloadJob
        updateDownloadJob = null
        job?.cancel()
        val release = _updateState.value.availableRelease
        _updateState.value = _updateState.value.copy(
            isDownloading = false,
            downloadProgress = 0f,
            downloadedBytes = 0L,
            totalBytes = release?.apkSizeBytes ?: 0L,
            downloadedApk = null,
            isError = false,
            showUpdateDialog = false,
            statusMessage = release?.let { "Pembaruan tersedia: v${it.versionName}" }
        )
        _messages.tryEmit("Unduhan pembaruan dibatalkan")
    }

    fun openAvailableUpdateDialog() {
        if (_updateState.value.availableRelease != null) {
            _updateState.value = _updateState.value.copy(showUpdateDialog = true)
        }
    }

    fun checkForAppUpdate(isAutoCheck: Boolean = false) {
        if (_updateState.value.isChecking || _updateState.value.isDownloading) return

        if (!isAutoCheck) {
            _updateState.value = _updateState.value.copy(
                isChecking = true,
                isError = false,
                isUpToDate = false,
                statusMessage = null
            )
        }

        viewModelScope.launch {
            when (
                val result = AppUpdateChecker.checkForUpdate(
                    rawSourceUrl = AppUpdateChecker.DEFAULT_GITHUB_REPO_URL,
                    currentVersionName = BuildConfig.VERSION_NAME,
                    currentVersionCode = BuildConfig.VERSION_CODE
                )
            ) {
                is UpdateCheckResult.Success -> {
                    val release = result.release
                    when {
                        release.isNewer -> {
                            _updateState.value = _updateState.value.copy(
                                isChecking = false,
                                isUpToDate = false,
                                isError = false,
                                availableRelease = release,
                                downloadedApk = null,
                                showUpdateDialog = true,
                                statusMessage = "Tersedia versi baru v${release.versionName}!"
                            )
                        }
                        !isAutoCheck -> {
                            _updateState.value = _updateState.value.copy(
                                isChecking = false,
                                isUpToDate = true,
                                isError = false,
                                availableRelease = release,
                                downloadedApk = null,
                                showUpdateDialog = false,
                                statusMessage = "Sudah versi terbaru (v${BuildConfig.VERSION_NAME})"
                            )
                            _messages.tryEmit("KG Manager sudah versi terbaru")
                        }
                        else -> {
                            // Silent on startup when already up-to-date
                            _updateState.value = _updateState.value.copy(
                                availableRelease = release,
                                isUpToDate = true
                            )
                        }
                    }
                }
                is UpdateCheckResult.Error -> {
                    if (!isAutoCheck) {
                        _updateState.value = _updateState.value.copy(
                            isChecking = false,
                            isUpToDate = false,
                            isError = true,
                            statusMessage = "Gagal memeriksa pembaruan: ${result.message}"
                        )
                    }
                }
            }
        }
    }

    fun fetchAdminDraftFromGithub(rawGithubUrl: String) {
        val cleaned = rawGithubUrl.trim()
        if (cleaned.isEmpty() || _updateState.value.isAdminBusy) return
        _updateState.value = _updateState.value.copy(
            isAdminBusy = true,
            adminFeedback = "Mengambil info rilis terbaru dari GitHub…",
            adminFeedbackIsError = false
        )
        viewModelScope.launch {
            prefsRepo.setUpdateSourceUrl(cleaned)
            when (
                val res = AppUpdateChecker.checkForUpdate(
                    rawSourceUrl = cleaned,
                    currentVersionName = BuildConfig.VERSION_NAME,
                    currentVersionCode = BuildConfig.VERSION_CODE
                )
            ) {
                is UpdateCheckResult.Success -> {
                    val info = res.release
                    _updateState.value = _updateState.value.copy(
                        isAdminBusy = false,
                        fetchedAdminDraft = info,
                        adminFeedback = "Info v${info.versionName} berhasil dimuat. Cek lalu tekan Terbitkan Update.",
                        adminFeedbackIsError = false
                    )
                }
                is UpdateCheckResult.Error -> {
                    _updateState.value = _updateState.value.copy(
                        isAdminBusy = false,
                        adminFeedback = res.message,
                        adminFeedbackIsError = true
                    )
                }
            }
        }
    }

    fun inspectApkAndGenerateDraft(rawApkUrl: String, currentRoughNotes: String) {
        val cleanedUrl = rawApkUrl.trim()
        if (cleanedUrl.isEmpty() || _updateState.value.isAdminBusy) return
        _updateState.value = _updateState.value.copy(
            isAdminBusy = true,
            adminFeedback = "Membaca file APK dari tautan HTTPS…",
            adminFeedbackIsError = false
        )
        viewModelScope.launch {
            val inspectRes = AppUpdateChecker.inspectApkUrl(getApplication(), cleanedUrl)
            val inspected = inspectRes.getOrElse { err ->
                _updateState.value = _updateState.value.copy(
                    isAdminBusy = false,
                    adminFeedback = err.localizedMessage ?: "Gagal membaca tautan APK.",
                    adminFeedbackIsError = true
                )
                return@launch
            }

            // Immediately push real APK metadata (version/code/file/size) into the draft
            val currentDraft = _updateState.value.fetchedAdminDraft
            val baseDraft = UpdateReleaseInfo(
                versionName = inspected.versionName.ifBlank {
                    currentDraft?.versionName ?: _updateState.value.availableRelease?.versionName ?: BuildConfig.VERSION_NAME
                },
                versionCode = inspected.versionCode.takeIf { it > 0 }
                    ?: currentDraft?.versionCode?.takeIf { it > 0 }
                    ?: _updateState.value.availableRelease?.versionCode?.takeIf { it > 0 }
                    ?: (BuildConfig.VERSION_CODE + 1),
                changelog = currentRoughNotes.ifBlank { currentDraft?.changelog.orEmpty() },
                apkDownloadUrl = inspected.resolvedUrl,
                releasePageUrl = inspected.releasePageUrl ?: currentDraft?.releasePageUrl ?: inspected.resolvedUrl,
                apkFileName = inspected.fileName.ifBlank { currentDraft?.apkFileName.orEmpty() },
                apkSizeBytes = if (inspected.sizeBytes > 0L) inspected.sizeBytes else (currentDraft?.apkSizeBytes ?: 0L),
                isNewer = true
            )
            _updateState.value = _updateState.value.copy(
                fetchedAdminDraft = baseDraft,
                adminFeedback = if (inspected.readFromManifest) {
                    "APK terbaca (v${baseDraft.versionName}, kode ${baseDraft.versionCode}). Menyusun catatan update dengan AI…"
                } else {
                    "${inspected.note ?: "Manifest tidak terbaca langsung."} Menyusun catatan update dengan AI…"
                },
                adminFeedbackIsError = false
            )

            val aiRes = ReleaseNotesAiGenerator.generateReleaseNotes(
                appName = inspected.appLabel.ifBlank { "KG Manager" },
                currentVersionName = BuildConfig.VERSION_NAME,
                currentVersionCode = BuildConfig.VERSION_CODE,
                detectedVersionName = inspected.versionName,
                detectedVersionCode = inspected.versionCode,
                readFromManifest = inspected.readFromManifest,
                apkFileName = baseDraft.apkFileName,
                apkSizeBytes = baseDraft.apkSizeBytes,
                apkUrl = baseDraft.apkDownloadUrl.orEmpty(),
                existingNotesOrKeywords = currentRoughNotes,
                githubNotesHint = inspected.releaseNotesHint
            )

            aiRes.onSuccess { generated ->
                val finalVersionName = when {
                    inspected.readFromManifest && inspected.versionName.isNotBlank() -> inspected.versionName
                    generated.versionName.isNotBlank() -> generated.versionName
                    else -> baseDraft.versionName
                }
                val finalVersionCode = when {
                    inspected.readFromManifest && inspected.versionCode > 0 -> inspected.versionCode
                    generated.versionCode > 0 -> generated.versionCode
                    else -> baseDraft.versionCode
                }
                val finalDraft = baseDraft.copy(
                    versionName = finalVersionName,
                    versionCode = finalVersionCode,
                    changelog = generated.changelog
                )
                val statusMsg = if (inspected.readFromManifest) {
                    "Berhasil! Versi asli v$finalVersionName (kode $finalVersionCode) & catatan AI sudah terisi."
                } else {
                    "Catatan AI sudah terisi (${inspected.note ?: "periksa kembali versi & kode versi secara manual"})."
                }
                _updateState.value = _updateState.value.copy(
                    isAdminBusy = false,
                    fetchedAdminDraft = finalDraft,
                    adminFeedback = statusMsg,
                    adminFeedbackIsError = false
                )
            }.onFailure { err ->
                val prefix = if (inspected.readFromManifest) {
                    "Versi APK v${baseDraft.versionName} (kode ${baseDraft.versionCode}) sudah terisi, tetapi AI gagal: "
                } else {
                    "AI gagal membuat catatan: "
                }
                _updateState.value = _updateState.value.copy(
                    isAdminBusy = false,
                    fetchedAdminDraft = baseDraft,
                    adminFeedback = prefix + (err.localizedMessage ?: "Terjadi kesalahan."),
                    adminFeedbackIsError = true
                )
            }
        }
    }

    fun polishChangelogWithAi(
        versionName: String,
        versionCodeText: String,
        apkUrl: String,
        rawDraftNotes: String
    ) {
        if (_updateState.value.isAdminBusy) return
        _updateState.value = _updateState.value.copy(
            isAdminBusy = true,
            adminFeedback = "Merapikan catatan update dengan AI…",
            adminFeedbackIsError = false
        )
        viewModelScope.launch {
            val currentDraft = _updateState.value.fetchedAdminDraft
            val currentExisting = _updateState.value.availableRelease
            val parsedCode = versionCodeText.trim().toIntOrNull() ?: 0
            val aiRes = ReleaseNotesAiGenerator.generateReleaseNotes(
                appName = "KG Manager",
                currentVersionName = BuildConfig.VERSION_NAME,
                currentVersionCode = BuildConfig.VERSION_CODE,
                detectedVersionName = versionName.trim(),
                detectedVersionCode = parsedCode,
                readFromManifest = false,
                apkFileName = currentDraft?.apkFileName ?: currentExisting?.apkFileName.orEmpty(),
                apkSizeBytes = currentDraft?.apkSizeBytes ?: currentExisting?.apkSizeBytes ?: 0L,
                apkUrl = apkUrl.trim(),
                existingNotesOrKeywords = rawDraftNotes.trim(),
                githubNotesHint = ""
            )

            aiRes.onSuccess { generated ->
                val preservedApkUrl = apkUrl.trim().ifBlank {
                    currentDraft?.apkDownloadUrl ?: currentExisting?.apkDownloadUrl.orEmpty()
                }
                val finalDraft = UpdateReleaseInfo(
                    versionName = versionName.trim().ifBlank {
                        generated.versionName.ifBlank { currentDraft?.versionName ?: BuildConfig.VERSION_NAME }
                    },
                    versionCode = parsedCode.takeIf { it > 0 }
                        ?: generated.versionCode.takeIf { it > 0 }
                        ?: (BuildConfig.VERSION_CODE + 1),
                    changelog = generated.changelog,
                    apkDownloadUrl = preservedApkUrl.ifBlank { null },
                    releasePageUrl = currentDraft?.releasePageUrl ?: currentExisting?.releasePageUrl ?: preservedApkUrl.ifBlank { null },
                    apkFileName = currentDraft?.apkFileName ?: currentExisting?.apkFileName.orEmpty(),
                    apkSizeBytes = currentDraft?.apkSizeBytes ?: currentExisting?.apkSizeBytes ?: 0L,
                    isNewer = true
                )
                _updateState.value = _updateState.value.copy(
                    isAdminBusy = false,
                    fetchedAdminDraft = finalDraft,
                    adminFeedback = "Catatan update berhasil dirapikan dengan AI. Silakan cek sebelum diterbitkan.",
                    adminFeedbackIsError = false
                )
            }.onFailure { err ->
                _updateState.value = _updateState.value.copy(
                    isAdminBusy = false,
                    adminFeedback = err.localizedMessage ?: "Gagal merapikan catatan update dengan AI.",
                    adminFeedbackIsError = true
                )
            }
        }
    }

    fun publishAdminRelease(
        versionName: String,
        versionCode: Int,
        changelog: String,
        apkUrl: String,
        releasePageUrl: String,
        fileName: String,
        sizeBytes: Long
    ) {
        if (_updateState.value.isAdminBusy) return
        _updateState.value = _updateState.value.copy(
            isAdminBusy = true,
            adminFeedback = "Menerbitkan pembaruan ke semua pengguna…",
            adminFeedbackIsError = false
        )
        viewModelScope.launch {
            val res = appReleaseRepo.publishRelease(
                versionName = versionName,
                versionCode = versionCode,
                changelog = changelog,
                apkUrl = apkUrl,
                releasePageUrl = releasePageUrl,
                apkFileName = fileName,
                apkSizeBytes = sizeBytes
            )
            res.onSuccess {
                _updateState.value = _updateState.value.copy(
                    isAdminBusy = false,
                    showAdminDialog = false,
                    adminFeedback = null,
                    adminFeedbackIsError = false,
                    fetchedAdminDraft = null
                )
                _messages.tryEmit("Update v${versionName.removePrefix("v")} berhasil diterbitkan!")
                checkForAppUpdate(isAutoCheck = true)
            }.onFailure { err ->
                _updateState.value = _updateState.value.copy(
                    isAdminBusy = false,
                    adminFeedback = err.localizedMessage ?: "Gagal menerbitkan pembaruan.",
                    adminFeedbackIsError = true
                )
            }
        }
    }

    fun clearPublishedRelease() {
        if (_updateState.value.isAdminBusy) return
        _updateState.value = _updateState.value.copy(isAdminBusy = true, adminFeedback = null)
        viewModelScope.launch {
            appReleaseRepo.clearPublishedRelease().onSuccess {
                _updateState.value = _updateState.value.copy(
                    isAdminBusy = false,
                    showAdminDialog = false,
                    availableRelease = null,
                    downloadedApk = null,
                    fetchedAdminDraft = null,
                    statusMessage = "Tidak ada rilis aktif saat ini."
                )
                _messages.tryEmit("Rilis aktif berhasil dihapus")
            }.onFailure { err ->
                _updateState.value = _updateState.value.copy(
                    isAdminBusy = false,
                    adminFeedback = err.localizedMessage ?: "Gagal menghapus rilis.",
                    adminFeedbackIsError = true
                )
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val release = _updateState.value.availableRelease ?: return
        if (_updateState.value.isDownloading) return

        _updateState.value = _updateState.value.copy(
            isDownloading = true,
            downloadProgress = 0f,
            downloadedBytes = 0L,
            totalBytes = release.apkSizeBytes,
            isError = false,
            statusMessage = "Mengunduh v${release.versionName}…"
        )

        updateDownloadJob?.cancel()
        updateDownloadJob = viewModelScope.launch {
            try {
                when (
                    val dl = AppUpdateChecker.downloadApk(
                        context = getApplication(),
                        release = release
                    ) { progress, downloaded, total ->
                        if (_updateState.value.isDownloading) {
                            _updateState.value = _updateState.value.copy(
                                downloadProgress = progress,
                                downloadedBytes = downloaded,
                                totalBytes = total
                            )
                        }
                    }
                ) {
                    is ApkDownloadResult.Success -> {
                        _updateState.value = _updateState.value.copy(
                            isDownloading = false,
                            downloadProgress = 1f,
                            downloadedApk = dl.file,
                            showUpdateDialog = true,
                            isError = false,
                            statusMessage = "APK siap dipasang (v${release.versionName})"
                        )
                        installDownloadedApk(dl.file)
                    }
                    is ApkDownloadResult.Error -> {
                        val wasInBackground = !_updateState.value.showUpdateDialog
                        _updateState.value = _updateState.value.copy(
                            isDownloading = false,
                            isError = true,
                            showUpdateDialog = true,
                            statusMessage = dl.message
                        )
                        if (wasInBackground) {
                            _messages.tryEmit(dl.message)
                        }
                    }
                }
            } catch (_: CancellationException) {
                // State is already reset by cancelUpdateDownload().
            } finally {
                updateDownloadJob = null
            }
        }
    }

    fun installDownloadedApk(apkFile: java.io.File) {
        val res = AppUpdateChecker.launchApkInstaller(getApplication(), apkFile)
        res.onSuccess { launchedInstaller ->
            if (!launchedInstaller) {
                _messages.tryEmit("Izinkan 'Instal aplikasi tidak dikenal' lalu tekan Pasang Sekarang")
            }
        }.onFailure {
            _messages.tryEmit("Gagal membuka pemasang APK")
        }
    }

    fun openUpdateLinkInBrowser(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            getApplication<Application>().startActivity(intent)
        }.onFailure {
            _messages.tryEmit("Tidak dapat membuka browser")
        }
    }

    override fun onCleared() {
        super.onCleared()
        httpServer.stop()
        musicPlayer.release()
        TransferForegroundService.stop(getApplication())
    }
}
