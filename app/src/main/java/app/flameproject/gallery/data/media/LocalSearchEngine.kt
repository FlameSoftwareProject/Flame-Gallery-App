package app.flameproject.gallery.data.media

import app.flameproject.gallery.data.local.MediaAnnotation
import app.flameproject.gallery.data.local.VideoBookmark
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class SearchMediaFilter {
    ALL,
    PHOTOS,
    VIDEOS,
    GIFS
}

enum class SearchDateFilter {
    ANY,
    TODAY,
    THIS_WEEK,
    THIS_MONTH,
    THIS_YEAR
}

data class SearchFilterState(
    val query: String = "",
    val mediaFilter: SearchMediaFilter = SearchMediaFilter.ALL,
    val dateFilter: SearchDateFilter = SearchDateFilter.ANY,
    val favoritesOnly: Boolean = false,
    val notedOnly: Boolean = false,
    val aiIndexedOnly: Boolean = false,
    val bucketId: String? = null
)

enum class SearchMatchSource {
    FILENAME,
    FOLDER,
    USER_NOTE,
    CUSTOM_TAG,
    VIDEO_BOOKMARK,
    AI_SUMMARY,
    AI_TAG,
    AI_OCR,
    DATE
}

data class SearchHit(
    val mediaId: Long,
    val score: Int,
    val matchSources: Set<SearchMatchSource>,
    val matchedBookmark: VideoBookmark? = null,
    val snippet: String? = null
)

/**
 * Pure Kotlin projection of a media entry for framework-free search indexing and JVM tests.
 */
data class SearchableMedia(
    val id: Long,
    val displayName: String,
    val mimeType: String,
    val mediaType: MediaType,
    val bucketId: String,
    val bucketName: String,
    val relativePath: String,
    val effectiveTimestampMs: Long,
    val isGif: Boolean = mimeType.equals("image/gif", ignoreCase = true) ||
        displayName.endsWith(".gif", ignoreCase = true)
)

fun MediaItem.toSearchableMedia(): SearchableMedia = SearchableMedia(
    id = id,
    displayName = displayName,
    mimeType = mimeType,
    mediaType = mediaType,
    bucketId = bucketId,
    bucketName = bucketName,
    relativePath = relativePath,
    effectiveTimestampMs = effectiveTimestampMs,
    isGif = isGif
)

/**
 * Local full-text and metadata search across filenames, folders, user notes, custom tags,
 * video timeline bookmarks, dates, and optional AI summaries/tags/OCR text.
 */
object LocalSearchEngine {

    private val whitespaceRegex = Regex("\\s+")

    fun search(
        items: List<MediaItem>,
        annotations: Map<Long, MediaAnnotation>,
        bookmarks: List<VideoBookmark>,
        filter: SearchFilterState,
        nowMs: Long = System.currentTimeMillis()
    ): List<SearchHit> = searchRecords(
        items = items.map { it.toSearchableMedia() },
        annotations = annotations,
        bookmarks = bookmarks,
        filter = filter,
        nowMs = nowMs
    )

