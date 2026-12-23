package com.kvn92.androidfrontend.data.remote.impl

import com.kvn92.androidfrontend.core.json.SimpleJson
import com.kvn92.androidfrontend.core.json.arr
import com.kvn92.androidfrontend.core.json.intVal
import com.kvn92.androidfrontend.core.json.obj
import com.kvn92.androidfrontend.core.json.str
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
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

/**
 * Pure Kotlin parser for RetroAchievements Web API JSON responses
 * (zero Android imports for JVM unit testing).
 */
object RetroAchievementsJsonParser {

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
 * games, and unlocked achievement progress.
 */
class HttpRetroAchievementsClient(
    private val httpClient: OkHttpClient,
    private val preferencesDataSource: LauncherPreferencesDataSource
) : RetroAchievementsClient {

    @Volatile
    private var username: String = ""

    @Volatile
    private var apiKey: String = ""

    private val _profileFeed = MutableStateFlow<RetroAchievementsProfileFeed?>(null)
    val profileFeed: StateFlow<RetroAchievementsProfileFeed?> = _profileFeed.asStateFlow()

    override suspend fun configure(username: String, apiKey: String) {
        this.username = username.trim()
        this.apiKey = apiKey.trim()
        if (this.username.isEmpty() || this.apiKey.isEmpty()) {
            _profileFeed.value = null
        }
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

    companion object {
        private const val API_BASE = "https://retroachievements.org/API"
        private const val USER_AGENT = "ConsoleFrontEnd-Android"
    }
}
