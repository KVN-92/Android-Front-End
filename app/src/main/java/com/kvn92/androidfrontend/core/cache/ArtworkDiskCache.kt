package com.kvn92.androidfrontend.core.cache

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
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
 * Offline disk cache storing downloaded artwork under `filesDir/artwork_cache/<sha256>.img`
 * and user-picked custom artwork under `filesDir/artwork_cache/custom_<sha256>.img`.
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

    suspend fun importFromStream(
        cacheKey: String,
        input: InputStream,
        maxBytes: Long = DEFAULT_MAX_IMPORT_BYTES
    ): String = withContext(Dispatchers.IO) {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                error("Selected image exceeds the ${maxBytes / (1024 * 1024)} MB safety limit.")
            }
            out.write(buffer, 0, read)
        }
        val bytes = out.toByteArray()
        if (bytes.isEmpty()) {
            error("Selected image file was empty.")
        }
        putBytes(cacheKey, bytes)
    }

    suspend fun deleteKey(cacheKey: String): Boolean = withContext(Dispatchers.IO) {
        val target = fileForKey(cacheKey)
        if (target.exists()) target.delete() else false
    }

    suspend fun clear(includeCustom: Boolean = false) = withContext(Dispatchers.IO) {
        if (!cacheDir.exists()) return@withContext
        cacheDir.listFiles()?.forEach { file ->
            if (!includeCustom && file.name.startsWith(CUSTOM_FILE_PREFIX)) {
                return@forEach
            }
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
        val prefix = if (cacheKey.startsWith(CUSTOM_KEY_PREFIX)) CUSTOM_FILE_PREFIX else ""
        return File(cacheDir, "$prefix$hash.img")
    }

    companion object {
        const val CUSTOM_KEY_PREFIX = "custom_"
        private const val CUSTOM_FILE_PREFIX = "custom_"
        const val DEFAULT_MAX_IMPORT_BYTES = 10L * 1024L * 1024L

        fun isCustomArtworkUri(uri: String?): Boolean {
            if (uri.isNullOrBlank()) return false
            if (!uri.startsWith("file://")) return false
            val fileName = uri.substringAfterLast('/')
            return fileName.startsWith(CUSTOM_FILE_PREFIX) && fileName.endsWith(".img")
        }
    }
}
