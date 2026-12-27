package com.kvn92.androidfrontend.viewmodel

import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.BuildConfig
import com.kvn92.androidfrontend.core.cache.ArtworkDiskCache
import com.kvn92.androidfrontend.core.cache.GridThumbnailCache
import com.kvn92.androidfrontend.core.di.RemoteServicesRegistry
import com.kvn92.androidfrontend.core.display.DisplayEnvironmentState
import com.kvn92.androidfrontend.core.display.DualScreenEngine
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.core.system.AppStorageManager
import com.kvn92.androidfrontend.core.system.ChangelogParser
import com.kvn92.androidfrontend.core.system.DetectedRetroArchBuild
import com.kvn92.androidfrontend.core.system.DeveloperLogRecorder
import com.kvn92.androidfrontend.core.system.PerformanceTelemetryRecorder
import com.kvn92.androidfrontend.core.system.EmulatorCyclingPolicy
import com.kvn92.androidfrontend.core.system.EmulatorLaunchMeta
import com.kvn92.androidfrontend.core.system.EmulatorLauncher
import com.kvn92.androidfrontend.core.system.EmulatorOptimizationMode
import com.kvn92.androidfrontend.core.system.EmulatorPresetCatalog
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.core.system.LauncherBackupManager
import com.kvn92.androidfrontend.core.system.ObtainiumPackEntry
import com.kvn92.androidfrontend.core.system.ObtainiumPackParser
import com.kvn92.androidfrontend.core.system.ObtainiumPackSyncService
import com.kvn92.androidfrontend.core.system.SafRomScanner
import com.kvn92.androidfrontend.core.system.SaveFolderRegistryCodec
import com.kvn92.androidfrontend.core.system.SaveSnapshotManager
import com.kvn92.androidfrontend.core.system.StorageUriUtils
import com.kvn92.androidfrontend.core.system.SystemStatusSnapshot
import com.kvn92.androidfrontend.core.system.VideoSnapResolver
import com.kvn92.androidfrontend.data.local.LauncherPreferences
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.ConsoleDao
import com.kvn92.androidfrontend.data.local.dao.EmulatorProfileDao
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.entity.EmulatorProfileEntity
import com.kvn92.androidfrontend.data.local.entity.toModel
import com.kvn92.androidfrontend.data.model.ActiveScreenMode
import com.kvn92.androidfrontend.data.model.AnimatedBackgroundStyle
import com.kvn92.androidfrontend.data.model.AppLaunchScreen
import com.kvn92.androidfrontend.data.model.AppStorageState
import com.kvn92.androidfrontend.data.model.BulkScrapeQueueState
import com.kvn92.androidfrontend.data.model.ButtonGlyphStyle
import com.kvn92.androidfrontend.data.model.CompanionGameDimMode
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.DeveloperLogEntry
import com.kvn92.androidfrontend.data.model.DeveloperLogFormatter
import com.kvn92.androidfrontend.data.model.DeveloperLogSeverity
import com.kvn92.androidfrontend.data.model.EmulatorProfile
import com.kvn92.androidfrontend.data.model.PerformanceHealthStatus
import com.kvn92.androidfrontend.data.model.PerformanceTelemetrySnapshot
import com.kvn92.androidfrontend.data.model.FloatingPromptMode
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LayoutDensityPreset
import com.kvn92.androidfrontend.data.model.PermissionsReadinessResolver
import com.kvn92.androidfrontend.data.model.PermissionsReadinessSnapshot
import com.kvn92.androidfrontend.data.model.RomDownloadTarget
import com.kvn92.androidfrontend.data.model.SaveFolderEntry
import com.kvn92.androidfrontend.data.model.ScrapeQueueMode
import com.kvn92.androidfrontend.data.model.ScreenModePreference
import com.kvn92.androidfrontend.data.model.SettingsPaneFocus
import com.kvn92.androidfrontend.data.model.UiSoundPack
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.androidfrontend.data.remote.impl.GitHubAppUpdater
import com.kvn92.androidfrontend.data.remote.impl.HttpRetroAchievementsClient
import com.kvn92.androidfrontend.data.remote.impl.HttpRommClient
import com.kvn92.androidfrontend.data.remote.impl.LayeredArtworkScraper
import com.kvn92.androidfrontend.data.remote.impl.UpdateFlowState
import com.kvn92.androidfrontend.data.remote.impl.mergeOnto
import kotlinx.coroutines.Dispatchers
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
import java.io.File
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

enum class SettingsRow(val title: String) {
    SCREEN_MODE("Display Mode"),
    IMMERSIVE_MODE("Immersive Full-Screen Mode"),
    APP_LAUNCH_SCREEN("Default Android App Screen"),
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
    SCREENSCRAPER_ACCOUNT("ScreenScraper Account"),
    STEAMGRIDDB_KEY("SteamGridDB API Key"),
    CLEAR_ARTWORK_CACHE("Clear Offline Artwork Cache"),
    BACKUP_EXPORT("Export Backup (JSON)"),
    BACKUP_RESTORE("Restore Backup (JSON)"),
    SAVE_FOLDERS("Emulator Save Folders"),
    SAVE_SNAPSHOT_EXPORT("Export Save Snapshot (ZIP)"),
    SAVE_SNAPSHOT_RESTORE("Restore Save Snapshot (ZIP)"),
    THEME_PACK("Console Theme Pack"),
    ANIMATED_BACKGROUND("Animated Background"),
    REDUCE_MOTION("Reduce Motion"),
    FLOATING_PROMPTS("Floating Button Prompts"),
    CUSTOM_WALLPAPER("Fallback Wallpaper"),
    UI_SOUND_PACK("UI Sound Pack"),
    UI_SFX_VOLUME("UI SFX Volume"),
    AMBIENT_BGM("Ambient Background Music"),
    AMBIENT_BGM_VOLUME("Ambient BGM Volume"),
    AMBIENT_BGM_FOLDER("Ambient Music Folder"),
    PERMISSIONS_CHECKLIST("Permissions & Readiness"),
    CHECK_UPDATES("Check for App Updates"),
    WHATS_NEW("What's New (Changelog)"),
    ARTWORK_CREDITS("Artwork & Open-Source Credits"),
    BUTTON_GLYPH_STYLE("Button Glyph Style"),
    SWAP_FACE_BUTTONS("Swap A/B & X/Y Buttons"),
    HAPTICS_INTENSITY("Vibration Strength"),
    SHOW_LIBRARY_ALL_FOLDER("Show 'All' Folder"),
    SHOW_LIBRARY_RECENT_FOLDER("Show 'Recent' Folder"),
    SHOW_LIBRARY_FAVOURITES_FOLDER("Show 'Favourites' Folder"),
    DEVELOPER_VIEW_LOGS("Crashes, Errors & Performance"),
    DEVELOPER_COPY_PERFORMANCE("Copy Performance Report"),
    DEVELOPER_COPY_LATEST("Copy Latest Issue"),
    DEVELOPER_EXPORT_LOGS("Write Logs to Root Folder"),
    DEVELOPER_CLEAR_LOGS("Clear Recorded Logs")
}

