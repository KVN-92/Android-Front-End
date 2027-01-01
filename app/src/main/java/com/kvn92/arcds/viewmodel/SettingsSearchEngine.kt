package com.kvn92.arcds.viewmodel

data class SettingsSearchResult(
    val row: SettingsRow,
    val category: SettingsCategory,
    val sectionTitle: String,
    val title: String,
    val subtitle: String?,
    val valueLabel: String,
    val iconKey: SettingsRowIconKey,
    val matchedAliasHint: String? = null
)

/**
 * Pure-Kotlin instant search across all currently visible Settings rows,
 * including keyword aliases for consolidated or relocated sub-settings.
 */
object SettingsSearchEngine {

    private data class AliasEntry(
        val keywords: List<String>,
        val hint: String
    )

    private val ALIASES_BY_ROW: Map<SettingsRow, AliasEntry> = mapOf(
        SettingsRow.THEME_PACK to AliasEntry(
            keywords = listOf("theme", "oled", "dark", "light", "day mode", "night mode", "alabaster", "pitch black", "appearance"),
            hint = "Switch between OLED, Dark, and Light themes"
        ),
        SettingsRow.ANIMATED_BACKGROUND to AliasEntry(
            keywords = listOf("background", "wallpaper", "monolith", "liquid mesh", "sonic ripple", "prism cubes", "pixel cascade", "topographic", "silk waves", "aurora", "starfield", "plain canvas"),
            hint = "16 console-inspired backgrounds + Plain Canvas"
        ),
        SettingsRow.BACKGROUND_MOTION to AliasEntry(
            keywords = listOf("static background", "animated background", "freeze background", "motion", "0 fps", "still"),
            hint = "Switch any background between Animated and 0-FPS Static"
        ),
        SettingsRow.BOX_ART_STYLE to AliasEntry(
            keywords = listOf("3d box", "2d", "box art", "cover style", "flat", "3dboxes", "spine", "box style"),
            hint = "Prefer Transparent 3D Boxes or Flat 2D Covers"
        ),
        SettingsRow.CONSOLE_LOGO_STYLE to AliasEntry(
            keywords = listOf("logo", "console logo", "console logos", "white logo", "black logo", "colored logo", "auto logo", "border", "outline"),
            hint = "Auto (Match Theme), Colored, White, or Black with smart contrast outlines"
        ),
        SettingsRow.IMMERSIVE_MODE to AliasEntry(
            keywords = listOf("immersive", "fullscreen", "full screen", "status bar", "navigation bar", "hide bars"),
            hint = "Hide Android Status & Navigation Bars"
        ),
        SettingsRow.CONSOLE_VIEW_MODE to AliasEntry(
            keywords = listOf("console view", "carousel", "cover flow", "coverflow", "reel carousel", "grid", "list", "cylinder", "console layout"),
            hint = "Switch Consoles between Cover Flow Carousel, Grid & List"
        ),
        SettingsRow.CONSOLE_DENSITY to AliasEntry(
            keywords = listOf("console density", "grid density", "list density", "large", "medium", "small", "cylinder", "drum", "columns", "rows"),
            hint = "Grid (Large–Small) & List (Large–Medium / Cylinder)"
        ),
        SettingsRow.GAMES_VIEW_MODE to AliasEntry(
            keywords = listOf("game view", "game library view", "carousel", "cover flow", "coverflow", "grid", "list", "cylinder", "rom view"),
            hint = "Switch Games between Cover Flow Carousel, Grid & List"
        ),
        SettingsRow.GAMES_DENSITY to AliasEntry(
            keywords = listOf("game density", "grid density", "list density", "large", "medium", "small", "cylinder", "drum", "columns", "rows"),
            hint = "Grid (Large–Small) & List (Large–Medium / Cylinder)"
        ),
        SettingsRow.SCREEN_LAUNCH_ROUTING to AliasEntry(
            keywords = listOf("default app screen", "default game screen", "default emulator screen", "top screen", "bottom screen", "dual screen routing"),
            hint = "Includes Default App & Game Launch Screen"
        ),
        SettingsRow.MENU_MUSIC_VOLUME to AliasEntry(
            keywords = listOf("ambient bgm", "background music", "synth pad", "bgm"),
            hint = "Ambient Background Music & Volume"
        ),
        SettingsRow.CONTROLLER_LAYOUT to AliasEntry(
            keywords = listOf("button glyph", "swap buttons", "swap a/b", "xbox", "playstation", "nintendo", "ayn", "input mode"),
            hint = "Button Glyphs & A/B Confirm Swap"
        ),
        SettingsRow.AUTO_CLOSE_EMULATORS to AliasEntry(
            keywords = listOf("seamless switch", "force stop", "kill emulator", "background ram"),
            hint = "Unified Seamless & Shizuku Auto-Close"
        ),
        SettingsRow.ROMM_SERVER to AliasEntry(
            keywords = listOf("download folder", "new downloads", "sd card downloads", "cloud sync", "self hosted"),
            hint = "Includes New Downloads Folder Target"
        ),
        SettingsRow.PERFORMANCE_MODE to AliasEntry(
            keywords = listOf("battery saver", "wallpaper fps", "optimization profile", "60 fps", "30 fps", "frame rate", "low power"),
            hint = "Includes Battery Saver & Wallpaper FPS"
        ),
        SettingsRow.ABOUT_ARCDS to AliasEntry(
            keywords = listOf("what's new", "whats new", "changelog", "release notes", "credits", "artwork credits", "open source", "licenses", "version"),
            hint = "What's New Changelog & Artwork Credits"
        ),
        SettingsRow.DEV_SUBSYSTEM_TRACERS to AliasEntry(
            keywords = listOf("input trace", "launch intent", "network timing", "companion log", "video tracer"),
            hint = "5 Subsystem Diagnostic Tracers"
        ),
        SettingsRow.DEV_DEBUG_OVERLAYS to AliasEntry(
            keywords = listOf("fps counter", "telemetry pill", "hud", "focus overlay", "artwork size tag", "display id"),
            hint = "4 Live On-Screen HUD Overlays"
        ),
        SettingsRow.DEV_MAINTENANCE_SUITE to AliasEntry(
            keywords = listOf("diagnostic bundle", "stress test", "soak test", "garbage collection", "leak check", "low memory", "clear ram"),
            hint = "Bundle Export, 2m Stress Test & Memory Tools"
        ),
        SettingsRow.DEV_DUAL_SCREEN_SIMULATOR to AliasEntry(
            keywords = listOf("portrait simulator", "clamshell test", "virtual controller", "simulated dual"),
            hint = "Portrait Dual-Screen Clamshell Simulator"
        ),
        SettingsRow.DEVELOPER_SHOW_ALL_CONSOLES to AliasEntry(
            keywords = listOf("all consoles", "test consoles", "testing", "55 consoles", "empty consoles", "folder art"),
            hint = "Show all 55 catalog consoles for testing"
        )
    )

