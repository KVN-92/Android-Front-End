package com.kvn92.androidfrontend.data.remote.impl

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.kvn92.androidfrontend.core.cache.ArtworkDiskCache
import com.kvn92.androidfrontend.core.system.AppStorageLayout
import com.kvn92.androidfrontend.core.system.EsdeNaming
import com.kvn92.androidfrontend.core.system.StorageUriUtils
import com.kvn92.androidfrontend.core.json.SimpleJson
import com.kvn92.androidfrontend.core.json.arr
import com.kvn92.androidfrontend.core.json.boolVal
import com.kvn92.androidfrontend.core.json.intVal
import com.kvn92.androidfrontend.core.json.longVal
import com.kvn92.androidfrontend.core.json.obj
import com.kvn92.androidfrontend.core.json.str
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.ConsoleDao
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.entity.ConsoleEntity
import com.kvn92.androidfrontend.data.local.entity.GameEntity
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.remote.RommClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLDecoder
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

data class RommPlatformRecord(
    val remoteId: String,
    val slug: String,
    val fsSlug: String,
    val consoleInfo: ConsoleInfo
)

data class RommRomRecord(
    val romId: String,
    val fileName: String,
    val multi: Boolean,
    val gameItem: GameItem
)

data class RommRomsPage(
    val items: List<RommRomRecord>,
    val total: Int?
)

data class RommSyncSummary(
    val platformsSynced: Int,
    val romsSynced: Int,
    val coversCached: Int
)

sealed interface RommDownloadState {
    data object Idle : RommDownloadState
    data class Downloading(val title: String, val progressFraction: Float) : RommDownloadState
    data class Error(val message: String) : RommDownloadState
}

/**
 * Pure Kotlin parser & URL helper for RomM REST API v3/v4/v5 responses
 * (zero Android imports for JVM unit testing).
 */
object RommJsonParser {
    private const val CLOUD_SCHEME_PREFIX = "romm://"

    fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun resolveAssetUrl(baseUrl: String, pathOrUrl: String?): String? {
        val value = pathOrUrl?.trim().orEmpty()
        if (value.isEmpty()) return null
        if (value.startsWith("http://", ignoreCase = true) ||
            value.startsWith("https://", ignoreCase = true)
        ) {
            return value
        }
        val base = normalizeBaseUrl(baseUrl)
        if (base.isEmpty()) return null
        return if (value.startsWith("/")) "$base$value" else "$base/$value"
    }

    fun buildCloudRomUri(romId: String, fileName: String): String {
        val encoded = LibretroThumbnailUrlBuilder.encodePathSegment(fileName)
        return "$CLOUD_SCHEME_PREFIX$romId/$encoded"
    }

    fun parseCloudRomUri(uri: String?): Pair<String, String>? {
        if (uri.isNullOrBlank() || !uri.startsWith(CLOUD_SCHEME_PREFIX)) return null
        val rest = uri.removePrefix(CLOUD_SCHEME_PREFIX)
        val slash = rest.indexOf('/')
        if (slash <= 0) return null
        val romId = rest.substring(0, slash).trim()
        val encodedName = rest.substring(slash + 1)
        if (romId.isEmpty() || encodedName.isEmpty()) return null
        val decodedName = runCatching {
            URLDecoder.decode(encodedName, "UTF-8")
        }.getOrDefault(encodedName)
        return romId to decodedName
    }

    fun normalizeTitleKey(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9]"), "")

