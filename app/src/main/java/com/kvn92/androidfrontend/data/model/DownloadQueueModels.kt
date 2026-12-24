package com.kvn92.androidfrontend.data.model

import java.util.Locale

/**
 * Pure Kotlin models and policies for the persisted multi-game download queue
 * (zero Android imports for fast JVM unit testing).
 */
enum class DownloadQueueStatus(val label: String) {
    QUEUED("Queued"),
    DOWNLOADING("Downloading"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled");

    val isActive: Boolean
        get() = this == QUEUED || this == DOWNLOADING

    val canPause: Boolean
        get() = this == QUEUED || this == DOWNLOADING

    val canResume: Boolean
        get() = this == PAUSED

    val canRetry: Boolean
        get() = this == FAILED

    val isFinished: Boolean
        get() = this == COMPLETED || this == CANCELLED
}

data class DownloadQueueItem(
    val id: String,
    val gameId: String,
    val rommRomId: String,
    val consoleId: String,
    val title: String,
    val fileName: String,
    val targetFolderUri: String,
    val storageSource: String,
    val partFilePath: String? = null,
    val downloadedUri: String? = null,
    val status: DownloadQueueStatus = DownloadQueueStatus.QUEUED,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val errorMessage: String? = null,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
) {
    val progressFraction: Float
        get() = when {
            status == DownloadQueueStatus.COMPLETED -> 1f
            totalBytes > 0L -> (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }

    val progressDetailLabel: String
        get() = when {
            status == DownloadQueueStatus.COMPLETED && totalBytes > 0L ->
                DownloadQueuePolicy.formatByteCount(totalBytes)
            status == DownloadQueueStatus.COMPLETED -> "Saved"
            totalBytes > 0L -> {
                val pct = (progressFraction * 100f).toInt().coerceIn(0, 100)
                "${DownloadQueuePolicy.formatByteCount(bytesDownloaded)} / ${DownloadQueuePolicy.formatByteCount(totalBytes)} ($pct%)"
            }
            bytesDownloaded > 0L -> DownloadQueuePolicy.formatByteCount(bytesDownloaded)
            else -> status.label
        }
}

object DownloadQueuePolicy {
    private const val ONE_KB = 1024L
    private const val ONE_MB = 1024L * 1024L
    private const val ONE_GB = 1024L * 1024L * 1024L
    private val CONTENT_RANGE_REGEX = Regex("""bytes\s+\d+-\d+/(\d+)""", RegexOption.IGNORE_CASE)

    fun normalizeStatusOnRestart(status: DownloadQueueStatus): DownloadQueueStatus =
        if (status == DownloadQueueStatus.DOWNLOADING) DownloadQueueStatus.QUEUED else status

    fun selectNextQueued(items: List<DownloadQueueItem>): DownloadQueueItem? =
        items
            .filter { it.status == DownloadQueueStatus.QUEUED }
            .minByOrNull { it.createdAtEpochMs }

    fun formatByteCount(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < ONE_KB -> "$safe B"
            safe < ONE_MB -> String.format(Locale.US, "%.1f KB", safe.toDouble() / ONE_KB.toDouble())
            safe < ONE_GB -> String.format(Locale.US, "%.1f MB", safe.toDouble() / ONE_MB.toDouble())
            else -> String.format(Locale.US, "%.2f GB", safe.toDouble() / ONE_GB.toDouble())
        }
    }

    fun parseContentRangeTotal(contentRangeHeader: String?): Long? {
        if (contentRangeHeader.isNullOrBlank()) return null
        val match = CONTENT_RANGE_REGEX.find(contentRangeHeader.trim()) ?: return null
        return match.groupValues.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }
    }
}
