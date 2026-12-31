@file:OptIn(UnstableApi::class)

package app.flameproject.gallery.ui.screens.viewer

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SubtitlesOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import app.flameproject.gallery.R
import app.flameproject.gallery.data.local.VideoBookmark
import app.flameproject.gallery.data.local.VideoPlaybackState
import app.flameproject.gallery.data.media.MediaItem
import app.flameproject.gallery.ui.GalleryFormatters
import app.flameproject.gallery.ui.components.LocalMediaRefreshVersion
import app.flameproject.gallery.ui.components.horizontalFadingEdge
import app.flameproject.gallery.ui.motion.AppMotion
import app.flameproject.gallery.ui.motion.bounceClickable
import app.flameproject.gallery.ui.motion.reducedMotionEnabled
import app.flameproject.gallery.ui.theme.AppShapes
import app.flameproject.gallery.ui.theme.animatedUniformShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private typealias ExoMediaItem = androidx.media3.common.MediaItem

private enum class VideoPlayerSheet {
    NONE,
    SPEED,
    AUDIO,
    SUBTITLES,
    BOOKMARKS
}

private sealed interface PlayerHudEvent {
    data object SeekBackward : PlayerHudEvent
    data object SeekForward : PlayerHudEvent
    data class Brightness(val percent: Int) : PlayerHudEvent
    data class Volume(val percent: Int) : PlayerHudEvent
    data class AspectMode(val resizeMode: Int) : PlayerHudEvent
}

private data class BookmarkEditorState(
    val editingBookmarkId: Long?,
    val positionMs: Long,
    val initialNote: String
)

