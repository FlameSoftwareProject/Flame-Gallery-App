package app.flameproject.gallery.ui.screens.editor

import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LastPage
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.FirstPage
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Gif
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Rotate90DegreesCcw
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.flameproject.gallery.R
import app.flameproject.gallery.data.editor.CropAspectPreset
import app.flameproject.gallery.data.editor.CropTransformState
import app.flameproject.gallery.data.editor.PhotoFilterPreset
import app.flameproject.gallery.data.editor.VideoCodecPreference
import app.flameproject.gallery.data.editor.VideoEditState
import app.flameproject.gallery.data.editor.VideoExportFormat
import app.flameproject.gallery.data.editor.VideoResolutionCap
import app.flameproject.gallery.data.editor.VideoSaveOptions
import app.flameproject.gallery.data.local.VideoBookmark
import app.flameproject.gallery.ui.GalleryFormatters
import app.flameproject.gallery.ui.components.consumeHorizontalNestedScroll
import app.flameproject.gallery.ui.components.horizontalFadingEdge
import app.flameproject.gallery.ui.motion.AppMotion
import app.flameproject.gallery.ui.motion.bounceClickable
import app.flameproject.gallery.ui.theme.AppShapes
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class VideoEditorTab {
    TRIM,
    CROP,
    SPEED,
    COLOR,
    STICKERS,
    TEXT
}

enum class VideoColorSubMode {
    FILTERS,
    ADJUST
}

@StringRes
internal fun VideoEditorTab.labelRes(): Int = when (this) {
    VideoEditorTab.TRIM -> R.string.video_editor_tab_trim
    VideoEditorTab.CROP -> R.string.editor_tab_crop
    VideoEditorTab.SPEED -> R.string.video_editor_tab_speed
    VideoEditorTab.COLOR -> R.string.editor_tab_filters
    VideoEditorTab.STICKERS -> R.string.editor_tab_stickers
    VideoEditorTab.TEXT -> R.string.editor_tab_text
}

internal fun VideoEditorTab.icon(): ImageVector = when (this) {
    VideoEditorTab.TRIM -> Icons.Rounded.ContentCut
    VideoEditorTab.CROP -> Icons.Rounded.Crop
    VideoEditorTab.SPEED -> Icons.Rounded.Speed
    VideoEditorTab.COLOR -> Icons.Rounded.FilterVintage
    VideoEditorTab.STICKERS -> Icons.Rounded.AddPhotoAlternate
    VideoEditorTab.TEXT -> Icons.Rounded.Title
}

internal fun formatVideoTimeTenths(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalTenths = safeMs / 100L
    val tenths = totalTenths % 10L
    val totalSeconds = totalTenths / 10L
    val seconds = totalSeconds % 60L
    val minutes = (totalSeconds / 60L) % 60L
    val hours = totalSeconds / 3600L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d.%d", hours, minutes, seconds, tenths)
    } else {
        String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
    }
}

internal fun formatVideoSpeedLabel(speed: Float): String {
    val roundedInt = speed.roundToInt()
    if (abs(speed - roundedInt.toFloat()) < 0.005f) {
        return "${roundedInt}x"
    }
    val text = String.format(Locale.US, "%.2f", speed).trimEnd('0').trimEnd('.')
    return "${text}x"
}

private enum class TrimDragMode {
    NONE,
    LEFT_HANDLE,
    RIGHT_HANDLE,
    PLAYHEAD
}

private val VIDEO_ADJUST_PARAMS = listOf(
    AdjustParam.BRIGHTNESS,
    AdjustParam.CONTRAST,
    AdjustParam.SATURATION
)

private val VIDEO_GIF_FPS_PRESETS = listOf(6, 10, 12, 15)

// -----------------------------------------------------------------------------
// 1. Trim, Filmstrip Scrubber, Bookmarks & Frame Extract Panel
// -----------------------------------------------------------------------------

