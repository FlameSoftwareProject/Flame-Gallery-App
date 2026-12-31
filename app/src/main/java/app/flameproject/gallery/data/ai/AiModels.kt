package app.flameproject.gallery.data.ai

import android.graphics.Bitmap
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

data class LocalModelSpec(
    val id: String,
    val displayName: String,
    val repoId: String,
    val fileName: String,
    val approximateBytes: Long,
    val minRecommendedRamGb: Int
)

data class DeviceAiCapability(
    val is64BitSupported: Boolean,
    val totalRamGb: Double,
    val recommendedModelId: String
)

data class AiEndpointConfig(
    val useLocalModel: Boolean,
    val localModelPath: String?,
    val customBaseUrl: String,
    val customModel: String,
    val customApiKey: String,
    val maxImageDimension: Int = 768,
    val outputLanguageCode: String = "en"
)

@Serializable
data class AiAnalysisResult(
    val summary: String,
    val tags: List<String>,
    val ocrText: String,
    val sceneNotes: String,
    val modelLabel: String = ""
)

data class AiChatMessage(
    val isUser: Boolean,
    val text: String
)

data class AiSearchCandidate(
    val mediaId: Long,
    val displayName: String,
    val folderName: String,
    val dateLabel: String,
    val userNote: String,
    val customTags: List<String>,
    val aiSummary: String,
    val aiTags: List<String>,
    val ocrText: String,
    val bookmarkNotes: List<String>
)

data class AiSemanticMatch(
    val mediaId: Long,
    val relevanceScore: Int,
    val reason: String
)

enum class DownloadStatus {
    IDLE,
    PREPARING,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class ModelDownloadProgress(
    val modelId: String,
    val status: DownloadStatus = DownloadStatus.IDLE,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val activeThreads: Int = 0,
    val errorMessage: String? = null
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
}

object ImageDownscaler {
    fun compressBitmapToJpegBytes(
        bitmap: Bitmap,
        maxDimension: Int = 768,
        quality: Int = 85
    ): ByteArray {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return ByteArray(0)

        val clampedMaxDim = maxDimension.coerceAtLeast(64)
        val clampedQuality = quality.coerceIn(10, 100)
        val longestSide = maxOf(width, height)

        val targetBitmap = if (longestSide > clampedMaxDim) {
            val scale = clampedMaxDim.toFloat() / longestSide.toFloat()
            val targetWidth = (width * scale).roundToInt().coerceAtLeast(1)
            val targetHeight = (height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        } else {
            bitmap
        }

        return try {
            ByteArrayOutputStream().use { out ->
                targetBitmap.compress(Bitmap.CompressFormat.JPEG, clampedQuality, out)
                out.toByteArray()
            }
        } finally {
            if (targetBitmap !== bitmap) {
                targetBitmap.recycle()
            }
        }
    }
}

object AiResponseParser {
    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val codeFenceRegex = Regex("(?s)```(?:json|JSON)?\\s*(.*?)\\s*```")

    fun parseAnalysis(rawText: String, modelLabel: String): AiAnalysisResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return AiAnalysisResult(
                summary = "",
                tags = emptyList(),
                ocrText = "",
                sceneNotes = "",
                modelLabel = modelLabel
            )
        }

        val jsonObject = extractJsonObject(trimmed)
        if (jsonObject != null) {
            val summary = firstNonBlankString(jsonObject, "summary", "description", "caption")
            val tags = parseTags(jsonObject["tags"] ?: jsonObject["keywords"])
            val ocrText = firstNonBlankString(jsonObject, "ocr_text", "ocrText", "ocr", "text")
            val sceneNotes = firstNonBlankString(jsonObject, "scene_notes", "sceneNotes", "notes", "details")

            if (summary.isNotEmpty() || tags.isNotEmpty() || ocrText.isNotEmpty() || sceneNotes.isNotEmpty()) {
                return AiAnalysisResult(
                    summary = summary,
                    tags = tags,
                    ocrText = ocrText,
                    sceneNotes = sceneNotes,
                    modelLabel = modelLabel
                )
            }
        }

        val plainFallback = stripMarkdownFences(trimmed)
        return AiAnalysisResult(
            summary = plainFallback,
            tags = emptyList(),
            ocrText = "",
            sceneNotes = "",
            modelLabel = modelLabel
        )
    }

    fun parseSemanticSearch(rawText: String, validIds: Set<Long>): List<AiSemanticMatch> {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty() || validIds.isEmpty()) return emptyList()

        val array = extractMatchArray(trimmed) ?: return emptyList()
        val bestById = LinkedHashMap<Long, AiSemanticMatch>()

