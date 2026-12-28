package com.kvn92.androidfrontend.data.model

/**
 * Media showcase mode for the Companion Desk Collector Card.
 */
enum class CompanionMediaMode(val label: String) {
    COVER("Cover"),
    SNAP("Snap"),
    VIDEO("Clip")
}

/**
 * Trophy checklist filter pills on the Trophy Room and Companion RA Tracker.
 */
enum class CompanionTrophyFilter(val label: String) {
    NEXT_UP("Next Up"),
    PINNED("Pinned"),
    MISSABLE("Missable"),
    PROGRESSION("Progression"),
    WIN_CONDITION("Win"),
    LOCKED("Locked"),
    HARDCORE("Hardcore"),
    UNLOCKED("Unlocked"),
    ALL("All");

    companion object {
        /** Trimmed key filters surfaced in the primary Trophy Room checklist. */
        val TROPHY_ROOM_FILTERS: List<CompanionTrophyFilter> = listOf(
            NEXT_UP,
            PINNED,
            MISSABLE,
            UNLOCKED,
            ALL
        )
    }
}

/**
 * Result category filter chips on the Companion Search tab.
 */
enum class CompanionSearchFilter(val label: String) {
    ALL("All"),
    GAMES("Games"),
    CONSOLES("Consoles"),
    APPS("Apps")
}

/**
 * Reading scale presets for the low-glare dark TXT / MD guide reader.
 */
enum class GuideFontScale(val label: String, val fontSizeSp: Int, val lineHeightSp: Int) {
    SMALL("S", 11, 16),
    NORMAL("M", 13, 19),
    LARGE("L", 15, 22),
    XL("XL", 17, 25);

    fun smaller(): GuideFontScale {
        val idx = entries.indexOf(this)
        return entries[(idx - 1).coerceAtLeast(0)]
    }

    fun larger(): GuideFontScale {
        val idx = entries.indexOf(this)
        return entries[(idx + 1).coerceAtMost(entries.lastIndex)]
    }
}

/**
 * Pure-Kotlin Companion Desk & Achievement Hunter resolvers testable on the JVM
 * without Android dependencies.
 */
object CompanionDeskResolver {
    const val VIDEO_SNAP_DWELL_MS: Long = 520L

    private val ASCII_BOX_CHARS = charArrayOf('─', '═', '│', '┌', '╔')
    private val ASCII_PATTERNS = listOf("====", "----", "____", "+---", "|---")

    fun resolveSyncedConsoleId(
        activeSessionConsoleId: String?,
        activeSessionIsAndroidApp: Boolean,
        focusedPreview: FocusedItemPreview?
    ): String? {
        if (!activeSessionIsAndroidApp && !activeSessionConsoleId.isNullOrBlank()) {
            return activeSessionConsoleId
        }
        return focusedPreview?.consoleId?.takeIf { it.isNotBlank() }
    }

    fun isLiveSettingsInspectorActive(
        activeHub: LauncherHub,
        hasActiveGameSession: Boolean,
        focusedPreview: FocusedItemPreview?
    ): Boolean = !hasActiveGameSession &&
        activeHub == LauncherHub.SETTINGS &&
        focusedPreview?.hub == LauncherHub.SETTINGS

    fun selectDefaultMediaMode(
        hasCover: Boolean,
        hasSnap: Boolean,
        hasVideo: Boolean,
        reduceMotion: Boolean
    ): CompanionMediaMode = when {
        hasVideo && !reduceMotion -> CompanionMediaMode.VIDEO
        hasCover -> CompanionMediaMode.COVER
        hasSnap -> CompanionMediaMode.SNAP
        else -> CompanionMediaMode.COVER
    }

    fun availableMediaModes(
        hasCover: Boolean,
        hasSnap: Boolean,
        hasVideo: Boolean,
        reduceMotion: Boolean
    ): List<CompanionMediaMode> = buildList {
        if (hasCover || (!hasSnap && (!hasVideo || reduceMotion))) {
            add(CompanionMediaMode.COVER)
        }
        if (hasSnap) {
            add(CompanionMediaMode.SNAP)
        }
        if (hasVideo && !reduceMotion) {
            add(CompanionMediaMode.VIDEO)
        }
    }

    fun looksLikeAsciiWalkthrough(fileName: String?, sampleText: String): Boolean {
        if (fileName?.trim()?.endsWith(".txt", ignoreCase = true) == true) {
            return true
        }
        val slice = if (sampleText.length > 4_000) sampleText.substring(0, 4_000) else sampleText
        if (ASCII_PATTERNS.any { slice.contains(it) }) return true
        return slice.any { ch -> ch in ASCII_BOX_CHARS }
    }

    fun buildRaBadgeUrl(badgeName: String, isUnlocked: Boolean): String? {
        val clean = badgeName.trim()
        if (clean.isEmpty()) return null
        return "https://media.retroachievements.org/Badge/$clean${if (isUnlocked) "" else "_lock"}.png"
    }

