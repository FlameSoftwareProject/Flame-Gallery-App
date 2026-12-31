package app.flameproject.gallery.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.flameproject.gallery.R
import app.flameproject.gallery.data.media.MediaItem
import app.flameproject.gallery.data.media.MediaType
import app.flameproject.gallery.ui.FolderBrowseTarget
import app.flameproject.gallery.ui.GalleryViewModel
import app.flameproject.gallery.ui.MediaPermissionState
import app.flameproject.gallery.ui.components.ConfirmDeleteDialog
import app.flameproject.gallery.ui.components.LocalMediaRefreshVersion
import app.flameproject.gallery.ui.components.MoveCopyFolderDialog
import app.flameproject.gallery.ui.components.RenameMediaDialog
import app.flameproject.gallery.ui.motion.AppMotion
import app.flameproject.gallery.ui.motion.bounceClickable
import app.flameproject.gallery.ui.screens.editor.PhotoEditorScreen
import app.flameproject.gallery.ui.screens.editor.VideoEditorScreen
import app.flameproject.gallery.ui.screens.folders.FolderDetailScreen
import app.flameproject.gallery.ui.screens.folders.FoldersScreen
import app.flameproject.gallery.ui.screens.photos.PhotosScreen
import app.flameproject.gallery.ui.screens.search.SearchScreen
import app.flameproject.gallery.ui.screens.settings.SettingsScreen
import app.flameproject.gallery.ui.screens.viewer.MediaViewerScreen
import app.flameproject.gallery.ui.theme.GalleryThemeAccess
import app.flameproject.gallery.ui.theme.animatedUniformShape
import kotlinx.coroutines.launch

/**
 * Top-level navigation shell with responsive rail/pill bar, runtime permissions,
 * MediaStore consent handling, folder detail overlay, and full-screen viewer overlay.
 */
