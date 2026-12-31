package app.flameproject.gallery.ui.screens.viewer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import app.flameproject.gallery.R
import app.flameproject.gallery.data.local.AiEngineMode
import app.flameproject.gallery.data.local.MediaAnnotation
import app.flameproject.gallery.data.local.VideoBookmark
import app.flameproject.gallery.data.local.VideoPlaybackState
import app.flameproject.gallery.data.media.MediaExifDetails
import app.flameproject.gallery.data.media.MediaItem
import app.flameproject.gallery.data.media.MediaType
import app.flameproject.gallery.ui.ActiveAiPanelState
import app.flameproject.gallery.ui.GalleryFormatters
import app.flameproject.gallery.ui.components.LocalMediaRefreshVersion
import app.flameproject.gallery.ui.motion.AppMotion
import app.flameproject.gallery.ui.motion.bounceClickable
import app.flameproject.gallery.ui.motion.reducedMotionEnabled
import app.flameproject.gallery.ui.theme.AppShapes
import app.flameproject.gallery.ui.theme.animatedUniformShape
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val FavoriteActiveColor = Color(0xFFFF6B8B)
private val FloatingBarDarkSurface = Color(0xCC161619)

@Composable
fun MediaViewerScreen(
    items: List<MediaItem>,
    initialIndex: Int,
    focusNonce: Long = 0L,
    initialVideoPositionMs: Long? = null,
    annotations: Map<Long, MediaAnnotation>,
    videoBookmarksByMediaId: Map<Long, List<VideoBookmark>>,
    videoPlaybackStates: Map<Long, VideoPlaybackState>,
    exifDetails: MediaExifDetails?,
    isLoadingExif: Boolean,
    aiPanelState: ActiveAiPanelState,
    defaultAiEngineMode: AiEngineMode,
    isLocalLlmSupported: Boolean,
    isLocalModelReady: Boolean,
    isCustomEndpointConfigured: Boolean,
    videoLongPressSpeed: Float,
    videoSubtitleScale: Float,
    onDismiss: () -> Unit,
    onCurrentItemChanged: (MediaItem) -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onEditPhoto: (MediaItem) -> Unit = {},
    onEditVideo: (MediaItem) -> Unit = {},
    onSaveNoteAndTags: (MediaItem, note: String, customTags: List<String>) -> Unit,
    onRemoveAiTag: (MediaItem, tag: String) -> Unit,
    onShare: (MediaItem) -> Unit,
    onRename: (MediaItem) -> Unit,
    onMoveToFolder: (MediaItem) -> Unit,
    onCopyToFolder: (MediaItem) -> Unit,
    onDelete: (MediaItem) -> Unit,
    onRequestExif: (MediaItem) -> Unit,
    onOpenAiAnalysis: (MediaItem, videoFramePositionMs: Long?) -> Unit,
    onCloseAiAnalysis: () -> Unit,
    onSelectAiEngineOverride: (useLocal: Boolean) -> Unit,
    onRunAiAnalysis: (MediaItem, videoFramePositionMs: Long?) -> Unit,
    onSendAiFollowUp: (MediaItem, videoFramePositionMs: Long?, question: String) -> Unit,
    onOpenAiSettings: () -> Unit,
    onSaveVideoPlaybackState: (
        mediaId: Long,
        positionMs: Long,
        externalSubtitleUri: String,
        externalSubtitleName: String,
        subtitleEnabled: Boolean
    ) -> Unit,
    onVideoSubtitleScaleChange: (Float) -> Unit,
    onAddVideoBookmark: (MediaItem, positionMs: Long, note: String) -> Unit,
    onUpdateVideoBookmark: (bookmarkId: Long, note: String) -> Unit,
    onDeleteVideoBookmark: (bookmarkId: Long) -> Unit
) {
    LaunchedEffect(items.isEmpty()) {
        if (items.isEmpty()) {
            onDismiss()
        }
    }
    if (items.isEmpty()) return

    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(view, context) { view.context.findHostingActivity() ?: context.findHostingActivity() }

    DisposableEffect(activity, view) {
        val window = activity?.window
        val controller = if (window != null && !view.isInEditMode) {
            WindowCompat.getInsetsController(window, view)
        } else {
            null
        }
        val previousLightStatus = controller?.isAppearanceLightStatusBars
        val previousLightNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (controller != null && previousLightStatus != null && previousLightNav != null) {
                controller.isAppearanceLightStatusBars = previousLightStatus
                controller.isAppearanceLightNavigationBars = previousLightNav
            }
        }
    }

    val safeInitialIndex = initialIndex.coerceIn(0, items.lastIndex)
    val initialVideoMediaId = remember { items.getOrNull(safeInitialIndex)?.id }
    val pagerState = rememberPagerState(
        initialPage = safeInitialIndex,
        pageCount = { items.size }
    )

    LaunchedEffect(focusNonce) {
        if (focusNonce > 0L && safeInitialIndex in items.indices && pagerState.currentPage != safeInitialIndex) {
            pagerState.scrollToPage(safeInitialIndex)
        }
    }

    var chromeVisible by remember { mutableStateOf(true) }
    var isCurrentPhotoZoomed by remember { mutableStateOf(false) }
    var isVideoScreenLocked by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showNoteSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }
    var activeAiFramePositionMs by remember { mutableStateOf<Long?>(null) }

    val currentItem = items.getOrNull(pagerState.currentPage) ?: items.last()
    val currentAnnotation = annotations[currentItem.id]

    LaunchedEffect(currentItem.id) {
        isCurrentPhotoZoomed = false
        isVideoScreenLocked = false
        showOverflowMenu = false
        showNoteSheet = false
        showInfoSheet = false
        if (showAiSheet) {
            showAiSheet = false
            activeAiFramePositionMs = null
            onCloseAiAnalysis()
        }
        onCurrentItemChanged(currentItem)
    }

    BackHandler {
        when {
            showAiSheet -> {
                showAiSheet = false
                activeAiFramePositionMs = null
                onCloseAiAnalysis()
            }
            showNoteSheet -> showNoteSheet = false
            showInfoSheet -> showInfoSheet = false
            showOverflowMenu -> showOverflowMenu = false
            else -> onDismiss()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        HorizontalPager(
            state = pagerState,
            key = { index -> items.getOrNull(index)?.id ?: index },
            userScrollEnabled = !isCurrentPhotoZoomed && !isVideoScreenLocked,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val pageItem = items.getOrNull(page) ?: return@HorizontalPager
            val isActivePage = pagerState.currentPage == page
            val pageAnnotation = annotations[pageItem.id]

            when (pageItem.mediaType) {
                MediaType.IMAGE -> {
                    ZoomablePhotoPage(
                        item = pageItem,
                        isActivePage = isActivePage,
                        onToggleChrome = { chromeVisible = !chromeVisible },
                        onZoomStateChange = { zoomed ->
                            if (isActivePage) {
                                isCurrentPhotoZoomed = zoomed
                            }
                        }
                    )
                }

                MediaType.VIDEO -> {
                    val pageHasNoteOrTags = pageAnnotation?.let {
                        it.userNote.isNotBlank() || it.userTags.isNotEmpty()
                    } == true
                    VideoPlayerView(
                        item = pageItem,
                        isActivePage = isActivePage,
                        initialSeekPositionMs = if (pageItem.id == initialVideoMediaId) {
                            initialVideoPositionMs
                        } else {
                            null
                        },
                        savedPlaybackState = videoPlaybackStates[pageItem.id],
                        bookmarks = videoBookmarksByMediaId[pageItem.id].orEmpty(),
                        longPressSpeed = videoLongPressSpeed,
                        subtitleScale = videoSubtitleScale,
                        controlsVisible = chromeVisible,
                        onControlsVisibilityChange = { visible ->
                            if (isActivePage) {
                                chromeVisible = visible
                            }
                        },
                        onScreenLockChange = { locked ->
                            if (isActivePage) {
                                isVideoScreenLocked = locked
                            }
                        },
                        onSavePlaybackState = { positionMs, subUri, subName, subEnabled ->
                            onSaveVideoPlaybackState(pageItem.id, positionMs, subUri, subName, subEnabled)
                        },
                        onSubtitleScaleChange = onVideoSubtitleScaleChange,
                        onAddBookmark = { positionMs, note ->
                            onAddVideoBookmark(pageItem, positionMs, note)
                        },
                        onUpdateBookmark = onUpdateVideoBookmark,
                        onDeleteBookmark = onDeleteVideoBookmark,
                        onAnalyzeVideoFrame = { positionMs ->
                            activeAiFramePositionMs = positionMs
                            showAiSheet = true
                            onOpenAiAnalysis(pageItem, positionMs)
                        },
                        onEditVideo = { onEditVideo(pageItem) },
                        bottomActionRow = { isLandscape, onEditVideoClick ->
                            VideoGalleryActionRow(
                                isFavorite = pageAnnotation?.isFavorite == true,
                                hasNoteOrTags = pageHasNoteOrTags,
                                compact = isLandscape,
                                onToggleFavorite = { onToggleFavorite(pageItem) },
                                onEditVideo = onEditVideoClick,
                                onOpenNote = { showNoteSheet = true },
                                onShare = { onShare(pageItem) },
                                onOpenDetails = {
                                    showInfoSheet = true
                                    onRequestExif(pageItem)
                                },
                                onDelete = { onDelete(pageItem) }
                            )
                        }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = chromeVisible && !isVideoScreenLocked,
            enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                slideInVertically(
                    spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) { -it / 4 },
            exit = fadeOut(tween(160, easing = FastOutSlowInEasing)) +
                slideOutVertically(tween(160, easing = FastOutSlowInEasing)) { -it / 4 },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            ViewerTopBar(
                item = currentItem,
                pageIndex = pagerState.currentPage,
                totalCount = items.size,
                hasNoteOrTags = currentAnnotation?.let {
                    it.userNote.isNotBlank() || it.userTags.isNotEmpty()
                } == true,
                hasAiAnalysis = currentAnnotation?.hasAiAnalysis == true,
                showOverflowMenu = showOverflowMenu,
                onBack = onDismiss,
                onOpenNote = { showNoteSheet = true },
                onOpenAi = {
                    activeAiFramePositionMs = null
                    showAiSheet = true
                    onOpenAiAnalysis(currentItem, null)
                },
                onToggleOverflowMenu = { showOverflowMenu = it },
                onRename = {
                    showOverflowMenu = false
                    onRename(currentItem)
                },
                onMoveToFolder = {
                    showOverflowMenu = false
                    onMoveToFolder(currentItem)
                },
                onCopyToFolder = {
                    showOverflowMenu = false
                    onCopyToFolder(currentItem)
                },
                onDelete = {
                    showOverflowMenu = false
                    onDelete(currentItem)
                }
            )
        }

        AnimatedVisibility(
            visible = chromeVisible && currentItem.mediaType == MediaType.IMAGE,
            enter = fadeIn(AppMotion.spatialSpec()) + slideInVertically(AppMotion.spatialSpec()) { it / 2 },
            exit = fadeOut(AppMotion.fastSpec()) + slideOutVertically(AppMotion.fastSpec()) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            PhotoBottomActionPill(
                isFavorite = currentAnnotation?.isFavorite == true,
                hasNoteOrTags = currentAnnotation?.let {
                    it.userNote.isNotBlank() || it.userTags.isNotEmpty()
                } == true,
                hasAiAnalysis = currentAnnotation?.hasAiAnalysis == true,
                onToggleFavorite = { onToggleFavorite(currentItem) },
                onEdit = { onEditPhoto(currentItem) },
                onOpenNote = { showNoteSheet = true },
                onOpenAi = {
                    activeAiFramePositionMs = null
                    showAiSheet = true
                    onOpenAiAnalysis(currentItem, null)
                },
                onShare = { onShare(currentItem) },
                onOpenDetails = {
                    showInfoSheet = true
                    onRequestExif(currentItem)
                },
                onDelete = { onDelete(currentItem) }
            )
        }
    }

    if (showNoteSheet) {
        MediaNoteSheet(
            item = currentItem,
            annotation = currentAnnotation,
            onSaveNoteAndTags = { note, customTags ->
                onSaveNoteAndTags(currentItem, note, customTags)
            },
            onRemoveAiTag = { tag ->
                onRemoveAiTag(currentItem, tag)
            },
            onDismiss = { showNoteSheet = false }
        )
    }

    if (showInfoSheet) {
        MediaInfoSheet(
            item = currentItem,
            exifDetails = exifDetails,
            isLoadingExif = isLoadingExif,
            onDismiss = { showInfoSheet = false }
        )
    }

    if (showAiSheet) {
        val syncedAiState = if (aiPanelState.mediaId == currentItem.id) {
            aiPanelState
        } else {
            ActiveAiPanelState(
                mediaId = currentItem.id,
                videoFramePositionMs = activeAiFramePositionMs,
                useLocalEngineOverride = aiPanelState.useLocalEngineOverride
            )
        }
        val framePos = syncedAiState.videoFramePositionMs ?: activeAiFramePositionMs

        AiAnalysisSheet(
            item = currentItem,
            annotation = currentAnnotation,
            aiState = syncedAiState,
            defaultEngineMode = defaultAiEngineMode,
            isLocalLlmSupported = isLocalLlmSupported,
            isLocalModelReady = isLocalModelReady,
            isCustomEndpointConfigured = isCustomEndpointConfigured,
            onSelectEngineOverride = onSelectAiEngineOverride,
            onAnalyze = { onRunAiAnalysis(currentItem, framePos) },
            onSendFollowUp = { question -> onSendAiFollowUp(currentItem, framePos, question) },
            onRemoveAiTag = { tag -> onRemoveAiTag(currentItem, tag) },
            onSaveAsVideoBookmark = { posMs, note ->
                onAddVideoBookmark(currentItem, posMs, note)
            },
            onOpenAiSettings = {
                showAiSheet = false
                activeAiFramePositionMs = null
                onCloseAiAnalysis()
                onOpenAiSettings()
            },
            onDismiss = {
                showAiSheet = false
                activeAiFramePositionMs = null
                onCloseAiAnalysis()
            }
        )
    }
}

@Composable
private fun ZoomablePhotoPage(
    item: MediaItem,
    isActivePage: Boolean,
    onToggleChrome: () -> Unit,
    onZoomStateChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scaleAnim = remember(item.id) { Animatable(1f) }
    val offsetAnim = remember(item.id) { Animatable(Offset.Zero, Offset.VectorConverter) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(isActivePage) {
        if (!isActivePage && scaleAnim.value > 1f) {
            scaleAnim.snapTo(1f)
            offsetAnim.snapTo(Offset.Zero)
            onZoomStateChange(false)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(item.id) {
                detectTapGestures(
                    onTap = { onToggleChrome() },
                    onDoubleTap = { tapOffset ->
                        scope.launch {
                            if (scaleAnim.value > 1.25f) {
                                onZoomStateChange(false)
                                launch { scaleAnim.animateTo(1f, AppMotion.spatialSpec()) }
                                launch { offsetAnim.animateTo(Offset.Zero, AppMotion.spatialSpec()) }
                            } else {
                                val targetScale = 2.5f
                                val centerX = containerSize.width / 2f
                                val centerY = containerSize.height / 2f
                                val rawOffset = Offset(
                                    x = (centerX - tapOffset.x) * (targetScale - 1f),
                                    y = (centerY - tapOffset.y) * (targetScale - 1f)
                                )
                                val clamped = clampZoomOffset(rawOffset, targetScale, containerSize)
                                onZoomStateChange(true)
                                launch { scaleAnim.animateTo(targetScale, AppMotion.spatialSpec()) }
                                launch { offsetAnim.animateTo(clamped, AppMotion.spatialSpec()) }
                            }
                        }
                    }
                )
            }
            .pointerInput(item.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            if (zoomChange != 1f || panChange != Offset.Zero) {
                                val targetScale = (scaleAnim.value * zoomChange).coerceIn(1f, 5f)
                                val nextOffset = if (targetScale <= 1.01f) {
                                    Offset.Zero
                                } else {
                                    clampZoomOffset(offsetAnim.value + panChange, targetScale, containerSize)
                                }
                                scope.launch {
                                    scaleAnim.snapTo(targetScale)
                                    offsetAnim.snapTo(nextOffset)
                                }
                                onZoomStateChange(targetScale > 1.05f)
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        } else if (pressedCount == 1 && scaleAnim.value > 1.05f) {
                            val panChange = event.calculatePan()
                            if (panChange != Offset.Zero) {
                                val currentScale = scaleAnim.value
                                val maxX = maxZoomOffsetX(currentScale, containerSize)
                                val currentOffset = offsetAnim.value
                                val atLeftEdgeAndSwipingRight = currentOffset.x >= maxX - 1f && panChange.x > 0f
                                val atRightEdgeAndSwipingLeft = currentOffset.x <= -maxX + 1f && panChange.x < 0f
                                val horizontalDominant = abs(panChange.x) > abs(panChange.y)
                                if (!(horizontalDominant && (atLeftEdgeAndSwipingRight || atRightEdgeAndSwipingLeft))) {
                                    val nextOffset = clampZoomOffset(
                                        currentOffset + panChange,
                                        currentScale,
                                        containerSize
                                    )
                                    scope.launch { offsetAnim.snapTo(nextOffset) }
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) change.consume()
                                    }
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (scaleAnim.value < 1.02f) {
                        scope.launch {
                            scaleAnim.snapTo(1f)
                            offsetAnim.snapTo(Offset.Zero)
                        }
                        onZoomStateChange(false)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
    val refreshVersion = LocalMediaRefreshVersion.current
        AsyncImage(
            model = remember(item.uri, item.dateModifiedSec, refreshVersion) {
                val cacheKey = "${item.uri}_${item.dateModifiedSec}_$refreshVersion"
                ImageRequest.Builder(context)
                    .data(item.uri)
                    .memoryCacheKey(cacheKey)
                    .diskCacheKey(cacheKey)
                    .crossfade(true)
                    .build()
            },
            contentDescription = item.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    translationX = offsetAnim.value.x
                    translationY = offsetAnim.value.y
                }
        )
    }
}

@Composable
private fun ViewerTopBar(
    item: MediaItem,
    pageIndex: Int,
    totalCount: Int,
    hasNoteOrTags: Boolean,
    hasAiAnalysis: Boolean,
    showOverflowMenu: Boolean,
    onBack: () -> Unit,
    onOpenNote: () -> Unit,
    onOpenAi: () -> Unit,
    onToggleOverflowMenu: (Boolean) -> Unit,
    onRename: () -> Unit,
    onMoveToFolder: () -> Unit,
    onCopyToFolder: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.82f),
                        Color.Black.copy(alpha = 0.48f),
                        Color.Transparent
                    )
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.viewer_back),
                tint = Color.White
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val dateText = if (item.effectiveTimestampMs > 0L) {
                GalleryFormatters.formatDateTime(item.effectiveTimestampMs)
            } else {
                ""
            }
            val counterText = stringResource(R.string.viewer_counter, pageIndex + 1, totalCount)
            Text(
                text = if (dateText.isNotBlank()) "$dateText · $counterText" else counterText,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.74f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (hasNoteOrTags) {
            ViewerStatusBadge(
                icon = Icons.Rounded.EditNote,
                label = stringResource(R.string.viewer_badge_note),
                onClick = onOpenNote
            )
        }

        if (hasAiAnalysis) {
            ViewerStatusBadge(
                icon = Icons.Rounded.AutoAwesome,
                label = stringResource(R.string.viewer_badge_ai),
                onClick = onOpenAi
            )
        }

        Box {
            IconButton(onClick = { onToggleOverflowMenu(true) }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.viewer_more_options),
                    tint = Color.White
                )
            }

            DropdownMenu(
                expanded = showOverflowMenu,
                onDismissRequest = { onToggleOverflowMenu(false) },
                shape = AppShapes.Medium
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_rename)) },
                    leadingIcon = {
                        Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null)
                    },
                    onClick = onRename
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.viewer_move_to_folder)) },
                    leadingIcon = {
                        Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = null)
                    },
                    onClick = onMoveToFolder
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.viewer_copy_to_folder)) },
                    leadingIcon = {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                    },
                    onClick = onCopyToFolder
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.action_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = onDelete
                )
            }
        }
    }
}

