package com.kvn92.androidfrontend.data.model

/**
 * RetroAchievements achievement classification parsed from API `Type`.
 */
enum class RaAchievementType(val label: String, val shortBadge: String?) {
    MISSABLE("Missable", "MISSABLE"),
    PROGRESSION("Progression", "PROGRESSION"),
    WIN_CONDITION("Win Condition", "WIN"),
    STANDARD("Standard", null);

    companion object {
        fun fromApiType(raw: String?): RaAchievementType = when (raw?.trim()?.lowercase()) {
            "missable" -> MISSABLE
            "progression" -> PROGRESSION
            "win_condition", "wincondition", "win" -> WIN_CONDITION
            else -> STANDARD
        }
    }
}

/**
 * ROM hash verification outcome against RetroAchievements' supported file hashes.
 */
enum class RaHashVerificationStatus(val label: String) {
    CHECKING("Verifying Hash…"),
    VERIFIED("RA Verified"),
    MISMATCH("Hash Mismatch"),
    SET_MATCHED_BY_TITLE("RA Set Available"),
    NO_SET("No RA Set"),
    UNAVAILABLE("Not Checked")
}

data class RomRaVerificationResult(
    val gameId: String,
    val status: RaHashVerificationStatus,
    val computedHash: String? = null,
    val raGameId: String? = null,
    val raGameTitle: String? = null,
    val achievementCount: Int = 0,
    val totalPoints: Int = 0,
    val hint: String = "",
    val verifiedAtEpochMs: Long = 0L
) {
    val supportedFilesUrl: String?
        get() = raGameId?.takeIf { it.isNotBlank() }?.let {
            "https://retroachievements.org/game/$it/hashes"
        }
}

/**
 * Trophy Room top-level tab selection (Hardcore-first).
 */
enum class TrophyRoomTab(val label: String) {
    RECENT("Recent"),
    IN_PROGRESS("In Progress"),
    CLOSEST_TO_MASTERY("Closest to Mastery"),
    MASTERED("Mastered"),
    RECENT_UNLOCKS("Recent Unlocks")
}

/**
 * UI-safe immutable RetroAchievements profile, completion, and activity feed models.
 */
data class RecentRaGame(
    val gameId: String,
    val title: String,
    val consoleName: String,
    val unlockedCount: Int,
    val totalCount: Int,
    val hardcoreUnlockedCount: Int = unlockedCount,
    val highestAwardKind: String? = null,
    val lastPlayedDate: String = ""
) {
    val isMastered: Boolean
        get() = highestAwardKind.equals("mastered", ignoreCase = true) ||
            (totalCount > 0 && hardcoreUnlockedCount >= totalCount)

    val isBeatenHardcore: Boolean
        get() = highestAwardKind.equals("beaten-hardcore", ignoreCase = true) || isMastered

    val isHardcoreMastered: Boolean
        get() = isMastered

    val hardcorePercent: Float
        get() = if (totalCount > 0) (hardcoreUnlockedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) else 0f

    val hardcoreProgressFraction: Float
        get() = hardcorePercent

    val remainingForMastery: Int
        get() = (totalCount - hardcoreUnlockedCount).coerceAtLeast(0)
}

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
    val completionGames: List<RecentRaGame> = emptyList(),
    val isFromCache: Boolean = false,
    val cachedAtEpochMs: Long? = null
) {
    /**
     * Merged pool of all known RA games (completion progress + recent games, deduplicated by ID).
     */
    val allTrackedGames: List<RecentRaGame>
        get() {
            if (completionGames.isEmpty()) return recentGames
            val byId = LinkedHashMap<String, RecentRaGame>()
            completionGames.forEach { byId[it.gameId] = it }
            recentGames.forEach { recent ->
                val existing = byId[recent.gameId]
                if (existing == null) {
                    byId[recent.gameId] = recent
                } else {
                    byId[recent.gameId] = existing.copy(
                        unlockedCount = maxOf(existing.unlockedCount, recent.unlockedCount),
                        hardcoreUnlockedCount = maxOf(existing.hardcoreUnlockedCount, recent.hardcoreUnlockedCount),
                        totalCount = maxOf(existing.totalCount, recent.totalCount)
                    )
                }
            }
            return byId.values.toList()
        }

    val masteredCount: Int
        get() = allTrackedGames.count { it.isMastered }

    val masteredGameCount: Int
        get() = masteredCount

    val beatenHardcoreCount: Int
        get() = allTrackedGames.count { it.isBeatenHardcore }
}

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
    val badgeName: String,
    val type: RaAchievementType = RaAchievementType.STANDARD
) {
    val isSoftcoreOnly: Boolean
        get() = isUnlocked && !isHardcore
}

data class RaGameChecklist(
    val gameId: String,
    val gameTitle: String,
    val consoleName: String,
    val unlockedCount: Int,
    val totalCount: Int,
    val earnedPoints: Int,
    val totalPoints: Int,
    val achievements: List<RaAchievementItem>,
    val hardcoreUnlockedCount: Int = achievements.count { it.isHardcore },
    val hardcoreEarnedPoints: Int = achievements.filter { it.isHardcore }.sumOf { it.points },
    val isFromCache: Boolean = false,
    val cachedAtEpochMs: Long? = null,
    val matchSource: String = ""
) {
    val isMastered: Boolean
        get() = totalCount > 0 && hardcoreUnlockedCount >= totalCount

    val remainingForMastery: Int
        get() = (totalCount - hardcoreUnlockedCount).coerceAtLeast(0)

    val hardcoreProgressFraction: Float
        get() = if (totalCount > 0) (hardcoreUnlockedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) else 0f

    val missableRemainingCount: Int
        get() = achievements.count { it.type == RaAchievementType.MISSABLE && !it.isHardcore }
}
