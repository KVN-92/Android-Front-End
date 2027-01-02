package com.kvn92.arcds.viewmodel

import com.kvn92.arcds.core.shizuku.ShizukuPowerFeature
import com.kvn92.arcds.core.system.EmulatorOptimizationMode
import com.kvn92.arcds.core.system.InstalledAppInfo
import com.kvn92.arcds.core.system.OptimizationProfileMode
import com.kvn92.arcds.core.system.StorageUriUtils
import com.kvn92.arcds.data.local.LauncherPreferences
import com.kvn92.arcds.data.model.AppLaunchScreen
import com.kvn92.arcds.data.model.DeveloperLogEntry
import com.kvn92.arcds.data.model.FocusedItemPreview
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.LibraryDisplayDensity
import com.kvn92.arcds.data.model.LibraryViewMode
import com.kvn92.arcds.data.model.PerformanceHealthStatus
import com.kvn92.arcds.data.model.RomDownloadTarget
import com.kvn92.arcds.data.model.RommAuthMode
import com.kvn92.arcds.data.model.ScrapeQueueMode
import com.kvn92.arcds.data.model.ScreenModePreference
import com.kvn92.arcds.data.model.UiSoundPack
import com.kvn92.arcds.data.remote.impl.UpdateFlowState
import kotlin.math.roundToInt

/**
 * Pruned 8+1 Settings taxonomy (24 everyday rows + 7 condensed Developer rows).
 */
enum class SettingsRow(val title: String) {
    // 1. Appearance (5 rows)
    THEME_PACK("Theme"),
    ANIMATED_BACKGROUND("Background Style"),
    BACKGROUND_MOTION("Background Motion"),
    REDUCE_MOTION("Reduce Motion"),
    BOX_ART_STYLE("Box Art Style"),
    CONSOLE_LOGO_STYLE("Console Logos"),

    // 2. Display (6–9 rows)
    SCREEN_MODE("Display Mode"),
    IMMERSIVE_MODE("Immersive Mode"),
    REFRESH_RATE_LOCK("Screen Refresh Rate"),
    CONSOLE_VIEW_MODE("Console View"),
    CONSOLE_DENSITY("Console Density"),
    GAMES_VIEW_MODE("Game Library View"),
    GAMES_DENSITY("Game Library Density"),
    SCREEN_LAUNCH_ROUTING("Screen Launch Routing"),
    COMPANION_GAME_DIM("Bottom Screen During Games"),

    // 3. Audio (2–3 rows)
    UI_SOUND_PACK("UI Sound Pack"),
    UI_SFX_VOLUME("UI SFX Volume"),
    MENU_MUSIC_VOLUME("Menu Music Volume"),

    // 4. Controls (6 rows)
    CONTROLLER_LAYOUT("Controller Layout"),
    FLOATING_PROMPTS("Floating Button Prompts"),
    HAPTICS_INTENSITY("Vibration Strength"),
    SHORTCUT_L3("L3 Stick Click Shortcut"),
    SHORTCUT_R3("R3 Stick Click Shortcut"),
    CONTROLLER_SHORTCUTS_GUIDE("Controller Shortcuts Guide"),

    // 5. Library & Media (6–7 rows)
    ROM_FOLDER("ROM Folder"),
    SECONDARY_ROM_FOLDER("SD Card ROM Folder"),
    SCAN_ROMS("Scan ROM Folder"),
    ARTWORK_FOLDER("Game Art & Media Folder (ES-DE)"),
    SCRAPE_ARTWORK("Artwork Scrape Queue"),
    LAUNCHBOX_SCRAPER_OPTIONS("LaunchBox & Scraper Options"),
    STEAMGRIDDB_KEY("SteamGridDB API Key"),
    CLEAR_ARTWORK_CACHE("Clear Offline Artwork Cache"),

    // 6. Emulators (3 rows)
    EMULATOR_PROFILES("Emulator Profiles"),
    AUTO_CLOSE_EMULATORS("Auto-Close Background Emulators"),
    SHIZUKU_CONTROL("Shizuku Power Access (Optional)"),

    // 7. Services (2 rows)
    ROMM_SERVER("RomM Server & Login"),
    RETRO_ACHIEVEMENTS("RetroAchievements Account"),

    // 8. System (7 rows)
    PERFORMANCE_MODE("Performance Mode"),
    ONBOARDING_WIZARD("Run Onboarding Setup"),
    PERMISSIONS_CHECKLIST("Permissions & Readiness"),
    EXPORT_BACKUP("Export Launcher Backup"),
    RESTORE_BACKUP("Restore Launcher Backup"),
    CHECK_UPDATES("Check for App Updates"),
    ABOUT_ARCDS("About ArcDS"),

    // 9. Developer (8 condensed rows — hidden until unlocked or active)
    DEVELOPER_VIEW_LOGS("Developer Logs & Performance"),
    DEV_SPIKE_PROFILER("Spike & Leak Profiler"),
    DEV_DUAL_SCREEN_SIMULATOR("Portrait Dual-Screen Simulator"),
    DEVELOPER_SHOW_ALL_CONSOLES("Show All Consoles (Testing)"),
    DEV_SUBSYSTEM_TRACERS("Subsystem Log Tracers"),
    DEV_DEBUG_OVERLAYS("On-Screen Debug Overlays"),
    DEV_MAINTENANCE_SUITE("Maintenance & Stress Suite"),
    DEV_HIDE_OPTIONS("Hide Developer Options")
}

enum class SettingsSubSectionId {
    THEME_AND_MOTION,
    SCREEN_AND_REFRESH,
    LIBRARY_LAYOUT,
    DUAL_SCREEN_EXPERIENCE,
    SOUND_AND_MUSIC,
    GAMEPAD_AND_FEEDBACK,
    STICK_SHORTCUTS_AND_GUIDE,
    ROM_FOLDERS_SCANNING,
    ARTWORK_CACHE,
    EMULATOR_CORES,
    EMULATOR_LAUNCH_AUTOCLOSE,
    CONNECTED_ACCOUNTS,
    PERFORMANCE_AND_READINESS,
    BACKUP_AND_RESTORE,
    UPDATES_AND_ABOUT,
    DEV_DIAGNOSTICS_SIMULATION,
    DEV_TRACERS_OVERLAYS,
    DEV_MAINTENANCE_VISIBILITY
}

data class SettingsSubSection(
    val id: SettingsSubSectionId,
    val title: String,
    val rows: List<SettingsRow>
)

