package com.kvn92.arcds.data.remote.impl

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.kvn92.arcds.core.cache.ArtworkDiskCache
import com.kvn92.arcds.core.system.AppStorageLayout
import com.kvn92.arcds.core.system.EsdeNaming
import com.kvn92.arcds.core.system.StorageUriUtils
import com.kvn92.arcds.core.json.SimpleJson
import com.kvn92.arcds.core.json.arr
import com.kvn92.arcds.core.json.boolVal
import com.kvn92.arcds.core.json.doubleVal
import com.kvn92.arcds.core.json.intVal
import com.kvn92.arcds.core.json.longVal
import com.kvn92.arcds.core.json.obj
import com.kvn92.arcds.core.json.str
import com.kvn92.arcds.data.local.LauncherPreferencesDataSource
import com.kvn92.arcds.data.local.dao.ConsoleDao
import com.kvn92.arcds.data.local.dao.GameDao
import com.kvn92.arcds.data.local.dao.deleteByIds
import com.kvn92.arcds.data.local.dao.deleteCloudGamesExcept
import com.kvn92.arcds.data.local.entity.ConsoleEntity
import com.kvn92.arcds.data.local.entity.GameEntity
import com.kvn92.arcds.data.model.ConsoleInfo
import com.kvn92.arcds.data.model.DownloadQueuePolicy
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.RommAuthMode
import com.kvn92.arcds.data.remote.RommAuthHelper
import com.kvn92.arcds.data.remote.RommClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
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