@Composable
fun MainScreen(
    viewModel: GalleryViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val pagerState = rememberPagerState(pageCount = { 4 })
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var viewerRenameTarget by remember { mutableStateOf<MediaItem?>(null) }
    var viewerMoveCopyRequest by remember { mutableStateOf<Pair<MediaItem, Boolean>?>(null) }
    var viewerDeleteTarget by remember { mutableStateOf<MediaItem?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.updatePermissionState(evaluateMediaPermissionState(context))
    }

    val consentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.consumeConsentResult(result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(Unit) {
        viewModel.updatePermissionState(evaluateMediaPermissionState(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.updatePermissionState(evaluateMediaPermissionState(context))
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.pendingConsentIntentSender) {
        val sender = uiState.pendingConsentIntentSender ?: return@LaunchedEffect
        runCatching {
            consentLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }.onFailure {
            viewModel.consumeConsentResult(false)
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        val resolved = runCatching {
            if (message.formatArgs.isEmpty()) {
                context.getString(message.resId)
            } else {
                context.getString(message.resId, *message.formatArgs.toTypedArray())
            }
        }.getOrNull()
        if (!resolved.isNullOrBlank()) {
            snackbarHostState.showSnackbar(resolved)
        }
        viewModel.consumeSnackbarMessage()
    }

    val requestMediaPermissions: () -> Unit = {
        permissionLauncher.launch(requiredMediaPermissions())
    }

    val navigateToTab: (Int) -> Unit = { target ->
        scope.launch {
            if (kotlin.math.abs(target - pagerState.currentPage) > 1) {
                pagerState.scrollToPage(target)
            } else {
                pagerState.animateScrollToPage(target)
            }
        }
    }

    val openAiSettings: () -> Unit = {
        viewModel.closeAiAnalysis()
        viewModel.closeViewer()
        viewModel.closeFolderTarget()
        navigateToTab(TAB_SETTINGS)
    }

    val activeTab = pagerState.targetPage

    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600
    val hiddenFolders = remember(uiState.folders) { uiState.folders.filter { it.isHidden } }
    val visibleFolders = remember(uiState.folders) { uiState.folders.filterNot { it.isHidden } }

    CompositionLocalProvider(LocalMediaRefreshVersion provides uiState.mediaRefreshVersion) {
    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = GalleryThemeAccess.colors.bgBase,
            bottomBar = {
                if (!isWideScreen) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(percent = 50))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val photosWeight by animateFloatAsState(
                                targetValue = if (activeTab == TAB_PHOTOS) 1.45f else 1f,
                                animationSpec = AppMotion.spatialSpec(),
                                label = "TabWeightPhotos"
                            )
                            val foldersWeight by animateFloatAsState(
                                targetValue = if (activeTab == TAB_FOLDERS) 1.45f else 1f,
                                animationSpec = AppMotion.spatialSpec(),
                                label = "TabWeightFolders"
                            )
                            val searchWeight by animateFloatAsState(
                                targetValue = if (activeTab == TAB_SEARCH) 1.45f else 1f,
                                animationSpec = AppMotion.spatialSpec(),
                                label = "TabWeightSearch"
                            )
                            val settingsWeight by animateFloatAsState(
                                targetValue = if (activeTab == TAB_SETTINGS) 1.45f else 1f,
                                animationSpec = AppMotion.spatialSpec(),
                                label = "TabWeightSettings"
                            )

                            AppNavigationBarItem(
                                icon = Icons.Rounded.PhotoLibrary,
                                outlinedIcon = Icons.Outlined.PhotoLibrary,
                                label = stringResource(R.string.nav_photos),
                                selected = activeTab == TAB_PHOTOS,
                                onClick = { navigateToTab(TAB_PHOTOS) },
                                modifier = Modifier.weight(photosWeight)
                            )
                            AppNavigationBarItem(
                                icon = Icons.Rounded.Folder,
                                outlinedIcon = Icons.Outlined.Folder,
                                label = stringResource(R.string.nav_folders),
                                selected = activeTab == TAB_FOLDERS,
                                onClick = { navigateToTab(TAB_FOLDERS) },
                                modifier = Modifier.weight(foldersWeight)
                            )
                            AppNavigationBarItem(
                                icon = Icons.Rounded.Search,
                                outlinedIcon = Icons.Outlined.Search,
                                label = stringResource(R.string.nav_search),
                                selected = activeTab == TAB_SEARCH,
                                onClick = { navigateToTab(TAB_SEARCH) },
                                modifier = Modifier.weight(searchWeight)
                            )
                            AppNavigationBarItem(
                                icon = Icons.Rounded.Settings,
                                outlinedIcon = Icons.Outlined.Settings,
                                label = stringResource(R.string.nav_settings),
                                selected = activeTab == TAB_SETTINGS,
                                onClick = { navigateToTab(TAB_SETTINGS) },
                                modifier = Modifier.weight(settingsWeight)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
            ) {
                if (isWideScreen) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        Spacer(modifier = Modifier.height(12.dp))
                        NavigationRailItem(
                            selected = activeTab == TAB_PHOTOS,
                            onClick = { navigateToTab(TAB_PHOTOS) },
                            icon = {
                                Icon(
                                    if (activeTab == TAB_PHOTOS) {
                                        Icons.Rounded.PhotoLibrary
                                    } else {
                                        Icons.Outlined.PhotoLibrary
                                    },
                                    contentDescription = null
                                )
                            },
                            label = { Text(stringResource(R.string.nav_photos)) }
                        )
                        NavigationRailItem(
                            selected = activeTab == TAB_FOLDERS,
                            onClick = { navigateToTab(TAB_FOLDERS) },
                            icon = {
                                Icon(
                                    if (activeTab == TAB_FOLDERS) {
                                        Icons.Rounded.Folder
                                    } else {
                                        Icons.Outlined.Folder
                                    },
                                    contentDescription = null
                                )
                            },
                            label = { Text(stringResource(R.string.nav_folders)) }
                        )
                        NavigationRailItem(
                            selected = activeTab == TAB_SEARCH,
                            onClick = { navigateToTab(TAB_SEARCH) },
                            icon = {
                                Icon(
                                    if (activeTab == TAB_SEARCH) {
                                        Icons.Rounded.Search
                                    } else {
                                        Icons.Outlined.Search
                                    },
                                    contentDescription = null
                                )
                            },
                            label = { Text(stringResource(R.string.nav_search)) }
                        )
                        NavigationRailItem(
                            selected = activeTab == TAB_SETTINGS,
                            onClick = { navigateToTab(TAB_SETTINGS) },
                            icon = {
                                Icon(
                                    if (activeTab == TAB_SETTINGS) {
                                        Icons.Rounded.Settings
                                    } else {
                                        Icons.Outlined.Settings
                                    },
                                    contentDescription = null
                                )
                            },
                            label = { Text(stringResource(R.string.nav_settings)) }
                        )
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 3,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) { tab ->
                    when (tab) {
                        TAB_PHOTOS -> PhotosScreen(
                            items = uiState.visibleMedia,
                            folders = uiState.folders,
                            annotations = uiState.annotations,
                            bookmarkCounts = uiState.videoBookmarkCounts,
                            gridColumns = uiState.prefs.gridColumns,
                            permissionState = uiState.permissionState,
                            isLoading = uiState.isLoadingMedia,
                            onRequestPermission = requestMediaPermissions,
                            onRefresh = { viewModel.refreshMedia() },
                            onGridColumnsChange = { viewModel.setGridColumns(it) },
                            onOpenMedia = { items, index -> viewModel.openViewer(items, index) },
                            onSetFavorite = { items, fav -> viewModel.setFavorite(items, fav) },
                            onAddTags = { items, tags -> viewModel.addUserTagsBatch(items, tags) },
                            onMoveCopyItems = { items, folder, move ->
                                viewModel.moveOrCopyItems(items, folder, move)
                            },
                            onBatchAiIndex = { items -> viewModel.startBatchAiIndex(items) },
                            onShareItems = { items -> shareMediaItems(context, items) },
                            onDeleteItems = { items, permanent -> viewModel.deleteItems(items, permanent) }
                        )

                        TAB_FOLDERS -> FoldersScreen(
                            folders = uiState.folders,
                            smartCollectionCounts = uiState.smartCollectionCounts,
                            sortOrder = uiState.prefs.folderSortOrder,
                            permissionState = uiState.permissionState,
                            isLoading = uiState.isLoadingMedia,
                            onRequestPermission = requestMediaPermissions,
                            onSortOrderChange = { viewModel.setFolderSortOrder(it) },
                            onOpenTarget = { target -> viewModel.openFolderTarget(target) },
                            onTogglePinFolder = { viewModel.togglePinFolder(it) },
                            onToggleHideFolder = { viewModel.toggleHideFolder(it) },
                            onUnhideAllFolders = { viewModel.unhideAllFolders() },
                            onBatchAiIndexFolder = { folder ->
                                val folderItems = viewModel.getItemsForTarget(
                                    FolderBrowseTarget.Bucket(folder.bucketId, folder.name)
                                )
                                viewModel.startBatchAiIndex(folderItems)
                            }
                        )

                        TAB_SEARCH -> SearchScreen(
                            allItems = uiState.allMedia,
                            annotations = uiState.annotations,
                            filterState = uiState.searchFilterState,
                            searchHits = uiState.searchHits,
                            semanticSearchState = uiState.semanticSearchState,
                            batchIndexState = uiState.batchAiIndexState,
                            aiEngineMode = uiState.prefs.aiEngineMode,
                            indexedCount = uiState.indexedMediaCount,
                            duplicateGroups = uiState.duplicateGroups,
                            isScanningDuplicates = uiState.isScanningDuplicates,
                            hasScannedDuplicates = uiState.hasScannedDuplicates,
                            duplicateScanProgress = uiState.duplicateScanProgress,
                            largeFiles = uiState.largeFiles,
                            permissionState = uiState.permissionState,
                            onRequestPermission = requestMediaPermissions,
                            onFilterChange = { viewModel.updateSearchFilter(it) },
                            onTriggerSemanticSearch = { viewModel.runSemanticSearch(it) },
                            onClearSemanticSearch = { viewModel.clearSemanticSearch() },
                            onOpenAiSettings = openAiSettings,
                            onStartBatchIndexRecent = { viewModel.startBatchAiIndexRecent30() },
                            onTogglePauseBatchIndex = { viewModel.togglePauseBatchAiIndex() },
                            onCancelBatchIndex = { viewModel.cancelBatchAiIndex() },
                            onStartDuplicateScan = { viewModel.startDuplicateScan() },
                            onCancelDuplicateScan = { viewModel.cancelDuplicateScan() },
                            onOpenMedia = { items, index -> viewModel.openViewer(items, index) },
                            onOpenVideoAtTimestamp = { item, posMs ->
                                viewModel.openViewer(listOf(item), 0, initialVideoPositionMs = posMs)
                            },
                            onDeleteItems = { items, permanent -> viewModel.deleteItems(items, permanent) }
                        )

                        else -> SettingsScreen(
                            preferences = uiState.prefs,
                            hiddenFolders = hiddenFolders,
                            indexedPhotoCount = uiState.indexedMediaCount,
                            totalMediaCount = uiState.allMedia.size,
                            deviceAiCapability = uiState.deviceAiCapability,
                            downloadProgressMap = uiState.downloadProgressMap,
                            installedModelSizes = uiState.installedModelSizes,
                            partialDownloadModelIds = uiState.partialDownloadModelIds,
                            isLocalModelLoadedInRam = uiState.isLocalModelLoadedInRam,
                            isImportingModel = uiState.isImportingModel,
                            modelImportProgressText = uiState.modelImportProgressText,
                            isTestingCustomEndpoint = uiState.isTestingCustomEndpoint,
                            customEndpointTestResult = uiState.customEndpointTestResult,
                            customEndpointTestSuccess = uiState.customEndpointTestSuccess,
                            onDarkModeChanged = { viewModel.setDarkMode(it) },
                            onPureBlackChanged = { viewModel.setPureBlack(it) },
                            onPaletteSeedChanged = { viewModel.setPaletteSeed(it) },
                            onPaletteStyleChanged = { viewModel.setPaletteStyle(it) },
                            onCustomColorHexChanged = { viewModel.setCustomColorHex(it) },
                            onLanguageChanged = { viewModel.setLanguage(it) },
                            onGridColumnsChanged = { viewModel.setGridColumns(it) },
                            onShowVideosChanged = { viewModel.setShowVideos(it) },
                            onVideoLongPressSpeedChanged = { viewModel.setVideoLongPressSpeed(it) },
                            onUnhideFolder = { viewModel.toggleHideFolder(it) },
                            onUnhideAllFolders = { viewModel.unhideAllFolders() },
                            onClearAllAiAnalysis = { viewModel.clearAllAiAnalysis() },
                            onExportBackup = { viewModel.exportBackupToUri(it) },
                            onImportBackup = { viewModel.importBackupFromUri(it) },
                            onAiEngineModeChanged = { viewModel.setAiEngineMode(it) },
                            onLocalModelPresetChanged = { viewModel.setLocalModelPreset(it) },
                            onStartModelDownload = { viewModel.startModelDownload(it) },
                            onPauseModelDownload = { viewModel.pauseModelDownload(it) },
                            onCancelModelDownload = { viewModel.cancelModelDownload(it) },
                            onDeleteLocalModel = { viewModel.deleteLocalModel(it) },
                            onImportLocalModel = { viewModel.importLocalModelFromUri(it) },
                            onDeleteImportedModel = { viewModel.deleteImportedModel() },
                            onUnloadLocalModel = { viewModel.unloadLocalModel() },
                            onHfMirrorBaseUrlChanged = { viewModel.setHfMirrorBaseUrl(it) },
                            onHfAccessTokenChanged = { viewModel.setHfAccessToken(it) },
                            onCustomAiConfigChanged = { baseUrl, model, apiKey ->
                                viewModel.setCustomAiConfig(baseUrl, model, apiKey)
                            },
                            onTestCustomEndpoint = { baseUrl, model, apiKey ->
                                viewModel.testCustomEndpoint(baseUrl, model, apiKey)
                            },
                            onAiMaxImageDimensionChanged = { viewModel.setAiMaxImageDimension(it) }
                        )
                    }
                }
            }
        }

        // Folder / Smart collection detail overlay
        val activeTarget = uiState.activeFolderTarget
        AnimatedVisibility(
            visible = activeTarget != null,
            enter = fadeIn(AppMotion.fastSpec()),
            exit = fadeOut(AppMotion.fastSpec())
        ) {
            if (activeTarget != null) {
                val targetItems = remember(
                    activeTarget,
                    uiState.allMedia,
                    uiState.annotations,
                    uiState.videoBookmarkCounts
                ) {
                    viewModel.getItemsForTarget(activeTarget)
                }
                Surface(
                    color = GalleryThemeAccess.colors.bgBase,
                    modifier = Modifier.fillMaxSize()
                ) {
                    FolderDetailScreen(
                        target = activeTarget,
                        items = targetItems,
                        allFolders = uiState.folders,
                        annotations = uiState.annotations,
                        bookmarkCounts = uiState.videoBookmarkCounts,
                        gridColumns = uiState.prefs.gridColumns,
                        onBack = { viewModel.closeFolderTarget() },
                        onGridColumnsChange = { viewModel.setGridColumns(it) },
                        onOpenMedia = { items, index -> viewModel.openViewer(items, index) },
                        onSetFavorite = { items, fav -> viewModel.setFavorite(items, fav) },
                        onAddTags = { items, tags -> viewModel.addUserTagsBatch(items, tags) },
                        onMoveCopyItems = { items, folder, move ->
                            viewModel.moveOrCopyItems(items, folder, move)
                        },
                        onBatchAiIndex = { items -> viewModel.startBatchAiIndex(items) },
                        onShareItems = { items -> shareMediaItems(context, items) },
                        onDeleteItems = { items, permanent -> viewModel.deleteItems(items, permanent) },
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    )
                }
            }
        }

        // Full-screen media viewer overlay
        val viewerSession = uiState.viewerSession
        AnimatedVisibility(
            visible = viewerSession != null,
            enter = fadeIn(AppMotion.fastSpec()),
            exit = fadeOut(AppMotion.fastSpec())
        ) {
            if (viewerSession != null) {
                MediaViewerScreen(
                    items = viewerSession.items,
                    initialIndex = viewerSession.initialIndex,
                    focusNonce = viewerSession.focusNonce,
                    initialVideoPositionMs = viewerSession.initialVideoPositionMs,
                    annotations = uiState.annotations,
                    videoBookmarksByMediaId = uiState.videoBookmarksByMediaId,
                    videoPlaybackStates = uiState.videoPlaybackStates,
                    exifDetails = uiState.activeExifDetails,
                    isLoadingExif = uiState.isLoadingExif,
                    aiPanelState = uiState.activeAiPanelState,
                    defaultAiEngineMode = uiState.prefs.aiEngineMode,
                    isLocalLlmSupported = uiState.deviceAiCapability.is64BitSupported,
                    isLocalModelReady = uiState.isLocalModelReady,
                    isCustomEndpointConfigured = uiState.isCustomEndpointConfigured,
                    videoLongPressSpeed = uiState.prefs.videoLongPressSpeed,
                    videoSubtitleScale = uiState.prefs.videoSubtitleScale,
                    onDismiss = { viewModel.closeViewer() },
                    onCurrentItemChanged = { item -> viewModel.onViewerCurrentItemChanged(item) },
                    onToggleFavorite = { item -> viewModel.toggleFavorite(item) },
                    onEditPhoto = { item -> viewModel.openPhotoEditor(item) },
                    onEditVideo = { item -> viewModel.openVideoEditor(item) },
                    onSaveNoteAndTags = { item, note, tags ->
                        viewModel.saveNoteAndTags(item, note, tags)
                    },
                    onRemoveAiTag = { item, tag -> viewModel.removeAiTag(item, tag) },
                    onShare = { item -> shareMediaItems(context, listOf(item)) },
                    onRename = { item -> viewerRenameTarget = item },
                    onMoveToFolder = { item -> viewerMoveCopyRequest = item to true },
                    onCopyToFolder = { item -> viewerMoveCopyRequest = item to false },
                    onDelete = { item -> viewerDeleteTarget = item },
                    onRequestExif = { item -> viewModel.loadExifFor(item) },
                    onOpenAiAnalysis = { item, posMs -> viewModel.openAiAnalysis(item, posMs) },
                    onCloseAiAnalysis = { viewModel.closeAiAnalysis() },
                    onSelectAiEngineOverride = { useLocal -> viewModel.setAiPanelEngineOverride(useLocal) },
                    onRunAiAnalysis = { item, posMs -> viewModel.runAiAnalysis(item, posMs) },
                    onSendAiFollowUp = { item, posMs, question ->
                        viewModel.sendAiFollowUp(item, posMs, question)
                    },
                    onOpenAiSettings = openAiSettings,
                    onSaveVideoPlaybackState = { mediaId, posMs, subUri, subName, subEnabled ->
                        viewModel.saveVideoPlaybackState(mediaId, posMs, subUri, subName, subEnabled)
                    },
                    onVideoSubtitleScaleChange = { scale -> viewModel.setVideoSubtitleScale(scale) },
                    onAddVideoBookmark = { item, posMs, note ->
                        viewModel.addVideoBookmark(item, posMs, note)
                    },
                    onUpdateVideoBookmark = { id, note -> viewModel.updateVideoBookmark(id, note) },
                    onDeleteVideoBookmark = { id -> viewModel.deleteVideoBookmark(id) }
                )
            }
        }

        // Full-screen photo editor overlay above media viewer
        val editingMediaItem = uiState.editingMediaItem
        AnimatedVisibility(
            visible = editingMediaItem != null,
            enter = fadeIn(AppMotion.fastSpec()),
            exit = fadeOut(AppMotion.fastSpec())
        ) {
            if (editingMediaItem != null) {
                PhotoEditorScreen(
                    item = editingMediaItem,
                    onDismiss = { viewModel.closePhotoEditor() },
                    onSaved = { result -> viewModel.onPhotoEditSaved(result) }
                )
            }
        }

        // Full-screen video editor overlay above media viewer
        val editingVideoItem = uiState.editingVideoItem
        AnimatedVisibility(
            visible = editingVideoItem != null,
            enter = fadeIn(AppMotion.fastSpec()),
            exit = fadeOut(AppMotion.fastSpec())
        ) {
            if (editingVideoItem != null) {
                VideoEditorScreen(
                    item = editingVideoItem,
                    bookmarks = uiState.videoBookmarksByMediaId[editingVideoItem.id].orEmpty(),
                    onDismiss = { viewModel.closeVideoEditor() },
                    onSaved = { result -> viewModel.onVideoEditSaved(result) },
                    onFrameExtracted = { result -> viewModel.onVideoFrameExtracted(result) }
                )
            }
        }

        // Snackbar positioned above the floating pill bottom bar or overlay footer
        val showBottomNav = !isWideScreen &&
            activeTarget == null &&
            viewerSession == null &&
            editingMediaItem == null &&
            editingVideoItem == null
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (showBottomNav) 84.dp else 16.dp)
                .padding(horizontal = 16.dp)
        )
    }
    }

    viewerRenameTarget?.let { target ->
        RenameMediaDialog(
            currentDisplayName = target.displayName,
            onDismiss = { viewerRenameTarget = null },
            onConfirm = { newBaseName ->
                viewerRenameTarget = null
                viewModel.renameItem(target, newBaseName)
            }
        )
    }

    viewerMoveCopyRequest?.let { (target, initialMove) ->
        MoveCopyFolderDialog(
            itemCount = 1,
            folders = visibleFolders,
            initialMove = initialMove,
            onDismiss = { viewerMoveCopyRequest = null },
            onConfirm = { targetFolderName, moveAfterCopy ->
                viewerMoveCopyRequest = null
                viewModel.moveOrCopyItems(listOf(target), targetFolderName, moveAfterCopy)
            }
        )
    }

    viewerDeleteTarget?.let { target ->
        ConfirmDeleteDialog(
            itemCount = 1,
            onDismiss = { viewerDeleteTarget = null },
            onConfirm = { permanent ->
                viewerDeleteTarget = null
                viewModel.deleteItems(listOf(target), permanent)
            }
        )
    }
}

