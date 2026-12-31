@file:androidx.annotation.OptIn(UnstableApi::class)

package app.flameproject.gallery.ui.screens.editor

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import app.flameproject.gallery.R
import app.flameproject.gallery.data.editor.CropAspectPreset
import app.flameproject.gallery.data.editor.CropTransformState
import app.flameproject.gallery.data.editor.LoadedStickerAsset
import app.flameproject.gallery.data.editor.OverlayLayer
import app.flameproject.gallery.data.editor.PhotoEditRenderer
import app.flameproject.gallery.data.editor.PhotoExportResult
import app.flameproject.gallery.data.editor.PhotoFilterPreset
import app.flameproject.gallery.data.editor.ShapeLayer
import app.flameproject.gallery.data.editor.StickerLayer
import app.flameproject.gallery.data.editor.TextLayer
import app.flameproject.gallery.data.editor.VideoEditExporter
import app.flameproject.gallery.data.editor.VideoEditHistory
import app.flameproject.gallery.data.editor.VideoEditState
import app.flameproject.gallery.data.editor.VideoExportController
import app.flameproject.gallery.data.editor.VideoExportFormat
import app.flameproject.gallery.data.editor.VideoExportResult
import app.flameproject.gallery.data.editor.VideoMetadata
import app.flameproject.gallery.data.editor.VideoSaveOptions
import app.flameproject.gallery.data.editor.VideoThumbnailExtractor
import app.flameproject.gallery.data.editor.buildCombinedColorMatrix4x4
import app.flameproject.gallery.data.editor.loadStickerAsset
import app.flameproject.gallery.data.local.VideoBookmark
import app.flameproject.gallery.data.media.MediaItem
import app.flameproject.gallery.ui.motion.AppMotion
import app.flameproject.gallery.ui.motion.bounceClickable
import app.flameproject.gallery.ui.theme.AppShapes
import app.flameproject.gallery.ui.theme.animatedUniformShape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private typealias VideoExoMediaItem = androidx.media3.common.MediaItem

private const val VIDEO_OVERLAY_MAX_DIM = 1080
private const val VIDEO_OVERLAY_PROXY_DIM = 640
private const val VIDEO_FILTER_THUMB_DIM = 160
private const val VIDEO_MIN_CROP_NORM = 0.12f
private const val VIDEO_GIF_TICK_MS = 66L
private const val VIDEO_SCRUB_SEEK_THROTTLE_MS = 45L

private data class VideoTransformAnimEvent(
    val nonce: Long,
    val startRotZ: Float = 0f,
    val startFlipY: Float = 0f,
    val startFlipX: Float = 0f,
    val swappedOrientation: Boolean = false
)

private data class VideoOverlayRenderRequest(
    val width: Int,
    val height: Int,
    val overlays: List<OverlayLayer>,
    val selectedOverlayId: Long?,
    val assets: Map<String, LoadedStickerAsset>,
    val frameTimeMs: Long,
    val fastProxy: Boolean
)

private data class PreparedVideoOverlays(
    val belowBitmap: Bitmap?,
    val selectedLayerId: Long?,
    val selectedLayerOrigin: OverlayLayer?,
    val selectedBitmap: Bitmap?,
    val aboveBitmap: Bitmap?
)

private data class VideoLiveOverlayTransform(
    val layerId: Long,
    val originLayer: OverlayLayer,
    val currentLayer: OverlayLayer,
    val zoomFactor: Float = 1f,
    val rotationDeltaDeg: Float = 0f,
    val awaitingCommitBake: Boolean = false
)

private enum class VideoDrawerState {
    COLLAPSED,
    COMPACT,
    EXPANDED
}

private enum class VideoCropDragHandle {
    NONE,
    MOVE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    LEFT,
    RIGHT,
    TOP,
    BOTTOM
}

