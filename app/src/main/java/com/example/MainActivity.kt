package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import com.example.data.model.AppMotionLevel
import com.example.ui.theme.KgMotion
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.media.MusicPlaybackService
import com.example.data.model.AppThemeMode
import com.example.data.model.FileCategory
import com.example.data.model.NavTab
import com.example.data.model.OverlayScreen
import com.example.data.model.PendingClipboardMode
import com.example.data.repository.MediaAndArchiveEngine
import com.example.ui.components.DockMetrics
import com.example.ui.components.FileMenuActions
import com.example.ui.components.FloatingGlassNavBar
import com.example.ui.components.FloatingMusicPlayerBar
import com.example.ui.components.FullMusicPlayerDialog
import com.example.ui.components.KgTopBar
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LocalBottomBarClearance
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.components.getVaultBiometricStatus
import com.example.ui.components.openBiometricEnrollSettings
import com.example.ui.components.rememberBottomBarCollapseState
import com.example.ui.components.showVaultBiometricPrompt
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.ArchiveBrowserScreen
import com.example.ui.screens.CategoryBrowserScreen
import com.example.ui.screens.CloudScreen
import com.example.ui.screens.ExplorerScreen
import com.example.ui.screens.FilePreviewScreen
import com.example.ui.screens.FullscreenMediaViewer
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InstalledAppsScreen
import com.example.ui.screens.MediaEditorScreen
import com.example.ui.screens.SafeFolderScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShareScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.screens.WifiServerBottomSheet
import com.example.ui.state.KgManagerViewModel
import com.example.ui.theme.KgManagerTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class MainActivity : FragmentActivity() {
    private val pendingIntentFlow = MutableStateFlow<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            pendingIntentFlow.value = intent
        }
        setContent {
            val incomingIntent by pendingIntentFlow.collectAsStateWithLifecycle()
            KgManagerRoot(
                activity = this,
                incomingIntent = incomingIntent,
                onIntentConsumed = { pendingIntentFlow.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingIntentFlow.value = intent
    }
}

/**
 * Root shell collects ONLY lightweight structural state (theme, active tab, overlay stack, sheets).
 * High-frequency flows (music playback ticks, file lists, search results, storage stats) are scoped
 * inside isolated leaf host composables so animations and capsule slides never trigger root recompositions.
 */
@Composable
private fun KgManagerRoot(
    activity: ComponentActivity,
    incomingIntent: Intent?,
    onIntentConsumed: () -> Unit,
    vm: KgManagerViewModel = viewModel()
) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val currentTab by vm.currentTab.collectAsStateWithLifecycle()
    val overlayStack by vm.overlayStack.collectAsStateWithLifecycle()
    val showServerSheet by vm.showServerSheet.collectAsStateWithLifecycle()
    val showFullMusicPlayer by vm.showFullMusicPlayer.collectAsStateWithLifecycle()

    val isMusicVisibleFlow = remember(vm) {
        vm.musicState.map { it.isVisible && it.currentTrack != null }.distinctUntilChanged()
    }
    val isMusicBarVisible by isMusicVisibleFlow.collectAsStateWithLifecycle(initialValue = false)

    LaunchedEffect(incomingIntent) {
        if (incomingIntent != null) {
            vm.handleIncomingIntent(incomingIntent)
            onIntentConsumed()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val systemDark = isSystemInDarkTheme()
    val effectiveDarkMode = when (prefs.themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val activeOverlay = overlayStack.lastOrNull()
    val isFullscreenOverlay = activeOverlay is OverlayScreen.MediaEditor ||
        (activeOverlay is OverlayScreen.Preview && (activeOverlay.entry.isImage || activeOverlay.entry.isVideo))
    val showMiniMusicPill = activeOverlay == null ||
        (activeOverlay is OverlayScreen.CategoryBrowser && activeOverlay.category == FileCategory.AUDIO)

    SideEffect {
        val barStyle = if (effectiveDarkMode || isFullscreenOverlay) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        }
        activity.enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshSystemState(force = true)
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
            if (vm.currentTab.value != NavTab.FILES) {
                vm.selectTab(NavTab.FILES)
            }
        }
    }

    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        vm.refreshSystemState(force = true)
    }

    var askedNotifPermission by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && isMusicBarVisible) {
            MusicPlaybackService.sync(context)
        }
    }

    LaunchedEffect(isMusicBarVisible) {
        if (isMusicBarVisible && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                MusicPlaybackService.sync(context)
            } else if (!askedNotifPermission) {
                askedNotifPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val requestAllFilesAccess: () -> Unit = remember(context) {
        {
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
    }

    val launchSafPicker: () -> Unit = remember { { safPickerLauncher.launch(null) } }

    val collapseState = rememberBottomBarCollapseState(triggerThreshold = 10.dp)
    val canCollapseBottomBar = activeOverlay == null && isMusicBarVisible
    collapseState.isInstantMode = prefs.motionLevel == AppMotionLevel.OFF
    LaunchedEffect(canCollapseBottomBar) {
        collapseState.updateEnabled(canCollapseBottomBar)
    }
    LaunchedEffect(currentTab, activeOverlay) {
        collapseState.expand(force = true)
    }
    val navBarInsetDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomClearance = navBarInsetDp + when {
        activeOverlay == null && isMusicBarVisible ->
            DockMetrics.MiniBottomMarginWithNav + DockMetrics.MiniExpandedHeight + 22.dp
        activeOverlay == null ->
            DockMetrics.NavBottomMargin + DockMetrics.NavHeight + 22.dp
        showMiniMusicPill && isMusicBarVisible ->
            DockMetrics.MiniBottomMarginSolo + DockMetrics.MiniExpandedHeight + 22.dp
        else -> 28.dp
    }

    KgManagerTheme(
        darkTheme = effectiveDarkMode,
        enableGlassBlur = prefs.enableGlassBlur,
        fontStyle = prefs.fontStyle,
        motionLevel = prefs.motionLevel
    ) {
        CompositionLocalProvider(LocalBottomBarClearance provides bottomClearance) {
            LiquidGlassBackground {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (isFullscreenOverlay) Modifier else Modifier.statusBarsPadding())
                ) {
                    if (!isFullscreenOverlay) {
                        KgTopBar(
                            themeMode = prefs.themeMode,
                            onSelectThemeMode = vm::setThemeMode,
                            showSearchButton = false,
                            onSearchClick = { vm.pushOverlay(OverlayScreen.Search) }
                        )
                    }

                    val tabStateHolder = rememberSaveableStateHolder()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .nestedScroll(collapseState.nestedScrollConnection)
                    ) {
                        if (activeOverlay != null) {
                            val inMs = KgMotion.durationFor(prefs.motionLevel, 380)
                            val outMs = KgMotion.exitDurationFor(prefs.motionLevel, 190)
                            AnimatedContent(
                                targetState = activeOverlay,
                                transitionSpec = {
                                    if (prefs.motionLevel == AppMotionLevel.OFF) {
                                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                    } else {
                                        (fadeIn(tween(inMs, easing = KgMotion.CascadeOut)) +
                                            slideInVertically(tween(inMs, easing = KgMotion.CascadeOut)) { it / 20 } +
                                            scaleIn(tween(inMs, easing = KgMotion.CascadeOut), initialScale = 0.972f)) togetherWith
                                            (fadeOut(tween(outMs, easing = KgMotion.NaturalOut)) +
                                                scaleOut(tween(outMs, easing = KgMotion.NaturalOut), targetScale = 0.985f))
                                    }
                                },
                                label = "overlay_transition"
                            ) { screen ->
                                ActiveOverlayHost(
                                    screen = screen,
                                    activity = activity,
                                    vm = vm,
                                    requestAllFilesAccess = requestAllFilesAccess
                                )
                            }
                        } else {
                            val crossfadeMs = if (prefs.motionLevel == AppMotionLevel.OFF) 0 else 100
                            // Preserves each tab's scroll/UI state across switches; never recomposes while capsule is dragged
                            AnimatedContent(
                                targetState = currentTab,
                                transitionSpec = {
                                    fadeIn(tween(durationMillis = crossfadeMs)) togetherWith
                                        fadeOut(tween(durationMillis = crossfadeMs))
                                },
                                label = "tab_transition"
                            ) { tab ->
                                tabStateHolder.SaveableStateProvider(key = tab) {
                                    when (tab) {
                                        NavTab.HOME -> HomeTabHost(
                                            vm = vm,
                                            onOpenSafPicker = launchSafPicker
                                        )
                                        NavTab.FILES -> FilesTabHost(
                                            vm = vm,
                                            requestAllFilesAccess = requestAllFilesAccess,
                                            onPickSafFolder = launchSafPicker
                                        )
                                        NavTab.SETTINGS -> SettingsTabHost(
                                            vm = vm,
                                            effectiveDarkMode = effectiveDarkMode,
                                            requestAllFilesAccess = requestAllFilesAccess
                                        )
                                        NavTab.ABOUT -> AboutTabHost(
                                            activity = activity,
                                            vm = vm
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Navigation capsule + separate circular Search button sit BEHIND the collapsing mini player
                if (activeOverlay == null) {
                    FloatingGlassNavBar(
                        currentTab = currentTab,
                        enableSlidingCapsule = prefs.enableSlidingCapsule,
                        onSelectTab = vm::selectTab,
                        collapseProgress = { collapseState.progress },
                        onSearchClick = { vm.pushOverlay(OverlayScreen.Search) },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                // Mini player sits IN FRONT of the navigation capsule and collapses smoothly down onto it
                if (showMiniMusicPill) {
                    FloatingMusicPlayerHost(
                        vm = vm,
                        bottomInset = if (activeOverlay == null) DockMetrics.NavBottomMargin else DockMetrics.MiniBottomMarginSolo,
                        collapseTravelDp = if (activeOverlay == null) {
                            DockMetrics.MiniBottomMarginWithNav - DockMetrics.NavBottomMargin
                        } else 0.dp,
                        collapseProgress = { if (activeOverlay == null) collapseState.progress else 0f },
                        onCollapsedHomeClick = { collapseState.expand() },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            bottom = navBarInsetDp + when {
                                isFullscreenOverlay -> 88.dp
                                activeOverlay == null && isMusicBarVisible ->
                                    DockMetrics.MiniBottomMarginWithNav + DockMetrics.MiniExpandedHeight + 12.dp
                                activeOverlay == null ->
                                    DockMetrics.NavBottomMargin + DockMetrics.NavHeight + 12.dp
                                showMiniMusicPill && isMusicBarVisible ->
                                    DockMetrics.MiniBottomMarginSolo + DockMetrics.MiniExpandedHeight + 12.dp
                                else -> 20.dp
                            }
                        )
                )

                if (showFullMusicPlayer) {
                    FullMusicPlayerHost(vm = vm)
                }

                if (showServerSheet) {
                    WifiServerSheetHost(vm = vm)
                }

                UpdatePopupHost(vm = vm)
            }
        }
    }
}

@Composable
private fun HomeTabHost(
    vm: KgManagerViewModel,
    onOpenSafPicker: () -> Unit
) {
    val hasAllFilesAccess by vm.hasAllFilesAccess.collectAsStateWithLifecycle()
    val internalStorage by vm.internalStorage.collectAsStateWithLifecycle()
    val sdCardStorage by vm.sdCardStorage.collectAsStateWithLifecycle()
    val recentImages by vm.recentImages.collectAsStateWithLifecycle()
    val trashItems by vm.trashItems.collectAsStateWithLifecycle()
    val safeVaultItems by vm.safeVaultItems.collectAsStateWithLifecycle()

    HomeScreen(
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
                onOpenSafPicker()
            }
        },
        onCloudClick = { vm.pushOverlay(OverlayScreen.Cloud) },
        onShareClick = { vm.pushOverlay(OverlayScreen.Share) },
        onScannerClick = { vm.pushOverlay(OverlayScreen.Scanner) },
        onSafeFolderClick = { vm.pushOverlay(OverlayScreen.SafeFolder) },
        onTrashClick = { vm.pushOverlay(OverlayScreen.Trash) },
        onOpenSafPicker = onOpenSafPicker,
        onOpenServerSheet = { vm.setShowServerSheet(true) },
        onEmptyTrash = vm::emptyTrash
    )
}

@Composable
private fun FilesTabHost(
    vm: KgManagerViewModel,
    requestAllFilesAccess: () -> Unit,
    onPickSafFolder: () -> Unit
) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val explorerState by vm.explorer.collectAsStateWithLifecycle()
    val hasAllFilesAccess by vm.hasAllFilesAccess.collectAsStateWithLifecycle()
    val serverStatus by vm.serverStatus.collectAsStateWithLifecycle()

    BackHandler(enabled = explorerState.pathStack.size > 1) {
        vm.navigateUpInExplorer()
    }

    ExplorerScreen(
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
        onPickSafFolder = onPickSafFolder,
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
        onShareEntries = vm::shareEntries,
        onOpenServerSheet = { vm.setShowServerSheet(true) },
        fileMenuActions = remember(vm) {
            FileMenuActions(
                primaryStorageRoot = vm.primaryStorageRoot(),
                onInstallApk = vm::installApk,
                onViewArchive = vm::viewArchiveContents,
                onExtractHere = vm::extractArchiveHere,
                onExtractToSubfolder = vm::extractArchiveToSubfolder,
                onExtractToFolder = vm::extractArchiveToFolder,
                onTestArchive = vm::testArchive,
                onQuickZip = vm::compressEntryQuickZip,
                onCustomZip = { entry, zipName -> vm.zipSelectedEntries(listOf(entry), zipName) },
                onRename = vm::renameEntry,
                onDeleteToTrash = { vm.moveToTrash(listOf(it)) },
                onShare = { vm.shareEntries(listOf(it)) },
                onStageCopy = { vm.stageClipboard(listOf(it), PendingClipboardMode.COPY) },
                onStageCut = { vm.stageClipboard(listOf(it), PendingClipboardMode.MOVE) },
                onToggleSelect = vm::toggleSelection,
                onCreateArchive = vm::createArchiveWithOptions
            )
        }
    )
}

@Composable
private fun SettingsTabHost(
    vm: KgManagerViewModel,
    effectiveDarkMode: Boolean,
    requestAllFilesAccess: () -> Unit
) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val hasAllFilesAccess by vm.hasAllFilesAccess.collectAsStateWithLifecycle()
    val serverStatus by vm.serverStatus.collectAsStateWithLifecycle()

    SettingsScreen(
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
        onSelectMotionLevel = vm::setMotionLevel,
        onRequestAllFilesAccess = requestAllFilesAccess,
        onOpenServerSheet = { vm.setShowServerSheet(true) },
        onOpenSafeFolder = { vm.pushOverlay(OverlayScreen.SafeFolder) }
    )
}

@Composable
private fun AboutTabHost(
    activity: ComponentActivity,
    vm: KgManagerViewModel
) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val updateState by vm.updateState.collectAsStateWithLifecycle()
    val isAdminSignedIn by vm.isAdminUser.collectAsStateWithLifecycle()

    AboutScreen(
        versionName = BuildConfig.VERSION_NAME,
        versionCode = BuildConfig.VERSION_CODE,
        isAdminSignedIn = isAdminSignedIn,
        savedGithubUrl = prefs.updateSourceUrl,
        updateState = updateState,
        onCheckUpdateClick = { vm.checkForAppUpdate(isAutoCheck = false) },
        onAdminClick = { vm.openAdminReleasePanel(activity) },
        onDismissAdminDialog = vm::dismissAdminDialog,
        onFetchFromGithub = vm::fetchAdminDraftFromGithub,
        onInspectApkAndAi = vm::inspectApkAndGenerateDraft,
        onPolishChangelogWithAi = vm::polishChangelogWithAi,
        onPublishRelease = vm::publishAdminRelease,
        onClearPublishedRelease = vm::clearPublishedRelease,
        onOpenAvailableUpdateDialog = vm::openAvailableUpdateDialog
    )
}

@Composable
private fun UpdatePopupHost(vm: KgManagerViewModel) {
    val updateState by vm.updateState.collectAsStateWithLifecycle()
    val release = updateState.availableRelease ?: return
    if (!updateState.showUpdateDialog) return

    UpdateAvailableDialog(
        currentVersionName = BuildConfig.VERSION_NAME,
        release = release,
        isDownloading = updateState.isDownloading,
        downloadProgress = updateState.downloadProgress,
        downloadedBytes = updateState.downloadedBytes,
        totalBytes = updateState.totalBytes,
        downloadedApk = updateState.downloadedApk,
        errorMessage = if (updateState.isError) updateState.statusMessage else null,
        onDownloadAndInstall = vm::downloadAndInstallUpdate,
        onInstallNow = vm::installDownloadedApk,
        onCancelDownload = vm::cancelUpdateDownload,
        onMoveToBackground = vm::moveUpdateDownloadToBackground,
        onOpenInBrowser = vm::openUpdateLinkInBrowser,
        onDismiss = vm::dismissUpdateDialog
    )
}

@Composable
private fun ActiveOverlayHost(
    screen: OverlayScreen,
    activity: ComponentActivity,
    vm: KgManagerViewModel,
    requestAllFilesAccess: () -> Unit
) {
    when (screen) {
        is OverlayScreen.CategoryBrowser -> {
            if (screen.category == FileCategory.APPS) {
                val installedApps by vm.installedApps.collectAsStateWithLifecycle()
                val isAppsLoading by vm.isInstalledAppsLoading.collectAsStateWithLifecycle()
                val appFilter by vm.appFilterMode.collectAsStateWithLifecycle()
                val appSort by vm.categorySortMode.collectAsStateWithLifecycle()
                LaunchedEffect(Unit) {
                    vm.loadInstalledApps(force = false)
                }
                InstalledAppsScreen(
                    apps = installedApps,
                    isLoading = isAppsLoading,
                    filterMode = appFilter,
                    sortMode = appSort,
                    onChangeFilter = vm::setAppFilterMode,
                    onChangeSortMode = vm::setCategorySortMode,
                    onRefresh = { vm.loadInstalledApps(force = true) },
                    onLaunchApp = vm::launchInstalledApp,
                    onExtractApk = vm::extractInstalledAppApk,
                    onShareApk = vm::shareInstalledAppApk,
                    onOpenAppInfo = vm::openInstalledAppInfo,
                    onUninstallApp = vm::uninstallInstalledApp,
                    onBack = vm::popOverlay
                )
            } else {
                val prefs by vm.preferences.collectAsStateWithLifecycle()
                val hasAllFilesAccess by vm.hasAllFilesAccess.collectAsStateWithLifecycle()
                val categoryFiles by vm.categoryFiles.collectAsStateWithLifecycle()
                val categorySortMode by vm.categorySortMode.collectAsStateWithLifecycle()
                val isCategoryLoading by vm.isCategoryLoading.collectAsStateWithLifecycle()
                val pickerActions = remember(vm) {
                    FileMenuActions(
                        primaryStorageRoot = vm.primaryStorageRoot(),
                        onInstallApk = vm::installApk,
                        onViewArchive = vm::viewArchiveContents,
                        onExtractHere = vm::extractArchiveHere,
                        onExtractToSubfolder = vm::extractArchiveToSubfolder,
                        onExtractToFolder = vm::extractArchiveToFolder,
                        onTestArchive = vm::testArchive,
                        onQuickZip = vm::compressEntryQuickZip,
                        onCustomZip = { entry, zipName -> vm.zipSelectedEntries(listOf(entry), zipName) },
                        onRename = vm::renameEntry,
                        onDeleteToTrash = { vm.moveToTrash(listOf(it)) },
                        onShare = { vm.shareEntries(listOf(it)) },
                        onCopyToFolder = vm::copyEntryToFolder,
                        onMoveToFolder = vm::moveEntryToFolder,
                        onCreateArchive = vm::createArchiveWithOptions
                    )
                }
                CategoryBrowserScreen(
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
                        when {
                            entry.isAudio -> vm.playMusic(entry, categoryFiles)
                            else -> vm.pushOverlay(OverlayScreen.Preview(entry))
                        }
                    },
                    fileMenuActions = pickerActions
                )
            }
        }
        OverlayScreen.Share -> {
            val serverStatus by vm.serverStatus.collectAsStateWithLifecycle()
            val hasAllFilesAccess by vm.hasAllFilesAccess.collectAsStateWithLifecycle()
            ShareScreen(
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
        }
        OverlayScreen.Scanner -> {
            val scannerResult by vm.scannerResult.collectAsStateWithLifecycle()
            val hasAllFilesAccess by vm.hasAllFilesAccess.collectAsStateWithLifecycle()
            ScannerScreen(
                result = scannerResult,
                hasAllFilesAccess = hasAllFilesAccess,
                onBack = vm::popOverlay,
                onRequestAllFilesAccess = requestAllFilesAccess,
                onRunScan = vm::runStorageScan,
                onTrashFiles = vm::moveScannedFilesToTrash
            )
        }
        OverlayScreen.SafeFolder -> {
            val prefs by vm.preferences.collectAsStateWithLifecycle()
            val isVaultUnlocked by vm.isVaultUnlocked.collectAsStateWithLifecycle()
            val safeVaultItems by vm.safeVaultItems.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current
            var biometricStatus by remember(activity) {
                mutableStateOf(getVaultBiometricStatus(activity))
            }
            DisposableEffect(lifecycleOwner, activity) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        biometricStatus = getVaultBiometricStatus(activity)
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }
            SafeFolderScreen(
                isPinConfigured = prefs.isPinConfigured,
                isPatternConfigured = prefs.isPatternConfigured,
                activeLockType = prefs.activeVaultLockType,
                isBiometricEnabled = prefs.vaultBiometricEnabled,
                biometricStatus = biometricStatus,
                isUnlocked = isVaultUnlocked,
                vaultItems = safeVaultItems,
                onBack = vm::popOverlay,
                onSetupPin = vm::setupVaultPin,
                onVerifyPin = vm::verifyVaultPin,
                onSetupPattern = vm::setupVaultPattern,
                onVerifyPattern = vm::verifyVaultPattern,
                onSelectLockType = vm::setVaultLockType,
                onToggleBiometric = vm::setVaultBiometricEnabled,
                onVerifyBiometricForEnable = { onSuccess, onError ->
                    val fragmentActivity = activity as? FragmentActivity
                    if (fragmentActivity != null) {
                        showVaultBiometricPrompt(
                            activity = fragmentActivity,
                            title = "Aktifkan Sidik Jari",
                            subtitle = "Sentuh sensor di layar, samping, atau belakang untuk konfirmasi",
                            onSuccess = onSuccess,
                            onError = onError
                        )
                    } else {
                        onError("Sidik jari tidak tersedia di layar ini.")
                    }
                },
                onOpenBiometricSettings = { openBiometricEnrollSettings(activity) },
                onTriggerBiometric = { onError ->
                    val fragmentActivity = activity as? FragmentActivity
                    if (fragmentActivity != null) {
                        showVaultBiometricPrompt(
                            activity = fragmentActivity,
                            onSuccess = vm::unlockVaultWithBiometric,
                            onError = onError
                        )
                    } else {
                        onError("Sidik jari tidak tersedia di layar ini.")
                    }
                },
                onResetSecurity = vm::resetVaultSecurity,
                onRestoreItem = vm::restoreVaultItem,
                onDeleteItem = vm::deleteVaultItem
            )
        }
        OverlayScreen.Trash -> {
            val trashItems by vm.trashItems.collectAsStateWithLifecycle()
            TrashScreen(
                trashItems = trashItems,
                onBack = vm::popOverlay,
                onRestore = vm::restoreTrashItem,
                onDeletePermanently = vm::deleteTrashItemPermanently,
                onEmptyTrash = vm::emptyTrash
            )
        }
        OverlayScreen.Cloud -> {
            val prefs by vm.preferences.collectAsStateWithLifecycle()
            val cloudServices by vm.cloudServices.collectAsStateWithLifecycle()
            val authUser by vm.authUser.collectAsStateWithLifecycle()
            val backupState by vm.backupState.collectAsStateWithLifecycle()
            val isAuthLoading by vm.isAuthLoading.collectAsStateWithLifecycle()
            val isBackupSyncing by vm.isBackupSyncing.collectAsStateWithLifecycle()
            val backupStatusMessage by vm.backupStatusMessage.collectAsStateWithLifecycle()
            CloudScreen(
                services = cloudServices,
                currentUser = authUser,
                backupState = backupState,
                isAuthLoading = isAuthLoading,
                autoBackupEnabled = prefs.autoBackupEnabled,
                isBackupSyncing = isBackupSyncing,
                backupStatusMessage = backupStatusMessage,
                onToggleAutoBackup = vm::setAutoBackupEnabled,
                onSignInWithGoogle = { vm.signInWithGoogle(activity) },
                onSignOut = vm::signOutGoogle,
                onBackupAll = { vm.backupAllToCloud(isAuto = false) },
                onDeleteBackup = vm::deleteCloudBackup,
                onBack = vm::popOverlay
            )
        }
        OverlayScreen.Search -> {
            val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
            val searchResults by vm.searchResults.collectAsStateWithLifecycle()
            val isSearching by vm.isSearching.collectAsStateWithLifecycle()
            val hasAllFilesAccess by vm.hasAllFilesAccess.collectAsStateWithLifecycle()
            val searchMenuActions = remember(vm) {
                FileMenuActions(
                    primaryStorageRoot = vm.primaryStorageRoot(),
                    onInstallApk = vm::installApk,
                    onViewArchive = vm::viewArchiveContents,
                    onExtractHere = vm::extractArchiveHere,
                    onExtractToSubfolder = vm::extractArchiveToSubfolder,
                    onExtractToFolder = vm::extractArchiveToFolder,
                    onTestArchive = vm::testArchive,
                    onQuickZip = vm::compressEntryQuickZip,
                    onCustomZip = { entry, zipName -> vm.zipSelectedEntries(listOf(entry), zipName) },
                    onRename = vm::renameEntry,
                    onDeleteToTrash = { vm.moveToTrash(listOf(it)) },
                    onShare = { vm.shareEntries(listOf(it)) },
                    onCopyToFolder = vm::copyEntryToFolder,
                    onMoveToFolder = vm::moveEntryToFolder,
                    onCreateArchive = vm::createArchiveWithOptions
                )
            }
            SearchScreen(
                query = searchQuery,
                results = searchResults,
                isSearching = isSearching,
                hasAllFilesAccess = hasAllFilesAccess,
                onQueryChange = vm::updateSearchQuery,
                onBack = vm::popOverlay,
                onEntryClick = { entry ->
                    when {
                        entry.isDirectory -> {
                            vm.selectTab(NavTab.FILES)
                            vm.openLocalDirectory(entry.path)
                        }
                        entry.isAudio -> vm.playMusic(entry, searchResults)
                        else -> vm.pushOverlay(OverlayScreen.Preview(entry))
                    }
                },
                fileMenuActions = searchMenuActions
            )
        }
        is OverlayScreen.Preview -> {
            if (screen.entry.isImage || screen.entry.isVideo) {
                val prefs by vm.preferences.collectAsStateWithLifecycle()
                val isBusyPdf by vm.isBusyPdf.collectAsStateWithLifecycle()
                FullscreenMediaViewer(
                    entry = screen.entry,
                    isFavorite = screen.entry.id in prefs.favoriteMediaIds,
                    primaryStorageRoot = vm.primaryStorageRoot(),
                    onBack = vm::popOverlay,
                    onToggleFavorite = { vm.toggleFavoriteMedia(screen.entry.id) },
                    onShare = { vm.shareEntries(listOf(it)) },
                    onMoveToTrash = { vm.moveToTrash(listOf(it)) },
                    onOpenEditor = { entry, posMs ->
                        vm.pushOverlay(OverlayScreen.MediaEditor(entry, posMs))
                    },
                    onMoveToSafeVault = { vm.moveToSafeVault(listOf(it)) },
                    onRename = vm::renameEntry,
                    onCopyToFolder = vm::copyEntryToFolder,
                    onMoveToFolder = vm::moveEntryToFolder,
                    onOpenWithSystem = vm::openWithSystem,
                    onConvertToPdf = vm::convertMediaToPdf,
                    isBusyPdf = isBusyPdf
                )
            } else {
                FilePreviewScreen(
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
        is OverlayScreen.ArchiveBrowser -> ArchiveBrowserScreen(
            entry = screen.entry,
            autoExtract = screen.autoExtract,
            primaryStorageRoot = vm.primaryStorageRoot(),
            onBack = vm::popOverlay,
            onOpenExtractedFolder = { folder ->
                vm.selectTab(NavTab.FILES)
                vm.openLocalDirectory(folder.absolutePath, resetStack = true)
            },
            onMessage = vm::emitMessage
        )
        is OverlayScreen.MediaEditor -> MediaEditorScreen(
            entry = screen.entry,
            initialVideoPosMs = screen.videoPositionMs,
            primaryStorageRoot = vm.primaryStorageRoot(),
            onBack = vm::popOverlay,
            onSavedFile = vm::onMediaSavedFile,
            onOpenExternalEditor = vm::openExternalEditor,
            onMessage = vm::emitMessage
        )
    }
}

@Composable
private fun FloatingMusicPlayerHost(
    vm: KgManagerViewModel,
    bottomInset: androidx.compose.ui.unit.Dp,
    collapseTravelDp: androidx.compose.ui.unit.Dp,
    collapseProgress: () -> Float,
    onCollapsedHomeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val musicState by vm.musicState.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val isCurrentFavorite = musicState.currentTrack?.id?.let { it in prefs.favoriteTrackIds } == true

    FloatingMusicPlayerBar(
        state = musicState,
        isFavorite = isCurrentFavorite,
        bottomInset = bottomInset,
        onBarClick = { vm.setShowFullMusicPlayer(true) },
        onToggleFavorite = vm::toggleFavoriteCurrentTrack,
        onTogglePlayPause = vm::toggleMusicPlayPause,
        onNext = vm::playNextMusic,
        collapseProgress = collapseProgress,
        collapseTravelDp = collapseTravelDp,
        onCollapsedHomeClick = onCollapsedHomeClick,
        modifier = modifier
    )
}

@Composable
private fun FullMusicPlayerHost(vm: KgManagerViewModel) {
    val musicState by vm.musicState.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val track = musicState.currentTrack ?: return
    val isCurrentFavorite = track.id in prefs.favoriteTrackIds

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

@Composable
private fun WifiServerSheetHost(vm: KgManagerViewModel) {
    val serverStatus by vm.serverStatus.collectAsStateWithLifecycle()
    val context = LocalContext.current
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
