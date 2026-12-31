package app.flameproject.gallery.data.ai

import android.content.Context
import android.os.Build
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class LocalGemmaEngine(
    context: Context
) {
    private val appContext = context.applicationContext
    private val mutex = Mutex()
    private var loadedModelPath: String? = null
    private var runtime: LiteRtRuntime? = null

    val isLocalLlmSupported: Boolean
        get() = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()

    val activeModelPath: String?
        get() = loadedModelPath

    suspend fun generateVision(
        modelPath: String,
        imageBytes: ByteArray,
        prompt: String,
        onToken: (String) -> Unit = {}
    ): String {
        require64BitSupport()
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                val activeRuntime = ensureEngineLoaded(modelPath)
                activeRuntime.generateVision(imageBytes, prompt, onToken)
            }
        }
    }

    suspend fun generateText(
        modelPath: String,
        prompt: String,
        onToken: (String) -> Unit = {}
    ): String {
        require64BitSupport()
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                val activeRuntime = ensureEngineLoaded(modelPath)
                activeRuntime.generateText(prompt, onToken)
            }
        }
    }

    suspend fun unload() {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                closeActiveRuntime()
            }
        }
    }

    private fun require64BitSupport() {
        if (!isLocalLlmSupported) {
            throw UnsupportedOperationException(
                "On-device Gemma requires a 64-bit Android device (arm64-v8a or x86_64)."
            )
        }
    }

    private fun ensureEngineLoaded(modelPath: String): LiteRtRuntime {
        val current = runtime
        if (current != null && loadedModelPath == modelPath && current.isInitialized) {
            return current
        }

        val modelFile = File(modelPath)
        if (!modelFile.exists() || !modelFile.isFile) {
            throw IllegalArgumentException("Local model file not found: $modelPath")
        }

        closeActiveRuntime()

        // LiteRtLmRuntimeImpl is isolated in a separate class so LiteRT-LM JNI symbols are never loaded on 32-bit devices.
        val created = LiteRtLmRuntimeImpl(appContext, modelFile.absolutePath)
        runtime = created
        loadedModelPath = modelPath
        return created
    }

    private fun closeActiveRuntime() {
        runCatching { runtime?.close() }
        runtime = null
        loadedModelPath = null
    }
}

private interface LiteRtRuntime : AutoCloseable {
    val isInitialized: Boolean

    suspend fun generateVision(
        imageBytes: ByteArray,
        prompt: String,
        onToken: (String) -> Unit
    ): String

    suspend fun generateText(
        prompt: String,
        onToken: (String) -> Unit
    ): String
}

private class LiteRtLmRuntimeImpl(
    context: Context,
    modelPath: String
) : LiteRtRuntime {
    private val engine: Engine = initializeWithFallback(context, modelPath)

    override val isInitialized: Boolean
        get() = engine.isInitialized()

    override suspend fun generateVision(
        imageBytes: ByteArray,
        prompt: String,
        onToken: (String) -> Unit
    ): String {
        val contents = Contents.of(
            Content.ImageBytes(imageBytes),
            Content.Text(prompt)
        )
        return runConversation(contents, onToken)
    }

    override suspend fun generateText(
        prompt: String,
        onToken: (String) -> Unit
    ): String {
        return runConversation(Contents.of(prompt), onToken)
    }

    override fun close() {
        engine.close()
    }

    private suspend fun runConversation(
        contents: Contents,
        onToken: (String) -> Unit
    ): String {
        return engine.createConversation(ConversationConfig()).use { conversation ->
            val streamed = StringBuilder()
            try {
                conversation.sendMessageAsync(contents).collect { message ->
                    val chunk = extractText(message)
                    if (chunk.isNotEmpty()) {
                        streamed.append(chunk)
                        onToken(chunk)
                    }
                }
                streamed.toString()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (streamed.isNotEmpty()) throw e
                val response = conversation.sendMessage(contents)
                val text = extractText(response)
                if (text.isNotEmpty()) {
                    onToken(text)
                }
                text
            }
        }
    }

    private fun extractText(message: Message): String {
        return message.contents.contents
            .filterIsInstance<Content.Text>()
            .joinToString("") { it.text }
    }

    companion object {
        private const val MAX_NUM_TOKENS = 2048
        private const val MAX_NUM_IMAGES = 1

        private fun initializeWithFallback(context: Context, modelPath: String): Engine {
            val cacheDir = File(context.cacheDir, "litertlm").apply { mkdirs() }.absolutePath
            try {
                return createEngine(
                    modelPath = modelPath,
                    backend = Backend.GPU(),
                    visionBackend = Backend.GPU(),
                    cacheDir = cacheDir
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Fall back to CPU when GPU delegates are unavailable on the current driver or emulator.
            }

            return try {
                createEngine(
                    modelPath = modelPath,
                    backend = Backend.CPU(),
                    visionBackend = Backend.CPU(),
                    cacheDir = cacheDir
                )
            } catch (e: UnsatisfiedLinkError) {
                throw UnsupportedOperationException(
                    "LiteRT-LM native library is unavailable for this device ABI.",
                    e
                )
            }
        }

        private fun createEngine(
            modelPath: String,
            backend: Backend,
            visionBackend: Backend,
            cacheDir: String
        ): Engine {
            val config = EngineConfig(
                modelPath = modelPath,
                backend = backend,
                visionBackend = visionBackend,
                maxNumTokens = MAX_NUM_TOKENS,
                maxNumImages = MAX_NUM_IMAGES,
                cacheDir = cacheDir
            )
            val engine = Engine(config)
            try {
                engine.initialize()
                return engine
            } catch (t: Throwable) {
                runCatching { engine.close() }
                throw t
            }
        }
    }
}
