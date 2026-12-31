package app.flameproject.gallery.data.editor

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

private const val VIDEO_STATE_EPSILON = 1e-4f
private const val AUDIO_VOLUME_EPSILON = 0.01f
private const val SPEED_EPSILON = 0.01f
private const val MIN_CROP_NORM_SPAN = 1e-3f

data class VideoMetadata(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int = 0,
    val hasAudio: Boolean = true
) {
    private val normalizedRotation: Int
        get() = ((rotationDegrees % 360) + 360) % 360

    private val isQuarterRotated: Boolean
        get() = normalizedRotation == 90 || normalizedRotation == 270

    val displayWidth: Int
        get() = if (isQuarterRotated) height else width

    val displayHeight: Int
        get() = if (isQuarterRotated) width else height

    val aspectRatio: Float
        get() = if (displayWidth > 0 && displayHeight > 0) {
            displayWidth.toFloat() / displayHeight.toFloat()
        } else {
            16f / 9f
        }
}

enum class VideoResolutionCap(val shortSidePx: Int?) {
    ORIGINAL(null),
    P1080(1080),
    P720(720)
}

enum class VideoCodecPreference(val mimeType: String) {
    H264("video/avc"),
    H265("video/hevc")
}

enum class VideoExportFormat {
    MP4,
    GIF
}

data class VideoSaveOptions(
    val overwriteOriginal: Boolean = false,
    val format: VideoExportFormat = VideoExportFormat.MP4,
    val resolutionCap: VideoResolutionCap = VideoResolutionCap.ORIGINAL,
    val codec: VideoCodecPreference = VideoCodecPreference.H264,
    val gifFps: Int = DEFAULT_GIF_FPS
) {
    companion object {
        const val MIN_GIF_FPS = 6
        const val MAX_GIF_FPS = 15
        const val DEFAULT_GIF_FPS = 10
    }
}

data class VideoEditState(
    val sourceDurationMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val crop: CropTransformState = CropTransformState(),
    val speed: Float = 1f,
    val muted: Boolean = false,
    val volume: Float = 1f,
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val filter: PhotoFilterPreset = PhotoFilterPreset.ORIGINAL,
    val filterStrength: Float = 1f,
    val overlays: List<OverlayLayer> = emptyList()
) {
    private val safeSourceDurationMs: Long
        get() = sourceDurationMs.coerceAtLeast(0L)

    private val rawEndMs: Long
        get() = when {
            safeSourceDurationMs <= 0L -> 0L
            trimEndMs <= 0L -> safeSourceDurationMs
            else -> trimEndMs.coerceIn(0L, safeSourceDurationMs)
        }

    val effectiveTrimStartMs: Long
        get() {
            if (safeSourceDurationMs <= 0L) return 0L
            val minSpan = min(MIN_TRIM_SPAN_MS, safeSourceDurationMs)
            val maxStart = (safeSourceDurationMs - minSpan).coerceAtLeast(0L)
            val clampedStart = trimStartMs.coerceIn(0L, maxStart)
            return if (rawEndMs - clampedStart < minSpan) {
                (rawEndMs - minSpan).coerceIn(0L, maxStart)
            } else {
                clampedStart
            }
        }

    val effectiveTrimEndMs: Long
        get() {
            if (safeSourceDurationMs <= 0L) return 0L
            val minSpan = min(MIN_TRIM_SPAN_MS, safeSourceDurationMs)
            val start = effectiveTrimStartMs
            val minEnd = (start + minSpan).coerceAtMost(safeSourceDurationMs)
            return rawEndMs.coerceIn(minEnd, safeSourceDurationMs)
        }

    val trimmedDurationMs: Long
        get() = (effectiveTrimEndMs - effectiveTrimStartMs).coerceAtLeast(0L)

    val outputDurationMs: Long
        get() {
            val trimmed = trimmedDurationMs
            if (trimmed <= 0L) return 0L
            val clampedSpeed = speed.coerceIn(MIN_SPEED, MAX_SPEED)
            return (trimmed.toDouble() / clampedSpeed.toDouble()).roundToLong().coerceAtLeast(1L)
        }

    val isTrimmed: Boolean
        get() = safeSourceDurationMs > 0L &&
            (effectiveTrimStartMs > 0L || effectiveTrimEndMs < safeSourceDurationMs)

    val hasColorEdits: Boolean
        get() = abs(brightness) > VIDEO_STATE_EPSILON ||
            abs(contrast) > VIDEO_STATE_EPSILON ||
            abs(saturation) > VIDEO_STATE_EPSILON ||
            (filter != PhotoFilterPreset.ORIGINAL && filterStrength > VIDEO_STATE_EPSILON)

    val hasVisualEdits: Boolean
        get() = !crop.isDefault || hasColorEdits || overlays.isNotEmpty()

    val hasAudioEdits: Boolean
        get() = muted || abs(volume - 1f) > AUDIO_VOLUME_EPSILON

    val hasSpeedChange: Boolean
        get() = abs(speed - 1f) > SPEED_EPSILON

    val isModified: Boolean
        get() = isTrimmed || hasVisualEdits || hasAudioEdits || hasSpeedChange

    val hasAnimatedGifSticker: Boolean
        get() = overlays.any { it is StickerLayer && it.isAnimatedGif }

    /**
     * Returns true when MP4 export can bypass video/audio transcoding and transmux directly.
     * In fast-transmux mode, the exporter leaves the output video MIME unset so the original stream
     * passes through untouched; choosing H.265 explicitly forces a transcode pass.
     */
    fun canFastTransmux(options: VideoSaveOptions): Boolean {
        return options.format == VideoExportFormat.MP4 &&
            options.resolutionCap == VideoResolutionCap.ORIGINAL &&
            options.codec == VideoCodecPreference.H264 &&
            !hasVisualEdits &&
            !hasSpeedChange &&
            !muted &&
            abs(volume - 1f) <= AUDIO_VOLUME_EPSILON
    }

    /**
     * Enforces copy-only export for GIF format and clamps GIF frame rate to supported bounds.
     */
    fun effectiveSaveOptions(requested: VideoSaveOptions): VideoSaveOptions {
        val clampedFps = requested.gifFps.coerceIn(
            VideoSaveOptions.MIN_GIF_FPS,
            VideoSaveOptions.MAX_GIF_FPS
        )
        return if (requested.format == VideoExportFormat.GIF) {
            requested.copy(
                overwriteOriginal = false,
                gifFps = clampedFps
            )
        } else {
            requested.copy(gifFps = clampedFps)
        }
    }

    fun toColorAdjustState(): ColorAdjustState {
        return ColorAdjustState(
            brightness = brightness.coerceIn(-1f, 1f),
            contrast = contrast.coerceIn(-1f, 1f),
            saturation = saturation.coerceIn(-1f, 1f)
        )
    }

    fun toPhotoEditStateForFrame(): PhotoEditState {
        return PhotoEditState(
            crop = crop,
            adjust = toColorAdjustState(),
            filter = filter,
            filterStrength = filterStrength.coerceIn(0f, 1f),
            overlays = overlays
        )
    }

    companion object {
        const val MIN_TRIM_SPAN_MS = 300L
        const val MIN_SPEED = 0.25f
        const val MAX_SPEED = 4f
        val SPEED_PRESETS: List<Float> = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 4f)

        fun initialFor(durationMs: Long): VideoEditState {
            val safe = durationMs.coerceAtLeast(0L)
            return VideoEditState(
                sourceDurationMs = safe,
                trimStartMs = 0L,
                trimEndMs = safe
            )
        }
    }
}