enum class SettingsSubSectionId {
    APPEARANCE,
    AUDIO,
    DISPLAY,
    CONTROLS,
    LIBRARY_FOLDERS,
    ROM_FOLDERS_SCANNING,
    ARTWORK_SCRAPING,
    EMULATORS,
    ONLINE_SERVICES,
    LAUNCHER_CONFIG,
    SAVE_SNAPSHOTS,
    SYSTEM_UPDATES,
    DEVELOPER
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
                    SettingsRow.CUSTOM_WALLPAPER,
                    SettingsRow.REDUCE_MOTION
                )
            )
        )
    ),
    AUDIO(
        label = "Audio",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.AUDIO,
                title = "Audio",
                rows = listOf(
                    SettingsRow.UI_SOUND_PACK,
                    SettingsRow.UI_SFX_VOLUME,
                    SettingsRow.AMBIENT_BGM,
                    SettingsRow.AMBIENT_BGM_VOLUME,
                    SettingsRow.AMBIENT_BGM_FOLDER
                )
            )
        )
    ),
    DISPLAY(
        label = "Display",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.DISPLAY,
                title = "Display",
                rows = listOf(
                    SettingsRow.SCREEN_MODE,
                    SettingsRow.IMMERSIVE_MODE,
                    SettingsRow.APP_LAUNCH_SCREEN,
                    SettingsRow.COMPANION_GAME_DIM
                )
            )
        )
    ),
    CONTROLS(
        label = "Controls",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.CONTROLS,
                title = "Controls",
                rows = listOf(
                    SettingsRow.BUTTON_GLYPH_STYLE,
                    SettingsRow.SWAP_FACE_BUTTONS,
                    SettingsRow.FLOATING_PROMPTS,
                    SettingsRow.HAPTICS_INTENSITY
                )
            )
        )
    ),
    LIBRARY(
        label = "Library",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.LIBRARY_FOLDERS,
                title = "Library Folders",
                rows = listOf(
                    SettingsRow.SHOW_LIBRARY_ALL_FOLDER,
                    SettingsRow.SHOW_LIBRARY_RECENT_FOLDER,
                    SettingsRow.SHOW_LIBRARY_FAVOURITES_FOLDER
                )
            ),
            SettingsSubSection(
                id = SettingsSubSectionId.ROM_FOLDERS_SCANNING,
                title = "ROM Folders & Scanning",
                rows = listOf(
                    SettingsRow.ROM_FOLDER,
                    SettingsRow.SECONDARY_ROM_FOLDER,
                    SettingsRow.ROM_DOWNLOAD_TARGET,
                    SettingsRow.SCAN_ROMS
                )
            )
        )
    ),
    ARTWORK_SCRAPING(
        label = "Artwork & Scraping",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.ARTWORK_SCRAPING,
                title = "Artwork & Scraping",
                rows = listOf(
                    SettingsRow.ARTWORK_FOLDER,
                    SettingsRow.SCRAPE_ARTWORK,
                    SettingsRow.SCREENSCRAPER_ACCOUNT,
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
                id = SettingsSubSectionId.EMULATORS,
                title = "Emulators",
                rows = listOf(
                    SettingsRow.EMULATOR_PROFILES
                )
            )
        )
    ),
    ONLINE_SERVICES(
        label = "Online Services",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.ONLINE_SERVICES,
                title = "Online Services",
                rows = listOf(
                    SettingsRow.ROMM_SERVER,
                    SettingsRow.RETRO_ACHIEVEMENTS
                )
            )
        )
    ),
    BACKUPS_SAVES(
        label = "Backups & Saves",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.LAUNCHER_CONFIG,
                title = "Launcher Configuration",
                rows = listOf(
                    SettingsRow.BACKUP_EXPORT,
                    SettingsRow.BACKUP_RESTORE
                )
            ),
            SettingsSubSection(
                id = SettingsSubSectionId.SAVE_SNAPSHOTS,
                title = "Emulator Save Snapshots",
                rows = listOf(
                    SettingsRow.SAVE_FOLDERS,
                    SettingsRow.SAVE_SNAPSHOT_EXPORT,
                    SettingsRow.SAVE_SNAPSHOT_RESTORE
                )
            )
        )
    ),
    SYSTEM_UPDATES(
        label = "System & Updates",
        sections = listOf(
            SettingsSubSection(
                id = SettingsSubSectionId.SYSTEM_UPDATES,
                title = "System & Updates",
                rows = listOf(
                    SettingsRow.PERMISSIONS_CHECKLIST,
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
                title = "Developer Diagnostics",
                rows = listOf(
                    SettingsRow.DEVELOPER_VIEW_LOGS,
                    SettingsRow.DEVELOPER_COPY_PERFORMANCE,
                    SettingsRow.DEVELOPER_COPY_LATEST,
                    SettingsRow.DEVELOPER_EXPORT_LOGS,
                    SettingsRow.DEVELOPER_CLEAR_LOGS
                )
            )
        )
    );

    val rows: List<SettingsRow>
        get() = sections.flatMap { it.rows }

    fun visibleSections(hasRemovableSdCard: Boolean): List<SettingsSubSection> =
        if (hasRemovableSdCard) {
            sections
        } else {
            sections.mapNotNull { section ->
                val filtered = section.rows.filterNot { it in SD_CARD_ONLY_ROWS }
                if (filtered.isEmpty()) null else section.copy(rows = filtered)
            }
        }

    fun visibleRows(hasRemovableSdCard: Boolean): List<SettingsRow> =
        visibleSections(hasRemovableSdCard).flatMap { it.rows }

    companion object {
        val SD_CARD_ONLY_ROWS: Set<SettingsRow> = setOf(
            SettingsRow.SECONDARY_ROM_FOLDER,
            SettingsRow.ROM_DOWNLOAD_TARGET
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
    val isFromObtainiumRefresh: Boolean = false
)

data class ConsoleEmulatorAssignment(
    val consoleId: String,
    val consoleName: String,
    val shortName: String,
    val selectedProfileId: String,
    val selectedEmulatorName: String,
    val isInstalled: Boolean,
    val availableOptions: List<EmulatorOptionUi>
) {
    val standaloneOptions: List<EmulatorOptionUi>
        get() = availableOptions.filter { !it.isRetroArchCore }

    val retroArchCoreOptions: List<EmulatorOptionUi>
        get() = availableOptions.filter { it.isRetroArchCore }
}

sealed interface SettingsUiEffect {
    data object RequestDefaultHomeRole : SettingsUiEffect
    data object RequestAllFilesStorageAccess : SettingsUiEffect
    data class LaunchSafFolderPicker(val initialUri: String? = null) : SettingsUiEffect
    data class LaunchSecondaryRomFolderPicker(val initialUri: String? = null) : SettingsUiEffect
    data object LaunchArtworkFolderPicker : SettingsUiEffect
    data object OpenUnknownSourcesSettings : SettingsUiEffect
    data class LaunchBackupExport(val suggestedFileName: String) : SettingsUiEffect
    data object LaunchBackupImport : SettingsUiEffect
    data object LaunchSaveFolderPicker : SettingsUiEffect
    data class LaunchSaveSnapshotExport(val suggestedFileName: String) : SettingsUiEffect
    data object LaunchSaveSnapshotRestore : SettingsUiEffect
    data object LaunchCustomWallpaperPicker : SettingsUiEffect
    data object LaunchAmbientBgmFolderPicker : SettingsUiEffect
}

data class SettingsUiState(
    val preferences: LauncherPreferences = LauncherPreferences(),
    val storageState: AppStorageState = AppStorageState(),
    val displayState: DisplayEnvironmentState = DisplayEnvironmentState(),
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
    val backupStatus: String = "",
    val saveSnapshotStatus: String = "",
    val saveFolders: List<SaveFolderEntry> = emptyList(),
    val isScrapingArtwork: Boolean = false,
    val artworkStatus: String = "",
    val artworkCacheLabel: String = "0 cached",
    val scrapeQueueState: BulkScrapeQueueState = BulkScrapeQueueState(),
    val updateState: UpdateFlowState = UpdateFlowState.Idle,
    val consoleEmulatorRows: List<ConsoleEmulatorAssignment> = emptyList(),
    val customEmulators: List<EmulatorProfile> = emptyList(),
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
    val emulatorFilterTab: EmulatorFilterTab = EmulatorFilterTab.ALL,
    val showScreenScraperDialog: Boolean = false,
    val showSteamGridKeyDialog: Boolean = false,
    val showRommDialog: Boolean = false,
    val showRaDialog: Boolean = false,
    val showScraperQueueModal: Boolean = false,
    val showSaveFoldersModal: Boolean = false,
    val showWallpaperModal: Boolean = false,
    val showCreditsModal: Boolean = false,
    val showDeveloperLogsModal: Boolean = false,
    val developerLogs: List<DeveloperLogEntry> = emptyList(),
    val performanceSnapshot: PerformanceTelemetrySnapshot = PerformanceTelemetrySnapshot(),
    val developerLogFolderDisplay: String = "/ConsoleFrontEnd/logs",
    val developerLogStatus: String = "",
    val pendingFolderResetRow: SettingsRow? = null,
    val pendingFolderResetFocusedIndex: Int = 0
) {
    val focusedRow: SettingsRow
        get() = SettingsRow.entries.getOrElse(focusedIndex) { SettingsRow.THEME_PACK }

    val hasFocusedCustomFolderOverride: Boolean
        get() = when (focusedRow) {
            SettingsRow.ROM_FOLDER -> !preferences.romRootFolderUri.isNullOrBlank()
            SettingsRow.SECONDARY_ROM_FOLDER -> !preferences.secondaryRomFolderUri.isNullOrBlank()
            SettingsRow.ARTWORK_FOLDER -> !preferences.artworkFolderUri.isNullOrBlank()
            SettingsRow.AMBIENT_BGM_FOLDER -> !preferences.ambientBgmFolderUri.isNullOrBlank()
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
            showScreenScraperDialog || showSteamGridKeyDialog || showRommDialog ||
            showRaDialog || showScraperQueueModal || showSaveFoldersModal || showWallpaperModal ||
            showCreditsModal || showDeveloperLogsModal || pendingFolderResetRow != null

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
    private val changelogProvider: () -> String
) : ViewModel(), HubInputHandler {

    private val _uiState = MutableStateFlow(
        SettingsUiState(pass2ServicesConnected = remoteServices.connectedCount)
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<SettingsUiEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<SettingsUiEffect> = _effects.asSharedFlow()

    private val _subPageCommands = MutableSharedFlow<ControllerCommand>(extraBufferCapacity = 16)
    val subPageCommands: SharedFlow<ControllerCommand> = _subPageCommands.asSharedFlow()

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

        viewModelScope.launch {
            appStorageManager.storageState.collect { storage ->
                _uiState.update { current ->
                    val visibleRows = current.selectedCategory.visibleRows(storage.hasRemovableSdCard)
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
                    val folders = SaveFolderRegistryCodec.decode(data.prefs.saveFolderEntriesJson)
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
                            data.display.needsOverlayPermissionPrompt
                    )
                    coordinator.updateVisiblePermissions(readiness.items.map { it.id })
                    current.copy(
                        preferences = data.prefs,
                        displayState = data.display,
                        systemStatus = data.status,
                        permissionsReadiness = readiness,
                        pass2ServicesConnected = remoteServices.connectedCount,
                        updateState = data.updateState,
                        saveFolders = folders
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
                    _uiState.update { it.copy(performanceSnapshot = snap) }
                }
            }
        }

        refreshArtworkCacheStats()
    }

    override fun onHubActivated() {
        if (!_uiState.value.hasOpenModal) {
            _uiState.update { it.copy(paneFocus = SettingsPaneFocus.RAIL) }
        }
        systemBridge.refreshStatus()
        dualScreenEngine.refreshOverlayPermission()
        refreshArtworkCacheStats()
        publishCurrentFocus()
    }

    override fun onBack(): Boolean {
        val state = _uiState.value
        if (state.pendingFolderResetRow != null) {
            dismissFolderResetDialog()
            return true
        }
        if (state.showScraperQueueModal) {
            dismissScraperQueueModal()
            return true
        }
        if (state.showSaveFoldersModal) {
            dismissSaveFoldersModal()
            return true
        }
        if (state.showWallpaperModal) {
            dismissWallpaperModal()
            return true
        }
        if (state.showCreditsModal) {
            dismissCreditsModal()
            return true
        }
        if (state.showDeveloperLogsModal) {
            dismissDeveloperLogsModal()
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
            if (state.emulatorPaneFocus == EmulatorProfilesPaneFocus.CORES) {
                _uiState.update { it.copy(emulatorPaneFocus = EmulatorProfilesPaneFocus.CONSOLES) }
                return true
            }
            dismissEmulatorDialog()
            return true
        }
        if (state.showScreenScraperDialog) {
            dismissScreenScraperDialog()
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
        if (state.pendingFolderResetRow != null) {
            handleFolderResetDialogCommand(command)
            return
        }
        if (state.showCustomEmulatorDialog || state.showScreenScraperDialog || state.showSteamGridKeyDialog ||
            state.showRommDialog || state.showRaDialog || state.showScraperQueueModal ||
            state.showSaveFoldersModal || state.showWallpaperModal || state.showCreditsModal ||
            state.showDeveloperLogsModal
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
                    if (state.selectedCategory == SettingsCategory.EMULATORS) {
                        _uiState.update {
                            it.copy(
                                showEmulatorDialog = true,
                                paneFocus = SettingsPaneFocus.RAIL,
                                focusedIndex = SettingsRow.EMULATOR_PROFILES.ordinal
                            )
                        }
                        haptics.confirm()
                    } else {
                        _uiState.update { current ->
                            val catRows = current.selectedCategory.visibleRows(current.storageState.hasRemovableSdCard)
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
                ControllerCommand.MOVE_RIGHT -> {
                    if (state.selectedCategory == SettingsCategory.EMULATORS) {
                        _uiState.update {
                            it.copy(
                                showEmulatorDialog = true,
                                paneFocus = SettingsPaneFocus.RAIL,
                                focusedIndex = SettingsRow.EMULATOR_PROFILES.ordinal
                            )
                        }
                        haptics.confirm()
                    } else {
                        haptics.boundaryThud()
                    }
                }
                ControllerCommand.MOVE_LEFT -> haptics.boundaryThud()
                else -> Unit
            }
            return
        }

        val catRows = state.selectedCategory.visibleRows(state.storageState.hasRemovableSdCard)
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
                current.copy(
                    selectedCategory = category,
                    focusedIndex = SettingsRow.EMULATOR_PROFILES.ordinal,
                    paneFocus = SettingsPaneFocus.RAIL,
                    showEmulatorDialog = true
                )
            }
            haptics.confirm()
            publishCurrentFocus()
            return
        }
        _uiState.update { current ->
            val visibleRows = category.visibleRows(current.storageState.hasRemovableSdCard)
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
            val visibleRows = nextCategory.visibleRows(current.storageState.hasRemovableSdCard)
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
            SettingsRow.APP_LAUNCH_SCREEN -> cycleDefaultAppLaunchScreen()
            SettingsRow.COMPANION_GAME_DIM -> cycleCompanionGameDimMode(forward)
            SettingsRow.THEME_PACK -> cycleThemePack(forward)
            SettingsRow.ANIMATED_BACKGROUND -> cycleAnimatedBackground(forward)
            SettingsRow.FLOATING_PROMPTS -> cycleFloatingPromptMode(forward)
            SettingsRow.UI_SOUND_PACK -> cycleUiSoundPack(forward)
            SettingsRow.UI_SFX_VOLUME -> setUiSfxVolume(_uiState.value.preferences.uiSfxVolume + delta)
            SettingsRow.AMBIENT_BGM_VOLUME -> setAmbientBgmVolume(_uiState.value.preferences.ambientBgmVolume + delta)
            SettingsRow.ROM_DOWNLOAD_TARGET -> toggleRomDownloadTarget()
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
            else -> haptics.boundaryThud()
        }
    }

    override fun onSecondaryAction(command: ControllerCommand) {
        val state = _uiState.value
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
        if (state.showCustomEmulatorDialog || state.showScreenScraperDialog || state.showSteamGridKeyDialog ||
            state.showRommDialog || state.showRaDialog || state.showScraperQueueModal ||
            state.showSaveFoldersModal || state.showWallpaperModal || state.showCreditsModal ||
            state.showDeveloperLogsModal
        ) {
            when (command) {
                ControllerCommand.PREV_HUB,
                ControllerCommand.NEXT_HUB -> _subPageCommands.tryEmit(command)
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

        val catRows = state.selectedCategory.visibleRows(state.storageState.hasRemovableSdCard)
        when (command) {
            ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
            ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
            ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
            ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
            ControllerCommand.LEFT_STICK_CLICK -> if (state.paneFocus == SettingsPaneFocus.CONTENT) jumpTo(catRows.first().ordinal)
            ControllerCommand.RIGHT_STICK_CLICK -> if (state.paneFocus == SettingsPaneFocus.CONTENT) jumpTo(catRows.last().ordinal)
            ControllerCommand.PREV_HUB -> cycleCategory(forward = false)
            ControllerCommand.NEXT_HUB -> cycleCategory(forward = true)
            ControllerCommand.TRIGGER_L2 -> if (state.paneFocus == SettingsPaneFocus.CONTENT) jumpTo(catRows.first().ordinal)
            ControllerCommand.TRIGGER_R2 -> if (state.paneFocus == SettingsPaneFocus.CONTENT) jumpTo(catRows.last().ordinal)
            ControllerCommand.ACTION_X -> {
                val focusedRow = state.focusedRow
                if (state.paneFocus == SettingsPaneFocus.CONTENT && hasCustomFolderOverride(focusedRow)) {
                    requestResetCustomFolder(focusedRow)
                } else {
                    cycleScreenMode(forward = true)
                }
            }
            ControllerCommand.ACTION_Y -> haptics.boundaryThud()
            else -> Unit
        }
    }

    private fun hasCustomFolderOverride(row: SettingsRow): Boolean {
        val prefs = _uiState.value.preferences
        return when (row) {
            SettingsRow.ROM_FOLDER -> !prefs.romRootFolderUri.isNullOrBlank()
            SettingsRow.SECONDARY_ROM_FOLDER -> !prefs.secondaryRomFolderUri.isNullOrBlank()
            SettingsRow.ARTWORK_FOLDER -> !prefs.artworkFolderUri.isNullOrBlank()
            SettingsRow.AMBIENT_BGM_FOLDER -> !prefs.ambientBgmFolderUri.isNullOrBlank()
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

    fun focusEmulatorConsole(index: Int, enterCoresPane: Boolean = false) {
        val rows = _uiState.value.filteredEmulatorRows
        if (rows.isEmpty()) return
        val safeIdx = index.coerceIn(0, rows.lastIndex)
        val selectedRow = rows[safeIdx]
        val activeOptIdx = selectedRow.availableOptions
            .indexOfFirst { it.profileId == selectedRow.selectedProfileId }
            .coerceAtLeast(0)
        _uiState.update {
            it.copy(
                emulatorDialogFocusedIndex = safeIdx,
                emulatorCoreFocusedIndex = activeOptIdx,
                emulatorPaneFocus = if (enterCoresPane && selectedRow.availableOptions.isNotEmpty()) {
                    EmulatorProfilesPaneFocus.CORES
                } else {
                    EmulatorProfilesPaneFocus.CONSOLES
                }
            )
        }
        haptics.tick()
    }

    fun selectEmulatorForConsole(consoleId: String, profileId: String) {
        val row = _uiState.value.consoleEmulatorRows.firstOrNull { it.consoleId == consoleId } ?: return
        val optIdx = row.availableOptions.indexOfFirst { it.profileId == profileId }
        if (optIdx < 0) return
        val option = row.availableOptions[optIdx]
        _uiState.update {
            it.copy(
                emulatorPaneFocus = EmulatorProfilesPaneFocus.CORES,
                emulatorCoreFocusedIndex = optIdx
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

    private fun handleEmulatorSecondaryActionY() {
        val state = _uiState.value
        val activeRow = state.consoleEmulatorRows.getOrNull(state.emulatorDialogFocusedIndex) ?: return
        if (state.emulatorPaneFocus == EmulatorProfilesPaneFocus.CORES) {
            val focusedOpt = activeRow.availableOptions.getOrNull(state.emulatorCoreFocusedIndex)
            if (focusedOpt != null && !focusedOpt.isInstalled && !focusedOpt.downloadUrl.isNullOrBlank()) {
                openGetEmulatorLink(focusedOpt)
                return
            }
        }
        refreshObtainiumEmulationPack()
    }

    private fun handleEmulatorSecondaryActionX() {
        val state = _uiState.value
        if (state.emulatorPaneFocus != EmulatorProfilesPaneFocus.CORES) return
        val activeRow = state.consoleEmulatorRows.getOrNull(state.emulatorDialogFocusedIndex) ?: return
        val focusedOpt = activeRow.availableOptions.getOrNull(state.emulatorCoreFocusedIndex) ?: return
        if (focusedOpt.isCustom) {
            removeCustomEmulatorForConsole(activeRow.consoleId, focusedOpt.profileId)
        } else {
            haptics.boundaryThud()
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
            EmulatorProfilesPaneFocus.CONSOLES -> when (command) {
                ControllerCommand.MOVE_UP -> {
                    val next = (consoleIdx - 1).coerceAtLeast(0)
                    if (next == consoleIdx) {
                        haptics.boundaryThud()
                    } else {
                        val nextRow = rows[next]
                        val activeOptIdx = nextRow.availableOptions
                            .indexOfFirst { it.profileId == nextRow.selectedProfileId }
                            .coerceAtLeast(0)
                        haptics.tick()
                        _uiState.update {
                            it.copy(
                                emulatorDialogFocusedIndex = next,
                                emulatorCoreFocusedIndex = activeOptIdx
                            )
                        }
                    }
                }
                ControllerCommand.MOVE_DOWN -> {
                    val next = (consoleIdx + 1).coerceAtMost(rows.lastIndex)
                    if (next == consoleIdx) {
                        haptics.boundaryThud()
                    } else {
                        val nextRow = rows[next]
                        val activeOptIdx = nextRow.availableOptions
                            .indexOfFirst { it.profileId == nextRow.selectedProfileId }
                            .coerceAtLeast(0)
                        haptics.tick()
                        _uiState.update {
                            it.copy(
                                emulatorDialogFocusedIndex = next,
                                emulatorCoreFocusedIndex = activeOptIdx
                            )
                        }
                    }
                }
                ControllerCommand.MOVE_RIGHT,
                ControllerCommand.CONFIRM -> {
                    val activeOptIdx = options
                        .indexOfFirst { it.profileId == activeRow.selectedProfileId }
                        .coerceAtLeast(0)
                        .coerceAtMost(pickAppIndex)
                    haptics.tick()
                    _uiState.update {
                        it.copy(
                            emulatorPaneFocus = EmulatorProfilesPaneFocus.CORES,
                            emulatorCoreFocusedIndex = activeOptIdx
                        )
                    }
                }
                ControllerCommand.MOVE_LEFT -> haptics.boundaryThud()
                ControllerCommand.BACK -> dismissEmulatorDialog()
                else -> Unit
            }

            EmulatorProfilesPaneFocus.CORES -> {
                val coreIdx = state.emulatorCoreFocusedIndex.coerceIn(0, pickAppIndex)
                when (command) {
                    ControllerCommand.MOVE_UP -> {
                        val next = (coreIdx - 1).coerceAtLeast(0)
                        if (next == coreIdx) haptics.boundaryThud() else haptics.tick()
                        _uiState.update { it.copy(emulatorCoreFocusedIndex = next) }
                    }
                    ControllerCommand.MOVE_DOWN -> {
                        val next = (coreIdx + 1).coerceAtMost(pickAppIndex)
                        if (next == coreIdx) haptics.boundaryThud() else haptics.tick()
                        _uiState.update { it.copy(emulatorCoreFocusedIndex = next) }
                    }
                    ControllerCommand.MOVE_LEFT,
                    ControllerCommand.BACK -> {
                        haptics.back()
                        _uiState.update { it.copy(emulatorPaneFocus = EmulatorProfilesPaneFocus.CONSOLES) }
                    }
                    ControllerCommand.MOVE_RIGHT -> haptics.boundaryThud()
                    ControllerCommand.CONFIRM -> {
                        if (coreIdx == pickAppIndex) {
                            openAppPickerForConsole(activeRow.consoleId)
                        } else {
                            selectEmulatorForConsole(activeRow.consoleId, options[coreIdx].profileId)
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
            SettingsRow.IMMERSIVE_MODE -> toggleImmersiveMode()
            SettingsRow.APP_LAUNCH_SCREEN -> cycleDefaultAppLaunchScreen()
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
            SettingsRow.EMULATOR_PROFILES -> _uiState.update { it.copy(showEmulatorDialog = true) }
            SettingsRow.ROMM_SERVER -> _uiState.update { it.copy(showRommDialog = true) }
            SettingsRow.RETRO_ACHIEVEMENTS -> _uiState.update { it.copy(showRaDialog = true) }
            SettingsRow.SCRAPE_ARTWORK -> _uiState.update { it.copy(showScraperQueueModal = true) }
            SettingsRow.SCREENSCRAPER_ACCOUNT -> _uiState.update { it.copy(showScreenScraperDialog = true) }
            SettingsRow.STEAMGRIDDB_KEY -> _uiState.update { it.copy(showSteamGridKeyDialog = true) }
            SettingsRow.CLEAR_ARTWORK_CACHE -> clearArtworkCache()
            SettingsRow.BACKUP_EXPORT -> exportBackupDefaultOrPicker()
            SettingsRow.BACKUP_RESTORE -> _effects.tryEmit(SettingsUiEffect.LaunchBackupImport)
            SettingsRow.SAVE_FOLDERS -> _uiState.update { it.copy(showSaveFoldersModal = true) }
            SettingsRow.SAVE_SNAPSHOT_EXPORT -> requestExportSaveSnapshot()
            SettingsRow.SAVE_SNAPSHOT_RESTORE -> _effects.tryEmit(SettingsUiEffect.LaunchSaveSnapshotRestore)
            SettingsRow.THEME_PACK -> cycleThemePack(forward = true)
            SettingsRow.ANIMATED_BACKGROUND -> cycleAnimatedBackground(forward = true)
            SettingsRow.REDUCE_MOTION -> toggleReduceMotion()
            SettingsRow.FLOATING_PROMPTS -> cycleFloatingPromptMode(forward = true)
            SettingsRow.CUSTOM_WALLPAPER -> _uiState.update { it.copy(showWallpaperModal = true) }
            SettingsRow.UI_SOUND_PACK -> cycleUiSoundPack(forward = true)
            SettingsRow.UI_SFX_VOLUME -> setUiSfxVolume(
                if (_uiState.value.preferences.uiSfxVolume >= 0.99f) 0.2f else _uiState.value.preferences.uiSfxVolume + 0.2f
            )
            SettingsRow.AMBIENT_BGM -> toggleAmbientBgm()
            SettingsRow.AMBIENT_BGM_VOLUME -> setAmbientBgmVolume(
                if (_uiState.value.preferences.ambientBgmVolume >= 0.99f) 0.1f else _uiState.value.preferences.ambientBgmVolume + 0.15f
            )
            SettingsRow.AMBIENT_BGM_FOLDER -> _effects.tryEmit(SettingsUiEffect.LaunchAmbientBgmFolderPicker)
            SettingsRow.PERMISSIONS_CHECKLIST -> coordinator.openPermissionsChecklist(firstRun = false)
            SettingsRow.CHECK_UPDATES -> handleCheckOrInstallUpdate()
            SettingsRow.WHATS_NEW -> openWhatsNew()
            SettingsRow.ARTWORK_CREDITS -> _uiState.update { it.copy(showCreditsModal = true) }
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
            SettingsRow.SHOW_LIBRARY_ALL_FOLDER -> {
                val next = !_uiState.value.preferences.showLibraryAllFolder
                viewModelScope.launch { preferencesDataSource.setShowLibraryAllFolder(next) }
            }
            SettingsRow.SHOW_LIBRARY_RECENT_FOLDER -> {
                val next = !_uiState.value.preferences.showLibraryRecentFolder
                viewModelScope.launch { preferencesDataSource.setShowLibraryRecentFolder(next) }
            }
            SettingsRow.SHOW_LIBRARY_FAVOURITES_FOLDER -> {
                val next = !_uiState.value.preferences.showLibraryFavouritesFolder
                viewModelScope.launch { preferencesDataSource.setShowLibraryFavouritesFolder(next) }
            }
            SettingsRow.DEVELOPER_VIEW_LOGS -> _uiState.update {
                it.copy(showDeveloperLogsModal = true, developerLogStatus = "")
            }
            SettingsRow.DEVELOPER_COPY_PERFORMANCE -> copyPerformanceReport()
            SettingsRow.DEVELOPER_COPY_LATEST -> copyLatestDeveloperLog()
            SettingsRow.DEVELOPER_EXPORT_LOGS -> exportDeveloperLogs()
            SettingsRow.DEVELOPER_CLEAR_LOGS -> clearDeveloperLogs()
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

    fun toggleImmersiveMode() {
        val next = !_uiState.value.preferences.immersiveModeEnabled
        viewModelScope.launch {
            preferencesDataSource.setImmersiveModeEnabled(next)
        }
        coordinator.postMessage(
            if (next) "Immersive full-screen enabled." else "System bars restored."
        )
    }

    private fun cycleDefaultAppLaunchScreen() {
        val next = if (_uiState.value.preferences.defaultAppLaunchScreen == AppLaunchScreen.TOP_PRIMARY) {
            AppLaunchScreen.BOTTOM_SECONDARY
        } else {
            AppLaunchScreen.TOP_PRIMARY
        }
        viewModelScope.launch {
            preferencesDataSource.setDefaultAppLaunchScreen(next)
        }
        coordinator.postMessage("Default Android app screen: ${next.label}.")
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
                    coordinator.postMessage("ROM folder reset to default (/ConsoleFrontEnd/ROMs).")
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
                    coordinator.postMessage("Game Art & Media folder reset to default (/ConsoleFrontEnd/downloaded_media).")
                }
                SettingsRow.AMBIENT_BGM_FOLDER -> {
                    preferencesDataSource.setAmbientBgmFolderUri(null)
                    coordinator.postMessage("Music folder reset to default (/ConsoleFrontEnd/music).")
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
                com.kvn92.androidfrontend.data.model.RommAuthMode.API_TOKEN
            } else {
                com.kvn92.androidfrontend.data.model.RommAuthMode.ACCOUNT
            }
        )
    }

    fun saveRommConfig(
        baseUrl: String,
        username: String,
        password: String,
        apiToken: String,
        authMode: com.kvn92.androidfrontend.data.model.RommAuthMode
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
            val normalizedInput = com.kvn92.androidfrontend.data.remote.impl.RommJsonParser.normalizeBaseUrl(trimmedUrl)
            val resolvedUrl = rommClient.resolvedBaseUrl()
            val schemeSwitched = !com.kvn92.androidfrontend.data.remote.impl.RommJsonParser.hasExplicitScheme(trimmedUrl) &&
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

    private fun exportBackupDefaultOrPicker() {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        val fileName = "console-frontend-backup-$stamp.json"
        val backupsDir = appStorageManager.defaultBackupsDir()
        if (backupsDir == null) {
            _effects.tryEmit(SettingsUiEffect.LaunchBackupExport(fileName))
            return
        }
        val targetFile = File(backupsDir, fileName)
        viewModelScope.launch {
            _uiState.update { it.copy(backupStatus = "Exporting...") }
            backupManager.exportToFile(targetFile)
                .onSuccess { summary ->
                    val text = "Saved to backups/${targetFile.name} (${summary.gameCount} games)"
                    _uiState.update { it.copy(backupStatus = text) }
                    coordinator.postMessage("Backup saved to /ConsoleFrontEnd/backups/${targetFile.name}.")
                }
                .onFailure { err ->
                    val msg = err.message ?: "Backup export failed."
                    developerLogRecorder?.recordError("Backup", msg, err)
                    _uiState.update { it.copy(backupStatus = msg) }
                    coordinator.postMessage(msg)
                }
        }
    }

    fun onExportBackupUriSelected(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(backupStatus = "Exporting...") }
            backupManager.exportToUri(uri)
                .onSuccess { summary ->
                    val text = "Saved ${summary.gameCount} games, ${summary.emulatorDefaultCount} emulators"
                    _uiState.update { it.copy(backupStatus = text) }
                    coordinator.postMessage("Backup exported successfully.")
                }
                .onFailure { err ->
                    val msg = err.message ?: "Backup export failed."
                    developerLogRecorder?.recordError("Backup", msg, err)
                    _uiState.update { it.copy(backupStatus = msg) }
                    coordinator.postMessage(msg)
                }
        }
    }

    fun onRestoreBackupUriSelected(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(backupStatus = "Restoring...") }
            backupManager.restoreFromUri(uri)
                .onSuccess { summary ->
                    val text = "Restored ${summary.gamesUpdated} games, ${summary.emulatorDefaultsRestored} emulators"
                    _uiState.update { it.copy(backupStatus = text) }
                    coordinator.postMessage("Backup restored ($text).")
                }
                .onFailure { err ->
                    val msg = err.message ?: "Backup restore failed."
                    developerLogRecorder?.recordError("Backup", msg, err)
                    _uiState.update { it.copy(backupStatus = msg) }
                    coordinator.postMessage(msg)
                }
        }
    }

    fun scrapeMissingArtwork() {
        startScrapeQueue(ScrapeQueueMode.MISSING_ONLY)
    }

    fun startScrapeQueue(mode: ScrapeQueueMode) {
        if (_uiState.value.scrapeQueueState.isRunning) return
        viewModelScope.launch {
            val games = gameDao.getAllOnce()
                .map { it.toModel() }
                .filter { com.kvn92.androidfrontend.core.system.LibraryQueryEngine.isLocalGame(it) }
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
                        rating = merged.rating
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

    fun requestAddSaveFolder() {
        _effects.tryEmit(SettingsUiEffect.LaunchSaveFolderPicker)
    }

    fun onSaveFolderSelected(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        viewModelScope.launch {
            saveSnapshotManager.addSaveFolder(uri)
                .onSuccess { entry ->
                    _uiState.update { it.copy(saveSnapshotStatus = "Added ${entry.label}") }
                    coordinator.postMessage("Added save folder '${entry.label}'.")
                }
                .onFailure { err ->
                    coordinator.postMessage(err.message ?: "Could not add save folder.")
                }
        }
    }

    fun removeSaveFolder(id: String) {
        viewModelScope.launch {
            saveSnapshotManager.removeSaveFolder(id)
            coordinator.postMessage("Removed save folder from snapshot list.")
        }
    }

    fun toggleBundleSavesWithBackup() {
        val next = !_uiState.value.preferences.bundleSavesWithBackup
        viewModelScope.launch {
            preferencesDataSource.setBundleSavesWithBackup(next)
        }
    }

    fun dismissSaveFoldersModal() {
        _uiState.update { it.copy(showSaveFoldersModal = false) }
    }

    fun requestExportSaveSnapshot() {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        val fileName = "console-saves-$stamp.zip"
        val backupsDir = appStorageManager.defaultBackupsDir()
        if (backupsDir == null) {
            _effects.tryEmit(SettingsUiEffect.LaunchSaveSnapshotExport(fileName))
            return
        }
        val includeBackup = _uiState.value.preferences.bundleSavesWithBackup
        val targetFile = File(backupsDir, fileName)
        viewModelScope.launch {
            _uiState.update { it.copy(saveSnapshotStatus = "Packing ZIP...") }
            saveSnapshotManager.exportSnapshotToFile(targetFile, includeLauncherBackup = includeBackup)
                .onSuccess { summary ->
                    val mb = summary.totalBytes / (1024.0 * 1024.0)
                    val sizeLabel = if (mb >= 1.0) "%.1f MB".format(mb) else "${(summary.totalBytes / 1024L).coerceAtLeast(1L)} KB"
                    val text = "${summary.filesProcessed} files ($sizeLabel) in backups/"
                    _uiState.update { it.copy(saveSnapshotStatus = text) }
                    coordinator.postMessage("Save snapshot saved to /ConsoleFrontEnd/backups/${targetFile.name}.")
                }
                .onFailure { err ->
                    val msg = err.message ?: "Save snapshot export failed."
                    _uiState.update { it.copy(saveSnapshotStatus = msg) }
                    coordinator.postMessage(msg)
                }
        }
    }

    fun requestRestoreSaveSnapshot() {
        _effects.tryEmit(SettingsUiEffect.LaunchSaveSnapshotRestore)
    }

    fun onExportSaveSnapshotUriSelected(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        val includeBackup = _uiState.value.preferences.bundleSavesWithBackup
        viewModelScope.launch {
            _uiState.update { it.copy(saveSnapshotStatus = "Packing ZIP...") }
            saveSnapshotManager.exportSnapshotZip(uri, includeLauncherBackup = includeBackup)
                .onSuccess { summary ->
                    val mb = summary.totalBytes / (1024.0 * 1024.0)
                    val sizeLabel = if (mb >= 1.0) "%.1f MB".format(mb) else "${(summary.totalBytes / 1024L).coerceAtLeast(1L)} KB"
                    val text = "${summary.filesProcessed} files ($sizeLabel)"
                    _uiState.update { it.copy(saveSnapshotStatus = text) }
                    coordinator.postMessage("Save snapshot exported ($text).")
                }
                .onFailure { err ->
                    val msg = err.message ?: "Save snapshot export failed."
                    _uiState.update { it.copy(saveSnapshotStatus = msg) }
                    coordinator.postMessage(msg)
                }
        }
    }

    fun onRestoreSaveSnapshotUriSelected(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(saveSnapshotStatus = "Restoring ZIP...") }
            saveSnapshotManager.restoreSnapshotZip(uri)
                .onSuccess { summary ->
                    val backupPart = if (summary.includedBackupJson) " + backup" else ""
                    val text = "Restored ${summary.filesProcessed} files$backupPart"
                    _uiState.update { it.copy(saveSnapshotStatus = text) }
                    coordinator.postMessage("Save snapshot restored ($text).")
                }
                .onFailure { err ->
                    val msg = err.message ?: "Save snapshot restore failed."
                    _uiState.update { it.copy(saveSnapshotStatus = msg) }
                    coordinator.postMessage(msg)
                }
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

    fun requestPickCustomWallpaper() {
        _effects.tryEmit(SettingsUiEffect.LaunchCustomWallpaperPicker)
    }

    fun importCustomWallpaper(inputStream: InputStream?) {
        if (inputStream == null) return
        _uiState.update { it.copy(showWallpaperModal = false) }
        viewModelScope.launch {
            runCatching {
                inputStream.use { stream ->
                    artworkDiskCache.importFromStream(CUSTOM_WALLPAPER_CACHE_KEY, stream)
                }
            }.onSuccess { localUri ->
                preferencesDataSource.setCustomWallpaperUri(localUri)
                coordinator.postMessage("Saved custom fallback wallpaper.")
            }.onFailure { err ->
                coordinator.postMessage(err.message ?: "Could not import wallpaper.")
            }
        }
    }

    fun clearCustomWallpaper() {
        _uiState.update { it.copy(showWallpaperModal = false) }
        viewModelScope.launch {
            artworkDiskCache.deleteKey(CUSTOM_WALLPAPER_CACHE_KEY)
            preferencesDataSource.setCustomWallpaperUri(null)
            coordinator.postMessage("Cleared custom fallback wallpaper.")
        }
    }

    fun dismissWallpaperModal() {
        _uiState.update { it.copy(showWallpaperModal = false) }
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
        val ok = systemBridge.copyToClipboard("Console Front-End Issue", text)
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
        val ok = systemBridge.copyToClipboard("Console Front-End Logs", text)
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
        val ok = systemBridge.copyToClipboard("Console Front-End Performance", text)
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

    fun onAmbientBgmFolderSelected(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        viewModelScope.launch {
            preferencesDataSource.setAmbientBgmFolderUri(uriString)
            coordinator.postMessage("Custom ambient music folder saved.")
        }
    }

    fun clearAmbientBgmFolder() {
        viewModelScope.launch {
            preferencesDataSource.setAmbientBgmFolderUri(null)
            coordinator.postMessage("Reverted ambient music to built-in synth pad.")
        }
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
                emulatorPaneFocus = EmulatorProfilesPaneFocus.CONSOLES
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
            val existingMatch = existing.firstOrNull {
                it.packageName.equals(appPkg, ignoreCase = true)
            }
            val targetId = if (existingMatch != null) {
                existingMatch.id
            } else {
                val newId = "custom_${cleanConsole}_${UUID.randomUUID().toString().take(6)}"
                val extraJson = EmulatorLaunchMeta(strategy = EmulatorLaunchMeta.STRATEGY_CUSTOM).toJson()
                emulatorProfileDao.upsert(
                    EmulatorProfileEntity(
                        id = newId,
                        consoleId = cleanConsole,
                        displayName = appLabel,
                        packageName = appPkg,
                        activityName = appActivity,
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

    fun saveScreenScraperConfig(
        username: String,
        password: String,
        devId: String,
        devPassword: String
    ) {
        viewModelScope.launch {
            preferencesDataSource.setScreenScraperConfig(
                username = username,
                password = password,
                devId = devId,
                devPassword = devPassword
            )
        }
        _uiState.update { it.copy(showScreenScraperDialog = false) }
        val cleared = username.isBlank() && password.isBlank() && devId.isBlank() && devPassword.isBlank()
        coordinator.postMessage(
            if (cleared) "ScreenScraper account cleared." else "ScreenScraper account saved."
        )
    }

    fun dismissScreenScraperDialog() {
        _uiState.update { it.copy(showScreenScraperDialog = false) }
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

    fun handleCheckOrInstallUpdate() {
        val current = _uiState.value.updateState
        viewModelScope.launch {
            when (current) {
                is UpdateFlowState.UpdateAvailable -> {
                    appUpdater.downloadUpdateApk(current.info.apkDownloadUrl)
                        .onSuccess { localPath ->
                            appUpdater.triggerInstall(localPath)
                                .onFailure {
                                    if (appUpdater.flowState.value is UpdateFlowState.NeedsInstallPermission) {
                                        _effects.tryEmit(SettingsUiEffect.OpenUnknownSourcesSettings)
                                    }
                                }
                        }
                }
                is UpdateFlowState.ReadyToInstall -> {
                    appUpdater.triggerInstall(current.localApkPath)
                }
                is UpdateFlowState.NeedsInstallPermission -> {
                    if (appUpdater.canRequestPackageInstalls()) {
                        appUpdater.triggerInstall(current.localApkPath)
                    } else {
                        _effects.tryEmit(SettingsUiEffect.OpenUnknownSourcesSettings)
                        coordinator.postMessage("Enable 'Install unknown apps', then press A on Update again.")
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
                    isFromObtainiumRefresh = catalogMeta.isFromObtainiumRefresh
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
                availableOptions = orderedOptions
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
            SettingsRow.IMMERSIVE_MODE -> "Hides Android status and navigation bars edge-to-edge (swipe an edge to peek). Portrait simulator keeps camera-cutout clearance."
            SettingsRow.APP_LAUNCH_SCREEN -> state.preferences.defaultAppLaunchScreen.subtitle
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
                "Saving new downloads to Internal (/ConsoleFrontEnd/ROMs). Add an SD Card / extra ROM folder above to switch."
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
            SettingsRow.SCRAPE_ARTWORK -> "Open the cancellable bulk artwork queue for box art, hero banners, clear logos, screenshots, and details."
            SettingsRow.SCREENSCRAPER_ACCOUNT -> if (
                com.kvn92.androidfrontend.data.remote.impl.ScreenScraperJsonParser.isConfigured(
                    username = state.preferences.screenScraperUsername,
                    password = state.preferences.screenScraperPassword,
                    devId = state.preferences.screenScraperDevId,
                    devPassword = state.preferences.screenScraperDevPassword
                )
            ) {
                "ScreenScraper connected for descriptions, developer, publisher, genre, players, ratings, and artwork."
            } else {
                "Optional: connect ScreenScraper to scrape rich game details, ratings, and artwork automatically."
            }
            SettingsRow.STEAMGRIDDB_KEY -> if (state.preferences.steamGridDbApiKey.isNotBlank()) {
                "Optional API key configured for SteamGridDB hero banners, grids, and clear logos."
            } else {
                "Optional: add a SteamGridDB API key for additional hero banners and clear logos."
            }
            SettingsRow.CLEAR_ARTWORK_CACHE -> "Remove downloaded image cache (${state.artworkCacheLabel}); keeps videos, manuals, and custom art."
            SettingsRow.BACKUP_EXPORT -> if (state.storageState.hasAllFilesAccess) {
                "Saves settings, themes, collections, custom emulators, favorites, status tags & play time directly to ${state.storageState.defaultBackupsDisplayPath}."
            } else {
                "Save settings, themes, collections, custom emulators, notes, status tags, favorites, and play time as JSON (API keys & passwords excluded)."
            }
            SettingsRow.BACKUP_RESTORE -> "Restore a saved v1 or v2 JSON backup without overwriting your API keys or passwords."
            SettingsRow.SAVE_FOLDERS -> "Manage SAF emulator save folders included in ZIP snapshots (${state.saveFolders.size} saved)."
            SettingsRow.SAVE_SNAPSHOT_EXPORT -> if (state.storageState.hasAllFilesAccess) {
                "Packs registered save folders into a timestamped ZIP directly inside ${state.storageState.defaultBackupsDisplayPath}."
            } else {
                "Pack all registered save folders into a timestamped ZIP archive (optionally with launcher JSON backup)."
            }
            SettingsRow.SAVE_SNAPSHOT_RESTORE -> "Restore save files from a snapshot ZIP archive with Zip-Slip path protection."
            SettingsRow.THEME_PACK -> "${state.preferences.themePack.displayName} — ${state.preferences.themePack.tagline}."
            SettingsRow.ANIMATED_BACKGROUND -> "${state.preferences.animatedBackground.displayName} — ${state.preferences.animatedBackground.description}."
            SettingsRow.CUSTOM_WALLPAPER -> if (state.preferences.customWallpaperUri != null) {
                "Custom fallback wallpaper active for items without hero art."
            } else {
                "Pick a local image used as fallback backdrop behind the launcher and Companion."
            }
            SettingsRow.UI_SOUND_PACK -> "${state.preferences.uiSoundPack.displayName} — ${state.preferences.uiSoundPack.description}."
            SettingsRow.UI_SFX_VOLUME -> "Independent volume for controller navigation and button sound effects (${(state.preferences.uiSfxVolume * 100).toInt()}%)."
            SettingsRow.AMBIENT_BGM -> if (state.preferences.ambientBgmEnabled) {
                "Ambient music enabled; auto-pauses when launching games or leaving the launcher."
            } else {
                "Off by default. Enable a subtle synth pad loop or drop tracks into ${state.storageState.defaultMusicDisplayPath}."
            }
            SettingsRow.AMBIENT_BGM_VOLUME -> "Independent volume for ambient background music (${(state.preferences.ambientBgmVolume * 100).toInt()}%)."
            SettingsRow.AMBIENT_BGM_FOLDER -> when {
                !state.preferences.ambientBgmFolderUri.isNullOrBlank() ->
                    "Custom: ${StorageUriUtils.friendlyFolderName(state.preferences.ambientBgmFolderUri)}. Press X to reset to ${state.storageState.defaultMusicDisplayPath}."
                state.storageState.hasAllFilesAccess ->
                    "Uses tracks in ${state.storageState.defaultMusicDisplayPath} (or built-in synth pad if empty)."
                else ->
                    "Optional: pick a folder of music tracks (defaults to built-in seamless synth pad)."
            }
            SettingsRow.REDUCE_MOTION -> "Simplify transitions, stop pulsing halos and waves, and skip launch animations."
            SettingsRow.FLOATING_PROMPTS -> "Show compact console-tinted button prompts in the bottom corners of every screen."
            SettingsRow.PERMISSIONS_CHECKLIST -> "Manage all Android permissions (${state.permissionsReadiness.grantedCount}/${state.permissionsReadiness.totalCount} ready): storage, Home role, overlays, brightness, notifications, and battery."
            SettingsRow.CHECK_UPDATES -> "Installed v${state.versionName} (build ${state.versionCode}). Automatically checks GitHub pre-releases daily."
            SettingsRow.WHATS_NEW -> "Read release notes for v${state.versionName} offline anytime."
            SettingsRow.ARTWORK_CREDITS -> "View creators, artwork sources, and open-source licenses for bundled console illustrations and icons."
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
            SettingsRow.SHOW_LIBRARY_ALL_FOLDER -> "Show or hide the 'All' folder at the front of the Library grid."
            SettingsRow.SHOW_LIBRARY_RECENT_FOLDER -> "Show or hide the 'Recent' folder (last 15 played games) in the Library grid."
            SettingsRow.SHOW_LIBRARY_FAVOURITES_FOLDER -> "Show or hide the 'Favourites' folder (starred games) in the Library grid."
            SettingsRow.DEVELOPER_VIEW_LOGS -> {
                val issueCount = state.developerLogs.size
                val perf = state.performanceSnapshot.latest
                val perfSummary = if (perf != null) {
                    "RAM ${perf.totalPssMb.roundToInt()} MB • GPU ${perf.graphicsMemoryMb.roundToInt()} MB • CPU ${perf.cpuCoreUsagePercent.roundToInt()}%"
                } else {
                    "Sampling performance..."
                }
                "$issueCount issue(s) logged • $perfSummary. Stored in ${state.developerLogFolderDisplay}."
            }
            SettingsRow.DEVELOPER_COPY_PERFORMANCE -> "Copy a Markdown report of RAM, CPU, GPU memory, frame time, and jank spikes to paste into chat."
            SettingsRow.DEVELOPER_COPY_LATEST -> state.developerLogs.firstOrNull()?.let { latest ->
                "Copy latest [${latest.severity.label}] from ${latest.source}: ${latest.summary}"
            } ?: "No crashes or errors recorded yet."
            SettingsRow.DEVELOPER_EXPORT_LOGS -> "Write console_frontend_issues.log and performance_metrics.log to ${state.developerLogFolderDisplay}."
            SettingsRow.DEVELOPER_CLEAR_LOGS -> "Delete recorded crashes, errors, log files, and reset peak performance counters."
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
        SettingsRow.APP_LAUNCH_SCREEN,
        SettingsRow.COMPANION_GAME_DIM,
        SettingsRow.THEME_PACK,
        SettingsRow.ANIMATED_BACKGROUND,
        SettingsRow.FLOATING_PROMPTS,
        SettingsRow.UI_SOUND_PACK,
        SettingsRow.UI_SFX_VOLUME,
        SettingsRow.AMBIENT_BGM_VOLUME,
        SettingsRow.BUTTON_GLYPH_STYLE,
        SettingsRow.SWAP_FACE_BUTTONS,
        SettingsRow.HAPTICS_INTENSITY -> true
        SettingsRow.ROM_DOWNLOAD_TARGET -> !state.preferences.secondaryRomFolderUri.isNullOrBlank()
        else -> false
    }

    private fun resolveRowCurrentValue(row: SettingsRow, state: SettingsUiState): String = when (row) {
        SettingsRow.SCREEN_MODE -> state.preferences.screenModePreference.label
        SettingsRow.IMMERSIVE_MODE -> if (state.preferences.immersiveModeEnabled) "On" else "Off"
        SettingsRow.APP_LAUNCH_SCREEN -> state.preferences.defaultAppLaunchScreen.label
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
        SettingsRow.SCREENSCRAPER_ACCOUNT -> if (
            com.kvn92.androidfrontend.data.remote.impl.ScreenScraperJsonParser.isConfigured(
                username = state.preferences.screenScraperUsername,
                password = state.preferences.screenScraperPassword,
                devId = state.preferences.screenScraperDevId,
                devPassword = state.preferences.screenScraperDevPassword
            )
        ) "Connected" else "Optional"
        SettingsRow.STEAMGRIDDB_KEY -> if (state.preferences.steamGridDbApiKey.isNotBlank()) "Configured" else "Optional"
        SettingsRow.CLEAR_ARTWORK_CACHE -> state.artworkCacheLabel
        SettingsRow.BACKUP_EXPORT -> "Export"
        SettingsRow.BACKUP_RESTORE -> "Import"
        SettingsRow.SAVE_FOLDERS -> "${state.saveFolders.size} Saved"
        SettingsRow.SAVE_SNAPSHOT_EXPORT -> "Export ZIP"
        SettingsRow.SAVE_SNAPSHOT_RESTORE -> "Restore ZIP"
        SettingsRow.THEME_PACK -> state.preferences.themePack.displayName
        SettingsRow.ANIMATED_BACKGROUND -> state.preferences.animatedBackground.displayName
        SettingsRow.REDUCE_MOTION -> if (state.preferences.reduceMotion) "On" else "Off"
        SettingsRow.FLOATING_PROMPTS -> state.preferences.floatingPromptMode.label
        SettingsRow.CUSTOM_WALLPAPER -> if (state.preferences.customWallpaperUri != null) "Active" else "Default"
        SettingsRow.UI_SOUND_PACK -> state.preferences.uiSoundPack.displayName
        SettingsRow.UI_SFX_VOLUME -> "${(state.preferences.uiSfxVolume * 100).toInt()}%"
        SettingsRow.AMBIENT_BGM -> if (state.preferences.ambientBgmEnabled) "On" else "Off"
        SettingsRow.AMBIENT_BGM_VOLUME -> "${(state.preferences.ambientBgmVolume * 100).toInt()}%"
        SettingsRow.AMBIENT_BGM_FOLDER -> if (!state.preferences.ambientBgmFolderUri.isNullOrBlank()) "Custom" else "Default"
        SettingsRow.PERMISSIONS_CHECKLIST -> "${state.permissionsReadiness.grantedCount}/${state.permissionsReadiness.totalCount} Ready"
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
        SettingsRow.SHOW_LIBRARY_ALL_FOLDER -> if (state.preferences.showLibraryAllFolder) "On" else "Off"
        SettingsRow.SHOW_LIBRARY_RECENT_FOLDER -> if (state.preferences.showLibraryRecentFolder) "On" else "Off"
        SettingsRow.SHOW_LIBRARY_FAVOURITES_FOLDER -> if (state.preferences.showLibraryFavouritesFolder) "On" else "Off"
        SettingsRow.DEVELOPER_VIEW_LOGS -> {
            val perfHealth = state.performanceSnapshot.latest?.health ?: PerformanceHealthStatus.OPTIMAL
            val count = state.developerLogs.size
            when {
                perfHealth != PerformanceHealthStatus.OPTIMAL -> perfHealth.label
                count > 0 -> "$count Issue${if (count == 1) "" else "s"}"
                else -> "Clean"
            }
        }
        SettingsRow.DEVELOPER_COPY_PERFORMANCE -> state.performanceSnapshot.latest?.let {
            "${it.totalPssMb.roundToInt()} MB"
        } ?: "Copy"
        SettingsRow.DEVELOPER_COPY_LATEST -> if (state.developerLogs.isNotEmpty()) "Copy" else "None"
        SettingsRow.DEVELOPER_EXPORT_LOGS -> "Write"
        SettingsRow.DEVELOPER_CLEAR_LOGS -> "Clear"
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

    private data class CombinedSettingsData(
        val prefs: LauncherPreferences,
        val display: DisplayEnvironmentState,
        val status: SystemStatusSnapshot,
        val updateState: UpdateFlowState
    )

    companion object {
        private const val CUSTOM_WALLPAPER_CACHE_KEY = "custom_wallpaper:fallback"
    }
}