    /**
     * Filters and prioritizes achievements for Hardcore hunters:
     * - `NEXT_UP`: hides Hardcore-unlocked achievements, retains Softcore-only unlocks
     *   (so Hardcore hunters know to re-earn them), and sorts Pinned -> Missable ->
     *   Progression -> Win Condition -> Softcore-only -> remaining locked.
     * - Other tabs float pinned items to the top within their filter.
     */
    fun filterAchievements(
        items: List<RaAchievementItem>,
        filter: CompanionTrophyFilter,
        pinnedIds: Set<String> = emptySet()
    ): List<RaAchievementItem> {
        val filtered = when (filter) {
            CompanionTrophyFilter.NEXT_UP -> items.filter { !it.isHardcore }
            CompanionTrophyFilter.PINNED -> items.filter { it.id in pinnedIds }
            CompanionTrophyFilter.MISSABLE -> items.filter { it.type == RaAchievementType.MISSABLE }
            CompanionTrophyFilter.PROGRESSION -> items.filter { it.type == RaAchievementType.PROGRESSION }
            CompanionTrophyFilter.WIN_CONDITION -> items.filter { it.type == RaAchievementType.WIN_CONDITION }
            CompanionTrophyFilter.LOCKED -> items.filter { !it.isUnlocked }
            CompanionTrophyFilter.HARDCORE -> items.filter { it.isHardcore }
            CompanionTrophyFilter.UNLOCKED -> items.filter { it.isUnlocked }
            CompanionTrophyFilter.ALL -> items
        }

        return if (filter == CompanionTrophyFilter.NEXT_UP) {
            filtered.sortedWith(
                compareBy<RaAchievementItem> { if (it.id in pinnedIds) 0 else 1 }
                    .thenBy { nextUpTypePriority(it) }
                    .thenBy { if (it.isSoftcoreOnly) 1 else 0 }
            )
        } else {
            filtered.sortedBy { if (it.id in pinnedIds) 0 else 1 }
        }
    }

    private fun nextUpTypePriority(item: RaAchievementItem): Int = when (item.type) {
        RaAchievementType.MISSABLE -> 0
        RaAchievementType.PROGRESSION -> 1
        RaAchievementType.WIN_CONDITION -> 2
        RaAchievementType.STANDARD -> 3
    }

    /**
     * Filters Trophy Room games by Hardcore-first tabs:
     * - `RECENT`: recent games in play order
     * - `IN_PROGRESS`: unmastered games with 1+ unlocks (hardcore or softcore)
     * - `CLOSEST_TO_MASTERY`: all unmastered games with at least 1 unlock,
     *   sorted highest Hardcore % first, then fewest remaining achievements
     * - `MASTERED`: games with 100% Hardcore Mastery
     */
    fun filterTrophyRoomGames(
        feed: RetroAchievementsProfileFeed?,
        tab: TrophyRoomTab
    ): List<RecentRaGame> {
        if (feed == null) return emptyList()
        val all = feed.allTrackedGames
        return when (tab) {
            TrophyRoomTab.RECENT -> feed.recentGames
            TrophyRoomTab.IN_PROGRESS -> all
                .filter { !it.isMastered && it.totalCount > 0 && (it.hardcoreUnlockedCount > 0 || it.unlockedCount > 0) }
                .sortedByDescending { it.lastPlayedDate }
            TrophyRoomTab.CLOSEST_TO_MASTERY -> all
                .filter { !it.isMastered && it.totalCount > 0 && (it.hardcoreUnlockedCount > 0 || it.unlockedCount > 0) }
                .sortedWith(
                    compareByDescending<RecentRaGame> { it.hardcorePercent }
                        .thenBy { it.remainingForMastery }
                        .thenByDescending { it.hardcoreUnlockedCount }
                        .thenBy { it.title.lowercase() }
                )
            TrophyRoomTab.MASTERED -> all
                .filter { it.isMastered }
                .sortedByDescending { it.totalCount }
            TrophyRoomTab.RECENT_UNLOCKS -> emptyList()
        }
    }

    /**
     * Detects newly unlocked (or newly Hardcore-upgraded) achievements between two refreshes
     * for the same game so Screen 2 can flash a brief gold trophy highlight pulse.
     */
    fun detectNewlyUnlockedAchievements(
        previous: RaGameChecklist?,
        current: RaGameChecklist?
    ): List<RaAchievementItem> {
        if (previous == null || current == null || previous.gameId != current.gameId) {
            return emptyList()
        }
        val prevById = previous.achievements.associateBy { it.id }
        return current.achievements.filter { now ->
            val before = prevById[now.id]
            when {
                before == null -> false
                !before.isUnlocked && now.isUnlocked -> true
                !before.isHardcore && now.isHardcore -> true
                else -> false
            }
        }
    }

    fun filterSearchResults(
        items: List<SearchResultItem>,
        filter: CompanionSearchFilter
    ): List<SearchResultItem> = when (filter) {
        CompanionSearchFilter.ALL -> items
        CompanionSearchFilter.GAMES -> items.filter { it.targetKey.startsWith("game:") }
        CompanionSearchFilter.CONSOLES -> items.filter { it.targetKey.startsWith("console:") }
        CompanionSearchFilter.APPS -> items.filter { it.targetKey.startsWith("app:") }
    }

    fun findMatchingGuideLineIndices(lines: List<String>, query: String): List<Int> {
        val clean = query.trim()
        if (clean.isEmpty()) return emptyList()
        return buildList {
            lines.forEachIndexed { index, line ->
                if (line.contains(clean, ignoreCase = true)) {
                    add(index)
                }
            }
        }
    }
}
