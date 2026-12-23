package com.kvn92.androidfrontend.data.remote.impl

import com.kvn92.androidfrontend.core.cache.ArtworkCacheStats
import com.kvn92.androidfrontend.core.cache.ArtworkDiskCache
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.remote.ArtworkScraper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicInteger

data class ArtworkSyncSummary(
    val processed: Int,
    val updated: Int,
    val failed: Int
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
 * Layered offline-first artwork pipeline:
 * 1) Local offline disk cache (`ArtworkDiskCache`)
 * 2) Existing HTTP artwork URL (e.g., future RomM sync)
 * 3) Libretro Thumbnails public CDN (zero API key required)
 * 4) Optional SteamGridDB v2 API when user provides a key in Settings
 */
class LayeredArtworkScraper(
    private val httpClient: OkHttpClient,
    private val diskCache: ArtworkDiskCache,
    private val consoleCatalog: BuiltInConsoleCatalog,
    private val preferencesDataSource: LauncherPreferencesDataSource
) : ArtworkScraper {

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
        diskCache.clear()
    }

    suspend fun cacheStats(): ArtworkCacheStats = diskCache.stats()

    /**
     * Resolves and caches missing box/hero art for one game, returning `(boxArtUri, heroArtUri)`.
     */
    suspend fun syncArtworkForGame(game: GameItem): Pair<String?, String?> {
        val boxKey = "box:${game.id}"
        val heroKey = "hero:${game.id}"

        val boxUri = when {
            isLocalUriAvailable(game.boxArtUrl, boxKey) ->
                game.boxArtUrl ?: diskCache.getCachedUri(boxKey)
            !game.boxArtUrl.isNullOrBlank() && game.boxArtUrl.startsWith("http") ->
                cacheArtworkLocally(game.boxArtUrl, boxKey).getOrNull()
            else -> {
                diskCache.getCachedUri(boxKey) ?: fetchBoxArtUrl(game.consoleId, game.title)
                    .getOrNull()
                    ?.let { url -> cacheArtworkLocally(url, boxKey).getOrNull() }
            }
        }

        val heroUri = when {
            isLocalUriAvailable(game.heroArtUrl, heroKey) ->
                game.heroArtUrl ?: diskCache.getCachedUri(heroKey)
            !game.heroArtUrl.isNullOrBlank() && game.heroArtUrl.startsWith("http") ->
                cacheArtworkLocally(game.heroArtUrl, heroKey).getOrNull()
            else -> {
                diskCache.getCachedUri(heroKey) ?: fetchHeroArtUrl(game.consoleId, game.title)
                    .getOrNull()
                    ?.let { url -> cacheArtworkLocally(url, heroKey).getOrNull() }
            }
        }

        return boxUri to heroUri
    }

    suspend fun scrapeMissingForGames(
        games: List<GameItem>,
        onGameUpdated: suspend (gameId: String, boxArtUri: String?, heroArtUri: String?) -> Unit,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> }
    ): ArtworkSyncSummary = coroutineScope {
        val targets = games.filter { !it.isPreviewPlaceholder }
        val total = targets.size
        if (total == 0) {
            return@coroutineScope ArtworkSyncSummary(processed = 0, updated = 0, failed = 0)
        }

        val semaphore = Semaphore(3)
        val completed = AtomicInteger(0)
        val updated = AtomicInteger(0)
        val failed = AtomicInteger(0)

        targets.map { game ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    runCatching {
                        val (newBox, newHero) = syncArtworkForGame(game)
                        if (newBox != game.boxArtUrl || newHero != game.heroArtUrl) {
                            onGameUpdated(game.id, newBox, newHero)
                            if (newBox != null || newHero != null) {
                                updated.incrementAndGet()
                            }
                        }
                    }.onFailure {
                        failed.incrementAndGet()
                    }
                    onProgress(completed.incrementAndGet(), total)
                }
            }
        }.awaitAll()

        ArtworkSyncSummary(
            processed = total,
            updated = updated.get(),
            failed = failed.get()
        )
    }

    private fun isLocalUriAvailable(currentUrl: String?, cacheKey: String): Boolean {
        if (!currentUrl.isNullOrBlank() && currentUrl.startsWith("file://")) {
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
            val body = response.body?.string().orEmpty()
            val data = JSONObject(body).optJSONArray("data") ?: return null
            if (data.length() == 0) return null
            data.optJSONObject(0)?.optInt("id", -1)?.takeIf { it > 0 } ?: return null
        }

        val assetReq = Request.Builder()
            .url("https://www.steamgriddb.com/api/v2/$endpoint/game/$sgdbGameId")
            .header("Authorization", "Bearer $apiKey")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        return httpClient.newCall(assetReq).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string().orEmpty()
            val data = JSONObject(body).optJSONArray("data") ?: return null
            if (data.length() == 0) return null
            data.optJSONObject(0)?.optString("url")?.takeIf { it.startsWith("http") }
        }
    }

    companion object {
        private const val MAX_IMAGE_BYTES = 10 * 1024 * 1024
        private const val USER_AGENT = "ConsoleFrontEnd-Android"
    }
}