@Composable
private fun ViewerStatusBadge(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = AppShapes.Pill,
        color = MaterialTheme.colorScheme.primaryFixed.copy(alpha = 0.24f),
        modifier = Modifier
            .clip(AppShapes.Pill)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primaryFixed,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primaryFixed
            )
        }
    }
}

@Composable
private fun PhotoBottomActionPill(
    isFavorite: Boolean,
    hasNoteOrTags: Boolean,
    hasAiAnalysis: Boolean,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onOpenNote: () -> Unit,
    onOpenAi: () -> Unit,
    onShare: () -> Unit,
    onOpenDetails: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = AppShapes.Pill,
        color = FloatingBarDarkSurface,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        shadowElevation = 8.dp,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedFavoriteHeartButton(
                isFavorite = isFavorite,
                inactiveTint = Color.White,
                buttonSize = 42.dp,
                iconSize = 22.dp,
                onToggle = onToggleFavorite
            )
            ExpressiveViewerActionButton(
                icon = ImageVector.vectorResource(R.drawable.ic_landscape_2_edit),
                contentDescription = stringResource(R.string.viewer_edit),
                highlighted = false,
                buttonSize = 42.dp,
                iconSize = 22.dp,
                onClick = onEdit
            )
            ExpressiveViewerActionButton(
                icon = Icons.Rounded.EditNote,
                contentDescription = stringResource(R.string.viewer_note_and_tags),
                highlighted = hasNoteOrTags,
                buttonSize = 42.dp,
                iconSize = 21.dp,
                onClick = onOpenNote
            )
            ExpressiveViewerActionButton(
                icon = Icons.Rounded.AutoAwesome,
                contentDescription = stringResource(R.string.viewer_ai_analyze),
                highlighted = hasAiAnalysis,
                buttonSize = 42.dp,
                iconSize = 21.dp,
                onClick = onOpenAi
            )
            ExpressiveViewerActionButton(
                icon = Icons.Rounded.Share,
                contentDescription = stringResource(R.string.action_share),
                highlighted = false,
                buttonSize = 42.dp,
                iconSize = 21.dp,
                onClick = onShare
            )
            ExpressiveViewerActionButton(
                icon = Icons.Rounded.Info,
                contentDescription = stringResource(R.string.action_details),
                highlighted = false,
                buttonSize = 42.dp,
                iconSize = 21.dp,
                onClick = onOpenDetails
            )
            ExpressiveViewerActionButton(
                icon = Icons.Rounded.DeleteOutline,
                contentDescription = stringResource(R.string.action_delete),
                highlighted = false,
                buttonSize = 42.dp,
                iconSize = 21.dp,
                onClick = onDelete
            )
        }
    }
}

