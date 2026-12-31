package app.flameproject.gallery.data.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.net.URI
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.coroutineContext

class MultiThreadDownloader(
    okHttpClient: OkHttpClient = defaultOkHttpClient(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + ioDispatcher)
) {
    private val client: OkHttpClient = okHttpClient.newBuilder()
        .followRedirects(true)
        .followSslRedirects(true)
        .addNetworkInterceptor(CrossHostAuthStripInterceptor)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _downloads = MutableStateFlow<Map<String, ModelDownloadProgress>>(emptyMap())
    val downloads: StateFlow<Map<String, ModelDownloadProgress>> = _downloads.asStateFlow()

    private val sessionLock = Any()
    private val activeSessions = ConcurrentHashMap<String, ActiveSession>()
    private val knownDestinations = ConcurrentHashMap<String, File>()

    fun getProgress(modelId: String): ModelDownloadProgress {
        return _downloads.value[modelId] ?: ModelDownloadProgress(modelId = modelId)
    }

    fun startDownload(
        modelId: String,
        url: String,
        destinationFile: File,
        threadCount: Int = DEFAULT_THREAD_COUNT,
        bearerToken: String? = null,
        fallbackTotalBytes: Long = 0L
    ) {
        val clampedThreads = threadCount.coerceIn(1, MAX_THREAD_COUNT)
        val normalizedToken = bearerToken?.trim()?.takeIf { it.isNotEmpty() }

        val (session, previousJob) = synchronized(sessionLock) {
            val existing = activeSessions[modelId]
            if (existing != null &&
                existing.controlAction.get() == ControlAction.NONE &&
                existing.job?.isActive == true
            ) {
                return
            }
            knownDestinations[modelId] = destinationFile
            val created = ActiveSession(destinationFile = destinationFile)
            activeSessions[modelId] = created
            created to existing?.job
        }

        val initialDownloaded = estimateExistingPartialBytes(destinationFile)
        updateProgress(
            ModelDownloadProgress(
                modelId = modelId,
                status = DownloadStatus.PREPARING,
                downloadedBytes = initialDownloaded,
                totalBytes = fallbackTotalBytes.coerceAtLeast(0L),
                speedBytesPerSec = 0L,
                activeThreads = 0,
                errorMessage = null
            )
        )

        val job = scope.launch(ioDispatcher) {
            try {
                // Wait for any stopping session to flush metadata or delete partial files before reopening them.
                previousJob?.join()
                executeDownload(
                    modelId = modelId,
                    url = url,
                    destinationFile = destinationFile,
                    threadCount = clampedThreads,
                    bearerToken = normalizedToken,
                    fallbackTotalBytes = fallbackTotalBytes,
                    session = session
                )
            } catch (t: Throwable) {
                handleTerminalException(modelId, destinationFile, session, t)
            } finally {
                withContext(NonCancellable) {
                    if (session.controlAction.get() == ControlAction.CANCEL) {
                        cleanupTempFiles(destinationFile)
                    }
                    synchronized(sessionLock) {
                        if (activeSessions[modelId] === session) {
                            activeSessions.remove(modelId)
                        }
                    }
                }
            }
        }
        session.job = job
    }

    fun pauseDownload(modelId: String) {
        val session = activeSessions[modelId]
        if (session != null) {
            session.controlAction.set(ControlAction.PAUSE)
            session.cancelAllCalls()
            session.job?.cancel()
        }
        val current = _downloads.value[modelId]
        if (current != null &&
            (current.status == DownloadStatus.PREPARING || current.status == DownloadStatus.DOWNLOADING)
        ) {
            updateProgress(
                current.copy(
                    status = DownloadStatus.PAUSED,
                    speedBytesPerSec = 0L,
                    activeThreads = 0,
                    errorMessage = null
                )
            )
        }
    }

    fun cancelDownload(modelId: String, destinationFile: File? = null) {
        val targetFile = destinationFile ?: knownDestinations[modelId]
        val session = activeSessions[modelId]
        if (session != null) {
            session.controlAction.set(ControlAction.CANCEL)
            session.cancelAllCalls()
            session.job?.cancel()
        } else if (targetFile != null) {
            cleanupTempFiles(targetFile)
        }

        updateProgress(
            ModelDownloadProgress(
                modelId = modelId,
                status = DownloadStatus.CANCELLED,
                downloadedBytes = 0L,
                totalBytes = 0L,
                speedBytesPerSec = 0L,
                activeThreads = 0,
                errorMessage = null
            )
        )
    }

    fun clearStatus(modelId: String) {
        val active = activeSessions[modelId]?.job?.isActive == true
        if (!active) {
            _downloads.update { current -> current - modelId }
        }
    }

    fun shutdown() {
        for (session in activeSessions.values) {
            session.controlAction.set(ControlAction.PAUSE)
            session.cancelAllCalls()
        }
        scope.cancel()
    }

    private suspend fun executeDownload(
        modelId: String,
        url: String,
        destinationFile: File,
        threadCount: Int,
        bearerToken: String?,
        fallbackTotalBytes: Long,
        session: ActiveSession
    ) {
        destinationFile.parentFile?.mkdirs()

        val probe = probeRemoteFile(url, bearerToken, session)
        val totalBytes = when {
            probe.totalBytes > 0L -> probe.totalBytes
            fallbackTotalBytes > 0L -> fallbackTotalBytes
            else -> 0L
        }

        if (probe.supportsRanges && probe.totalBytes >= MIN_SEGMENTED_BYTES && threadCount > 1) {
            downloadSegmented(
                modelId = modelId,
                url = url,
                destinationFile = destinationFile,
                totalBytes = probe.totalBytes,
                threadCount = threadCount,
                bearerToken = bearerToken,
                session = session
            )
        } else {
            downloadSingleStream(
                modelId = modelId,
                url = url,
                destinationFile = destinationFile,
                knownTotalBytes = totalBytes,
                supportsRanges = probe.supportsRanges,
                bearerToken = bearerToken,
                session = session
            )
        }
    }

    private fun probeRemoteFile(
        url: String,
        bearerToken: String?,
        session: ActiveSession
    ): ProbeResult {
        var headLength = -1L
        var headAcceptRanges: String? = null

        val headRequest = newRequestBuilder(url, bearerToken)
            .head()
            .build()

        executeTrackedCall(headRequest, session).use { response ->
            when {
                response.isSuccessful -> {
                    headLength = response.header("Content-Length")?.toLongOrNull() ?: -1L
                    headAcceptRanges = response.header("Accept-Ranges")?.trim()?.lowercase(Locale.US)
                    if (headAcceptRanges == "bytes" && headLength > 0L) {
                        return ProbeResult(totalBytes = headLength, supportsRanges = true)
                    }
                    if (headAcceptRanges == "none" && headLength > 0L) {
                        return ProbeResult(totalBytes = headLength, supportsRanges = false)
                    }
                }
                response.code !in setOf(400, 403, 405, 501) -> {
                    throw IOException("HTTP ${response.code}: ${response.message}")
                }
            }
        }

        // Fall back to a 1-byte Range GET when HEAD is rejected or omits Accept-Ranges / Content-Length.
        val rangeProbeRequest = newRequestBuilder(url, bearerToken)
            .get()
            .header("Range", "bytes=0-0")
            .build()

        val call = client.newCall(rangeProbeRequest)
        session.registerCall(call)
        try {
            call.execute().use { response ->
                when (response.code) {
                    206 -> {
                        val rangeTotal = parseTotalFromContentRange(response.header("Content-Range"))
                        val resolvedTotal = if (rangeTotal > 0L) rangeTotal else headLength
                        return ProbeResult(totalBytes = resolvedTotal, supportsRanges = true)
                    }
                    200 -> {
                        val getLength = response.header("Content-Length")?.toLongOrNull() ?: -1L
                        val resolvedTotal = if (getLength > 0L) getLength else headLength
                        call.cancel()
                        return ProbeResult(totalBytes = resolvedTotal, supportsRanges = false)
                    }
                    416 -> {
                        val rangeTotal = parseTotalFromContentRange(response.header("Content-Range"))
                        return ProbeResult(totalBytes = rangeTotal, supportsRanges = rangeTotal > 0L)
                    }
                    else -> {
                        throw IOException("HTTP ${response.code}: ${response.message}")
                    }
                }
            }
        } finally {
            session.unregisterCall(call)
        }
    }

    private suspend fun downloadSegmented(
        modelId: String,
        url: String,
        destinationFile: File,
        totalBytes: Long,
        threadCount: Int,
        bearerToken: String?,
        session: ActiveSession
    ) {
        val partFile = ModelCatalog.getPartFile(destinationFile)
        val metaFile = ModelCatalog.getMetaFile(destinationFile)
        val metaWriteLock = Any()

        val existingMeta = loadValidMeta(metaFile, partFile, url, totalBytes)
        val initialSegments = if (existingMeta != null) {
            existingMeta.segments
        } else {
            cleanupTempFiles(destinationFile)
            RandomAccessFile(partFile, "rw").use { raf ->
                raf.setLength(totalBytes)
            }
            createSegments(totalBytes, threadCount)
        }

        val segmentDownloaded = Array(initialSegments.size) { idx ->
            AtomicLong(initialSegments[idx].downloaded)
        }
        val totalDownloaded = AtomicLong(initialSegments.sumOf { it.downloaded })
        val activeWorkers = AtomicInteger(0)

        fun persistMetaSnapshot() {
            synchronized(metaWriteLock) {
                if (session.controlAction.get() == ControlAction.CANCEL) return
                val snapshot = DownloadMeta(
                    url = url,
                    totalBytes = totalBytes,
                    segments = initialSegments.mapIndexed { idx, seg ->
                        seg.copy(downloaded = segmentDownloaded[idx].get())
                    }
                )
                runCatching {
                    val tempMeta = File(metaFile.parentFile, "${metaFile.name}.tmp")
                    tempMeta.writeText(json.encodeToString(snapshot))
                    if (metaFile.exists()) {
                        metaFile.delete()
                    }
                    if (!tempMeta.renameTo(metaFile)) {
                        metaFile.writeText(json.encodeToString(snapshot))
                        tempMeta.delete()
                    }
                }
            }
        }

        persistMetaSnapshot()

        updateProgress(
            ModelDownloadProgress(
                modelId = modelId,
                status = DownloadStatus.DOWNLOADING,
                downloadedBytes = totalDownloaded.get(),
                totalBytes = totalBytes,
                speedBytesPerSec = 0L,
                activeThreads = initialSegments.indices.count { idx ->
                    segmentDownloaded[idx].get() < initialSegments[idx].length
                }.coerceAtLeast(1),
                errorMessage = null
            )
        )

        var completedNormally = false
        try {
            coroutineScope {
                val reporterJob = launch(ioDispatcher) {
                    val speedTracker = SpeedTracker()
                    var tickCount = 0
                    while (isActive) {
                        delay(PROGRESS_INTERVAL_MS)
                        val downloaded = totalDownloaded.get().coerceAtMost(totalBytes)
                        val speed = speedTracker.recordAndComputeSpeed(downloaded)
                        tickCount++
                        if (tickCount % META_FLUSH_TICK_INTERVAL == 0) {
                            persistMetaSnapshot()
                        }
                        updateProgress(
                            ModelDownloadProgress(
                                modelId = modelId,
                                status = DownloadStatus.DOWNLOADING,
                                downloadedBytes = downloaded,
                                totalBytes = totalBytes,
                                speedBytesPerSec = speed,
                                activeThreads = activeWorkers.get(),
                                errorMessage = null
                            )
                        )
                    }
                }

                try {
                    val workerJobs = initialSegments.mapIndexed { index, segment ->
                        async(ioDispatcher) {
                            downloadSegmentWorker(
                                url = url,
                                bearerToken = bearerToken,
                                partFile = partFile,
                                segment = segment,
                                segmentProgress = segmentDownloaded[index],
                                totalDownloaded = totalDownloaded,
                                activeWorkers = activeWorkers,
                                session = session,
                                onSegmentFlushed = ::persistMetaSnapshot
                            )
                        }
                    }
                    workerJobs.awaitAll()
                } finally {
                    reporterJob.cancel()
                }
            }

            if (totalDownloaded.get() != totalBytes || partFile.length() != totalBytes) {
                throw IOException(
                    "Downloaded size mismatch: expected $totalBytes bytes, got ${totalDownloaded.get()} bytes."
                )
            }

            finalizePartFile(partFile, metaFile, destinationFile)
            completedNormally = true

            updateProgress(
                ModelDownloadProgress(
                    modelId = modelId,
                    status = DownloadStatus.COMPLETED,
                    downloadedBytes = totalBytes,
                    totalBytes = totalBytes,
                    speedBytesPerSec = 0L,
                    activeThreads = 0,
                    errorMessage = null
                )
            )
        } finally {
            if (!completedNormally && session.controlAction.get() != ControlAction.CANCEL) {
                withContext(NonCancellable) {
                    persistMetaSnapshot()
                }
            }
        }
    }

    private suspend fun downloadSegmentWorker(
        url: String,
        bearerToken: String?,
        partFile: File,
        segment: SegmentMeta,
        segmentProgress: AtomicLong,
        totalDownloaded: AtomicLong,
        activeWorkers: AtomicInteger,
        session: ActiveSession,
        onSegmentFlushed: () -> Unit
    ) {
        val segmentLength = segment.length
        if (segmentProgress.get() >= segmentLength) return

        activeWorkers.incrementAndGet()
        try {
            var attempt = 0
            while (segmentProgress.get() < segmentLength) {
                coroutineContext.ensureActive()
                if (session.controlAction.get() != ControlAction.NONE) {
                    throw CancellationException("Download control requested: ${session.controlAction.get()}")
                }

                val currentOffset = segment.start + segmentProgress.get()
                if (currentOffset > segment.end) break

                try {
                    val request = newRequestBuilder(url, bearerToken)
                        .get()
                        .header("Range", "bytes=$currentOffset-${segment.end}")
                        .build()

                    executeTrackedCall(request, session).use { response ->
                        val isSingleFullSegment = currentOffset == 0L && response.code == 200
                        if (response.code != 206 && !isSingleFullSegment) {
                            throw IOException("Unexpected range HTTP ${response.code}: ${response.message}")
                        }

                        val body = response.body ?: throw IOException("Empty response body for range segment.")
                        RandomAccessFile(partFile, "rw").use { raf ->
                            raf.seek(currentOffset)
                            val buffer = ByteArray(STREAM_BUFFER_BYTES)
                            body.byteStream().use { input ->
                                while (segmentProgress.get() < segmentLength) {
                                    coroutineContext.ensureActive()
                                    if (session.controlAction.get() != ControlAction.NONE) {
                                        throw CancellationException("Download stopped")
                                    }
                                    val bytesRead = input.read(buffer)
                                    if (bytesRead == -1) break

                                    val remaining = segmentLength - segmentProgress.get()
                                    val toWrite = minOf(bytesRead.toLong(), remaining).toInt()
                                    if (toWrite > 0) {
                                        raf.write(buffer, 0, toWrite)
                                        segmentProgress.addAndGet(toWrite.toLong())
                                        totalDownloaded.addAndGet(toWrite.toLong())
                                    }
                                }
                            }
                        }
                    }

                    onSegmentFlushed()

                    if (segmentProgress.get() < segmentLength) {
                        throw IOException("Connection closed before segment finished.")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IOException) {
                    if (session.controlAction.get() != ControlAction.NONE) {
                        throw CancellationException("Download stopped", e)
                    }
                    attempt++
                    if (attempt > MAX_SEGMENT_RETRIES) {
                        throw e
                    }
                    delay(RETRY_BACKOFF_MS * attempt)
                }
            }
        } finally {
            activeWorkers.decrementAndGet()
        }
    }

    private suspend fun downloadSingleStream(
        modelId: String,
        url: String,
        destinationFile: File,
        knownTotalBytes: Long,
        supportsRanges: Boolean,
        bearerToken: String?,
        session: ActiveSession
    ) {
        val partFile = ModelCatalog.getPartFile(destinationFile)
        val metaFile = ModelCatalog.getMetaFile(destinationFile)
        if (metaFile.exists()) {
            metaFile.delete()
        }

        val existingBytes = if (supportsRanges && partFile.exists() && partFile.length() > 0L) {
            partFile.length()
        } else {
            0L
        }

        if (knownTotalBytes > 0L && existingBytes == knownTotalBytes && partFile.exists()) {
            finalizePartFile(partFile, metaFile, destinationFile)
            updateProgress(
                ModelDownloadProgress(
                    modelId = modelId,
                    status = DownloadStatus.COMPLETED,
                    downloadedBytes = knownTotalBytes,
                    totalBytes = knownTotalBytes,
                    speedBytesPerSec = 0L,
                    activeThreads = 0,
                    errorMessage = null
                )
            )
            return
        }

        val requestBuilder = newRequestBuilder(url, bearerToken).get()
        if (existingBytes > 0L && supportsRanges) {
            requestBuilder.header("Range", "bytes=$existingBytes-")
        }

        val totalDownloaded = AtomicLong(0L)
        val expectedTotal = AtomicLong(knownTotalBytes)

        executeTrackedCall(requestBuilder.build(), session).use { response ->
            val resumed = response.code == 206 && existingBytes > 0L
            if (!resumed && response.code != 200) {
                throw IOException("HTTP ${response.code}: ${response.message}")
            }

            val startOffset = if (resumed) existingBytes else 0L
            totalDownloaded.set(startOffset)

            val responseTotal = if (resumed) {
                parseTotalFromContentRange(response.header("Content-Range"))
            } else {
                response.header("Content-Length")?.toLongOrNull() ?: -1L
            }
            if (responseTotal > 0L) {
                expectedTotal.set(responseTotal)
            }

            updateProgress(
                ModelDownloadProgress(
                    modelId = modelId,
                    status = DownloadStatus.DOWNLOADING,
                    downloadedBytes = startOffset,
                    totalBytes = expectedTotal.get(),
                    speedBytesPerSec = 0L,
                    activeThreads = 1,
                    errorMessage = null
                )
            )

            val body = response.body ?: throw IOException("Empty response body.")

            coroutineScope {
                val reporterJob = launch(ioDispatcher) {
                    val speedTracker = SpeedTracker()
                    while (isActive) {
                        delay(PROGRESS_INTERVAL_MS)
                        val downloaded = totalDownloaded.get()
                        val speed = speedTracker.recordAndComputeSpeed(downloaded)
                        updateProgress(
                            ModelDownloadProgress(
                                modelId = modelId,
                                status = DownloadStatus.DOWNLOADING,
                                downloadedBytes = downloaded,
                                totalBytes = expectedTotal.get(),
                                speedBytesPerSec = speed,
                                activeThreads = 1,
                                errorMessage = null
                            )
                        )
                    }
                }

                try {
                    body.byteStream().use { input ->
                        val buffer = ByteArray(STREAM_BUFFER_BYTES)
                        if (resumed) {
                            RandomAccessFile(partFile, "rw").use { raf ->
                                raf.seek(startOffset)
                                streamToWriter(input, buffer, session, totalDownloaded) { buf, len ->
                                    raf.write(buf, 0, len)
                                }
                            }
                        } else {
                            FileOutputStream(partFile, false).use { out ->
                                streamToWriter(input, buffer, session, totalDownloaded) { buf, len ->
                                    out.write(buf, 0, len)
                                }
                                out.flush()
                            }
                        }
                    }
                } finally {
                    reporterJob.cancel()
                }
            }
        }

        val finalLength = partFile.length()
        if (expectedTotal.get() > 0L && finalLength != expectedTotal.get()) {
            throw IOException(
                "Incomplete download: expected ${expectedTotal.get()} bytes, got $finalLength bytes."
            )
        }

        finalizePartFile(partFile, metaFile, destinationFile)
        val completedTotal = if (expectedTotal.get() > 0L) expectedTotal.get() else finalLength
        updateProgress(
            ModelDownloadProgress(
                modelId = modelId,
                status = DownloadStatus.COMPLETED,
                downloadedBytes = finalLength,
                totalBytes = completedTotal,
                speedBytesPerSec = 0L,
                activeThreads = 0,
                errorMessage = null
            )
        )
    }

    private suspend fun streamToWriter(
        input: java.io.InputStream,
        buffer: ByteArray,
        session: ActiveSession,
        totalDownloaded: AtomicLong,
        writeChunk: (ByteArray, Int) -> Unit
    ) {
        while (true) {
            coroutineContext.ensureActive()
            if (session.controlAction.get() != ControlAction.NONE) {
                throw CancellationException("Download stopped")
            }
            val bytesRead = input.read(buffer)
            if (bytesRead == -1) break
            writeChunk(buffer, bytesRead)
            totalDownloaded.addAndGet(bytesRead.toLong())
        }
    }

    private fun handleTerminalException(
        modelId: String,
        destinationFile: File,
        session: ActiveSession,
        error: Throwable
    ) {
        if (activeSessions[modelId] !== session) return
        when (session.controlAction.get()) {
            ControlAction.PAUSE -> {
                val current = _downloads.value[modelId]
                updateProgress(
                    ModelDownloadProgress(
                        modelId = modelId,
                        status = DownloadStatus.PAUSED,
                        downloadedBytes = current?.downloadedBytes ?: estimateExistingPartialBytes(destinationFile),
                        totalBytes = current?.totalBytes ?: 0L,
                        speedBytesPerSec = 0L,
                        activeThreads = 0,
                        errorMessage = null
                    )
                )
            }
            ControlAction.CANCEL -> {
                updateProgress(
                    ModelDownloadProgress(
                        modelId = modelId,
                        status = DownloadStatus.CANCELLED,
                        downloadedBytes = 0L,
                        totalBytes = 0L,
                        speedBytesPerSec = 0L,
                        activeThreads = 0,
                        errorMessage = null
                    )
                )
            }
            ControlAction.NONE -> {
                if (error is CancellationException) {
                    val current = _downloads.value[modelId]
                    updateProgress(
                        ModelDownloadProgress(
                            modelId = modelId,
                            status = DownloadStatus.PAUSED,
                            downloadedBytes = current?.downloadedBytes ?: estimateExistingPartialBytes(destinationFile),
                            totalBytes = current?.totalBytes ?: 0L,
                            speedBytesPerSec = 0L,
                            activeThreads = 0,
                            errorMessage = null
                        )
                    )
                } else {
                    val current = _downloads.value[modelId]
                    updateProgress(
                        ModelDownloadProgress(
                            modelId = modelId,
                            status = DownloadStatus.FAILED,
                            downloadedBytes = current?.downloadedBytes ?: estimateExistingPartialBytes(destinationFile),
                            totalBytes = current?.totalBytes ?: 0L,
                            speedBytesPerSec = 0L,
                            activeThreads = 0,
                            errorMessage = error.message?.takeIf { it.isNotBlank() } ?: error::class.java.simpleName
                        )
                    )
                }
            }
        }
    }

    private fun executeTrackedCall(request: Request, session: ActiveSession): Response {
        val call = client.newCall(request)
        session.registerCall(call)
        return try {
            call.execute()
        } finally {
            session.unregisterCall(call)
        }
    }

    private fun newRequestBuilder(url: String, bearerToken: String?): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .header("Accept-Encoding", "identity")
            .header("User-Agent", USER_AGENT)

        if (!bearerToken.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $bearerToken")
            val host = runCatching { URI(url).host }.getOrNull()
            if (!host.isNullOrBlank()) {
                builder.tag(AuthHostTag::class.java, AuthHostTag(host))
            }
        }
        return builder
    }

    private fun loadValidMeta(
        metaFile: File,
        partFile: File,
        url: String,
        totalBytes: Long
    ): DownloadMeta? {
        if (!metaFile.exists() || !partFile.exists() || partFile.length() != totalBytes) {
            return null
        }
        val parsed = runCatching {
            json.decodeFromString<DownloadMeta>(metaFile.readText())
        }.getOrNull() ?: return null

        if (parsed.url != url || parsed.totalBytes != totalBytes || parsed.segments.isEmpty()) {
            return null
        }

        var expectedStart = 0L
        for (segment in parsed.segments) {
            if (segment.start != expectedStart || segment.end < segment.start) return null
            if (segment.downloaded < 0L || segment.downloaded > segment.length) return null
            expectedStart = segment.end + 1L
        }
        if (expectedStart != totalBytes) return null
        return parsed
    }

    private fun createSegments(totalBytes: Long, threadCount: Int): List<SegmentMeta> {
        val count = threadCount.coerceIn(1, MAX_THREAD_COUNT)
        val baseSize = totalBytes / count
        return (0 until count).map { index ->
            val start = index * baseSize
            val end = if (index == count - 1) totalBytes - 1L else start + baseSize - 1L
            SegmentMeta(start = start, end = end, downloaded = 0L)
        }
    }

    private fun finalizePartFile(partFile: File, metaFile: File, destinationFile: File) {
        if (destinationFile.exists() && !destinationFile.delete()) {
            throw IOException("Unable to overwrite existing file: ${destinationFile.name}")
        }
        if (!partFile.renameTo(destinationFile)) {
            partFile.inputStream().use { input ->
                FileOutputStream(destinationFile).use { output ->
                    input.copyTo(output, bufferSize = STREAM_BUFFER_BYTES)
                    output.flush()
                }
            }
            partFile.delete()
        }
        if (metaFile.exists()) {
            metaFile.delete()
        }
    }

    private fun cleanupTempFiles(destinationFile: File) {
        runCatching { ModelCatalog.getPartFile(destinationFile).delete() }
        runCatching { ModelCatalog.getMetaFile(destinationFile).delete() }
        runCatching { File(destinationFile.parentFile, "${destinationFile.name}.meta.tmp").delete() }
    }

    private fun estimateExistingPartialBytes(destinationFile: File): Long {
        val metaFile = ModelCatalog.getMetaFile(destinationFile)
        if (metaFile.exists()) {
            val parsed = runCatching {
                json.decodeFromString<DownloadMeta>(metaFile.readText())
            }.getOrNull()
            if (parsed != null) {
                return parsed.segments.sumOf { it.downloaded }
            }
        }
        val partFile = ModelCatalog.getPartFile(destinationFile)
        return if (partFile.exists()) partFile.length() else 0L
    }

    private fun parseTotalFromContentRange(header: String?): Long {
        if (header.isNullOrBlank()) return -1L
        val slashIndex = header.lastIndexOf('/')
        if (slashIndex == -1 || slashIndex == header.lastIndex) return -1L
        val totalPart = header.substring(slashIndex + 1).trim()
        if (totalPart == "*") return -1L
        return totalPart.toLongOrNull() ?: -1L
    }

    private fun updateProgress(progress: ModelDownloadProgress) {
        _downloads.update { current -> current + (progress.modelId to progress) }
    }

    private enum class ControlAction {
        NONE,
        PAUSE,
        CANCEL
    }

    private data class ProbeResult(
        val totalBytes: Long,
        val supportsRanges: Boolean
    )

    private data class AuthHostTag(val host: String)

    private class ActiveSession(
        val destinationFile: File
    ) {
        @Volatile
        var job: Job? = null
        val controlAction = AtomicReference(ControlAction.NONE)
        private val activeCalls = CopyOnWriteArrayList<Call>()

        fun registerCall(call: Call) {
            activeCalls.add(call)
        }

        fun unregisterCall(call: Call) {
            activeCalls.remove(call)
        }

        fun cancelAllCalls() {
            for (call in activeCalls) {
                runCatching { call.cancel() }
            }
        }
    }

    private class SpeedTracker {
        private val samples = ArrayDeque<Pair<Long, Long>>()

        fun recordAndComputeSpeed(currentBytes: Long): Long {
            val nowMs = System.nanoTime() / 1_000_000L
            samples.addLast(nowMs to currentBytes)
            while (samples.size > 2 && nowMs - samples.first().first > SPEED_WINDOW_MS) {
                samples.removeFirst()
            }
            if (samples.size < 2) return 0L
            val oldest = samples.first()
            val dtMs = (nowMs - oldest.first).coerceAtLeast(1L)
            val deltaBytes = (currentBytes - oldest.second).coerceAtLeast(0L)
            return (deltaBytes * 1000L) / dtMs
        }
    }

    @Serializable
    private data class DownloadMeta(
        val url: String,
        val totalBytes: Long,
        val segments: List<SegmentMeta>
    )

    @Serializable
    private data class SegmentMeta(
        val start: Long,
        val end: Long,
        val downloaded: Long
    ) {
        val length: Long
            get() = end - start + 1L
    }

    private object CrossHostAuthStripInterceptor : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            val authHost = request.tag(AuthHostTag::class.java)?.host
            if (authHost != null &&
                request.header("Authorization") != null &&
                !request.url.host.equals(authHost, ignoreCase = true)
            ) {
                // Strip bearer tokens on cross-host CDN redirects (e.g., Hugging Face -> S3/Xet).
                val stripped = request.newBuilder()
                    .removeHeader("Authorization")
                    .build()
                return chain.proceed(stripped)
            }
            return chain.proceed(request)
        }
    }

    companion object {
        const val DEFAULT_THREAD_COUNT = 4
        const val MAX_THREAD_COUNT = 8
        const val MIN_SEGMENTED_BYTES = 1_048_576L
        private const val STREAM_BUFFER_BYTES = 64 * 1024
        private const val PROGRESS_INTERVAL_MS = 350L
        private const val SPEED_WINDOW_MS = 1_500L
        private const val META_FLUSH_TICK_INTERVAL = 3
        private const val MAX_SEGMENT_RETRIES = 2
        private const val RETRY_BACKOFF_MS = 800L
        private const val USER_AGENT = "FlameGallery/1.0 (Android)"

        fun defaultOkHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .connectionPool(ConnectionPool(10, 5, TimeUnit.MINUTES))
                .build()
        }
    }
}
