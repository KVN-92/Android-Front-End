package com.kvn92.androidfrontend.data.remote.impl

import com.kvn92.androidfrontend.core.json.SimpleJson
import com.kvn92.androidfrontend.core.json.arr
import com.kvn92.androidfrontend.core.json.intVal
import com.kvn92.androidfrontend.core.json.obj
import com.kvn92.androidfrontend.core.json.str
import com.kvn92.androidfrontend.core.system.RomHashCalculator
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.RaCacheDao
import com.kvn92.androidfrontend.data.local.entity.RaCacheEntity
import com.kvn92.androidfrontend.data.model.RaAchievementItem
import com.kvn92.androidfrontend.data.model.RaAchievementType
import com.kvn92.androidfrontend.data.model.RaCatalogGame
import com.kvn92.androidfrontend.data.model.RaGameChecklist
import com.kvn92.androidfrontend.data.model.RaHashVerificationStatus
import com.kvn92.androidfrontend.data.model.RecentRaAchievement
import com.kvn92.androidfrontend.data.model.RecentRaGame
import com.kvn92.androidfrontend.data.model.RetroAchievementsProfileFeed
import com.kvn92.androidfrontend.data.model.RomRaVerificationResult
import com.kvn92.androidfrontend.data.remote.GameAchievementProgress
import com.kvn92.androidfrontend.data.remote.RetroAchievementsClient
import com.kvn92.androidfrontend.data.remote.UserAchievementSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * Pure Kotlin cache key builder for offline RetroAchievements snapshots.
 */
object RaCacheKeys {
    fun profileKey(username: String): String = "profile:${username.trim().lowercase()}"
    fun completionKey(username: String): String = "completion:${username.trim().lowercase()}"
    fun consoleCatalogKey(raConsoleId: Int): String = "catalog:$raConsoleId"
    fun checklistKey(username: String, raGameId: String): String =
        "checklist:${username.trim().lowercase()}:${raGameId.trim()}"
    fun romVerificationKey(gameId: String, romUri: String): String =
        "romverify:${gameId.trim()}:${romUri.hashCode()}"
}

/**
 * Pure Kotlin parser for RetroAchievements Web API JSON responses
 * (zero Android imports for JVM unit testing).
 */
object RetroAchievementsJsonParser {

    val RA_CONSOLE_IDS: Map<String, Int> = mapOf(
        "nes" to 7,
        "snes" to 3,
        "n64" to 2,
        "gc" to 16,
        "wii" to 19,
        "gb" to 4,
        "gbc" to 6,
        "gba" to 5,
        "nds" to 18,
        "3ds" to 62,
        "psx" to 12,
        "ps2" to 21,
        "psp" to 41,
        "sms" to 11,
        "genesis" to 1,
        "saturn" to 39,
        "dreamcast" to 40,
        "arcade" to 27,
        "fds" to 7,
        "virtualboy" to 28,
        "pokemini" to 24,
        "gamegear" to 15,
        "segacd" to 9,
        "sega32x" to 10,
        "sg1000" to 33,
        "pcengine" to 8,
        "pcenginecd" to 76,
        "neogeo" to 27,
        "neogeocd" to 56,
        "ngp" to 14,
        "ngpc" to 14,
        "wonderswan" to 53,
        "wonderswancolor" to 53,
        "atari2600" to 25,
        "atari5200" to 50,
        "atari7800" to 51,
        "atarilynx" to 13,
        "atarijaguar" to 17,
        "colecovision" to 44,
        "intellivision" to 45,
        "3do" to 43,
        "msx" to 29,
        "c64" to 30,
        "amiga" to 35,
        "dos" to 52
    )