        for (element in array) {
            val obj = element as? JsonObject ?: continue
            val mediaId = extractLong(obj, "id", "mediaId", "media_id") ?: continue
            if (mediaId !in validIds) continue

            val score = extractScore(obj, "score", "relevanceScore", "relevance_score")
            val reason = firstNonBlankString(obj, "reason", "explanation", "why")
            val candidate = AiSemanticMatch(
                mediaId = mediaId,
                relevanceScore = score,
                reason = reason
            )

            val existing = bestById[mediaId]
            if (existing == null || candidate.relevanceScore > existing.relevanceScore) {
                bestById[mediaId] = candidate
            }
        }

        return bestById.values.sortedWith(
            compareByDescending<AiSemanticMatch> { it.relevanceScore }
                .thenBy { it.mediaId }
        )
    }

    private fun extractJsonObject(text: String): JsonObject? {
        for (candidate in candidateJsonBlocks(text, openChar = '{', closeChar = '}')) {
            val parsed = parseJsonElementOrNull(candidate)
            if (parsed is JsonObject) return parsed
        }
        return null
    }

    private fun extractMatchArray(text: String): JsonArray? {
        for (candidate in candidateJsonBlocks(text, openChar = '[', closeChar = ']')) {
            val parsed = parseJsonElementOrNull(candidate)
            if (parsed is JsonArray) return parsed
        }
        val wrapper = extractJsonObject(text) ?: return null
        val wrapped = wrapper["matches"] ?: wrapper["results"] ?: wrapper["items"]
        return wrapped as? JsonArray
    }

    private fun candidateJsonBlocks(text: String, openChar: Char, closeChar: Char): List<String> {
        val candidates = ArrayList<String>()
        for (match in codeFenceRegex.findAll(text)) {
            val fenced = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (fenced.isNotEmpty()) {
                candidates.add(fenced)
                extractBalancedSegments(fenced, openChar, closeChar, candidates)
            }
        }
        candidates.add(text)
        extractBalancedSegments(text, openChar, closeChar, candidates)
        return candidates
    }

    private fun extractBalancedSegments(
        source: String,
        openChar: Char,
        closeChar: Char,
        output: MutableList<String>
    ) {
        var i = 0
        while (i < source.length) {
            if (source[i] == openChar) {
                val end = findMatchingDelimiter(source, i, openChar, closeChar)
                if (end != -1) {
                    output.add(source.substring(i, end + 1))
                    i = end + 1
                    continue
                }
            }
            i++
        }
    }

    private fun findMatchingDelimiter(
        source: String,
        startIndex: Int,
        openChar: Char,
        closeChar: Char
    ): Int {
        var depth = 0
        var inString = false
        var escaped = false

        for (i in startIndex until source.length) {
            val c = source[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inString = false
                }
                continue
            }

            when (c) {
                '"' -> inString = true
                openChar -> depth++
                closeChar -> {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return -1
    }

    private fun parseJsonElementOrNull(raw: String): JsonElement? {
        return runCatching { lenientJson.parseToJsonElement(raw) }.getOrNull()
    }

    private fun firstNonBlankString(obj: JsonObject, vararg keys: String): String {
        for (key in keys) {
            val primitive = obj[key] as? JsonPrimitive ?: continue
            val value = primitive.contentOrNull?.trim().orEmpty()
            if (value.isNotEmpty() && !value.equals("null", ignoreCase = true)) {
                return value
            }
        }
        return ""
    }

    private fun parseTags(element: JsonElement?): List<String> {
        val rawTags = when (element) {
            is JsonArray -> element.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            is JsonPrimitive -> element.contentOrNull
                ?.split(',', ';', '\n')
                .orEmpty()
            else -> emptyList()
        }

        val seen = HashSet<String>()
        val result = ArrayList<String>()
        for (raw in rawTags) {
            val cleaned = raw.trim().removePrefix("#").trim()
            if (cleaned.isEmpty()) continue
            val dedupKey = cleaned.lowercase()
            if (seen.add(dedupKey)) {
                result.add(cleaned)
            }
        }
        return result
    }

    private fun extractLong(obj: JsonObject, vararg keys: String): Long? {
        for (key in keys) {
            val primitive = obj[key] as? JsonPrimitive ?: continue
            primitive.longOrNull?.let { return it }
            primitive.contentOrNull?.trim()?.toLongOrNull()?.let { return it }
        }
        return null
    }

    private fun extractScore(obj: JsonObject, vararg keys: String): Int {
        for (key in keys) {
            val primitive = obj[key] as? JsonPrimitive ?: continue
            val numeric = primitive.doubleOrNull
                ?: primitive.contentOrNull?.trim()?.toDoubleOrNull()
                ?: continue
            val normalized = if (numeric > 0.0 && numeric < 1.0) {
                (numeric * 100.0).roundToInt()
            } else {
                numeric.roundToInt()
            }
            return normalized.coerceIn(0, 100)
        }
        return 50
    }

    private fun stripMarkdownFences(text: String): String {
        val match = codeFenceRegex.find(text)
        return (match?.groupValues?.getOrNull(1) ?: text).trim()
    }
}
