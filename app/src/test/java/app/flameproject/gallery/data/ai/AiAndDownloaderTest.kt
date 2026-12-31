package app.flameproject.gallery.data.ai

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.BufferedReader
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale
import java.util.Random
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class AiAndDownloaderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun modelCatalogBuildDownloadUrlAndMirrorCheck() {
        val defaultUrl = ModelCatalog.buildDownloadUrl(ModelCatalog.GEMMA_4_E2B, "")
        assertEquals(
            "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm",
            defaultUrl
        )

        val officialUrl = ModelCatalog.buildDownloadUrl(
            ModelCatalog.GEMMA_4_E4B,
            "https://huggingface.co/"
        )
        assertEquals(
            "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/main/gemma-4-E4B-it.litertlm",
            officialUrl
        )

        val mirrorWithSlash = ModelCatalog.buildDownloadUrl(
            ModelCatalog.GEMMA_4_E2B,
            "https://hf-mirror.com/"
        )
        val mirrorWithoutSlash = ModelCatalog.buildDownloadUrl(
            ModelCatalog.GEMMA_4_E2B,
            "https://hf-mirror.com"
        )
        val mirrorMissingScheme = ModelCatalog.buildDownloadUrl(
            ModelCatalog.GEMMA_4_E2B,
            "hf-mirror.com"
        )
        val expectedMirrorUrl =
            "https://hf-mirror.com/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm"
        assertEquals(expectedMirrorUrl, mirrorWithSlash)
        assertEquals(expectedMirrorUrl, mirrorWithoutSlash)
        assertEquals(expectedMirrorUrl, mirrorMissingScheme)

        assertTrue(ModelCatalog.isOfficialMirror(""))
        assertTrue(ModelCatalog.isOfficialMirror("https://huggingface.co"))
        assertTrue(ModelCatalog.isOfficialMirror("https://huggingface.co/"))
        assertTrue(ModelCatalog.isOfficialMirror("huggingface.co"))
        assertFalse(ModelCatalog.isOfficialMirror("https://hf-mirror.com"))
        assertFalse(ModelCatalog.isOfficialMirror("https://huggingface.co.example.com"))
        assertFalse(ModelCatalog.isOfficialMirror("https://my-huggingface.co"))
    }

    @Test
    fun aiResponseParserParsesValidJson() {
        val raw = """
            {
              "summary": "A cat napping on a sunlit windowsill.",
              "tags": ["cat", "#sunlight", "window", "Cat"],
              "ocr_text": "OPEN 24H",
              "scene_notes": "Warm afternoon light with soft shadows."
            }
        """.trimIndent()

        val result = AiResponseParser.parseAnalysis(raw, modelLabel = "Gemma 4 E2B")

        assertEquals("A cat napping on a sunlit windowsill.", result.summary)
        assertEquals(listOf("cat", "sunlight", "window"), result.tags)
        assertEquals("OPEN 24H", result.ocrText)
        assertEquals("Warm afternoon light with soft shadows.", result.sceneNotes)
        assertEquals("Gemma 4 E2B", result.modelLabel)
    }

    @Test
    fun aiResponseParserParsesMarkdownFencedJsonWithSurroundingText() {
        val raw = """
            Here is the structured analysis you asked for:
            ```json
            {
              "summary": "Receipt from a neighborhood bakery.",
              "tags": ["receipt", "bakery", "document"],
              "ocrText": "Total: $14.50",
              "sceneNotes": "Top-down shot on a wooden table."
            }
            ```
            Hope that helps!
        """.trimIndent()

        val result = AiResponseParser.parseAnalysis(raw, modelLabel = "ollama/gemma4")

        assertEquals("Receipt from a neighborhood bakery.", result.summary)
        assertEquals(listOf("receipt", "bakery", "document"), result.tags)
        assertEquals("Total: $14.50", result.ocrText)
        assertEquals("Top-down shot on a wooden table.", result.sceneNotes)
        assertEquals("ollama/gemma4", result.modelLabel)
    }

    @Test
    fun aiResponseParserFallsBackCleanlyOnMalformedPlainText() {
        val raw = "This photo shows a mountain lake at dusk with calm reflections on the water."
        val result = AiResponseParser.parseAnalysis(raw, modelLabel = "Gemma 4 E4B")

        assertEquals(raw, result.summary)
        assertTrue(result.tags.isEmpty())
        assertEquals("", result.ocrText)
        assertEquals("", result.sceneNotes)
        assertEquals("Gemma 4 E4B", result.modelLabel)
    }

    @Test
    fun aiResponseParserSemanticSearchFiltersInvalidIdsAndSortsDescending() {
        val raw = """
            ```json
            [
              {"id": 102, "score": 78, "reason": "Outdoor hike photo"},
              {"id": 999, "score": 99, "reason": "Hallucinated ID not in library"},
              {"id": 101, "score": 95, "reason": "Exact beach sunset match"},
              {"id": 102, "score": 84, "reason": "Duplicate with higher score"},
              {"id": 103, "score": 0.62, "reason": "Normalized decimal score"}
            ]
            ```
        """.trimIndent()

        val matches = AiResponseParser.parseSemanticSearch(raw, validIds = setOf(101L, 102L, 103L))

        assertEquals(3, matches.size)
        assertEquals(101L, matches[0].mediaId)
        assertEquals(95, matches[0].relevanceScore)
        assertEquals("Exact beach sunset match", matches[0].reason)

        assertEquals(102L, matches[1].mediaId)
        assertEquals(84, matches[1].relevanceScore)
        assertEquals("Duplicate with higher score", matches[1].reason)

        assertEquals(103L, matches[2].mediaId)
        assertEquals(62, matches[2].relevanceScore)
    }

    @Test
    fun customEndpointUrlNormalization() {
        assertEquals(
            "http://192.168.1.5:11434/v1/chat/completions",
            CustomEndpointAiClient.resolveChatCompletionsUrl("http://192.168.1.5:11434/v1")
        )
        assertEquals(
            "http://192.168.1.5:11434/v1/chat/completions",
            CustomEndpointAiClient.resolveChatCompletionsUrl("http://192.168.1.5:11434/v1/")
        )
        assertEquals(
            "http://192.168.1.5:11434/v1/chat/completions",
            CustomEndpointAiClient.resolveChatCompletionsUrl("http://192.168.1.5:11434/v1/chat/completions")
        )
        assertEquals(
            "http://192.168.1.5:11434/v1/chat/completions",
            CustomEndpointAiClient.resolveChatCompletionsUrl("http://192.168.1.5:11434")
        )
        assertEquals(
            "https://example.com/v1/chat/completions",
            CustomEndpointAiClient.resolveChatCompletionsUrl("https://example.com/v1")
        )
    }

    @Test
    fun multiThreadDownloaderSegmentedRangeMatchesSha256() = runBlocking {
        val payload = generateSyntheticPayload(2 * 1024 * 1024, seed = 42L)
        val expectedSha256 = sha256Hex(payload)
        val server = LocalRangeTestServer(payload = payload, supportsRanges = true)
        val downloader = MultiThreadDownloader()
        val destFile = File(tempFolder.root, "gemma-range-test.litertlm")

        server.start()
        try {
            downloader.startDownload(
                modelId = "test-segmented",
                url = server.url("/model.litertlm"),
                destinationFile = destFile,
                threadCount = 4
            )

            val terminal = withTimeout(20_000L) {
                downloader.downloads.first { map ->
                    val status = map["test-segmented"]?.status
                    status == DownloadStatus.COMPLETED || status == DownloadStatus.FAILED
                }["test-segmented"]!!
            }

            assertEquals("Download failed: ${terminal.errorMessage}", DownloadStatus.COMPLETED, terminal.status)
            assertEquals(payload.size.toLong(), terminal.downloadedBytes)
            assertEquals(payload.size.toLong(), destFile.length())
            assertEquals(expectedSha256, sha256Hex(destFile.readBytes()))
            assertTrue("Expected multiple segmented range requests", server.segmentedRangeRequests.get() >= 4)
            assertFalse(ModelCatalog.getPartFile(destFile).exists())
            assertFalse(ModelCatalog.getMetaFile(destFile).exists())
        } finally {
            downloader.shutdown()
            server.close()
        }
    }

    @Test
    fun multiThreadDownloaderFallbackWithoutAcceptRangesMatchesSha256() = runBlocking {
        val payload = generateSyntheticPayload(2 * 1024 * 1024, seed = 99L)
        val expectedSha256 = sha256Hex(payload)
        val server = LocalRangeTestServer(payload = payload, supportsRanges = false)
        val downloader = MultiThreadDownloader()
        val destFile = File(tempFolder.root, "gemma-fallback-test.litertlm")

        server.start()
        try {
            downloader.startDownload(
                modelId = "test-fallback",
                url = server.url("/model.litertlm"),
                destinationFile = destFile,
                threadCount = 4
            )

            val terminal = withTimeout(20_000L) {
                downloader.downloads.first { map ->
                    val status = map["test-fallback"]?.status
                    status == DownloadStatus.COMPLETED || status == DownloadStatus.FAILED
                }["test-fallback"]!!
            }

            assertEquals("Fallback download failed: ${terminal.errorMessage}", DownloadStatus.COMPLETED, terminal.status)
            assertEquals(payload.size.toLong(), destFile.length())
            assertEquals(expectedSha256, sha256Hex(destFile.readBytes()))
            assertEquals(0, server.segmentedRangeRequests.get())
            assertFalse(ModelCatalog.getPartFile(destFile).exists())
            assertFalse(ModelCatalog.getMetaFile(destFile).exists())
        } finally {
            downloader.shutdown()
            server.close()
        }
    }

    private fun generateSyntheticPayload(sizeBytes: Int, seed: Long): ByteArray {
        val bytes = ByteArray(sizeBytes)
        Random(seed).nextBytes(bytes)
        return bytes
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private class LocalRangeTestServer(
        private val payload: ByteArray,
        private val supportsRanges: Boolean
    ) : AutoCloseable {
        private val serverSocket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        private val executor = Executors.newCachedThreadPool()
        private val running = AtomicBoolean(true)

        val segmentedRangeRequests = AtomicInteger(0)

        fun url(path: String): String = "http://127.0.0.1:${serverSocket.localPort}$path"

        fun start() {
            executor.submit {
                while (running.get() && !serverSocket.isClosed) {
                    val socket = try {
                        serverSocket.accept()
                    } catch (_: IOException) {
                        break
                    }
                    executor.submit { handleClient(socket) }
                }
            }
        }

        private fun handleClient(socket: Socket) {
            socket.use { client ->
                val reader = BufferedReader(InputStreamReader(client.getInputStream(), StandardCharsets.US_ASCII))
                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(' ')
                if (parts.size < 2) return
                val method = parts[0].uppercase(Locale.US)

                val headers = HashMap<String, String>()
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                    val colon = line.indexOf(':')
                    if (colon > 0) {
                        val name = line.substring(0, colon).trim().lowercase(Locale.US)
                        val value = line.substring(colon + 1).trim()
                        headers[name] = value
                    }
                }

                val out = client.getOutputStream()
                try {
                    if (method == "HEAD") {
                        val headerText = buildString {
                            append("HTTP/1.1 200 OK\r\n")
                            append("Content-Length: ").append(payload.size).append("\r\n")
                            if (supportsRanges) {
                                append("Accept-Ranges: bytes\r\n")
                            }
                            append("Connection: close\r\n\r\n")
                        }
                        out.write(headerText.toByteArray(StandardCharsets.US_ASCII))
                        out.flush()
                        return
                    }

                    val rangeHeader = headers["range"]
                    if (supportsRanges && rangeHeader != null && rangeHeader.startsWith("bytes=")) {
                        val rangeSpec = rangeHeader.removePrefix("bytes=").trim()
                        val dash = rangeSpec.indexOf('-')
                        val start = rangeSpec.substring(0, dash).toInt()
                        val endPart = rangeSpec.substring(dash + 1)
                        val end = (if (endPart.isEmpty()) payload.size - 1 else endPart.toInt())
                            .coerceAtMost(payload.size - 1)
                        val length = (end - start + 1).coerceAtLeast(0)

                        if (length > 1) {
                            segmentedRangeRequests.incrementAndGet()
                        }

                        val headerText = buildString {
                            append("HTTP/1.1 206 Partial Content\r\n")
                            append("Accept-Ranges: bytes\r\n")
                            append("Content-Range: bytes ").append(start).append('-').append(end)
                                .append('/').append(payload.size).append("\r\n")
                            append("Content-Length: ").append(length).append("\r\n")
                            append("Connection: close\r\n\r\n")
                        }
                        out.write(headerText.toByteArray(StandardCharsets.US_ASCII))
                        writeChunked(out, payload, start, length)
                        out.flush()
                    } else {
                        val headerText = buildString {
                            append("HTTP/1.1 200 OK\r\n")
                            if (supportsRanges) {
                                append("Accept-Ranges: bytes\r\n")
                            }
                            append("Content-Length: ").append(payload.size).append("\r\n")
                            append("Connection: close\r\n\r\n")
                        }
                        out.write(headerText.toByteArray(StandardCharsets.US_ASCII))
                        writeChunked(out, payload, 0, payload.size)
                        out.flush()
                    }
                } catch (_: IOException) {
                    // Client closed early (e.g., after Range probe received 200 OK).
                }
            }
        }

        private fun writeChunked(
            out: java.io.OutputStream,
            data: ByteArray,
            offset: Int,
            length: Int
        ) {
            var remaining = length
            var cursor = offset
            while (remaining > 0) {
                val chunk = minOf(remaining, 32 * 1024)
                out.write(data, cursor, chunk)
                cursor += chunk
                remaining -= chunk
            }
        }

        override fun close() {
            running.set(false)
            runCatching { serverSocket.close() }
            executor.shutdownNow()
        }
    }
}
