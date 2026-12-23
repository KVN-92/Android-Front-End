package com.kvn92.androidfrontend.data.remote

/**
 * Pass 2 contract for RetroAchievements profile and achievement progress syncing.
 * Intentionally interface-only in Pass 1 with no fake or hardcoded implementations.
 */
interface RetroAchievementsClient {
    suspend fun configure(username: String, apiKey: String)
    suspend fun fetchUserSummary(): Result<UserAchievementSummary>
    suspend fun fetchGameProgress(gameHashOrId: String): Result<GameAchievementProgress>
}

data class UserAchievementSummary(
    val username: String,
    val totalPoints: Int,
    val rank: Int?
)

data class GameAchievementProgress(
    val gameId: String,
    val unlockedCount: Int,
    val totalCount: Int
)
