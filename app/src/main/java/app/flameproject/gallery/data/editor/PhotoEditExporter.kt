package app.flameproject.gallery.data.editor

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import app.flameproject.gallery.data.media.MediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

sealed interface PhotoExportResult {
    data class Success(
        val savedUri: Uri?,
        val displayName: String,
        val format: ExportFormat,
        val savedAsCopy: Boolean
    ) : PhotoExportResult

    data class NeedsWriteConsent(
        val intentSender: IntentSender
    ) : PhotoExportResult

    data class Failure(
        val message: String
    ) : PhotoExportResult
}

/**
 * Exports edited photos as JPEG/PNG copies, in-place overwrites (with scoped storage write consent),
 * or animated GIFs when animated GIF stickers are present.
 */
object PhotoEditExporter {

    private const val STATIC_MAX_DIMENSION = 4096
    private const val GIF_MAX_DIMENSION = 720
    private const val JPEG_QUALITY = 95
    private const val PNG_QUALITY = 100

    private const val MIN_GIF_CYCLE_MS = 400L
    private const val MAX_GIF_CYCLE_MS = 8000L
    private const val MIN_GIF_STEP_MS = 50L
    private const val MAX_GIF_FRAMES = 48

    private const val DEFAULT_SUBFOLDER = "FlameGallery"
    private const val DEFAULT_RELATIVE_PATH = "Pictures/FlameGallery/"
    private const val MAX_BASE_NAME_LENGTH = 64

    private val INVALID_FILE_CHARS_REGEX = Regex("""[\\/:*?"<>|\u0000-\u001F]""")
    private val PREVIOUS_EDITED_SUFFIX_REGEX = Regex("""_edited_\d{8}_\d{6}$""")

    private val SAFE_CAMERA_EXIF_TAGS = arrayOf(
        ExifInterface.TAG_MAKE,
        ExifInterface.TAG_MODEL,
        ExifInterface.TAG_F_NUMBER,
        ExifInterface.TAG_APERTURE_VALUE,
        ExifInterface.TAG_EXPOSURE_TIME,
        ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
        ExifInterface.TAG_FOCAL_LENGTH,
        ExifInterface.TAG_DATETIME_ORIGINAL
    )

    private val PRIVACY_EXIF_TAGS_TO_CLEAR = arrayOf(
        ExifInterface.TAG_GPS_LATITUDE,
        ExifInterface.TAG_GPS_LATITUDE_REF,
        ExifInterface.TAG_GPS_LONGITUDE,
        ExifInterface.TAG_GPS_LONGITUDE_REF,
        ExifInterface.TAG_GPS_ALTITUDE,
        ExifInterface.TAG_GPS_ALTITUDE_REF,
        ExifInterface.TAG_GPS_TIMESTAMP,
        ExifInterface.TAG_GPS_DATESTAMP,
        ExifInterface.TAG_GPS_PROCESSING_METHOD,
        ExifInterface.TAG_GPS_AREA_INFORMATION,
        ExifInterface.TAG_GPS_IMG_DIRECTION,
        ExifInterface.TAG_GPS_IMG_DIRECTION_REF,
        ExifInterface.TAG_GPS_SPEED,
        ExifInterface.TAG_GPS_SPEED_REF,
        ExifInterface.TAG_MAKE,
        ExifInterface.TAG_MODEL,
        ExifInterface.TAG_SOFTWARE,
        ExifInterface.TAG_LENS_MAKE,
        ExifInterface.TAG_LENS_MODEL,
        ExifInterface.TAG_CAMERA_OWNER_NAME,
        ExifInterface.TAG_BODY_SERIAL_NUMBER,
        ExifInterface.TAG_LENS_SERIAL_NUMBER,
        ExifInterface.TAG_F_NUMBER,
        ExifInterface.TAG_APERTURE_VALUE,
        ExifInterface.TAG_EXPOSURE_TIME,
        ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
        ExifInterface.TAG_FOCAL_LENGTH,
        ExifInterface.TAG_DATETIME,
        ExifInterface.TAG_DATETIME_ORIGINAL,
        ExifInterface.TAG_DATETIME_DIGITIZED,
        ExifInterface.TAG_USER_COMMENT,
        ExifInterface.TAG_IMAGE_DESCRIPTION,
        ExifInterface.TAG_ARTIST,
        ExifInterface.TAG_COPYRIGHT
    )

