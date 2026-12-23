package com.kvn92.androidfrontend.core.system

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.ConsoleDao
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.entity.ConsoleEntity
import com.kvn92.androidfrontend.data.local.entity.GameEntity
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.security.MessageDigest

data class RomScanResult(
    val consolesFound: Int,
    val gamesFound: Int,
    val newlyAddedGames: Int,
    val skippedFolders: List<String>
)

/**
 * Pure Kotlin helper for ROM filename filtering, display-title cleanup, and
 * deterministic game IDs (zero Android imports for fast JVM unit tests).
 */
object RomFilenameParser {
    private val IGNORED_EXTENSIONS = setOf(
        "srm", "sav", "save", "state", "sta", "rtc", "mcr", "sram",
        "txt", "md", "xml", "nfo", "json", "ini", "cfg", "dat",
        "png", "jpg", "jpeg", "webp", "bmp", "mp4", "mkv", "pdf", "db"
    )
    private val DISC_DESCRIPTOR_EXTENSIONS = setOf("cue", "gdi", "m3u")
    private val DISC_TAG_REGEX = Regex("""\((?:Disc|Disk)\s*\d+(?:\s*of\s*\d+)?\)""", RegexOption.IGNORE_CASE)
    private val PAREN_TAG_REGEX = Regex("""\([^)]*\)""")
    private val BRACKET_TAG_REGEX = Regex("""\[[^]]*]""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")

    fun extractExtension(fileName: String): String {
        val lastDot = fileName.lastIndexOf('.')
        if (lastDot <= 0 || lastDot == fileName.lastIndex) return ""
        return fileName.substring(lastDot + 1).lowercase()
    }

    fun shouldIgnoreFileName(fileName: String, siblingExtensions: Set<String>): Boolean {
        val trimmed = fileName.trim()
        if (trimmed.isEmpty() || trimmed.startsWith(".")) return true
        val ext = extractExtension(trimmed)
        if (ext.isEmpty() || ext in IGNORED_EXTENSIONS) return true
        if (ext == "bin" && siblingExtensions.any { it in DISC_DESCRIPTOR_EXTENSIONS }) return true
        return false
    }

    fun cleanDisplayTitle(fileName: String): String {
        val lastDot = fileName.lastIndexOf('.')
        val rawStem = if (lastDot > 0) fileName.substring(0, lastDot) else fileName

        val discMatches = DISC_TAG_REGEX.findAll(rawStem).map { it.value.trim() }.toList()
        var cleaned = rawStem
            .replace(BRACKET_TAG_REGEX, " ")
            .replace(PAREN_TAG_REGEX, " ")
            .replace('_', ' ')
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
            .trimEnd('-', ' ')

        if (cleaned.isEmpty()) {
            cleaned = rawStem.replace('_', ' ').replace(MULTI_SPACE_REGEX, " ").trim()
        }

        if (discMatches.isNotEmpty()) {
            cleaned = "$cleaned ${discMatches.joinToString(" ")}"
        }
        return cleaned
    }

    fun stableGameId(consoleId: String, relativeKey: String): String {
        val normalized = "${consoleId.lowercase()}:${relativeKey.lowercase()}"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        val hexPrefix = digest.take(8).joinToString("") { "%02x".format(it) }
        return "${consoleId.lowercase()}_$hexPrefix"
    }
}

/**
 * Scans the persisted SAF ROM root folder into Room (`consoles` and `games`),
 * preserving user favorites, play time, last-played timestamps, and cached artwork.
 */
class SafRomScanner(
    private val context: Context,
    private val consoleCatalog: BuiltInConsoleCatalog,
    private val consoleDao: ConsoleDao,
    private val gameDao: GameDao,
    private val preferencesDataSource: LauncherPreferencesDataSource
) {
    private val helperFolderNames = setOf(
        "bios", "saves", "save", "states", "state", "media", "images",
        "videos", "cheats", "screenshots", "system", "downloaded_media", "artwork"
    )

    suspend fun scanConfiguredFolder(): Result<RomScanResult> = withContext(Dispatchers.IO) {
        val rootUriString = preferencesDataSource.preferencesFlow.first().romRootFolderUri
        if (rootUriString.isNullOrBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Select a ROM root folder first before scanning.")
            )
        }

        val rootUri = runCatching { Uri.parse(rootUriString) }.getOrElse {
            return@withContext Result.failure(IllegalArgumentException("Saved ROM folder URI is invalid."))
        }

        val rootDoc = runCatching { DocumentFile.fromTreeUri(context, rootUri) }.getOrNull()
        if (rootDoc == null || !rootDoc.exists() || !rootDoc.canRead()) {
            return@withContext Result.failure(
                IllegalStateException("Cannot read the selected ROM folder. Re-select it in Settings.")
            )
        }

        val existingGames = gameDao.getAllOnce()
        val existingById = existingGames.associateBy { it.id }
        val existingByUri = existingGames.filter { !it.romUri.isNullOrBlank() }
            .associateBy { it.romUri!! }

        val discoveredConsoles = LinkedHashMap<String, ConsoleEntity>()
        val discoveredGames = LinkedHashMap<String, GameEntity>()
        val skippedFolders = mutableListOf<String>()
        var newlyAddedCount = 0

        val childDirectories = rootDoc.listFiles().filter { it.isDirectory }
        for (dir in childDirectories) {
            val dirName = dir.name?.trim().orEmpty()
            if (dirName.isEmpty() || dirName.startsWith(".") || dirName.lowercase() in helperFolderNames) {
                continue
            }

            val spec = consoleCatalog.findByFolderName(dirName)
            if (spec == null) {
                skippedFolders.add(dirName)
                continue
            }

            val consoleId = spec.info.id
            val gamesForConsole = scanConsoleDirectory(
                consoleDir = dir,
                supportedExtensions = spec.romExtensions
            )

            for ((relativeKey, docFile) in gamesForConsole) {
                val fileName = docFile.name.orEmpty()
                val romUriStr = docFile.uri.toString()
                val gameId = RomFilenameParser.stableGameId(consoleId, relativeKey)
                val previous = existingById[gameId] ?: existingByUri[romUriStr]
                if (previous == null) {
                    newlyAddedCount++
                }
                val title = RomFilenameParser.cleanDisplayTitle(fileName)
                discoveredGames[gameId] = GameEntity(
                    id = gameId,
                    consoleId = consoleId,
                    title = title,
                    romUri = romUriStr,
                    boxArtUrl = previous?.boxArtUrl,
                    heroArtUrl = previous?.heroArtUrl,
                    description = previous?.description?.takeIf { it.isNotBlank() }
                        ?: "${spec.info.name} ROM • $fileName",
                    releaseYear = previous?.releaseYear,
                    lastPlayedEpochMs = previous?.lastPlayedEpochMs,
                    playTimeMinutes = previous?.playTimeMinutes ?: 0,
                    isFavorite = previous?.isFavorite ?: false
                )
            }

            val existingConsoleCount = discoveredGames.values.count { it.consoleId == consoleId }
            if (existingConsoleCount > 0) {
                val existingConsole = discoveredConsoles[consoleId]
                discoveredConsoles[consoleId] = ConsoleEntity(
                    id = consoleId,
                    name = spec.info.name,
                    shortName = spec.info.shortName,
                    releaseYear = spec.info.releaseYear,
                    manufacturer = spec.info.manufacturer,
                    bio = spec.info.bio,
                    photoUrl = spec.info.photoUrl ?: existingConsole?.photoUrl,
                    logoUrl = spec.info.logoUrl ?: existingConsole?.logoUrl,
                    romFolderUri = dir.uri.toString(),
                    gameCount = existingConsoleCount
                )
            }
        }

        val existingConsolesById = consoleDao.getAllOnce().associateBy { it.id }

        // Keep cloud-only RomM entries so local SAF rescans never wipe synced server titles.
        for (existing in existingGames) {
            if (existing.romUri?.startsWith("romm://") == true && existing.id !in discoveredGames) {
                discoveredGames[existing.id] = existing
                if (existing.consoleId !in discoveredConsoles) {
                    existingConsolesById[existing.consoleId]?.let { existingConsole ->
                        discoveredConsoles[existing.consoleId] = existingConsole
                    }
                }
            }
        }

        // Recompute console game counts across both local SAF and preserved RomM cloud entries.
        val gameCountsByConsole = discoveredGames.values.groupingBy { it.consoleId }.eachCount()
        val updatedConsoles = discoveredConsoles.mapValues { (id, console) ->
            console.copy(gameCount = gameCountsByConsole[id] ?: console.gameCount)
        }

        if (discoveredGames.isEmpty()) {
            gameDao.deleteAll()
        } else {
            gameDao.upsertAll(discoveredGames.values.toList())
            gameDao.deleteNotIn(discoveredGames.keys.toList())
        }

        if (updatedConsoles.isEmpty()) {
            consoleDao.deleteAll()
        } else {
            consoleDao.upsertAll(updatedConsoles.values.toList())
            consoleDao.deleteNotIn(updatedConsoles.keys.toList())
        }

        preferencesDataSource.setLastRomScanEpochMs(System.currentTimeMillis())

        Result.success(
            RomScanResult(
                consolesFound = updatedConsoles.size,
                gamesFound = discoveredGames.size,
                newlyAddedGames = newlyAddedCount,
                skippedFolders = skippedFolders
            )
        )
    }

    private fun scanConsoleDirectory(
        consoleDir: DocumentFile,
        supportedExtensions: Set<String>
    ): List<Pair<String, DocumentFile>> {
        val results = mutableListOf<Pair<String, DocumentFile>>()
        val topChildren = consoleDir.listFiles()
        collectMatchingFiles(
            prefix = consoleDir.name.orEmpty(),
            children = topChildren,
            supportedExtensions = supportedExtensions,
            out = results
        )

        // Allow 1 nested directory level for unpacked/multi-disc game subfolders.
        for (sub in topChildren) {
            if (!sub.isDirectory) continue
            val subName = sub.name?.trim().orEmpty()
            if (subName.isEmpty() || subName.startsWith(".") || subName.lowercase() in helperFolderNames) {
                continue
            }
            val nestedChildren = runCatching { sub.listFiles() }.getOrNull() ?: continue
            collectMatchingFiles(
                prefix = "${consoleDir.name.orEmpty()}/$subName",
                children = nestedChildren,
                supportedExtensions = supportedExtensions,
                out = results
            )
        }
        return results
    }

    private fun collectMatchingFiles(
        prefix: String,
        children: Array<DocumentFile>,
        supportedExtensions: Set<String>,
        out: MutableList<Pair<String, DocumentFile>>
    ) {
        val filesOnly = children.filter { it.isFile && !it.name.isNullOrBlank() }
        val siblingExtensions = filesOnly.mapTo(HashSet()) {
            RomFilenameParser.extractExtension(it.name!!)
        }

        for (file in filesOnly) {
            val fileName = file.name ?: continue
            if (RomFilenameParser.shouldIgnoreFileName(fileName, siblingExtensions)) continue
            val ext = RomFilenameParser.extractExtension(fileName)
            if (ext !in supportedExtensions) continue
            out.add("$prefix/$fileName" to file)
        }
    }
}
