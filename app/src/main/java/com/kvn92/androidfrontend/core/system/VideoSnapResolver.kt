package com.kvn92.androidfrontend.core.system

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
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

    fun normalize(raw: String): String =
        raw.substringBeforeLast('.', raw)
            .replace(TAG_REGEX, " ")
            .lowercase()
            .replace(TOKEN_SPLIT, " ")
            .trim()

    fun findBestMatch(gameTitle: String, candidateFileNames: List<String>): String? {
        val supported = candidateFileNames.filter { isSupportedVideoFile(it) }
        if (supported.isEmpty()) return null
        val normalizedGame = normalize(gameTitle)
        if (normalizedGame.isEmpty()) return null

        val exactMatches = supported.filter { normalize(it) == normalizedGame }
        if (exactMatches.isNotEmpty()) {
            return exactMatches.firstOrNull { it.endsWith(".mp4", ignoreCase = true) } ?: exactMatches.first()
        }

        val gameTokens = normalizedGame.split(' ').filter { it.length >= 2 && it !in STOP_WORDS }.toSet()
        if (gameTokens.isEmpty()) return null

        var bestName: String? = null
        var bestScore = 0.0
        for (name in supported) {
            val fileNorm = normalize(name)
            if (fileNorm.isEmpty()) continue
            val fileTokens = fileNorm.split(' ').filter { it.length >= 2 && it !in STOP_WORDS }.toSet()
            if (fileTokens.isEmpty()) continue
            val overlap = gameTokens.intersect(fileTokens).size.toDouble()
            if (overlap <= 0.0) continue
            val score = overlap / maxOf(gameTokens.size, fileTokens.size).toDouble()
            val isMp4 = name.endsWith(".mp4", ignoreCase = true)
            val bestIsMp4 = bestName?.endsWith(".mp4", ignoreCase = true) == true
            if (score >= 0.75 && (score > bestScore || (score == bestScore && isMp4 && !bestIsMp4))) {
                bestScore = score
                bestName = name
            }
        }
        return bestName
    }
}

/**
 * Discovers optional Hero Stage preview videos in ES-DE order:
 * 1) Per-game override URI
 * 2) Active ES-DE `downloaded_media/<esde_system>/videos/` (default or custom SAF media folder)
 * 3) Legacy `<romRoot>/videos/<system>/` and `<romRoot>/videos/`
 */
