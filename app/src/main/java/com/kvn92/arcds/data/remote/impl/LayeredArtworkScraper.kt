package com.kvn92.arcds.data.remote.impl

import com.kvn92.arcds.core.cache.ArtworkCacheStats
import com.kvn92.arcds.core.cache.ArtworkDiskCache
import com.kvn92.arcds.core.json.SimpleJson
import com.kvn92.arcds.core.json.arr
import com.kvn92.arcds.core.json.intVal
import com.kvn92.arcds.core.json.obj
import com.kvn92.arcds.core.json.str
import com.kvn92.arcds.core.system.EsdeGamelistParser
import com.kvn92.arcds.core.system.RomHashCalculator
import com.kvn92.arcds.data.local.LauncherPreferencesDataSource
import com.kvn92.arcds.data.model.BulkScrapeQueueState
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.ScrapeQueueMode
import com.kvn92.arcds.data.remote.ArtworkScraper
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

data class ScrapedGameMetadata(
    val synopsis: String? = null,
    val releaseYear: Int? = null,
    val developer: String? = null,
    val publisher: String? = null,
    val genre: String? = null,
    val players: String? = null,
    val rating: Float? = null,
    val metacriticScore: Int? = null,
    val boxArtUrl: String? = null,
    val heroArtUrl: String? = null,
    val clearLogoUrl: String? = null,
    val screenshotUrl: String? = null,
    val box3dArtUrl: String? = null,
    val spineArtUrl: String? = null,
    val boxBackArtUrl: String? = null,
    val boxFullArtUrl: String? = null,
    val cartDiscArtUrl: String? = null,
    val titleScreenUrl: String? = null,
    val bannerArtUrl: String? = null,
    val launchboxDbId: Int? = null,
    val videoPreviewUrl: String? = null
)

data class ExtendedArtworkResult(
    val boxArtUrl: String?,
    val heroArtUrl: String?,
    val clearLogoUrl: String?,
    val screenshotUrl: String?,
    val skippedCustomCount: Int = 0,
    val metadata: ScrapedGameMetadata? = null,
    val box3dArtUrl: String? = null,
    val spineArtUrl: String? = null,
    val boxBackArtUrl: String? = null,
    val boxFullArtUrl: String? = null,
    val cartDiscArtUrl: String? = null,
    val titleScreenUrl: String? = null,
    val bannerArtUrl: String? = null,
    val launchboxDbId: Int? = null,
    val videoPreviewUrl: String? = null
)

/**
 * Merges scraped artwork and rich metadata onto a [GameItem], preserving existing user-edited
 * or non-fallback values unless [forceRefresh] is true for artwork slots.
 */
fun ExtendedArtworkResult.mergeOnto(game: GameItem, forceRefresh: Boolean = false): GameItem {
    val meta = metadata
    val nextDescription = when {
        meta?.synopsis.isNullOrBlank() -> game.description
        forceRefresh || EsdeGamelistParser.isFallbackAutoDescription(game.description) -> meta!!.synopsis!!
        else -> game.description
    }
    val candidateVideo = this.videoPreviewUrl ?: meta?.videoPreviewUrl
    return game.copy(
        boxArtUrl = boxArtUrl,
        heroArtUrl = heroArtUrl,
        clearLogoUrl = clearLogoUrl,
        screenshotUrl = screenshotUrl,
        box3dArtUrl = box3dArtUrl ?: game.box3dArtUrl,
        spineArtUrl = spineArtUrl ?: game.spineArtUrl,
        boxBackArtUrl = boxBackArtUrl ?: game.boxBackArtUrl,
        boxFullArtUrl = boxFullArtUrl ?: game.boxFullArtUrl,
        cartDiscArtUrl = cartDiscArtUrl ?: game.cartDiscArtUrl,
        titleScreenUrl = titleScreenUrl ?: game.titleScreenUrl,
        bannerArtUrl = bannerArtUrl ?: game.bannerArtUrl,
        launchboxDbId = launchboxDbId ?: meta?.launchboxDbId ?: game.launchboxDbId,
        videoPreviewUrl = if (forceRefresh) (candidateVideo ?: game.videoPreviewUrl) else (game.videoPreviewUrl?.takeIf { it.isNotBlank() } ?: candidateVideo),
        description = nextDescription,
        releaseYear = if (forceRefresh) (meta?.releaseYear ?: game.releaseYear) else (game.releaseYear ?: meta?.releaseYear),
        developer = game.developer?.takeIf { it.isNotBlank() } ?: meta?.developer,
        publisher = game.publisher?.takeIf { it.isNotBlank() } ?: meta?.publisher,
        genre = game.genre?.takeIf { it.isNotBlank() } ?: meta?.genre,
        players = game.players?.takeIf { it.isNotBlank() } ?: meta?.players,
        rating = game.rating ?: meta?.rating,
        metacriticScore = game.metacriticScore ?: meta?.metacriticScore
    )
}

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
 * Pure Kotlin URL builder and JSON parser for ScreenScraper API v2
 * (`jeuInfos.php` and `jeuRecherche.php`, zero Android imports for JVM testing).
 */
object ScreenScraperJsonParser {
    private const val API_BASE = "https://api.screenscraper.fr/api2"
    private const val SOFT_NAME = "ArcDS"
    private val REGION_PRIORITY = listOf("us", "wor", "ss", "eu", "jp")
    private val LANG_PRIORITY = listOf("en", "us")

    fun isConfigured(
        username: String,
        password: String,
        devId: String = "",
        devPassword: String = ""
    ): Boolean = (username.isNotBlank() && password.isNotBlank()) ||
        (devId.isNotBlank() && devPassword.isNotBlank())