    @Suppress("UNCHECKED_CAST")
    fun parseUserSummary(
        jsonText: String,
        fallbackUsername: String
    ): RetroAchievementsProfileFeed {
        val root = SimpleJson.parse(jsonText) as? Map<String, Any?>
            ?: error("RetroAchievements returned an invalid summary response.")

        val username = root.str("User")?.takeIf { it.isNotBlank() } ?: fallbackUsername
        val totalPoints = root.intVal("TotalPoints") ?: 0
        val softcorePoints = root.intVal("TotalSoftcorePoints") ?: 0
        val rank = root.intVal("Rank")?.takeIf { it > 0 }
        val motto = root.str("Motto")?.trim().orEmpty()

        val awardedMap = root.obj("Awarded").orEmpty()
        val recentGames = root.arr("RecentlyPlayed").orEmpty().mapNotNull { entry ->
            val gameObj = entry as? Map<String, Any?> ?: return@mapNotNull null
            val gameId = gameObj["GameID"]?.toString()?.trim().orEmpty()
            val title = gameObj.str("Title")?.trim().orEmpty()
            if (gameId.isEmpty() || title.isEmpty()) return@mapNotNull null
            val consoleName = gameObj.str("ConsoleName")?.trim().orEmpty()

            val awardObj = awardedMap[gameId] as? Map<String, Any?>
            val hardcoreUnlocked = awardObj?.intVal("NumAchievedHardcore") ?: 0
            val unlocked = maxOf(
                awardObj?.intVal("NumAchieved") ?: 0,
                hardcoreUnlocked
            )
            val total = awardObj?.intVal("NumPossibleAchievements") ?: 0
            val lastPlayed = gameObj.str("LastPlayed")?.trim().orEmpty()

            RecentRaGame(
                gameId = gameId,
                title = title,
                consoleName = consoleName,
                unlockedCount = unlocked,
                totalCount = total,
                hardcoreUnlockedCount = hardcoreUnlocked,
                lastPlayedDate = lastPlayed
            )
        }

        val gameTitlesById = recentGames.associate { it.gameId to it.title }
        val recentAchievements = mutableListOf<RecentRaAchievement>()
        val recentAchByGame = root.obj("RecentAchievements").orEmpty()
        for ((gameId, perGameRaw) in recentAchByGame) {
            val perGame = perGameRaw as? Map<String, Any?> ?: continue
            val fallbackGameTitle = gameTitlesById[gameId].orEmpty()
            for ((_, achRaw) in perGame) {
                val ach = achRaw as? Map<String, Any?> ?: continue
                val achTitle = ach.str("Title")?.trim().orEmpty()
                if (achTitle.isEmpty()) continue
                val points = ach.intVal("Points") ?: 0
                val isHardcore = (ach.intVal("HardcoreAchieved") ?: 0) == 1
                val dateAwarded = ach.str("DateAwarded")?.trim().orEmpty()
                val gameTitle = ach.str("GameTitle")?.takeIf { it.isNotBlank() } ?: fallbackGameTitle
                recentAchievements.add(
                    RecentRaAchievement(
                        title = achTitle,
                        gameTitle = gameTitle,
                        points = points,
                        isHardcore = isHardcore,
                        dateAwarded = dateAwarded
                    )
                )
            }
        }
        recentAchievements.sortByDescending { it.dateAwarded }

        return RetroAchievementsProfileFeed(
            username = username,
            totalPoints = totalPoints,
            softcorePoints = softcorePoints,
            rank = rank,
            motto = motto,
            recentGames = recentGames,
            recentAchievements = recentAchievements.take(10)
        )
    }

    @Suppress("UNCHECKED_CAST")
    fun parseGameProgress(jsonText: String, gameId: String): GameAchievementProgress {
        val root = SimpleJson.parse(jsonText) as? Map<String, Any?>
            ?: error("RetroAchievements returned an invalid game progress response.")
        val unlocked = maxOf(
            root.intVal("NumAwardedToUser") ?: 0,
            root.intVal("NumAwardedToUserHardcore") ?: 0
        )
        val total = root.intVal("NumAchievements") ?: 0
        return GameAchievementProgress(
            gameId = gameId,
            unlockedCount = unlocked,
            totalCount = total
        )
    }

