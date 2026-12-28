package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.AppThemeMode
import com.example.data.model.NavTab
import com.example.data.model.OverlayScreen
import com.example.data.model.PendingClipboardMode
import com.example.ui.components.FloatingGlassNavBar
import com.example.ui.components.FloatingMusicPlayerBar
import com.example.ui.components.FullMusicPlayerDialog
import com.example.ui.components.KgTopBar
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.CategoryBrowserScreen
import com.example.ui.screens.CloudScreen
import com.example.ui.screens.ExplorerScreen
import com.example.ui.screens.FilePreviewScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SafeFolderScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShareScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.screens.WifiServerBottomSheet
import com.example.ui.state.KgManagerViewModel
import com.example.ui.theme.KgManagerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KgManagerRoot(activity = this)
        }
    }
}

@Composable
private fun KgManagerRoot(
    activity: ComponentActivity,
    vm: KgManagerViewModel = viewModel()
) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val currentTab by vm.currentTab.collectAsStateWithLifecycle()
    val overlayStack by vm.overlayStack.collectAsStateWithLifecycle()
    val hasAllFilesAccess by vm.hasAllFilesAccess.collectAsStateWithLifecycle()
    val internalStorage by vm.internalStorage.collectAsStateWithLifecycle()
    val sdCardStorage by vm.sdCardStorage.collectAsStateWithLifecycle()
    val recentImages by vm.recentImages.collectAsStateWithLifecycle()
    val cloudServices by vm.cloudServices.collectAsStateWithLifecycle()
    val explorerState by vm.explorer.collectAsStateWithLifecycle()
    val categoryFiles by vm.categoryFiles.collectAsStateWithLifecycle()
    val categorySortMode by vm.categorySortMode.collectAsStateWithLifecycle()
    val isCategoryLoading by vm.isCategoryLoading.collectAsStateWithLifecycle()
    val scannerResult by vm.scannerResult.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val searchResults by vm.searchResults.collectAsStateWithLifecycle()
    val isSearching by vm.isSearching.collectAsStateWithLifecycle()
    val trashItems by vm.trashItems.collectAsStateWithLifecycle()
    val safeVaultItems by vm.safeVaultItems.collectAsStateWithLifecycle()
    val isVaultUnlocked by vm.isVaultUnlocked.collectAsStateWithLifecycle()
    val serverStatus by vm.serverStatus.collectAsStateWithLifecycle()
    val showServerSheet by vm.showServerSheet.collectAsStateWithLifecycle()
    val musicState by vm.musicState.collectAsStateWithLifecycle()
    val showFullMusicPlayer by vm.showFullMusicPlayer.collectAsStateWithLifecycle()
    val authUser by vm.authUser.collectAsStateWithLifecycle()
    val backupState by vm.backupState.collectAsStateWithLifecycle()
    val isAuthLoading by vm.isAuthLoading.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val systemDark = isSystemInDarkTheme()
    val effectiveDarkMode = when (prefs.themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    // Sync system bar icon contrast with Light / Dark Liquid Glass mode
    SideEffect {
        val barStyle = if (effectiveDarkMode) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        }
        activity.enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
    }

    // Refresh permissions & storage stats when returning from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshSystemState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        vm.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val safPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            vm.openSafTree(uri)
            if (currentTab != NavTab.FILES) {
                vm.selectTab(NavTab.FILES)
            }
        }
    }

    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        vm.refreshSystemState()
    }

    val requestAllFilesAccess: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appIntent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            runCatching { context.startActivity(appIntent) }.onFailure {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
            }
        } else {
            legacyPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }

    val activeOverlay = overlayStack.lastOrNull()

    // Back handling when in sub-folders of Files tab
    BackHandler(enabled = activeOverlay == null && currentTab == NavTab.FILES && explorerState.pathStack.size > 1) {
        vm.navigateUpInExplorer()
    }

    KgManagerTheme(
        darkTheme = effectiveDarkMode,
        enableGlassBlur = prefs.enableGlassBlur,
        fontStyle = prefs.fontStyle
    ) {
        LiquidGlassBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                KgTopBar(
                    themeMode = prefs.themeMode,
                    onSelectThemeMode = vm::setThemeMode,
                    showSearchButton = activeOverlay == null && currentTab == NavTab.HOME,
                    onSearchClick = { vm.pushOverlay(OverlayScreen.Search) }
                )

                Box(modifier = Modifier.weight(1f)) {
                    if (activeOverlay != null) {
                        AnimatedContent(
                            targetState = activeOverlay,
                            transitionSpec = {
                                (fadeIn(tween(220, delayMillis = 50, easing = FastOutSlowInEasing)) +
                                    slideInVertically(tween(220, delayMillis = 50, easing = FastOutSlowInEasing)) { it / 28 }) togetherWith
                                    fadeOut(tween(110, easing = FastOutSlowInEasing))
                            },
                            label = "overlay_transition"
                        ) { screen ->
                            when (screen) {
                                is OverlayScreen.CategoryBrowser -> CategoryBrowserScreen(
                                    category = screen.category,
                                    files = categoryFiles,
                                    sortMode = categorySortMode,
                                    isLoading = isCategoryLoading,
                                    hasAllFilesAccess = hasAllFilesAccess,
                                    isGridMode = prefs.isGridMode,
                                    onBack = vm::popOverlay,
                                    onChangeSortMode = vm::setCategorySortMode,
                                    onRequestAllFilesAccess = requestAllFilesAccess,
                                    onEntryClick = { entry ->
                                        if (entry.isAudio) {
                                            vm.playMusic(entry, categoryFiles)
                                        } else {
                                            vm.pushOverlay(OverlayScreen.Preview(entry))
                                        }
                                    },
                                    onMoveToTrash = { vm.moveToTrash(listOf(it)) },
                                    onShare = { vm.shareEntries(listOf(it)) }
                                )
                                OverlayScreen.Share -> ShareScreen(
                                    storageRepo = vm.storageRepo,
                                    serverStatus = serverStatus,
                                    hasAllFilesAccess = hasAllFilesAccess,
                                    onRequestAllFilesAccess = requestAllFilesAccess,
                                    onStartSelectionShare = vm::startQrSelectionShare,
                                    onStopServer = vm::stopTransferServer,
                                    onOpenScanner = { vm.pushOverlay(OverlayScreen.Scanner) },
                                    onOpenWifiBrowser = { vm.setShowServerSheet(true) },
                                    onBack = vm::popOverlay
                                )
                                OverlayScreen.Scanner -> ScannerScreen(
                                    result = scannerResult,
                                    hasAllFilesAccess = hasAllFilesAccess,
                                    onBack = vm::popOverlay,
                                    onRequestAllFilesAccess = requestAllFilesAccess,
                                    onRunScan = vm::runStorageScan,
                                    onTrashFiles = vm::moveScannedFilesToTrash
                                )
                                OverlayScreen.SafeFolder -> SafeFolderScreen(
                                    isPinConfigured = prefs.isPinConfigured,
                                    isUnlocked = isVaultUnlocked,
                                    vaultItems = safeVaultItems,
                                    onBack = vm::popOverlay,
                                    onSetupPin = vm::setupVaultPin,
                                    onVerifyPin = vm::verifyVaultPin,
                                    onResetPin = vm::resetVaultPin,
                                    onRestoreItem = vm::restoreVaultItem,
                                    onDeleteItem = vm::deleteVaultItem
                                )
                                OverlayScreen.Trash -> TrashScreen(
                                    trashItems = trashItems,
                                    onBack = vm::popOverlay,
                                    onRestore = vm::restoreTrashItem,
                                    onDeletePermanently = vm::deleteTrashItemPermanently,
                                    onEmptyTrash = vm::emptyTrash
                                )
                                OverlayScreen.Cloud -> CloudScreen(
                                    services = cloudServices,
                                    currentUser = authUser,
                                    backupState = backupState,
                                    isAuthLoading = isAuthLoading,
                                    onSignInWithGoogle = { vm.signInWithGoogle(activity) },
                                    onSignOut = vm::signOutGoogle,
                                    onQuickBackupRecent = vm::backupRecentToCloud,
                                    onDeleteBackup = vm::deleteCloudBackup,
                                    onBack = vm::popOverlay
                                )
                                OverlayScreen.Search -> SearchScreen(
                                    query = searchQuery,
                                    results = searchResults,
                                    isSearching = isSearching,
                                    hasAllFilesAccess = hasAllFilesAccess,
                                    onQueryChange = vm::updateSearchQuery,
                                    onBack = vm::popOverlay,
                                    onEntryClick = { entry ->
                                        if (entry.isDirectory) {
                                            vm.selectTab(NavTab.FILES)
                                            vm.openLocalDirectory(entry.path)
                                        } else if (entry.isAudio) {
                                            vm.playMusic(entry, searchResults)
                                        } else {
                                            vm.pushOverlay(OverlayScreen.Preview(entry))
                                        }
                                    },
                                    onMoveToTrash = { vm.moveToTrash(listOf(it)) }
                                )
                                is OverlayScreen.Preview -> FilePreviewScreen(
                                    entry = screen.entry,
                                    readTextPreview = vm.storageRepo::readTextPreview,
                                    onBack = vm::popOverlay,
                                    onOpenWithSystem = vm::openWithSystem,
                                    onShare = { vm.shareEntries(listOf(it)) },
                                    onMoveToSafeVault = { vm.moveToSafeVault(listOf(it)) },
                                    onMoveToTrash = { vm.moveToTrash(listOf(it)) }
                                )
                            }
                        }
                    } else {
                        // Clean sequential non-overlapping transition (fixes ghost overlap between Setelan & Tentang)
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = {
                                (fadeIn(tween(210, delayMillis = 65, easing = FastOutSlowInEasing)) +
                                    slideInVertically(tween(210, delayMillis = 65, easing = FastOutSlowInEasing)) { it / 32 }) togetherWith
                                    (fadeOut(tween(100, easing = FastOutSlowInEasing)) +
                                        slideOutVertically(tween(100, easing = FastOutSlowInEasing)) { -it / 48 })
                            },
                            label = "tab_transition"
                        ) { tab ->
                            when (tab) {
                                NavTab.HOME -> HomeScreen(
                                    internalStorage = internalStorage,
                                    sdCardStorage = sdCardStorage,
                                    recentImages = recentImages,
                                    trashCount = trashItems.size,
                                    vaultCount = safeVaultItems.size,
                                    onCategoryClick = { vm.pushOverlay(OverlayScreen.CategoryBrowser(it)) },
                                    onRecentImageClick = { vm.pushOverlay(OverlayScreen.Preview(it)) },
                                    onInternalStorageClick = {
                                        vm.selectTab(NavTab.FILES)
                                        if (hasAllFilesAccess) {
                                            vm.openLocalDirectory(vm.storageRepo.getPrimaryStorageRoot().absolutePath, resetStack = true)
                                        }
                                    },
                                    onSdCardClick = {
                                        if (sdCardStorage.isAvailable && sdCardStorage.path.isNotBlank()) {
                                            vm.selectTab(NavTab.FILES)
                                            vm.openLocalDirectory(sdCardStorage.path, resetStack = true)
                                        } else {
                                            safPickerLauncher.launch(null)
                                        }
                                    },
                                    onCloudClick = { vm.pushOverlay(OverlayScreen.Cloud) },
                                    onShareClick = { vm.pushOverlay(OverlayScreen.Share) },
                                    onScannerClick = { vm.pushOverlay(OverlayScreen.Scanner) },
                                    onSafeFolderClick = { vm.pushOverlay(OverlayScreen.SafeFolder) },
                                    onTrashClick = { vm.pushOverlay(OverlayScreen.Trash) },
                                    onOpenSafPicker = { safPickerLauncher.launch(null) },
                                    onOpenServerSheet = { vm.setShowServerSheet(true) },
                                    onEmptyTrash = vm::emptyTrash
                                )
                                NavTab.FILES -> ExplorerScreen(
                                    state = explorerState,
                                    hasAllFilesAccess = hasAllFilesAccess,
                                    isGridMode = prefs.isGridMode,
                                    showHiddenFiles = prefs.showHiddenFiles,
                                    isServerRunning = serverStatus.isRunning,
                                    onBack = {
                                        if (!vm.navigateUpInExplorer()) vm.selectTab(NavTab.HOME)
                                    },
                                    onToggleGrid = vm::setGridMode,
                                    onToggleHidden = vm::toggleShowHidden,
                                    onUpdateSort = vm::updateSort,
                                    onRequestAllFilesAccess = requestAllFilesAccess,
                                    onPickSafFolder = { safPickerLauncher.launch(null) },
                                    onJumpBreadcrumb = vm::jumpToStackIndex,
                                    onEntryClick = vm::openEntry,
                                    onToggleSelect = vm::toggleSelection,
                                    onClearSelection = vm::clearSelection,
                                    onCreateFolder = vm::createFolder,
                                    onRenameEntry = vm::renameEntry,
                                    onCopyEntries = { vm.stageClipboard(it, PendingClipboardMode.COPY) },
                                    onMoveEntries = { vm.stageClipboard(it, PendingClipboardMode.MOVE) },
                                    onPasteClipboard = vm::pasteClipboard,
                                    onClearClipboard = vm::clearClipboard,
                                    onTrashEntries = vm::moveToTrash,
                                    onSafeVaultEntries = vm::moveToSafeVault,
                                    onZipEntries = vm::zipSelectedEntries,
                                    onExtractArchive = vm::extractArchive,
                                    onShareEntries = vm::shareEntries,
                                    onOpenWithSystem = vm::openWithSystem,
                                    onOpenServerSheet = { vm.setShowServerSheet(true) }
                                )
                                NavTab.SETTINGS -> SettingsScreen(
                                    preferences = prefs,
                                    effectiveDarkMode = effectiveDarkMode,
                                    hasAllFilesAccess = hasAllFilesAccess,
                                    serverStatus = serverStatus,
                                    onSelectThemeMode = vm::setThemeMode,
                                    onToggleDarkMode = vm::setDarkMode,
                                    onToggleHidden = vm::setShowHidden,
                                    onToggleGrid = vm::setGridMode,
                                    onToggleGlassBlur = vm::setGlassBlur,
                                    onToggleSlidingCapsule = vm::setSlidingCapsule,
                                    onSelectFontStyle = vm::setFontStyle,
                                    onRequestAllFilesAccess = requestAllFilesAccess,
                                    onOpenServerSheet = { vm.setShowServerSheet(true) },
                                    onOpenSafeFolder = { vm.pushOverlay(OverlayScreen.SafeFolder) }
                                )
                                NavTab.ABOUT -> AboutScreen(
                                    versionName = BuildConfig.VERSION_NAME
                                )
                            }
                        }
                    }
                }
            }

            val isCurrentFavorite = musicState.currentTrack?.id?.let { it in prefs.favoriteTrackIds } == true
            val isMusicBarVisible = musicState.isVisible && musicState.currentTrack != null

            // Floating Liquid Glass Now-Playing Mini Music Player Pill (matches user reference)
            FloatingMusicPlayerBar(
                state = musicState,
                isFavorite = isCurrentFavorite,
                bottomInset = if (activeOverlay == null) 94.dp else 16.dp,
                onBarClick = { vm.setShowFullMusicPlayer(true) },
                onToggleFavorite = vm::toggleFavoriteCurrentTrack,
                onTogglePlayPause = vm::toggleMusicPlayPause,
                onNext = vm::playNextMusic,
                modifier = Modifier.align(Alignment.BottomCenter)
            )

            // Floating Liquid Glass Pill Bottom Navigation Bar
            if (activeOverlay == null) {
                FloatingGlassNavBar(
                    currentTab = currentTab,
                    enableSlidingCapsule = prefs.enableSlidingCapsule,
                    onSelectTab = vm::selectTab,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        bottom = when {
                            activeOverlay == null && isMusicBarVisible -> 170.dp
                            activeOverlay == null -> 96.dp
                            isMusicBarVisible -> 90.dp
                            else -> 20.dp
                        }
                    )
            )

            if (showFullMusicPlayer && musicState.currentTrack != null) {
                FullMusicPlayerDialog(
                    state = musicState,
                    isFavorite = isCurrentFavorite,
                    onDismiss = { vm.setShowFullMusicPlayer(false) },
                    onToggleFavorite = vm::toggleFavoriteCurrentTrack,
                    onToggleShuffle = vm::toggleMusicShuffle,
                    onToggleRepeat = vm::toggleMusicRepeatOne,
                    onPrevious = vm::playPreviousMusic,
                    onTogglePlayPause = vm::toggleMusicPlayPause,
                    onNext = vm::playNextMusic,
                    onSeek = vm::seekMusic,
                    onStopAndClose = vm::stopAndDismissMusic
                )
            }

            if (showServerSheet) {
                WifiServerBottomSheet(
                    status = serverStatus,
                    onToggleServer = vm::toggleHttpServer,
                    onCopiedMessage = {
                        android.widget.Toast.makeText(
                            context,
                            "Alamat server disalin",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                        vm.setShowServerSheet(false)
                    },
                    onDismiss = { vm.setShowServerSheet(false) }
                )
            }
        }
    }
}