    fun searchRecords(
        items: List<SearchableMedia>,
        annotations: Map<Long, MediaAnnotation>,
        bookmarks: List<VideoBookmark>,
        filter: SearchFilterState,
        nowMs: Long = System.currentTimeMillis()
    ): List<SearchHit> {
        if (items.isEmpty()) return emptyList()

        val bookmarksByMediaId = bookmarks.groupBy { it.mediaId }
        val minTimestampMs = computeDateCutoffMs(filter.dateFilter, nowMs)
        val trimmedQuery = filter.query.trim()
        val normalizedQuery = trimmedQuery.lowercase(Locale.ROOT)
        val tokens = if (normalizedQuery.isEmpty()) {
            emptyList()
        } else {
            normalizedQuery.split(whitespaceRegex).filter { it.isNotEmpty() }
        }

        val dateFormatter = if (tokens.isNotEmpty()) {
            SimpleDateFormat("yyyy-MM-dd yyyy/MM/dd yyyyMMdd MMMM MMM", Locale.US)
        } else {
            null
        }

        val hits = ArrayList<ScoredHit>()

        for (item in items) {
            if (!matchesMediaFilter(item, filter.mediaFilter)) continue
            if (filter.bucketId != null && item.bucketId != filter.bucketId) continue
            if (minTimestampMs != null && item.effectiveTimestampMs < minTimestampMs) continue

            val annotation = annotations[item.id]
            val itemBookmarks = bookmarksByMediaId[item.id].orEmpty()

            if (filter.favoritesOnly && annotation?.isFavorite != true) continue
            if (filter.notedOnly && !hasUserNoteOrTagOrBookmark(annotation, itemBookmarks)) continue
            if (filter.aiIndexedOnly && annotation?.hasAiAnalysis != true) continue

            if (tokens.isEmpty()) {
                val defaultSnippet = annotation?.userNote?.takeIf { it.isNotBlank() }
                    ?: itemBookmarks.firstOrNull()?.note?.takeIf { it.isNotBlank() }
                    ?: annotation?.aiSummary?.takeIf { it.isNotBlank() }
                hits.add(
                    ScoredHit(
                        hit = SearchHit(
                            mediaId = item.id,
                            score = 0,
                            matchSources = emptySet(),
                            matchedBookmark = null,
                            snippet = defaultSnippet
                        ),
                        timestampMs = item.effectiveTimestampMs
                    )
                )
                continue
            }

            val hit = evaluateItem(
                item = item,
                annotation = annotation,
                itemBookmarks = itemBookmarks,
                normalizedQuery = normalizedQuery,
                tokens = tokens,
                dateFormatter = dateFormatter
            )
            if (hit != null) {
                hits.add(ScoredHit(hit = hit, timestampMs = item.effectiveTimestampMs))
            }
        }

        hits.sortWith(
            compareByDescending<ScoredHit> { it.hit.score }
                .thenByDescending { it.timestampMs }
                .thenByDescending { it.hit.mediaId }
        )

        return hits.map { it.hit }
    }

