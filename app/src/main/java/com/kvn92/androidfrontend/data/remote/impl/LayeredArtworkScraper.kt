package com.kvn92.androidfrontend.data.remote.impl

import com.kvn92.androidfrontend.core.cache.ArtworkCacheStats
import com.kvn92.androidfrontend.core.cache.ArtworkDiskCache
import com.kvn92.androidfrontend.core.json.SimpleJson
import com.kvn92.androidfrontend.core.json.arr
import com.kvn92.androidfrontend.core.json.intVal
import com.kvn92.androidfrontend.core.json.str
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.model.BulkScrapeQueueState
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.ScrapeQueueMode
import com.kvn92.androidfrontend.data.remote.ArtworkScraper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext

data class ArtworkSyncSummary(
    val processed: Int,
    val updated: Int,
    val failed: Int,
    val skippedCustom: Int = 0
)

data class ExtendedArtworkResult(
    val boxArtUrl: String?,
    val heroArtUrl: String?,
    val clearLogoUrl: String?,
    val screenshotUrl: String?,
    val skippedCustomCount: Int = 0
)

/**
 * Pure Kotlin URL builder for the public Libretro Thumbnails CDN
 * (zero Android imports for JVM unit testing).
 */
object LibretroThumbnailUrlBuilder {
    private const val BASE_URL = "https://thumbnails.libretro.com"
    private val INVALID_CHARS_REGEX = Regex("[&*/:`<>?\\\\|]")
    private val REGION_SUFFIXES = listOf(" (USA)", " (World)", " (Europe)", " (USA, Europe)", " (Japan)")

    fun sanitizeName(raw: String): String =
        raw.replace(INVALID_CHARS_REGEX, "_").trim()

    fun encodePathSegment(segment: String): String =
        URLEncoder.encode(segment, "UTF-8").replace("+", "%20")

    fun candidateBoxArtUrls(libretroSystemName: String, gameTitle: String): List<String> =
        buildCandidates(libretroSystemName, listOf("Named_Boxarts"), gameTitle)

    fun candidateHeroArtUrls(libretroSystemName: String, gameTitle: String): List<String> =
        buildCandidates(libretroSystemName, listOf("Named_Titles", "Named_Snaps"), gameTitle)

    fun candidateScreenshotUrls(libretroSystemName: String, gameTitle: String): List<String> =
        buildCandidates(libretroSystemName, listOf("Named_Snaps"), gameTitle)

    private fun buildCandidates(
        libretroSystemName: String,
        folders: List<String>,
        gameTitle: String
    ): List<String> {
        val cleanTitle = sanitizeName(gameTitle)
        if (cleanTitle.isEmpty()) return emptyList()
        val encodedSystem = encodePathSegment(sanitizeName(libretroSystemName))
        val hasRegionTag = cleanTitle.contains('(') && cleanTitle.contains(')')
        val names = buildList {
            add(cleanTitle)
            if (!hasRegionTag) {
                REGION_SUFFIXES.forEach { suffix -> add("$cleanTitle$suffix") }
            }
        }
        return folders.flatMap { folder ->
            val encodedFolder = encodePathSegment(folder)
            names.map { name ->
                "$BASE_URL/$encodedSystem/$encodedFolder/${encodePathSegment("$name.png")}"
            }
        }
    }
}

/**
 * Pure Kotlin parser for SteamGridDB v2 API responses (uses `SimpleJson` so JVM tests run cleanly).
 */
object SteamGridJsonParser {
    @Suppress("UNCHECKED_CAST")
    fun parseFirstGameId(jsonText: String): Int? = runCatching {
        val root = SimpleJson.parse(jsonText) as? Map<String, Any?> ?: return@runCatching null
        val data = root.arr("data") ?: return@runCatching null
        val first = data.firstOrNull() as? Map<String, Any?> ?: return@runCatching null
        first.intVal("id")?.takeIf { it > 0 }
    }.getOrNull()