data class VideoEditHistory(
    val current: VideoEditState = VideoEditState(),
    private val undoStack: List<VideoEditState> = emptyList(),
    private val redoStack: List<VideoEditState> = emptyList()
) {
    val canUndo: Boolean
        get() = undoStack.isNotEmpty()

    val canRedo: Boolean
        get() = redoStack.isNotEmpty()

    fun push(next: VideoEditState, maxDepth: Int = DEFAULT_MAX_HISTORY): VideoEditHistory {
        if (next == current) return this
        val limit = maxDepth.coerceAtLeast(1)
        val nextUndo = (undoStack + current).let { stack ->
            if (stack.size > limit) stack.takeLast(limit) else stack
        }
        return VideoEditHistory(
            current = next,
            undoStack = nextUndo,
            redoStack = emptyList()
        )
    }

    fun undo(): VideoEditHistory {
        if (undoStack.isEmpty()) return this
        return VideoEditHistory(
            current = undoStack.last(),
            undoStack = undoStack.dropLast(1),
            redoStack = redoStack + current
        )
    }

    fun redo(): VideoEditHistory {
        if (redoStack.isEmpty()) return this
        return VideoEditHistory(
            current = redoStack.last(),
            undoStack = undoStack + current,
            redoStack = redoStack.dropLast(1)
        )
    }

    /**
     * Resets all edits back to the clean initial state for the current video duration.
     * When [clearHistory] is false, the reset is recorded so it can be undone.
     */
    fun reset(clearHistory: Boolean = false): VideoEditHistory {
        val initial = VideoEditState.initialFor(current.sourceDurationMs)
        if (clearHistory) return VideoEditHistory(current = initial)
        return if (current == initial) this else push(initial)
    }

    companion object {
        const val DEFAULT_MAX_HISTORY = 50

        fun initialFor(durationMs: Long): VideoEditHistory {
            return VideoEditHistory(current = VideoEditState.initialFor(durationMs))
        }
    }
}

/**
 * Converts normalized top-left-origin crop coordinates `[0..1]` into OpenGL NDC bounds
 * `[ndcLeft, ndcRight, ndcBottom, ndcTop]` (`[-1..1]`, y-up) expected by Media3 `Crop`.
 */
