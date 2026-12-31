package app.flameproject.gallery.data.editor

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.OptIn as AndroidxOptIn
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.OverlaySettings
import androidx.media3.common.SpeedParameters
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.Clock
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Crop
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultAssetLoaderFactory
import androidx.media3.transformer.DefaultDecoderFactory
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import app.flameproject.gallery.data.media.MediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

sealed interface VideoExportResult {
    data class Success(
        val savedUri: Uri?,
        val displayName: String,
        val format: VideoExportFormat,
        val savedAsCopy: Boolean
    ) : VideoExportResult

    data class NeedsWriteConsent(
        val intentSender: IntentSender
    ) : VideoExportResult

    data object Cancelled : VideoExportResult

    data class Failure(
        val message: String
    ) : VideoExportResult
}

/**
 * Thread-safe cancellation handle shared between the UI and an in-flight video export.
 */
class VideoExportController {
    private val cancelled = AtomicBoolean(false)
    private val lock = Any()
    private var cancelAction: (() -> Unit)? = null

    val isCancelled: Boolean
        get() = cancelled.get()

    fun cancel() {
        if (!cancelled.compareAndSet(false, true)) return
        val action = synchronized(lock) {
            val current = cancelAction
            cancelAction = null
            current
        }
        action?.invoke()
    }

    internal fun setCancelAction(action: (() -> Unit)?) {
        val invokeImmediately: Boolean
        synchronized(lock) {
            if (cancelled.get()) {
                cancelAction = null
                invokeImmediately = action != null
            } else {
                cancelAction = action
                invokeImmediately = false
            }
        }
        if (invokeImmediately) {
            action?.invoke()
        }
    }
}

/**
 * Exports edited videos as MP4 (via Jetpack Media3 Transformer) or animated GIF copies,
 * supporting non-destructive copies, scoped-storage overwrite consent, and clean cancellation.
 */
@AndroidxOptIn(UnstableApi::class)
object VideoEditExporter {

    private const val PROGRESS_POLL_INTERVAL_MS = 100L
    private const val OVERLAY_MAX_SIDE_PX = 1080
    private const val COPY_BUFFER_BYTES = 64 * 1024

    private const val MAX_GIF_DURATION_MS = 15_000L
    private const val MAX_GIF_FRAMES = 120
    private const val MAX_GIF_DIMENSION_PX = 480
    private const val GIF_WORKING_MAX_DIM_PX = 1080
    private const val MIN_GIF_DELAY_MS = 20

    private const val DEFAULT_SUBFOLDER = "FlameGallery"
    private const val DEFAULT_VIDEO_RELATIVE_PATH = "Movies/FlameGallery/"
    private val INVALID_FILE_CHARS_REGEX = Regex("""[\\/:*?"<>|\u0000-\u001F]""")

    private class ExportCancelledException : RuntimeException()

    private sealed interface TransformerOutcome {
        data class Completed(val result: ExportResult) : TransformerOutcome
        data class Failed(val exception: ExportException) : TransformerOutcome
        data object Cancelled : TransformerOutcome
    }

