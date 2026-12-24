package com.kvn92.androidfrontend.core.system

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Pure Kotlin video preview snap matcher (zero Android imports for JVM testing).
 */
object VideoSnapMatcher {
    private val VIDEO_EXTENSIONS = setOf("mp4", "webm", "mkv")
    private val TAG_REGEX = Regex("""\([^)]*\)|\[[^]]*]""")
    private val TOKEN_SPLIT = Regex("""[^a-z0-9]+""")
    private val STOP_WORDS = setOf("the", "of", "and", "usa", "eur", "jpn", "world", "rev")

    fun isSupportedVideoFile(fileName: String): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext in VIDEO_EXTENSIONS
    }

    fun findBestMatch(gameTitle: String, candidateFileNames: List<String>): String? {
        val supported = candidateFileNames.filter(::isSupportedVideoFile)
        if (supported.isEmpty()) return null

        val targetNorm = normalize(gameTitle)
        if (targetNorm.isEmpty()) return null
        val targetTokens = tokenize(gameTitle)

        var bestName: String? = null
        var bestScore = 0.0

        for (fileName in supported) {
            val stem = fileName.substringBeforeLast('.', fileName)
            val candNorm = normalize(stem)
            if (candNorm.isEmpty()) continue

            val score = when {
                candNorm == targetNorm -> 100.0
                candNorm.startsWith(targetNorm) || targetNorm.startsWith(candNorm) -> 86.0
                candNorm.contains(targetNorm) || targetNorm.contains(candNorm) -> 72.0
                else -> {
                    val candTokens = tokenize(stem)
                    if (targetTokens.isEmpty() || candTokens.isEmpty()) {
                        0.0
                    } else {
                        val overlap = targetTokens.intersect(candTokens).size.toDouble()
                        val union = targetTokens.union(candTokens).size.toDouble()
                        val ratio = overlap / union
                        if (ratio >= 0.5) ratio * 65.0 else 0.0
                    }
                }
            }

            if (score > bestScore || (score == bestScore && bestName != null && prefersMp4(fileName, bestName))) {
                bestScore = score
                bestName = fileName
            }
        }
        return bestName
    }

    private fun prefersMp4(candidate: String, current: String): Boolean =
        candidate.endsWith(".mp4", ignoreCase = true) && !current.endsWith(".mp4", ignoreCase = true)

    private fun normalize(raw: String): String =
        raw.replace(TAG_REGEX, " ")
            .lowercase()
            .replace(Regex("[^a-z0-9]"), "")

    private fun tokenize(raw: String): Set<String> =
        raw.replace(TAG_REGEX, " ")
            .lowercase()
            .split(TOKEN_SPLIT)
            .filter { it.length >= 2 && it !in STOP_WORDS }
            .toSet()
}

/**
 * Discovers optional Hero Stage preview videos from per-game SAF overrides or
 * `<romRoot>/videos/<consoleId>/` and `<romRoot>/videos/`.
 */
class VideoSnapResolver(private val context: Context) {
    private val directoryCache = ConcurrentHashMap<String, Map<String, String>>()

    fun invalidateCache() {
        directoryCache.clear()
    }

    suspend fun resolveVideoUri(
        romRootUri: String?,
        consoleId: String,
        gameTitle: String,
        overrideUri: String?
    ): String? = withContext(Dispatchers.IO) {
        if (!overrideUri.isNullOrBlank()) {
            return@withContext overrideUri
        }
        if (romRootUri.isNullOrBlank()) return@withContext null

        val cleanConsole = consoleId.lowercase().removePrefix("romm_")
        val consoleKey = "$romRootUri|$cleanConsole"
        val consoleFiles = directoryCache.getOrPut(consoleKey) {
            listVideosInFolder(romRootUri, cleanConsole)
        }
        VideoSnapMatcher.findBestMatch(gameTitle, consoleFiles.keys.toList())
            ?.let { consoleFiles[it] }
            ?.let { return@withContext it }

        val sharedKey = "$romRootUri|__root__"
        val sharedFiles = directoryCache.getOrPut(sharedKey) {
            listVideosInFolder(romRootUri, null)
        }
        VideoSnapMatcher.findBestMatch(gameTitle, sharedFiles.keys.toList())
            ?.let { sharedFiles[it] }
    }

    private fun listVideosInFolder(romRootUri: String, consoleSubfolder: String?): Map<String, String> =
        runCatching {
            val rootUri = Uri.parse(romRootUri)
            val rootDoc = DocumentFile.fromTreeUri(context, rootUri) ?: return@runCatching emptyMap()
            val videosDir = rootDoc.listFiles().firstOrNull {
                it.isDirectory && it.name.equals("videos", ignoreCase = true)
            } ?: return@runCatching emptyMap()

            val targetDir = if (consoleSubfolder != null) {
                videosDir.listFiles().firstOrNull {
                    it.isDirectory && it.name.equals(consoleSubfolder, ignoreCase = true)
                } ?: return@runCatching emptyMap()
            } else {
                videosDir
            }

            targetDir.listFiles()
                .filter { it.isFile && !it.name.isNullOrBlank() && VideoSnapMatcher.isSupportedVideoFile(it.name!!) }
                .associate { it.name!! to it.uri.toString() }
        }.getOrDefault(emptyMap())
}
