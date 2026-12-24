package com.kvn92.androidfrontend.core.system

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.kvn92.androidfrontend.core.json.SimpleJson
import com.kvn92.androidfrontend.core.json.intVal
import com.kvn92.androidfrontend.core.json.str
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.ConsoleDao
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.entity.ConsoleEntity
import com.kvn92.androidfrontend.data.local.entity.GameEntity
import com.kvn92.androidfrontend.data.model.DiscEntry
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

data class RomScanResult(
    val consolesFound: Int,
    val gamesFound: Int,
    val newlyAddedGames: Int,
    val skippedFolders: List<String>
)

data class RawRomCandidate(
    val relativeKey: String,
    val folderKey: String,
    val fileName: String,
    val uriString: String
)

data class GroupedRomCandidate(
    val canonicalKey: String,
    val displayTitle: String,
    val primaryUri: String,
    val primaryFileName: String,
    val discs: List<DiscEntry>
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
 * Pure Kotlin multi-disc ROM grouper and JSON codec for `discUrisJson`.
 */
object MultiDiscGrouper {
    private val DISC_PAREN_REGEX = Regex("""\((?:Disc|Disk|CD)\s*(\d+)(?:\s*of\s*\d+)?\)""", RegexOption.IGNORE_CASE)
    private val DISC_LOOSE_REGEX = Regex("""(?:[\s._-]+)(?:Disc|Disk|CD)\s*(\d+)(?:\s*of\s*\d+)?\b""", RegexOption.IGNORE_CASE)
    private val PAREN_TAG_REGEX = Regex("""\([^)]*\)""")
    private val BRACKET_TAG_REGEX = Regex("""\[[^]]*]""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")

    fun extractDiscNumber(fileName: String): Int? {
        val stem = fileName.substringBeforeLast('.', fileName)
        val paren = DISC_PAREN_REGEX.find(stem)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (paren != null) return paren
        return DISC_LOOSE_REGEX.find(stem)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    fun extractBaseTitle(fileName: String): String {
        val stem = fileName.substringBeforeLast('.', fileName)
        var base = stem
            .replace(DISC_PAREN_REGEX, " ")
            .replace(DISC_LOOSE_REGEX, " ")
            .replace(BRACKET_TAG_REGEX, " ")
            .replace(PAREN_TAG_REGEX, " ")
            .replace('_', ' ')
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
            .trimEnd('-', ' ', '.')
        if (base.isEmpty()) {
            base = RomFilenameParser.cleanDisplayTitle(fileName)
        }
        return base
    }

    private fun normalizeGroupKey(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9]"), "")

    fun group(candidates: List<RawRomCandidate>): List<GroupedRomCandidate> {
        if (candidates.isEmpty()) return emptyList()

        val buckets = LinkedHashMap<String, MutableList<RawRomCandidate>>()
        for (candidate in candidates) {
            val baseKey = normalizeGroupKey(extractBaseTitle(candidate.fileName))
            val bucketKey = "${candidate.folderKey.lowercase()}|$baseKey"
            buckets.getOrPut(bucketKey) { mutableListOf() }.add(candidate)
        }

        val grouped = mutableListOf<GroupedRomCandidate>()
        for ((_, items) in buckets) {
            val m3u = items.firstOrNull { RomFilenameParser.extractExtension(it.fileName) == "m3u" }
            val discTagged = items.mapNotNull { c ->
                val num = extractDiscNumber(c.fileName)
                if (num != null && RomFilenameParser.extractExtension(c.fileName) != "m3u") c to num else null
            }

            if (m3u != null || discTagged.size >= 2) {
                val baseTitle = extractBaseTitle((m3u ?: items.first()).fileName)
                val discEntries = discTagged
                    .sortedBy { it.second }
                    .map { (c, num) ->
                        DiscEntry(
                            label = "Disc $num",
                            uri = c.uriString,
                            discNumber = num
                        )
                    }

                val finalDiscs = buildList {
                    if (m3u != null) {
                        add(
                            DiscEntry(
                                label = "Playlist (.m3u)",
                                uri = m3u.uriString,
                                discNumber = 0
                            )
                        )
                    }
                    addAll(discEntries)
                    if (m3u != null && discEntries.isEmpty()) {
                        items.filter { it.uriString != m3u.uriString }.forEachIndexed { idx, other ->
                            add(
                                DiscEntry(
                                    label = "Disc ${idx + 1}",
                                    uri = other.uriString,
                                    discNumber = idx + 1
                                )
                            )
                        }
                    }
                }

                val primary = m3u
                    ?: discTagged.minByOrNull { it.second }?.first
                    ?: items.first()
                val canonicalKey = "${primary.folderKey}/$baseTitle"
                grouped.add(
                    GroupedRomCandidate(
                        canonicalKey = canonicalKey,
                        displayTitle = baseTitle,
                        primaryUri = primary.uriString,
                        primaryFileName = primary.fileName,
                        discs = if (finalDiscs.size >= 2) finalDiscs else emptyList()
                    )
                )
            } else {
                for (item in items) {
                    grouped.add(
                        GroupedRomCandidate(
                            canonicalKey = item.relativeKey,
                            displayTitle = RomFilenameParser.cleanDisplayTitle(item.fileName),
                            primaryUri = item.uriString,
                            primaryFileName = item.fileName,
                            discs = emptyList()
                        )
                    )
                }
            }
        }
        return grouped
    }

    fun encodeDiscs(discs: List<DiscEntry>): String {
        if (discs.isEmpty()) return "[]"
        val list = discs.map { disc ->
            linkedMapOf<String, Any?>(
                "label" to disc.label,
                "uri" to disc.uri,
                "discNumber" to disc.discNumber
            )
        }
        return SimpleJson.stringify(list, pretty = false)
    }

    @Suppress("UNCHECKED_CAST")
    fun decodeDiscs(json: String): List<DiscEntry> {
        if (json.isBlank() || json == "[]") return emptyList()
        return runCatching {
            val arr = SimpleJson.parse(json) as? List<Any?> ?: return@runCatching emptyList()
            arr.mapNotNull { entry ->
                val obj = entry as? Map<String, Any?> ?: return@mapNotNull null
                val uri = obj.str("uri")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val discNumber = obj.intVal("discNumber") ?: 1
                val label = obj.str("label")?.takeIf { it.isNotBlank() } ?: "Disc $discNumber"
                DiscEntry(label = label, uri = uri, discNumber = discNumber)
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Scans the persisted SAF ROM root folder into Room (`consoles` and `games`),
 * preserving user favorites, play time, last-played timestamps, cached artwork,
 * and Pass 4A metadata (custom titles, hidden state, overrides, notes, RA/guide IDs).
 */
class SafRomScanner(
    private val context: Context,
    private val consoleCatalog: BuiltInConsoleCatalog,
    private val consoleDao: ConsoleDao,
    private val gameDao: GameDao,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val appStorageManager: AppStorageManager,
    private val artworkDiskCache: com.kvn92.androidfrontend.core.cache.ArtworkDiskCache
) {
    private val helperFolderNames = setOf(
        "bios", "saves", "save", "states", "state", "media", "images",
        "videos", "cheats", "screenshots", "system", "downloaded_media", "artwork",
        "manuals", "guides"
    )

    suspend fun scanConfiguredFolder(): Result<RomScanResult> = withContext(Dispatchers.IO) {
        artworkDiskCache.invalidateSafIndex()
        val prefs = preferencesDataSource.preferencesFlow.first()
        val effectiveFolder = appStorageManager.resolveEffectiveRomFolder(prefs.romRootFolderUri)
            ?: return@withContext Result.failure(
                IllegalStateException(
                    "Grant All Files Storage Access in Settings to use /ConsoleFrontEnd/ROMs, or pick a custom ROM folder."
                )
            )

        val existingGames = gameDao.getAllOnce()
        val existingById = existingGames.associateBy { it.id }
        val existingByUri = existingGames.filter { !it.romUri.isNullOrBlank() }
            .associateBy { it.romUri!! }

        val discoveredConsoles = LinkedHashMap<String, ConsoleEntity>()
        val discoveredGames = LinkedHashMap<String, GameEntity>()
        val skippedFolders = mutableListOf<String>()
        var newlyAddedCount = 0

        val scanError: Result<RomScanResult>? = when (effectiveFolder) {
            is ResolvedFolder.SafTree -> {
                val rootUri = runCatching { Uri.parse(effectiveFolder.treeUri) }.getOrElse {
                    return@withContext Result.failure(IllegalArgumentException("Saved ROM folder URI is invalid."))
                }
                val rootDoc = runCatching { DocumentFile.fromTreeUri(context, rootUri) }.getOrNull()
                if (rootDoc == null || !rootDoc.exists() || !rootDoc.canRead()) {
                    return@withContext Result.failure(
                        IllegalStateException("Cannot read the selected ROM folder. Re-select it in Settings.")
                    )
                }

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
                    val rawCandidates = scanConsoleDirectory(
                        consoleDir = dir,
                        supportedExtensions = spec.romExtensions
                    )
                    newlyAddedCount += recordGroupedGames(
                        spec = spec,
                        folderUriString = dir.uri.toString(),
                        rawCandidates = rawCandidates,
                        existingById = existingById,
                        existingByUri = existingByUri,
                        discoveredConsoles = discoveredConsoles,
                        discoveredGames = discoveredGames
                    )
                }
                null
            }

            is ResolvedFolder.DirectDir -> {
                val rootDir = effectiveFolder.dir
                if (!rootDir.exists() || !rootDir.canRead()) {
                    return@withContext Result.failure(
                        IllegalStateException("Cannot read ${rootDir.absolutePath}. Check storage access in Settings.")
                    )
                }

                val childDirectories = rootDir.listFiles()?.filter { it.isDirectory }.orEmpty()
                for (dir in childDirectories) {
                    val dirName = dir.name.trim()
                    if (dirName.isEmpty() || dirName.startsWith(".") || dirName.lowercase() in helperFolderNames) {
                        continue
                    }

                    val spec = consoleCatalog.findByFolderName(dirName)
                    if (spec == null) {
                        skippedFolders.add(dirName)
                        continue
                    }

                    val rawCandidates = scanConsoleFileDirectory(
                        consoleDir = dir,
                        supportedExtensions = spec.romExtensions
                    )
                    newlyAddedCount += recordGroupedGames(
                        spec = spec,
                        folderUriString = StorageUriUtils.fileToUriString(dir),
                        rawCandidates = rawCandidates,
                        existingById = existingById,
                        existingByUri = existingByUri,
                        discoveredConsoles = discoveredConsoles,
                        discoveredGames = discoveredGames
                    )
                }
                null
            }
        }
        if (scanError != null) return@withContext scanError

        val existingConsolesById = consoleDao.getAllOnce().associateBy { it.id }

        // Keep cloud-only RomM entries so local rescans never wipe synced server titles.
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

        // Recompute console game counts across both local and preserved RomM cloud entries.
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

    private fun recordGroupedGames(
        spec: com.kvn92.androidfrontend.data.remote.impl.ConsolePlatformSpec,
        folderUriString: String,
        rawCandidates: List<RawRomCandidate>,
        existingById: Map<String, GameEntity>,
        existingByUri: Map<String, GameEntity>,
        discoveredConsoles: LinkedHashMap<String, ConsoleEntity>,
        discoveredGames: LinkedHashMap<String, GameEntity>
    ): Int {
        val consoleId = spec.info.id
        var newlyAddedCount = 0
        val groupedCandidates = MultiDiscGrouper.group(rawCandidates)

        for (candidate in groupedCandidates) {
            val gameId = RomFilenameParser.stableGameId(consoleId, candidate.canonicalKey)
            val previous = existingById[gameId] ?: existingByUri[candidate.primaryUri]
            if (previous == null) {
                newlyAddedCount++
            }
            val discSuffix = if (candidate.discs.size >= 2) {
                " • ${candidate.discs.count { it.discNumber > 0 }.coerceAtLeast(candidate.discs.size)} discs"
            } else {
                ""
            }
            val esdeSystem = spec.esdeFolderName
            val romStem = EsdeNaming.extractRomStem(candidate.primaryUri, candidate.displayTitle)
            val resolvedBoxArt = previous?.boxArtUrl ?: artworkDiskCache.findExistingEsdeArtwork(
                esdeSystem = esdeSystem,
                mediaTypes = listOf(
                    AppStorageLayout.ESDE_MEDIA_COVERS,
                    AppStorageLayout.ESDE_MEDIA_3DBOXES,
                    AppStorageLayout.ESDE_MEDIA_MIXIMAGES
                ),
                romStem = romStem
            )
            val resolvedHeroArt = previous?.heroArtUrl ?: artworkDiskCache.findExistingEsdeArtwork(
                esdeSystem = esdeSystem,
                mediaTypes = listOf(
                    AppStorageLayout.ESDE_MEDIA_FANART,
                    AppStorageLayout.ESDE_MEDIA_TITLESCREENS
                ),
                romStem = romStem
            )
            val resolvedClearLogo = previous?.clearLogoUrl ?: artworkDiskCache.findExistingEsdeArtwork(
                esdeSystem = esdeSystem,
                mediaTypes = listOf(AppStorageLayout.ESDE_MEDIA_MARQUEES),
                romStem = romStem
            )
            val resolvedScreenshot = previous?.screenshotUrl ?: artworkDiskCache.findExistingEsdeArtwork(
                esdeSystem = esdeSystem,
                mediaTypes = listOf(AppStorageLayout.ESDE_MEDIA_SCREENSHOTS),
                romStem = romStem
            )
            discoveredGames[gameId] = GameEntity(
                id = gameId,
                consoleId = consoleId,
                title = candidate.displayTitle,
                romUri = candidate.primaryUri,
                boxArtUrl = resolvedBoxArt,
                heroArtUrl = resolvedHeroArt,
                description = previous?.description?.takeIf { it.isNotBlank() }
                    ?: "${spec.info.name} ROM • ${candidate.primaryFileName}$discSuffix",
                releaseYear = previous?.releaseYear,
                lastPlayedEpochMs = previous?.lastPlayedEpochMs,
                playTimeMinutes = previous?.playTimeMinutes ?: 0,
                isFavorite = previous?.isFavorite ?: false,
                customTitle = previous?.customTitle,
                isHidden = previous?.isHidden ?: false,
                overrideEmulatorProfileId = previous?.overrideEmulatorProfileId,
                overrideRetroArchCore = previous?.overrideRetroArchCore,
                discUrisJson = MultiDiscGrouper.encodeDiscs(candidate.discs),
                raGameIdOverride = previous?.raGameIdOverride,
                guideUriOverride = previous?.guideUriOverride,
                guideBookmarkPage = previous?.guideBookmarkPage ?: 0,
                notes = previous?.notes.orEmpty(),
                clearLogoUrl = resolvedClearLogo,
                screenshotUrl = resolvedScreenshot,
                videoUriOverride = previous?.videoUriOverride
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
                romFolderUri = folderUriString,
                gameCount = existingConsoleCount
            )
        }
        return newlyAddedCount
    }

    private fun scanConsoleDirectory(
        consoleDir: DocumentFile,
        supportedExtensions: Set<String>
    ): List<RawRomCandidate> {
        val results = mutableListOf<RawRomCandidate>()
        val topChildren = consoleDir.listFiles()
        val topPrefix = consoleDir.name.orEmpty()
        collectMatchingFiles(
            folderKey = topPrefix,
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
                folderKey = "$topPrefix/$subName",
                children = nestedChildren,
                supportedExtensions = supportedExtensions,
                out = results
            )
        }
        return results
    }

    private fun scanConsoleFileDirectory(
        consoleDir: File,
        supportedExtensions: Set<String>
    ): List<RawRomCandidate> {
        val results = mutableListOf<RawRomCandidate>()
        val topChildren = consoleDir.listFiles().orEmpty()
        val topPrefix = consoleDir.name
        collectMatchingJavaFiles(
            folderKey = topPrefix,
            children = topChildren,
            supportedExtensions = supportedExtensions,
            out = results
        )

        for (sub in topChildren) {
            if (!sub.isDirectory) continue
            val subName = sub.name.trim()
            if (subName.isEmpty() || subName.startsWith(".") || subName.lowercase() in helperFolderNames) {
                continue
            }
            val nestedChildren = runCatching { sub.listFiles().orEmpty() }.getOrNull() ?: continue
            collectMatchingJavaFiles(
                folderKey = "$topPrefix/$subName",
                children = nestedChildren,
                supportedExtensions = supportedExtensions,
                out = results
            )
        }
        return results
    }

    private fun collectMatchingJavaFiles(
        folderKey: String,
        children: Array<out File>,
        supportedExtensions: Set<String>,
        out: MutableList<RawRomCandidate>
    ) {
        val filesOnly = children.filter { it.isFile && it.name.isNotBlank() }
        val siblingExtensions = filesOnly.mapTo(HashSet()) {
            RomFilenameParser.extractExtension(it.name)
        }

        for (file in filesOnly) {
            val fileName = file.name
            if (RomFilenameParser.shouldIgnoreFileName(fileName, siblingExtensions)) continue
            val ext = RomFilenameParser.extractExtension(fileName)
            if (ext !in supportedExtensions) continue
            out.add(
                RawRomCandidate(
                    relativeKey = "$folderKey/$fileName",
                    folderKey = folderKey,
                    fileName = fileName,
                    uriString = StorageUriUtils.fileToUriString(file)
                )
            )
        }
    }

    private fun collectMatchingFiles(
        folderKey: String,
        children: Array<DocumentFile>,
        supportedExtensions: Set<String>,
        out: MutableList<RawRomCandidate>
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
            out.add(
                RawRomCandidate(
                    relativeKey = "$folderKey/$fileName",
                    folderKey = folderKey,
                    fileName = fileName,
                    uriString = file.uri.toString()
                )
            )
        }
    }
}
