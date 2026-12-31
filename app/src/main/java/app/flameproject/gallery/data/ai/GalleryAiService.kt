package app.flameproject.gallery.data.ai

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class GalleryAiService(
    private val localGemmaEngine: LocalGemmaEngine,
    private val customEndpointClient: CustomEndpointAiClient = CustomEndpointAiClient()
) {
    constructor(context: Context) : this(
        localGemmaEngine = LocalGemmaEngine(context.applicationContext),
        customEndpointClient = CustomEndpointAiClient()
    )

    val isLocalLlmSupported: Boolean
        get() = localGemmaEngine.isLocalLlmSupported

    suspend fun analyzeBitmap(
        bitmap: Bitmap,
        config: AiEndpointConfig,
        isVideoFrame: Boolean = false,
        onStreamToken: (String) -> Unit = {}
    ): Result<AiAnalysisResult> {
        return try {
            val jpegBytes = withContext(Dispatchers.Default) {
                ImageDownscaler.compressBitmapToJpegBytes(
                    bitmap = bitmap,
                    maxDimension = config.maxImageDimension
                )
            }
            if (jpegBytes.isEmpty()) {
                throw IllegalArgumentException("Unable to encode image for analysis.")
            }

            val prompt = buildAnalysisPrompt(
                isVideoFrame = isVideoFrame,
                languageName = resolveLanguageName(config.outputLanguageCode)
            )

            val (rawResponse, modelLabel) = if (config.useLocalModel) {
                val modelPath = requireLocalModelPath(config)
                val response = localGemmaEngine.generateVision(
                    modelPath = modelPath,
                    imageBytes = jpegBytes,
                    prompt = prompt,
                    onToken = onStreamToken
                )
                response to inferLocalModelLabel(modelPath)
            } else {
                val response = customEndpointClient.analyzeImage(
                    baseUrl = config.customBaseUrl,
                    model = config.customModel,
                    apiKey = config.customApiKey,
                    imageBytes = jpegBytes,
                    prompt = prompt
                )
                if (response.isNotEmpty()) {
                    onStreamToken(response)
                }
                response to config.customModel.trim()
            }

            Result.success(AiResponseParser.parseAnalysis(rawResponse, modelLabel))
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun askFollowUp(
        bitmap: Bitmap,
        config: AiEndpointConfig,
        priorAnalysis: AiAnalysisResult?,
        history: List<AiChatMessage>,
        question: String,
        onStreamToken: (String) -> Unit = {}
    ): Result<String> {
        val trimmedQuestion = question.trim()
        if (trimmedQuestion.isEmpty()) {
            return Result.failure(IllegalArgumentException("Question cannot be empty."))
        }

        return try {
            val jpegBytes = withContext(Dispatchers.Default) {
                ImageDownscaler.compressBitmapToJpegBytes(
                    bitmap = bitmap,
                    maxDimension = config.maxImageDimension
                )
            }
            if (jpegBytes.isEmpty()) {
                throw IllegalArgumentException("Unable to encode image for chat.")
            }

            val languageName = resolveLanguageName(config.outputLanguageCode)
            val systemPrompt = buildFollowUpSystemPrompt(languageName, priorAnalysis)
            val recentHistory = history.takeLast(MAX_CHAT_HISTORY_TURNS)

            val answer = if (config.useLocalModel) {
                val modelPath = requireLocalModelPath(config)
                val prompt = buildLocalFollowUpPrompt(systemPrompt, recentHistory, trimmedQuestion)
                localGemmaEngine.generateVision(
                    modelPath = modelPath,
                    imageBytes = jpegBytes,
                    prompt = prompt,
                    onToken = onStreamToken
                )
            } else {
                val response = customEndpointClient.chatWithImage(
                    baseUrl = config.customBaseUrl,
                    model = config.customModel,
                    apiKey = config.customApiKey,
                    imageBytes = jpegBytes,
                    systemPrompt = systemPrompt,
                    history = recentHistory,
                    userQuestion = trimmedQuestion
                )
                if (response.isNotEmpty()) {
                    onStreamToken(response)
                }
                response
            }

            Result.success(answer.trim())
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun semanticSearch(
        query: String,
        candidates: List<AiSearchCandidate>,
        config: AiEndpointConfig
    ): Result<List<AiSemanticMatch>> {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty() || candidates.isEmpty()) {
            return Result.success(emptyList())
        }

        return try {
            val selected = selectTopCandidates(
                query = trimmedQuery,
                candidates = candidates,
                limit = MAX_SEARCH_CANDIDATES
            )
            val validIds = selected.map { it.mediaId }.toSet()
            val prompt = buildSemanticSearchPrompt(
                query = trimmedQuery,
                candidates = selected,
                languageName = resolveLanguageName(config.outputLanguageCode),
                compactForLocal = config.useLocalModel
            )

            val rawResponse = if (config.useLocalModel) {
                val modelPath = requireLocalModelPath(config)
                localGemmaEngine.generateText(
                    modelPath = modelPath,
                    prompt = prompt
                )
            } else {
                customEndpointClient.completeText(
                    baseUrl = config.customBaseUrl,
                    model = config.customModel,
                    apiKey = config.customApiKey,
                    prompt = prompt
                )
            }

            Result.success(AiResponseParser.parseSemanticSearch(rawResponse, validIds))
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun testCustomEndpoint(
        baseUrl: String,
        model: String,
        apiKey: String
    ): Result<String> {
        return customEndpointClient.testConnection(
            baseUrl = baseUrl,
            model = model,
            apiKey = apiKey
        )
    }

    suspend fun unloadLocalModel() {
        localGemmaEngine.unload()
    }

    private fun requireLocalModelPath(config: AiEndpointConfig): String {
        val path = config.localModelPath?.trim().orEmpty()
        if (path.isEmpty()) {
            throw IllegalStateException("No local Gemma model is selected.")
        }
        val file = File(path)
        if (!file.exists() || !file.isFile) {
            throw IllegalStateException("Selected local model file is missing.")
        }
        return file.absolutePath
    }

    private fun inferLocalModelLabel(modelPath: String): String {
        val fileName = File(modelPath).name
        val matched = ModelCatalog.OFFICIAL_MODELS.firstOrNull {
            it.fileName.equals(fileName, ignoreCase = true)
        }
        return matched?.displayName ?: fileName.removeSuffix(".litertlm")
    }

    private fun buildAnalysisPrompt(isVideoFrame: Boolean, languageName: String): String {
        val mediaType = if (isVideoFrame) "video frame" else "photo"
        return """
            Analyze this $mediaType carefully and respond with ONLY a valid JSON object (no markdown fences, no extra text) using these exact keys:
            {
              "summary": "A concise 1-2 sentence description of the main subject and activity in $languageName.",
              "tags": ["3 to 8 short descriptive tags in $languageName without # symbols"],
              "ocr_text": "Exact readable text visible in the image, or empty string if none.",
              "scene_notes": "Brief notes on setting, lighting, objects, colors, or mood in $languageName."
            }
        """.trimIndent()
    }

    private fun buildFollowUpSystemPrompt(
        languageName: String,
        priorAnalysis: AiAnalysisResult?
    ): String = buildString {
        append("You are a helpful, accurate visual assistant inside a private local photo gallery. ")
        append("Answer questions directly based on what is visible in the image. ")
        append("Respond in $languageName. Be concise and honest if something is not clearly visible.")

        if (priorAnalysis != null) {
            val details = buildList {
                if (priorAnalysis.summary.isNotBlank()) add("Summary: ${priorAnalysis.summary}")
                if (priorAnalysis.tags.isNotEmpty()) add("Tags: ${priorAnalysis.tags.joinToString(", ")}")
                if (priorAnalysis.ocrText.isNotBlank()) add("Visible text: ${priorAnalysis.ocrText}")
                if (priorAnalysis.sceneNotes.isNotBlank()) add("Scene notes: ${priorAnalysis.sceneNotes}")
            }
            if (details.isNotEmpty()) {
                append("\n\nPrior image notes:\n")
                append(details.joinToString("\n"))
            }
        }
    }

    private fun buildLocalFollowUpPrompt(
        systemPrompt: String,
        history: List<AiChatMessage>,
        question: String
    ): String = buildString {
        append(systemPrompt)
        if (history.isNotEmpty()) {
            append("\n\nConversation so far:\n")
            for (turn in history) {
                val speaker = if (turn.isUser) "User" else "Assistant"
                append(speaker).append(": ").append(turn.text.trim().take(400)).append('\n')
            }
        }
        append("\nUser: ").append(question)
        append("\nAssistant:")
    }

    private fun selectTopCandidates(
        query: String,
        candidates: List<AiSearchCandidate>,
        limit: Int
    ): List<AiSearchCandidate> {
        if (candidates.size <= limit) return candidates

        val normalizedQuery = query.lowercase(Locale.ROOT)
        val tokens = normalizedQuery
            .split(Regex("[\\s,.;:!?/\\\\|()\\[\\]{}\"']+"))
            .filter { it.length >= 2 }
            .distinct()

        return candidates.withIndex()
            .sortedByDescending { (index, item) ->
                val searchable = buildSearchableBlob(item)
                var score = 0
                if (normalizedQuery.length >= 2 && searchable.contains(normalizedQuery)) {
                    score += 40
                }
                for (token in tokens) {
                    if (searchable.contains(token)) {
                        score += 12
                    }
                }
                if (item.aiSummary.isNotBlank()) score += 3
                if (item.userNote.isNotBlank()) score += 3
                if (item.bookmarkNotes.isNotEmpty()) score += 2
                if (item.ocrText.isNotBlank()) score += 2
                // Preserve relative recency order when lexical scores tie.
                score * 100_000L - index
            }
            .take(limit)
            .map { it.value }
    }

    private fun buildSearchableBlob(candidate: AiSearchCandidate): String {
        return buildString {
            append(candidate.displayName).append(' ')
            append(candidate.folderName).append(' ')
            append(candidate.dateLabel).append(' ')
            append(candidate.userNote).append(' ')
            append(candidate.customTags.joinToString(" ")).append(' ')
            append(candidate.aiSummary).append(' ')
            append(candidate.aiTags.joinToString(" ")).append(' ')
            append(candidate.ocrText).append(' ')
            append(candidate.bookmarkNotes.joinToString(" "))
        }.lowercase(Locale.ROOT)
    }

    private fun buildSemanticSearchPrompt(
        query: String,
        candidates: List<AiSearchCandidate>,
        languageName: String,
        compactForLocal: Boolean
    ): String {
        val maxSummaryChars = if (compactForLocal) 80 else 160
        val maxFieldChars = if (compactForLocal) 50 else 100
        val maxBodyChars = if (compactForLocal) 4_800 else 16_000

        val catalogLines = StringBuilder()
        for (candidate in candidates) {
            val line = formatCandidateLine(candidate, maxSummaryChars, maxFieldChars)
            if (catalogLines.length + line.length + 1 > maxBodyChars) break
            catalogLines.append(line).append('\n')
        }

        return """
            Find media items matching the user's search query using semantic meaning, notes, tags, OCR text, dates, folders, and video bookmarks.
            User query: "$query"

            Media catalog:
            $catalogLines
            Return ONLY a valid JSON array (no markdown fences, no extra prose) of up to 12 most relevant matches, sorted by relevance:
            [{"id": 123, "score": 95, "reason": "Short reason in $languageName"}]
            Only include IDs present in the catalog above. If nothing matches, return [].
        """.trimIndent()
    }

    private fun formatCandidateLine(
        candidate: AiSearchCandidate,
        maxSummaryChars: Int,
        maxFieldChars: Int
    ): String {
        val parts = ArrayList<String>(8)
        parts.add("ID:${candidate.mediaId}")
        if (candidate.dateLabel.isNotBlank()) parts.add(candidate.dateLabel.trim())
        if (candidate.folderName.isNotBlank()) parts.add("folder:${compact(candidate.folderName, 32)}")
        if (candidate.displayName.isNotBlank()) parts.add("file:${compact(candidate.displayName, 40)}")
        if (candidate.userNote.isNotBlank()) parts.add("note:${compact(candidate.userNote, maxFieldChars)}")

        val allTags = (candidate.customTags + candidate.aiTags)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        if (allTags.isNotEmpty()) {
            parts.add("tags:${compact(allTags.joinToString(","), maxFieldChars)}")
        }
        if (candidate.aiSummary.isNotBlank()) {
            parts.add("summary:${compact(candidate.aiSummary, maxSummaryChars)}")
        }
        if (candidate.ocrText.isNotBlank()) {
            parts.add("ocr:${compact(candidate.ocrText, maxFieldChars)}")
        }
        if (candidate.bookmarkNotes.isNotEmpty()) {
            val joined = candidate.bookmarkNotes.map { it.trim() }.filter { it.isNotEmpty() }.joinToString("; ")
            if (joined.isNotEmpty()) {
                parts.add("bookmarks:${compact(joined, maxFieldChars)}")
            }
        }
        return parts.joinToString(" | ")
    }

    private fun compact(value: String, maxLength: Int): String {
        val singleLine = value.replace(Regex("\\s+"), " ").trim()
        return if (singleLine.length <= maxLength) {
            singleLine
        } else {
            singleLine.take((maxLength - 1).coerceAtLeast(1)) + "…"
        }
    }

    private fun resolveLanguageName(code: String): String {
        val normalized = code.trim().lowercase(Locale.US)
        val effective = if (normalized.isEmpty() || normalized == "system") {
            Locale.getDefault().toLanguageTag().lowercase(Locale.US)
        } else {
            normalized
        }

        return when {
            effective.startsWith("zh-hant") || effective.startsWith("zh-tw") || effective.startsWith("zh-hk") ->
                "Traditional Chinese"
            effective.startsWith("zh") ->
                "Simplified Chinese"
            effective.startsWith("ja") -> "Japanese"
            effective.startsWith("ko") -> "Korean"
            effective.startsWith("es") -> "Spanish"
            effective.startsWith("ru") -> "Russian"
            else -> "English"
        }
    }

    companion object {
        private const val MAX_CHAT_HISTORY_TURNS = 6
        private const val MAX_SEARCH_CANDIDATES = 80
    }
}