@Composable
fun VideoEditorScreen(
    item: MediaItem,
    bookmarks: List<VideoBookmark>,
    onDismiss: () -> Unit,
    onSaved: (VideoExportResult.Success) -> Unit,
    onFrameExtracted: (PhotoExportResult.Success) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val activity = remember(view, context) {
        view.context.findVideoEditorActivity() ?: context.findVideoEditorActivity()
    }
    val snackbarHostState = remember { SnackbarHostState() }

    DisposableEffect(activity, view) {
        val window = activity?.window
        val controller = if (window != null && !view.isInEditMode) {
            WindowCompat.getInsetsController(window, view)
        } else {
            null
        }
        val prevLightStatus = controller?.isAppearanceLightStatusBars
        val prevLightNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (controller != null && prevLightStatus != null && prevLightNav != null) {
                controller.isAppearanceLightStatusBars = prevLightStatus
                controller.isAppearanceLightNavigationBars = prevLightNav
            }
        }
    }

    val baseScheme = MaterialTheme.colorScheme
    val editorScheme = remember(baseScheme) { buildEditorDarkColorScheme(baseScheme) }

    // Metadata, filmstrip & filter thumbnails
    var isLoadingMetadata by remember(item.id) { mutableStateOf(true) }
    var loadFailed by remember(item.id) { mutableStateOf(false) }
    var metadata by remember(item.id) { mutableStateOf<VideoMetadata?>(null) }
    var filmstripFrames by remember(item.id) { mutableStateOf<List<Bitmap>>(emptyList()) }
    val filterThumbnails = remember(item.id) { mutableStateMapOf<PhotoFilterPreset, Bitmap>() }

    // Edit history & live preview draft
    var history by remember(item.id) {
        mutableStateOf(VideoEditHistory.initialFor(item.durationMs.coerceAtLeast(0L)))
    }
    var draftState by remember(item.id) { mutableStateOf<VideoEditState?>(null) }
    val activeState = draftState ?: history.current

    var nextId by remember(item.id) { mutableLongStateOf(1L) }
    fun allocateId(): Long {
        val id = nextId
        nextId += 1L
        return id
    }

    var transformAnimNonce by remember(item.id) { mutableLongStateOf(0L) }
    var stageTransformAnim by remember(item.id) { mutableStateOf<VideoTransformAnimEvent?>(null) }

    fun maybeAnimateTransform(prevCrop: CropTransformState, nextCrop: CropTransformState) {
        val deltaTurns = nextCrop.rotationQuarterTurns - prevCrop.rotationQuarterTurns
        val flipHChanged = nextCrop.flipHorizontal != prevCrop.flipHorizontal
        val flipVChanged = nextCrop.flipVertical != prevCrop.flipVertical
        if (deltaTurns == 0 && !flipHChanged && !flipVChanged) return

        val wrappedTurns = ((deltaTurns % 4) + 6) % 4 - 2
        val flipParity = if (nextCrop.flipHorizontal xor nextCrop.flipVertical) -1f else 1f
        val startRotZ = if (wrappedTurns != 0) -wrappedTurns * 90f * flipParity else 0f
        val startFlipY = if (flipHChanged) {
            if (nextCrop.flipHorizontal) -180f else 180f
        } else {
            0f
        }
        val startFlipX = if (flipVChanged) {
            if (nextCrop.flipVertical) 180f else -180f
        } else {
            0f
        }
        transformAnimNonce += 1L
        stageTransformAnim = VideoTransformAnimEvent(
            nonce = transformAnimNonce,
            startRotZ = startRotZ,
            startFlipY = startFlipY,
            startFlipX = startFlipX,
            swappedOrientation = (abs(deltaTurns) % 2) == 1
        )
    }

    fun previewEdit(next: VideoEditState) {
        draftState = next
    }

    fun commitEdit(next: VideoEditState) {
        val prevCrop = activeState.crop
        draftState = null
        history = history.push(next)
        maybeAnimateTransform(prevCrop, next.crop)
    }

    // Tool, drawer & dialog state
    var activeTab by remember(item.id) { mutableStateOf(VideoEditorTab.TRIM) }
    var drawerState by remember(item.id) { mutableStateOf(VideoDrawerState.COMPACT) }
    var colorSubMode by remember(item.id) { mutableStateOf(VideoColorSubMode.FILTERS) }
    var selectedAdjustParam by remember(item.id) { mutableStateOf(AdjustParam.BRIGHTNESS) }
    var selectedOverlayId by remember(item.id) { mutableStateOf<Long?>(null) }
    var showShadowInspector by remember(item.id) { mutableStateOf(false) }

    var showTextDialog by remember { mutableStateOf(false) }
    var editingTextLayer by remember { mutableStateOf<TextLayer?>(null) }
    var showSaveSheet by remember { mutableStateOf(false) }
    var lastSaveOptions by remember { mutableStateOf(VideoSaveOptions()) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showResetAllDialog by remember { mutableStateOf(false) }

    // Frame extract & export state
    var isExtractingFrame by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var exportIsGif by remember { mutableStateOf(false) }
    var pendingExportOptions by remember { mutableStateOf<VideoSaveOptions?>(null) }
    var activeExportController by remember { mutableStateOf<VideoExportController?>(null) }

    // Overlay assets & GPU transform state
    val stickerAssets = remember(item.id) { mutableStateMapOf<String, LoadedStickerAsset>() }
    var stickerAssetsVersion by remember(item.id) { mutableIntStateOf(0) }
    var preparedOverlays by remember(item.id) { mutableStateOf<PreparedVideoOverlays?>(null) }
    var liveOverlayTransform by remember(item.id) { mutableStateOf<VideoLiveOverlayTransform?>(null) }
    val overlayRenderChannel = remember(item.id) {
        Channel<VideoOverlayRenderRequest>(Channel.CONFLATED)
    }

    // ExoPlayer playback state
    var isPlaying by remember(item.id) { mutableStateOf(false) }
    var playbackState by remember(item.id) { mutableIntStateOf(Player.STATE_IDLE) }
    var playheadMs by remember(item.id) { mutableLongStateOf(0L) }
    var isScrubbingTimeline by remember(item.id) { mutableStateOf(false) }
    var lastScrubSeekUptimeMs by remember(item.id) { mutableLongStateOf(0L) }
    var playerVideoWidth by remember(item.id) { mutableIntStateOf(0) }
    var playerVideoHeight by remember(item.id) { mutableIntStateOf(0) }
    var attachedTextureView by remember(item.id) { mutableStateOf<TextureView?>(null) }

    val exoPlayer = remember(item.id) {
        ExoPlayer.Builder(context.applicationContext).build().apply {
            setSeekParameters(SeekParameters.CLOSEST_SYNC)
            setMediaItem(VideoExoMediaItem.fromUri(item.uri))
            repeatMode = Player.REPEAT_MODE_OFF
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(item.id, exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                playbackState = state
                val reportedDuration = exoPlayer.duration
                if (reportedDuration != C.TIME_UNSET && reportedDuration > 0L &&
                    history.current.sourceDurationMs <= 0L
                ) {
                    history = VideoEditHistory.initialFor(reportedDuration)
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    playerVideoWidth = videoSize.width
                    playerVideoHeight = videoSize.height
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            activeExportController?.cancel()
            overlayRenderChannel.close()
            exoPlayer.removeListener(listener)
            attachedTextureView?.let { tv ->
                try {
                    exoPlayer.clearVideoTextureView(tv)
                } catch (_: Throwable) {
                    // Ignore release race on detached TextureView.
                }
            }
            attachedTextureView = null
            exoPlayer.release()
            filmstripFrames = emptyList()
            filterThumbnails.clear()
            preparedOverlays = null
            stickerAssets.clear()
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Load video metadata, timeline filmstrip, and filter thumbnails
    LaunchedEffect(item.id, item.uri) {
        isLoadingMetadata = true
        loadFailed = false
        val readMeta = VideoThumbnailExtractor.readMetadata(
            context = context,
            uri = item.uri,
            fallbackDurationMs = item.durationMs
        )
        if (readMeta == null && item.durationMs <= 0L) {
            loadFailed = true
            isLoadingMetadata = false
            return@LaunchedEffect
        }
        val resolvedMeta = readMeta ?: VideoMetadata(
            durationMs = item.durationMs.coerceAtLeast(0L),
            width = item.width.coerceAtLeast(0),
            height = item.height.coerceAtLeast(0),
            rotationDegrees = 0,
            hasAudio = true
        )
        metadata = resolvedMeta
        if (resolvedMeta.durationMs > 0L && history.current.sourceDurationMs != resolvedMeta.durationMs) {
            history = VideoEditHistory.initialFor(resolvedMeta.durationMs)
        }
        isLoadingMetadata = false

        val frames = VideoThumbnailExtractor.extractFilmstrip(
            context = context,
            uri = item.uri,
            durationMs = resolvedMeta.durationMs,
            frameCount = 10,
            targetHeightPx = 112
        )
        filmstripFrames = frames

        val seedFrame = frames.getOrNull(frames.size / 2) ?: frames.firstOrNull()
        if (seedFrame != null && !seedFrame.isRecycled) {
            val thumbSource = withContext(Dispatchers.Default) {
                scaleDownVideoThumb(seedFrame, VIDEO_FILTER_THUMB_DIM)
            }
            for (preset in PhotoFilterPreset.entries) {
                if (!isActive || thumbSource.isRecycled) break
                filterThumbnails[preset] = PhotoEditRenderer.renderFilterThumbnail(thumbSource, preset)
            }
        }
    }

    // Sync live playback speed & audio volume/mute
    LaunchedEffect(exoPlayer, activeState.speed) {
        exoPlayer.setPlaybackSpeed(
            activeState.speed.coerceIn(VideoEditState.MIN_SPEED, VideoEditState.MAX_SPEED)
        )
    }
    LaunchedEffect(exoPlayer, activeState.muted, activeState.volume) {
        exoPlayer.volume = if (activeState.muted) {
            0f
        } else {
            activeState.volume.coerceIn(0f, 1f)
        }
    }

    // Keep playback looping smoothly inside [effectiveTrimStartMs, effectiveTrimEndMs]
    val trimStartMs = activeState.effectiveTrimStartMs
    val trimEndMs = activeState.effectiveTrimEndMs
    LaunchedEffect(exoPlayer, trimStartMs, trimEndMs, isPlaying, isScrubbingTimeline) {
        while (isActive) {
            if (!isScrubbingTimeline) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                if (isPlaying && trimEndMs > trimStartMs) {
                    if (pos >= trimEndMs - 20L || exoPlayer.playbackState == Player.STATE_ENDED) {
                        exoPlayer.seekTo(trimStartMs)
                        playheadMs = trimStartMs
                        if (exoPlayer.playbackState == Player.STATE_ENDED) {
                            exoPlayer.play()
                        }
                    } else if (pos < trimStartMs - 150L) {
                        exoPlayer.seekTo(trimStartMs)
                        playheadMs = trimStartMs
                    } else {
                        playheadMs = pos
                    }
                } else {
                    playheadMs = pos
                }
            }
            delay(if (isPlaying) 50L else 120L)
        }
    }

    // Keep overlay selection coherent after Undo / Redo / Reset
    LaunchedEffect(activeState.overlays) {
        if (selectedOverlayId != null && activeState.overlays.none { it.id == selectedOverlayId }) {
            selectedOverlayId = null
            showShadowInspector = false
            liveOverlayTransform = null
        }
    }
    LaunchedEffect(activeTab, selectedOverlayId) {
        if (activeTab !in setOf(VideoEditorTab.STICKERS, VideoEditorTab.TEXT)) {
            showShadowInspector = false
        }
    }

    // Resolve upright display dimensions & cropped canvas dimensions
    val baseDisplayWidth = remember(metadata, item.width, playerVideoWidth) {
        when {
            (metadata?.displayWidth ?: 0) > 0 -> metadata!!.displayWidth
            playerVideoWidth > 0 -> playerVideoWidth
            item.width > 0 -> item.width
            else -> 1280
        }
    }
    val baseDisplayHeight = remember(metadata, item.height, playerVideoHeight) {
        when {
            (metadata?.displayHeight ?: 0) > 0 -> metadata!!.displayHeight
            playerVideoHeight > 0 -> playerVideoHeight
            item.height > 0 -> item.height
            else -> 720
        }
    }

    val isCropMode = activeTab == VideoEditorTab.CROP
    val quarterTurns = activeState.crop.normalizedQuarterTurns
    val rotatedWidth = if (quarterTurns % 2 == 1) baseDisplayHeight else baseDisplayWidth
    val rotatedHeight = if (quarterTurns % 2 == 1) baseDisplayWidth else baseDisplayHeight
    val cropWFrac = (activeState.crop.cropRight - activeState.crop.cropLeft).coerceIn(0.01f, 1f)
    val cropHFrac = (activeState.crop.cropBottom - activeState.crop.cropTop).coerceIn(0.01f, 1f)
    val croppedCanvasWidth = (rotatedWidth * cropWFrac).roundToInt().coerceAtLeast(1)
    val croppedCanvasHeight = (rotatedHeight * cropHFrac).roundToInt().coerceAtLeast(1)

    val overlayRenderDims = remember(croppedCanvasWidth, croppedCanvasHeight) {
        val longest = max(croppedCanvasWidth, croppedCanvasHeight).coerceAtLeast(1)
        val scale = if (longest > VIDEO_OVERLAY_MAX_DIM) {
            VIDEO_OVERLAY_MAX_DIM.toFloat() / longest.toFloat()
        } else {
            1f
        }
        val rw = (croppedCanvasWidth * scale).roundToInt().coerceAtLeast(1)
        val rh = (croppedCanvasHeight * scale).roundToInt().coerceAtLeast(1)
        rw to rh
    }

    // Persistent conflated worker for transparent overlay rendering (isolates selected layer)
    LaunchedEffect(item.id) {
        for (req in overlayRenderChannel) {
            try {
                val prepared = withContext(Dispatchers.Default) {
                    buildPreparedVideoOverlays(req)
                }
                preparedOverlays = prepared
                val live = liveOverlayTransform
                if (live != null && live.awaitingCommitBake &&
                    (prepared?.selectedLayerId != live.layerId ||
                        prepared.selectedLayerOrigin == live.currentLayer)
                ) {
                    liveOverlayTransform = null
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Keep last valid overlay composite on transient render error.
            }
        }
    }

    val isDraggingOverlayDraft = draftState != null &&
        draftState?.overlays != history.current.overlays

    // Enqueue overlay preparation & ~15fps animated GIF sticker playback
    LaunchedEffect(
        overlayRenderDims,
        activeState.overlays,
        selectedOverlayId,
        stickerAssetsVersion,
        isCropMode,
        isDraggingOverlayDraft
    ) {
        val overlays = activeState.overlays
        if (isCropMode || overlays.isEmpty()) {
            preparedOverlays = null
            if (overlays.isEmpty() || isCropMode) {
                liveOverlayTransform = null
            }
            return@LaunchedEffect
        }
        val hasAnimatedGif = overlays.any { it is StickerLayer && it.isAnimatedGif }
        val assetsSnapshot = stickerAssets.toMap()
        val startMs = SystemClock.uptimeMillis()

        while (isActive) {
            val elapsedMs = if (hasAnimatedGif) SystemClock.uptimeMillis() - startMs else 0L
            overlayRenderChannel.trySend(
                VideoOverlayRenderRequest(
                    width = overlayRenderDims.first,
                    height = overlayRenderDims.second,
                    overlays = overlays,
                    selectedOverlayId = selectedOverlayId,
                    assets = assetsSnapshot,
                    frameTimeMs = elapsedMs,
                    fastProxy = isDraggingOverlayDraft
                )
            )
            if (!hasAnimatedGif) break
            delay(VIDEO_GIF_TICK_MS)
        }
    }

    // Combined live color matrix for API 31+ TextureView RenderEffect preview
    val liveColorMatrix = remember(
        activeState.filter,
        activeState.filterStrength,
        activeState.brightness,
        activeState.contrast,
        activeState.saturation
    ) {
        if (!activeState.hasColorEdits) {
            null
        } else {
            val mat4 = buildCombinedColorMatrix4x4(
                filter = activeState.filter,
                filterStrength = activeState.filterStrength,
                brightness = activeState.brightness,
                contrast = activeState.contrast,
                saturation = activeState.saturation
            )
            mat4x4ColumnMajorToAndroidColorMatrix(mat4)
        }
    }

    // SAF image / animated GIF sticker importer
    val stickerPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val loaded = loadStickerAsset(context, uri)
            if (loaded == null) {
                snackbarHostState.showSnackbar(
                    context.getString(R.string.editor_sticker_load_failed)
                )
                return@launch
            }
            val key = uri.toString()
            stickerAssets[key] = loaded
            stickerAssetsVersion += 1
            val newId = allocateId()
            val layer = StickerLayer(
                id = newId,
                sourceUriString = key,
                isAnimatedGif = loaded is LoadedStickerAsset.AnimatedGif,
                aspectRatio = loaded.aspectRatio
            )
            commitEdit(activeState.copy(overlays = activeState.overlays + layer))
            selectedOverlayId = newId
            showShadowInspector = false
        }
    }

    // Export runner + scoped-storage overwrite consent retry
    var consentRetryTrigger by remember { mutableIntStateOf(0) }
    val writeConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && pendingExportOptions != null) {
            consentRetryTrigger += 1
        } else {
            pendingExportOptions = null
            isExporting = false
        }
    }

    fun restorePreviewPlayer(resumePositionMs: Long) {
        exoPlayer.prepare()
        exoPlayer.seekTo(resumePositionMs.coerceAtLeast(0L))
    }

    fun startExport(options: VideoSaveOptions) {
        val resumePositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
        // Release the preview hardware video decoder before starting Media3 Transformer export.
        exoPlayer.stop()
        pendingExportOptions = options
        val effective = activeState.effectiveSaveOptions(options)
        exportIsGif = effective.format == VideoExportFormat.GIF
        exportProgress = 0.01f
        isExporting = true

        val controller = VideoExportController()
        activeExportController = controller
        val stateSnapshot = activeState
        val assetsSnapshot = stickerAssets.toMap()

        scope.launch {
            val result = VideoEditExporter.export(
                context = context,
                sourceItem = item,
                editState = stateSnapshot,
                stickerAssets = assetsSnapshot,
                requestedOptions = options,
                controller = controller,
                onProgress = { progress -> exportProgress = progress.coerceIn(0f, 1f) }
            )
            activeExportController = null
            when (result) {
                is VideoExportResult.Success -> {
                    pendingExportOptions = null
                    isExporting = false
                    onSaved(result)
                }

                is VideoExportResult.NeedsWriteConsent -> {
                    isExporting = false
                    restorePreviewPlayer(resumePositionMs)
                    runCatching {
                        writeConsentLauncher.launch(
                            IntentSenderRequest.Builder(result.intentSender).build()
                        )
                    }.onFailure { err ->
                        pendingExportOptions = null
                        snackbarHostState.showSnackbar(
                            context.getString(
                                R.string.video_editor_export_failed,
                                err.message ?: context.getString(R.string.msg_operation_failed_generic)
                            )
                        )
                    }
                }

                VideoExportResult.Cancelled -> {
                    pendingExportOptions = null
                    isExporting = false
                    restorePreviewPlayer(resumePositionMs)
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.video_editor_export_cancelled)
                    )
                }

                is VideoExportResult.Failure -> {
                    pendingExportOptions = null
                    isExporting = false
                    restorePreviewPlayer(resumePositionMs)
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.video_editor_export_failed, result.message)
                    )
                }
            }
        }
    }

    LaunchedEffect(consentRetryTrigger) {
        if (consentRetryTrigger <= 0) return@LaunchedEffect
        val pending = pendingExportOptions ?: return@LaunchedEffect
        startExport(pending)
    }

    fun togglePlayPause() {
        if (isPlaying) {
            exoPlayer.pause()
        } else {
            val start = activeState.effectiveTrimStartMs
            val end = activeState.effectiveTrimEndMs
            if (playheadMs < start || (end > start && playheadMs >= end - 40L)) {
                exoPlayer.seekTo(start)
                playheadMs = start
            }
            exoPlayer.play()
        }
    }

    fun seekToLive(targetMs: Long, immediate: Boolean = false) {
        val maxMs = activeState.sourceDurationMs.coerceAtLeast(0L)
        val clamped = targetMs.coerceIn(0L, maxMs)
        playheadMs = clamped
        val now = SystemClock.uptimeMillis()
        if (immediate || now - lastScrubSeekUptimeMs >= VIDEO_SCRUB_SEEK_THROTTLE_MS) {
            lastScrubSeekUptimeMs = now
            exoPlayer.seekTo(clamped)
        }
    }

    fun requestClose() {
        if (isExporting) return
        if (activeState.isModified) {
            showDiscardDialog = true
        } else {
            exoPlayer.pause()
            onDismiss()
        }
    }

    BackHandler {
        when {
            isExporting -> Unit
            showSaveSheet -> showSaveSheet = false
            showTextDialog -> showTextDialog = false
            showShadowInspector -> showShadowInspector = false
            showDiscardDialog -> showDiscardDialog = false
            showResetAllDialog -> showResetAllDialog = false
            else -> requestClose()
        }
    }

    // Selected overlay helpers
    val selectedOverlay = remember(activeState.overlays, selectedOverlayId) {
        activeState.overlays.firstOrNull { it.id == selectedOverlayId }
    }
    val selectedOverlayForPanel = remember(selectedOverlay, liveOverlayTransform) {
        val live = liveOverlayTransform
        if (live != null && live.layerId == selectedOverlay?.id) {
            live.currentLayer
        } else {
            selectedOverlay
        }
    }

    fun replaceOverlay(layer: OverlayLayer, commit: Boolean) {
        val prepared = preparedOverlays
        val origin = prepared?.selectedLayerOrigin
        if (!commit && origin != null &&
            prepared.selectedLayerId == layer.id &&
            canPreviewVideoOverlayViaGpu(origin, layer)
        ) {
            liveOverlayTransform = computeVideoLiveTransform(
                origin = origin,
                target = layer,
                awaitingCommitBake = false
            )
            return
        }
        val updated = activeState.overlays.map { if (it.id == layer.id) layer else it }
        val next = activeState.copy(overlays = updated)
        if (commit) {
            val live = liveOverlayTransform
            if (live != null && live.layerId == layer.id && origin != null &&
                canPreviewVideoOverlayViaGpu(origin, layer)
            ) {
                liveOverlayTransform = computeVideoLiveTransform(
                    origin = origin,
                    target = layer,
                    awaitingCommitBake = true
                )
            } else {
                liveOverlayTransform = null
            }
            commitEdit(next)
        } else {
            liveOverlayTransform = null
            previewEdit(next)
        }
    }

    fun moveSelectedOverlayBy(delta: Int) {
        val id = selectedOverlayId ?: return
        val list = activeState.overlays
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, list.lastIndex)
        if (target == idx) return
        val mutable = list.toMutableList()
        val moved = mutable.removeAt(idx)
        mutable.add(target, moved)
        commitEdit(activeState.copy(overlays = mutable))
    }

    fun duplicateSelectedOverlay() {
        val current = selectedOverlay ?: return
        val newId = allocateId()
        val offsetX = (current.centerX + 0.05f).coerceIn(0.08f, 0.92f)
        val offsetY = (current.centerY + 0.05f).coerceIn(0.08f, 0.92f)
        val copy: OverlayLayer = when (current) {
            is TextLayer -> current.copy(id = newId, centerX = offsetX, centerY = offsetY)
            is StickerLayer -> current.copy(id = newId, centerX = offsetX, centerY = offsetY)
            is ShapeLayer -> current.copy(id = newId, centerX = offsetX, centerY = offsetY)
        }
        commitEdit(activeState.copy(overlays = activeState.overlays + copy))
        selectedOverlayId = newId
    }

    fun deleteSelectedOverlay() {
        val id = selectedOverlayId ?: return
        val next = activeState.overlays.filterNot { it.id == id }
        selectedOverlayId = null
        showShadowInspector = false
        liveOverlayTransform = null
        commitEdit(activeState.copy(overlays = next))
    }

    MaterialTheme(colorScheme = editorScheme) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(EditorCanvasBackground)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                VideoEditorTopBar(
                    canUndo = history.canUndo,
                    canRedo = history.canRedo,
                    isModified = activeState.isModified,
                    canSave = !isLoadingMetadata && !loadFailed && !isExporting,
                    onClose = { requestClose() },
                    onUndo = {
                        val prevCrop = activeState.crop
                        draftState = null
                        liveOverlayTransform = null
                        history = history.undo()
                        maybeAnimateTransform(prevCrop, history.current.crop)
                    },
                    onRedo = {
                        val prevCrop = activeState.crop
                        draftState = null
                        liveOverlayTransform = null
                        history = history.redo()
                        maybeAnimateTransform(prevCrop, history.current.crop)
                    },
                    onResetAll = { showResetAllDialog = true },
                    onSave = {
                        exoPlayer.pause()
                        showSaveSheet = true
                    }
                )

                // Interactive Video Preview Stage + dedicated floating Play/Pause pill bar below
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isLoadingMetadata -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    LoadingIndicator()
                                    Text(
                                        text = stringResource(R.string.video_editor_loading),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            loadFailed -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.video_editor_load_failed),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            else -> {
                                VideoCanvasStage(
                                    exoPlayer = exoPlayer,
                                    onTextureViewBound = { attachedTextureView = it },
                                    baseDisplayWidth = baseDisplayWidth,
                                    baseDisplayHeight = baseDisplayHeight,
                                    crop = activeState.crop,
                                    liveColorMatrix = liveColorMatrix,
                                    transformAnimEvent = stageTransformAnim,
                                    isCropMode = isCropMode,
                                    overlays = activeState.overlays,
                                    selectedOverlayId = selectedOverlayId,
                                    preparedOverlays = if (!isCropMode) preparedOverlays else null,
                                    liveOverlayTransform = if (!isCropMode) liveOverlayTransform else null,
                                    overlayCanvasWidth = overlayRenderDims.first,
                                    overlayCanvasHeight = overlayRenderDims.second,
                                    stickerAssets = stickerAssets,
                                    onCropCommit = { nextCrop ->
                                        commitEdit(activeState.copy(crop = nextCrop))
                                    },
                                    onSelectOverlay = { layer ->
                                        liveOverlayTransform = null
                                        selectedOverlayId = layer?.id
                                        if (layer == null) {
                                            showShadowInspector = false
                                        } else {
                                            when (layer) {
                                                is TextLayer -> activeTab = VideoEditorTab.TEXT
                                                is StickerLayer -> activeTab = VideoEditorTab.STICKERS
                                                is ShapeLayer -> Unit
                                            }
                                        }
                                    },
                                    onLiveOverlayTransformChange = { liveOverlayTransform = it },
                                    onOverlayTransformCommit = { updated ->
                                        replaceOverlay(updated, commit = true)
                                    },
                                    onEmptyCanvasTap = { togglePlayPause() }
                                )
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = !isLoadingMetadata && !loadFailed && !isCropMode && selectedOverlay != null,
                            enter = fadeIn(AppMotion.fastSpec()),
                            exit = fadeOut(AppMotion.fastSpec()),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 4.dp)
                        ) {
                            Surface(
                                shape = AppShapes.Pill,
                                color = Color.Black.copy(alpha = 0.62f)
                            ) {
                                Text(
                                    text = stringResource(R.string.editor_drag_overlay_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Dedicated Play / Pause + timestamp pill positioned below the stage box
                    // so it never overlaps crop handles or bottom overlays.
                    if (!isLoadingMetadata && !loadFailed) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp, bottom = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            VideoPlaybackControlPill(
                                isPlaying = isPlaying,
                                currentMs = playheadMs,
                                durationMs = activeState.sourceDurationMs.coerceAtLeast(0L),
                                speed = activeState.speed,
                                muted = activeState.muted,
                                onTogglePlayPause = { togglePlayPause() }
                            )
                        }
                    }
                }

                // Auto-expand drawer when Drop Shadow inspector opens
                LaunchedEffect(showShadowInspector) {
                    if (showShadowInspector && drawerState != VideoDrawerState.EXPANDED) {
                        drawerState = VideoDrawerState.EXPANDED
                    }
                }

                VideoEditorBottomDrawerContainer(
                    itemId = item.id,
                    drawerState = drawerState,
                    onDrawerStateChange = { drawerState = it },
                    activeTab = activeTab,
                    activeState = activeState,
                    onSelectTab = { nextTab ->
                        if (drawerState == VideoDrawerState.COLLAPSED) {
                            drawerState = VideoDrawerState.COMPACT
                        }
                        if (nextTab == activeTab) return@VideoEditorBottomDrawerContainer
                        activeTab = nextTab
                        showShadowInspector = false
                        when (nextTab) {
                            VideoEditorTab.STICKERS -> {
                                if (selectedOverlay !is StickerLayer) {
                                    selectedOverlayId = activeState.overlays
                                        .lastOrNull { it is StickerLayer }?.id
                                }
                            }

                            VideoEditorTab.TEXT -> {
                                if (selectedOverlay !is TextLayer) {
                                    selectedOverlayId = activeState.overlays
                                        .lastOrNull { it is TextLayer }?.id
                                }
                            }

                            else -> Unit
                        }
                    }
                ) { isDrawerExpanded ->
                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = editorHorizontalSlideSpec { init, target ->
                            target.ordinal - init.ordinal
                        },
                        label = "VideoEditorTabPanelSwitch"
                    ) { tab ->
                        when (tab) {
                            VideoEditorTab.TRIM -> {
                                VideoTrimPanel(
                                    sourceDurationMs = activeState.sourceDurationMs,
                                    trimStartMs = activeState.effectiveTrimStartMs,
                                    trimEndMs = activeState.effectiveTrimEndMs,
                                    playheadMs = playheadMs,
                                    filmstripFrames = filmstripFrames,
                                    bookmarks = bookmarks,
                                    isExtractingFrame = isExtractingFrame,
                                    onScrubActiveChange = { active ->
                                        isScrubbingTimeline = active
                                        if (active && isPlaying) {
                                            exoPlayer.pause()
                                        }
                                    },
                                    onSeekLive = { ms -> seekToLive(ms) },
                                    onCommitTrim = { startMs, endMs ->
                                        val next = activeState.copy(
                                            trimStartMs = startMs,
                                            trimEndMs = endMs
                                        )
                                        commitEdit(next)
                                        val clampedPlay = playheadMs.coerceIn(
                                            next.effectiveTrimStartMs,
                                            next.effectiveTrimEndMs
                                        )
                                        seekToLive(clampedPlay, immediate = true)
                                    },
                                    onSetStartAtPlayhead = {
                                        val minSpan = min(
                                            VideoEditState.MIN_TRIM_SPAN_MS,
                                            activeState.sourceDurationMs
                                        )
                                        val newStart = playheadMs.coerceIn(
                                            0L,
                                            (activeState.effectiveTrimEndMs - minSpan).coerceAtLeast(0L)
                                        )
                                        commitEdit(activeState.copy(trimStartMs = newStart))
                                    },
                                    onSetEndAtPlayhead = {
                                        val minSpan = min(
                                            VideoEditState.MIN_TRIM_SPAN_MS,
                                            activeState.sourceDurationMs
                                        )
                                        val newEnd = playheadMs.coerceIn(
                                            (activeState.effectiveTrimStartMs + minSpan)
                                                .coerceAtMost(activeState.sourceDurationMs),
                                            activeState.sourceDurationMs
                                        )
                                        commitEdit(activeState.copy(trimEndMs = newEnd))
                                    },
                                    onJumpToBookmark = { posMs ->
                                        exoPlayer.pause()
                                        seekToLive(posMs, immediate = true)
                                    },
                                    onExtractFrame = {
                                        if (isExtractingFrame) return@VideoTrimPanel
                                        exoPlayer.pause()
                                        isExtractingFrame = true
                                        val capturePos = playheadMs.coerceAtLeast(0L)
                                        val stateSnapshot = activeState
                                        val assetsSnapshot = stickerAssets.toMap()
                                        scope.launch {
                                            val result = VideoThumbnailExtractor.extractAndSaveCurrentFrame(
                                                context = context,
                                                sourceItem = item,
                                                positionMs = capturePos,
                                                editState = stateSnapshot,
                                                stickerAssets = assetsSnapshot
                                            )
                                            isExtractingFrame = false
                                            when (result) {
                                                is PhotoExportResult.Success -> onFrameExtracted(result)
                                                is PhotoExportResult.Failure -> {
                                                    snackbarHostState.showSnackbar(
                                                        context.getString(
                                                            R.string.video_editor_frame_save_failed,
                                                            result.message
                                                        )
                                                    )
                                                }
                                                is PhotoExportResult.NeedsWriteConsent -> Unit
                                            }
                                        }
                                    }
                                )
                            }

                            VideoEditorTab.CROP -> {
                                val rotAspect = rotatedWidth.toFloat() / rotatedHeight.coerceAtLeast(1).toFloat()
                                VideoCropPanel(
                                    crop = activeState.crop,
                                    isExpanded = isDrawerExpanded,
                                    onSelectAspect = { preset ->
                                        val updated = applyVideoAspectPresetToCrop(
                                            crop = activeState.crop,
                                            preset = preset,
                                            imageAspect = rotAspect
                                        )
                                        commitEdit(activeState.copy(crop = updated))
                                    },
                                    onRotateLeft = {
                                        val rotated = activeState.crop.copy(
                                            rotationQuarterTurns = activeState.crop.rotationQuarterTurns - 1
                                        )
                                        val next = if (rotated.aspectPreset != CropAspectPreset.FREE) {
                                            applyVideoAspectPresetToCrop(
                                                crop = rotated,
                                                preset = rotated.aspectPreset,
                                                imageAspect = 1f / rotAspect.coerceAtLeast(0.05f)
                                            )
                                        } else {
                                            rotated
                                        }
                                        commitEdit(activeState.copy(crop = next))
                                    },
                                    onRotateRight = {
                                        val rotated = activeState.crop.copy(
                                            rotationQuarterTurns = activeState.crop.rotationQuarterTurns + 1
                                        )
                                        val next = if (rotated.aspectPreset != CropAspectPreset.FREE) {
                                            applyVideoAspectPresetToCrop(
                                                crop = rotated,
                                                preset = rotated.aspectPreset,
                                                imageAspect = 1f / rotAspect.coerceAtLeast(0.05f)
                                            )
                                        } else {
                                            rotated
                                        }
                                        commitEdit(activeState.copy(crop = next))
                                    },
                                    onFlipHorizontal = {
                                        commitEdit(
                                            activeState.copy(
                                                crop = activeState.crop.copy(
                                                    flipHorizontal = !activeState.crop.flipHorizontal
                                                )
                                            )
                                        )
                                    },
                                    onFlipVertical = {
                                        commitEdit(
                                            activeState.copy(
                                                crop = activeState.crop.copy(
                                                    flipVertical = !activeState.crop.flipVertical
                                                )
                                            )
                                        )
                                    }
                                )
                            }

                            VideoEditorTab.SPEED -> {
                                VideoSpeedAndAudioPanel(
                                    speed = activeState.speed,
                                    hasAudio = metadata?.hasAudio ?: true,
                                    muted = activeState.muted,
                                    volume = activeState.volume,
                                    onSelectSpeed = { speed ->
                                        commitEdit(activeState.copy(speed = speed))
                                    },
                                    onToggleMute = {
                                        commitEdit(activeState.copy(muted = !activeState.muted))
                                    },
                                    onVolumePreview = { vol ->
                                        previewEdit(activeState.copy(volume = vol))
                                    },
                                    onVolumeCommit = { vol ->
                                        commitEdit(activeState.copy(volume = vol))
                                    }
                                )
                            }

                            VideoEditorTab.COLOR -> {
                                VideoColorPanel(
                                    subMode = colorSubMode,
                                    onSubModeChange = { colorSubMode = it },
                                    selectedFilter = activeState.filter,
                                    filterStrength = activeState.filterStrength,
                                    thumbnails = filterThumbnails,
                                    selectedAdjustParam = selectedAdjustParam,
                                    brightness = activeState.brightness,
                                    contrast = activeState.contrast,
                                    saturation = activeState.saturation,
                                    isExpanded = isDrawerExpanded,
                                    onSelectFilter = { preset ->
                                        val nextStrength = if (preset == PhotoFilterPreset.ORIGINAL ||
                                            activeState.filter == PhotoFilterPreset.ORIGINAL
                                        ) {
                                            1f
                                        } else {
                                            activeState.filterStrength
                                        }
                                        commitEdit(
                                            activeState.copy(
                                                filter = preset,
                                                filterStrength = nextStrength
                                            )
                                        )
                                    },
                                    onFilterStrengthPreview = { s ->
                                        previewEdit(activeState.copy(filterStrength = s))
                                    },
                                    onFilterStrengthCommit = { s ->
                                        commitEdit(activeState.copy(filterStrength = s))
                                    },
                                    onSelectAdjustParam = { selectedAdjustParam = it },
                                    onAdjustPreview = { param, value ->
                                        previewEdit(activeState.withColorAdjust(param, value))
                                    },
                                    onAdjustCommit = { param, value ->
                                        commitEdit(activeState.withColorAdjust(param, value))
                                    }
                                )
                            }

                            VideoEditorTab.STICKERS -> {
                                StickersToolPanel(
                                    selectedSticker = selectedOverlayForPanel as? StickerLayer,
                                    hasAnimatedGifSticker = activeState.hasAnimatedGifSticker,
                                    showShadowInspector = showShadowInspector,
                                    onToggleShadowInspector = { showShadowInspector = it },
                                    onImportSticker = {
                                        stickerPickerLauncher.launch(arrayOf("image/*"))
                                    },
                                    onUpdateStickerPreview = { replaceOverlay(it, commit = false) },
                                    onUpdateStickerCommit = { replaceOverlay(it, commit = true) },
                                    onLayerUp = { moveSelectedOverlayBy(+1) },
                                    onLayerDown = { moveSelectedOverlayBy(-1) },
                                    onDuplicateLayer = { duplicateSelectedOverlay() },
                                    onDeleteLayer = { deleteSelectedOverlay() }
                                )
                            }

                            VideoEditorTab.TEXT -> {
                                TextToolPanel(
                                    selectedText = selectedOverlayForPanel as? TextLayer,
                                    showShadowInspector = showShadowInspector,
                                    onToggleShadowInspector = { showShadowInspector = it },
                                    onAddText = {
                                        editingTextLayer = null
                                        showTextDialog = true
                                    },
                                    onEditText = { layer ->
                                        editingTextLayer = layer
                                        showTextDialog = true
                                    },
                                    onUpdateTextPreview = { replaceOverlay(it, commit = false) },
                                    onUpdateTextCommit = { replaceOverlay(it, commit = true) },
                                    onLayerUp = { moveSelectedOverlayBy(+1) },
                                    onLayerDown = { moveSelectedOverlayBy(-1) },
                                    onDuplicateLayer = { duplicateSelectedOverlay() },
                                    onDeleteLayer = { deleteSelectedOverlay() }
                                )
                            }
                        }
                    }
                }
            }

            // In-editor Snackbar
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )

            // Centered translucent export progress overlay with Cancel button
            AnimatedVisibility(
                visible = isExporting,
                enter = fadeIn(AppMotion.fastSpec()),
                exit = fadeOut(AppMotion.fastSpec()),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.64f))
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = AppShapes.Card,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 40.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            LoadingIndicator()
                            Text(
                                text = stringResource(
                                    if (exportIsGif) {
                                        R.string.video_editor_exporting_gif
                                    } else {
                                        R.string.video_editor_exporting_mp4
                                    }
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            LinearProgressIndicator(
                                progress = { exportProgress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(AppShapes.Pill)
                            )
                            Text(
                                text = stringResource(
                                    R.string.editor_percent_format,
                                    (exportProgress * 100f).roundToInt().coerceIn(0, 100)
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = { activeExportController?.cancel() },
                                shape = AppShapes.Pill
                            ) {
                                Text(
                                    text = stringResource(R.string.video_editor_export_cancel),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Dialogs & Export Bottom Sheet inside Editor Dark Theme
        if (showTextDialog) {
            val target = editingTextLayer
            TextInputDialog(
                initialText = target?.text.orEmpty(),
                isEditing = target != null,
                onDismiss = {
                    showTextDialog = false
                    editingTextLayer = null
                },
                onConfirm = { newText ->
                    if (target != null) {
                        replaceOverlay(target.copy(text = newText), commit = true)
                    } else {
                        val newId = allocateId()
                        val layer = TextLayer(id = newId, text = newText)
                        commitEdit(activeState.copy(overlays = activeState.overlays + layer))
                        selectedOverlayId = newId
                    }
                    showTextDialog = false
                    editingTextLayer = null
                }
            )
        }

        if (showSaveSheet) {
            VideoSaveSheet(
                editState = activeState,
                initialOptions = lastSaveOptions,
                onDismiss = { showSaveSheet = false },
                onConfirmSave = { chosen ->
                    lastSaveOptions = chosen
                    showSaveSheet = false
                    startExport(chosen)
                }
            )
        }

        if (showDiscardDialog) {
            AlertDialog(
                onDismissRequest = { showDiscardDialog = false },
                shape = AppShapes.Dialog,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                title = {
                    Text(
                        text = stringResource(R.string.video_editor_discard_title),
                        fontWeight = FontWeight.SemiBold
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.video_editor_discard_body),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showDiscardDialog = false
                            exoPlayer.pause()
                            onDismiss()
                        },
                        shape = AppShapes.Pill,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    ) {
                        Text(stringResource(R.string.editor_discard_confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDiscardDialog = false }) {
                        Text(stringResource(R.string.editor_keep_editing))
                    }
                }
            )
        }

        if (showResetAllDialog) {
            AlertDialog(
                onDismissRequest = { showResetAllDialog = false },
                shape = AppShapes.Dialog,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                title = {
                    Text(
                        text = stringResource(R.string.video_editor_reset_all_title),
                        fontWeight = FontWeight.SemiBold
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.video_editor_reset_all_body),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showResetAllDialog = false
                            val prevCrop = activeState.crop
                            draftState = null
                            liveOverlayTransform = null
                            selectedOverlayId = null
                            showShadowInspector = false
                            history = history.reset(clearHistory = false)
                            maybeAnimateTransform(prevCrop, history.current.crop)
                            seekToLive(0L, immediate = true)
                        },
                        shape = AppShapes.Pill
                    ) {
                        Text(stringResource(R.string.editor_reset_all))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showResetAllDialog = false }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            )
        }
    }
}

// -----------------------------------------------------------------------------
// Top Action Bar, Floating Playback Pill & 3-State Bottom Drawer
// -----------------------------------------------------------------------------

@Composable
private fun VideoEditorTopBar(
    canUndo: Boolean,
    canRedo: Boolean,
    isModified: Boolean,
    canSave: Boolean,
    onClose: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onResetAll: () -> Unit,
    onSave: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        IconButton(onClick = onClose) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.editor_close),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        IconButton(onClick = onUndo, enabled = canUndo) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Undo,
                contentDescription = stringResource(R.string.editor_undo),
                tint = if (canUndo) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                }
            )
        }

        IconButton(onClick = onRedo, enabled = canRedo) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Redo,
                contentDescription = stringResource(R.string.editor_redo),
                tint = if (canRedo) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                }
            )
        }

        IconButton(onClick = onResetAll, enabled = isModified) {
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = stringResource(R.string.editor_reset_all),
                tint = if (isModified) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                }
            )
        }

        Spacer(modifier = Modifier.width(4.dp))

        Button(
            onClick = onSave,
            enabled = canSave,
            shape = AppShapes.Pill,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            modifier = Modifier.height(38.dp)
        ) {
            Text(
                text = stringResource(R.string.editor_save),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun VideoPlaybackControlPill(
    isPlaying: Boolean,
    currentMs: Long,
    durationMs: Long,
    speed: Float,
    muted: Boolean,
    onTogglePlayPause: () -> Unit
) {
    Surface(
        shape = AppShapes.Pill,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
    ) {
        Row(
            modifier = Modifier.padding(start = 5.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .bounceClickable(minScale = 0.90f, onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(
                        if (isPlaying) R.string.video_pause else R.string.video_play
                    ),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Text(
                text = "${formatVideoTimeTenths(currentMs)} / ${formatVideoTimeTenths(durationMs)}",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (abs(speed - 1f) > 0.01f) {
                Surface(
                    shape = AppShapes.Pill,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = formatVideoSpeedLabel(speed),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            if (muted) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = stringResource(R.string.video_editor_mute),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun VideoEditorBottomDrawerContainer(
    itemId: Long,
    drawerState: VideoDrawerState,
    onDrawerStateChange: (VideoDrawerState) -> Unit,
    activeTab: VideoEditorTab,
    activeState: VideoEditState,
    onSelectTab: (VideoEditorTab) -> Unit,
    panelContent: @Composable (isExpanded: Boolean) -> Unit
) {
    val density = LocalDensity.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val compactMaxDp = 248f
    val expandedMaxDp = (screenHeightDp * 0.48f).coerceIn(330f, 460f)
    var liveDragHeightDp by remember(itemId) { mutableStateOf<Float?>(null) }
    var measuredPanelHeightDp by remember(itemId) { mutableFloatStateOf(compactMaxDp) }
    val targetDetentDp = when (drawerState) {
        VideoDrawerState.COLLAPSED -> 0f
        VideoDrawerState.COMPACT -> compactMaxDp
        VideoDrawerState.EXPANDED -> expandedMaxDp
    }
    val animatedDetentDp by animateFloatAsState(
        targetValue = targetDetentDp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 520f
        ),
        label = "VideoDrawerPanelHeight"
    )
    val currentDrawerHeightDp = (liveDragHeightDp ?: animatedDetentDp)
        .coerceIn(0f, expandedMaxDp)
    val isDrawerExpanded = if (liveDragHeightDp != null) {
        currentDrawerHeightDp >= (compactMaxDp + expandedMaxDp) * 0.5f
    } else {
        drawerState == VideoDrawerState.EXPANDED
    }

    LaunchedEffect(drawerState) {
        liveDragHeightDp = null
    }

    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            VideoEditorDrawerHandle(
                isDragging = liveDragHeightDp != null,
                onDragStart = {
                    val startHeight = when (drawerState) {
                        VideoDrawerState.COLLAPSED -> 0f
                        VideoDrawerState.COMPACT -> measuredPanelHeightDp.coerceIn(64f, compactMaxDp)
                        VideoDrawerState.EXPANDED -> measuredPanelHeightDp.coerceIn(compactMaxDp, expandedMaxDp)
                    }
                    liveDragHeightDp = startHeight
                },
                onDragDeltaPx = { deltaPx ->
                    val deltaDp = -deltaPx / density.density
                    val base = liveDragHeightDp ?: currentDrawerHeightDp
                    liveDragHeightDp = (base + deltaDp).coerceIn(0f, expandedMaxDp)
                },
                onDragEnd = { totalDragPx ->
                    val height = liveDragHeightDp ?: currentDrawerHeightDp
                    val movedUp = totalDragPx < -32f
                    val movedDown = totalDragPx > 32f
                    val next = when {
                        movedUp -> when {
                            drawerState == VideoDrawerState.COLLAPSED &&
                                height > (compactMaxDp + expandedMaxDp) * 0.5f ->
                                VideoDrawerState.EXPANDED
                            drawerState == VideoDrawerState.COLLAPSED ->
                                VideoDrawerState.COMPACT
                            else -> VideoDrawerState.EXPANDED
                        }

                        movedDown -> when {
                            drawerState == VideoDrawerState.EXPANDED && height < compactMaxDp * 0.45f ->
                                VideoDrawerState.COLLAPSED
                            drawerState == VideoDrawerState.EXPANDED ->
                                VideoDrawerState.COMPACT
                            else -> VideoDrawerState.COLLAPSED
                        }

                        height < compactMaxDp * 0.45f -> VideoDrawerState.COLLAPSED
                        height > (compactMaxDp + expandedMaxDp) * 0.5f -> VideoDrawerState.EXPANDED
                        else -> VideoDrawerState.COMPACT
                    }
                    onDrawerStateChange(next)
                    liveDragHeightDp = null
                }
            )

            val isActivelyDraggingOrCollapsing = liveDragHeightDp != null ||
                drawerState == VideoDrawerState.COLLAPSED ||
                animatedDetentDp < compactMaxDp - 2f
            if (currentDrawerHeightDp > 1f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isActivelyDraggingOrCollapsing) {
                                Modifier.height(currentDrawerHeightDp.dp)
                            } else {
                                Modifier.heightIn(max = currentDrawerHeightDp.dp)
                            }
                        )
                        .clipToBounds()
                        .onSizeChanged { size ->
                            if (liveDragHeightDp == null && size.height > 0) {
                                measuredPanelHeightDp = size.height / density.density
                            }
                        }
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    panelContent(isDrawerExpanded)
                }
            }

            VideoEditorToolTabBar(
                activeTab = activeTab,
                isCollapsed = drawerState == VideoDrawerState.COLLAPSED,
                state = activeState,
                onSelectTab = { nextTab ->
                    liveDragHeightDp = null
                    onSelectTab(nextTab)
                }
            )
        }
    }
}

@Composable
private fun VideoEditorDrawerHandle(
    isDragging: Boolean,
    onDragStart: () -> Unit,
    onDragDeltaPx: (Float) -> Unit,
    onDragEnd: (totalDragPx: Float) -> Unit
) {
    val latestOnStart by rememberUpdatedState(onDragStart)
    val latestOnDelta by rememberUpdatedState(onDragDeltaPx)
    val latestOnEnd by rememberUpdatedState(onDragEnd)
    val handleColor by animateColorAsState(
        targetValue = if (isDragging) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f)
        },
        animationSpec = AppMotion.fastSpec(),
        label = "VideoDrawerHandleColor"
    )
    val handleWidth by animateDpAsState(
        targetValue = if (isDragging) 56.dp else 42.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 560f),
        label = "VideoDrawerHandleWidth"
    )
    var totalDragPx by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = {
                        totalDragPx = 0f
                        latestOnStart()
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        totalDragPx += dragAmount
                        latestOnDelta(dragAmount)
                    },
                    onDragEnd = {
                        latestOnEnd(totalDragPx)
                        totalDragPx = 0f
                    },
                    onDragCancel = {
                        latestOnEnd(totalDragPx)
                        totalDragPx = 0f
                    }
                )
            }
            .padding(top = 10.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(handleWidth)
                .height(4.5.dp)
                .clip(AppShapes.Pill)
                .background(handleColor)
        )
    }
}

