package app.flameproject.gallery.data.ai

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.util.Locale

object ModelCatalog {
    const val DEFAULT_HF_MIRROR = "https://huggingface.co"
    const val OFFICIAL_HF_HOST = "huggingface.co"
    const val MIN_VALID_MODEL_BYTES = 10L * 1024L * 1024L

    val GEMMA_4_E2B = LocalModelSpec(
        id = "gemma-4-e2b",
        displayName = "Gemma 4 E2B",
        repoId = "litert-community/gemma-4-E2B-it-litert-lm",
        fileName = "gemma-4-E2B-it.litertlm",
        approximateBytes = 2_580_000_000L,
        minRecommendedRamGb = 6
    )

    val GEMMA_4_E4B = LocalModelSpec(
        id = "gemma-4-e4b",
        displayName = "Gemma 4 E4B",
        repoId = "litert-community/gemma-4-E4B-it-litert-lm",
        fileName = "gemma-4-E4B-it.litertlm",
        approximateBytes = 3_650_000_000L,
        minRecommendedRamGb = 8
    )

    val OFFICIAL_MODELS: List<LocalModelSpec> = listOf(GEMMA_4_E2B, GEMMA_4_E4B)

    fun findById(id: String): LocalModelSpec? = OFFICIAL_MODELS.firstOrNull { it.id == id }

    fun normalizeMirrorBaseUrl(mirrorBaseUrl: String): String {
        val trimmed = mirrorBaseUrl.trim()
        if (trimmed.isEmpty()) return DEFAULT_HF_MIRROR

        val withScheme = if (
            trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }

        val normalized = withScheme.trimEnd('/')
        return if (normalized.equals("http:", ignoreCase = true) || normalized.equals("https:", ignoreCase = true)) {
            DEFAULT_HF_MIRROR
        } else {
            normalized
        }
    }

    fun buildDownloadUrl(spec: LocalModelSpec, mirrorBaseUrl: String = DEFAULT_HF_MIRROR): String {
        val normalizedBase = normalizeMirrorBaseUrl(mirrorBaseUrl)
        return "$normalizedBase/${spec.repoId}/resolve/main/${spec.fileName}"
    }

    fun isOfficialMirror(mirrorBaseUrl: String): Boolean {
        val normalized = normalizeMirrorBaseUrl(mirrorBaseUrl)
        val host = runCatching { URI(normalized).host?.lowercase(Locale.US) }.getOrNull()
        return host == OFFICIAL_HF_HOST
    }

    fun detectDeviceCapability(context: Context): DeviceAiCapability {
        val is64Bit = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memoryInfo)

