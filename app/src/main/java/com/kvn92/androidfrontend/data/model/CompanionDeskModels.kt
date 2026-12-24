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
 * Trophy checklist filter pills on the Companion Trophies tab.
 */
enum class CompanionTrophyFilter(val label: String) {
    ALL("All"),
    LOCKED("Locked"),
    UNLOCKED("Unlocked")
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
 * Pure-Kotlin Companion Desk resolvers testable on the JVM without Android dependencies.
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

    fun filterAchievements(
        items: List<RaAchievementItem>,
        filter: CompanionTrophyFilter
    ): List<RaAchievementItem> = when (filter) {
        CompanionTrophyFilter.ALL -> items
        CompanionTrophyFilter.LOCKED -> items.filter { !it.isUnlocked }
        CompanionTrophyFilter.UNLOCKED -> items.filter { it.isUnlocked }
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
