package app.flameproject.gallery.ui

import android.app.Application
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.flameproject.gallery.R
import app.flameproject.gallery.data.ai.AiAnalysisResult
import app.flameproject.gallery.data.ai.AiChatMessage
import app.flameproject.gallery.data.ai.AiEndpointConfig
import app.flameproject.gallery.data.ai.AiSearchCandidate
import app.flameproject.gallery.data.ai.DeviceAiCapability
import app.flameproject.gallery.data.ai.DownloadStatus
import app.flameproject.gallery.data.ai.GalleryAiService
import app.flameproject.gallery.data.ai.LocalGemmaEngine
import app.flameproject.gallery.data.ai.ModelCatalog
import app.flameproject.gallery.data.ai.ModelDownloadProgress
import app.flameproject.gallery.data.ai.MultiThreadDownloader
import app.flameproject.gallery.data.editor.ExportFormat
import app.flameproject.gallery.data.editor.PhotoExportResult
import app.flameproject.gallery.data.editor.VideoExportFormat
import app.flameproject.gallery.data.editor.VideoExportResult
import app.flameproject.gallery.data.local.AiEngineMode
import app.flameproject.gallery.data.local.AppLanguage
import app.flameproject.gallery.data.local.DarkModePreference
import app.flameproject.gallery.data.local.FolderSortOrder
import app.flameproject.gallery.data.local.GalleryBackupManager
import app.flameproject.gallery.data.local.GalleryDatabase
import app.flameproject.gallery.data.local.LocalModelPreset
import app.flameproject.gallery.data.local.MediaAnnotation
import app.flameproject.gallery.data.local.PaletteSeed
import app.flameproject.gallery.data.local.PaletteStyle
import app.flameproject.gallery.data.local.SettingsRepository
import app.flameproject.gallery.data.local.UserPreferences
import app.flameproject.gallery.data.local.VideoBookmark
import app.flameproject.gallery.data.local.VideoPlaybackState
import app.flameproject.gallery.data.media.DuplicateFinder
import app.flameproject.gallery.data.media.DuplicateGroup
import app.flameproject.gallery.data.media.DuplicateScanProgress
import app.flameproject.gallery.data.media.LocalSearchEngine
import app.flameproject.gallery.data.media.MediaExifDetails
import app.flameproject.gallery.data.media.MediaFolder
import app.flameproject.gallery.data.media.MediaItem
import app.flameproject.gallery.data.media.MediaRepository
import app.flameproject.gallery.data.media.MediaType
import app.flameproject.gallery.data.media.RenameResult
import app.flameproject.gallery.data.media.SearchFilterState
import app.flameproject.gallery.data.media.SearchHit
import app.flameproject.gallery.data.media.SmartCollectionType
import app.flameproject.gallery.ui.locale.apiLanguageCode
import app.flameproject.gallery.ui.locale.localized
import coil3.SingletonImageLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class GalleryMessage(
    @StringRes val resId: Int,
    val formatArgs: List<Any> = emptyList()
)

data class GalleryUiState(
    val prefs: UserPreferences = UserPreferences(),
    val permissionState: MediaPermissionState = MediaPermissionState.DENIED,
    val isLoadingMedia: Boolean = false,
    val allMedia: List<MediaItem> = emptyList(),
    val folders: List<MediaFolder> = emptyList(),
    val smartCollectionCounts: Map<SmartCollectionType, Int> = emptyMap(),
    val annotations: Map<Long, MediaAnnotation> = emptyMap(),
    val videoBookmarksByMediaId: Map<Long, List<VideoBookmark>> = emptyMap(),
    val videoBookmarkCounts: Map<Long, Int> = emptyMap(),
    val videoPlaybackStates: Map<Long, VideoPlaybackState> = emptyMap(),
    val searchFilterState: SearchFilterState = SearchFilterState(),
    val searchHits: List<SearchHit> = emptyList(),
    val semanticSearchState: SemanticSearchState = SemanticSearchState(),
    val batchAiIndexState: BatchAiIndexState = BatchAiIndexState(),
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val isScanningDuplicates: Boolean = false,
    val hasScannedDuplicates: Boolean = false,
    val duplicateScanProgress: DuplicateScanProgress? = null,
    val largeFiles: List<MediaItem> = emptyList(),
    val activeFolderTarget: FolderBrowseTarget? = null,
    val viewerSession: ViewerSession? = null,
    val editingMediaItem: MediaItem? = null,
    val editingVideoItem: MediaItem? = null,
    val mediaRefreshVersion: Long = 0L,
    val activeExifDetails: MediaExifDetails? = null,
    val isLoadingExif: Boolean = false,
    val activeAiPanelState: ActiveAiPanelState = ActiveAiPanelState(),
    val deviceAiCapability: DeviceAiCapability = DeviceAiCapability(
        is64BitSupported = false,
        totalRamGb = 0.0,
        recommendedModelId = ModelCatalog.GEMMA_4_E2B.id
    ),
    val downloadProgressMap: Map<String, ModelDownloadProgress> = emptyMap(),
    val installedModelSizes: Map<String, Long> = emptyMap(),
    val partialDownloadModelIds: Set<String> = emptySet(),
    val isLocalModelLoadedInRam: Boolean = false,
    val isImportingModel: Boolean = false,
    val modelImportProgressText: String = "",
    val isTestingCustomEndpoint: Boolean = false,
    val customEndpointTestResult: String? = null,
    val customEndpointTestSuccess: Boolean? = null,
    val pendingConsentIntentSender: IntentSender? = null,
    val snackbarMessage: GalleryMessage? = null
) {
    val visibleMedia: List<MediaItem>
        get() = if (prefs.hiddenBucketIds.isEmpty()) {
            allMedia
        } else {
            allMedia.filterNot { it.bucketId in prefs.hiddenBucketIds }
        }

    val indexedMediaCount: Int
        get() = allMedia.count { annotations[it.id]?.hasAiAnalysis == true }

    val isLocalModelReady: Boolean
        get() {
            if (!deviceAiCapability.is64BitSupported) return false
            return when (prefs.localModelPreset) {
                LocalModelPreset.GEMMA_4_E2B ->
                    (installedModelSizes[ModelCatalog.GEMMA_4_E2B.id] ?: 0L) > 0L
                LocalModelPreset.GEMMA_4_E4B ->
                    (installedModelSizes[ModelCatalog.GEMMA_4_E4B.id] ?: 0L) > 0L
                LocalModelPreset.CUSTOM_IMPORTED ->
                    prefs.importedModelPath.isNotBlank() &&
                        (installedModelSizes[IMPORTED_MODEL_SIZE_KEY] ?: 0L) > 0L
            }
        }

    val isCustomEndpointConfigured: Boolean
        get() = prefs.customAiBaseUrl.isNotBlank() && prefs.customAiModel.isNotBlank()

    companion object {
        const val IMPORTED_MODEL_SIZE_KEY = "custom_imported"
    }
}

private sealed interface PendingConsentAction {
    data class Delete(
        val requestedCount: Int,
        val permanent: Boolean,
        val remainingLegacyUris: List<Uri> = emptyList()
    ) : PendingConsentAction

    data class MoveDeleteOriginals(
        val movedCount: Int,
        val targetFolderName: String,
        val remainingLegacyUris: List<Uri> = emptyList()
    ) : PendingConsentAction

    data class Rename(
        val item: MediaItem,
        val newBaseName: String
    ) : PendingConsentAction
}

class GalleryViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val settingsRepository = SettingsRepository(appContext)
    private val database = GalleryDatabase(appContext)
    private val mediaRepository = MediaRepository(appContext)
    private val duplicateFinder = DuplicateFinder(appContext)
    private val downloader = MultiThreadDownloader()
    private val localGemmaEngine = LocalGemmaEngine(appContext)
    private val galleryAiService = GalleryAiService(localGemmaEngine)

    private val _uiState = MutableStateFlow(
        GalleryUiState(deviceAiCapability = ModelCatalog.detectDeviceCapability(appContext))
    )
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    private val batchPausedFlow = MutableStateFlow(false)

    private var mediaLoadJob: Job? = null
    private var searchJob: Job? = null
    private var semanticSearchJob: Job? = null
    private var batchIndexJob: Job? = null
    private var duplicateScanJob: Job? = null
    private var exifJob: Job? = null
    private var aiAnalysisJob: Job? = null
    private var aiChatJob: Job? = null
    private var importModelJob: Job? = null
    private var testEndpointJob: Job? = null

    private var pendingConsentAction: PendingConsentAction? = null
    private var pendingSavedFocusUri: Uri? = null
    private var previousDownloadStatuses: Map<String, DownloadStatus> = emptyMap()
    private var cachedBookmarksList: List<VideoBookmark> = emptyList()

    init {
        observePreferences()
        observeDownloads()
        viewModelScope.launch {
            refreshInstalledModels()
        }
    }

    private fun observePreferences() {
        viewModelScope.launch {
            var initialized = false
            var lastShowVideos = true
            var lastImportedPath = ""
            settingsRepository.preferences.collect { prefs ->
                val mediaTypeFilterChanged = initialized && prefs.showVideos != lastShowVideos
                val importedPathChanged = !initialized || prefs.importedModelPath != lastImportedPath
                initialized = true
                lastShowVideos = prefs.showVideos
                lastImportedPath = prefs.importedModelPath

                _uiState.update { state ->
                    val rebuiltFolders = mediaRepository.buildFolders(
                        items = state.allMedia,
                        pinnedIds = prefs.pinnedBucketIds,
                        hiddenIds = prefs.hiddenBucketIds,
                        sortOrder = prefs.folderSortOrder
                    )
                    state.copy(
                        prefs = prefs,
                        folders = rebuiltFolders
                    )
                }

                if (importedPathChanged) {
                    refreshInstalledModels()
                }
                if (mediaTypeFilterChanged && _uiState.value.permissionState != MediaPermissionState.DENIED) {
                    refreshMedia()
                }
            }
        }
    }

    private fun observeDownloads() {
        viewModelScope.launch {
            downloader.downloads.collect { progressMap ->
                val newlyCompleted = mutableListOf<String>()
                for ((modelId, progress) in progressMap) {
                    val prev = previousDownloadStatuses[modelId]
                    if (progress.status == DownloadStatus.COMPLETED && prev != DownloadStatus.COMPLETED) {
                        newlyCompleted.add(modelId)
                    }
                }
                previousDownloadStatuses = progressMap.mapValues { it.value.status }

                _uiState.update { it.copy(downloadProgressMap = progressMap) }

                if (newlyCompleted.isNotEmpty()) {
                    val wasReady = _uiState.value.isLocalModelReady
                    refreshInstalledModels()
                    val firstModelId = newlyCompleted.first()
                    if (!wasReady) {
                        val preset = presetForModelId(firstModelId)
                        if (preset != null) {
                            settingsRepository.setLocalModelPreset(preset)
                        }
                    }
                    val displayName = ModelCatalog.findById(firstModelId)?.displayName ?: firstModelId
                    emitMessage(R.string.msg_model_download_complete, listOf(displayName))
                }
            }
        }
    }

    // Permission & media loading

    fun updatePermissionState(state: MediaPermissionState) {
        val previous = _uiState.value.permissionState
        _uiState.update { it.copy(permissionState = state) }

        if (state == MediaPermissionState.DENIED) {
            mediaLoadJob?.cancel()
            _uiState.update {
                it.copy(
                    isLoadingMedia = false,
                    allMedia = emptyList(),
                    folders = emptyList(),
                    smartCollectionCounts = emptyMap(),
                    searchHits = emptyList(),
                    largeFiles = emptyList(),
                    duplicateGroups = emptyList(),
                    hasScannedDuplicates = false,
                    activeFolderTarget = null,
                    viewerSession = null,
                    editingMediaItem = null,
                    editingVideoItem = null
                )
            }
        } else if (previous == MediaPermissionState.DENIED ||
            previous != state ||
            _uiState.value.allMedia.isEmpty()
        ) {
            refreshMedia()
        }
    }

    fun refreshMedia() {
        if (_uiState.value.permissionState == MediaPermissionState.DENIED) return

        mediaLoadJob?.cancel()
        mediaLoadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMedia = true) }
            try {
                val prefs = _uiState.value.prefs
                val loadedMedia = mediaRepository.loadAllMedia(includeVideos = prefs.showVideos)
                val annotations = database.getAllAnnotations()
                val bookmarks = database.getAllBookmarks()
                cachedBookmarksList = bookmarks

                val bookmarksByMedia = bookmarks.groupBy { it.mediaId }
                val bookmarkCounts = bookmarksByMedia.mapValues { it.value.size }
                val folders = mediaRepository.buildFolders(
                    items = loadedMedia,
                    pinnedIds = prefs.pinnedBucketIds,
                    hiddenIds = prefs.hiddenBucketIds,
                    sortOrder = prefs.folderSortOrder
                )
                val smartCounts = computeSmartCollectionCounts(loadedMedia, annotations, bookmarkCounts)
                val largeFiles = withContext(Dispatchers.Default) {
                    duplicateFinder.findLargeFiles(loadedMedia)
                }
                val filter = _uiState.value.searchFilterState
                val hits = withContext(Dispatchers.Default) {
                    LocalSearchEngine.search(loadedMedia, annotations, bookmarks, filter)
                }

                val mediaById = loadedMedia.associateBy { it.id }
                val focusUri = pendingSavedFocusUri
                val savedFocusItem = if (focusUri != null) {
                    loadedMedia.firstOrNull { it.uri == focusUri }?.also {
                        pendingSavedFocusUri = null
                    }
                } else {
                    null
                }

                _uiState.update { current ->
                    val syncedViewer = syncViewerSession(
                        session = current.viewerSession,
                        mediaById = mediaById,
                        focusItem = savedFocusItem
                    )
                    val syncedDuplicates = if (current.hasScannedDuplicates) {
                        current.duplicateGroups.mapNotNull { group ->
                            val surviving = group.items.mapNotNull { mediaById[it.id] }
                            if (surviving.size >= 2) group.copy(items = surviving) else null
                        }
                    } else {
                        current.duplicateGroups
                    }

                    current.copy(
                        isLoadingMedia = false,
                        allMedia = loadedMedia,
                        folders = folders,
                        smartCollectionCounts = smartCounts,
                        annotations = annotations,
                        videoBookmarksByMediaId = bookmarksByMedia,
                        videoBookmarkCounts = bookmarkCounts,
                        searchHits = hits,
                        largeFiles = largeFiles,
                        duplicateGroups = syncedDuplicates,
                        viewerSession = syncedViewer
                    )
                }

                refreshInstalledModels()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                _uiState.update { it.copy(isLoadingMedia = false) }
            }
        }
    }

    // Appearance & language preferences

    fun setDarkMode(mode: DarkModePreference) {
        viewModelScope.launch { settingsRepository.setDarkMode(mode) }
    }

    fun setPureBlack(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setPureBlack(enabled) }
    }

    fun setPaletteSeed(seed: PaletteSeed) {
        viewModelScope.launch { settingsRepository.setPaletteSeed(seed) }
    }

    fun setPaletteStyle(style: PaletteStyle) {
        viewModelScope.launch { settingsRepository.setPaletteStyle(style) }
    }

    fun setCustomColorHex(hex: String) {
        viewModelScope.launch { settingsRepository.setCustomColorHex(hex) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsRepository.setLanguage(language) }
    }

    // Gallery preferences

    fun setGridColumns(columns: Int) {
        viewModelScope.launch { settingsRepository.setGridColumns(columns) }
    }

    fun setShowVideos(show: Boolean) {
        viewModelScope.launch { settingsRepository.setShowVideos(show) }
    }

    fun setFolderSortOrder(order: FolderSortOrder) {
        viewModelScope.launch { settingsRepository.setFolderSortOrder(order) }
    }

    fun togglePinFolder(bucketId: String) {
        viewModelScope.launch { settingsRepository.togglePinnedBucket(bucketId) }
    }

    fun toggleHideFolder(bucketId: String) {
        viewModelScope.launch { settingsRepository.toggleHiddenBucket(bucketId) }
    }

    fun unhideAllFolders() {
        viewModelScope.launch { settingsRepository.unhideAllBuckets() }
    }

    fun setVideoLongPressSpeed(speed: Float) {
        viewModelScope.launch { settingsRepository.setVideoLongPressSpeed(speed) }
    }

    fun setVideoSubtitleScale(scale: Float) {
        viewModelScope.launch { settingsRepository.setVideoSubtitleScale(scale) }
    }

    // Folder browsing

    fun openFolderTarget(target: FolderBrowseTarget) {
        _uiState.update { it.copy(activeFolderTarget = target) }
    }

    fun closeFolderTarget() {
        _uiState.update { it.copy(activeFolderTarget = null) }
    }

    fun getItemsForTarget(target: FolderBrowseTarget): List<MediaItem> {
        val state = _uiState.value
        return when (target) {
            is FolderBrowseTarget.Bucket -> state.allMedia.filter { it.bucketId == target.bucketId }
            is FolderBrowseTarget.Smart -> when (target.type) {
                SmartCollectionType.FAVORITES ->
                    state.allMedia.filter { state.annotations[it.id]?.isFavorite == true }
                SmartCollectionType.VIDEOS ->
                    state.allMedia.filter { it.mediaType == MediaType.VIDEO }
                SmartCollectionType.SCREENSHOTS ->
                    state.allMedia.filter { it.isScreenshot }
                SmartCollectionType.NOTED ->
                    state.allMedia.filter { item ->
                        hasUserNoteOrBookmark(
                            state.annotations[item.id],
                            state.videoBookmarkCounts[item.id] ?: 0
                        )
                    }
                SmartCollectionType.AI_ANALYZED ->
                    state.allMedia.filter { state.annotations[it.id]?.hasAiAnalysis == true }
            }
        }
    }

    // Viewer & EXIF

    fun openViewer(items: List<MediaItem>, index: Int, initialVideoPositionMs: Long? = null) {
        if (items.isEmpty()) return
        val safeIndex = index.coerceIn(0, items.lastIndex)
        val initialItem = items[safeIndex]
        _uiState.update {
            it.copy(
                viewerSession = ViewerSession(
                    items = items,
                    initialIndex = safeIndex,
                    initialVideoPositionMs = initialVideoPositionMs
                ),
                activeExifDetails = null,
                isLoadingExif = false
            )
        }
        if (initialItem.isVideo) {
            loadVideoPlaybackState(initialItem.id)
        }
    }

    fun closeViewer() {
        exifJob?.cancel()
        closeAiAnalysis()
        _uiState.update {
            it.copy(
                viewerSession = null,
                editingMediaItem = null,
                editingVideoItem = null,
                activeExifDetails = null,
                isLoadingExif = false
            )
        }
    }

    // Built-in photo editor

    fun openPhotoEditor(item: MediaItem) {
        if (item.isVideo) return
        _uiState.update { it.copy(editingMediaItem = item) }
    }

    fun closePhotoEditor() {
        _uiState.update { it.copy(editingMediaItem = null) }
    }

    fun onPhotoEditSaved(result: PhotoExportResult.Success) {
        if (result.savedAsCopy) {
            pendingSavedFocusUri = result.savedUri
        }
        // Clear Coil caches and bump the global refresh version so edited copies and in-place
        // overwrites immediately reload fresh pixels across viewer, grid, folders, and search.
        runCatching { SingletonImageLoader.get(appContext).memoryCache?.clear() }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { SingletonImageLoader.get(appContext).diskCache?.clear() }
        }
        _uiState.update {
            it.copy(
                editingMediaItem = null,
                mediaRefreshVersion = it.mediaRefreshVersion + 1L
            )
        }
        refreshMedia()
        // Follow-up query after MediaStore finishes committing pending rows or MediaScanner rescan.
        viewModelScope.launch {
            delay(380L)
            if (result.savedAsCopy && pendingSavedFocusUri != null) {
                refreshMedia()
            } else if (!result.savedAsCopy) {
                _uiState.update { it.copy(mediaRefreshVersion = it.mediaRefreshVersion + 1L) }
                refreshMedia()
            }
        }
        when {
            result.format == ExportFormat.GIF ->
                emitMessage(R.string.msg_photo_saved_gif, listOf(result.displayName))
            result.savedAsCopy ->
                emitMessage(R.string.msg_photo_saved_copy, listOf(result.displayName))
            else ->
                emitMessage(R.string.msg_photo_saved_overwrite, listOf(result.displayName))
        }
    }

    // Built-in video editor

    fun openVideoEditor(item: MediaItem) {
        if (!item.isVideo) return
        _uiState.update { it.copy(editingVideoItem = item) }
    }

    fun closeVideoEditor() {
        _uiState.update { it.copy(editingVideoItem = null) }
    }

    fun onVideoEditSaved(result: VideoExportResult.Success) {
        if (result.savedAsCopy) {
            pendingSavedFocusUri = result.savedUri
        }
        try {
            SingletonImageLoader.get(appContext).memoryCache?.clear()
        } catch (_: Throwable) {
            // Ignore cache clear failure.
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                SingletonImageLoader.get(appContext).diskCache?.clear()
            } catch (_: Throwable) {
                // Ignore cache clear failure.
            }
        }
        _uiState.update {
            it.copy(
                editingVideoItem = null,
                mediaRefreshVersion = it.mediaRefreshVersion + 1L
            )
        }
        refreshMedia()
        viewModelScope.launch {
            delay(380L)
            if (result.savedAsCopy && pendingSavedFocusUri != null) {
                refreshMedia()
            } else if (!result.savedAsCopy) {
                _uiState.update { it.copy(mediaRefreshVersion = it.mediaRefreshVersion + 1L) }
                refreshMedia()
            }
        }
        when {
            result.format == VideoExportFormat.GIF ->
                emitMessage(R.string.msg_video_saved_gif, listOf(result.displayName))
            result.savedAsCopy ->
                emitMessage(R.string.msg_video_saved_copy, listOf(result.displayName))
            else ->
                emitMessage(R.string.msg_video_saved_overwrite, listOf(result.displayName))
        }
    }

    fun onVideoFrameExtracted(result: PhotoExportResult.Success) {
        try {
            SingletonImageLoader.get(appContext).memoryCache?.clear()
        } catch (_: Throwable) {
            // Ignore cache clear failure.
        }
        _uiState.update {
            it.copy(mediaRefreshVersion = it.mediaRefreshVersion + 1L)
        }
        refreshMedia()
        viewModelScope.launch {
            delay(380L)
            refreshMedia()
        }
        emitMessage(R.string.video_editor_frame_saved, listOf(result.displayName))
    }

    fun onViewerCurrentItemChanged(item: MediaItem) {
        exifJob?.cancel()
        _uiState.update { it.copy(activeExifDetails = null, isLoadingExif = false) }
        if (item.isVideo) {
            loadVideoPlaybackState(item.id)
        }
    }

    fun loadExifFor(item: MediaItem) {
        exifJob?.cancel()
        if (item.isVideo) {
            _uiState.update { it.copy(activeExifDetails = MediaExifDetails(), isLoadingExif = false) }
            return
        }
        exifJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingExif = true) }
            val details = mediaRepository.readExifDetails(item)
            _uiState.update { it.copy(activeExifDetails = details, isLoadingExif = false) }
        }
    }

    // Annotations, favorites, notes & tags

    fun setFavorite(items: List<MediaItem>, favorite: Boolean) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            for (item in items) {
                database.setFavorite(item.id, item.stableKey, favorite)
            }
            reloadAnnotationsAndRecompute()
        }
    }

    fun toggleFavorite(item: MediaItem) {
        val currentlyFavorite = _uiState.value.annotations[item.id]?.isFavorite == true
        setFavorite(listOf(item), !currentlyFavorite)
    }

    fun saveNoteAndTags(item: MediaItem, note: String, customTags: List<String>) {
        viewModelScope.launch {
            database.updateUserNoteAndTags(item.id, item.stableKey, note, customTags)
            reloadAnnotationsAndRecompute()
            emitMessage(R.string.msg_note_saved)
        }
    }

    fun addUserTagsBatch(items: List<MediaItem>, tags: List<String>) {
        if (items.isEmpty() || tags.isEmpty()) return
        viewModelScope.launch {
            database.addUserTagsBatch(items.map { it.id to it.stableKey }, tags)
            reloadAnnotationsAndRecompute()
            emitMessage(R.string.msg_tags_added, listOf(items.size))
        }
    }

    fun removeAiTag(item: MediaItem, tag: String) {
        viewModelScope.launch {
            database.removeAiTag(item.id, tag)
            reloadAnnotationsAndRecompute()
            _uiState.update { state ->
                val panel = state.activeAiPanelState
                val currentResult = panel.result
                if (panel.mediaId == item.id && currentResult != null) {
                    val updatedTags = currentResult.tags.filterNot { it.equals(tag.trim(), ignoreCase = true) }
                    state.copy(
                        activeAiPanelState = panel.copy(
                            result = currentResult.copy(tags = updatedTags)
                        )
                    )
                } else {
                    state
                }
            }
        }
    }

    // Video playback state & timeline bookmarks

    private fun loadVideoPlaybackState(mediaId: Long) {
        viewModelScope.launch {
            val saved = database.getPlaybackState(mediaId) ?: return@launch
            _uiState.update { state ->
                state.copy(videoPlaybackStates = state.videoPlaybackStates + (mediaId to saved))
            }
        }
    }

    fun saveVideoPlaybackState(
        mediaId: Long,
        positionMs: Long,
        externalSubtitleUri: String,
        externalSubtitleName: String,
        subtitleEnabled: Boolean
    ) {
        val updatedState = VideoPlaybackState(
            mediaId = mediaId,
            lastPositionMs = positionMs.coerceAtLeast(0L),
            externalSubtitleUri = externalSubtitleUri,
            externalSubtitleName = externalSubtitleName,
            subtitleEnabled = subtitleEnabled,
            updatedAt = System.currentTimeMillis()
        )
        _uiState.update { state ->
            state.copy(videoPlaybackStates = state.videoPlaybackStates + (mediaId to updatedState))
        }
        viewModelScope.launch {
            database.savePlaybackState(updatedState)
        }
    }

    fun addVideoBookmark(item: MediaItem, positionMs: Long, note: String) {
        viewModelScope.launch {
            database.addBookmark(item.id, item.stableKey, positionMs, note)
            reloadBookmarksAndRecompute()
            emitMessage(R.string.msg_bookmark_saved)
        }
    }

    fun updateVideoBookmark(bookmarkId: Long, note: String) {
        viewModelScope.launch {
            database.updateBookmark(bookmarkId, note)
            reloadBookmarksAndRecompute()
            emitMessage(R.string.msg_bookmark_updated)
        }
    }

    fun deleteVideoBookmark(bookmarkId: Long) {
        viewModelScope.launch {
            database.deleteBookmark(bookmarkId)
            reloadBookmarksAndRecompute()
            emitMessage(R.string.msg_bookmark_deleted)
        }
    }

    // MediaStore file operations

    fun moveOrCopyItems(items: List<MediaItem>, targetFolderName: String, moveAfterCopy: Boolean) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val result = mediaRepository.copyOrMoveMediaToFolder(items, targetFolderName, moveAfterCopy)
            if (result.copiedCount <= 0) {
                val reason = result.errorMessage ?: localizedContext().getString(R.string.msg_operation_failed_generic)
                emitMessage(R.string.msg_move_copy_failed, listOf(reason))
                return@launch
            }

            if (moveAfterCopy && result.deleteIntentSender != null) {
                val remainingLegacy = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                    result.pendingDeleteUris
                } else {
                    emptyList()
                }
                pendingConsentAction = PendingConsentAction.MoveDeleteOriginals(
                    movedCount = result.copiedCount,
                    targetFolderName = targetFolderName,
                    remainingLegacyUris = remainingLegacy
                )
                _uiState.update { it.copy(pendingConsentIntentSender = result.deleteIntentSender) }
            } else {
                refreshMedia()
                if (moveAfterCopy) {
                    emitMessage(R.string.msg_moved_items, listOf(result.copiedCount, targetFolderName))
                } else {
                    emitMessage(R.string.msg_copied_items, listOf(result.copiedCount, targetFolderName))
                }
            }
        }
    }

    fun renameItem(item: MediaItem, newBaseName: String) {
        viewModelScope.launch {
            when (val result = mediaRepository.renameMedia(item, newBaseName)) {
                is RenameResult.Success -> {
                    refreshMedia()
                    emitMessage(R.string.msg_renamed)
                }
                is RenameResult.NeedsConsent -> {
                    pendingConsentAction = PendingConsentAction.Rename(item, newBaseName)
                    _uiState.update { it.copy(pendingConsentIntentSender = result.intentSender) }
                }
                is RenameResult.Failure -> {
                    emitMessage(R.string.msg_rename_failed, listOf(result.reason))
                }
            }
        }
    }

    fun deleteItems(items: List<MediaItem>, permanent: Boolean) {
        if (items.isEmpty()) return
        val uris = items.map { it.uri }

        viewModelScope.launch {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val sender = if (permanent) {
                    mediaRepository.createDeleteIntentSender(uris)
                } else {
                    mediaRepository.createTrashIntentSender(uris)
                }
                if (sender != null) {
                    pendingConsentAction = PendingConsentAction.Delete(
                        requestedCount = items.size,
                        permanent = permanent
                    )
                    _uiState.update { it.copy(pendingConsentIntentSender = sender) }
                } else {
                    emitMessage(R.string.msg_delete_failed)
                }
            } else {
                val (deletedCount, consentSender) = mediaRepository.deleteMediaLegacy(uris)
                if (consentSender != null) {
                    val remaining = uris.drop(deletedCount.coerceAtMost(uris.size))
                    pendingConsentAction = PendingConsentAction.Delete(
                        requestedCount = items.size,
                        permanent = true,
                        remainingLegacyUris = remaining
                    )
                    _uiState.update { it.copy(pendingConsentIntentSender = consentSender) }
                } else {
                    refreshMedia()
                    if (deletedCount > 0) {
                        emitMessage(R.string.msg_deleted_count, listOf(deletedCount))
                    } else {
                        emitMessage(R.string.msg_delete_failed)
                    }
                }
            }
        }
    }

    fun consumeConsentResult(granted: Boolean) {
        val action = pendingConsentAction
        pendingConsentAction = null
        _uiState.update { it.copy(pendingConsentIntentSender = null) }

        if (action == null) return

        viewModelScope.launch {
            when (action) {
                is PendingConsentAction.Delete -> {
                    if (!granted) return@launch
                    if (action.remainingLegacyUris.isNotEmpty() && Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                        val (deleted, nextSender) = mediaRepository.deleteMediaLegacy(action.remainingLegacyUris)
                        if (nextSender != null) {
                            val nextRemaining = action.remainingLegacyUris.drop(deleted.coerceAtMost(action.remainingLegacyUris.size))
                            pendingConsentAction = action.copy(remainingLegacyUris = nextRemaining)
                            _uiState.update { it.copy(pendingConsentIntentSender = nextSender) }
                            return@launch
                        }
                    }
                    refreshMedia()
                    if (action.permanent || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                        emitMessage(R.string.msg_deleted_count, listOf(action.requestedCount))
                    } else {
                        emitMessage(R.string.msg_moved_to_trash_count, listOf(action.requestedCount))
                    }
                }

                is PendingConsentAction.MoveDeleteOriginals -> {
                    if (!granted) {
                        refreshMedia()
                        emitMessage(R.string.msg_copied_originals_kept, listOf(action.movedCount, action.targetFolderName))
                        return@launch
                    }
                    if (action.remainingLegacyUris.isNotEmpty() && Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                        val (deleted, nextSender) = mediaRepository.deleteMediaLegacy(action.remainingLegacyUris)
                        if (nextSender != null) {
                            val nextRemaining = action.remainingLegacyUris.drop(deleted.coerceAtMost(action.remainingLegacyUris.size))
                            pendingConsentAction = action.copy(remainingLegacyUris = nextRemaining)
                            _uiState.update { it.copy(pendingConsentIntentSender = nextSender) }
                            return@launch
                        }
                    }
                    refreshMedia()
                    emitMessage(R.string.msg_moved_items, listOf(action.movedCount, action.targetFolderName))
                }

                is PendingConsentAction.Rename -> {
                    if (!granted) return@launch
                    when (val retry = mediaRepository.renameMedia(action.item, action.newBaseName)) {
                        is RenameResult.Success -> {
                            refreshMedia()
                            emitMessage(R.string.msg_renamed)
                        }
                        is RenameResult.Failure -> emitMessage(R.string.msg_rename_failed, listOf(retry.reason))
                        is RenameResult.NeedsConsent -> emitMessage(
                            R.string.msg_rename_failed,
                            listOf(localizedContext().getString(R.string.msg_operation_failed_generic))
                        )
                    }
                }
            }
        }
    }

    // Search & filters

    fun updateSearchFilter(filter: SearchFilterState) {
        _uiState.update { it.copy(searchFilterState = filter) }
        recomputeSearchHits()
    }

    private fun recomputeSearchHits() {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val state = _uiState.value
            val bookmarks = cachedBookmarksList
            val hits = withContext(Dispatchers.Default) {
                LocalSearchEngine.search(
                    items = state.allMedia,
                    annotations = state.annotations,
                    bookmarks = bookmarks,
                    filter = state.searchFilterState
                )
            }
            _uiState.update { it.copy(searchHits = hits) }
        }
    }

    // Local cleanup: duplicates & large files

    fun startDuplicateScan() {
        if (_uiState.value.isScanningDuplicates) return
        val items = _uiState.value.allMedia
        duplicateScanJob?.cancel()
        duplicateScanJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isScanningDuplicates = true,
                    duplicateScanProgress = DuplicateScanProgress(0, items.size)
                )
            }
            try {
                val groups = duplicateFinder.findDuplicates(items) { progress ->
                    _uiState.update { it.copy(duplicateScanProgress = progress) }
                }
                _uiState.update {
                    it.copy(
                        duplicateGroups = groups,
                        isScanningDuplicates = false,
                        hasScannedDuplicates = true,
                        duplicateScanProgress = null
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isScanningDuplicates = false, duplicateScanProgress = null) }
                throw e
            } catch (_: Throwable) {
                _uiState.update { it.copy(isScanningDuplicates = false, duplicateScanProgress = null) }
            }
        }
    }

    fun cancelDuplicateScan() {
        duplicateScanJob?.cancel()
        duplicateScanJob = null
        _uiState.update { it.copy(isScanningDuplicates = false, duplicateScanProgress = null) }
    }

    // Local JSON backup & AI index cleanup

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            GalleryBackupManager.exportToUri(appContext, uri, database)
                .onSuccess { payload ->
                    emitMessage(
                        R.string.msg_backup_exported,
                        listOf(payload.annotations.size, payload.videoBookmarks.size)
                    )
                }
                .onFailure { err ->
                    val detail = err.message ?: localizedContext().getString(R.string.msg_operation_failed_generic)
                    emitMessage(R.string.msg_backup_export_failed, listOf(detail))
                }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            GalleryBackupManager.importFromUri(appContext, uri, database, _uiState.value.allMedia)
                .onSuccess { summary ->
                    reloadAnnotationsAndBookmarksAndRecompute()
                    emitMessage(
                        R.string.msg_backup_imported,
                        listOf(summary.restoredAnnotations, summary.restoredBookmarks)
                    )
                }
                .onFailure { err ->
                    val detail = err.message ?: localizedContext().getString(R.string.msg_operation_failed_generic)
                    emitMessage(R.string.msg_backup_import_failed, listOf(detail))
                }
        }
    }

    fun clearAllAiAnalysis() {
        viewModelScope.launch {
            database.clearAllAiAnalysis()
            reloadAnnotationsAndRecompute()
            _uiState.update { state ->
                state.copy(
                    activeAiPanelState = state.activeAiPanelState.copy(result = null)
                )
            }
            emitMessage(R.string.msg_ai_index_cleared)
        }
    }

    // Privacy-first AI configuration & local model management

    fun setAiEngineMode(mode: AiEngineMode) {
        viewModelScope.launch { settingsRepository.setAiEngineMode(mode) }
    }

    fun setLocalModelPreset(preset: LocalModelPreset) {
        viewModelScope.launch { settingsRepository.setLocalModelPreset(preset) }
    }

    fun setHfMirrorBaseUrl(url: String) {
        viewModelScope.launch { settingsRepository.setHfMirrorBaseUrl(url) }
    }

    fun setHfAccessToken(token: String) {
        viewModelScope.launch { settingsRepository.setHfAccessToken(token) }
    }

    fun setCustomAiConfig(baseUrl: String, model: String, apiKey: String) {
        _uiState.update {
            it.copy(
                customEndpointTestResult = null,
                customEndpointTestSuccess = null
            )
        }
        viewModelScope.launch { settingsRepository.setCustomAiConfig(baseUrl, model, apiKey) }
    }

    fun setAiMaxImageDimension(dimension: Int) {
        viewModelScope.launch { settingsRepository.setAiMaxImageDimension(dimension) }
    }

    fun acknowledgeCustomEndpointWarning() {
        viewModelScope.launch { settingsRepository.setCustomEndpointWarningAcked(true) }
    }

    fun startModelDownload(modelId: String) {
        val state = _uiState.value
        if (!state.deviceAiCapability.is64BitSupported) return
        val spec = ModelCatalog.findById(modelId) ?: return
        val url = ModelCatalog.buildDownloadUrl(spec, state.prefs.hfMirrorBaseUrl)
        val destination = ModelCatalog.getModelFile(appContext, spec)
        val token = state.prefs.hfAccessToken.ifBlank { null }

        downloader.startDownload(
            modelId = spec.id,
            url = url,
            destinationFile = destination,
            threadCount = MODEL_DOWNLOAD_THREADS,
            bearerToken = token,
            fallbackTotalBytes = spec.approximateBytes
        )
    }

    fun pauseModelDownload(modelId: String) {
        downloader.pauseDownload(modelId)
        viewModelScope.launch { refreshInstalledModels() }
    }

    fun cancelModelDownload(modelId: String) {
        val spec = ModelCatalog.findById(modelId)
        val destFile = spec?.let { ModelCatalog.getModelFile(appContext, it) }
        downloader.cancelDownload(modelId, destFile)
        viewModelScope.launch { refreshInstalledModels() }
    }

    fun deleteLocalModel(modelId: String) {
        val spec = ModelCatalog.findById(modelId) ?: return
        viewModelScope.launch {
            val destFile = ModelCatalog.getModelFile(appContext, spec)
            downloader.cancelDownload(modelId, destFile)
            downloader.clearStatus(modelId)
            if (localGemmaEngine.activeModelPath == destFile.absolutePath) {
                galleryAiService.unloadLocalModel()
            }
            withContext(Dispatchers.IO) {
                ModelCatalog.deleteModel(appContext, spec)
            }
            refreshInstalledModels()
            syncModelLoadedFlag()
            emitMessage(R.string.msg_model_deleted, listOf(spec.displayName))
        }
    }

    fun importLocalModelFromUri(uri: Uri, displayName: String? = null) {
        if (_uiState.value.isImportingModel) return
        importModelJob?.cancel()
        importModelJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isImportingModel = true,
                    modelImportProgressText = ""
                )
            }
            try {
                val previousImported = _uiState.value.prefs.importedModelPath
                val importedFile = ModelCatalog.importLocalModel(
                    context = appContext,
                    sourceUri = uri,
                    displayName = displayName
                ) { copied, total ->
                    val label = if (total > 0L) {
                        "${GalleryFormatters.formatFileSize(copied)} / ${GalleryFormatters.formatFileSize(total)}"
                    } else {
                        GalleryFormatters.formatFileSize(copied)
                    }
                    _uiState.update { it.copy(modelImportProgressText = label) }
                }
                if (previousImported.isNotBlank() && localGemmaEngine.activeModelPath == previousImported) {
                    galleryAiService.unloadLocalModel()
                }
                settingsRepository.setImportedModelPath(importedFile.absolutePath)
                settingsRepository.setLocalModelPreset(LocalModelPreset.CUSTOM_IMPORTED)
                refreshInstalledModels()
                syncModelLoadedFlag()
                emitMessage(R.string.msg_model_imported, listOf(importedFile.name))
            } catch (e: CancellationException) {
                throw e
            } catch (err: Throwable) {
                val detail = err.message ?: localizedContext().getString(R.string.msg_operation_failed_generic)
                emitMessage(R.string.msg_model_import_failed, listOf(detail))
            } finally {
                _uiState.update {
                    it.copy(
                        isImportingModel = false,
                        modelImportProgressText = ""
                    )
                }
            }
        }
    }

    fun deleteImportedModel() {
        viewModelScope.launch {
            val currentPath = _uiState.value.prefs.importedModelPath
            val fileName = File(currentPath).name.ifBlank { "model" }
            if (currentPath.isNotBlank() && localGemmaEngine.activeModelPath == currentPath) {
                galleryAiService.unloadLocalModel()
            }
            withContext(Dispatchers.IO) {
                ModelCatalog.deleteImportedModel(currentPath)
            }
            settingsRepository.setImportedModelPath("")
            if (_uiState.value.prefs.localModelPreset == LocalModelPreset.CUSTOM_IMPORTED) {
                val fallback = if (ModelCatalog.isModelDownloaded(appContext, ModelCatalog.GEMMA_4_E4B) &&
                    !ModelCatalog.isModelDownloaded(appContext, ModelCatalog.GEMMA_4_E2B)
                ) {
                    LocalModelPreset.GEMMA_4_E4B
                } else {
                    LocalModelPreset.GEMMA_4_E2B
                }
                settingsRepository.setLocalModelPreset(fallback)
            }
            refreshInstalledModels()
            syncModelLoadedFlag()
            emitMessage(R.string.msg_model_deleted, listOf(fileName))
        }
    }

    fun unloadLocalModel() {
        viewModelScope.launch {
            galleryAiService.unloadLocalModel()
            syncModelLoadedFlag()
            emitMessage(R.string.msg_model_unloaded)
        }
    }

    fun testCustomEndpoint(
        baseUrl: String = _uiState.value.prefs.customAiBaseUrl,
        model: String = _uiState.value.prefs.customAiModel,
        apiKey: String = _uiState.value.prefs.customAiApiKey
    ) {
        testEndpointJob?.cancel()
        testEndpointJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isTestingCustomEndpoint = true,
                    customEndpointTestResult = null,
                    customEndpointTestSuccess = null
                )
            }
            val startMs = System.currentTimeMillis()
            val result = galleryAiService.testCustomEndpoint(
                baseUrl = baseUrl.trim(),
                model = model.trim(),
                apiKey = apiKey.trim()
            )
            val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            val ctx = localizedContext()
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isTestingCustomEndpoint = false,
                            customEndpointTestSuccess = true,
                            customEndpointTestResult = ctx.getString(R.string.test_success, elapsedMs)
                        )
                    }
                },
                onFailure = { err ->
                    val detail = err.message?.takeIf { it.isNotBlank() }
                        ?: ctx.getString(R.string.error_connection_failed)
                    _uiState.update {
                        it.copy(
                            isTestingCustomEndpoint = false,
                            customEndpointTestSuccess = false,
                            customEndpointTestResult = ctx.getString(R.string.test_failed, detail)
                        )
                    }
                }
            )
        }
    }

    // AI analysis, follow-up Q&A, batch indexing & semantic search

    fun resolveActiveAiConfig(useLocalOverride: Boolean? = null): AiEndpointConfig {
        val prefs = _uiState.value.prefs
        val useLocal = useLocalOverride ?: (prefs.aiEngineMode == AiEngineMode.LOCAL_GEMMA)
        return AiEndpointConfig(
            useLocalModel = useLocal,
            localModelPath = resolveInstalledLocalModelPath(prefs),
            customBaseUrl = prefs.customAiBaseUrl,
            customModel = prefs.customAiModel,
            customApiKey = prefs.customAiApiKey,
            maxImageDimension = prefs.aiMaxImageDimension,
            outputLanguageCode = prefs.language.apiLanguageCode()
        )
    }

    fun openAiAnalysis(item: MediaItem, videoFramePositionMs: Long? = null) {
        aiAnalysisJob?.cancel()
        aiChatJob?.cancel()
        val existingAnnotation = _uiState.value.annotations[item.id]
        val prefilledResult = if (videoFramePositionMs == null && existingAnnotation?.hasAiAnalysis == true) {
            AiAnalysisResult(
                summary = existingAnnotation.aiSummary,
                tags = existingAnnotation.aiTags,
                ocrText = existingAnnotation.aiOcrText,
                sceneNotes = existingAnnotation.aiSceneNotes,
                modelLabel = existingAnnotation.aiModelUsed
            )
        } else {
            null
        }

        _uiState.update {
            it.copy(
                activeAiPanelState = ActiveAiPanelState(
                    mediaId = item.id,
                    videoFramePositionMs = videoFramePositionMs,
                    isAnalyzing = false,
                    streamingPreview = "",
                    result = prefilledResult,
                    errorMessage = null,
                    chatMessages = emptyList(),
                    isChatLoading = false,
                    useLocalEngineOverride = null
                )
            )
        }
    }

    fun closeAiAnalysis() {
        aiAnalysisJob?.cancel()
        aiChatJob?.cancel()
        _uiState.update { it.copy(activeAiPanelState = ActiveAiPanelState()) }
    }

    fun setAiPanelEngineOverride(useLocal: Boolean) {
        _uiState.update { state ->
            state.copy(
                activeAiPanelState = state.activeAiPanelState.copy(
                    useLocalEngineOverride = useLocal,
                    errorMessage = null
                )
            )
        }
    }

    fun runAiAnalysis(item: MediaItem, videoFramePositionMs: Long? = null) {
        aiAnalysisJob?.cancel()
        val config = resolveActiveAiConfig(_uiState.value.activeAiPanelState.useLocalEngineOverride)
        val validationError = validateAiConfig(config)
        if (validationError != null) {
            _uiState.update { state ->
                state.copy(
                    activeAiPanelState = state.activeAiPanelState.copy(
                        mediaId = item.id,
                        videoFramePositionMs = videoFramePositionMs,
                        isAnalyzing = false,
                        streamingPreview = "",
                        errorMessage = validationError
                    )
                )
            }
            return
        }

        aiAnalysisJob = viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    activeAiPanelState = state.activeAiPanelState.copy(
                        mediaId = item.id,
                        videoFramePositionMs = videoFramePositionMs,
                        isAnalyzing = true,
                        streamingPreview = "",
                        errorMessage = null
                    )
                )
            }

            val bitmap = extractBitmapForAi(item, videoFramePositionMs, config.maxImageDimension)
            if (bitmap == null) {
                _uiState.update { state ->
                    state.copy(
                        activeAiPanelState = state.activeAiPanelState.copy(
                            isAnalyzing = false,
                            errorMessage = localizedContext().getString(R.string.msg_ai_image_load_failed)
                        )
                    )
                }
                return@launch
            }

            val streamBuffer = StringBuilder()
            var lastEmitNs = 0L

            try {
                val result = galleryAiService.analyzeBitmap(
                    bitmap = bitmap,
                    config = config,
                    isVideoFrame = videoFramePositionMs != null,
                    onStreamToken = { chunk ->
                        streamBuffer.append(chunk)
                        val nowNs = System.nanoTime()
                        if (nowNs - lastEmitNs >= STREAM_PREVIEW_THROTTLE_NS) {
                            lastEmitNs = nowNs
                            val preview = streamBuffer.toString()
                            _uiState.update { state ->
                                state.copy(
                                    activeAiPanelState = state.activeAiPanelState.copy(
                                        streamingPreview = preview
                                    )
                                )
                            }
                        }
                    }
                )
                syncModelLoadedFlag()

                result.fold(
                    onSuccess = { analysis ->
                        _uiState.update { state ->
                            state.copy(
                                activeAiPanelState = state.activeAiPanelState.copy(
                                    isAnalyzing = false,
                                    streamingPreview = "",
                                    result = analysis,
                                    errorMessage = null
                                )
                            )
                        }
                        val existing = _uiState.value.annotations[item.id]
                        if (videoFramePositionMs == null || existing?.hasAiAnalysis != true) {
                            database.updateAiAnalysis(
                                mediaId = item.id,
                                stableKey = item.stableKey,
                                summary = analysis.summary,
                                tags = analysis.tags,
                                ocrText = analysis.ocrText,
                                sceneNotes = analysis.sceneNotes,
                                modelUsed = analysis.modelLabel
                            )
                            reloadAnnotationsAndRecompute()
                        }
                    },
                    onFailure = { err ->
                        _uiState.update { state ->
                            state.copy(
                                activeAiPanelState = state.activeAiPanelState.copy(
                                    isAnalyzing = false,
                                    streamingPreview = "",
                                    errorMessage = formatAiError(err)
                                )
                            )
                        }
                    }
                )
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
    }

    fun sendAiFollowUp(item: MediaItem, videoFramePositionMs: Long? = null, question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return

        val panelBefore = _uiState.value.activeAiPanelState
        val config = resolveActiveAiConfig(panelBefore.useLocalEngineOverride)
        val validationError = validateAiConfig(config)
        if (validationError != null) {
            _uiState.update { state ->
                state.copy(
                    activeAiPanelState = state.activeAiPanelState.copy(errorMessage = validationError)
                )
            }
            return
        }

        val priorHistory = panelBefore.chatMessages
        val priorAnalysis = panelBefore.result ?: _uiState.value.annotations[item.id]
            ?.takeIf { videoFramePositionMs == null && it.hasAiAnalysis }
            ?.let {
                AiAnalysisResult(
                    summary = it.aiSummary,
                    tags = it.aiTags,
                    ocrText = it.aiOcrText,
                    sceneNotes = it.aiSceneNotes,
                    modelLabel = it.aiModelUsed
                )
            }

        aiChatJob?.cancel()
        aiChatJob = viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    activeAiPanelState = state.activeAiPanelState.copy(
                        chatMessages = priorHistory + AiChatMessage(isUser = true, text = trimmed),
                        isChatLoading = true,
                        errorMessage = null
                    )
                )
            }

            val bitmap = extractBitmapForAi(item, videoFramePositionMs, config.maxImageDimension)
            if (bitmap == null) {
                _uiState.update { state ->
                    state.copy(
                        activeAiPanelState = state.activeAiPanelState.copy(
                            isChatLoading = false,
                            errorMessage = localizedContext().getString(R.string.msg_ai_image_load_failed)
                        )
                    )
                }
                return@launch
            }

            try {
                val result = galleryAiService.askFollowUp(
                    bitmap = bitmap,
                    config = config,
                    priorAnalysis = priorAnalysis,
                    history = priorHistory,
                    question = trimmed
                )
                syncModelLoadedFlag()

                result.fold(
                    onSuccess = { reply ->
                        _uiState.update { state ->
                            state.copy(
                                activeAiPanelState = state.activeAiPanelState.copy(
                                    chatMessages = state.activeAiPanelState.chatMessages +
                                        AiChatMessage(isUser = false, text = reply),
                                    isChatLoading = false,
                                    errorMessage = null
                                )
                            )
                        }
                    },
                    onFailure = { err ->
                        _uiState.update { state ->
                            state.copy(
                                activeAiPanelState = state.activeAiPanelState.copy(
                                    isChatLoading = false,
                                    errorMessage = formatAiError(err)
                                )
                            )
                        }
                    }
                )
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
    }

    fun startBatchAiIndexRecent30() {
        val state = _uiState.value
        val recentUnindexed = state.allMedia
            .asSequence()
            .filter { !it.isVideo && state.annotations[it.id]?.hasAiAnalysis != true }
            .take(BATCH_RECENT_LIMIT)
            .toList()
        if (recentUnindexed.isEmpty()) {
            emitMessage(R.string.msg_all_photos_already_indexed)
            return
        }
        startBatchAiIndex(recentUnindexed)
    }

    fun startBatchAiIndex(items: List<MediaItem>) {
        val state = _uiState.value
        val queue = items.filter { !it.isVideo && state.annotations[it.id]?.hasAiAnalysis != true }
        if (queue.isEmpty()) {
            emitMessage(R.string.msg_no_unindexed_photos)
            return
        }

        val config = resolveActiveAiConfig()
        val validationError = validateAiConfig(config)
        if (validationError != null) {
            _uiState.update {
                it.copy(batchAiIndexState = BatchAiIndexState(errorMessage = validationError))
            }
            emitMessage(R.string.msg_ai_not_ready)
            return
        }

        batchIndexJob?.cancel()
        batchPausedFlow.value = false

        batchIndexJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    batchAiIndexState = BatchAiIndexState(
                        isRunning = true,
                        isPaused = false,
                        processedCount = 0,
                        totalCount = queue.size,
                        failedCount = 0,
                        currentFileName = queue.first().displayName,
                        errorMessage = null
                    )
                )
            }
            emitMessage(R.string.msg_batch_index_started, listOf(queue.size))

            var processed = 0
            var failed = 0
            var fatalError: String? = null

            try {
                for (item in queue) {
                    if (batchPausedFlow.value) {
                        batchPausedFlow.first { !it }
                    }

                    val activeConfig = resolveActiveAiConfig()
                    _uiState.update { current ->
                        current.copy(
                            batchAiIndexState = current.batchAiIndexState.copy(
                                currentFileName = item.displayName
                            )
                        )
                    }

                    val bitmap = mediaRepository.loadScaledBitmap(item.uri, activeConfig.maxImageDimension)
                    if (bitmap == null) {
                        failed++
                        processed++
                        updateBatchProgress(processed, failed)
                        continue
                    }

                    try {
                        val analysisResult = galleryAiService.analyzeBitmap(
                            bitmap = bitmap,
                            config = activeConfig,
                            isVideoFrame = false
                        )
                        syncModelLoadedFlag()

                        analysisResult.fold(
                            onSuccess = { analysis ->
                                database.updateAiAnalysis(
                                    mediaId = item.id,
                                    stableKey = item.stableKey,
                                    summary = analysis.summary,
                                    tags = analysis.tags,
                                    ocrText = analysis.ocrText,
                                    sceneNotes = analysis.sceneNotes,
                                    modelUsed = analysis.modelLabel
                                )
                                val refreshed = database.getAnnotation(item.id)
                                if (refreshed != null) {
                                    _uiState.update { current ->
                                        val updatedMap = current.annotations + (item.id to refreshed)
                                        current.copy(
                                            annotations = updatedMap,
                                            smartCollectionCounts = computeSmartCollectionCounts(
                                                current.allMedia,
                                                updatedMap,
                                                current.videoBookmarkCounts
                                            )
                                        )
                                    }
                                }
                            },
                            onFailure = { err ->
                                failed++
                                if (err is UnsupportedOperationException || err is IllegalStateException) {
                                    fatalError = formatAiError(err)
                                }
                            }
                        )
                    } finally {
                        if (!bitmap.isRecycled) {
                            bitmap.recycle()
                        }
                    }

                    processed++
                    updateBatchProgress(processed, failed)

                    if (fatalError != null) break
                }

                recomputeSearchHits()
                _uiState.update {
                    it.copy(
                        batchAiIndexState = BatchAiIndexState(
                            isRunning = false,
                            isPaused = false,
                            processedCount = processed,
                            totalCount = queue.size,
                            failedCount = failed,
                            currentFileName = "",
                            errorMessage = fatalError
                        )
                    )
                }
                if (fatalError == null) {
                    val succeeded = (processed - failed).coerceAtLeast(0)
                    emitMessage(R.string.msg_batch_index_complete, listOf(succeeded, queue.size))
                }
            } catch (e: CancellationException) {
                recomputeSearchHits()
                _uiState.update { it.copy(batchAiIndexState = BatchAiIndexState()) }
                throw e
            }
        }
    }

    fun togglePauseBatchAiIndex() {
        if (!_uiState.value.batchAiIndexState.isRunning) return
        val nextPaused = !batchPausedFlow.value
        batchPausedFlow.value = nextPaused
        _uiState.update { state ->
            state.copy(batchAiIndexState = state.batchAiIndexState.copy(isPaused = nextPaused))
        }
    }

    fun cancelBatchAiIndex() {
        batchPausedFlow.value = false
        batchIndexJob?.cancel()
        batchIndexJob = null
        _uiState.update { it.copy(batchAiIndexState = BatchAiIndexState()) }
    }

    fun runSemanticSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            clearSemanticSearch()
            return
        }

        val config = resolveActiveAiConfig()
        val validationError = validateAiConfig(config)
        if (validationError != null) {
            _uiState.update {
                it.copy(
                    semanticSearchState = SemanticSearchState(
                        isSearching = false,
                        query = trimmed,
                        results = emptyList(),
                        errorMessage = validationError
                    )
                )
            }
            return
        }

        semanticSearchJob?.cancel()
        semanticSearchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    semanticSearchState = SemanticSearchState(
                        isSearching = true,
                        query = trimmed,
                        results = emptyList(),
                        errorMessage = null
                    )
                )
            }

            val candidates = withContext(Dispatchers.Default) {
                buildSemanticSearchCandidates(_uiState.value)
            }
            val result = galleryAiService.semanticSearch(trimmed, candidates, config)
            syncModelLoadedFlag()

            result.fold(
                onSuccess = { matches ->
                    _uiState.update {
                        it.copy(
                            semanticSearchState = SemanticSearchState(
                                isSearching = false,
                                query = trimmed,
                                results = matches,
                                errorMessage = null
                            )
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            semanticSearchState = SemanticSearchState(
                                isSearching = false,
                                query = trimmed,
                                results = emptyList(),
                                errorMessage = formatAiError(err)
                            )
                        )
                    }
                }
            )
        }
    }

    fun clearSemanticSearch() {
        semanticSearchJob?.cancel()
        semanticSearchJob = null
        _uiState.update { it.copy(semanticSearchState = SemanticSearchState()) }
    }

    fun consumeSnackbarMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        mediaLoadJob?.cancel()
        searchJob?.cancel()
        semanticSearchJob?.cancel()
        batchIndexJob?.cancel()
        duplicateScanJob?.cancel()
        exifJob?.cancel()
        aiAnalysisJob?.cancel()
        aiChatJob?.cancel()
        importModelJob?.cancel()
        testEndpointJob?.cancel()

        downloader.shutdown()
        runCatching { database.close() }
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { galleryAiService.unloadLocalModel() }
        }
        super.onCleared()
    }

    // Internal helpers

    private suspend fun refreshInstalledModels() {
        val importedPath = _uiState.value.prefs.importedModelPath
        val (sizes, partials) = withContext(Dispatchers.IO) {
            val sizeMap = LinkedHashMap<String, Long>(3)
            val partialSet = LinkedHashSet<String>()

            for (spec in ModelCatalog.OFFICIAL_MODELS) {
                sizeMap[spec.id] = ModelCatalog.getInstalledModelSizeBytes(appContext, spec)
                if (ModelCatalog.hasPartialDownload(appContext, spec)) {
                    partialSet.add(spec.id)
                }
            }

            val importedSize = if (importedPath.isNotBlank()) {
                val file = File(importedPath)
                if (file.exists() && file.isFile) file.length() else 0L
            } else {
                0L
            }
            sizeMap[GalleryUiState.IMPORTED_MODEL_SIZE_KEY] = importedSize

            sizeMap to partialSet
        }

        _uiState.update {
            it.copy(
                installedModelSizes = sizes,
                partialDownloadModelIds = partials
            )
        }
    }

    private fun syncModelLoadedFlag() {
        val loaded = localGemmaEngine.activeModelPath != null
        _uiState.update { it.copy(isLocalModelLoadedInRam = loaded) }
    }

    private fun resolveInstalledLocalModelPath(prefs: UserPreferences): String? {
        return when (prefs.localModelPreset) {
            LocalModelPreset.GEMMA_4_E2B -> {
                if (ModelCatalog.isModelDownloaded(appContext, ModelCatalog.GEMMA_4_E2B)) {
                    ModelCatalog.getModelFile(appContext, ModelCatalog.GEMMA_4_E2B).absolutePath
                } else {
                    null
                }
            }
            LocalModelPreset.GEMMA_4_E4B -> {
                if (ModelCatalog.isModelDownloaded(appContext, ModelCatalog.GEMMA_4_E4B)) {
                    ModelCatalog.getModelFile(appContext, ModelCatalog.GEMMA_4_E4B).absolutePath
                } else {
                    null
                }
            }
            LocalModelPreset.CUSTOM_IMPORTED -> {
                prefs.importedModelPath.takeIf { path ->
                    path.isNotBlank() && File(path).let { it.exists() && it.isFile }
                }
            }
        }
    }

    private fun validateAiConfig(config: AiEndpointConfig): String? {
        val ctx = localizedContext()
        return if (config.useLocalModel) {
            when {
                !_uiState.value.deviceAiCapability.is64BitSupported ->
                    ctx.getString(R.string.ai_local_unsupported_32bit)
                config.localModelPath.isNullOrBlank() ->
                    ctx.getString(R.string.ai_local_model_missing)
                else -> null
            }
        } else {
            if (config.customBaseUrl.isBlank() || config.customModel.isBlank()) {
                ctx.getString(R.string.ai_custom_endpoint_missing)
            } else {
                null
            }
        }
    }

    private suspend fun extractBitmapForAi(
        item: MediaItem,
        videoFramePositionMs: Long?,
        maxDimension: Int
    ) = when {
        videoFramePositionMs != null ->
            mediaRepository.extractVideoFrame(item.uri, videoFramePositionMs, maxDimension)
        item.isVideo ->
            mediaRepository.extractVideoFrame(item.uri, 0L, maxDimension)
        else ->
            mediaRepository.loadScaledBitmap(item.uri, maxDimension)
    }

    private fun buildSemanticSearchCandidates(state: GalleryUiState): List<AiSearchCandidate> {
        val locale = Locale.US
        val rich = mutableListOf<AiSearchCandidate>()
        val basic = mutableListOf<AiSearchCandidate>()

        for (item in state.allMedia) {
            val ann = state.annotations[item.id]
            val bookmarks = state.videoBookmarksByMediaId[item.id].orEmpty()
            val candidate = AiSearchCandidate(
                mediaId = item.id,
                displayName = item.displayName,
                folderName = item.bucketName,
                dateLabel = if (item.effectiveTimestampMs > 0L) {
                    GalleryFormatters.formatDateHeader(item.effectiveTimestampMs, locale)
                } else {
                    ""
                },
                userNote = ann?.userNote.orEmpty(),
                customTags = ann?.userTags.orEmpty(),
                aiSummary = ann?.aiSummary.orEmpty(),
                aiTags = ann?.aiTags.orEmpty(),
                ocrText = ann?.aiOcrText.orEmpty(),
                bookmarkNotes = bookmarks.map { it.note }
            )
            if (ann?.hasAiAnalysis == true || ann?.hasUserContent == true || bookmarks.isNotEmpty()) {
                rich.add(candidate)
            } else {
                basic.add(candidate)
            }
        }

        return (rich + basic).take(MAX_SEMANTIC_POOL_SIZE)
    }

    private suspend fun reloadAnnotationsAndRecompute() {
        val annotations = database.getAllAnnotations()
        _uiState.update { state ->
            state.copy(
                annotations = annotations,
                smartCollectionCounts = computeSmartCollectionCounts(
                    state.allMedia,
                    annotations,
                    state.videoBookmarkCounts
                )
            )
        }
        recomputeSearchHits()
    }

    private suspend fun reloadBookmarksAndRecompute() {
        val bookmarks = database.getAllBookmarks()
        cachedBookmarksList = bookmarks
        val byMedia = bookmarks.groupBy { it.mediaId }
        val counts = byMedia.mapValues { it.value.size }
        _uiState.update { state ->
            state.copy(
                videoBookmarksByMediaId = byMedia,
                videoBookmarkCounts = counts,
                smartCollectionCounts = computeSmartCollectionCounts(
                    state.allMedia,
                    state.annotations,
                    counts
                )
            )
        }
        recomputeSearchHits()
    }

    private suspend fun reloadAnnotationsAndBookmarksAndRecompute() {
        val annotations = database.getAllAnnotations()
        val bookmarks = database.getAllBookmarks()
        cachedBookmarksList = bookmarks
        val byMedia = bookmarks.groupBy { it.mediaId }
        val counts = byMedia.mapValues { it.value.size }
        _uiState.update { state ->
            state.copy(
                annotations = annotations,
                videoBookmarksByMediaId = byMedia,
                videoBookmarkCounts = counts,
                smartCollectionCounts = computeSmartCollectionCounts(
                    state.allMedia,
                    annotations,
                    counts
                )
            )
        }
        recomputeSearchHits()
    }

    private fun updateBatchProgress(processed: Int, failed: Int) {
        _uiState.update { current ->
            current.copy(
                batchAiIndexState = current.batchAiIndexState.copy(
                    processedCount = processed,
                    failedCount = failed
                )
            )
        }
    }

    private fun computeSmartCollectionCounts(
        items: List<MediaItem>,
        annotations: Map<Long, MediaAnnotation>,
        bookmarkCounts: Map<Long, Int>
    ): Map<SmartCollectionType, Int> {
        var favorites = 0
        var videos = 0
        var screenshots = 0
        var noted = 0
        var aiAnalyzed = 0

        for (item in items) {
            val ann = annotations[item.id]
            if (ann?.isFavorite == true) favorites++
            if (item.mediaType == MediaType.VIDEO) videos++
            if (item.isScreenshot) screenshots++
            if (hasUserNoteOrBookmark(ann, bookmarkCounts[item.id] ?: 0)) noted++
            if (ann?.hasAiAnalysis == true) aiAnalyzed++
        }

        return mapOf(
            SmartCollectionType.FAVORITES to favorites,
            SmartCollectionType.VIDEOS to videos,
            SmartCollectionType.SCREENSHOTS to screenshots,
            SmartCollectionType.NOTED to noted,
            SmartCollectionType.AI_ANALYZED to aiAnalyzed
        )
    }

    private fun hasUserNoteOrBookmark(annotation: MediaAnnotation?, bookmarkCount: Int): Boolean {
        return bookmarkCount > 0 ||
            annotation?.userNote?.isNotBlank() == true ||
            annotation?.userTags?.isNotEmpty() == true
    }

    private fun syncViewerSession(
        session: ViewerSession?,
        mediaById: Map<Long, MediaItem>,
        focusItem: MediaItem? = null
    ): ViewerSession? {
        if (session == null) return null
        val updatedItems = session.items.mapNotNull { mediaById[it.id] }.toMutableList()
        if (focusItem != null) {
            val existingIdx = updatedItems.indexOfFirst { it.id == focusItem.id }
            if (existingIdx >= 0) {
                return session.copy(
                    items = updatedItems,
                    initialIndex = existingIdx,
                    focusNonce = session.focusNonce + 1L
                )
            }
            updatedItems.add(0, focusItem)
            return session.copy(
                items = updatedItems,
                initialIndex = 0,
                focusNonce = session.focusNonce + 1L
            )
        }
        if (updatedItems.isEmpty()) return null
        return session.copy(
            items = updatedItems,
            initialIndex = session.initialIndex.coerceIn(0, updatedItems.lastIndex)
        )
    }

    private fun presetForModelId(modelId: String): LocalModelPreset? = when (modelId) {
        ModelCatalog.GEMMA_4_E2B.id -> LocalModelPreset.GEMMA_4_E2B
        ModelCatalog.GEMMA_4_E4B.id -> LocalModelPreset.GEMMA_4_E4B
        else -> null
    }

    private fun localizedContext(): Context = appContext.localized(_uiState.value.prefs.language)

    private fun formatAiError(error: Throwable): String {
        val message = error.message?.trim().orEmpty()
        return message.ifEmpty { localizedContext().getString(R.string.msg_operation_failed_generic) }
    }

    private fun emitMessage(@StringRes resId: Int, args: List<Any> = emptyList()) {
        _uiState.update { it.copy(snackbarMessage = GalleryMessage(resId, args)) }
    }

    companion object {
        private const val MODEL_DOWNLOAD_THREADS = 4
        private const val BATCH_RECENT_LIMIT = 30
        private const val MAX_SEMANTIC_POOL_SIZE = 400
        private const val STREAM_PREVIEW_THROTTLE_NS = 60_000_000L
    }
}
