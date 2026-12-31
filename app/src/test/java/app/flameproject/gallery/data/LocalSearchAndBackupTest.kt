package app.flameproject.gallery.data

import app.flameproject.gallery.data.local.GalleryBackupManager
import app.flameproject.gallery.data.local.GalleryBackupPayload
import app.flameproject.gallery.data.local.MediaAnnotation
import app.flameproject.gallery.data.local.VideoBookmark
import app.flameproject.gallery.data.media.DuplicateFinder
import app.flameproject.gallery.data.media.LocalSearchEngine
import app.flameproject.gallery.data.media.MediaType
import app.flameproject.gallery.data.media.SearchDateFilter
import app.flameproject.gallery.data.media.SearchFilterState
import app.flameproject.gallery.data.media.SearchMatchSource
import app.flameproject.gallery.data.media.SearchMediaFilter
import app.flameproject.gallery.data.media.SearchableMedia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class LocalSearchAndBackupTest {

    private val referenceNowMs: Long = Calendar.getInstance().apply {
        set(2026, Calendar.MAY, 15, 14, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private val sampleItems = listOf(
        SearchableMedia(
            id = 1L,
            displayName = "IMG_20260515_ramen_shop.jpg",
            mimeType = "image/jpeg",
            mediaType = MediaType.IMAGE,
            bucketId = "b_travel",
            bucketName = "Tokyo Trip",
            relativePath = "Pictures/Tokyo Trip/",
            effectiveTimestampMs = referenceNowMs - 3_600_000L
        ),
        SearchableMedia(
            id = 2L,
            displayName = "VID_concert_encore.mp4",
            mimeType = "video/mp4",
            mediaType = MediaType.VIDEO,
            bucketId = "b_videos",
            bucketName = "Movies",
            relativePath = "Movies/",
            effectiveTimestampMs = referenceNowMs - 3L * 86_400_000L
        ),
        SearchableMedia(
            id = 3L,
            displayName = "receipt_cafe.png",
            mimeType = "image/png",
            mediaType = MediaType.IMAGE,
            bucketId = "b_docs",
            bucketName = "Screenshots",
            relativePath = "Pictures/Screenshots/",
            effectiveTimestampMs = referenceNowMs - 15L * 86_400_000L
        ),
        SearchableMedia(
            id = 4L,
            displayName = "dancing_cat.gif",
            mimeType = "image/gif",
            mediaType = MediaType.IMAGE,
            bucketId = "b_memes",
            bucketName = "Memes",
            relativePath = "Pictures/Memes/",
            effectiveTimestampMs = referenceNowMs - 60L * 86_400_000L
        )
    )

    private val sampleAnnotations = mapOf(
        1L to MediaAnnotation(
            mediaId = 1L,
            stableKey = "Pictures/Tokyo Trip/IMG_20260515_ramen_shop.jpg",
            isFavorite = true,
            userNote = "Best late-night shoyu ramen in Shinjuku 东京拉面",
            userTags = listOf("foodie", "japan"),
            aiSummary = "Steaming ceramic bowl of noodles on a wooden counter",
            aiTags = listOf("noodles", "restaurant"),
            aiOcrText = "ICHIRAN 24H",
            aiSceneNotes = "Warm tungsten indoor lighting",
            aiModelUsed = "gemma-4-e2b",
            aiUpdatedAt = referenceNowMs - 1_000L,
            updatedAt = referenceNowMs - 1_000L
        ),
        3L to MediaAnnotation(
            mediaId = 3L,
            stableKey = "Pictures/Screenshots/receipt_cafe.png",
            isFavorite = false,
            userNote = "",
            userTags = listOf("expense"),
            aiSummary = "Printed coffee shop invoice on white paper",
            aiTags = listOf("document", "coffee"),
            aiOcrText = "TOTAL JPY 1280 ESPRESSO",
            aiSceneNotes = "Overhead flat lay",
            aiModelUsed = "gemma-4-e2b",
            aiUpdatedAt = referenceNowMs - 5_000L,
            updatedAt = referenceNowMs - 5_000L
        )
    )

    private val sampleBookmarks = listOf(
        VideoBookmark(
            id = 10L,
            mediaId = 2L,
            stableKey = "Movies/VID_concert_encore.mp4",
            positionMs = 42_500L,
            note = "Opening acoustic guitar intro",
            createdAt = referenceNowMs - 2_000L
        ),
        VideoBookmark(
            id = 11L,
            mediaId = 2L,
            stableKey = "Movies/VID_concert_encore.mp4",
            positionMs = 138_000L,
            note = "Fireworks finale chorus drop",
            createdAt = referenceNowMs - 1_500L
        )
    )

    @Test
    fun searchMatchesFilenameFolderNoteTagsAndAiFields() {
        val filenameHits = LocalSearchEngine.searchRecords(
            sampleItems, sampleAnnotations, sampleBookmarks, SearchFilterState(query = "dancing_cat"), referenceNowMs
        )
        assertEquals(listOf(4L), filenameHits.map { it.mediaId })
        assertTrue(SearchMatchSource.FILENAME in filenameHits.first().matchSources)

        val folderHits = LocalSearchEngine.searchRecords(
            sampleItems, sampleAnnotations, sampleBookmarks, SearchFilterState(query = "Tokyo Trip"), referenceNowMs
        )
        assertEquals(listOf(1L), folderHits.map { it.mediaId })
        assertTrue(SearchMatchSource.FOLDER in folderHits.first().matchSources)

        val noteHits = LocalSearchEngine.searchRecords(
            sampleItems, sampleAnnotations, sampleBookmarks, SearchFilterState(query = "Shinjuku"), referenceNowMs
        )
        assertEquals(listOf(1L), noteHits.map { it.mediaId })
        assertTrue(SearchMatchSource.USER_NOTE in noteHits.first().matchSources)

        val cjkNoteHits = LocalSearchEngine.searchRecords(
            sampleItems, sampleAnnotations, sampleBookmarks, SearchFilterState(query = "东京拉面"), referenceNowMs
        )
        assertEquals(listOf(1L), cjkNoteHits.map { it.mediaId })
        assertTrue(SearchMatchSource.USER_NOTE in cjkNoteHits.first().matchSources)

        val customTagHits = LocalSearchEngine.searchRecords(
            sampleItems, sampleAnnotations, sampleBookmarks, SearchFilterState(query = "foodie"), referenceNowMs
        )
        assertEquals(listOf(1L), customTagHits.map { it.mediaId })
        assertTrue(SearchMatchSource.CUSTOM_TAG in customTagHits.first().matchSources)

        val aiSummaryHits = LocalSearchEngine.searchRecords(
            sampleItems, sampleAnnotations, sampleBookmarks, SearchFilterState(query = "ceramic bowl"), referenceNowMs
        )
        assertEquals(listOf(1L), aiSummaryHits.map { it.mediaId })
        assertTrue(SearchMatchSource.AI_SUMMARY in aiSummaryHits.first().matchSources)

        val aiTagHits = LocalSearchEngine.searchRecords(
            sampleItems, sampleAnnotations, sampleBookmarks, SearchFilterState(query = "restaurant"), referenceNowMs
        )
        assertEquals(listOf(1L), aiTagHits.map { it.mediaId })
        assertTrue(SearchMatchSource.AI_TAG in aiTagHits.first().matchSources)

        val aiOcrHits = LocalSearchEngine.searchRecords(
            sampleItems, sampleAnnotations, sampleBookmarks, SearchFilterState(query = "ESPRESSO"), referenceNowMs
        )
        assertEquals(listOf(3L), aiOcrHits.map { it.mediaId })
        assertTrue(SearchMatchSource.AI_OCR in aiOcrHits.first().matchSources)
    }

    @Test
    fun searchMatchesVideoBookmarkAndAttachesExactPosition() {
        val hits = LocalSearchEngine.searchRecords(
            sampleItems,
            sampleAnnotations,
            sampleBookmarks,
            SearchFilterState(query = "fireworks finale"),
            referenceNowMs
        )
        assertEquals(1, hits.size)
        val hit = hits.first()
        assertEquals(2L, hit.mediaId)
        assertTrue(SearchMatchSource.VIDEO_BOOKMARK in hit.matchSources)
        assertNotNull(hit.matchedBookmark)
        assertEquals(138_000L, hit.matchedBookmark?.positionMs)
        assertEquals("Fireworks finale chorus drop", hit.matchedBookmark?.note)
    }

    @Test
    fun searchRanksCustomTagAndNoteHigherThanFilenameSubstring() {
        val competingItems = listOf(
            SearchableMedia(
                id = 100L,
                displayName = "random_sunset_copy.jpg",
                mimeType = "image/jpeg",
                mediaType = MediaType.IMAGE,
                bucketId = "b1",
                bucketName = "Camera",
                relativePath = "DCIM/Camera/",
                effectiveTimestampMs = referenceNowMs
            ),
            SearchableMedia(
                id = 101L,
                displayName = "IMG_9999.jpg",
                mimeType = "image/jpeg",
                mediaType = MediaType.IMAGE,
                bucketId = "b1",
                bucketName = "Camera",
                relativePath = "DCIM/Camera/",
                effectiveTimestampMs = referenceNowMs - 10_000L
            )
        )
        val annotations = mapOf(
            101L to MediaAnnotation(
                mediaId = 101L,
                stableKey = "DCIM/Camera/IMG_9999.jpg",
                userTags = listOf("sunset")
            )
        )

        val hits = LocalSearchEngine.searchRecords(
            competingItems,
            annotations,
            emptyList(),
            SearchFilterState(query = "sunset"),
            referenceNowMs
        )

        assertEquals(listOf(101L, 100L), hits.map { it.mediaId })
        assertTrue(hits[0].score > hits[1].score)
    }

    @Test
    fun searchAppliesFilterChipsAccurately() {
        val favHits = LocalSearchEngine.searchRecords(
            sampleItems, sampleAnnotations, sampleBookmarks,
            SearchFilterState(favoritesOnly = true), referenceNowMs
        )
        assertEquals(listOf(1L), favHits.map { it.mediaId })

        val notedHits = LocalSearchEngine.searchRecords(
            sampleItems, sampleAnnotations, sampleBookmarks,
            SearchFilterState(notedOnly = true), referenceNowMs
        )
        assertEquals(listOf(1L, 2L, 3L), notedHits.map { it.mediaId })

        val aiHits = LocalSearchEngine.searchRecords(
            sampleItems, sampleAnnotations, sampleBookmarks,
            SearchFilterState(aiIndexedOnly = true), referenceNowMs
        )
        assertEquals(listOf(1L, 3L), aiHits.map { it.mediaId })

        val videoHits = LocalSearchEngine.searchRecords(
            sampleItems, sampleAnnotations, sampleBookmarks,
            SearchFilterState(mediaFilter = SearchMediaFilter.VIDEOS), referenceNowMs
        )
        assertEquals(listOf(2L), videoHits.map { it.mediaId })

        val gifHits = LocalSearchEngine.searchRecords(
            sampleItems, sampleAnnotations, sampleBookmarks,
            SearchFilterState(mediaFilter = SearchMediaFilter.GIFS), referenceNowMs
        )
        assertEquals(listOf(4L), gifHits.map { it.mediaId })

        val bucketHits = LocalSearchEngine.searchRecords(
            sampleItems, sampleAnnotations, sampleBookmarks,
            SearchFilterState(bucketId = "b_docs"), referenceNowMs
        )
        assertEquals(listOf(3L), bucketHits.map { it.mediaId })

        val todayHits = LocalSearchEngine.searchRecords(
            sampleItems, sampleAnnotations, sampleBookmarks,
            SearchFilterState(dateFilter = SearchDateFilter.TODAY), referenceNowMs
        )
        assertEquals(listOf(1L), todayHits.map { it.mediaId })

        val weekHits = LocalSearchEngine.searchRecords(
            sampleItems, sampleAnnotations, sampleBookmarks,
            SearchFilterState(dateFilter = SearchDateFilter.THIS_WEEK), referenceNowMs
        )
        assertEquals(listOf(1L, 2L), weekHits.map { it.mediaId })
        assertNull(weekHits.first().matchedBookmark)
    }

    @Test
    fun backupJsonRoundTripPreservesAnnotationsAndBookmarks() {
        val original = GalleryBackupPayload(
            version = 1,
            exportedAt = 1_778_853_600_000L,
            annotations = sampleAnnotations.values.toList(),
            videoBookmarks = sampleBookmarks
        )

        val encoded = GalleryBackupManager.encodeBackup(original)
        val decoded = GalleryBackupManager.decodeBackup(encoded)

        assertEquals(original, decoded)
        assertEquals(2, decoded.annotations.size)
        assertEquals(2, decoded.videoBookmarks.size)
        assertEquals(listOf("foodie", "japan"), decoded.annotations[0].userTags)
        assertEquals(listOf("noodles", "restaurant"), decoded.annotations[0].aiTags)
        assertEquals(138_000L, decoded.videoBookmarks[1].positionMs)
    }

    @Test
    fun backupMergeRelinksByStableKeyAndDeduplicatesBookmarks() {
        val incomingPayload = GalleryBackupPayload(
            version = 1,
            exportedAt = referenceNowMs,
            annotations = listOf(
                MediaAnnotation(
                    mediaId = 999L,
                    stableKey = "Pictures/Tokyo Trip/IMG_20260515_ramen_shop.jpg",
                    isFavorite = true,
                    userNote = "Restored note",
                    userTags = listOf("japan", "ramen"),
                    updatedAt = referenceNowMs
                )
            ),
            videoBookmarks = listOf(
                VideoBookmark(
                    id = 50L,
                    mediaId = 888L,
                    stableKey = "Movies/VID_concert_encore.mp4",
                    positionMs = 42_500L,
                    note = "Opening acoustic guitar intro",
                    createdAt = referenceNowMs
                ),
                VideoBookmark(
                    id = 51L,
                    mediaId = 888L,
                    stableKey = "Movies/VID_concert_encore.mp4",
                    positionMs = 90_000L,
                    note = "Drum solo",
                    createdAt = referenceNowMs
                )
            )
        )

        val plan = GalleryBackupManager.buildMergePlan(
            payload = incomingPayload,
            existingAnnotations = sampleAnnotations,
            existingBookmarks = sampleBookmarks,
            existingMediaIds = setOf(1L, 2L, 3L, 4L),
            mediaIdByStableKey = mapOf(
                "Pictures/Tokyo Trip/IMG_20260515_ramen_shop.jpg" to 1L,
                "Movies/VID_concert_encore.mp4" to 2L
            )
        )

        assertEquals(1, plan.annotationsToUpsert.size)
        val merged = plan.annotationsToUpsert.first()
        assertEquals(1L, merged.mediaId)
        assertEquals(listOf("foodie", "japan", "ramen"), merged.userTags)
        assertEquals("Restored note", merged.userNote)

        assertEquals(1, plan.bookmarksToInsert.size)
        val insertedBookmark = plan.bookmarksToInsert.first()
        assertEquals(2L, insertedBookmark.mediaId)
        assertEquals(90_000L, insertedBookmark.positionMs)
        assertEquals("Drum solo", insertedBookmark.note)
    }

    @Test
    fun duplicateFinderSkipsUniqueSizesAndGroupsIdenticalHashes() {
        val items = listOf(
            "unique_small" to 1234L,
            "zero_bytes" to 0L,
            "dup_a_1" to 5000L,
            "dup_a_2" to 5000L,
            "same_size_diff_content" to 5000L,
            "dup_b_1" to 9000L,
            "dup_b_2" to 9000L,
            "dup_b_3" to 9000L,
            "unique_large" to 99_999L
        )

        val hashedItems = mutableListOf<String>()
        val fakeHashes = mapOf(
            "dup_a_1" to "hash_aaa",
            "dup_a_2" to "hash_aaa",
            "same_size_diff_content" to "hash_unique_5k",
            "dup_b_1" to "hash_bbb",
            "dup_b_2" to "hash_bbb",
            "dup_b_3" to "hash_bbb"
        )

        val groups = DuplicateFinder.groupDuplicatesByHash(items) { id ->
            hashedItems.add(id)
            fakeHashes[id]
        }

        assertFalse("unique_small" in hashedItems)
        assertFalse("unique_large" in hashedItems)
        assertFalse("zero_bytes" in hashedItems)
        assertEquals(6, hashedItems.size)

        assertEquals(2, groups.size)
        val byHash = groups.toMap()
        assertEquals(listOf("dup_a_1", "dup_a_2"), byHash["hash_aaa"])
        assertEquals(listOf("dup_b_1", "dup_b_2", "dup_b_3"), byHash["hash_bbb"])
    }
}