@Composable
fun VideoTrimPanel(
    sourceDurationMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    playheadMs: Long,
    filmstripFrames: List<Bitmap>,
    bookmarks: List<VideoBookmark>,
    isExtractingFrame: Boolean,
    onScrubActiveChange: (Boolean) -> Unit,
    onSeekLive: (Long) -> Unit,
    onCommitTrim: (startMs: Long, endMs: Long) -> Unit,
    onSetStartAtPlayhead: () -> Unit,
    onSetEndAtPlayhead: () -> Unit,
    onJumpToBookmark: (Long) -> Unit,
    onExtractFrame: () -> Unit
) {
    var previewStartMs by remember { mutableStateOf<Long?>(null) }
    var previewEndMs by remember { mutableStateOf<Long?>(null) }

    val shownStartMs = previewStartMs ?: trimStartMs
    val shownEndMs = previewEndMs ?: trimEndMs
    val shownSpanMs = (shownEndMs - shownStartMs).coerceAtLeast(0L)
    val minSpanMs = min(VideoEditState.MIN_TRIM_SPAN_MS, sourceDurationMs.coerceAtLeast(0L))

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Range + duration readout + high-contrast Save frame CTA
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${formatVideoTimeTenths(shownStartMs)} – ${formatVideoTimeTenths(shownEndMs)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = AppShapes.Pill,
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = stringResource(
                            R.string.video_editor_trim_duration,
                            formatVideoTimeTenths(shownSpanMs)
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            Button(
                onClick = onExtractFrame,
                enabled = !isExtractingFrame && sourceDurationMs > 0L,
                shape = AppShapes.Pill,
                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 6.dp),
                modifier = Modifier.height(38.dp)
            ) {
                if (isExtractingFrame) {
                    LoadingIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.video_editor_extract_frame),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        VideoFilmstripTrimmer(
            sourceDurationMs = sourceDurationMs,
            trimStartMs = trimStartMs,
            trimEndMs = trimEndMs,
            playheadMs = playheadMs,
            filmstripFrames = filmstripFrames,
            onDragPreview = { start, end ->
                previewStartMs = start
                previewEndMs = end
            },
            onScrubActiveChange = onScrubActiveChange,
            onSeekLive = onSeekLive,
            onCommitTrim = { start, end ->
                previewStartMs = null
                previewEndMs = null
                onCommitTrim(start, end)
            }
        )

        // Precision cut actions at current playhead (non-scrolling)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EditorActionPill(
                icon = Icons.Rounded.FirstPage,
                label = stringResource(R.string.video_editor_trim_set_start),
                enabled = sourceDurationMs > minSpanMs && playheadMs <= trimEndMs - minSpanMs,
                onClick = onSetStartAtPlayhead
            )
            EditorActionPill(
                icon = Icons.AutoMirrored.Rounded.LastPage,
                label = stringResource(R.string.video_editor_trim_set_end),
                enabled = sourceDurationMs > minSpanMs && playheadMs >= trimStartMs + minSpanMs,
                onClick = onSetEndAtPlayhead
            )
        }

        if (bookmarks.isNotEmpty()) {
            val bookmarkScroll = rememberScrollState()
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.video_editor_trim_bookmarks_title),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .consumeHorizontalNestedScroll()
                        .horizontalFadingEdge(bookmarkScroll)
                        .horizontalScroll(bookmarkScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (bookmark in bookmarks) {
                        Surface(
                            shape = AppShapes.Pill,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(AppShapes.Pill)
                                .border(
                                    width = 1.dp,
                                    color = Color.White.copy(alpha = 0.10f),
                                    shape = AppShapes.Pill
                                )
                                .bounceClickable(
                                    minScale = 0.95f,
                                    onClick = { onJumpToBookmark(bookmark.positionMs) }
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmark,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = GalleryFormatters.formatDuration(bookmark.positionMs),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (bookmark.note.isNotBlank()) {
                                    Text(
                                        text = bookmark.note,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 128.dp)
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
private fun VideoFilmstripTrimmer(
    sourceDurationMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    playheadMs: Long,
    filmstripFrames: List<Bitmap>,
    onDragPreview: (startMs: Long?, endMs: Long?) -> Unit,
    onScrubActiveChange: (Boolean) -> Unit,
    onSeekLive: (Long) -> Unit,
    onCommitTrim: (startMs: Long, endMs: Long) -> Unit
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val trackBgColor = MaterialTheme.colorScheme.surfaceContainerHigh

    val handleWidthPx = with(density) { 18.dp.toPx() }
    val touchSlopPx = with(density) { 34.dp.toPx() }
    val cornerRadiusPx = with(density) { 14.dp.toPx() }
    val borderThickPx = with(density) { 3.5.dp.toPx() }

    val imageBitmaps = remember(filmstripFrames) {
        filmstripFrames.mapNotNull { bmp ->
            if (!bmp.isRecycled) bmp.asImageBitmap() else null
        }
    }

    var dragMode by remember { mutableStateOf(TrimDragMode.NONE) }
    var localStartMs by remember { mutableLongStateOf(trimStartMs) }
    var localEndMs by remember { mutableLongStateOf(trimEndMs) }
    var localPlayheadMs by remember { mutableLongStateOf(playheadMs) }

    val latestDurationMs by rememberUpdatedState(sourceDurationMs)
    val latestTrimStartMs by rememberUpdatedState(trimStartMs)
    val latestTrimEndMs by rememberUpdatedState(trimEndMs)
    val latestPlayheadMs by rememberUpdatedState(playheadMs)
    val latestOnDragPreview by rememberUpdatedState(onDragPreview)
    val latestOnScrubActive by rememberUpdatedState(onScrubActiveChange)
    val latestOnSeekLive by rememberUpdatedState(onSeekLive)
    val latestOnCommitTrim by rememberUpdatedState(onCommitTrim)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val duration = latestDurationMs
                    if (duration <= 0L) return@awaitEachGesture

                    val trackLeft = handleWidthPx
                    val trackRight = (size.width - handleWidthPx).coerceAtLeast(trackLeft + 1f)
                    val trackWidth = (trackRight - trackLeft).coerceAtLeast(1f)
                    val minSpan = min(VideoEditState.MIN_TRIM_SPAN_MS, duration)

                    fun msToX(ms: Long): Float =
                        trackLeft + (ms.coerceIn(0L, duration).toFloat() / duration.toFloat()) * trackWidth

                    fun xToMs(x: Float): Long {
                        val frac = ((x - trackLeft) / trackWidth).coerceIn(0f, 1f)
                        return (frac * duration.toDouble()).roundToLong().coerceIn(0L, duration)
                    }

                    val initialStart = latestTrimStartMs.coerceIn(0L, duration)
                    val initialEnd = latestTrimEndMs.coerceIn(initialStart, duration)
                    val startCenterX = msToX(initialStart) - handleWidthPx * 0.5f
                    val endCenterX = msToX(initialEnd) + handleWidthPx * 0.5f
                    val distLeft = abs(down.position.x - startCenterX)
                    val distRight = abs(down.position.x - endCenterX)

                    val mode = when {
                        distLeft <= touchSlopPx && distLeft <= distRight -> TrimDragMode.LEFT_HANDLE
                        distRight <= touchSlopPx -> TrimDragMode.RIGHT_HANDLE
                        else -> TrimDragMode.PLAYHEAD
                    }

                    dragMode = mode
                    localStartMs = initialStart
                    localEndMs = initialEnd
                    localPlayheadMs = latestPlayheadMs.coerceIn(0L, duration)
                    latestOnScrubActive(true)
                    down.consume()

                    if (mode == TrimDragMode.LEFT_HANDLE || mode == TrimDragMode.RIGHT_HANDLE) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    } else {
                        val tappedMs = xToMs(down.position.x).coerceIn(initialStart, initialEnd)
                        localPlayheadMs = tappedMs
                        latestOnSeekLive(tappedMs)
                    }

                    var trimChanged = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            if (!change.pressed) break
                            if (change.positionChanged()) {
                                when (mode) {
                                    TrimDragMode.LEFT_HANDLE -> {
                                        val candidate = xToMs(change.position.x + handleWidthPx * 0.5f)
                                            .coerceIn(0L, (localEndMs - minSpan).coerceAtLeast(0L))
                                        if (candidate != localStartMs) {
                                            localStartMs = candidate
                                            localPlayheadMs = candidate
                                            trimChanged = true
                                            latestOnDragPreview(localStartMs, localEndMs)
                                            latestOnSeekLive(candidate)
                                        }
                                    }

                                    TrimDragMode.RIGHT_HANDLE -> {
                                        val candidate = xToMs(change.position.x - handleWidthPx * 0.5f)
                                            .coerceIn(
                                                (localStartMs + minSpan).coerceAtMost(duration),
                                                duration
                                            )
                                        if (candidate != localEndMs) {
                                            localEndMs = candidate
                                            localPlayheadMs = candidate
                                            trimChanged = true
                                            latestOnDragPreview(localStartMs, localEndMs)
                                            latestOnSeekLive(candidate)
                                        }
                                    }

                                    TrimDragMode.PLAYHEAD -> {
                                        val candidate = xToMs(change.position.x)
                                            .coerceIn(localStartMs, localEndMs)
                                        if (candidate != localPlayheadMs) {
                                            localPlayheadMs = candidate
                                            latestOnSeekLive(candidate)
                                        }
                                    }

                                    TrimDragMode.NONE -> Unit
                                }
                                change.consume()
                            }
                        }
                    } finally {
                        val finalMode = dragMode
                        val finalStart = localStartMs
                        val finalEnd = localEndMs
                        dragMode = TrimDragMode.NONE
                        latestOnScrubActive(false)
                        if (finalMode == TrimDragMode.LEFT_HANDLE || finalMode == TrimDragMode.RIGHT_HANDLE) {
                            if (trimChanged) {
                                latestOnCommitTrim(finalStart, finalEnd)
                            } else {
                                latestOnDragPreview(null, null)
                            }
                        }
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val duration = sourceDurationMs.coerceAtLeast(1L)
        val activeStart = if (dragMode != TrimDragMode.NONE) localStartMs else trimStartMs
        val activeEnd = if (dragMode != TrimDragMode.NONE) localEndMs else trimEndMs
        val activePlayhead = if (dragMode != TrimDragMode.NONE) localPlayheadMs else playheadMs

        val trackLeft = handleWidthPx
        val trackRight = (w - handleWidthPx).coerceAtLeast(trackLeft + 1f)
        val trackWidth = (trackRight - trackLeft).coerceAtLeast(1f)

        val startFrac = (activeStart.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
        val endFrac = (activeEnd.toFloat() / duration.toFloat()).coerceIn(startFrac, 1f)
        val playFrac = (activePlayhead.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

        val startX = trackLeft + startFrac * trackWidth
        val endX = trackLeft + endFrac * trackWidth
        val playX = trackLeft + playFrac * trackWidth

        // Rounded filmstrip background + tiled center-cropped thumbnails
        val trackClipPath = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(0f, 0f, w, h),
                    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx)
                )
            )
        }
        clipPath(trackClipPath) {
            drawRect(color = trackBgColor)

            if (imageBitmaps.isNotEmpty()) {
                val count = imageBitmaps.size
                val tileW = trackWidth / count.toFloat()
                clipRect(left = trackLeft, top = 0f, right = trackRight, bottom = h) {
                    for (i in 0 until count) {
                        val img = imageBitmaps[i]
                        val imgW = img.width
                        val imgH = img.height
                        if (imgW <= 0 || imgH <= 0) continue

                        val dstLeft = (trackLeft + i * tileW).roundToInt()
                        val dstRight = (trackLeft + (i + 1) * tileW).roundToInt()
                        val dstW = (dstRight - dstLeft).coerceAtLeast(1)
                        val dstH = ceil(h).toInt().coerceAtLeast(1)

                        val targetAspect = dstW.toFloat() / dstH.toFloat()
                        val srcAspect = imgW.toFloat() / imgH.toFloat()
                        val srcLeft: Int
                        val srcTop: Int
                        val srcW: Int
                        val srcH: Int
                        if (srcAspect > targetAspect) {
                            srcH = imgH
                            srcW = (imgH * targetAspect).roundToInt().coerceIn(1, imgW)
                            srcLeft = ((imgW - srcW) / 2).coerceAtLeast(0)
                            srcTop = 0
                        } else {
                            srcW = imgW
                            srcH = (imgW / targetAspect).roundToInt().coerceIn(1, imgH)
                            srcLeft = 0
                            srcTop = ((imgH - srcH) / 2).coerceAtLeast(0)
                        }

                        drawImage(
                            image = img,
                            srcOffset = IntOffset(srcLeft, srcTop),
                            srcSize = IntSize(srcW, srcH),
                            dstOffset = IntOffset(dstLeft, 0),
                            dstSize = IntSize(dstW, dstH)
                        )
                    }
                }
            }

            // Dimmed scrim outside the active trim range
            val scrimColor = Color.Black.copy(alpha = 0.64f)
            if (startX > 0f) {
                drawRect(
                    color = scrimColor,
                    topLeft = Offset.Zero,
                    size = Size(startX, h)
                )
            }
            if (endX < w) {
                drawRect(
                    color = scrimColor,
                    topLeft = Offset(endX, 0f),
                    size = Size(w - endX, h)
                )
            }
        }

        // Top and bottom bracket bars connecting handles
        drawRect(
            color = primaryColor,
            topLeft = Offset(startX, 0f),
            size = Size((endX - startX).coerceAtLeast(0f), borderThickPx)
        )
        drawRect(
            color = primaryColor,
            topLeft = Offset(startX, h - borderThickPx),
            size = Size((endX - startX).coerceAtLeast(0f), borderThickPx)
        )

        // Chunky left drag handle
        val handleCorner = CornerRadius(11.dp.toPx(), 11.dp.toPx())
        val leftHandlePath = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(startX - handleWidthPx, 0f, startX, h),
                    topLeft = handleCorner,
                    bottomLeft = handleCorner,
                    topRight = CornerRadius.Zero,
                    bottomRight = CornerRadius.Zero
                )
            )
        }
        drawPath(path = leftHandlePath, color = primaryColor)

        // Chunky right drag handle
        val rightHandlePath = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(endX, 0f, endX + handleWidthPx, h),
                    topLeft = CornerRadius.Zero,
                    bottomLeft = CornerRadius.Zero,
                    topRight = handleCorner,
                    bottomRight = handleCorner
                )
            )
        }
        drawPath(path = rightHandlePath, color = primaryColor)

        // Centered vertical grip bars inside both handles
        val gripHalfH = 9.dp.toPx()
        val gripStroke = 2.8.dp.toPx()
        val midY = h * 0.5f
        val leftGripX = startX - handleWidthPx * 0.5f
        val rightGripX = endX + handleWidthPx * 0.5f
        drawLine(
            color = onPrimaryColor,
            start = Offset(leftGripX, midY - gripHalfH),
            end = Offset(leftGripX, midY + gripHalfH),
            strokeWidth = gripStroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = onPrimaryColor,
            start = Offset(rightGripX, midY - gripHalfH),
            end = Offset(rightGripX, midY + gripHalfH),
            strokeWidth = gripStroke,
            cap = StrokeCap.Round
        )

        // Crisp white vertical playhead indicator with dark backing contrast
        val playInset = 3.dp.toPx()
        drawLine(
            color = Color.Black.copy(alpha = 0.55f),
            start = Offset(playX, playInset),
            end = Offset(playX, h - playInset),
            strokeWidth = 5.5.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White,
            start = Offset(playX, playInset),
            end = Offset(playX, h - playInset),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

// -----------------------------------------------------------------------------
// 2. Video Crop & Transform Panel
// -----------------------------------------------------------------------------

@Composable
fun VideoCropPanel(
    crop: CropTransformState,
    isExpanded: Boolean = false,
    onSelectAspect: (CropAspectPreset) -> Unit,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onFlipHorizontal: () -> Unit,
    onFlipVertical: () -> Unit
) {
    val aspectScroll = rememberScrollState()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedContent(
            targetState = isExpanded,
            transitionSpec = editorExpandLayoutSpec(),
            label = "VideoCropAspectLayout"
        ) { expanded ->
            if (expanded) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (rowPresets in CropAspectPreset.entries.chunked(4)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (preset in rowPresets) {
                                EditorPillChip(
                                    label = stringResource(preset.labelRes()),
                                    selected = crop.aspectPreset == preset,
                                    onClick = { onSelectAspect(preset) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(4 - rowPresets.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .consumeHorizontalNestedScroll()
                        .horizontalFadingEdge(aspectScroll)
                        .horizontalScroll(aspectScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (preset in CropAspectPreset.entries) {
                        EditorPillChip(
                            label = stringResource(preset.labelRes()),
                            selected = crop.aspectPreset == preset,
                            onClick = { onSelectAspect(preset) }
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EditorIconPill(
                icon = Icons.Rounded.Rotate90DegreesCcw,
                contentDescription = stringResource(R.string.editor_rotate_left),
                onClick = onRotateLeft,
                modifier = Modifier.weight(1f)
            )
            EditorIconPill(
                icon = Icons.Rounded.Rotate90DegreesCw,
                contentDescription = stringResource(R.string.editor_rotate_right),
                onClick = onRotateRight,
                modifier = Modifier.weight(1f)
            )
            EditorIconPill(
                icon = Icons.Rounded.Flip,
                contentDescription = stringResource(R.string.editor_flip_horizontal),
                highlighted = crop.flipHorizontal,
                onClick = onFlipHorizontal,
                modifier = Modifier.weight(1f)
            )
            EditorIconPill(
                icon = Icons.Rounded.SwapVert,
                contentDescription = stringResource(R.string.editor_flip_vertical),
                highlighted = crop.flipVertical,
                onClick = onFlipVertical,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 3. Speed & Audio Panel
// -----------------------------------------------------------------------------

@Composable
fun VideoSpeedAndAudioPanel(
    speed: Float,
    hasAudio: Boolean,
    muted: Boolean,
    volume: Float,
    onSelectSpeed: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onVolumePreview: (Float) -> Unit,
    onVolumeCommit: (Float) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.video_editor_speed_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (rowSpeeds in VideoEditState.SPEED_PRESETS.chunked(4)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (preset in rowSpeeds) {
                        EditorPillChip(
                            label = formatVideoSpeedLabel(preset),
                            selected = abs(speed - preset) < 0.01f,
                            onClick = { onSelectSpeed(preset) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(4 - rowSpeeds.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Text(
            text = stringResource(R.string.video_editor_audio_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (!hasAudio) {
            Text(
                text = stringResource(R.string.video_editor_no_audio_track),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EditorActionPill(
                    icon = if (muted) {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    },
                    label = stringResource(R.string.video_editor_mute),
                    highlighted = muted,
                    onClick = onToggleMute
                )
            }

            AnimatedVisibility(
                visible = !muted,
                enter = fadeIn(AppMotion.fastSpec()) + expandVertically(AppMotion.spatialSpec()),
                exit = fadeOut(AppMotion.fastSpec()) + shrinkVertically(AppMotion.spatialSpec())
            ) {
                EditorSliderRow(
                    label = stringResource(R.string.video_editor_volume),
                    valueText = stringResource(
                        R.string.editor_percent_format,
                        (volume * 100f).roundToInt()
                    ),
                    value = volume,
                    valueRange = 0f..2f,
                    isModified = abs(volume - 1f) > 0.01f,
                    onValueChange = onVolumePreview,
                    onValueChangeFinished = onVolumeCommit,
                    onResetValue = { onVolumeCommit(1f) }
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 4. Video Color Panel (Filters + Basic Adjust)
// -----------------------------------------------------------------------------

@Composable
fun VideoColorPanel(
    subMode: VideoColorSubMode,
    onSubModeChange: (VideoColorSubMode) -> Unit,
    selectedFilter: PhotoFilterPreset,
    filterStrength: Float,
    thumbnails: Map<PhotoFilterPreset, Bitmap>,
    selectedAdjustParam: AdjustParam,
    brightness: Float,
    contrast: Float,
    saturation: Float,
    isExpanded: Boolean = false,
    onSelectFilter: (PhotoFilterPreset) -> Unit,
    onFilterStrengthPreview: (Float) -> Unit,
    onFilterStrengthCommit: (Float) -> Unit,
    onSelectAdjustParam: (AdjustParam) -> Unit,
    onAdjustPreview: (AdjustParam, Float) -> Unit,
    onAdjustCommit: (AdjustParam, Float) -> Unit
) {
    val listState = rememberLazyListState()
    val effectiveAdjustParam = if (selectedAdjustParam in VIDEO_ADJUST_PARAMS) {
        selectedAdjustParam
    } else {
        AdjustParam.BRIGHTNESS
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AppShapes.Pill)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            EditorSegmentedTab(
                label = stringResource(R.string.video_editor_color_mode_filters),
                selected = subMode == VideoColorSubMode.FILTERS,
                onClick = { onSubModeChange(VideoColorSubMode.FILTERS) },
                modifier = Modifier.weight(1f)
            )
            EditorSegmentedTab(
                label = stringResource(R.string.video_editor_color_mode_adjust),
                selected = subMode == VideoColorSubMode.ADJUST,
                onClick = { onSubModeChange(VideoColorSubMode.ADJUST) },
                modifier = Modifier.weight(1f)
            )
        }

        AnimatedContent(
            targetState = subMode,
            transitionSpec = editorHorizontalSlideSpec { init, target ->
                target.ordinal - init.ordinal
            },
            label = "VideoColorSubModeSwitch"
        ) { mode ->
            if (mode == VideoColorSubMode.FILTERS) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnimatedContent(
                        targetState = isExpanded,
                        transitionSpec = editorExpandLayoutSpec(),
                        label = "VideoFiltersLayout"
                    ) { expanded ->
                        if (expanded) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                for (rowPresets in PhotoFilterPreset.entries.chunked(5)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        for (preset in rowPresets) {
                                            FilterPresetCard(
                                                preset = preset,
                                                isSelected = preset == selectedFilter,
                                                thumb = thumbnails[preset],
                                                onClick = { onSelectFilter(preset) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(5 - rowPresets.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyRow(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .consumeHorizontalNestedScroll()
                                    .horizontalFadingEdge(listState),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(PhotoFilterPreset.entries, key = { it.name }) { preset ->
                                    FilterPresetCard(
                                        preset = preset,
                                        isSelected = preset == selectedFilter,
                                        thumb = thumbnails[preset],
                                        onClick = { onSelectFilter(preset) },
                                        modifier = Modifier.width(68.dp)
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = selectedFilter != PhotoFilterPreset.ORIGINAL,
                        enter = fadeIn(AppMotion.fastSpec()) + expandVertically(AppMotion.spatialSpec()),
                        exit = fadeOut(AppMotion.fastSpec()) + shrinkVertically(AppMotion.spatialSpec())
                    ) {
                        EditorSliderRow(
                            label = stringResource(R.string.editor_filter_intensity),
                            valueText = stringResource(
                                R.string.editor_percent_format,
                                (filterStrength * 100f).roundToInt()
                            ),
                            value = filterStrength,
                            valueRange = 0f..1f,
                            isModified = abs(filterStrength - 1f) > 0.01f,
                            onValueChange = onFilterStrengthPreview,
                            onValueChangeFinished = onFilterStrengthCommit,
                            onResetValue = { onFilterStrengthCommit(1f) }
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (param in VIDEO_ADJUST_PARAMS) {
                            val currentVal = when (param) {
                                AdjustParam.BRIGHTNESS -> brightness
                                AdjustParam.CONTRAST -> contrast
                                AdjustParam.SATURATION -> saturation
                                else -> 0f
                            }
                            EditorPillChip(
                                label = stringResource(param.labelRes),
                                selected = effectiveAdjustParam == param,
                                showActiveDot = abs(currentVal) > 0.005f,
                                onClick = { onSelectAdjustParam(param) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = effectiveAdjustParam,
                        transitionSpec = editorHorizontalSlideSpec { init, target ->
                            target.ordinal - init.ordinal
                        },
                        label = "VideoAdjustSliderSwitch"
                    ) { param ->
                        val paramVal = when (param) {
                            AdjustParam.BRIGHTNESS -> brightness
                            AdjustParam.CONTRAST -> contrast
                            AdjustParam.SATURATION -> saturation
                            else -> 0f
                        }
                        val valueText = remember(paramVal) {
                            val scaled = (paramVal * 100f).roundToInt()
                            if (scaled > 0) "+$scaled" else "$scaled"
                        }
                        EditorSliderRow(
                            label = stringResource(param.labelRes),
                            valueText = valueText,
                            value = paramVal,
                            valueRange = -1f..1f,
                            isModified = abs(paramVal) > 0.005f,
                            onValueChange = { onAdjustPreview(param, it) },
                            onValueChangeFinished = { latest -> onAdjustCommit(param, latest) },
                            onResetValue = { onAdjustCommit(param, 0f) }
                        )
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 5. Video Export Bottom Sheet
// -----------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoSaveSheet(
    editState: VideoEditState,
    initialOptions: VideoSaveOptions,
    onDismiss: () -> Unit,
    onConfirmSave: (VideoSaveOptions) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var format by remember(initialOptions) { mutableStateOf(initialOptions.format) }
    var overwriteOriginal by remember(initialOptions) {
        mutableStateOf(
            if (initialOptions.format == VideoExportFormat.GIF) {
                false
            } else {
                initialOptions.overwriteOriginal
            }
        )
    }
    var resolutionCap by remember(initialOptions) { mutableStateOf(initialOptions.resolutionCap) }
    var codec by remember(initialOptions) { mutableStateOf(initialOptions.codec) }
    var gifFps by remember(initialOptions) {
        mutableStateOf(
            initialOptions.gifFps.coerceIn(
                VideoSaveOptions.MIN_GIF_FPS,
                VideoSaveOptions.MAX_GIF_FPS
            )
        )
    }

    val resolvedOptions = remember(editState, format, overwriteOriginal, resolutionCap, codec, gifFps) {
        editState.effectiveSaveOptions(
            VideoSaveOptions(
                overwriteOriginal = overwriteOriginal,
                format = format,
                resolutionCap = resolutionCap,
                codec = codec,
                gifFps = gifFps
            )
        )
    }
    val fastTransmuxAvailable = remember(editState, resolvedOptions) {
        editState.canFastTransmux(resolvedOptions)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.video_editor_save_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // Format selector: MP4 Video | Animated GIF
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.editor_save_format_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppShapes.Pill)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    EditorSegmentedTab(
                        label = stringResource(R.string.video_editor_save_format_mp4),
                        selected = format == VideoExportFormat.MP4,
                        onClick = { format = VideoExportFormat.MP4 },
                        modifier = Modifier.weight(1f)
                    )
                    EditorSegmentedTab(
                        label = stringResource(R.string.video_editor_save_format_gif),
                        selected = format == VideoExportFormat.GIF,
                        onClick = {
                            format = VideoExportFormat.GIF
                            overwriteOriginal = false
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (format == VideoExportFormat.GIF) {
                Surface(
                    shape = AppShapes.Large,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Gif,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.video_editor_save_gif_notice_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = stringResource(R.string.video_editor_save_gif_notice_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f)
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.video_editor_save_gif_fps_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (fps in VIDEO_GIF_FPS_PRESETS) {
                            EditorPillChip(
                                label = stringResource(R.string.video_editor_save_gif_fps_format, fps),
                                selected = gifFps == fps,
                                onClick = { gifFps = fps },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Destination selector (Overwrite disabled when exporting GIF)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.editor_save_mode_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppShapes.Pill)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    EditorSegmentedTab(
                        label = stringResource(R.string.editor_save_as_copy),
                        selected = !resolvedOptions.overwriteOriginal,
                        onClick = { overwriteOriginal = false },
                        modifier = Modifier.weight(1f)
                    )
                    EditorSegmentedTab(
                        label = stringResource(R.string.editor_save_overwrite),
                        selected = resolvedOptions.overwriteOriginal,
                        onClick = {
                            if (format != VideoExportFormat.GIF) {
                                overwriteOriginal = true
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .alpha(if (format == VideoExportFormat.GIF) 0.42f else 1f)
                    )
                }
            }

            if (format == VideoExportFormat.MP4) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.video_editor_save_resolution_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppShapes.Pill)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        EditorSegmentedTab(
                            label = stringResource(R.string.video_editor_save_res_original),
                            selected = resolutionCap == VideoResolutionCap.ORIGINAL,
                            onClick = { resolutionCap = VideoResolutionCap.ORIGINAL },
                            modifier = Modifier.weight(1f)
                        )
                        EditorSegmentedTab(
                            label = stringResource(R.string.video_editor_save_res_1080p),
                            selected = resolutionCap == VideoResolutionCap.P1080,
                            onClick = { resolutionCap = VideoResolutionCap.P1080 },
                            modifier = Modifier.weight(1f)
                        )
                        EditorSegmentedTab(
                            label = stringResource(R.string.video_editor_save_res_720p),
                            selected = resolutionCap == VideoResolutionCap.P720,
                            onClick = { resolutionCap = VideoResolutionCap.P720 },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.video_editor_save_codec_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppShapes.Pill)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        EditorSegmentedTab(
                            label = stringResource(R.string.video_editor_save_codec_h264),
                            selected = codec == VideoCodecPreference.H264,
                            onClick = { codec = VideoCodecPreference.H264 },
                            modifier = Modifier.weight(1f)
                        )
                        EditorSegmentedTab(
                            label = stringResource(R.string.video_editor_save_codec_h265),
                            selected = codec == VideoCodecPreference.H265,
                            onClick = { codec = VideoCodecPreference.H265 },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = fastTransmuxAvailable,
                    enter = fadeIn(AppMotion.fastSpec()) + expandVertically(AppMotion.spatialSpec()),
                    exit = fadeOut(AppMotion.fastSpec()) + shrinkVertically(AppMotion.spatialSpec())
                ) {
                    Surface(
                        shape = AppShapes.Large,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.video_editor_save_fast_trim_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            Button(
                onClick = { onConfirmSave(resolvedOptions) },
                shape = AppShapes.Pill,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        if (format == VideoExportFormat.GIF) {
                            R.string.video_editor_save_confirm_gif
                        } else {
                            R.string.video_editor_save_confirm_mp4
                        }
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
