package app.flameproject.gallery.data.media

import android.net.Uri

enum class MediaType {
    IMAGE,
    VIDEO
}

enum class SmartCollectionType {
    FAVORITES,
    VIDEOS,
    SCREENSHOTS,
    NOTED,
    AI_ANALYZED
}

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val mediaType: MediaType,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val dateTakenMs: Long,
    val bucketId: String,
    val bucketName: String,
    val relativePath: String,
    val filePath: String?
) {
    val stableKey: String
        get() = "$relativePath$displayName"

    val effectiveTimestampMs: Long
        get() = when {
            dateTakenMs > 0L -> dateTakenMs
            dateModifiedSec > 0L -> dateModifiedSec * 1000L
            dateAddedSec > 0L -> dateAddedSec * 1000L
            else -> 0L
        }

    val isGif: Boolean
        get() = mimeType.equals("image/gif", ignoreCase = true) ||
            displayName.endsWith(".gif", ignoreCase = true)

    val isVideo: Boolean
        get() = mediaType == MediaType.VIDEO

    val isScreenshot: Boolean
        get() = bucketName.contains("screenshot", ignoreCase = true) ||
            relativePath.contains("screenshot", ignoreCase = true) ||
            displayName.startsWith("screenshot", ignoreCase = true)
}

data class MediaFolder(
    val bucketId: String,
    val name: String,
    val relativePath: String,
    val coverUri: Uri,
    val itemCount: Int,
    val photoCount: Int,
    val videoCount: Int,
    val latestTimestampMs: Long,
    val isPinned: Boolean = false,
    val isHidden: Boolean = false
)

data class MediaExifDetails(
    val cameraMake: String? = null,
    val cameraModel: String? = null,
    val aperture: String? = null,
    val exposureTime: String? = null,
    val iso: String? = null,
    val focalLength: String? = null,
    val dateTimeOriginal: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val orientation: Int = 0
)

data class DuplicateGroup(
    val sha256: String,
    val fileSizeBytes: Long,
    val items: List<MediaItem>
) {
    val reclaimableBytes: Long
        get() = (items.size - 1).coerceAtLeast(0) * fileSizeBytes
}
