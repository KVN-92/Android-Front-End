package com.kvn92.arcds.viewmodel

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.arcds.BuildConfig
import com.kvn92.arcds.core.cache.ArtworkDiskCache
import com.kvn92.arcds.core.cache.GridThumbnailCache
import com.kvn92.arcds.core.di.RemoteServicesRegistry
import com.kvn92.arcds.core.display.DisplayEnvironmentState
import com.kvn92.arcds.core.display.DualScreenEngine
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.input.ControllerPresenceMonitor
import com.kvn92.arcds.core.input.ControllerPresenceSnapshot
import com.kvn92.arcds.core.input.HapticFeedbackController
import com.kvn92.arcds.core.input.InputModePreference
import com.kvn92.arcds.core.shizuku.ShizukuController
import com.kvn92.arcds.core.shizuku.ShizukuPowerFeature
import com.kvn92.arcds.core.shizuku.ShizukuStatusSnapshot
import com.kvn92.arcds.core.system.AndroidSystemBridge
import com.kvn92.arcds.core.system.AppStorageLayout
import com.kvn92.arcds.core.system.AppStorageManager
import com.kvn92.arcds.core.system.ChangelogParser
import com.kvn92.arcds.core.system.DetectedRetroArchBuild
import com.kvn92.arcds.core.system.DeveloperLogRecorder
import com.kvn92.arcds.core.system.DeviceHardwareCapabilities
import com.kvn92.arcds.core.system.DeviceOptimizationResolver
import com.kvn92.arcds.core.system.EffectiveOptimizationConfig
import com.kvn92.arcds.core.system.OptimizationProfileMode
import com.kvn92.arcds.core.system.PerformanceTelemetryRecorder
import com.kvn92.arcds.core.system.RefreshRateLockMode
import com.kvn92.arcds.core.system.WallpaperPerformanceMode
import com.kvn92.arcds.core.system.EmulatorCyclingPolicy
import com.kvn92.arcds.core.system.EmulatorLaunchMeta
import com.kvn92.arcds.core.system.EmulatorLauncher
import com.kvn92.arcds.core.system.EmulatorOptimizationMode
import com.kvn92.arcds.core.system.EmulatorPresetCatalog
import com.kvn92.arcds.core.system.InstalledAppInfo
import com.kvn92.arcds.core.system.LauncherBackupManager
import com.kvn92.arcds.core.system.LayoutDefaultsLogFormatter
import com.kvn92.arcds.core.system.ObtainiumPackEntry
import com.kvn92.arcds.core.system.ObtainiumPackParser
import com.kvn92.arcds.core.system.ObtainiumPackSyncService
import com.kvn92.arcds.core.system.SafRomScanner
import com.kvn92.arcds.core.system.SaveSnapshotManager
import com.kvn92.arcds.core.system.StorageUriUtils
import com.kvn92.arcds.core.system.SystemStatusSnapshot
import com.kvn92.arcds.core.system.VideoSnapResolver
import com.kvn92.arcds.data.local.LauncherPreferences
import com.kvn92.arcds.data.local.LauncherPreferencesDataSource
import com.kvn92.arcds.data.local.dao.ConsoleDao
import com.kvn92.arcds.data.local.dao.EmulatorProfileDao
import com.kvn92.arcds.data.local.dao.GameDao
import com.kvn92.arcds.data.local.dao.ShortcutDao
import com.kvn92.arcds.data.local.entity.AppShortcutEntity
import com.kvn92.arcds.data.local.entity.EmulatorProfileEntity
import com.kvn92.arcds.data.local.entity.toModel
import com.kvn92.arcds.data.model.ActiveScreenMode
import com.kvn92.arcds.data.model.AnimatedBackgroundStyle
import com.kvn92.arcds.data.model.AppLaunchScreen
import com.kvn92.arcds.data.model.AppStorageState
import com.kvn92.arcds.data.model.BulkScrapeQueueState
import com.kvn92.arcds.data.model.ButtonGlyphStyle
import com.kvn92.arcds.data.model.CarouselControlId
import com.kvn92.arcds.data.model.CarouselCustomizationConfig
import com.kvn92.arcds.data.model.CarouselProfileTarget
import com.kvn92.arcds.data.model.CarouselStarterPreset
import com.kvn92.arcds.data.model.CompanionGameDimMode
import com.kvn92.arcds.data.model.ConsoleLogoVariant
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.DeveloperLogEntry
import com.kvn92.arcds.data.model.DeveloperLogFormatter
import com.kvn92.arcds.data.model.EmulatorProfile
import com.kvn92.arcds.data.model.PerformanceHealthStatus
import com.kvn92.arcds.data.model.PerformanceTelemetrySnapshot
import com.kvn92.arcds.data.model.FloatingPromptMode
import com.kvn92.arcds.data.model.FocusedItemPreview
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.LayoutDensityPreset
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.data.model.LibraryScreenScope
import com.kvn92.arcds.data.model.LibraryScreenStarterPreset
import com.kvn92.arcds.data.model.PermissionsReadinessResolver
import com.kvn92.arcds.data.model.PermissionsReadinessSnapshot
import com.kvn92.arcds.data.model.PreferredAppScreen
import com.kvn92.arcds.data.model.RomDownloadTarget
import com.kvn92.arcds.data.model.ScrapeQueueMode
import com.kvn92.arcds.data.model.ScreenModePreference
import com.kvn92.arcds.data.model.SettingsPaneFocus
import com.kvn92.arcds.data.model.ShortcutSlotAction
import com.kvn92.arcds.data.model.UiSoundPack
import com.kvn92.arcds.data.model.UnifiedLibraryLookBundle
import com.kvn92.arcds.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.arcds.data.remote.impl.GitHubAppUpdater
import com.kvn92.arcds.data.remote.impl.HttpRetroAchievementsClient
import com.kvn92.arcds.data.remote.impl.HttpRommClient
import com.kvn92.arcds.data.remote.impl.LayeredArtworkScraper
import com.kvn92.arcds.data.remote.impl.UpdateFlowState
import com.kvn92.arcds.data.remote.impl.mergeOnto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.roundToInt

enum class SettingsRow(val title: String) {
    SCREEN_MODE("Display Mode"),
    REFRESH_RATE_LOCK("Dual-Screen Refresh Rate"),
    APP_LAUNCH_SCREEN("Default Android App Screen"),
    EMULATOR_LAUNCH_SCREEN("Default Game / Emulator Screen"),
    SCREEN_LAUNCH_ROUTING("Screen Launch Routing"),
    COMPANION_GAME_DIM("Bottom Screen During Games"),
    ROM_FOLDER("ROM Folder"),
    SECONDARY_ROM_FOLDER("SD Card ROM Folder"),
    ROM_DOWNLOAD_TARGET("New Downloads Folder"),
    SCAN_ROMS("Scan ROM Folder"),
    ARTWORK_FOLDER("Game Art & Media Folder (ES-DE)"),
    EMULATOR_PROFILES("Emulator Profiles"),
    ROMM_SERVER("RomM Server & Login"),
    RETRO_ACHIEVEMENTS("RetroAchievements Account"),
    SCRAPE_ARTWORK("Artwork Scrape Queue"),
    STEAMGRIDDB_KEY("SteamGridDB API Key"),
    CLEAR_ARTWORK_CACHE("Clear Offline Artwork Cache"),
    THEME_PACK("Console Theme Pack"),
    ANIMATED_BACKGROUND("Animated Background"),
    WALLPAPER_PERFORMANCE("Video & Wallpaper Performance"),
    CONSOLE_LOGO_VARIANT("Console Logo Style"),
    LIBRARY_CUSTOMIZATION("Library Customization"),
    REDUCE_MOTION("Reduce Motion"),
    BATTERY_SAVER_MODE("Battery Saver Mode"),
    FLOATING_PROMPTS("Floating Button Prompts"),
    UI_SOUND_PACK("UI Sound Pack"),
    UI_SFX_VOLUME("UI SFX Volume"),
    AMBIENT_BGM("Ambient Background Music"),
    AMBIENT_BGM_VOLUME("Ambient BGM Volume"),
    OPTIMIZATION_PROFILE("Device Optimization Profile"),
    PERMISSIONS_CHECKLIST("Permissions & Readiness"),
    SHIZUKU_CONTROL("Shizuku (Optional)"),
    SEAMLESS_EMULATOR_SWITCH("Seamless Auto-Close on Switch"),
    CHECK_UPDATES("Check for App Updates"),
    WHATS_NEW("What's New (Changelog)"),
    ARTWORK_CREDITS("Artwork & Open-Source Credits"),
    INPUT_MODE("Input Mode"),
    BUTTON_GLYPH_STYLE("Button Glyph Style"),
    SWAP_FACE_BUTTONS("Swap A/B & X/Y Buttons"),
    HAPTICS_INTENSITY("Vibration Strength"),
    SHORTCUT_L3("L3 Stick Click Shortcut"),
    SHORTCUT_R3("R3 Stick Click Shortcut"),
    CONTROLLER_SHORTCUTS_GUIDE("Controller Shortcuts Guide"),
    DEVELOPER_VIEW_LOGS("Developer Logs & Performance"),
    DEV_SPIKE_PROFILER("Spike & Leak Profiler"),
    DEV_TRACE_INPUT("Gamepad & Focus Trace"),
    DEV_TRACE_LAUNCH("Launch Intent Inspector"),
    DEV_TRACE_NETWORK_MEDIA("RomM, Scraper & Artwork Timing"),
    DEV_TRACE_DUAL_SCREEN("Dual-Screen & Companion Logger"),
    DEV_TRACE_VIDEO("Video Preview Playback Tracer"),
    DEV_OVERLAY_HUD("Live Telemetry HUD Pill"),
    DEV_OVERLAY_INPUT_FOCUS("Input & Focus Overlay"),
    DEV_OVERLAY_ARTWORK_INFO("Artwork Cache & Size Tags"),
    DEV_OVERLAY_DISPLAY_FOCUS("Dual-Screen Display & Focus Pill"),
    DEV_EXPORT_FULL_BUNDLE("Export Full Diagnostic Bundle"),
    DEV_FULL_APP_STRESS_TEST("2-Minute Full-App Stress Test"),
    DEV_FORCE_GC_LEAK_CHECK("Force Memory Cleanup & Leak Check"),
    DEV_SIMULATE_LOW_MEMORY("Test Low-Memory Recovery"),
    DEV_CLEAR_COIL_RAM_CACHE("Clear In-Memory Artwork & Log Stats")
}

enum class SettingsSubSectionId {
    APPEARANCE,
    DISPLAY,
    AUDIO,
    CONTROLS,
    ROM_FOLDERS_SCANNING,
    ARTWORK_CACHE,
    EMULATORS,
    SERVICES,
    SYSTEM,
    DEVELOPER,
    DEVELOPER_TRACERS,
    DEVELOPER_OVERLAYS,
    DEVELOPER_MAINTENANCE
}

enum class EmulatorFilterTab(val label: String) {
    ALL("All"),
    INSTALLED("Installed"),
    MISSING("Missing"),
    CUSTOM("Custom")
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
                id = SettingsSubSectionId.APPEARANCE,
                title = "Appearance",
                rows = listOf(
                    SettingsRow.THEME_PACK,
                    SettingsRow.ANIMATED_BACKGROUND,
                    SettingsRow.WALLPAPER_PERFORMANCE,
                    SettingsRow.CONSOLE_LOGO_VARIANT,
                    SettingsRow.LIBRARY_CUSTOMIZATION,
                    SettingsRow.REDUCE_MOTION,
                    SettingsRow.BATTERY_SAVER_MODE
                )
            ),
            SettingsSubSection(
                id = SettingsSubSectionId.DISPLAY,
                title = "Display",
                rows = listOf(
                    SettingsRow.SCREEN_MODE,
                    SettingsRow.REFRESH_RATE_LOCK,
                    SettingsRow.APP_LAUNCH_SCREEN,
                    SettingsRow.EMULATOR_LAUNCH_SCREEN,
                    SettingsRow.SCREEN_LAUNCH_ROUTING,
                    SettingsRow.COMPANION_GAME_DIM
                )
            )
        )
    ),
    AUDIO_CONTROLS(
        label = "Audio & Controls",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.AUDIO,
                title = "Audio",
                rows = listOf(
                    SettingsRow.UI_SOUND_PACK,
                    SettingsRow.UI_SFX_VOLUME,
                    SettingsRow.AMBIENT_BGM,
                    SettingsRow.AMBIENT_BGM_VOLUME
                )
            ),
            SettingsSubSection(
                id = SettingsSubSectionId.CONTROLS,
                title = "Controls",
                rows = listOf(
                    SettingsRow.INPUT_MODE,
                    SettingsRow.BUTTON_GLYPH_STYLE,
                    SettingsRow.SWAP_FACE_BUTTONS,
                    SettingsRow.FLOATING_PROMPTS,
                    SettingsRow.HAPTICS_INTENSITY,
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
                    SettingsRow.ROM_DOWNLOAD_TARGET,
                    SettingsRow.SCAN_ROMS
                )
            ),
            SettingsSubSection(
                id = SettingsSubSectionId.ARTWORK_CACHE,
                title = "Artwork & Cache",
                rows = listOf(
                    SettingsRow.ARTWORK_FOLDER,
                    SettingsRow.SCRAPE_ARTWORK,
                    SettingsRow.CLEAR_ARTWORK_CACHE
                )
            )
        )
    ),
    EMULATORS(
        label = "Emulators",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.EMULATORS,
                title = "Emulators",
                rows = listOf(
                    SettingsRow.EMULATOR_PROFILES
                )
            )
        )
    ),
    SERVICES(
        label = "Services",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.SERVICES,
                title = "Services",
                rows = listOf(
                    SettingsRow.ROMM_SERVER,
                    SettingsRow.RETRO_ACHIEVEMENTS,
                    SettingsRow.STEAMGRIDDB_KEY
                )
            )
        )
    ),
    SYSTEM(
        label = "System",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.SYSTEM,
                title = "System",
                rows = listOf(
                    SettingsRow.OPTIMIZATION_PROFILE,
                    SettingsRow.PERMISSIONS_CHECKLIST,
                    SettingsRow.SHIZUKU_CONTROL,
                    SettingsRow.SEAMLESS_EMULATOR_SWITCH,
                    SettingsRow.CHECK_UPDATES,
                    SettingsRow.WHATS_NEW,
                    SettingsRow.ARTWORK_CREDITS
                )
            )
        )
    ),
    DEVELOPER(
        label = "Developer",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.DEVELOPER,
                title = "Diagnostics & Profiling",
                rows = listOf(
                    SettingsRow.DEVELOPER_VIEW_LOGS,
                    SettingsRow.DEV_SPIKE_PROFILER
                )
            ),
            SettingsSubSection(
                id = SettingsSubSectionId.DEVELOPER_TRACERS,
                title = "Subsystem Tracers",
                rows = listOf(
                    SettingsRow.DEV_TRACE_INPUT,
                    SettingsRow.DEV_TRACE_LAUNCH,
                    SettingsRow.DEV_TRACE_NETWORK_MEDIA,
                    SettingsRow.DEV_TRACE_DUAL_SCREEN,
                    SettingsRow.DEV_TRACE_VIDEO
                )
            ),
            SettingsSubSection(
                id = SettingsSubSectionId.DEVELOPER_OVERLAYS,
                title = "On-Screen Debug Overlays",
                rows = listOf(
                    SettingsRow.DEV_OVERLAY_HUD,
                    SettingsRow.DEV_OVERLAY_INPUT_FOCUS,
                    SettingsRow.DEV_OVERLAY_ARTWORK_INFO,
                    SettingsRow.DEV_OVERLAY_DISPLAY_FOCUS
                )
            ),
            SettingsSubSection(
                id = SettingsSubSectionId.DEVELOPER_MAINTENANCE,
                title = "Maintenance & Stress Tests",
                rows = listOf(
                    SettingsRow.DEV_FULL_APP_STRESS_TEST,
                    SettingsRow.DEV_EXPORT_FULL_BUNDLE,
                    SettingsRow.DEV_FORCE_GC_LEAK_CHECK,
                    SettingsRow.DEV_SIMULATE_LOW_MEMORY,
                    SettingsRow.DEV_CLEAR_COIL_RAM_CACHE
                )
            )
        )
    );

    val rows: List<SettingsRow>
        get() = sections.flatMap { it.rows }

    fun visibleSections(
        hasRemovableSdCard: Boolean,
        hasDualScreen: Boolean = true
    ): List<SettingsSubSection> =
        sections.mapNotNull { section ->
            val filtered = section.rows.filterNot { row ->
                (!hasRemovableSdCard && row in SD_CARD_ONLY_ROWS) ||
                    (!hasDualScreen && row in DUAL_SCREEN_ONLY_ROWS)
            }
            if (filtered.isEmpty()) null else section.copy(rows = filtered)
        }

    fun visibleRows(
        hasRemovableSdCard: Boolean,
        hasDualScreen: Boolean = true
    ): List<SettingsRow> =
        visibleSections(hasRemovableSdCard, hasDualScreen).flatMap { it.rows }

    companion object {
        val SD_CARD_ONLY_ROWS: Set<SettingsRow> = setOf(
            SettingsRow.SECONDARY_ROM_FOLDER,
            SettingsRow.ROM_DOWNLOAD_TARGET
        )

        val DUAL_SCREEN_ONLY_ROWS: Set<SettingsRow> = setOf(
            SettingsRow.APP_LAUNCH_SCREEN,
            SettingsRow.EMULATOR_LAUNCH_SCREEN,
            SettingsRow.SCREEN_LAUNCH_ROUTING,
            SettingsRow.COMPANION_GAME_DIM
        )

        fun categoryForRow(row: SettingsRow): SettingsCategory =
            entries.first { row in it.rows }

        fun subSectionForRow(row: SettingsRow): SettingsSubSection =
            categoryForRow(row).sections.first { row in it.rows }
    }
}

data class EmulatorOptionUi(
    val profileId: String,
    val displayName: String,
    val packageName: String,
    val isInstalled: Boolean,
    val isCustom: Boolean = false,
    val coreName: String? = null,
    val strategy: String = EmulatorLaunchMeta.STRATEGY_GENERIC_VIEW,
    val isRetroArchCore: Boolean = strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH,
    val supportsRetroAchievements: Boolean = false,
    val isRaBestForConsole: Boolean = false,
    val raNote: String? = null,
    val downloadUrl: String? = null,
    val obtainiumAppJson: String? = null,
    val isFromObtainiumRefresh: Boolean = false,
    val preferredScreen: PreferredAppScreen = PreferredAppScreen.DEFAULT
)

data class ConsoleEmulatorAssignment(
    val consoleId: String,
    val consoleName: String,
    val shortName: String,
    val selectedProfileId: String,
    val selectedEmulatorName: String,
    val isInstalled: Boolean,
    val availableOptions: List<EmulatorOptionUi>,
    val manufacturer: String = ""
) {
    val standaloneOptions: List<EmulatorOptionUi>
        get() = availableOptions.filter { !it.isRetroArchCore }

    val retroArchCoreOptions: List<EmulatorOptionUi>
        get() = availableOptions.filter { it.isRetroArchCore }
}

enum class ShizukuGuideChapter(val label: String, val subtitle: String) {
    WITH_VS_WITHOUT("With vs. Without", "Differences & Save Safety"),
    STATUS_CONTROLS("Status & Controls", "Live status & 8 toggles"),
    SETUP_TUTORIAL("Setup Guide", "5-step offline tutorial"),
    EXCLUDED_EMULATORS("Excluded Emulators", "Auto-close exclusions"),
    TROUBLESHOOTING("Reboots & FAQ", "Wireless ADB & tips")
}

data class ShizukuExcludedEmulatorUi(
    val packageName: String,
    val displayName: String,
    val isExcluded: Boolean,
    val consoleHint: String
)

sealed interface SettingsUiEffect {
    data object RequestDefaultHomeRole : SettingsUiEffect
    data object RequestAllFilesStorageAccess : SettingsUiEffect
    data class LaunchSafFolderPicker(val initialUri: String? = null) : SettingsUiEffect
    data class LaunchSecondaryRomFolderPicker(val initialUri: String? = null) : SettingsUiEffect
    data object LaunchArtworkFolderPicker : SettingsUiEffect
    data object OpenUnknownSourcesSettings : SettingsUiEffect
}

data class SettingsUiState(
    val preferences: LauncherPreferences = LauncherPreferences(),
    val storageState: AppStorageState = AppStorageState(),
    val displayState: DisplayEnvironmentState = DisplayEnvironmentState(),
    val controllerPresence: ControllerPresenceSnapshot = ControllerPresenceSnapshot(),
    val systemStatus: SystemStatusSnapshot = SystemStatusSnapshot(),
    val permissionsReadiness: PermissionsReadinessSnapshot = PermissionsReadinessSnapshot(emptyList()),
    val focusedIndex: Int = SettingsRow.THEME_PACK.ordinal,
    val selectedCategory: SettingsCategory = SettingsCategory.APPEARANCE,
    val paneFocus: SettingsPaneFocus = SettingsPaneFocus.RAIL,
    val versionName: String = BuildConfig.VERSION_NAME,
    val versionCode: Int = BuildConfig.VERSION_CODE,
    val pass2ServicesConnected: Int = 0,
    val isScanningRoms: Boolean = false,
    val romScanSummary: String = "",
    val isSyncingRomm: Boolean = false,
    val rommStatus: String = "",
    val raStatus: String = "",
    val isScrapingArtwork: Boolean = false,
    val artworkStatus: String = "",
    val artworkCacheLabel: String = "0 cached",
    val scrapeQueueState: BulkScrapeQueueState = BulkScrapeQueueState(),
    val updateState: UpdateFlowState = UpdateFlowState.Idle,
    val consoleEmulatorRows: List<ConsoleEmulatorAssignment> = emptyList(),
    val customEmulators: List<EmulatorProfile> = emptyList(),
    val allEmulatorProfilesForRouting: List<EmulatorProfile> = emptyList(),
    val installedAppsForPicker: List<InstalledAppInfo> = emptyList(),
    val detectedRetroArchBuild: DetectedRetroArchBuild? = null,
    val isObtainiumInstalled: Boolean = false,
    val isRefreshingObtainiumPack: Boolean = false,
    val obtainiumPackStatusLabel: String = "Obtainium Pack (Built-in)",
    val appPickerConsoleId: String? = null,
    val showEmulatorDialog: Boolean = false,
    val showCustomEmulatorDialog: Boolean = false,
    val emulatorDialogFocusedIndex: Int = 0,
    val emulatorPaneFocus: EmulatorProfilesPaneFocus = EmulatorProfilesPaneFocus.CONSOLES,
    val emulatorCoreFocusedIndex: Int = 0,
    val emulatorExpandedBrand: EmulatorBrandGroup? = null,
    val emulatorRailFocusedIndex: Int = 0,
    val emulatorCardSubActionIndex: Int = 0,
    val emulatorHeaderFocusedIndex: Int = 0,
    val emulatorHeaderReturnPane: EmulatorProfilesPaneFocus = EmulatorProfilesPaneFocus.CONSOLES,
    val emulatorFilterTab: EmulatorFilterTab = EmulatorFilterTab.ALL,
    val showSteamGridKeyDialog: Boolean = false,
    val showRommDialog: Boolean = false,
    val showRaDialog: Boolean = false,
    val showScraperQueueModal: Boolean = false,
    val showCreditsModal: Boolean = false,
    val showControllerShortcutsGuide: Boolean = false,
    val showDeveloperLogsModal: Boolean = false,
    val showScreenRoutingModal: Boolean = false,
    val developerLogs: List<DeveloperLogEntry> = emptyList(),
    val performanceSnapshot: PerformanceTelemetrySnapshot = PerformanceTelemetrySnapshot(),
    val developerLogFolderDisplay: String = "/ArcDS/logs",
    val developerLogStatus: String = "",
    val pendingFolderResetRow: SettingsRow? = null,
    val pendingFolderResetFocusedIndex: Int = 0,
    val shizukuStatus: ShizukuStatusSnapshot = ShizukuStatusSnapshot(),
    val showShizukuGuide: Boolean = false,
    val shizukuGuideChapter: ShizukuGuideChapter = ShizukuGuideChapter.WITH_VS_WITHOUT,
    val shizukuExcludedEmulators: List<ShizukuExcludedEmulatorUi> = emptyList(),
    val shizukuTestResultMessage: String = "",
    val isTestingShizuku: Boolean = false,
    val carouselCustomizer: CarouselCustomizerUiState = CarouselCustomizerUiState(),
    val libraryCustomizationHub: LibraryCustomizationHubUiState = LibraryCustomizationHubUiState(),
    val unifiedScreenStudio: UnifiedScreenStudioUiState = UnifiedScreenStudioUiState(),
    val deviceCapabilities: DeviceHardwareCapabilities = DeviceHardwareCapabilities(
        manufacturer = Build.MANUFACTURER.orEmpty(),
        model = Build.MODEL.orEmpty(),
        device = Build.DEVICE.orEmpty(),
        hardware = Build.HARDWARE.orEmpty(),
        socModel = "",
        totalRamMb = 6144,
        cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
        isLowRamDevice = false,
        sdkInt = Build.VERSION.SDK_INT
    )
) {
    val effectiveOptimizationConfig: EffectiveOptimizationConfig
        get() = DeviceOptimizationResolver.resolveConfig(
            caps = deviceCapabilities,
            profileMode = preferences.optimizationProfileMode,
            wallpaperMode = preferences.wallpaperPerformanceMode,
            batterySaverMode = preferences.batterySaverMode
        )

    val hasDualScreen: Boolean
        get() = displayState.activeMode != ActiveScreenMode.SINGLE_LANDSCAPE

    val focusedRow: SettingsRow
        get() = SettingsRow.entries.getOrElse(focusedIndex) { SettingsRow.THEME_PACK }

    val hasFocusedCustomFolderOverride: Boolean
        get() = when (focusedRow) {
            SettingsRow.ROM_FOLDER -> !preferences.romRootFolderUri.isNullOrBlank()
            SettingsRow.SECONDARY_ROM_FOLDER -> !preferences.secondaryRomFolderUri.isNullOrBlank()
            SettingsRow.ARTWORK_FOLDER -> !preferences.artworkFolderUri.isNullOrBlank()
            else -> false
        }

    val filteredEmulatorRows: List<ConsoleEmulatorAssignment>
        get() = when (emulatorFilterTab) {
            EmulatorFilterTab.ALL -> consoleEmulatorRows
            EmulatorFilterTab.INSTALLED -> consoleEmulatorRows.filter { it.isInstalled }
            EmulatorFilterTab.MISSING -> consoleEmulatorRows.filter { !it.isInstalled }
            EmulatorFilterTab.CUSTOM -> emptyList()
        }

    val hasOpenModal: Boolean
        get() = showEmulatorDialog || showCustomEmulatorDialog || appPickerConsoleId != null ||
            showSteamGridKeyDialog || showRommDialog || showRaDialog || showScraperQueueModal ||
            showCreditsModal || showControllerShortcutsGuide || showDeveloperLogsModal ||
            showScreenRoutingModal || showShizukuGuide || pendingFolderResetRow != null ||
            carouselCustomizer.isOpen || libraryCustomizationHub.isOpen || unifiedScreenStudio.isOpen

    val hasAppUpdateAvailable: Boolean
        get() = updateState is UpdateFlowState.UpdateAvailable ||
            updateState is UpdateFlowState.ReadyToInstall
}

class SettingsViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val systemBridge: AndroidSystemBridge,
    private val dualScreenEngine: DualScreenEngine,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val appStorageManager: AppStorageManager,
    private val remoteServices: RemoteServicesRegistry,
    private val consoleCatalog: BuiltInConsoleCatalog,
    private val safRomScanner: SafRomScanner,
    private val emulatorLauncher: EmulatorLauncher,
    private val emulatorProfileDao: EmulatorProfileDao,
    private val consoleDao: ConsoleDao,
    private val gameDao: GameDao,
    private val artworkScraper: LayeredArtworkScraper,
    private val artworkDiskCache: ArtworkDiskCache,
    private val videoSnapResolver: VideoSnapResolver,
    private val appUpdater: GitHubAppUpdater,
    private val rommClient: HttpRommClient,
    private val retroAchievementsClient: HttpRetroAchievementsClient,
    private val backupManager: LauncherBackupManager,
    private val saveSnapshotManager: SaveSnapshotManager,
    private val obtainiumPackSyncService: ObtainiumPackSyncService? = null,
    private val gridThumbnailCache: GridThumbnailCache? = null,
    private val developerLogRecorder: DeveloperLogRecorder? = null,
    private val performanceTelemetryRecorder: PerformanceTelemetryRecorder? = null,
    private val shortcutDao: ShortcutDao? = null,
    private val shizukuController: ShizukuController? = null,
    private val controllerPresenceMonitor: ControllerPresenceMonitor? = null,
    private val deviceCapabilities: DeviceHardwareCapabilities = DeviceHardwareCapabilities(
        manufacturer = Build.MANUFACTURER.orEmpty(),
        model = Build.MODEL.orEmpty(),
        device = Build.DEVICE.orEmpty(),
        hardware = Build.HARDWARE.orEmpty(),
        socModel = "",
        totalRamMb = 6144,
        cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
        isLowRamDevice = false,
        sdkInt = Build.VERSION.SDK_INT
    ),
    private val changelogProvider: () -> String,
    private val onExportFullDiagnosticBundle: suspend () -> Result<String> = {
        Result.failure(IllegalStateException("Diagnostic bundle exporter unavailable."))
    },
    private val onForceGcAndLeakCheck: suspend () -> String = { "Leak check unavailable." },
    private val onSimulateLowMemoryTrim: suspend () -> String = { "Low-memory test unavailable." },
    private val onClearCoilRamCacheAndDumpStats: suspend () -> String = { "Artwork cache reset unavailable." },
    private val onStartFullAppStressTest: () -> Unit = {}
) : ViewModel(), HubInputHandler {

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            pass2ServicesConnected = remoteServices.connectedCount,
            deviceCapabilities = deviceCapabilities
        )
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<SettingsUiEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<SettingsUiEffect> = _effects.asSharedFlow()

    private val _subPageCommands = MutableSharedFlow<ControllerCommand>(extraBufferCapacity = 16)
    val subPageCommands: SharedFlow<ControllerCommand> = _subPageCommands.asSharedFlow()

    private var carouselDemoSpinJob: Job? = null

    init {
        coordinator.registerHandler(LauncherHub.SETTINGS, this)

        viewModelScope.launch {
            coordinator.launchFocusedEvents.collect { preview ->
                if (preview.hub != LauncherHub.SETTINGS) return@collect
                val target = preview.launchTargetId ?: return@collect
                if (target.startsWith("setting:")) {
                    val rowName = target.removePrefix("setting:")
                    val row = SettingsRow.entries.firstOrNull { it.name == rowName } ?: return@collect
                    activateRow(row)
                }
            }
        }

        viewModelScope.launch {
            coordinator.stepFocusedSettingEvents.collect { forward ->
                if (coordinator.activeHub.value != LauncherHub.SETTINGS) return@collect
                val row = SettingsRow.entries.getOrNull(_uiState.value.focusedIndex) ?: return@collect
                handleHorizontalStep(row, forward)
            }
        }

        shizukuController?.let { controller ->
            viewModelScope.launch {
                controller.status.collect { shizukuSnap ->
                    _uiState.update { it.copy(shizukuStatus = shizukuSnap) }
                    if (coordinator.activeHub.value == LauncherHub.SETTINGS) {
                        publishCurrentFocus()
                    }
                }
            }
        }

        controllerPresenceMonitor?.let { monitor ->
            viewModelScope.launch {
                monitor.state.collect { presence ->
                    _uiState.update { it.copy(controllerPresence = presence) }
                    if (coordinator.activeHub.value == LauncherHub.SETTINGS) {
                        publishCurrentFocus()
                    }
                }
            }
        }

        viewModelScope.launch {
            appStorageManager.storageState.collect { storage ->
                _uiState.update { current ->
                    val visibleRows = current.selectedCategory.visibleRows(
                        hasRemovableSdCard = storage.hasRemovableSdCard,
                        hasDualScreen = current.hasDualScreen
                    )
                    val safeFocusedIndex = if (current.focusedRow in visibleRows || visibleRows.isEmpty()) {
                        current.focusedIndex
                    } else {
                        visibleRows.first().ordinal
                    }
                    current.copy(
                        storageState = storage,
                        focusedIndex = safeFocusedIndex
                    )
                }
                if (coordinator.activeHub.value == LauncherHub.SETTINGS) {
                    publishCurrentFocus()
                }
            }
        }

        viewModelScope.launch {
            combine(
                emulatorProfileDao.observeAll(),
                preferencesDataSource.preferencesFlow
            ) { profiles, prefs ->
                profiles to prefs
            }
                .map { (profiles, prefs) ->
                    val obtainiumEntries = ObtainiumPackParser.parsePackJson(prefs.obtainiumPackSnapshotJson)
                    val obtainiumByPkg = obtainiumEntries.associateBy { it.packageId.lowercase() }
                    val installedSet = emulatorLauncher.getInstalledPackages(
                        buildSet {
                            addAll(EmulatorPresetCatalog.allPackageNames())
                            profiles.forEach { add(it.packageName) }
                            obtainiumEntries.forEach { add(it.packageId) }
                        }
                    )
                    val detectedRa = EmulatorPresetCatalog.resolveDetectedRetroArchBuild(installedSet)
                    val obtainiumInstalled = ObtainiumPackParser.isObtainiumInstalled(installedSet)
                    val assignments = buildEmulatorAssignments(
                        profiles = profiles,
                        installedPackages = installedSet,
                        optimizationMode = prefs.emulatorOptimizationMode,
                        obtainiumByPkg = obtainiumByPkg
                    )
                    val customList = profiles.filter { it.isCustom }.map { it.toModel() }
                    val packLabel = if (prefs.obtainiumPackLastSyncedMs > 0L) {
                        val tag = prefs.obtainiumPackReleaseTag.ifBlank { "Synced" }
                        "Obtainium Pack ($tag)"
                    } else {
                        "Obtainium Pack (Built-in)"
                    }
                    EmulatorRowsSnapshot(
                        assignments = assignments,
                        customEmulators = customList,
                        allProfiles = profiles.map { it.toModel() },
                        detectedRetroArch = detectedRa,
                        isObtainiumInstalled = obtainiumInstalled,
                        packLabel = packLabel
                    )
                }
                .flowOn(Dispatchers.IO)
                .collect { snap ->
                    _uiState.update { current ->
                        val safeEmuIdx = if (snap.assignments.isNotEmpty()) {
                            current.emulatorDialogFocusedIndex.coerceIn(0, snap.assignments.lastIndex)
                        } else {
                            0
                        }
                        val activeRow = snap.assignments.getOrNull(safeEmuIdx)
                        val maxRightIdx = activeRow?.availableOptions?.size ?: 0
                        current.copy(
                            consoleEmulatorRows = snap.assignments,
                            customEmulators = snap.customEmulators,
                            allEmulatorProfilesForRouting = snap.allProfiles,
                            detectedRetroArchBuild = snap.detectedRetroArch,
                            isObtainiumInstalled = snap.isObtainiumInstalled,
                            obtainiumPackStatusLabel = snap.packLabel,
                            emulatorDialogFocusedIndex = safeEmuIdx,
                            emulatorCoreFocusedIndex = current.emulatorCoreFocusedIndex.coerceIn(0, maxRightIdx)
                        )
                    }
                    if (coordinator.activeHub.value == LauncherHub.SETTINGS) {
                        publishCurrentFocus()
                    }
                }
        }

        viewModelScope.launch {
            combine(
                preferencesDataSource.preferencesFlow,
                dualScreenEngine.state,
                systemBridge.systemStatus,
                appUpdater.flowState
            ) { prefs, display, status, updateState ->
                CombinedSettingsData(prefs, display, status, updateState)
            }.collect { data ->
                _uiState.update { current ->
                    val hasDualScreen = data.display.activeMode != ActiveScreenMode.SINGLE_LANDSCAPE
                    val readiness = PermissionsReadinessResolver.resolve(
                        sdkInt = Build.VERSION.SDK_INT,
                        hasAllFilesAccess = current.storageState.hasAllFilesAccess,
                        isDefaultHome = data.status.isDefaultHomeLauncher,
                        hasBluetoothPermission = data.status.hasBluetoothPermission,
                        canWriteSystemSettings = data.status.canWriteSystemSettings,
                        canRequestInstallPackages = data.status.canRequestInstallPackages,
                        isIgnoringBatteryOptimizations = data.status.isIgnoringBatteryOptimizations,
                        hasNotificationsPermission = data.status.hasNotificationsPermission,
                        canDrawOverlays = data.display.canDrawOverlays,
                        showDualScreenOverlayOption = data.display.hasSecondaryDisplay ||
                            data.display.activeMode == ActiveScreenMode.REAL_DUAL_DISPLAY ||
                            data.display.needsOverlayPermissionPrompt,
                        isDualScreen = hasDualScreen
                    )
                    coordinator.updateVisiblePermissions(readiness.items.map { it.id })
                    val visibleRows = current.selectedCategory.visibleRows(
                        hasRemovableSdCard = current.storageState.hasRemovableSdCard,
                        hasDualScreen = hasDualScreen
                    )
                    val safeFocusedIndex = if (current.focusedRow in visibleRows || visibleRows.isEmpty()) {
                        current.focusedIndex
                    } else {
                        visibleRows.first().ordinal
                    }
                    current.copy(
                        preferences = data.prefs,
                        displayState = data.display,
                        systemStatus = data.status,
                        permissionsReadiness = readiness,
                        focusedIndex = safeFocusedIndex,
                        pass2ServicesConnected = remoteServices.connectedCount,
                        updateState = data.updateState
                    )
                }
                if (coordinator.activeHub.value == LauncherHub.SETTINGS) {
                    publishCurrentFocus()
                }
            }
        }

        viewModelScope.launch {
            artworkScraper.queueState.collect { queue ->
                _uiState.update {
                    it.copy(
                        scrapeQueueState = queue,
                        isScrapingArtwork = queue.isRunning,
                        artworkStatus = when {
                            queue.isRunning -> "${queue.completed}/${queue.total}"
                            queue.statusMessage != "Idle" -> queue.statusMessage
                            else -> it.artworkStatus
                        }
                    )
                }
                if (!queue.isRunning && queue.completed > 0) {
                    refreshArtworkCacheStats()
                }
            }
        }

        viewModelScope.launch {
            retroAchievementsClient.profileFeed.collect { feed ->
                if (feed != null) {
                    val rankPart = feed.rank?.let { " • Rank #$it" }.orEmpty()
                    _uiState.update { it.copy(raStatus = "${feed.username} • ${feed.totalPoints} pts$rankPart") }
                }
            }
        }

        developerLogRecorder?.let { recorder ->
            viewModelScope.launch {
                recorder.entries.collect { entries ->
                    _uiState.update {
                        it.copy(
                            developerLogs = entries,
                            developerLogFolderDisplay = recorder.preferredLogFolderDisplay()
                        )
                    }
                }
            }
        }

        performanceTelemetryRecorder?.let { perfRecorder ->
            viewModelScope.launch {
                perfRecorder.snapshot.collect { snap ->
                    if (coordinator.activeHub.value == LauncherHub.SETTINGS || _uiState.value.showDeveloperLogsModal) {
                        _uiState.update { it.copy(performanceSnapshot = snap) }
                    }
                }
            }
        }
    }

    override fun onHubActivated() {
        val latestPerf = performanceTelemetryRecorder?.snapshot?.value
        _uiState.update { state ->
            state.copy(
                paneFocus = if (!state.hasOpenModal) SettingsPaneFocus.RAIL else state.paneFocus,
                performanceSnapshot = latestPerf ?: state.performanceSnapshot
            )
        }
        systemBridge.refreshStatus()
        dualScreenEngine.refreshOverlayPermission()
        refreshArtworkCacheStats()
        publishCurrentFocus()
    }

    override fun hasActiveLocalModal(): Boolean = _uiState.value.hasOpenModal

    override fun onShortcutSlotAction(action: ShortcutSlotAction): Boolean {
        val state = _uiState.value
        if (state.hasOpenModal) return false
        if (action == ShortcutSlotAction.JUMP_TOP_OR_BOTTOM && state.paneFocus == SettingsPaneFocus.CONTENT) {
            val catRows = state.selectedCategory.visibleRows(
                hasRemovableSdCard = state.storageState.hasRemovableSdCard,
                hasDualScreen = state.hasDualScreen
            )
            if (catRows.isNotEmpty()) {
                val target = if (state.focusedRow == catRows.last()) catRows.first().ordinal else catRows.last().ordinal
                jumpTo(target)
                return true
            }
        }
        return false
    }

    override fun onBack(): Boolean {
        val state = _uiState.value
        if (state.unifiedScreenStudio.isOpen) {
            when {
                state.unifiedScreenStudio.showShareCodeDialog -> dismissStudioShareCodeDialog()
                state.unifiedScreenStudio.showDiscardConfirm -> dismissStudioDiscardConfirm()
                else -> requestCloseUnifiedStudio()
            }
            return true
        }
        if (state.libraryCustomizationHub.isOpen) {
            if (state.libraryCustomizationHub.showResetAllConfirm) {
                dismissResetAllLibraryCustomizations()
            } else {
                closeLibraryCustomizationHub()
            }
            return true
        }
        if (state.carouselCustomizer.isOpen) {
            if (state.carouselCustomizer.showDiscardDialog) {
                dismissCarouselDiscardDialog()
            } else {
                requestCloseCarouselCustomizer()
            }
            return true
        }
        if (state.pendingFolderResetRow != null) {
            dismissFolderResetDialog()
            return true
        }
        if (state.showScraperQueueModal) {
            dismissScraperQueueModal()
            return true
        }
        if (state.showCreditsModal) {
            dismissCreditsModal()
            return true
        }
        if (state.showControllerShortcutsGuide) {
            dismissControllerShortcutsGuide()
            return true
        }
        if (state.showDeveloperLogsModal) {
            dismissDeveloperLogsModal()
            return true
        }
        if (state.showScreenRoutingModal) {
            dismissScreenRoutingModal()
            return true
        }
        if (state.showShizukuGuide) {
            dismissShizukuGuide()
            return true
        }
        if (state.appPickerConsoleId != null) {
            dismissAppPicker()
            return true
        }
        if (state.showCustomEmulatorDialog) {
            dismissCustomEmulatorDialog()
            return true
        }
        if (state.showEmulatorDialog) {
            handleEmulatorDialogCommand(ControllerCommand.BACK)
            return true
        }
        if (state.showSteamGridKeyDialog) {
            dismissSteamGridKeyDialog()
            return true
        }
        if (state.showRommDialog) {
            dismissRommDialog()
            return true
        }
        if (state.showRaDialog) {
            dismissRaDialog()
            return true
        }
        if (state.paneFocus == SettingsPaneFocus.CONTENT) {
            _uiState.update { it.copy(paneFocus = SettingsPaneFocus.RAIL) }
            haptics.back()
            publishCurrentFocus()
            return true
        }
        return false
    }

    override fun onDirectionOrConfirm(command: ControllerCommand) {
        val state = _uiState.value
        if (state.unifiedScreenStudio.isOpen) {
            handleUnifiedStudioDirectionOrConfirm(command)
            return
        }
        if (state.libraryCustomizationHub.isOpen) {
            handleLibraryHubDirectionOrConfirm(command)
            return
        }
        if (state.carouselCustomizer.isOpen) {
            handleCarouselCustomizerDirectionOrConfirm(command)
            return
        }
        if (state.pendingFolderResetRow != null) {
            handleFolderResetDialogCommand(command)
            return
        }
        if (state.showCustomEmulatorDialog || state.showSteamGridKeyDialog ||
            state.showRommDialog || state.showRaDialog || state.showScraperQueueModal ||
            state.showCreditsModal || state.showControllerShortcutsGuide ||
            state.showDeveloperLogsModal || state.showScreenRoutingModal || state.showShizukuGuide
        ) {
            _subPageCommands.tryEmit(command)
            return
        }

        if (state.showEmulatorDialog) {
            handleEmulatorDialogCommand(command)
            return
        }

        if (state.paneFocus == SettingsPaneFocus.RAIL) {
            val categories = SettingsCategory.entries
            val catIdx = categories.indexOf(state.selectedCategory).coerceAtLeast(0)
            when (command) {
                ControllerCommand.MOVE_UP -> {
                    if (catIdx <= 0) {
                        haptics.boundaryThud()
                    } else {
                        selectCategory(categories[catIdx - 1], focusContent = false)
                    }
                }
                ControllerCommand.MOVE_DOWN -> {
                    if (catIdx >= categories.lastIndex) {
                        haptics.boundaryThud()
                    } else {
                        selectCategory(categories[catIdx + 1], focusContent = false)
                    }
                }
                ControllerCommand.CONFIRM -> {
                    when (state.selectedCategory) {
                        SettingsCategory.EMULATORS -> {
                            _uiState.update { current ->
                                openEmulatorProfilesState(
                                    current.copy(
                                        paneFocus = SettingsPaneFocus.RAIL,
                                        focusedIndex = SettingsRow.EMULATOR_PROFILES.ordinal
                                    )
                                )
                            }
                            haptics.confirm()
                        }
                        else -> {
                            _uiState.update { current ->
                                val catRows = current.selectedCategory.visibleRows(
                                    hasRemovableSdCard = current.storageState.hasRemovableSdCard,
                                    hasDualScreen = current.hasDualScreen
                                )
                                val validIdx = if (current.focusedRow in catRows) {
                                    current.focusedIndex
                                } else {
                                    catRows.first().ordinal
                                }
                                current.copy(
                                    focusedIndex = validIdx,
                                    paneFocus = SettingsPaneFocus.CONTENT
                                )
                            }
                            haptics.confirm()
                            publishCurrentFocus()
                        }
                    }
                }
                ControllerCommand.MOVE_RIGHT -> {
                    when (state.selectedCategory) {
                        SettingsCategory.EMULATORS -> {
                            _uiState.update { current ->
                                openEmulatorProfilesState(
                                    current.copy(
                                        paneFocus = SettingsPaneFocus.RAIL,
                                        focusedIndex = SettingsRow.EMULATOR_PROFILES.ordinal
                                    )
                                )
                            }
                            haptics.confirm()
                        }
                        else -> {
                            _uiState.update { current ->
                                val catRows = current.selectedCategory.visibleRows(
                                    hasRemovableSdCard = current.storageState.hasRemovableSdCard,
                                    hasDualScreen = current.hasDualScreen
                                )
                                val validIdx = if (current.focusedRow in catRows) {
                                    current.focusedIndex
                                } else {
                                    catRows.first().ordinal
                                }
                                current.copy(
                                    focusedIndex = validIdx,
                                    paneFocus = SettingsPaneFocus.CONTENT
                                )
                            }
                            haptics.confirm()
                            publishCurrentFocus()
                        }
                    }
                }
                ControllerCommand.MOVE_LEFT -> haptics.boundaryThud()
                else -> Unit
            }
            return
        }

        val catRows = state.selectedCategory.visibleRows(
            hasRemovableSdCard = state.storageState.hasRemovableSdCard,
            hasDualScreen = state.hasDualScreen
        )
        val currentRow = state.focusedRow
        val catRowIdx = catRows.indexOf(currentRow).takeIf { it >= 0 } ?: 0
        val activeRow = catRows.getOrElse(catRowIdx) { catRows.first() }
        when (command) {
            ControllerCommand.MOVE_UP -> {
                if (catRowIdx <= 0) {
                    haptics.boundaryThud()
                } else {
                    val targetRow = catRows[catRowIdx - 1]
                    _uiState.update { it.copy(focusedIndex = targetRow.ordinal) }
                    haptics.tick()
                    publishCurrentFocus()
                }
            }
            ControllerCommand.MOVE_DOWN -> {
                if (catRowIdx >= catRows.lastIndex) {
                    haptics.boundaryThud()
                } else {
                    val targetRow = catRows[catRowIdx + 1]
                    _uiState.update { it.copy(focusedIndex = targetRow.ordinal) }
                    haptics.tick()
                    publishCurrentFocus()
                }
            }
            ControllerCommand.MOVE_LEFT -> {
                if (canRowStepHorizontally(activeRow, state)) {
                    handleHorizontalStep(activeRow, forward = false)
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.MOVE_RIGHT -> handleHorizontalStep(activeRow, forward = true)
            ControllerCommand.CONFIRM -> activateRow(activeRow)
            else -> Unit
        }
    }

    fun selectCategory(category: SettingsCategory, focusContent: Boolean = false) {
        if (category == SettingsCategory.EMULATORS && focusContent) {
            _uiState.update { current ->
                openEmulatorProfilesState(
                    current.copy(
                        selectedCategory = category,
                        focusedIndex = SettingsRow.EMULATOR_PROFILES.ordinal,
                        paneFocus = SettingsPaneFocus.RAIL
                    )
                )
            }
            haptics.confirm()
            publishCurrentFocus()
            return
        }
        _uiState.update { current ->
            val visibleRows = category.visibleRows(
                hasRemovableSdCard = current.storageState.hasRemovableSdCard,
                hasDualScreen = current.hasDualScreen
            )
            val firstRow = visibleRows.firstOrNull() ?: category.rows.first()
            val keepCurrentRow = current.focusedRow in visibleRows
            current.copy(
                selectedCategory = category,
                focusedIndex = if (keepCurrentRow) current.focusedIndex else firstRow.ordinal,
                paneFocus = if (focusContent) SettingsPaneFocus.CONTENT else SettingsPaneFocus.RAIL
            )
        }
        if (focusContent) haptics.confirm() else haptics.tick()
        publishCurrentFocus()
    }

    fun stepRow(row: SettingsRow, forward: Boolean) {
        _uiState.update {
            it.copy(
                focusedIndex = row.ordinal,
                selectedCategory = SettingsCategory.categoryForRow(row),
                paneFocus = SettingsPaneFocus.CONTENT
            )
        }
        handleHorizontalStep(row, forward)
    }

    private fun cycleCategory(forward: Boolean) {
        val categories = SettingsCategory.entries
        val currentState = _uiState.value
        val idx = categories.indexOf(currentState.selectedCategory).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % categories.size else (idx - 1 + categories.size) % categories.size
        val nextCategory = categories[next]
        val keepContentFocus = currentState.paneFocus == SettingsPaneFocus.CONTENT
        // Never auto-open the fullscreen Emulators workspace during LB/RB cycling; stay on preview instead.
        _uiState.update { current ->
            val visibleRows = nextCategory.visibleRows(
                hasRemovableSdCard = current.storageState.hasRemovableSdCard,
                hasDualScreen = current.hasDualScreen
            )
            val firstRow = visibleRows.firstOrNull() ?: nextCategory.rows.first()
            val keepCurrentRow = current.focusedRow in visibleRows
            current.copy(
                selectedCategory = nextCategory,
                focusedIndex = if (keepCurrentRow) current.focusedIndex else firstRow.ordinal,
                paneFocus = if (keepContentFocus) SettingsPaneFocus.CONTENT else SettingsPaneFocus.RAIL
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    private fun handleHorizontalStep(row: SettingsRow, forward: Boolean) {
        val delta = if (forward) 0.10f else -0.10f
        when (row) {
            SettingsRow.SCREEN_MODE -> cycleScreenMode(forward)
            SettingsRow.REFRESH_RATE_LOCK -> cycleRefreshRateLockMode(forward)
            SettingsRow.APP_LAUNCH_SCREEN -> cycleDefaultAppLaunchScreen()
            SettingsRow.EMULATOR_LAUNCH_SCREEN -> cycleDefaultEmulatorLaunchScreen()
            SettingsRow.COMPANION_GAME_DIM -> cycleCompanionGameDimMode(forward)
            SettingsRow.THEME_PACK -> cycleThemePack(forward)
            SettingsRow.ANIMATED_BACKGROUND -> cycleAnimatedBackground(forward)
            SettingsRow.WALLPAPER_PERFORMANCE -> cycleWallpaperPerformanceMode(forward)
            SettingsRow.CONSOLE_LOGO_VARIANT -> cycleConsoleLogoVariant(forward)
            SettingsRow.FLOATING_PROMPTS -> cycleFloatingPromptMode(forward)
            SettingsRow.UI_SOUND_PACK -> cycleUiSoundPack(forward)
            SettingsRow.UI_SFX_VOLUME -> setUiSfxVolume(_uiState.value.preferences.uiSfxVolume + delta)
            SettingsRow.AMBIENT_BGM_VOLUME -> setAmbientBgmVolume(_uiState.value.preferences.ambientBgmVolume + delta)
            SettingsRow.OPTIMIZATION_PROFILE -> cycleOptimizationProfileMode(forward)
            SettingsRow.SEAMLESS_EMULATOR_SWITCH -> toggleSeamlessAutoCloseOnSwitch()
            SettingsRow.ROM_DOWNLOAD_TARGET -> toggleRomDownloadTarget()
            SettingsRow.INPUT_MODE -> cycleInputMode(forward)
            SettingsRow.BUTTON_GLYPH_STYLE -> cycleButtonGlyphStyle(forward)
            SettingsRow.SWAP_FACE_BUTTONS -> toggleSwapFaceButtons()
            SettingsRow.HAPTICS_INTENSITY -> {
                val prefs = _uiState.value.preferences
                if (!prefs.hapticsEnabled && forward) {
                    val resumeAt = if (prefs.hapticsIntensity > 0.01f) prefs.hapticsIntensity else 0.10f
                    setHapticsIntensity(resumeAt)
                } else {
                    setHapticsIntensity(prefs.hapticsIntensity + delta)
                }
            }
            SettingsRow.SHORTCUT_L3 -> cycleShortcutL3Action(forward)
            SettingsRow.SHORTCUT_R3 -> cycleShortcutR3Action(forward)
            else -> haptics.boundaryThud()
        }
    }

    override fun onSecondaryAction(command: ControllerCommand) {
        val state = _uiState.value
        if (state.unifiedScreenStudio.isOpen) {
            handleUnifiedStudioSecondaryAction(command)
            return
        }
        if (state.libraryCustomizationHub.isOpen) {
            handleLibraryHubSecondaryAction(command)
            return
        }
        if (state.carouselCustomizer.isOpen) {
            handleCarouselCustomizerSecondaryAction(command)
            return
        }
        if (state.pendingFolderResetRow != null) {
            when (command) {
                ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
                ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
                ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
                ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
                else -> Unit
            }
            return
        }
        if (state.showScreenRoutingModal || state.showShizukuGuide) {
            when (command) {
                ControllerCommand.PREV_HUB,
                ControllerCommand.NEXT_HUB,
                ControllerCommand.TRIGGER_L2,
                ControllerCommand.TRIGGER_R2,
                ControllerCommand.ACTION_X,
                ControllerCommand.ACTION_Y -> _subPageCommands.tryEmit(command)
                ControllerCommand.RIGHT_STICK_UP -> _subPageCommands.tryEmit(ControllerCommand.MOVE_UP)
                ControllerCommand.RIGHT_STICK_DOWN -> _subPageCommands.tryEmit(ControllerCommand.MOVE_DOWN)
                ControllerCommand.RIGHT_STICK_LEFT -> _subPageCommands.tryEmit(ControllerCommand.MOVE_LEFT)
                ControllerCommand.RIGHT_STICK_RIGHT -> _subPageCommands.tryEmit(ControllerCommand.MOVE_RIGHT)
                else -> Unit
            }
            return
        }
        if (state.showCustomEmulatorDialog || state.showSteamGridKeyDialog ||
            state.showRommDialog || state.showRaDialog || state.showScraperQueueModal ||
            state.showCreditsModal || state.showControllerShortcutsGuide || state.showDeveloperLogsModal
        ) {
            when (command) {
                ControllerCommand.PREV_HUB,
                ControllerCommand.NEXT_HUB -> _subPageCommands.tryEmit(command)
                ControllerCommand.TRIGGER_L2,
                ControllerCommand.TRIGGER_R2,
                ControllerCommand.ACTION_X,
                ControllerCommand.ACTION_Y -> if (state.showDeveloperLogsModal) {
                    _subPageCommands.tryEmit(command)
                }
                ControllerCommand.RIGHT_STICK_UP -> _subPageCommands.tryEmit(ControllerCommand.MOVE_UP)
                ControllerCommand.RIGHT_STICK_DOWN -> _subPageCommands.tryEmit(ControllerCommand.MOVE_DOWN)
                ControllerCommand.RIGHT_STICK_LEFT -> _subPageCommands.tryEmit(ControllerCommand.MOVE_LEFT)
                ControllerCommand.RIGHT_STICK_RIGHT -> _subPageCommands.tryEmit(ControllerCommand.MOVE_RIGHT)
                else -> Unit
            }
            return
        }
        if (state.appPickerConsoleId != null) {
            when (command) {
                ControllerCommand.RIGHT_STICK_UP -> _subPageCommands.tryEmit(ControllerCommand.MOVE_UP)
                ControllerCommand.RIGHT_STICK_DOWN -> _subPageCommands.tryEmit(ControllerCommand.MOVE_DOWN)
                else -> Unit
            }
            return
        }
        if (state.showEmulatorDialog) {
            when (command) {
                ControllerCommand.PREV_HUB -> optimizeEmulatorsForMode(EmulatorOptimizationMode.RETRO_ACHIEVEMENTS)
                ControllerCommand.NEXT_HUB -> optimizeEmulatorsForMode(EmulatorOptimizationMode.PERFORMANCE)
                ControllerCommand.TRIGGER_R2 -> if (!state.isRefreshingObtainiumPack) {
                    refreshObtainiumEmulationPack()
                } else {
                    haptics.boundaryThud()
                }
                ControllerCommand.TRIGGER_L2 -> handleEmulatorRemoveShortcut()
                ControllerCommand.ACTION_Y -> handleEmulatorSecondaryActionY()
                ControllerCommand.ACTION_X -> handleEmulatorSecondaryActionX()
                ControllerCommand.RIGHT_STICK_UP -> handleEmulatorDialogCommand(ControllerCommand.MOVE_UP)
                ControllerCommand.RIGHT_STICK_DOWN -> handleEmulatorDialogCommand(ControllerCommand.MOVE_DOWN)
                ControllerCommand.RIGHT_STICK_LEFT -> handleEmulatorDialogCommand(ControllerCommand.MOVE_LEFT)
                ControllerCommand.RIGHT_STICK_RIGHT -> handleEmulatorDialogCommand(ControllerCommand.MOVE_RIGHT)
                else -> Unit
            }
            return
        }
        if (state.hasOpenModal) return

        when (command) {
            ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
            ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
            ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
            ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
            ControllerCommand.PREV_HUB -> cycleCategory(forward = false)
            ControllerCommand.NEXT_HUB -> cycleCategory(forward = true)
            ControllerCommand.ACTION_X,
            ControllerCommand.HOLD_ACTION_X -> {
                val focusedRow = state.focusedRow
                if (state.paneFocus == SettingsPaneFocus.CONTENT && hasCustomFolderOverride(focusedRow)) {
                    requestResetCustomFolder(focusedRow)
                } else {
                    cycleScreenMode(forward = true)
                }
            }
            else -> Unit
        }
    }

    private fun hasCustomFolderOverride(row: SettingsRow): Boolean {
        val prefs = _uiState.value.preferences
        return when (row) {
            SettingsRow.ROM_FOLDER -> !prefs.romRootFolderUri.isNullOrBlank()
            SettingsRow.SECONDARY_ROM_FOLDER -> !prefs.secondaryRomFolderUri.isNullOrBlank()
            SettingsRow.ARTWORK_FOLDER -> !prefs.artworkFolderUri.isNullOrBlank()
            else -> false
        }
    }

    fun selectEmulatorFilterTab(tab: EmulatorFilterTab) {
        if (_uiState.value.emulatorFilterTab == tab) return
        haptics.tick()
        _uiState.update {
            it.copy(
                emulatorFilterTab = tab,
                emulatorDialogFocusedIndex = 0,
                emulatorPaneFocus = EmulatorProfilesPaneFocus.CONSOLES,
                emulatorCoreFocusedIndex = 0
            )
        }
    }

    fun cycleEmulatorFilterTab(forward: Boolean) {
        val tabs = EmulatorFilterTab.entries
        val idx = tabs.indexOf(_uiState.value.emulatorFilterTab).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % tabs.size else (idx - 1 + tabs.size) % tabs.size
        selectEmulatorFilterTab(tabs[next])
    }

    private fun defaultEmulatorOptionIndex(row: ConsoleEmulatorAssignment): Int =
        row.availableOptions
            .indexOfFirst { it.profileId == row.selectedProfileId }
            .coerceAtLeast(0)

    private fun firstConsoleIndexOfBrand(
        rows: List<ConsoleEmulatorAssignment>,
        brand: EmulatorBrandGroup
    ): Int = rows
        .indexOfFirst { EmulatorBrandGroup.forConsole(it.consoleId, it.manufacturer) == brand }
        .coerceAtLeast(0)

    private fun railIndexForConsole(
        rows: List<ConsoleEmulatorAssignment>,
        brand: EmulatorBrandGroup,
        flatIndex: Int
    ): Int = buildEmulatorRailEntries(rows, brand)
        .indexOfFirst { it is EmulatorRailEntry.ConsoleItem && it.flatConsoleIndex == flatIndex }
        .coerceAtLeast(0)

    private fun railIndexForBrandHeader(
        rows: List<ConsoleEmulatorAssignment>,
        expandedBrand: EmulatorBrandGroup?,
        brand: EmulatorBrandGroup
    ): Int = buildEmulatorRailEntries(rows, expandedBrand)
        .indexOfFirst { it is EmulatorRailEntry.BrandHeader && it.brand == brand }
        .coerceAtLeast(0)

    /** Fresh Emulator Profiles entry state: every brand folder collapsed, focus on the first brand header. */
    private fun openEmulatorProfilesState(state: SettingsUiState): SettingsUiState {
        val rows = state.consoleEmulatorRows
        val firstHeader = buildEmulatorRailEntries(rows, null).firstOrNull() as? EmulatorRailEntry.BrandHeader
        val firstIdx = firstHeader?.let { firstConsoleIndexOfBrand(rows, it.brand) } ?: 0
        return state.copy(
            showEmulatorDialog = true,
            emulatorFilterTab = EmulatorFilterTab.ALL,
            emulatorPaneFocus = EmulatorProfilesPaneFocus.CONSOLES,
            emulatorExpandedBrand = null,
            emulatorRailFocusedIndex = 0,
            emulatorCardSubActionIndex = 0,
            emulatorHeaderFocusedIndex = 0,
            emulatorHeaderReturnPane = EmulatorProfilesPaneFocus.CONSOLES,
            emulatorDialogFocusedIndex = firstIdx,
            emulatorCoreFocusedIndex = rows.getOrNull(firstIdx)?.let(::defaultEmulatorOptionIndex) ?: 0
        )
    }

    fun focusEmulatorConsole(index: Int, enterCoresPane: Boolean = false) {
        val rows = _uiState.value.consoleEmulatorRows
        if (rows.isEmpty()) return
        val safeIdx = index.coerceIn(0, rows.lastIndex)
        val selectedRow = rows[safeIdx]
        val brand = EmulatorBrandGroup.forConsole(selectedRow.consoleId, selectedRow.manufacturer)
        _uiState.update {
            it.copy(
                emulatorDialogFocusedIndex = safeIdx,
                emulatorCoreFocusedIndex = defaultEmulatorOptionIndex(selectedRow),
                emulatorExpandedBrand = brand,
                emulatorRailFocusedIndex = railIndexForConsole(rows, brand, safeIdx),
                emulatorCardSubActionIndex = 0,
                emulatorPaneFocus = if (enterCoresPane) {
                    EmulatorProfilesPaneFocus.CORES
                } else {
                    EmulatorProfilesPaneFocus.CONSOLES
                }
            )
        }
        haptics.tick()
    }

    /** Touch: tap a brand folder header (single-accordion toggle). */
    fun toggleEmulatorBrand(brand: EmulatorBrandGroup) {
        val state = _uiState.value
        val rows = state.consoleEmulatorRows
        if (rows.isEmpty()) return
        val nextExpanded = if (state.emulatorExpandedBrand == brand) null else brand
        val firstIdx = firstConsoleIndexOfBrand(rows, brand)
        _uiState.update {
            it.copy(
                emulatorPaneFocus = EmulatorProfilesPaneFocus.CONSOLES,
                emulatorExpandedBrand = nextExpanded,
                emulatorRailFocusedIndex = railIndexForBrandHeader(rows, nextExpanded, brand),
                emulatorDialogFocusedIndex = firstIdx,
                emulatorCoreFocusedIndex = rows.getOrNull(firstIdx)?.let(::defaultEmulatorOptionIndex) ?: 0,
                emulatorCardSubActionIndex = 0
            )
        }
        if (nextExpanded != null) haptics.confirm() else haptics.back()
    }

    /** Touch: tap the condensed left rail to return focus to the brand / console list. */
    fun expandEmulatorRail() {
        if (_uiState.value.emulatorPaneFocus == EmulatorProfilesPaneFocus.CORES) {
            handleEmulatorDialogCommand(ControllerCommand.BACK)
        }
    }

    /** Header presets: 0 = Optimize RA, 1 = Optimize Perf, 2 = Refresh Pack, 3 = Back. */
    fun activateEmulatorHeaderItem(index: Int) {
        _uiState.update { it.copy(emulatorHeaderFocusedIndex = index.coerceIn(0, EMULATOR_HEADER_LAST_INDEX)) }
        when (index) {
            0 -> optimizeEmulatorsForMode(EmulatorOptimizationMode.RETRO_ACHIEVEMENTS)
            1 -> optimizeEmulatorsForMode(EmulatorOptimizationMode.PERFORMANCE)
            2 -> if (!_uiState.value.isRefreshingObtainiumPack) {
                refreshObtainiumEmulationPack()
            } else {
                haptics.boundaryThud()
            }
            else -> {
                haptics.back()
                dismissEmulatorDialog()
            }
        }
    }

    /** Android system Back mirrors the controller `B` hierarchy. */
    fun navigateBackInEmulatorProfiles() = handleEmulatorDialogCommand(ControllerCommand.BACK)

    fun selectEmulatorForConsole(consoleId: String, profileId: String) {
        val row = _uiState.value.consoleEmulatorRows.firstOrNull { it.consoleId == consoleId } ?: return
        val optIdx = row.availableOptions.indexOfFirst { it.profileId == profileId }
        if (optIdx < 0) return
        val option = row.availableOptions[optIdx]
        _uiState.update {
            it.copy(
                emulatorPaneFocus = EmulatorProfilesPaneFocus.CORES,
                emulatorCoreFocusedIndex = optIdx,
                emulatorCardSubActionIndex = 0
            )
        }
        if (row.selectedProfileId == profileId) {
            haptics.tick()
            return
        }
        haptics.confirm()
        viewModelScope.launch {
            emulatorProfileDao.setDefaultForConsole(consoleId, profileId)
            coordinator.postMessage("${row.shortName} set to ${option.displayName}.")
        }
    }

    fun triggerSubPageHapticTick() = haptics.tick()
    fun triggerSubPageHapticConfirm() = haptics.confirm()
    fun triggerSubPageHapticBoundary() = haptics.boundaryThud()

    private fun focusedEmulatorRowAndOption(state: SettingsUiState): Pair<ConsoleEmulatorAssignment, EmulatorOptionUi?>? {
        val activeRow = state.consoleEmulatorRows.getOrNull(state.emulatorDialogFocusedIndex) ?: return null
        return activeRow to activeRow.availableOptions.getOrNull(state.emulatorCoreFocusedIndex)
    }

    private fun handleEmulatorSecondaryActionY() {
        val state = _uiState.value
        if (state.emulatorPaneFocus == EmulatorProfilesPaneFocus.CORES) {
            val focusedOpt = focusedEmulatorRowAndOption(state)?.second
            if (focusedOpt != null && !focusedOpt.isInstalled) {
                if (!focusedOpt.isRetroArchCore && !focusedOpt.downloadUrl.isNullOrBlank()) {
                    openGetEmulatorLink(focusedOpt)
                    return
                }
                if (focusedOpt.isRetroArchCore && state.detectedRetroArchBuild == null) {
                    openGetRetroArchLink()
                    return
                }
            }
        }
        if (!state.isRefreshingObtainiumPack) refreshObtainiumEmulationPack() else haptics.boundaryThud()
    }

    private fun handleEmulatorSecondaryActionX() {
        val state = _uiState.value
        if (!state.hasDualScreen || state.emulatorPaneFocus != EmulatorProfilesPaneFocus.CORES) {
            haptics.boundaryThud()
            return
        }
        val focusedOpt = focusedEmulatorRowAndOption(state)?.second
        if (focusedOpt == null) {
            haptics.boundaryThud()
            return
        }
        cycleEmulatorProfilePreferredScreen(focusedOpt.profileId)
    }

    private fun handleEmulatorRemoveShortcut() {
        val state = _uiState.value
        val pair = focusedEmulatorRowAndOption(state)
        val focusedOpt = pair?.second
        if (state.emulatorPaneFocus != EmulatorProfilesPaneFocus.CORES || focusedOpt == null || !focusedOpt.isCustom) {
            haptics.boundaryThud()
            return
        }
        removeCustomEmulatorForConsole(pair.first.consoleId, focusedOpt.profileId)
        _uiState.update {
            it.copy(
                emulatorCardSubActionIndex = 0,
                emulatorCoreFocusedIndex = (it.emulatorCoreFocusedIndex - 1).coerceAtLeast(0)
            )
        }
    }

    private fun activateEmulatorCardSubAction(
        action: EmulatorCardSubAction,
        activeRow: ConsoleEmulatorAssignment,
        option: EmulatorOptionUi
    ) {
        when (action) {
            EmulatorCardSubAction.MAIN -> selectEmulatorForConsole(activeRow.consoleId, option.profileId)
            EmulatorCardSubAction.SCREEN -> cycleEmulatorProfilePreferredScreen(option.profileId)
            EmulatorCardSubAction.REMOVE -> handleEmulatorRemoveShortcut()
            EmulatorCardSubAction.GET -> openGetEmulatorLink(option)
            EmulatorCardSubAction.GET_RETROARCH -> openGetRetroArchLink()
        }
    }

    private fun enterEmulatorHeader(returnPane: EmulatorProfilesPaneFocus) {
        haptics.tick()
        _uiState.update {
            it.copy(
                emulatorPaneFocus = EmulatorProfilesPaneFocus.HEADER,
                emulatorHeaderReturnPane = returnPane,
                emulatorHeaderFocusedIndex = it.emulatorHeaderFocusedIndex.coerceIn(0, EMULATOR_HEADER_LAST_INDEX)
            )
        }
    }

    private fun handleEmulatorDialogCommand(command: ControllerCommand) {
        val state = _uiState.value
        if (state.appPickerConsoleId != null) {
            if (command == ControllerCommand.BACK) {
                dismissAppPicker()
            } else {
                _subPageCommands.tryEmit(command)
            }
            return
        }

        val rows = state.consoleEmulatorRows
        if (rows.isEmpty()) {
            if (command == ControllerCommand.BACK) dismissEmulatorDialog()
            return
        }
        val consoleIdx = state.emulatorDialogFocusedIndex.coerceIn(0, rows.lastIndex)
        val activeRow = rows[consoleIdx]
        val options = activeRow.availableOptions
        // Right pane indices: 0..options.lastIndex = emulators & RetroArch cores; options.size = "Choose Another App on Device…"
        val pickAppIndex = options.size

        when (state.emulatorPaneFocus) {
            EmulatorProfilesPaneFocus.HEADER -> {
                val headerIdx = state.emulatorHeaderFocusedIndex.coerceIn(0, EMULATOR_HEADER_LAST_INDEX)
                when (command) {
                    ControllerCommand.MOVE_LEFT -> {
                        if (headerIdx <= 0) {
                            haptics.boundaryThud()
                        } else {
                            haptics.tick()
                            _uiState.update { it.copy(emulatorHeaderFocusedIndex = headerIdx - 1) }
                        }
                    }
                    ControllerCommand.MOVE_RIGHT -> {
                        if (headerIdx >= EMULATOR_HEADER_LAST_INDEX) {
                            haptics.boundaryThud()
                        } else {
                            haptics.tick()
                            _uiState.update { it.copy(emulatorHeaderFocusedIndex = headerIdx + 1) }
                        }
                    }
                    ControllerCommand.CONFIRM -> activateEmulatorHeaderItem(headerIdx)
                    ControllerCommand.MOVE_DOWN,
                    ControllerCommand.BACK -> {
                        if (command == ControllerCommand.BACK) haptics.back() else haptics.tick()
                        _uiState.update { it.copy(emulatorPaneFocus = it.emulatorHeaderReturnPane) }
                    }
                    ControllerCommand.MOVE_UP -> haptics.boundaryThud()
                    else -> Unit
                }
            }

            EmulatorProfilesPaneFocus.CONSOLES -> {
                val entries = buildEmulatorRailEntries(rows, state.emulatorExpandedBrand)
                val railIdx = state.emulatorRailFocusedIndex.coerceIn(0, entries.lastIndex.coerceAtLeast(0))
                fun focusRailEntry(target: Int) {
                    val entry = entries[target]
                    val flatIdx = when (entry) {
                        is EmulatorRailEntry.ConsoleItem -> entry.flatConsoleIndex
                        is EmulatorRailEntry.BrandHeader -> firstConsoleIndexOfBrand(rows, entry.brand)
                    }
                    haptics.tick()
                    _uiState.update {
                        it.copy(
                            emulatorRailFocusedIndex = target,
                            emulatorDialogFocusedIndex = flatIdx,
                            emulatorCoreFocusedIndex = rows.getOrNull(flatIdx)?.let(::defaultEmulatorOptionIndex) ?: 0,
                            emulatorCardSubActionIndex = 0
                        )
                    }
                }
                when (command) {
                    ControllerCommand.MOVE_UP -> {
                        if (railIdx <= 0) enterEmulatorHeader(EmulatorProfilesPaneFocus.CONSOLES) else focusRailEntry(railIdx - 1)
                    }
                    ControllerCommand.MOVE_DOWN -> {
                        if (railIdx >= entries.lastIndex) haptics.boundaryThud() else focusRailEntry(railIdx + 1)
                    }
                    ControllerCommand.MOVE_LEFT,
                    ControllerCommand.MOVE_RIGHT -> haptics.boundaryThud()
                    ControllerCommand.CONFIRM -> when (val entry = entries.getOrNull(railIdx)) {
                        is EmulatorRailEntry.BrandHeader -> toggleEmulatorBrand(entry.brand)
                        is EmulatorRailEntry.ConsoleItem -> {
                            val row = entry.assignment
                            haptics.confirm()
                            _uiState.update {
                                it.copy(
                                    emulatorPaneFocus = EmulatorProfilesPaneFocus.CORES,
                                    emulatorDialogFocusedIndex = entry.flatConsoleIndex,
                                    emulatorCoreFocusedIndex = defaultEmulatorOptionIndex(row).coerceAtMost(row.availableOptions.size),
                                    emulatorCardSubActionIndex = 0
                                )
                            }
                        }
                        null -> haptics.boundaryThud()
                    }
                    ControllerCommand.BACK -> {
                        val expanded = state.emulatorExpandedBrand
                        if (expanded != null) {
                            haptics.back()
                            val firstIdx = firstConsoleIndexOfBrand(rows, expanded)
                            _uiState.update {
                                it.copy(
                                    emulatorExpandedBrand = null,
                                    emulatorRailFocusedIndex = railIndexForBrandHeader(rows, null, expanded),
                                    emulatorDialogFocusedIndex = firstIdx,
                                    emulatorCoreFocusedIndex = rows.getOrNull(firstIdx)?.let(::defaultEmulatorOptionIndex) ?: 0,
                                    emulatorCardSubActionIndex = 0
                                )
                            }
                        } else {
                            haptics.back()
                            dismissEmulatorDialog()
                        }
                    }
                    else -> Unit
                }
            }

            EmulatorProfilesPaneFocus.CORES -> {
                val coreIdx = state.emulatorCoreFocusedIndex.coerceIn(0, pickAppIndex)
                val focusedOpt = options.getOrNull(coreIdx)
                val subActions = resolveEmulatorCardSubActions(
                    option = focusedOpt,
                    isRetroArchInstalled = state.detectedRetroArchBuild != null,
                    hasDualScreen = state.hasDualScreen
                )
                val subIdx = state.emulatorCardSubActionIndex.coerceIn(0, subActions.lastIndex)
                when (command) {
                    ControllerCommand.MOVE_UP -> {
                        if (coreIdx <= 0) {
                            enterEmulatorHeader(EmulatorProfilesPaneFocus.CORES)
                        } else {
                            haptics.tick()
                            _uiState.update { it.copy(emulatorCoreFocusedIndex = coreIdx - 1, emulatorCardSubActionIndex = 0) }
                        }
                    }
                    ControllerCommand.MOVE_DOWN -> {
                        if (coreIdx >= pickAppIndex) {
                            haptics.boundaryThud()
                        } else {
                            haptics.tick()
                            _uiState.update { it.copy(emulatorCoreFocusedIndex = coreIdx + 1, emulatorCardSubActionIndex = 0) }
                        }
                    }
                    ControllerCommand.MOVE_LEFT -> {
                        if (subIdx <= 0) {
                            haptics.boundaryThud()
                        } else {
                            haptics.tick()
                            _uiState.update { it.copy(emulatorCardSubActionIndex = subIdx - 1) }
                        }
                    }
                    ControllerCommand.MOVE_RIGHT -> {
                        if (subIdx >= subActions.lastIndex) {
                            haptics.boundaryThud()
                        } else {
                            haptics.tick()
                            _uiState.update { it.copy(emulatorCardSubActionIndex = subIdx + 1) }
                        }
                    }
                    ControllerCommand.CONFIRM -> {
                        if (coreIdx == pickAppIndex || focusedOpt == null) {
                            openAppPickerForConsole(activeRow.consoleId)
                        } else {
                            activateEmulatorCardSubAction(subActions[subIdx], activeRow, focusedOpt)
                        }
                    }
                    ControllerCommand.BACK -> {
                        haptics.back()
                        val brand = EmulatorBrandGroup.forConsole(activeRow.consoleId, activeRow.manufacturer)
                        _uiState.update {
                            it.copy(
                                emulatorPaneFocus = EmulatorProfilesPaneFocus.CONSOLES,
                                emulatorExpandedBrand = brand,
                                emulatorRailFocusedIndex = railIndexForConsole(rows, brand, consoleIdx),
                                emulatorCardSubActionIndex = 0
                            )
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun jumpTo(target: Int) {
        if (target == _uiState.value.focusedIndex) {
            haptics.boundaryThud()
            return
        }
        val row = SettingsRow.entries.getOrElse(target) { return }
        _uiState.update {
            it.copy(
                focusedIndex = target,
                selectedCategory = SettingsCategory.categoryForRow(row),
                paneFocus = SettingsPaneFocus.CONTENT
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    fun activateRow(row: SettingsRow) {
        _uiState.update {
            it.copy(
                focusedIndex = row.ordinal,
                selectedCategory = SettingsCategory.categoryForRow(row),
                paneFocus = SettingsPaneFocus.CONTENT
            )
        }
        haptics.confirm()
        when (row) {
            SettingsRow.SCREEN_MODE -> cycleScreenMode(forward = true)
            SettingsRow.REFRESH_RATE_LOCK -> cycleRefreshRateLockMode(forward = true)
            SettingsRow.APP_LAUNCH_SCREEN -> cycleDefaultAppLaunchScreen()
            SettingsRow.EMULATOR_LAUNCH_SCREEN -> cycleDefaultEmulatorLaunchScreen()
            SettingsRow.SCREEN_LAUNCH_ROUTING -> openScreenRoutingModal()
            SettingsRow.COMPANION_GAME_DIM -> cycleCompanionGameDimMode(forward = true)
            SettingsRow.ROM_FOLDER -> _effects.tryEmit(
                SettingsUiEffect.LaunchSafFolderPicker(
                    initialUri = StorageUriUtils.buildInitialDocumentUriForVolume("primary")
                )
            )
            SettingsRow.SECONDARY_ROM_FOLDER -> {
                val sdUuid = _uiState.value.storageState.primarySdCardVolumeUuid
                if (sdUuid.isNullOrBlank()) {
                    haptics.boundaryThud()
                    coordinator.postMessage("No removable SD card detected.")
                } else {
                    _effects.tryEmit(
                        SettingsUiEffect.LaunchSecondaryRomFolderPicker(
                            initialUri = StorageUriUtils.buildInitialDocumentUriForVolume(sdUuid)
                        )
                    )
                }
            }
            SettingsRow.ROM_DOWNLOAD_TARGET -> toggleRomDownloadTarget()
            SettingsRow.SCAN_ROMS -> scanRomFolder()
            SettingsRow.ARTWORK_FOLDER -> _effects.tryEmit(SettingsUiEffect.LaunchArtworkFolderPicker)
            SettingsRow.EMULATOR_PROFILES -> _uiState.update { openEmulatorProfilesState(it) }
            SettingsRow.ROMM_SERVER -> _uiState.update { it.copy(showRommDialog = true) }
            SettingsRow.RETRO_ACHIEVEMENTS -> _uiState.update { it.copy(showRaDialog = true) }
            SettingsRow.SCRAPE_ARTWORK -> _uiState.update { it.copy(showScraperQueueModal = true) }
            SettingsRow.STEAMGRIDDB_KEY -> _uiState.update { it.copy(showSteamGridKeyDialog = true) }
            SettingsRow.CLEAR_ARTWORK_CACHE -> clearArtworkCache()
            SettingsRow.THEME_PACK -> cycleThemePack(forward = true)
            SettingsRow.ANIMATED_BACKGROUND -> cycleAnimatedBackground(forward = true)
            SettingsRow.WALLPAPER_PERFORMANCE -> cycleWallpaperPerformanceMode(forward = true)
            SettingsRow.CONSOLE_LOGO_VARIANT -> cycleConsoleLogoVariant(forward = true)
            SettingsRow.LIBRARY_CUSTOMIZATION -> openLibraryCustomizationHub()
            SettingsRow.REDUCE_MOTION -> toggleReduceMotion()
            SettingsRow.BATTERY_SAVER_MODE -> toggleBatterySaverMode()
            SettingsRow.FLOATING_PROMPTS -> cycleFloatingPromptMode(forward = true)
            SettingsRow.UI_SOUND_PACK -> cycleUiSoundPack(forward = true)
            SettingsRow.UI_SFX_VOLUME -> setUiSfxVolume(
                if (_uiState.value.preferences.uiSfxVolume >= 0.99f) 0.2f else _uiState.value.preferences.uiSfxVolume + 0.2f
            )
            SettingsRow.AMBIENT_BGM -> toggleAmbientBgm()
            SettingsRow.AMBIENT_BGM_VOLUME -> setAmbientBgmVolume(
                if (_uiState.value.preferences.ambientBgmVolume >= 0.99f) 0.1f else _uiState.value.preferences.ambientBgmVolume + 0.15f
            )
            SettingsRow.OPTIMIZATION_PROFILE -> cycleOptimizationProfileMode(forward = true)
            SettingsRow.PERMISSIONS_CHECKLIST -> coordinator.openPermissionsChecklist(firstRun = false)
            SettingsRow.SHIZUKU_CONTROL -> openShizukuGuide()
            SettingsRow.SEAMLESS_EMULATOR_SWITCH -> toggleSeamlessAutoCloseOnSwitch()
            SettingsRow.CHECK_UPDATES -> handleCheckOrInstallUpdate()
            SettingsRow.WHATS_NEW -> openWhatsNew()
            SettingsRow.ARTWORK_CREDITS -> _uiState.update { it.copy(showCreditsModal = true) }
            SettingsRow.INPUT_MODE -> cycleInputMode(forward = true)
            SettingsRow.BUTTON_GLYPH_STYLE -> cycleButtonGlyphStyle(forward = true)
            SettingsRow.SWAP_FACE_BUTTONS -> toggleSwapFaceButtons()
            SettingsRow.HAPTICS_INTENSITY -> {
                val prefs = _uiState.value.preferences
                if (!prefs.hapticsEnabled) {
                    val resumeAt = if (prefs.hapticsIntensity > 0.01f) prefs.hapticsIntensity else 0.60f
                    setHapticsIntensity(resumeAt)
                } else {
                    val next = if (prefs.hapticsIntensity >= 0.99f) 0f else (prefs.hapticsIntensity + 0.20f).coerceAtMost(1f)
                    setHapticsIntensity(next)
                }
            }
            SettingsRow.SHORTCUT_L3 -> cycleShortcutL3Action(forward = true)
            SettingsRow.SHORTCUT_R3 -> cycleShortcutR3Action(forward = true)
            SettingsRow.CONTROLLER_SHORTCUTS_GUIDE -> openControllerShortcutsGuide()
            SettingsRow.DEVELOPER_VIEW_LOGS -> _uiState.update {
                it.copy(showDeveloperLogsModal = true, developerLogStatus = "")
            }
            SettingsRow.DEV_SPIKE_PROFILER -> toggleDeveloperSpikeProfiler()
            SettingsRow.DEV_TRACE_INPUT -> toggleDeveloperTraceInput()
            SettingsRow.DEV_TRACE_LAUNCH -> toggleDeveloperTraceLaunch()
            SettingsRow.DEV_TRACE_NETWORK_MEDIA -> toggleDeveloperTraceNetworkMedia()
            SettingsRow.DEV_TRACE_DUAL_SCREEN -> toggleDeveloperTraceDualScreen()
            SettingsRow.DEV_TRACE_VIDEO -> toggleDeveloperTraceVideo()
            SettingsRow.DEV_OVERLAY_HUD -> toggleDeveloperOverlayHud()
            SettingsRow.DEV_OVERLAY_INPUT_FOCUS -> toggleDeveloperOverlayInputFocus()
            SettingsRow.DEV_OVERLAY_ARTWORK_INFO -> toggleDeveloperOverlayArtworkInfo()
            SettingsRow.DEV_OVERLAY_DISPLAY_FOCUS -> toggleDeveloperOverlayDisplayFocus()
            SettingsRow.DEV_EXPORT_FULL_BUNDLE -> exportFullDiagnosticBundle()
            SettingsRow.DEV_FULL_APP_STRESS_TEST -> startFullAppStressTest()
            SettingsRow.DEV_FORCE_GC_LEAK_CHECK -> forceGcAndLeakCheck()
            SettingsRow.DEV_SIMULATE_LOW_MEMORY -> simulateLowMemoryTrim()
            SettingsRow.DEV_CLEAR_COIL_RAM_CACHE -> clearCoilRamCacheAndDumpStats()
        }
        publishCurrentFocus()
    }

    fun setScreenMode(mode: ScreenModePreference) {
        viewModelScope.launch {
            preferencesDataSource.setScreenModePreference(mode)
        }
        haptics.confirm()
    }

    fun toggleSwapDisplays() {
        val next = !_uiState.value.preferences.swapDisplays
        viewModelScope.launch {
            preferencesDataSource.setSwapDisplays(next)
        }
    }

    private fun cycleDefaultAppLaunchScreen() {
        val next = if (_uiState.value.preferences.defaultAppLaunchScreen == AppLaunchScreen.TOP_PRIMARY) {
            AppLaunchScreen.BOTTOM_SECONDARY
        } else {
            AppLaunchScreen.TOP_PRIMARY
        }
        setDefaultAppLaunchScreenExplicit(next)
    }

    fun setDefaultAppLaunchScreenExplicit(screen: AppLaunchScreen) {
        viewModelScope.launch {
            preferencesDataSource.setDefaultAppLaunchScreen(screen)
        }
        coordinator.postMessage("Default Android app screen: ${screen.label}.")
    }

    private fun cycleDefaultEmulatorLaunchScreen() {
        val next = if (_uiState.value.preferences.defaultEmulatorLaunchScreen == AppLaunchScreen.TOP_PRIMARY) {
            AppLaunchScreen.BOTTOM_SECONDARY
        } else {
            AppLaunchScreen.TOP_PRIMARY
        }
        setDefaultEmulatorLaunchScreenExplicit(next)
    }

    fun setDefaultEmulatorLaunchScreenExplicit(screen: AppLaunchScreen) {
        viewModelScope.launch {
            preferencesDataSource.setDefaultEmulatorLaunchScreen(screen)
        }
        coordinator.postMessage("Default game / emulator screen: ${screen.label}.")
    }

    fun openScreenRoutingModal() {
        haptics.confirm()
        _uiState.update { it.copy(showScreenRoutingModal = true) }
        viewModelScope.launch {
            val savedShortcuts = shortcutDao?.getAppShortcutsOnce().orEmpty()
                .associateBy { it.packageName }
            val installed = withContext(Dispatchers.IO) {
                systemBridge.loadInstalledApps(
                    preferredScreenMap = savedShortcuts.mapValues { it.value.preferredLaunchScreen },
                    customCategoryMap = savedShortcuts.mapValues { it.value.customCategory }
                )
            }
            _uiState.update { it.copy(installedAppsForPicker = installed) }
        }
    }

    fun dismissScreenRoutingModal() {
        haptics.back()
        _uiState.update { it.copy(showScreenRoutingModal = false) }
    }

    fun openShizukuGuide() {
        haptics.confirm()
        val liveStatus = shizukuController?.refreshStatus() ?: _uiState.value.shizukuStatus
        val initialChapter = if (liveStatus.isReady) {
            ShizukuGuideChapter.STATUS_CONTROLS
        } else {
            ShizukuGuideChapter.WITH_VS_WITHOUT
        }
        val excludedList = buildShizukuExcludedEmulators(_uiState.value)
        _uiState.update {
            it.copy(
                shizukuStatus = liveStatus,
                showShizukuGuide = true,
                shizukuGuideChapter = initialChapter,
                shizukuExcludedEmulators = excludedList,
                shizukuTestResultMessage = ""
            )
        }
    }

    fun dismissShizukuGuide() {
        haptics.back()
        _uiState.update { it.copy(showShizukuGuide = false) }
    }

    fun selectShizukuGuideChapter(chapter: ShizukuGuideChapter) {
        if (_uiState.value.shizukuGuideChapter == chapter) return
        val refreshedExclusions = if (chapter == ShizukuGuideChapter.EXCLUDED_EMULATORS) {
            buildShizukuExcludedEmulators(_uiState.value)
        } else {
            _uiState.value.shizukuExcludedEmulators
        }
        _uiState.update {
            it.copy(
                shizukuGuideChapter = chapter,
                shizukuExcludedEmulators = refreshedExclusions
            )
        }
    }

    fun toggleShizukuMasterEnabled() {
        val next = !_uiState.value.preferences.shizukuEnabled
        haptics.confirm()
        viewModelScope.launch {
            preferencesDataSource.setShizukuEnabled(next)
        }
        coordinator.postMessage(if (next) "Shizuku features enabled." else "Shizuku features paused.")
    }

    fun toggleShizukuFeature(feature: ShizukuPowerFeature) {
        val prefs = _uiState.value.preferences
        haptics.confirm()
        viewModelScope.launch {
            when (feature) {
                ShizukuPowerFeature.MASTER_ENABLED ->
                    preferencesDataSource.setShizukuEnabled(!prefs.shizukuEnabled)
                ShizukuPowerFeature.SEAMLESS_AUTO_CLOSE_ON_SWITCH ->
                    preferencesDataSource.setSeamlessAutoCloseEmulatorsOnSwitch(!prefs.seamlessAutoCloseEmulatorsOnSwitch)
                ShizukuPowerFeature.CLOSE_ON_GAME_SWITCH ->
                    preferencesDataSource.setShizukuCloseOnGameSwitch(!prefs.shizukuCloseOnGameSwitch)
                ShizukuPowerFeature.LIVE_PROCESS_CHECK ->
                    preferencesDataSource.setShizukuLiveProcessCheck(!prefs.shizukuLiveProcessCheck)
                ShizukuPowerFeature.DUAL_SCREEN_FORCE_LAUNCH ->
                    preferencesDataSource.setShizukuDualScreenForceLaunch(!prefs.shizukuDualScreenForceLaunch)
                ShizukuPowerFeature.GAME_MODE_PERFORMANCE ->
                    preferencesDataSource.setShizukuGameModePerformance(!prefs.shizukuGameModePerformance)
                ShizukuPowerFeature.SILENT_SELF_UPDATE ->
                    preferencesDataSource.setShizukuSilentSelfUpdate(!prefs.shizukuSilentSelfUpdate)
                ShizukuPowerFeature.DIRECT_WIFI_TOGGLE ->
                    preferencesDataSource.setShizukuDirectWifiToggle(!prefs.shizukuDirectWifiToggle)
            }
        }
    }

    fun toggleShizukuExcludedPackage(packageName: String) {
        haptics.confirm()
        viewModelScope.launch {
            preferencesDataSource.toggleShizukuExcludedPackage(packageName)
            _uiState.update { current ->
                val updated = current.shizukuExcludedEmulators.map { item ->
                    if (item.packageName.equals(packageName, ignoreCase = true)) {
                        item.copy(isExcluded = !item.isExcluded)
                    } else {
                        item
                    }
                }
                current.copy(shizukuExcludedEmulators = updated)
            }
        }
    }

    fun openGetShizuku() {
        haptics.confirm()
        val opened = shizukuController?.openGetShizukuPage() ?: false
        if (!opened) {
            coordinator.postMessage("Could not open Shizuku download page.")
        }
    }

    fun openShizukuApp() {
        haptics.confirm()
        val opened = shizukuController?.openShizukuApp() ?: false
        if (!opened) {
            coordinator.postMessage("Shizuku is not installed yet — use Get Shizuku in the Setup Guide.")
        }
    }

    fun openDeveloperOptionsForShizuku() {
        haptics.confirm()
        val opened = shizukuController?.openDeveloperOptions() ?: false
        if (!opened) {
            coordinator.postMessage("Open Android Settings → Developer Options manually.")
        }
    }

    fun openAboutPhoneForShizuku() {
        haptics.confirm()
        val opened = shizukuController?.openAboutPhoneSettings() ?: false
        if (!opened) {
            coordinator.postMessage("Open Android Settings → About device manually.")
        }
    }

    fun requestShizukuPermission() {
        haptics.confirm()
        val requested = shizukuController?.requestPermission() ?: false
        if (!requested) {
            coordinator.postMessage("Start the Shizuku service first, then tap Grant Permission.")
        }
    }

    fun refreshShizukuStatus() {
        haptics.tick()
        val snap = shizukuController?.refreshStatus() ?: return
        _uiState.update {
            it.copy(
                shizukuStatus = snap,
                shizukuExcludedEmulators = buildShizukuExcludedEmulators(it)
            )
        }
        coordinator.postMessage("Shizuku status: ${snap.settingsSummaryPill(_uiState.value.preferences.shizukuEnabled)}")
    }

    fun testShizukuConnection() {
        val controller = shizukuController ?: return
        if (_uiState.value.isTestingShizuku) return
        haptics.confirm()
        _uiState.update { it.copy(isTestingShizuku = true, shizukuTestResultMessage = "Testing UserService...") }
        viewModelScope.launch {
            val (ok, message) = controller.testConnection()
            _uiState.update {
                it.copy(
                    isTestingShizuku = false,
                    shizukuStatus = controller.status.value,
                    shizukuTestResultMessage = message
                )
            }
            coordinator.postMessage(if (ok) "Shizuku check passed." else message)
        }
    }

    fun autoGrantPermissionsViaShizuku() {
        val controller = shizukuController ?: return
        haptics.confirm()
        viewModelScope.launch {
            val (_, message) = controller.autoGrantLauncherPermissions()
            systemBridge.refreshStatus()
            appStorageManager.refreshState()
            coordinator.postMessage(message)
        }
    }

    fun copyShizukuAdbCommand() {
        haptics.confirm()
        val cmd = "adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh"
        systemBridge.copyToClipboard("Shizuku ADB Start Command", cmd)
        coordinator.postMessage("Copied Shizuku ADB command to clipboard.")
    }

    private fun buildShizukuExcludedEmulators(state: SettingsUiState): List<ShizukuExcludedEmulatorUi> {
        val excluded = state.preferences.shizukuExcludedPackages()
        val byPackage = linkedMapOf<String, Pair<String, MutableSet<String>>>()
        state.consoleEmulatorRows.forEach { consoleRow ->
            consoleRow.availableOptions
                .filter { it.isInstalled || it.isCustom }
                .forEach { opt ->
                    val pkg = opt.packageName.trim()
                    if (pkg.isNotEmpty()) {
                        val existing = byPackage.getOrPut(pkg.lowercase()) {
                            opt.displayName to linkedSetOf()
                        }
                        existing.second.add(consoleRow.shortName)
                    }
                }
        }
        state.customEmulators.forEach { custom ->
            val pkg = custom.packageName.trim()
            if (pkg.isNotEmpty() && !byPackage.containsKey(pkg.lowercase())) {
                byPackage[pkg.lowercase()] = custom.displayName to linkedSetOf(custom.consoleId.uppercase())
            }
        }
        return byPackage.entries.map { (pkgLower, pair) ->
            val consoles = pair.second.take(4).joinToString(", ") +
                if (pair.second.size > 4) " +${pair.second.size - 4}" else ""
            ShizukuExcludedEmulatorUi(
                packageName = pkgLower,
                displayName = pair.first,
                isExcluded = pkgLower in excluded,
                consoleHint = consoles.ifBlank { "Emulator" }
            )
        }.sortedBy { it.displayName.lowercase() }
    }

    fun cycleAppPreferredLaunchScreen(app: InstalledAppInfo) {
        val next = when (app.shortcut.preferredScreen) {
            PreferredAppScreen.DEFAULT -> PreferredAppScreen.TOP_PRIMARY
            PreferredAppScreen.TOP_PRIMARY -> PreferredAppScreen.BOTTOM_SECONDARY
            PreferredAppScreen.BOTTOM_SECONDARY -> PreferredAppScreen.DEFAULT
        }
        updateAppPreferredLaunchScreen(app, next)
    }

    fun resetAppPreferredLaunchScreen(app: InstalledAppInfo) {
        updateAppPreferredLaunchScreen(app, PreferredAppScreen.DEFAULT)
    }

    private fun updateAppPreferredLaunchScreen(app: InstalledAppInfo, next: PreferredAppScreen) {
        val stored = if (next == PreferredAppScreen.DEFAULT) null else next.name
        haptics.confirm()
        _uiState.update { state ->
            state.copy(
                installedAppsForPicker = state.installedAppsForPicker.map { entry ->
                    if (entry.shortcut.packageName == app.shortcut.packageName) {
                        entry.copy(shortcut = entry.shortcut.copy(preferredLaunchScreen = stored))
                    } else {
                        entry
                    }
                }
            )
        }
        viewModelScope.launch {
            val dao = shortcutDao
            if (dao != null) {
                val existing = dao.getAppShortcutsOnce().firstOrNull {
                    it.packageName == app.shortcut.packageName
                }
                if (existing != null) {
                    dao.setPreferredLaunchScreen(app.shortcut.packageName, stored)
                } else {
                    dao.upsertAppShortcut(
                        AppShortcutEntity(
                            packageName = app.shortcut.packageName,
                            activityName = app.shortcut.activityName,
                            label = app.shortcut.label,
                            isGame = app.shortcut.isGame,
                            isPinnedToHome = app.shortcut.isPinnedToHome,
                            lastLaunchedEpochMs = app.shortcut.lastLaunchedEpochMs,
                            playTimeMinutes = app.shortcut.playTimeMinutes,
                            preferredLaunchScreen = stored,
                            customCategory = app.shortcut.customCategory
                        )
                    )
                }
            }
            val label = when (next) {
                PreferredAppScreen.DEFAULT -> "Default"
                PreferredAppScreen.TOP_PRIMARY -> "Top Screen"
                PreferredAppScreen.BOTTOM_SECONDARY -> "Bottom Screen"
            }
            coordinator.postMessage("${app.shortcut.label}: $label.")
        }
    }

    fun cycleEmulatorProfilePreferredScreen(profileId: String) {
        val currentProfile = _uiState.value.allEmulatorProfilesForRouting.firstOrNull { it.id == profileId }
            ?: _uiState.value.consoleEmulatorRows.flatMap { it.availableOptions }
                .firstOrNull { it.profileId == profileId }
                ?.let { opt ->
                    EmulatorProfile(
                        id = opt.profileId,
                        consoleId = "",
                        displayName = opt.displayName,
                        packageName = opt.packageName,
                        activityName = null,
                        launchAction = "",
                        extraArgsJson = "",
                        preferredScreen = opt.preferredScreen
                    )
                }
            ?: return
        val next = when (currentProfile.preferredScreen) {
            PreferredAppScreen.DEFAULT -> PreferredAppScreen.TOP_PRIMARY
            PreferredAppScreen.TOP_PRIMARY -> PreferredAppScreen.BOTTOM_SECONDARY
            PreferredAppScreen.BOTTOM_SECONDARY -> PreferredAppScreen.DEFAULT
        }
        updateEmulatorProfilePreferredScreen(profileId, currentProfile.displayName, next)
    }

    fun resetEmulatorProfilePreferredScreen(profileId: String) {
        val name = _uiState.value.allEmulatorProfilesForRouting.firstOrNull { it.id == profileId }?.displayName
            ?: "Emulator"
        updateEmulatorProfilePreferredScreen(profileId, name, PreferredAppScreen.DEFAULT)
    }

    private fun updateEmulatorProfilePreferredScreen(
        profileId: String,
        displayName: String,
        next: PreferredAppScreen
    ) {
        val stored = if (next == PreferredAppScreen.DEFAULT) null else next.name
        haptics.confirm()
        viewModelScope.launch {
            emulatorProfileDao.setPreferredLaunchScreen(profileId, stored)
            val label = when (next) {
                PreferredAppScreen.DEFAULT -> "Default"
                PreferredAppScreen.TOP_PRIMARY -> "Top Screen"
                PreferredAppScreen.BOTTOM_SECONDARY -> "Bottom Screen"
            }
            coordinator.postMessage("$displayName: $label.")
        }
    }

    private fun cycleCompanionGameDimMode(forward: Boolean) {
        val modes = CompanionGameDimMode.entries
        val idx = modes.indexOf(_uiState.value.preferences.companionGameDimMode).coerceAtLeast(0)
        val next = if (forward) modes[(idx + 1) % modes.size] else modes[(idx - 1 + modes.size) % modes.size]
        viewModelScope.launch {
            preferencesDataSource.setCompanionGameDimMode(next)
        }
        coordinator.postMessage("Bottom screen during games: ${next.label}.")
    }

    fun toggleSwapFaceButtons() {
        val next = !_uiState.value.preferences.swapFaceButtons
        viewModelScope.launch {
            preferencesDataSource.setSwapFaceButtons(next)
        }
        coordinator.postMessage(
            if (next) "Swapped face buttons (B Confirm / A Back, Y/X swapped)."
            else "Standard face buttons (A Confirm / B Back)."
        )
    }

    fun toggleReduceMotion() {
        val next = !_uiState.value.preferences.reduceMotion
        viewModelScope.launch {
            preferencesDataSource.setReduceMotion(next)
        }
        coordinator.postMessage(
            if (next) "Reduce Motion enabled — animations simplified." else "Full console motion enabled."
        )
    }

    fun toggleBatterySaverMode() {
        val next = !_uiState.value.preferences.batterySaverMode
        viewModelScope.launch {
            preferencesDataSource.setBatterySaverMode(next)
        }
        coordinator.postMessage(
            if (next) "Battery Saver enabled — backgrounds frozen, prebaking paused, cache & polling trimmed."
            else "Battery Saver disabled — standard adaptive optimizations active."
        )
    }

    fun cycleFloatingPromptMode(forward: Boolean = true) {
        val modes = FloatingPromptMode.entries
        val idx = modes.indexOf(_uiState.value.preferences.floatingPromptMode).coerceAtLeast(0)
        val next = if (forward) modes[(idx + 1) % modes.size] else modes[(idx - 1 + modes.size) % modes.size]
        viewModelScope.launch {
            preferencesDataSource.setFloatingPromptMode(next)
        }
        coordinator.postMessage("Button glyph prompts: ${next.label}.")
    }

    fun toggleFloatingPrompts() {
        cycleFloatingPromptMode(forward = true)
    }

    fun toggleAutoCheckUpdates() {
        val next = !_uiState.value.preferences.autoCheckUpdatesEnabled
        viewModelScope.launch {
            preferencesDataSource.setAutoCheckUpdatesEnabled(next)
        }
        coordinator.postMessage(
            if (next) "Auto-check for updates enabled (checks on launch every 24h)."
            else "Auto-check for updates turned off."
        )
    }

    fun toggleIncludePrereleases() {
        val next = !_uiState.value.preferences.includePrereleases
        viewModelScope.launch {
            preferencesDataSource.setIncludePrereleases(next)
        }
        coordinator.postMessage(
            if (next) "Pre-release updates enabled." else "Switched to stable releases only."
        )
    }

    fun setInputModePreference(pref: InputModePreference) {
        viewModelScope.launch { preferencesDataSource.setInputModePreference(pref) }
        haptics.tick()
        coordinator.postMessage("Input mode: ${pref.label}.")
    }

    private fun cycleInputMode(forward: Boolean) {
        val values = InputModePreference.entries
        val idx = values.indexOf(_uiState.value.preferences.inputModePreference).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % values.size else (idx - 1 + values.size) % values.size
        setInputModePreference(values[next])
    }

    fun setButtonGlyphStyle(style: ButtonGlyphStyle) {
        viewModelScope.launch { preferencesDataSource.setButtonGlyphStyle(style) }
        haptics.tick()
        coordinator.postMessage("Button icons: ${style.displayName}.")
    }

    private fun cycleButtonGlyphStyle(forward: Boolean) {
        val values = ButtonGlyphStyle.entries
        val idx = values.indexOf(_uiState.value.preferences.buttonGlyphStyle).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % values.size else (idx - 1 + values.size) % values.size
        setButtonGlyphStyle(values[next])
    }

    fun toggleHaptics() {
        val prefs = _uiState.value.preferences
        val nextEnabled = !prefs.hapticsEnabled
        val nextIntensity = if (nextEnabled && prefs.hapticsIntensity <= 0.001f) {
            0.60f
        } else {
            prefs.hapticsIntensity
        }
        haptics.enabled = nextEnabled
        haptics.intensity = nextIntensity
        viewModelScope.launch {
            preferencesDataSource.setHapticsEnabled(nextEnabled)
            if (nextIntensity != prefs.hapticsIntensity) {
                preferencesDataSource.setHapticsIntensity(nextIntensity)
            }
        }
        if (nextEnabled) {
            haptics.keySubmit()
        }
    }

    fun setHapticsIntensity(intensity: Float) {
        val clamped = ((intensity.coerceIn(0f, 1f) * 20f).roundToInt() / 20f)
        val enabled = clamped > 0.001f
        haptics.enabled = enabled
        haptics.intensity = clamped
        viewModelScope.launch {
            preferencesDataSource.setHapticsEnabled(enabled)
            preferencesDataSource.setHapticsIntensity(clamped)
        }
        if (enabled) {
            haptics.keySubmit()
        }
    }

    fun onRomFolderSelected(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        if (StorageUriUtils.classifyStorageVolume(uriString) == StorageUriUtils.StorageVolumeKind.REMOVABLE_SD) {
            haptics.boundaryThud()
            coordinator.postMessage("Please select a folder on Internal Storage for Internal ROMs.")
            return
        }
        viewModelScope.launch {
            preferencesDataSource.setRomRootFolderUri(uriString)
            coordinator.postMessage("Internal ROM folder saved. Scanning games...")
            scanRomFolder()
        }
    }

    fun onSecondaryRomFolderSelected(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        if (StorageUriUtils.classifyStorageVolume(uriString) == StorageUriUtils.StorageVolumeKind.INTERNAL) {
            haptics.boundaryThud()
            coordinator.postMessage("Please select a folder on your SD Card — Internal Storage isn't allowed here.")
            return
        }
        viewModelScope.launch {
            preferencesDataSource.setSecondaryRomFolderUri(uriString)
            coordinator.postMessage("SD Card ROM folder saved. Scanning combined library...")
            scanRomFolder()
        }
    }

    private fun toggleRomDownloadTarget() {
        val prefs = _uiState.value.preferences
        val next = if (prefs.romDownloadTarget == RomDownloadTarget.INTERNAL) {
            if (prefs.secondaryRomFolderUri.isNullOrBlank()) {
                haptics.boundaryThud()
                coordinator.postMessage("Add an SD Card / extra ROM folder first to download there.")
                return
            }
            RomDownloadTarget.SECONDARY_SD
        } else {
            RomDownloadTarget.INTERNAL
        }
        viewModelScope.launch {
            preferencesDataSource.setRomDownloadTarget(next)
        }
        coordinator.postMessage("New downloads will save to ${next.label}.")
    }

    fun onArtworkFolderSelected(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        viewModelScope.launch {
            preferencesDataSource.setArtworkFolderUri(uriString)
            artworkDiskCache.setCustomArtworkFolderUri(uriString)
            refreshArtworkCacheStats()
            coordinator.postMessage("Custom Game Art folder saved.")
        }
    }

    fun requestResetCustomFolder(row: SettingsRow) {
        if (!hasCustomFolderOverride(row)) return
        _uiState.update {
            it.copy(
                focusedIndex = row.ordinal,
                selectedCategory = SettingsCategory.categoryForRow(row),
                paneFocus = SettingsPaneFocus.CONTENT,
                pendingFolderResetRow = row,
                pendingFolderResetFocusedIndex = 0
            )
        }
        haptics.confirm()
        publishCurrentFocus()
    }

    fun dismissFolderResetDialog() {
        if (_uiState.value.pendingFolderResetRow == null) return
        _uiState.update {
            it.copy(
                pendingFolderResetRow = null,
                pendingFolderResetFocusedIndex = 0
            )
        }
        haptics.back()
    }

    fun confirmResetCustomFolder() {
        val row = _uiState.value.pendingFolderResetRow ?: return
        _uiState.update {
            it.copy(
                pendingFolderResetRow = null,
                pendingFolderResetFocusedIndex = 0
            )
        }
        haptics.confirm()
        resetCustomFolder(row)
    }

    private fun handleFolderResetDialogCommand(command: ControllerCommand) {
        val currentIdx = _uiState.value.pendingFolderResetFocusedIndex
        when (command) {
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.MOVE_UP -> {
                if (currentIdx != 0) {
                    _uiState.update { it.copy(pendingFolderResetFocusedIndex = 0) }
                    haptics.tick()
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.MOVE_DOWN -> {
                if (currentIdx != 1) {
                    _uiState.update { it.copy(pendingFolderResetFocusedIndex = 1) }
                    haptics.tick()
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.CONFIRM -> {
                if (currentIdx == 1) confirmResetCustomFolder() else dismissFolderResetDialog()
            }
            else -> Unit
        }
    }

    fun resetCustomFolder(row: SettingsRow) {
        viewModelScope.launch {
            when (row) {
                SettingsRow.ROM_FOLDER -> {
                    preferencesDataSource.setRomRootFolderUri(null)
                    coordinator.postMessage("ROM folder reset to default (/ArcDS/ROMs).")
                }
                SettingsRow.SECONDARY_ROM_FOLDER -> {
                    preferencesDataSource.setSecondaryRomFolderUri(null)
                    preferencesDataSource.setRomDownloadTarget(RomDownloadTarget.INTERNAL)
                    coordinator.postMessage("SD Card / extra ROM folder removed. Re-scanning library...")
                    scanRomFolder()
                }
                SettingsRow.ARTWORK_FOLDER -> {
                    preferencesDataSource.setArtworkFolderUri(null)
                    artworkDiskCache.setCustomArtworkFolderUri(null)
                    refreshArtworkCacheStats()
                    coordinator.postMessage("Game Art & Media folder reset to default (/ArcDS/downloaded_media).")
                }
                else -> Unit
            }
            publishCurrentFocus()
        }
    }

    fun scanRomFolder() {
        if (_uiState.value.isScanningRoms) return
        videoSnapResolver.invalidateCache()
        _uiState.update { it.copy(isScanningRoms = true, romScanSummary = "Scanning...") }
        viewModelScope.launch {
            safRomScanner.scanConfiguredFolder()
                .onSuccess { result ->
                    val offlineNote = if (result.secondaryUnmounted) {
                        " (SD card unplugged — ${result.secondaryOfflineCount} kept offline)"
                    } else {
                        ""
                    }
                    val summary = "${result.gamesFound} games across ${result.consolesFound} systems$offlineNote"
                    _uiState.update { it.copy(isScanningRoms = false, romScanSummary = summary) }
                    coordinator.postMessage("Scan complete: $summary.")
                    if (result.newlyAddedGames > 0) {
                        scrapeMissingArtwork()
                    }
                }
                .onFailure { err ->
                    val msg = err.message ?: "ROM scan failed."
                    developerLogRecorder?.recordError("RomScanner", msg, err)
                    _uiState.update { it.copy(isScanningRoms = false, romScanSummary = msg) }
                    coordinator.postMessage(msg)
                }
        }
    }

    fun saveRommConfig(baseUrl: String, apiToken: String) {
        val prefs = _uiState.value.preferences
        val trimmedToken = apiToken.trim()
        saveRommConfig(
            baseUrl = baseUrl,
            username = prefs.rommUsername,
            password = prefs.rommPassword,
            apiToken = trimmedToken,
            authMode = if (trimmedToken.isNotEmpty()) {
                com.kvn92.arcds.data.model.RommAuthMode.API_TOKEN
            } else {
                com.kvn92.arcds.data.model.RommAuthMode.ACCOUNT
            }
        )
    }

    fun saveRommConfig(
        baseUrl: String,
        username: String,
        password: String,
        apiToken: String,
        authMode: com.kvn92.arcds.data.model.RommAuthMode
    ) {
        val trimmedUrl = baseUrl.trim()
        val trimmedUser = username.trim()
        val trimmedToken = apiToken.trim()
        _uiState.update { it.copy(showRommDialog = false) }
        viewModelScope.launch {
            preferencesDataSource.setRommConfig(
                baseUrl = trimmedUrl,
                username = trimmedUser,
                password = password,
                apiToken = trimmedToken,
                authMode = authMode
            )
            rommClient.configure(
                baseUrl = trimmedUrl,
                username = trimmedUser,
                password = password,
                readOnlyApiToken = trimmedToken,
                authMode = authMode
            )
            if (trimmedUrl.isBlank()) {
                gameDao.deleteAllCloudGames()
                _uiState.update { it.copy(rommStatus = "Cleared") }
                coordinator.postMessage("RomM server configuration cleared.")
                return@launch
            }
            _uiState.update { it.copy(rommStatus = "Testing connection...") }
            val pingResult = rommClient.ping()
            val normalizedInput = com.kvn92.arcds.data.remote.impl.RommJsonParser.normalizeBaseUrl(trimmedUrl)
            val resolvedUrl = rommClient.resolvedBaseUrl()
            val schemeSwitched = !com.kvn92.arcds.data.remote.impl.RommJsonParser.hasExplicitScheme(trimmedUrl) &&
                resolvedUrl.isNotBlank() &&
                resolvedUrl != normalizedInput
            if (schemeSwitched) {
                preferencesDataSource.setRommConfig(
                    baseUrl = resolvedUrl,
                    username = trimmedUser,
                    password = password,
                    apiToken = trimmedToken,
                    authMode = authMode
                )
            }
            pingResult
                .onSuccess {
                    _uiState.update { it.copy(rommStatus = "Connected — syncing library...") }
                    coordinator.postMessage("Connected to RomM server! Syncing library...")
                    syncRommLibrary()
                }
                .onFailure { err ->
                    val msg = err.message ?: "Could not reach RomM server."
                    developerLogRecorder?.recordError("RomM", msg, err)
                    _uiState.update { it.copy(rommStatus = msg) }
                    coordinator.postMessage(msg)
                }
        }
    }

    fun dismissRommDialog() {
        _uiState.update { it.copy(showRommDialog = false) }
    }

    fun syncRommLibrary() {
        if (_uiState.value.isSyncingRomm) return
        val prefs = _uiState.value.preferences
        if (prefs.rommBaseUrl.isBlank()) {
            _uiState.update { it.copy(showRommDialog = true) }
            return
        }
        _uiState.update { it.copy(isSyncingRomm = true, rommStatus = "Starting sync...") }
        viewModelScope.launch {
            rommClient.configure(
                baseUrl = prefs.rommBaseUrl,
                username = prefs.rommUsername,
                password = prefs.rommPassword,
                readOnlyApiToken = prefs.rommApiToken,
                authMode = prefs.rommAuthMode
            )
            rommClient.syncLibraryToRoom(
                consoleDao = consoleDao,
                gameDao = gameDao,
                onProgress = { msg -> _uiState.update { it.copy(rommStatus = msg) } }
            ).onSuccess { summary ->
                val text = "${summary.romsSynced} ROMs across ${summary.platformsSynced} platforms (${summary.coversCached} covers cached)"
                _uiState.update { it.copy(isSyncingRomm = false, rommStatus = text) }
                refreshArtworkCacheStats()
                coordinator.postMessage("RomM synced: ${summary.romsSynced} ROMs.")
            }.onFailure { err ->
                val msg = err.message ?: "RomM sync failed."
                developerLogRecorder?.recordError("RomM", msg, err)
                _uiState.update { it.copy(isSyncingRomm = false, rommStatus = msg) }
                coordinator.postMessage(msg)
            }
        }
    }

    fun saveRetroAchievementsConfig(username: String, apiKey: String) {
        val cleanUser = username.trim()
        val cleanKey = apiKey.trim()
        _uiState.update { it.copy(showRaDialog = false) }
        viewModelScope.launch {
            preferencesDataSource.setRetroAchievementsConfig(cleanUser, cleanKey)
            retroAchievementsClient.configure(cleanUser, cleanKey)
            if (cleanUser.isBlank() || cleanKey.isBlank()) {
                _uiState.update { it.copy(raStatus = "Not connected") }
                coordinator.postMessage("RetroAchievements account cleared.")
                return@launch
            }
            _uiState.update { it.copy(raStatus = "Syncing profile...") }
            retroAchievementsClient.fetchUserSummary()
                .onSuccess { summary ->
                    val rankText = summary.rank?.let { " • #$it" }.orEmpty()
                    _uiState.update { it.copy(raStatus = "${summary.username} • ${summary.totalPoints} pts$rankText") }
                    coordinator.postMessage("Signed in to RetroAchievements as ${summary.username}.")
                }
                .onFailure { err ->
                    val msg = err.message ?: "RetroAchievements sync failed."
                    developerLogRecorder?.recordError("RetroAchievements", msg, err)
                    _uiState.update { it.copy(raStatus = msg) }
                    coordinator.postMessage(msg)
                }
        }
    }

    fun dismissRaDialog() {
        _uiState.update { it.copy(showRaDialog = false) }
    }

    fun scrapeMissingArtwork() {
        startScrapeQueue(ScrapeQueueMode.MISSING_ONLY)
    }

    fun startScrapeQueue(mode: ScrapeQueueMode) {
        if (_uiState.value.scrapeQueueState.isRunning) return
        viewModelScope.launch {
            val games = gameDao.getAllOnce()
                .map { it.toModel() }
                .filter { com.kvn92.arcds.core.system.LibraryQueryEngine.isLocalGame(it) }
            if (games.isEmpty()) {
                coordinator.postMessage("Scan a local ROM folder first.")
                return@launch
            }
            artworkScraper.startBulkQueue(
                scope = viewModelScope,
                games = games,
                mode = mode,
                onGameUpdated = { gameId, res ->
                    val latest = gameDao.getById(gameId)?.toModel() ?: return@startBulkQueue
                    val merged = res.mergeOnto(latest, forceRefresh = (mode == ScrapeQueueMode.REFRESH_ALL))
                    gameDao.updateScrapedArtworkAndMetadata(
                        gameId = gameId,
                        boxArtUrl = merged.boxArtUrl,
                        heroArtUrl = merged.heroArtUrl,
                        clearLogoUrl = merged.clearLogoUrl,
                        screenshotUrl = merged.screenshotUrl,
                        description = merged.description,
                        releaseYear = merged.releaseYear,
                        developer = merged.developer,
                        publisher = merged.publisher,
                        genre = merged.genre,
                        players = merged.players,
                        rating = merged.rating,
                        videoPreviewUrl = merged.videoPreviewUrl,
                        metacriticScore = merged.metacriticScore
                    )
                }
            )
        }
    }

    fun cancelScrapeQueue() {
        artworkScraper.cancelBulkQueue()
        coordinator.postMessage("Cancelling artwork queue...")
    }

    fun dismissScraperQueueModal() {
        _uiState.update { it.copy(showScraperQueueModal = false) }
    }

    fun clearArtworkCache() {
        viewModelScope.launch {
            artworkScraper.clearOfflineCache()
            gridThumbnailCache?.clearAll()
            val games = gameDao.getAllOnce()
            games.forEach { game ->
                val clearedBox = if (ArtworkDiskCache.isLocalArtworkUri(game.boxArtUrl) &&
                    !ArtworkDiskCache.isCustomArtworkUri(game.boxArtUrl)
                ) null else game.boxArtUrl
                val clearedHero = if (ArtworkDiskCache.isLocalArtworkUri(game.heroArtUrl) &&
                    !ArtworkDiskCache.isCustomArtworkUri(game.heroArtUrl)
                ) null else game.heroArtUrl
                val clearedLogo = if (ArtworkDiskCache.isLocalArtworkUri(game.clearLogoUrl) &&
                    !ArtworkDiskCache.isCustomArtworkUri(game.clearLogoUrl)
                ) null else game.clearLogoUrl
                val clearedSnap = if (ArtworkDiskCache.isLocalArtworkUri(game.screenshotUrl) &&
                    !ArtworkDiskCache.isCustomArtworkUri(game.screenshotUrl)
                ) null else game.screenshotUrl
                if (clearedBox != game.boxArtUrl || clearedHero != game.heroArtUrl ||
                    clearedLogo != game.clearLogoUrl || clearedSnap != game.screenshotUrl
                ) {
                    gameDao.updateExtendedArtwork(game.id, clearedBox, clearedHero, clearedLogo, clearedSnap)
                }
            }
            refreshArtworkCacheStats()
            _uiState.update { it.copy(artworkStatus = "Cache cleared (custom kept)") }
            coordinator.postMessage("Offline artwork cache cleared (custom art kept).")
        }
    }

    fun setThemePack(themePack: ConsoleThemePack) {
        viewModelScope.launch { preferencesDataSource.setThemePack(themePack) }
        haptics.tick()
    }

    private fun cycleThemePack(forward: Boolean) {
        val values = ConsoleThemePack.entries
        val idx = values.indexOf(_uiState.value.preferences.themePack).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % values.size else (idx - 1 + values.size) % values.size
        setThemePack(values[next])
    }

    fun setAnimatedBackground(style: AnimatedBackgroundStyle) {
        viewModelScope.launch { preferencesDataSource.setAnimatedBackground(style) }
        haptics.tick()
        coordinator.postMessage("Animated background: ${style.displayName}.")
    }

    private fun cycleAnimatedBackground(forward: Boolean) {
        val values = AnimatedBackgroundStyle.entries
        val idx = values.indexOf(_uiState.value.preferences.animatedBackground).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % values.size else (idx - 1 + values.size) % values.size
        setAnimatedBackground(values[next])
    }

    fun setWallpaperPerformanceMode(mode: WallpaperPerformanceMode) {
        viewModelScope.launch { preferencesDataSource.setWallpaperPerformanceMode(mode) }
        haptics.tick()
        coordinator.postMessage("Video & Wallpaper Performance: ${mode.displayName}.")
    }

    private fun cycleWallpaperPerformanceMode(forward: Boolean) {
        val values = WallpaperPerformanceMode.entries
        val idx = values.indexOf(_uiState.value.preferences.wallpaperPerformanceMode).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % values.size else (idx - 1 + values.size) % values.size
        setWallpaperPerformanceMode(values[next])
    }

    fun setRefreshRateLockMode(mode: RefreshRateLockMode) {
        viewModelScope.launch { preferencesDataSource.setRefreshRateLockMode(mode) }
        haptics.tick()
        coordinator.postMessage("Dual-Screen Refresh Rate: ${mode.displayName}.")
    }

    private fun cycleRefreshRateLockMode(forward: Boolean) {
        val values = RefreshRateLockMode.entries
        val idx = values.indexOf(_uiState.value.preferences.refreshRateLockMode).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % values.size else (idx - 1 + values.size) % values.size
        setRefreshRateLockMode(values[next])
    }

    fun setOptimizationProfileMode(mode: OptimizationProfileMode) {
        viewModelScope.launch { preferencesDataSource.setOptimizationProfileMode(mode) }
        haptics.tick()
        coordinator.postMessage("Optimization profile: ${mode.displayName}.")
    }

    private fun cycleOptimizationProfileMode(forward: Boolean) {
        val values = OptimizationProfileMode.entries
        val idx = values.indexOf(_uiState.value.preferences.optimizationProfileMode).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % values.size else (idx - 1 + values.size) % values.size
        setOptimizationProfileMode(values[next])
    }

    fun toggleSeamlessAutoCloseOnSwitch() {
        val next = !_uiState.value.preferences.seamlessAutoCloseEmulatorsOnSwitch
        viewModelScope.launch { preferencesDataSource.setSeamlessAutoCloseEmulatorsOnSwitch(next) }
        haptics.confirm()
        coordinator.postMessage(
            if (next) "Seamless Auto-Close on Switch enabled (Screen 2 stays protected)."
            else "Seamless Auto-Close on Switch off."
        )
    }

    fun setConsoleLogoVariant(variant: ConsoleLogoVariant) {
        viewModelScope.launch { preferencesDataSource.setConsoleLogoVariant(variant) }
        haptics.tick()
        coordinator.postMessage("Console logos: ${variant.displayName}.")
    }

    private fun cycleConsoleLogoVariant(forward: Boolean) {
        val values = ConsoleLogoVariant.entries
        val idx = values.indexOf(_uiState.value.preferences.consoleLogoVariant).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % values.size else (idx - 1 + values.size) % values.size
        setConsoleLogoVariant(values[next])
    }

    fun setLayoutDensity(preset: LayoutDensityPreset) {
        viewModelScope.launch { preferencesDataSource.setLayoutDensity(preset) }
        haptics.tick()
    }

    private fun cycleLayoutDensity(forward: Boolean) {
        val values = LayoutDensityPreset.entries
        val idx = values.indexOf(_uiState.value.preferences.layoutDensity).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % values.size else (idx - 1 + values.size) % values.size
        setLayoutDensity(values[next])
    }

    fun cycleShortcutL3Action(forward: Boolean) {
        val next = _uiState.value.preferences.shortcutL3Action.cycle(if (forward) 1 else -1)
        viewModelScope.launch { preferencesDataSource.setShortcutL3Action(next) }
        haptics.tick()
        coordinator.postMessage("L3 Shortcut: ${next.label}")
    }

    fun cycleShortcutR3Action(forward: Boolean) {
        val next = _uiState.value.preferences.shortcutR3Action.cycle(if (forward) 1 else -1)
        viewModelScope.launch { preferencesDataSource.setShortcutR3Action(next) }
        haptics.tick()
        coordinator.postMessage("R3 Shortcut: ${next.label}")
    }

    fun openControllerShortcutsGuide() {
        haptics.confirm()
        _uiState.update { it.copy(showControllerShortcutsGuide = true) }
    }

    fun dismissControllerShortcutsGuide() {
        if (!_uiState.value.showControllerShortcutsGuide) return
        haptics.back()
        _uiState.update { it.copy(showControllerShortcutsGuide = false) }
    }

    fun dismissCreditsModal() {
        _uiState.update { it.copy(showCreditsModal = false) }
    }

    fun dismissDeveloperLogsModal() {
        if (!_uiState.value.showDeveloperLogsModal) return
        _uiState.update { it.copy(showDeveloperLogsModal = false) }
        haptics.back()
    }

    fun copyDeveloperLogEntry(entry: DeveloperLogEntry) {
        val text = DeveloperLogFormatter.formatSingleForClipboard(entry)
        val ok = systemBridge.copyToClipboard("ArcDS Issue", text)
        val msg = if (ok) "Copied ${entry.severity.label.lowercase()} log to clipboard." else "Clipboard unavailable."
        _uiState.update { it.copy(developerLogStatus = msg) }
        coordinator.postMessage(msg)
        if (ok) haptics.confirm() else haptics.boundaryThud()
    }

    fun copyLatestDeveloperLog() {
        val latest = _uiState.value.developerLogs.firstOrNull()
        if (latest == null) {
            val msg = "No crashes or errors recorded yet."
            _uiState.update { it.copy(developerLogStatus = msg) }
            coordinator.postMessage(msg)
            haptics.boundaryThud()
            return
        }
        copyDeveloperLogEntry(latest)
    }

    fun copyAllDeveloperLogs() {
        val entries = _uiState.value.developerLogs
        if (entries.isEmpty()) {
            val msg = "No crashes or errors recorded yet."
            _uiState.update { it.copy(developerLogStatus = msg) }
            coordinator.postMessage(msg)
            haptics.boundaryThud()
            return
        }
        val text = DeveloperLogFormatter.formatAllForClipboard(
            entries = entries,
            logPathDisplay = _uiState.value.developerLogFolderDisplay
        )
        val ok = systemBridge.copyToClipboard("ArcDS Logs", text)
        val msg = if (ok) "Copied ${entries.size} log(s) to clipboard." else "Clipboard unavailable."
        _uiState.update { it.copy(developerLogStatus = msg) }
        coordinator.postMessage(msg)
        if (ok) haptics.confirm() else haptics.boundaryThud()
    }

    fun copyPerformanceReport() {
        val text = DeveloperLogFormatter.formatPerformanceReport(
            snapshot = _uiState.value.performanceSnapshot,
            logPathDisplay = _uiState.value.developerLogFolderDisplay
        )
        val ok = systemBridge.copyToClipboard("ArcDS Performance", text)
        val msg = if (ok) "Copied performance report to clipboard." else "Clipboard unavailable."
        _uiState.update { it.copy(developerLogStatus = msg) }
        coordinator.postMessage(msg)
        if (ok) haptics.confirm() else haptics.boundaryThud()
    }

    fun exportDeveloperLogs() {
        val issueRecorder = developerLogRecorder
        val perfRecorder = performanceTelemetryRecorder
        if (issueRecorder == null && perfRecorder == null) {
            coordinator.postMessage("Log recorder is unavailable.")
            return
        }
        viewModelScope.launch {
            val issueResult = issueRecorder?.exportToPublicFolder()
            val perfResult = perfRecorder?.exportPerformanceReportToFolder()
            val savedPath = issueResult?.getOrNull() ?: perfResult?.getOrNull()
            val err = issueResult?.exceptionOrNull() ?: perfResult?.exceptionOrNull()
            if (savedPath != null && err == null) {
                val msg = "Saved logs to ${_uiState.value.developerLogFolderDisplay}."
                _uiState.update { it.copy(developerLogStatus = msg) }
                coordinator.postMessage(msg)
                haptics.confirm()
            } else {
                val msg = err?.message ?: "Could not write log files."
                _uiState.update { it.copy(developerLogStatus = msg) }
                coordinator.postMessage(msg)
                haptics.boundaryThud()
            }
        }
    }

    fun clearDeveloperLogs() {
        viewModelScope.launch {
            developerLogRecorder?.clearAll()
            performanceTelemetryRecorder?.resetSessionStats()
            val msg = "Cleared recorded logs and session peaks."
            _uiState.update { it.copy(developerLogStatus = msg) }
            coordinator.postMessage(msg)
            haptics.confirm()
        }
    }

    fun toggleDeveloperSpikeProfiler() {
        val next = !_uiState.value.preferences.developerSpikeProfilerEnabled
        viewModelScope.launch { preferencesDataSource.setDeveloperSpikeProfilerEnabled(next) }
        coordinator.postMessage(if (next) "Spike & Leak Profiler ON (auto-pauses in games)." else "Spike & Leak Profiler OFF.")
    }

    fun toggleDeveloperTraceInput() {
        val next = !_uiState.value.preferences.developerTraceInputEnabled
        viewModelScope.launch { preferencesDataSource.setDeveloperTraceInputEnabled(next) }
        coordinator.postMessage(if (next) "Gamepad & Focus Trace ON." else "Gamepad & Focus Trace OFF.")
    }

    fun toggleDeveloperTraceLaunch() {
        val next = !_uiState.value.preferences.developerTraceLaunchEnabled
        viewModelScope.launch { preferencesDataSource.setDeveloperTraceLaunchEnabled(next) }
        coordinator.postMessage(if (next) "Launch Intent Inspector ON." else "Launch Intent Inspector OFF.")
    }

    fun toggleDeveloperTraceNetworkMedia() {
        val next = !_uiState.value.preferences.developerTraceNetworkMediaEnabled
        viewModelScope.launch { preferencesDataSource.setDeveloperTraceNetworkMediaEnabled(next) }
        coordinator.postMessage(if (next) "RomM, Scraper & Artwork Timing ON." else "RomM, Scraper & Artwork Timing OFF.")
    }

    fun toggleDeveloperTraceDualScreen() {
        val next = !_uiState.value.preferences.developerTraceDualScreenEnabled
        viewModelScope.launch { preferencesDataSource.setDeveloperTraceDualScreenEnabled(next) }
        coordinator.postMessage(if (next) "Dual-Screen & Companion Logger ON." else "Dual-Screen & Companion Logger OFF.")
    }

    fun toggleDeveloperTraceVideo() {
        val next = !_uiState.value.preferences.developerTraceVideoEnabled
        viewModelScope.launch { preferencesDataSource.setDeveloperTraceVideoEnabled(next) }
        coordinator.postMessage(if (next) "Video Preview Playback Tracer ON." else "Video Preview Playback Tracer OFF.")
    }

    fun toggleDeveloperOverlayHud() {
        val next = !_uiState.value.preferences.developerOverlayHudEnabled
        viewModelScope.launch { preferencesDataSource.setDeveloperOverlayHudEnabled(next) }
        coordinator.postMessage(if (next) "Live Telemetry HUD Pill ON." else "Live Telemetry HUD Pill OFF.")
    }

    fun toggleDeveloperOverlayInputFocus() {
        val next = !_uiState.value.preferences.developerOverlayInputFocusEnabled
        viewModelScope.launch { preferencesDataSource.setDeveloperOverlayInputFocusEnabled(next) }
        coordinator.postMessage(if (next) "Input & Focus Overlay ON." else "Input & Focus Overlay OFF.")
    }

    fun toggleDeveloperOverlayArtworkInfo() {
        val next = !_uiState.value.preferences.developerOverlayArtworkInfoEnabled
        viewModelScope.launch { preferencesDataSource.setDeveloperOverlayArtworkInfoEnabled(next) }
        coordinator.postMessage(if (next) "Artwork Cache & Size Tags ON." else "Artwork Cache & Size Tags OFF.")
    }

    fun toggleDeveloperOverlayDisplayFocus() {
        val next = !_uiState.value.preferences.developerOverlayDisplayFocusEnabled
        viewModelScope.launch { preferencesDataSource.setDeveloperOverlayDisplayFocusEnabled(next) }
        coordinator.postMessage(if (next) "Dual-Screen Display & Focus Pill ON." else "Dual-Screen Display & Focus Pill OFF.")
    }

    fun exportFullDiagnosticBundle() {
        viewModelScope.launch {
            val result = onExportFullDiagnosticBundle()
            val path = result.getOrNull()
            if (path != null) {
                val msg = "Diagnostic bundle saved to $path."
                _uiState.update { it.copy(developerLogStatus = msg) }
                coordinator.postMessage(msg)
                haptics.confirm()
            } else {
                val msg = result.exceptionOrNull()?.message ?: "Could not export diagnostic bundle."
                _uiState.update { it.copy(developerLogStatus = msg) }
                coordinator.postMessage(msg)
                haptics.boundaryThud()
            }
        }
    }

    fun forceGcAndLeakCheck() {
        viewModelScope.launch {
            val msg = onForceGcAndLeakCheck()
            _uiState.update { it.copy(developerLogStatus = msg) }
            coordinator.postMessage(msg)
            haptics.confirm()
        }
    }

    fun simulateLowMemoryTrim() {
        viewModelScope.launch {
            val msg = onSimulateLowMemoryTrim()
            _uiState.update { it.copy(developerLogStatus = msg) }
            coordinator.postMessage(msg)
            haptics.confirm()
        }
    }

    fun clearCoilRamCacheAndDumpStats() {
        viewModelScope.launch {
            val msg = onClearCoilRamCacheAndDumpStats()
            _uiState.update { it.copy(developerLogStatus = msg) }
            coordinator.postMessage(msg)
            haptics.confirm()
        }
    }

    fun startFullAppStressTest() {
        haptics.confirm()
        coordinator.postMessage("Starting 2-Minute Full-App Stress Test (Hold B to abort)...")
        onStartFullAppStressTest()
    }

    fun openDeveloperDiagnosticsModal() {
        selectCategory(SettingsCategory.DEVELOPER, focusContent = true)
        _uiState.update {
            it.copy(
                focusedIndex = SettingsRow.DEVELOPER_VIEW_LOGS.ordinal,
                showDeveloperLogsModal = true,
                developerLogStatus = ""
            )
        }
        publishCurrentFocus()
    }

    fun setUiSoundPack(pack: UiSoundPack) {
        viewModelScope.launch {
            preferencesDataSource.setUiSoundPack(pack)
            if (pack != UiSoundPack.MUTED) {
                preferencesDataSource.setUiSfxEnabled(true)
            }
        }
        haptics.tick()
    }

    fun toggleMenuSoundsQuick() {
        val prefs = _uiState.value.preferences
        val currentlyEnabled = prefs.uiSfxEnabled && prefs.uiSoundPack != UiSoundPack.MUTED
        val nextEnabled = !currentlyEnabled
        viewModelScope.launch {
            preferencesDataSource.setUiSfxEnabled(nextEnabled)
            if (nextEnabled && prefs.uiSoundPack == UiSoundPack.MUTED) {
                preferencesDataSource.setUiSoundPack(UiSoundPack.OBSIDIAN_TACTILE)
            }
        }
        haptics.tick()
    }

    private fun cycleUiSoundPack(forward: Boolean) {
        val values = UiSoundPack.entries
        val idx = values.indexOf(_uiState.value.preferences.uiSoundPack).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % values.size else (idx - 1 + values.size) % values.size
        setUiSoundPack(values[next])
    }

    fun setUiSfxVolume(volume: Float) {
        val clamped = ((volume.coerceIn(0f, 1f) * 20f).toInt() / 20f)
        viewModelScope.launch { preferencesDataSource.setUiSfxVolume(clamped) }
    }

    fun toggleAmbientBgm() {
        val next = !_uiState.value.preferences.ambientBgmEnabled
        viewModelScope.launch { preferencesDataSource.setAmbientBgmEnabled(next) }
        coordinator.postMessage(if (next) "Ambient BGM enabled." else "Ambient BGM muted.")
    }

    fun setAmbientBgmVolume(volume: Float) {
        val clamped = ((volume.coerceIn(0f, 1f) * 20f).toInt() / 20f)
        viewModelScope.launch { preferencesDataSource.setAmbientBgmVolume(clamped) }
    }

    fun cycleEmulatorForConsole(consoleId: String, forward: Boolean = true) {
        val row = _uiState.value.consoleEmulatorRows.firstOrNull { it.consoleId == consoleId } ?: return
        val nextOption = EmulatorCyclingPolicy.nextOption(
            options = row.availableOptions,
            currentId = row.selectedProfileId,
            forward = forward,
            idSelector = { it.profileId },
            installedSelector = { it.isInstalled }
        )
        if (nextOption == null || nextOption.profileId == row.selectedProfileId) {
            haptics.boundaryThud()
            return
        }
        haptics.tick()
        viewModelScope.launch {
            emulatorProfileDao.setDefaultForConsole(consoleId, nextOption.profileId)
        }
    }

    fun dismissEmulatorDialog() {
        _uiState.update {
            it.copy(
                showEmulatorDialog = false,
                appPickerConsoleId = null,
                emulatorPaneFocus = EmulatorProfilesPaneFocus.CONSOLES,
                emulatorExpandedBrand = null,
                emulatorRailFocusedIndex = 0,
                emulatorCardSubActionIndex = 0,
                emulatorHeaderFocusedIndex = 0,
                emulatorHeaderReturnPane = EmulatorProfilesPaneFocus.CONSOLES
            )
        }
    }

    fun openAppPickerForConsole(consoleId: String) {
        haptics.confirm()
        _uiState.update { it.copy(appPickerConsoleId = consoleId.lowercase()) }
        viewModelScope.launch {
            val installed = systemBridge.loadInstalledApps()
            _uiState.update { it.copy(installedAppsForPicker = installed) }
        }
    }

    fun dismissAppPicker() {
        haptics.back()
        _uiState.update { it.copy(appPickerConsoleId = null) }
    }

    fun assignInstalledAppAsEmulator(consoleId: String, app: InstalledAppInfo) {
        val cleanConsole = consoleId.lowercase().trim()
        val consoleLabel = _uiState.value.consoleEmulatorRows
            .firstOrNull { it.consoleId == cleanConsole }?.shortName ?: cleanConsole.uppercase()
        haptics.confirm()
        _uiState.update { it.copy(appPickerConsoleId = null) }
        viewModelScope.launch {
            val existing = emulatorProfileDao.getByConsole(cleanConsole)
            val appPkg = app.shortcut.packageName
            val appLabel = app.shortcut.label.ifBlank { appPkg }
            val appActivity = app.shortcut.activityName.takeIf { it.isNotBlank() }
            val knownOverride = EmulatorPresetCatalog.inferKnownPackageOverrides(appPkg)
            val resolvedActivity = knownOverride?.emulationActivity ?: appActivity
            val existingMatch = existing.firstOrNull {
                it.packageName.equals(appPkg, ignoreCase = true)
            }
            val targetId = if (existingMatch != null) {
                if (knownOverride != null) {
                    val existingMeta = EmulatorLaunchMeta.fromJson(existingMatch.extraArgsJson)
                    if (existingMeta.strategy == EmulatorLaunchMeta.STRATEGY_CUSTOM ||
                        existingMeta.strategy == EmulatorLaunchMeta.STRATEGY_GENERIC_VIEW ||
                        existingMatch.activityName != knownOverride.emulationActivity
                    ) {
                        emulatorProfileDao.upsert(
                            existingMatch.copy(
                                activityName = knownOverride.emulationActivity,
                                extraArgsJson = EmulatorLaunchMeta(strategy = knownOverride.strategy).toJson()
                            )
                        )
                    }
                }
                existingMatch.id
            } else {
                val newId = "custom_${cleanConsole}_${UUID.randomUUID().toString().take(6)}"
                val strategy = knownOverride?.strategy ?: EmulatorLaunchMeta.STRATEGY_CUSTOM
                val extraJson = EmulatorLaunchMeta(strategy = strategy).toJson()
                emulatorProfileDao.upsert(
                    EmulatorProfileEntity(
                        id = newId,
                        consoleId = cleanConsole,
                        displayName = appLabel,
                        packageName = appPkg,
                        activityName = resolvedActivity,
                        launchAction = "android.intent.action.VIEW",
                        extraArgsJson = extraJson,
                        isDefault = false,
                        isCustom = true
                    )
                )
                newId
            }
            emulatorProfileDao.setDefaultForConsole(cleanConsole, targetId)
            emulatorLauncher.invalidateInstalledPackageCache()
            coordinator.postMessage("$consoleLabel set to $appLabel.")
        }
    }

    fun removeCustomEmulatorForConsole(consoleId: String, profileId: String) {
        val cleanConsole = consoleId.lowercase().trim()
        haptics.confirm()
        viewModelScope.launch {
            val existing = emulatorProfileDao.getByConsole(cleanConsole)
            val target = existing.firstOrNull { it.id == profileId } ?: return@launch
            val wasDefault = target.isDefault
            emulatorProfileDao.deleteById(profileId)
            if (wasDefault) {
                val remaining = existing.filter { it.id != profileId }
                val mode = _uiState.value.preferences.emulatorOptimizationMode
                val obtainiumByPkg = ObtainiumPackParser
                    .parsePackJson(_uiState.value.preferences.obtainiumPackSnapshotJson)
                    .associateBy { it.packageId.lowercase() }
                val installedSet = emulatorLauncher.getInstalledPackages(
                    buildSet {
                        addAll(EmulatorPresetCatalog.RETROARCH_PACKAGES)
                        remaining.forEach { add(it.packageName) }
                    }
                )
                val fallback = remaining
                    .map { it.toModel() }
                    .sortedWith(
                        compareByDescending<EmulatorProfile> {
                            EmulatorPresetCatalog.isProfileInstalled(it, installedSet)
                        }.thenBy {
                            EmulatorPresetCatalog.rankForMode(it, mode, obtainiumByPkg)
                        }
                    )
                    .firstOrNull()
                if (fallback != null) {
                    emulatorProfileDao.setDefaultForConsole(cleanConsole, fallback.id)
                }
            }
            coordinator.postMessage("Removed ${target.displayName}.")
        }
    }

    fun optimizeEmulatorsForMode(mode: EmulatorOptimizationMode) {
        haptics.confirm()
        viewModelScope.launch {
            preferencesDataSource.setEmulatorOptimizationMode(mode)
            val obtainiumEntries = ObtainiumPackParser
                .parsePackJson(_uiState.value.preferences.obtainiumPackSnapshotJson)
            val obtainiumByPkg = obtainiumEntries.associateBy { it.packageId.lowercase() }
            emulatorLauncher.invalidateInstalledPackageCache()
            val allPkgs = buildSet {
                addAll(EmulatorPresetCatalog.allPackageNames())
                obtainiumEntries.forEach { add(it.packageId) }
            }
            val installedSet = emulatorLauncher.getInstalledPackages(allPkgs)
            val updatedCount = withContext(Dispatchers.IO) {
                EmulatorPresetCatalog.optimizeConsolesForMode(
                    mode = mode,
                    installedPackages = installedSet,
                    emulatorProfileDao = emulatorProfileDao,
                    obtainiumEntriesByPackage = obtainiumByPkg
                )
            }
            val message = when {
                updatedCount > 0 -> "Optimized $updatedCount console${if (updatedCount == 1) "" else "s"} for ${mode.label}."
                else -> "All consoles already optimized for ${mode.label}."
            }
            coordinator.postMessage(message)
        }
    }

    fun refreshObtainiumEmulationPack() {
        val syncService = obtainiumPackSyncService ?: return
        if (_uiState.value.isRefreshingObtainiumPack) return
        haptics.tick()
        _uiState.update { it.copy(isRefreshingObtainiumPack = true) }
        viewModelScope.launch {
            syncService.fetchLatestPack()
                .onSuccess { result ->
                    val now = System.currentTimeMillis()
                    preferencesDataSource.saveObtainiumPackSnapshot(
                        rawJson = result.rawSnapshotJson,
                        releaseTag = result.releaseTag,
                        syncedAtMs = now
                    )
                    emulatorLauncher.invalidateInstalledPackageCache()
                    val allPkgs = buildSet {
                        addAll(EmulatorPresetCatalog.allPackageNames())
                        result.entries.forEach { add(it.packageId) }
                    }
                    val installedSet = emulatorLauncher.getInstalledPackages(allPkgs)
                    withContext(Dispatchers.IO) {
                        EmulatorPresetCatalog.syncProfilesToDatabase(
                            installedPackages = installedSet,
                            emulatorProfileDao = emulatorProfileDao,
                            optimizationMode = _uiState.value.preferences.emulatorOptimizationMode,
                            obtainiumEntries = result.entries
                        )
                    }
                    _uiState.update { it.copy(isRefreshingObtainiumPack = false) }
                    coordinator.postMessage("Obtainium Pack synced (${result.releaseTag} • ${result.entries.size} apps).")
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isRefreshingObtainiumPack = false) }
                    coordinator.postMessage(err.message ?: "Could not refresh Obtainium Emulation Pack.")
                }
        }
    }

    fun openGetEmulatorLink(option: EmulatorOptionUi) {
        val targetUri = ObtainiumPackParser.buildGetTargetUri(
            downloadUrl = option.downloadUrl,
            packageId = option.packageName,
            displayName = option.displayName,
            obtainiumAppJson = option.obtainiumAppJson,
            isObtainiumInstalled = _uiState.value.isObtainiumInstalled
        ) ?: ObtainiumPackParser.REPO_WEB_URL
        haptics.confirm()
        val opened = systemBridge.openExternalUrl(
            primaryUrl = targetUri,
            fallbackUrl = option.downloadUrl ?: ObtainiumPackParser.REPO_WEB_URL
        )
        if (!opened) {
            coordinator.postMessage("Could not open download page for ${option.displayName}.")
        }
    }

    fun openGetRetroArchLink() {
        val targetUri = ObtainiumPackParser.buildGetTargetUri(
            downloadUrl = ObtainiumPackParser.RETROARCH_DOWNLOAD_URL,
            packageId = EmulatorPresetCatalog.PKG_RA64,
            displayName = "RetroArch (64-bit)",
            obtainiumAppJson = null,
            isObtainiumInstalled = _uiState.value.isObtainiumInstalled
        ) ?: ObtainiumPackParser.RETROARCH_DOWNLOAD_URL
        haptics.confirm()
        val opened = systemBridge.openExternalUrl(
            primaryUrl = targetUri,
            fallbackUrl = ObtainiumPackParser.RETROARCH_DOWNLOAD_URL
        )
        if (!opened) {
            coordinator.postMessage("Could not open RetroArch download page.")
        }
    }

    fun openCustomEmulatorDialog() {
        val consoleId = _uiState.value.consoleEmulatorRows
            .getOrNull(_uiState.value.emulatorDialogFocusedIndex)?.consoleId
            ?: _uiState.value.consoleEmulatorRows.firstOrNull()?.consoleId
        if (consoleId != null) {
            openAppPickerForConsole(consoleId)
        }
    }

    fun dismissCustomEmulatorDialog() {
        _uiState.update { it.copy(showCustomEmulatorDialog = false, appPickerConsoleId = null) }
    }

    fun saveCustomEmulator(
        consoleId: String,
        displayName: String,
        packageName: String,
        activityName: String,
        launchAction: String,
        uriExtraKey: String,
        setAsDefault: Boolean
    ) {
        val cleanName = displayName.trim()
        val cleanPkg = packageName.trim()
        if (cleanName.isEmpty() || cleanPkg.isEmpty()) {
            coordinator.postMessage("Enter both an emulator name and package name.")
            return
        }
        val cleanConsole = consoleId.lowercase().trim()
        val cleanAction = launchAction.trim().ifEmpty { "android.intent.action.VIEW" }
        val extraJson = EmulatorLaunchMeta(
            strategy = EmulatorLaunchMeta.STRATEGY_CUSTOM,
            customUriExtraKey = uriExtraKey.trim().takeIf { it.isNotEmpty() }
        ).toJson()
        val id = "custom_${cleanConsole}_${UUID.randomUUID().toString().take(6)}"

        _uiState.update { it.copy(showCustomEmulatorDialog = false) }
        viewModelScope.launch {
            emulatorProfileDao.upsert(
                EmulatorProfileEntity(
                    id = id,
                    consoleId = cleanConsole,
                    displayName = cleanName,
                    packageName = cleanPkg,
                    activityName = activityName.trim().takeIf { it.isNotEmpty() },
                    launchAction = cleanAction,
                    extraArgsJson = extraJson,
                    isDefault = false,
                    isCustom = true
                )
            )
            if (setAsDefault) {
                emulatorProfileDao.setDefaultForConsole(cleanConsole, id)
            }
            coordinator.postMessage("Saved custom emulator '$cleanName'.")
        }
    }

    fun deleteCustomEmulator(profileId: String) {
        val row = _uiState.value.consoleEmulatorRows.firstOrNull { assignment ->
            assignment.availableOptions.any { it.profileId == profileId }
        }
        if (row != null) {
            removeCustomEmulatorForConsole(row.consoleId, profileId)
        } else {
            viewModelScope.launch {
                emulatorProfileDao.deleteById(profileId)
                coordinator.postMessage("Removed custom emulator.")
            }
        }
    }

    fun saveSteamGridDbApiKey(apiKey: String) {
        viewModelScope.launch {
            preferencesDataSource.setSteamGridDbApiKey(apiKey)
        }
        _uiState.update { it.copy(showSteamGridKeyDialog = false) }
        coordinator.postMessage(
            if (apiKey.isBlank()) "SteamGridDB API key cleared." else "SteamGridDB API key saved."
        )
    }

    fun dismissSteamGridKeyDialog() {
        _uiState.update { it.copy(showSteamGridKeyDialog = false) }
    }

    private var updateActionInFlight: Boolean = false

    fun handleCheckOrInstallUpdate() {
        if (updateActionInFlight) return
        val current = _uiState.value.updateState
        if (current is UpdateFlowState.Downloading ||
            current is UpdateFlowState.Verifying ||
            current is UpdateFlowState.Checking
        ) {
            return
        }
        updateActionInFlight = true
        viewModelScope.launch {
            try {
                when (current) {
                    is UpdateFlowState.UpdateAvailable -> {
                        appUpdater.downloadUpdateApk(current.info.apkDownloadUrl)
                            .onSuccess { localPath ->
                                triggerInstallWithFeedback(localPath, current.info.versionName)
                            }
                            .onFailure { err ->
                                coordinator.postMessage(err.message ?: "Could not download the update APK.")
                            }
                    }
                    is UpdateFlowState.ReadyToInstall -> {
                        triggerInstallWithFeedback(current.localApkPath, current.versionName)
                    }
                    is UpdateFlowState.NeedsInstallPermission -> {
                        if (appUpdater.canRequestPackageInstalls()) {
                            triggerInstallWithFeedback(current.localApkPath, current.versionName)
                        } else {
                            _effects.tryEmit(SettingsUiEffect.OpenUnknownSourcesSettings)
                            coordinator.postMessage("Enable 'Install unknown apps', then tap Install again.")
                        }
                    }
                    is UpdateFlowState.Downloading,
                    is UpdateFlowState.Verifying,
                    is UpdateFlowState.Checking -> Unit
                    else -> {
                        appUpdater.checkForUpdate(BuildConfig.VERSION_CODE)
                            .onSuccess { release ->
                                if (release == null) {
                                    coordinator.postMessage("You're up to date (v${BuildConfig.VERSION_NAME}).")
                                } else {
                                    coordinator.postMessage("Update v${release.versionName} ready. Press A again to download.")
                                }
                            }
                            .onFailure { err ->
                                coordinator.postMessage(err.message ?: "Could not check for updates.")
                            }
                    }
                }
            } finally {
                updateActionInFlight = false
            }
        }
    }

    private suspend fun triggerInstallWithFeedback(localPath: String, versionName: String) {
        appUpdater.triggerInstall(localPath)
            .onSuccess {
                coordinator.postMessage("Opening Android installer for v$versionName...")
            }
            .onFailure { err ->
                if (appUpdater.flowState.value is UpdateFlowState.NeedsInstallPermission) {
                    _effects.tryEmit(SettingsUiEffect.OpenUnknownSourcesSettings)
                    coordinator.postMessage("Enable 'Install unknown apps', then tap Install again.")
                } else {
                    coordinator.postMessage(err.message ?: "Could not start the Android installer.")
                }
            }
    }

    fun openWhatsNew() {
        val markdown = changelogProvider()
        val digest = ChangelogParser.buildSummaryDigest(
            markdown = markdown,
            currentVersionName = BuildConfig.VERSION_NAME,
            isPostUpdate = false
        )
        if (digest != null) {
            coordinator.showWhatsNew(digest, initialTab = WhatsNewTab.SUMMARY)
        } else {
            coordinator.postMessage("No changelog notes found for v${BuildConfig.VERSION_NAME}.")
        }
    }

    fun dismissOverlayPrompt() {
        viewModelScope.launch {
            preferencesDataSource.setOverlayPromptDismissed(true)
        }
    }

    fun refreshArtworkCacheStats() {
        viewModelScope.launch {
            val stats = artworkScraper.cacheStats()
            _uiState.update { it.copy(artworkCacheLabel = stats.formatLabel()) }
        }
    }

    private data class EmulatorRowsSnapshot(
        val assignments: List<ConsoleEmulatorAssignment>,
        val customEmulators: List<EmulatorProfile>,
        val allProfiles: List<EmulatorProfile>,
        val detectedRetroArch: DetectedRetroArchBuild?,
        val isObtainiumInstalled: Boolean,
        val packLabel: String
    )

    private fun buildEmulatorAssignments(
        profiles: List<EmulatorProfileEntity>,
        installedPackages: Set<String>,
        optimizationMode: EmulatorOptimizationMode,
        obtainiumByPkg: Map<String, ObtainiumPackEntry>
    ): List<ConsoleEmulatorAssignment> {
        val byConsole = profiles.groupBy { it.consoleId }
        return consoleCatalog.allSpecs().mapNotNull { spec ->
            val consoleProfiles = byConsole[spec.info.id].orEmpty()
            if (consoleProfiles.isEmpty()) return@mapNotNull null

            val mapped = consoleProfiles.map { entity ->
                val model = entity.toModel()
                val launchMeta = EmulatorLaunchMeta.fromJson(entity.extraArgsJson)
                val catalogMeta = EmulatorPresetCatalog.metadataForProfile(model, obtainiumByPkg)
                val isRaCore = EmulatorPresetCatalog.isRetroArchProfile(model)
                val installed = EmulatorPresetCatalog.isProfileInstalled(model, installedPackages)
                val rank = EmulatorPresetCatalog.rankForMode(model, optimizationMode, obtainiumByPkg)
                rank to EmulatorOptionUi(
                    profileId = entity.id,
                    displayName = entity.displayName,
                    packageName = entity.packageName,
                    isInstalled = installed,
                    isCustom = entity.isCustom,
                    coreName = launchMeta.retroArchCore,
                    strategy = launchMeta.strategy,
                    isRetroArchCore = isRaCore,
                    supportsRetroAchievements = catalogMeta.supportsRetroAchievements,
                    isRaBestForConsole = catalogMeta.isRaBestForConsole,
                    raNote = catalogMeta.raNote,
                    downloadUrl = catalogMeta.downloadUrl,
                    obtainiumAppJson = catalogMeta.obtainiumAppJson,
                    isFromObtainiumRefresh = catalogMeta.isFromObtainiumRefresh,
                    preferredScreen = PreferredAppScreen.fromStored(entity.preferredLaunchScreen)
                )
            }

            // Two clear sections: standalone Emulators first (installed first, then mode rank),
            // followed by deduplicated RetroArch Cores (installed first, then mode rank).
            val standaloneSorted = mapped
                .filter { !it.second.isRetroArchCore }
                .sortedWith(
                    compareByDescending<Pair<Int, EmulatorOptionUi>> { it.second.isInstalled }
                        .thenByDescending { it.second.isCustom }
                        .thenBy { it.first }
                        .thenBy { it.second.displayName.lowercase() }
                )
                .map { it.second }

            val coresSorted = mapped
                .filter { it.second.isRetroArchCore }
                .sortedWith(
                    compareByDescending<Pair<Int, EmulatorOptionUi>> { it.second.isInstalled }
                        .thenBy { it.first }
                        .thenBy { it.second.displayName.lowercase() }
                )
                .map { it.second }

            val orderedOptions = standaloneSorted + coresSorted
            val selectedEntity = consoleProfiles.firstOrNull { it.isDefault } ?: consoleProfiles.first()
            val selectedOpt = orderedOptions.firstOrNull { it.profileId == selectedEntity.id } ?: orderedOptions.first()
            val activeLabel = if (selectedOpt.isRetroArchCore) {
                "${selectedOpt.displayName} (RetroArch)"
            } else {
                selectedOpt.displayName
            }
            ConsoleEmulatorAssignment(
                consoleId = spec.info.id,
                consoleName = spec.info.name,
                shortName = spec.info.shortName,
                selectedProfileId = selectedOpt.profileId,
                selectedEmulatorName = activeLabel,
                isInstalled = selectedOpt.isInstalled,
                availableOptions = orderedOptions,
                manufacturer = spec.info.manufacturer
            )
        }
    }

    private fun cycleScreenMode(forward: Boolean) {
        val modes = ScreenModePreference.entries
        val currentIdx = modes.indexOf(_uiState.value.preferences.screenModePreference).coerceAtLeast(0)
        val nextIdx = if (forward) (currentIdx + 1) % modes.size else (currentIdx - 1 + modes.size) % modes.size
        setScreenMode(modes[nextIdx])
    }

    private fun publishCurrentFocus() {
        val state = _uiState.value
        val row = SettingsRow.entries.getOrNull(state.focusedIndex) ?: SettingsRow.SCREEN_MODE
        val description = when (row) {
            SettingsRow.SCREEN_MODE -> state.preferences.screenModePreference.subtitle
            SettingsRow.REFRESH_RATE_LOCK -> "${state.preferences.refreshRateLockMode.displayName} — ${state.preferences.refreshRateLockMode.description}."
            SettingsRow.APP_LAUNCH_SCREEN -> state.preferences.defaultAppLaunchScreen.subtitle
            SettingsRow.EMULATOR_LAUNCH_SCREEN -> "Default screen for games and emulators when set to Auto (${state.preferences.defaultEmulatorLaunchScreen.label})."
            SettingsRow.SCREEN_LAUNCH_ROUTING -> "Choose Top or Bottom screen per Android app, emulator, or RetroArch core."
            SettingsRow.COMPANION_GAME_DIM -> state.preferences.companionGameDimMode.subtitle
            SettingsRow.ROM_FOLDER -> when {
                !state.preferences.romRootFolderUri.isNullOrBlank() ->
                    "Custom: ${StorageUriUtils.shortTreeLabel(state.preferences.romRootFolderUri)}. Press X to reset to ${state.storageState.defaultRomsDisplayPath}."
                state.storageState.hasAllFilesAccess ->
                    "Using default ${state.storageState.defaultRomsDisplayPath}. Select to override with a custom folder."
                else ->
                    "Grant storage access in Permissions & Readiness for ${state.storageState.defaultRomsDisplayPath}, or pick a custom folder."
            }
            SettingsRow.SECONDARY_ROM_FOLDER -> if (!state.preferences.secondaryRomFolderUri.isNullOrBlank()) {
                "Connected: ${StorageUriUtils.shortTreeLabel(state.preferences.secondaryRomFolderUri)}. Games merge with Internal (Internal wins duplicates). Unplugging keeps play time, favorites & notes. Press X to disconnect."
            } else {
                "Optional SD card or extra ROM folder combined into your library alongside Internal storage."
            }
            SettingsRow.ROM_DOWNLOAD_TARGET -> if (!state.preferences.secondaryRomFolderUri.isNullOrBlank()) {
                "New RomM downloads save to ${state.preferences.romDownloadTarget.label}. Press A or Left/Right to switch."
            } else {
                "Saving new downloads to Internal (/ArcDS/ROMs). Add an SD Card / extra ROM folder above to switch."
            }
            SettingsRow.SCAN_ROMS -> state.romScanSummary.ifBlank { "Scan your active ROM folder into the launcher library." }
            SettingsRow.ARTWORK_FOLDER -> when {
                !state.preferences.artworkFolderUri.isNullOrBlank() ->
                    "Custom: ${StorageUriUtils.shortTreeLabel(state.preferences.artworkFolderUri)}. Press X to reset to ${state.storageState.defaultGameArtDisplayPath}."
                state.storageState.hasAllFilesAccess ->
                    "Using default ES-DE ${state.storageState.defaultGameArtDisplayPath} (.nomedia enabled). Select to override."
                else ->
                    "Using app-private cache until storage access is granted or a custom folder is chosen."
            }
            SettingsRow.EMULATOR_PROFILES -> "Choose which installed emulator launches each console platform."
            SettingsRow.ROMM_SERVER -> state.preferences.rommBaseUrl.ifBlank { "Enter your RomM IP (e.g. 192.168.1.50:8080) or URL and sign in." }
            SettingsRow.RETRO_ACHIEVEMENTS -> state.raStatus.ifBlank { "Sign in with your RetroAchievements username and Web API key." }
            SettingsRow.SCRAPE_ARTWORK -> "Open the cancellable bulk artwork queue (Libretro Thumbnails & SteamGridDB) for box art, hero banners, clear logos, and screenshots."
            SettingsRow.STEAMGRIDDB_KEY -> if (state.preferences.steamGridDbApiKey.isNotBlank()) {
                "Optional API key configured for SteamGridDB hero banners, grids, and clear logos."
            } else {
                "Optional: add a SteamGridDB API key for additional hero banners and clear logos."
            }
            SettingsRow.CLEAR_ARTWORK_CACHE -> "Remove downloaded image cache (${state.artworkCacheLabel}); keeps videos, manuals, and custom art."
            SettingsRow.THEME_PACK -> "${state.preferences.themePack.displayName} — ${state.preferences.themePack.tagline}."
            SettingsRow.ANIMATED_BACKGROUND -> "${state.preferences.animatedBackground.displayName} — ${state.preferences.animatedBackground.description}."
            SettingsRow.WALLPAPER_PERFORMANCE -> "${state.preferences.wallpaperPerformanceMode.displayName} — ${state.preferences.wallpaperPerformanceMode.description} (Effective: ${state.effectiveOptimizationConfig.targetBackdropFps} FPS)."
            SettingsRow.CONSOLE_LOGO_VARIANT -> "${state.preferences.consoleLogoVariant.displayName} — ${state.preferences.consoleLogoVariant.description}."
            SettingsRow.LIBRARY_CUSTOMIZATION -> {
                val isSingle = !state.hasDualScreen
                val consoleSummary = state.preferences.resolveConsoleScreenConfig(isSingle).shortSummary()
                val gamesSummary = state.preferences.resolveGamesScreenConfig(isSingle).shortSummary()
                "Customize Console Screen ($consoleSummary) and Games Screen ($gamesSummary) with interchangeable 3D Carousel, Grid, List, Cover Strip, metadata placement, themes, and presets."
            }
            SettingsRow.UI_SOUND_PACK -> "${state.preferences.uiSoundPack.displayName} — ${state.preferences.uiSoundPack.description}."
            SettingsRow.UI_SFX_VOLUME -> "Independent volume for controller navigation and button sound effects (${(state.preferences.uiSfxVolume * 100).toInt()}%)."
            SettingsRow.AMBIENT_BGM -> if (state.preferences.ambientBgmEnabled) {
                "Ambient music enabled; auto-pauses when launching games or leaving the launcher."
            } else {
                "Off by default. Enable a subtle synth pad loop or drop tracks into ${state.storageState.defaultMusicDisplayPath}."
            }
            SettingsRow.AMBIENT_BGM_VOLUME -> "Independent volume for ambient background music (${(state.preferences.ambientBgmVolume * 100).toInt()}%)."
            SettingsRow.REDUCE_MOTION -> "Simplify transitions, stop pulsing halos and waves, and skip launch animations."
            SettingsRow.BATTERY_SAVER_MODE -> "Freeze animated backgrounds, pause background cover prebaking and hover prefetch, trim cache, and lower background polling for maximum battery life."
            SettingsRow.FLOATING_PROMPTS -> "Show compact console-tinted button prompts in the bottom corners of every screen."
            SettingsRow.OPTIMIZATION_PROFILE -> "${state.preferences.optimizationProfileMode.description}. Detected: ${state.deviceCapabilities.displayLabel} • Active: ${state.effectiveOptimizationConfig.summaryBadge}."
            SettingsRow.PERMISSIONS_CHECKLIST -> "Manage all Android permissions (${state.permissionsReadiness.grantedCount}/${state.permissionsReadiness.totalCount} ready): storage, Home role, overlays, brightness, notifications, and battery."
            SettingsRow.SHIZUKU_CONTROL -> "Optional integration — the launcher works completely fine without it. Compare With vs. Without Shizuku, follow the offline setup guide, or toggle individual background emulator controls."
            SettingsRow.SEAMLESS_EMULATOR_SWITCH -> "Automatically closes background emulators when launching a different game to free RAM & CPU immediately without opening the Android app switcher (uses Shizuku force-stop when active or standard Android background reclaim; Screen 2 is never closed)."
            SettingsRow.CHECK_UPDATES -> "Installed v${state.versionName} (build ${state.versionCode}). Automatically checks GitHub pre-releases daily."
            SettingsRow.WHATS_NEW -> "Read release notes for v${state.versionName} offline anytime."
            SettingsRow.ARTWORK_CREDITS -> "View creators, artwork sources, and open-source licenses for bundled console illustrations and icons."
            SettingsRow.INPUT_MODE -> "${state.preferences.inputModePreference.subtitle} • ${state.controllerPresence.settingsStatusSummary()}"
            SettingsRow.BUTTON_GLYPH_STYLE -> "${state.preferences.buttonGlyphStyle.displayName} button icons (${state.preferences.buttonGlyphStyle.tagline})."
            SettingsRow.SWAP_FACE_BUTTONS -> "Swap A/B (Confirm/Back) and X/Y actions across physical controllers, the portrait test deck, and on-screen button prompts."
            SettingsRow.HAPTICS_INTENSITY -> {
                val pct = (state.preferences.hapticsIntensity * 100f).roundToInt()
                when {
                    pct <= 0 -> "Controller vibrations and keyboard haptics are off (0%). Step right to re-enable."
                    !state.preferences.hapticsEnabled -> "Haptics temporarily muted in Quick Settings (saved strength: $pct%)."
                    else -> "Adjust vibration strength for navigation, button presses, and keyboard ($pct%)."
                }
            }
            SettingsRow.SHORTCUT_L3 ->
                "Customize Left Stick Click (L3): ${state.preferences.shortcutL3Action.summary}"
            SettingsRow.SHORTCUT_R3 ->
                "Customize Right Stick Click (R3): ${state.preferences.shortcutR3Action.summary}"
            SettingsRow.CONTROLLER_SHORTCUTS_GUIDE ->
                "Interactive cheat sheet of all ArcDS controller buttons, START Top Page Bar, SELECT Quick Settings, X/Y Tap & Hold shortcuts, and your live L3/R3 bindings."
            SettingsRow.DEVELOPER_VIEW_LOGS ->
                "Opens your saved crash reports, sudden slowdown logs, and live speed/memory/battery stats so you can view, copy, or share what went wrong."
            SettingsRow.DEV_SPIKE_PROFILER ->
                "Watches closely for sudden lag, heavy processor or graphics spikes, overheating, fast battery drain, and memory that keeps climbing instead of clearing. Automatically pauses while you play games so emulators stay full speed."
            SettingsRow.DEV_TRACE_INPUT ->
                "Records every controller button press, thumbstick move, and menu highlight jump. Turn this on if a button stops responding or the highlight jumps to the wrong spot."
            SettingsRow.DEV_TRACE_LAUNCH ->
                "Writes down the exact launch message sent to an emulator, Android app, or app updater. Turn this on if a game fails to boot or an update refuses to open."
            SettingsRow.DEV_TRACE_NETWORK_MEDIA ->
                "Tracks how long server syncs, cover downloads, and box-art loading take, and flags huge images that waste memory. Turn this on if covers load slowly or RomM sync stalls."
            SettingsRow.DEV_TRACE_DUAL_SCREEN ->
                "Logs when the second screen connects, switches modes, or loses/steals focus from the top screen. Turn this on if Screen 2 goes blank or steals controller input."
            SettingsRow.DEV_TRACE_VIDEO ->
                "Watches the gameplay preview video on Screen 2—recording startup delay, buffering, errors, and when it falls back to a screenshot. Turn this on if preview videos freeze or won't play."
            SettingsRow.DEV_OVERLAY_HUD ->
                "Shows a tiny live status pill in the corner with frames per second, processor load, memory used, and battery power draw—flashing briefly whenever a spike gets logged."
            SettingsRow.DEV_OVERLAY_INPUT_FOCUS ->
                "Shows a small live tag with the last button you pressed, how fast the app reacted, and which screen item is currently highlighted."
            SettingsRow.DEV_OVERLAY_ARTWORK_INFO ->
                "Adds a tiny label on game covers showing where the image came from (fast memory, saved storage, or internet) and its pixel size—highlighting overly huge images."
            SettingsRow.DEV_OVERLAY_DISPLAY_FOCUS ->
                "Shows a small label on both the top and bottom screens telling you each screen's ID and which screen currently owns controller focus."
            SettingsRow.DEV_EXPORT_FULL_BUNDLE ->
                "Packages all your recent crashes, spike logs, speed stats, and active settings (with passwords and API keys hidden) into one ready-to-share text file in your logs folder."
            SettingsRow.DEV_FULL_APP_STRESS_TEST ->
                "Runs a 2-minute live autopilot soak test across every console carousel, game list, overlay, hub, Screen 2 companion, database burst, and memory trim—strictly blocking game launches, deletions, and real downloads."
            SettingsRow.DEV_FORCE_GC_LEAK_CHECK ->
                "Asks Android to immediately clean up unused memory and checks if anything is stuck refusing to clear—great for spotting slow memory leaks after browsing lots of consoles."
            SettingsRow.DEV_SIMULATE_LOW_MEMORY ->
                "Safely pretends your device is running low on memory so you can see how well the app trims cached artwork without crashing or freezing."
            SettingsRow.DEV_CLEAR_COIL_RAM_CACHE ->
                "Clears currently loaded cover images from temporary memory and logs how much space was freed, without deleting any downloaded cover files from storage."
        }

        val category = resolveRowCategory(row)
        val currentValue = resolveRowCurrentValue(row, state)
        val canStep = canRowStepHorizontally(row, state)
        val controlHint = resolveRowControlHint(row, state, canStep)

        coordinator.publishFocusedPreview(
            FocusedItemPreview(
                hub = LauncherHub.SETTINGS,
                title = row.title,
                subtitle = "$category • ${state.displayState.activeMode.friendlyLabel}",
                description = description,
                badgeText = "v${state.versionName}",
                canLaunch = true,
                launchTargetId = "setting:${row.name}",
                settingsCategory = category,
                settingsValue = currentValue,
                settingsControlHint = controlHint,
                settingsCanStep = canStep
            )
        )
    }

    private fun resolveRowCategory(row: SettingsRow): String {
        val category = SettingsCategory.categoryForRow(row)
        if (category.sections.size <= 1) return category.label.uppercase()
        val section = SettingsCategory.subSectionForRow(row)
        return "${category.label} • ${section.title}".uppercase()
    }

    private fun canRowStepHorizontally(row: SettingsRow, state: SettingsUiState): Boolean = when (row) {
        SettingsRow.SCREEN_MODE,
        SettingsRow.REFRESH_RATE_LOCK,
        SettingsRow.APP_LAUNCH_SCREEN,
        SettingsRow.EMULATOR_LAUNCH_SCREEN,
        SettingsRow.COMPANION_GAME_DIM,
        SettingsRow.THEME_PACK,
        SettingsRow.ANIMATED_BACKGROUND,
        SettingsRow.WALLPAPER_PERFORMANCE,
        SettingsRow.CONSOLE_LOGO_VARIANT,
        SettingsRow.FLOATING_PROMPTS,
        SettingsRow.UI_SOUND_PACK,
        SettingsRow.UI_SFX_VOLUME,
        SettingsRow.AMBIENT_BGM_VOLUME,
        SettingsRow.OPTIMIZATION_PROFILE,
        SettingsRow.SEAMLESS_EMULATOR_SWITCH,
        SettingsRow.INPUT_MODE,
        SettingsRow.BUTTON_GLYPH_STYLE,
        SettingsRow.SWAP_FACE_BUTTONS,
        SettingsRow.HAPTICS_INTENSITY,
        SettingsRow.SHORTCUT_L3,
        SettingsRow.SHORTCUT_R3 -> true
        SettingsRow.ROM_DOWNLOAD_TARGET -> !state.preferences.secondaryRomFolderUri.isNullOrBlank()
        else -> false
    }

    private fun resolveRowCurrentValue(row: SettingsRow, state: SettingsUiState): String = when (row) {
        SettingsRow.SCREEN_MODE -> state.preferences.screenModePreference.label
        SettingsRow.REFRESH_RATE_LOCK -> state.preferences.refreshRateLockMode.shortLabel
        SettingsRow.APP_LAUNCH_SCREEN -> state.preferences.defaultAppLaunchScreen.label
        SettingsRow.EMULATOR_LAUNCH_SCREEN -> state.preferences.defaultEmulatorLaunchScreen.label
        SettingsRow.SCREEN_LAUNCH_ROUTING -> "Manage"
        SettingsRow.COMPANION_GAME_DIM -> state.preferences.companionGameDimMode.label
        SettingsRow.ROM_FOLDER -> when {
            !state.preferences.romRootFolderUri.isNullOrBlank() -> "Custom"
            state.storageState.hasAllFilesAccess -> "Default"
            else -> "Choose"
        }
        SettingsRow.SECONDARY_ROM_FOLDER -> if (!state.preferences.secondaryRomFolderUri.isNullOrBlank()) "Connected" else "Optional"
        SettingsRow.ROM_DOWNLOAD_TARGET -> if (
            state.preferences.romDownloadTarget == RomDownloadTarget.SECONDARY_SD &&
            !state.preferences.secondaryRomFolderUri.isNullOrBlank()
        ) "SD Card" else "Internal"
        SettingsRow.SCAN_ROMS -> if (state.isScanningRoms) "Scanning" else "Scan Now"
        SettingsRow.ARTWORK_FOLDER -> when {
            !state.preferences.artworkFolderUri.isNullOrBlank() -> "Custom"
            state.storageState.hasAllFilesAccess -> "Default"
            else -> "App Cache"
        }
        SettingsRow.EMULATOR_PROFILES -> {
            val installed = state.consoleEmulatorRows.count { it.isInstalled }
            "$installed/${state.consoleEmulatorRows.size} Ready"
        }
        SettingsRow.ROMM_SERVER -> if (state.preferences.rommBaseUrl.isNotBlank()) "Configured" else "Configure"
        SettingsRow.RETRO_ACHIEVEMENTS -> if (state.preferences.raUsername.isNotBlank() && state.preferences.raApiKey.isNotBlank()) "Signed In" else "Connect"
        SettingsRow.SCRAPE_ARTWORK -> if (state.isScrapingArtwork) state.artworkStatus else "Queue"
        SettingsRow.STEAMGRIDDB_KEY -> if (state.preferences.steamGridDbApiKey.isNotBlank()) "Configured" else "Optional"
        SettingsRow.CLEAR_ARTWORK_CACHE -> state.artworkCacheLabel
        SettingsRow.THEME_PACK -> state.preferences.themePack.displayName
        SettingsRow.ANIMATED_BACKGROUND -> state.preferences.animatedBackground.displayName
        SettingsRow.WALLPAPER_PERFORMANCE -> state.preferences.wallpaperPerformanceMode.shortLabel
        SettingsRow.CONSOLE_LOGO_VARIANT -> state.preferences.consoleLogoVariant.displayName
        SettingsRow.LIBRARY_CUSTOMIZATION -> {
            val isSingle = !state.hasDualScreen
            val cEngine = state.preferences.resolveConsoleScreenConfig(isSingle).viewEngine.shortLabel
            val gEngine = state.preferences.resolveGamesScreenConfig(isSingle).viewEngine.shortLabel
            "$cEngine / $gEngine"
        }
        SettingsRow.REDUCE_MOTION -> if (state.preferences.reduceMotion) "On" else "Off"
        SettingsRow.BATTERY_SAVER_MODE -> if (state.preferences.batterySaverMode) "On" else "Off"
        SettingsRow.FLOATING_PROMPTS -> state.preferences.floatingPromptMode.label
        SettingsRow.UI_SOUND_PACK -> state.preferences.uiSoundPack.displayName
        SettingsRow.UI_SFX_VOLUME -> "${(state.preferences.uiSfxVolume * 100).toInt()}%"
        SettingsRow.AMBIENT_BGM -> if (state.preferences.ambientBgmEnabled) "On" else "Off"
        SettingsRow.AMBIENT_BGM_VOLUME -> "${(state.preferences.ambientBgmVolume * 100).toInt()}%"
        SettingsRow.OPTIMIZATION_PROFILE -> if (state.preferences.optimizationProfileMode == OptimizationProfileMode.AUTO) {
            "Auto (${state.effectiveOptimizationConfig.resolvedTier.shortBadge})"
        } else {
            state.preferences.optimizationProfileMode.displayName
        }
        SettingsRow.PERMISSIONS_CHECKLIST -> "${state.permissionsReadiness.grantedCount}/${state.permissionsReadiness.totalCount} Ready"
        SettingsRow.SHIZUKU_CONTROL -> state.shizukuStatus.settingsSummaryPill(state.preferences.shizukuEnabled)
        SettingsRow.SEAMLESS_EMULATOR_SWITCH -> if (state.preferences.seamlessAutoCloseEmulatorsOnSwitch) "On" else "Off"
        SettingsRow.CHECK_UPDATES -> when (val u = state.updateState) {
            is UpdateFlowState.Checking -> "Checking..."
            is UpdateFlowState.Downloading -> "${(u.progressFraction * 100f).toInt()}%"
            is UpdateFlowState.Verifying -> "Verifying"
            is UpdateFlowState.UpdateAvailable -> "v${u.info.versionName}"
            is UpdateFlowState.UpToDate -> "v${state.versionName} • OK"
            else -> "v${state.versionName}"
        }
        SettingsRow.WHATS_NEW -> "Changelog"
        SettingsRow.ARTWORK_CREDITS -> "Credits"
        SettingsRow.INPUT_MODE -> state.preferences.inputModePreference.label
        SettingsRow.BUTTON_GLYPH_STYLE -> state.preferences.buttonGlyphStyle.displayName
        SettingsRow.SWAP_FACE_BUTTONS -> if (state.preferences.swapFaceButtons) "Swapped" else "Standard"
        SettingsRow.HAPTICS_INTENSITY -> {
            val pct = (state.preferences.hapticsIntensity * 100f).roundToInt()
            when {
                pct <= 0 -> "Off"
                !state.preferences.hapticsEnabled -> "Muted ($pct%)"
                else -> "$pct%"
            }
        }
        SettingsRow.SHORTCUT_L3 -> state.preferences.shortcutL3Action.label
        SettingsRow.SHORTCUT_R3 -> state.preferences.shortcutR3Action.label
        SettingsRow.CONTROLLER_SHORTCUTS_GUIDE -> "View Guide"
        SettingsRow.DEVELOPER_VIEW_LOGS -> {
            val perfHealth = state.performanceSnapshot.latest?.health ?: PerformanceHealthStatus.OPTIMAL
            val count = state.developerLogs.size
            when {
                perfHealth != PerformanceHealthStatus.OPTIMAL -> perfHealth.label
                count > 0 -> "$count Logged"
                else -> "Clean"
            }
        }
        SettingsRow.DEV_SPIKE_PROFILER -> if (state.preferences.developerSpikeProfilerEnabled) "On" else "Off"
        SettingsRow.DEV_TRACE_INPUT -> if (state.preferences.developerTraceInputEnabled) "On" else "Off"
        SettingsRow.DEV_TRACE_LAUNCH -> if (state.preferences.developerTraceLaunchEnabled) "On" else "Off"
        SettingsRow.DEV_TRACE_NETWORK_MEDIA -> if (state.preferences.developerTraceNetworkMediaEnabled) "On" else "Off"
        SettingsRow.DEV_TRACE_DUAL_SCREEN -> if (state.preferences.developerTraceDualScreenEnabled) "On" else "Off"
        SettingsRow.DEV_TRACE_VIDEO -> if (state.preferences.developerTraceVideoEnabled) "On" else "Off"
        SettingsRow.DEV_OVERLAY_HUD -> if (state.preferences.developerOverlayHudEnabled) "On" else "Off"
        SettingsRow.DEV_OVERLAY_INPUT_FOCUS -> if (state.preferences.developerOverlayInputFocusEnabled) "On" else "Off"
        SettingsRow.DEV_OVERLAY_ARTWORK_INFO -> if (state.preferences.developerOverlayArtworkInfoEnabled) "On" else "Off"
        SettingsRow.DEV_OVERLAY_DISPLAY_FOCUS -> if (state.preferences.developerOverlayDisplayFocusEnabled) "On" else "Off"
        SettingsRow.DEV_EXPORT_FULL_BUNDLE -> "Export"
        SettingsRow.DEV_FULL_APP_STRESS_TEST -> "Run 2m Suite"
        SettingsRow.DEV_FORCE_GC_LEAK_CHECK -> "Run Check"
        SettingsRow.DEV_SIMULATE_LOW_MEMORY -> "Run Test"
        SettingsRow.DEV_CLEAR_COIL_RAM_CACHE -> "Clear RAM"
    }

    private fun resolveRowControlHint(
        row: SettingsRow,
        state: SettingsUiState,
        canStep: Boolean
    ): String = when {
        canStep -> "◄ / ► Step Value • Press A to Cycle"
        hasCustomFolderOverride(row) -> "Press A to Choose • Press X to Reset"
        row == SettingsRow.ROM_DOWNLOAD_TARGET && state.preferences.secondaryRomFolderUri.isNullOrBlank() ->
            "Add an SD Card folder above to switch targets"
        else -> "Press A to Open / Toggle"
    }

    fun openCarouselCustomizer(previewItemCount: Int = 9) {
        val state = _uiState.value
        val initialProfile = if (state.hasDualScreen) {
            CarouselProfileTarget.DUAL_SCREEN
        } else {
            CarouselProfileTarget.SINGLE_SCREEN
        }
        carouselDemoSpinJob?.cancel()
        _uiState.update { current ->
            current.copy(
                carouselCustomizer = CarouselCustomizerReducer.open(
                    savedSingle = current.preferences.singleScreenCarouselConfig,
                    savedDual = current.preferences.dualScreenCarouselConfig,
                    initialProfile = initialProfile,
                    previewItemCount = previewItemCount
                )
            )
        }
        haptics.panelSlide(opening = true)
    }

    fun selectCarouselCustomizerProfile(target: CarouselProfileTarget) {
        _uiState.update { current ->
            current.copy(
                carouselCustomizer = CarouselCustomizerReducer.selectProfile(current.carouselCustomizer, target)
            )
        }
        haptics.tick()
    }

    fun copyCarouselProfileToOther() {
        _uiState.update { current ->
            current.copy(
                carouselCustomizer = CarouselCustomizerReducer.copyActiveToOtherProfile(current.carouselCustomizer)
            )
        }
        haptics.confirm()
    }

    fun applyCarouselPreset(preset: CarouselStarterPreset) {
        _uiState.update { current ->
            current.copy(
                carouselCustomizer = CarouselCustomizerReducer.applyPreset(current.carouselCustomizer, preset)
            )
        }
        haptics.confirm()
        triggerCarouselDemoSpin()
    }

    fun updateActiveCarouselConfig(
        transform: (CarouselCustomizationConfig) -> CarouselCustomizationConfig,
        triggerDemoSpin: Boolean = false
    ) {
        _uiState.update { current ->
            current.copy(
                carouselCustomizer = CarouselCustomizerReducer.updateActiveConfig(current.carouselCustomizer, transform)
            )
        }
        if (triggerDemoSpin) {
            triggerCarouselDemoSpin()
        }
    }

    fun focusCarouselStudioRow(row: CarouselStudioRow) {
        _uiState.update { current ->
            current.copy(
                carouselCustomizer = CarouselCustomizerReducer.focusRow(current.carouselCustomizer, row)
            )
        }
    }

    fun resetSingleCarouselControl(controlId: CarouselControlId) {
        _uiState.update { current ->
            current.copy(
                carouselCustomizer = CarouselCustomizerReducer.resetControl(current.carouselCustomizer, controlId)
            )
        }
        haptics.back()
    }

    fun resetFocusedCarouselControl() {
        val controlId = _uiState.value.carouselCustomizer.focusedRow.controlId
        if (controlId != null) {
            resetSingleCarouselControl(controlId)
        } else {
            haptics.boundaryThud()
        }
    }

    fun resetActiveCarouselProfile() {
        _uiState.update { current ->
            current.copy(
                carouselCustomizer = CarouselCustomizerReducer.resetActiveProfile(current.carouselCustomizer)
            )
        }
        haptics.back()
        triggerCarouselDemoSpin()
    }

    fun setCarouselCompareSaved(comparing: Boolean) {
        val current = _uiState.value.carouselCustomizer
        if (current.isComparingSaved == comparing) return
        _uiState.update { state ->
            state.copy(
                carouselCustomizer = CarouselCustomizerReducer.setComparingSaved(state.carouselCustomizer, comparing)
            )
        }
        haptics.tick()
    }

    fun toggleCarouselCompareSaved() {
        setCarouselCompareSaved(!_uiState.value.carouselCustomizer.isComparingSaved)
    }

    fun stepCarouselPreview(delta: Int, itemCount: Int? = null) {
        var moved = false
        _uiState.update { state ->
            val count = itemCount ?: state.carouselCustomizer.previewItemCount
            val (next, didMove) = CarouselCustomizerReducer.stepPreview(state.carouselCustomizer, delta, count)
            moved = didMove
            state.copy(carouselCustomizer = next)
        }
        if (moved) haptics.tick() else haptics.boundaryThud()
    }

    fun jumpCarouselPreview(index: Int, itemCount: Int? = null, fireFeedback: Boolean = false) {
        _uiState.update { state ->
            val count = itemCount ?: state.carouselCustomizer.previewItemCount
            state.copy(
                carouselCustomizer = CarouselCustomizerReducer.jumpPreview(
                    state = state.carouselCustomizer,
                    index = index,
                    itemCount = count,
                    fireTick = fireFeedback
                )
            )
        }
        if (fireFeedback) haptics.tick()
    }

    fun fireCarouselPreviewSpinFeedback() {
        _uiState.update { state ->
            state.copy(
                carouselCustomizer = state.carouselCustomizer.copy(
                    previewSpinTick = state.carouselCustomizer.previewSpinTick + 1L
                )
            )
        }
        haptics.tick()
    }

    fun saveCarouselCustomizer() {
        carouselDemoSpinJob?.cancel()
        val customizer = _uiState.value.carouselCustomizer
        val singleToSave = customizer.draftSingle.sanitized()
        val dualToSave = customizer.draftDual.sanitized()
        _uiState.update { state ->
            state.copy(
                carouselCustomizer = CarouselCustomizerReducer.markSavedAndClose(state.carouselCustomizer)
            )
        }
        haptics.confirm()
        viewModelScope.launch {
            preferencesDataSource.setCarouselConfigs(
                singleScreenConfig = singleToSave,
                dualScreenConfig = dualToSave
            )
        }
        coordinator.postMessage("3D Carousel style saved")
        publishCurrentFocus()
    }

    fun requestCloseCarouselCustomizer() {
        carouselDemoSpinJob?.cancel()
        val wasDirty = _uiState.value.carouselCustomizer.isDirty
        _uiState.update { state ->
            state.copy(
                carouselCustomizer = CarouselCustomizerReducer.requestClose(state.carouselCustomizer)
            )
        }
        haptics.back()
        if (!wasDirty) {
            publishCurrentFocus()
        }
    }

    fun dismissCarouselDiscardDialog() {
        _uiState.update { state ->
            state.copy(
                carouselCustomizer = CarouselCustomizerReducer.dismissDiscardDialog(state.carouselCustomizer)
            )
        }
        haptics.back()
    }

    fun discardCarouselCustomizerAndClose() {
        carouselDemoSpinJob?.cancel()
        _uiState.update { state ->
            state.copy(
                carouselCustomizer = CarouselCustomizerReducer.discardAndClose(state.carouselCustomizer)
            )
        }
        haptics.back()
        coordinator.postMessage("Discarded unsaved 3D Carousel edits")
        publishCurrentFocus()
    }

    fun triggerCarouselDemoSpin() {
        carouselDemoSpinJob?.cancel()
        if (_uiState.value.preferences.reduceMotion) return
        carouselDemoSpinJob = viewModelScope.launch {
            val state0 = _uiState.value.carouselCustomizer
            if (!state0.isOpen || state0.previewItemCount <= 1) return@launch
            val dir = if (!state0.displayedConfig.infiniteLoop &&
                state0.previewFocusedIndex >= state0.previewItemCount - 1
            ) -1 else 1
            stepCarouselPreview(dir)
            delay(175L)
            val state1 = _uiState.value.carouselCustomizer
            if (!state1.isOpen) return@launch
            val dir2 = if (!state1.displayedConfig.infiniteLoop &&
                state1.previewFocusedIndex + dir !in 0 until state1.previewItemCount
            ) -dir else dir
            stepCarouselPreview(dir2)
        }
    }

    private fun handleCarouselCustomizerDirectionOrConfirm(command: ControllerCommand) {
        val customizer = _uiState.value.carouselCustomizer
        if (customizer.showDiscardDialog) {
            when (command) {
                ControllerCommand.MOVE_LEFT,
                ControllerCommand.MOVE_UP -> {
                    var moved = false
                    _uiState.update { state ->
                        val (next, didMove) = CarouselCustomizerReducer.stepDiscardChoice(state.carouselCustomizer, -1)
                        moved = didMove
                        state.copy(carouselCustomizer = next)
                    }
                    if (moved) haptics.tick() else haptics.boundaryThud()
                }
                ControllerCommand.MOVE_RIGHT,
                ControllerCommand.MOVE_DOWN -> {
                    var moved = false
                    _uiState.update { state ->
                        val (next, didMove) = CarouselCustomizerReducer.stepDiscardChoice(state.carouselCustomizer, +1)
                        moved = didMove
                        state.copy(carouselCustomizer = next)
                    }
                    if (moved) haptics.tick() else haptics.boundaryThud()
                }
                ControllerCommand.CONFIRM -> {
                    when (customizer.activeDiscardChoice) {
                        CarouselDiscardChoice.SAVE_AND_EXIT -> saveCarouselCustomizer()
                        CarouselDiscardChoice.DISCARD -> discardCarouselCustomizerAndClose()
                        CarouselDiscardChoice.KEEP_EDITING -> dismissCarouselDiscardDialog()
                    }
                }
                else -> Unit
            }
            return
        }

        when (command) {
            ControllerCommand.MOVE_UP -> {
                var moved = false
                _uiState.update { state ->
                    val (next, didMove) = CarouselCustomizerReducer.moveFocus(state.carouselCustomizer, -1)
                    moved = didMove
                    state.copy(carouselCustomizer = next)
                }
                if (moved) haptics.tick() else haptics.boundaryThud()
            }
            ControllerCommand.MOVE_DOWN -> {
                var moved = false
                _uiState.update { state ->
                    val (next, didMove) = CarouselCustomizerReducer.moveFocus(state.carouselCustomizer, +1)
                    moved = didMove
                    state.copy(carouselCustomizer = next)
                }
                if (moved) haptics.tick() else haptics.boundaryThud()
            }
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.CONFIRM -> {
                val forward = command != ControllerCommand.MOVE_LEFT
                var changed = false
                var demoSpin = false
                _uiState.update { state ->
                    val (next, didChange, shouldDemo) = CarouselCustomizerReducer.stepFocusedRow(
                        state = state.carouselCustomizer,
                        forward = forward
                    )
                    changed = didChange
                    demoSpin = shouldDemo
                    state.copy(carouselCustomizer = next)
                }
                if (changed) {
                    if (command == ControllerCommand.CONFIRM) haptics.confirm() else haptics.tick()
                    if (demoSpin) triggerCarouselDemoSpin()
                } else {
                    haptics.boundaryThud()
                }
            }
            else -> Unit
        }
    }

    private fun handleCarouselCustomizerSecondaryAction(command: ControllerCommand) {
        val customizer = _uiState.value.carouselCustomizer
        if (customizer.showDiscardDialog) {
            when (command) {
                ControllerCommand.RIGHT_STICK_LEFT,
                ControllerCommand.RIGHT_STICK_UP -> handleCarouselCustomizerDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
                ControllerCommand.RIGHT_STICK_RIGHT,
                ControllerCommand.RIGHT_STICK_DOWN -> handleCarouselCustomizerDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
                else -> Unit
            }
            return
        }
        when (command) {
            ControllerCommand.PREV_HUB,
            ControllerCommand.RIGHT_STICK_LEFT,
            ControllerCommand.RIGHT_STICK_UP -> stepCarouselPreview(-1)
            ControllerCommand.NEXT_HUB,
            ControllerCommand.RIGHT_STICK_RIGHT,
            ControllerCommand.RIGHT_STICK_DOWN -> stepCarouselPreview(+1)
            ControllerCommand.ACTION_X,
            ControllerCommand.HOLD_ACTION_X -> toggleCarouselCompareSaved()
            ControllerCommand.ACTION_Y -> resetFocusedCarouselControl()
            ControllerCommand.TRIGGER_L2 -> resetActiveCarouselProfile()
            ControllerCommand.TRIGGER_R2 -> copyCarouselProfileToOther()
            else -> Unit
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // LIBRARY CUSTOMIZATION HUB & UNIFIED 7-TAB SCREEN STUDIO
    // ─────────────────────────────────────────────────────────────────────────

    private var studioAutoSpinJob: Job? = null

    fun openLibraryCustomizationHub() {
        val isSingle = !_uiState.value.hasDualScreen
        _uiState.update { state ->
            state.copy(
                libraryCustomizationHub = LibraryCustomizationHubReducer.open(isCurrentlySingleScreen = isSingle),
                unifiedScreenStudio = UnifiedScreenStudioUiState()
            )
        }
        haptics.confirm()
    }

    fun closeLibraryCustomizationHub() {
        stopStudioAutoSpin()
        _uiState.update { it.copy(libraryCustomizationHub = LibraryCustomizationHubUiState()) }
        haptics.back()
        publishCurrentFocus()
    }

    fun focusHubRow(index: Int) {
        _uiState.update { state ->
            state.copy(
                libraryCustomizationHub = state.libraryCustomizationHub.copy(
                    focusedRowIndex = index.coerceIn(0, LibraryCustomizationHubRow.entries.lastIndex),
                    statusBanner = null
                )
            )
        }
        haptics.tick()
    }

    fun toggleHubProfile(singleScreen: Boolean) {
        _uiState.update { state ->
            state.copy(
                libraryCustomizationHub = state.libraryCustomizationHub.copy(
                    activeProfileSingleScreen = singleScreen,
                    statusBanner = null
                )
            )
        }
        haptics.tick()
    }

    fun cycleHubBundle(delta: Int) {
        _uiState.update { state ->
            val all = UnifiedLibraryLookBundle.entries
            val cur = state.libraryCustomizationHub.selectedBundle.ordinal
            val next = ((cur + delta) % all.size + all.size) % all.size
            state.copy(
                libraryCustomizationHub = state.libraryCustomizationHub.copy(
                    selectedBundle = all[next],
                    statusBanner = null
                )
            )
        }
        haptics.tick()
    }

    fun applySelectedHubBundle() {
        val hub = _uiState.value.libraryCustomizationHub
        val bundle = hub.selectedBundle
        val isSingle = hub.activeProfileSingleScreen
        viewModelScope.launch {
            preferencesDataSource.applyUnifiedLibraryBundle(bundle, isSingle)
            _uiState.update { state ->
                state.copy(
                    libraryCustomizationHub = state.libraryCustomizationHub.copy(
                        statusBanner = "Applied ${bundle.label} (${if (isSingle) "Single" else "Dual"})"
                    )
                )
            }
            haptics.confirm()
        }
    }

    fun toggleHubDemoDeck() {
        _uiState.update { state ->
            state.copy(
                libraryCustomizationHub = state.libraryCustomizationHub.copy(
                    useDemoDeck = !state.libraryCustomizationHub.useDemoDeck
                )
            )
        }
        haptics.tick()
    }

    fun stepHubPreview(delta: Int, totalCount: Int = 8) {
        if (totalCount <= 0) return
        _uiState.update { state ->
            val hub = state.libraryCustomizationHub
            val nextHub = if (hub.previewScope == LibraryScreenScope.GAMES_SCREEN) {
                val next = ((hub.previewGameIndex + delta) % totalCount + totalCount) % totalCount
                hub.copy(previewGameIndex = next)
            } else {
                val next = ((hub.previewConsoleIndex + delta) % totalCount + totalCount) % totalCount
                hub.copy(previewConsoleIndex = next)
            }
            state.copy(libraryCustomizationHub = nextHub)
        }
        haptics.tick()
    }

    fun requestResetAllLibraryCustomizations() {
        _uiState.update { state ->
            state.copy(
                libraryCustomizationHub = state.libraryCustomizationHub.copy(showResetAllConfirm = true)
            )
        }
        haptics.tick()
    }

    fun dismissResetAllLibraryCustomizations() {
        _uiState.update { state ->
            state.copy(
                libraryCustomizationHub = state.libraryCustomizationHub.copy(showResetAllConfirm = false)
            )
        }
        haptics.back()
    }

    fun confirmResetAllLibraryCustomizations() {
        viewModelScope.launch {
            preferencesDataSource.resetAllLibraryCustomizations()
            _uiState.update { state ->
                state.copy(
                    libraryCustomizationHub = state.libraryCustomizationHub.copy(
                        showResetAllConfirm = false,
                        statusBanner = "Reset all Console & Games customizations"
                    )
                )
            }
            haptics.confirm()
        }
    }

    fun openScreenStudio(
        scope: LibraryScreenScope,
        singleScreenOverride: Boolean? = null,
        consoleOverrideId: String? = null
    ) {
        stopStudioAutoSpin()
        val state = _uiState.value
        val prefs = state.preferences
        val useSingle = singleScreenOverride
            ?: if (state.libraryCustomizationHub.isOpen) {
                state.libraryCustomizationHub.activeProfileSingleScreen
            } else {
                !state.hasDualScreen
            }
        val savedSingle = if (scope == LibraryScreenScope.CONSOLE_SCREEN) {
            prefs.singleScreenConsoleConfig
        } else {
            prefs.singleScreenGamesConfig
        }
        val savedDual = if (scope == LibraryScreenScope.CONSOLE_SCREEN) {
            prefs.dualScreenConsoleConfig
        } else {
            prefs.dualScreenGamesConfig
        }
        val slots = if (scope == LibraryScreenScope.CONSOLE_SCREEN) {
            prefs.customConsoleSlots()
        } else {
            prefs.customGamesSlots()
        }
        val consoleOptions = state.consoleEmulatorRows.map { it.consoleId to it.consoleName }
            .ifEmpty {
                listOf(
                    "snes" to "Super Nintendo",
                    "ps1" to "PlayStation",
                    "gba" to "Game Boy Advance",
                    "gc" to "Nintendo GameCube",
                    "psp" to "PlayStation Portable",
                    "switch" to "Nintendo Switch"
                )
            }
        _uiState.update { current ->
            current.copy(
                unifiedScreenStudio = UnifiedScreenStudioReducer.open(
                    scope = scope,
                    isSingleScreen = useSingle,
                    savedSingle = savedSingle,
                    savedDual = savedDual,
                    savedOverrides = prefs.gamesPerConsoleOverrides,
                    customSlots = slots,
                    overrideConsoleId = consoleOverrideId,
                    availableOverrideConsoles = consoleOptions
                )
            )
        }
        haptics.confirm()
    }

    /**
     * Deep-links straight from a Library / RomM folder Sort & Filter overlay into the
     * matching Settings Studio (leaving the Hub open underneath so Back returns to Hub/Library cleanly).
     */
    fun openStudioFromLibraryShortcut(
        scope: LibraryScreenScope,
        consoleId: String? = null
    ) {
        val isSingle = !_uiState.value.hasDualScreen
        _uiState.update { state ->
            state.copy(
                libraryCustomizationHub = LibraryCustomizationHubReducer.open(isSingle)
            )
        }
        openScreenStudio(scope = scope, singleScreenOverride = isSingle, consoleOverrideId = consoleId)
    }

    fun selectStudioTab(tab: StudioTab) {
        _uiState.update { it.copy(unifiedScreenStudio = UnifiedScreenStudioReducer.selectTab(it.unifiedScreenStudio, tab)) }
        haptics.tick()
    }

    fun stepStudioTab(delta: Int) {
        _uiState.update { it.copy(unifiedScreenStudio = UnifiedScreenStudioReducer.stepTab(it.unifiedScreenStudio, delta)) }
        haptics.tick()
    }

    fun focusStudioRow(index: Int) {
        _uiState.update { state ->
            val maxIdx = (state.unifiedScreenStudio.visibleRows.size - 1).coerceAtLeast(0)
            state.copy(unifiedScreenStudio = state.unifiedScreenStudio.copy(focusedRowIndex = index.coerceIn(0, maxIdx)))
        }
        haptics.tick()
    }

    fun adjustStudioRow(row: ScreenStudioRow, delta: Int) {
        _uiState.update { state ->
            state.copy(unifiedScreenStudio = UnifiedScreenStudioReducer.adjustRow(state.unifiedScreenStudio, row, delta))
        }
        haptics.tick()
    }

    fun updateStudioConfig(transform: (LibraryScreenCustomizationConfig) -> LibraryScreenCustomizationConfig) {
        _uiState.update { state ->
            state.copy(unifiedScreenStudio = UnifiedScreenStudioReducer.updateActiveConfig(state.unifiedScreenStudio, transform))
        }
    }

    fun resetStudioRow(row: ScreenStudioRow) {
        _uiState.update { state ->
            state.copy(unifiedScreenStudio = UnifiedScreenStudioReducer.resetRow(state.unifiedScreenStudio, row))
        }
        haptics.tick()
    }

    fun resetFocusedStudioRow() {
        val row = _uiState.value.unifiedScreenStudio.focusedRow ?: return
        resetStudioRow(row)
    }

    fun resetActiveStudioToDefaults() {
        _uiState.update { state ->
            val studio = state.unifiedScreenStudio
            val def = studio.defaultConfigForActiveProfile
            state.copy(
                unifiedScreenStudio = UnifiedScreenStudioReducer.updateActiveConfig(studio) { def }
                    .copy(statusBanner = "Reset ${studio.scope.label} to defaults")
            )
        }
        haptics.confirm()
    }

    fun applyStudioStarterPreset(preset: LibraryScreenStarterPreset) {
        _uiState.update { state ->
            val studio = state.unifiedScreenStudio
            val cfg = LibraryScreenCustomizationConfig.forStarterPreset(
                preset = preset,
                scope = studio.scope,
                isSingleScreen = studio.activeProfileSingleScreen
            )
            state.copy(
                unifiedScreenStudio = UnifiedScreenStudioReducer.updateActiveConfig(studio) { cfg }
                    .copy(statusBanner = "Applied ${preset.label}")
            )
        }
        haptics.confirm()
    }

    fun loadStudioCustomSlot(slotIndex: Int) {
        val slot = _uiState.value.unifiedScreenStudio.customSlots.getOrNull(slotIndex) ?: return
        _uiState.update { state ->
            state.copy(
                unifiedScreenStudio = UnifiedScreenStudioReducer.updateActiveConfig(state.unifiedScreenStudio) { slot }
                    .copy(statusBanner = "Loaded Custom Slot ${slotIndex + 1}")
            )
        }
        haptics.confirm()
    }

    fun saveStudioCustomSlot(slotIndex: Int) {
        if (slotIndex !in 0..2) return
        val studio = _uiState.value.unifiedScreenStudio
        val configToSave = studio.activeDraftConfig
        viewModelScope.launch {
            preferencesDataSource.setCustomScreenPresetSlot(studio.scope, slotIndex, configToSave)
            _uiState.update { state ->
                val nextSlots = state.unifiedScreenStudio.customSlots.toMutableList()
                while (nextSlots.size < 3) nextSlots.add(null)
                nextSlots[slotIndex] = configToSave
                state.copy(
                    unifiedScreenStudio = state.unifiedScreenStudio.copy(
                        customSlots = nextSlots,
                        statusBanner = "Saved to Slot ${slotIndex + 1}"
                    )
                )
            }
            haptics.confirm()
        }
    }

    fun clearStudioCustomSlot(slotIndex: Int) {
        if (slotIndex !in 0..2) return
        val scope = _uiState.value.unifiedScreenStudio.scope
        viewModelScope.launch {
            preferencesDataSource.setCustomScreenPresetSlot(scope, slotIndex, null)
            _uiState.update { state ->
                val nextSlots = state.unifiedScreenStudio.customSlots.toMutableList()
                while (nextSlots.size < 3) nextSlots.add(null)
                nextSlots[slotIndex] = null
                state.copy(
                    unifiedScreenStudio = state.unifiedScreenStudio.copy(
                        customSlots = nextSlots,
                        statusBanner = "Cleared Slot ${slotIndex + 1}"
                    )
                )
            }
            haptics.tick()
        }
    }

    fun copyStudioToOtherProfile() {
        _uiState.update { state ->
            state.copy(unifiedScreenStudio = UnifiedScreenStudioReducer.copyToOtherProfile(state.unifiedScreenStudio))
        }
        haptics.confirm()
    }

    fun copyStyleFromOtherScreen() {
        val state = _uiState.value
        val studio = state.unifiedScreenStudio
        val isSingle = studio.activeProfileSingleScreen
        val sourceCfg = if (studio.scope == LibraryScreenScope.CONSOLE_SCREEN) {
            state.preferences.resolveGamesScreenConfig(isSingle)
        } else {
            state.preferences.resolveConsoleScreenConfig(isSingle)
        }
        _uiState.update { cur ->
            cur.copy(
                unifiedScreenStudio = UnifiedScreenStudioReducer.updateActiveConfig(cur.unifiedScreenStudio) { sourceCfg }
                    .copy(
                        statusBanner = if (studio.scope == LibraryScreenScope.CONSOLE_SCREEN) {
                            "Copied style from Games Screen"
                        } else {
                            "Copied style from Console Screen"
                        }
                    )
            )
        }
        haptics.confirm()
    }

    fun clearStudioConsoleOverride() {
        _uiState.update { state ->
            state.copy(unifiedScreenStudio = UnifiedScreenStudioReducer.clearActiveConsoleOverride(state.unifiedScreenStudio))
        }
        haptics.tick()
    }

    fun toggleStudioModifiedOnly() {
        _uiState.update { state ->
            val studio = state.unifiedScreenStudio
            state.copy(
                unifiedScreenStudio = studio.copy(
                    showModifiedOnly = !studio.showModifiedOnly,
                    focusedRowIndex = 0
                )
            )
        }
        haptics.tick()
    }

    fun toggleStudioDemoDeck() {
        _uiState.update { state ->
            val studio = state.unifiedScreenStudio
            state.copy(unifiedScreenStudio = studio.copy(useDemoDeck = !studio.useDemoDeck, previewIndex = 0))
        }
        haptics.tick()
    }

    fun toggleStudioCompareSaved() {
        _uiState.update { state ->
            val studio = state.unifiedScreenStudio
            state.copy(unifiedScreenStudio = studio.copy(isComparingSaved = !studio.isComparingSaved))
        }
        haptics.tick()
    }

    fun toggleStudioAutoSpin(previewCount: Int = 8) {
        val currentlyOn = _uiState.value.unifiedScreenStudio.isAutoSpinEnabled
        if (currentlyOn) {
            stopStudioAutoSpin()
        } else {
            _uiState.update { it.copy(unifiedScreenStudio = it.unifiedScreenStudio.copy(isAutoSpinEnabled = true)) }
            studioAutoSpinJob?.cancel()
            studioAutoSpinJob = viewModelScope.launch {
                while (true) {
                    kotlinx.coroutines.delay(1450L)
                    val cur = _uiState.value.unifiedScreenStudio
                    if (!cur.isOpen || !cur.isAutoSpinEnabled) break
                    stepStudioPreview(+1, previewCount.coerceAtLeast(1))
                }
            }
        }
        haptics.tick()
    }

    private fun stopStudioAutoSpin() {
        studioAutoSpinJob?.cancel()
        studioAutoSpinJob = null
        _uiState.update { state ->
            if (state.unifiedScreenStudio.isAutoSpinEnabled) {
                state.copy(unifiedScreenStudio = state.unifiedScreenStudio.copy(isAutoSpinEnabled = false))
            } else state
        }
    }

    fun stepStudioPreview(delta: Int, totalCount: Int = 8) {
        if (totalCount <= 0) return
        _uiState.update { state ->
            val cur = state.unifiedScreenStudio.previewIndex
            val next = ((cur + delta) % totalCount + totalCount) % totalCount
            state.copy(unifiedScreenStudio = state.unifiedScreenStudio.copy(previewIndex = next))
        }
    }

    fun setStudioPreviewIndex(index: Int) {
        _uiState.update { state ->
            state.copy(unifiedScreenStudio = state.unifiedScreenStudio.copy(previewIndex = index.coerceAtLeast(0)))
        }
    }

    fun openStudioShareCodeDialog() {
        _uiState.update { it.copy(unifiedScreenStudio = it.unifiedScreenStudio.copy(showShareCodeDialog = true)) }
        haptics.confirm()
    }

    fun dismissStudioShareCodeDialog() {
        _uiState.update { it.copy(unifiedScreenStudio = it.unifiedScreenStudio.copy(showShareCodeDialog = false)) }
        haptics.back()
    }

    fun importStudioShareCode(rawCode: String): Boolean {
        val studio = _uiState.value.unifiedScreenStudio
        val decoded = LibraryScreenCustomizationConfig.fromShareCode(
            rawCode,
            studio.defaultConfigForActiveProfile
        ) ?: return false
        _uiState.update { state ->
            state.copy(
                unifiedScreenStudio = UnifiedScreenStudioReducer.updateActiveConfig(state.unifiedScreenStudio) { decoded }
                    .copy(showShareCodeDialog = false, statusBanner = "Imported Share Code")
            )
        }
        haptics.confirm()
        return true
    }

    fun saveUnifiedStudio(closeAfterSave: Boolean = true) {
        val studio = _uiState.value.unifiedScreenStudio
        stopStudioAutoSpin()
        viewModelScope.launch {
            if (studio.scope == LibraryScreenScope.CONSOLE_SCREEN) {
                preferencesDataSource.setConsoleScreenConfigs(studio.draftSingleConfig, studio.draftDualConfig)
            } else {
                preferencesDataSource.setGamesScreenConfigs(studio.draftSingleConfig, studio.draftDualConfig)
                preferencesDataSource.setGamesPerConsoleOverrides(studio.draftOverrides)
            }
            _uiState.update { state ->
                val nextStudio = if (closeAfterSave) {
                    UnifiedScreenStudioUiState()
                } else {
                    state.unifiedScreenStudio.copy(
                        savedSingleConfig = studio.draftSingleConfig,
                        savedDualConfig = studio.draftDualConfig,
                        savedOverrides = studio.draftOverrides,
                        showDiscardConfirm = false,
                        statusBanner = "Saved changes"
                    )
                }
                state.copy(
                    unifiedScreenStudio = nextStudio,
                    libraryCustomizationHub = state.libraryCustomizationHub.copy(
                        activeProfileSingleScreen = studio.activeProfileSingleScreen,
                        statusBanner = if (closeAfterSave) "Saved ${studio.scope.label}" else state.libraryCustomizationHub.statusBanner
                    )
                )
            }
            haptics.confirm()
        }
    }

    fun requestCloseUnifiedStudio() {
        val studio = _uiState.value.unifiedScreenStudio
        if (studio.hasUnsavedChanges) {
            _uiState.update { it.copy(unifiedScreenStudio = it.unifiedScreenStudio.copy(showDiscardConfirm = true)) }
            haptics.tick()
        } else {
            discardAndCloseUnifiedStudio()
        }
    }

    fun dismissStudioDiscardConfirm() {
        _uiState.update { it.copy(unifiedScreenStudio = it.unifiedScreenStudio.copy(showDiscardConfirm = false)) }
        haptics.back()
    }

    fun discardAndCloseUnifiedStudio() {
        stopStudioAutoSpin()
        _uiState.update { state ->
            state.copy(unifiedScreenStudio = UnifiedScreenStudioUiState())
        }
        haptics.back()
    }

    fun exportLayoutDefaultsLog() {
        val state = _uiState.value
        val activeStudio = state.unifiedScreenStudio.takeIf { it.isOpen }
        val activeModeLabel = dualScreenEngine.state.value.activeMode.name
        val appVersionLabel = "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})"
        val deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})"
        val timestampDisplay = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
            .format(java.util.Date())

        val report = LayoutDefaultsLogFormatter.formatSnapshot(
            preferences = state.preferences,
            studioDraft = activeStudio,
            activeDisplayModeLabel = activeModeLabel,
            appVersionLabel = appVersionLabel,
            deviceLabel = deviceLabel,
            timestampDisplay = timestampDisplay
        )

        viewModelScope.launch {
            val savedPath = runCatching {
                val recorder = developerLogRecorder
                if (recorder != null) {
                    recorder.writeLayoutDefaultsLog(report)
                } else {
                    val dir = appStorageManager.defaultLogsDir()
                    if (dir != null) {
                        val file = java.io.File(dir, LayoutDefaultsLogFormatter.LATEST_LOG_FILE_NAME)
                        file.writeText(report, Charsets.UTF_8)
                        "/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_LOGS}/${file.name}"
                    } else {
                        null
                    }
                }
            }.getOrNull()

            val copied = systemBridge.copyToClipboard("ArcDS Layout Defaults Log", report)
            val banner = when {
                savedPath != null && copied -> "Saved $savedPath (+ copied to clipboard)"
                savedPath != null -> "Saved $savedPath"
                copied -> "Layout log copied to clipboard (enable All Files Access for /ArcDS/logs/)"
                else -> "Could not write layout log"
            }

            _uiState.update { current ->
                current.copy(
                    libraryCustomizationHub = if (current.libraryCustomizationHub.isOpen) {
                        current.libraryCustomizationHub.copy(statusBanner = banner)
                    } else {
                        current.libraryCustomizationHub
                    },
                    unifiedScreenStudio = if (current.unifiedScreenStudio.isOpen) {
                        current.unifiedScreenStudio.copy(statusBanner = banner)
                    } else {
                        current.unifiedScreenStudio
                    }
                )
            }
            coordinator.postMessage(banner)
            haptics.confirm()
        }
    }

    private fun handleLibraryHubDirectionOrConfirm(command: ControllerCommand) {
        val hub = _uiState.value.libraryCustomizationHub
        if (hub.showResetAllConfirm) {
            when (command) {
                ControllerCommand.CONFIRM -> confirmResetAllLibraryCustomizations()
                ControllerCommand.BACK -> dismissResetAllLibraryCustomizations()
                else -> Unit
            }
            return
        }
        when (command) {
            ControllerCommand.MOVE_UP -> {
                _uiState.update { it.copy(libraryCustomizationHub = LibraryCustomizationHubReducer.moveFocus(it.libraryCustomizationHub, -1)) }
                haptics.tick()
            }
            ControllerCommand.MOVE_DOWN -> {
                _uiState.update { it.copy(libraryCustomizationHub = LibraryCustomizationHubReducer.moveFocus(it.libraryCustomizationHub, +1)) }
                haptics.tick()
            }
            ControllerCommand.MOVE_LEFT -> {
                _uiState.update { it.copy(libraryCustomizationHub = LibraryCustomizationHubReducer.adjustFocusedRow(it.libraryCustomizationHub, -1)) }
                haptics.tick()
            }
            ControllerCommand.MOVE_RIGHT -> {
                _uiState.update { it.copy(libraryCustomizationHub = LibraryCustomizationHubReducer.adjustFocusedRow(it.libraryCustomizationHub, +1)) }
                haptics.tick()
            }
            ControllerCommand.CONFIRM -> when (hub.focusedRow) {
                LibraryCustomizationHubRow.PROFILE_SWITCHER -> toggleHubProfile(!hub.activeProfileSingleScreen)
                LibraryCustomizationHubRow.CUSTOMIZE_CONSOLE_SCREEN -> openScreenStudio(LibraryScreenScope.CONSOLE_SCREEN)
                LibraryCustomizationHubRow.CUSTOMIZE_GAMES_SCREEN -> openScreenStudio(LibraryScreenScope.GAMES_SCREEN)
                LibraryCustomizationHubRow.UNIFIED_LOOK_BUNDLE -> applySelectedHubBundle()
                LibraryCustomizationHubRow.EXPORT_LAYOUT_LOG -> exportLayoutDefaultsLog()
                LibraryCustomizationHubRow.RESET_ALL -> requestResetAllLibraryCustomizations()
            }
            else -> Unit
        }
    }

    private fun handleLibraryHubSecondaryAction(command: ControllerCommand) {
        when (command) {
            ControllerCommand.PREV_HUB, ControllerCommand.RIGHT_STICK_LEFT, ControllerCommand.RIGHT_STICK_UP -> stepHubPreview(-1)
            ControllerCommand.NEXT_HUB, ControllerCommand.RIGHT_STICK_RIGHT, ControllerCommand.RIGHT_STICK_DOWN -> stepHubPreview(+1)
            ControllerCommand.ACTION_Y -> toggleHubDemoDeck()
            else -> Unit
        }
    }

    private fun handleUnifiedStudioDirectionOrConfirm(command: ControllerCommand) {
        val studio = _uiState.value.unifiedScreenStudio
        if (studio.showDiscardConfirm) {
            when (command) {
                ControllerCommand.CONFIRM -> saveUnifiedStudio(closeAfterSave = true)
                ControllerCommand.BACK -> dismissStudioDiscardConfirm()
                else -> Unit
            }
            return
        }
        if (studio.showShareCodeDialog) return

        when (command) {
            ControllerCommand.MOVE_UP -> {
                _uiState.update { it.copy(unifiedScreenStudio = UnifiedScreenStudioReducer.moveFocus(it.unifiedScreenStudio, -1)) }
                haptics.tick()
            }
            ControllerCommand.MOVE_DOWN -> {
                _uiState.update { it.copy(unifiedScreenStudio = UnifiedScreenStudioReducer.moveFocus(it.unifiedScreenStudio, +1)) }
                haptics.tick()
            }
            ControllerCommand.MOVE_LEFT -> {
                val row = studio.focusedRow ?: return
                adjustStudioRow(row, -1)
            }
            ControllerCommand.MOVE_RIGHT -> {
                val row = studio.focusedRow ?: return
                adjustStudioRow(row, +1)
            }
            ControllerCommand.CONFIRM -> {
                val row = studio.focusedRow ?: return
                when (row) {
                    ScreenStudioRow.CLEAR_CONSOLE_OVERRIDE -> clearStudioConsoleOverride()
                    ScreenStudioRow.COPY_TO_OTHER_PROFILE -> copyStudioToOtherProfile()
                    ScreenStudioRow.COPY_FROM_OTHER_SCREEN -> copyStyleFromOtherScreen()
                    ScreenStudioRow.SHARE_CODE_TOOL -> openStudioShareCodeDialog()
                    ScreenStudioRow.EXPORT_LAYOUT_LOG -> exportLayoutDefaultsLog()
                    ScreenStudioRow.RESET_SCREEN_DEFAULTS -> resetActiveStudioToDefaults()
                    ScreenStudioRow.CUSTOM_SLOT_1 -> if (studio.customSlots.getOrNull(0) != null) loadStudioCustomSlot(0) else saveStudioCustomSlot(0)
                    ScreenStudioRow.CUSTOM_SLOT_2 -> if (studio.customSlots.getOrNull(1) != null) loadStudioCustomSlot(1) else saveStudioCustomSlot(1)
                    ScreenStudioRow.CUSTOM_SLOT_3 -> if (studio.customSlots.getOrNull(2) != null) loadStudioCustomSlot(2) else saveStudioCustomSlot(2)
                    else -> adjustStudioRow(row, +1)
                }
            }
            else -> Unit
        }
    }

    private fun handleUnifiedStudioSecondaryAction(command: ControllerCommand) {
        when (command) {
            ControllerCommand.PREV_HUB -> stepStudioTab(-1)
            ControllerCommand.NEXT_HUB -> stepStudioTab(+1)
            ControllerCommand.RIGHT_STICK_LEFT, ControllerCommand.RIGHT_STICK_UP -> stepStudioPreview(-1)
            ControllerCommand.RIGHT_STICK_RIGHT, ControllerCommand.RIGHT_STICK_DOWN -> stepStudioPreview(+1)
            ControllerCommand.ACTION_X, ControllerCommand.HOLD_ACTION_X -> toggleStudioCompareSaved()
            ControllerCommand.ACTION_Y -> resetFocusedStudioRow()
            ControllerCommand.TRIGGER_L2 -> toggleStudioModifiedOnly()
            ControllerCommand.TRIGGER_R2 -> saveUnifiedStudio(closeAfterSave = false)
            else -> Unit
        }
    }

    private data class CombinedSettingsData(
        val prefs: LauncherPreferences,
        val display: DisplayEnvironmentState,
        val status: SystemStatusSnapshot,
        val updateState: UpdateFlowState
    )
}