enum class SettingsCategory(
    val label: String,
    val sections: List<SettingsSubSection>
) {
    APPEARANCE(
        label = "Appearance",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.THEME_AND_MOTION,
                title = "Theme & Motion",
                rows = listOf(
                    SettingsRow.THEME_PACK,
                    SettingsRow.ANIMATED_BACKGROUND,
                    SettingsRow.BACKGROUND_MOTION,
                    SettingsRow.REDUCE_MOTION,
                    SettingsRow.BOX_ART_STYLE,
                    SettingsRow.CONSOLE_LOGO_STYLE
                )
            )
        )
    ),
    DISPLAY(
        label = "Display",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.SCREEN_AND_REFRESH,
                title = "Screen & Refresh",
                rows = listOf(
                    SettingsRow.SCREEN_MODE,
                    SettingsRow.IMMERSIVE_MODE,
                    SettingsRow.REFRESH_RATE_LOCK
                )
            ),
            SettingsSubSection(
                id = SettingsSubSectionId.LIBRARY_LAYOUT,
                title = "Library Layout",
                rows = listOf(
                    SettingsRow.CONSOLE_VIEW_MODE,
                    SettingsRow.CONSOLE_DENSITY,
                    SettingsRow.GAMES_VIEW_MODE,
                    SettingsRow.GAMES_DENSITY
                )
            ),
            SettingsSubSection(
                id = SettingsSubSectionId.DUAL_SCREEN_EXPERIENCE,
                title = "Dual-Screen Experience",
                rows = listOf(
                    SettingsRow.SCREEN_LAUNCH_ROUTING,
                    SettingsRow.COMPANION_GAME_DIM
                )
            )
        )
    ),
    AUDIO(
        label = "Audio",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.SOUND_AND_MUSIC,
                title = "Sound & Music",
                rows = listOf(
                    SettingsRow.UI_SOUND_PACK,
                    SettingsRow.UI_SFX_VOLUME,
                    SettingsRow.MENU_MUSIC_VOLUME
                )
            )
        )
    ),
    CONTROLS(
        label = "Controls",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.GAMEPAD_AND_FEEDBACK,
                title = "Gamepad & Feedback",
                rows = listOf(
                    SettingsRow.CONTROLLER_LAYOUT,
                    SettingsRow.FLOATING_PROMPTS,
                    SettingsRow.HAPTICS_INTENSITY
                )
            ),
            SettingsSubSection(
                id = SettingsSubSectionId.STICK_SHORTCUTS_AND_GUIDE,
                title = "Stick Shortcuts & Guide",
                rows = listOf(
                    SettingsRow.SHORTCUT_L3,
                    SettingsRow.SHORTCUT_R3,
                    SettingsRow.CONTROLLER_SHORTCUTS_GUIDE
                )
            )
        )
    ),
    LIBRARY_MEDIA(
        label = "Library & Media",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.ROM_FOLDERS_SCANNING,
                title = "ROM Folders & Scanning",
                rows = listOf(
                    SettingsRow.ROM_FOLDER,
                    SettingsRow.SECONDARY_ROM_FOLDER,
                    SettingsRow.SCAN_ROMS
                )
            ),
            SettingsSubSection(
                id = SettingsSubSectionId.ARTWORK_CACHE,
                title = "Artwork Scraper & Cache",
                rows = listOf(
                    SettingsRow.ARTWORK_FOLDER,
                    SettingsRow.SCRAPE_ARTWORK,
                    SettingsRow.LAUNCHBOX_SCRAPER_OPTIONS,
                    SettingsRow.STEAMGRIDDB_KEY,
                    SettingsRow.CLEAR_ARTWORK_CACHE
                )
            )
        )
    ),
    EMULATORS(
        label = "Emulators",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.EMULATOR_CORES,
                title = "Cores & Assignments",
                rows = listOf(
                    SettingsRow.EMULATOR_PROFILES
                )
            ),
            SettingsSubSection(
                id = SettingsSubSectionId.EMULATOR_LAUNCH_AUTOCLOSE,
                title = "Launch & Auto-Close",
                rows = listOf(
                    SettingsRow.AUTO_CLOSE_EMULATORS,
                    SettingsRow.SHIZUKU_CONTROL
                )
            )
        )
    ),
    SERVICES(
        label = "Services",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.CONNECTED_ACCOUNTS,
                title = "Connected Accounts",
                rows = listOf(
                    SettingsRow.ROMM_SERVER,
                    SettingsRow.RETRO_ACHIEVEMENTS
                )
            )
        )
    ),
    SYSTEM(
        label = "System",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.PERFORMANCE_AND_READINESS,
                title = "Performance & Readiness",
                rows = listOf(
                    SettingsRow.PERFORMANCE_MODE,
                    SettingsRow.ONBOARDING_WIZARD,
                    SettingsRow.PERMISSIONS_CHECKLIST
                )
            ),
            SettingsSubSection(
                id = SettingsSubSectionId.BACKUP_AND_RESTORE,
                title = "Backup & Restore",
                rows = listOf(
                    SettingsRow.EXPORT_BACKUP,
                    SettingsRow.RESTORE_BACKUP
                )
            ),
            SettingsSubSection(
                id = SettingsSubSectionId.UPDATES_AND_ABOUT,
                title = "Updates & About",
                rows = listOf(
                    SettingsRow.CHECK_UPDATES,
                    SettingsRow.ABOUT_ARCDS
                )
            )
        )
    ),
    DEVELOPER(
        label = "Developer",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.DEV_DIAGNOSTICS_SIMULATION,
                title = "Diagnostics & Simulation",
                rows = listOf(
                    SettingsRow.DEVELOPER_VIEW_LOGS,
                    SettingsRow.DEV_SPIKE_PROFILER,
                    SettingsRow.DEV_DUAL_SCREEN_SIMULATOR,
                    SettingsRow.DEVELOPER_SHOW_ALL_CONSOLES
                )
            ),
            SettingsSubSection(
                id = SettingsSubSectionId.DEV_TRACERS_OVERLAYS,
                title = "Tracers & Overlays",
                rows = listOf(
                    SettingsRow.DEV_SUBSYSTEM_TRACERS,
                    SettingsRow.DEV_DEBUG_OVERLAYS
                )
            ),
            SettingsSubSection(
                id = SettingsSubSectionId.DEV_MAINTENANCE_VISIBILITY,
                title = "Maintenance & Visibility",
                rows = listOf(
                    SettingsRow.DEV_MAINTENANCE_SUITE,
                    SettingsRow.DEV_HIDE_OPTIONS
                )
            )
        )
    );

    val rows: List<SettingsRow>
        get() = sections.flatMap { it.rows }

    fun visibleSections(
        hasRemovableSdCard: Boolean,
        hasDualScreen: Boolean = true,
        hasSecondaryDisplayHardware: Boolean = hasDualScreen,
        isUiSfxActive: Boolean = true
    ): List<SettingsSubSection> =
        sections.mapNotNull { section ->
            val filtered = section.rows.filter { row ->
                when {
                    row in SD_CARD_ONLY_ROWS && !hasRemovableSdCard -> false
                    row in DUAL_SCREEN_ONLY_ROWS && !hasDualScreen -> false
                    row == SettingsRow.SCREEN_MODE && !hasSecondaryDisplayHardware && !hasDualScreen -> false
                    row == SettingsRow.UI_SFX_VOLUME && !isUiSfxActive -> false
                    else -> true
                }
            }
            if (filtered.isEmpty()) null else section.copy(rows = filtered)
        }

    fun visibleSections(state: SettingsUiState): List<SettingsSubSection> =
        visibleSections(
            hasRemovableSdCard = state.storageState.hasRemovableSdCard,
            hasDualScreen = state.hasDualScreen,
            hasSecondaryDisplayHardware = state.displayState.hasSecondaryDisplay || state.hasDualScreen,
            isUiSfxActive = state.preferences.uiSfxEnabled && state.preferences.uiSoundPack != UiSoundPack.MUTED
        )

    fun visibleRows(
        hasRemovableSdCard: Boolean,
        hasDualScreen: Boolean = true,
        hasSecondaryDisplayHardware: Boolean = hasDualScreen,
        isUiSfxActive: Boolean = true
    ): List<SettingsRow> =
        visibleSections(
            hasRemovableSdCard = hasRemovableSdCard,
            hasDualScreen = hasDualScreen,
            hasSecondaryDisplayHardware = hasSecondaryDisplayHardware,
            isUiSfxActive = isUiSfxActive
        ).flatMap { it.rows }

    fun visibleRows(state: SettingsUiState): List<SettingsRow> =
        visibleSections(state).flatMap { it.rows }

    companion object {
        val SD_CARD_ONLY_ROWS: Set<SettingsRow> = setOf(
            SettingsRow.SECONDARY_ROM_FOLDER
        )

        val DUAL_SCREEN_ONLY_ROWS: Set<SettingsRow> = setOf(
            SettingsRow.SCREEN_LAUNCH_ROUTING,
            SettingsRow.COMPANION_GAME_DIM
        )

        fun visibleCategories(preferences: LauncherPreferences): List<SettingsCategory> =
            if (preferences.isDeveloperTabVisible) {
                entries
            } else {
                entries.filter { it != DEVELOPER }
            }

        fun categoryForRow(row: SettingsRow): SettingsCategory =
            entries.first { row in it.rows }

        fun subSectionForRow(row: SettingsRow): SettingsSubSection =
            categoryForRow(row).sections.first { row in it.rows }
    }
}

enum class SettingsRowIconKey {
    PALETTE,
    AUTO_AWESOME,
    MOTION,
    DISPLAY,
    FULLSCREEN,
    SPEED,
    VIEW_CAROUSEL,
    VIEW_DENSITY,
    ROUTING,
    BRIGHTNESS_DIM,
    VOLUME,
    MUSIC,
    GAMEPAD,
    VIBRATION,
    SHORTCUT,
    HELP_GUIDE,
    FOLDER,
    SD_CARD,
    SYNC,
    ARTWORK,
    KEY,
    CLEANUP,
    EMULATOR,
    POWER_BOLT,
    CLOUD_SERVER,
    TROPHY,
    MEMORY_PERF,
    SHIELD_CHECK,
    BACKUP_EXPORT,
    BACKUP_RESTORE,
    SYSTEM_UPDATE,
    INFO_ABOUT,
    BUG_REPORT,
    DUAL_SIMULATOR,
    RADAR_TRACERS,
    HUD_OVERLAYS,
    BUILD_TOOLS,
    VISIBILITY_OFF
}

sealed interface SettingsControlKind {
    data class Stepper(
        val valueLabel: String,
        val inlineProgress: Float? = null
    ) : SettingsControlKind

    data class Toggle(
        val checked: Boolean
    ) : SettingsControlKind

    data class ModalOrAction(
        val badgeLabel: String,
        val isHighlighted: Boolean = false,
        val useMonoFont: Boolean = true
    ) : SettingsControlKind
}

