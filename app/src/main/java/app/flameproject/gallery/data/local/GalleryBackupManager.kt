package app.flameproject.gallery.data.local

import android.content.Context
import android.net.Uri
import app.flameproject.gallery.data.media.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

@Serializable
data class GalleryBackupPayload(
    val version: Int = CURRENT_VERSION,
    val exportedAt: Long,
    val annotations: List<MediaAnnotation>,
    val videoBookmarks: List<VideoBookmark>
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

data class BackupRestoreSummary(
    val restoredAnnotations: Int,
    val restoredBookmarks: Int
)

internal data class MergedBackupPlan(
    val annotationsToUpsert: List<MediaAnnotation>,
    val bookmarksToInsert: List<VideoBookmark>
)

/**
 * Serializes and merges local annotations and video bookmarks to and from JSON files.
 */
object GalleryBackupManager {

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    fun encodeBackup(payload: GalleryBackupPayload): String = json.encodeToString(payload)

    fun decodeBackup(rawJson: String): GalleryBackupPayload =
        json.decodeFromString<GalleryBackupPayload>(rawJson)

    suspend fun exportToStream(
        database: GalleryDatabase,
        outputStream: OutputStream
    ): GalleryBackupPayload = withContext(Dispatchers.IO) {
        val payload = GalleryBackupPayload(
            version = GalleryBackupPayload.CURRENT_VERSION,
            exportedAt = System.currentTimeMillis(),
            annotations = database.getAllAnnotationsList(),
            videoBookmarks = database.getAllBookmarks()
        )
        val encoded = encodeBackup(payload)
        outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write(encoded)
            writer.flush()
        }
        payload
    }

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        database: GalleryDatabase
    ): Result<GalleryBackupPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: context.contentResolver.openOutputStream(uri)
                ?: error("Unable to open output stream for backup destination")
            stream.use { exportToStream(database, it) }
        }
    }

    suspend fun importFromStream(
        inputStream: InputStream,
        database: GalleryDatabase,
        mediaItems: List<MediaItem> = emptyList()
    ): BackupRestoreSummary = withContext(Dispatchers.IO) {
        val raw = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val payload = decodeBackup(raw)
        val existingAnnotations = database.getAllAnnotations()
        val existingBookmarks = database.getAllBookmarks()

        val existingMediaIds = mediaItems.mapTo(HashSet(mediaItems.size)) { it.id }
        val mediaIdByStableKey = buildMap(mediaItems.size) {
            for (item in mediaItems) {
                if (item.stableKey.isNotBlank()) {
                    put(item.stableKey, item.id)
                }
            }
        }

        val plan = buildMergePlan(
            payload = payload,
            existingAnnotations = existingAnnotations,
            existingBookmarks = existingBookmarks,
            existingMediaIds = existingMediaIds,
            mediaIdByStableKey = mediaIdByStableKey
        )

        database.upsertAnnotationsAndInsertBookmarks(
            annotations = plan.annotationsToUpsert,
            bookmarks = plan.bookmarksToInsert
        )

        BackupRestoreSummary(
            restoredAnnotations = plan.annotationsToUpsert.size,
            restoredBookmarks = plan.bookmarksToInsert.size
        )
    }

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        database: GalleryDatabase,
        mediaItems: List<MediaItem> = emptyList()
    ): Result<BackupRestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openInputStream(uri)
                ?: error("Unable to open input stream for backup source")
            stream.use { importFromStream(it, database, mediaItems) }
        }
    }

    internal fun buildMergePlan(
        payload: GalleryBackupPayload,
        existingAnnotations: Map<Long, MediaAnnotation>,
        existingBookmarks: List<VideoBookmark>,
        existingMediaIds: Set<Long>,
        mediaIdByStableKey: Map<String, Long>
    ): MergedBackupPlan {
        val existingByStableKey = existingAnnotations.values
            .filter { it.stableKey.isNotBlank() }
            .associateBy { it.stableKey }

        val mergedAnnotations = LinkedHashMap<Long, MediaAnnotation>()
        for (incoming in payload.annotations) {
            val targetId = resolveTargetMediaId(
                incomingId = incoming.mediaId,
                stableKey = incoming.stableKey,
                existingMediaIds = existingMediaIds,
                mediaIdByStableKey = mediaIdByStableKey
            )
            val base = mergedAnnotations[targetId]
                ?: existingAnnotations[targetId]
                ?: incoming.stableKey.takeIf { it.isNotBlank() }?.let { existingByStableKey[it] }

            mergedAnnotations[targetId] = mergeAnnotation(base, incoming, targetId)
        }

        val existingBookmarkKeys = existingBookmarks.mapTo(HashSet(existingBookmarks.size)) {
            BookmarkKey(it.mediaId, it.positionMs, it.note.trim())
        }
        val bookmarksToInsert = mutableListOf<VideoBookmark>()
        for (incoming in payload.videoBookmarks) {
            val targetId = resolveTargetMediaId(
                incomingId = incoming.mediaId,
                stableKey = incoming.stableKey,
                existingMediaIds = existingMediaIds,
                mediaIdByStableKey = mediaIdByStableKey
            )
            val trimmedNote = incoming.note.trim()
            val safePos = incoming.positionMs.coerceAtLeast(0L)
            val key = BookmarkKey(targetId, safePos, trimmedNote)
            if (existingBookmarkKeys.add(key)) {
                bookmarksToInsert.add(
                    incoming.copy(
                        id = 0L,
                        mediaId = targetId,
                        positionMs = safePos,
                        note = trimmedNote
                    )
                )
            }
        }

        return MergedBackupPlan(
            annotationsToUpsert = mergedAnnotations.values.toList(),
            bookmarksToInsert = bookmarksToInsert
        )
    }

    private fun resolveTargetMediaId(
        incomingId: Long,
        stableKey: String,
        existingMediaIds: Set<Long>,
        mediaIdByStableKey: Map<String, Long>
    ): Long {
        if (incomingId in existingMediaIds) return incomingId
        if (stableKey.isNotBlank()) {
            mediaIdByStableKey[stableKey]?.let { return it }
        }
        return incomingId
    }

    private fun mergeAnnotation(
        existing: MediaAnnotation?,
        incoming: MediaAnnotation,
        targetMediaId: Long
    ): MediaAnnotation {
        if (existing == null) {
            return incoming.copy(
                mediaId = targetMediaId,
                userTags = GalleryDatabase.sanitizeTags(incoming.userTags),
                aiTags = GalleryDatabase.sanitizeTags(incoming.aiTags)
            )
        }

        val preferIncomingAi = incoming.hasAiAnalysis &&
            (!existing.hasAiAnalysis || incoming.aiUpdatedAt >= existing.aiUpdatedAt)

        return MediaAnnotation(
            mediaId = targetMediaId,
            stableKey = incoming.stableKey.ifBlank { existing.stableKey },
            isFavorite = existing.isFavorite || incoming.isFavorite,
            userNote = if (incoming.userNote.isNotBlank()) incoming.userNote.trim() else existing.userNote,
            userTags = GalleryDatabase.mergeDistinctTags(existing.userTags, incoming.userTags),
            aiSummary = if (preferIncomingAi) incoming.aiSummary.trim() else existing.aiSummary,
            aiTags = if (preferIncomingAi) {
                GalleryDatabase.sanitizeTags(incoming.aiTags)
            } else {
                existing.aiTags
            },
            aiOcrText = if (preferIncomingAi) incoming.aiOcrText.trim() else existing.aiOcrText,
            aiSceneNotes = if (preferIncomingAi) incoming.aiSceneNotes.trim() else existing.aiSceneNotes,
            aiModelUsed = if (preferIncomingAi) incoming.aiModelUsed.trim() else existing.aiModelUsed,
            aiUpdatedAt = maxOf(existing.aiUpdatedAt, incoming.aiUpdatedAt),
            updatedAt = maxOf(existing.updatedAt, incoming.updatedAt)
        )
    }

    private data class BookmarkKey(
        val mediaId: Long,
        val positionMs: Long,
        val note: String
    )
}
