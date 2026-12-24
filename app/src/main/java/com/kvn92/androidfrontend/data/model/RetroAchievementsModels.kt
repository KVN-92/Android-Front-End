package com.kvn92.androidfrontend.data.model

/**
 * UI-safe immutable RetroAchievements profile and activity feed models.
 */
data class RecentRaGame(
    val gameId: String,
    val title: String,
    val consoleName: String,
    val unlockedCount: Int,
    val totalCount: Int
)

data class RecentRaAchievement(
    val title: String,
    val gameTitle: String,
    val points: Int,
    val isHardcore: Boolean,
    val dateAwarded: String
)

data class RetroAchievementsProfileFeed(
    val username: String,
    val totalPoints: Int,
    val softcorePoints: Int,
    val rank: Int?,
    val motto: String,
    val recentGames: List<RecentRaGame>,
    val recentAchievements: List<RecentRaAchievement>,
    val isFromCache: Boolean = false,
    val cachedAtEpochMs: Long? = null
)

data class RaCatalogGame(
    val gameId: String,
    val title: String,
    val consoleId: Int,
    val numAchievements: Int,
    val points: Int,
    val hashes: List<String> = emptyList()
)

data class RaAchievementItem(
    val id: String,
    val title: String,
    val description: String,
    val points: Int,
    val isUnlocked: Boolean,
    val isHardcore: Boolean,
    val dateEarned: String?,
    val badgeName: String
)

data class RaGameChecklist(
    val gameId: String,
    val gameTitle: String,
    val consoleName: String,
    val unlockedCount: Int,
    val totalCount: Int,
    val earnedPoints: Int,
    val totalPoints: Int,
    val achievements: List<RaAchievementItem>,
    val isFromCache: Boolean = false,
    val cachedAtEpochMs: Long? = null,
    val matchSource: String = ""
)