data class SettingsRowPresentation(
    val row: SettingsRow,
    val title: String,
    val subtitle: String? = null,
    val bottomDescription: String,
    val iconKey: SettingsRowIconKey,
    val control: SettingsControlKind,
    val hasCustomFolderOverride: Boolean = false
) {
    val canStepHorizontally: Boolean
        get() = control is SettingsControlKind.Stepper

    val valueSummaryLabel: String
        get() = when (val c = control) {
            is SettingsControlKind.Stepper -> c.valueLabel
            is SettingsControlKind.Toggle -> if (c.checked) "ON" else "OFF"
            is SettingsControlKind.ModalOrAction -> c.badgeLabel
        }
}

enum class AboutArcDsSection(val label: String) {
    WHATS_NEW("What's New"),
    CREDITS("Artwork & Credits")
}

enum class DeveloperGroupSheet(val title: String, val subtitle: String) {
    SUBSYSTEM_TRACERS(
        title = "Subsystem Log Tracers",
        subtitle = "Record targeted diagnostic events into Developer Logs when troubleshooting specific issues."
    ),
    DEBUG_OVERLAYS(
        title = "On-Screen Debug Overlays",
        subtitle = "Pin lightweight real-time telemetry pills directly onto your launcher screens."
    ),
    MAINTENANCE_SUITE(
        title = "Maintenance & Stress Suite",
        subtitle = "Export redacted diagnostic bundles, run soak tests, or verify low-memory recovery."
    )
}

data class DeveloperSheetItemPresentation(
    val id: String,
    val title: String,
    val description: String,
    val isToggle: Boolean,
    val checked: Boolean = false,
    val actionBadge: String = ""
)

data class BackupRestorePreview(
    val exportedAtIso: String,
    val appVersionName: String,
    val gamesCount: Int,
    val collectionsCount: Int,
    val customEmulatorsCount: Int,
    val sourceUriString: String
)

/**
 * Single source of truth computing Settings row descriptors, badges, icons, and Screen 2 previews.
 */
object SettingsPresentationBuilder {

    val HARDWARE_SCREEN_MODES: List<ScreenModePreference> = listOf(
        ScreenModePreference.AUTO,
        ScreenModePreference.REAL_DUAL_DISPLAY,
        ScreenModePreference.SINGLE_LANDSCAPE
    )

    fun buildAll(state: SettingsUiState): Map<SettingsRow, SettingsRowPresentation> =
        SettingsRow.entries.associateWith { row -> buildRow(row, state) }