    fun search(
        query: String,
        state: SettingsUiState,
        limit: Int = 24
    ): List<SettingsSearchResult> {
        val visibleCategories = SettingsCategory.visibleCategories(state.preferences)
        val candidates = buildList {
            for (category in visibleCategories) {
                for (section in category.visibleSections(state)) {
                    for (row in section.rows) {
                        val pres = state.rowPresentations[row]
                            ?: SettingsPresentationBuilder.buildRow(row, state)
                        add(Triple(category, section, pres))
                    }
                }
            }
        }

        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) {
            return candidates.take(limit).map { (category, section, pres) ->
                SettingsSearchResult(
                    row = pres.row,
                    category = category,
                    sectionTitle = section.title,
                    title = pres.title,
                    subtitle = pres.subtitle,
                    valueLabel = pres.valueSummaryLabel,
                    iconKey = pres.iconKey,
                    matchedAliasHint = ALIASES_BY_ROW[pres.row]?.hint
                )
            }
        }

        val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val scored = mutableListOf<Pair<Int, SettingsSearchResult>>()

        for ((category, section, pres) in candidates) {
            val titleLower = pres.title.lowercase()
            val catLower = category.label.lowercase()
            val secLower = section.title.lowercase()
            val subLower = pres.subtitle?.lowercase().orEmpty()
            val descLower = pres.bottomDescription.lowercase()
            val valLower = pres.valueSummaryLabel.lowercase()
            val alias = ALIASES_BY_ROW[pres.row]
            val aliasKeywords = alias?.keywords.orEmpty()

            val allTokensMatch = tokens.all { token ->
                titleLower.contains(token) ||
                    catLower.contains(token) ||
                    secLower.contains(token) ||
                    subLower.contains(token) ||
                    descLower.contains(token) ||
                    valLower.contains(token) ||
                    aliasKeywords.any { kw -> kw.contains(token) }
            }
            if (!allTokensMatch) continue

            var score = 0
            if (titleLower == trimmed) score += 120
            if (titleLower.startsWith(trimmed)) score += 80
            if (titleLower.contains(trimmed)) score += 50
            val matchedAlias = aliasKeywords.any { kw ->
                kw.contains(trimmed) || tokens.any { t -> t.length >= 3 && kw.contains(t) }
            }
            if (matchedAlias) score += 45
            if (catLower.contains(trimmed) || secLower.contains(trimmed)) score += 25
            if (valLower.contains(trimmed) || subLower.contains(trimmed)) score += 20
            if (descLower.contains(trimmed)) score += 10

            scored += score to SettingsSearchResult(
                row = pres.row,
                category = category,
                sectionTitle = section.title,
                title = pres.title,
                subtitle = pres.subtitle,
                valueLabel = pres.valueSummaryLabel,
                iconKey = pres.iconKey,
                matchedAliasHint = if (matchedAlias && !titleLower.contains(trimmed)) alias?.hint else null
            )
        }

        return scored
            .sortedWith(compareByDescending<Pair<Int, SettingsSearchResult>> { it.first }.thenBy { it.second.row.ordinal })
            .take(limit)
            .map { it.second }
    }
}