    fun buildJeuInfosUrl(
        username: String,
        password: String,
        devId: String,
        devPassword: String,
        systemId: Int?,
        md5Hash: String?,
        romFileName: String?
    ): String {
        val params = linkedMapOf<String, String>(
            "devid" to devId.trim().ifBlank { username.trim() },
            "devpassword" to devPassword.trim().ifBlank { password.trim() },
            "softname" to SOFT_NAME,
            "output" to "json"
        )
        if (username.isNotBlank()) params["ssid"] = username.trim()
        if (password.isNotBlank()) params["sspassword"] = password.trim()
        if (systemId != null && systemId > 0) params["systemeid"] = systemId.toString()
        if (!md5Hash.isNullOrBlank()) params["md5"] = md5Hash.trim().lowercase()
        if (!romFileName.isNullOrBlank()) params["romnom"] = romFileName.trim()
        return "$API_BASE/jeuInfos.php?${encodeQuery(params)}"
    }

    fun buildJeuRechercheUrl(
        username: String,
        password: String,
        devId: String,
        devPassword: String,
        systemId: Int?,
        queryTitle: String
    ): String {
        val params = linkedMapOf<String, String>(
            "devid" to devId.trim().ifBlank { username.trim() },
            "devpassword" to devPassword.trim().ifBlank { password.trim() },
            "softname" to SOFT_NAME,
            "output" to "json",
            "recherche" to queryTitle.trim()
        )
        if (username.isNotBlank()) params["ssid"] = username.trim()
        if (password.isNotBlank()) params["sspassword"] = password.trim()
        if (systemId != null && systemId > 0) params["systemeid"] = systemId.toString()
        return "$API_BASE/jeuRecherche.php?${encodeQuery(params)}"
    }

    @Suppress("UNCHECKED_CAST")
    fun parseGameInfo(jsonText: String): ScrapedGameMetadata? = runCatching {
        val root = SimpleJson.parse(jsonText) as? Map<String, Any?> ?: return@runCatching null
        val response = root.obj("response") ?: return@runCatching null
        val jeu = response.obj("jeu")
            ?: (response.arr("jeux")?.firstOrNull() as? Map<String, Any?>)
            ?: return@runCatching null

        val synopsis = pickLocalizedText(jeu.arr("synopsis"))
        val developer = jeu.obj("developpeur")?.str("text")?.trim()?.takeIf { it.isNotEmpty() }
        val publisher = jeu.obj("editeur")?.str("text")?.trim()?.takeIf { it.isNotEmpty() }
        val players = jeu.obj("joueurs")?.str("text")?.trim()?.takeIf { it.isNotEmpty() }
        val rating = EsdeGamelistParser.parseNormalizedRating(jeu.obj("note")?.str("text"))

        val genre = jeu.arr("genres").orEmpty()
            .mapNotNull { entry ->
                val genreObj = entry as? Map<String, Any?> ?: return@mapNotNull null
                pickLocalizedText(genreObj.arr("noms"))
            }
            .distinct()
            .take(2)
            .joinToString(" / ")
            .takeIf { it.isNotEmpty() }

        val releaseYear = pickReleaseYear(jeu.arr("dates"))

        val medias = jeu.arr("medias").orEmpty().mapNotNull { it as? Map<String, Any?> }
        val boxArtUrl = pickMediaUrl(medias, listOf("box-2D", "box-3D"))
        val box3dArtUrl = pickMediaUrl(medias, listOf("box-3D"))
        val spineArtUrl = pickMediaUrl(medias, listOf("box-2D-side"))
        val boxBackArtUrl = pickMediaUrl(medias, listOf("box-2D-back"))
        val heroArtUrl = pickMediaUrl(medias, listOf("fanart", "ss"))
        val clearLogoUrl = pickMediaUrl(medias, listOf("wheel-hd", "wheel"))
        val screenshotUrl = pickMediaUrl(medias, listOf("ss", "sstitle"))
        val videoPreviewUrl = pickMediaUrl(medias, listOf("video-normalized", "video"))

        ScrapedGameMetadata(
            synopsis = synopsis,
            releaseYear = releaseYear,
            developer = developer,
            publisher = publisher,
            genre = genre,
            players = players,
            rating = rating,
            boxArtUrl = boxArtUrl,
            heroArtUrl = heroArtUrl,
            clearLogoUrl = clearLogoUrl,
            screenshotUrl = screenshotUrl,
            box3dArtUrl = box3dArtUrl,
            spineArtUrl = spineArtUrl,
            boxBackArtUrl = boxBackArtUrl,
            videoPreviewUrl = videoPreviewUrl
        )
    }.getOrNull()

    private fun pickLocalizedText(items: List<Any?>?): String? {
        if (items.isNullOrEmpty()) return null
        val parsed = items.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val lang = (obj["langue"] as? String)?.trim()?.lowercase().orEmpty()
            val text = (obj["text"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            lang to text
        }
        if (parsed.isEmpty()) return null
        for (lang in LANG_PRIORITY) {
            parsed.firstOrNull { it.first == lang }?.let { return it.second }
        }
        return parsed.first().second
    }

    private fun pickReleaseYear(dates: List<Any?>?): Int? {
        if (dates.isNullOrEmpty()) return null
        val parsed = dates.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val region = (obj["region"] as? String)?.trim()?.lowercase().orEmpty()
            val year = EsdeGamelistParser.parseReleaseYear(obj["text"] as? String) ?: return@mapNotNull null
            region to year
        }
        if (parsed.isEmpty()) return null
        for (region in REGION_PRIORITY) {
            parsed.firstOrNull { it.first == region }?.let { return it.second }
        }
        return parsed.first().second
    }