data class ResumableRomDownloadResult(
    val localUri: String,
    val totalBytes: Long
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

    fun hasExplicitScheme(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
    }

    fun alternateSchemeUrl(url: String): String? {
        val trimmed = url.trim().trimEnd('/')
        return when {
            trimmed.startsWith("http://", ignoreCase = true) -> "https://${trimmed.substring(7)}"
            trimmed.startsWith("https://", ignoreCase = true) -> "http://${trimmed.substring(8)}"
            else -> null
        }
    }

    fun isIpv4Address(host: String): Boolean {
        val parts = host.split('.')
        if (parts.size != 4) return false
        return parts.all { part ->
            part.isNotEmpty() && part.length <= 3 && part.all { it in '0'..'9' } && part.toInt() in 0..255
        }
    }

    fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim()
            .let { if (it.startsWith("//")) it.substring(2) else it }
            .trimEnd('/')
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("http://", ignoreCase = true)) {
            val rest = trimmed.substring(7)
            return if (rest.isBlank()) "" else "http://$rest"
        }
        if (trimmed.startsWith("https://", ignoreCase = true)) {
            val rest = trimmed.substring(8)
            return if (rest.isBlank()) "" else "https://$rest"
        }

        val authority = trimmed.substringBefore('/')
        val host: String
        val port: Int?
        val isIpv6: Boolean
        if (authority.startsWith("[")) {
            val closeIdx = authority.indexOf(']')
            if (closeIdx > 0) {
                host = authority.substring(0, closeIdx + 1)
                isIpv6 = true
                val afterBracket = authority.substring(closeIdx + 1)
                port = if (afterBracket.startsWith(":")) {
                    afterBracket.substring(1).takeIf { p -> p.isNotEmpty() && p.all { it in '0'..'9' } }?.toIntOrNull()
                } else {
                    null
                }
            } else {
                host = authority
                isIpv6 = true
                port = null
            }
        } else {
            isIpv6 = false
            val colonIdx = authority.lastIndexOf(':')
            val candidatePort = if (colonIdx in 1 until authority.lastIndex) {
                authority.substring(colonIdx + 1)
            } else {
                null
            }
            if (candidatePort != null && candidatePort.all { it in '0'..'9' } && candidatePort.toIntOrNull() != null) {
                host = authority.substring(0, colonIdx)
                port = candidatePort.toIntOrNull()
            } else {
                host = authority
                port = null
            }
        }

        val scheme = when {
            port == 443 || port == 8443 -> "https"
            port == 80 -> "http"
            isIpv6 ||
                isIpv4Address(host) ||
                host.equals("localhost", ignoreCase = true) ||
                !host.contains('.') ||
                host.endsWith(".local", ignoreCase = true) ||
                host.endsWith(".lan", ignoreCase = true) ||
                host.endsWith(".home", ignoreCase = true) ||
                host.endsWith(".home.arpa", ignoreCase = true) ||
                host.endsWith(".internal", ignoreCase = true) ||
                host.endsWith(".localhost", ignoreCase = true) ||
                port != null -> "http"
            else -> "https"
        }
        return "$scheme://$trimmed"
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
        canonicalConsoleId: String,
        preferSmallCover: Boolean = true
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
            parseSingleRomMap(obj, baseUrl, canonicalConsoleId, preferSmallCover = preferSmallCover)
        }
        return RommRomsPage(items = parsed, total = total)
    }

    @Suppress("UNCHECKED_CAST")
    fun parseSingleRomMap(
        obj: Map<String, Any?>,
        baseUrl: String,
        canonicalConsoleId: String,
        preferSmallCover: Boolean = true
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
        val smallCoverPath = obj.str("path_cover_small")
            ?: obj.str("path_cover_large")
            ?: obj.str("url_cover")
        val largeCoverPath = obj.str("path_cover_large")
            ?: obj.str("url_cover")
            ?: obj.str("path_cover_small")
        val smallCoverUrl = resolveAssetUrl(baseUrl, smallCoverPath)
        val largeCoverUrl = resolveAssetUrl(baseUrl, largeCoverPath)
        val boxCoverUrl = if (preferSmallCover) smallCoverUrl else largeCoverUrl

        val metadatum = obj.obj("metadatum")
        val rawReleaseEpoch = metadatum?.longVal("first_release_date")
            ?: obj.longVal("first_release_date")
        val releaseYear = rawReleaseEpoch?.let { epoch ->
            val epochSeconds = if (abs(epoch) > 10_000_000_000L) epoch / 1000L else epoch
            runCatching {
                Instant.ofEpochSecond(epochSeconds).atZone(ZoneOffset.UTC).year
            }.getOrNull()?.takeIf { it in 1950..2100 }
        }

        val genre = (metadatum?.arr("genres") ?: obj.arr("genres")).orEmpty()
            .mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotEmpty) }
            .distinct()
            .take(2)
            .joinToString(" / ")
            .takeIf { it.isNotEmpty() }
            ?: metadatum?.str("genre")?.trim()?.takeIf { it.isNotEmpty() }

        val companies = (metadatum?.arr("companies") ?: obj.arr("companies")).orEmpty()
            .mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotEmpty) }
        val developer = metadatum?.str("developer")?.trim()?.takeIf { it.isNotEmpty() }
            ?: companies.getOrNull(0)
        val publisher = metadatum?.str("publisher")?.trim()?.takeIf { it.isNotEmpty() }
            ?: companies.getOrNull(1)
            ?: companies.getOrNull(0)

        val players = (metadatum?.str("player_count") ?: obj.str("player_count"))
            ?.trim()?.takeIf { it.isNotEmpty() }
            ?: (metadatum?.arr("game_modes") ?: obj.arr("game_modes")).orEmpty()
                .mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotEmpty) }
                .firstOrNull()

        val rawRating = metadatum?.doubleVal("average_rating") ?: obj.doubleVal("average_rating")
        val rating = normalizeRommRating(rawRating)

        val igdbMeta = obj.obj("igdb_metadata")
        val ssMeta = obj.obj("ss_metadata")
        val rawMetacritic = metadatum?.doubleVal("metacritic")
            ?: metadatum?.doubleVal("metacritic_rating")
            ?: metadatum?.doubleVal("metacritic_score")
            ?: obj.doubleVal("metacritic")
            ?: obj.doubleVal("metacritic_rating")
            ?: igdbMeta?.doubleVal("aggregated_rating")
        val metacriticScore = normalizeMetacriticScore(rawMetacritic)

        val rawScreenshot = (obj.arr("url_screenshots")
            ?: obj.arr("path_screenshots")
            ?: metadatum?.arr("screenshots")
            ?: igdbMeta?.arr("screenshots")
            ?: ssMeta?.arr("screenshots")).orEmpty()
            .firstNotNullOfOrNull { item ->
                when (item) {
                    is String -> item.trim().takeIf { it.isNotEmpty() }
                    is Map<*, *> -> (item["url"] as? String ?: item["path"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
                    else -> null
                }
            }
            ?: obj.str("url_screenshot")
            ?: obj.str("path_screenshot")
        val screenshotUrl = resolveAssetUrl(baseUrl, rawScreenshot)

        val rawVideo = obj.str("url_video")
            ?: obj.str("path_video")
            ?: obj.str("video_url")
            ?: metadatum?.str("video_url")
            ?: ssMeta?.str("video_url")
        val videoPreviewUrl = resolveAssetUrl(baseUrl, rawVideo)

        val rawFanart = obj.str("url_fanart")
            ?: obj.str("path_fanart")
            ?: obj.str("url_hero")
            ?: obj.str("path_hero")
        val heroArtUrl = resolveAssetUrl(baseUrl, rawFanart) ?: largeCoverUrl

        val rawBox3d = obj.str("url_box3d")
            ?: obj.str("path_box3d")
            ?: ssMeta?.str("box_3d_url")
        val box3dArtUrl = resolveAssetUrl(baseUrl, rawBox3d)

        val rawSpine = obj.str("url_spine")
            ?: obj.str("path_spine")
            ?: ssMeta?.str("box_2d_side_url")
        val spineArtUrl = resolveAssetUrl(baseUrl, rawSpine)

        val multi = obj.boolVal("multi") ?: false
        val gameItem = GameItem(
            id = "romm_$romId",
            consoleId = canonicalConsoleId,
            title = title,
            romUri = buildCloudRomUri(romId, fileName),
            boxArtUrl = boxCoverUrl,
            heroArtUrl = heroArtUrl,
            screenshotUrl = screenshotUrl,
            box3dArtUrl = box3dArtUrl,
            spineArtUrl = spineArtUrl,
            videoPreviewUrl = videoPreviewUrl,
            description = summary.ifBlank { "Hosted on RomM • $fileName" },
            releaseYear = releaseYear,
            developer = developer,
            publisher = publisher,
            genre = genre,
            players = players,
            rating = rating,
            metacriticScore = metacriticScore
        )
        return RommRomRecord(
            romId = romId,
            fileName = fileName,
            multi = multi,
            gameItem = gameItem
        )
    }

    fun normalizeRommRating(rawRating: Double?): Float? {
        if (rawRating == null || !rawRating.isFinite() || rawRating <= 0.0) return null
        val outOfFive = if (rawRating > 5.0) (rawRating / 20.0) else rawRating
        return (kotlin.math.round(outOfFive.coerceIn(0.0, 5.0) * 10.0) / 10.0).toFloat()
            .takeIf { it > 0f }
    }

    fun normalizeMetacriticScore(rawScore: Double?): Int? {
        if (rawScore == null || !rawScore.isFinite() || rawScore <= 0.0) return null
        val scaled = if (rawScore <= 10.0) rawScore * 10.0 else rawScore
        return kotlin.math.round(scaled).toInt().coerceIn(1, 100)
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
    private var hadExplicitScheme: Boolean = true

    @Volatile
    private var username: String = ""

    @Volatile
    private var password: String = ""

    @Volatile
    private var apiToken: String = ""

    @Volatile
    private var authMode: RommAuthMode = RommAuthMode.ACCOUNT

    @Volatile
    private var oauthAccessToken: String? = null

    @Volatile
    private var oauthRefreshToken: String? = null

    @Volatile
    private var lastPlatformMap: Map<String, RommPlatformRecord> = emptyMap()

    @Volatile
    private var priorityConsoleId: String? = null

    private val consoleSyncMutexes = java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.sync.Mutex>()

    private val _platformsState = MutableStateFlow<List<RommPlatformRecord>>(emptyList())
    val platformsState: StateFlow<List<RommPlatformRecord>> = _platformsState.asStateFlow()

    private val _downloadState = MutableStateFlow<RommDownloadState>(RommDownloadState.Idle)
    val downloadState: StateFlow<RommDownloadState> = _downloadState.asStateFlow()

    fun setPriorityConsoleId(consoleId: String?) {
        priorityConsoleId = consoleId
    }

    fun resolvedBaseUrl(): String = baseUrl

    fun isRommHostUrl(url: String): Boolean {
        val base = baseUrl.trimEnd('/')
        if (base.isEmpty()) return false
        if (!url.startsWith(base, ignoreCase = true)) return false
        if (url.length == base.length) return true
        val next = url[base.length]
        return next == '/' || next == '?' || next == '#'
    }

    fun applyImageAuthHeaders(builder: Request.Builder) {
        builder.header("User-Agent", USER_AGENT)
        when (authMode) {
            RommAuthMode.API_TOKEN -> {
                val token = apiToken
                if (token.isNotBlank()) {
                    builder.header("Authorization", "Bearer $token")
                }
            }
            RommAuthMode.ACCOUNT -> {
                val oauth = oauthAccessToken
                if (!oauth.isNullOrBlank()) {
                    builder.header("Authorization", "Bearer $oauth")
                } else if (username.isNotBlank() && password.isNotBlank()) {
                    builder.header(
                        "Authorization",
                        RommAuthHelper.buildBasicAuthHeader(username, password)
                    )
                }
            }
        }
    }

    fun refreshAuthForInterceptor(): Boolean =
        canAttemptOAuthFallback() && refreshOrAcquireOAuthToken()

    override suspend fun configure(baseUrl: String, readOnlyApiToken: String) {
        val cleanToken = readOnlyApiToken.trim()
        configure(
            baseUrl = baseUrl,
            username = username,
            password = password,
            readOnlyApiToken = cleanToken,
            authMode = if (cleanToken.isNotEmpty()) RommAuthMode.API_TOKEN else RommAuthMode.ACCOUNT
        )
    }

    override suspend fun configure(
        baseUrl: String,
        username: String,
        password: String,
        readOnlyApiToken: String,
        authMode: RommAuthMode
    ) {
        val normalized = RommJsonParser.normalizeBaseUrl(baseUrl)
        val urlChanged = !normalized.equals(this.baseUrl, ignoreCase = true)
        this.hadExplicitScheme = RommJsonParser.hasExplicitScheme(baseUrl)
        this.baseUrl = normalized
        this.username = username.trim()
        this.password = password
        this.apiToken = readOnlyApiToken.trim()
        this.authMode = authMode
        this.oauthAccessToken = null
        this.oauthRefreshToken = null
        if (urlChanged) {
            this.lastPlatformMap = emptyMap()
            this._platformsState.value = emptyList()
        }
    }

    override suspend fun ping(): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val primaryUrl = requireBaseUrl()
            try {
                pingAt(primaryUrl)
            } catch (primaryErr: Throwable) {
                val canTryAlternate = !hadExplicitScheme && (
                    primaryErr is IOException ||
                        (primaryErr is RommHttpException && (primaryErr.code == 400 || primaryErr.code == 497))
                    )
                val fallbackUrl = if (canTryAlternate) {
                    RommJsonParser.alternateSchemeUrl(primaryUrl)
                } else {
                    null
                }
                if (fallbackUrl == null) {
                    throw primaryErr
                }
                this@HttpRommClient.baseUrl = fallbackUrl
                try {
                    pingAt(fallbackUrl)
                } catch (fallbackErr: Throwable) {
                    if (fallbackErr is RommHttpException && (fallbackErr.code == 401 || fallbackErr.code == 403)) {
                        // Server responded on the alternate scheme; keep it so we report the real auth error.
                        throw fallbackErr
                    }
                    this@HttpRommClient.baseUrl = primaryUrl
                    throw primaryErr
                }
            }
        }
    }

    private fun pingAt(targetBaseUrl: String): Boolean {
        val prevBase = this.baseUrl
        this.baseUrl = targetBaseUrl
        return try {
            withAuthedResponse({ authedRequest("$targetBaseUrl/api/platforms").get() }) { response ->
                when (response.code) {
                    in 200..299 -> true
                    401 -> throw RommHttpException(401, authErrorMessage401())
                    403 -> throw RommHttpException(403, authErrorMessage403())
                    else -> throw RommHttpException(
                        response.code,
                        "RomM server returned HTTP ${response.code}."
                    )
                }
            }
        } catch (err: Throwable) {
            this.baseUrl = prevBase
            throw err
        }
    }

    private class RommHttpException(val code: Int, message: String) : IllegalStateException(message)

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
        downloadRomResumable(
            romId = romId,
            targetFolderUri = targetFolderUri,
            existingPartFilePath = null,
            onProgress = { _, _, _ -> }
        ).map { it.localUri }

    suspend fun downloadRomResumable(
        romId: String,
        targetFolderUri: String,
        existingPartFilePath: String?,
        onProgress: suspend (bytesDownloaded: Long, totalBytes: Long, partFilePath: String?) -> Unit
    ): Result<ResumableRomDownloadResult> = withContext(Dispatchers.IO) {
        _downloadState.value = RommDownloadState.Downloading("Preparing download...", 0f)
        try {
            val url = requireBaseUrl()
            val detail = fetchRomDetail(romId)
            val fileName = detail.fileName
            val title = detail.title
            val folderSlug = consoleCatalog.esdeFolderForConsoleId(detail.consoleId)
            val encodedName = LibretroThumbnailUrlBuilder.encodePathSegment(fileName)
            val downloadUrl = "$url/api/roms/$romId/content/$encodedName"

            val isDirectFile = StorageUriUtils.isFileUri(targetFolderUri)
            var directSystemDir: File? = null
            var safSystemDir: DocumentFile? = null
            val partFile: File

            if (isDirectFile) {
                val rootDir = StorageUriUtils.fileFromUriString(targetFolderUri)
                    ?: error("Default ROM folder path is invalid.")
                if (!rootDir.exists() && !rootDir.mkdirs()) {
                    error("Could not create ${rootDir.absolutePath}. Check storage access in Settings.")
                }
                if (!rootDir.canWrite()) {
                    error("No write permission for ${rootDir.absolutePath}. Check storage access in Settings.")
                }
                val sysDir = File(rootDir, folderSlug).apply { mkdirs() }
                directSystemDir = sysDir
                val existing = existingPartFilePath?.let(::File)
                    ?.takeIf { it.parentFile?.exists() == true }
                partFile = existing ?: File(sysDir, "$fileName.part")
            } else {
                val rootUri = Uri.parse(targetFolderUri)
                val rootDoc = DocumentFile.fromTreeUri(context, rootUri)
                    ?: error("Selected ROM folder could not be opened. Re-select it in Settings.")
                if (!rootDoc.canWrite()) {
                    error("No write permission for the ROM folder. Re-select it in Settings.")
                }
                safSystemDir = rootDoc.findFile(folderSlug)?.takeIf { it.isDirectory }
                    ?: rootDoc.createDirectory(folderSlug)
                    ?: error("Could not create the '$folderSlug' subfolder in your ROM directory.")
                val stagingDir = File(context.cacheDir, "rom_dl_parts").apply { mkdirs() }
                val existing = existingPartFilePath?.let(::File)?.takeIf {
                    runCatching { it.parentFile?.canonicalPath == stagingDir.canonicalPath }.getOrDefault(false)
                }
                partFile = existing ?: File(stagingDir, "${romId}_${fileName.hashCode().toUInt()}.part")
            }

            val finalBytes = downloadToPartFileWithRange(
                downloadUrl = downloadUrl,
                title = title,
                partFile = partFile,
                onProgress = onProgress
            )

            val localUri = if (isDirectFile) {
                val targetFile = File(directSystemDir!!, fileName)
                if (targetFile.exists()) targetFile.delete()
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }
                StorageUriUtils.fileToUriString(targetFile)
            } else {
                val sysDir = safSystemDir!!
                sysDir.findFile(fileName)?.takeIf { it.isFile }?.delete()
                val targetDoc = sysDir.createFile("application/octet-stream", fileName)
                    ?: error("Could not create '$fileName' inside '$folderSlug'.")
                val copiedOk = runCatching {
                    context.contentResolver.openOutputStream(targetDoc.uri)?.use { output ->
                        partFile.inputStream().use { input ->
                            input.copyTo(output, bufferSize = 32 * 1024)
                            output.flush()
                        }
                    } ?: error("Could not write to '$fileName' in your ROM folder.")
                    true
                }.getOrElse { err ->
                    runCatching { targetDoc.delete() }
                    throw err
                }
                if (copiedOk) {
                    runCatching { partFile.delete() }
                }
                targetDoc.uri.toString()
            }

            _downloadState.value = RommDownloadState.Idle
            Result.success(ResumableRomDownloadResult(localUri = localUri, totalBytes = finalBytes))
        } catch (cancel: CancellationException) {
            // Preserve .part file on pause/cancellation so resume continues where it left off.
            _downloadState.value = RommDownloadState.Idle
            throw cancel
        } catch (err: Throwable) {
            _downloadState.value = RommDownloadState.Error(err.message ?: "RomM download failed.")
            Result.failure(err)
        }
    }

    private suspend fun downloadToPartFileWithRange(
        downloadUrl: String,
        title: String,
        partFile: File,
        onProgress: suspend (bytesDownloaded: Long, totalBytes: Long, partFilePath: String?) -> Unit
    ): Long {
        var didRetryAfter416 = false
        var didRetryAfter401 = false
        while (true) {
            val existingOffset = if (partFile.exists()) partFile.length().coerceAtLeast(0L) else 0L
            val reqBuilder = authedRequest(downloadUrl).get()
            if (existingOffset > 0L) {
                reqBuilder.header("Range", "bytes=$existingOffset-")
            }
            val call = httpClient.newCall(reqBuilder.build())
            val cancelHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
                if (cause != null) call.cancel()
            }
            try {
                call.execute().use { response ->
                    val code = response.code
                    if (code == 416 && existingOffset > 0L && !didRetryAfter416) {
                        didRetryAfter416 = true
                        runCatching { partFile.delete() }
                        return@use
                    }
                    if (code == 401 && !didRetryAfter401 && canAttemptOAuthFallback()) {
                        didRetryAfter401 = true
                        if (refreshOrAcquireOAuthToken()) {
                            return@use
                        }
                    }
                    if (code != 200 && code != 206) {
                        when (code) {
                            401 -> error(authErrorMessage401())
                            403 -> error(authErrorMessage403("download ROMs"))
                            else -> error("RomM download failed (HTTP $code).")
                        }
                    }
                    val body = response.body ?: error("RomM returned an empty ROM file.")
                    val append = code == 206 && existingOffset > 0L
                    var copied = if (append) existingOffset else 0L
                    val totalBytes = if (append) {
                        DownloadQueuePolicy.parseContentRangeTotal(response.header("Content-Range"))
                            ?: body.contentLength().takeIf { it > 0L }?.let { existingOffset + it }
                            ?: -1L
                    } else {
                        body.contentLength()
                    }

                    onProgress(copied, totalBytes, partFile.absolutePath)
                    FileOutputStream(partFile, append).use { output ->
                        body.byteStream().use { input ->
                            val buffer = ByteArray(32 * 1024)
                            var bytesSinceReport = 0L
                            var lastPct = if (totalBytes > 0L) ((copied * 100L) / totalBytes).toInt() else -1
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                copied += read
                                bytesSinceReport += read
                                val pct = if (totalBytes > 0L) ((copied * 100L) / totalBytes).toInt() else -1
                                if (pct != lastPct || bytesSinceReport >= 256L * 1024L) {
                                    lastPct = pct
                                    bytesSinceReport = 0L
                                    if (totalBytes > 0L) {
                                        _downloadState.value = RommDownloadState.Downloading(
                                            title = title,
                                            progressFraction = (copied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                        )
                                    }
                                    onProgress(copied, totalBytes, partFile.absolutePath)
                                }
                            }
                            output.flush()
                        }
                    }
                    val resolvedTotal = if (totalBytes > 0L) maxOf(totalBytes, copied) else copied
                    onProgress(copied, resolvedTotal, partFile.absolutePath)
                    return resolvedTotal
                }
            } catch (ioe: IOException) {
                if (!currentCoroutineContext().isActive) {
                    throw CancellationException("Download paused", ioe)
                }
                throw ioe
            } finally {
                cancelHandle?.dispose()
            }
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
     * Fetches `/api/platforms` only (<150ms) so the RomM 3D carousel populates immediately
     * before individual console ROM lists are pulled.
     */
    suspend fun refreshPlatformsOnly(consoleDao: ConsoleDao? = null): Result<List<ConsoleInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val platforms = fetchPlatformRecords()
                lastPlatformMap = platforms.associateBy { it.remoteId }
                _platformsState.value = platforms
                if (consoleDao != null) {
                    cleanupLegacyRommConsoleRows(consoleDao)
                    val existingById = consoleDao.getAllOnce().associateBy { it.id }
                    val newCustom = platforms.mapNotNull { platform ->
                        val info = platform.consoleInfo
                        if (info.id.startsWith("romm_") && info.id !in existingById) {
                            ConsoleEntity(
                                id = info.id,
                                name = info.name,
                                shortName = info.shortName,
                                releaseYear = info.releaseYear,
                                manufacturer = info.manufacturer,
                                bio = info.bio,
                                photoUrl = info.photoUrl,
                                logoUrl = info.logoUrl,
                                romFolderUri = null,
                                gameCount = 0
                            )
                        } else {
                            null
                        }
                    }
                    if (newCustom.isNotEmpty()) {
                        consoleDao.upsertAll(newCustom)
                    }
                }
                platforms.map { it.consoleInfo }
            }
        }

    /**
     * Immediately fetches and commits a single console's ROM rows into Room so opening
     * a RomM console folder prioritizes that platform ahead of any background library sync.
     */
    suspend fun syncConsoleToRoom(
        consoleId: String,
        consoleDao: ConsoleDao,
        gameDao: GameDao
    ): Result<Int> = withContext(Dispatchers.IO) {
        priorityConsoleId = consoleId
        val mutex = consoleSyncMutexes.computeIfAbsent(consoleId) { kotlinx.coroutines.sync.Mutex() }
        try {
            mutex.lock()
            runCatching {
                val platforms = _platformsState.value.ifEmpty {
                    fetchPlatformRecords().also { records ->
                        lastPlatformMap = records.associateBy { it.remoteId }
                        _platformsState.value = records
                    }
                }
                val matching = platforms.filter { it.consoleInfo.id == consoleId }
                if (matching.isEmpty()) {
                    return@runCatching 0
                }
                cleanupLegacyRommConsoleRows(consoleDao)

                val existingConsoleGames = gameDao.getByConsoleOnce(consoleId)
                val existingById = existingConsoleGames.associateBy { it.id }
                val existingLocalUris = existingConsoleGames
                    .filter {
                        !it.romUri.isNullOrBlank() &&
                            it.romUri.startsWith("romm://").not() &&
                            it.storageSource != com.kvn92.arcds.data.model.GameStorageSource.CLOUD
                    }
                    .mapTo(HashSet()) { it.romUri!! }

                val cloudGamesToUpsert = LinkedHashMap<String, GameEntity>()
                val migratedLocalGames = LinkedHashMap<String, GameEntity>()
                for (platform in matching) {
                    val romRecords = fetchAllRomRecordsForPlatform(
                        platformId = platform.remoteId,
                        canonicalConsoleId = platform.consoleInfo.id
                    )
                    for (record in romRecords) {
                        val entity = buildCloudGameEntity(
                            record = record,
                            existingById = existingById,
                            existingLocalUris = existingLocalUris,
                            migratedLocalGames = migratedLocalGames
                        )
                        cloudGamesToUpsert[entity.id] = entity
                    }
                }

                if (migratedLocalGames.isNotEmpty()) {
                    gameDao.upsertAll(migratedLocalGames.values.toList())
                }
                if (cloudGamesToUpsert.isNotEmpty()) {
                    gameDao.upsertAll(cloudGamesToUpsert.values.toList())
                }
                val staleIds = existingConsoleGames
                    .filter {
                        (it.romUri?.startsWith("romm://") == true ||
                            it.storageSource == com.kvn92.arcds.data.model.GameStorageSource.CLOUD) &&
                            it.id !in cloudGamesToUpsert
                    }
                    .map { it.id }
                if (staleIds.isNotEmpty()) {
                    gameDao.deleteByIds(staleIds)
                }
                cloudGamesToUpsert.size
            }
        } finally {
            if (mutex.isLocked) {
                mutex.unlock()
            }
            consoleSyncMutexes.remove(consoleId, mutex)
        }
    }

    /**
     * Pulls all RomM platforms and ROMs progressively console-by-console (prioritizing whichever
     * console the user is currently viewing/opening) while strictly preserving local SAF paths,
     * favorites, play time, and last-played timestamps.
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
            _platformsState.value = platforms
            cleanupLegacyRommConsoleRows(consoleDao)

            val existingGames = gameDao.getAllOnce()
            val existingById = existingGames.associateBy { it.id }
            val existingLocalUris = existingGames
                .filter {
                    !it.romUri.isNullOrBlank() &&
                        it.romUri.startsWith("romm://").not() &&
                        it.storageSource != com.kvn92.arcds.data.model.GameStorageSource.CLOUD
                }
                .mapTo(HashSet()) { it.romUri!! }
            val existingConsoles = consoleDao.getAllOnce()
            val existingConsolesById = existingConsoles.associateBy { it.id }

            val allSyncedCloudIds = HashSet<String>()
            val remaining = platforms.toMutableList()
            var completedCount = 0

            while (remaining.isNotEmpty()) {
                val next = priorityConsoleId?.let { pid ->
                    remaining.firstOrNull { it.consoleInfo.id == pid }
                } ?: remaining.first()
                remaining.remove(next)
                completedCount++
                onProgress("Syncing ${next.consoleInfo.name} ($completedCount/${platforms.size})...")

                val romRecords = fetchAllRomRecordsForPlatform(
                    platformId = next.remoteId,
                    canonicalConsoleId = next.consoleInfo.id
                )
                val platformCloud = LinkedHashMap<String, GameEntity>(romRecords.size)
                val platformMigrated = LinkedHashMap<String, GameEntity>()
                for (record in romRecords) {
                    val entity = buildCloudGameEntity(
                        record = record,
                        existingById = existingById,
                        existingLocalUris = existingLocalUris,
                        migratedLocalGames = platformMigrated
                    )
                    platformCloud[entity.id] = entity
                    allSyncedCloudIds.add(entity.id)
                }
                if (platformMigrated.isNotEmpty()) {
                    gameDao.upsertAll(platformMigrated.values.toList())
                }
                if (platformCloud.isNotEmpty()) {
                    gameDao.upsertAll(platformCloud.values.toList())
                }
            }

            if (allSyncedCloudIds.isNotEmpty()) {
                gameDao.deleteCloudGamesExcept(allSyncedCloudIds)
            } else {
                gameDao.deleteAllCloudGames()
            }

            // Recompute local-only console counts and strip any polluted remote HTTP(S) logos on built-in consoles.
            val localCountsByConsole = gameDao.getAllOnce()
                .filter {
                    it.romUri?.startsWith("romm://") != true &&
                        it.storageSource != com.kvn92.arcds.data.model.GameStorageSource.CLOUD
                }
                .groupingBy { it.consoleId }
                .eachCount()

            val consoleUpdates = LinkedHashMap<String, ConsoleEntity>()
            for (existing in existingConsoles) {
                if (existing.id in LEGACY_UNMAPPED_ROMM_CONSOLE_IDS) continue
                val isBuiltIn = consoleCatalog.getSpecById(existing.id) != null
                val cleanedLogo = existing.logoUrl?.takeUnless {
                    isBuiltIn && com.kvn92.arcds.core.system.LibraryQueryEngine.isRemoteHttpUrl(it)
                }
                val localCount = localCountsByConsole[existing.id] ?: 0
                if (cleanedLogo != existing.logoUrl || localCount != existing.gameCount) {
                    consoleUpdates[existing.id] = existing.copy(
                        logoUrl = cleanedLogo,
                        gameCount = localCount
                    )
                }
            }

            // Only store metadata rows for unmapped custom `romm_*` platforms (with gameCount = 0).
            for (platform in platforms) {
                val info = platform.consoleInfo
                if (info.id.startsWith("romm_") && info.id !in existingConsolesById) {
                    consoleUpdates[info.id] = ConsoleEntity(
                        id = info.id,
                        name = info.name,
                        shortName = info.shortName,
                        releaseYear = info.releaseYear,
                        manufacturer = info.manufacturer,
                        bio = info.bio,
                        photoUrl = info.photoUrl,
                        logoUrl = info.logoUrl,
                        romFolderUri = null,
                        gameCount = 0
                    )
                }
            }
            if (consoleUpdates.isNotEmpty()) {
                consoleDao.upsertAll(consoleUpdates.values.toList())
            }

            preferencesDataSource.setLastRommSyncEpochMs(System.currentTimeMillis())

            RommSyncSummary(
                platformsSynced = platforms.size,
                romsSynced = allSyncedCloudIds.size,
                coversCached = 0
            )
        }
    }

    private suspend fun cleanupLegacyRommConsoleRows(consoleDao: ConsoleDao) {
        val existingIds = consoleDao.getAllOnce().mapTo(HashSet()) { it.id }
        val toDelete = LEGACY_UNMAPPED_ROMM_CONSOLE_IDS.filter { it in existingIds }
        if (toDelete.isNotEmpty()) {
            consoleDao.deleteByIds(toDelete)
        }
    }

    private fun buildCloudGameEntity(
        record: RommRomRecord,
        existingById: Map<String, GameEntity>,
        existingLocalUris: MutableSet<String>,
        migratedLocalGames: MutableMap<String, GameEntity>
    ): GameEntity {
        val remoteGame = record.gameItem
        val cloudId = remoteGame.id
        val previousCloud = existingById[cloudId]
        val esdeSystem = consoleCatalog.esdeFolderForConsoleId(remoteGame.consoleId)

        // Legacy alpha.31 migration: if a previous version downloaded a RomM game in-place onto
        // "romm_<id>", copy that local entry onto its stable local game ID before restoring the cloud row.
        val legacyLocalUri = previousCloud?.romUri?.takeIf {
            it.isNotBlank() && !it.startsWith("romm://")
        }
        if (previousCloud != null && legacyLocalUri != null) {
            val stableLocalId = com.kvn92.arcds.core.system.RomFilenameParser
                .stableGameId(remoteGame.consoleId, "$esdeSystem/${record.fileName}")
            if (stableLocalId !in existingById &&
                stableLocalId !in migratedLocalGames &&
                existingLocalUris.add(legacyLocalUri)
            ) {
                migratedLocalGames[stableLocalId] = previousCloud.copy(
                    id = stableLocalId,
                    storageSource = previousCloud.storageSource
                        .takeUnless { it == com.kvn92.arcds.data.model.GameStorageSource.CLOUD }
                        ?: com.kvn92.arcds.data.model.GameStorageSource.INTERNAL
                )
            }
        }

        val preserveStatsFromPrevious = previousCloud != null && legacyLocalUri == null
        return GameEntity(
            id = cloudId,
            consoleId = remoteGame.consoleId,
            title = remoteGame.title,
            romUri = remoteGame.romUri,
            boxArtUrl = remoteGame.boxArtUrl ?: previousCloud?.boxArtUrl,
            heroArtUrl = remoteGame.heroArtUrl ?: previousCloud?.heroArtUrl,
            description = if (remoteGame.description.isNotBlank() &&
                !remoteGame.description.startsWith("Hosted on RomM")
            ) {
                remoteGame.description
            } else {
                previousCloud?.description?.takeIf { it.isNotBlank() } ?: remoteGame.description
            },
            releaseYear = remoteGame.releaseYear ?: previousCloud?.releaseYear,
            lastPlayedEpochMs = if (preserveStatsFromPrevious) previousCloud?.lastPlayedEpochMs else null,
            playTimeMinutes = if (preserveStatsFromPrevious) previousCloud?.playTimeMinutes ?: 0 else 0,
            isFavorite = if (preserveStatsFromPrevious) previousCloud?.isFavorite ?: false else false,
            customTitle = if (preserveStatsFromPrevious) previousCloud?.customTitle else null,
            isHidden = if (preserveStatsFromPrevious) previousCloud?.isHidden ?: false else false,
            overrideEmulatorProfileId = if (preserveStatsFromPrevious) previousCloud?.overrideEmulatorProfileId else null,
            overrideRetroArchCore = if (preserveStatsFromPrevious) previousCloud?.overrideRetroArchCore else null,
            discUrisJson = "[]",
            raGameIdOverride = if (preserveStatsFromPrevious) previousCloud?.raGameIdOverride else null,
            guideUriOverride = if (preserveStatsFromPrevious) previousCloud?.guideUriOverride else null,
            guideBookmarkPage = if (preserveStatsFromPrevious) previousCloud?.guideBookmarkPage ?: 0 else 0,
            notes = if (preserveStatsFromPrevious) previousCloud?.notes.orEmpty() else "",
            clearLogoUrl = previousCloud?.clearLogoUrl,
            screenshotUrl = remoteGame.screenshotUrl ?: previousCloud?.screenshotUrl,
            videoUriOverride = previousCloud?.videoUriOverride,
            videoPreviewUrl = remoteGame.videoPreviewUrl ?: previousCloud?.videoPreviewUrl,
            storageSource = com.kvn92.arcds.data.model.GameStorageSource.CLOUD,
            isStorageOffline = false,
            romMd5Hash = null,
            developer = remoteGame.developer ?: previousCloud?.developer,
            publisher = remoteGame.publisher ?: previousCloud?.publisher,
            genre = remoteGame.genre ?: previousCloud?.genre,
            players = remoteGame.players ?: previousCloud?.players,
            rating = remoteGame.rating ?: previousCloud?.rating,
            metacriticScore = remoteGame.metacriticScore ?: previousCloud?.metacriticScore,
            playStatus = if (preserveStatsFromPrevious) {
                previousCloud?.playStatus ?: com.kvn92.arcds.data.model.GamePlayStatus.NONE.name
            } else {
                com.kvn92.arcds.data.model.GamePlayStatus.NONE.name
            }
        )
    }

    suspend fun cacheHighResCoverForRom(
        romId: String,
        consoleId: String,
        fileName: String,
        title: String
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val detail = fetchRomDetail(romId)
            val coverUrl = detail.coverUrl ?: return@runCatching null
            val esdeSystem = consoleCatalog.esdeFolderForConsoleId(consoleId)
            val romStem = EsdeNaming.extractRomStem(fileName, title)
            cacheAuthenticatedCover(
                coverUrl,
                EsdeNaming.mediaCacheKey(AppStorageLayout.ESDE_MEDIA_COVERS, esdeSystem, romStem)
            )
        }.getOrNull()
    }

    private suspend fun cacheAuthenticatedCover(remoteUrl: String, cacheKey: String): String {
        diskCache.getCachedUri(cacheKey)?.let { return it }
        val bytes = withAuthedResponse({ authedRequest(remoteUrl).get() }) { response ->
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
        val json = withAuthedResponse({ authedRequest("$url/api/platforms").get() }) { response ->
            when (response.code) {
                in 200..299 -> response.body?.string().orEmpty()
                401 -> error(authErrorMessage401())
                403 -> error(authErrorMessage403())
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
            val (code, body) = withAuthedResponse({ authedRequest(endpoint).get() }) { response ->
                Pair(response.code, response.body?.string().orEmpty())
            }
            if ((code == 400 || code == 422) && !useLegacyParam && offset == 0) {
                useLegacyParam = true
                continue
            }
            if (code == 401) error(authErrorMessage401())
            if (code == 403) error(authErrorMessage403())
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
        val json = withAuthedResponse({ authedRequest("$url/api/roms/$romId").get() }) { response ->
            if (!response.isSuccessful) {
                when (response.code) {
                    401 -> error(authErrorMessage401())
                    403 -> error(authErrorMessage403())
                    else -> error("Could not load RomM game details (HTTP ${response.code}).")
                }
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

        val parsed = RommJsonParser.parseSingleRomMap(obj, url, consoleId, preferSmallCover = false)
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
            error("Configure your RomM server URL and sign in in Settings first.")
        }
        return url
    }

    private fun canAttemptOAuthFallback(): Boolean =
        authMode == RommAuthMode.ACCOUNT && username.isNotBlank() && password.isNotBlank()

    private fun authErrorMessage401(): String = when (authMode) {
        RommAuthMode.ACCOUNT -> "Invalid RomM username or password."
        RommAuthMode.API_TOKEN -> "Invalid or expired RomM API token."
    }

    private fun authErrorMessage403(action: String = "read library"): String = when (authMode) {
        RommAuthMode.ACCOUNT -> "RomM account lacks permission to $action."
        RommAuthMode.API_TOKEN -> "RomM token lacks permission to $action."
    }

    private fun <T> withAuthedResponse(
        buildRequest: () -> Request.Builder,
        block: (Response) -> T
    ): T {
        val firstReq = buildRequest().build()
        httpClient.newCall(firstReq).execute().use { response ->
            if (response.code == 401 && canAttemptOAuthFallback()) {
                if (refreshOrAcquireOAuthToken()) {
                    val retryReq = buildRequest().build()
                    return httpClient.newCall(retryReq).execute().use(block)
                }
            }
            return block(response)
        }
    }

    @Synchronized
    private fun refreshOrAcquireOAuthToken(): Boolean {
        val url = baseUrl
        if (url.isBlank()) return false
        val refresh = oauthRefreshToken
        if (!refresh.isNullOrBlank()) {
            val refreshBody = FormBody.Builder()
                .add("grant_type", "refresh_token")
                .add("refresh_token", refresh)
                .build()
            val refreshed = requestOAuthToken("$url/api/token", refreshBody)
            if (refreshed) return true
            oauthRefreshToken = null
        }
        if (username.isBlank() || password.isBlank()) return false
        val passwordBody = FormBody.Builder()
            .add("grant_type", "password")
            .add("username", username)
            .add("password", password)
            .add("scope", OAUTH_SCOPE)
            .build()
        return requestOAuthToken("$url/api/token", passwordBody)
    }

    private fun requestOAuthToken(endpoint: String, formBody: FormBody): Boolean {
        val req = Request.Builder()
            .url(endpoint)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .post(formBody)
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return@use false
                val body = response.body?.string().orEmpty()
                val parsed = RommAuthHelper.parseOAuthTokenResponse(body) ?: return@use false
                oauthAccessToken = parsed.first
                parsed.second?.let { oauthRefreshToken = it }
                true
            }
        }.getOrDefault(false)
    }

    private fun authedRequest(url: String): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
        when (authMode) {
            RommAuthMode.API_TOKEN -> {
                val token = apiToken
                if (token.isNotBlank()) {
                    builder.header("Authorization", "Bearer $token")
                }
            }
            RommAuthMode.ACCOUNT -> {
                val oauth = oauthAccessToken
                if (!oauth.isNullOrBlank()) {
                    builder.header("Authorization", "Bearer $oauth")
                } else if (username.isNotBlank() && password.isNotBlank()) {
                    builder.header(
                        "Authorization",
                        RommAuthHelper.buildBasicAuthHeader(username, password)
                    )
                }
            }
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
        private const val USER_AGENT = "ArcDS-Android"
        private const val OAUTH_SCOPE = "roms.read platforms.read assets.read firmware.read"
        private val LEGACY_UNMAPPED_ROMM_CONSOLE_IDS = listOf(
            "romm_xbox",
            "romm_xbox_360",
            "romm_xbox360",
            "romm_switch_2",
            "romm_switch2"
        )
    }
}