    private fun evaluateItem(
        item: SearchableMedia,
        annotation: MediaAnnotation?,
        itemBookmarks: List<VideoBookmark>,
        normalizedQuery: String,
        tokens: List<String>,
        dateFormatter: SimpleDateFormat?
    ): SearchHit? {
        val fileNameLower = item.displayName.lowercase(Locale.ROOT)
        val fileBaseLower = fileNameLower.substringBeforeLast('.')
        val bucketNameLower = item.bucketName.lowercase(Locale.ROOT)
        val relativePathLower = item.relativePath.lowercase(Locale.ROOT)

        val userNote = annotation?.userNote.orEmpty()
        val userNoteLower = userNote.lowercase(Locale.ROOT)
        val userTags = annotation?.userTags.orEmpty()
        val userTagsLower = userTags.map { it.lowercase(Locale.ROOT) }

        val aiSummary = annotation?.aiSummary.orEmpty()
        val aiSummaryLower = aiSummary.lowercase(Locale.ROOT)
        val aiSceneNotes = annotation?.aiSceneNotes.orEmpty()
        val aiSceneNotesLower = aiSceneNotes.lowercase(Locale.ROOT)
        val aiTags = annotation?.aiTags.orEmpty()
        val aiTagsLower = aiTags.map { it.lowercase(Locale.ROOT) }
        val aiOcr = annotation?.aiOcrText.orEmpty()
        val aiOcrLower = aiOcr.lowercase(Locale.ROOT)

        val dateTextLower = if (item.effectiveTimestampMs > 0L && dateFormatter != null) {
            dateFormatter.format(Date(item.effectiveTimestampMs)).lowercase(Locale.ROOT)
        } else {
            ""
        }

        val bookmarkLowerPairs = itemBookmarks.map { it to it.note.lowercase(Locale.ROOT) }
        val bookmarkScores = HashMap<VideoBookmark, Int>()

        var totalScore = 0
        val sources = LinkedHashSet<SearchMatchSource>()
        val matchedCustomTags = LinkedHashSet<String>()
        val matchedAiTags = LinkedHashSet<String>()

        for (token in tokens) {
            var tokenMatched = false

            // Custom tags
            for (i in userTagsLower.indices) {
                val tagLower = userTagsLower[i]
                when {
                    tagLower == token -> {
                        totalScore += WEIGHT_CUSTOM_TAG_EXACT
                        sources.add(SearchMatchSource.CUSTOM_TAG)
                        matchedCustomTags.add(userTags[i])
                        tokenMatched = true
                    }
                    tagLower.contains(token) -> {
                        totalScore += WEIGHT_CUSTOM_TAG_PARTIAL
                        sources.add(SearchMatchSource.CUSTOM_TAG)
                        matchedCustomTags.add(userTags[i])
                        tokenMatched = true
                    }
                }
            }

            // Video timeline bookmarks
            for ((bookmark, noteLower) in bookmarkLowerPairs) {
                if (noteLower.isEmpty()) continue
                val bmScore = when {
                    noteLower == token -> WEIGHT_BOOKMARK_EXACT
                    noteLower.startsWith(token) -> WEIGHT_BOOKMARK_PREFIX
                    noteLower.contains(token) -> WEIGHT_BOOKMARK_SUBSTRING
                    else -> 0
                }
                if (bmScore > 0) {
                    bookmarkScores[bookmark] = (bookmarkScores[bookmark] ?: 0) + bmScore
                    sources.add(SearchMatchSource.VIDEO_BOOKMARK)
                    tokenMatched = true
                }
            }

            // User note
            if (userNoteLower.isNotEmpty()) {
                val noteScore = when {
                    userNoteLower == token -> WEIGHT_USER_NOTE_EXACT
                    userNoteLower.startsWith(token) -> WEIGHT_USER_NOTE_PREFIX
                    userNoteLower.contains(token) -> WEIGHT_USER_NOTE_SUBSTRING
                    else -> 0
                }
                if (noteScore > 0) {
                    totalScore += noteScore
                    sources.add(SearchMatchSource.USER_NOTE)
                    tokenMatched = true
                }
            }

            // AI tags
            for (i in aiTagsLower.indices) {
                val tagLower = aiTagsLower[i]
                when {
                    tagLower == token -> {
                        totalScore += WEIGHT_AI_TAG_EXACT
                        sources.add(SearchMatchSource.AI_TAG)
                        matchedAiTags.add(aiTags[i])
                        tokenMatched = true
                    }
                    tagLower.contains(token) -> {
                        totalScore += WEIGHT_AI_TAG_PARTIAL
                        sources.add(SearchMatchSource.AI_TAG)
                        matchedAiTags.add(aiTags[i])
                        tokenMatched = true
                    }
                }
            }

            // AI summary and scene notes
            if (aiSummaryLower.contains(token)) {
                totalScore += WEIGHT_AI_SUMMARY
                sources.add(SearchMatchSource.AI_SUMMARY)
                tokenMatched = true
            } else if (aiSceneNotesLower.contains(token)) {
                totalScore += WEIGHT_AI_SCENE_NOTES
                sources.add(SearchMatchSource.AI_SUMMARY)
                tokenMatched = true
            }

            // AI OCR text
            if (aiOcrLower.contains(token)) {
                totalScore += WEIGHT_AI_OCR
                sources.add(SearchMatchSource.AI_OCR)
                tokenMatched = true
            }

            // Filename
            val filenameScore = when {
                fileBaseLower == token || fileNameLower == token -> WEIGHT_FILENAME_EXACT
                fileNameLower.startsWith(token) -> WEIGHT_FILENAME_PREFIX
                fileNameLower.contains(token) -> WEIGHT_FILENAME_SUBSTRING
                else -> 0
            }
            if (filenameScore > 0) {
                totalScore += filenameScore
                sources.add(SearchMatchSource.FILENAME)
                tokenMatched = true
            }

            // Folder name / relative path
            val folderScore = when {
                bucketNameLower == token -> WEIGHT_FOLDER_EXACT
                bucketNameLower.contains(token) || relativePathLower.contains(token) -> WEIGHT_FOLDER_SUBSTRING
                else -> 0
            }
            if (folderScore > 0) {
                totalScore += folderScore
                sources.add(SearchMatchSource.FOLDER)
                tokenMatched = true
            }

            // Date string
            if (dateTextLower.isNotEmpty() && dateTextLower.contains(token)) {
                totalScore += WEIGHT_DATE
                sources.add(SearchMatchSource.DATE)
                tokenMatched = true
            }

            if (!tokenMatched) return null
        }

        // Add best matching bookmark score and resolve the primary matched bookmark.
        var bestBookmark: VideoBookmark? = null
        var bestBookmarkScore = 0
        for ((bookmark, bmScore) in bookmarkScores) {
            var adjustedScore = bmScore
            if (tokens.size > 1 && bookmark.note.lowercase(Locale.ROOT).contains(normalizedQuery)) {
                adjustedScore += WEIGHT_PHRASE_BONUS
            }
            if (adjustedScore > bestBookmarkScore ||
                (adjustedScore == bestBookmarkScore &&
                    bestBookmark != null &&
                    bookmark.positionMs < bestBookmark.positionMs)
            ) {
                bestBookmarkScore = adjustedScore
                bestBookmark = bookmark
            }
        }
        totalScore += bestBookmarkScore

        // Full-phrase bonus when multi-token queries appear verbatim in text fields.
        if (tokens.size > 1) {
            if (userNoteLower.contains(normalizedQuery) ||
                aiSummaryLower.contains(normalizedQuery) ||
                aiOcrLower.contains(normalizedQuery) ||
                fileNameLower.contains(normalizedQuery)
            ) {
                totalScore += WEIGHT_PHRASE_BONUS
            }
        }

        val snippet = buildSnippet(
            bestBookmark = bestBookmark,
            sources = sources,
            userNote = userNote,
            matchedCustomTags = matchedCustomTags,
            aiOcr = aiOcr,
            aiSummary = aiSummary,
            aiSceneNotes = aiSceneNotes,
            matchedAiTags = matchedAiTags,
            folderName = item.bucketName,
            firstToken = tokens.first()
        )

        return SearchHit(
            mediaId = item.id,
            score = totalScore,
            matchSources = sources,
            matchedBookmark = bestBookmark,
            snippet = snippet
        )
    }