fun computeNormalizedCropNdc(crop: CropTransformState): FloatArray {
    val cl = crop.cropLeft.coerceIn(0f, 1f)
    val cr = crop.cropRight.coerceIn(0f, 1f)
    val ct = crop.cropTop.coerceIn(0f, 1f)
    val cb = crop.cropBottom.coerceIn(0f, 1f)

    var rawLeft = min(cl, cr)
    var rawRight = max(cl, cr)
    if (rawRight - rawLeft < MIN_CROP_NORM_SPAN) {
        rawRight = (rawLeft + MIN_CROP_NORM_SPAN).coerceAtMost(1f)
        rawLeft = (rawRight - MIN_CROP_NORM_SPAN).coerceAtLeast(0f)
    }

    var rawTop = min(ct, cb)
    var rawBottom = max(ct, cb)
    if (rawBottom - rawTop < MIN_CROP_NORM_SPAN) {
        rawBottom = (rawTop + MIN_CROP_NORM_SPAN).coerceAtMost(1f)
        rawTop = (rawBottom - MIN_CROP_NORM_SPAN).coerceAtLeast(0f)
    }

    val ndcLeft = rawLeft * 2f - 1f
    val ndcRight = rawRight * 2f - 1f
    val ndcBottom = 1f - rawBottom * 2f
    val ndcTop = 1f - rawTop * 2f
    return floatArrayOf(ndcLeft, ndcRight, ndcBottom, ndcTop)
}

/**
 * Builds a 16-float column-major OpenGL 4x4 RGB matrix for Media3 `RgbMatrix` operating on
 * normalized `[0..1]` RGB vectors, matching `PhotoEffectsDsp` evaluation order:
 * brightness -> contrast -> saturation -> color filter.
 */
fun buildCombinedColorMatrix4x4(
    filter: PhotoFilterPreset,
    filterStrength: Float,
    brightness: Float,
    contrast: Float,
    saturation: Float
): FloatArray {
    var combined = createIdentityMat4()

    val brightClamped = brightness.coerceIn(-1f, 1f)
    if (abs(brightClamped) > VIDEO_STATE_EPSILON) {
        val gain = 1f + brightClamped * 0.25f
        val offset = (brightClamped * 68f) / 255f
        val brightMat = floatArrayOf(
            gain, 0f, 0f, 0f,
            0f, gain, 0f, 0f,
            0f, 0f, gain, 0f,
            offset, offset, offset, 1f
        )
        combined = multiplyMat4ColumnMajor(brightMat, combined)
    }

    val contrastClamped = contrast.coerceIn(-1f, 1f)
    if (abs(contrastClamped) > VIDEO_STATE_EPSILON) {
        val contrastScale = if (contrastClamped >= 0f) {
            1f + contrastClamped * 0.85f
        } else {
            1f + contrastClamped * 0.65f
        }
        val pivot = 128f / 255f
        val offset = pivot * (1f - contrastScale)
        val contrastMat = floatArrayOf(
            contrastScale, 0f, 0f, 0f,
            0f, contrastScale, 0f, 0f,
            0f, 0f, contrastScale, 0f,
            offset, offset, offset, 1f
        )
        combined = multiplyMat4ColumnMajor(contrastMat, combined)
    }

    val satScale = (1f + saturation.coerceIn(-1f, 1f)).coerceIn(0f, 2f)
    if (abs(satScale - 1f) > VIDEO_STATE_EPSILON) {
        val invSat = 1f - satScale
        val lr = invSat * 0.299f
        val lg = invSat * 0.587f
        val lb = invSat * 0.114f
        val satMat = floatArrayOf(
            lr + satScale, lr, lr, 0f,
            lg, lg + satScale, lg, 0f,
            lb, lb, lb + satScale, 0f,
            0f, 0f, 0f, 1f
        )
        combined = multiplyMat4ColumnMajor(satMat, combined)
    }

    val clampedStrength = filterStrength.coerceIn(0f, 1f)
    if (filter != PhotoFilterPreset.ORIGINAL && clampedStrength > VIDEO_STATE_EPSILON) {
        val m20 = PhotoEffectsDsp.buildFilterColorMatrix(filter, clampedStrength)
        val filterMat = floatArrayOf(
            m20[0], m20[5], m20[10], 0f,
            m20[1], m20[6], m20[11], 0f,
            m20[2], m20[7], m20[12], 0f,
            m20[4] / 255f, m20[9] / 255f, m20[14] / 255f, 1f
        )
        combined = multiplyMat4ColumnMajor(filterMat, combined)
    }

    return combined
}

private fun createIdentityMat4(): FloatArray {
    return floatArrayOf(
        1f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f,
        0f, 0f, 1f, 0f,
        0f, 0f, 0f, 1f
    )
}

private fun multiplyMat4ColumnMajor(lhs: FloatArray, rhs: FloatArray): FloatArray {
    val out = FloatArray(16)
    for (col in 0 until 4) {
        val colOffset = col * 4
        for (row in 0 until 4) {
            out[colOffset + row] =
                lhs[row] * rhs[colOffset] +
                lhs[4 + row] * rhs[colOffset + 1] +
                lhs[8 + row] * rhs[colOffset + 2] +
                lhs[12 + row] * rhs[colOffset + 3]
        }
    }
    return out
}