@Composable
private fun AppNavigationBarItem(
    icon: ImageVector,
    outlinedIcon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = AppMotion.spatialSpec(),
        label = "NavIndicator"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = AppMotion.spatialSpec(),
        label = "NavIconScale"
    )
    val filledAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = AppMotion.fastSpec(),
        label = "NavIconFilled"
    )
    val indicatorShape = animatedUniformShape(if (selected) 24.dp else 12.dp, label = "NavIndicatorMorph")
    Row(
        modifier = modifier
            .clip(indicatorShape)
            .background(indicatorColor)
            .bounceClickable(minScale = 0.96f, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = label
                this.selected = selected
            }
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(22.dp).scale(iconScale)) {
            Icon(
                imageVector = outlinedIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp).alpha(1f - filledAlpha)
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(22.dp).alpha(filledAlpha)
            )
        }
        AnimatedVisibility(
            visible = selected,
            enter = fadeIn() + expandHorizontally(),
            exit = fadeOut() + shrinkHorizontally()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun requiredMediaPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        Manifest.permission.ACCESS_MEDIA_LOCATION
    )
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.ACCESS_MEDIA_LOCATION
    )
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> arrayOf(
        Manifest.permission.READ_EXTERNAL_STORAGE,
        Manifest.permission.ACCESS_MEDIA_LOCATION
    )
    else -> arrayOf(
        Manifest.permission.READ_EXTERNAL_STORAGE,
        Manifest.permission.WRITE_EXTERNAL_STORAGE
    )
}

