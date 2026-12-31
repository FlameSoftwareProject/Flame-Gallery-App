package app.flameproject.gallery.data.editor

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import app.flameproject.gallery.data.media.MediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Extracts video metadata, timeline filmstrip thumbnails, and full-resolution edited video frames.
 */
object VideoThumbnailExtractor {

    private const val FRAME_JPEG_QUALITY = 95
    private const val DEFAULT_SUBFOLDER = "FlameGallery"
    private const val DEFAULT_IMAGE_RELATIVE_PATH = "Pictures/FlameGallery/"
    private const val MAX_BASE_NAME_LENGTH = 64

    private val INVALID_FILE_CHARS_REGEX = Regex("""[\\/:*?"<>|\u0000-\u001F]""")
    private val PREVIOUS_SUFFIX_REGEX = Regex("""_(?:edited|frame)_\d{8}_\d{6}$""")

    suspend fun readMetadata(
        context: Context,
        uri: Uri,
        fallbackDurationMs: Long = 0L
    ): VideoMetadata? = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context.applicationContext, uri)
            val parsedDuration = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.takeIf { it > 0L }
                ?: fallbackDurationMs.coerceAtLeast(0L)
            val width = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()
                ?.coerceAtLeast(0)
                ?: 0
            val height = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()
                ?.coerceAtLeast(0)
                ?: 0
            val rotation = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull()
                ?: 0
            val hasAudio = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
                ?.equals("yes", ignoreCase = true)
                ?: false

            if (parsedDuration <= 0L && (width <= 0 || height <= 0)) {
                null
            } else {
                VideoMetadata(
                    durationMs = parsedDuration,
                    width = width,
                    height = height,
                    rotationDegrees = rotation,
                    hasAudio = hasAudio
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
                // Ignore retriever release failure.
            }
        }
    }

    suspend fun extractFilmstrip(
        context: Context,
        uri: Uri,
        durationMs: Long,
        frameCount: Int = 10,
        targetHeightPx: Int = 112
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val safeCount = frameCount.coerceIn(1, 30)
        val safeHeight = targetHeightPx.coerceIn(24, 360)
        val frames = ArrayList<Bitmap>(safeCount)
        val retriever = MediaMetadataRetriever()

        try {
            currentCoroutineContext().ensureActive()
            retriever.setDataSource(context.applicationContext, uri)

            val effectiveDurationMs = if (durationMs > 0L) {
                durationMs
            } else {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?.coerceAtLeast(0L)
                    ?: 0L
            }

            val rawWidth = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()
                ?: 0
            val rawHeight = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()
                ?: 0
            val rotation = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull()
                ?: 0
            val metadata = VideoMetadata(effectiveDurationMs, rawWidth, rawHeight, rotation)
            val targetWidth = (safeHeight * metadata.aspectRatio)
                .roundToInt()
                .coerceIn(safeHeight / 2, safeHeight * 3)

            val maxSampleMs = (effectiveDurationMs - 80L).coerceAtLeast(0L)

            for (i in 0 until safeCount) {
                currentCoroutineContext().ensureActive()
                val timeMs = when {
                    safeCount == 1 || effectiveDurationMs <= 0L -> 0L
                    else -> ((effectiveDurationMs.toDouble() * i) / (safeCount - 1))
                        .toLong()
                        .coerceIn(0L, maxSampleMs)
                }
                val frame = extractScaledFrame(
                    retriever = retriever,
                    timeUs = timeMs * 1000L,
                    option = MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    targetWidth = targetWidth,
                    targetHeight = safeHeight
                )
                if (frame != null) {
                    frames.add(frame)
                }
            }
            frames
        } catch (ce: CancellationException) {
            recycleAll(frames)
            throw ce
        } catch (_: Throwable) {
            frames
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
                // Ignore retriever release failure.
            }
        }
    }

    suspend fun extractAndSaveCurrentFrame(
        context: Context,
        sourceItem: MediaItem,
        positionMs: Long,
        editState: VideoEditState,
        stickerAssets: Map<String, LoadedStickerAsset>
    ): PhotoExportResult = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val safePositionMs = positionMs.coerceAtLeast(0L)
        var rawFrame: Bitmap? = null
        var rendered: Bitmap? = null

        try {
            currentCoroutineContext().ensureActive()
            rawFrame = extractExactFrame(appContext, sourceItem.uri, safePositionMs)
                ?: return@withContext PhotoExportResult.Failure("Unable to extract video frame")

            currentCoroutineContext().ensureActive()
            val frameBitmap = ensureSoftwareArgb(rawFrame)
            if (frameBitmap !== rawFrame) {
                if (!rawFrame.isRecycled) rawFrame.recycle()
                rawFrame = frameBitmap
            }

            rendered = PhotoEditRenderer.renderComposite(
                source = rawFrame,
                editState = editState.toPhotoEditStateForFrame(),
                stickerAssets = stickerAssets,
                frameTimeMs = safePositionMs
            )

            currentCoroutineContext().ensureActive()
            val displayName = buildSuffixedDisplayName(
                originalDisplayName = sourceItem.displayName,
                suffixPrefix = "frame",
                extensionWithDot = ".jpg"
            )
            val relativePath = resolveImageCopyRelativePath(sourceItem.relativePath)

            val (savedUri, finalName) = writeNewImageEntry(
                context = appContext,
                displayName = displayName,
                mimeType = "image/jpeg",
                relativePath = relativePath,
                width = rendered.width,
                height = rendered.height
            ) { output ->
                if (!rendered.compress(Bitmap.CompressFormat.JPEG, FRAME_JPEG_QUALITY, output)) {
                    error("Failed to encode frame JPEG")
                }
                output.flush()
            }

            PhotoExportResult.Success(
                savedUri = savedUri,
                displayName = finalName,
                format = ExportFormat.JPEG,
                savedAsCopy = true
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            PhotoExportResult.Failure(t.message ?: t::class.java.simpleName)
        } finally {
            rawFrame?.let { if (!it.isRecycled) it.recycle() }
            rendered?.let { if (!it.isRecycled) it.recycle() }
        }
    }

    internal fun extractFrameFromRetriever(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        preferExact: Boolean,
        maxDimension: Int = 0
    ): Bitmap? {
        val primaryOption = if (preferExact) {
            MediaMetadataRetriever.OPTION_CLOSEST
        } else {
            MediaMetadataRetriever.OPTION_CLOSEST_SYNC
        }
        val frame = if (maxDimension > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            runCatching {
                retriever.getScaledFrameAtTime(timeUs, primaryOption, maxDimension, maxDimension)
            }.getOrNull() ?: if (preferExact) {
                runCatching {
                    retriever.getScaledFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        maxDimension,
                        maxDimension
                    )
                }.getOrNull()
            } else {
                null
            }
        } else {
            null
        } ?: runCatching {
            retriever.getFrameAtTime(timeUs, primaryOption)
        }.getOrNull() ?: if (preferExact) {
            runCatching {
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }.getOrNull()
        } else {
            null
        } ?: return null

        val software = ensureSoftwareArgb(frame)
        if (software !== frame && !frame.isRecycled) {
            frame.recycle()
        }
        if (maxDimension > 0) {
            val longest = max(software.width, software.height)
            if (longest > maxDimension) {
                val ratio = maxDimension.toFloat() / longest.toFloat()
                val dstW = (software.width * ratio).roundToInt().coerceAtLeast(1)
                val dstH = (software.height * ratio).roundToInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(software, dstW, dstH, true)
                if (scaled !== software && !software.isRecycled) {
                    software.recycle()
                }
                return scaled
            }
        }
        return software
    }

    private fun extractExactFrame(
        context: Context,
        uri: Uri,
        positionMs: Long
    ): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            extractFrameFromRetriever(
                retriever = retriever,
                timeUs = positionMs * 1000L,
                preferExact = true,
                maxDimension = 0
            )
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
                // Ignore retriever release failure.
            }
        }
    }

    private fun extractScaledFrame(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        option: Int,
        targetWidth: Int,
        targetHeight: Int
    ): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            val scaled = runCatching {
                retriever.getScaledFrameAtTime(timeUs, option, targetWidth, targetHeight)
            }.getOrNull()
            if (scaled != null) {
                return scaled
            }
        }
        val raw = runCatching { retriever.getFrameAtTime(timeUs, option) }.getOrNull()
            ?: return null
        if (raw.height <= targetHeight && raw.width <= targetWidth) {
            return raw
        }
        val scale = targetHeight.toFloat() / raw.height.coerceAtLeast(1).toFloat()
        val dstW = (raw.width * scale).roundToInt().coerceAtLeast(1)
        val dstH = targetHeight.coerceAtLeast(1)
        val resized = Bitmap.createScaledBitmap(raw, dstW, dstH, true)
        if (resized !== raw && !raw.isRecycled) {
            raw.recycle()
        }
        return resized
    }

    private fun ensureSoftwareArgb(source: Bitmap): Bitmap {
        return if (source.config == Bitmap.Config.ARGB_8888) {
            source
        } else {
            source.copy(Bitmap.Config.ARGB_8888, false)
        }
    }

    private fun recycleAll(bitmaps: List<Bitmap>) {
        for (bmp in bitmaps) {
            if (!bmp.isRecycled) bmp.recycle()
        }
    }

    internal fun writeNewImageEntry(
        context: Context,
        displayName: String,
        mimeType: String,
        relativePath: String,
        width: Int,
        height: Int,
        writer: (OutputStream) -> Unit
    ): Pair<Uri?, String> {
        val resolver = context.contentResolver
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val destUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Unable to create MediaStore image entry")

            try {
                val output = resolver.openOutputStream(destUri)
                    ?: error("Unable to open MediaStore image output stream")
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
            writeNewImageEntryLegacy(
                context = context,
                displayName = displayName,
                mimeType = mimeType,
                relativePath = relativePath,
                width = width,
                height = height,
                writer = writer
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun writeNewImageEntryLegacy(
        context: Context,
        displayName: String,
        mimeType: String,
        relativePath: String,
        width: Int,
        height: Int,
        writer: (OutputStream) -> Unit
    ): Pair<Uri?, String> {
        val trimmed = relativePath.trim('/')
        val topDirName = trimmed.substringBefore('/')
        val subPath = trimmed.substringAfter('/', missingDelimiterValue = "").trim('/')
        val publicRoot = if (topDirName.equals(Environment.DIRECTORY_DCIM, ignoreCase = true)) {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
        } else {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        }
        val targetDir = if (subPath.isEmpty()) publicRoot else File(publicRoot, subPath)
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            error("Unable to create destination folder ${targetDir.absolutePath}")
        }

        val targetFile = uniqueDestinationFile(targetDir, displayName)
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
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.DATA, targetFile.absolutePath)
            put(MediaStore.MediaColumns.SIZE, targetFile.length())
            put(MediaStore.MediaColumns.WIDTH, width)
            put(MediaStore.MediaColumns.HEIGHT, height)
            put(MediaStore.MediaColumns.DATE_ADDED, nowSec)
            put(MediaStore.MediaColumns.DATE_MODIFIED, nowSec)
        }
        val insertedUri = context.contentResolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            values
        ) ?: Uri.fromFile(targetFile)

        try {
            MediaScannerConnection.scanFile(
                context.applicationContext,
                arrayOf(targetFile.absolutePath),
                arrayOf(mimeType),
                null
            )
        } catch (_: Throwable) {
            // Non-fatal if MediaScanner rescan is unavailable.
        }
        return insertedUri to targetFile.name
    }

    /**
     * Resolves a MediaStore.Images-compatible relative path (`Pictures/...` or `DCIM/...`),
     * remapping video directories such as `Movies/<album>` into `Pictures/<album>`.
     */
    internal fun resolveImageCopyRelativePath(sourceRelativePath: String): String {
        val normalized = sourceRelativePath.replace('\\', '/').trim('/')
        if (normalized.isEmpty()) return DEFAULT_IMAGE_RELATIVE_PATH

        val topDir = normalized.substringBefore('/')
        val canonicalTop = when {
            topDir.equals(Environment.DIRECTORY_PICTURES, ignoreCase = true) -> Environment.DIRECTORY_PICTURES
            topDir.equals(Environment.DIRECTORY_DCIM, ignoreCase = true) -> Environment.DIRECTORY_DCIM
            topDir.equals(Environment.DIRECTORY_MOVIES, ignoreCase = true) -> Environment.DIRECTORY_PICTURES
            else -> return DEFAULT_IMAGE_RELATIVE_PATH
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

    internal fun buildSuffixedDisplayName(
        originalDisplayName: String,
        suffixPrefix: String,
        extensionWithDot: String
    ): String {
        val dotIndex = originalDisplayName.lastIndexOf('.')
        val rawBase = if (dotIndex > 0) {
            originalDisplayName.substring(0, dotIndex)
        } else {
            originalDisplayName
        }
        val strippedBase = rawBase
            .replace(PREVIOUS_SUFFIX_REGEX, "")
            .replace(INVALID_FILE_CHARS_REGEX, "")
            .trim('.', ' ')
            .take(MAX_BASE_NAME_LENGTH)
            .ifBlank { "video" }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "${strippedBase}_${suffixPrefix}_${timestamp}$extensionWithDot"
    }

    internal fun uniqueDestinationFile(dir: File, displayName: String): File {
        val initial = File(dir, displayName)
        if (!initial.exists()) return initial
        val dotIndex = displayName.lastIndexOf('.')
        val base = if (dotIndex > 0) displayName.substring(0, dotIndex) else displayName
        val ext = if (dotIndex > 0) displayName.substring(dotIndex) else ""
        for (i in 1..999) {
            val candidate = File(dir, "${base}_$i$ext")
            if (!candidate.exists()) return candidate
        }
        return File(dir, "${base}_${System.currentTimeMillis()}$ext")
    }
}