private val SPEED_OPTIONS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 2.5f, 3.0f, 4.0f, 5.0f, 6.0f, 8.0f)
private val RESIZE_MODES = listOf(
    AspectRatioFrameLayout.RESIZE_MODE_FIT,
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
    AspectRatioFrameLayout.RESIZE_MODE_FILL
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerView(
    item: MediaItem,
    isActivePage: Boolean,
    initialSeekPositionMs: Long?,
    savedPlaybackState: VideoPlaybackState?,
    bookmarks: List<VideoBookmark>,
    longPressSpeed: Float,
    subtitleScale: Float,
    controlsVisible: Boolean,
    onControlsVisibilityChange: (Boolean) -> Unit,
    onScreenLockChange: (Boolean) -> Unit,
    onSavePlaybackState: (
        positionMs: Long,
        externalSubtitleUri: String,
        externalSubtitleName: String,
        subtitleEnabled: Boolean
    ) -> Unit,
    onSubtitleScaleChange: (Float) -> Unit,
    onAddBookmark: (positionMs: Long, note: String) -> Unit,
    onUpdateBookmark: (bookmarkId: Long, note: String) -> Unit,
    onDeleteBookmark: (bookmarkId: Long) -> Unit,
    onAnalyzeVideoFrame: (positionMs: Long) -> Unit,
    onEditVideo: () -> Unit = {},
    modifier: Modifier = Modifier,
    bottomActionRow: (@Composable (isLandscape: Boolean, onEditVideoClick: () -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val configuration = LocalConfiguration.current
    val activity = remember(view, context) { view.context.findHostingActivity() ?: context.findHostingActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    var isPlaying by remember(item.id) { mutableStateOf(false) }
    var isUserPlayingIntent by remember(item.id) { mutableStateOf(false) }
    var playbackState by remember(item.id) { mutableIntStateOf(Player.STATE_IDLE) }
    var currentPositionMs by remember(item.id) { mutableLongStateOf(0L) }
    var bufferedPositionMs by remember(item.id) { mutableLongStateOf(0L) }
    var durationMs by remember(item.id) { mutableLongStateOf(item.durationMs.coerceAtLeast(0L)) }
    var isScrubbing by remember(item.id) { mutableStateOf(false) }
    var scrubPositionMs by remember(item.id) { mutableLongStateOf(0L) }

    var playbackSpeed by remember(item.id) { mutableFloatStateOf(1.0f) }
    var isLongPressBoosting by remember(item.id) { mutableStateOf(false) }
    var decoderForcedKeyframeMode by remember(item.id) { mutableStateOf(false) }
    var videoFormatFps by remember(item.id) { mutableFloatStateOf(30f) }
    var videoFormatPixels by remember(item.id) { mutableIntStateOf(1920 * 1080) }
    var isLooping by remember(item.id) { mutableStateOf(false) }
    var resizeModeIndex by remember(item.id) { mutableIntStateOf(0) }
    var isScreenLocked by remember(item.id) { mutableStateOf(false) }
    var unlockButtonVisible by remember(item.id) { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val rewindKick = remember { Animatable(0f) }
    val forwardKick = remember { Animatable(0f) }

    var externalSubUri by remember(item.id) { mutableStateOf("") }
    var externalSubName by remember(item.id) { mutableStateOf("") }
    var subtitleEnabled by remember(item.id) { mutableStateOf(true) }
    var currentTracks by remember(item.id) { mutableStateOf(Tracks.EMPTY) }

    var hasAppliedInitialSeek by remember(item.id) { mutableStateOf(false) }
    var hasAppliedSavedSubtitle by remember(item.id) { mutableStateOf(false) }
    var wasActivePage by remember(item.id) { mutableStateOf(false) }

    var activeSheet by remember(item.id) { mutableStateOf(VideoPlayerSheet.NONE) }
    var bookmarkEditor by remember(item.id) { mutableStateOf<BookmarkEditorState?>(null) }
    var interactionNonce by remember(item.id) { mutableIntStateOf(0) }

    var hudEvent by remember(item.id) { mutableStateOf<PlayerHudEvent?>(null) }
    var hudNonce by remember(item.id) { mutableIntStateOf(0) }
    var isVerticalDragging by remember(item.id) { mutableStateOf(false) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    var brightnessModified by remember { mutableStateOf(false) }
    var orientationModified by remember { mutableStateOf(false) }

    val exoPlayer = remember(item.id) {
        val renderersFactory = DefaultRenderersFactory(context.applicationContext)
            .forceEnableMediaCodecAsynchronousQueueing()
            .setEnableDecoderFallback(true)
            .setEnableAudioTrackPlaybackParams(false)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 60_000, 250, 500)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()
        ExoPlayer.Builder(context.applicationContext, renderersFactory)
            .setLoadControl(loadControl)
            .build()
            .apply {
                setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF)
                setSeekParameters(SeekParameters.CLOSEST_SYNC)
                setMediaItem(buildExoMediaItem(context, item.uri, "", ""))
                prepare()
            }
    }

    val effectiveSpeed = if (isLongPressBoosting) longPressSpeed else playbackSpeed
    val continuousFpsCeiling = if (videoFormatPixels > 2_500_000) 75f else 100f
    val needsKeyframeFastForward = effectiveSpeed > 3.01f ||
        (effectiveSpeed >= 2.5f && (videoFormatFps * effectiveSpeed > continuousFpsCeiling || decoderForcedKeyframeMode))
    val isKeyframeFastForwarding = isActivePage &&
        isUserPlayingIntent &&
        !isScrubbing &&
        needsKeyframeFastForward &&
        playbackState != Player.STATE_ENDED
    val effectivelyPlaying = isPlaying || isKeyframeFastForwarding

    val latestSavePlaybackState by rememberUpdatedState(onSavePlaybackState)
    val latestExternalSubUri by rememberUpdatedState(externalSubUri)
    val latestExternalSubName by rememberUpdatedState(externalSubName)
    val latestSubtitleEnabled by rememberUpdatedState(subtitleEnabled)
    val latestControlsVisible by rememberUpdatedState(controlsVisible)
    val latestOnControlsChange by rememberUpdatedState(onControlsVisibilityChange)
    val latestLongPressSpeed by rememberUpdatedState(longPressSpeed)
    val latestBaseSpeed by rememberUpdatedState(playbackSpeed)
    val latestScreenLocked by rememberUpdatedState(isScreenLocked)
    val latestDurationMs by rememberUpdatedState(durationMs)
    val latestEffectivelyPlaying by rememberUpdatedState(effectivelyPlaying)
    val latestIsLooping by rememberUpdatedState(isLooping)
    val latestCurrentPositionMs by rememberUpdatedState(currentPositionMs)
    val latestKeyframeForwarding by rememberUpdatedState(isKeyframeFastForwarding)

    fun togglePlayPause() {
        interactionNonce++
        if (effectivelyPlaying) {
            isUserPlayingIntent = false
            isLongPressBoosting = false
            exoPlayer.pause()
        } else {
            val endReached = exoPlayer.playbackState == Player.STATE_ENDED ||
                (durationMs > 0L && currentPositionMs >= durationMs - 200L)
            if (endReached) {
                exoPlayer.seekTo(0L)
                currentPositionMs = 0L
            }
            isUserPlayingIntent = true
            if (!needsKeyframeFastForward) {
                exoPlayer.setPlaybackSpeed(effectiveSpeed)
                exoPlayer.play()
            }
        }
    }

    fun seekByDelta(deltaMs: Long) {
        val basePos = if (isKeyframeFastForwarding) currentPositionMs else exoPlayer.currentPosition
        val maxPos = latestDurationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        val target = (basePos + deltaMs).coerceIn(0L, maxPos)
        currentPositionMs = target
        exoPlayer.seekTo(target)
        interactionNonce++
    }

    fun persistPlaybackState() {
        hasAppliedInitialSeek = true
        hasAppliedSavedSubtitle = true
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        latestSavePlaybackState(
            pos,
            latestExternalSubUri,
            latestExternalSubName,
            latestSubtitleEnabled
        )
    }

    fun applyMediaSourceWithSubtitle(
        subUri: String,
        subName: String,
        subEnabled: Boolean,
        preservePosition: Boolean
    ) {
        val resumePos = if (preservePosition) {
            exoPlayer.currentPosition.takeIf { it > 0L } ?: currentPositionMs.takeIf { it > 0L } ?: 0L
        } else {
            C.TIME_UNSET
        }
        val wasPlaying = exoPlayer.playWhenReady
        val mediaItem = buildExoMediaItem(context, item.uri, subUri, subName)
        if (resumePos != C.TIME_UNSET) {
            exoPlayer.setMediaItem(mediaItem, resumePos)
        } else {
            exoPlayer.setMediaItem(mediaItem)
        }
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subEnabled)
            .build()
        exoPlayer.prepare()
        exoPlayer.playWhenReady = wasPlaying
    }

    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val resolvedName = resolveDocumentDisplayName(context, uri)
            val uriString = uri.toString()
            externalSubUri = uriString
            externalSubName = resolvedName
            subtitleEnabled = true
            applyMediaSourceWithSubtitle(
                subUri = uriString,
                subName = resolvedName,
                subEnabled = true,
                preservePosition = true
            )
            persistPlaybackState()
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing && wasActivePage) {
                    persistPlaybackState()
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                playbackState = state
                val reported = exoPlayer.duration
                if (reported != C.TIME_UNSET && reported > 0L) {
                    durationMs = reported
                }
                exoPlayer.videoFormat?.let { fmt ->
                    if (fmt.frameRate > 0f) videoFormatFps = fmt.frameRate
                    if (fmt.width > 0 && fmt.height > 0) videoFormatPixels = fmt.width * fmt.height
                }
                if (state == Player.STATE_ENDED && !isLooping) {
                    isUserPlayingIntent = false
                    isLongPressBoosting = false
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoFormatPixels = videoSize.width * videoSize.height
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                currentTracks = tracks
                exoPlayer.videoFormat?.let { fmt ->
                    if (fmt.frameRate > 0f) videoFormatFps = fmt.frameRate
                    if (fmt.width > 0 && fmt.height > 0) videoFormatPixels = fmt.width * fmt.height
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            if (wasActivePage) {
                persistPlaybackState()
            }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    DisposableEffect(activity) {
        onDispose {
            if (brightnessModified) {
                activity?.window?.let { window ->
                    val params = window.attributes
                    params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    window.attributes = params
                }
            }
            if (orientationModified) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                isUserPlayingIntent = false
                isLongPressBoosting = false
                exoPlayer.pause()
                if (wasActivePage) {
                    persistPlaybackState()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(isActivePage, exoPlayer) {
        if (isActivePage) {
            wasActivePage = true
            isUserPlayingIntent = true
            if (!needsKeyframeFastForward) {
                exoPlayer.setPlaybackSpeed(effectiveSpeed)
                exoPlayer.playWhenReady = true
            }
        } else {
            isUserPlayingIntent = false
            isLongPressBoosting = false
            exoPlayer.pause()
            if (wasActivePage) {
                if (isScreenLocked) {
                    isScreenLocked = false
                    onScreenLockChange(false)
                }
                persistPlaybackState()
            }
        }
    }

    LaunchedEffect(effectiveSpeed) {
        if (effectiveSpeed < 2.5f && decoderForcedKeyframeMode) {
            decoderForcedKeyframeMode = false
        }
    }

    LaunchedEffect(isActivePage, isPlaying, effectiveSpeed, needsKeyframeFastForward) {
        if (!isActivePage || !isPlaying || effectiveSpeed < 2.5f || needsKeyframeFastForward) {
            return@LaunchedEffect
        }
        var lastDropped = exoPlayer.videoDecoderCounters?.droppedBufferCount ?: 0
        while (true) {
            delay(500L)
            val currentDropped = exoPlayer.videoDecoderCounters?.droppedBufferCount ?: lastDropped
            val delta = currentDropped - lastDropped
            lastDropped = currentDropped
            if (delta >= 10) {
                decoderForcedKeyframeMode = true
                break
            }
        }
    }

    LaunchedEffect(isKeyframeFastForwarding, effectiveSpeed, isUserPlayingIntent, isActivePage, isScrubbing) {
        if (!isActivePage || isScrubbing) return@LaunchedEffect
        if (isKeyframeFastForwarding) {
            exoPlayer.setSeekParameters(SeekParameters.CLOSEST_SYNC)
            exoPlayer.playWhenReady = false
            var virtualPosMs = latestCurrentPositionMs.coerceAtLeast(exoPlayer.currentPosition.coerceAtLeast(0L))
            var lastTickMs = SystemClock.elapsedRealtime()
            var lastSeekDispatchMs = 0L
            while (true) {
                val now = SystemClock.elapsedRealtime()
                val dt = (now - lastTickMs).coerceIn(0L, 250L)
                lastTickMs = now
                if (abs(latestCurrentPositionMs - virtualPosMs) > 2_000L) {
                    virtualPosMs = latestCurrentPositionMs
                }
                val maxDur = latestDurationMs
                var nextPos = virtualPosMs + (dt * effectiveSpeed).toLong()
                if (maxDur > 0L && nextPos >= maxDur) {
                    if (latestIsLooping) {
                        nextPos = 0L
                    } else {
                        virtualPosMs = maxDur
                        currentPositionMs = maxDur
                        exoPlayer.seekTo(maxDur)
                        isUserPlayingIntent = false
                        isLongPressBoosting = false
                        break
                    }
                }
                virtualPosMs = nextPos.coerceAtLeast(0L)
                currentPositionMs = virtualPosMs
                if (now - lastSeekDispatchMs >= 150L) {
                    lastSeekDispatchMs = now
                    exoPlayer.seekTo(virtualPosMs)
                }
                delay(33L)
            }
        } else if (isUserPlayingIntent) {
            exoPlayer.setSeekParameters(SeekParameters.CLOSEST_SYNC)
            val resumeTarget = latestCurrentPositionMs
            if (abs(exoPlayer.currentPosition - resumeTarget) > 450L) {
                exoPlayer.seekTo(resumeTarget)
            }
            exoPlayer.setPlaybackSpeed(effectiveSpeed)
            exoPlayer.playWhenReady = true
        }
    }

    val mediaRefreshVersion = LocalMediaRefreshVersion.current
    var lastLoadedModifiedSec by remember(item.id) { mutableLongStateOf(item.dateModifiedSec) }
    var lastLoadedRefreshVersion by remember(item.id) { mutableLongStateOf(mediaRefreshVersion) }
    LaunchedEffect(item.id, item.dateModifiedSec, mediaRefreshVersion) {
        if (item.dateModifiedSec != lastLoadedModifiedSec || mediaRefreshVersion != lastLoadedRefreshVersion) {
            lastLoadedModifiedSec = item.dateModifiedSec
            lastLoadedRefreshVersion = mediaRefreshVersion
            currentPositionMs = 0L
            applyMediaSourceWithSubtitle(
                subUri = externalSubUri,
                subName = externalSubName,
                subEnabled = subtitleEnabled,
                preservePosition = false
            )
        }
    }

    LaunchedEffect(item.id, initialSeekPositionMs, savedPlaybackState, durationMs) {
        if (initialSeekPositionMs != null && !hasAppliedInitialSeek) {
            val target = initialSeekPositionMs.coerceAtLeast(0L)
            exoPlayer.seekTo(target)
            currentPositionMs = target
            hasAppliedInitialSeek = true
        } else if (initialSeekPositionMs == null && savedPlaybackState != null && !hasAppliedInitialSeek) {
            val knownDuration = durationMs.takeIf { it > 0L } ?: item.durationMs
            val savedPos = savedPlaybackState.lastPositionMs
            val shouldRestore = savedPos > 2_000L && (knownDuration <= 0L || savedPos < knownDuration - 3_000L)
            if (shouldRestore) {
                exoPlayer.seekTo(savedPos)
                currentPositionMs = savedPos
            }
            hasAppliedInitialSeek = true
        }
    }

    LaunchedEffect(item.id, savedPlaybackState) {
        if (savedPlaybackState != null && !hasAppliedSavedSubtitle) {
            hasAppliedSavedSubtitle = true
            subtitleEnabled = savedPlaybackState.subtitleEnabled
            if (savedPlaybackState.externalSubtitleUri.isNotBlank()) {
                externalSubUri = savedPlaybackState.externalSubtitleUri
                externalSubName = savedPlaybackState.externalSubtitleName
                applyMediaSourceWithSubtitle(
                    subUri = savedPlaybackState.externalSubtitleUri,
                    subName = savedPlaybackState.externalSubtitleName,
                    subEnabled = savedPlaybackState.subtitleEnabled,
                    preservePosition = true
                )
            } else {
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !savedPlaybackState.subtitleEnabled)
                    .build()
            }
        }
    }

    LaunchedEffect(exoPlayer, isActivePage) {
        var ticksSinceSave = 0
        while (true) {
            if (!isScrubbing && !latestKeyframeForwarding) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            bufferedPositionMs = exoPlayer.bufferedPosition.coerceAtLeast(0L)
            val reported = exoPlayer.duration
            if (reported != C.TIME_UNSET && reported > 0L) {
                durationMs = reported
            }
            if (isActivePage && (exoPlayer.isPlaying || latestKeyframeForwarding)) {
                ticksSinceSave++
                if (ticksSinceSave >= 20) {
                    ticksSinceSave = 0
                    persistPlaybackState()
                }
            }
            delay(250L)
        }
    }

    LaunchedEffect(
        controlsVisible,
        effectivelyPlaying,
        isScrubbing,
        activeSheet,
        isScreenLocked,
        bookmarkEditor,
        interactionNonce
    ) {
        if (
            controlsVisible &&
            effectivelyPlaying &&
            !isScrubbing &&
            activeSheet == VideoPlayerSheet.NONE &&
            !isScreenLocked &&
            bookmarkEditor == null
        ) {
            delay(4000L)
            onControlsVisibilityChange(false)
        }
    }

    LaunchedEffect(isScreenLocked, unlockButtonVisible) {
        if (isScreenLocked && unlockButtonVisible) {
            delay(3000L)
            unlockButtonVisible = false
        }
    }

    LaunchedEffect(hudNonce, isVerticalDragging) {
        if (hudEvent != null && !isVerticalDragging) {
            delay(950L)
            hudEvent = null
        }
    }

    val currentResizeMode = RESIZE_MODES[resizeModeIndex]
    val isLandscapeLayout = containerSize.width > containerSize.height ||
        configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { containerSize = it }
    ) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = currentResizeMode
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    subtitleView?.setStyle(
                        CaptionStyleCompat(
                            android.graphics.Color.WHITE,
                            android.graphics.Color.argb(150, 0, 0, 0),
                            android.graphics.Color.TRANSPARENT,
                            CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                            android.graphics.Color.BLACK,
                            null
                        )
                    )
                }
            },
            update = { playerView ->
                if (playerView.player !== exoPlayer) {
                    playerView.player = exoPlayer
                }
                playerView.resizeMode = currentResizeMode
                playerView.keepScreenOn = effectivelyPlaying
                playerView.subtitleView?.apply {
                    visibility = if (subtitleEnabled) View.VISIBLE else View.GONE
                    setFractionalTextSize(
                        SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * subtitleScale.coerceIn(0.6f, 2.0f)
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(exoPlayer) {
                    var longPressActive = false
                    detectTapGestures(
                        onPress = {
                            try {
                                awaitRelease()
                            } finally {
                                if (longPressActive) {
                                    longPressActive = false
                                    isLongPressBoosting = false
                                }
                            }
                        },
                        onLongPress = {
                            if (!latestScreenLocked && latestEffectivelyPlaying) {
                                longPressActive = true
                                isLongPressBoosting = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                        onTap = {
                            if (latestScreenLocked) {
                                unlockButtonVisible = !unlockButtonVisible
                            } else {
                                interactionNonce++
                                latestOnControlsChange(!latestControlsVisible)
                            }
                        },
                        onDoubleTap = {
                            if (latestScreenLocked) return@detectTapGestures
                            togglePlayPause()
                        }
                    )
                }
                .pointerInput(exoPlayer) {
                    var dragActive = false
                    var isLeftHalf = true
                    var dragBrightness = 0.5f
                    var dragVolumeFraction = 0.5f
                    var maxVolume = 15

                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            if (latestScreenLocked || isLongPressBoosting) {
                                dragActive = false
                                return@detectVerticalDragGestures
                            }
                            dragActive = true
                            isVerticalDragging = true
                            isLeftHalf = startOffset.x < containerSize.width / 2f
                            if (isLeftHalf) {
                                val currentWindowBrightness = activity?.window?.attributes?.screenBrightness ?: -1f
                                dragBrightness = if (currentWindowBrightness >= 0f) {
                                    currentWindowBrightness.coerceIn(0.01f, 1f)
                                } else {
                                    val systemBrightness = runCatching {
                                        Settings.System.getInt(
                                            context.contentResolver,
                                            Settings.System.SCREEN_BRIGHTNESS,
                                            128
                                        )
                                    }.getOrDefault(128)
                                    (systemBrightness / 255f).coerceIn(0.01f, 1f)
                                }
                            } else {
                                maxVolume = audioManager
                                    .getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                    .coerceAtLeast(1)
                                val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                dragVolumeFraction = (currentVol.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
                            }
                        },
                        onVerticalDrag = { change, dragAmount ->
                            if (!dragActive || latestScreenLocked || isLongPressBoosting) {
                                return@detectVerticalDragGestures
                            }
                            change.consume()
                            val rangePx = (containerSize.height * 0.65f).coerceAtLeast(240f)
                            val delta = -dragAmount / rangePx
                            if (isLeftHalf) {
                                dragBrightness = (dragBrightness + delta).coerceIn(0.01f, 1f)
                                activity?.window?.let { window ->
                                    val params = window.attributes
                                    params.screenBrightness = dragBrightness
                                    window.attributes = params
                                    brightnessModified = true
                                }
                                hudEvent = PlayerHudEvent.Brightness((dragBrightness * 100f).roundToInt().coerceIn(0, 100))
                                hudNonce++
                            } else {
                                dragVolumeFraction = (dragVolumeFraction + delta).coerceIn(0f, 1f)
                                val targetVolume = (dragVolumeFraction * maxVolume).roundToInt().coerceIn(0, maxVolume)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVolume, 0)
                                hudEvent = PlayerHudEvent.Volume((dragVolumeFraction * 100f).roundToInt().coerceIn(0, 100))
                                hudNonce++
                            }
                        },
                        onDragEnd = {
                            dragActive = false
                            isVerticalDragging = false
                            hudNonce++
                        },
                        onDragCancel = {
                            dragActive = false
                            isVerticalDragging = false
                            hudNonce++
                        }
                    )
                }
        )

        if (playbackState == Player.STATE_BUFFERING) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                LoadingIndicator(
                    color = Color.White,
                    modifier = Modifier.size(48.dp)
                )
            }
        }

        val boostPillTopPadding by animateDpAsState(
            targetValue = if (controlsVisible) 76.dp else 24.dp,
            animationSpec = AppMotion.fastSpec(),
            label = "BoostPillTopPadding"
        )

        AnimatedVisibility(
            visible = isLongPressBoosting,
            enter = fadeIn(AppMotion.fastSpec()) + scaleIn(AppMotion.fastSpec(), initialScale = 0.88f),
            exit = fadeOut(AppMotion.fastSpec()) + scaleOut(AppMotion.fastSpec(), targetScale = 0.88f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = boostPillTopPadding)
        ) {
            Surface(
                shape = AppShapes.Pill,
                color = Color.Black.copy(alpha = 0.86f),
                border = BorderStroke(
                    width = 1.5.dp,
                    color = MaterialTheme.colorScheme.primaryFixed.copy(alpha = 0.9f)
                ),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primaryFixed,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(
                            R.string.video_long_press_speed,
                            formatSpeedNumber(longPressSpeed)
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = hudEvent != null && !isLongPressBoosting,
            enter = fadeIn(AppMotion.fastSpec()) + scaleIn(AppMotion.fastSpec(), initialScale = 0.9f),
            exit = fadeOut(AppMotion.fastSpec()) + scaleOut(AppMotion.fastSpec(), targetScale = 0.9f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            hudEvent?.let { event ->
                PlayerHudPill(event = event)
            }
        }

        AnimatedVisibility(
            visible = controlsVisible && !isScreenLocked && playbackState != Player.STATE_BUFFERING && hudEvent == null,
            enter = fadeIn(AppMotion.fastSpec()) + scaleIn(AppMotion.fastSpec(), initialScale = 0.9f),
            exit = fadeOut(AppMotion.fastSpec()) + scaleOut(AppMotion.fastSpec(), targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = if (isLandscapeLayout) 56.dp else 0.dp)
        ) {
            val playSize = if (isLandscapeLayout) 64.dp else 74.dp
            val playButtonShape = animatedUniformShape(
                radius = if (effectivelyPlaying) (if (isLandscapeLayout) 18.dp else 22.dp) else (playSize / 2),
                label = "VideoPlayButtonMorph"
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.62f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .bounceClickable(
                            onClick = {
                                seekByDelta(-10_000L)
                                coroutineScope.launch {
                                    rewindKick.snapTo(-26f)
                                    rewindKick.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.45f, stiffness = 460f)
                                    )
                                }
                            }
                        )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Replay10,
                            contentDescription = stringResource(R.string.video_seek_backward),
                            tint = Color.White,
                            modifier = Modifier
                                .size(28.dp)
                                .graphicsLayer { rotationZ = rewindKick.value }
                        )
                    }
                }

                Surface(
                    shape = playButtonShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .size(playSize)
                        .clip(playButtonShape)
                        .bounceClickable(onClick = { togglePlayPause() })
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val icon = when {
                            playbackState == Player.STATE_ENDED && !effectivelyPlaying -> Icons.Rounded.Replay
                            effectivelyPlaying -> Icons.Rounded.Pause
                            else -> Icons.Rounded.PlayArrow
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = stringResource(
                                if (effectivelyPlaying) R.string.video_pause else R.string.video_play
                            ),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.62f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .bounceClickable(
                            onClick = {
                                seekByDelta(10_000L)
                                coroutineScope.launch {
                                    forwardKick.snapTo(26f)
                                    forwardKick.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.45f, stiffness = 460f)
                                    )
                                }
                            }
                        )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Forward10,
                            contentDescription = stringResource(R.string.video_seek_forward),
                            tint = Color.White,
                            modifier = Modifier
                                .size(28.dp)
                                .graphicsLayer { rotationZ = forwardKick.value }
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isScreenLocked && unlockButtonVisible,
            enter = fadeIn(AppMotion.fastSpec()) + scaleIn(AppMotion.fastSpec(), initialScale = 0.9f),
            exit = fadeOut(AppMotion.fastSpec()) + scaleOut(AppMotion.fastSpec(), targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 20.dp)
        ) {
            Surface(
                shape = AppShapes.Pill,
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier
                    .clip(AppShapes.Pill)
                    .clickable {
                        isScreenLocked = false
                        unlockButtonVisible = false
                        onScreenLockChange(false)
                        onControlsVisibilityChange(true)
                        interactionNonce++
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.video_screen_unlock),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible && !isScreenLocked,
            enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                slideInVertically(
                    spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) { it / 4 },
            exit = fadeOut(tween(160, easing = FastOutSlowInEasing)) +
                slideOutVertically(tween(160, easing = FastOutSlowInEasing)) { it / 4 },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val displayPositionMs = if (isScrubbing) scrubPositionMs else currentPositionMs
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.65f),
                                Color.Black.copy(alpha = 0.88f)
                            )
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = if (isLandscapeLayout) 20.dp else 14.dp)
                    .padding(
                        top = if (isLandscapeLayout) 10.dp else 20.dp,
                        bottom = if (isLandscapeLayout) 6.dp else 10.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(if (isLandscapeLayout) 4.dp else 6.dp)
            ) {
                val quickPillsScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalFadingEdge(quickPillsScroll, edgeWidth = 22.dp)
                        .horizontalScroll(quickPillsScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerQuickPill(
                        icon = Icons.Rounded.AutoAwesome,
                        label = stringResource(R.string.video_analyze_frame),
                        highlighted = true,
                        onClick = {
                            val capturePos = currentPositionMs.coerceAtLeast(0L)
                            isUserPlayingIntent = false
                            isLongPressBoosting = false
                            exoPlayer.pause()
                            interactionNonce++
                            onAnalyzeVideoFrame(capturePos)
                        }
                    )
                    PlayerQuickPill(
                        icon = Icons.Rounded.BookmarkAdd,
                        label = stringResource(R.string.video_bookmark_add),
                        highlighted = false,
                        onClick = {
                            val capturePos = currentPositionMs.coerceAtLeast(0L)
                            isUserPlayingIntent = false
                            isLongPressBoosting = false
                            exoPlayer.pause()
                            interactionNonce++
                            bookmarkEditor = BookmarkEditorState(
                                editingBookmarkId = null,
                                positionMs = capturePos,
                                initialNote = ""
                            )
                        }
                    )
                    PlayerQuickPill(
                        icon = Icons.Rounded.Bookmarks,
                        label = stringResource(R.string.video_bookmarks_button, bookmarks.size),
                        highlighted = bookmarks.isNotEmpty(),
                        onClick = {
                            interactionNonce++
                            activeSheet = VideoPlayerSheet.BOOKMARKS
                        }
                    )
                }

                VideoSeekBarWithBookmarks(
                    positionMs = displayPositionMs,
                    bufferedPositionMs = bufferedPositionMs,
                    durationMs = durationMs,
                    bookmarks = bookmarks,
                    isPlaying = effectivelyPlaying,
                    playbackSpeed = effectiveSpeed,
                    isScrubbing = isScrubbing,
                    onScrubStart = { pos ->
                        isScrubbing = true
                        scrubPositionMs = pos
                    },
                    onScrubChange = { pos ->
                        scrubPositionMs = pos
                    },
                    onScrubFinish = { pos ->
                        isScrubbing = false
                        currentPositionMs = pos
                        exoPlayer.seekTo(pos)
                        interactionNonce++
                    },
                    onTapSeek = { pos ->
                        currentPositionMs = pos
                        exoPlayer.seekTo(pos)
                        interactionNonce++
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = AppShapes.Pill,
                        color = Color.Black.copy(alpha = 0.45f)
                    ) {
                        Text(
                            text = GalleryFormatters.formatDuration(displayPositionMs),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        shape = AppShapes.Pill,
                        color = Color.Black.copy(alpha = 0.36f)
                    ) {
                        Text(
                            text = GalleryFormatters.formatDuration(durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                val speedActive = abs(playbackSpeed - 1.0f) > 0.01f
                val speedPillShape = animatedUniformShape(
                    radius = if (speedActive) 16.dp else 20.dp,
                    label = "SpeedPillMorph"
                )
                val controlButtonSize = if (isLandscapeLayout) 36.dp else 40.dp
                val controlIconSize = if (isLandscapeLayout) 19.dp else 21.dp

                val playerControlDock: @Composable (Modifier) -> Unit = { dockModifier ->
                    Surface(
                        shape = AppShapes.Pill,
                        color = Color.Black.copy(alpha = 0.56f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        modifier = dockModifier
                    ) {
                        val dockScroll = rememberScrollState()
                        Row(
                            modifier = Modifier
                                .horizontalFadingEdge(dockScroll, edgeWidth = 18.dp)
                                .horizontalScroll(dockScroll)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(if (isLandscapeLayout) 2.dp else 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = speedPillShape,
                                color = if (speedActive) {
                                    MaterialTheme.colorScheme.primaryFixed
                                } else {
                                    Color.White.copy(alpha = 0.14f)
                                },
                                modifier = Modifier
                                    .clip(speedPillShape)
                                    .bounceClickable(
                                        onClick = {
                                            interactionNonce++
                                            activeSheet = VideoPlayerSheet.SPEED
                                        }
                                    )
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.video_speed_label,
                                        formatSpeedNumber(playbackSpeed)
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (speedActive) {
                                        MaterialTheme.colorScheme.onPrimaryFixed
                                    } else {
                                        Color.White
                                    },
                                    modifier = Modifier.padding(
                                        horizontal = if (isLandscapeLayout) 10.dp else 12.dp,
                                        vertical = if (isLandscapeLayout) 7.dp else 8.dp
                                    )
                                )
                            }

                            ExpressivePlayerControlButton(
                                icon = Icons.Rounded.Audiotrack,
                                contentDescription = stringResource(R.string.video_audio_tracks),
                                active = false,
                                buttonSize = controlButtonSize,
                                iconSize = controlIconSize,
                                onClick = {
                                    interactionNonce++
                                    activeSheet = VideoPlayerSheet.AUDIO
                                }
                            )

                            ExpressivePlayerControlButton(
                                icon = if (subtitleEnabled) Icons.Rounded.Subtitles else Icons.Rounded.SubtitlesOff,
                                contentDescription = stringResource(R.string.video_subtitles),
                                active = subtitleEnabled && (externalSubUri.isNotBlank() || currentTracks.hasTrackType(C.TRACK_TYPE_TEXT)),
                                buttonSize = controlButtonSize,
                                iconSize = controlIconSize,
                                onClick = {
                                    interactionNonce++
                                    activeSheet = VideoPlayerSheet.SUBTITLES
                                }
                            )

                            ExpressivePlayerControlButton(
                                icon = if (isLooping) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                contentDescription = stringResource(
                                    if (isLooping) R.string.video_loop_on else R.string.video_loop_off
                                ),
                                active = isLooping,
                                buttonSize = controlButtonSize,
                                iconSize = controlIconSize,
                                onClick = {
                                    interactionNonce++
                                    val nextLoop = !isLooping
                                    isLooping = nextLoop
                                    exoPlayer.repeatMode = if (nextLoop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                                }
                            )

                            ExpressivePlayerControlButton(
                                icon = Icons.Rounded.AspectRatio,
                                contentDescription = stringResource(
                                    when (currentResizeMode) {
                                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> R.string.video_aspect_zoom
                                        AspectRatioFrameLayout.RESIZE_MODE_FILL -> R.string.video_aspect_fill
                                        else -> R.string.video_aspect_fit
                                    }
                                ),
                                active = resizeModeIndex != 0,
                                buttonSize = controlButtonSize,
                                iconSize = controlIconSize,
                                onClick = {
                                    interactionNonce++
                                    resizeModeIndex = (resizeModeIndex + 1) % RESIZE_MODES.size
                                    hudEvent = PlayerHudEvent.AspectMode(RESIZE_MODES[resizeModeIndex])
                                    hudNonce++
                                }
                            )

                            ExpressivePlayerControlButton(
                                icon = Icons.Rounded.LockOpen,
                                contentDescription = stringResource(R.string.video_screen_lock),
                                active = false,
                                buttonSize = controlButtonSize,
                                iconSize = controlIconSize,
                                onClick = {
                                    isScreenLocked = true
                                    unlockButtonVisible = true
                                    onScreenLockChange(true)
                                    onControlsVisibilityChange(false)
                                }
                            )

                            ExpressivePlayerControlButton(
                                icon = Icons.Rounded.ScreenRotation,
                                contentDescription = stringResource(R.string.video_rotate_screen),
                                active = false,
                                buttonSize = controlButtonSize,
                                iconSize = controlIconSize,
                                onClick = {
                                    interactionNonce++
                                    val hostOrientation = activity?.resources?.configuration?.orientation
                                        ?: configuration.orientation
                                    val isLandscape = containerSize.width > containerSize.height ||
                                        hostOrientation == Configuration.ORIENTATION_LANDSCAPE
                                    activity?.let { host ->
                                        orientationModified = true
                                        host.requestedOrientation = if (isLandscape) {
                                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                        } else {
                                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                val triggerEditVideo: () -> Unit = {
                    isUserPlayingIntent = false
                    isLongPressBoosting = false
                    exoPlayer.pause()
                    persistPlaybackState()
                    interactionNonce++
                    onEditVideo()
                }

                if (isLandscapeLayout) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        playerControlDock(Modifier.weight(1f, fill = false))
                        if (bottomActionRow != null) {
                            Spacer(modifier = Modifier.width(10.dp))
                            bottomActionRow.invoke(true, triggerEditVideo)
                        }
                    }
                } else {
                    playerControlDock(Modifier.fillMaxWidth())
                    bottomActionRow?.invoke(false, triggerEditVideo)
                }
            }
        }
    }

    when (activeSheet) {
        VideoPlayerSheet.SPEED -> {
            SpeedSelectorSheet(
                currentSpeed = playbackSpeed,
                onSelectSpeed = { selected ->
                    playbackSpeed = selected
                    if (selected < 2.5f) {
                        decoderForcedKeyframeMode = false
                    }
                    if (!needsKeyframeFastForward) {
                        exoPlayer.setPlaybackSpeed(selected)
                    }
                    activeSheet = VideoPlayerSheet.NONE
                    interactionNonce++
                },
                onDismiss = { activeSheet = VideoPlayerSheet.NONE }
            )
        }

        VideoPlayerSheet.AUDIO -> {
            AudioTrackSelectorSheet(
                tracks = currentTracks,
                isAudioDisabled = exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_AUDIO),
                onSelectAudioTrack = { group, trackIndex ->
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                        .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(trackIndex)))
                        .build()
                    activeSheet = VideoPlayerSheet.NONE
                },
                onDisableAudio = {
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                        .build()
                    activeSheet = VideoPlayerSheet.NONE
                },
                onDismiss = { activeSheet = VideoPlayerSheet.NONE }
            )
        }

        VideoPlayerSheet.SUBTITLES -> {
            SubtitleManagerSheet(
                tracks = currentTracks,
                subtitleEnabled = subtitleEnabled,
                subtitleScale = subtitleScale,
                externalSubtitleName = externalSubName,
                onToggleSubtitles = { enabled ->
                    subtitleEnabled = enabled
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
                        .build()
                    persistPlaybackState()
                },
                onSelectSubtitleScale = onSubtitleScaleChange,
                onImportSubtitleClick = {
                    subtitlePickerLauncher.launch(arrayOf("*/*"))
                },
                onRemoveExternalSubtitle = {
                    externalSubUri = ""
                    externalSubName = ""
                    applyMediaSourceWithSubtitle(
                        subUri = "",
                        subName = "",
                        subEnabled = subtitleEnabled,
                        preservePosition = true
                    )
                    persistPlaybackState()
                },
                onSelectTextTrack = { group, trackIndex ->
                    subtitleEnabled = true
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(trackIndex)))
                        .build()
                    persistPlaybackState()
                    activeSheet = VideoPlayerSheet.NONE
                },
                onDismiss = { activeSheet = VideoPlayerSheet.NONE }
            )
        }

        VideoPlayerSheet.BOOKMARKS -> {
            VideoBookmarksSheet(
                bookmarks = bookmarks,
                onSeekToBookmark = { bookmark ->
                    exoPlayer.seekTo(bookmark.positionMs)
                    currentPositionMs = bookmark.positionMs
                    activeSheet = VideoPlayerSheet.NONE
                    interactionNonce++
                },
                onAddCurrentMoment = {
                    val capturePos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    exoPlayer.pause()
                    activeSheet = VideoPlayerSheet.NONE
                    bookmarkEditor = BookmarkEditorState(
                        editingBookmarkId = null,
                        positionMs = capturePos,
                        initialNote = ""
                    )
                },
                onEditBookmark = { bookmark ->
                    activeSheet = VideoPlayerSheet.NONE
                    bookmarkEditor = BookmarkEditorState(
                        editingBookmarkId = bookmark.id,
                        positionMs = bookmark.positionMs,
                        initialNote = bookmark.note
                    )
                },
                onDeleteBookmark = onDeleteBookmark,
                onAnalyzeBookmarkFrame = { bookmark ->
                    exoPlayer.seekTo(bookmark.positionMs)
                    exoPlayer.pause()
                    currentPositionMs = bookmark.positionMs
                    activeSheet = VideoPlayerSheet.NONE
                    onAnalyzeVideoFrame(bookmark.positionMs)
                },
                onDismiss = { activeSheet = VideoPlayerSheet.NONE }
            )
        }

        VideoPlayerSheet.NONE -> Unit
    }

    bookmarkEditor?.let { editor ->
        BookmarkEditorDialog(
            state = editor,
            onSave = { note ->
                if (editor.editingBookmarkId == null) {
                    onAddBookmark(editor.positionMs, note)
                } else {
                    onUpdateBookmark(editor.editingBookmarkId, note)
                }
                bookmarkEditor = null
            },
            onDismiss = { bookmarkEditor = null }
        )
    }
}

@Composable
private fun ExpressivePlayerControlButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    buttonSize: androidx.compose.ui.unit.Dp = 40.dp,
    iconSize: androidx.compose.ui.unit.Dp = 21.dp
) {
    val shape = animatedUniformShape(
        radius = if (active) 14.dp else 20.dp,
        label = "PlayerCtrlMorph"
    )
    val bgColor by animateColorAsState(
        targetValue = if (active) {
            MaterialTheme.colorScheme.primaryFixed.copy(alpha = 0.26f)
        } else {
            Color.Transparent
        },
        animationSpec = AppMotion.fastSpec(),
        label = "PlayerCtrlBg"
    )
    val tint by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.primaryFixed else Color.White,
        animationSpec = AppMotion.fastSpec(),
        label = "PlayerCtrlTint"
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
private fun VideoSeekBarWithBookmarks(
    positionMs: Long,
    bufferedPositionMs: Long,
    durationMs: Long,
    bookmarks: List<VideoBookmark>,
    isPlaying: Boolean,
    playbackSpeed: Float,
    isScrubbing: Boolean,
    onScrubStart: (Long) -> Unit,
    onScrubChange: (Long) -> Unit,
    onScrubFinish: (Long) -> Unit,
    onTapSeek: (Long) -> Unit
) {
    val reducedMotion = reducedMotionEnabled()
    val safeDuration = durationMs.coerceAtLeast(1L)
    val playedFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val bufferedFraction = (bufferedPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    val trackHeight by animateDpAsState(
        targetValue = if (isScrubbing) 11.dp else 6.dp,
        animationSpec = AppMotion.spatialSpec(),
        label = "SeekTrackHeight"
    )
    val handleWidth by animateDpAsState(
        targetValue = if (isScrubbing) 6.dp else 4.5.dp,
        animationSpec = AppMotion.spatialSpec(),
        label = "SeekHandleWidth"
    )
    val handleHeight by animateDpAsState(
        targetValue = if (isScrubbing) 30.dp else 22.dp,
        animationSpec = AppMotion.spatialSpec(),
        label = "SeekHandleHeight"
    )
    val waveAmplitudeFraction by animateFloatAsState(
        targetValue = if (isPlaying && !isScrubbing && !reducedMotion) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "SeekWaveAmplitude"
    )
    val waveDurationMs = (2800f / playbackSpeed.coerceIn(0.75f, 2.2f)).roundToInt().coerceIn(1200, 3400)
    val wavePhase = if (waveAmplitudeFraction > 0.01f) {
        val infiniteTransition = rememberInfiniteTransition(label = "ExpressiveWave")
        val phase by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = waveDurationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "WavePhase"
        )
        phase
    } else {
        0f
    }

    val activeColor = MaterialTheme.colorScheme.primaryFixed
    val handleColor = MaterialTheme.colorScheme.primaryContainer
    val bookmarkColor = MaterialTheme.colorScheme.tertiaryFixed
    val latestDuration by rememberUpdatedState(durationMs)
    val latestOnScrubStart by rememberUpdatedState(onScrubStart)
    val latestOnScrubChange by rememberUpdatedState(onScrubChange)
    val latestOnScrubFinish by rememberUpdatedState(onScrubFinish)
    val latestOnTapSeek by rememberUpdatedState(onTapSeek)

    val nearbyBookmark = remember(isScrubbing, positionMs, durationMs, bookmarks) {
        if (!isScrubbing || bookmarks.isEmpty()) {
            null
        } else {
            val thresholdMs = maxOf(1_500L, durationMs / 45L)
            bookmarks.minByOrNull { abs(it.positionMs - positionMs) }
                ?.takeIf { abs(it.positionMs - positionMs) <= thresholdMs }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedVisibility(
            visible = isScrubbing,
            enter = fadeIn(AppMotion.fastSpec()) + scaleIn(AppMotion.fastSpec(), initialScale = 0.9f),
            exit = fadeOut(AppMotion.fastSpec()) + scaleOut(AppMotion.fastSpec(), targetScale = 0.9f)
        ) {
            Surface(
                shape = AppShapes.Pill,
                color = MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = 6.dp,
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = GalleryFormatters.formatDuration(positionMs),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (nearbyBookmark != null && nearbyBookmark.note.isNotBlank()) {
                        Text(
                            text = nearbyBookmark.note,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        var barWidthPx by remember { mutableIntStateOf(1) }
        var lastScrubMs by remember { mutableLongStateOf(0L) }

        fun positionForX(x: Float): Long {
            val fraction = (x / barWidthPx.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            return (fraction * latestDuration.coerceAtLeast(0L)).toLong()
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .onSizeChanged { barWidthPx = it.width.coerceAtLeast(1) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        latestOnTapSeek(positionForX(offset.x))
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            val target = positionForX(offset.x)
                            lastScrubMs = target
                            latestOnScrubStart(target)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val target = positionForX(change.position.x)
                            lastScrubMs = target
                            latestOnScrubChange(target)
                        },
                        onDragEnd = {
                            latestOnScrubFinish(lastScrubMs)
                        },
                        onDragCancel = {
                            latestOnScrubFinish(lastScrubMs)
                        }
                    )
                }
        ) {
            val centerY = size.height / 2f
            val hWidthPx = handleWidth.toPx()
            val hHeightPx = handleHeight.toPx()
            val gapPx = 6.dp.toPx()
            val padX = hWidthPx / 2f + 2.dp.toPx()
            val trackStartX = padX
            val trackEndX = (size.width - padX).coerceAtLeast(trackStartX)
            val usableWidth = (trackEndX - trackStartX).coerceAtLeast(1f)
            val strokePx = trackHeight.toPx()
            val playedX = trackStartX + usableWidth * playedFraction
            val bufferedX = trackStartX + usableWidth * bufferedFraction

            val inactiveStartX = (playedX + gapPx).coerceAtMost(trackEndX)
            if (inactiveStartX < trackEndX) {
                drawLine(
                    color = Color.White.copy(alpha = 0.28f),
                    start = Offset(inactiveStartX, centerY),
                    end = Offset(trackEndX, centerY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
                if (bufferedX > inactiveStartX) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.48f),
                        start = Offset(inactiveStartX, centerY),
                        end = Offset(bufferedX.coerceAtMost(trackEndX), centerY),
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round
                    )
                }
            }

            val activeEndX = (playedX - gapPx).coerceAtLeast(trackStartX)
            if (activeEndX > trackStartX + 1f) {
                val ampPx = 2.2.dp.toPx() * waveAmplitudeFraction
                if (ampPx > 0.15f) {
                    val wavelengthPx = 34.dp.toPx()
                    val stepPx = 3.dp.toPx()
                    val wavePath = Path()
                    var x = trackStartX
                    var first = true
                    while (x <= activeEndX) {
                        val fadeInEdge = ((x - trackStartX) / 14.dp.toPx()).coerceIn(0f, 1f)
                        val fadeOutEdge = ((activeEndX - x) / 14.dp.toPx()).coerceIn(0f, 1f)
                        val env = minOf(fadeInEdge, fadeOutEdge)
                        val angle = ((x - trackStartX) / wavelengthPx) * (2.0 * PI) - wavePhase
                        val y = centerY + (sin(angle) * ampPx * env).toFloat()
                        if (first) {
                            wavePath.moveTo(x, y)
                            first = false
                        } else {
                            wavePath.lineTo(x, y)
                        }
                        x += stepPx
                    }
                    wavePath.lineTo(activeEndX, centerY)
                    drawPath(
                        path = wavePath,
                        color = activeColor,
                        style = Stroke(
                            width = strokePx,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                } else {
                    drawLine(
                        color = activeColor,
                        start = Offset(trackStartX, centerY),
                        end = Offset(activeEndX, centerY),
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round
                    )
                }
            }

            if (durationMs > 0L) {
                for (bookmark in bookmarks) {
                    val fraction = (bookmark.positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                    val markerX = trackStartX + usableWidth * fraction
                    if (abs(markerX - playedX) > gapPx) {
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.78f),
                            topLeft = Offset(markerX - 3.dp.toPx(), centerY - strokePx * 0.85f),
                            size = Size(6.dp.toPx(), strokePx * 1.7f),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                        drawRoundRect(
                            color = bookmarkColor,
                            topLeft = Offset(markerX - 1.8.dp.toPx(), centerY - strokePx * 0.65f),
                            size = Size(3.6.dp.toPx(), strokePx * 1.3f),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                    }
                }
            }

            drawRoundRect(
                color = Color.Black.copy(alpha = 0.45f),
                topLeft = Offset(playedX - hWidthPx / 2f - 1.dp.toPx(), centerY - hHeightPx / 2f - 1.dp.toPx()),
                size = Size(hWidthPx + 2.dp.toPx(), hHeightPx + 2.dp.toPx()),
                cornerRadius = CornerRadius(hWidthPx, hWidthPx)
            )
            drawRoundRect(
                color = if (isScrubbing) handleColor else Color.White,
                topLeft = Offset(playedX - hWidthPx / 2f, centerY - hHeightPx / 2f),
                size = Size(hWidthPx, hHeightPx),
                cornerRadius = CornerRadius(hWidthPx, hWidthPx)
            )
        }
    }
}

@Composable
private fun PlayerQuickPill(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val pillShape = animatedUniformShape(
        radius = if (highlighted) 16.dp else 20.dp,
        label = "QuickPillMorph"
    )
    Surface(
        shape = pillShape,
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
        } else {
            Color.Black.copy(alpha = 0.56f)
        },
        border = if (highlighted) {
            null
        } else {
            BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
        },
        modifier = Modifier
            .clip(pillShape)
            .bounceClickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else Color.White,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlayerHudPill(event: PlayerHudEvent) {
    Surface(
        shape = AppShapes.Card,
        color = Color.Black.copy(alpha = 0.76f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val (icon, text, progress) = when (event) {
                PlayerHudEvent.SeekBackward -> Triple(
                    Icons.Rounded.FastRewind,
                    stringResource(R.string.video_seek_backward),
                    null
                )
                PlayerHudEvent.SeekForward -> Triple(
                    Icons.Rounded.FastForward,
                    stringResource(R.string.video_seek_forward),
                    null
                )
                is PlayerHudEvent.Brightness -> Triple(
                    Icons.Rounded.Brightness6,
                    stringResource(R.string.video_brightness_hud, event.percent),
                    event.percent / 100f
                )
                is PlayerHudEvent.Volume -> Triple(
                    if (event.percent == 0) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    stringResource(R.string.video_volume_hud, event.percent),
                    event.percent / 100f
                )
                is PlayerHudEvent.AspectMode -> Triple(
                    Icons.Rounded.AspectRatio,
                    stringResource(
                        when (event.resizeMode) {
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> R.string.video_aspect_zoom
                            AspectRatioFrameLayout.RESIZE_MODE_FILL -> R.string.video_aspect_fill
                            else -> R.string.video_aspect_fit
                        }
                    ),
                    null
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }

            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    color = MaterialTheme.colorScheme.primaryFixed,
                    trackColor = Color.White.copy(alpha = 0.24f),
                    modifier = Modifier
                        .width(128.dp)
                        .height(6.dp)
                        .clip(AppShapes.Pill)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeedSelectorSheet(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.video_speed),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SPEED_OPTIONS.chunked(4).forEach { rowSpeeds ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowSpeeds.forEach { speed ->
                            val selected = abs(speed - currentSpeed) < 0.01f
                            val pillShape = animatedUniformShape(
                                radius = if (selected) 20.dp else 14.dp,
                                label = "SpeedOptionMorph"
                            )
                            Surface(
                                shape = pillShape,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = if (selected) {
                                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(pillShape)
                                    .bounceClickable(onClick = { onSelectSpeed(speed) })
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.video_speed_label,
                                            formatSpeedNumber(speed)
                                        ),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AudioTrackSelectorSheet(
    tracks: Tracks,
    isAudioDisabled: Boolean,
    onSelectAudioTrack: (Tracks.Group, Int) -> Unit,
    onDisableAudio: () -> Unit,
    onDismiss: () -> Unit
) {
    val audioTrackEntries = remember(tracks) {
        buildList {
            var index = 1
            for (group in tracks.groups) {
                if (group.type != C.TRACK_TYPE_AUDIO) continue
                for (trackIndex in 0 until group.length) {
                    if (!group.isTrackSupported(trackIndex)) continue
                    add(Triple(group, trackIndex, index++))
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Audiotrack,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.video_audio_tracks),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            SheetOptionRow(
                title = stringResource(R.string.video_audio_track_none),
                subtitle = null,
                selected = isAudioDisabled,
                onClick = onDisableAudio
            )

            if (audioTrackEntries.isEmpty()) {
                Text(
                    text = stringResource(R.string.video_audio_no_tracks),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                audioTrackEntries.forEach { (group, trackIndex, ordinal) ->
                    val format = group.getTrackFormat(trackIndex)
                    val title = formatTrackPrimaryLabel(
                        language = format.language,
                        label = format.label,
                        fallback = stringResource(R.string.video_audio_track_default, ordinal)
                    )
                    val details = buildList {
                        if (format.channelCount > 0) {
                            add("${format.channelCount}ch")
                        }
                        format.sampleMimeType
                            ?.substringAfter("/")
                            ?.takeIf { it.isNotBlank() }
                            ?.let { add(it.uppercase(Locale.US)) }
                        if (format.bitrate > 0) {
                            add("${format.bitrate / 1000} kbps")
                        }
                    }.joinToString(" · ")

                    SheetOptionRow(
                        title = title,
                        subtitle = details.ifBlank { null },
                        selected = !isAudioDisabled && group.isTrackSelected(trackIndex),
                        onClick = { onSelectAudioTrack(group, trackIndex) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubtitleManagerSheet(
    tracks: Tracks,
    subtitleEnabled: Boolean,
    subtitleScale: Float,
    externalSubtitleName: String,
    onToggleSubtitles: (Boolean) -> Unit,
    onSelectSubtitleScale: (Float) -> Unit,
    onImportSubtitleClick: () -> Unit,
    onRemoveExternalSubtitle: () -> Unit,
    onSelectTextTrack: (Tracks.Group, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val textTrackEntries = remember(tracks) {
        buildList {
            var index = 1
            for (group in tracks.groups) {
                if (group.type != C.TRACK_TYPE_TEXT) continue
                for (trackIndex in 0 until group.length) {
                    if (!group.isTrackSupported(trackIndex)) continue
                    add(Triple(group, trackIndex, index++))
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Subtitles,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.video_subtitles),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Surface(
                shape = AppShapes.Card,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.video_subtitles_toggle),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium
                        )
                        Switch(
                            checked = subtitleEnabled,
                            onCheckedChange = onToggleSubtitles
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.video_subtitles_size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(
                                    R.string.video_subtitles_size_percent,
                                    (subtitleScale * 100f).roundToInt()
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = subtitleScale.coerceIn(0.75f, 1.75f),
                            onValueChange = { raw ->
                                val stepped = (raw * 20f).roundToInt() / 20f
                                onSelectSubtitleScale(stepped.coerceIn(0.75f, 1.75f))
                            },
                            valueRange = 0.75f..1.75f
                        )
                    }
                }
            }

            Surface(
                shape = AppShapes.Card,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.video_subtitles_external),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (externalSubtitleName.isNotBlank()) {
                        Surface(
                            shape = AppShapes.Large,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = externalSubtitleName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onRemoveExternalSubtitle,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.video_subtitles_remove_external),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = onImportSubtitleClick,
                        shape = AppShapes.Pill,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.video_subtitles_import))
                    }
                }
            }

            Text(
                text = stringResource(R.string.video_subtitles_embedded),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            SheetOptionRow(
                title = stringResource(R.string.video_subtitles_off),
                subtitle = null,
                selected = !subtitleEnabled,
                onClick = { onToggleSubtitles(false) }
            )

            if (textTrackEntries.isEmpty()) {
                Text(
                    text = stringResource(R.string.video_subtitles_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            } else {
                textTrackEntries.forEach { (group, trackIndex, ordinal) ->
                    val format = group.getTrackFormat(trackIndex)
                    val title = formatTrackPrimaryLabel(
                        language = format.language,
                        label = format.label,
                        fallback = stringResource(R.string.video_audio_track_default, ordinal)
                    )
                    val mime = format.sampleMimeType?.substringAfter("/")?.uppercase(Locale.US)
                    SheetOptionRow(
                        title = title,
                        subtitle = mime,
                        selected = subtitleEnabled && group.isTrackSelected(trackIndex),
                        onClick = { onSelectTextTrack(group, trackIndex) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoBookmarksSheet(
    bookmarks: List<VideoBookmark>,
    onSeekToBookmark: (VideoBookmark) -> Unit,
    onAddCurrentMoment: () -> Unit,
    onEditBookmark: (VideoBookmark) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onAnalyzeBookmarkFrame: (VideoBookmark) -> Unit,
    onDismiss: () -> Unit
) {
    val sorted = remember(bookmarks) { bookmarks.sortedBy { it.positionMs } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bookmarks,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.video_bookmarks_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                FilledTonalButton(
                    onClick = onAddCurrentMoment,
                    shape = AppShapes.Pill
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.video_bookmark_add))
                }
            }

            if (sorted.isEmpty()) {
                Surface(
                    shape = AppShapes.Card,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.video_bookmarks_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                sorted.forEach { bookmark ->
                    Surface(
                        shape = AppShapes.Large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppShapes.Large)
                            .clickable { onSeekToBookmark(bookmark) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = AppShapes.Pill,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = GalleryFormatters.formatDuration(bookmark.positionMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }

                            Text(
                                text = bookmark.note.ifBlank {
                                    GalleryFormatters.formatDuration(bookmark.positionMs)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onAnalyzeBookmarkFrame(bookmark) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = stringResource(R.string.video_bookmark_analyze_frame),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onEditBookmark(bookmark) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = stringResource(R.string.video_bookmark_edit),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteBookmark(bookmark.id) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.video_bookmark_delete),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookmarkEditorDialog(
    state: BookmarkEditorState,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var note by remember(state) { mutableStateOf(state.initialNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppShapes.Dialog,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(
                        if (state.editingBookmarkId == null) {
                            R.string.video_bookmark_add_title
                        } else {
                            R.string.video_bookmark_edit_title
                        }
                    ),
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = AppShapes.Pill,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = GalleryFormatters.formatDuration(state.positionMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        },
        text = {
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.video_bookmark_note_label)) },
                placeholder = { Text(stringResource(R.string.video_bookmark_note_placeholder)) },
                minLines = 2,
                maxLines = 4,
                shape = AppShapes.Input,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(note.trim()) },
                enabled = note.isNotBlank(),
                shape = AppShapes.Pill
            ) {
                Text(stringResource(R.string.video_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun SheetOptionRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = AppShapes.Large,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.Large)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

private fun buildExoMediaItem(
    context: Context,
    videoUri: Uri,
    externalSubtitleUri: String,
    externalSubtitleName: String
): ExoMediaItem {
    val builder = androidx.media3.common.MediaItem.Builder().setUri(videoUri)
    if (externalSubtitleUri.isNotBlank()) {
        val parsedSubUri = Uri.parse(externalSubtitleUri)
        val mimeType = detectSubtitleMimeType(context, externalSubtitleName, parsedSubUri)
        val subtitleConfig = androidx.media3.common.MediaItem.SubtitleConfiguration.Builder(parsedSubUri)
            .setMimeType(mimeType)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .setLabel(externalSubtitleName.ifBlank { parsedSubUri.lastPathSegment.orEmpty() })
            .build()
        builder.setSubtitleConfigurations(listOf(subtitleConfig))
    }
    return builder.build()
}

private fun detectSubtitleMimeType(context: Context, fileName: String, uri: Uri): String {
    val candidateName = fileName.ifBlank { uri.lastPathSegment.orEmpty() }.lowercase(Locale.US)
    return when {
        candidateName.endsWith(".srt") -> MimeTypes.APPLICATION_SUBRIP
        candidateName.endsWith(".vtt") -> MimeTypes.TEXT_VTT
        candidateName.endsWith(".ass") || candidateName.endsWith(".ssa") -> MimeTypes.TEXT_SSA
        else -> {
            when (context.contentResolver.getType(uri)?.lowercase(Locale.US)) {
                "text/vtt" -> MimeTypes.TEXT_VTT
                "text/x-ssa", "text/x-ass" -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
        }
    }
}

private fun resolveDocumentDisplayName(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val colIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (colIndex >= 0) {
                    val name = cursor.getString(colIndex)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/').orEmpty()
}

private fun Tracks.hasTrackType(trackType: Int): Boolean =
    groups.any { it.type == trackType && it.length > 0 }

private fun formatTrackPrimaryLabel(language: String?, label: String?, fallback: String): String {
    val displayLang = language
        ?.takeIf { it.isNotBlank() && !it.equals(C.LANGUAGE_UNDETERMINED, ignoreCase = true) }
        ?.let { tag ->
            Locale.forLanguageTag(tag).getDisplayLanguage(Locale.getDefault())
                .takeIf { it.isNotBlank() }
        }
    val cleanLabel = label?.trim().orEmpty()
    return when {
        !displayLang.isNullOrBlank() && cleanLabel.isNotEmpty() && !cleanLabel.equals(displayLang, ignoreCase = true) ->
            "$displayLang · $cleanLabel"
        !displayLang.isNullOrBlank() -> displayLang
        cleanLabel.isNotEmpty() -> cleanLabel
        else -> fallback
    }
}

private fun formatSpeedNumber(speed: Float): String {
    val hundredths = (speed * 100f).roundToInt()
    return if (hundredths % 10 != 0) {
        String.format(Locale.US, "%.2f", speed)
    } else {
        String.format(Locale.US, "%.1f", speed)
    }
}

internal tailrec fun Context.findHostingActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostingActivity()
    else -> null
}
