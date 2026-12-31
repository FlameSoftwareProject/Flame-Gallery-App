package app.flameproject.gallery.data.media

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import app.flameproject.gallery.data.local.FolderSortOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

data class CopyMoveResult(
    val copiedCount: Int,
    val createdUris: List<Uri>,
    val pendingDeleteUris: List<Uri>,
    val deleteIntentSender: IntentSender? = null,
    val errorMessage: String? = null
)

sealed interface RenameResult {
    data class Success(val newDisplayName: String) : RenameResult
    data class NeedsConsent(val intentSender: IntentSender, val pendingDisplayName: String) : RenameResult
    data class Failure(val reason: String) : RenameResult
}

/**
 * Queries and mutates device photos and videos exclusively through standard MediaStore APIs.
 */
class MediaRepository(context: Context) {

    private val appContext = context.applicationContext
    private val contentResolver = appContext.contentResolver

    suspend fun loadAllMedia(includeVideos: Boolean = true): List<MediaItem> = withContext(Dispatchers.IO) {
        val items = ArrayList<MediaItem>(256)
        runCatching {
            items.addAll(queryImages())
            if (includeVideos) {
                items.addAll(queryVideos())
            }
        }
        items.sortWith(
            compareByDescending<MediaItem> { it.effectiveTimestampMs }
                .thenByDescending { it.id }
        )
        items
    }

    fun buildFolders(
        items: List<MediaItem>,
        pinnedIds: Set<String>,
        hiddenIds: Set<String>,
        sortOrder: FolderSortOrder
    ): List<MediaFolder> {
        if (items.isEmpty()) return emptyList()

        val folders = items.groupBy { it.bucketId }.map { (bucketId, group) ->
            var newest = group[0]
            var photoCount = 0
            var videoCount = 0
            for (item in group) {
                if (item.effectiveTimestampMs > newest.effectiveTimestampMs) {
                    newest = item
                }
                if (item.mediaType == MediaType.VIDEO) {
                    videoCount++
                } else {
                    photoCount++
                }
            }
            MediaFolder(
                bucketId = bucketId,
                name = newest.bucketName,
                relativePath = newest.relativePath,
                coverUri = newest.uri,
                itemCount = group.size,
                photoCount = photoCount,
                videoCount = videoCount,
                latestTimestampMs = newest.effectiveTimestampMs,
                isPinned = bucketId in pinnedIds,
                isHidden = bucketId in hiddenIds
            )
        }

        val orderComparator = when (sortOrder) {
            FolderSortOrder.RECENT -> compareByDescending<MediaFolder> { it.latestTimestampMs }
                .thenBy { it.name.lowercase(Locale.ROOT) }
            FolderSortOrder.NAME -> compareBy<MediaFolder> { it.name.lowercase(Locale.ROOT) }
                .thenByDescending { it.latestTimestampMs }
            FolderSortOrder.COUNT -> compareByDescending<MediaFolder> { it.itemCount }
                .thenByDescending { it.latestTimestampMs }
        }

        return folders.sortedWith(
            compareByDescending<MediaFolder> { it.isPinned }.then(orderComparator)
        )
    }

    suspend fun readExifDetails(item: MediaItem): MediaExifDetails = withContext(Dispatchers.IO) {
        if (item.mediaType != MediaType.IMAGE) return@withContext MediaExifDetails()
        runCatching {
            contentResolver.openInputStream(item.uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val latLong = exif.latLong
                MediaExifDetails(
                    cameraMake = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim()?.takeIf { it.isNotEmpty() },
                    cameraModel = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim()?.takeIf { it.isNotEmpty() },
                    aperture = formatAperture(exif),
                    exposureTime = formatExposureTime(exif),
                    iso = formatIso(exif),
                    focalLength = formatFocalLength(exif),
                    dateTimeOriginal = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?: exif.getAttribute(ExifInterface.TAG_DATETIME)?.trim()?.takeIf { it.isNotEmpty() },
                    latitude = latLong?.getOrNull(0),
                    longitude = latLong?.getOrNull(1),
                    orientation = exif.rotationDegrees
                )
            } ?: MediaExifDetails()
        }.getOrDefault(MediaExifDetails())
    }

