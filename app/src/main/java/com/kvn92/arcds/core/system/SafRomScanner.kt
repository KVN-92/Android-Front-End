package com.kvn92.arcds.core.system

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.kvn92.arcds.core.json.SimpleJson
import com.kvn92.arcds.core.json.intVal
import com.kvn92.arcds.core.json.str
import com.kvn92.arcds.data.local.LauncherPreferencesDataSource
import com.kvn92.arcds.data.local.dao.ConsoleDao
import com.kvn92.arcds.data.local.dao.GameDao
import com.kvn92.arcds.data.local.dao.deleteByIds
import com.kvn92.arcds.data.local.entity.ConsoleEntity
import com.kvn92.arcds.data.local.entity.GameEntity
import com.kvn92.arcds.data.model.DiscEntry
import com.kvn92.arcds.data.model.GameStorageSource
import com.kvn92.arcds.data.remote.impl.BuiltInConsoleCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

data class RomScanResult(
    val consolesFound: Int,
    val gamesFound: Int,
    val newlyAddedGames: Int,
    val skippedFolders: List<String>,
    val secondaryOfflineCount: Int = 0,
    val secondaryUnmounted: Boolean = false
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
 * Pure Kotlin helper for merging duplicate games across Internal + SD storage
 * and preserving offline SD entries when the card is temporarily removed.
 */
object RomMergeHelper {
    private val NON_ALNUM_REGEX = Regex("[^a-z0-9]")

    fun normalizeMergeKey(consoleId: String, displayTitle: String): String =
        "${consoleId.trim().lowercase()}:${displayTitle.lowercase().replace(NON_ALNUM_REGEX, "")}"

    fun shouldPreserveOfflineSecondaryGame(
        existingStorageSource: String,
        hasConfiguredSecondary: Boolean,
        secondaryWasUnreadable: Boolean
    ): Boolean = hasConfiguredSecondary &&
        secondaryWasUnreadable &&
        existingStorageSource == GameStorageSource.SECONDARY
}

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
        // PICO-8 cartridges use the `.p8.png` compound extension.
        if (trimmed.endsWith(".p8.png", ignoreCase = true)) return false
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
    private val artworkDiskCache: com.kvn92.arcds.core.cache.ArtworkDiskCache
) {
    private val helperFolderNames = setOf(
        "bios", "saves", "save", "states", "state", "media", "images",
        "videos", "cheats", "screenshots", "system", "downloaded_media", "artwork",
        "manuals", "guides", "gamelists"
    )
    private val scanMutex = Mutex()

    suspend fun scanConfiguredFolder(): Result<RomScanResult> = withContext(Dispatchers.IO) {
        scanMutex.withLock {
            artworkDiskCache.invalidateSafIndex()
            val prefs = preferencesDataSource.preferencesFlow.first()
            val roots = appStorageManager.resolveAllScanRoots(
                primaryRomUri = prefs.romRootFolderUri,
                secondaryRomUri = prefs.secondaryRomFolderUri
            )
            if (roots.isEmpty()) {
                return@withLock Result.failure(
                    IllegalStateException(
                        "Grant All Files Storage Access in Settings to use /ArcDS/ROMs, or pick a custom ROM folder."
                    )
                )
            }

            val existingGames = gameDao.getLocalOnlyOnce()
            val existingById = existingGames.associateBy { it.id }
            val existingByUri = existingGames.filter { !it.romUri.isNullOrBlank() }
                .associateBy { it.romUri!! }
            val existingByMergeKey = existingGames.associateBy {
                RomMergeHelper.normalizeMergeKey(it.consoleId, it.title)
            }
            val existingConsolesById = consoleDao.getAllOnce().associateBy { it.id }

            val discoveredConsoles = LinkedHashMap<String, ConsoleEntity>()
            val discoveredGames = LinkedHashMap<String, GameEntity>()
            val seenMergeKeys = HashSet<String>()
            val skippedFolders = LinkedHashSet<String>()
            var newlyAddedCount = 0
            var secondaryUnmounted = false
            var readableRootsCount = 0
            var firstPrimaryError: String? = null

            for (root in roots) {
                when (val folder = root.folder) {
                    is ResolvedFolder.SafTree -> {
                        val rootUri = runCatching { Uri.parse(folder.treeUri) }.getOrNull()
                        val rootDoc = rootUri?.let { runCatching { DocumentFile.fromTreeUri(context, it) }.getOrNull() }
                        if (rootDoc == null || !rootDoc.exists() || !rootDoc.canRead()) {
                            if (root.source == GameStorageSource.SECONDARY) {
                                secondaryUnmounted = true
                            } else if (firstPrimaryError == null) {
                                firstPrimaryError = "Cannot read the selected ROM folder. Re-select it in Settings."
                            }
                            continue
                        }
                        readableRootsCount++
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

                            val gamelistLookup = loadSafGamelistLookup(rootDoc, dir, spec.esdeFolderName)
                            val rawCandidates = scanConsoleDirectory(
                                consoleDir = dir,
                                supportedExtensions = spec.romExtensions
                            )
                            newlyAddedCount += recordGroupedGames(
                                spec = spec,
                                storageSource = root.source,
                                folderUriString = dir.uri.toString(),
                                rawCandidates = rawCandidates,
                                siblingMediaRoots = root.directSiblingMediaDirs,
                                gamelistLookup = gamelistLookup,
                                gamelistBaseDirs = emptyList(),
                                existingById = existingById,
                                existingByUri = existingByUri,
                                existingByMergeKey = existingByMergeKey,
                                seenMergeKeys = seenMergeKeys,
                                discoveredConsoles = discoveredConsoles,
                                discoveredGames = discoveredGames
                            )
                        }
                    }

                    is ResolvedFolder.DirectDir -> {
                        val rootDir = folder.dir
                        if (!rootDir.exists() || !rootDir.canRead()) {
                            if (root.source == GameStorageSource.SECONDARY) {
                                secondaryUnmounted = true
                            } else if (firstPrimaryError == null) {
                                firstPrimaryError = "Cannot read ${rootDir.absolutePath}. Check storage access in Settings."
                            }
                            continue
                        }
                        readableRootsCount++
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

                            val gamelistLookup = loadDirectGamelistLookup(rootDir, dir, spec.esdeFolderName)
                            val gamelistBaseDirs = buildList {
                                add(dir)
                                add(rootDir)
                                rootDir.parentFile?.let { add(it) }
                                rootDir.parentFile?.let { File(it, "ES-DE") }?.takeIf { it.isDirectory }?.let { add(it) }
                            }
                            val rawCandidates = scanConsoleFileDirectory(
                                consoleDir = dir,
                                supportedExtensions = spec.romExtensions
                            )
                            newlyAddedCount += recordGroupedGames(
                                spec = spec,
                                storageSource = root.source,
                                folderUriString = StorageUriUtils.fileToUriString(dir),
                                rawCandidates = rawCandidates,
                                siblingMediaRoots = root.directSiblingMediaDirs,
                                gamelistLookup = gamelistLookup,
                                gamelistBaseDirs = gamelistBaseDirs,
                                existingById = existingById,
                                existingByUri = existingByUri,
                                existingByMergeKey = existingByMergeKey,
                                seenMergeKeys = seenMergeKeys,
                                discoveredConsoles = discoveredConsoles,
                                discoveredGames = discoveredGames
                            )
                        }
                    }
                }
            }

            if (readableRootsCount == 0 && !secondaryUnmounted && firstPrimaryError != null) {
                return@withLock Result.failure(IllegalStateException(firstPrimaryError))
            }

            // Preserve SD-card games marked offline when the secondary SD card is unplugged.
            var secondaryOfflineCount = 0
            val hasConfiguredSecondary = !prefs.secondaryRomFolderUri.isNullOrBlank()
            if (secondaryUnmounted && hasConfiguredSecondary) {
                for (existing in existingGames) {
                    if (existing.romUri?.startsWith("romm://") == true) continue
                    val mergeKey = RomMergeHelper.normalizeMergeKey(existing.consoleId, existing.title)
                    if (mergeKey in seenMergeKeys || existing.id in discoveredGames) continue
                    if (RomMergeHelper.shouldPreserveOfflineSecondaryGame(
                            existingStorageSource = existing.storageSource,
                            hasConfiguredSecondary = true,
                            secondaryWasUnreadable = true
                        )
                    ) {
                        seenMergeKeys.add(mergeKey)
                        discoveredGames[existing.id] = existing.copy(isStorageOffline = true)
                        secondaryOfflineCount++
                        if (existing.consoleId !in discoveredConsoles) {
                            existingConsolesById[existing.consoleId]?.let { existingConsole ->
                                discoveredConsoles[existing.consoleId] = existingConsole
                            }
                        }
                    }
                }
            }

            // Preserve existing custom unmapped `romm_*` consoles (with gameCount = 0)
            // without reading, cloning, or re-upserting any cloud ROM rows.
            for (existingConsole in existingConsolesById.values) {
                if (existingConsole.id.startsWith("romm_") && existingConsole.id !in discoveredConsoles) {
                    discoveredConsoles[existingConsole.id] = existingConsole.copy(gameCount = 0)
                }
            }

            // Recompute console game counts strictly from local device / SD card games.
            val localCountsByConsole = discoveredGames.values
                .filter {
                    it.romUri?.startsWith("romm://") != true &&
                        it.storageSource != GameStorageSource.CLOUD
                }
                .groupingBy { it.consoleId }
                .eachCount()
            val updatedConsoles = discoveredConsoles.mapValues { (id, console) ->
                console.copy(gameCount = localCountsByConsole[id] ?: 0)
            }

            val changedOrNewGames = discoveredGames.values.filter { existingById[it.id] != it }
            val staleLocalGameIds = existingById.keys.filter { it !in discoveredGames }
            if (changedOrNewGames.isNotEmpty()) {
                gameDao.upsertAll(changedOrNewGames)
            }
            if (staleLocalGameIds.isNotEmpty()) {
                gameDao.deleteByIds(staleLocalGameIds)
            }

            val changedOrNewConsoles = updatedConsoles.values.filter { existingConsolesById[it.id] != it }
            val staleConsoleIds = existingConsolesById.keys.filter { it !in updatedConsoles }
            if (changedOrNewConsoles.isNotEmpty()) {
                consoleDao.upsertAll(changedOrNewConsoles)
            }
            if (staleConsoleIds.isNotEmpty()) {
                consoleDao.deleteByIds(staleConsoleIds)
            }

            preferencesDataSource.setLastRomScanEpochMs(System.currentTimeMillis())

            Result.success(
                RomScanResult(
                    consolesFound = updatedConsoles.size,
                    gamesFound = discoveredGames.size,
                    newlyAddedGames = newlyAddedCount,
                    skippedFolders = skippedFolders.toList(),
                    secondaryOfflineCount = secondaryOfflineCount,
                    secondaryUnmounted = secondaryUnmounted
                )
            )
        }
    }

    private fun recordGroupedGames(
        spec: com.kvn92.arcds.data.remote.impl.ConsolePlatformSpec,
        storageSource: String,
        folderUriString: String,
        rawCandidates: List<RawRomCandidate>,
        siblingMediaRoots: List<File>,
        gamelistLookup: Map<String, EsdeGamelistEntry>,
        gamelistBaseDirs: List<File>,
        existingById: Map<String, GameEntity>,
        existingByUri: Map<String, GameEntity>,
        existingByMergeKey: Map<String, GameEntity>,
        seenMergeKeys: HashSet<String>,
        discoveredConsoles: LinkedHashMap<String, ConsoleEntity>,
        discoveredGames: LinkedHashMap<String, GameEntity>
    ): Int {
        val consoleId = spec.info.id
        var newlyAddedCount = 0
        val groupedCandidates = MultiDiscGrouper.group(rawCandidates)

        for (candidate in groupedCandidates) {
            val esdeSystem = spec.esdeFolderName
            val romStem = EsdeNaming.extractRomStem(candidate.primaryUri, candidate.displayTitle)
            val gamelistEntry = EsdeGamelistParser.findMatch(
                lookup = gamelistLookup,
                fileName = candidate.primaryFileName,
                romStem = romStem
            )
            val displayTitle = gamelistEntry?.name?.takeIf { it.isNotBlank() } ?: candidate.displayTitle
            val mergeKey = RomMergeHelper.normalizeMergeKey(consoleId, displayTitle)
            val fallbackMergeKey = RomMergeHelper.normalizeMergeKey(consoleId, candidate.displayTitle)

            // Internal storage wins on duplicate copies; skip secondary duplicate cleanly.
            if (mergeKey in seenMergeKeys || fallbackMergeKey in seenMergeKeys) {
                continue
            }
            seenMergeKeys.add(mergeKey)
            seenMergeKeys.add(fallbackMergeKey)

            val gameId = RomFilenameParser.stableGameId(consoleId, candidate.canonicalKey)
            val previous = existingById[gameId]
                ?: existingByUri[candidate.primaryUri]
                ?: existingByMergeKey[mergeKey]
                ?: existingByMergeKey[fallbackMergeKey]
            val finalGameId = previous?.id?.takeIf { it !in discoveredGames } ?: gameId
            if (previous == null) {
                newlyAddedCount++
            }
            val discSuffix = if (candidate.discs.size >= 2) {
                " • ${candidate.discs.count { it.discNumber > 0 }.coerceAtLeast(candidate.discs.size)} discs"
            } else {
                ""
            }

            val resolvedBoxArt = previous?.boxArtUrl
                ?: resolveGamelistMediaUri(gamelistBaseDirs, gamelistEntry?.imagePath)
                ?: artworkDiskCache.findExistingEsdeArtwork(
                    esdeSystem = esdeSystem,
                    mediaTypes = listOf(
                        AppStorageLayout.ESDE_MEDIA_COVERS,
                        AppStorageLayout.ESDE_MEDIA_MIXIMAGES,
                        AppStorageLayout.ESDE_MEDIA_3DBOXES
                    ),
                    romStem = romStem,
                    extraMediaRoots = siblingMediaRoots
                )
            val resolvedBox3dArt = previous?.box3dArtUrl
                ?: artworkDiskCache.findExistingEsdeArtwork(
                    esdeSystem = esdeSystem,
                    mediaTypes = listOf(AppStorageLayout.ESDE_MEDIA_3DBOXES),
                    romStem = romStem,
                    extraMediaRoots = siblingMediaRoots
                )
            val resolvedSpineArt = previous?.spineArtUrl
                ?: artworkDiskCache.findExistingEsdeArtwork(
                    esdeSystem = esdeSystem,
                    mediaTypes = listOf(AppStorageLayout.ESDE_MEDIA_SPINES),
                    romStem = romStem,
                    extraMediaRoots = siblingMediaRoots
                )
            val resolvedBoxBackArt = previous?.boxBackArtUrl
                ?: artworkDiskCache.findExistingEsdeArtwork(
                    esdeSystem = esdeSystem,
                    mediaTypes = listOf(AppStorageLayout.ESDE_MEDIA_BACKCOVERS),
                    romStem = romStem,
                    extraMediaRoots = siblingMediaRoots
                )
            val resolvedCartDiscArt = previous?.cartDiscArtUrl
                ?: artworkDiskCache.findExistingEsdeArtwork(
                    esdeSystem = esdeSystem,
                    mediaTypes = listOf(AppStorageLayout.ESDE_MEDIA_PHYSICALMEDIA),
                    romStem = romStem,
                    extraMediaRoots = siblingMediaRoots
                )
            val resolvedTitleScreen = previous?.titleScreenUrl
                ?: artworkDiskCache.findExistingEsdeArtwork(
                    esdeSystem = esdeSystem,
                    mediaTypes = listOf(AppStorageLayout.ESDE_MEDIA_TITLESCREENS),
                    romStem = romStem,
                    extraMediaRoots = siblingMediaRoots
                )
            val resolvedHeroArt = previous?.heroArtUrl
                ?: resolveGamelistMediaUri(gamelistBaseDirs, gamelistEntry?.fanartPath)
                ?: artworkDiskCache.findExistingEsdeArtwork(
                    esdeSystem = esdeSystem,
                    mediaTypes = listOf(
                        AppStorageLayout.ESDE_MEDIA_FANART,
                        AppStorageLayout.ESDE_MEDIA_TITLESCREENS
                    ),
                    romStem = romStem,
                    extraMediaRoots = siblingMediaRoots
                )
            val resolvedClearLogo = previous?.clearLogoUrl
                ?: resolveGamelistMediaUri(gamelistBaseDirs, gamelistEntry?.marqueePath)
                ?: artworkDiskCache.findExistingEsdeArtwork(
                    esdeSystem = esdeSystem,
                    mediaTypes = listOf(AppStorageLayout.ESDE_MEDIA_MARQUEES),
                    romStem = romStem,
                    extraMediaRoots = siblingMediaRoots
                )
            val resolvedScreenshot = previous?.screenshotUrl
                ?: artworkDiskCache.findExistingEsdeArtwork(
                    esdeSystem = esdeSystem,
                    mediaTypes = listOf(AppStorageLayout.ESDE_MEDIA_SCREENSHOTS),
                    romStem = romStem,
                    extraMediaRoots = siblingMediaRoots
                )
            val resolvedGuideOverride = previous?.guideUriOverride
                ?: resolveGamelistMediaUri(gamelistBaseDirs, gamelistEntry?.manualPath)
            val resolvedVideoOverride = previous?.videoUriOverride
                ?: resolveGamelistMediaUri(gamelistBaseDirs, gamelistEntry?.videoPath)
                ?: artworkDiskCache.findExistingEsdeVideo(
                    esdeSystem = esdeSystem,
                    romStem = romStem,
                    extraMediaRoots = siblingMediaRoots
                )
            val resolvedDescription = when {
                !EsdeGamelistParser.isFallbackAutoDescription(previous?.description) -> previous!!.description
                !gamelistEntry?.description.isNullOrBlank() -> gamelistEntry!!.description!!
                else -> "${spec.info.name} ROM • ${candidate.primaryFileName}$discSuffix"
            }

            discoveredGames[finalGameId] = GameEntity(
                id = finalGameId,
                consoleId = consoleId,
                title = displayTitle,
                romUri = candidate.primaryUri,
                boxArtUrl = resolvedBoxArt,
                heroArtUrl = resolvedHeroArt,
                description = resolvedDescription,
                releaseYear = previous?.releaseYear ?: gamelistEntry?.releaseYear,
                lastPlayedEpochMs = previous?.lastPlayedEpochMs,
                playTimeMinutes = previous?.playTimeMinutes ?: 0,
                isFavorite = previous?.isFavorite ?: false,
                customTitle = previous?.customTitle,
                isHidden = previous?.isHidden ?: false,
                overrideEmulatorProfileId = previous?.overrideEmulatorProfileId,
                overrideRetroArchCore = previous?.overrideRetroArchCore,
                discUrisJson = MultiDiscGrouper.encodeDiscs(candidate.discs),
                raGameIdOverride = previous?.raGameIdOverride,
                guideUriOverride = resolvedGuideOverride,
                guideBookmarkPage = previous?.guideBookmarkPage ?: 0,
                notes = previous?.notes.orEmpty(),
                clearLogoUrl = resolvedClearLogo,
                screenshotUrl = resolvedScreenshot,
                box3dArtUrl = resolvedBox3dArt,
                spineArtUrl = resolvedSpineArt,
                boxBackArtUrl = resolvedBoxBackArt,
                boxFullArtUrl = previous?.boxFullArtUrl,
                cartDiscArtUrl = resolvedCartDiscArt,
                titleScreenUrl = resolvedTitleScreen,
                bannerArtUrl = previous?.bannerArtUrl,
                launchboxDbId = previous?.launchboxDbId,
                videoUriOverride = resolvedVideoOverride,
                videoPreviewUrl = previous?.videoPreviewUrl,
                storageSource = storageSource,
                isStorageOffline = false,
                romMd5Hash = if (previous?.romUri == candidate.primaryUri) previous.romMd5Hash else null,
                developer = previous?.developer ?: gamelistEntry?.developer,
                publisher = previous?.publisher ?: gamelistEntry?.publisher,
                genre = previous?.genre ?: gamelistEntry?.genre,
                players = previous?.players ?: gamelistEntry?.players,
                rating = previous?.rating ?: gamelistEntry?.rating,
                metacriticScore = previous?.metacriticScore,
                playStatus = previous?.playStatus ?: com.kvn92.arcds.data.model.GamePlayStatus.NONE.name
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
                logoUrl = spec.info.logoUrl ?: existingConsole?.logoUrl?.takeUnless {
                    LibraryQueryEngine.isRemoteHttpUrl(it)
                },
                romFolderUri = existingConsole?.romFolderUri ?: folderUriString,
                gameCount = existingConsoleCount
            )
        }
        return newlyAddedCount
    }

    private fun loadDirectGamelistLookup(
        rootDir: File,
        consoleDir: File,
        esdeSystem: String
    ): Map<String, EsdeGamelistEntry> {
        val parent = rootDir.parentFile
        val candidates = listOfNotNull(
            File(consoleDir, "gamelist.xml"),
            parent?.let { File(File(File(it, "gamelists"), esdeSystem), "gamelist.xml") },
            parent?.let { File(File(File(File(it, "ES-DE"), "gamelists"), esdeSystem), "gamelist.xml") },
            File(File(File(rootDir, "gamelists"), esdeSystem), "gamelist.xml")
        )
        val xmlFile = candidates.firstOrNull { it.isFile && it.canRead() && it.length() in 1L..MAX_GAMELIST_BYTES }
            ?: return emptyMap()
        val xmlText = runCatching { xmlFile.readText(Charsets.UTF_8) }.getOrNull() ?: return emptyMap()
        return EsdeGamelistParser.buildLookupMap(EsdeGamelistParser.parse(xmlText))
    }

    private fun loadSafGamelistLookup(
        rootDoc: DocumentFile,
        consoleDir: DocumentFile,
        esdeSystem: String
    ): Map<String, EsdeGamelistEntry> {
        val xmlDoc = runCatching {
            consoleDir.findFile("gamelist.xml")?.takeIf { it.isFile }
                ?: rootDoc.findFile("gamelists")
                    ?.takeIf { it.isDirectory }
                    ?.findFile(esdeSystem)
                    ?.takeIf { it.isDirectory }
                    ?.findFile("gamelist.xml")
                    ?.takeIf { it.isFile }
        }.getOrNull() ?: return emptyMap()
        if (xmlDoc.length() > MAX_GAMELIST_BYTES) return emptyMap()
        val xmlText = runCatching {
            context.contentResolver.openInputStream(xmlDoc.uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
        }.getOrNull() ?: return emptyMap()
        return EsdeGamelistParser.buildLookupMap(EsdeGamelistParser.parse(xmlText))
    }

    private fun resolveGamelistMediaUri(
        baseDirs: List<File>,
        rawPath: String?
    ): String? {
        if (rawPath.isNullOrBlank() || baseDirs.isEmpty()) return null
        val cleaned = rawPath.trim().replace('\\', '/')
        val candidateFile = if (cleaned.startsWith("/")) {
            File(cleaned).takeIf { it.isFile && it.canRead() }
        } else {
            val rel = cleaned.removePrefix("./")
            baseDirs.firstNotNullOfOrNull { base ->
                val resolved = runCatching { File(base, rel).canonicalFile }.getOrNull()
                resolved?.takeIf { it.isFile && it.canRead() }
            }
        }
        return candidateFile?.let { StorageUriUtils.fileToUriString(it) }
    }

    companion object {
        private const val MAX_GAMELIST_BYTES = 8L * 1024L * 1024L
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