@Composable
private fun ExpressiveViewerActionButton(
    icon: ImageVector,
    contentDescription: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    buttonSize: Dp = 44.dp,
    iconSize: Dp = 22.dp
) {
    val shape = animatedUniformShape(
        radius = if (highlighted) 16.dp else 22.dp,
        label = "ViewerActionMorph"
    )
    val bgColor by animateColorAsState(
        targetValue = if (highlighted) {
            MaterialTheme.colorScheme.primaryFixed.copy(alpha = 0.24f)
        } else {
            Color.Transparent
        },
        animationSpec = AppMotion.fastSpec(),
        label = "ViewerActionBg"
    )
    val tint by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.primaryFixed else Color.White,
        animationSpec = AppMotion.fastSpec(),
        label = "ViewerActionTint"
    )
    Box(
        modifier = Modifier
            .size(buttonSize)
            .clip(shape)
            .background(bgColor)
            .bounceClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun VideoGalleryActionRow(
    isFavorite: Boolean,
    hasNoteOrTags: Boolean,
    compact: Boolean,
    onToggleFavorite: () -> Unit,
    onEditVideo: () -> Unit,
    onOpenNote: () -> Unit,
    onShare: () -> Unit,
    onOpenDetails: () -> Unit,
    onDelete: () -> Unit
) {
    if (compact) {
        Surface(
            shape = AppShapes.Pill,
            color = Color.Black.copy(alpha = 0.56f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedFavoriteHeartButton(
                    isFavorite = isFavorite,
                    inactiveTint = Color.White.copy(alpha = 0.92f),
                    iconSize = 19.dp,
                    buttonSize = 36.dp,
                    onToggle = onToggleFavorite
                )
                ExpressiveViewerActionButton(
                    icon = ImageVector.vectorResource(R.drawable.ic_movie_edit),
                    contentDescription = stringResource(R.string.viewer_edit_video),
                    highlighted = false,
                    buttonSize = 36.dp,
                    iconSize = 19.dp,
                    onClick = onEditVideo
                )
                ExpressiveViewerActionButton(
                    icon = Icons.Rounded.EditNote,
                    contentDescription = stringResource(R.string.viewer_note_and_tags),
                    highlighted = hasNoteOrTags,
                    buttonSize = 36.dp,
                    iconSize = 19.dp,
                    onClick = onOpenNote
                )
                ExpressiveViewerActionButton(
                    icon = Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.action_share),
                    highlighted = false,
                    buttonSize = 36.dp,
                    iconSize = 19.dp,
                    onClick = onShare
                )
                ExpressiveViewerActionButton(
                    icon = Icons.Rounded.Info,
                    contentDescription = stringResource(R.string.action_details),
                    highlighted = false,
                    buttonSize = 36.dp,
                    iconSize = 19.dp,
                    onClick = onOpenDetails
                )
                ExpressiveViewerActionButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.action_delete),
                    highlighted = false,
                    buttonSize = 36.dp,
                    iconSize = 19.dp,
                    onClick = onDelete
                )
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedFavoriteHeartButton(
                isFavorite = isFavorite,
                inactiveTint = Color.White.copy(alpha = 0.9f),
                iconSize = 20.dp,
                buttonSize = 40.dp,
                onToggle = onToggleFavorite
            )
            ExpressiveViewerActionButton(
                icon = ImageVector.vectorResource(R.drawable.ic_movie_edit),
                contentDescription = stringResource(R.string.viewer_edit_video),
                highlighted = false,
                buttonSize = 40.dp,
                iconSize = 20.dp,
                onClick = onEditVideo
            )
            ExpressiveViewerActionButton(
                icon = Icons.Rounded.EditNote,
                contentDescription = stringResource(R.string.viewer_note_and_tags),
                highlighted = hasNoteOrTags,
                buttonSize = 40.dp,
                iconSize = 20.dp,
                onClick = onOpenNote
            )
            ExpressiveViewerActionButton(
                icon = Icons.Rounded.Share,
                contentDescription = stringResource(R.string.action_share),
                highlighted = false,
                buttonSize = 40.dp,
                iconSize = 20.dp,
                onClick = onShare
            )
            ExpressiveViewerActionButton(
                icon = Icons.Rounded.Info,
                contentDescription = stringResource(R.string.action_details),
                highlighted = false,
                buttonSize = 40.dp,
                iconSize = 20.dp,
                onClick = onOpenDetails
            )
            ExpressiveViewerActionButton(
                icon = Icons.Rounded.DeleteOutline,
                contentDescription = stringResource(R.string.action_delete),
                highlighted = false,
                buttonSize = 40.dp,
                iconSize = 20.dp,
                onClick = onDelete
            )
        }
    }
}

