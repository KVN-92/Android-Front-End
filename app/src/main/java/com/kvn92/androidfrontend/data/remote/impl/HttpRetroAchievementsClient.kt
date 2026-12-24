package com.kvn92.androidfrontend.data.remote.impl

import com.kvn92.androidfrontend.core.json.SimpleJson
import com.kvn92.androidfrontend.core.json.arr
import com.kvn92.androidfrontend.core.json.intVal
import com.kvn92.androidfrontend.core.json.obj
import com.kvn92.androidfrontend.core.json.str
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.model.RaAchievementItem
import com.kvn92.androidfrontend.data.model.RaCatalogGame
import com.kvn92.androidfrontend.data.model.RaGameChecklist
import com.kvn92.androidfrontend.data.model.RecentRaAchievement
import com.kvn92.androidfrontend.data.model.RecentRaGame
import com.kvn92.androidfrontend.data.model.RetroAchievementsProfileFeed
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
            val unlocked = maxOf(
                awardObj?.intVal("NumAchieved") ?: 0,
                awardObj?.intVal("NumAchievedHardcore") ?: 0
            )
            val total = awardObj?.intVal("NumPossibleAchievements") ?: 0

            RecentRaGame(
                gameId = gameId,
                title = title,
                consoleName = consoleName,
                unlockedCount = unlocked,
                totalCount = total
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
            RaCatalogGame(
                gameId = id,
                title = title,
                consoleId = obj.intVal("ConsoleID") ?: 0,
                numAchievements = obj.intVal("NumAchievements") ?: 0,
                points = obj.intVal("Points") ?: 0
            )
        }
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
            displayOrder to RaAchievementItem(
                id = obj["ID"]?.toString()?.trim().orEmpty().ifEmpty { key },
                title = title,
                description = obj.str("Description")?.trim().orEmpty(),
                points = obj.intVal("Points") ?: 0,
                isUnlocked = isUnlocked,
                isHardcore = isHardcore,
                dateEarned = dateHard ?: dateSoft,
                badgeName = obj.str("BadgeName")?.trim().orEmpty()
            )
        }.sortedWith(compareBy({ it.first }, { it.second.title.lowercase() }))
            .map { it.second }

        val unlockedCount = parsed.count { it.isUnlocked }
        val totalCount = maxOf(root.intVal("NumAchievements") ?: 0, parsed.size)
        val earnedPoints = parsed.filter { it.isUnlocked }.sumOf { it.points }
        val totalPoints = parsed.sumOf { it.points }

        return RaGameChecklist(
            gameId = gameId,
            gameTitle = gameTitle,
            consoleName = consoleName,
            unlockedCount = unlockedCount,
            totalCount = totalCount,
            earnedPoints = earnedPoints,
            totalPoints = totalPoints,
            achievements = parsed
        )
    }

    fun findMatchingRecentGame(
        feed: RetroAchievementsProfileFeed?,
        gameTitle: String
    ): RecentRaGame? {
        if (feed == null || feed.recentGames.isEmpty()) return null
        val target = normalizeTitle(gameTitle)
        if (target.isEmpty()) return null
        return feed.recentGames.firstOrNull { recent ->
            val candidate = normalizeTitle(recent.title)
            candidate == target || candidate.contains(target) || target.contains(candidate)
        }
    }

    private fun normalizeTitle(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9]"), "")
}

/**
 * RetroAchievements Web API client syncing profile points, rank, recently played
 * games, cached console catalogs, and live per-game achievement checklists.
 */
class HttpRetroAchievementsClient(
    private val httpClient: OkHttpClient,
    private val preferencesDataSource: LauncherPreferencesDataSource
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

    override suspend fun configure(username: String, apiKey: String) {
        this.username = username.trim()
        this.apiKey = apiKey.trim()
        if (this.username.isEmpty() || this.apiKey.isEmpty()) {
            _profileFeed.value = null
            _activeChecklist.value = null
            _checklistError.value = null
        }
    }

    fun clearActiveChecklist() {
        _activeChecklist.value = null
        _checklistError.value = null
    }

    override suspend fun fetchUserSummary(): Result<UserAchievementSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val user = username
                val key = apiKey
                if (user.isBlank() || key.isBlank()) {
                    error("Enter your RetroAchievements username and Web API key in Settings first.")
                }

                val encUser = URLEncoder.encode(user, "UTF-8")
                val encKey = URLEncoder.encode(key, "UTF-8")
                val url = "$API_BASE/API_GetUserSummary.php?u=$encUser&y=$encKey&g=5&a=5"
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

                val feed = RetroAchievementsJsonParser.parseUserSummary(json, user)
                _profileFeed.value = feed
                preferencesDataSource.setLastRaSyncEpochMs(System.currentTimeMillis())

                UserAchievementSummary(
                    username = feed.username,
                    totalPoints = feed.totalPoints,
                    rank = feed.rank
                )
            }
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
        raGameIdOverride: String?
    ): Result<RaGameChecklist> = withContext(Dispatchers.IO) {
        _isChecklistLoading.value = true
        _checklistError.value = null
        runCatching {
            val user = username
            val key = apiKey
            if (user.isBlank() || key.isBlank()) {
                error("Connect RetroAchievements in Settings first.")
            }

            val resolvedId = raGameIdOverride?.trim()?.takeIf { it.isNotEmpty() }
                ?: RetroAchievementsJsonParser.findMatchingRecentGame(_profileFeed.value, gameTitle)?.gameId
                ?: resolveViaConsoleCatalog(consoleId, gameTitle, key)
                ?: error("No RetroAchievements match found for '$gameTitle'. Set an RA Game ID in the game menu.")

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

            RetroAchievementsJsonParser.parseGameChecklist(json, resolvedId).also { checklist ->
                _activeChecklist.value = checklist
            }
        }.onFailure { err ->
            _checklistError.value = err.message ?: "Could not load RetroAchievements checklist."
        }.also {
            _isChecklistLoading.value = false
        }
    }

    private fun resolveViaConsoleCatalog(
        consoleId: String,
        gameTitle: String,
        apiKey: String
    ): String? {
        val cleanKey = consoleId.lowercase().removePrefix("romm_")
        val raConsoleId = RetroAchievementsJsonParser.RA_CONSOLE_IDS[cleanKey] ?: return null
        val cached = consoleCatalogCache[raConsoleId] ?: runCatching {
            val encKey = URLEncoder.encode(apiKey, "UTF-8")
            val url = "$API_BASE/API_GetGameList.php?i=$raConsoleId&f=1&y=$encKey"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            val body = httpClient.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body?.string().orEmpty()
            }
            RetroAchievementsJsonParser.parseConsoleGameList(body).also { list ->
                if (list.isNotEmpty()) consoleCatalogCache[raConsoleId] = list
            }
        }.getOrNull().orEmpty()

        return RetroAchievementsJsonParser.matchCatalogGame(cached, gameTitle)?.gameId
    }

    companion object {
        private const val API_BASE = "https://retroachievements.org/API"
        private const val USER_AGENT = "ConsoleFrontEnd-Android"
    }
}
