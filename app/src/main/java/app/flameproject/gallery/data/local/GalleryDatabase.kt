package app.flameproject.gallery.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class MediaAnnotation(
    val mediaId: Long,
    val stableKey: String,
    val isFavorite: Boolean = false,
    val userNote: String = "",
    val userTags: List<String> = emptyList(),
    val aiSummary: String = "",
    val aiTags: List<String> = emptyList(),
    val aiOcrText: String = "",
    val aiSceneNotes: String = "",
    val aiModelUsed: String = "",
    val aiUpdatedAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val hasUserContent: Boolean
        get() = isFavorite || userNote.isNotBlank() || userTags.isNotEmpty()

    val hasAiAnalysis: Boolean
        get() = aiSummary.isNotBlank() || aiTags.isNotEmpty() || aiOcrText.isNotBlank() || aiSceneNotes.isNotBlank()
}

@Serializable
data class VideoBookmark(
    val id: Long = 0L,
    val mediaId: Long,
    val stableKey: String,
    val positionMs: Long,
    val note: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class VideoPlaybackState(
    val mediaId: Long,
    val lastPositionMs: Long = 0L,
    val externalSubtitleUri: String = "",
    val externalSubtitleName: String = "",
    val subtitleEnabled: Boolean = true,
    val updatedAt: Long = 0L
)

/**
 * Local SQLite store for media annotations, AI metadata, video bookmarks, and playback states.
 */
class GalleryDatabase(context: Context) {

    private val helper = GalleryDbHelper(context.applicationContext)
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getAllAnnotations(): Map<Long, MediaAnnotation> = withContext(Dispatchers.IO) {
        val result = LinkedHashMap<Long, MediaAnnotation>()
        helper.readableDatabase.query(
            TABLE_MEDIA_ANNOTATIONS,
            null,
            null,
            null,
            null,
            null,
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val annotation = cursor.toMediaAnnotation()
                result[annotation.mediaId] = annotation
            }
        }
        result
    }

    suspend fun getAllAnnotationsList(): List<MediaAnnotation> = withContext(Dispatchers.IO) {
        val result = mutableListOf<MediaAnnotation>()
        helper.readableDatabase.query(
            TABLE_MEDIA_ANNOTATIONS,
            null,
            null,
            null,
            null,
            null,
            "$COL_UPDATED_AT DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.toMediaAnnotation())
            }
        }
        result
    }

    suspend fun getAnnotation(mediaId: Long): MediaAnnotation? = withContext(Dispatchers.IO) {
        queryAnnotationById(helper.readableDatabase, mediaId)
    }

    suspend fun getAnnotation(mediaId: Long, stableKey: String?): MediaAnnotation? = withContext(Dispatchers.IO) {
        val db = helper.readableDatabase
        queryAnnotationById(db, mediaId)
            ?: stableKey?.takeIf { it.isNotBlank() }?.let { queryAnnotationByStableKey(db, it) }
    }

    suspend fun getAnnotationByStableKey(stableKey: String): MediaAnnotation? = withContext(Dispatchers.IO) {
        if (stableKey.isBlank()) return@withContext null
        queryAnnotationByStableKey(helper.readableDatabase, stableKey)
    }

    suspend fun upsertAnnotation(annotation: MediaAnnotation) = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        upsertAnnotationInternal(db, annotation)
    }

    suspend fun setFavorite(mediaId: Long, stableKey: String, favorite: Boolean) = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        db.inTransaction {
            val existing = queryAnnotationById(db, mediaId)
            val now = System.currentTimeMillis()
            val updated = (existing ?: MediaAnnotation(mediaId = mediaId, stableKey = stableKey)).copy(
                stableKey = stableKey.ifBlank { existing?.stableKey.orEmpty() },
                isFavorite = favorite,
                updatedAt = now
            )
            upsertAnnotationInternal(db, updated)
        }
    }

    suspend fun updateUserNoteAndTags(
        mediaId: Long,
        stableKey: String,
        userNote: String,
        userTags: List<String>
    ) = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        val cleanedTags = sanitizeTags(userTags)
        db.inTransaction {
            val existing = queryAnnotationById(db, mediaId)
            val now = System.currentTimeMillis()
            val updated = (existing ?: MediaAnnotation(mediaId = mediaId, stableKey = stableKey)).copy(
                stableKey = stableKey.ifBlank { existing?.stableKey.orEmpty() },
                userNote = userNote.trim(),
                userTags = cleanedTags,
                updatedAt = now
            )
            upsertAnnotationInternal(db, updated)
        }
    }

    suspend fun addUserTagsBatch(items: List<Pair<Long, String>>, tagsToAdd: List<String>) = withContext(Dispatchers.IO) {
        val normalizedNew = sanitizeTags(tagsToAdd)
        if (items.isEmpty() || normalizedNew.isEmpty()) return@withContext
        val db = helper.writableDatabase
        val now = System.currentTimeMillis()
        db.inTransaction {
            for ((mediaId, stableKey) in items) {
                val existing = queryAnnotationById(db, mediaId)
                val mergedTags = mergeDistinctTags(existing?.userTags.orEmpty(), normalizedNew)
                val updated = (existing ?: MediaAnnotation(mediaId = mediaId, stableKey = stableKey)).copy(
                    stableKey = stableKey.ifBlank { existing?.stableKey.orEmpty() },
                    userTags = mergedTags,
                    updatedAt = now
                )
                upsertAnnotationInternal(db, updated)
            }
        }
    }

    suspend fun updateAiAnalysis(
        mediaId: Long,
        stableKey: String,
        summary: String,
        tags: List<String>,
        ocrText: String,
        sceneNotes: String,
        modelUsed: String
    ) = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        val cleanedTags = sanitizeTags(tags)
        db.inTransaction {
            val existing = queryAnnotationById(db, mediaId)
            val now = System.currentTimeMillis()
            val updated = (existing ?: MediaAnnotation(mediaId = mediaId, stableKey = stableKey)).copy(
                stableKey = stableKey.ifBlank { existing?.stableKey.orEmpty() },
                aiSummary = summary.trim(),
                aiTags = cleanedTags,
                aiOcrText = ocrText.trim(),
                aiSceneNotes = sceneNotes.trim(),
                aiModelUsed = modelUsed.trim(),
                aiUpdatedAt = now,
                updatedAt = now
            )
            upsertAnnotationInternal(db, updated)
        }
    }

    suspend fun removeAiTag(mediaId: Long, tag: String) = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        db.inTransaction {
            val existing = queryAnnotationById(db, mediaId) ?: return@inTransaction
            val filtered = existing.aiTags.filterNot { it.equals(tag.trim(), ignoreCase = true) }
            if (filtered.size == existing.aiTags.size) return@inTransaction
            val updated = existing.copy(
                aiTags = filtered,
                updatedAt = System.currentTimeMillis()
            )
            upsertAnnotationInternal(db, updated)
        }
    }

    suspend fun clearAllAiAnalysis() = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        db.inTransaction {
            val values = ContentValues().apply {
                put(COL_AI_SUMMARY, "")
                put(COL_AI_TAGS, "[]")
                put(COL_AI_OCR_TEXT, "")
                put(COL_AI_SCENE_NOTES, "")
                put(COL_AI_MODEL_USED, "")
                put(COL_AI_UPDATED_AT, 0L)
            }
            db.update(TABLE_MEDIA_ANNOTATIONS, values, null, null)
            db.delete(
                TABLE_MEDIA_ANNOTATIONS,
                "$COL_IS_FAVORITE = 0 AND $COL_USER_NOTE = '' AND $COL_USER_TAGS = '[]'",
                null
            )
        }
    }

    suspend fun getAllBookmarks(): List<VideoBookmark> = withContext(Dispatchers.IO) {
        val result = mutableListOf<VideoBookmark>()
        helper.readableDatabase.query(
            TABLE_VIDEO_BOOKMARKS,
            null,
            null,
            null,
            null,
            null,
            "$COL_MEDIA_ID ASC, $COL_POSITION_MS ASC, $COL_ID ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.toVideoBookmark())
            }
        }
        result
    }

    suspend fun getBookmarksForVideo(mediaId: Long): List<VideoBookmark> = withContext(Dispatchers.IO) {
        val result = mutableListOf<VideoBookmark>()
        helper.readableDatabase.query(
            TABLE_VIDEO_BOOKMARKS,
            null,
            "$COL_MEDIA_ID = ?",
            arrayOf(mediaId.toString()),
            null,
            null,
            "$COL_POSITION_MS ASC, $COL_ID ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.toVideoBookmark())
            }
        }
        result
    }

    suspend fun addBookmark(
        mediaId: Long,
        stableKey: String,
        positionMs: Long,
        note: String
    ): VideoBookmark = withContext(Dispatchers.IO) {
        val createdAt = System.currentTimeMillis()
        val safePosition = positionMs.coerceAtLeast(0L)
        val trimmedNote = note.trim()
        val values = ContentValues().apply {
            put(COL_MEDIA_ID, mediaId)
            put(COL_STABLE_KEY, stableKey)
            put(COL_POSITION_MS, safePosition)
            put(COL_NOTE, trimmedNote)
            put(COL_CREATED_AT, createdAt)
        }
        val rowId = helper.writableDatabase.insertOrThrow(TABLE_VIDEO_BOOKMARKS, null, values)
        VideoBookmark(
            id = rowId,
            mediaId = mediaId,
            stableKey = stableKey,
            positionMs = safePosition,
            note = trimmedNote,
            createdAt = createdAt
        )
    }

    suspend fun updateBookmark(id: Long, note: String) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put(COL_NOTE, note.trim())
        }
        helper.writableDatabase.update(
            TABLE_VIDEO_BOOKMARKS,
            values,
            "$COL_ID = ?",
            arrayOf(id.toString())
        )
    }

    suspend fun deleteBookmark(id: Long) = withContext(Dispatchers.IO) {
        helper.writableDatabase.delete(
            TABLE_VIDEO_BOOKMARKS,
            "$COL_ID = ?",
            arrayOf(id.toString())
        )
    }

    suspend fun getPlaybackState(mediaId: Long): VideoPlaybackState? = withContext(Dispatchers.IO) {
        helper.readableDatabase.query(
            TABLE_VIDEO_PLAYBACK_STATE,
            null,
            "$COL_MEDIA_ID = ?",
            arrayOf(mediaId.toString()),
            null,
            null,
            null,
            "1"
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.toVideoPlaybackState() else null
        }
    }

    suspend fun savePlaybackState(state: VideoPlaybackState) = withContext(Dispatchers.IO) {
        val updatedAt = if (state.updatedAt > 0L) state.updatedAt else System.currentTimeMillis()
        val values = ContentValues().apply {
            put(COL_MEDIA_ID, state.mediaId)
            put(COL_LAST_POSITION_MS, state.lastPositionMs.coerceAtLeast(0L))
            put(COL_EXTERNAL_SUBTITLE_URI, state.externalSubtitleUri)
            put(COL_EXTERNAL_SUBTITLE_NAME, state.externalSubtitleName)
            put(COL_SUBTITLE_ENABLED, if (state.subtitleEnabled) 1 else 0)
            put(COL_UPDATED_AT, updatedAt)
        }
        helper.writableDatabase.insertWithOnConflict(
            TABLE_VIDEO_PLAYBACK_STATE,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    suspend fun clearAllAnnotationsAndBookmarks() = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        db.inTransaction {
            db.delete(TABLE_MEDIA_ANNOTATIONS, null, null)
            db.delete(TABLE_VIDEO_BOOKMARKS, null, null)
        }
    }

    suspend fun upsertAnnotationsAndInsertBookmarks(
        annotations: List<MediaAnnotation>,
        bookmarks: List<VideoBookmark>
    ) = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        db.inTransaction {
            for (annotation in annotations) {
                upsertAnnotationInternal(db, annotation)
            }
            for (bookmark in bookmarks) {
                val values = ContentValues().apply {
                    put(COL_MEDIA_ID, bookmark.mediaId)
                    put(COL_STABLE_KEY, bookmark.stableKey)
                    put(COL_POSITION_MS, bookmark.positionMs.coerceAtLeast(0L))
                    put(COL_NOTE, bookmark.note.trim())
                    put(COL_CREATED_AT, if (bookmark.createdAt > 0L) bookmark.createdAt else System.currentTimeMillis())
                }
                db.insert(TABLE_VIDEO_BOOKMARKS, null, values)
            }
        }
    }

    fun close() {
        helper.close()
    }

    private fun queryAnnotationById(db: SQLiteDatabase, mediaId: Long): MediaAnnotation? {
        return db.query(
            TABLE_MEDIA_ANNOTATIONS,
            null,
            "$COL_MEDIA_ID = ?",
            arrayOf(mediaId.toString()),
            null,
            null,
            null,
            "1"
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.toMediaAnnotation() else null
        }
    }

    private fun queryAnnotationByStableKey(db: SQLiteDatabase, stableKey: String): MediaAnnotation? {
        return db.query(
            TABLE_MEDIA_ANNOTATIONS,
            null,
            "$COL_STABLE_KEY = ?",
            arrayOf(stableKey),
            null,
            null,
            "$COL_UPDATED_AT DESC",
            "1"
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.toMediaAnnotation() else null
        }
    }

    private fun upsertAnnotationInternal(db: SQLiteDatabase, annotation: MediaAnnotation) {
        val values = ContentValues().apply {
            put(COL_MEDIA_ID, annotation.mediaId)
            put(COL_STABLE_KEY, annotation.stableKey)
            put(COL_IS_FAVORITE, if (annotation.isFavorite) 1 else 0)
            put(COL_USER_NOTE, annotation.userNote)
            put(COL_USER_TAGS, encodeStringList(annotation.userTags))
            put(COL_AI_SUMMARY, annotation.aiSummary)
            put(COL_AI_TAGS, encodeStringList(annotation.aiTags))
            put(COL_AI_OCR_TEXT, annotation.aiOcrText)
            put(COL_AI_SCENE_NOTES, annotation.aiSceneNotes)
            put(COL_AI_MODEL_USED, annotation.aiModelUsed)
            put(COL_AI_UPDATED_AT, annotation.aiUpdatedAt)
            put(COL_UPDATED_AT, annotation.updatedAt)
        }
        db.insertWithOnConflict(
            TABLE_MEDIA_ANNOTATIONS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    private fun Cursor.toMediaAnnotation(): MediaAnnotation = MediaAnnotation(
        mediaId = getLong(getColumnIndexOrThrow(COL_MEDIA_ID)),
        stableKey = getString(getColumnIndexOrThrow(COL_STABLE_KEY)).orEmpty(),
        isFavorite = getInt(getColumnIndexOrThrow(COL_IS_FAVORITE)) != 0,
        userNote = getString(getColumnIndexOrThrow(COL_USER_NOTE)).orEmpty(),
        userTags = decodeStringList(getString(getColumnIndexOrThrow(COL_USER_TAGS))),
        aiSummary = getString(getColumnIndexOrThrow(COL_AI_SUMMARY)).orEmpty(),
        aiTags = decodeStringList(getString(getColumnIndexOrThrow(COL_AI_TAGS))),
        aiOcrText = getString(getColumnIndexOrThrow(COL_AI_OCR_TEXT)).orEmpty(),
        aiSceneNotes = getString(getColumnIndexOrThrow(COL_AI_SCENE_NOTES)).orEmpty(),
        aiModelUsed = getString(getColumnIndexOrThrow(COL_AI_MODEL_USED)).orEmpty(),
        aiUpdatedAt = getLong(getColumnIndexOrThrow(COL_AI_UPDATED_AT)),
        updatedAt = getLong(getColumnIndexOrThrow(COL_UPDATED_AT))
    )

    private fun Cursor.toVideoBookmark(): VideoBookmark = VideoBookmark(
        id = getLong(getColumnIndexOrThrow(COL_ID)),
        mediaId = getLong(getColumnIndexOrThrow(COL_MEDIA_ID)),
        stableKey = getString(getColumnIndexOrThrow(COL_STABLE_KEY)).orEmpty(),
        positionMs = getLong(getColumnIndexOrThrow(COL_POSITION_MS)),
        note = getString(getColumnIndexOrThrow(COL_NOTE)).orEmpty(),
        createdAt = getLong(getColumnIndexOrThrow(COL_CREATED_AT))
    )

    private fun Cursor.toVideoPlaybackState(): VideoPlaybackState = VideoPlaybackState(
        mediaId = getLong(getColumnIndexOrThrow(COL_MEDIA_ID)),
        lastPositionMs = getLong(getColumnIndexOrThrow(COL_LAST_POSITION_MS)),
        externalSubtitleUri = getString(getColumnIndexOrThrow(COL_EXTERNAL_SUBTITLE_URI)).orEmpty(),
        externalSubtitleName = getString(getColumnIndexOrThrow(COL_EXTERNAL_SUBTITLE_NAME)).orEmpty(),
        subtitleEnabled = getInt(getColumnIndexOrThrow(COL_SUBTITLE_ENABLED)) != 0,
        updatedAt = getLong(getColumnIndexOrThrow(COL_UPDATED_AT))
    )

    private fun encodeStringList(items: List<String>): String =
        json.encodeToString(sanitizeTags(items))

    private fun decodeStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }

    private inline fun <T> SQLiteDatabase.inTransaction(block: () -> T): T {
        beginTransaction()
        return try {
            val result = block()
            setTransactionSuccessful()
            result
        } finally {
            endTransaction()
        }
    }

    private class GalleryDbHelper(context: Context) :
        SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

        override fun onConfigure(db: SQLiteDatabase) {
            super.onConfigure(db)
            db.enableWriteAheadLogging()
        }

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE $TABLE_MEDIA_ANNOTATIONS (
                    $COL_MEDIA_ID INTEGER PRIMARY KEY,
                    $COL_STABLE_KEY TEXT NOT NULL DEFAULT '',
                    $COL_IS_FAVORITE INTEGER NOT NULL DEFAULT 0,
                    $COL_USER_NOTE TEXT NOT NULL DEFAULT '',
                    $COL_USER_TAGS TEXT NOT NULL DEFAULT '[]',
                    $COL_AI_SUMMARY TEXT NOT NULL DEFAULT '',
                    $COL_AI_TAGS TEXT NOT NULL DEFAULT '[]',
                    $COL_AI_OCR_TEXT TEXT NOT NULL DEFAULT '',
                    $COL_AI_SCENE_NOTES TEXT NOT NULL DEFAULT '',
                    $COL_AI_MODEL_USED TEXT NOT NULL DEFAULT '',
                    $COL_AI_UPDATED_AT INTEGER NOT NULL DEFAULT 0,
                    $COL_UPDATED_AT INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX idx_media_annotations_stable_key ON $TABLE_MEDIA_ANNOTATIONS($COL_STABLE_KEY)"
            )

            db.execSQL(
                """
                CREATE TABLE $TABLE_VIDEO_BOOKMARKS (
                    $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                    $COL_MEDIA_ID INTEGER NOT NULL,
                    $COL_STABLE_KEY TEXT NOT NULL DEFAULT '',
                    $COL_POSITION_MS INTEGER NOT NULL,
                    $COL_NOTE TEXT NOT NULL DEFAULT '',
                    $COL_CREATED_AT INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX idx_video_bookmarks_media_id ON $TABLE_VIDEO_BOOKMARKS($COL_MEDIA_ID)"
            )
            db.execSQL(
                "CREATE INDEX idx_video_bookmarks_stable_key ON $TABLE_VIDEO_BOOKMARKS($COL_STABLE_KEY)"
            )

            db.execSQL(
                """
                CREATE TABLE $TABLE_VIDEO_PLAYBACK_STATE (
                    $COL_MEDIA_ID INTEGER PRIMARY KEY,
                    $COL_LAST_POSITION_MS INTEGER NOT NULL DEFAULT 0,
                    $COL_EXTERNAL_SUBTITLE_URI TEXT NOT NULL DEFAULT '',
                    $COL_EXTERNAL_SUBTITLE_NAME TEXT NOT NULL DEFAULT '',
                    $COL_SUBTITLE_ENABLED INTEGER NOT NULL DEFAULT 1,
                    $COL_UPDATED_AT INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent()
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }

    companion object {
        private const val DB_NAME = "flame_gallery.db"
        private const val DB_VERSION = 1

        private const val TABLE_MEDIA_ANNOTATIONS = "media_annotations"
        private const val TABLE_VIDEO_BOOKMARKS = "video_bookmarks"
        private const val TABLE_VIDEO_PLAYBACK_STATE = "video_playback_state"

        private const val COL_ID = "id"
        private const val COL_MEDIA_ID = "media_id"
        private const val COL_STABLE_KEY = "stable_key"
        private const val COL_IS_FAVORITE = "is_favorite"
        private const val COL_USER_NOTE = "user_note"
        private const val COL_USER_TAGS = "user_tags"
        private const val COL_AI_SUMMARY = "ai_summary"
        private const val COL_AI_TAGS = "ai_tags"
        private const val COL_AI_OCR_TEXT = "ai_ocr_text"
        private const val COL_AI_SCENE_NOTES = "ai_scene_notes"
        private const val COL_AI_MODEL_USED = "ai_model_used"
        private const val COL_AI_UPDATED_AT = "ai_updated_at"
        private const val COL_UPDATED_AT = "updated_at"
        private const val COL_POSITION_MS = "position_ms"
        private const val COL_NOTE = "note"
        private const val COL_CREATED_AT = "created_at"
        private const val COL_LAST_POSITION_MS = "last_position_ms"
        private const val COL_EXTERNAL_SUBTITLE_URI = "external_subtitle_uri"
        private const val COL_EXTERNAL_SUBTITLE_NAME = "external_subtitle_name"
        private const val COL_SUBTITLE_ENABLED = "subtitle_enabled"

        internal fun sanitizeTags(tags: List<String>): List<String> {
            val seen = HashSet<String>()
            val cleaned = ArrayList<String>(tags.size)
            for (raw in tags) {
                val trimmed = raw.trim()
                if (trimmed.isNotEmpty() && seen.add(trimmed.lowercase())) {
                    cleaned.add(trimmed)
                }
            }
            return cleaned
        }

        internal fun mergeDistinctTags(first: List<String>, second: List<String>): List<String> =
            sanitizeTags(first + second)
    }
}