        val totalRamGb = memoryInfo.totalMem.toDouble() / (1024.0 * 1024.0 * 1024.0)
        val recommendedModelId = if (totalRamGb >= 8.0) GEMMA_4_E4B.id else GEMMA_4_E2B.id
        return DeviceAiCapability(
            is64BitSupported = is64Bit,
            totalRamGb = totalRamGb,
            recommendedModelId = recommendedModelId
        )
    }

    fun getModelsDir(context: Context): File {
        val baseDir = context.getExternalFilesDir(null) ?: context.filesDir
        return File(baseDir, "models").apply { mkdirs() }
    }

    fun getImportedModelsDir(context: Context): File {
        return File(getModelsDir(context), "imported").apply { mkdirs() }
    }

    fun getModelFile(context: Context, spec: LocalModelSpec): File {
        return File(getModelsDir(context), spec.fileName)
    }

    fun getPartFile(targetFile: File): File {
        return File(targetFile.parentFile, "${targetFile.name}.part")
    }

    fun getMetaFile(targetFile: File): File {
        return File(targetFile.parentFile, "${targetFile.name}.meta")
    }

    fun isModelDownloaded(context: Context, spec: LocalModelSpec): Boolean {
        val modelFile = getModelFile(context, spec)
        val partFile = getPartFile(modelFile)
        return modelFile.exists() &&
            modelFile.isFile &&
            modelFile.length() > MIN_VALID_MODEL_BYTES &&
            !partFile.exists()
    }

    fun hasPartialDownload(context: Context, spec: LocalModelSpec): Boolean {
        val modelFile = getModelFile(context, spec)
        return getPartFile(modelFile).exists()
    }

    fun getInstalledModelSizeBytes(context: Context, spec: LocalModelSpec): Long {
        if (!isModelDownloaded(context, spec)) return 0L
        return getModelFile(context, spec).length()
    }

    fun deleteModel(context: Context, spec: LocalModelSpec): Boolean {
        val modelFile = getModelFile(context, spec)
        return deleteWithCompanions(modelFile)
    }

    fun listImportedModels(context: Context): List<File> {
        val dir = getImportedModelsDir(context)
        return dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".litertlm", ignoreCase = true) && !getPartFile(it).exists() }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
    }

    suspend fun importLocalModel(
        context: Context,
        sourceUri: Uri,
        displayName: String? = null,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): File = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var resolvedName = displayName?.trim().orEmpty()
        var totalBytes = -1L

        resolver.query(
            sourceUri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                if (resolvedName.isEmpty()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0) {
                        resolvedName = cursor.getString(nameIndex).orEmpty()
                    }
                }
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    totalBytes = cursor.getLong(sizeIndex)
                }
            }
        }

        val sanitizedName = sanitizeImportedFileName(resolvedName)
        val destinationFile = File(getImportedModelsDir(context), sanitizedName)
        val tempFile = getPartFile(destinationFile)

        if (tempFile.exists()) {
            tempFile.delete()
        }

        val inputStream = resolver.openInputStream(sourceUri)
            ?: throw IOException("Unable to open selected model file.")

        try {
            inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(256 * 1024)
                    var copiedBytes = 0L
                    var lastReportTimeMs = 0L

                    onProgress(0L, totalBytes.coerceAtLeast(0L))

                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        copiedBytes += read

                        val nowMs = System.nanoTime() / 1_000_000L
                        if (nowMs - lastReportTimeMs >= 100L) {
                            lastReportTimeMs = nowMs
                            onProgress(copiedBytes, totalBytes.coerceAtLeast(0L))
                        }
                    }
                    output.flush()
                    onProgress(copiedBytes, if (totalBytes > 0L) totalBytes else copiedBytes)
                }
            }

            if (destinationFile.exists() && !destinationFile.delete()) {
                throw IOException("Failed to replace existing imported model: ${destinationFile.name}")
            }
            if (!tempFile.renameTo(destinationFile)) {
                throw IOException("Failed to finalize imported model: ${destinationFile.name}")
            }
            destinationFile
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        }
    }

    fun deleteImportedModel(path: String): Boolean {
        if (path.isBlank()) return false
        return deleteWithCompanions(File(path))
    }

    private fun deleteWithCompanions(targetFile: File): Boolean {
        val candidates = listOf(targetFile, getPartFile(targetFile), getMetaFile(targetFile))
        var deletedAny = false
        var allSucceeded = true
        for (file in candidates) {
            if (file.exists()) {
                if (file.delete()) {
                    deletedAny = true
                } else {
                    allSucceeded = false
                }
            }
        }
        return allSucceeded && (deletedAny || !targetFile.exists())
    }

    private fun sanitizeImportedFileName(rawName: String): String {
        val base = rawName.substringAfterLast('/').substringAfterLast('\\').trim()
        val cleaned = base.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('.')
            .take(120)

        if (cleaned.isEmpty()) {
            return "imported_model_${System.currentTimeMillis()}.litertlm"
        }
        return if (cleaned.endsWith(".litertlm", ignoreCase = true)) {
            cleaned
        } else {
            "$cleaned.litertlm"
        }
    }
}