    suspend fun export(
        context: Context,
        sourceItem: MediaItem,
        editState: VideoEditState,
        stickerAssets: Map<String, LoadedStickerAsset>,
        requestedOptions: VideoSaveOptions,
        controller: VideoExportController = VideoExportController(),
        onProgress: (Float) -> Unit = {}
    ): VideoExportResult {
        val appContext = context.applicationContext
        return try {
            currentCoroutineContext().ensureActive()
            if (controller.isCancelled) return VideoExportResult.Cancelled

            onProgress(0.01f)
            val options = editState.effectiveSaveOptions(requestedOptions)

            when (options.format) {
                VideoExportFormat.GIF -> exportAnimatedGif(
                    context = appContext,
                    sourceItem = sourceItem,
                    editState = editState,
                    stickerAssets = stickerAssets,
                    options = options,
                    controller = controller,
                    onProgress = onProgress
                )

                VideoExportFormat.MP4 -> exportMp4(
                    context = appContext,
                    sourceItem = sourceItem,
                    editState = editState,
                    stickerAssets = stickerAssets,
                    options = options,
                    controller = controller,
                    onProgress = onProgress
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: ExportCancelledException) {
            VideoExportResult.Cancelled
        } catch (t: Throwable) {
            if (controller.isCancelled) {
                VideoExportResult.Cancelled
            } else {
                Log.e("VideoEditExporter", "Video export threw exception", t)
                VideoExportResult.Failure(t.message ?: t::class.java.simpleName)
            }
        }
    }

    private suspend fun exportMp4(
        context: Context,
        sourceItem: MediaItem,
        editState: VideoEditState,
        stickerAssets: Map<String, LoadedStickerAsset>,
        options: VideoSaveOptions,
        controller: VideoExportController,
        onProgress: (Float) -> Unit
    ): VideoExportResult {
        // Verify in-place write access before running a potentially long transcode.
        if (options.overwriteOriginal) {
            val consentOrError = withContext(Dispatchers.IO) {
                checkOverwriteWriteAccess(context, sourceItem.uri)
            }
            if (consentOrError != null) return consentOrError
        }

        if (controller.isCancelled) return VideoExportResult.Cancelled

        val shouldCapShortSide = resolveEffectiveShortSideCap(context, sourceItem, editState, options)
        val editedMediaItem = buildEditedMediaItem(
            sourceItem = sourceItem,
            editState = editState,
            stickerAssets = stickerAssets,
            shortSideCapPx = shouldCapShortSide
        )

        val tempFile = withContext(Dispatchers.IO) {
            File(context.cacheDir, "flame_video_export_${System.currentTimeMillis()}.mp4")
        }

        try {
            val fastTransmux = editState.canFastTransmux(options)
            var outcome = runTransformerExport(
                context = context,
                editedMediaItem = editedMediaItem,
                outputFile = tempFile,
                fastTransmux = fastTransmux,
                isTrimmed = editState.isTrimmed,
                codec = options.codec,
                preferSoftwareDecoder = false,
                controller = controller,
                onProgress = onProgress
            )

            // Retry once with software decoder priority if a device hardware decoder crashes mid-stream.
            if (outcome is TransformerOutcome.Failed &&
                !controller.isCancelled &&
                (outcome.exception.errorCode == ExportException.ERROR_CODE_DECODING_FAILED ||
                    outcome.exception.errorCode == ExportException.ERROR_CODE_DECODER_INIT_FAILED)
            ) {
                Log.w(
                    "VideoEditExporter",
                    "Hardware decoder failed (${outcome.exception.errorCodeName}); retrying with software decoder"
                )
                withContext(Dispatchers.IO) { runCatching { tempFile.delete() } }
                val retryItem = buildEditedMediaItem(
                    sourceItem = sourceItem,
                    editState = editState,
                    stickerAssets = stickerAssets,
                    shortSideCapPx = shouldCapShortSide
                )
                outcome = runTransformerExport(
                    context = context,
                    editedMediaItem = retryItem,
                    outputFile = tempFile,
                    fastTransmux = fastTransmux,
                    isTrimmed = editState.isTrimmed,
                    codec = options.codec,
                    preferSoftwareDecoder = true,
                    controller = controller,
                    onProgress = onProgress
                )
            }

            when (outcome) {
                TransformerOutcome.Cancelled -> return VideoExportResult.Cancelled
                is TransformerOutcome.Failed -> {
                    return if (controller.isCancelled) {
                        VideoExportResult.Cancelled
                    } else {
                        Log.e("VideoEditExporter", "Transformer failed: ${outcome.exception.errorCodeName}", outcome.exception)
                        val msg = outcome.exception.message
                            ?.takeIf { it.isNotBlank() }
                            ?: outcome.exception.errorCodeName
                        VideoExportResult.Failure(msg)
                    }
                }
                is TransformerOutcome.Completed -> Unit
            }

            if (controller.isCancelled) return VideoExportResult.Cancelled

            return withContext(Dispatchers.IO) {
                currentCoroutineContext().ensureActive()
                if (!tempFile.exists() || tempFile.length() <= 0L) {
                    return@withContext VideoExportResult.Failure("Exported video file is empty")
                }

                onProgress(0.92f)
                if (options.overwriteOriginal) {
                    overwriteOriginalVideo(context, sourceItem, tempFile, onProgress)
                } else {
                    saveVideoCopy(context, sourceItem, tempFile, onProgress)
                }
            }
        } finally {
            try {
                tempFile.delete()
            } catch (_: Throwable) {
                // Best-effort cleanup of temporary export file.
            }
        }
    }

    private suspend fun resolveEffectiveShortSideCap(
        context: Context,
        sourceItem: MediaItem,
        editState: VideoEditState,
        options: VideoSaveOptions
    ): Int? {
        val capPx = options.resolutionCap.shortSidePx ?: return null
        val metadata = VideoThumbnailExtractor.readMetadata(
            context = context,
            uri = sourceItem.uri,
            fallbackDurationMs = sourceItem.durationMs
        )
        val baseW = metadata?.displayWidth?.takeIf { it > 0 } ?: sourceItem.width
        val baseH = metadata?.displayHeight?.takeIf { it > 0 } ?: sourceItem.height
        if (baseW <= 0 || baseH <= 0) return capPx

        val quarterTurns = editState.crop.normalizedQuarterTurns
        val rotW = if (quarterTurns % 2 == 1) baseH else baseW
        val rotH = if (quarterTurns % 2 == 1) baseW else baseH

        val cropWFrac = abs(editState.crop.cropRight - editState.crop.cropLeft).coerceIn(0.01f, 1f)
        val cropHFrac = abs(editState.crop.cropBottom - editState.crop.cropTop).coerceIn(0.01f, 1f)
        val estimatedShortSide = min(rotW * cropWFrac, rotH * cropHFrac).roundToInt()

        return if (estimatedShortSide > capPx) capPx else null
    }

    private fun buildEditedMediaItem(
        sourceItem: MediaItem,
        editState: VideoEditState,
        stickerAssets: Map<String, LoadedStickerAsset>,
        shortSideCapPx: Int?
    ): EditedMediaItem {
        val mediaItemBuilder = ExoMediaItem.Builder().setUri(sourceItem.uri)
        if (editState.isTrimmed) {
            mediaItemBuilder.setClippingConfiguration(
                ExoMediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(editState.effectiveTrimStartMs)
                    .setEndPositionMs(editState.effectiveTrimEndMs)
                    .build()
            )
        }

        val videoEffects = ArrayList<Effect>(6)
        val crop = editState.crop

        // 1. Rotate CW quarter turns first (Media3 rotates counter-clockwise in NDC).
        val quarterTurns = crop.normalizedQuarterTurns
        if (quarterTurns != 0) {
            videoEffects.add(
                ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(-quarterTurns * 90f)
                    .build()
            )
        }

        // 2. Apply H/V flip after rotation to match PhotoEditRenderer order.
        if (crop.flipHorizontal || crop.flipVertical) {
            videoEffects.add(
                ScaleAndRotateTransformation.Builder()
                    .setScale(
                        if (crop.flipHorizontal) -1f else 1f,
                        if (crop.flipVertical) -1f else 1f
                    )
                    .build()
            )
        }

        // 3. Crop in Media3 NDC coordinates.
        val hasCropRect = abs(crop.cropLeft) > 1e-4f ||
            abs(crop.cropTop) > 1e-4f ||
            abs(crop.cropRight - 1f) > 1e-4f ||
            abs(crop.cropBottom - 1f) > 1e-4f
        if (hasCropRect) {
            val ndc = computeNormalizedCropNdc(crop)
            videoEffects.add(Crop(ndc[0], ndc[1], ndc[2], ndc[3]))
        }

        // 4. Resolution cap with even rounding on the unset dimension for encoder compatibility.
        if (shortSideCapPx != null) {
            videoEffects.add(
                Presentation.createForShortSide(shortSideCapPx)
                    .copyWithUnsetSideRoundedTo(2)
            )
        }

        // 5. Combined color filter and brightness/contrast/saturation RGB matrix.
        if (editState.hasColorEdits) {
            val matrix4x4 = buildCombinedColorMatrix4x4(
                filter = editState.filter,
                filterStrength = editState.filterStrength,
                brightness = editState.brightness,
                contrast = editState.contrast,
                saturation = editState.saturation
            )
            videoEffects.add(CombinedColorRgbMatrix(matrix4x4))
        }

        // 6. Text and sticker overlays (including animated GIF stickers).
        if (editState.overlays.isNotEmpty()) {
            videoEffects.add(
                OverlayEffect(
                    listOf(
                        VideoOverlayBitmapOverlay(
                            overlays = editState.overlays,
                            stickerAssets = stickerAssets
                        )
                    )
                )
            )
        }

        val audioProcessors = ArrayList<AudioProcessor>(1)
        if (!editState.muted && abs(editState.volume - 1f) > 0.01f) {
            audioProcessors.add(VolumeAudioProcessor(editState.volume.coerceIn(0f, 2f)))
        }

        val editedBuilder = EditedMediaItem.Builder(mediaItemBuilder.build())
            .setRemoveAudio(editState.muted)
            .setEffects(Effects(audioProcessors, videoEffects))

        if (editState.hasSpeedChange) {
            val clampedSpeed = editState.speed.coerceIn(
                VideoEditState.MIN_SPEED,
                VideoEditState.MAX_SPEED
            )
            editedBuilder.setSpeed(
                SpeedParameters(
                    ConstantSpeedProvider(clampedSpeed),
                    /* shouldMaintainPitch = */ true
                )
            )
        }

        return editedBuilder.build()
    }

    private suspend fun runTransformerExport(
        context: Context,
        editedMediaItem: EditedMediaItem,
        outputFile: File,
        fastTransmux: Boolean,
        isTrimmed: Boolean,
        codec: VideoCodecPreference,
        preferSoftwareDecoder: Boolean,
        controller: VideoExportController,
        onProgress: (Float) -> Unit
    ): TransformerOutcome {
        val outcomeDeferred = CompletableDeferred<TransformerOutcome>()
        val mainHandler = Handler(Looper.getMainLooper())
        var activeTransformer: Transformer? = null

        val listener = object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                outcomeDeferred.complete(TransformerOutcome.Completed(exportResult))
            }

            override fun onError(
                composition: Composition,
                exportResult: ExportResult,
                exportException: ExportException
            ) {
                outcomeDeferred.complete(TransformerOutcome.Failed(exportException))
            }
        }

        val transformer = withContext(Dispatchers.Main) {
            if (controller.isCancelled) return@withContext null
            val decoderFactoryBuilder = DefaultDecoderFactory.Builder(context)
                .setEnableDecoderFallback(true)
            if (preferSoftwareDecoder) {
                decoderFactoryBuilder.setMediaCodecSelector(
                    MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                        MediaCodecSelector.DEFAULT
                            .getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
                            .sortedByDescending { it.softwareOnly }
                    }
                )
            }
            val assetLoaderFactory = DefaultAssetLoaderFactory(
                context,
                decoderFactoryBuilder.build(),
                Clock.DEFAULT,
                DefaultMediaSourceFactory(context),
                DataSourceBitmapLoader.Builder(context).build()
            )
            val encoderFactory = DefaultEncoderFactory.Builder(context)
                .setEnableFallback(true)
                .build()
            val builder = Transformer.Builder(context)
                .setLooper(Looper.getMainLooper())
                .setAssetLoaderFactory(assetLoaderFactory)
                .setEncoderFactory(encoderFactory)
                .addListener(listener)
            if (!fastTransmux) {
                builder.setVideoMimeType(codec.mimeType)
            } else if (isTrimmed) {
                builder.experimentalSetTrimOptimizationEnabled(true)
            }
            builder.build().also { built ->
                activeTransformer = built
                built.start(editedMediaItem, outputFile.absolutePath)
            }
        } ?: return TransformerOutcome.Cancelled