class VideoSnapResolver(
    private val context: Context,
    private val appStorageManager: AppStorageManager,
    private val preferencesDataSource: LauncherPreferencesDataSource
) {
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
        val cleanConsole = consoleId.lowercase().removePrefix("romm_")
        val esdeSystem = EsdeNaming.systemFolderForConsoleId(consoleId)
        val prefs = preferencesDataSource.preferencesFlow.first()
        val customMediaUri = prefs.artworkFolderUri?.takeIf { it.isNotBlank() }

        // 1) Active ES-DE downloaded_media/<esde_system>/videos/
        when (val mediaTarget = appStorageManager.resolveEffectiveGameArtTarget(customMediaUri)) {
            is ResolvedArtTarget.SafTree -> {
                val key = "esde_saf_videos|${mediaTarget.treeUri}|$esdeSystem"
                val files = directoryCache.getOrPut(key) {
                    listSafEsdeMediaVideos(mediaTarget.treeUri, esdeSystem)
                }
                VideoSnapMatcher.findBestMatch(gameTitle, files.keys.toList())
                    ?.let { files[it] }
                    ?.let { return@withContext it }
            }
            is ResolvedArtTarget.DirectDir -> {
                val sysVideoDir = File(File(mediaTarget.dir, esdeSystem), AppStorageLayout.ESDE_MEDIA_VIDEOS)
                val key = "esde_dir_videos|${sysVideoDir.absolutePath}"
                val files = directoryCache.getOrPut(key) {
                    listVideosDirectlyInFileDir(sysVideoDir)
                }
                VideoSnapMatcher.findBestMatch(gameTitle, files.keys.toList())
                    ?.let { files[it] }
                    ?.let { return@withContext it }
            }
            is ResolvedArtTarget.AppPrivateFallback -> Unit
        }

        // 1b) Sibling downloaded_media/<esde_system>/videos/ beside active ROM root or secondary SD card folder.
        val siblingMediaDirs = buildList {
            listOfNotNull(romRootUri, prefs.secondaryRomFolderUri)
                .distinct()
                .forEach { uriStr ->
                    val folder = appStorageManager.resolveFolderForUri(uriStr)
                    if (folder is ResolvedFolder.DirectDir) {
                        addAll(appStorageManager.discoverSiblingMediaDirs(folder.dir))
                    }
                }
        }.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
        for (siblingRoot in siblingMediaDirs) {
            val sysVideoDir = File(File(siblingRoot, esdeSystem), AppStorageLayout.ESDE_MEDIA_VIDEOS)
            val key = "esde_dir_videos|${sysVideoDir.absolutePath}"
            val files = directoryCache.getOrPut(key) {
                listVideosDirectlyInFileDir(sysVideoDir)
            }
            VideoSnapMatcher.findBestMatch(gameTitle, files.keys.toList())
                ?.let { files[it] }
                ?.let { return@withContext it }
        }

        // 2) Legacy ROM-root `videos/` fallback
        if (!romRootUri.isNullOrBlank()) {
            for (folderName in listOf(esdeSystem, cleanConsole).distinct()) {
                val consoleKey = "$romRootUri|$folderName"
                val consoleFiles = directoryCache.getOrPut(consoleKey) {
                    listVideosInFolder(romRootUri, folderName)
                }
                VideoSnapMatcher.findBestMatch(gameTitle, consoleFiles.keys.toList())
                    ?.let { consoleFiles[it] }
                    ?.let { return@withContext it }
            }

            val sharedKey = "$romRootUri|__root__"
            val sharedFiles = directoryCache.getOrPut(sharedKey) {
                listVideosInFolder(romRootUri, null)
            }
            VideoSnapMatcher.findBestMatch(gameTitle, sharedFiles.keys.toList())
                ?.let { sharedFiles[it] }
        } else {
            null
        }
    }

    private fun listSafEsdeMediaVideos(treeUri: String, esdeSystem: String): Map<String, String> =
        runCatching {
            val rootDoc = DocumentFile.fromTreeUri(context, Uri.parse(treeUri)) ?: return@runCatching emptyMap()
            val sysDir = rootDoc.findFile(esdeSystem)?.takeIf { it.isDirectory } ?: return@runCatching emptyMap()
            val videosDir = sysDir.findFile(AppStorageLayout.ESDE_MEDIA_VIDEOS)?.takeIf { it.isDirectory }
                ?: return@runCatching emptyMap()
            videosDir.listFiles()
                .filter { it.isFile && !it.name.isNullOrBlank() && VideoSnapMatcher.isSupportedVideoFile(it.name!!) }
                .associate { it.name!! to it.uri.toString() }
        }.getOrDefault(emptyMap())

    private fun listVideosInFolder(romRootUri: String, consoleSubfolder: String?): Map<String, String> =
        runCatching {
            if (StorageUriUtils.isFileUri(romRootUri)) {
                val rootDir = StorageUriUtils.fileFromUriString(romRootUri) ?: return@runCatching emptyMap()
                val videosDir = rootDir.listFiles()?.firstOrNull {
                    it.isDirectory && it.name.equals("videos", ignoreCase = true)
                } ?: return@runCatching emptyMap()
                return@runCatching listVideosInFileDir(videosDir, consoleSubfolder)
            }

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

    private fun listVideosInFileDir(videosDir: File, consoleSubfolder: String?): Map<String, String> =
        runCatching {
            val targetDir = if (consoleSubfolder != null) {
                videosDir.listFiles()?.firstOrNull {
                    it.isDirectory && it.name.equals(consoleSubfolder, ignoreCase = true)
                } ?: return@runCatching emptyMap()
            } else {
                videosDir
            }
            listVideosDirectlyInFileDir(targetDir)
        }.getOrDefault(emptyMap())

    private fun listVideosDirectlyInFileDir(targetDir: File): Map<String, String> =
        runCatching {
            if (!targetDir.isDirectory) return@runCatching emptyMap()
            targetDir.listFiles().orEmpty()
                .filter { it.isFile && it.name.isNotBlank() && VideoSnapMatcher.isSupportedVideoFile(it.name) }
                .associate { it.name to StorageUriUtils.fileToUriString(it) }
        }.getOrDefault(emptyMap())
}