    fun buildRow(row: SettingsRow, state: SettingsUiState): SettingsRowPresentation {
        val prefs = state.preferences
        return when (row) {
            // 1. APPEARANCE
            SettingsRow.THEME_PACK -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = prefs.themePack.tagline,
                bottomDescription = "${prefs.themePack.displayName} — ${prefs.themePack.tagline}. Switch seamlessly between OLED, Dark, and Light across all screens and menus.",
                iconKey = SettingsRowIconKey.PALETTE,
                control = SettingsControlKind.Stepper(prefs.themePack.displayName)
            )
            SettingsRow.ANIMATED_BACKGROUND -> {
                val bgSub = when {
                    prefs.animatedBackground == com.kvn92.arcds.data.model.AnimatedBackgroundStyle.OFF -> "Solid theme canvas"
                    prefs.backgroundMotionMode == com.kvn92.arcds.data.model.BackgroundMotionMode.STATIC -> "Static 0 FPS composition"
                    prefs.reduceMotion -> "Paused (Reduce Motion)"
                    else -> "${state.effectiveOptimizationConfig.targetBackdropFps} FPS animated"
                }
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = bgSub,
                    bottomDescription = "${prefs.animatedBackground.displayName} — ${prefs.animatedBackground.description}. Dynamically tints to the active console across OLED, Dark, and Light.",
                    iconKey = SettingsRowIconKey.AUTO_AWESOME,
                    control = SettingsControlKind.Stepper(prefs.animatedBackground.displayName)
                )
            }
            SettingsRow.BACKGROUND_MOTION -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = prefs.backgroundMotionMode.description,
                bottomDescription = "${prefs.backgroundMotionMode.displayName} — Choose Animated motion or a crisp 0-FPS Static keyframe of any background design (even in Lite Performance Mode).",
                iconKey = SettingsRowIconKey.MOTION,
                control = SettingsControlKind.Stepper(prefs.backgroundMotionMode.displayName)
            )
            SettingsRow.REDUCE_MOTION -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = if (prefs.reduceMotion) "Simplified transitions" else "Full console motion",
                bottomDescription = "Simplify page transitions, stop ambient pulsing halos, and skip launch ignition animations.",
                iconKey = SettingsRowIconKey.MOTION,
                control = SettingsControlKind.Toggle(prefs.reduceMotion)
            )
            SettingsRow.BOX_ART_STYLE -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = "Grid, List & Details cover art style",
                bottomDescription = "Prefer transparent 3D boxes in Grid, List, Cylinder List, and Details when available (falling back to flat 2D). The 3D Games Carousel always wraps flat 2D covers and real spines so boxes are never double-3D.",
                iconKey = SettingsRowIconKey.VIEW_CAROUSEL,
                control = SettingsControlKind.Stepper(
                    if (prefs.prefer3dBoxArt) "3D Box Preferred" else "2D Flat"
                )
            )
            SettingsRow.CONSOLE_LOGO_STYLE -> {
                val effective = prefs.consoleLogoVariant.resolveForTheme(prefs.themePack)
                val label = if (prefs.consoleLogoVariant == com.kvn92.arcds.data.model.ConsoleLogoVariant.AUTO) {
                    "Auto (${effective.displayName})"
                } else {
                    prefs.consoleLogoVariant.displayName
                }
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = prefs.consoleLogoVariant.description,
                    bottomDescription = "${prefs.consoleLogoVariant.displayName} — Auto uses White on OLED, Colored on Dark, and Black on Light with zero outlines. Low-contrast manual overrides automatically add a thin black or white contrast border around console logos.",
                    iconKey = SettingsRowIconKey.PALETTE,
                    control = SettingsControlKind.Stepper(label)
                )
            }

            // 2. DISPLAY
            SettingsRow.SCREEN_MODE -> {
                val label = when (prefs.screenModePreference) {
                    ScreenModePreference.SIMULATED_DUAL_PORTRAIT -> "Portrait Sim"
                    else -> prefs.screenModePreference.label
                }
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = state.displayState.activeMode.friendlyLabel,
                    bottomDescription = "${prefs.screenModePreference.subtitle}. Choose Auto Dual-Screen detection, lock Dual-Screen, or use Single-Screen.",
                    iconKey = SettingsRowIconKey.DISPLAY,
                    control = SettingsControlKind.Stepper(label)
                )
            }
            SettingsRow.IMMERSIVE_MODE -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = if (prefs.immersiveModeEnabled) {
                    "Hide Android status & navigation bars"
                } else {
                    "Show system status & navigation bars"
                },
                bottomDescription = "Keep both screens in edge-to-edge fullscreen with status and navigation bars hidden. Swipe from a screen edge to peek system bars temporarily.",
                iconKey = SettingsRowIconKey.FULLSCREEN,
                control = SettingsControlKind.Toggle(prefs.immersiveModeEnabled)
            )
            SettingsRow.REFRESH_RATE_LOCK -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = prefs.refreshRateLockMode.displayName,
                bottomDescription = "${prefs.refreshRateLockMode.displayName} — ${prefs.refreshRateLockMode.description}.",
                iconKey = SettingsRowIconKey.SPEED,
                control = SettingsControlKind.Stepper(prefs.refreshRateLockMode.shortLabel)
            )
            SettingsRow.CONSOLE_VIEW_MODE -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = "Applies to Library & RomM consoles",
                bottomDescription = "Switch Console Menu between the 11-card 3D Cover Flow Carousel, adaptive exact-fit Grid, or List (flat densities or 3D Cylinder). Single-Screen splits 50/50 with art on the right; Dual-Screen uses the full primary display.",
                iconKey = SettingsRowIconKey.VIEW_CAROUSEL,
                control = SettingsControlKind.Stepper(prefs.consoleViewMode.label)
            )
            SettingsRow.CONSOLE_DENSITY -> {
                val activeDensity = if (prefs.consoleViewMode == LibraryViewMode.LIST) {
                    prefs.consoleListDensity.coerceForList()
                } else {
                    prefs.consoleGridDensity.coerceForGrid()
                }
                val subtitle = when (prefs.consoleViewMode.coerceForConsoles()) {
                    LibraryViewMode.GRID ->
                        "Grid • Adaptive ${activeDensity.label} (zero cutoff)"
                    LibraryViewMode.LIST ->
                        if (activeDensity == LibraryDisplayDensity.CYLINDER) {
                            "List • 3D Cylinder drum with spring-bounce focus"
                        } else {
                            "List • Adaptive ${activeDensity.label} (zero cutoff)"
                        }
                    LibraryViewMode.CAROUSEL,
                    LibraryViewMode.BOOKSHELF ->
                        "Used when Console View is Grid or List"
                }
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = subtitle,
                    bottomDescription = "Grid supports Large, Medium, or Small adaptive zero-cutoff density with focus pop-out. List supports Large, Medium, or Cylinder (3D curved drum). Grid and List remember their choices independently.",
                    iconKey = SettingsRowIconKey.VIEW_DENSITY,
                    control = SettingsControlKind.Stepper(activeDensity.label)
                )
            }
            SettingsRow.GAMES_VIEW_MODE -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = "Carousel, Grid, List, or Alphabetical Bookshelf",
                bottomDescription = "Switch Game Library between the 9-card 3D Cover Flow Carousel, adaptive exact-fit Grid, List (flat or 3D Cylinder), or the Games-only alphabetical Collector Bookshelf with 3D pull-out boxes.",
                iconKey = SettingsRowIconKey.VIEW_CAROUSEL,
                control = SettingsControlKind.Stepper(prefs.gamesViewMode.label)
            )
            SettingsRow.GAMES_DENSITY -> {
                val activeDensity = when (prefs.gamesViewMode) {
                    LibraryViewMode.LIST -> prefs.gamesListDensity.coerceForList()
                    LibraryViewMode.BOOKSHELF -> prefs.gamesBookshelfDensity.coerceForBookshelf()
                    else -> prefs.gamesGridDensity.coerceForGrid()
                }
                val subtitle = when (prefs.gamesViewMode) {
                    LibraryViewMode.GRID ->
                        "Grid • Adaptive ${activeDensity.label} (zero cutoff)"
                    LibraryViewMode.LIST ->
                        if (activeDensity == LibraryDisplayDensity.CYLINDER) {
                            "List • 3D Cylinder drum with spring-bounce focus"
                        } else {
                            "List • Adaptive ${activeDensity.label} (zero cutoff)"
                        }
                    LibraryViewMode.BOOKSHELF ->
                        "Bookshelf • ${activeDensity.bookshelfVisibleShelves} Shelves (${activeDensity.label})"
                    LibraryViewMode.CAROUSEL ->
                        "Used when Game Library View is Grid, List, or Bookshelf"
                }
                val valueLabel = if (prefs.gamesViewMode == LibraryViewMode.BOOKSHELF) {
                    "${activeDensity.label} (${activeDensity.bookshelfVisibleShelves} Shelves)"
                } else {
                    activeDensity.label
                }
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = subtitle,
                    bottomDescription = "Grid supports Large, Medium, or Small adaptive density. List supports Large, Medium, or 3D Cylinder. Bookshelf supports Large (2 shelves), Medium (3 shelves), or Small (4 shelves).",
                    iconKey = SettingsRowIconKey.VIEW_DENSITY,
                    control = SettingsControlKind.Stepper(valueLabel)
                )
            }
            SettingsRow.SCREEN_LAUNCH_ROUTING -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = "Games: ${prefs.defaultEmulatorLaunchScreen.label} • Apps: ${prefs.defaultAppLaunchScreen.label}",
                bottomDescription = "Set default Top or Bottom launch screens for Games and Android Apps, plus per-emulator, per-core, and per-app overrides.",
                iconKey = SettingsRowIconKey.ROUTING,
                control = SettingsControlKind.ModalOrAction(
                    badgeLabel = "Configure",
                    isHighlighted = true
                )
            )
            SettingsRow.COMPANION_GAME_DIM -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = prefs.companionGameDimMode.subtitle,
                bottomDescription = "Control how Screen 2 behaves while playing a game on Screen 1 (${prefs.companionGameDimMode.label}: ${prefs.companionGameDimMode.subtitle}).",
                iconKey = SettingsRowIconKey.BRIGHTNESS_DIM,
                control = SettingsControlKind.Stepper(prefs.companionGameDimMode.label)
            )

            // 3. AUDIO
            SettingsRow.UI_SOUND_PACK -> {
                val effectivePack = if (prefs.uiSfxEnabled) prefs.uiSoundPack else UiSoundPack.MUTED
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = effectivePack.description,
                    bottomDescription = "${effectivePack.displayName} — ${effectivePack.description}. Selecting Muted automatically hides UI SFX Volume.",
                    iconKey = SettingsRowIconKey.VOLUME,
                    control = SettingsControlKind.Stepper(effectivePack.displayName)
                )
            }
            SettingsRow.UI_SFX_VOLUME -> {
                val pct = (prefs.uiSfxVolume * 100f).roundToInt().coerceIn(0, 100)
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = "Navigation & button cues",
                    bottomDescription = "Adjust controller navigation, page swoosh, and button confirm volume ($pct%).",
                    iconKey = SettingsRowIconKey.VOLUME,
                    control = SettingsControlKind.Stepper(
                        valueLabel = "$pct%",
                        inlineProgress = prefs.uiSfxVolume.coerceIn(0f, 1f)
                    )
                )
            }
            SettingsRow.MENU_MUSIC_VOLUME -> {
                val pct = prefs.effectiveMenuMusicPercent
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = if (pct == 0) "Off by default" else "Auto-pauses in games",
                    bottomDescription = if (pct == 0) {
                        "Ambient menu music is off. Step right to enable synth pad ambience or custom tracks from ${state.storageState.defaultMusicDisplayPath}."
                    } else {
                        "Ambient menu music playing at $pct%; automatically pauses when launching games or leaving ArcDS."
                    },
                    iconKey = SettingsRowIconKey.MUSIC,
                    control = SettingsControlKind.Stepper(
                        valueLabel = if (pct == 0) "Off" else "$pct%",
                        inlineProgress = (pct / 100f).coerceIn(0f, 1f)
                    )
                )
            }

            // 4. CONTROLS
            SettingsRow.CONTROLLER_LAYOUT -> {
                val preset = prefs.controllerLayout
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = preset.subtitle,
                    bottomDescription = "${preset.label} (${preset.subtitle}). Unifies on-screen button glyphs and physical A/B & X/Y confirm/back mapping; touch & controller auto-detection stays active.",
                    iconKey = SettingsRowIconKey.GAMEPAD,
                    control = SettingsControlKind.Stepper(preset.shortLabel)
                )
            }
            SettingsRow.FLOATING_PROMPTS -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = prefs.floatingPromptMode.subtitle,
                bottomDescription = "Control the console-tinted controller button prompts in the bottom corners (${prefs.floatingPromptMode.label}: ${prefs.floatingPromptMode.subtitle}).",
                iconKey = SettingsRowIconKey.GAMEPAD,
                control = SettingsControlKind.Stepper(prefs.floatingPromptMode.label)
            )
            SettingsRow.HAPTICS_INTENSITY -> {
                val pct = (prefs.hapticsIntensity * 100f).roundToInt().coerceIn(0, 100)
                val effectivePct = if (prefs.hapticsEnabled) pct else 0
                val label = when {
                    pct <= 0 -> "Off"
                    !prefs.hapticsEnabled -> "Muted"
                    else -> "$pct%"
                }
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = if (!prefs.hapticsEnabled && pct > 0) "Muted in Quick Settings ($pct%)" else "D-pad & button feedback",
                    bottomDescription = when {
                        pct <= 0 -> "Controller vibrations and keyboard haptics are off (0%). Step right to re-enable."
                        !prefs.hapticsEnabled -> "Haptics temporarily muted in Quick Settings (saved strength: $pct%). Step right or press A to unmute."
                        else -> "Adjust tactile vibration strength for navigation, button presses, and keyboard ($pct%)."
                    },
                    iconKey = SettingsRowIconKey.VIBRATION,
                    control = SettingsControlKind.Stepper(
                        valueLabel = label,
                        inlineProgress = (effectivePct / 100f).coerceIn(0f, 1f)
                    )
                )
            }
            SettingsRow.SHORTCUT_L3 -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = prefs.shortcutL3Action.summary,
                bottomDescription = "Customize Left Stick Click (L3): ${prefs.shortcutL3Action.summary}",
                iconKey = SettingsRowIconKey.SHORTCUT,
                control = SettingsControlKind.Stepper(prefs.shortcutL3Action.label)
            )
            SettingsRow.SHORTCUT_R3 -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = prefs.shortcutR3Action.summary,
                bottomDescription = "Customize Right Stick Click (R3): ${prefs.shortcutR3Action.summary}",
                iconKey = SettingsRowIconKey.SHORTCUT,
                control = SettingsControlKind.Stepper(prefs.shortcutR3Action.label)
            )
            SettingsRow.CONTROLLER_SHORTCUTS_GUIDE -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = "Button map & hold actions",
                bottomDescription = "Interactive reference of all ArcDS controller buttons, START Pages Menu, SELECT Quick Settings, X/Y shortcuts, and your live L3/R3 bindings.",
                iconKey = SettingsRowIconKey.HELP_GUIDE,
                control = SettingsControlKind.ModalOrAction("View Guide")
            )

            // 5. LIBRARY & MEDIA
            SettingsRow.ROM_FOLDER -> {
                val hasCustom = !prefs.romRootFolderUri.isNullOrBlank()
                val sub = when {
                    hasCustom -> StorageUriUtils.shortTreeLabel(prefs.romRootFolderUri)
                    state.storageState.hasAllFilesAccess -> state.storageState.defaultRomsDisplayPath
                    else -> "Tap to choose folder"
                }
                val badge = when {
                    hasCustom -> "Custom"
                    state.storageState.hasAllFilesAccess -> "Default"
                    else -> "Choose"
                }
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = sub,
                    bottomDescription = when {
                        hasCustom -> "Custom folder: ${StorageUriUtils.shortTreeLabel(prefs.romRootFolderUri)}. Press A to change or press X to reset to ${state.storageState.defaultRomsDisplayPath}."
                        state.storageState.hasAllFilesAccess -> "Using default ${state.storageState.defaultRomsDisplayPath}. Press A to override with a custom folder."
                        else -> "Grant storage access in Permissions & Readiness for ${state.storageState.defaultRomsDisplayPath}, or press A to pick a custom folder."
                    },
                    iconKey = SettingsRowIconKey.FOLDER,
                    control = SettingsControlKind.ModalOrAction(badge, isHighlighted = hasCustom),
                    hasCustomFolderOverride = hasCustom
                )
            }
            SettingsRow.SECONDARY_ROM_FOLDER -> {
                val hasCustom = !prefs.secondaryRomFolderUri.isNullOrBlank()
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = if (hasCustom) {
                        StorageUriUtils.shortTreeLabel(prefs.secondaryRomFolderUri)
                    } else {
                        "Merge SD card ROMs with Internal"
                    },
                    bottomDescription = if (hasCustom) {
                        "Connected: ${StorageUriUtils.shortTreeLabel(prefs.secondaryRomFolderUri)}. Merges with Internal library and keeps play time & favorites if unplugged. Press X to disconnect."
                    } else {
                        "Optional removable SD card ROM folder merged into your library alongside Internal storage."
                    },
                    iconKey = SettingsRowIconKey.SD_CARD,
                    control = SettingsControlKind.ModalOrAction(
                        badgeLabel = if (hasCustom) "Connected" else "Optional",
                        isHighlighted = hasCustom
                    ),
                    hasCustomFolderOverride = hasCustom
                )
            }
            SettingsRow.SCAN_ROMS -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = state.romScanSummary.takeIf { it.isNotBlank() } ?: "Index local games & systems",
                bottomDescription = state.romScanSummary.ifBlank {
                    "Scan your configured ROM folders into the launcher library and queue missing artwork for newly discovered games."
                },
                iconKey = SettingsRowIconKey.SYNC,
                control = SettingsControlKind.ModalOrAction(
                    badgeLabel = if (state.isScanningRoms) "Scanning…" else "Scan Now",
                    isHighlighted = state.isScanningRoms
                )
            )
            SettingsRow.ARTWORK_FOLDER -> {
                val hasCustom = !prefs.artworkFolderUri.isNullOrBlank()
                val sub = when {
                    hasCustom -> StorageUriUtils.shortTreeLabel(prefs.artworkFolderUri)
                    state.storageState.hasAllFilesAccess -> state.storageState.defaultGameArtDisplayPath
                    else -> "App-private artwork cache"
                }
                val badge = when {
                    hasCustom -> "Custom"
                    state.storageState.hasAllFilesAccess -> "Default"
                    else -> "App Cache"
                }
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = sub,
                    bottomDescription = when {
                        hasCustom -> "Custom ES-DE media folder: ${StorageUriUtils.shortTreeLabel(prefs.artworkFolderUri)}. Press X to reset to ${state.storageState.defaultGameArtDisplayPath}."
                        state.storageState.hasAllFilesAccess -> "Using ES-DE compatible ${state.storageState.defaultGameArtDisplayPath} (.nomedia enabled). Press A to override."
                        else -> "Using app-private cache until storage access is granted or a custom ES-DE media folder is chosen."
                    },
                    iconKey = SettingsRowIconKey.ARTWORK,
                    control = SettingsControlKind.ModalOrAction(badge, isHighlighted = hasCustom),
                    hasCustomFolderOverride = hasCustom
                )
            }
            SettingsRow.SCRAPE_ARTWORK -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = state.artworkStatus.takeIf { it.isNotBlank() } ?: "Covers, 3D boxes, logos & video previews",
                bottomDescription = "Open the bulk artwork scraper (LaunchBox GamesDB, ScreenScraper, SteamGridDB & Libretro) for all 3D box faces, video previews, and info.",
                iconKey = SettingsRowIconKey.ARTWORK,
                control = SettingsControlKind.ModalOrAction(
                    badgeLabel = if (state.isScrapingArtwork) state.artworkStatus else "Open Queue",
                    isHighlighted = state.isScrapingArtwork
                )
            )
            SettingsRow.LAUNCHBOX_SCRAPER_OPTIONS -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = "${prefs.launchBoxScraperConfig.providerOrder.label} • ${prefs.launchBoxScraperConfig.enabledMediaCount}/12 media",
                bottomDescription = "Configure zero-key LaunchBox GamesDB sync, provider & region priority, full-wrap auto-slicing, video previews, and every 3D box & media toggle.",
                iconKey = SettingsRowIconKey.ARTWORK,
                control = SettingsControlKind.ModalOrAction(
                    badgeLabel = if (prefs.launchBoxIndexedGamesCount > 0) "${prefs.launchBoxIndexedGamesCount} IDs" else "Configure",
                    isHighlighted = prefs.launchBoxIndexedGamesCount > 0
                )
            )
            SettingsRow.STEAMGRIDDB_KEY -> {
                val configured = prefs.steamGridDbApiKey.isNotBlank()
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = if (configured) "Hero banners & clear logos active" else "Optional widescreen art source",
                    bottomDescription = if (configured) {
                        "SteamGridDB API key configured — enriches your Artwork Scrape Queue with widescreen hero backdrops, grids, and transparent logos."
                    } else {
                        "Optional: add a free personal SteamGridDB API key alongside your scraper settings for high-res hero banners and clear logos."
                    },
                    iconKey = SettingsRowIconKey.KEY,
                    control = SettingsControlKind.ModalOrAction(
                        badgeLabel = if (configured) "Configured" else "Optional",
                        isHighlighted = configured
                    )
                )
            }
            SettingsRow.CLEAR_ARTWORK_CACHE -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = "Keeps custom art, videos & guides",
                bottomDescription = "Clear downloaded offline artwork cache (${state.artworkCacheLabel}) while preserving user-picked custom art, video snaps, and PDF/text guides.",
                iconKey = SettingsRowIconKey.CLEANUP,
                control = SettingsControlKind.ModalOrAction(state.artworkCacheLabel)
            )

            // 6. EMULATORS
            SettingsRow.EMULATOR_PROFILES -> {
                val total = state.consoleEmulatorRows.size
                val installed = state.consoleEmulatorRows.count { it.isInstalled }
                val badge = if (total > 0) "$installed/$total Ready" else "Manage"
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = "${prefs.emulatorOptimizationMode.label} preset • ${state.detectedRetroArchBuild?.label ?: "Standalone & RetroArch"}",
                    bottomDescription = "Assign standalone emulators or RetroArch cores across all 55 systems, auto-optimize for RetroAchievements or Performance, or pick custom apps.",
                    iconKey = SettingsRowIconKey.EMULATOR,
                    control = SettingsControlKind.ModalOrAction(
                        badgeLabel = badge,
                        isHighlighted = installed > 0
                    )
                )
            }
            SettingsRow.AUTO_CLOSE_EMULATORS -> {
                val enabled = prefs.seamlessAutoCloseEmulatorsOnSwitch
                val method = if (state.shizukuStatus.isReady && prefs.shizukuEnabled) {
                    "Shizuku clean force-stop active"
                } else {
                    "Standard Android background reclaim"
                }
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = if (enabled) method else "Keep previous emulator in RAM",
                    bottomDescription = "Automatically closes the previous background emulator when launching a different game to free RAM & CPU immediately (uses Shizuku force-stop when active, or standard Android reclaim; Screen 2 is never closed).",
                    iconKey = SettingsRowIconKey.POWER_BOLT,
                    control = SettingsControlKind.Toggle(enabled)
                )
            }
            SettingsRow.SHIZUKU_CONTROL -> {
                val pill = state.shizukuStatus.settingsSummaryPill(prefs.shizukuEnabled)
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = "Optional force-stop, permissions & exclusions",
                    bottomDescription = "Optional power integration — ArcDS works completely without it. View the offline setup tutorial, manage emulator exclusions, or one-tap grant permissions.",
                    iconKey = SettingsRowIconKey.POWER_BOLT,
                    control = SettingsControlKind.ModalOrAction(
                        badgeLabel = pill,
                        isHighlighted = state.shizukuStatus.isReady && prefs.shizukuEnabled
                    )
                )
            }

            // 7. SERVICES
            SettingsRow.ROMM_SERVER -> {
                val configured = prefs.rommBaseUrl.isNotBlank()
                val dlSuffix = if (state.storageState.hasRemovableSdCard) {
                    val target = if (prefs.romDownloadTarget == RomDownloadTarget.SECONDARY_SD &&
                        !prefs.secondaryRomFolderUri.isNullOrBlank()
                    ) "SD Card" else "Internal"
                    " • Downloads: $target"
                } else {
                    ""
                }
                val sub = when {
                    state.rommStatus.isNotBlank() -> "${state.rommStatus}$dlSuffix"
                    configured -> "${prefs.rommBaseUrl}$dlSuffix"
                    else -> "Self-hosted cloud ROM vault"
                }
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = sub,
                    bottomDescription = if (state.storageState.hasRemovableSdCard) {
                        "Connect your self-hosted RomM server and choose whether new cloud downloads save to Internal Storage or your SD Card ROM folder."
                    } else {
                        "Connect your self-hosted RomM server by IP or domain to browse, sync, and download your cloud ROM collection."
                    },
                    iconKey = SettingsRowIconKey.CLOUD_SERVER,
                    control = SettingsControlKind.ModalOrAction(
                        badgeLabel = if (configured) "Connected" else "Connect",
                        isHighlighted = configured
                    )
                )
            }
            SettingsRow.RETRO_ACHIEVEMENTS -> {
                val configured = prefs.raUsername.isNotBlank() && prefs.raApiKey.isNotBlank()
                val sub = when {
                    state.raStatus.isNotBlank() -> state.raStatus
                    configured -> prefs.raUsername
                    else -> "Trophies, mastery & checklists"
                }
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = sub,
                    bottomDescription = "Sign in with your RetroAchievements username and Web API key to track hardcore unlocks, completion badges, and companion checklists.",
                    iconKey = SettingsRowIconKey.TROPHY,
                    control = SettingsControlKind.ModalOrAction(
                        badgeLabel = if (configured) "Signed In" else "Sign In",
                        isHighlighted = configured
                    )
                )
            }

            // 8. SYSTEM
            SettingsRow.PERFORMANCE_MODE -> {
                val mode = when {
                    prefs.batterySaverMode && prefs.optimizationProfileMode != OptimizationProfileMode.BATTERY_SAVER ->
                        OptimizationProfileMode.BATTERY_SAVER
                    prefs.optimizationProfileMode !in OptimizationProfileMode.SETTINGS_MODES ->
                        OptimizationProfileMode.HIGH_END
                    else -> prefs.optimizationProfileMode
                }
                val valueLabel = if (mode == OptimizationProfileMode.AUTO) {
                    "Auto (${state.effectiveOptimizationConfig.resolvedTier.shortBadge})"
                } else {
                    mode.shortLabel
                }
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = "${state.deviceCapabilities.displayLabel} • ${state.effectiveOptimizationConfig.targetBackdropFps} FPS backdrop",
                    bottomDescription = "${mode.description}. Consolidates device tier tuning, animated wallpaper frame rate, artwork cache budget, and Battery Saver.",
                    iconKey = SettingsRowIconKey.MEMORY_PERF,
                    control = SettingsControlKind.Stepper(valueLabel)
                )
            }
            SettingsRow.ONBOARDING_WIZARD -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = "Controls, display mode, theme & media",
                bottomDescription = "Replay the 7-step ArcDS console setup wizard to switch Dual-Screen vs Single-Screen mode, pick controls, check permissions, scan ROMs, and configure video previews.",
                iconKey = SettingsRowIconKey.AUTO_AWESOME,
                control = SettingsControlKind.ModalOrAction(
                    badgeLabel = "7 Steps",
                    isHighlighted = !prefs.onboardingCompleted
                )
            )
            SettingsRow.PERMISSIONS_CHECKLIST -> {
                val granted = state.permissionsReadiness.grantedCount
                val total = state.permissionsReadiness.totalCount
                val allReady = total > 0 && granted >= total
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = "Storage, Home role, overlays & battery",
                    bottomDescription = "Review and grant Android permissions ($granted/$total ready): All Files storage, Default Home Launcher, dual-screen overlays, brightness, and battery.",
                    iconKey = SettingsRowIconKey.SHIELD_CHECK,
                    control = SettingsControlKind.ModalOrAction(
                        badgeLabel = "$granted/$total Ready",
                        isHighlighted = allReady
                    )
                )
            }
            SettingsRow.EXPORT_BACKUP -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = "Settings, cores & collections",
                bottomDescription = "Save a portable JSON snapshot of your launcher preferences, custom emulator cores, and collections (API keys & passwords excluded).",
                iconKey = SettingsRowIconKey.BACKUP_EXPORT,
                control = SettingsControlKind.ModalOrAction(
                    badgeLabel = if (state.isBackupBusy) "Working…" else "Export"
                )
            )
            SettingsRow.RESTORE_BACKUP -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = "Import & preview JSON snapshot",
                bottomDescription = "Pick an ArcDS backup JSON file, preview its game, collection, and custom core counts, and restore your setup live without overwriting secret credentials.",
                iconKey = SettingsRowIconKey.BACKUP_RESTORE,
                control = SettingsControlKind.ModalOrAction(
                    badgeLabel = if (state.isBackupBusy) "Working…" else "Restore"
                )
            )
            SettingsRow.CHECK_UPDATES -> {
                val badge = when (val u = state.updateState) {
                    is UpdateFlowState.Checking -> "Checking…"
                    is UpdateFlowState.Downloading -> "${(u.progressFraction * 100f).toInt()}%"
                    is UpdateFlowState.Verifying -> "Verifying"
                    is UpdateFlowState.UpdateAvailable -> "Get v${u.info.versionName}"
                    is UpdateFlowState.ReadyToInstall -> "Install v${u.versionName}"
                    is UpdateFlowState.UpToDate -> "Up to Date"
                    else -> "v${state.versionName}"
                }
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = "Installed v${state.versionName} (build ${state.versionCode})",
                    bottomDescription = "Check GitHub releases for new ArcDS builds, verify SHA-256 integrity, and install updates directly on your handheld.",
                    iconKey = SettingsRowIconKey.SYSTEM_UPDATE,
                    control = SettingsControlKind.ModalOrAction(
                        badgeLabel = badge,
                        isHighlighted = state.hasAppUpdateAvailable
                    )
                )
            }
            SettingsRow.ABOUT_ARCDS -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = "What's New changelog & open-source credits",
                bottomDescription = "Read offline release notes for v${state.versionName} and view artwork creators, console illustration credits, and open-source licenses.",
                iconKey = SettingsRowIconKey.INFO_ABOUT,
                control = SettingsControlKind.ModalOrAction("v${state.versionName}")
            )

            // 9. DEVELOPER
            SettingsRow.DEVELOPER_VIEW_LOGS -> {
                val perfHealth = state.performanceSnapshot.latest?.health ?: PerformanceHealthStatus.OPTIMAL
                val count = state.developerLogs.size
                val badge = when {
                    perfHealth != PerformanceHealthStatus.OPTIMAL -> perfHealth.label
                    count > 0 -> "$count Logged"
                    else -> "Clean"
                }
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = "Crash reports, FPS, memory & thermal telemetry",
                    bottomDescription = "Inspect recorded crashes, frame-time spikes, and live CPU/RAM/battery telemetry, or copy and export reports to ${state.developerLogFolderDisplay}.",
                    iconKey = SettingsRowIconKey.BUG_REPORT,
                    control = SettingsControlKind.ModalOrAction(
                        badgeLabel = badge,
                        isHighlighted = count > 0 || perfHealth != PerformanceHealthStatus.OPTIMAL
                    )
                )
            }
            SettingsRow.DEV_SPIKE_PROFILER -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = "Auto-pauses while playing games",
                bottomDescription = "Monitors sudden frame hitches, CPU/GPU spikes, thermal throttling, and retained heap growth while browsing menus (auto-pauses during gameplay).",
                iconKey = SettingsRowIconKey.SPEED,
                control = SettingsControlKind.Toggle(prefs.developerSpikeProfilerEnabled)
            )
            SettingsRow.DEV_DUAL_SCREEN_SIMULATOR -> {
                val active = prefs.screenModePreference == ScreenModePreference.SIMULATED_DUAL_PORTRAIT
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = "Split top/bottom clamshell test deck on 1 screen",
                    bottomDescription = "Simulate a dual-screen handheld in portrait orientation on single-screen hardware with an optional virtual gamepad deck for UI testing.",
                    iconKey = SettingsRowIconKey.DUAL_SIMULATOR,
                    control = SettingsControlKind.Toggle(active)
                )
            }
            SettingsRow.DEVELOPER_SHOW_ALL_CONSOLES -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = "Display all 55 built-in consoles (including 0-game folders)",
                bottomDescription = "Shows every built-in console and folder inside Library even when no local ROMs are scanned yet so you can inspect console cards, logos, and art.",
                iconKey = SettingsRowIconKey.DUAL_SIMULATOR,
                control = SettingsControlKind.Toggle(prefs.effectiveDevShowAllConsoles)
            )
            SettingsRow.DEV_SUBSYSTEM_TRACERS -> {
                val activeCount = prefs.activeDeveloperTracersCount
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = "Input, Launch, Network/Art, Dual-Screen & Video",
                    bottomDescription = "Open a compact toggle sheet for all 5 subsystem log tracers (Gamepad/Focus, Launch Intent, RomM/Artwork Timing, Dual-Screen, and Video Preview).",
                    iconKey = SettingsRowIconKey.RADAR_TRACERS,
                    control = SettingsControlKind.ModalOrAction(
                        badgeLabel = "$activeCount/5 Active",
                        isHighlighted = activeCount > 0
                    )
                )
            }
            SettingsRow.DEV_DEBUG_OVERLAYS -> {
                val activeCount = prefs.activeDeveloperOverlaysCount
                SettingsRowPresentation(
                    row = row,
                    title = row.title,
                    subtitle = "Telemetry HUD, Input Tag, Art Cache & Display ID",
                    bottomDescription = "Open a compact toggle sheet for the 4 live on-screen debug overlays (FPS/RAM HUD Pill, Input & Focus Tag, Artwork Cache Badges, and Display ID Pill).",
                    iconKey = SettingsRowIconKey.HUD_OVERLAYS,
                    control = SettingsControlKind.ModalOrAction(
                        badgeLabel = "$activeCount/4 Active",
                        isHighlighted = activeCount > 0
                    )
                )
            }
            SettingsRow.DEV_MAINTENANCE_SUITE -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = "Diagnostic bundle, 45s CPU/GPU/RAM stress test & GC",
                bottomDescription = "Run developer maintenance tools: export a redacted diagnostic bundle, run the 45-second autopilot CPU/GPU/RAM stress test, force GC leak check, or test low-memory trim.",
                iconKey = SettingsRowIconKey.BUILD_TOOLS,
                control = SettingsControlKind.ModalOrAction("5 Tools")
            )
            SettingsRow.DEV_HIDE_OPTIONS -> SettingsRowPresentation(
                row = row,
                title = row.title,
                subtitle = "Turn off active diagnostics & hide Developer tab",
                bottomDescription = "Disables any active tracers, debug overlays, spike profiler, and portrait simulator, then hides the Developer tab (tap the System Version Card 5 times to re-unlock).",
                iconKey = SettingsRowIconKey.VISIBILITY_OFF,
                control = SettingsControlKind.ModalOrAction("Hide Tab")
            )
        }
    }

    fun buildDeveloperSheetItems(
        sheet: DeveloperGroupSheet,
        state: SettingsUiState
    ): List<DeveloperSheetItemPresentation> {
        val prefs = state.preferences
        return when (sheet) {
            DeveloperGroupSheet.SUBSYSTEM_TRACERS -> listOf(
                DeveloperSheetItemPresentation(
                    id = "trace_input",
                    title = "Gamepad & Focus Trace",
                    description = "Logs controller button presses, stick navigation, and focus jumps.",
                    isToggle = true,
                    checked = prefs.developerTraceInputEnabled
                ),
                DeveloperSheetItemPresentation(
                    id = "trace_launch",
                    title = "Launch Intent Inspector",
                    description = "Logs exact Intent action, package, core extra, and display ID sent to emulators.",
                    isToggle = true,
                    checked = prefs.developerTraceLaunchEnabled
                ),
                DeveloperSheetItemPresentation(
                    id = "trace_network_media",
                    title = "RomM, Scraper & Artwork Timing",
                    description = "Tracks sync latency, cover download durations, and oversized bitmap warnings.",
                    isToggle = true,
                    checked = prefs.developerTraceNetworkMediaEnabled
                ),
                DeveloperSheetItemPresentation(
                    id = "trace_dual_screen",
                    title = "Dual-Screen & Companion Logger",
                    description = "Records secondary display hot-plug, companion lifecycle, and focus handoff.",
                    isToggle = true,
                    checked = prefs.developerTraceDualScreenEnabled
                ),
                DeveloperSheetItemPresentation(
                    id = "trace_video",
                    title = "Video Preview Playback Tracer",
                    description = "Tracks gameplay video snap startup latency, buffering, and fallback events.",
                    isToggle = true,
                    checked = prefs.developerTraceVideoEnabled
                )
            )
            DeveloperGroupSheet.DEBUG_OVERLAYS -> listOf(
                DeveloperSheetItemPresentation(
                    id = "overlay_hud",
                    title = "Live Telemetry HUD Pill",
                    description = "Corner pill showing live FPS, CPU load, heap memory, and battery draw.",
                    isToggle = true,
                    checked = prefs.developerOverlayHudEnabled
                ),
                DeveloperSheetItemPresentation(
                    id = "overlay_input_focus",
                    title = "Input & Focus Overlay",
                    description = "Shows last button command, dispatch latency, and active focus target.",
                    isToggle = true,
                    checked = prefs.developerOverlayInputFocusEnabled
                ),
                DeveloperSheetItemPresentation(
                    id = "overlay_artwork_info",
                    title = "Artwork Cache & Size Tags",
                    description = "Tags game tiles with source (RAM, Disk, Network) and decoded pixel dimensions.",
                    isToggle = true,
                    checked = prefs.developerOverlayArtworkInfoEnabled
                ),
                DeveloperSheetItemPresentation(
                    id = "overlay_display_focus",
                    title = "Dual-Screen Display & Focus Pill",
                    description = "Displays physical Display ID and focus ownership on Screen 1 and Screen 2.",
                    isToggle = true,
                    checked = prefs.developerOverlayDisplayFocusEnabled
                )
            )
            DeveloperGroupSheet.MAINTENANCE_SUITE -> listOf(
                DeveloperSheetItemPresentation(
                    id = "maint_export_bundle",
                    title = "Export Full Diagnostic Bundle",
                    description = "Saves crashes, spike logs, telemetry, and redacted settings to ${state.developerLogFolderDisplay}.",
                    isToggle = false,
                    actionBadge = "Export"
                ),
                DeveloperSheetItemPresentation(
                    id = "maint_stress_test",
                    title = "Surgical Stress Test & Pinpoint Profiler",
                    description = "◄ / ► Choose Full Suite or 6–8s Targeted Probe • Press A to run (saves to dated /ArcDS/logs/ folder, Hold B to abort).",
                    isToggle = false,
                    actionBadge = "◄ ${state.selectedStressTestTarget.badgeLabel} ►"
                ),
                DeveloperSheetItemPresentation(
                    id = "maint_force_gc",
                    title = "Force Memory Cleanup & Leak Check",
                    description = "Triggers garbage collection and checks retained objects after heavy browsing.",
                    isToggle = false,
                    actionBadge = "Run Check"
                ),
                DeveloperSheetItemPresentation(
                    id = "maint_low_memory",
                    title = "Test Low-Memory Recovery",
                    description = "Simulates an Android TRIM_MEMORY signal to verify graceful artwork cache eviction.",
                    isToggle = false,
                    actionBadge = "Simulate"
                ),
                DeveloperSheetItemPresentation(
                    id = "maint_clear_ram",
                    title = "Clear In-Memory Artwork & Log Stats",
                    description = "Evicts decoded Coil bitmaps from RAM without deleting saved cover files on disk.",
                    isToggle = false,
                    actionBadge = "Clear RAM"
                )
            )
        }
    }

    fun buildFocusedItemPreview(state: SettingsUiState): FocusedItemPreview {
        val row = state.focusedRow
        val presentation = state.rowPresentations[row] ?: buildRow(row, state)
        val category = SettingsCategory.categoryForRow(row)
        val section = SettingsCategory.subSectionForRow(row)
        val categoryLabel = if (category.sections.size <= 1) {
            category.label.uppercase()
        } else {
            "${category.label} • ${section.title}".uppercase()
        }
        val controlHint = when {
            presentation.canStepHorizontally -> "◄ / ► Step Value • Press A to Cycle • Y Search"
            presentation.hasCustomFolderOverride -> "Press A to Choose • Press X to Reset • Y Search"
            presentation.control is SettingsControlKind.Toggle -> "Press A to Toggle • Y Search"
            else -> "Press A to Open • Y Search"
        }
        return FocusedItemPreview(
            hub = LauncherHub.SETTINGS,
            title = presentation.title,
            subtitle = "$categoryLabel • ${state.displayState.activeMode.friendlyLabel}",
            description = presentation.bottomDescription,
            badgeText = "v${state.versionName}",
            canLaunch = true,
            launchTargetId = "setting:${row.name}",
            settingsCategory = categoryLabel,
            settingsValue = presentation.valueSummaryLabel,
            settingsControlHint = controlHint,
            settingsCanStep = presentation.canStepHorizontally
        )
    }
}