    suspend fun export(
        context: Context,
        sourceItem: MediaItem,
        editState: PhotoEditState,
        stickerAssets: Map<String, LoadedStickerAsset>,
        requestedOptions: PhotoSaveOptions,
        onProgress: (Float) -> Unit = {}
    ): PhotoExportResult = withContext(Dispatchers.IO) {
        try {
            currentCoroutineContext().ensureActive()
            onProgress(0.02f)
            val options = editState.effectiveSaveOptions(requestedOptions)
            if (options.format == ExportFormat.GIF) {
                exportAnimatedGif(
                    context = context.applicationContext,
                    sourceItem = sourceItem,
                    editState = editState,
                    stickerAssets = stickerAssets,
                    onProgress = onProgress
                )
            } else {
                exportStaticImage(
                    context = context.applicationContext,
                    sourceItem = sourceItem,
                    editState = editState,
                    stickerAssets = stickerAssets,
                    options = options,
                    onProgress = onProgress
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            PhotoExportResult.Failure(t.message ?: t::class.java.simpleName)
        }
    }

    private suspend fun exportAnimatedGif(
        context: Context,
        sourceItem: MediaItem,
        editState: PhotoEditState,
        stickerAssets: Map<String, LoadedStickerAsset>,
        onProgress: (Float) -> Unit
    ): PhotoExportResult {
        val sourceBitmap = PhotoEditRenderer.decodeUprightBitmap(
            context = context,
            uri = sourceItem.uri,
            maxDimension = GIF_MAX_DIMENSION
        ) ?: return PhotoExportResult.Failure("Unable to decode source photo")

        onProgress(0.08f)

        val baseWithStrokes = try {
            PhotoEditRenderer.renderBaseWithStrokes(sourceBitmap, editState)
        } finally {
            if (!sourceBitmap.isRecycled) sourceBitmap.recycle()
        }
        onProgress(0.15f)

        val animatedGifs = editState.overlays
            .filterIsInstance<StickerLayer>()
            .mapNotNull { stickerAssets[it.sourceUriString] as? LoadedStickerAsset.AnimatedGif }

        val stepMs: Long
        val frameCount: Int
        if (animatedGifs.isNotEmpty()) {
            val longestCycleMs = animatedGifs.maxOf { it.gif.totalDurationMs.coerceAtLeast(100L) }
            val totalCycleMs = longestCycleMs.coerceIn(MIN_GIF_CYCLE_MS, MAX_GIF_CYCLE_MS)
            stepMs = max(MIN_GIF_STEP_MS, (totalCycleMs + MAX_GIF_FRAMES - 1L) / MAX_GIF_FRAMES)
            frameCount = ((totalCycleMs + stepMs - 1L) / stepMs).toInt().coerceIn(2, MAX_GIF_FRAMES)
        } else {
            stepMs = 100L
            frameCount = 1
        }

        val frames = ArrayList<Pair<Bitmap, Int>>(frameCount)
        try {
            try {
                for (i in 0 until frameCount) {
                    currentCoroutineContext().ensureActive()
                    val frameTimeMs = i * stepMs
                    val frameBitmap = PhotoEditRenderer.renderOverlaysOnly(
                        baseWithStrokes = baseWithStrokes,
                        overlays = editState.overlays,
                        stickerAssets = stickerAssets,
                        frameTimeMs = frameTimeMs
                    )
                    frames.add(frameBitmap to stepMs.toInt())
                    val progress = 0.15f + 0.45f * ((i + 1).toFloat() / frameCount.toFloat())
                    onProgress(progress)
                }
            } finally {
                if (!baseWithStrokes.isRecycled) baseWithStrokes.recycle()
            }

            val displayName = buildEditedDisplayName(sourceItem.displayName, ".gif")
            val targetRelativePath = resolveTargetRelativePath(sourceItem.relativePath)
            val width = frames.first().first.width
            val height = frames.first().first.height

            val (savedUri, finalName) = writeNewMediaEntry(
                context = context,
                displayName = displayName,
                mimeType = "image/gif",
                relativePath = targetRelativePath,
                width = width,
                height = height,
                writer = { output ->
                    AnimatedGifCodec.encodeBitmaps(
                        frames = frames,
                        output = output,
                        loopCount = 0,
                        onFrameEncoded = { encoded, total ->
                            val frac = encoded.toFloat() / total.coerceAtLeast(1).toFloat()
                            onProgress(0.60f + 0.38f * frac)
                        }
                    )
                },
                postWrite = null
            )

            onProgress(1f)
            return PhotoExportResult.Success(
                savedUri = savedUri,
                displayName = finalName,
                format = ExportFormat.GIF,
                savedAsCopy = true
            )
        } finally {
            for ((bmp, _) in frames) {
                if (!bmp.isRecycled) bmp.recycle()
            }
        }
    }

    private suspend fun exportStaticImage(
        context: Context,
        sourceItem: MediaItem,
        editState: PhotoEditState,
        stickerAssets: Map<String, LoadedStickerAsset>,
        options: PhotoSaveOptions,
        onProgress: (Float) -> Unit
    ): PhotoExportResult {
        val effectiveFormat = if (options.saveAsCopy) {
            options.format
        } else {
            resolveOverwriteFormat(sourceItem.mimeType, options.format)
        }

        // Capture safe EXIF before any in-place truncation can occur.
        val safeExifTags = if (!options.stripExifPrivacy && effectiveFormat == ExportFormat.JPEG) {
            readSafeCameraExifTags(context, sourceItem.uri)
        } else {
            emptyMap()
        }

        val sourceBitmap = PhotoEditRenderer.decodeUprightBitmap(
            context = context,
            uri = sourceItem.uri,
            maxDimension = STATIC_MAX_DIMENSION
        ) ?: return PhotoExportResult.Failure("Unable to decode source photo")

        onProgress(0.12f)

        val rendered = try {
            PhotoEditRenderer.renderComposite(
                source = sourceBitmap,
                editState = editState,
                stickerAssets = stickerAssets,
                frameTimeMs = 0L
            )
        } finally {
            if (!sourceBitmap.isRecycled) sourceBitmap.recycle()
        }

        onProgress(0.55f)

        try {
            currentCoroutineContext().ensureActive()
            return if (options.saveAsCopy) {
                saveStaticCopy(
                    context = context,
                    sourceItem = sourceItem,
                    rendered = rendered,
                    format = effectiveFormat,
                    safeExifTags = safeExifTags,
                    stripExifPrivacy = options.stripExifPrivacy,
                    onProgress = onProgress
                )
            } else {
                overwriteOriginal(
                    context = context,
                    sourceItem = sourceItem,
                    rendered = rendered,
                    format = effectiveFormat,
                    safeExifTags = safeExifTags,
                    stripExifPrivacy = options.stripExifPrivacy,
                    onProgress = onProgress
                )
            }
        } finally {
            if (!rendered.isRecycled) rendered.recycle()
        }
    }

    private fun saveStaticCopy(
        context: Context,
        sourceItem: MediaItem,
        rendered: Bitmap,
        format: ExportFormat,
        safeExifTags: Map<String, String>,
        stripExifPrivacy: Boolean,
        onProgress: (Float) -> Unit
    ): PhotoExportResult {
        val isPng = format == ExportFormat.PNG
        val mimeType = if (isPng) "image/png" else "image/jpeg"
        val ext = if (isPng) ".png" else ".jpg"
        val compressFormat = if (isPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        val quality = if (isPng) PNG_QUALITY else JPEG_QUALITY

        val displayName = buildEditedDisplayName(sourceItem.displayName, ext)
        val targetRelativePath = resolveTargetRelativePath(sourceItem.relativePath)

        val (savedUri, finalName) = writeNewMediaEntry(
            context = context,
            displayName = displayName,
            mimeType = mimeType,
            relativePath = targetRelativePath,
            width = rendered.width,
            height = rendered.height,
            writer = { output ->
                if (!rendered.compress(compressFormat, quality, output)) {
                    error("Failed to compress $format image")
                }
                output.flush()
                onProgress(0.84f)
            },
            postWrite = { uri, legacyFile ->
                if (!isPng && !stripExifPrivacy && safeExifTags.isNotEmpty()) {
                    if (legacyFile != null) {
                        writeSafeExifToFile(legacyFile, safeExifTags)
                    } else if (uri != null) {
                        writeSafeExifToUri(context, uri, safeExifTags)
                    }
                }
                onProgress(0.94f)
            }
        )

        onProgress(1f)
        return PhotoExportResult.Success(
            savedUri = savedUri,
            displayName = finalName,
            format = format,
            savedAsCopy = true
        )
    }

    private fun overwriteOriginal(
        context: Context,
        sourceItem: MediaItem,
        rendered: Bitmap,
        format: ExportFormat,
        safeExifTags: Map<String, String>,
        stripExifPrivacy: Boolean,
        onProgress: (Float) -> Unit
    ): PhotoExportResult {
        val resolver = context.contentResolver
        val isPng = format == ExportFormat.PNG
        val compressFormat = if (isPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        val quality = if (isPng) PNG_QUALITY else JPEG_QUALITY

        try {
            val outStream = resolver.openOutputStream(sourceItem.uri, "wt")
            if (outStream == null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val sender = runCatching {
                        MediaStore.createWriteRequest(resolver, listOf(sourceItem.uri)).intentSender
                    }.getOrNull()
                    if (sender != null) {
                        return PhotoExportResult.NeedsWriteConsent(sender)
                    }
                }
                return PhotoExportResult.Failure("Unable to open original photo for writing")
            }

            outStream.use { output ->
                if (!rendered.compress(compressFormat, quality, output)) {
                    return PhotoExportResult.Failure("Failed to compress $format image")
                }
                output.flush()
            }
            onProgress(0.85f)
        } catch (e: SecurityException) {
            return when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    val sender = runCatching {
                        MediaStore.createWriteRequest(resolver, listOf(sourceItem.uri)).intentSender
                    }.getOrNull()
                    if (sender != null) {
                        PhotoExportResult.NeedsWriteConsent(sender)
                    } else {
                        PhotoExportResult.Failure(e.message ?: "Write permission denied")
                    }
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException -> {
                    PhotoExportResult.NeedsWriteConsent(e.userAction.actionIntent.intentSender)
                }

                else -> PhotoExportResult.Failure(e.message ?: "Write permission denied")
            }
        }

        if (stripExifPrivacy) {
            clearExifAttributes(context, sourceItem.uri)
        } else if (!isPng && safeExifTags.isNotEmpty()) {
            writeSafeExifToUri(context, sourceItem.uri, safeExifTags)
        }

        try {
            val nowSec = System.currentTimeMillis() / 1000L
            val updateValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DATE_MODIFIED, nowSec)
            }
            resolver.update(sourceItem.uri, updateValues, null, null)
        } catch (_: Throwable) {
            // Non-fatal if provider rejects metadata touch after content overwrite.
        }

        // Trigger a MediaStore rescan when a filesystem path is available so thumbnails and
        // modified timestamps update immediately on newer Android releases.
        runCatching {
            val path = resolver.query(
                sourceItem.uri,
                arrayOf(MediaStore.MediaColumns.DATA),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
            if (!path.isNullOrBlank()) {
                MediaScannerConnection.scanFile(
                    context.applicationContext,
                    arrayOf(path),
                    arrayOf(if (isPng) "image/png" else "image/jpeg"),
                    null
                )
            }
        }

        onProgress(1f)
        return PhotoExportResult.Success(
            savedUri = sourceItem.uri,
            displayName = sourceItem.displayName,
            format = format,
            savedAsCopy = false
        )
    }

    private fun writeNewMediaEntry(
        context: Context,
        displayName: String,
        mimeType: String,
        relativePath: String,
        width: Int,
        height: Int,
        writer: (java.io.OutputStream) -> Unit,
        postWrite: ((Uri?, File?) -> Unit)?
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
                    ?: error("Unable to open MediaStore output stream")
                output.use { stream -> writer(stream) }
                postWrite?.invoke(destUri, null)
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
            writeNewMediaEntryLegacy(
                context = context,
                displayName = displayName,
                mimeType = mimeType,
                relativePath = relativePath,
                width = width,
                height = height,
                writer = writer,
                postWrite = postWrite
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun writeNewMediaEntryLegacy(
        context: Context,
        displayName: String,
        mimeType: String,
        relativePath: String,
        width: Int,
        height: Int,
        writer: (java.io.OutputStream) -> Unit,
        postWrite: ((Uri?, File?) -> Unit)?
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
            postWrite?.invoke(null, targetFile)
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

        return insertedUri to targetFile.name
    }

    private fun readSafeCameraExifTags(context: Context, uri: Uri): Map<String, String> {
        return runCatching {
            val tags = LinkedHashMap<String, String>()
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                for (tag in SAFE_CAMERA_EXIF_TAGS) {
                    val value = exif.getAttribute(tag)?.trim()
                    if (!value.isNullOrEmpty()) {
                        tags[tag] = value
                    }
                }
                if (ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY !in tags) {
                    @Suppress("DEPRECATION")
                    val legacyIso = exif.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS)?.trim()
                    if (!legacyIso.isNullOrEmpty()) {
                        tags[ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY] = legacyIso
                    }
                }
            }
            tags
        }.getOrDefault(emptyMap())
    }

    private fun writeSafeExifToUri(
        context: Context,
        destUri: Uri,
        tags: Map<String, String>
    ) {
        try {
            context.contentResolver.openFileDescriptor(destUri, "rw")?.use { pfd ->
                val exif = ExifInterface(pfd.fileDescriptor)
                for ((tag, value) in tags) {
                    exif.setAttribute(tag, value)
                }
                exif.setAttribute(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL.toString()
                )
                exif.saveAttributes()
            }
        } catch (_: Throwable) {
            // Preserve saved image even if EXIF rewrite is unsupported on the descriptor.
        }
    }

    private fun writeSafeExifToFile(
        destFile: File,
        tags: Map<String, String>
    ) {
        try {
            val exif = ExifInterface(destFile.absolutePath)
            for ((tag, value) in tags) {
                exif.setAttribute(tag, value)
            }
            exif.setAttribute(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL.toString()
            )
            exif.saveAttributes()
        } catch (_: Throwable) {
            // Preserve saved image even if EXIF rewrite fails.
        }
    }

    private fun clearExifAttributes(context: Context, uri: Uri) {
        try {
            context.contentResolver.openFileDescriptor(uri, "rw")?.use { pfd ->
                val exif = ExifInterface(pfd.fileDescriptor)
                for (tag in PRIVACY_EXIF_TAGS_TO_CLEAR) {
                    exif.setAttribute(tag, null)
                }
                @Suppress("DEPRECATION")
                exif.setAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS, null)
                exif.setAttribute(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL.toString()
                )
                exif.saveAttributes()
            }
        } catch (_: Throwable) {
            // Newly compressed image streams already omit EXIF if descriptor rewrite fails.
        }
    }