private fun evaluateMediaPermissionState(context: Context): MediaPermissionState {
    fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    return when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
            val images = granted(Manifest.permission.READ_MEDIA_IMAGES)
            val video = granted(Manifest.permission.READ_MEDIA_VIDEO)
            val visualSelected = granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            when {
                images && video -> MediaPermissionState.GRANTED_ALL
                images || video || visualSelected -> MediaPermissionState.GRANTED_PARTIAL
                else -> MediaPermissionState.DENIED
            }
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            val images = granted(Manifest.permission.READ_MEDIA_IMAGES)
            val video = granted(Manifest.permission.READ_MEDIA_VIDEO)
            when {
                images && video -> MediaPermissionState.GRANTED_ALL
                images || video -> MediaPermissionState.GRANTED_PARTIAL
                else -> MediaPermissionState.DENIED
            }
        }
        else -> {
            if (granted(Manifest.permission.READ_EXTERNAL_STORAGE)) {
                MediaPermissionState.GRANTED_ALL
            } else {
                MediaPermissionState.DENIED
            }
        }
    }
}

private fun shareMediaItems(context: Context, items: List<MediaItem>) {
    if (items.isEmpty()) return
    val shareIntent = if (items.size == 1) {
        val single = items.first()
        Intent(Intent.ACTION_SEND).apply {
            type = single.mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, single.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        val allImages = items.all { it.mediaType == MediaType.IMAGE }
        val allVideos = items.all { it.mediaType == MediaType.VIDEO }
        val mime = when {
            allImages -> "image/*"
            allVideos -> "video/*"
            else -> "*/*"
        }
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = mime
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(items.map { it.uri }))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    runCatching {
        val chooser = Intent.createChooser(shareIntent, context.getString(R.string.action_share)).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }
}

private const val TAB_PHOTOS = 0
private const val TAB_FOLDERS = 1
private const val TAB_SEARCH = 2
private const val TAB_SETTINGS = 3