/**
 * Unified event contract for SettingsScreen and all Settings sub-pages/modals,
 * replacing 65+ individual lambda parameters.
 */
sealed interface SettingsUiEvent {
    // Top-level rail & row navigation
    data class SelectCategory(val category: SettingsCategory, val focusContent: Boolean) : SettingsUiEvent
    data class FocusRow(val row: SettingsRow) : SettingsUiEvent
    data class ActivateRow(val row: SettingsRow) : SettingsUiEvent
    data class StepRow(val row: SettingsRow, val forward: Boolean) : SettingsUiEvent
    data object TapVersionCard : SettingsUiEvent

    // Quick Settings Search (`Y`)
    data object OpenSearch : SettingsUiEvent
    data object DismissSearch : SettingsUiEvent
    data class UpdateSearchQuery(val query: String) : SettingsUiEvent
    data class FocusSearchResult(val index: Int) : SettingsUiEvent
    data class SelectSearchResult(val row: SettingsRow) : SettingsUiEvent

    // Custom Folder Reset modal
    data class RequestResetCustomFolder(val row: SettingsRow) : SettingsUiEvent
    data object ConfirmFolderReset : SettingsUiEvent
    data object DismissFolderReset : SettingsUiEvent

    // Launcher Backup & Restore confirmation modal
    data object ConfirmBackupRestore : SettingsUiEvent
    data object DismissBackupRestore : SettingsUiEvent

