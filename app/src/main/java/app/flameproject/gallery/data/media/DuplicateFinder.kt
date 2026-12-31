package app.flameproject.gallery.data.media

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.security.MessageDigest

data class DuplicateScanProgress(
    val scannedCount: Int,
    val totalCandidates: Int,
    val currentFileName: String = ""
)

/**
 * Local storage cleanup utility for finding exact byte-identical duplicates and large media files.
 */
class DuplicateFinder(context: Context) {

    private val contentResolver = context.applicationContext.contentResolver

    suspend fun findDuplicates(
        items: List<MediaItem>,
        onProgress: (DuplicateScanProgress) -> Unit = {}
    ): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        val sizeBuckets = items
            .filter { it.sizeBytes > 0L }
            .groupBy { it.sizeBytes }
            .filterValues { it.size >= 2 }

        val totalCandidates = sizeBuckets.values.sumOf { it.size }
        onProgress(DuplicateScanProgress(scannedCount = 0, totalCandidates = totalCandidates))
        if (totalCandidates == 0) return@withContext emptyList()

        val hashById = HashMap<Long, String>(totalCandidates)
        var scannedCount = 0

        for ((_, candidates) in sizeBuckets) {
            for (item in candidates) {
                currentCoroutineContext().ensureActive()
                onProgress(
                    DuplicateScanProgress(
                        scannedCount = scannedCount,
                        totalCandidates = totalCandidates,
                        currentFileName = item.displayName
                    )
                )
                val digest = computeSha256(item)
                if (!digest.isNullOrEmpty()) {
                    hashById[item.id] = digest
                }
                scannedCount++
            }
        }

        onProgress(DuplicateScanProgress(scannedCount = scannedCount, totalCandidates = totalCandidates))

        val grouped = groupDuplicatesByHash(
            items = items.map { it to it.sizeBytes },
            hashProvider = { item -> hashById[item.id] }
        )

        grouped.map { (sha256, duplicates) ->
            val ordered = duplicates.sortedWith(
                compareBy<MediaItem> { it.effectiveTimestampMs }.thenBy { it.id }
            )
            DuplicateGroup(
                sha256 = sha256,
                fileSizeBytes = ordered.first().sizeBytes,
                items = ordered
            )
        }.sortedByDescending { it.reclaimableBytes }
    }

    fun findLargeFiles(
        items: List<MediaItem>,
        minSizeBytes: Long = DEFAULT_LARGE_FILE_THRESHOLD_BYTES,
        limit: Int = Int.MAX_VALUE
    ): List<MediaItem> {
        if (limit <= 0) return emptyList()
        return items
            .asSequence()
            .filter { it.sizeBytes >= minSizeBytes }
            .sortedWith(
                compareByDescending<MediaItem> { it.sizeBytes }
                    .thenByDescending { it.effectiveTimestampMs }
            )
            .take(limit)
            .toList()
    }

    fun findTopLargestFiles(
        items: List<MediaItem>,
        limit: Int = DEFAULT_TOP_LARGEST_LIMIT
    ): List<MediaItem> = findLargeFiles(items = items, minSizeBytes = 1L, limit = limit)

    private suspend fun computeSha256(item: MediaItem): String? {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(HASH_BUFFER_SIZE)
            contentResolver.openInputStream(item.uri)?.use { stream ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            } ?: return null
            digest.digest().toHexString()
        }.getOrNull()
    }

    companion object {
        const val DEFAULT_LARGE_FILE_THRESHOLD_BYTES: Long = 10L * 1024L * 1024L
        const val DEFAULT_TOP_LARGEST_LIMIT: Int = 50
        private const val HASH_BUFFER_SIZE = 64 * 1024

        /**
         * Pre-buckets items by identical positive file size so unique sizes are never hashed.
         */
        fun <T> groupDuplicatesByHash(
            items: List<Pair<T, Long>>,
            hashProvider: (T) -> String?
        ): List<Pair<String, List<T>>> {
            val sizeBuckets = LinkedHashMap<Long, MutableList<T>>()
            for ((item, size) in items) {
                if (size <= 0L) continue
                sizeBuckets.getOrPut(size) { mutableListOf() }.add(item)
            }

            val result = mutableListOf<Pair<String, List<T>>>()
            for ((_, candidates) in sizeBuckets) {
                if (candidates.size < 2) continue
                val byHash = LinkedHashMap<String, MutableList<T>>()
                for (candidate in candidates) {
                    val hash = hashProvider(candidate)?.takeIf { it.isNotBlank() } ?: continue
                    byHash.getOrPut(hash) { mutableListOf() }.add(candidate)
                }
                for ((hash, duplicates) in byHash) {
                    if (duplicates.size >= 2) {
                        result.add(hash to duplicates)
                    }
                }
            }
            return result
        }

        private fun ByteArray.toHexString(): String {
            val hexChars = CharArray(size * 2)
            val alphabet = "0123456789abcdef"
            for (i in indices) {
                val value = this[i].toInt() and 0xFF
                hexChars[i * 2] = alphabet[value ushr 4]
                hexChars[i * 2 + 1] = alphabet[value and 0x0F]
            }
            return String(hexChars)
        }
    }
}