    private fun pickMediaUrl(medias: List<Map<String, Any?>>, typePriority: List<String>): String? {
        for (targetType in typePriority) {
            val candidates = medias.mapNotNull { media ->
                val type = media.str("type")?.trim().orEmpty()
                if (!type.equals(targetType, ignoreCase = true)) return@mapNotNull null
                val region = media.str("region")?.trim()?.lowercase().orEmpty()
                val url = media.str("url")?.trim()?.takeIf {
                    it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
                } ?: return@mapNotNull null
                region to url
            }
            if (candidates.isNotEmpty()) {
                for (region in REGION_PRIORITY) {
                    candidates.firstOrNull { it.first == region }?.let { return it.second }
                }
                return candidates.first().second
            }
        }
        return null
    }

    private fun encodeQuery(params: Map<String, String>): String =
        params.entries.joinToString("&") { (key, value) ->
            "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
        }
}

/**
 * Layered offline-first artwork and metadata pipeline:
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
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val romHashCalculator: RomHashCalculator? = null,
    private val onRomHashComputed: (suspend (gameId: String, md5: String) -> Unit)? = null,
    val launchBoxIndexer: LaunchBoxCatalogIndexer? = null
) : ArtworkScraper {

    private val _queueState = MutableStateFlow(BulkScrapeQueueState())
    val queueState: StateFlow<BulkScrapeQueueState> = _queueState.asStateFlow()

    @Volatile
    private var activeQueueJob: Job? = null

    @Volatile
    private var parallelWorkers: Int = DEFAULT_PARALLEL_WORKERS

    fun setParallelWorkers(workers: Int) {
        parallelWorkers = workers.coerceIn(1, MAX_PARALLEL_WORKERS)
    }

    suspend fun syncLaunchBoxCatalog(
        targetConsoleIds: Set<String> = emptySet(),
        reportToQueueState: Boolean = true
    ): Result<LaunchBoxIndexSummary> {
        val indexer = launchBoxIndexer ?: return Result.failure(IllegalStateException("LaunchBox indexer not configured"))
        if (reportToQueueState) {
            _queueState.value = BulkScrapeQueueState(
                isRunning = true,
                mode = ScrapeQueueMode.MISSING_ONLY,
                total = 100,
                completed = 1,
                statusMessage = "Syncing LaunchBox GamesDB..."
            )
        }
        val result = indexer.downloadAndIndex(targetConsoleIds = targetConsoleIds) { frac, msg ->
            if (reportToQueueState) {
                _queueState.value = _queueState.value.copy(
                    isRunning = true,
                    total = 100,
                    completed = (frac * 100f).toInt().coerceIn(0, 99),
                    statusMessage = msg
                )
            }
        }
        result.onSuccess { summary ->
            preferencesDataSource.setLaunchBoxSyncStats(summary.updatedEpochMs, summary.gamesIndexed)
            if (reportToQueueState) {
                _queueState.value = BulkScrapeQueueState(
                    isRunning = false,
                    mode = ScrapeQueueMode.MISSING_ONLY,
                    total = 100,
                    completed = 100,
                    statusMessage = "LaunchBox ready: ${summary.gamesIndexed} games indexed."
                )
            }
        }.onFailure { err ->
            if (reportToQueueState) {
                _queueState.value = BulkScrapeQueueState(
                    isRunning = false,
                    mode = ScrapeQueueMode.MISSING_ONLY,
                    total = 100,
                    completed = 0,
                    statusMessage = err.message ?: "LaunchBox sync failed."
                )
            }
        }
        return result
    }

    suspend fun searchLaunchBoxCandidates(
        consoleId: String,
        title: String,
        limit: Int = 12
    ): List<com.kvn92.arcds.data.model.LaunchBoxCandidateGame> = withContext(Dispatchers.IO) {
        launchBoxIndexer?.searchCandidates(consoleId, title, limit).orEmpty()
    }

    suspend fun cacheOrResolveVideoPreviewUrl(
        game: GameItem,
        remoteUrl: String,
        forceRefresh: Boolean = false
    ): String? = withContext(Dispatchers.IO) {
        val normalized = com.kvn92.arcds.data.model.LaunchBoxVideoUrlParser.normalizeVideoUrl(remoteUrl)
            ?: return@withContext null
        val esdeSystem = consoleCatalog.esdeFolderForConsoleId(game.consoleId)
        val romStem = com.kvn92.arcds.core.system.EsdeNaming.extractRomStem(game.romUri, game.title)
        if (!forceRefresh) {
            diskCache.findExistingEsdeVideo(esdeSystem, romStem)?.let { return@withContext it }
        }
        if (com.kvn92.arcds.data.model.LaunchBoxVideoUrlParser.isYouTubeUrl(normalized)) {
            return@withContext normalized
        }
        if (normalized.startsWith("file://") || normalized.startsWith("content://")) {
            return@withContext normalized
        }
        if (forceRefresh) {
            diskCache.deleteEsdeVideo(esdeSystem, romStem)
        }
        val cached = runCatching {
            val request = Request.Builder()
                .url(normalized)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Video download failed (${response.code})")
                val body = response.body ?: error("Empty video response body")
                val contentType = response.header("Content-Type")
                if (contentType?.trim()?.lowercase()?.startsWith("text/html") == true) {
                    error("Video URL returned HTML page instead of video stream")
                }
                if (body.contentLength() > MAX_VIDEO_BYTES) {
                    error("Video preview exceeded 48 MB safety limit")
                }
                body.byteStream().use { stream ->
                    diskCache.putVideoStream(
                        esdeSystem = esdeSystem,
                        romStem = romStem,
                        input = stream,
                        remoteUrl = normalized,
                        contentType = contentType,
                        maxBytes = MAX_VIDEO_BYTES
                    )
                }
            }
        }.getOrNull()
        cached ?: normalized.takeIf { com.kvn92.arcds.data.model.LaunchBoxVideoUrlParser.isDirectVideoStreamUrl(it) }
    }

    suspend fun cacheLaunchBoxImageUrl(
        game: GameItem,
        slot: com.kvn92.arcds.data.model.LaunchBoxMediaSlot,
        remoteUrl: String
    ): String? = withContext(Dispatchers.IO) {
        if (slot == com.kvn92.arcds.data.model.LaunchBoxMediaSlot.VIDEO_PREVIEW) {
            return@withContext cacheOrResolveVideoPreviewUrl(game, remoteUrl, forceRefresh = true)
        }
        val esdeSystem = consoleCatalog.esdeFolderForConsoleId(game.consoleId)
        val romStem = com.kvn92.arcds.core.system.EsdeNaming.extractRomStem(game.romUri, game.title)
        val stemSuffix = when (slot) {
            com.kvn92.arcds.data.model.LaunchBoxMediaSlot.BOX_FULL -> "${romStem}_full"
            com.kvn92.arcds.data.model.LaunchBoxMediaSlot.BANNER -> "${romStem}_banner"
            else -> romStem
        }
        val cacheKey = com.kvn92.arcds.core.system.EsdeNaming.mediaCacheKey(
            slot.esdeMediaType,
            esdeSystem,
            stemSuffix
        )
        diskCache.deleteKey(cacheKey)
        cacheArtworkLocally(remoteUrl, cacheKey).getOrNull()
    }

    suspend fun sliceFullWrapIfPossible(
        game: GameItem,
        fullWrapUri: String,
        needBack: Boolean,
        needSpine: Boolean
    ): Pair<String?, String?> = withContext(Dispatchers.IO) {
        if (!fullWrapUri.startsWith("file://") || (!needBack && !needSpine)) return@withContext null to null
        val wrapFile = runCatching { java.io.File(java.net.URI(fullWrapUri)) }.getOrNull()
            ?: return@withContext null to null
        if (!wrapFile.exists()) return@withContext null to null
        val esdeSystem = consoleCatalog.esdeFolderForConsoleId(game.consoleId)
        val romStem = com.kvn92.arcds.core.system.EsdeNaming.extractRomStem(game.romUri, game.title)
        val backKey = com.kvn92.arcds.core.system.EsdeNaming.mediaCacheKey(
            com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_BACKCOVERS,
            esdeSystem,
            romStem
        )
        val spineKey = com.kvn92.arcds.core.system.EsdeNaming.mediaCacheKey(
            com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_SPINES,
            esdeSystem,
            romStem
        )
        val spec = com.kvn92.arcds.data.model.ConsolePhysicalCatalog.boxSpecFor(game.consoleId)
        val sliced = LaunchBoxFullWrapSlicer.sliceWrapIntoCache(
            fullWrapFile = wrapFile,
            diskCache = diskCache,
            backCacheKey = backKey,
            spineCacheKey = spineKey,
            boxAspectRatio = spec.aspectRatio,
            depthToHeightRatio = spec.depthToHeightRatio,
            needBack = needBack,
            needSpine = needSpine
        )
        sliced.backUri to sliced.spineUri
    }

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
     * Resolves box art, hero art, clear logo, screenshot, and optional ScreenScraper rich metadata
     * for one game. Strictly preserves any user-picked custom local image (`custom_*.img`).
     */
    suspend fun syncExtendedArtworkForGame(
        game: GameItem,
        forceRefresh: Boolean = false
    ): ExtendedArtworkResult = coroutineScope {
        val skippedCustom = AtomicInteger(0)
        val esdeSystem = consoleCatalog.esdeFolderForConsoleId(game.consoleId)
        val romStem = com.kvn92.arcds.core.system.EsdeNaming.extractRomStem(game.romUri, game.title)
        val boxKey = com.kvn92.arcds.core.system.EsdeNaming.mediaCacheKey(
            com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_COVERS,
            esdeSystem,
            romStem
        )
        val heroKey = com.kvn92.arcds.core.system.EsdeNaming.mediaCacheKey(
            com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_FANART,
            esdeSystem,
            romStem
        )
        val logoKey = com.kvn92.arcds.core.system.EsdeNaming.mediaCacheKey(
            com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_MARQUEES,
            esdeSystem,
            romStem
        )
        val box3dKey = com.kvn92.arcds.core.system.EsdeNaming.mediaCacheKey(
            com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_3DBOXES,
            esdeSystem,
            romStem
        )
        val spineKey = com.kvn92.arcds.core.system.EsdeNaming.mediaCacheKey(
            com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_SPINES,
            esdeSystem,
            romStem
        )
        val backKey = com.kvn92.arcds.core.system.EsdeNaming.mediaCacheKey(
            com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_BACKCOVERS,
            esdeSystem,
            romStem
        )
        val fullWrapKey = com.kvn92.arcds.core.system.EsdeNaming.mediaCacheKey(
            com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_COVERS,
            esdeSystem,
            "${romStem}_fullwrap"
        )
        val cartDiscKey = com.kvn92.arcds.core.system.EsdeNaming.mediaCacheKey(
            com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_PHYSICALMEDIA,
            esdeSystem,
            romStem
        )
        val titleScreenKey = com.kvn92.arcds.core.system.EsdeNaming.mediaCacheKey(
            com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_TITLESCREENS,
            esdeSystem,
            romStem
        )
        val bannerKey = com.kvn92.arcds.core.system.EsdeNaming.mediaCacheKey(
            com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_MARQUEES,
            esdeSystem,
            "${romStem}_banner"
        )
        val snapKey = com.kvn92.arcds.core.system.EsdeNaming.mediaCacheKey(
            com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_SCREENSHOTS,
            esdeSystem,
            romStem
        )

        val prefs = preferencesDataSource.preferencesFlow.first()
        val lbConfig = prefs.launchBoxScraperConfig
        val launchBoxOnly = lbConfig.providerOrder == com.kvn92.arcds.data.model.ScraperProviderOrder.LAUNCHBOX_ONLY
        val hasScreenScraper = !launchBoxOnly && ScreenScraperJsonParser.isConfigured(
            username = prefs.screenScraperUsername,
            password = prefs.screenScraperPassword,
            devId = prefs.screenScraperDevId,
            devPassword = prefs.screenScraperDevPassword
        )
        val needsMetadata = game.developer.isNullOrBlank() ||
            game.publisher.isNullOrBlank() ||
            game.genre.isNullOrBlank() ||
            game.players.isNullOrBlank() ||
            game.rating == null ||
            game.releaseYear == null ||
            EsdeGamelistParser.isFallbackAutoDescription(game.description)
        val needsVideo = lbConfig.videoPreview && game.videoPreviewUrl.isNullOrBlank() && game.videoUriOverride.isNullOrBlank()
        val needsAnyArt = game.boxArtUrl.isNullOrBlank() ||
            game.box3dArtUrl.isNullOrBlank() ||
            game.spineArtUrl.isNullOrBlank() ||
            game.boxBackArtUrl.isNullOrBlank() ||
            game.heroArtUrl.isNullOrBlank() ||
            game.clearLogoUrl.isNullOrBlank() ||
            game.screenshotUrl.isNullOrBlank() ||
            needsVideo

        val lbCandidate = if (launchBoxIndexer != null && (forceRefresh || needsMetadata || needsAnyArt || game.launchboxDbId == null)) {
            val byId = game.launchboxDbId?.let { launchBoxIndexer.findByDatabaseId(game.consoleId, it) }
            byId ?: launchBoxIndexer.matchGame(
                consoleId = game.consoleId,
                gameTitle = game.title,
                romFileName = game.romUri?.substringAfterLast('/')
            )
        } else {
            null
        }
        val lbMedia = lbCandidate?.let { candidate ->
            LaunchBoxCatalogIndexer.selectBestMediaForConfig(
                entry = candidate,
                romNameHint = game.romUri?.substringAfterLast('/') ?: game.title,
                config = lbConfig
            )
        }

        val ssMeta: ScrapedGameMetadata? = if (hasScreenScraper && (forceRefresh || needsMetadata || needsAnyArt)) {
            fetchScreenScraperMetadata(
                game = game,
                username = prefs.screenScraperUsername,
                password = prefs.screenScraperPassword,
                devId = prefs.screenScraperDevId,
                devPassword = prefs.screenScraperDevPassword
            )
        } else {
            null
        }

        fun pickByOrder(lbUrl: String?, ssUrl: String?): String? = when (lbConfig.providerOrder) {
            com.kvn92.arcds.data.model.ScraperProviderOrder.SCREENSCRAPER_PRIMARY -> ssUrl ?: lbUrl
            com.kvn92.arcds.data.model.ScraperProviderOrder.LAUNCHBOX_ONLY -> lbUrl
            else -> lbUrl ?: ssUrl
        }

        val mergedMeta = if (lbMedia != null || ssMeta != null) {
            val lbPrimary = lbConfig.providerOrder != com.kvn92.arcds.data.model.ScraperProviderOrder.SCREENSCRAPER_PRIMARY
            ScrapedGameMetadata(
                synopsis = if (lbPrimary) (lbMedia?.synopsis ?: ssMeta?.synopsis) else (ssMeta?.synopsis ?: lbMedia?.synopsis),
                releaseYear = if (lbPrimary) (lbMedia?.releaseYear ?: ssMeta?.releaseYear) else (ssMeta?.releaseYear ?: lbMedia?.releaseYear),
                developer = if (lbPrimary) (lbMedia?.developer ?: ssMeta?.developer) else (ssMeta?.developer ?: lbMedia?.developer),
                publisher = if (lbPrimary) (lbMedia?.publisher ?: ssMeta?.publisher) else (ssMeta?.publisher ?: lbMedia?.publisher),
                genre = if (lbPrimary) (lbMedia?.genre ?: ssMeta?.genre) else (ssMeta?.genre ?: lbMedia?.genre),
                players = if (lbPrimary) (lbMedia?.players ?: ssMeta?.players) else (ssMeta?.players ?: lbMedia?.players),
                rating = if (lbPrimary) (lbMedia?.rating ?: ssMeta?.rating) else (ssMeta?.rating ?: lbMedia?.rating),
                metacriticScore = ssMeta?.metacriticScore,
                boxArtUrl = pickByOrder(lbMedia?.boxFrontUrl, ssMeta?.boxArtUrl),
                heroArtUrl = pickByOrder(lbMedia?.heroBackgroundUrl, ssMeta?.heroArtUrl),
                clearLogoUrl = pickByOrder(lbMedia?.clearLogoUrl, ssMeta?.clearLogoUrl),
                screenshotUrl = pickByOrder(lbMedia?.screenshotUrl, ssMeta?.screenshotUrl),
                box3dArtUrl = pickByOrder(lbMedia?.box3dUrl, ssMeta?.box3dArtUrl),
                spineArtUrl = pickByOrder(lbMedia?.boxSpineUrl, ssMeta?.spineArtUrl),
                boxBackArtUrl = pickByOrder(lbMedia?.boxBackUrl, ssMeta?.boxBackArtUrl),
                boxFullArtUrl = lbMedia?.boxFullUrl,
                cartDiscArtUrl = lbMedia?.cartDiscUrl,
                titleScreenUrl = lbMedia?.titleScreenUrl,
                bannerArtUrl = lbMedia?.bannerUrl,
                launchboxDbId = lbMedia?.databaseId,
                videoPreviewUrl = if (!lbConfig.videoPreview) {
                    null
                } else {
                    val orderedCandidates = when (lbConfig.providerOrder) {
                        com.kvn92.arcds.data.model.ScraperProviderOrder.SCREENSCRAPER_PRIMARY ->
                            listOf(ssMeta?.videoPreviewUrl, lbMedia?.videoPreviewUrl)
                        com.kvn92.arcds.data.model.ScraperProviderOrder.LAUNCHBOX_ONLY ->
                            listOf(lbMedia?.videoPreviewUrl)
                        else ->
                            listOf(lbMedia?.videoPreviewUrl, ssMeta?.videoPreviewUrl)
                    }
                    com.kvn92.arcds.data.model.VideoPreviewUrlResolver.pickPreferredVideoUrl(
                        candidates = orderedCandidates,
                        allowYouTube = !lbConfig.directVideosOnlyLowRam
                    )
                }
            )
        } else {
            null
        }

        suspend fun resolveSlot(
            currentUrl: String?,
            cacheKey: String,
            alternateEsdeMediaTypes: List<String> = emptyList(),
            preferredRemoteUrl: String? = null,
            fetcher: suspend () -> Result<String?>
        ): String? {
            if (ArtworkDiskCache.isCustomArtworkUri(currentUrl)) {
                skippedCustom.incrementAndGet()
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
            if (!preferredRemoteUrl.isNullOrBlank()) {
                cacheArtworkLocally(preferredRemoteUrl, cacheKey).getOrNull()?.let { return it }
            }
            if (launchBoxOnly) return currentUrl
            val remote = fetcher().getOrNull() ?: return currentUrl
            return cacheArtworkLocally(remote, cacheKey).getOrNull() ?: currentUrl
        }

        val boxDeferred = async(Dispatchers.IO) {
            resolveSlot(
                currentUrl = game.boxArtUrl,
                cacheKey = boxKey,
                alternateEsdeMediaTypes = listOf(
                    com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_MIXIMAGES,
                    com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_3DBOXES
                ),
                preferredRemoteUrl = mergedMeta?.boxArtUrl
            ) { fetchBoxArtUrl(game.consoleId, game.title) }
        }
        val box3dDeferred = async(Dispatchers.IO) {
            resolveSlot(
                currentUrl = game.box3dArtUrl,
                cacheKey = box3dKey,
                alternateEsdeMediaTypes = listOf(
                    com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_3DBOXES
                ),
                preferredRemoteUrl = mergedMeta?.box3dArtUrl
            ) { Result.success(null) }
        }
        val spineDeferred = async(Dispatchers.IO) {
            resolveSlot(
                currentUrl = game.spineArtUrl,
                cacheKey = spineKey,
                alternateEsdeMediaTypes = listOf(
                    com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_SPINES
                ),
                preferredRemoteUrl = mergedMeta?.spineArtUrl
            ) { Result.success(null) }
        }
        val backDeferred = async(Dispatchers.IO) {
            resolveSlot(
                currentUrl = game.boxBackArtUrl,
                cacheKey = backKey,
                alternateEsdeMediaTypes = listOf(
                    com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_BACKCOVERS
                ),
                preferredRemoteUrl = mergedMeta?.boxBackArtUrl
            ) { Result.success(null) }
        }
        val fullWrapDeferred = async(Dispatchers.IO) {
            if (!lbConfig.boxFullWrapAutoSlice && mergedMeta?.boxFullArtUrl == null) {
                game.boxFullArtUrl
            } else {
                resolveSlot(
                    currentUrl = game.boxFullArtUrl,
                    cacheKey = fullWrapKey,
                    preferredRemoteUrl = mergedMeta?.boxFullArtUrl
                ) { Result.success(null) }
            }
        }
        val cartDiscDeferred = async(Dispatchers.IO) {
            resolveSlot(
                currentUrl = game.cartDiscArtUrl,
                cacheKey = cartDiscKey,
                alternateEsdeMediaTypes = listOf(
                    com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_PHYSICALMEDIA
                ),
                preferredRemoteUrl = mergedMeta?.cartDiscArtUrl
            ) { Result.success(null) }
        }
        val titleScreenDeferred = async(Dispatchers.IO) {
            resolveSlot(
                currentUrl = game.titleScreenUrl,
                cacheKey = titleScreenKey,
                alternateEsdeMediaTypes = listOf(
                    com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_TITLESCREENS
                ),
                preferredRemoteUrl = mergedMeta?.titleScreenUrl
            ) { Result.success(null) }
        }
        val bannerDeferred = async(Dispatchers.IO) {
            resolveSlot(
                currentUrl = game.bannerArtUrl,
                cacheKey = bannerKey,
                preferredRemoteUrl = mergedMeta?.bannerArtUrl
            ) { Result.success(null) }
        }
        val heroDeferred = async(Dispatchers.IO) {
            resolveSlot(
                currentUrl = game.heroArtUrl,
                cacheKey = heroKey,
                alternateEsdeMediaTypes = listOf(
                    com.kvn92.arcds.core.system.AppStorageLayout.ESDE_MEDIA_TITLESCREENS
                ),
                preferredRemoteUrl = mergedMeta?.heroArtUrl
            ) { fetchHeroArtUrl(game.consoleId, game.title) }
        }
        val logoDeferred = async(Dispatchers.IO) {
            resolveSlot(
                currentUrl = game.clearLogoUrl,
                cacheKey = logoKey,
                preferredRemoteUrl = mergedMeta?.clearLogoUrl
            ) { fetchClearLogoUrl(game.consoleId, game.title) }
        }
        val snapDeferred = async(Dispatchers.IO) {
            resolveSlot(
                currentUrl = game.screenshotUrl,
                cacheKey = snapKey,
                preferredRemoteUrl = mergedMeta?.screenshotUrl
            ) { fetchScreenshotUrl(game.consoleId, game.title) }
        }
        val videoDeferred = async(Dispatchers.IO) {
            if (!lbConfig.videoPreview) return@async game.videoPreviewUrl
            val existing = game.videoPreviewUrl
            if (!forceRefresh) {
                if (!existing.isNullOrBlank() && (
                        existing.startsWith("file://") ||
                            existing.startsWith("content://") ||
                            com.kvn92.arcds.data.model.LaunchBoxVideoUrlParser.isYouTubeUrl(existing)
                        )
                ) {
                    return@async existing
                }
                diskCache.findExistingEsdeVideo(esdeSystem, romStem)?.let { return@async it }
            }
            val targetRemote = mergedMeta?.videoPreviewUrl
                ?: existing?.takeIf { it.startsWith("http", ignoreCase = true) }
                ?: return@async existing
            cacheOrResolveVideoPreviewUrl(
                game = game,
                remoteUrl = targetRemote,
                forceRefresh = forceRefresh
            ) ?: existing
        }

        var resolvedBack = backDeferred.await()
        var resolvedSpine = spineDeferred.await()
        val resolvedFullWrap = fullWrapDeferred.await()

        // Automatically slice [Back | Spine | Front] from LaunchBox `Box - Full` when standalone faces are absent.
        if (lbConfig.boxFullWrapAutoSlice &&
            !resolvedFullWrap.isNullOrBlank() &&
            (resolvedBack.isNullOrBlank() || resolvedSpine.isNullOrBlank()) &&
            resolvedFullWrap.startsWith("file://")
        ) {
            val wrapFile = runCatching { java.io.File(java.net.URI(resolvedFullWrap)) }.getOrNull()
            if (wrapFile != null && wrapFile.exists()) {
                val spec = com.kvn92.arcds.data.model.ConsolePhysicalCatalog.boxSpecFor(game.consoleId)
                val sliced = LaunchBoxFullWrapSlicer.sliceWrapIntoCache(
                    fullWrapFile = wrapFile,
                    diskCache = diskCache,
                    backCacheKey = backKey,
                    spineCacheKey = spineKey,
                    boxAspectRatio = spec.aspectRatio,
                    depthToHeightRatio = spec.depthToHeightRatio,
                    needBack = resolvedBack.isNullOrBlank(),
                    needSpine = resolvedSpine.isNullOrBlank()
                )
                if (resolvedBack.isNullOrBlank()) resolvedBack = sliced.backUri
                if (resolvedSpine.isNullOrBlank()) resolvedSpine = sliced.spineUri
            }
        }

        ExtendedArtworkResult(
            boxArtUrl = boxDeferred.await(),
            heroArtUrl = heroDeferred.await(),
            clearLogoUrl = logoDeferred.await(),
            screenshotUrl = snapDeferred.await(),
            skippedCustomCount = skippedCustom.get(),
            metadata = mergedMeta,
            box3dArtUrl = box3dDeferred.await(),
            spineArtUrl = resolvedSpine,
            boxBackArtUrl = resolvedBack,
            boxFullArtUrl = resolvedFullWrap,
            cartDiscArtUrl = cartDiscDeferred.await(),
            titleScreenUrl = titleScreenDeferred.await(),
            bannerArtUrl = bannerDeferred.await(),
            launchboxDbId = lbMedia?.databaseId ?: game.launchboxDbId,
            videoPreviewUrl = videoDeferred.await()
        )
    }

    suspend fun scrapeMissingForGames(
        games: List<GameItem>,
        forceRefresh: Boolean = false,
        onGameUpdated: suspend (gameId: String, result: ExtendedArtworkResult) -> Unit,
        onProgress: (completed: Int, total: Int, currentTitle: String) -> Unit = { _, _, _ -> }
    ): ArtworkSyncSummary = coroutineScope {
        val total = games.size
        if (total == 0) {
            return@coroutineScope ArtworkSyncSummary(processed = 0, updated = 0, failed = 0)
        }

        val semaphore = Semaphore(parallelWorkers.coerceIn(1, MAX_PARALLEL_WORKERS))
        val completed = AtomicInteger(0)
        val updated = AtomicInteger(0)
        val failed = AtomicInteger(0)
        val skippedCustom = AtomicInteger(0)

        games.map { game ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    coroutineContext.ensureActive()
                    runCatching {
                        val res = syncExtendedArtworkForGame(game, forceRefresh = forceRefresh)
                        if (res.skippedCustomCount > 0) {
                            skippedCustom.addAndGet(res.skippedCustomCount)
                        }
                        val merged = res.mergeOnto(game, forceRefresh = forceRefresh)
                        val changed = res.boxArtUrl != game.boxArtUrl ||
                            res.heroArtUrl != game.heroArtUrl ||
                            res.clearLogoUrl != game.clearLogoUrl ||
                            res.screenshotUrl != game.screenshotUrl ||
                            res.box3dArtUrl != game.box3dArtUrl ||
                            res.spineArtUrl != game.spineArtUrl ||
                            res.boxBackArtUrl != game.boxBackArtUrl ||
                            res.boxFullArtUrl != game.boxFullArtUrl ||
                            res.cartDiscArtUrl != game.cartDiscArtUrl ||
                            res.titleScreenUrl != game.titleScreenUrl ||
                            res.bannerArtUrl != game.bannerArtUrl ||
                            res.videoPreviewUrl != game.videoPreviewUrl ||
                            res.launchboxDbId != game.launchboxDbId ||
                            merged != game
                        if (changed) {
                            onGameUpdated(game.id, res)
                            if (merged.boxArtUrl != null || merged.heroArtUrl != null ||
                                merged.clearLogoUrl != null || merged.screenshotUrl != null ||
                                merged.box3dArtUrl != null || merged.spineArtUrl != null ||
                                merged.boxBackArtUrl != null || merged.cartDiscArtUrl != null ||
                                merged.videoPreviewUrl != null ||
                                merged.developer != game.developer || merged.genre != game.genre ||
                                merged.rating != game.rating || merged.description != game.description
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
        if (games.isEmpty()) {
            _queueState.value = BulkScrapeQueueState(
                isRunning = false,
                mode = mode,
                total = 0,
                statusMessage = "No scanned games yet — scan a ROM folder first."
            )
            return
        }

        _queueState.value = BulkScrapeQueueState(
            isRunning = true,
            mode = mode,
            total = games.size,
            statusMessage = "Preparing artwork queue..."
        )

        activeQueueJob = scope.launch(Dispatchers.IO) {
            try {
                val lbConfig = preferencesDataSource.preferencesFlow.first().launchBoxScraperConfig
                val activeConsoleIds = games.map { it.consoleId.lowercase() }.toSet()
                if (launchBoxIndexer != null && lbConfig.autoSyncCatalog) {
                    val missingShards = activeConsoleIds.any { !launchBoxIndexer.hasShard(it) }
                    val needsVideoSchemaUpgrade = lbConfig.videoPreview && !launchBoxIndexer.isSchemaCurrent()
                    if (missingShards || needsVideoSchemaUpgrade || mode == ScrapeQueueMode.REFRESH_ALL) {
                        syncLaunchBoxCatalog(
                            targetConsoleIds = activeConsoleIds,
                            reportToQueueState = true
                        )
                    }
                }

                val targets = if (mode == ScrapeQueueMode.REFRESH_ALL) {
                    games
                } else {
                    games.filter { game ->
                        game.boxArtUrl.isNullOrBlank() ||
                            game.box3dArtUrl.isNullOrBlank() ||
                            game.spineArtUrl.isNullOrBlank() ||
                            game.boxBackArtUrl.isNullOrBlank() ||
                            game.heroArtUrl.isNullOrBlank() ||
                            game.screenshotUrl.isNullOrBlank() ||
                            game.clearLogoUrl.isNullOrBlank() ||
                            (lbConfig.videoPreview && game.videoPreviewUrl.isNullOrBlank() && game.videoUriOverride.isNullOrBlank())
                    }
                }
                if (targets.isEmpty()) {
                    _queueState.value = BulkScrapeQueueState(
                        isRunning = false,
                        mode = mode,
                        total = 0,
                        statusMessage = "All games already have cached artwork and details."
                    )
                    return@launch
                }

                _queueState.value = BulkScrapeQueueState(
                    isRunning = true,
                    mode = mode,
                    total = targets.size,
                    statusMessage = "Starting queue for ${targets.size} games..."
                )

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

    private suspend fun fetchScreenScraperMetadata(
        game: GameItem,
        username: String,
        password: String,
        devId: String,
        devPassword: String
    ): ScrapedGameMetadata? = withContext(Dispatchers.IO) {
        runCatching {
            val systemId = consoleCatalog.getSpecById(game.consoleId)?.screenScraperSystemId
                ?: BuiltInConsoleCatalog.screenScraperSystemIdFor(game.consoleId)
            val romUri = game.romUri
            val romFileName = romUri?.let {
                runCatching {
                    java.net.URLDecoder.decode(it.substringAfterLast('/'), "UTF-8")
                }.getOrDefault(it.substringAfterLast('/'))
            }?.takeIf { it.isNotBlank() && !it.startsWith("romm:") }

            val md5Hash = game.romMd5Hash?.takeIf { it.isNotBlank() }
                ?: if (romHashCalculator != null && !romUri.isNullOrBlank() && !romUri.startsWith("romm://") && !game.isStorageOffline) {
                    romHashCalculator.computeHashForUri(game.consoleId, romUri)?.also { computed ->
                        onRomHashComputed?.invoke(game.id, computed)
                    }
                } else {
                    null
                }

            if (!md5Hash.isNullOrBlank() || !romFileName.isNullOrBlank()) {
                val infoUrl = ScreenScraperJsonParser.buildJeuInfosUrl(
                    username = username,
                    password = password,
                    devId = devId,
                    devPassword = devPassword,
                    systemId = systemId,
                    md5Hash = md5Hash,
                    romFileName = romFileName
                )
                executeScreenScraperJson(infoUrl)?.let { return@runCatching it }
            }

            val searchUrl = ScreenScraperJsonParser.buildJeuRechercheUrl(
                username = username,
                password = password,
                devId = devId,
                devPassword = devPassword,
                systemId = systemId,
                queryTitle = game.title
            )
            executeScreenScraperJson(searchUrl)
        }.getOrNull()
    }

    private fun executeScreenScraperJson(url: String): ScrapedGameMetadata? = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .get()
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            ScreenScraperJsonParser.parseGameInfo(response.body?.string().orEmpty())
        }
    }.getOrNull()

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
        private const val MAX_VIDEO_BYTES = 48L * 1024L * 1024L
        private const val USER_AGENT = "ArcDS-Android"
        private const val DEFAULT_PARALLEL_WORKERS = 4
        private const val MAX_PARALLEL_WORKERS = 8
    }
}