    // Unified About ArcDS modal
    data class SelectAboutSection(val section: AboutArcDsSection) : SettingsUiEvent
    data object DismissAboutModal : SettingsUiEvent

    // Condensed Developer multi-toggle / action sheets
    data class FocusDeveloperSheetItem(val index: Int) : SettingsUiEvent
    data class ActivateDeveloperSheetItem(val index: Int) : SettingsUiEvent
    data object DismissDeveloperSheet : SettingsUiEvent

    // Service credentials & Artwork scraper
    data class SaveSteamGridKey(val apiKey: String) : SettingsUiEvent
    data object DismissSteamGridKeyDialog : SettingsUiEvent
    data class SaveRommConfig(
        val baseUrl: String,
        val username: String,
        val password: String,
        val apiToken: String,
        val authMode: RommAuthMode
    ) : SettingsUiEvent
    data object ToggleRomDownloadTarget : SettingsUiEvent
    data object DismissRommDialog : SettingsUiEvent
    data class SaveRaConfig(val username: String, val apiKey: String) : SettingsUiEvent
    data object DismissRaDialog : SettingsUiEvent
    data class StartScrapeQueue(val mode: ScrapeQueueMode) : SettingsUiEvent
    data object CancelScrapeQueue : SettingsUiEvent
    data object DismissScrapeQueueModal : SettingsUiEvent
    data object OpenLaunchBoxOptionsModal : SettingsUiEvent
    data object DismissLaunchBoxOptionsModal : SettingsUiEvent
    data class UpdateLaunchBoxConfig(val config: com.kvn92.arcds.data.model.LaunchBoxScraperConfig) : SettingsUiEvent
    data object SyncLaunchBoxCatalogNow : SettingsUiEvent
    data object DismissControllerShortcutsGuide : SettingsUiEvent