    private fun resolveOverwriteFormat(sourceMimeType: String, requested: ExportFormat): ExportFormat {
        return when {
            sourceMimeType.equals("image/png", ignoreCase = true) -> ExportFormat.PNG
            sourceMimeType.equals("image/jpeg", ignoreCase = true) ||
                sourceMimeType.equals("image/jpg", ignoreCase = true) -> ExportFormat.JPEG
            else -> if (requested == ExportFormat.PNG) ExportFormat.PNG else ExportFormat.JPEG
        }
    }

    private fun resolveTargetRelativePath(sourceRelativePath: String): String {
        val normalized = sourceRelativePath
            .replace('\\', '/')
            .trim('/')
        if (normalized.isEmpty()) return DEFAULT_RELATIVE_PATH

        val topDir = normalized.substringBefore('/')
        val canonicalTop = when {
            topDir.equals(Environment.DIRECTORY_PICTURES, ignoreCase = true) -> Environment.DIRECTORY_PICTURES
            topDir.equals(Environment.DIRECTORY_DCIM, ignoreCase = true) -> Environment.DIRECTORY_DCIM
            else -> return DEFAULT_RELATIVE_PATH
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

    private fun buildEditedDisplayName(originalDisplayName: String, extensionWithDot: String): String {
        val dotIndex = originalDisplayName.lastIndexOf('.')
        val rawBase = if (dotIndex > 0) {
            originalDisplayName.substring(0, dotIndex)
        } else {
            originalDisplayName
        }
        val strippedBase = rawBase
            .replace(PREVIOUS_EDITED_SUFFIX_REGEX, "")
            .replace(INVALID_FILE_CHARS_REGEX, "")
            .trim('.', ' ')
            .take(MAX_BASE_NAME_LENGTH)
            .ifBlank { "photo" }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "${strippedBase}_edited_${timestamp}$extensionWithDot"
    }

    private fun uniqueDestinationFile(dir: File, displayName: String): File {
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