    suspend fun extractVideoFrame(
        uri: Uri,
        positionMs: Long,
        maxDimension: Int = DEFAULT_MAX_DIMENSION
    ): Bitmap? = withContext(Dispatchers.IO) {
        val safeMax = maxDimension.coerceAtLeast(64)
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(appContext, uri)
            val timeUs = positionMs.coerceAtLeast(0L) * 1000L
            val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: retriever.frameAtTime
                ?: return@withContext null
            scaleDownBitmap(frame, safeMax)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun loadScaledBitmap(
        uri: Uri,
        maxDimension: Int = DEFAULT_MAX_DIMENSION
    ): Bitmap? = withContext(Dispatchers.IO) {
        val safeMax = maxDimension.coerceAtLeast(64)
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: return@runCatching null

            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, safeMax)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            val decoded = contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@runCatching null

            val exifOrientation = runCatching {
                contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            orientAndScaleBitmap(decoded, exifOrientation, safeMax)
        }.getOrNull()
    }

    fun createTrashIntentSender(uris: List<Uri>): IntentSender? {
        if (uris.isEmpty() || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return runCatching {
            MediaStore.createTrashRequest(contentResolver, uris, true).intentSender
        }.getOrNull()
    }

    fun createDeleteIntentSender(uris: List<Uri>): IntentSender? {
        if (uris.isEmpty() || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return runCatching {
            MediaStore.createDeleteRequest(contentResolver, uris).intentSender
        }.getOrNull()
    }

    fun createWriteIntentSender(uris: List<Uri>): IntentSender? {
        if (uris.isEmpty() || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return runCatching {
            MediaStore.createWriteRequest(contentResolver, uris).intentSender
        }.getOrNull()
    }

    suspend fun deleteMediaLegacy(uris: List<Uri>): Pair<Int, IntentSender?> = withContext(Dispatchers.IO) {
        var deletedCount = 0
        for (uri in uris) {
            try {
                val rows = contentResolver.delete(uri, null, null)
                if (rows > 0) deletedCount++
            } catch (e: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                    return@withContext deletedCount to e.userAction.actionIntent.intentSender
                }
            } catch (_: Throwable) {
                // Skip unreadable or already-removed entries.
            }
        }
        deletedCount to null
    }

    suspend fun copyOrMoveMediaToFolder(
        items: List<MediaItem>,
        targetFolderName: String,
        moveAfterCopy: Boolean
    ): CopyMoveResult = withContext(Dispatchers.IO) {
        val sanitizedFolder = sanitizeFolderName(targetFolderName)
        if (sanitizedFolder.isEmpty()) {
            return@withContext CopyMoveResult(
                copiedCount = 0,
                createdUris = emptyList(),
                pendingDeleteUris = emptyList(),
                errorMessage = "Invalid destination folder name"
            )
        }

        val createdUris = mutableListOf<Uri>()
        val copiedSourceUris = mutableListOf<Uri>()
        var lastError: String? = null

        for (item in items) {
            val created = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                copyItemScoped(item, sanitizedFolder)
            } else {
                copyItemLegacy(item, sanitizedFolder)
            }
            created.onSuccess { newUri ->
                createdUris.add(newUri)
                copiedSourceUris.add(item.uri)
            }.onFailure { err ->
                lastError = err.message ?: err::class.java.simpleName
            }
        }

        if (!moveAfterCopy || copiedSourceUris.isEmpty()) {
            return@withContext CopyMoveResult(
                copiedCount = createdUris.size,
                createdUris = createdUris,
                pendingDeleteUris = emptyList(),
                errorMessage = if (createdUris.isEmpty()) lastError else null
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val deleteSender = createDeleteIntentSender(copiedSourceUris)
            return@withContext CopyMoveResult(
                copiedCount = createdUris.size,
                createdUris = createdUris,
                pendingDeleteUris = copiedSourceUris,
                deleteIntentSender = deleteSender
            )
        }

        val remainingUris = mutableListOf<Uri>()
        var consentSender: IntentSender? = null
        for ((index, sourceUri) in copiedSourceUris.withIndex()) {
            try {
                contentResolver.delete(sourceUri, null, null)
            } catch (e: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                    consentSender = e.userAction.actionIntent.intentSender
                    remainingUris.addAll(copiedSourceUris.subList(index, copiedSourceUris.size))
                    break
                }
            } catch (_: Throwable) {
                remainingUris.add(sourceUri)
            }
        }

        CopyMoveResult(
            copiedCount = createdUris.size,
            createdUris = createdUris,
            pendingDeleteUris = remainingUris,
            deleteIntentSender = consentSender
        )
    }

    suspend fun renameMedia(item: MediaItem, newBaseName: String): RenameResult = withContext(Dispatchers.IO) {
        val cleanedBase = sanitizeFileName(newBaseName)
        if (cleanedBase.isEmpty()) {
            return@withContext RenameResult.Failure("File name cannot be empty")
        }

        val finalDisplayName = buildRenamedDisplayName(item.displayName, cleanedBase)
        if (finalDisplayName == item.displayName) {
            return@withContext RenameResult.Success(finalDisplayName)
        }

        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && !item.filePath.isNullOrBlank()) {
                val sourceFile = File(item.filePath)
                val parent = sourceFile.parentFile
                if (sourceFile.exists() && parent != null) {
                    val targetFile = File(parent, finalDisplayName)
                    if (targetFile.exists()) {
                        return@withContext RenameResult.Failure("A file with that name already exists")
                    }
                    if (!sourceFile.renameTo(targetFile)) {
                        return@withContext RenameResult.Failure("Unable to rename file")
                    }
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, finalDisplayName)
                        @Suppress("DEPRECATION")
                        put(MediaStore.MediaColumns.DATA, targetFile.absolutePath)
                    }
                    contentResolver.update(item.uri, values, null, null)
                    return@withContext RenameResult.Success(finalDisplayName)
                }
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, finalDisplayName)
            }
            val updatedRows = contentResolver.update(item.uri, values, null, null)
            if (updatedRows > 0) {
                RenameResult.Success(finalDisplayName)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val sender = MediaStore.createWriteRequest(contentResolver, listOf(item.uri)).intentSender
                RenameResult.NeedsConsent(sender, finalDisplayName)
            } else {
                RenameResult.Failure("MediaStore did not update the entry")
            }
        } catch (e: SecurityException) {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    val sender = MediaStore.createWriteRequest(contentResolver, listOf(item.uri)).intentSender
                    RenameResult.NeedsConsent(sender, finalDisplayName)
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException -> {
                    RenameResult.NeedsConsent(e.userAction.actionIntent.intentSender, finalDisplayName)
                }
                else -> RenameResult.Failure(e.message ?: "Permission denied")
            }
        } catch (e: Throwable) {
            RenameResult.Failure(e.message ?: "Unable to rename file")
        }
    }

    private fun queryImages(): List<MediaItem> {
        val projection = buildList {
            add(MediaStore.Images.Media._ID)
            add(MediaStore.Images.Media.DISPLAY_NAME)
            add(MediaStore.Images.Media.MIME_TYPE)
            add(MediaStore.Images.Media.SIZE)
            add(MediaStore.Images.Media.WIDTH)
            add(MediaStore.Images.Media.HEIGHT)
            add(MediaStore.Images.Media.DATE_ADDED)
            add(MediaStore.Images.Media.DATE_MODIFIED)
            add(MediaStore.Images.Media.DATE_TAKEN)
            add(MediaStore.Images.Media.BUCKET_ID)
            add(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Images.Media.RELATIVE_PATH)
            }
            @Suppress("DEPRECATION")
            add(MediaStore.Images.Media.DATA)
        }.toTypedArray()

        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.MediaColumns.IS_PENDING} = 0"
        } else {
            null
        }

        val results = ArrayList<MediaItem>()
        contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            "${MediaStore.Images.Media.DATE_MODIFIED} DESC"
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
            val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val widthIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
            val heightIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
            val addedIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val modifiedIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            val takenIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val bucketIdIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
            val bucketNameIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val relPathIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
            } else {
                -1
            }
            @Suppress("DEPRECATION")
            val dataIdx = cursor.getColumnIndex(MediaStore.Images.Media.DATA)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIdx)
                val displayName = cursor.getString(nameIdx).orEmpty()
                if (displayName.isBlank()) continue
                val filePath = if (dataIdx >= 0) cursor.getString(dataIdx) else null
                val rawRelative = if (relPathIdx >= 0) cursor.getString(relPathIdx) else null
                val rawBucketName = cursor.getString(bucketNameIdx).orEmpty()
                val relativePath = resolveRelativePath(rawRelative, filePath, rawBucketName)
                val bucketName = rawBucketName.ifBlank { extractFolderName(relativePath) }
                val bucketId = cursor.getString(bucketIdIdx)?.takeIf { it.isNotBlank() }
                    ?: relativePath.ifBlank { "root" }

                results.add(
                    MediaItem(
                        id = id,
                        uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id),
                        displayName = displayName,
                        mimeType = cursor.getString(mimeIdx).orEmpty().ifBlank { "image/*" },
                        mediaType = MediaType.IMAGE,
                        sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L),
                        width = cursor.getInt(widthIdx).coerceAtLeast(0),
                        height = cursor.getInt(heightIdx).coerceAtLeast(0),
                        durationMs = 0L,
                        dateAddedSec = cursor.getLong(addedIdx).coerceAtLeast(0L),
                        dateModifiedSec = cursor.getLong(modifiedIdx).coerceAtLeast(0L),
                        dateTakenMs = cursor.getLong(takenIdx).coerceAtLeast(0L),
                        bucketId = bucketId,
                        bucketName = bucketName,
                        relativePath = relativePath,
                        filePath = filePath
                    )
                )
            }
        }
        return results
    }

    private fun queryVideos(): List<MediaItem> {
        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.DATE_MODIFIED)
            add(MediaStore.Video.Media.DATE_TAKEN)
            add(MediaStore.Video.Media.BUCKET_ID)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            }
            @Suppress("DEPRECATION")
            add(MediaStore.Video.Media.DATA)
        }.toTypedArray()

        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.MediaColumns.IS_PENDING} = 0"
        } else {
            null
        }

        val results = ArrayList<MediaItem>()
        contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
            val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val widthIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
            val heightIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
            val durationIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val addedIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
            val modifiedIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
            val takenIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_TAKEN)
            val bucketIdIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_ID)
            val bucketNameIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            val relPathIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
            } else {
                -1
            }
            @Suppress("DEPRECATION")
            val dataIdx = cursor.getColumnIndex(MediaStore.Video.Media.DATA)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIdx)
                val displayName = cursor.getString(nameIdx).orEmpty()
                if (displayName.isBlank()) continue
                val filePath = if (dataIdx >= 0) cursor.getString(dataIdx) else null
                val rawRelative = if (relPathIdx >= 0) cursor.getString(relPathIdx) else null
                val rawBucketName = cursor.getString(bucketNameIdx).orEmpty()
                val relativePath = resolveRelativePath(rawRelative, filePath, rawBucketName)
                val bucketName = rawBucketName.ifBlank { extractFolderName(relativePath) }
                val bucketId = cursor.getString(bucketIdIdx)?.takeIf { it.isNotBlank() }
                    ?: relativePath.ifBlank { "root" }

                results.add(
                    MediaItem(
                        id = id,
                        uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id),
                        displayName = displayName,
                        mimeType = cursor.getString(mimeIdx).orEmpty().ifBlank { "video/*" },
                        mediaType = MediaType.VIDEO,
                        sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L),
                        width = cursor.getInt(widthIdx).coerceAtLeast(0),
                        height = cursor.getInt(heightIdx).coerceAtLeast(0),
                        durationMs = cursor.getLong(durationIdx).coerceAtLeast(0L),
                        dateAddedSec = cursor.getLong(addedIdx).coerceAtLeast(0L),
                        dateModifiedSec = cursor.getLong(modifiedIdx).coerceAtLeast(0L),
                        dateTakenMs = cursor.getLong(takenIdx).coerceAtLeast(0L),
                        bucketId = bucketId,
                        bucketName = bucketName,
                        relativePath = relativePath,
                        filePath = filePath
                    )
                )
            }
        }
        return results
    }

    private fun copyItemScoped(item: MediaItem, sanitizedFolder: String): Result<Uri> = runCatching {
        val collectionUri = if (item.mediaType == MediaType.VIDEO) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val baseDir = if (item.mediaType == MediaType.VIDEO) {
            Environment.DIRECTORY_MOVIES
        } else {
            Environment.DIRECTORY_PICTURES
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, item.displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$baseDir/$sanitizedFolder/")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }

        val destUri = contentResolver.insert(collectionUri, values)
            ?: error("Unable to insert destination MediaStore entry")

        try {
            val input = contentResolver.openInputStream(item.uri)
                ?: error("Unable to read source media")
            val output = contentResolver.openOutputStream(destUri)
                ?: error("Unable to write destination media")
            input.use { src ->
                output.use { dst ->
                    src.copyTo(dst, COPY_BUFFER_SIZE)
                    dst.flush()
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val finalizeValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                contentResolver.update(destUri, finalizeValues, null, null)
            }
            destUri
        } catch (t: Throwable) {
            runCatching { contentResolver.delete(destUri, null, null) }
            throw t
        }
    }

    @Suppress("DEPRECATION")
    private fun copyItemLegacy(item: MediaItem, sanitizedFolder: String): Result<Uri> = runCatching {
        val isVideo = item.mediaType == MediaType.VIDEO
        val publicType = if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        val targetDir = File(Environment.getExternalStoragePublicDirectory(publicType), sanitizedFolder)
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            error("Unable to create folder ${targetDir.absolutePath}")
        }
        val targetFile = uniqueDestinationFile(targetDir, item.displayName)
        val input = contentResolver.openInputStream(item.uri)
            ?: error("Unable to read source media")
        input.use { src ->
            FileOutputStream(targetFile).use { dst ->
                src.copyTo(dst, COPY_BUFFER_SIZE)
                dst.flush()
            }
        }

        val collectionUri = if (isVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val nowSec = System.currentTimeMillis() / 1000L
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, targetFile.name)
            put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
            put(MediaStore.MediaColumns.DATA, targetFile.absolutePath)
            put(MediaStore.MediaColumns.SIZE, targetFile.length())
            put(MediaStore.MediaColumns.DATE_ADDED, nowSec)
            put(MediaStore.MediaColumns.DATE_MODIFIED, nowSec)
        }
        contentResolver.insert(collectionUri, values) ?: Uri.fromFile(targetFile)
    }

    private fun resolveRelativePath(rawRelative: String?, filePath: String?, bucketName: String): String {
        val cleanedRelative = rawRelative?.trim().orEmpty()
        if (cleanedRelative.isNotEmpty()) {
            return if (cleanedRelative.endsWith("/")) cleanedRelative else "$cleanedRelative/"
        }
        if (!filePath.isNullOrBlank()) {
            val parent = File(filePath).parent.orEmpty().replace('\\', '/')
            if (parent.isNotEmpty()) {
                val stripped = stripStoragePrefix(parent).trim('/')
                if (stripped.isNotEmpty()) return "$stripped/"
            }
        }
        val fallback = bucketName.trim('/')
        return if (fallback.isNotEmpty()) "$fallback/" else ""
    }

    private fun stripStoragePrefix(path: String): String {
        val normalized = path.replace('\\', '/')
        val emulatedMarker = "/storage/emulated/"
        val idx = normalized.indexOf(emulatedMarker)
        if (idx >= 0) {
            val afterUser = normalized.indexOf('/', idx + emulatedMarker.length)
            if (afterUser >= 0) return normalized.substring(afterUser + 1)
        }
        val sdcardMarker = "/sdcard/"
        val sdIdx = normalized.indexOf(sdcardMarker)
        if (sdIdx >= 0) return normalized.substring(sdIdx + sdcardMarker.length)
        return normalized.trimStart('/')
    }

    private fun extractFolderName(relativePath: String): String {
        val trimmed = relativePath.trim('/')
        if (trimmed.isEmpty()) return ROOT_FOLDER_NAME
        return trimmed.substringAfterLast('/')
    }

    private fun formatAperture(exif: ExifInterface): String? {
        val fNumber = exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, -1.0)
            .takeIf { it > 0.0 }
            ?: exif.getAttributeDouble(ExifInterface.TAG_APERTURE_VALUE, -1.0)
                .takeIf { it > 0.0 }
                ?.let { apex -> Math.pow(2.0, apex / 2.0) }
            ?: return null
        return "f/${formatDecimal(fNumber)}"
    }

    private fun formatExposureTime(exif: ExifInterface): String? {
        val seconds = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, -1.0)
        if (seconds <= 0.0) return null
        return if (seconds < 1.0) {
            val denominator = (1.0 / seconds).roundToInt().coerceAtLeast(1)
            "1/$denominator s"
        } else {
            "${formatDecimal(seconds)} s"
        }
    }

    private fun formatIso(exif: ExifInterface): String? {
        @Suppress("DEPRECATION")
        val raw = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
            ?: exif.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS)
        return raw?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun formatFocalLength(exif: ExifInterface): String? {
        val mm = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, -1.0)
        if (mm <= 0.0) return null
        return "${formatDecimal(mm)} mm"
    }

    private fun formatDecimal(value: Double): String {
        val rounded = (value * 10.0).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", rounded)
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var inSampleSize = 1
        var longestSide = max(width, height)
        while (longestSide / 2 >= maxDimension) {
            inSampleSize *= 2
            longestSide /= 2
        }
        return inSampleSize
    }

    private fun scaleDownBitmap(source: Bitmap, maxDimension: Int): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxDimension) return source
        val scale = maxDimension.toFloat() / longest.toFloat()
        val targetWidth = (source.width * scale).roundToInt().coerceAtLeast(1)
        val targetHeight = (source.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true)
        if (scaled !== source) {
            source.recycle()
        }
        return scaled
    }

    private fun orientAndScaleBitmap(source: Bitmap, orientation: Int, maxDimension: Int): Bitmap {
        val matrix = Matrix()
        var needsTransform = true
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            else -> needsTransform = false
        }

        val longest = max(source.width, source.height)
        if (longest > maxDimension) {
            val scale = maxDimension.toFloat() / longest.toFloat()
            matrix.postScale(scale, scale)
            needsTransform = true
        }

        if (!needsTransform) return source

        val transformed = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (transformed !== source) {
            source.recycle()
        }
        return transformed
    }

    private fun sanitizeFolderName(raw: String): String =
        raw.trim()
            .replace("..", "")
            .replace(INVALID_FILE_CHARS_REGEX, "")
            .trim('.', ' ')

    private fun sanitizeFileName(raw: String): String =
        raw.trim()
            .replace(INVALID_FILE_CHARS_REGEX, "")
            .trim('.', ' ')

    private fun buildRenamedDisplayName(originalDisplayName: String, cleanedBaseName: String): String {
        val dotIndex = originalDisplayName.lastIndexOf('.')
        val ext = if (dotIndex in 1 until originalDisplayName.lastIndex) {
            originalDisplayName.substring(dotIndex)
        } else {
            ""
        }
        if (ext.isEmpty()) return cleanedBaseName
        return if (cleanedBaseName.endsWith(ext, ignoreCase = true)) {
            cleanedBaseName
        } else {
            "$cleanedBaseName$ext"
        }
    }

    private fun uniqueDestinationFile(dir: File, displayName: String): File {
        val initial = File(dir, displayName)
        if (!initial.exists()) return initial

        val dotIndex = displayName.lastIndexOf('.')
        val base = if (dotIndex > 0) displayName.substring(0, dotIndex) else displayName
        val ext = if (dotIndex > 0) displayName.substring(dotIndex) else ""

        var counter = 1
        while (true) {
            val candidate = File(dir, "$base ($counter)$ext")
            if (!candidate.exists()) return candidate
            counter++
        }
    }

    companion object {
        private const val DEFAULT_MAX_DIMENSION = 768
        private const val COPY_BUFFER_SIZE = 64 * 1024
        private const val ROOT_FOLDER_NAME = "Internal Storage"
        private val INVALID_FILE_CHARS_REGEX = Regex("[/\\\\:*?\"<>|\\r\\n\\t]")
    }
}
