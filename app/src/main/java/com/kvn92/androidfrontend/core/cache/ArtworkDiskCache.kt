package com.kvn92.androidfrontend.core.cache

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

data class ArtworkCacheStats(
    val fileCount: Int,
    val totalBytes: Long
) {
    fun formatLabel(): String {
        if (fileCount <= 0) return "0 cached"
        val mb = totalBytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            "$fileCount cached (%.1f MB)".format(mb)
        } else {
            val kb = (totalBytes / 1024L).coerceAtLeast(1L)
            "$fileCount cached ($kb KB)"
        }
    }
}

/**
 * Offline disk cache storing downloaded artwork under `filesDir/artwork_cache/<sha256>.img`.
 */
class ArtworkDiskCache(context: Context) {
    private val cacheDir = File(context.applicationContext.filesDir, "artwork_cache")

    fun getCachedUri(cacheKey: String): String? {
        val target = fileForKey(cacheKey)
        return if (target.exists() && target.length() > 0L) {
            "file://${target.absolutePath}"
        } else {
            null
        }
    }

    suspend fun putBytes(cacheKey: String, bytes: ByteArray): String = withContext(Dispatchers.IO) {
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }
        val target = fileForKey(cacheKey)
        val temp = File(cacheDir, "${target.name}.tmp")
        temp.writeBytes(bytes)
        if (target.exists()) {
            target.delete()
        }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
        "file://${target.absolutePath}"
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        if (!cacheDir.exists()) return@withContext
        cacheDir.listFiles()?.forEach { file ->
            runCatching { file.delete() }
        }
    }

    suspend fun stats(): ArtworkCacheStats = withContext(Dispatchers.IO) {
        if (!cacheDir.exists()) return@withContext ArtworkCacheStats(0, 0L)
        val files = cacheDir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") }.orEmpty()
        ArtworkCacheStats(
            fileCount = files.size,
            totalBytes = files.sumOf { it.length() }
        )
    }

    private fun fileForKey(cacheKey: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(cacheKey.toByteArray(Charsets.UTF_8))
        val hash = digest.joinToString("") { "%02x".format(it) }
        return File(cacheDir, "$hash.img")
    }
}