    private fun buildSnippet(
        bestBookmark: VideoBookmark?,
        sources: Set<SearchMatchSource>,
        userNote: String,
        matchedCustomTags: Set<String>,
        aiOcr: String,
        aiSummary: String,
        aiSceneNotes: String,
        matchedAiTags: Set<String>,
        folderName: String,
        firstToken: String
    ): String? {
        if (bestBookmark != null) return bestBookmark.note
        if (SearchMatchSource.USER_NOTE in sources && userNote.isNotBlank()) {
            return extractExcerpt(userNote, firstToken)
        }
        if (SearchMatchSource.CUSTOM_TAG in sources && matchedCustomTags.isNotEmpty()) {
            return matchedCustomTags.joinToString(" · ")
        }
        if (SearchMatchSource.AI_OCR in sources && aiOcr.isNotBlank()) {
            return extractExcerpt(aiOcr, firstToken)
        }
        if (SearchMatchSource.AI_SUMMARY in sources) {
            val summarySource = aiSummary.ifBlank { aiSceneNotes }
            if (summarySource.isNotBlank()) return extractExcerpt(summarySource, firstToken)
        }
        if (SearchMatchSource.AI_TAG in sources && matchedAiTags.isNotEmpty()) {
            return matchedAiTags.joinToString(" · ")
        }
        if (SearchMatchSource.FOLDER in sources && folderName.isNotBlank()) {
            return folderName
        }
        return null
    }

