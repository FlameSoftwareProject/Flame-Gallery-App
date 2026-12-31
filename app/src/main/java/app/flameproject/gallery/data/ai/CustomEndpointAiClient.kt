package app.flameproject.gallery.data.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.URI
import java.util.Base64
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class CustomEndpointAiClient(
    private val client: OkHttpClient = defaultOkHttpClient()
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun testConnection(
        baseUrl: String,
        model: String,
        apiKey: String
    ): Result<String> {
        return try {
            val messages = buildJsonArray {
                add(textMessage("user", "Reply with OK"))
            }
            val reply = sendChatCompletion(
                baseUrl = baseUrl,
                model = model,
                apiKey = apiKey,
                messages = messages,
                maxTokens = 64
            )
            Result.success(reply.trim().ifEmpty { "OK" })
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun analyzeImage(
        baseUrl: String,
        model: String,
        apiKey: String,
        imageBytes: ByteArray,
        prompt: String
    ): String {
        val dataUrl = toJpegDataUrl(imageBytes)
        val messages = buildJsonArray {
            add(visionMessage(prompt, dataUrl))
        }
        return sendChatCompletion(
            baseUrl = baseUrl,
            model = model,
            apiKey = apiKey,
            messages = messages
        )
    }

    suspend fun chatWithImage(
        baseUrl: String,
        model: String,
        apiKey: String,
        imageBytes: ByteArray,
        systemPrompt: String,
        history: List<AiChatMessage>,
        userQuestion: String
    ): String {
        val dataUrl = toJpegDataUrl(imageBytes)
        val messages = buildJsonArray {
            if (systemPrompt.isNotBlank()) {
                add(textMessage("system", systemPrompt.trim()))
            }

            if (history.isEmpty()) {
                add(visionMessage(userQuestion, dataUrl))
            } else {
                val firstUserIndex = history.indexOfFirst { it.isUser }
                if (firstUserIndex == -1) {
                    add(visionMessage("Reference image for this conversation.", dataUrl))
                }
                history.forEachIndexed { index, turn ->
                    val role = if (turn.isUser) "user" else "assistant"
                    if (index == firstUserIndex) {
                        add(visionMessage(turn.text, dataUrl))
                    } else {
                        add(textMessage(role, turn.text))
                    }
                }
                add(textMessage("user", userQuestion))
            }
        }

        return sendChatCompletion(
            baseUrl = baseUrl,
            model = model,
            apiKey = apiKey,
            messages = messages
        )
    }

    suspend fun completeText(
        baseUrl: String,
        model: String,
        apiKey: String,
        prompt: String
    ): String {
        val messages = buildJsonArray {
            add(textMessage("user", prompt))
        }
        return sendChatCompletion(
            baseUrl = baseUrl,
            model = model,
            apiKey = apiKey,
            messages = messages
        )
    }

    private suspend fun sendChatCompletion(
        baseUrl: String,
        model: String,
        apiKey: String,
        messages: JsonArray,
        maxTokens: Int? = null
    ): String = withContext(Dispatchers.IO) {
        val endpointUrl = resolveChatCompletionsUrl(baseUrl)
        val normalizedModel = model.trim()
        if (normalizedModel.isEmpty()) {
            throw IllegalArgumentException("Model name is required.")
        }

        val payload = buildJsonObject {
            put("model", normalizedModel)
            put("messages", messages)
            put("stream", false)
            if (maxTokens != null) {
                put("max_tokens", maxTokens)
            }
        }

        val requestBuilder = Request.Builder()
            .url(endpointUrl)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")

        val trimmedKey = apiKey.trim()
        if (trimmedKey.isNotEmpty()) {
            requestBuilder.header("Authorization", "Bearer $trimmedKey")
        }

        val responseBody = executeCancellable(client.newCall(requestBuilder.build()))
        extractAssistantContent(responseBody)
    }

    private suspend fun executeCancellable(call: Call): String =
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation {
                runCatching { call.cancel() }
            }

            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(e)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        val rawBody = runCatching { res.body?.string().orEmpty() }.getOrDefault("")
                        if (!res.isSuccessful) {
                            val detail = extractErrorMessage(rawBody)
                            val message = buildString {
                                append("HTTP ").append(res.code)
                                if (detail.isNotEmpty()) {
                                    append(": ").append(detail)
                                } else if (res.message.isNotBlank()) {
                                    append(": ").append(res.message)
                                }
                            }
                            if (continuation.isActive) {
                                continuation.resumeWithException(IOException(message))
                            }
                            return
                        }
                        if (continuation.isActive) {
                            continuation.resume(rawBody)
                        }
                    }
                }
            })
        }

    private fun extractAssistantContent(responseBody: String): String {
        val root = runCatching { json.parseToJsonElement(responseBody).jsonObject }.getOrNull()
            ?: throw IOException("Endpoint returned an unreadable response.")

        val choices = root["choices"] as? JsonArray
            ?: throw IOException("Endpoint response is missing 'choices'.")
        val firstChoice = choices.firstOrNull() as? JsonObject
            ?: throw IOException("Endpoint returned no completion choices.")
        val messageObj = firstChoice["message"] as? JsonObject
            ?: throw IOException("Endpoint response is missing 'message'.")

        val content = messageObj["content"]
        val extracted = when (content) {
            is JsonPrimitive -> content.contentOrNull.orEmpty()
            is JsonArray -> content.mapNotNull { part ->
                val obj = part as? JsonObject ?: return@mapNotNull null
                (obj["text"] as? JsonPrimitive)?.contentOrNull
            }.joinToString("")
            else -> ""
        }

        if (extracted.isNotBlank()) {
            return extracted
        }

        val reasoningFallback = (messageObj["reasoning_content"] as? JsonPrimitive)?.contentOrNull
        return reasoningFallback.orEmpty()
    }

    private fun extractErrorMessage(rawBody: String): String {
        if (rawBody.isBlank()) return ""
        val parsed = runCatching { json.parseToJsonElement(rawBody).jsonObject }.getOrNull()
        val errorElement = parsed?.get("error")
        val fromJson = when (errorElement) {
            is JsonObject -> (errorElement["message"] as? JsonPrimitive)?.contentOrNull
            is JsonPrimitive -> errorElement.contentOrNull
            else -> (parsed?.get("message") as? JsonPrimitive)?.contentOrNull
        }
        val candidate = fromJson?.trim().orEmpty().ifEmpty { rawBody.trim() }
        return candidate.replace(Regex("\\s+"), " ").take(240)
    }

    private fun textMessage(role: String, text: String): JsonObject = buildJsonObject {
        put("role", role)
        put("content", text)
    }

    private fun visionMessage(prompt: String, dataUrl: String): JsonObject = buildJsonObject {
        put("role", "user")
        put(
            "content",
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("type", "text")
                        put("text", prompt)
                    }
                )
                add(
                    buildJsonObject {
                        put("type", "image_url")
                        put(
                            "image_url",
                            buildJsonObject {
                                put("url", dataUrl)
                            }
                        )
                    }
                )
            }
        )
    }

    private fun toJpegDataUrl(imageBytes: ByteArray): String {
        val base64 = Base64.getEncoder().encodeToString(imageBytes)
        return "data:image/jpeg;base64,$base64"
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun resolveChatCompletionsUrl(rawBaseUrl: String): String {
            val trimmed = rawBaseUrl.trim()
            if (trimmed.isEmpty()) {
                throw IllegalArgumentException("Endpoint URL is required.")
            }

            val withScheme = if (
                trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                val scheme = if (looksLikeLocalHost(trimmed)) "http" else "https"
                "$scheme://$trimmed"
            }

            val cleanUrl = withScheme.trimEnd('/')
            if (cleanUrl.endsWith("/chat/completions", ignoreCase = true)) {
                return cleanUrl
            }

            val path = runCatching { URI(cleanUrl).path.orEmpty() }.getOrDefault("")
            return if (path.isEmpty() || path == "/") {
                "$cleanUrl/v1/chat/completions"
            } else {
                "$cleanUrl/chat/completions"
            }
        }

        private fun looksLikeLocalHost(urlWithoutScheme: String): Boolean {
            val authority = urlWithoutScheme.substringBefore('/').lowercase(Locale.US)
            val host = authority.substringBefore(':')
            return host == "localhost" ||
                host.endsWith(".local") ||
                host.startsWith("127.") ||
                host.startsWith("10.") ||
                host.startsWith("192.168.") ||
                host.matches(Regex("^172\\.(1[6-9]|2\\d|3[0-1])\\..*")) ||
                authority.contains(':')
        }

        fun defaultOkHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(180, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .build()
        }
    }
}