    @Suppress("UNCHECKED_CAST")
    fun parseConsoleGameList(jsonText: String): List<RaCatalogGame> {
        val arr = SimpleJson.parse(jsonText) as? List<Any?> ?: return emptyList()
        return arr.mapNotNull { entry ->
            val obj = entry as? Map<String, Any?> ?: return@mapNotNull null
            val id = obj["ID"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val title = obj.str("Title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val hashes = obj.arr("Hashes")
                ?.mapNotNull { it?.toString()?.trim()?.lowercase()?.takeIf { h -> h.isNotEmpty() } }
                .orEmpty()
            RaCatalogGame(
                gameId = id,
                title = title,
                consoleId = obj.intVal("ConsoleID") ?: 0,
                numAchievements = obj.intVal("NumAchievements") ?: 0,
                points = obj.intVal("Points") ?: 0,
                hashes = hashes
            )
        }
    }

    fun matchCatalogGameByHash(catalog: List<RaCatalogGame>, md5Hash: String?): RaCatalogGame? {
        val normalized = md5Hash?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        return catalog.firstOrNull { normalized in it.hashes }
    }

    fun matchCatalogGame(catalog: List<RaCatalogGame>, gameTitle: String): RaCatalogGame? {
        if (catalog.isEmpty()) return null
        val target = normalizeTitle(gameTitle)
        if (target.isEmpty()) return null
        catalog.firstOrNull { normalizeTitle(it.title) == target }?.let { return it }
        catalog.firstOrNull {
            val c = normalizeTitle(it.title)
            c.startsWith(target) || target.startsWith(c)
        }?.let { return it }
        return catalog.firstOrNull {
            val c = normalizeTitle(it.title)
            c.length >= 4 && target.length >= 4 && (c.contains(target) || target.contains(c))
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun parseGameChecklist(jsonText: String, fallbackGameId: String): RaGameChecklist {
        val root = SimpleJson.parse(jsonText) as? Map<String, Any?>
            ?: error("RetroAchievements returned an invalid game checklist response.")
        val gameId = root["ID"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackGameId
        val gameTitle = root.str("Title")?.trim().orEmpty().ifEmpty { "Game #$gameId" }
        val consoleName = root.str("ConsoleName")?.trim().orEmpty()

        val achievementsMap = root.obj("Achievements").orEmpty()
        val parsed = achievementsMap.entries.mapNotNull { (key, value) ->
            val obj = value as? Map<String, Any?> ?: return@mapNotNull null
            val title = obj.str("Title")?.trim().orEmpty()
            if (title.isEmpty()) return@mapNotNull null
            val dateSoft = obj.str("DateEarned")?.takeIf { it.isNotBlank() }
            val dateHard = obj.str("DateEarnedHardcore")?.takeIf { it.isNotBlank() }
            val isHardcore = dateHard != null
            val isUnlocked = isHardcore || dateSoft != null
            val displayOrder = obj.intVal("DisplayOrder") ?: Int.MAX_VALUE
            val typeRaw = obj.str("type") ?: obj.str("Type")
            displayOrder to RaAchievementItem(
                id = obj["ID"]?.toString()?.trim().orEmpty().ifEmpty { key },
                title = title,
                description = obj.str("Description")?.trim().orEmpty(),
                points = obj.intVal("Points") ?: 0,
                isUnlocked = isUnlocked,
                isHardcore = isHardcore,
                dateEarned = dateHard ?: dateSoft,
                badgeName = obj.str("BadgeName")?.trim().orEmpty(),
                type = RaAchievementType.fromApiType(typeRaw)
            )
        }.sortedWith(compareBy({ it.first }, { it.second.title.lowercase() }))
            .map { it.second }

        val unlockedCount = parsed.count { it.isUnlocked }
        val hardcoreUnlockedCount = parsed.count { it.isHardcore }
        val totalCount = maxOf(root.intVal("NumAchievements") ?: 0, parsed.size)
        val earnedPoints = parsed.filter { it.isUnlocked }.sumOf { it.points }
        val hardcoreEarnedPoints = parsed.filter { it.isHardcore }.sumOf { it.points }
        val totalPoints = parsed.sumOf { it.points }

        return RaGameChecklist(
            gameId = gameId,
            gameTitle = gameTitle,
            consoleName = consoleName,
            unlockedCount = unlockedCount,
            totalCount = totalCount,
            earnedPoints = earnedPoints,
            totalPoints = totalPoints,
            achievements = parsed,
            hardcoreUnlockedCount = hardcoreUnlockedCount,
            hardcoreEarnedPoints = hardcoreEarnedPoints
        )
    }

    @Suppress("UNCHECKED_CAST")
    fun parseUserCompletionProgress(jsonText: String): List<RecentRaGame> {
        val root = SimpleJson.parse(jsonText) as? Map<String, Any?> ?: return emptyList()
        val results = root.arr("Results").orEmpty()
        return results.mapNotNull { entry ->
            val obj = entry as? Map<String, Any?> ?: return@mapNotNull null
            val gameId = obj["GameID"]?.toString()?.trim().orEmpty()
            val title = obj.str("Title")?.trim().orEmpty()
            if (gameId.isEmpty() || title.isEmpty()) return@mapNotNull null
            val consoleName = obj.str("ConsoleName")?.trim().orEmpty()
            val maxPossible = obj.intVal("MaxPossible") ?: 0
            val numAwardedHardcore = obj.intVal("NumAwardedHardcore") ?: 0
            val numAwarded = maxOf(obj.intVal("NumAwarded") ?: 0, numAwardedHardcore)
            val highestAwardKind = obj.str("HighestAwardKind")?.trim()?.takeIf { it.isNotEmpty() }
            val recentDate = obj.str("MostRecentAwardedDate")?.trim().orEmpty()
            RecentRaGame(
                gameId = gameId,
                title = title,
                consoleName = consoleName,
                unlockedCount = numAwarded,
                totalCount = maxPossible,
                hardcoreUnlockedCount = numAwardedHardcore,
                highestAwardKind = highestAwardKind,
                lastPlayedDate = recentDate
            )
        }
    }

    fun evaluateRomVerification(
        gameId: String,
        consoleId: String,
        gameTitle: String,
        computedHash: String?,
        catalog: List<RaCatalogGame>,
        nowMs: Long = System.currentTimeMillis()
    ): RomRaVerificationResult {
        val cleanConsole = consoleId.trim().lowercase().removePrefix("romm_")
        if (cleanConsole !in RA_CONSOLE_IDS) {
            return RomRaVerificationResult(
                gameId = gameId,
                status = RaHashVerificationStatus.NO_SET,
                hint = "This system does not have RetroAchievements sets yet.",
                verifiedAtEpochMs = nowMs
            )
        }

        val hashMatch = matchCatalogGameByHash(catalog, computedHash)
        if (hashMatch != null) {
            return RomRaVerificationResult(
                gameId = gameId,
                status = RaHashVerificationStatus.VERIFIED,
                computedHash = computedHash,
                raGameId = hashMatch.gameId,
                raGameTitle = hashMatch.title,
                achievementCount = hashMatch.numAchievements,
                totalPoints = hashMatch.points,
                hint = "Exact RetroAchievements ROM hash verified (${hashMatch.numAchievements} achievements).",
                verifiedAtEpochMs = nowMs
            )
        }

        val titleMatch = matchCatalogGame(catalog, gameTitle)
        if (titleMatch != null && titleMatch.numAchievements > 0) {
            val canExactHash = com.kvn92.androidfrontend.core.system.RomHashEngine
                .isHashSupportedForConsole(cleanConsole)
            return if (canExactHash && !computedHash.isNullOrBlank()) {
                RomRaVerificationResult(
                    gameId = gameId,
                    status = RaHashVerificationStatus.MISMATCH,
                    computedHash = computedHash,
                    raGameId = titleMatch.gameId,
                    raGameTitle = titleMatch.title,
                    achievementCount = titleMatch.numAchievements,
                    totalPoints = titleMatch.points,
                    hint = "This ROM hash did not match '${titleMatch.title}' on RetroAchievements. Check region or header.",
                    verifiedAtEpochMs = nowMs
                )
            } else {
                RomRaVerificationResult(
                    gameId = gameId,
                    status = RaHashVerificationStatus.SET_MATCHED_BY_TITLE,
                    computedHash = computedHash,
                    raGameId = titleMatch.gameId,
                    raGameTitle = titleMatch.title,
                    achievementCount = titleMatch.numAchievements,
                    totalPoints = titleMatch.points,
                    hint = "RetroAchievements set found (${titleMatch.numAchievements} achievements). Disc hash verified inside emulator.",
                    verifiedAtEpochMs = nowMs
                )
            }
        }

        return RomRaVerificationResult(
            gameId = gameId,
            status = RaHashVerificationStatus.NO_SET,
            computedHash = computedHash,
            hint = "No RetroAchievements set found for this game yet.",
            verifiedAtEpochMs = nowMs
        )
    }

    fun findMatchingRecentGame(
        feed: RetroAchievementsProfileFeed?,
        gameTitle: String
    ): RecentRaGame? {
        if (feed == null) return null
        val pool = feed.allTrackedGames
        if (pool.isEmpty()) return null
        val target = normalizeTitle(gameTitle)
        if (target.isEmpty()) return null
        return pool.firstOrNull { recent ->
            val candidate = normalizeTitle(recent.title)
            candidate == target || candidate.contains(target) || target.contains(candidate)
        }
    }

    private fun normalizeTitle(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9]"), "")
}

/**
 * RetroAchievements Web API client syncing profile points, rank, recently played
 * games, offline-cached console catalogs with ROM MD5 hashes, and per-game checklists.
 */
class HttpRetroAchievementsClient(
    private val httpClient: OkHttpClient,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val raCacheDao: RaCacheDao? = null,
    private val romHashCalculator: RomHashCalculator? = null
) : RetroAchievementsClient {

    @Volatile
    private var username: String = ""

    @Volatile
    private var apiKey: String = ""

    private val consoleCatalogCache = ConcurrentHashMap<Int, List<RaCatalogGame>>()

    private val _profileFeed = MutableStateFlow<RetroAchievementsProfileFeed?>(null)
    val profileFeed: StateFlow<RetroAchievementsProfileFeed?> = _profileFeed.asStateFlow()

    private val _activeChecklist = MutableStateFlow<RaGameChecklist?>(null)
    val activeChecklist: StateFlow<RaGameChecklist?> = _activeChecklist.asStateFlow()

    private val _isChecklistLoading = MutableStateFlow(false)
    val isChecklistLoading: StateFlow<Boolean> = _isChecklistLoading.asStateFlow()

    private val _checklistError = MutableStateFlow<String?>(null)
    val checklistError: StateFlow<String?> = _checklistError.asStateFlow()

    private val _verificationResults = MutableStateFlow<Map<String, RomRaVerificationResult>>(emptyMap())
    val verificationResults: StateFlow<Map<String, RomRaVerificationResult>> = _verificationResults.asStateFlow()

    override suspend fun configure(username: String, apiKey: String) {
        val cleanUser = username.trim()
        val cleanKey = apiKey.trim()
        val userChanged = !cleanUser.equals(this.username, ignoreCase = true)
        this.username = cleanUser
        this.apiKey = cleanKey
        if (cleanUser.isEmpty() || cleanKey.isEmpty()) {
            _profileFeed.value = null
            _activeChecklist.value = null
            _checklistError.value = null
            return
        }
        if (userChanged || _profileFeed.value == null) {
            withContext(Dispatchers.IO) {
                val cached = raCacheDao?.get(RaCacheKeys.profileKey(cleanUser)) ?: return@withContext
                val cachedCompletion = raCacheDao?.get(RaCacheKeys.completionKey(cleanUser))?.let { comp ->
                    runCatching { RetroAchievementsJsonParser.parseUserCompletionProgress(comp.payloadJson) }
                        .getOrDefault(emptyList())
                }.orEmpty()
                runCatching {
                    RetroAchievementsJsonParser.parseUserSummary(cached.payloadJson, cleanUser)
                        .copy(
                            completionGames = cachedCompletion,
                            isFromCache = true,
                            cachedAtEpochMs = cached.updatedAtEpochMs
                        )
                }.getOrNull()?.let { hydrated ->
                    _profileFeed.value = hydrated
                }
            }
        }
    }

    fun clearActiveChecklist() {
        _activeChecklist.value = null
        _checklistError.value = null
    }

    fun isConfigured(): Boolean = username.isNotBlank() && apiKey.isNotBlank()

    override suspend fun fetchUserSummary(): Result<UserAchievementSummary> =
        withContext(Dispatchers.IO) {
            val user = username
            val key = apiKey
            if (user.isBlank() || key.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("Enter your RetroAchievements username and Web API key in Settings first.")
                )
            }

            runCatching {
                val encUser = URLEncoder.encode(user, "UTF-8")
                val encKey = URLEncoder.encode(key, "UTF-8")
                val url = "$API_BASE/API_GetUserSummary.php?u=$encUser&y=$encKey&g=12&a=10"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()

                val json = httpClient.newCall(request).execute().use { response ->
                    when (response.code) {
                        in 200..299 -> response.body?.string().orEmpty()
                        401, 403 -> error("Invalid RetroAchievements username or Web API key.")
                        404 -> error("RetroAchievements user '$user' was not found.")
                        else -> error("RetroAchievements returned HTTP ${response.code}.")
                    }
                }

                val now = System.currentTimeMillis()
                val completionGames = fetchUserCompletionProgressInternal(user, key, now)
                val feed = RetroAchievementsJsonParser.parseUserSummary(json, user)
                    .copy(
                        completionGames = completionGames,
                        isFromCache = false,
                        cachedAtEpochMs = now
                    )
                _profileFeed.value = feed
                runCatching {
                    raCacheDao?.upsert(RaCacheEntity(RaCacheKeys.profileKey(user), json, now))
                }
                preferencesDataSource.setLastRaSyncEpochMs(now)

                UserAchievementSummary(
                    username = feed.username,
                    totalPoints = feed.totalPoints,
                    rank = feed.rank
                )
            }.recoverCatching { err ->
                val cached = raCacheDao?.get(RaCacheKeys.profileKey(user))
                val cachedCompletion = raCacheDao?.get(RaCacheKeys.completionKey(user))?.let { comp ->
                    runCatching { RetroAchievementsJsonParser.parseUserCompletionProgress(comp.payloadJson) }
                        .getOrDefault(emptyList())
                }.orEmpty()
                val cachedFeed = cached?.let { entry ->
                    runCatching {
                        RetroAchievementsJsonParser.parseUserSummary(entry.payloadJson, user)
                            .copy(
                                completionGames = cachedCompletion,
                                isFromCache = true,
                                cachedAtEpochMs = entry.updatedAtEpochMs
                            )
                    }.getOrNull()
                }
                if (cachedFeed != null) {
                    _profileFeed.value = cachedFeed
                    throw IllegalStateException("Offline — showing saved RetroAchievements profile.", err)
                }
                throw err
            }
        }

    private suspend fun fetchUserCompletionProgressInternal(
        user: String,
        key: String,
        nowMs: Long
    ): List<RecentRaGame> {
        val fetched = runCatching {
            val encUser = URLEncoder.encode(user, "UTF-8")
            val encKey = URLEncoder.encode(key, "UTF-8")
            val url = "$API_BASE/API_GetUserCompletionProgress.php?u=$encUser&y=$encKey&c=500"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            val body = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                resp.body?.string().orEmpty()
            }
            val parsed = RetroAchievementsJsonParser.parseUserCompletionProgress(body)
            if (parsed.isNotEmpty()) {
                runCatching {
                    raCacheDao?.upsert(RaCacheEntity(RaCacheKeys.completionKey(user), body, nowMs))
                }
            }
            parsed
        }.getOrNull().orEmpty()

        if (fetched.isNotEmpty()) return fetched

        val cached = runCatching { raCacheDao?.get(RaCacheKeys.completionKey(user)) }.getOrNull()
        return cached?.let { entry ->
            runCatching { RetroAchievementsJsonParser.parseUserCompletionProgress(entry.payloadJson) }
                .getOrDefault(emptyList())
        }.orEmpty()
    }

    /**
     * Asynchronously verifies a local ROM against RetroAchievements' supported Hashes catalog
     * (all file sizes, inspecting inside `.zip` archives for cartridge consoles) and caches the result.
     */
    suspend fun verifyRomForGame(
        gameId: String,
        consoleId: String,
        gameTitle: String,
        romUri: String?,
        cachedRomMd5Hash: String? = null,
        onRomHashComputed: (suspend (String) -> Unit)? = null
    ): RomRaVerificationResult = withContext(Dispatchers.IO) {
        val existing = _verificationResults.value[gameId]
        if (existing != null &&
            existing.status != RaHashVerificationStatus.CHECKING &&
            existing.status != RaHashVerificationStatus.UNAVAILABLE
        ) {
            return@withContext existing
        }

        val cleanConsole = consoleId.trim().lowercase().removePrefix("romm_")
        val raConsoleId = RetroAchievementsJsonParser.RA_CONSOLE_IDS[cleanConsole]
        if (raConsoleId == null) {
            val noSet = RomRaVerificationResult(
                gameId = gameId,
                status = RaHashVerificationStatus.NO_SET,
                hint = "This system does not have RetroAchievements sets yet.",
                verifiedAtEpochMs = System.currentTimeMillis()
            )
            publishVerificationResult(gameId, noSet)
            return@withContext noSet
        }

        val key = apiKey
        if (key.isBlank()) {
            val unavail = RomRaVerificationResult(
                gameId = gameId,
                status = RaHashVerificationStatus.UNAVAILABLE,
                hint = "Connect RetroAchievements to verify ROM hashes."
            )
            return@withContext unavail
        }

        publishVerificationResult(
            gameId,
            RomRaVerificationResult(
                gameId = gameId,
                status = RaHashVerificationStatus.CHECKING,
                hint = "Verifying ROM hash against RetroAchievements…"
            )
        )

        val computedHash = cachedRomMd5Hash?.trim()?.takeIf { it.isNotEmpty() }
            ?: if (!romUri.isNullOrBlank() && !romUri.startsWith("romm://")) {
                romHashCalculator?.computeHashForUri(cleanConsole, romUri)?.also { hash ->
                    runCatching { onRomHashComputed?.invoke(hash) }
                }
            } else {
                null
            }

        val catalog = loadConsoleCatalog(raConsoleId, key)
        val result = RetroAchievementsJsonParser.evaluateRomVerification(
            gameId = gameId,
            consoleId = cleanConsole,
            gameTitle = gameTitle,
            computedHash = computedHash,
            catalog = catalog,
            nowMs = System.currentTimeMillis()
        )
        publishVerificationResult(gameId, result)
        result
    }

    private fun publishVerificationResult(gameId: String, result: RomRaVerificationResult) {
        val next = LinkedHashMap(_verificationResults.value)
        next[gameId] = result
        _verificationResults.value = next
    }

    override suspend fun fetchGameProgress(gameHashOrId: String): Result<GameAchievementProgress> =
        withContext(Dispatchers.IO) {
            runCatching {
                val user = username
                val key = apiKey
                if (user.isBlank() || key.isBlank()) {
                    error("RetroAchievements is not configured.")
                }

                val encUser = URLEncoder.encode(user, "UTF-8")
                val encKey = URLEncoder.encode(key, "UTF-8")
                val encId = URLEncoder.encode(gameHashOrId.trim(), "UTF-8")
                val url = "$API_BASE/API_GetGameInfoAndUserProgress.php?g=$encId&u=$encUser&y=$encKey&a=1"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()

                val json = httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("RetroAchievements game progress failed (HTTP ${response.code}).")
                    }
                    response.body?.string().orEmpty()
                }
                RetroAchievementsJsonParser.parseGameProgress(json, gameHashOrId)
            }
        }

    suspend fun fetchChecklistForGame(
        consoleId: String,
        gameTitle: String,
        raGameIdOverride: String?,
        romUri: String? = null,
        cachedRomMd5Hash: String? = null,
        onRomHashComputed: (suspend (String) -> Unit)? = null
    ): Result<RaGameChecklist> = withContext(Dispatchers.IO) {
        _isChecklistLoading.value = true
        _checklistError.value = null
        try {
            val user = username
            val key = apiKey
            if (user.isBlank() || key.isBlank()) {
                val err = IllegalStateException("Connect RetroAchievements in Settings first.")
                _checklistError.value = err.message
                return@withContext Result.failure(err)
            }

            var resolvedId: String? = raGameIdOverride?.trim()?.takeIf { it.isNotEmpty() }
            var matchSource = if (resolvedId != null) "Custom ID" else ""

            val cleanConsoleKey = consoleId.lowercase().removePrefix("romm_")
            val raConsoleId = RetroAchievementsJsonParser.RA_CONSOLE_IDS[cleanConsoleKey]
            var loadedCatalog: List<RaCatalogGame>? = null

            // Step 2: Exact ROM file-hash match (rcheevos MD5 rules).
            if (resolvedId == null &&
                !romUri.isNullOrBlank() &&
                !romUri.startsWith("romm://") &&
                raConsoleId != null
            ) {
                val hash = cachedRomMd5Hash?.trim()?.takeIf { it.isNotEmpty() }
                    ?: romHashCalculator?.computeHashForUri(consoleId, romUri)?.also { computed ->
                        runCatching { onRomHashComputed?.invoke(computed) }
                    }
                if (hash != null) {
                    val catalog = loadConsoleCatalog(raConsoleId, key).also { loadedCatalog = it }
                    val hashMatch = RetroAchievementsJsonParser.matchCatalogGameByHash(catalog, hash)
                    if (hashMatch != null) {
                        resolvedId = hashMatch.gameId
                        matchSource = "ROM hash"
                    }
                }
            }

            // Step 3: Match against recently played games on profile.
            if (resolvedId == null) {
                val recentMatch = RetroAchievementsJsonParser.findMatchingRecentGame(_profileFeed.value, gameTitle)
                if (recentMatch != null) {
                    resolvedId = recentMatch.gameId
                    matchSource = "Recent play"
                }
            }

            // Step 4: Fallback to title match in console catalog.
            if (resolvedId == null && raConsoleId != null) {
                val catalog = loadedCatalog ?: loadConsoleCatalog(raConsoleId, key)
                val titleMatch = RetroAchievementsJsonParser.matchCatalogGame(catalog, gameTitle)
                if (titleMatch != null) {
                    resolvedId = titleMatch.gameId
                    matchSource = "Title match"
                }
            }

            if (resolvedId == null) {
                val err = IllegalStateException(
                    "No RetroAchievements match found for '$gameTitle'. Set an RA Game ID in the game menu."
                )
                _checklistError.value = err.message
                return@withContext Result.failure(err)
            }

            val cacheKey = RaCacheKeys.checklistKey(user, resolvedId)
            val cachedEntry = raCacheDao?.get(cacheKey)
            val cachedChecklist = cachedEntry?.let { entry ->
                runCatching {
                    RetroAchievementsJsonParser.parseGameChecklist(entry.payloadJson, resolvedId)
                        .copy(
                            isFromCache = true,
                            cachedAtEpochMs = entry.updatedAtEpochMs,
                            matchSource = matchSource
                        )
                }.getOrNull()
            }
            if (cachedChecklist != null) {
                _activeChecklist.value = cachedChecklist
            }

            val liveResult = runCatching {
                val encUser = URLEncoder.encode(user, "UTF-8")
                val encKey = URLEncoder.encode(key, "UTF-8")
                val encId = URLEncoder.encode(resolvedId, "UTF-8")
                val url = "$API_BASE/API_GetGameInfoAndUserProgress.php?g=$encId&u=$encUser&y=$encKey&a=1"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()

                val json = httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("RetroAchievements checklist failed (HTTP ${response.code}).")
                    }
                    response.body?.string().orEmpty()
                }
                val now = System.currentTimeMillis()
                val parsed = RetroAchievementsJsonParser.parseGameChecklist(json, resolvedId)
                    .copy(
                        isFromCache = false,
                        cachedAtEpochMs = now,
                        matchSource = matchSource
                    )
                runCatching {
                    raCacheDao?.upsert(RaCacheEntity(cacheKey, json, now))
                }
                _activeChecklist.value = parsed
                parsed
            }

            if (liveResult.isSuccess) {
                return@withContext liveResult
            }

            if (cachedChecklist != null) {
                _activeChecklist.value = cachedChecklist
                _checklistError.value = null
                return@withContext Result.success(cachedChecklist)
            }

            val err = liveResult.exceptionOrNull()
                ?: IllegalStateException("Could not load RetroAchievements checklist.")
            _checklistError.value = err.message ?: "Could not load RetroAchievements checklist."
            return@withContext Result.failure(err)
        } finally {
            _isChecklistLoading.value = false
        }
    }

    private suspend fun loadConsoleCatalog(
        raConsoleId: Int,
        apiKey: String
    ): List<RaCatalogGame> {
        consoleCatalogCache[raConsoleId]?.let { return it }

        val cacheKey = RaCacheKeys.consoleCatalogKey(raConsoleId)
        val cachedEntry = runCatching { raCacheDao?.get(cacheKey) }.getOrNull()
        val now = System.currentTimeMillis()
        if (cachedEntry != null && (now - cachedEntry.updatedAtEpochMs) < CATALOG_CACHE_TTL_MS) {
            val parsed = runCatching {
                RetroAchievementsJsonParser.parseConsoleGameList(cachedEntry.payloadJson)
            }.getOrNull().orEmpty()
            if (parsed.isNotEmpty()) {
                consoleCatalogCache[raConsoleId] = parsed
                return parsed
            }
        }

        val fetched = runCatching {
            val encKey = URLEncoder.encode(apiKey, "UTF-8")
            val url = "$API_BASE/API_GetGameList.php?i=$raConsoleId&f=1&h=1&y=$encKey"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            val body = httpClient.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return@runCatching emptyList()
                response.body?.string().orEmpty()
            }
            val list = RetroAchievementsJsonParser.parseConsoleGameList(body)
            if (list.isNotEmpty()) {
                consoleCatalogCache[raConsoleId] = list
                runCatching {
                    raCacheDao?.upsert(RaCacheEntity(cacheKey, body, now))
                }
            }
            list
        }.getOrNull().orEmpty()

        if (fetched.isNotEmpty()) return fetched

        // Fallback to stale cached catalog when offline.
        if (cachedEntry != null) {
            val stale = runCatching {
                RetroAchievementsJsonParser.parseConsoleGameList(cachedEntry.payloadJson)
            }.getOrNull().orEmpty()
            if (stale.isNotEmpty()) {
                consoleCatalogCache[raConsoleId] = stale
                return stale
            }
        }
        return emptyList()
    }

    companion object {
        private const val API_BASE = "https://retroachievements.org/API"
        private const val USER_AGENT = "ConsoleFrontEnd-Android"
        private const val CATALOG_CACHE_TTL_MS = 7L * 24L * 60L * 60L * 1000L
    }
}