@Composable
private fun AnimatedFavoriteHeartButton(
    isFavorite: Boolean,
    inactiveTint: Color,
    onToggle: () -> Unit,
    iconSize: Dp = 24.dp,
    buttonSize: Dp = 48.dp
) {
    val reducedMotion = reducedMotionEnabled()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var burstNonce by remember { mutableIntStateOf(0) }
    val scaleAnim = remember { Animatable(1f) }
    val rotationAnim = remember { Animatable(0f) }
    val burstProgress = remember { Animatable(0f) }
    val iconTint by animateColorAsState(
        targetValue = if (isFavorite) FavoriteActiveColor else inactiveTint,
        animationSpec = tween(durationMillis = 180),
        label = "FavoriteHeartTint"
    )
    val accentParticle = MaterialTheme.colorScheme.primaryFixed

    LaunchedEffect(burstNonce) {
        if (burstNonce == 0 || reducedMotion) return@LaunchedEffect
        launch {
            burstProgress.snapTo(0f)
            burstProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
            burstProgress.snapTo(0f)
        }
        launch {
            scaleAnim.snapTo(0.72f)
            rotationAnim.snapTo(-14f)
            launch {
                rotationAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.42f, stiffness = 420f)
                )
            }
            scaleAnim.animateTo(
                targetValue = 1.38f,
                animationSpec = tween(durationMillis = 115, easing = FastOutSlowInEasing)
            )
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.40f, stiffness = 460f)
            )
        }
    }

    Box(
        modifier = Modifier.size(buttonSize),
        contentAlignment = Alignment.Center
    ) {
        val progress = burstProgress.value
        if (progress > 0f && progress < 1f) {
            Canvas(
                modifier = Modifier
                    .size(buttonSize * 1.12f)
                    .graphicsLayer { clip = false }
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = size.minDimension * 0.48f

                if (progress < 0.72f) {
                    val ringProgress = (progress / 0.72f).coerceIn(0f, 1f)
                    val ringRadius = maxRadius * (0.24f + 0.56f * ringProgress)
                    val ringAlpha = (1f - ringProgress) * 0.75f
                    drawCircle(
                        color = FavoriteActiveColor.copy(alpha = ringAlpha),
                        radius = ringRadius,
                        center = center,
                        style = Stroke(width = (3.dp.toPx() * (1f - ringProgress)).coerceAtLeast(0.5f))
                    )
                }

                val particleColors = listOf(
                    FavoriteActiveColor,
                    Color(0xFFFFB703),
                    Color(0xFFFF8FA3),
                    accentParticle
                )
                val particleCount = 8
                for (i in 0 until particleCount) {
                    val angle = (2.0 * PI * i / particleCount) - (PI / 2.0)
                    val radialFraction = if (i % 2 == 0) 1.0f else 0.76f
                    val dist = maxRadius * (0.26f + 0.74f * progress * radialFraction)
                    val px = center.x + (cos(angle) * dist).toFloat()
                    val py = center.y + (sin(angle) * dist).toFloat()
                    val dotAlpha = (1f - progress).coerceIn(0f, 1f)
                    val dotRadius = (if (i % 2 == 0) 3.1.dp else 2.2.dp).toPx() * (1f - progress * 0.65f)
                    drawCircle(
                        color = particleColors[i % particleColors.size].copy(alpha = dotAlpha),
                        radius = dotRadius.coerceAtLeast(0.5f),
                        center = Offset(px, py)
                    )
                }
            }
        }

        IconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (!isFavorite) {
                    burstNonce++
                } else if (!reducedMotion) {
                    scope.launch {
                        scaleAnim.animateTo(0.82f, tween(90))
                        scaleAnim.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 500f))
                    }
                }
                onToggle()
            },
            modifier = Modifier.size(buttonSize)
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = stringResource(
                    if (isFavorite) R.string.viewer_unfavorite else R.string.viewer_favorite
                ),
                tint = iconTint,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        scaleX = scaleAnim.value
                        scaleY = scaleAnim.value
                        rotationZ = rotationAnim.value
                    }
            )
        }
    }
}

private fun maxZoomOffsetX(scale: Float, containerSize: IntSize): Float =
    ((containerSize.width * (scale - 1f)) / 2f).coerceAtLeast(0f)

private fun maxZoomOffsetY(scale: Float, containerSize: IntSize): Float =
    ((containerSize.height * (scale - 1f)) / 2f).coerceAtLeast(0f)

private fun clampZoomOffset(offset: Offset, scale: Float, containerSize: IntSize): Offset {
    val maxX = maxZoomOffsetX(scale, containerSize)
    val maxY = maxZoomOffsetY(scale, containerSize)
    return Offset(
        x = offset.x.coerceIn(-maxX, maxX),
        y = offset.y.coerceIn(-maxY, maxY)
    )
}
