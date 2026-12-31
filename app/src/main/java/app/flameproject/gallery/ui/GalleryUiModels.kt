package app.flameproject.gallery.ui

import app.flameproject.gallery.data.ai.AiAnalysisResult
import app.flameproject.gallery.data.ai.AiChatMessage
import app.flameproject.gallery.data.ai.AiSemanticMatch
import app.flameproject.gallery.data.media.MediaItem
import app.flameproject.gallery.data.media.SmartCollectionType
import java.text.DateFormat
import java.util.Date
import java.util.Locale

data class BatchAiIndexState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val processedCount: Int = 0,
    val totalCount: Int = 0,
    val failedCount: Int = 0,
    val currentFileName: String = "",
    val errorMessage: String? = null
)

data class ViewerSession(
    val items: List<MediaItem>,
    val initialIndex: Int = 0,
    val initialVideoPositionMs: Long? = null,
    val focusNonce: Long = 0L
)

sealed interface FolderBrowseTarget {
    data class Bucket(val bucketId: String, val title: String) : FolderBrowseTarget
    data class Smart(val type: SmartCollectionType) : FolderBrowseTarget
}

data class ActiveAiPanelState(
    val mediaId: Long? = null,
    val videoFramePositionMs: Long? = null,
    val isAnalyzing: Boolean = false,
    val streamingPreview: String = "",
    val result: AiAnalysisResult? = null,
    val errorMessage: String? = null,
    val chatMessages: List<AiChatMessage> = emptyList(),
    val isChatLoading: Boolean = false,
    val useLocalEngineOverride: Boolean? = null
)

data class SemanticSearchState(
    val isSearching: Boolean = false,
    val query: String = "",
    val results: List<AiSemanticMatch> = emptyList(),
    val errorMessage: String? = null
)

enum class MediaPermissionState {
    GRANTED_ALL,
    GRANTED_PARTIAL,
    DENIED
}

object GalleryFormatters {
    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 B/s"
        return "${formatFileSize(bytesPerSec)}/s"
    }

    fun formatDateHeader(timestampMs: Long, locale: Locale = Locale.getDefault()): String {
        val df = DateFormat.getDateInstance(DateFormat.MEDIUM, locale)
        return df.format(Date(timestampMs))
    }

    fun formatDateTime(timestampMs: Long, locale: Locale = Locale.getDefault()): String {
        val df = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
        return df.format(Date(timestampMs))
    }
}