    // Developer Logs modal
    data class CopyDeveloperLogEntry(val entry: DeveloperLogEntry) : SettingsUiEvent
    data object CopyAllDeveloperLogs : SettingsUiEvent
    data object CopyPerformanceReport : SettingsUiEvent
    data object ExportDeveloperLogs : SettingsUiEvent
    data object ExportFullDiagnosticBundle : SettingsUiEvent
    data object ForceGcAndLeakCheck : SettingsUiEvent
    data object ClearDeveloperLogs : SettingsUiEvent
    data object DismissDeveloperLogsModal : SettingsUiEvent

    // Emulator Profiles workspace
    data object OpenEmulatorProfiles : SettingsUiEvent
    data object DismissEmulatorDialog : SettingsUiEvent
    data class CycleEmulator(val consoleId: String, val forward: Boolean = true) : SettingsUiEvent
    data class SelectEmulatorFilterTab(val tab: EmulatorFilterTab) : SettingsUiEvent
    data class FocusEmulatorConsole(val index: Int, val enterCoresPane: Boolean) : SettingsUiEvent
    data class SelectEmulatorProfile(val consoleId: String, val profileId: String) : SettingsUiEvent
    data class OptimizeEmulatorMode(val mode: EmulatorOptimizationMode) : SettingsUiEvent
    data object RefreshObtainiumPack : SettingsUiEvent
    data class GetEmulatorOption(val option: EmulatorOptionUi) : SettingsUiEvent
    data object GetRetroArch : SettingsUiEvent
    data class RemoveCustomEmulator(val consoleId: String, val profileId: String) : SettingsUiEvent
    data class OpenAppPickerForConsole(val consoleId: String) : SettingsUiEvent
    data object DismissAppPicker : SettingsUiEvent
    data class AssignInstalledAppAsEmulator(val consoleId: String, val app: InstalledAppInfo) : SettingsUiEvent
    data object OpenCustomEmulatorDialog : SettingsUiEvent
    data object DismissCustomEmulatorDialog : SettingsUiEvent
    data class SaveCustomEmulator(
        val consoleId: String,
        val displayName: String,
        val packageName: String,
        val activityName: String,
        val launchAction: String,
        val uriExtraKey: String,
        val setAsDefault: Boolean
    ) : SettingsUiEvent
    data class DeleteCustomEmulator(val profileId: String) : SettingsUiEvent
    data class ToggleEmulatorBrand(val brand: EmulatorBrandGroup) : SettingsUiEvent
    data object ExpandEmulatorRail : SettingsUiEvent
    data class ActivateEmulatorHeaderItem(val index: Int) : SettingsUiEvent
    data object NavigateBackInEmulatorProfiles : SettingsUiEvent