    @Suppress("UNCHECKED_CAST")
    fun parsePlatforms(
        jsonText: String,
        baseUrl: String,
        catalog: BuiltInConsoleCatalog
    ): List<RommPlatformRecord> {
        val root = SimpleJson.parse(jsonText)
        val rawItems = when (root) {
            is List<*> -> root
            is Map<*, *> -> (root as Map<String, Any?>).arr("items").orEmpty()
            else -> emptyList()
        }

        return rawItems.mapNotNull { entry ->
            val obj = entry as? Map<String, Any?> ?: return@mapNotNull null
            val remoteId = obj["id"]?.toString()?.trim().orEmpty()
            if (remoteId.isEmpty()) return@mapNotNull null

            val slug = obj.str("slug")?.trim().orEmpty()
            val fsSlug = obj.str("fs_slug")?.trim().orEmpty().ifEmpty { slug }
            val rawName = obj.str("display_name")?.takeIf { it.isNotBlank() }
                ?: obj.str("name")?.takeIf { it.isNotBlank() }
                ?: slug.uppercase()
            val romCount = obj.intVal("rom_count") ?: 0
            val logoUrl = resolveAssetUrl(
                baseUrl,
                obj.str("url_logo") ?: obj.str("logo_path")
            )

            val matchedSpec = catalog.findByFolderName(fsSlug)
                ?: catalog.findByFolderName(slug)
                ?: catalog.findByFolderName(rawName)

            val consoleInfo = if (matchedSpec != null) {
                matchedSpec.info.copy(
                    logoUrl = logoUrl ?: matchedSpec.info.logoUrl,
                    gameCount = romCount
                )
            } else {
                val safeSlug = slug.ifEmpty { fsSlug }.ifEmpty { remoteId }
                    .lowercase().replace(Regex("[^a-z0-9_-]"), "_")
                ConsoleInfo(
                    id = "romm_$safeSlug",
                    name = rawName,
                    shortName = rawName.take(4).uppercase(),
                    releaseYear = 0,
                    manufacturer = "RomM Library",
                    bio = "Platform synced from your RomM server.",
                    logoUrl = logoUrl,
                    gameCount = romCount
                )
            }

            RommPlatformRecord(
                remoteId = remoteId,
                slug = slug.ifEmpty { consoleInfo.id },
                fsSlug = fsSlug.ifEmpty { consoleInfo.id },
                consoleInfo = consoleInfo
            )
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun parseRoms(
        jsonText: String,
        baseUrl: String,
        canonicalConsoleId: String
    ): RommRomsPage {
        val root = SimpleJson.parse(jsonText)
        val total: Int?
        val rawItems: List<Any?>
        when (root) {
            is Map<*, *> -> {
                val map = root as Map<String, Any?>
                rawItems = map.arr("items").orEmpty()
                total = map.intVal("total")
            }
            is List<*> -> {
                rawItems = root
                total = root.size
            }
            else -> {
                rawItems = emptyList()
                total = 0
            }
        }

        val parsed = rawItems.mapNotNull { entry ->
            val obj = entry as? Map<String, Any?> ?: return@mapNotNull null
            parseSingleRomMap(obj, baseUrl, canonicalConsoleId)
        }
        return RommRomsPage(items = parsed, total = total)
    }

    @Suppress("UNCHECKED_CAST")
    fun parseSingleRomMap(
        obj: Map<String, Any?>,
        baseUrl: String,
        canonicalConsoleId: String
    ): RommRomRecord? {
        val romId = obj["id"]?.toString()?.trim().orEmpty()
        if (romId.isEmpty()) return null

        val fileName = obj.str("fs_name")?.trim().orEmpty()
            .ifEmpty { obj.str("file_name")?.trim().orEmpty() }
            .ifEmpty { "rom_$romId.bin" }

        val title = obj.str("name")?.trim().takeUnless { it.isNullOrEmpty() }
            ?: obj.str("fs_name_no_ext")?.trim().takeUnless { it.isNullOrEmpty() }
            ?: fileName.substringBeforeLast('.')

        val summary = obj.str("summary")?.trim().orEmpty()
        val coverPath = obj.str("url_cover")
            ?: obj.str("path_cover_large")
            ?: obj.str("path_cover_small")
        val coverUrl = resolveAssetUrl(baseUrl, coverPath)

        val metadatum = obj.obj("metadatum")
        val rawReleaseEpoch = metadatum?.longVal("first_release_date")
            ?: obj.longVal("first_release_date")
        val releaseYear = rawReleaseEpoch?.let { epoch ->
            val epochSeconds = if (abs(epoch) > 10_000_000_000L) epoch / 1000L else epoch
            runCatching {
                Instant.ofEpochSecond(epochSeconds).atZone(ZoneOffset.UTC).year
            }.getOrNull()?.takeIf { it in 1950..2100 }
        }

        val multi = obj.boolVal("multi") ?: false
        val gameItem = GameItem(
            id = "romm_$romId",
            consoleId = canonicalConsoleId,
            title = title,
            romUri = buildCloudRomUri(romId, fileName),
            boxArtUrl = coverUrl,
            description = summary.ifBlank { "Hosted on RomM • $fileName" },
            releaseYear = releaseYear
        )
        return RommRomRecord(
            romId = romId,
            fileName = fileName,
            multi = multi,
            gameItem = gameItem
        )
    }
}

/**
 * Read-only RomM REST client authenticating with a long-lived Client API Token
 * (`Authorization: Bearer rmm_...`). Supports library sync, offline cover caching,
 * and on-demand ROM downloads into the user's SAF ROM folder.
 */
class HttpRommClient(
    private val context: Context,
    private val httpClient: OkHttpClient,
    private val diskCache: ArtworkDiskCache,
    private val consoleCatalog: BuiltInConsoleCatalog,
    private val preferencesDataSource: LauncherPreferencesDataSource
) : RommClient {

    @Volatile
    private var baseUrl: String = ""

    @Volatile
    private var apiToken: String = ""

    @Volatile
    private var lastPlatformMap: Map<String, RommPlatformRecord> = emptyMap()

    private val _downloadState = MutableStateFlow<RommDownloadState>(RommDownloadState.Idle)
    val downloadState: StateFlow<RommDownloadState> = _downloadState.asStateFlow()

    override suspend fun configure(baseUrl: String, readOnlyApiToken: String) {
        this.baseUrl = RommJsonParser.normalizeBaseUrl(baseUrl)
        this.apiToken = readOnlyApiToken.trim()
    }

    override suspend fun ping(): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val url = requireBaseUrl()
            val request = authedRequest("$url/api/platforms").get().build()
            httpClient.newCall(request).execute().use { response ->
                when (response.code) {
                    in 200..299 -> true
                    401 -> error("Invalid or expired RomM API token.")
                    403 -> error("RomM token lacks read permissions.")
                    else -> error("RomM server returned HTTP ${response.code}.")
                }
            }
        }
    }