    @Suppress("UNCHECKED_CAST")
    fun parseAssetUrls(jsonText: String): List<String> = runCatching {
        val root = SimpleJson.parse(jsonText) as? Map<String, Any?> ?: return@runCatching emptyList()
        val data = root.arr("data") ?: return@runCatching emptyList()
        data.mapNotNull { entry ->
            val obj = entry as? Map<String, Any?> ?: return@mapNotNull null
            obj.str("url")?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        }
    }.getOrDefault(emptyList())
}

/**
 * Layered offline-first artwork pipeline:
 * 1) User-picked custom local artwork (`custom_*.img` — never overwritten by bulk scrape)
 * 2) Local offline disk cache (`ArtworkDiskCache`)
 * 3) Existing HTTP artwork URL (e.g., RomM sync)
 * 4) Libretro Thumbnails public CDN (box art, titles, snaps; zero API key required)
 * 5) Optional SteamGridDB v2 API (grids, heroes, clear logos) when user supplies a key in Settings
 */
class LayeredArtworkScraper(
    private val httpClient: OkHttpClient,
    private val diskCache: ArtworkDiskCache,
    private val consoleCatalog: BuiltInConsoleCatalog,
    private val preferencesDataSource: LauncherPreferencesDataSource
) : ArtworkScraper {

    private val _queueState = MutableStateFlow(BulkScrapeQueueState())
    val queueState: StateFlow<BulkScrapeQueueState> = _queueState.asStateFlow()

    @Volatile
    private var activeQueueJob: Job? = null

    override suspend fun fetchBoxArtUrl(consoleId: String, title: String): Result<String?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val spec = consoleCatalog.getSpecById(consoleId)
                if (spec != null) {
                    val libretroHit = LibretroThumbnailUrlBuilder
                        .candidateBoxArtUrls(spec.libretroSystemName, title)
                        .firstOrNull { urlExists(it) }
                    if (libretroHit != null) return@runCatching libretroHit
                }

                val apiKey = preferencesDataSource.preferencesFlow.first().steamGridDbApiKey
                if (apiKey.isNotBlank()) {
                    return@runCatching fetchSteamGridAssetUrl(title, apiKey, endpoint = "grids")
                }
                null
            }
        }

    override suspend fun fetchHeroArtUrl(consoleId: String, title: String): Result<String?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val apiKey = preferencesDataSource.preferencesFlow.first().steamGridDbApiKey
                if (apiKey.isNotBlank()) {
                    val hero = fetchSteamGridAssetUrl(title, apiKey, endpoint = "heroes")
                    if (hero != null) return@runCatching hero
                }

                val spec = consoleCatalog.getSpecById(consoleId) ?: return@runCatching null
                LibretroThumbnailUrlBuilder
                    .candidateHeroArtUrls(spec.libretroSystemName, title)
                    .firstOrNull { urlExists(it) }
            }
        }

    suspend fun fetchClearLogoUrl(consoleId: String, title: String): Result<String?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val apiKey = preferencesDataSource.preferencesFlow.first().steamGridDbApiKey
                if (apiKey.isBlank()) return@runCatching null
                fetchSteamGridAssetUrl(title, apiKey, endpoint = "logos")
            }
        }

    suspend fun fetchScreenshotUrl(consoleId: String, title: String): Result<String?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val spec = consoleCatalog.getSpecById(consoleId) ?: return@runCatching null
                LibretroThumbnailUrlBuilder
                    .candidateScreenshotUrls(spec.libretroSystemName, title)
                    .firstOrNull { urlExists(it) }
            }
        }

    override suspend fun cacheArtworkLocally(remoteUrl: String, cacheKey: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                diskCache.getCachedUri(cacheKey)?.let { return@runCatching it }
                val request = Request.Builder()
                    .url(remoteUrl)
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("Artwork download failed (${response.code})")
                    }
                    val body = response.body ?: error("Empty artwork response body")
                    if (body.contentLength() > MAX_IMAGE_BYTES) {
                        error("Artwork image exceeded 10 MB safety limit")
                    }
                    val bytes = body.bytes()
                    if (bytes.isEmpty() || bytes.size > MAX_IMAGE_BYTES) {
                        error("Artwork image size is invalid (${bytes.size} bytes)")
                    }
                    diskCache.putBytes(cacheKey, bytes)
                }
            }
        }

    override suspend fun clearOfflineCache(): Result<Unit> = runCatching {
        diskCache.clear(includeCustom = false)
    }

    suspend fun cacheStats(): ArtworkCacheStats = diskCache.stats()

    /**
     * Resolves and caches missing box/hero art for one game, returning `(boxArtUri, heroArtUri)`.
     */
    suspend fun syncArtworkForGame(game: GameItem): Pair<String?, String?> {
        val result = syncExtendedArtworkForGame(game, forceRefresh = false)
        return result.boxArtUrl to result.heroArtUrl
    }

    /**
     * Resolves box art, hero art, clear logo, and screenshot for one game.
     * Strictly preserves any user-picked custom local image (`custom_*.img`).
     */
    suspend fun syncExtendedArtworkForGame(
        game: GameItem,
        forceRefresh: Boolean = false
    ): ExtendedArtworkResult {
        var skippedCustom = 0
        val esdeSystem = consoleCatalog.esdeFolderForConsoleId(game.consoleId)
        val romStem = com.kvn92.androidfrontend.core.system.EsdeNaming.extractRomStem(game.romUri, game.title)
        val boxKey = com.kvn92.androidfrontend.core.system.EsdeNaming.mediaCacheKey(
            com.kvn92.androidfrontend.core.system.AppStorageLayout.ESDE_MEDIA_COVERS,
            esdeSystem,
            romStem
        )
        val heroKey = com.kvn92.androidfrontend.core.system.EsdeNaming.mediaCacheKey(
            com.kvn92.androidfrontend.core.system.AppStorageLayout.ESDE_MEDIA_FANART,
            esdeSystem,
            romStem
        )
        val logoKey = com.kvn92.androidfrontend.core.system.EsdeNaming.mediaCacheKey(
            com.kvn92.androidfrontend.core.system.AppStorageLayout.ESDE_MEDIA_MARQUEES,
            esdeSystem,
            romStem
        )
        val snapKey = com.kvn92.androidfrontend.core.system.EsdeNaming.mediaCacheKey(
            com.kvn92.androidfrontend.core.system.AppStorageLayout.ESDE_MEDIA_SCREENSHOTS,
            esdeSystem,
            romStem
        )

        suspend fun resolveSlot(
            currentUrl: String?,
            cacheKey: String,
            alternateEsdeMediaTypes: List<String> = emptyList(),
            fetcher: suspend () -> Result<String?>
        ): String? {
            if (ArtworkDiskCache.isCustomArtworkUri(currentUrl)) {
                skippedCustom++
                return currentUrl
            }
            if (forceRefresh) {
                diskCache.deleteKey(cacheKey)
            } else {
                if (isLocalUriAvailable(currentUrl, cacheKey)) {
                    return currentUrl ?: diskCache.getCachedUri(cacheKey)
                }
                diskCache.getCachedUri(cacheKey)?.let { return it }
                if (alternateEsdeMediaTypes.isNotEmpty()) {
                    diskCache.findExistingEsdeArtwork(esdeSystem, alternateEsdeMediaTypes, romStem)
                        ?.let { return it }
                }
            }
            if (!forceRefresh && !currentUrl.isNullOrBlank() && currentUrl.startsWith("http")) {
                cacheArtworkLocally(currentUrl, cacheKey).getOrNull()?.let { return it }
            }
            val remote = fetcher().getOrNull() ?: return currentUrl
            return cacheArtworkLocally(remote, cacheKey).getOrNull() ?: currentUrl
        }

        val boxUri = resolveSlot(
            currentUrl = game.boxArtUrl,
            cacheKey = boxKey,
            alternateEsdeMediaTypes = listOf(
                com.kvn92.androidfrontend.core.system.AppStorageLayout.ESDE_MEDIA_3DBOXES,
                com.kvn92.androidfrontend.core.system.AppStorageLayout.ESDE_MEDIA_MIXIMAGES
            )
        ) { fetchBoxArtUrl(game.consoleId, game.title) }
        val heroUri = resolveSlot(
            currentUrl = game.heroArtUrl,
            cacheKey = heroKey,
            alternateEsdeMediaTypes = listOf(
                com.kvn92.androidfrontend.core.system.AppStorageLayout.ESDE_MEDIA_TITLESCREENS
            )
        ) { fetchHeroArtUrl(game.consoleId, game.title) }
        val logoUri = resolveSlot(game.clearLogoUrl, logoKey) { fetchClearLogoUrl(game.consoleId, game.title) }
        val snapUri = resolveSlot(game.screenshotUrl, snapKey) { fetchScreenshotUrl(game.consoleId, game.title) }

        return ExtendedArtworkResult(
            boxArtUrl = boxUri,
            heroArtUrl = heroUri,
            clearLogoUrl = logoUri,
            screenshotUrl = snapUri,
            skippedCustomCount = skippedCustom
        )
    }

    suspend fun scrapeMissingForGames(
        games: List<GameItem>,
        forceRefresh: Boolean = false,
        onGameUpdated: suspend (gameId: String, result: ExtendedArtworkResult) -> Unit,
        onProgress: (completed: Int, total: Int, currentTitle: String) -> Unit = { _, _, _ -> }
    ): ArtworkSyncSummary = coroutineScope {
        val targets = games.filter { !it.isPreviewPlaceholder }
        val total = targets.size
        if (total == 0) {
            return@coroutineScope ArtworkSyncSummary(processed = 0, updated = 0, failed = 0)
        }

        val semaphore = Semaphore(2)
        val completed = AtomicInteger(0)
        val updated = AtomicInteger(0)
        val failed = AtomicInteger(0)
        val skippedCustom = AtomicInteger(0)

        targets.map { game ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    coroutineContext.ensureActive()
                    runCatching {
                        val res = syncExtendedArtworkForGame(game, forceRefresh = forceRefresh)
                        if (res.skippedCustomCount > 0) {
                            skippedCustom.addAndGet(res.skippedCustomCount)
                        }
                        val changed = res.boxArtUrl != game.boxArtUrl ||
                            res.heroArtUrl != game.heroArtUrl ||
                            res.clearLogoUrl != game.clearLogoUrl ||
                            res.screenshotUrl != game.screenshotUrl
                        if (changed) {
                            onGameUpdated(game.id, res)
                            if (res.boxArtUrl != null || res.heroArtUrl != null ||
                                res.clearLogoUrl != null || res.screenshotUrl != null
                            ) {
                                updated.incrementAndGet()
                            }
                        }
                    }.onFailure { err ->
                        if (err is CancellationException) throw err
                        failed.incrementAndGet()
                    }
                    onProgress(completed.incrementAndGet(), total, game.displayTitle)
                }
            }
        }.awaitAll()

        ArtworkSyncSummary(
            processed = total,
            updated = updated.get(),
            failed = failed.get(),
            skippedCustom = skippedCustom.get()
        )
    }

    fun startBulkQueue(
        scope: CoroutineScope,
        games: List<GameItem>,
        mode: ScrapeQueueMode,
        onGameUpdated: suspend (gameId: String, result: ExtendedArtworkResult) -> Unit
    ) {
        if (_queueState.value.isRunning) return
        val realGames = games.filter { !it.isPreviewPlaceholder }
        val targets = if (mode == ScrapeQueueMode.REFRESH_ALL) {
            realGames
        } else {
            realGames.filter { game ->
                game.boxArtUrl.isNullOrBlank() ||
                    game.heroArtUrl.isNullOrBlank() ||
                    game.screenshotUrl.isNullOrBlank() ||
                    game.clearLogoUrl.isNullOrBlank()
            }
        }
        if (targets.isEmpty()) {
            _queueState.value = BulkScrapeQueueState(
                isRunning = false,
                mode = mode,
                total = 0,
                statusMessage = if (realGames.isEmpty()) {
                    "No scanned games yet — scan a ROM folder first."
                } else {
                    "All games already have cached artwork."
                }
            )
            return
        }

        _queueState.value = BulkScrapeQueueState(
            isRunning = true,
            mode = mode,
            total = targets.size,
            statusMessage = "Starting queue for ${targets.size} games..."
        )

        activeQueueJob = scope.launch(Dispatchers.IO) {
            try {
                val summary = scrapeMissingForGames(
                    games = targets,
                    forceRefresh = (mode == ScrapeQueueMode.REFRESH_ALL),
                    onGameUpdated = onGameUpdated,
                    onProgress = { completed, total, title ->
                        val cur = _queueState.value
                        _queueState.value = cur.copy(
                            completed = completed,
                            total = total,
                            currentTitle = title,
                            statusMessage = "Scraping $completed / $total • $title"
                        )
                    }
                )
                _queueState.value = BulkScrapeQueueState(
                    isRunning = false,
                    mode = mode,
                    total = summary.processed,
                    completed = summary.processed,
                    updated = summary.updated,
                    skippedCustom = summary.skippedCustom,
                    failed = summary.failed,
                    statusMessage = "Done: ${summary.updated} updated, ${summary.failed} failed" +
                        if (summary.skippedCustom > 0) " (${summary.skippedCustom} custom kept)" else ""
                )
            } catch (_: CancellationException) {
                val cur = _queueState.value
                _queueState.value = cur.copy(
                    isRunning = false,
                    wasCancelled = true,
                    statusMessage = "Cancelled at ${cur.completed} / ${cur.total}"
                )
            } finally {
                activeQueueJob = null
            }
        }
    }

    fun cancelBulkQueue() {
        activeQueueJob?.cancel()
    }

    private fun isLocalUriAvailable(currentUrl: String?, cacheKey: String): Boolean {
        if (ArtworkDiskCache.isLocalArtworkUri(currentUrl)) {
            return diskCache.getCachedUri(cacheKey) != null
        }
        return false
    }

    private fun urlExists(url: String): Boolean = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .head()
            .build()
        httpClient.newCall(request).execute().use { response ->
            response.isSuccessful
        }
    }.getOrDefault(false)

    private fun fetchSteamGridAssetUrl(
        gameTitle: String,
        apiKey: String,
        endpoint: String
    ): String? {
        val encoded = LibretroThumbnailUrlBuilder.encodePathSegment(gameTitle)
        val searchReq = Request.Builder()
            .url("https://www.steamgriddb.com/api/v2/search/autocomplete/$encoded")
            .header("Authorization", "Bearer $apiKey")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        val sgdbGameId = httpClient.newCall(searchReq).execute().use { response ->
            if (!response.isSuccessful) return null
            SteamGridJsonParser.parseFirstGameId(response.body?.string().orEmpty()) ?: return null
        }

        val assetReq = Request.Builder()
            .url("https://www.steamgriddb.com/api/v2/$endpoint/game/$sgdbGameId")
            .header("Authorization", "Bearer $apiKey")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        return httpClient.newCall(assetReq).execute().use { response ->
            if (!response.isSuccessful) return null
            SteamGridJsonParser.parseAssetUrls(response.body?.string().orEmpty()).firstOrNull()
        }
    }

    companion object {
        private const val MAX_IMAGE_BYTES = 10 * 1024 * 1024
        private const val USER_AGENT = "ConsoleFrontEnd-Android"
    }
}