    // Screen Launch Routing sub-page
    data object OpenScreenRouting : SettingsUiEvent
    data object DismissScreenRouting : SettingsUiEvent
    data class SetDefaultAppScreen(val screen: AppLaunchScreen) : SettingsUiEvent
    data class SetDefaultEmulatorScreen(val screen: AppLaunchScreen) : SettingsUiEvent
    data class CycleAppPreferredScreen(val app: InstalledAppInfo) : SettingsUiEvent
    data class ResetAppPreferredScreen(val app: InstalledAppInfo) : SettingsUiEvent
    data class CycleEmulatorPreferredScreen(val profileId: String) : SettingsUiEvent
    data class ResetEmulatorPreferredScreen(val profileId: String) : SettingsUiEvent

    // Shizuku Guide sub-page
    data object DismissShizukuGuide : SettingsUiEvent
    data class SelectShizukuChapter(val chapter: ShizukuGuideChapter) : SettingsUiEvent
    data object ToggleShizukuMasterEnabled : SettingsUiEvent
    data class ToggleShizukuFeature(val feature: ShizukuPowerFeature) : SettingsUiEvent
    data class ToggleShizukuExcludedPackage(val packageName: String) : SettingsUiEvent
    data object GetShizuku : SettingsUiEvent
    data object OpenShizukuApp : SettingsUiEvent
    data object OpenDeveloperOptionsForShizuku : SettingsUiEvent
    data object OpenAboutPhoneForShizuku : SettingsUiEvent
    data object RequestShizukuPermission : SettingsUiEvent
    data object RefreshShizukuStatus : SettingsUiEvent
    data object TestShizukuConnection : SettingsUiEvent
    data object AutoGrantPermissionsViaShizuku : SettingsUiEvent
    data object CopyShizukuAdbCommand : SettingsUiEvent

    // Sub-page haptics
    data object SubPageHapticTick : SettingsUiEvent
    data object SubPageHapticConfirm : SettingsUiEvent
    data object SubPageHapticBoundary : SettingsUiEvent
}