    override suspend fun fetchPlatforms(): Result<List<ConsoleInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            val records = fetchPlatformRecords()
            lastPlatformMap = records.associateBy { it.remoteId }
            records.map { it.consoleInfo }
        }
    }

    override suspend fun fetchRomsForPlatform(platformId: String): Result<List<GameItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val canonicalId = lastPlatformMap[platformId]?.consoleInfo?.id
                    ?: fetchPlatformRecords().also { records ->
                        lastPlatformMap = records.associateBy { it.remoteId }
                    }.firstOrNull { it.remoteId == platformId }?.consoleInfo?.id
                    ?: "romm_$platformId"

                fetchAllRomRecordsForPlatform(platformId, canonicalId).map { it.gameItem }
            }
        }

    override suspend fun downloadRom(romId: String, targetFolderUri: String): Result<String> =
        withContext(Dispatchers.IO) {
            _downloadState.value = RommDownloadState.Downloading("Preparing download...", 0f)
            runCatching {
                val url = requireBaseUrl()
                val detail = fetchRomDetail(romId)
                val fileName = detail.fileName
                val title = detail.title
                val folderSlug = consoleCatalog.esdeFolderForConsoleId(detail.consoleId)

                val encodedName = LibretroThumbnailUrlBuilder.encodePathSegment(fileName)
                val downloadUrl = "$url/api/roms/$romId/content/$encodedName"
                val request = authedRequest(downloadUrl).get().build()

                if (StorageUriUtils.isFileUri(targetFolderUri)) {
                    val rootDir = StorageUriUtils.fileFromUriString(targetFolderUri)
                        ?: error("Default ROM folder path is invalid.")
                    if (!rootDir.exists() && !rootDir.mkdirs()) {
                        error("Could not create ${rootDir.absolutePath}. Check storage access in Settings.")
                    }
                    if (!rootDir.canWrite()) {
                        error("No write permission for ${rootDir.absolutePath}. Check storage access in Settings.")
                    }
                    val systemDir = File(rootDir, folderSlug).apply { mkdirs() }
                    val targetFile = File(systemDir, fileName)
                    val partFile = File(systemDir, "$fileName.part")
                    if (partFile.exists()) partFile.delete()

                    httpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            when (response.code) {
                                401 -> error("Invalid or expired RomM API token.")
                                403 -> error("RomM token lacks permission to download ROMs.")
                                else -> error("RomM download failed (HTTP ${response.code}).")
                            }
                        }
                        val body = response.body ?: error("RomM returned an empty ROM file.")
                        val totalBytes = body.contentLength()
                        try {
                            FileOutputStream(partFile).use { output ->
                                body.byteStream().use { input ->
                                    val buffer = ByteArray(32 * 1024)
                                    var copied = 0L
                                    var lastPct = -1
                                    while (true) {
                                        val read = input.read(buffer)
                                        if (read <= 0) break
                                        output.write(buffer, 0, read)
                                        copied += read
                                        if (totalBytes > 0L) {
                                            val pct = ((copied * 100L) / totalBytes).toInt()
                                            if (pct != lastPct) {
                                                lastPct = pct
                                                _downloadState.value = RommDownloadState.Downloading(
                                                    title = title,
                                                    progressFraction = (copied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                                )
                                            }
                                        }
                                    }
                                    output.flush()
                                }
                            }
                            if (targetFile.exists()) targetFile.delete()
                            if (!partFile.renameTo(targetFile)) {
                                partFile.copyTo(targetFile, overwrite = true)
                                partFile.delete()
                            }
                        } catch (t: Throwable) {
                            runCatching { partFile.delete() }
                            throw t
                        }
                    }

                    _downloadState.value = RommDownloadState.Idle
                    return@runCatching StorageUriUtils.fileToUriString(targetFile)
                }

                val rootUri = Uri.parse(targetFolderUri)
                val rootDoc = DocumentFile.fromTreeUri(context, rootUri)
                    ?: error("Selected ROM folder could not be opened. Re-select it in Settings.")
                if (!rootDoc.canWrite()) {
                    error("No write permission for the ROM folder. Re-select it in Settings.")
                }

                val systemDir = rootDoc.findFile(folderSlug)?.takeIf { it.isDirectory }
                    ?: rootDoc.createDirectory(folderSlug)
                    ?: error("Could not create the '$folderSlug' subfolder in your ROM directory.")

                systemDir.findFile(fileName)?.takeIf { it.isFile }?.delete()
                val targetDoc = systemDir.createFile("application/octet-stream", fileName)
                    ?: error("Could not create '$fileName' inside '$folderSlug'.")

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        targetDoc.delete()
                        when (response.code) {
                            401 -> error("Invalid or expired RomM API token.")
                            403 -> error("RomM token lacks permission to download ROMs.")
                            else -> error("RomM download failed (HTTP ${response.code}).")
                        }
                    }
                    val body = response.body ?: run {
                        targetDoc.delete()
                        error("RomM returned an empty ROM file.")
                    }
                    val totalBytes = body.contentLength()
                    context.contentResolver.openOutputStream(targetDoc.uri)?.use { output ->
                        body.byteStream().use { input ->
                            val buffer = ByteArray(32 * 1024)
                            var copied = 0L
                            var lastPct = -1
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                copied += read
                                if (totalBytes > 0L) {
                                    val pct = ((copied * 100L) / totalBytes).toInt()
                                    if (pct != lastPct) {
                                        lastPct = pct
                                        _downloadState.value = RommDownloadState.Downloading(
                                            title = title,
                                            progressFraction = (copied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                        )
                                    }
                                }
                            }
                            output.flush()
                        }
                    } ?: run {
                        targetDoc.delete()
                        error("Could not write to '$fileName' in your ROM folder.")
                    }
                }

                _downloadState.value = RommDownloadState.Idle
                targetDoc.uri.toString()
            }.onFailure { err ->
                _downloadState.value = RommDownloadState.Error(
                    err.message ?: "RomM download failed."
                )
            }
        }

    override suspend fun syncArtwork(romId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val detail = fetchRomDetail(romId)
            val coverUrl = detail.coverUrl ?: return@runCatching
            val esdeSystem = consoleCatalog.esdeFolderForConsoleId(detail.consoleId)
            val romStem = EsdeNaming.extractRomStem(detail.fileName, detail.title)
            cacheAuthenticatedCover(
                coverUrl,
                EsdeNaming.mediaCacheKey(AppStorageLayout.ESDE_MEDIA_COVERS, esdeSystem, romStem)
            )
            Unit
        }
    }

    /**
     * Pulls all RomM platforms, ROMs, and offline cover images into Room while strictly
     * preserving local SAF `content://` paths, favorites, play time, and last-played timestamps.
     */
    suspend fun syncLibraryToRoom(
        consoleDao: ConsoleDao,
        gameDao: GameDao,
        onProgress: (String) -> Unit = {}
    ): Result<RommSyncSummary> = withContext(Dispatchers.IO) {
        runCatching {
            onProgress("Connecting to RomM...")
            val platforms = fetchPlatformRecords()
            lastPlatformMap = platforms.associateBy { it.remoteId }

            val existingGames = gameDao.getAllOnce()
            val existingById = existingGames.associateBy { it.id }
            val existingByConsoleTitle = existingGames.associateBy {
                "${it.consoleId}:${RommJsonParser.normalizeTitleKey(it.title)}"
            }
            val existingConsolesById = consoleDao.getAllOnce().associateBy { it.id }

            val allMergedGames = LinkedHashMap<String, GameEntity>()
            val coverTargets = mutableListOf<Triple<String, String, String>>() // (gameId, cacheKey, remoteCoverUrl)

            for ((idx, platform) in platforms.withIndex()) {
                onProgress("Syncing ${platform.consoleInfo.name} (${idx + 1}/${platforms.size})...")
                val romRecords = fetchAllRomRecordsForPlatform(
                    platformId = platform.remoteId,
                    canonicalConsoleId = platform.consoleInfo.id
                )

                for (record in romRecords) {
                    val remoteGame = record.gameItem
                    val titleKey = "${remoteGame.consoleId}:${RommJsonParser.normalizeTitleKey(remoteGame.title)}"
                    val previous = existingById[remoteGame.id] ?: existingByConsoleTitle[titleKey]
                    val targetId = previous?.id ?: remoteGame.id
                    val preservedRomUri = previous?.romUri?.takeIf { !it.startsWith("romm://") }
                        ?: remoteGame.romUri

                    val esdeSystem = consoleCatalog.esdeFolderForConsoleId(remoteGame.consoleId)
                    val romStem = EsdeNaming.extractRomStem(preservedRomUri, remoteGame.title)
                    val cachedKey = EsdeNaming.mediaCacheKey(
                        AppStorageLayout.ESDE_MEDIA_COVERS,
                        esdeSystem,
                        romStem
                    )
                    val existingLocalBox = previous?.boxArtUrl?.takeIf { ArtworkDiskCache.isLocalArtworkUri(it) }
                        ?: diskCache.getCachedUri(cachedKey)
                    val remoteCover = remoteGame.boxArtUrl

                    if (existingLocalBox == null && !remoteCover.isNullOrBlank()) {
                        coverTargets.add(Triple(targetId, cachedKey, remoteCover))
                    }

                    allMergedGames[targetId] = GameEntity(
                        id = targetId,
                        consoleId = remoteGame.consoleId,
                        title = previous?.title ?: remoteGame.title,
                        romUri = preservedRomUri,
                        boxArtUrl = existingLocalBox ?: previous?.boxArtUrl ?: remoteCover,
                        heroArtUrl = previous?.heroArtUrl ?: remoteGame.heroArtUrl,
                        description = if (remoteGame.description.isNotBlank() &&
                            !remoteGame.description.startsWith("Hosted on RomM")
                        ) {
                            remoteGame.description
                        } else {
                            previous?.description?.takeIf { it.isNotBlank() } ?: remoteGame.description
                        },
                        releaseYear = previous?.releaseYear ?: remoteGame.releaseYear,
                        lastPlayedEpochMs = previous?.lastPlayedEpochMs,
                        playTimeMinutes = previous?.playTimeMinutes ?: 0,
                        isFavorite = previous?.isFavorite ?: false,
                        customTitle = previous?.customTitle,
                        isHidden = previous?.isHidden ?: false,
                        overrideEmulatorProfileId = previous?.overrideEmulatorProfileId,
                        overrideRetroArchCore = previous?.overrideRetroArchCore,
                        discUrisJson = previous?.discUrisJson ?: "[]",
                        raGameIdOverride = previous?.raGameIdOverride,
                        guideUriOverride = previous?.guideUriOverride,
                        guideBookmarkPage = previous?.guideBookmarkPage ?: 0,
                        notes = previous?.notes.orEmpty(),
                        clearLogoUrl = previous?.clearLogoUrl,
                        screenshotUrl = previous?.screenshotUrl,
                        videoUriOverride = previous?.videoUriOverride
                    )
                }
            }

            if (allMergedGames.isNotEmpty()) {
                gameDao.upsertAll(allMergedGames.values.toList())
            }

            val gameCountsByConsole = gameDao.getAllOnce().groupingBy { it.consoleId }.eachCount()
            val mergedConsoles = platforms.map { platform ->
                val info = platform.consoleInfo
                val prev = existingConsolesById[info.id]
                ConsoleEntity(
                    id = info.id,
                    name = info.name,
                    shortName = info.shortName,
                    releaseYear = if (info.releaseYear > 0) info.releaseYear else (prev?.releaseYear ?: 0),
                    manufacturer = prev?.manufacturer ?: info.manufacturer,
                    bio = prev?.bio?.takeIf { it.isNotBlank() } ?: info.bio,
                    photoUrl = prev?.photoUrl ?: info.photoUrl,
                    logoUrl = info.logoUrl ?: prev?.logoUrl,
                    romFolderUri = prev?.romFolderUri,
                    gameCount = gameCountsByConsole[info.id] ?: info.gameCount
                )
            }
            if (mergedConsoles.isNotEmpty()) {
                consoleDao.upsertAll(mergedConsoles)
            }

            var coversCached = 0
            if (coverTargets.isNotEmpty()) {
                onProgress("Caching ${coverTargets.size} RomM covers...")
                coversCached = cacheCoversConcurrently(coverTargets, gameDao)
            }

            preferencesDataSource.setLastRommSyncEpochMs(System.currentTimeMillis())

            RommSyncSummary(
                platformsSynced = platforms.size,
                romsSynced = allMergedGames.size,
                coversCached = coversCached
            )
        }
    }

    private suspend fun cacheCoversConcurrently(
        targets: List<Triple<String, String, String>>,
        gameDao: GameDao
    ): Int = coroutineScope {
        val semaphore = Semaphore(3)
        val cachedCount = AtomicInteger(0)
        targets.map { (gameId, cacheKey, remoteUrl) ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    runCatching {
                        val localUri = cacheAuthenticatedCover(remoteUrl, cacheKey)
                        val existing = gameDao.getById(gameId)
                        gameDao.updateArtwork(gameId, localUri, existing?.heroArtUrl)
                        cachedCount.incrementAndGet()
                    }
                }
            }
        }.awaitAll()
        cachedCount.get()
    }

    private suspend fun cacheAuthenticatedCover(remoteUrl: String, cacheKey: String): String {
        diskCache.getCachedUri(cacheKey)?.let { return it }
        val request = authedRequest(remoteUrl).get().build()
        val bytes = httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("RomM cover download failed (HTTP ${response.code}).")
            }
            val body = response.body ?: error("RomM cover response was empty.")
            val data = body.bytes()
            if (data.isEmpty() || data.size > MAX_COVER_BYTES) {
                error("Invalid RomM cover size (${data.size} bytes).")
            }
            data
        }
        return diskCache.putBytes(cacheKey, bytes)
    }

    private fun fetchPlatformRecords(): List<RommPlatformRecord> {
        val url = requireBaseUrl()
        val request = authedRequest("$url/api/platforms").get().build()
        val json = httpClient.newCall(request).execute().use { response ->
            when (response.code) {
                in 200..299 -> response.body?.string().orEmpty()
                401 -> error("Invalid or expired RomM API token.")
                403 -> error("RomM token lacks read permissions.")
                else -> error("Failed to fetch RomM platforms (HTTP ${response.code}).")
            }
        }
        return RommJsonParser.parsePlatforms(json, url, consoleCatalog)
    }

    private fun fetchAllRomRecordsForPlatform(
        platformId: String,
        canonicalConsoleId: String
    ): List<RommRomRecord> {
        val url = requireBaseUrl()
        val all = mutableListOf<RommRomRecord>()
        var offset = 0
        var useLegacyParam = false

        while (true) {
            val param = if (useLegacyParam) "platform_id" else "platform_ids"
            val endpoint = "$url/api/roms?$param=$platformId&limit=$PAGE_SIZE&offset=$offset&with_provider_metadata=false"
            val request = authedRequest(endpoint).get().build()
            val responseResult = httpClient.newCall(request).execute().use { response ->
                Pair(response.code, response.body?.string().orEmpty())
            }
            val (code, body) = responseResult
            if ((code == 400 || code == 422) && !useLegacyParam && offset == 0) {
                useLegacyParam = true
                continue
            }
            if (code == 401) error("Invalid or expired RomM API token.")
            if (code == 403) error("RomM token lacks read permissions.")
            if (code !in 200..299) error("Failed to fetch RomM ROMs (HTTP $code).")

            val page = RommJsonParser.parseRoms(body, url, canonicalConsoleId)
            all.addAll(page.items)
            val total = page.total
            if (page.items.size < PAGE_SIZE || (total != null && all.size >= total)) {
                break
            }
            offset += PAGE_SIZE
        }
        return all
    }

    @Suppress("UNCHECKED_CAST")
    private fun fetchRomDetail(romId: String): RomDetail {
        val url = requireBaseUrl()
        val request = authedRequest("$url/api/roms/$romId").get().build()
        val json = httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("Could not load RomM game details (HTTP ${response.code}).")
            }
            response.body?.string().orEmpty()
        }
        val obj = SimpleJson.parse(json) as? Map<String, Any?>
            ?: error("RomM returned invalid game metadata.")

        val platformSlug = obj.str("platform_fs_slug")
            ?: obj.str("platform_slug")
            ?: obj.obj("platform")?.str("fs_slug")
            ?: obj.obj("platform")?.str("slug")
            ?: ""
        val consoleId = consoleCatalog.findByFolderName(platformSlug)?.info?.id
            ?: lastPlatformMap.values.firstOrNull { it.fsSlug.equals(platformSlug, ignoreCase = true) }?.consoleInfo?.id
            ?: platformSlug.lowercase().ifEmpty { "romm" }

        val parsed = RommJsonParser.parseSingleRomMap(obj, url, consoleId)
            ?: error("RomM game details were incomplete.")
        return RomDetail(
            romId = parsed.romId,
            title = parsed.gameItem.title,
            fileName = parsed.fileName,
            consoleId = consoleId,
            coverUrl = parsed.gameItem.boxArtUrl
        )
    }

    private fun requireBaseUrl(): String {
        val url = baseUrl
        if (url.isBlank()) {
            error("Configure your RomM server URL and API token in Settings first.")
        }
        return url
    }

    private fun authedRequest(url: String): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
        val token = apiToken
        if (token.isNotBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        return builder
    }

    private data class RomDetail(
        val romId: String,
        val title: String,
        val fileName: String,
        val consoleId: String,
        val coverUrl: String?
    )

    companion object {
        private const val PAGE_SIZE = 500
        private const val MAX_COVER_BYTES = 10 * 1024 * 1024
        private const val USER_AGENT = "ConsoleFrontEnd-Android"
    }
}