    private fun extractExcerpt(text: String, tokenLower: String, maxLength: Int = 96): String {
        val singleLine = text.replace('\n', ' ').replace(whitespaceRegex, " ").trim()
        if (singleLine.length <= maxLength) return singleLine
        val index = singleLine.lowercase(Locale.ROOT).indexOf(tokenLower)
        if (index < 0) return singleLine.take(maxLength - 1).trimEnd() + "…"
        val start = (index - maxLength / 3).coerceAtLeast(0)
        val end = (start + maxLength).coerceAtMost(singleLine.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < singleLine.length) "…" else ""
        return prefix + singleLine.substring(start, end).trim() + suffix
    }

    private fun matchesMediaFilter(item: SearchableMedia, filter: SearchMediaFilter): Boolean = when (filter) {
        SearchMediaFilter.ALL -> true
        SearchMediaFilter.PHOTOS -> item.mediaType == MediaType.IMAGE
        SearchMediaFilter.VIDEOS -> item.mediaType == MediaType.VIDEO
        SearchMediaFilter.GIFS -> item.isGif
    }

    private fun hasUserNoteOrTagOrBookmark(
        annotation: MediaAnnotation?,
        bookmarks: List<VideoBookmark>
    ): Boolean {
        if (bookmarks.isNotEmpty()) return true
        if (annotation == null) return false
        return annotation.userNote.isNotBlank() || annotation.userTags.isNotEmpty()
    }

    private fun computeDateCutoffMs(dateFilter: SearchDateFilter, nowMs: Long): Long? {
        if (dateFilter == SearchDateFilter.ANY) return null
        val calendar = Calendar.getInstance().apply { timeInMillis = nowMs }
        return when (dateFilter) {
            SearchDateFilter.ANY -> null
            SearchDateFilter.TODAY -> {
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
                calendar.timeInMillis
            }
            SearchDateFilter.THIS_WEEK -> nowMs - 7L * MILLIS_PER_DAY
            SearchDateFilter.THIS_MONTH -> nowMs - 30L * MILLIS_PER_DAY
            SearchDateFilter.THIS_YEAR -> {
                calendar.set(Calendar.MONTH, Calendar.JANUARY)
                calendar.set(Calendar.DAY_OF_MONTH, 1)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
                calendar.timeInMillis
            }
        }
    }

    private data class ScoredHit(
        val hit: SearchHit,
        val timestampMs: Long
    )

    private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L

    private const val WEIGHT_CUSTOM_TAG_EXACT = 120
    private const val WEIGHT_CUSTOM_TAG_PARTIAL = 85
    private const val WEIGHT_BOOKMARK_EXACT = 115
    private const val WEIGHT_BOOKMARK_PREFIX = 95
    private const val WEIGHT_BOOKMARK_SUBSTRING = 80
    private const val WEIGHT_USER_NOTE_EXACT = 110
    private const val WEIGHT_USER_NOTE_PREFIX = 90
    private const val WEIGHT_USER_NOTE_SUBSTRING = 75
    private const val WEIGHT_AI_TAG_EXACT = 70
    private const val WEIGHT_AI_TAG_PARTIAL = 50
    private const val WEIGHT_FILENAME_EXACT = 65
    private const val WEIGHT_AI_SUMMARY = 48
    private const val WEIGHT_AI_OCR = 46
    private const val WEIGHT_FILENAME_PREFIX = 45
    private const val WEIGHT_AI_SCENE_NOTES = 42
    private const val WEIGHT_FOLDER_EXACT = 40
    private const val WEIGHT_FILENAME_SUBSTRING = 32
    private const val WEIGHT_FOLDER_SUBSTRING = 25
    private const val WEIGHT_DATE = 20
    private const val WEIGHT_PHRASE_BONUS = 30
}