        controller.setCancelAction {
            mainHandler.post {
                try {
                    activeTransformer?.cancel()
                } catch (_: Throwable) {
                    // Ignore cancellation race if Transformer already stopped.
                }
                outcomeDeferred.complete(TransformerOutcome.Cancelled)
            }
        }

        val progressHolder = ProgressHolder()
        try {
            while (!outcomeDeferred.isCompleted) {
                if (controller.isCancelled) {
                    withContext(NonCancellable + Dispatchers.Main) {
                        try {
                            transformer.cancel()
                        } catch (_: Throwable) {
                            // Ignore cancellation race if Transformer already stopped.
                        }
                    }
                    return TransformerOutcome.Cancelled
                }

                val progressPair = withContext(Dispatchers.Main) {
                    val state = transformer.getProgress(progressHolder)
                    state to progressHolder.progress
                }
                if (progressPair.first == Transformer.PROGRESS_STATE_AVAILABLE) {
                    val frac = progressPair.second.coerceIn(0, 100) / 100f
                    onProgress(0.02f + frac * 0.88f)
                }
                delay(PROGRESS_POLL_INTERVAL_MS)
            }
            return outcomeDeferred.await()
        } catch (ce: CancellationException) {
            withContext(NonCancellable + Dispatchers.Main) {
                try {
                    transformer.cancel()
                } catch (_: Throwable) {
                    // Ignore cancellation race if Transformer already stopped.
                }
            }
            throw ce
        } finally {
            controller.setCancelAction(null)
        }
    }

    private suspend fun exportAnimatedGif(
        context: Context,
        sourceItem: MediaItem,
        editState: VideoEditState,
        stickerAssets: Map<String, LoadedStickerAsset>,
        options: VideoSaveOptions,
        controller: VideoExportController,
        onProgress: (Float) -> Unit
    ): VideoExportResult = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        val encodedFrames = ArrayList<Pair<Bitmap, Int>>()

        try {
            currentCoroutineContext().ensureActive()
            if (controller.isCancelled) return@withContext VideoExportResult.Cancelled

            retriever.setDataSource(context, sourceItem.uri)

            val resolvedState = if (editState.sourceDurationMs > 0L) {
                editState
            } else {
                val detectedMs = retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?.coerceAtLeast(0L)
                    ?: sourceItem.durationMs.coerceAtLeast(0L)
                editState.copy(sourceDurationMs = detectedMs)
            }

            val trimStartMs = resolvedState.effectiveTrimStartMs
            val trimEndMs = resolvedState.effectiveTrimEndMs
            val outDurationMs = min(
                resolvedState.outputDurationMs.coerceAtLeast(100L),
                MAX_GIF_DURATION_MS
            )
            val fps = options.gifFps.coerceIn(
                VideoSaveOptions.MIN_GIF_FPS,
                VideoSaveOptions.MAX_GIF_FPS
            )
            val speed = resolvedState.speed.coerceIn(
                VideoEditState.MIN_SPEED,
                VideoEditState.MAX_SPEED
            )

            val frameCount = ceil(outDurationMs.toDouble() * fps / 1000.0)
                .toInt()
                .coerceIn(1, MAX_GIF_FRAMES)
            val frameDelayMs = (outDurationMs.toDouble() / frameCount.toDouble())
                .roundToInt()
                .coerceAtLeast(MIN_GIF_DELAY_MS)

            val minCropFrac = min(
                abs(resolvedState.crop.cropRight - resolvedState.crop.cropLeft),
                abs(resolvedState.crop.cropBottom - resolvedState.crop.cropTop)
            ).coerceIn(0.15f, 1f)
            val decodeMaxDim = ceil(MAX_GIF_DIMENSION_PX / minCropFrac)
                .toInt()
                .coerceIn(MAX_GIF_DIMENSION_PX, GIF_WORKING_MAX_DIM_PX)

            val photoState = resolvedState.toPhotoEditStateForFrame()
            val maxSourceMs = max(trimStartMs, trimEndMs - 1L)
            var targetWidth = 0
            var targetHeight = 0

            for (i in 0 until frameCount) {
                currentCoroutineContext().ensureActive()
                if (controller.isCancelled) return@withContext VideoExportResult.Cancelled

                val elapsedOutMs = if (frameCount == 1) {
                    0L
                } else {
                    ((i.toDouble() * outDurationMs) / frameCount).roundToLong()
                }
                val sourceMs = (trimStartMs + (elapsedOutMs.toDouble() * speed).roundToLong())
                    .coerceIn(trimStartMs, maxSourceMs)

                val rawFrame = VideoThumbnailExtractor.extractFrameFromRetriever(
                    retriever = retriever,
                    timeUs = sourceMs * 1000L,
                    preferExact = true,
                    maxDimension = decodeMaxDim
                ) ?: continue

                val composited = try {
                    PhotoEditRenderer.renderComposite(
                        source = rawFrame,
                        editState = photoState,
                        stickerAssets = stickerAssets,
                        frameTimeMs = elapsedOutMs
                    )
                } finally {
                    if (!rawFrame.isRecycled) rawFrame.recycle()
                }

                val finalFrame = try {
                    if (targetWidth == 0 || targetHeight == 0) {
                        val longest = max(composited.width, composited.height).coerceAtLeast(1)
                        val scale = if (longest > MAX_GIF_DIMENSION_PX) {
                            MAX_GIF_DIMENSION_PX.toFloat() / longest.toFloat()
                        } else {
                            1f
                        }
                        targetWidth = (composited.width * scale).roundToInt().coerceAtLeast(1)
                        targetHeight = (composited.height * scale).roundToInt().coerceAtLeast(1)
                    }
                    if (composited.width == targetWidth && composited.height == targetHeight) {
                        composited
                    } else {
                        Bitmap.createScaledBitmap(composited, targetWidth, targetHeight, true)
                    }
                } finally {
                    if (targetWidth > 0 &&
                        targetHeight > 0 &&
                        (composited.width != targetWidth || composited.height != targetHeight) &&
                        !composited.isRecycled
                    ) {
                        composited.recycle()
                    }
                }

                encodedFrames.add(finalFrame to frameDelayMs)
                onProgress(0.04f + 0.56f * ((i + 1).toFloat() / frameCount.toFloat()))
            }

            if (encodedFrames.isEmpty()) {
                return@withContext VideoExportResult.Failure("Unable to decode video frames for GIF")
            }

            if (controller.isCancelled) return@withContext VideoExportResult.Cancelled

            val displayName = VideoThumbnailExtractor.buildSuffixedDisplayName(
                originalDisplayName = sourceItem.displayName,
                suffixPrefix = "edited",
                extensionWithDot = ".gif"
            )
            val relativePath = VideoThumbnailExtractor.resolveImageCopyRelativePath(
                sourceItem.relativePath
            )
            val firstFrame = encodedFrames.first().first

            val (savedUri, finalName) = VideoThumbnailExtractor.writeNewImageEntry(
                context = context,
                displayName = displayName,
                mimeType = "image/gif",
                relativePath = relativePath,
                width = firstFrame.width,
                height = firstFrame.height
            ) { output ->
                AnimatedGifCodec.encodeBitmaps(
                    frames = encodedFrames,
                    output = output,
                    loopCount = 0,
                    onFrameEncoded = { encoded, total ->
                        if (controller.isCancelled) throw ExportCancelledException()
                        val frac = encoded.toFloat() / total.coerceAtLeast(1).toFloat()
                        onProgress(0.60f + 0.38f * frac)
                    }
                )
            }

            onProgress(1f)
            VideoExportResult.Success(
                savedUri = savedUri,
                displayName = finalName,
                format = VideoExportFormat.GIF,
                savedAsCopy = true
            )
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
                // Ignore retriever release failure.
            }
            for ((bmp, _) in encodedFrames) {
                if (!bmp.isRecycled) bmp.recycle()
            }
        }
    }

    private fun checkOverwriteWriteAccess(
        context: Context,
        uri: Uri
    ): VideoExportResult? {
        val resolver = context.contentResolver
        return try {
            val pfd = resolver.openFileDescriptor(uri, "rw")
            if (pfd != null) {
                pfd.close()
                null
            } else {
                requestWriteConsentOrFail(context, uri, "Unable to open original video for writing")
            }
        } catch (e: SecurityException) {
            handleWriteSecurityException(context, uri, e)
        }
    }

    private fun overwriteOriginalVideo(
        context: Context,
        sourceItem: MediaItem,
        tempFile: File,
        onProgress: (Float) -> Unit
    ): VideoExportResult {
        val resolver = context.contentResolver
        try {
            val output = resolver.openOutputStream(sourceItem.uri, "wt")
                ?: return requestWriteConsentOrFail(
                    context,
                    sourceItem.uri,
                    "Unable to open original video for writing"
                )
            output.use { dest -> copyFileToStream(tempFile, dest) }
        } catch (e: SecurityException) {
            return handleWriteSecurityException(context, sourceItem.uri, e)
        }

        onProgress(0.97f)

        try {
            val nowSec = System.currentTimeMillis() / 1000L
            val updateValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DATE_MODIFIED, nowSec)
            }
            resolver.update(sourceItem.uri, updateValues, null, null)
        } catch (_: Throwable) {
            // Non-fatal if provider rejects metadata touch after content overwrite.
        }

        try {
            val path = resolver.query(
                sourceItem.uri,
                arrayOf(MediaStore.MediaColumns.DATA),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: sourceItem.filePath

            if (!path.isNullOrBlank()) {
                MediaScannerConnection.scanFile(
                    context.applicationContext,
                    arrayOf(path),
                    arrayOf("video/mp4"),
                    null
                )
            }
        } catch (_: Throwable) {
            // Non-fatal if MediaScanner rescan is unavailable.
        }

        onProgress(1f)
        return VideoExportResult.Success(
            savedUri = sourceItem.uri,
            displayName = sourceItem.displayName,
            format = VideoExportFormat.MP4,
            savedAsCopy = false
        )
    }

    private fun saveVideoCopy(
        context: Context,
        sourceItem: MediaItem,
        tempFile: File,
        onProgress: (Float) -> Unit
    ): VideoExportResult {
        val displayName = VideoThumbnailExtractor.buildSuffixedDisplayName(
            originalDisplayName = sourceItem.displayName,
            suffixPrefix = "edited",
            extensionWithDot = ".mp4"
        )
        val relativePath = resolveVideoCopyRelativePath(sourceItem.relativePath)

        val (savedUri, finalName) = writeNewVideoEntry(
            context = context,
            displayName = displayName,
            relativePath = relativePath
        ) { output ->
            copyFileToStream(tempFile, output)
            onProgress(0.98f)
        }

        onProgress(1f)
        return VideoExportResult.Success(
            savedUri = savedUri,
            displayName = finalName,
            format = VideoExportFormat.MP4,
            savedAsCopy = true
        )
    }

    private fun writeNewVideoEntry(
        context: Context,
        displayName: String,
        relativePath: String,
        writer: (OutputStream) -> Unit
    ): Pair<Uri?, String> {
        val resolver = context.contentResolver
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val destUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Unable to create MediaStore video entry")

            try {
                val output = resolver.openOutputStream(destUri)
                    ?: error("Unable to open MediaStore video output stream")
                output.use { stream -> writer(stream) }
                val finalizeValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(destUri, finalizeValues, null, null)
                destUri to displayName
            } catch (t: Throwable) {
                try {
                    resolver.delete(destUri, null, null)
                } catch (_: Throwable) {
                    // Best-effort cleanup of incomplete pending entry.
                }
                throw t
            }
        } else {
            writeNewVideoEntryLegacy(context, displayName, relativePath, writer)
        }
    }

    @Suppress("DEPRECATION")
    private fun writeNewVideoEntryLegacy(
        context: Context,
        displayName: String,
        relativePath: String,
        writer: (OutputStream) -> Unit
    ): Pair<Uri?, String> {
        val trimmed = relativePath.trim('/')
        val topDirName = trimmed.substringBefore('/')
        val subPath = trimmed.substringAfter('/', missingDelimiterValue = "").trim('/')
        val publicRoot = if (topDirName.equals(Environment.DIRECTORY_DCIM, ignoreCase = true)) {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
        } else {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        }
        val targetDir = if (subPath.isEmpty()) publicRoot else File(publicRoot, subPath)
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            error("Unable to create destination folder ${targetDir.absolutePath}")
        }

        val targetFile = VideoThumbnailExtractor.uniqueDestinationFile(targetDir, displayName)
        try {
            FileOutputStream(targetFile).use { stream -> writer(stream) }
        } catch (t: Throwable) {
            try {
                targetFile.delete()
            } catch (_: Throwable) {
                // Best-effort cleanup of incomplete output file.
            }
            throw t
        }

        val nowSec = System.currentTimeMillis() / 1000L
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, targetFile.name)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.DATA, targetFile.absolutePath)
            put(MediaStore.MediaColumns.SIZE, targetFile.length())
            put(MediaStore.MediaColumns.DATE_ADDED, nowSec)
            put(MediaStore.MediaColumns.DATE_MODIFIED, nowSec)
        }
        val insertedUri = context.contentResolver.insert(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            values
        ) ?: Uri.fromFile(targetFile)

        try {
            MediaScannerConnection.scanFile(
                context.applicationContext,
                arrayOf(targetFile.absolutePath),
                arrayOf("video/mp4"),
                null
            )
        } catch (_: Throwable) {
            // Non-fatal if MediaScanner rescan is unavailable.
        }
        return insertedUri to targetFile.name
    }

    private fun resolveVideoCopyRelativePath(sourceRelativePath: String): String {
        val normalized = sourceRelativePath.replace('\\', '/').trim('/')
        if (normalized.isEmpty()) return DEFAULT_VIDEO_RELATIVE_PATH

        val topDir = normalized.substringBefore('/')
        val canonicalTop = when {
            topDir.equals(Environment.DIRECTORY_MOVIES, ignoreCase = true) -> Environment.DIRECTORY_MOVIES
            topDir.equals(Environment.DIRECTORY_DCIM, ignoreCase = true) -> Environment.DIRECTORY_DCIM
            else -> return DEFAULT_VIDEO_RELATIVE_PATH
        }

        val restSegments = normalized
            .substringAfter('/', missingDelimiterValue = "")
            .split('/')
            .map { seg ->
                seg.trim()
                    .replace("..", "")
                    .replace(INVALID_FILE_CHARS_REGEX, "")
                    .trim('.', ' ')
            }
            .filter { it.isNotEmpty() }

        return if (restSegments.isEmpty()) {
            "$canonicalTop/$DEFAULT_SUBFOLDER/"
        } else {
            "$canonicalTop/${restSegments.joinToString("/")}/"
        }
    }

    private fun handleWriteSecurityException(
        context: Context,
        uri: Uri,
        exception: SecurityException
    ): VideoExportResult {
        val resolver = context.contentResolver
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                val sender = runCatching {
                    MediaStore.createWriteRequest(resolver, listOf(uri)).intentSender
                }.getOrNull()
                if (sender != null) {
                    VideoExportResult.NeedsWriteConsent(sender)
                } else {
                    VideoExportResult.Failure(exception.message ?: "Write permission denied")
                }
            }

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                exception is RecoverableSecurityException -> {
                VideoExportResult.NeedsWriteConsent(
                    exception.userAction.actionIntent.intentSender
                )
            }

            else -> VideoExportResult.Failure(exception.message ?: "Write permission denied")
        }
    }

    private fun requestWriteConsentOrFail(
        context: Context,
        uri: Uri,
        fallbackMessage: String
    ): VideoExportResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sender = runCatching {
                MediaStore.createWriteRequest(context.contentResolver, listOf(uri)).intentSender
            }.getOrNull()
            if (sender != null) {
                return VideoExportResult.NeedsWriteConsent(sender)
            }
        }
        return VideoExportResult.Failure(fallbackMessage)
    }

    private fun copyFileToStream(source: File, output: OutputStream) {
        val buffer = ByteArray(COPY_BUFFER_BYTES)
        FileInputStream(source).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                output.write(buffer, 0, read)
            }
            output.flush()
        }
    }

    private class ConstantSpeedProvider(
        private val speed: Float
    ) : SpeedProvider {
        override fun getSpeed(timeUs: Long): Float = speed
        override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
    }

    private class CombinedColorRgbMatrix(
        private val matrix: FloatArray
    ) : RgbMatrix {
        override fun getMatrix(presentationTimeUs: Long, useHdr: Boolean): FloatArray = matrix
    }

    private class VolumeAudioProcessor(
        volumeGain: Float
    ) : BaseAudioProcessor() {
        private val gain = volumeGain.coerceIn(0f, 2f)

        override fun onConfigure(
            inputAudioFormat: AudioProcessor.AudioFormat
        ): AudioProcessor.AudioFormat {
            if (abs(gain - 1f) <= 1e-4f) {
                return AudioProcessor.AudioFormat.NOT_SET
            }
            return when (inputAudioFormat.encoding) {
                C.ENCODING_PCM_16BIT,
                C.ENCODING_PCM_FLOAT -> inputAudioFormat
                else -> throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
            }
        }

        override fun queueInput(inputBuffer: ByteBuffer) {
            val position = inputBuffer.position()
            val limit = inputBuffer.limit()
            val remaining = limit - position
            if (remaining <= 0) return

            val outputBuffer = replaceOutputBuffer(remaining)
            when (inputAudioFormat.encoding) {
                C.ENCODING_PCM_16BIT -> {
                    var offset = position
                    while (offset + 1 < limit) {
                        val sample = inputBuffer.getShort(offset).toInt()
                        val scaled = (sample * gain).roundToInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        outputBuffer.putShort(scaled.toShort())
                        offset += 2
                    }
                }

                C.ENCODING_PCM_FLOAT -> {
                    var offset = position
                    while (offset + 3 < limit) {
                        val sample = inputBuffer.getFloat(offset)
                        val scaled = (sample * gain).coerceIn(-1f, 1f)
                        outputBuffer.putFloat(scaled)
                        offset += 4
                    }
                }
            }
            inputBuffer.position(limit)
            outputBuffer.flip()
        }
    }

    /**
     * Renders text and sticker overlays onto a transparent bitmap sized to the output video
     * aspect ratio (capped at 1080p) and scales it to cover the full frame. Re-renders only when
     * an animated GIF sticker advances to a new frame.
     */
    private class VideoOverlayBitmapOverlay(
        private val overlays: List<OverlayLayer>,
        private val stickerAssets: Map<String, LoadedStickerAsset>
    ) : BitmapOverlay() {

        private val animatedGifs: List<DecodedGifBitmaps> = overlays
            .filterIsInstance<StickerLayer>()
            .mapNotNull { (stickerAssets[it.sourceUriString] as? LoadedStickerAsset.AnimatedGif)?.gif }

        private var overlayWidth: Int = OVERLAY_MAX_SIDE_PX
        private var overlayHeight: Int = OVERLAY_MAX_SIDE_PX
        private var overlaySettings: StaticOverlaySettings = StaticOverlaySettings.Builder().build()

        private var currentBitmap: Bitmap? = null
        private var previousBitmap: Bitmap? = null
        private var lastFrameSignature: Long = Long.MIN_VALUE

        override fun configure(videoSize: Size) {
            super.configure(videoSize)
            val videoW = videoSize.width.coerceAtLeast(2)
            val videoH = videoSize.height.coerceAtLeast(2)
            val longest = max(videoW, videoH)
            val ratio = if (longest > OVERLAY_MAX_SIDE_PX) {
                OVERLAY_MAX_SIDE_PX.toFloat() / longest.toFloat()
            } else {
                1f
            }
            overlayWidth = (videoW * ratio).roundToInt().coerceAtLeast(2)
            overlayHeight = (videoH * ratio).roundToInt().coerceAtLeast(2)
            overlaySettings = StaticOverlaySettings.Builder()
                .setScale(
                    videoW.toFloat() / overlayWidth.toFloat(),
                    videoH.toFloat() / overlayHeight.toFloat()
                )
                .build()
        }

        override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings = overlaySettings

        override fun getBitmap(presentationTimeUs: Long): Bitmap {
            val frameTimeMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
            val signature = computeFrameSignature(frameTimeMs)
            val existing = currentBitmap
            if (existing != null && !existing.isRecycled &&
                (animatedGifs.isEmpty() || signature == lastFrameSignature)
            ) {
                return existing
            }

            val rendered = PhotoEditRenderer.renderOverlaysTransparent(
                width = overlayWidth,
                height = overlayHeight,
                overlays = overlays,
                stickerAssets = stickerAssets,
                frameTimeMs = frameTimeMs
            )
            previousBitmap?.let { if (!it.isRecycled) it.recycle() }
            previousBitmap = currentBitmap
            currentBitmap = rendered
            lastFrameSignature = signature
            return rendered
        }

        override fun release() {
            super.release()
            currentBitmap?.let { if (!it.isRecycled) it.recycle() }
            previousBitmap?.let { if (!it.isRecycled) it.recycle() }
            currentBitmap = null
            previousBitmap = null
            lastFrameSignature = Long.MIN_VALUE
        }

        private fun computeFrameSignature(frameTimeMs: Long): Long {
            if (animatedGifs.isEmpty()) return 0L
            var hash = 17L
            for (gif in animatedGifs) {
                hash = hash * 31L + frameIndexAt(gif, frameTimeMs)
            }
            return hash
        }

        private fun frameIndexAt(gif: DecodedGifBitmaps, elapsedMs: Long): Int {
            val total = gif.totalDurationMs
            if (gif.frames.size <= 1 || total <= 0L) return 0
            val wrapped = ((elapsedMs % total) + total) % total
            var acc = 0L
            for (i in gif.frames.indices) {
                acc += gif.frames[i].delayMs.toLong()
                if (wrapped < acc) return i
            }
            return gif.frames.lastIndex
        }
    }
}