@Composable
private fun VideoEditorToolTabBar(
    activeTab: VideoEditorTab,
    isCollapsed: Boolean,
    state: VideoEditState,
    onSelectTab: (VideoEditorTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (tab in VideoEditorTab.entries) {
            val selected = tab == activeTab
            val hasEdits = when (tab) {
                VideoEditorTab.TRIM -> state.isTrimmed
                VideoEditorTab.CROP -> !state.crop.isDefault
                VideoEditorTab.SPEED -> state.hasSpeedChange || state.hasAudioEdits
                VideoEditorTab.COLOR -> state.hasColorEdits
                VideoEditorTab.STICKERS -> state.overlays.any { it is StickerLayer }
                VideoEditorTab.TEXT -> state.overlays.any { it is TextLayer }
            }
            val bg by animateColorAsState(
                targetValue = when {
                    selected && !isCollapsed -> MaterialTheme.colorScheme.primary
                    selected && isCollapsed -> MaterialTheme.colorScheme.primaryContainer
                    else -> Color.Transparent
                },
                animationSpec = AppMotion.fastSpec(),
                label = "VideoTabBg"
            )
            val fg by animateColorAsState(
                targetValue = when {
                    selected && !isCollapsed -> MaterialTheme.colorScheme.onPrimary
                    selected && isCollapsed -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = AppMotion.fastSpec(),
                label = "VideoTabFg"
            )
            val shape = animatedUniformShape(
                radius = if (selected) 18.dp else 12.dp,
                label = "VideoTabShape"
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(bg)
                    .bounceClickable(minScale = 0.94f, onClick = { onSelectTab(tab) })
                    .padding(horizontal = 2.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Icon(
                        imageVector = tab.icon(),
                        contentDescription = stringResource(tab.labelRes()),
                        tint = fg,
                        modifier = Modifier.size(19.dp)
                    )
                    if (hasEdits) {
                        Box(
                            modifier = Modifier
                                .offset(x = 3.dp, y = (-2).dp)
                                .size(5.5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected && !isCollapsed) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                        )
                    }
                }
                Text(
                    text = stringResource(tab.labelRes()),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Interactive Video Stage (TextureView + GPU Transform/Crop/Color + Overlays)
// -----------------------------------------------------------------------------

@Composable
private fun VideoCanvasStage(
    exoPlayer: ExoPlayer,
    onTextureViewBound: (TextureView) -> Unit,
    baseDisplayWidth: Int,
    baseDisplayHeight: Int,
    crop: CropTransformState,
    liveColorMatrix: ColorMatrix?,
    transformAnimEvent: VideoTransformAnimEvent?,
    isCropMode: Boolean,
    overlays: List<OverlayLayer>,
    selectedOverlayId: Long?,
    preparedOverlays: PreparedVideoOverlays?,
    liveOverlayTransform: VideoLiveOverlayTransform?,
    overlayCanvasWidth: Int,
    overlayCanvasHeight: Int,
    stickerAssets: Map<String, LoadedStickerAsset>,
    onCropCommit: (CropTransformState) -> Unit,
    onSelectOverlay: (OverlayLayer?) -> Unit,
    onLiveOverlayTransformChange: (VideoLiveOverlayTransform?) -> Unit,
    onOverlayTransformCommit: (OverlayLayer) -> Unit,
    onEmptyCanvasTap: () -> Unit
) {
    val density = LocalDensity.current
    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    val cropInsetPx = with(density) { if (isCropMode) 14.dp.toPx() else 2.dp.toPx() }

    val quarterTurns = crop.normalizedQuarterTurns
    val rotW = if (quarterTurns % 2 == 1) baseDisplayHeight else baseDisplayWidth
    val rotH = if (quarterTurns % 2 == 1) baseDisplayWidth else baseDisplayHeight

    val cropLeft = crop.cropLeft.coerceIn(0f, 1f)
    val cropRight = crop.cropRight.coerceIn((cropLeft + 0.01f).coerceAtMost(1f), 1f)
    val cropTop = crop.cropTop.coerceIn(0f, 1f)
    val cropBottom = crop.cropBottom.coerceIn((cropTop + 0.01f).coerceAtMost(1f), 1f)
    val cropWFrac = (cropRight - cropLeft).coerceIn(0.01f, 1f)
    val cropHFrac = (cropBottom - cropTop).coerceIn(0.01f, 1f)

    val frameContentW = if (isCropMode) rotW else (rotW * cropWFrac).roundToInt().coerceAtLeast(1)
    val frameContentH = if (isCropMode) rotH else (rotH * cropHFrac).roundToInt().coerceAtLeast(1)

    val frameRect = remember(stageSize, frameContentW, frameContentH, cropInsetPx) {
        computeVideoFitRect(
            containerW = stageSize.width.toFloat(),
            containerH = stageSize.height.toFloat(),
            contentW = frameContentW,
            contentH = frameContentH,
            insetPx = cropInsetPx
        )
    }

    // Reverse-delta GPU animation for 90-degree rotation and 3D mirror flips.
    val animRotZ = remember { Animatable(0f) }
    val animFlipY = remember { Animatable(0f) }
    val animFlipX = remember { Animatable(0f) }
    val animOrientScale = remember { Animatable(1f) }
    var appliedAnimNonce by remember { mutableLongStateOf(0L) }
    var isTransformAnimating by remember { mutableStateOf(false) }

    val pendingStartScale = remember(transformAnimEvent, stageSize, frameContentW, frameContentH, cropInsetPx) {
        if (transformAnimEvent?.swappedOrientation == true && frameRect.height > 1f) {
            val prevRect = computeVideoFitRect(
                containerW = stageSize.width.toFloat(),
                containerH = stageSize.height.toFloat(),
                contentW = frameContentH,
                contentH = frameContentW,
                insetPx = cropInsetPx
            )
            (prevRect.width / frameRect.height).coerceIn(0.4f, 2.5f)
        } else {
            1f
        }
    }

    LaunchedEffect(transformAnimEvent?.nonce) {
        val ev = transformAnimEvent ?: return@LaunchedEffect
        if (ev.nonce == appliedAnimNonce) return@LaunchedEffect
        isTransformAnimating = true
        animRotZ.snapTo(ev.startRotZ)
        animFlipY.snapTo(ev.startFlipY)
        animFlipX.snapTo(ev.startFlipX)
        animOrientScale.snapTo(pendingStartScale)
        appliedAnimNonce = ev.nonce

        val rotSpec = spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 460f
        )
        val flipSpec = spring<Float>(
            dampingRatio = 0.85f,
            stiffness = 380f
        )
        val j1 = launch { animRotZ.animateTo(0f, rotSpec) }
        val j2 = launch { animOrientScale.animateTo(1f, rotSpec) }
        val j3 = launch { animFlipY.animateTo(0f, flipSpec) }
        val j4 = launch { animFlipX.animateTo(0f, flipSpec) }
        j1.join()
        j2.join()
        j3.join()
        j4.join()
        isTransformAnimating = false
    }

    val cropOverlayAlpha by animateFloatAsState(
        targetValue = if (isTransformAnimating) 0f else 1f,
        animationSpec = AppMotion.fastSpec(),
        label = "VideoCropOverlayAlpha"
    )

    val belowBitmap = preparedOverlays?.belowBitmap
    val belowImageBitmap = remember(belowBitmap) {
        if (belowBitmap != null && !belowBitmap.isRecycled) belowBitmap.asImageBitmap() else null
    }
    val selectedBitmap = preparedOverlays?.selectedBitmap
    val selectedImageBitmap = remember(selectedBitmap) {
        if (selectedBitmap != null && !selectedBitmap.isRecycled) selectedBitmap.asImageBitmap() else null
    }
    val aboveBitmap = preparedOverlays?.aboveBitmap
    val aboveImageBitmap = remember(aboveBitmap) {
        if (aboveBitmap != null && !aboveBitmap.isRecycled) aboveBitmap.asImageBitmap() else null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { stageSize = it }
    ) {
        if (frameRect.width > 1f && frameRect.height > 1f) {
            val frameWidthDp = with(density) { frameRect.width.toDp() }
            val frameHeightDp = with(density) { frameRect.height.toDp() }
            val cameraDist = 14f * density.density

            // Full rotated video box dimensions and center-relative crop shift
            val fullRotW = if (isCropMode) frameRect.width else frameRect.width / cropWFrac
            val fullRotH = if (isCropMode) frameRect.height else frameRect.height / cropHFrac
            val cropCenterX = if (isCropMode) 0.5f else (cropLeft + cropRight) * 0.5f
            val cropCenterY = if (isCropMode) 0.5f else (cropTop + cropBottom) * 0.5f
            val cropShiftX = (0.5f - cropCenterX) * fullRotW
            val cropShiftY = (0.5f - cropCenterY) * fullRotH

            // Keep physical TextureView compact within frameRect and scale via GPU graphicsLayer
            val baseTexScale = min(
                frameRect.width / rotW.coerceAtLeast(1).toFloat(),
                frameRect.height / rotH.coerceAtLeast(1).toFloat()
            ).coerceAtLeast(1e-4f)
            val texLayoutW = (baseDisplayWidth * baseTexScale).coerceAtLeast(1f)
            val texLayoutH = (baseDisplayHeight * baseTexScale).coerceAtLeast(1f)
            val cropZoomScale = (fullRotW / (rotW * baseTexScale)).coerceIn(0.5f, 12f)
            val texWidthDp = with(density) { texLayoutW.toDp() }
            val texHeightDp = with(density) { texLayoutH.toDp() }

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(frameRect.left.roundToInt(), frameRect.top.roundToInt())
                    }
                    .size(width = frameWidthDp, height = frameHeightDp)
                    .graphicsLayer {
                        val usePending = transformAnimEvent != null &&
                            transformAnimEvent.nonce != appliedAnimNonce
                        val rotZ = if (usePending) transformAnimEvent.startRotZ else animRotZ.value
                        val flipY = if (usePending) transformAnimEvent.startFlipY else animFlipY.value
                        val flipX = if (usePending) transformAnimEvent.startFlipX else animFlipX.value
                        val orientScale = if (usePending) pendingStartScale else animOrientScale.value
                        rotationZ = rotZ
                        rotationY = flipY
                        rotationX = flipX
                        scaleX = orientScale
                        scaleY = orientScale
                        cameraDistance = cameraDist
                    }
                    .clipToBounds()
            ) {
                // Video TextureView: rotates first, then flips & zooms/translates into cropped bounds.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = cropShiftX
                            translationY = cropShiftY
                            scaleX = cropZoomScale * (if (crop.flipHorizontal) -1f else 1f)
                            scaleY = cropZoomScale * (if (crop.flipVertical) -1f else 1f)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { viewCtx ->
                            TextureView(viewCtx).apply {
                                isOpaque = true
                                exoPlayer.setVideoTextureView(this)
                                onTextureViewBound(this)
                            }
                        },
                        update = { tv ->
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val prevMatrix = tv.tag as? ColorMatrix
                                if (prevMatrix != liveColorMatrix) {
                                    tv.tag = liveColorMatrix
                                    tv.setRenderEffect(
                                        liveColorMatrix?.let { cm ->
                                            RenderEffect.createColorFilterEffect(
                                                ColorMatrixColorFilter(cm)
                                            )
                                        }
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .requiredSize(width = texWidthDp, height = texHeightDp)
                            .graphicsLayer {
                                rotationZ = quarterTurns * 90f
                            }
                    )
                }

                // Transparent Text & Sticker overlays composited above the cropped video frame
                if (!isCropMode) {
                    if (belowImageBitmap != null) {
                        Image(
                            bitmap = belowImageBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    if (selectedImageBitmap != null) {
                        val activeLive = liveOverlayTransform?.takeIf {
                            it.layerId == preparedOverlays?.selectedLayerId
                        }
                        val renderedLayer = activeLive?.currentLayer ?: preparedOverlays?.selectedLayerOrigin
                        Image(
                            bitmap = selectedImageBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    if (renderedLayer != null) {
                                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                                        translationX = (renderedLayer.centerX - 0.5f) * frameRect.width
                                        translationY = (renderedLayer.centerY - 0.5f) * frameRect.height
                                        scaleX = activeLive?.zoomFactor ?: 1f
                                        scaleY = activeLive?.zoomFactor ?: 1f
                                        rotationZ = activeLive?.rotationDeltaDeg ?: 0f
                                    }
                                }
                        )
                    }

                    if (aboveImageBitmap != null) {
                        Image(
                            bitmap = aboveImageBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            if (isCropMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = cropOverlayAlpha }
                ) {
                    VideoCropOverlayBox(
                        imageRect = frameRect,
                        imageAspect = rotW.toFloat() / rotH.coerceAtLeast(1).toFloat(),
                        crop = crop,
                        onCommit = onCropCommit
                    )
                }
            } else {
                VideoOverlayInteractionLayer(
                    imageRect = frameRect,
                    canvasWidth = overlayCanvasWidth,
                    canvasHeight = overlayCanvasHeight,
                    overlays = overlays,
                    selectedOverlayId = selectedOverlayId,
                    preparedSelectedOrigin = preparedOverlays?.selectedLayerOrigin,
                    liveTransform = liveOverlayTransform,
                    stickerAssets = stickerAssets,
                    onSelectOverlay = onSelectOverlay,
                    onLiveTransformChange = onLiveOverlayTransformChange,
                    onTransformCommit = onOverlayTransformCommit,
                    onEmptyTap = onEmptyCanvasTap
                )
            }
        }
    }
}

@Composable
private fun VideoCropOverlayBox(
    imageRect: Rect,
    imageAspect: Float,
    crop: CropTransformState,
    onCommit: (CropTransformState) -> Unit
) {
    val latestRect by rememberUpdatedState(imageRect)
    val latestAspect by rememberUpdatedState(imageAspect)
    val latestCrop by rememberUpdatedState(crop)
    val latestOnCommit by rememberUpdatedState(onCommit)
    var activeHandle by remember { mutableStateOf(VideoCropDragHandle.NONE) }
    var localDragCrop by remember { mutableStateOf<CropTransformState?>(null) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val handleSlopPx = with(LocalDensity.current) { 34.dp.toPx() }

    val animCropL = remember { Animatable(crop.cropLeft) }
    val animCropT = remember { Animatable(crop.cropTop) }
    val animCropR = remember { Animatable(crop.cropRight) }
    val animCropB = remember { Animatable(crop.cropBottom) }

    LaunchedEffect(crop.cropLeft, crop.cropTop, crop.cropRight, crop.cropBottom, activeHandle) {
        if (activeHandle != VideoCropDragHandle.NONE) return@LaunchedEffect
        if (localDragCrop != null) {
            animCropL.snapTo(crop.cropLeft)
            animCropT.snapTo(crop.cropTop)
            animCropR.snapTo(crop.cropRight)
            animCropB.snapTo(crop.cropBottom)
            localDragCrop = null
        } else {
            val spec = spring<Float>(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 560f
            )
            launch { animCropL.animateTo(crop.cropLeft, spec) }
            launch { animCropT.animateTo(crop.cropTop, spec) }
            launch { animCropR.animateTo(crop.cropRight, spec) }
            launch { animCropB.animateTo(crop.cropBottom, spec) }
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val rect = latestRect
                    if (rect.width <= 1f || rect.height <= 1f) return@awaitEachGesture

                    val initialCrop = localDragCrop ?: latestCrop
                    val cropRectPx = Rect(
                        left = rect.left + initialCrop.cropLeft * rect.width,
                        top = rect.top + initialCrop.cropTop * rect.height,
                        right = rect.left + initialCrop.cropRight * rect.width,
                        bottom = rect.top + initialCrop.cropBottom * rect.height
                    )
                    val handle = hitTestVideoCropHandle(down.position, cropRectPx, handleSlopPx)
                    if (handle == VideoCropDragHandle.NONE) return@awaitEachGesture

                    activeHandle = handle
                    var workingCrop = initialCrop
                    var changed = false
                    val lockedNormRatio = resolveVideoLockedNormRatio(
                        preset = initialCrop.aspectPreset,
                        imageAspect = latestAspect
                    )

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            if (!change.pressed) break
                            val delta = change.position - change.previousPosition
                            if (delta != Offset.Zero) {
                                workingCrop = applyVideoCropDragDelta(
                                    crop = workingCrop,
                                    handle = handle,
                                    dxNorm = delta.x / rect.width,
                                    dyNorm = delta.y / rect.height,
                                    lockedNormRatio = lockedNormRatio
                                )
                                changed = true
                                localDragCrop = workingCrop
                                change.consume()
                            }
                        }
                    } finally {
                        activeHandle = VideoCropDragHandle.NONE
                        if (changed) {
                            latestOnCommit(workingCrop)
                        } else {
                            localDragCrop = null
                        }
                    }
                }
            }
    ) {
        val cL = localDragCrop?.cropLeft ?: animCropL.value
        val cT = localDragCrop?.cropTop ?: animCropT.value
        val cR = localDragCrop?.cropRight ?: animCropR.value
        val cB = localDragCrop?.cropBottom ?: animCropB.value
        val left = imageRect.left + cL * imageRect.width
        val top = imageRect.top + cT * imageRect.height
        val right = imageRect.left + cR * imageRect.width
        val bottom = imageRect.top + cB * imageRect.height
        val cropW = (right - left).coerceAtLeast(1f)
        val cropH = (bottom - top).coerceAtLeast(1f)

        val scrimColor = Color.Black.copy(alpha = 0.58f)
        if (top > imageRect.top) {
            drawRect(
                color = scrimColor,
                topLeft = Offset(imageRect.left, imageRect.top),
                size = Size(imageRect.width, top - imageRect.top)
            )
        }
        if (bottom < imageRect.bottom) {
            drawRect(
                color = scrimColor,
                topLeft = Offset(imageRect.left, bottom),
                size = Size(imageRect.width, imageRect.bottom - bottom)
            )
        }
        if (left > imageRect.left) {
            drawRect(
                color = scrimColor,
                topLeft = Offset(imageRect.left, top),
                size = Size(left - imageRect.left, cropH)
            )
        }
        if (right < imageRect.right) {
            drawRect(
                color = scrimColor,
                topLeft = Offset(right, top),
                size = Size(imageRect.right - right, cropH)
            )
        }

        val gridAlpha = if (activeHandle != VideoCropDragHandle.NONE) 0.65f else 0.35f
        val gridColor = Color.White.copy(alpha = gridAlpha)
        val gridStroke = 1.dp.toPx()
        for (i in 1..2) {
            val gx = left + cropW * (i / 3f)
            val gy = top + cropH * (i / 3f)
            drawLine(gridColor, Offset(gx, top), Offset(gx, bottom), strokeWidth = gridStroke)
            drawLine(gridColor, Offset(left, gy), Offset(right, gy), strokeWidth = gridStroke)
        }

        val frameColor = if (activeHandle != VideoCropDragHandle.NONE) primaryColor else Color.White
        drawRect(
            color = frameColor.copy(alpha = 0.92f),
            topLeft = Offset(left, top),
            size = Size(cropW, cropH),
            style = Stroke(width = 1.5.dp.toPx())
        )

        val arm = min(22.dp.toPx(), min(cropW, cropH) * 0.32f)
        val thick = 3.5.dp.toPx()
        val handleColor = if (activeHandle != VideoCropDragHandle.NONE) primaryColor else Color.White

        drawLine(handleColor, Offset(left, top), Offset(left + arm, top), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(left, top), Offset(left, top + arm), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(right, top), Offset(right - arm, top), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(right, top), Offset(right, top + arm), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(left, bottom), Offset(left + arm, bottom), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(left, bottom), Offset(left, bottom - arm), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(right, bottom), Offset(right - arm, bottom), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(right, bottom), Offset(right, bottom - arm), thick, StrokeCap.Round)

        val edgeBar = min(20.dp.toPx(), min(cropW, cropH) * 0.25f) * 0.5f
        val midX = (left + right) * 0.5f
        val midY = (top + bottom) * 0.5f
        drawLine(handleColor, Offset(midX - edgeBar, top), Offset(midX + edgeBar, top), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(midX - edgeBar, bottom), Offset(midX + edgeBar, bottom), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(left, midY - edgeBar), Offset(left, midY + edgeBar), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(right, midY - edgeBar), Offset(right, midY + edgeBar), thick, StrokeCap.Round)
    }
}

@Composable
private fun VideoOverlayInteractionLayer(
    imageRect: Rect,
    canvasWidth: Int,
    canvasHeight: Int,
    overlays: List<OverlayLayer>,
    selectedOverlayId: Long?,
    preparedSelectedOrigin: OverlayLayer?,
    liveTransform: VideoLiveOverlayTransform?,
    stickerAssets: Map<String, LoadedStickerAsset>,
    onSelectOverlay: (OverlayLayer?) -> Unit,
    onLiveTransformChange: (VideoLiveOverlayTransform?) -> Unit,
    onTransformCommit: (OverlayLayer) -> Unit,
    onEmptyTap: () -> Unit
) {
    val latestRect by rememberUpdatedState(imageRect)
    val latestCanvasW by rememberUpdatedState(canvasWidth)
    val latestCanvasH by rememberUpdatedState(canvasHeight)
    val latestOverlays by rememberUpdatedState(overlays)
    val latestSelectedId by rememberUpdatedState(selectedOverlayId)
    val latestPreparedOrigin by rememberUpdatedState(preparedSelectedOrigin)
    val latestAssets by rememberUpdatedState(stickerAssets)
    val latestOnSelect by rememberUpdatedState(onSelectOverlay)
    val latestOnLiveChange by rememberUpdatedState(onLiveTransformChange)
    val latestOnCommit by rememberUpdatedState(onTransformCommit)
    val latestOnEmptyTap by rememberUpdatedState(onEmptyTap)

    val touchPadPx = with(LocalDensity.current) { 22.dp.toPx() }
    val selectionAccent = MaterialTheme.colorScheme.primary

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val rect = latestRect
                    if (rect.width <= 1f || rect.height <= 1f) return@awaitEachGesture

                    val hit = if (latestOverlays.isNotEmpty()) {
                        hitTestVideoOverlays(
                            pointPx = down.position,
                            imageRect = rect,
                            canvasW = latestCanvasW,
                            canvasH = latestCanvasH,
                            overlays = latestOverlays,
                            stickerAssets = latestAssets,
                            touchPadPx = touchPadPx
                        )
                    } else {
                        null
                    }

                    var activeLayer: OverlayLayer? = hit ?: latestOverlays.firstOrNull {
                        it.id == latestSelectedId
                    }
                    if (hit != null && hit.id != latestSelectedId) {
                        latestOnSelect(hit)
                    }

                    val gpuOrigin = if (activeLayer != null &&
                        latestPreparedOrigin?.id == activeLayer.id
                    ) {
                        latestPreparedOrigin
                    } else {
                        activeLayer
                    }

                    val downPos = down.position
                    var movedTotal = 0f
                    var transformed = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        val target = activeLayer ?: continue
                        val pan = event.calculatePan()
                        val zoom = if (pressed.size >= 2) event.calculateZoom() else 1f
                        val rot = if (pressed.size >= 2) event.calculateRotation() else 0f

                        if (pan != Offset.Zero || zoom != 1f || rot != 0f) {
                            movedTotal += hypot(pan.x.toDouble(), pan.y.toDouble()).toFloat()
                            val canDrag = hit != null || pressed.size >= 2 ||
                                (activeLayer.id == latestSelectedId && movedTotal > 8f)
                            if (canDrag) {
                                val updated = transformVideoOverlayLayer(
                                    layer = target,
                                    dxNorm = pan.x / rect.width,
                                    dyNorm = pan.y / rect.height,
                                    zoomFactor = zoom,
                                    rotationDeltaDeg = rot
                                )
                                activeLayer = updated
                                transformed = true
                                val origin = latestPreparedOrigin?.takeIf { it.id == updated.id }
                                    ?: gpuOrigin
                                    ?: target
                                latestOnLiveChange(
                                    computeVideoLiveTransform(
                                        origin = origin,
                                        target = updated,
                                        awaitingCommitBake = false
                                    )
                                )
                                event.changes.forEach {
                                    if (it.positionChanged()) it.consume()
                                }
                            }
                        }
                    }

                    if (transformed && activeLayer != null) {
                        val origin = latestPreparedOrigin?.takeIf { it.id == activeLayer.id }
                            ?: gpuOrigin
                            ?: activeLayer
                        latestOnLiveChange(
                            computeVideoLiveTransform(
                                origin = origin,
                                target = activeLayer,
                                awaitingCommitBake = true
                            )
                        )
                        latestOnCommit(activeLayer)
                    } else if (hit == null && movedTotal < 10f && rect.contains(downPos)) {
                        if (latestSelectedId != null) {
                            latestOnSelect(null)
                        } else {
                            latestOnEmptyTap()
                        }
                    }
                }
            }
    ) {
        val baseSelected = overlays.firstOrNull { it.id == selectedOverlayId } ?: return@Canvas
        val selected = if (liveTransform != null && liveTransform.layerId == baseSelected.id) {
            liveTransform.currentLayer
        } else {
            baseSelected
        }
        val (boxW, boxH) = estimateVideoOverlayScreenSizePx(
            layer = selected,
            imageRect = imageRect,
            canvasW = canvasWidth,
            canvasH = canvasHeight,
            stickerAssets = stickerAssets
        )
        val cx = imageRect.left + selected.centerX * imageRect.width
        val cy = imageRect.top + selected.centerY * imageRect.height
        val pad = 8.dp.toPx()
        val rectW = boxW + pad * 2f
        val rectH = boxH + pad * 2f
        val topLeft = Offset(cx - rectW * 0.5f, cy - rectH * 0.5f)
        val cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        val dotRadius = 4.5.dp.toPx()

        rotate(degrees = selected.rotationDeg, pivot = Offset(cx, cy)) {
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.45f),
                topLeft = topLeft,
                size = Size(rectW, rectH),
                cornerRadius = cornerRadius,
                style = Stroke(width = 3.2.dp.toPx())
            )
            drawRoundRect(
                color = selectionAccent,
                topLeft = topLeft,
                size = Size(rectW, rectH),
                cornerRadius = cornerRadius,
                style = Stroke(width = 1.8.dp.toPx())
            )
            val corners = listOf(
                Offset(topLeft.x, topLeft.y),
                Offset(topLeft.x + rectW, topLeft.y),
                Offset(topLeft.x, topLeft.y + rectH),
                Offset(topLeft.x + rectW, topLeft.y + rectH)
            )
            for (pt in corners) {
                drawCircle(color = selectionAccent, radius = dotRadius, center = pt)
                drawCircle(color = Color.White, radius = dotRadius * 0.52f, center = pt)
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Helpers (ColorMatrix Conversion, Crop Geometry & Overlay Transforms)
// -----------------------------------------------------------------------------

private fun mat4x4ColumnMajorToAndroidColorMatrix(m: FloatArray): ColorMatrix {
    return ColorMatrix(
        floatArrayOf(
            m[0], m[4], m[8], 0f, m[12] * 255f,
            m[1], m[5], m[9], 0f, m[13] * 255f,
            m[2], m[6], m[10], 0f, m[14] * 255f,
            0f, 0f, 0f, 1f, 0f
        )
    )
}

private fun VideoEditState.withColorAdjust(param: AdjustParam, value: Float): VideoEditState =
    when (param) {
        AdjustParam.BRIGHTNESS -> copy(brightness = value.coerceIn(-1f, 1f))
        AdjustParam.CONTRAST -> copy(contrast = value.coerceIn(-1f, 1f))
        AdjustParam.SATURATION -> copy(saturation = value.coerceIn(-1f, 1f))
        else -> this
    }

private fun computeVideoFitRect(
    containerW: Float,
    containerH: Float,
    contentW: Int,
    contentH: Int,
    insetPx: Float
): Rect {
    if (containerW <= 1f || containerH <= 1f || contentW <= 0 || contentH <= 0) {
        return Rect.Zero
    }
    val availW = (containerW - insetPx * 2f).coerceAtLeast(1f)
    val availH = (containerH - insetPx * 2f).coerceAtLeast(1f)
    val scale = min(availW / contentW.toFloat(), availH / contentH.toFloat())
    val drawW = contentW * scale
    val drawH = contentH * scale
    val left = (containerW - drawW) * 0.5f
    val top = (containerH - drawH) * 0.5f
    return Rect(left, top, left + drawW, top + drawH)
}

private fun resolveVideoLockedNormRatio(preset: CropAspectPreset, imageAspect: Float): Float? {
    val safeImgAspect = imageAspect.coerceIn(0.05f, 20f)
    return when (preset) {
        CropAspectPreset.FREE -> null
        CropAspectPreset.ORIGINAL -> 1f
        else -> preset.ratio?.let { targetPixelRatio -> targetPixelRatio / safeImgAspect }
    }
}

private fun applyVideoAspectPresetToCrop(
    crop: CropTransformState,
    preset: CropAspectPreset,
    imageAspect: Float
): CropTransformState {
    val normRatio = resolveVideoLockedNormRatio(preset, imageAspect)
        ?: return crop.copy(aspectPreset = preset)

    val centerX = (crop.cropLeft + crop.cropRight) * 0.5f
    val centerY = (crop.cropTop + crop.cropBottom) * 0.5f

    var newW: Float
    var newH: Float
    if (normRatio >= 1f) {
        newW = 1f
        newH = (1f / normRatio).coerceIn(VIDEO_MIN_CROP_NORM, 1f)
        newW = (newH * normRatio).coerceIn(VIDEO_MIN_CROP_NORM, 1f)
    } else {
        newH = 1f
        newW = normRatio.coerceIn(VIDEO_MIN_CROP_NORM, 1f)
        newH = (newW / normRatio).coerceIn(VIDEO_MIN_CROP_NORM, 1f)
    }

    val left = (centerX - newW * 0.5f).coerceIn(0f, 1f - newW)
    val top = (centerY - newH * 0.5f).coerceIn(0f, 1f - newH)

    return crop.copy(
        cropLeft = left,
        cropTop = top,
        cropRight = (left + newW).coerceIn(VIDEO_MIN_CROP_NORM, 1f),
        cropBottom = (top + newH).coerceIn(VIDEO_MIN_CROP_NORM, 1f),
        aspectPreset = preset
    )
}

private fun hitTestVideoCropHandle(pos: Offset, cropRect: Rect, slopPx: Float): VideoCropDragHandle {
    fun near(a: Offset, b: Offset): Boolean =
        abs(a.x - b.x) <= slopPx && abs(a.y - b.y) <= slopPx

    if (near(pos, Offset(cropRect.left, cropRect.top))) return VideoCropDragHandle.TOP_LEFT
    if (near(pos, Offset(cropRect.right, cropRect.top))) return VideoCropDragHandle.TOP_RIGHT
    if (near(pos, Offset(cropRect.left, cropRect.bottom))) return VideoCropDragHandle.BOTTOM_LEFT
    if (near(pos, Offset(cropRect.right, cropRect.bottom))) return VideoCropDragHandle.BOTTOM_RIGHT

    if (abs(pos.x - cropRect.left) <= slopPx && pos.y in (cropRect.top - slopPx)..(cropRect.bottom + slopPx)) {
        return VideoCropDragHandle.LEFT
    }
    if (abs(pos.x - cropRect.right) <= slopPx && pos.y in (cropRect.top - slopPx)..(cropRect.bottom + slopPx)) {
        return VideoCropDragHandle.RIGHT
    }
    if (abs(pos.y - cropRect.top) <= slopPx && pos.x in (cropRect.left - slopPx)..(cropRect.right + slopPx)) {
        return VideoCropDragHandle.TOP
    }
    if (abs(pos.y - cropRect.bottom) <= slopPx && pos.x in (cropRect.left - slopPx)..(cropRect.right + slopPx)) {
        return VideoCropDragHandle.BOTTOM
    }
    if (cropRect.contains(pos)) return VideoCropDragHandle.MOVE
    return VideoCropDragHandle.NONE
}

private fun applyVideoCropDragDelta(
    crop: CropTransformState,
    handle: VideoCropDragHandle,
    dxNorm: Float,
    dyNorm: Float,
    lockedNormRatio: Float?
): CropTransformState {
    var l = crop.cropLeft
    var t = crop.cropTop
    var r = crop.cropRight
    var b = crop.cropBottom

    if (handle == VideoCropDragHandle.MOVE) {
        val w = r - l
        val h = b - t
        val nextL = (l + dxNorm).coerceIn(0f, (1f - w).coerceAtLeast(0f))
        val nextT = (t + dyNorm).coerceIn(0f, (1f - h).coerceAtLeast(0f))
        return crop.copy(
            cropLeft = nextL,
            cropTop = nextT,
            cropRight = nextL + w,
            cropBottom = nextT + h
        )
    }

    if (lockedNormRatio == null) {
        when (handle) {
            VideoCropDragHandle.LEFT -> l = (l + dxNorm).coerceIn(0f, r - VIDEO_MIN_CROP_NORM)
            VideoCropDragHandle.RIGHT -> r = (r + dxNorm).coerceIn(l + VIDEO_MIN_CROP_NORM, 1f)
            VideoCropDragHandle.TOP -> t = (t + dyNorm).coerceIn(0f, b - VIDEO_MIN_CROP_NORM)
            VideoCropDragHandle.BOTTOM -> b = (b + dyNorm).coerceIn(t + VIDEO_MIN_CROP_NORM, 1f)
            VideoCropDragHandle.TOP_LEFT -> {
                l = (l + dxNorm).coerceIn(0f, r - VIDEO_MIN_CROP_NORM)
                t = (t + dyNorm).coerceIn(0f, b - VIDEO_MIN_CROP_NORM)
            }
            VideoCropDragHandle.TOP_RIGHT -> {
                r = (r + dxNorm).coerceIn(l + VIDEO_MIN_CROP_NORM, 1f)
                t = (t + dyNorm).coerceIn(0f, b - VIDEO_MIN_CROP_NORM)
            }
            VideoCropDragHandle.BOTTOM_LEFT -> {
                l = (l + dxNorm).coerceIn(0f, r - VIDEO_MIN_CROP_NORM)
                b = (b + dyNorm).coerceIn(t + VIDEO_MIN_CROP_NORM, 1f)
            }
            VideoCropDragHandle.BOTTOM_RIGHT -> {
                r = (r + dxNorm).coerceIn(l + VIDEO_MIN_CROP_NORM, 1f)
                b = (b + dyNorm).coerceIn(t + VIDEO_MIN_CROP_NORM, 1f)
            }
            else -> Unit
        }
        return crop.copy(cropLeft = l, cropTop = t, cropRight = r, cropBottom = b)
    }

    val minW = max(VIDEO_MIN_CROP_NORM, VIDEO_MIN_CROP_NORM * lockedNormRatio)
    val minH = max(VIDEO_MIN_CROP_NORM, VIDEO_MIN_CROP_NORM / lockedNormRatio)

    when (handle) {
        VideoCropDragHandle.TOP_LEFT -> {
            val anchorR = r
            val anchorB = b
            val maxW = min(anchorR, anchorB * lockedNormRatio)
            val desiredW = (anchorR - (l + dxNorm)).coerceIn(minW, maxW.coerceAtLeast(minW))
            val desiredH = (desiredW / lockedNormRatio).coerceAtLeast(minH)
            l = (anchorR - desiredW).coerceIn(0f, anchorR - VIDEO_MIN_CROP_NORM)
            t = (anchorB - desiredH).coerceIn(0f, anchorB - VIDEO_MIN_CROP_NORM)
        }

        VideoCropDragHandle.TOP_RIGHT -> {
            val anchorL = l
            val anchorB = b
            val maxW = min(1f - anchorL, anchorB * lockedNormRatio)
            val desiredW = ((r + dxNorm) - anchorL).coerceIn(minW, maxW.coerceAtLeast(minW))
            val desiredH = (desiredW / lockedNormRatio).coerceAtLeast(minH)
            r = (anchorL + desiredW).coerceIn(anchorL + VIDEO_MIN_CROP_NORM, 1f)
            t = (anchorB - desiredH).coerceIn(0f, anchorB - VIDEO_MIN_CROP_NORM)
        }

        VideoCropDragHandle.BOTTOM_LEFT -> {
            val anchorR = r
            val anchorT = t
            val maxW = min(anchorR, (1f - anchorT) * lockedNormRatio)
            val desiredW = (anchorR - (l + dxNorm)).coerceIn(minW, maxW.coerceAtLeast(minW))
            val desiredH = (desiredW / lockedNormRatio).coerceAtLeast(minH)
            l = (anchorR - desiredW).coerceIn(0f, anchorR - VIDEO_MIN_CROP_NORM)
            b = (anchorT + desiredH).coerceIn(anchorT + VIDEO_MIN_CROP_NORM, 1f)
        }

        VideoCropDragHandle.BOTTOM_RIGHT -> {
            val anchorL = l
            val anchorT = t
            val maxW = min(1f - anchorL, (1f - anchorT) * lockedNormRatio)
            val desiredW = ((r + dxNorm) - anchorL).coerceIn(minW, maxW.coerceAtLeast(minW))
            val desiredH = (desiredW / lockedNormRatio).coerceAtLeast(minH)
            r = (anchorL + desiredW).coerceIn(anchorL + VIDEO_MIN_CROP_NORM, 1f)
            b = (anchorT + desiredH).coerceIn(anchorT + VIDEO_MIN_CROP_NORM, 1f)
        }

        VideoCropDragHandle.LEFT, VideoCropDragHandle.RIGHT -> {
            val cy = (t + b) * 0.5f
            val maxHalfH = min(cy, 1f - cy)
            val maxWFromH = maxHalfH * 2f * lockedNormRatio
            if (handle == VideoCropDragHandle.LEFT) {
                val maxW = min(r, maxWFromH)
                val w = (r - (l + dxNorm)).coerceIn(minW, maxW.coerceAtLeast(minW))
                val h = w / lockedNormRatio
                l = (r - w).coerceIn(0f, r - VIDEO_MIN_CROP_NORM)
                t = (cy - h * 0.5f).coerceIn(0f, 1f - h)
                b = (t + h).coerceIn(t + VIDEO_MIN_CROP_NORM, 1f)
            } else {
                val maxW = min(1f - l, maxWFromH)
                val w = ((r + dxNorm) - l).coerceIn(minW, maxW.coerceAtLeast(minW))
                val h = w / lockedNormRatio
                r = (l + w).coerceIn(l + VIDEO_MIN_CROP_NORM, 1f)
                t = (cy - h * 0.5f).coerceIn(0f, 1f - h)
                b = (t + h).coerceIn(t + VIDEO_MIN_CROP_NORM, 1f)
            }
        }

        VideoCropDragHandle.TOP, VideoCropDragHandle.BOTTOM -> {
            val cx = (l + r) * 0.5f
            val maxHalfW = min(cx, 1f - cx)
            val maxHFromW = (maxHalfW * 2f) / lockedNormRatio
            if (handle == VideoCropDragHandle.TOP) {
                val maxH = min(b, maxHFromW)
                val h = (b - (t + dyNorm)).coerceIn(minH, maxH.coerceAtLeast(minH))
                val w = h * lockedNormRatio
                t = (b - h).coerceIn(0f, b - VIDEO_MIN_CROP_NORM)
                l = (cx - w * 0.5f).coerceIn(0f, 1f - w)
                r = (l + w).coerceIn(l + VIDEO_MIN_CROP_NORM, 1f)
            } else {
                val maxH = min(1f - t, maxHFromW)
                val h = ((b + dyNorm) - t).coerceIn(minH, maxH.coerceAtLeast(minH))
                val w = h * lockedNormRatio
                b = (t + h).coerceIn(t + VIDEO_MIN_CROP_NORM, 1f)
                l = (cx - w * 0.5f).coerceIn(0f, 1f - w)
                r = (l + w).coerceIn(l + VIDEO_MIN_CROP_NORM, 1f)
            }
        }

        else -> Unit
    }

    return crop.copy(cropLeft = l, cropTop = t, cropRight = r, cropBottom = b)
}

private fun estimateVideoOverlayScreenSizePx(
    layer: OverlayLayer,
    imageRect: Rect,
    canvasW: Int,
    canvasH: Int,
    stickerAssets: Map<String, LoadedStickerAsset>
): Pair<Float, Float> {
    val safeW = canvasW.coerceAtLeast(1)
    val safeH = canvasH.coerceAtLeast(1)
    val scaleX = imageRect.width / safeW.toFloat()
    val scaleY = imageRect.height / safeH.toFloat()

    return when (layer) {
        is StickerLayer -> {
            val asset = stickerAssets[layer.sourceUriString]
            val (pxW, pxH) = PhotoEditRenderer.computeStickerBoundsPx(
                layer = layer,
                canvasWidth = safeW,
                canvasHeight = safeH,
                aspectRatioOverride = asset?.aspectRatio
            )
            (pxW * scaleX) to (pxH * scaleY)
        }

        is ShapeLayer -> {
            (layer.widthNorm * imageRect.width).coerceAtLeast(24f) to
                (layer.heightNorm * imageRect.height).coerceAtLeast(24f)
        }

        is TextLayer -> {
            val minDrawDim = min(imageRect.width, imageRect.height)
            val textSizePx = (minDrawDim * 0.065f * layer.scale.coerceIn(0.25f, 5f))
                .coerceIn(10f, minDrawDim * 0.45f)
            val lines = layer.text.split('\n')
            val maxChars = lines.maxOfOrNull { it.length }?.coerceAtLeast(1) ?: 1
            val rawW = min(imageRect.width * 0.88f, maxChars * textSizePx * 0.62f + textSizePx * 1.1f)
            val rawH = lines.size * textSizePx * 1.28f + textSizePx * 0.65f
            rawW.coerceAtLeast(48f) to rawH.coerceAtLeast(32f)
        }
    }
}

private fun hitTestVideoOverlays(
    pointPx: Offset,
    imageRect: Rect,
    canvasW: Int,
    canvasH: Int,
    overlays: List<OverlayLayer>,
    stickerAssets: Map<String, LoadedStickerAsset>,
    touchPadPx: Float
): OverlayLayer? {
    for (layer in overlays.asReversed()) {
        val cx = imageRect.left + layer.centerX * imageRect.width
        val cy = imageRect.top + layer.centerY * imageRect.height
        val (w, h) = estimateVideoOverlayScreenSizePx(layer, imageRect, canvasW, canvasH, stickerAssets)
        val dx = pointPx.x - cx
        val dy = pointPx.y - cy
        val rad = (-layer.rotationDeg * PI / 180.0)
        val localX = (dx * cos(rad) - dy * sin(rad)).toFloat()
        val localY = (dx * sin(rad) + dy * cos(rad)).toFloat()
        if (abs(localX) <= w * 0.5f + touchPadPx && abs(localY) <= h * 0.5f + touchPadPx) {
            return layer
        }
    }
    return null
}

private fun transformVideoOverlayLayer(
    layer: OverlayLayer,
    dxNorm: Float,
    dyNorm: Float,
    zoomFactor: Float,
    rotationDeltaDeg: Float
): OverlayLayer {
    val nextX = (layer.centerX + dxNorm).coerceIn(-0.75f, 1.75f)
    val nextY = (layer.centerY + dyNorm).coerceIn(-0.75f, 1.75f)
    val nextRot = normalizeVideoAngleDeg(layer.rotationDeg + rotationDeltaDeg)

    return when (layer) {
        is TextLayer -> layer.copy(
            centerX = nextX,
            centerY = nextY,
            scale = (layer.scale * zoomFactor).coerceIn(0.35f, 4.0f),
            rotationDeg = nextRot
        )

        is StickerLayer -> layer.copy(
            centerX = nextX,
            centerY = nextY,
            scale = (layer.scale * zoomFactor).coerceIn(0.08f, 1.8f),
            rotationDeg = nextRot
        )

        is ShapeLayer -> layer.copy(
            centerX = nextX,
            centerY = nextY,
            widthNorm = (layer.widthNorm * zoomFactor).coerceIn(0.05f, 1.2f),
            heightNorm = (layer.heightNorm * zoomFactor).coerceIn(0.04f, 1.2f),
            rotationDeg = nextRot
        )
    }
}

private fun buildPreparedVideoOverlays(req: VideoOverlayRenderRequest): PreparedVideoOverlays? {
    val overlays = req.overlays
    if (overlays.isEmpty()) return null

    val renderW: Int
    val renderH: Int
    if (req.fastProxy && max(req.width, req.height) > VIDEO_OVERLAY_PROXY_DIM) {
        val s = VIDEO_OVERLAY_PROXY_DIM.toFloat() / max(req.width, req.height).toFloat()
        renderW = (req.width * s).roundToInt().coerceAtLeast(1)
        renderH = (req.height * s).roundToInt().coerceAtLeast(1)
    } else {
        renderW = req.width.coerceAtLeast(1)
        renderH = req.height.coerceAtLeast(1)
    }

    val selectedIdx = if (req.selectedOverlayId != null) {
        overlays.indexOfFirst { it.id == req.selectedOverlayId }
    } else {
        -1
    }

    if (selectedIdx < 0) {
        val combined = PhotoEditRenderer.renderOverlaysTransparent(
            width = renderW,
            height = renderH,
            overlays = overlays,
            stickerAssets = req.assets,
            frameTimeMs = req.frameTimeMs
        )
        return PreparedVideoOverlays(
            belowBitmap = combined,
            selectedLayerId = null,
            selectedLayerOrigin = null,
            selectedBitmap = null,
            aboveBitmap = null
        )
    }

    val belowList = overlays.subList(0, selectedIdx)
    val selectedLayer = overlays[selectedIdx]
    val aboveList = overlays.subList(selectedIdx + 1, overlays.size)

    val belowBitmap = if (belowList.isEmpty()) {
        null
    } else {
        PhotoEditRenderer.renderOverlaysTransparent(
            width = renderW,
            height = renderH,
            overlays = belowList,
            stickerAssets = req.assets,
            frameTimeMs = req.frameTimeMs
        )
    }
    val centeredSelected = selectedLayer.centeredAtVideoMid()
    val selectedBitmap = PhotoEditRenderer.renderOverlaysTransparent(
        width = renderW,
        height = renderH,
        overlays = listOf(centeredSelected),
        stickerAssets = req.assets,
        frameTimeMs = req.frameTimeMs
    )
    val aboveBitmap = if (aboveList.isEmpty()) {
        null
    } else {
        PhotoEditRenderer.renderOverlaysTransparent(
            width = renderW,
            height = renderH,
            overlays = aboveList,
            stickerAssets = req.assets,
            frameTimeMs = req.frameTimeMs
        )
    }
    return PreparedVideoOverlays(
        belowBitmap = belowBitmap,
        selectedLayerId = selectedLayer.id,
        selectedLayerOrigin = selectedLayer,
        selectedBitmap = selectedBitmap,
        aboveBitmap = aboveBitmap
    )
}

private fun canPreviewVideoOverlayViaGpu(origin: OverlayLayer, target: OverlayLayer): Boolean {
    if (origin.id != target.id) return false
    return when {
        origin is TextLayer && target is TextLayer ->
            origin.text == target.text &&
                origin.colorArgb == target.colorArgb &&
                origin.backgroundStyle == target.backgroundStyle &&
                origin.bold == target.bold &&
                origin.opacity == target.opacity &&
                origin.shadow == target.shadow

        origin is StickerLayer && target is StickerLayer ->
            origin.sourceUriString == target.sourceUriString &&
                origin.isAnimatedGif == target.isAnimatedGif &&
                origin.aspectRatio == target.aspectRatio &&
                origin.flipHorizontal == target.flipHorizontal &&
                origin.opacity == target.opacity &&
                origin.shadow == target.shadow

        else -> false
    }
}

private fun computeVideoLiveTransform(
    origin: OverlayLayer,
    target: OverlayLayer,
    awaitingCommitBake: Boolean
): VideoLiveOverlayTransform {
    val zoom = when {
        origin is TextLayer && target is TextLayer ->
            (target.scale / origin.scale.coerceAtLeast(1e-4f)).coerceIn(0.1f, 8f)
        origin is StickerLayer && target is StickerLayer ->
            (target.scale / origin.scale.coerceAtLeast(1e-4f)).coerceIn(0.1f, 8f)
        else -> 1f
    }
    return VideoLiveOverlayTransform(
        layerId = target.id,
        originLayer = origin,
        currentLayer = target,
        zoomFactor = zoom,
        rotationDeltaDeg = normalizeVideoAngleDeg(target.rotationDeg - origin.rotationDeg),
        awaitingCommitBake = awaitingCommitBake
    )
}

private fun OverlayLayer.centeredAtVideoMid(): OverlayLayer = when (this) {
    is TextLayer -> copy(centerX = 0.5f, centerY = 0.5f)
    is StickerLayer -> copy(centerX = 0.5f, centerY = 0.5f)
    is ShapeLayer -> copy(centerX = 0.5f, centerY = 0.5f)
}

private fun normalizeVideoAngleDeg(angle: Float): Float {
    var a = angle % 360f
    if (a > 180f) a -= 360f
    if (a < -180f) a += 360f
    return a
}

private fun scaleDownVideoThumb(source: Bitmap, maxDimension: Int): Bitmap {
    val longest = max(source.width, source.height)
    if (longest <= maxDimension) return source.copy(Bitmap.Config.ARGB_8888, false)
    val scale = maxDimension.toFloat() / longest.toFloat()
    val w = (source.width * scale).roundToInt().coerceAtLeast(1)
    val h = (source.height * scale).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(source, w, h, true)
}

private tailrec fun Context.findVideoEditorActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findVideoEditorActivity()
    else -> null
}
