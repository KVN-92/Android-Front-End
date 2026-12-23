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
    val recentAchievements: List<RecentRaAchievement>
)
