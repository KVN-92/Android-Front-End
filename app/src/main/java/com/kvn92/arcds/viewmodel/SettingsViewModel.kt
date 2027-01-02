package com.kvn92.arcds.viewmodel

import android.net.Uri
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
import com.kvn92.arcds.core.system.EmulatorCyclingPolicy
import com.kvn92.arcds.core.system.EmulatorLaunchMeta
import com.kvn92.arcds.core.system.EmulatorLauncher
import com.kvn92.arcds.core.system.EmulatorOptimizationMode
import com.kvn92.arcds.core.system.EmulatorPresetCatalog
import com.kvn92.arcds.core.system.InstalledAppInfo
import com.kvn92.arcds.core.system.LauncherBackupManager
import com.kvn92.arcds.core.system.ObtainiumPackEntry
import com.kvn92.arcds.core.system.ObtainiumPackParser
import com.kvn92.arcds.core.system.ObtainiumPackSyncService
import com.kvn92.arcds.core.system.OptimizationProfileMode
import com.kvn92.arcds.core.system.PerformanceTelemetryRecorder
import com.kvn92.arcds.core.system.RefreshRateLockMode
import com.kvn92.arcds.core.system.ReleaseSummaryDigest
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
import com.kvn92.arcds.data.model.BackgroundMotionMode
import com.kvn92.arcds.data.model.AppLaunchScreen
import com.kvn92.arcds.data.model.AppStorageState
import com.kvn92.arcds.data.model.BulkScrapeQueueState
import com.kvn92.arcds.data.model.ButtonGlyphStyle
import com.kvn92.arcds.data.model.CompanionGameDimMode
import com.kvn92.arcds.data.model.ConsoleLogoVariant
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.ControllerLayoutPreset
import com.kvn92.arcds.data.model.DeveloperLogEntry
import com.kvn92.arcds.data.model.DeveloperLogFormatter
import com.kvn92.arcds.data.model.EmulatorProfile
import com.kvn92.arcds.data.model.FloatingPromptMode
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.LauncherPermissionId
import com.kvn92.arcds.data.model.PerformanceTelemetrySnapshot
import com.kvn92.arcds.data.model.PermissionsReadinessResolver
import com.kvn92.arcds.data.model.PermissionsReadinessSnapshot
import com.kvn92.arcds.data.model.PreferredAppScreen
import com.kvn92.arcds.data.model.RomDownloadTarget
import com.kvn92.arcds.data.model.RommAuthMode
import com.kvn92.arcds.data.model.ScrapeQueueMode
import com.kvn92.arcds.data.model.ScreenModePreference
import com.kvn92.arcds.data.model.SettingsPaneFocus
import com.kvn92.arcds.data.model.ShortcutSlotAction
import com.kvn92.arcds.data.model.UiSoundPack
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

enum class EmulatorFilterTab(val label: String) {
    ALL("All"),
    INSTALLED("Installed"),
    MISSING("Missing"),
    CUSTOM("Custom")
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
    STATUS_CONTROLS("Status & Controls", "Live status & power toggles"),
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
    data class LaunchBackupExportPicker(val suggestedFileName: String) : SettingsUiEffect
    data object LaunchBackupRestorePicker : SettingsUiEffect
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
    val rommLoginBusy: Boolean = false,
    val rommLoginError: String? = null,
    val rommLoginFailedSlots: Set<RommLoginSlot> = emptySet(),
    val rommLoginFocusSlot: RommLoginSlot? = null,
    val rommLoginErrorPulse: Long = 0L,
    val raLoginBusy: Boolean = false,
    val raLoginError: String? = null,
    val raLoginFailedSlots: Set<ServiceLoginFocusSlot> = emptySet(),
    val raLoginFocusSlot: ServiceLoginFocusSlot? = null,
    val raLoginErrorPulse: Long = 0L,
    val showScraperQueueModal: Boolean = false,
    val showLaunchBoxOptionsModal: Boolean = false,
    val showCreditsModal: Boolean = false,
    val showControllerShortcutsGuide: Boolean = false,
    val showDeveloperLogsModal: Boolean = false,
    val showScreenRoutingModal: Boolean = false,
    val developerLogs: List<DeveloperLogEntry> = emptyList(),
    val performanceSnapshot: PerformanceTelemetrySnapshot = PerformanceTelemetrySnapshot(),
    val developerLogFolderDisplay: String = "/ArcDS/logs",
    val developerLogStatus: String = "",
    val selectedStressTestTarget: com.kvn92.arcds.data.model.StressTestTarget = com.kvn92.arcds.data.model.StressTestTarget.FULL_SUITE,
    val pendingFolderResetRow: SettingsRow? = null,
    val pendingFolderResetFocusedIndex: Int = 0,
    val shizukuStatus: ShizukuStatusSnapshot = ShizukuStatusSnapshot(),
    val showShizukuGuide: Boolean = false,
    val shizukuGuideChapter: ShizukuGuideChapter = ShizukuGuideChapter.WITH_VS_WITHOUT,
    val shizukuExcludedEmulators: List<ShizukuExcludedEmulatorUi> = emptyList(),
    val shizukuTestResultMessage: String = "",
    val isTestingShizuku: Boolean = false,
    val isSettingsSearchOpen: Boolean = false,
    val settingsSearchQuery: String = "",
    val settingsSearchFocusedIndex: Int = 0,
    val settingsSearchKeyboardPulse: Long = 0L,
    val pendingBackupRestore: BackupRestorePreview? = null,
    val pendingBackupRestoreFocusedIndex: Int = 1,
    val isBackupBusy: Boolean = false,
    val showAboutArcDsModal: Boolean = false,
    val aboutArcDsSection: AboutArcDsSection = AboutArcDsSection.WHATS_NEW,
    val aboutChangelogDigest: ReleaseSummaryDigest? = null,
    val activeDeveloperSheet: DeveloperGroupSheet? = null,
    val developerSheetFocusedIndex: Int = 0,
    val developerUnlockTapCount: Int = 0,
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
            batterySaverMode = preferences.effectiveBatterySaverMode
        )

    val hasDualScreen: Boolean
        get() = displayState.activeMode != ActiveScreenMode.SINGLE_LANDSCAPE

    val visibleCategories: List<SettingsCategory>
        get() = SettingsCategory.visibleCategories(preferences)

    val visibleSections: List<SettingsSubSection>
        get() = selectedCategory.visibleSections(this)

    val visibleRowsInSelectedCategory: List<SettingsRow>
        get() = visibleSections.flatMap { it.rows }

    val focusedRow: SettingsRow
        get() = SettingsRow.entries.getOrElse(focusedIndex) { SettingsRow.THEME_PACK }

    val rowPresentations: Map<SettingsRow, SettingsRowPresentation>
        get() = SettingsPresentationBuilder.buildAll(this)

    val focusedRowPresentation: SettingsRowPresentation
        get() = rowPresentations[focusedRow] ?: SettingsPresentationBuilder.buildRow(focusedRow, this)

    val settingsSearchResults: List<SettingsSearchResult>
        get() = if (isSettingsSearchOpen) SettingsSearchEngine.search(settingsSearchQuery, this) else emptyList()

    val developerSheetItems: List<DeveloperSheetItemPresentation>
        get() = activeDeveloperSheet?.let { SettingsPresentationBuilder.buildDeveloperSheetItems(it, this) }.orEmpty()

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
        get() = isSettingsSearchOpen || pendingBackupRestore != null || showAboutArcDsModal ||
            activeDeveloperSheet != null || showEmulatorDialog || showCustomEmulatorDialog ||
            appPickerConsoleId != null || showSteamGridKeyDialog || showRommDialog || showRaDialog ||
            showScraperQueueModal || showLaunchBoxOptionsModal || showCreditsModal || showControllerShortcutsGuide ||
            showDeveloperLogsModal || showScreenRoutingModal || showShizukuGuide ||
            pendingFolderResetRow != null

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
    private val onStartFullAppStressTest: (com.kvn92.arcds.data.model.StressTestTarget) -> Unit = {}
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
                    val readiness = _uiState.value.permissionsReadiness
                    coordinator.updateVisiblePermissions(
                        ids = readiness.items.map { it.id },
                        shizukuAutoGrantAvailable = shizukuSnap.isReady && !readiness.allGranted
                    )
                    val curState = _uiState.value
                    coordinator.updateOnboardingContext(
                        hasSecondaryDisplayHardware = curState.displayState.hasSecondaryDisplay ||
                            curState.displayState.activeMode == ActiveScreenMode.REAL_DUAL_DISPLAY,
                        permissionIds = readiness.items.map { it.id },
                        shizukuAutoGrantAvailable = shizukuSnap.isReady && !readiness.allGranted,
                        hasRemovableSdCard = curState.storageState.hasRemovableSdCard
                    )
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
                    val nextWithStorage = current.copy(storageState = storage)
                    val visibleRows = nextWithStorage.selectedCategory.visibleRows(nextWithStorage)
                    val safeFocusedIndex = if (nextWithStorage.focusedRow in visibleRows || visibleRows.isEmpty()) {
                        nextWithStorage.focusedIndex
                    } else {
                        visibleRows.first().ordinal
                    }
                    nextWithStorage.copy(focusedIndex = safeFocusedIndex)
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
                    coordinator.updateVisiblePermissions(
                        ids = readiness.items.map { it.id },
                        shizukuAutoGrantAvailable = current.shizukuStatus.isReady && !readiness.allGranted
                    )
                    coordinator.updateOnboardingContext(
                        hasSecondaryDisplayHardware = data.display.hasSecondaryDisplay ||
                            data.display.activeMode == ActiveScreenMode.REAL_DUAL_DISPLAY,
                        permissionIds = readiness.items.map { it.id },
                        shizukuAutoGrantAvailable = current.shizukuStatus.isReady && !readiness.allGranted,
                        hasRemovableSdCard = current.storageState.hasRemovableSdCard
                    )

                    val visibleCats = SettingsCategory.visibleCategories(data.prefs)
                    val safeCategory = if (current.selectedCategory in visibleCats) {
                        current.selectedCategory
                    } else {
                        SettingsCategory.SYSTEM
                    }
                    val draftNext = current.copy(
                        preferences = data.prefs,
                        displayState = data.display,
                        systemStatus = data.status,
                        permissionsReadiness = readiness,
                        selectedCategory = safeCategory,
                        pass2ServicesConnected = remoteServices.connectedCount,
                        updateState = data.updateState
                    )
                    val visibleRows = safeCategory.visibleRows(draftNext)
                    val safeFocusedIndex = if (draftNext.focusedRow in visibleRows || visibleRows.isEmpty()) {
                        draftNext.focusedIndex
                    } else {
                        visibleRows.first().ordinal
                    }
                    draftNext.copy(focusedIndex = safeFocusedIndex)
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

    /**
     * Single sealed event entry point for SettingsScreen and all Settings sub-pages.
     */
    fun onEvent(event: SettingsUiEvent) {
        when (event) {
            is SettingsUiEvent.SelectCategory -> selectCategory(event.category, event.focusContent)
            is SettingsUiEvent.FocusRow -> focusRow(event.row)
            is SettingsUiEvent.ActivateRow -> activateRow(event.row)
            is SettingsUiEvent.StepRow -> stepRow(event.row, event.forward)
            SettingsUiEvent.TapVersionCard -> tapVersionCardForDeveloperUnlock()

            SettingsUiEvent.OpenSearch -> openSettingsSearch()
            SettingsUiEvent.DismissSearch -> dismissSettingsSearch()
            is SettingsUiEvent.UpdateSearchQuery -> updateSettingsSearchQuery(event.query)
            is SettingsUiEvent.FocusSearchResult -> focusSettingsSearchResult(event.index)
            is SettingsUiEvent.SelectSearchResult -> selectSettingsSearchResult(event.row)

            is SettingsUiEvent.RequestResetCustomFolder -> requestResetCustomFolder(event.row)
            SettingsUiEvent.ConfirmFolderReset -> confirmResetCustomFolder()
            SettingsUiEvent.DismissFolderReset -> dismissFolderResetDialog()

            SettingsUiEvent.ConfirmBackupRestore -> confirmRestoreLauncherBackup()
            SettingsUiEvent.DismissBackupRestore -> dismissBackupRestoreDialog()

            is SettingsUiEvent.SelectAboutSection -> selectAboutArcDsSection(event.section)
            SettingsUiEvent.DismissAboutModal -> dismissAboutArcDsModal()

            is SettingsUiEvent.FocusDeveloperSheetItem -> focusDeveloperSheetItem(event.index)
            is SettingsUiEvent.ActivateDeveloperSheetItem -> activateDeveloperSheetItem(event.index)
            SettingsUiEvent.DismissDeveloperSheet -> dismissDeveloperGroupSheet()

            is SettingsUiEvent.SaveSteamGridKey -> saveSteamGridDbApiKey(event.apiKey)
            SettingsUiEvent.DismissSteamGridKeyDialog -> dismissSteamGridKeyDialog()
            is SettingsUiEvent.SaveRommConfig -> saveRommConfig(
                baseUrl = event.baseUrl,
                username = event.username,
                password = event.password,
                apiToken = event.apiToken,
                authMode = event.authMode
            )
            SettingsUiEvent.ToggleRomDownloadTarget -> toggleRomDownloadTarget()
            SettingsUiEvent.DismissRommDialog -> dismissRommDialog()
            is SettingsUiEvent.SaveRaConfig -> saveRetroAchievementsConfig(event.username, event.apiKey)
            SettingsUiEvent.DismissRaDialog -> dismissRaDialog()
            is SettingsUiEvent.StartScrapeQueue -> startScrapeQueue(event.mode)
            SettingsUiEvent.CancelScrapeQueue -> cancelScrapeQueue()
            SettingsUiEvent.DismissScrapeQueueModal -> dismissScraperQueueModal()
            SettingsUiEvent.OpenLaunchBoxOptionsModal -> _uiState.update {
                it.copy(showScraperQueueModal = false, showLaunchBoxOptionsModal = true)
            }
            SettingsUiEvent.DismissLaunchBoxOptionsModal -> _uiState.update {
                it.copy(showLaunchBoxOptionsModal = false)
            }
            is SettingsUiEvent.UpdateLaunchBoxConfig -> viewModelScope.launch {
                preferencesDataSource.setLaunchBoxScraperConfig(event.config)
            }
            SettingsUiEvent.SyncLaunchBoxCatalogNow -> syncLaunchBoxCatalogNow()
            SettingsUiEvent.DismissControllerShortcutsGuide -> dismissControllerShortcutsGuide()

            is SettingsUiEvent.CopyDeveloperLogEntry -> copyDeveloperLogEntry(event.entry)
            SettingsUiEvent.CopyAllDeveloperLogs -> copyAllDeveloperLogs()
            SettingsUiEvent.CopyPerformanceReport -> copyPerformanceReport()
            SettingsUiEvent.ExportDeveloperLogs -> exportDeveloperLogs()
            SettingsUiEvent.ExportFullDiagnosticBundle -> exportFullDiagnosticBundle()
            SettingsUiEvent.ForceGcAndLeakCheck -> forceGcAndLeakCheck()
            SettingsUiEvent.ClearDeveloperLogs -> clearDeveloperLogs()
            SettingsUiEvent.DismissDeveloperLogsModal -> dismissDeveloperLogsModal()

            SettingsUiEvent.OpenEmulatorProfiles -> {
                haptics.confirm()
                _uiState.update { openEmulatorProfilesState(it) }
            }
            SettingsUiEvent.DismissEmulatorDialog -> dismissEmulatorDialog()
            is SettingsUiEvent.CycleEmulator -> cycleEmulatorForConsole(event.consoleId, event.forward)
            is SettingsUiEvent.SelectEmulatorFilterTab -> selectEmulatorFilterTab(event.tab)
            is SettingsUiEvent.FocusEmulatorConsole -> focusEmulatorConsole(event.index, event.enterCoresPane)
            is SettingsUiEvent.SelectEmulatorProfile -> selectEmulatorForConsole(event.consoleId, event.profileId)
            is SettingsUiEvent.OptimizeEmulatorMode -> optimizeEmulatorsForMode(event.mode)
            SettingsUiEvent.RefreshObtainiumPack -> refreshObtainiumEmulationPack()
            is SettingsUiEvent.GetEmulatorOption -> openGetEmulatorLink(event.option)
            SettingsUiEvent.GetRetroArch -> openGetRetroArchLink()
            is SettingsUiEvent.RemoveCustomEmulator -> removeCustomEmulatorForConsole(event.consoleId, event.profileId)
            is SettingsUiEvent.OpenAppPickerForConsole -> openAppPickerForConsole(event.consoleId)
            SettingsUiEvent.DismissAppPicker -> dismissAppPicker()
            is SettingsUiEvent.AssignInstalledAppAsEmulator -> assignInstalledAppAsEmulator(event.consoleId, event.app)
            SettingsUiEvent.OpenCustomEmulatorDialog -> openCustomEmulatorDialog()
            SettingsUiEvent.DismissCustomEmulatorDialog -> dismissCustomEmulatorDialog()
            is SettingsUiEvent.SaveCustomEmulator -> saveCustomEmulator(
                consoleId = event.consoleId,
                displayName = event.displayName,
                packageName = event.packageName,
                activityName = event.activityName,
                launchAction = event.launchAction,
                uriExtraKey = event.uriExtraKey,
                setAsDefault = event.setAsDefault
            )
            is SettingsUiEvent.DeleteCustomEmulator -> deleteCustomEmulator(event.profileId)
            is SettingsUiEvent.ToggleEmulatorBrand -> toggleEmulatorBrand(event.brand)
            SettingsUiEvent.ExpandEmulatorRail -> expandEmulatorRail()
            is SettingsUiEvent.ActivateEmulatorHeaderItem -> activateEmulatorHeaderItem(event.index)
            SettingsUiEvent.NavigateBackInEmulatorProfiles -> navigateBackInEmulatorProfiles()

            SettingsUiEvent.OpenScreenRouting -> openScreenRoutingModal()
            SettingsUiEvent.DismissScreenRouting -> dismissScreenRoutingModal()
            is SettingsUiEvent.SetDefaultAppScreen -> setDefaultAppLaunchScreenExplicit(event.screen)
            is SettingsUiEvent.SetDefaultEmulatorScreen -> setDefaultEmulatorLaunchScreenExplicit(event.screen)
            is SettingsUiEvent.CycleAppPreferredScreen -> cycleAppPreferredLaunchScreen(event.app)
            is SettingsUiEvent.ResetAppPreferredScreen -> resetAppPreferredLaunchScreen(event.app)
            is SettingsUiEvent.CycleEmulatorPreferredScreen -> cycleEmulatorProfilePreferredScreen(event.profileId)
            is SettingsUiEvent.ResetEmulatorPreferredScreen -> resetEmulatorProfilePreferredScreen(event.profileId)

            SettingsUiEvent.DismissShizukuGuide -> dismissShizukuGuide()
            is SettingsUiEvent.SelectShizukuChapter -> selectShizukuGuideChapter(event.chapter)
            SettingsUiEvent.ToggleShizukuMasterEnabled -> toggleShizukuMasterEnabled()
            is SettingsUiEvent.ToggleShizukuFeature -> toggleShizukuFeature(event.feature)
            is SettingsUiEvent.ToggleShizukuExcludedPackage -> toggleShizukuExcludedPackage(event.packageName)
            SettingsUiEvent.GetShizuku -> openGetShizuku()
            SettingsUiEvent.OpenShizukuApp -> openShizukuApp()
            SettingsUiEvent.OpenDeveloperOptionsForShizuku -> openDeveloperOptionsForShizuku()
            SettingsUiEvent.OpenAboutPhoneForShizuku -> openAboutPhoneForShizuku()
            SettingsUiEvent.RequestShizukuPermission -> requestShizukuPermission()
            SettingsUiEvent.RefreshShizukuStatus -> refreshShizukuStatus()
            SettingsUiEvent.TestShizukuConnection -> testShizukuConnection()
            SettingsUiEvent.AutoGrantPermissionsViaShizuku -> autoGrantPermissionsViaShizuku()
            SettingsUiEvent.CopyShizukuAdbCommand -> copyShizukuAdbCommand()

            SettingsUiEvent.SubPageHapticTick -> triggerSubPageHapticTick()
            SettingsUiEvent.SubPageHapticConfirm -> triggerSubPageHapticConfirm()
            SettingsUiEvent.SubPageHapticBoundary -> triggerSubPageHapticBoundary()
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
            val catRows = state.selectedCategory.visibleRows(state)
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
        if (state.isSettingsSearchOpen) {
            dismissSettingsSearch()
            return true
        }
        if (state.pendingBackupRestore != null) {
            dismissBackupRestoreDialog()
            return true
        }
        if (state.activeDeveloperSheet != null) {
            dismissDeveloperGroupSheet()
            return true
        }
        if (state.showAboutArcDsModal) {
            dismissAboutArcDsModal()
            return true
        }
        if (state.pendingFolderResetRow != null) {
            dismissFolderResetDialog()
            return true
        }
        if (state.showLaunchBoxOptionsModal) {
            _uiState.update { it.copy(showLaunchBoxOptionsModal = false) }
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
        if (state.isSettingsSearchOpen) {
            handleSettingsSearchCommand(command)
            return
        }
        if (state.pendingBackupRestore != null) {
            handleBackupRestoreDialogCommand(command)
            return
        }
        if (state.activeDeveloperSheet != null) {
            handleDeveloperSheetCommand(command)
            return
        }
        if (state.showAboutArcDsModal) {
            handleAboutArcDsCommand(command)
            return
        }
        if (state.pendingFolderResetRow != null) {
            handleFolderResetDialogCommand(command)
            return
        }
        if (state.showCustomEmulatorDialog || state.showSteamGridKeyDialog ||
            state.showRommDialog || state.showRaDialog || state.showScraperQueueModal ||
            state.showLaunchBoxOptionsModal ||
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
            val categories = state.visibleCategories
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
                ControllerCommand.CONFIRM,
                ControllerCommand.MOVE_RIGHT -> {
                    _uiState.update { current ->
                        val catRows = current.selectedCategory.visibleRows(current)
                        val validIdx = if (current.focusedRow in catRows) {
                            current.focusedIndex
                        } else {
                            (catRows.firstOrNull() ?: current.selectedCategory.rows.first()).ordinal
                        }
                        current.copy(
                            focusedIndex = validIdx,
                            paneFocus = SettingsPaneFocus.CONTENT
                        )
                    }
                    haptics.confirm()
                    publishCurrentFocus()
                }
                ControllerCommand.MOVE_LEFT -> haptics.boundaryThud()
                else -> Unit
            }
            return
        }

        val catRows = state.selectedCategory.visibleRows(state)
        if (catRows.isEmpty()) return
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
            ControllerCommand.MOVE_RIGHT -> {
                if (canRowStepHorizontally(activeRow, state)) {
                    handleHorizontalStep(activeRow, forward = true)
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.CONFIRM -> activateRow(activeRow)
            else -> Unit
        }
    }

    fun selectCategory(category: SettingsCategory, focusContent: Boolean = false) {
        _uiState.update { current ->
            val visibleRows = category.visibleRows(current)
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

    fun focusRow(row: SettingsRow) {
        val category = SettingsCategory.categoryForRow(row)
        _uiState.update {
            it.copy(
                focusedIndex = row.ordinal,
                selectedCategory = category,
                paneFocus = SettingsPaneFocus.CONTENT
            )
        }
        haptics.tick()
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
        val currentState = _uiState.value
        val categories = currentState.visibleCategories
        if (categories.isEmpty()) return
        val idx = categories.indexOf(currentState.selectedCategory).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % categories.size else (idx - 1 + categories.size) % categories.size
        val nextCategory = categories[next]
        val keepContentFocus = currentState.paneFocus == SettingsPaneFocus.CONTENT
        _uiState.update { current ->
            val visibleRows = nextCategory.visibleRows(current)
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
            SettingsRow.THEME_PACK -> cycleThemePack(forward)
            SettingsRow.ANIMATED_BACKGROUND -> cycleAnimatedBackground(forward)
            SettingsRow.BACKGROUND_MOTION -> cycleBackgroundMotion(forward)
            SettingsRow.BOX_ART_STYLE -> togglePrefer3dBoxArt()
            SettingsRow.CONSOLE_LOGO_STYLE -> cycleConsoleLogoVariant(forward)
            SettingsRow.SCREEN_MODE -> cycleHardwareScreenMode(forward)
            SettingsRow.IMMERSIVE_MODE -> toggleImmersiveMode()
            SettingsRow.REFRESH_RATE_LOCK -> cycleRefreshRateLockMode(forward)
            SettingsRow.CONSOLE_VIEW_MODE -> cycleConsoleViewMode(forward)
            SettingsRow.CONSOLE_DENSITY -> cycleConsoleDensity(forward)
            SettingsRow.GAMES_VIEW_MODE -> cycleGamesViewMode(forward)
            SettingsRow.GAMES_DENSITY -> cycleGamesDensity(forward)
            SettingsRow.COMPANION_GAME_DIM -> cycleCompanionGameDimMode(forward)
            SettingsRow.UI_SOUND_PACK -> cycleUiSoundPack(forward)
            SettingsRow.UI_SFX_VOLUME -> setUiSfxVolume(_uiState.value.preferences.uiSfxVolume + delta)
            SettingsRow.MENU_MUSIC_VOLUME -> stepMenuMusicVolume(forward)
            SettingsRow.CONTROLLER_LAYOUT -> cycleControllerLayout(forward)
            SettingsRow.FLOATING_PROMPTS -> cycleFloatingPromptMode(forward)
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
            SettingsRow.PERFORMANCE_MODE -> cyclePerformanceMode(forward)
            else -> haptics.boundaryThud()
        }
    }

    override fun onSecondaryAction(command: ControllerCommand) {
        val state = _uiState.value
        if (state.isSettingsSearchOpen) {
            when (command) {
                ControllerCommand.ACTION_Y -> {
                    haptics.confirm()
                    _uiState.update { it.copy(settingsSearchKeyboardPulse = it.settingsSearchKeyboardPulse + 1L) }
                }
                ControllerCommand.ACTION_X -> {
                    if (state.settingsSearchQuery.isNotEmpty()) {
                        updateSettingsSearchQuery("")
                    } else {
                        haptics.boundaryThud()
                    }
                }
                ControllerCommand.RIGHT_STICK_UP -> handleSettingsSearchCommand(ControllerCommand.MOVE_UP)
                ControllerCommand.RIGHT_STICK_DOWN -> handleSettingsSearchCommand(ControllerCommand.MOVE_DOWN)
                else -> Unit
            }
            return
        }
        if (state.pendingBackupRestore != null) {
            when (command) {
                ControllerCommand.RIGHT_STICK_LEFT,
                ControllerCommand.RIGHT_STICK_UP -> handleBackupRestoreDialogCommand(ControllerCommand.MOVE_LEFT)
                ControllerCommand.RIGHT_STICK_RIGHT,
                ControllerCommand.RIGHT_STICK_DOWN -> handleBackupRestoreDialogCommand(ControllerCommand.MOVE_RIGHT)
                else -> Unit
            }
            return
        }
        if (state.activeDeveloperSheet != null) {
            when (command) {
                ControllerCommand.RIGHT_STICK_UP -> handleDeveloperSheetCommand(ControllerCommand.MOVE_UP)
                ControllerCommand.RIGHT_STICK_DOWN -> handleDeveloperSheetCommand(ControllerCommand.MOVE_DOWN)
                else -> Unit
            }
            return
        }
        if (state.showAboutArcDsModal) {
            when (command) {
                ControllerCommand.PREV_HUB -> selectAboutArcDsSection(AboutArcDsSection.WHATS_NEW)
                ControllerCommand.NEXT_HUB -> selectAboutArcDsSection(AboutArcDsSection.CREDITS)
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
            state.showLaunchBoxOptionsModal ||
            state.showCreditsModal || state.showControllerShortcutsGuide || state.showDeveloperLogsModal
        ) {
            when (command) {
                ControllerCommand.PREV_HUB,
                ControllerCommand.NEXT_HUB -> _subPageCommands.tryEmit(command)
                ControllerCommand.LEFT_STICK_CLICK,
                ControllerCommand.RIGHT_STICK_CLICK -> if (state.showDeveloperLogsModal) {
                    _subPageCommands.tryEmit(command)
                }
                ControllerCommand.TRIGGER_L2,
                ControllerCommand.TRIGGER_R2,
                ControllerCommand.ACTION_X,
                ControllerCommand.ACTION_Y -> if (state.showDeveloperLogsModal || state.showRommDialog) {
                    if (state.showRommDialog && command == ControllerCommand.ACTION_X && state.storageState.hasRemovableSdCard) {
                        toggleRomDownloadTarget()
                    } else {
                        _subPageCommands.tryEmit(command)
                    }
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
            ControllerCommand.ACTION_Y -> openSettingsSearch()
            ControllerCommand.ACTION_X,
            ControllerCommand.HOLD_ACTION_X -> {
                val focusedRow = state.focusedRow
                if (state.paneFocus == SettingsPaneFocus.CONTENT && hasCustomFolderOverride(focusedRow)) {
                    requestResetCustomFolder(focusedRow)
                } else if (state.displayState.hasSecondaryDisplay || state.hasDualScreen) {
                    cycleHardwareScreenMode(forward = true)
                } else {
                    haptics.boundaryThud()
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

    // ─────────────────────────────────────────────────────────────────────────
    // QUICK SETTINGS SEARCH (`Y`)
    // ─────────────────────────────────────────────────────────────────────────

    fun openSettingsSearch() {
        haptics.confirm()
        _uiState.update {
            it.copy(
                isSettingsSearchOpen = true,
                settingsSearchQuery = "",
                settingsSearchFocusedIndex = 0,
                settingsSearchKeyboardPulse = 0L
            )
        }
    }

    fun dismissSettingsSearch() {
        if (!_uiState.value.isSettingsSearchOpen) return
        haptics.back()
        _uiState.update {
            it.copy(
                isSettingsSearchOpen = false,
                settingsSearchQuery = "",
                settingsSearchFocusedIndex = 0
            )
        }
    }

    fun updateSettingsSearchQuery(query: String) {
        _uiState.update {
            it.copy(
                settingsSearchQuery = query,
                settingsSearchFocusedIndex = 0
            )
        }
    }

    fun focusSettingsSearchResult(index: Int) {
        val results = _uiState.value.settingsSearchResults
        if (results.isEmpty()) return
        val clamped = index.coerceIn(0, results.lastIndex)
        if (clamped == _uiState.value.settingsSearchFocusedIndex) return
        haptics.tick()
        _uiState.update { it.copy(settingsSearchFocusedIndex = clamped) }
    }

    fun selectSettingsSearchResult(row: SettingsRow) {
        val targetCategory = SettingsCategory.categoryForRow(row)
        _uiState.update {
            it.copy(
                isSettingsSearchOpen = false,
                settingsSearchQuery = "",
                settingsSearchFocusedIndex = 0,
                selectedCategory = targetCategory,
                focusedIndex = row.ordinal,
                paneFocus = SettingsPaneFocus.CONTENT
            )
        }
        haptics.confirm()
        publishCurrentFocus()
    }

    private fun handleSettingsSearchCommand(command: ControllerCommand) {
        val state = _uiState.value
        val results = state.settingsSearchResults
        when (command) {
            ControllerCommand.MOVE_UP -> {
                if (results.isEmpty() || state.settingsSearchFocusedIndex <= 0) {
                    haptics.boundaryThud()
                } else {
                    haptics.tick()
                    _uiState.update { it.copy(settingsSearchFocusedIndex = state.settingsSearchFocusedIndex - 1) }
                }
            }
            ControllerCommand.MOVE_DOWN -> {
                if (results.isEmpty() || state.settingsSearchFocusedIndex >= results.lastIndex) {
                    haptics.boundaryThud()
                } else {
                    haptics.tick()
                    _uiState.update { it.copy(settingsSearchFocusedIndex = state.settingsSearchFocusedIndex + 1) }
                }
            }
            ControllerCommand.CONFIRM -> {
                val target = results.getOrNull(state.settingsSearchFocusedIndex)
                if (target != null) {
                    selectSettingsSearchResult(target.row)
                } else {
                    haptics.confirm()
                    _uiState.update { it.copy(settingsSearchKeyboardPulse = it.settingsSearchKeyboardPulse + 1L) }
                }
            }
            else -> Unit
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // LAUNCHER BACKUP & RESTORE (SAF JSON)
    // ─────────────────────────────────────────────────────────────────────────

    fun requestExportLauncherBackup() {
        if (_uiState.value.isBackupBusy) return
        val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val fileName = "arcds_backup_$dateStamp.json"
        _effects.tryEmit(SettingsUiEffect.LaunchBackupExportPicker(fileName))
    }

    fun requestRestoreLauncherBackup() {
        if (_uiState.value.isBackupBusy) return
        _effects.tryEmit(SettingsUiEffect.LaunchBackupRestorePicker)
    }

    fun exportLauncherBackupToUri(destinationUri: Uri) {
        if (_uiState.value.isBackupBusy) return
        _uiState.update { it.copy(isBackupBusy = true) }
        viewModelScope.launch {
            backupManager.exportToUri(destinationUri)
                .onSuccess {
                    _uiState.update { it.copy(isBackupBusy = false) }
                    haptics.confirm()
                    coordinator.postMessage("Launcher backup exported (API keys & passwords excluded).")
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBackupBusy = false) }
                    haptics.boundaryThud()
                    coordinator.postMessage(err.message ?: "Could not export launcher backup.")
                }
        }
    }

    fun inspectLauncherBackupFromUri(sourceUri: Uri) {
        if (_uiState.value.isBackupBusy) return
        _uiState.update { it.copy(isBackupBusy = true) }
        viewModelScope.launch {
            backupManager.inspectBackupUri(sourceUri)
                .onSuccess { payload ->
                    val formattedExportTime = if (payload.exportedAtEpochMs > 0L) {
                        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(payload.exportedAtEpochMs))
                    } else {
                        "Snapshot"
                    }
                    _uiState.update {
                        it.copy(
                            isBackupBusy = false,
                            pendingBackupRestore = BackupRestorePreview(
                                exportedAtIso = formattedExportTime,
                                appVersionName = payload.appVersionName.ifBlank { "ArcDS" },
                                gamesCount = payload.games.size,
                                collectionsCount = payload.collections.size,
                                customEmulatorsCount = payload.customEmulators.size,
                                sourceUriString = sourceUri.toString()
                            ),
                            pendingBackupRestoreFocusedIndex = 1
                        )
                    }
                    haptics.confirm()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBackupBusy = false) }
                    haptics.boundaryThud()
                    coordinator.postMessage(err.message ?: "Invalid or unreadable ArcDS backup file.")
                }
        }
    }

    fun dismissBackupRestoreDialog() {
        if (_uiState.value.pendingBackupRestore == null) return
        haptics.back()
        _uiState.update {
            it.copy(
                pendingBackupRestore = null,
                pendingBackupRestoreFocusedIndex = 1
            )
        }
    }

    fun confirmRestoreLauncherBackup() {
        val preview = _uiState.value.pendingBackupRestore ?: return
        val uri = runCatching { Uri.parse(preview.sourceUriString) }.getOrNull()
        if (uri == null) {
            dismissBackupRestoreDialog()
            return
        }
        _uiState.update {
            it.copy(
                pendingBackupRestore = null,
                isBackupBusy = true
            )
        }
        viewModelScope.launch {
            backupManager.restoreFromUri(uri)
                .onSuccess { summary ->
                    val latestPrefs = preferencesDataSource.preferencesFlow.first()
                    artworkDiskCache.setCustomArtworkFolderUri(latestPrefs.artworkFolderUri)
                    refreshArtworkCacheStats()
                    _uiState.update { it.copy(isBackupBusy = false) }
                    haptics.confirm()
                    coordinator.postMessage(
                        "Backup restored: layouts, preferences, ${summary.collectionsRestored} collections & ${summary.customEmulatorsRestored} custom cores."
                    )
                    publishCurrentFocus()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBackupBusy = false) }
                    haptics.boundaryThud()
                    coordinator.postMessage(err.message ?: "Could not restore launcher backup.")
                }
        }
    }

    private fun handleBackupRestoreDialogCommand(command: ControllerCommand) {
        val idx = _uiState.value.pendingBackupRestoreFocusedIndex
        when (command) {
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.MOVE_UP -> {
                if (idx != 0) {
                    _uiState.update { it.copy(pendingBackupRestoreFocusedIndex = 0) }
                    haptics.tick()
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.MOVE_DOWN -> {
                if (idx != 1) {
                    _uiState.update { it.copy(pendingBackupRestoreFocusedIndex = 1) }
                    haptics.tick()
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.CONFIRM -> {
                if (idx == 1) confirmRestoreLauncherBackup() else dismissBackupRestoreDialog()
            }
            else -> Unit
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 5-TAP DEVELOPER UNLOCK, UNIFIED ABOUT ARCDS & CONDENSED DEVELOPER SHEETS
    // ─────────────────────────────────────────────────────────────────────────

    fun tapVersionCardForDeveloperUnlock() {
        val state = _uiState.value
        if (state.preferences.isDeveloperTabVisible) {
            haptics.tick()
            coordinator.postMessage("Developer options are already active.")
            return
        }
        val nextCount = state.developerUnlockTapCount + 1
        if (nextCount >= 5) {
            _uiState.update { it.copy(developerUnlockTapCount = 0) }
            haptics.confirm()
            viewModelScope.launch {
                preferencesDataSource.setDeveloperModeUnlocked(true)
            }
            coordinator.postMessage("Developer options unlocked in Settings.")
        } else {
            _uiState.update { it.copy(developerUnlockTapCount = nextCount) }
            haptics.tick()
            val remaining = 5 - nextCount
            if (remaining in 1..3) {
                coordinator.postMessage("$remaining tap${if (remaining == 1) "" else "s"} away from Developer options.")
            }
        }
    }

    fun hideDeveloperOptions() {
        haptics.confirm()
        _uiState.update {
            it.copy(
                activeDeveloperSheet = null,
                developerUnlockTapCount = 0,
                selectedCategory = SettingsCategory.SYSTEM,
                focusedIndex = SettingsRow.PERFORMANCE_MODE.ordinal,
                paneFocus = SettingsPaneFocus.RAIL
            )
        }
        viewModelScope.launch {
            preferencesDataSource.hideDeveloperOptionsAndResetDiagnostics()
        }
        coordinator.postMessage("Developer options hidden and active diagnostics turned off.")
        publishCurrentFocus()
    }

    fun openAboutArcDsModal(initialSection: AboutArcDsSection = AboutArcDsSection.WHATS_NEW) {
        val digest = ChangelogParser.buildSummaryDigest(
            markdown = changelogProvider(),
            currentVersionName = BuildConfig.VERSION_NAME,
            isPostUpdate = false
        )
        haptics.confirm()
        _uiState.update {
            it.copy(
                showAboutArcDsModal = true,
                aboutArcDsSection = initialSection,
                aboutChangelogDigest = digest
            )
        }
    }

    fun selectAboutArcDsSection(section: AboutArcDsSection) {
        if (_uiState.value.aboutArcDsSection == section) return
        haptics.tick()
        _uiState.update { it.copy(aboutArcDsSection = section) }
    }

    fun dismissAboutArcDsModal() {
        if (!_uiState.value.showAboutArcDsModal) return
        haptics.back()
        _uiState.update { it.copy(showAboutArcDsModal = false) }
    }

    private fun handleAboutArcDsCommand(command: ControllerCommand) {
        when (command) {
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.MOVE_UP,
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.CONFIRM -> _subPageCommands.tryEmit(command)
            else -> Unit
        }
    }

    fun openDeveloperGroupSheet(sheet: DeveloperGroupSheet) {
        haptics.confirm()
        _uiState.update {
            it.copy(
                activeDeveloperSheet = sheet,
                developerSheetFocusedIndex = 0
            )
        }
    }

    fun dismissDeveloperGroupSheet() {
        if (_uiState.value.activeDeveloperSheet == null) return
        haptics.back()
        _uiState.update {
            it.copy(
                activeDeveloperSheet = null,
                developerSheetFocusedIndex = 0
            )
        }
        publishCurrentFocus()
    }

    fun focusDeveloperSheetItem(index: Int) {
        val items = _uiState.value.developerSheetItems
        if (items.isEmpty()) return
        val clamped = index.coerceIn(0, items.lastIndex)
        if (clamped == _uiState.value.developerSheetFocusedIndex) return
        haptics.tick()
        _uiState.update { it.copy(developerSheetFocusedIndex = clamped) }
    }

    fun activateDeveloperSheetItem(index: Int) {
        val state = _uiState.value
        val sheet = state.activeDeveloperSheet ?: return
        val items = SettingsPresentationBuilder.buildDeveloperSheetItems(sheet, state)
        if (items.isEmpty()) return
        val clamped = index.coerceIn(0, items.lastIndex)
        _uiState.update { it.copy(developerSheetFocusedIndex = clamped) }
        when (items[clamped].id) {
            "trace_input" -> toggleDeveloperTraceInput()
            "trace_launch" -> toggleDeveloperTraceLaunch()
            "trace_network_media" -> toggleDeveloperTraceNetworkMedia()
            "trace_dual_screen" -> toggleDeveloperTraceDualScreen()
            "trace_video" -> toggleDeveloperTraceVideo()
            "overlay_hud" -> toggleDeveloperOverlayHud()
            "overlay_input_focus" -> toggleDeveloperOverlayInputFocus()
            "overlay_artwork_info" -> toggleDeveloperOverlayArtworkInfo()
            "overlay_display_focus" -> toggleDeveloperOverlayDisplayFocus()
            "maint_export_bundle" -> exportFullDiagnosticBundle()
            "maint_stress_test" -> {
                dismissDeveloperGroupSheet()
                startFullAppStressTest(_uiState.value.selectedStressTestTarget)
            }
            "maint_force_gc" -> forceGcAndLeakCheck()
            "maint_low_memory" -> simulateLowMemoryTrim()
            "maint_clear_ram" -> clearCoilRamCacheAndDumpStats()
        }
    }

    fun cycleStressTestTarget(forward: Boolean) {
        val next = com.kvn92.arcds.data.model.StressTestTarget.next(_uiState.value.selectedStressTestTarget, forward)
        haptics.tick()
        _uiState.update { it.copy(selectedStressTestTarget = next) }
    }

    private fun handleDeveloperSheetCommand(command: ControllerCommand) {
        val state = _uiState.value
        val items = state.developerSheetItems
        if (items.isEmpty()) return
        val idx = state.developerSheetFocusedIndex.coerceIn(0, items.lastIndex)
        when (command) {
            ControllerCommand.MOVE_UP -> {
                if (idx <= 0) haptics.boundaryThud() else focusDeveloperSheetItem(idx - 1)
            }
            ControllerCommand.MOVE_DOWN -> {
                if (idx >= items.lastIndex) haptics.boundaryThud() else focusDeveloperSheetItem(idx + 1)
            }
            ControllerCommand.MOVE_LEFT -> {
                if (items[idx].id == "maint_stress_test") {
                    cycleStressTestTarget(forward = false)
                } else {
                    activateDeveloperSheetItem(idx)
                }
            }
            ControllerCommand.MOVE_RIGHT -> {
                if (items[idx].id == "maint_stress_test") {
                    cycleStressTestTarget(forward = true)
                } else {
                    activateDeveloperSheetItem(idx)
                }
            }
            ControllerCommand.CONFIRM -> activateDeveloperSheetItem(idx)
            else -> Unit
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // EMULATOR PROFILES WORKSPACE
    // ─────────────────────────────────────────────────────────────────────────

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

    fun expandEmulatorRail() {
        if (_uiState.value.emulatorPaneFocus == EmulatorProfilesPaneFocus.CORES) {
            handleEmulatorDialogCommand(ControllerCommand.BACK)
        }
    }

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
            // 1. Appearance
            SettingsRow.THEME_PACK -> cycleThemePack(forward = true)
            SettingsRow.ANIMATED_BACKGROUND -> cycleAnimatedBackground(forward = true)
            SettingsRow.BACKGROUND_MOTION -> cycleBackgroundMotion(forward = true)
            SettingsRow.REDUCE_MOTION -> toggleReduceMotion()
            SettingsRow.BOX_ART_STYLE -> togglePrefer3dBoxArt()
            SettingsRow.CONSOLE_LOGO_STYLE -> cycleConsoleLogoVariant(forward = true)

            // 2. Display
            SettingsRow.SCREEN_MODE -> cycleHardwareScreenMode(forward = true)
            SettingsRow.IMMERSIVE_MODE -> toggleImmersiveMode()
            SettingsRow.REFRESH_RATE_LOCK -> cycleRefreshRateLockMode(forward = true)
            SettingsRow.CONSOLE_VIEW_MODE -> cycleConsoleViewMode(forward = true)
            SettingsRow.CONSOLE_DENSITY -> cycleConsoleDensity(forward = true)
            SettingsRow.GAMES_VIEW_MODE -> cycleGamesViewMode(forward = true)
            SettingsRow.GAMES_DENSITY -> cycleGamesDensity(forward = true)
            SettingsRow.SCREEN_LAUNCH_ROUTING -> openScreenRoutingModal()
            SettingsRow.COMPANION_GAME_DIM -> cycleCompanionGameDimMode(forward = true)

            // 3. Audio
            SettingsRow.UI_SOUND_PACK -> cycleUiSoundPack(forward = true)
            SettingsRow.UI_SFX_VOLUME -> setUiSfxVolume(
                if (_uiState.value.preferences.uiSfxVolume >= 0.99f) 0.2f else _uiState.value.preferences.uiSfxVolume + 0.2f
            )
            SettingsRow.MENU_MUSIC_VOLUME -> {
                val current = _uiState.value.preferences.effectiveMenuMusicPercent
                val next = if (current >= 100) 0 else current + 20
                setMenuMusicVolumePercent(next)
            }

            // 4. Controls
            SettingsRow.CONTROLLER_LAYOUT -> cycleControllerLayout(forward = true)
            SettingsRow.FLOATING_PROMPTS -> cycleFloatingPromptMode(forward = true)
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

            // 5. Library & Media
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
            SettingsRow.SCAN_ROMS -> scanRomFolder()
            SettingsRow.ARTWORK_FOLDER -> _effects.tryEmit(SettingsUiEffect.LaunchArtworkFolderPicker)
            SettingsRow.SCRAPE_ARTWORK -> _uiState.update { it.copy(showScraperQueueModal = true) }
            SettingsRow.LAUNCHBOX_SCRAPER_OPTIONS -> _uiState.update { it.copy(showLaunchBoxOptionsModal = true) }
            SettingsRow.STEAMGRIDDB_KEY -> _uiState.update { it.copy(showSteamGridKeyDialog = true) }
            SettingsRow.CLEAR_ARTWORK_CACHE -> clearArtworkCache()

            // 6. Emulators
            SettingsRow.EMULATOR_PROFILES -> _uiState.update { openEmulatorProfilesState(it) }
            SettingsRow.AUTO_CLOSE_EMULATORS -> toggleAutoCloseBackgroundEmulators()
            SettingsRow.SHIZUKU_CONTROL -> openShizukuGuide()

            // 7. Services
            SettingsRow.ROMM_SERVER -> _uiState.update {
                it.copy(
                    showRommDialog = true,
                    rommLoginBusy = false,
                    rommLoginError = null,
                    rommLoginFailedSlots = emptySet(),
                    rommLoginFocusSlot = null
                )
            }
            SettingsRow.RETRO_ACHIEVEMENTS -> _uiState.update {
                it.copy(
                    showRaDialog = true,
                    raLoginBusy = false,
                    raLoginError = null,
                    raLoginFailedSlots = emptySet(),
                    raLoginFocusSlot = null
                )
            }

            // 8. System
            SettingsRow.PERFORMANCE_MODE -> cyclePerformanceMode(forward = true)
            SettingsRow.ONBOARDING_WIZARD -> coordinator.openOnboardingWizard(firstRun = false)
            SettingsRow.PERMISSIONS_CHECKLIST -> coordinator.openPermissionsChecklist(firstRun = false)
            SettingsRow.EXPORT_BACKUP -> requestExportLauncherBackup()
            SettingsRow.RESTORE_BACKUP -> requestRestoreLauncherBackup()
            SettingsRow.CHECK_UPDATES -> handleCheckOrInstallUpdate()
            SettingsRow.ABOUT_ARCDS -> openAboutArcDsModal()

            // 9. Developer
            SettingsRow.DEVELOPER_VIEW_LOGS -> _uiState.update {
                it.copy(showDeveloperLogsModal = true, developerLogStatus = "")
            }
            SettingsRow.DEV_SPIKE_PROFILER -> toggleDeveloperSpikeProfiler()
            SettingsRow.DEV_DUAL_SCREEN_SIMULATOR -> togglePortraitDualScreenSimulator()
            SettingsRow.DEVELOPER_SHOW_ALL_CONSOLES -> toggleDevShowAllConsoles()
            SettingsRow.DEV_SUBSYSTEM_TRACERS -> openDeveloperGroupSheet(DeveloperGroupSheet.SUBSYSTEM_TRACERS)
            SettingsRow.DEV_DEBUG_OVERLAYS -> openDeveloperGroupSheet(DeveloperGroupSheet.DEBUG_OVERLAYS)
            SettingsRow.DEV_MAINTENANCE_SUITE -> openDeveloperGroupSheet(DeveloperGroupSheet.MAINTENANCE_SUITE)
            SettingsRow.DEV_HIDE_OPTIONS -> hideDeveloperOptions()
        }
        publishCurrentFocus()
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PREFERENCE MUTATIONS & SUB-PAGE LOGIC
    // ─────────────────────────────────────────────────────────────────────────

    fun setScreenMode(mode: ScreenModePreference) {
        viewModelScope.launch {
            preferencesDataSource.setScreenModePreference(mode)
        }
        haptics.confirm()
    }

    private fun cycleHardwareScreenMode(forward: Boolean) {
        val modes = SettingsPresentationBuilder.HARDWARE_SCREEN_MODES
        val currentIdx = modes.indexOf(_uiState.value.preferences.screenModePreference)
        val nextIdx = when {
            currentIdx < 0 -> 0
            forward -> (currentIdx + 1) % modes.size
            else -> (currentIdx - 1 + modes.size) % modes.size
        }
        val next = modes[nextIdx]
        setScreenMode(next)
        coordinator.postMessage("Display mode: ${next.label}.")
    }

    fun togglePortraitDualScreenSimulator() {
        val current = _uiState.value.preferences.screenModePreference
        val next = if (current == ScreenModePreference.SIMULATED_DUAL_PORTRAIT) {
            ScreenModePreference.AUTO
        } else {
            ScreenModePreference.SIMULATED_DUAL_PORTRAIT
        }
        viewModelScope.launch {
            if (next == ScreenModePreference.SIMULATED_DUAL_PORTRAIT) {
                preferencesDataSource.setDeveloperModeUnlocked(true)
            }
            preferencesDataSource.setScreenModePreference(next)
        }
        coordinator.postMessage(
            if (next == ScreenModePreference.SIMULATED_DUAL_PORTRAIT) {
                "Portrait Dual-Screen Simulator ON."
            } else {
                "Portrait Dual-Screen Simulator OFF (returned to Auto)."
            }
        )
    }

    fun toggleSwapDisplays() {
        val next = !_uiState.value.preferences.swapDisplays
        viewModelScope.launch {
            preferencesDataSource.setSwapDisplays(next)
        }
    }

    fun setDefaultAppLaunchScreenExplicit(screen: AppLaunchScreen) {
        viewModelScope.launch {
            preferencesDataSource.setDefaultAppLaunchScreen(screen)
        }
        coordinator.postMessage("Default Android app screen: ${screen.label}.")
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
                ShizukuPowerFeature.SEAMLESS_AUTO_CLOSE_ON_SWITCH,
                ShizukuPowerFeature.CLOSE_ON_GAME_SWITCH ->
                    preferencesDataSource.setAutoCloseBackgroundEmulators(!prefs.seamlessAutoCloseEmulatorsOnSwitch)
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
        haptics.tick()
        coordinator.postMessage("Bottom screen during games: ${next.label}.")
    }

    fun setControllerLayout(preset: ControllerLayoutPreset) {
        viewModelScope.launch {
            preferencesDataSource.setControllerLayout(preset)
        }
        haptics.tick()
        coordinator.postMessage("Controller layout: ${preset.label} (${preset.subtitle}).")
    }

    private fun cycleControllerLayout(forward: Boolean) {
        val values = ControllerLayoutPreset.entries
        val idx = values.indexOf(_uiState.value.preferences.controllerLayout).coerceAtLeast(0)
        val next = if (forward) values[(idx + 1) % values.size] else values[(idx - 1 + values.size) % values.size]
        setControllerLayout(next)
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

    fun toggleImmersiveMode() {
        val next = !_uiState.value.preferences.immersiveModeEnabled
        viewModelScope.launch {
            preferencesDataSource.setImmersiveModeEnabled(next)
        }
        haptics.tick()
        coordinator.postMessage(
            if (next) "Immersive Mode enabled — system bars hidden." else "Immersive Mode off — system bars visible."
        )
    }

    fun cycleConsoleViewMode(forward: Boolean = true) {
        val modes = com.kvn92.arcds.data.model.LibraryViewMode.consoleEntries
        val idx = modes.indexOf(_uiState.value.preferences.consoleViewMode.coerceForConsoles()).coerceAtLeast(0)
        val next = if (forward) modes[(idx + 1) % modes.size] else modes[(idx - 1 + modes.size) % modes.size]
        viewModelScope.launch { preferencesDataSource.setConsoleViewMode(next) }
        haptics.tick()
        coordinator.postMessage("Console View: ${next.label}.")
    }

    fun cycleConsoleDensity(forward: Boolean = true) {
        val prefs = _uiState.value.preferences
        val consoleMode = prefs.consoleViewMode.coerceForConsoles()
        val isList = consoleMode == com.kvn92.arcds.data.model.LibraryViewMode.LIST
        val densities = if (isList) {
            com.kvn92.arcds.data.model.LibraryDisplayDensity.listEntries
        } else {
            com.kvn92.arcds.data.model.LibraryDisplayDensity.gridEntries
        }
        val active = if (isList) {
            prefs.consoleListDensity.coerceForList()
        } else {
            prefs.consoleGridDensity.coerceForGrid()
        }
        val idx = densities.indexOf(active).coerceAtLeast(0)
        val next = if (forward) densities[(idx + 1) % densities.size] else densities[(idx - 1 + densities.size) % densities.size]
        viewModelScope.launch {
            when (consoleMode) {
                com.kvn92.arcds.data.model.LibraryViewMode.GRID -> preferencesDataSource.setConsoleGridDensity(next)
                com.kvn92.arcds.data.model.LibraryViewMode.LIST -> preferencesDataSource.setConsoleListDensity(next)
                com.kvn92.arcds.data.model.LibraryViewMode.CAROUSEL,
                com.kvn92.arcds.data.model.LibraryViewMode.BOOKSHELF -> {
                    preferencesDataSource.setConsoleGridDensity(next)
                    preferencesDataSource.setConsoleListDensity(next.coerceForList())
                }
            }
        }
        haptics.tick()
        coordinator.postMessage("Console Density: ${next.label}.")
    }

    fun cycleGamesViewMode(forward: Boolean = true) {
        val modes = com.kvn92.arcds.data.model.LibraryViewMode.gameEntries
        val idx = modes.indexOf(_uiState.value.preferences.gamesViewMode).coerceAtLeast(0)
        val next = if (forward) modes[(idx + 1) % modes.size] else modes[(idx - 1 + modes.size) % modes.size]
        viewModelScope.launch { preferencesDataSource.setGamesViewMode(next) }
        haptics.tick()
        coordinator.postMessage("Game Library View: ${next.label}.")
    }

    fun cycleGamesDensity(forward: Boolean = true) {
        val prefs = _uiState.value.preferences
        val densities = when (prefs.gamesViewMode) {
            com.kvn92.arcds.data.model.LibraryViewMode.LIST ->
                com.kvn92.arcds.data.model.LibraryDisplayDensity.listEntries
            com.kvn92.arcds.data.model.LibraryViewMode.BOOKSHELF ->
                com.kvn92.arcds.data.model.LibraryDisplayDensity.bookshelfEntries
            else ->
                com.kvn92.arcds.data.model.LibraryDisplayDensity.gridEntries
        }
        val active = when (prefs.gamesViewMode) {
            com.kvn92.arcds.data.model.LibraryViewMode.LIST -> prefs.gamesListDensity.coerceForList()
            com.kvn92.arcds.data.model.LibraryViewMode.BOOKSHELF -> prefs.gamesBookshelfDensity.coerceForBookshelf()
            else -> prefs.gamesGridDensity.coerceForGrid()
        }
        val idx = densities.indexOf(active).coerceAtLeast(0)
        val next = if (forward) densities[(idx + 1) % densities.size] else densities[(idx - 1 + densities.size) % densities.size]
        viewModelScope.launch {
            when (prefs.gamesViewMode) {
                com.kvn92.arcds.data.model.LibraryViewMode.GRID -> preferencesDataSource.setGamesGridDensity(next)
                com.kvn92.arcds.data.model.LibraryViewMode.LIST -> preferencesDataSource.setGamesListDensity(next)
                com.kvn92.arcds.data.model.LibraryViewMode.BOOKSHELF -> preferencesDataSource.setGamesBookshelfDensity(next)
                com.kvn92.arcds.data.model.LibraryViewMode.CAROUSEL -> {
                    preferencesDataSource.setGamesGridDensity(next)
                    preferencesDataSource.setGamesListDensity(next.coerceForList())
                }
            }
        }
        haptics.tick()
        val label = if (prefs.gamesViewMode == com.kvn92.arcds.data.model.LibraryViewMode.BOOKSHELF) {
            "${next.label} (${next.bookshelfVisibleShelves} Shelves)"
        } else {
            next.label
        }
        coordinator.postMessage("Game Library Density: $label.")
    }

    fun cycleConsoleSortOrder(forward: Boolean = true) {
        val options = com.kvn92.arcds.data.model.ConsoleSortOrder.userEntries
        val current = _uiState.value.preferences.consoleSortOrder
        val idx = options.indexOf(current).coerceAtLeast(0)
        val next = if (forward) options[(idx + 1) % options.size] else options[(idx - 1 + options.size) % options.size]
        viewModelScope.launch { preferencesDataSource.setConsoleSortOrder(next) }
        haptics.tick()
        coordinator.postMessage("Console Sort: ${next.label}.")
    }

    fun togglePrefer3dBoxArt() {
        val next = !_uiState.value.preferences.prefer3dBoxArt
        viewModelScope.launch { preferencesDataSource.setPrefer3dBoxArt(next) }
        haptics.tick()
        coordinator.postMessage(
            if (next) "Box Art Style: 3D Box Preferred." else "Box Art Style: 2D Flat."
        )
    }

    fun cycleFloatingPromptMode(forward: Boolean = true) {
        val modes = FloatingPromptMode.entries
        val idx = modes.indexOf(_uiState.value.preferences.floatingPromptMode).coerceAtLeast(0)
        val next = if (forward) modes[(idx + 1) % modes.size] else modes[(idx - 1 + modes.size) % modes.size]
        viewModelScope.launch {
            preferencesDataSource.setFloatingPromptMode(next)
        }
        haptics.tick()
        coordinator.postMessage("Floating button prompts: ${next.label}.")
    }

    fun toggleFloatingPrompts() {
        cycleFloatingPromptMode(forward = true)
    }

    fun setInputModePreference(pref: InputModePreference) {
        viewModelScope.launch { preferencesDataSource.setInputModePreference(pref) }
        haptics.tick()
    }

    fun setButtonGlyphStyle(style: ButtonGlyphStyle) {
        viewModelScope.launch { preferencesDataSource.setButtonGlyphStyle(style) }
        haptics.tick()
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

    fun toggleRomDownloadTarget() {
        val prefs = _uiState.value.preferences
        val next = if (prefs.romDownloadTarget == RomDownloadTarget.INTERNAL) {
            if (prefs.secondaryRomFolderUri.isNullOrBlank()) {
                haptics.boundaryThud()
                coordinator.postMessage("Connect an SD Card ROM Folder in Library & Media first to save downloads there.")
                return
            }
            RomDownloadTarget.SECONDARY_SD
        } else {
            RomDownloadTarget.INTERNAL
        }
        haptics.confirm()
        viewModelScope.launch {
            preferencesDataSource.setRomDownloadTarget(next)
        }
        coordinator.postMessage("New RomM downloads will save to ${next.label}.")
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
                    coordinator.postMessage("SD Card ROM folder removed. Re-scanning library...")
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
            authMode = if (trimmedToken.isNotEmpty()) RommAuthMode.API_TOKEN else RommAuthMode.ACCOUNT
        )
    }

    fun saveRommConfig(
        baseUrl: String,
        username: String,
        password: String,
        apiToken: String,
        authMode: RommAuthMode
    ) {
        val trimmedUrl = baseUrl.trim()
        val trimmedUser = username.trim()
        val trimmedToken = apiToken.trim()
        val isClearAll = trimmedUrl.isEmpty() && trimmedUser.isEmpty() && password.isEmpty() && trimmedToken.isEmpty()
        if (isClearAll) {
            _uiState.update {
                it.copy(
                    showRommDialog = false,
                    rommLoginBusy = false,
                    rommLoginError = null,
                    rommLoginFailedSlots = emptySet(),
                    rommLoginFocusSlot = null
                )
            }
            viewModelScope.launch {
                preferencesDataSource.setRommConfig(
                    baseUrl = "",
                    username = "",
                    password = "",
                    apiToken = "",
                    authMode = authMode
                )
                rommClient.configure(
                    baseUrl = "",
                    username = "",
                    password = "",
                    readOnlyApiToken = "",
                    authMode = authMode
                )
                gameDao.deleteAllCloudGames()
                _uiState.update { it.copy(rommStatus = "Cleared") }
                coordinator.postMessage("RomM server configuration cleared.")
            }
            return
        }

        val validationFailure = ServiceLoginErrorClassifier.validateRommInputs(
            baseUrl = trimmedUrl,
            username = trimmedUser,
            password = password,
            apiToken = trimmedToken,
            authMode = authMode
        )
        if (validationFailure != null) {
            haptics.boundaryThud()
            _uiState.update {
                it.copy(
                    rommLoginBusy = false,
                    rommLoginError = validationFailure.message,
                    rommLoginFailedSlots = validationFailure.failedSlots,
                    rommLoginFocusSlot = validationFailure.focusSlot,
                    rommLoginErrorPulse = it.rommLoginErrorPulse + 1L
                )
            }
            return
        }

        val prevPrefs = _uiState.value.preferences
        val prevUrl = prevPrefs.rommBaseUrl
        val prevUser = prevPrefs.rommUsername
        val prevPass = prevPrefs.rommPassword
        val prevToken = prevPrefs.rommApiToken
        val prevMode = prevPrefs.rommAuthMode

        _uiState.update {
            it.copy(
                rommLoginBusy = true,
                rommLoginError = null,
                rommLoginFailedSlots = emptySet(),
                rommLoginFocusSlot = null,
                rommStatus = "Verifying connection..."
            )
        }
        viewModelScope.launch {
            rommClient.configure(
                baseUrl = trimmedUrl,
                username = trimmedUser,
                password = password,
                readOnlyApiToken = trimmedToken,
                authMode = authMode
            )
            val pingResult = rommClient.ping()
            val normalizedInput = com.kvn92.arcds.data.remote.impl.RommJsonParser.normalizeBaseUrl(trimmedUrl)
            val resolvedUrl = rommClient.resolvedBaseUrl()
            val schemeSwitched = !com.kvn92.arcds.data.remote.impl.RommJsonParser.hasExplicitScheme(trimmedUrl) &&
                resolvedUrl.isNotBlank() &&
                resolvedUrl != normalizedInput
            val finalUrl = if (schemeSwitched) resolvedUrl else trimmedUrl
            pingResult
                .onSuccess {
                    preferencesDataSource.setRommConfig(
                        baseUrl = finalUrl,
                        username = trimmedUser,
                        password = password,
                        apiToken = trimmedToken,
                        authMode = authMode
                    )
                    _uiState.update {
                        it.copy(
                            showRommDialog = false,
                            rommLoginBusy = false,
                            rommLoginError = null,
                            rommLoginFailedSlots = emptySet(),
                            rommLoginFocusSlot = null,
                            rommStatus = "Connected — syncing library..."
                        )
                    }
                    haptics.confirm()
                    coordinator.postMessage("Connected to RomM server! Syncing library...")
                    syncRommLibrary()
                }
                .onFailure { err ->
                    // Roll back client credentials so unverified values never leak into requests.
                    rommClient.configure(
                        baseUrl = prevUrl,
                        username = prevUser,
                        password = prevPass,
                        readOnlyApiToken = prevToken,
                        authMode = prevMode
                    )
                    val failure = ServiceLoginErrorClassifier.classifyRommError(
                        throwable = err,
                        authMode = authMode,
                        baseUrl = trimmedUrl
                    )
                    developerLogRecorder?.recordError("RomM", failure.message, err)
                    haptics.boundaryThud()
                    _uiState.update {
                        it.copy(
                            rommLoginBusy = false,
                            rommLoginError = failure.message,
                            rommLoginFailedSlots = failure.failedSlots,
                            rommLoginFocusSlot = failure.focusSlot,
                            rommLoginErrorPulse = it.rommLoginErrorPulse + 1L,
                            rommStatus = failure.message
                        )
                    }
                    coordinator.postMessage(failure.message)
                }
        }
    }

    fun dismissRommDialog() {
        _uiState.update {
            it.copy(
                showRommDialog = false,
                rommLoginBusy = false,
                rommLoginError = null,
                rommLoginFailedSlots = emptySet(),
                rommLoginFocusSlot = null
            )
        }
    }

    fun syncRommLibrary() {
        if (_uiState.value.isSyncingRomm) return
        val prefs = _uiState.value.preferences
        if (prefs.rommBaseUrl.isBlank()) {
            _uiState.update {
                it.copy(
                    showRommDialog = true,
                    rommLoginBusy = false,
                    rommLoginError = null,
                    rommLoginFailedSlots = emptySet(),
                    rommLoginFocusSlot = null
                )
            }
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
        if (cleanUser.isEmpty() && cleanKey.isEmpty()) {
            _uiState.update {
                it.copy(
                    showRaDialog = false,
                    raLoginBusy = false,
                    raLoginError = null,
                    raLoginFailedSlots = emptySet(),
                    raLoginFocusSlot = null
                )
            }
            viewModelScope.launch {
                preferencesDataSource.setRetroAchievementsConfig("", "")
                retroAchievementsClient.configure("", "")
                _uiState.update { it.copy(raStatus = "Not connected") }
                coordinator.postMessage("RetroAchievements account cleared.")
            }
            return
        }

        val validationFailure = ServiceLoginErrorClassifier.validateRaInputs(cleanUser, cleanKey)
        if (validationFailure != null) {
            haptics.boundaryThud()
            _uiState.update {
                it.copy(
                    raLoginBusy = false,
                    raLoginError = validationFailure.message,
                    raLoginFailedSlots = validationFailure.failedSlots,
                    raLoginFocusSlot = validationFailure.focusSlot,
                    raLoginErrorPulse = it.raLoginErrorPulse + 1L
                )
            }
            return
        }

        val prevPrefs = _uiState.value.preferences
        val prevUser = prevPrefs.raUsername
        val prevKey = prevPrefs.raApiKey

        _uiState.update {
            it.copy(
                raLoginBusy = true,
                raLoginError = null,
                raLoginFailedSlots = emptySet(),
                raLoginFocusSlot = null,
                raStatus = "Verifying account..."
            )
        }
        viewModelScope.launch {
            retroAchievementsClient.configure(cleanUser, cleanKey)
            retroAchievementsClient.fetchUserSummary()
                .onSuccess { summary ->
                    preferencesDataSource.setRetroAchievementsConfig(cleanUser, cleanKey)
                    val rankText = summary.rank?.let { " • #$it" }.orEmpty()
                    _uiState.update {
                        it.copy(
                            showRaDialog = false,
                            raLoginBusy = false,
                            raLoginError = null,
                            raLoginFailedSlots = emptySet(),
                            raLoginFocusSlot = null,
                            raStatus = "${summary.username} • ${summary.totalPoints} pts$rankText"
                        )
                    }
                    haptics.confirm()
                    coordinator.postMessage("Signed in to RetroAchievements as ${summary.username}.")
                }
                .onFailure { err ->
                    retroAchievementsClient.configure(prevUser, prevKey)
                    val failure = ServiceLoginErrorClassifier.classifyRaError(err)
                    developerLogRecorder?.recordError("RetroAchievements", failure.message, err)
                    haptics.boundaryThud()
                    _uiState.update {
                        it.copy(
                            raLoginBusy = false,
                            raLoginError = failure.message,
                            raLoginFailedSlots = failure.failedSlots,
                            raLoginFocusSlot = failure.focusSlot,
                            raLoginErrorPulse = it.raLoginErrorPulse + 1L,
                            raStatus = failure.message
                        )
                    }
                    coordinator.postMessage(failure.message)
                }
        }
    }

    fun dismissRaDialog() {
        _uiState.update {
            it.copy(
                showRaDialog = false,
                raLoginBusy = false,
                raLoginError = null,
                raLoginFailedSlots = emptySet(),
                raLoginFocusSlot = null
            )
        }
    }

    fun pickPrimaryRomFolder() {
        _effects.tryEmit(
            SettingsUiEffect.LaunchSafFolderPicker(
                initialUri = StorageUriUtils.buildInitialDocumentUriForVolume("primary")
            )
        )
    }

    fun pickSecondaryRomFolder() {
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

    fun openRommDialogFromOnboarding() {
        _uiState.update {
            it.copy(
                showRommDialog = true,
                rommLoginBusy = false,
                rommLoginError = null,
                rommLoginFailedSlots = emptySet(),
                rommLoginFocusSlot = null
            )
        }
        haptics.confirm()
    }

    fun openRaDialogFromOnboarding() {
        _uiState.update {
            it.copy(
                showRaDialog = true,
                raLoginBusy = false,
                raLoginError = null,
                raLoginFailedSlots = emptySet(),
                raLoginFocusSlot = null
            )
        }
        haptics.confirm()
    }

    fun dismissOnboardingAuthModal(): Boolean {
        val state = _uiState.value
        return when {
            state.showRommDialog -> {
                dismissRommDialog()
                haptics.back()
                true
            }
            state.showRaDialog -> {
                dismissRaDialog()
                haptics.back()
                true
            }
            else -> false
        }
    }

    fun dispatchOnboardingSubPageCommand(command: ControllerCommand): Boolean {
        val state = _uiState.value
        if (!state.showRommDialog && !state.showRaDialog) return false
        if (state.showRommDialog && command == ControllerCommand.ACTION_X && state.storageState.hasRemovableSdCard) {
            toggleRomDownloadTarget()
            return true
        }
        val mapped = when (command) {
            ControllerCommand.RIGHT_STICK_UP -> ControllerCommand.MOVE_UP
            ControllerCommand.RIGHT_STICK_DOWN -> ControllerCommand.MOVE_DOWN
            ControllerCommand.RIGHT_STICK_LEFT -> ControllerCommand.MOVE_LEFT
            ControllerCommand.RIGHT_STICK_RIGHT -> ControllerCommand.MOVE_RIGHT
            else -> command
        }
        _subPageCommands.tryEmit(mapped)
        return true
    }

    fun stepBackgroundStyle(forward: Boolean) {
        cycleAnimatedBackground(forward)
    }

    fun stepUiSoundPack(forward: Boolean) {
        cycleUiSoundPack(forward)
    }

    fun setPrefer3dBoxArt(prefer: Boolean) {
        viewModelScope.launch { preferencesDataSource.setPrefer3dBoxArt(prefer) }
        haptics.tick()
    }

    fun setScrapeVideoPreviews(enabled: Boolean) {
        val nextCfg = _uiState.value.preferences.launchBoxScraperConfig.copy(videoPreview = enabled)
        viewModelScope.launch { preferencesDataSource.setLaunchBoxScraperConfig(nextCfg) }
        haptics.tick()
    }

    fun handleOnboardingStepDelta(
        step: com.kvn92.arcds.data.model.OnboardingStep,
        rowIndex: Int,
        forward: Boolean
    ) {
        val state = _uiState.value
        when (step) {
            com.kvn92.arcds.data.model.OnboardingStep.DISPLAY_TOPOLOGY -> {
                val hasSecondary = state.displayState.hasSecondaryDisplay ||
                    state.displayState.activeMode == ActiveScreenMode.REAL_DUAL_DISPLAY
                if (hasSecondary && rowIndex == com.kvn92.arcds.data.model.ConsoleOnboardingNavigator.DISPLAY_SWAP_INDEX) {
                    toggleSwapDisplays()
                }
            }
            com.kvn92.arcds.data.model.OnboardingStep.APPEARANCE_AMBIENCE -> when (rowIndex) {
                com.kvn92.arcds.data.model.ConsoleOnboardingNavigator.APPEARANCE_THEME_INDEX ->
                    cycleThemePack(forward)
                com.kvn92.arcds.data.model.ConsoleOnboardingNavigator.APPEARANCE_BACKGROUND_INDEX ->
                    stepBackgroundStyle(forward)
                com.kvn92.arcds.data.model.ConsoleOnboardingNavigator.APPEARANCE_MOTION_INDEX ->
                    cycleBackgroundMotion(forward)
                com.kvn92.arcds.data.model.ConsoleOnboardingNavigator.APPEARANCE_SOUND_PACK_INDEX ->
                    stepUiSoundPack(forward)
                else -> Unit
            }
            com.kvn92.arcds.data.model.OnboardingStep.ARTWORK_MEDIA_SCRAPER -> when (rowIndex) {
                com.kvn92.arcds.data.model.ConsoleOnboardingNavigator.MEDIA_CONSOLE_VIEW_INDEX ->
                    cycleConsoleViewMode(forward)
                com.kvn92.arcds.data.model.ConsoleOnboardingNavigator.MEDIA_GAME_VIEW_INDEX ->
                    cycleGamesViewMode(forward)
                com.kvn92.arcds.data.model.ConsoleOnboardingNavigator.MEDIA_BOX_ART_INDEX ->
                    togglePrefer3dBoxArt()
                com.kvn92.arcds.data.model.ConsoleOnboardingNavigator.MEDIA_VIDEO_PREVIEW_INDEX ->
                    setScrapeVideoPreviews(!state.preferences.launchBoxScraperConfig.videoPreview)
                else -> Unit
            }
            else -> Unit
        }
    }

    fun handleOnboardingRowConfirm(
        step: com.kvn92.arcds.data.model.OnboardingStep,
        rowIndex: Int
    ) {
        val state = _uiState.value
        when (step) {
            com.kvn92.arcds.data.model.OnboardingStep.WELCOME_CONTROLS -> {
                val preset = ControllerLayoutPreset.entries.getOrNull(rowIndex) ?: return
                setControllerLayout(preset)
            }
            com.kvn92.arcds.data.model.OnboardingStep.DISPLAY_TOPOLOGY -> {
                val hasSecondary = state.displayState.hasSecondaryDisplay ||
                    state.displayState.activeMode == ActiveScreenMode.REAL_DUAL_DISPLAY
                when (rowIndex) {
                    com.kvn92.arcds.data.model.ConsoleOnboardingNavigator.DISPLAY_DUAL_INDEX ->
                        setScreenMode(ScreenModePreference.REAL_DUAL_DISPLAY)
                    com.kvn92.arcds.data.model.ConsoleOnboardingNavigator.DISPLAY_SINGLE_INDEX ->
                        setScreenMode(ScreenModePreference.SINGLE_LANDSCAPE)
                    com.kvn92.arcds.data.model.ConsoleOnboardingNavigator.DISPLAY_AUTO_INDEX ->
                        setScreenMode(ScreenModePreference.AUTO)
                    com.kvn92.arcds.data.model.ConsoleOnboardingNavigator.DISPLAY_SWAP_INDEX ->
                        if (hasSecondary) toggleSwapDisplays()
                }
            }
            com.kvn92.arcds.data.model.OnboardingStep.APPEARANCE_AMBIENCE ->
                handleOnboardingStepDelta(step, rowIndex, forward = true)
            com.kvn92.arcds.data.model.OnboardingStep.ARTWORK_MEDIA_SCRAPER ->
                handleOnboardingStepDelta(step, rowIndex, forward = true)
            else -> Unit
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
                        metacriticScore = merged.metacriticScore,
                        box3dArtUrl = merged.box3dArtUrl,
                        spineArtUrl = merged.spineArtUrl,
                        boxBackArtUrl = merged.boxBackArtUrl,
                        boxFullArtUrl = merged.boxFullArtUrl,
                        cartDiscArtUrl = merged.cartDiscArtUrl,
                        titleScreenUrl = merged.titleScreenUrl,
                        bannerArtUrl = merged.bannerArtUrl,
                        launchboxDbId = merged.launchboxDbId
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

    fun cycleThemePack(forward: Boolean = true) {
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

    fun setBackgroundMotionMode(mode: BackgroundMotionMode) {
        viewModelScope.launch { preferencesDataSource.setBackgroundMotionMode(mode) }
        haptics.tick()
        coordinator.postMessage("Background motion: ${mode.displayName}.")
    }

    fun cycleBackgroundMotion(forward: Boolean = true) {
        val values = BackgroundMotionMode.entries
        val idx = values.indexOf(_uiState.value.preferences.backgroundMotionMode).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % values.size else (idx - 1 + values.size) % values.size
        setBackgroundMotionMode(values[next])
    }

    fun setRefreshRateLockMode(mode: RefreshRateLockMode) {
        viewModelScope.launch { preferencesDataSource.setRefreshRateLockMode(mode) }
        haptics.tick()
        coordinator.postMessage("Screen Refresh Rate: ${mode.displayName}.")
    }

    private fun cycleRefreshRateLockMode(forward: Boolean) {
        val values = RefreshRateLockMode.entries
        val idx = values.indexOf(_uiState.value.preferences.refreshRateLockMode).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % values.size else (idx - 1 + values.size) % values.size
        setRefreshRateLockMode(values[next])
    }

    fun setPerformanceMode(mode: OptimizationProfileMode) {
        viewModelScope.launch { preferencesDataSource.setPerformanceMode(mode) }
        haptics.tick()
        coordinator.postMessage("Performance Mode: ${mode.displayName}.")
    }

    fun setOptimizationProfileMode(mode: OptimizationProfileMode) {
        setPerformanceMode(mode)
    }

    private fun cyclePerformanceMode(forward: Boolean) {
        val modes = OptimizationProfileMode.SETTINGS_MODES
        val prefs = _uiState.value.preferences
        val current = when {
            prefs.batterySaverMode && prefs.optimizationProfileMode != OptimizationProfileMode.BATTERY_SAVER ->
                OptimizationProfileMode.BATTERY_SAVER
            prefs.optimizationProfileMode in modes -> prefs.optimizationProfileMode
            else -> OptimizationProfileMode.HIGH_END
        }
        val idx = modes.indexOf(current).coerceAtLeast(0)
        val next = if (forward) modes[(idx + 1) % modes.size] else modes[(idx - 1 + modes.size) % modes.size]
        setPerformanceMode(next)
    }

    fun toggleAutoCloseBackgroundEmulators() {
        val next = !_uiState.value.preferences.seamlessAutoCloseEmulatorsOnSwitch
        viewModelScope.launch { preferencesDataSource.setAutoCloseBackgroundEmulators(next) }
        haptics.confirm()
        coordinator.postMessage(
            if (next) "Auto-Close Background Emulators ON (Screen 2 stays protected)."
            else "Auto-Close Background Emulators OFF."
        )
    }

    fun toggleSeamlessAutoCloseOnSwitch() {
        toggleAutoCloseBackgroundEmulators()
    }

    fun setConsoleLogoVariant(variant: ConsoleLogoVariant) {
        viewModelScope.launch { preferencesDataSource.setConsoleLogoVariant(variant) }
        haptics.tick()
        coordinator.postMessage("Console logos: ${variant.displayName}.")
    }

    fun cycleConsoleLogoVariant(forward: Boolean = true) {
        val entries = ConsoleLogoVariant.entries
        val curIdx = entries.indexOf(_uiState.value.preferences.consoleLogoVariant).coerceAtLeast(0)
        val delta = if (forward) 1 else -1
        val next = entries[(curIdx + delta + entries.size) % entries.size]
        setConsoleLogoVariant(next)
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
        haptics.confirm()
        viewModelScope.launch {
            if (next) preferencesDataSource.setDeveloperModeUnlocked(true)
            preferencesDataSource.setDeveloperSpikeProfilerEnabled(next)
        }
        coordinator.postMessage(if (next) "Spike & Leak Profiler ON (auto-pauses in games)." else "Spike & Leak Profiler OFF.")
    }

    fun toggleDevShowAllConsoles() {
        val prefs = _uiState.value.preferences
        val next = !prefs.effectiveDevShowAllConsoles
        haptics.confirm()
        viewModelScope.launch {
            if (next) preferencesDataSource.setDeveloperModeUnlocked(true)
            preferencesDataSource.setDevShowAllConsoles(next)
        }
        coordinator.postMessage(
            if (next) {
                "Showing all 55 catalog consoles for testing."
            } else {
                "Showing only consoles with games."
            }
        )
    }

    fun toggleDeveloperTraceInput() {
        val next = !_uiState.value.preferences.developerTraceInputEnabled
        haptics.confirm()
        viewModelScope.launch {
            if (next) preferencesDataSource.setDeveloperModeUnlocked(true)
            preferencesDataSource.setDeveloperTraceInputEnabled(next)
        }
        coordinator.postMessage(if (next) "Gamepad & Focus Trace ON." else "Gamepad & Focus Trace OFF.")
    }

    fun toggleDeveloperTraceLaunch() {
        val next = !_uiState.value.preferences.developerTraceLaunchEnabled
        haptics.confirm()
        viewModelScope.launch {
            if (next) preferencesDataSource.setDeveloperModeUnlocked(true)
            preferencesDataSource.setDeveloperTraceLaunchEnabled(next)
        }
        coordinator.postMessage(if (next) "Launch Intent Inspector ON." else "Launch Intent Inspector OFF.")
    }

    fun toggleDeveloperTraceNetworkMedia() {
        val next = !_uiState.value.preferences.developerTraceNetworkMediaEnabled
        haptics.confirm()
        viewModelScope.launch {
            if (next) preferencesDataSource.setDeveloperModeUnlocked(true)
            preferencesDataSource.setDeveloperTraceNetworkMediaEnabled(next)
        }
        coordinator.postMessage(if (next) "RomM, Scraper & Artwork Timing ON." else "RomM, Scraper & Artwork Timing OFF.")
    }

    fun toggleDeveloperTraceDualScreen() {
        val next = !_uiState.value.preferences.developerTraceDualScreenEnabled
        haptics.confirm()
        viewModelScope.launch {
            if (next) preferencesDataSource.setDeveloperModeUnlocked(true)
            preferencesDataSource.setDeveloperTraceDualScreenEnabled(next)
        }
        coordinator.postMessage(if (next) "Dual-Screen & Companion Logger ON." else "Dual-Screen & Companion Logger OFF.")
    }

    fun toggleDeveloperTraceVideo() {
        val next = !_uiState.value.preferences.developerTraceVideoEnabled
        haptics.confirm()
        viewModelScope.launch {
            if (next) preferencesDataSource.setDeveloperModeUnlocked(true)
            preferencesDataSource.setDeveloperTraceVideoEnabled(next)
        }
        coordinator.postMessage(if (next) "Video Preview Playback Tracer ON." else "Video Preview Playback Tracer OFF.")
    }

    fun toggleDeveloperOverlayHud() {
        val next = !_uiState.value.preferences.developerOverlayHudEnabled
        haptics.confirm()
        viewModelScope.launch {
            if (next) preferencesDataSource.setDeveloperModeUnlocked(true)
            preferencesDataSource.setDeveloperOverlayHudEnabled(next)
        }
        coordinator.postMessage(if (next) "Live Telemetry HUD Pill ON." else "Live Telemetry HUD Pill OFF.")
    }

    fun toggleDeveloperOverlayInputFocus() {
        val next = !_uiState.value.preferences.developerOverlayInputFocusEnabled
        haptics.confirm()
        viewModelScope.launch {
            if (next) preferencesDataSource.setDeveloperModeUnlocked(true)
            preferencesDataSource.setDeveloperOverlayInputFocusEnabled(next)
        }
        coordinator.postMessage(if (next) "Input & Focus Overlay ON." else "Input & Focus Overlay OFF.")
    }

    fun toggleDeveloperOverlayArtworkInfo() {
        val next = !_uiState.value.preferences.developerOverlayArtworkInfoEnabled
        haptics.confirm()
        viewModelScope.launch {
            if (next) preferencesDataSource.setDeveloperModeUnlocked(true)
            preferencesDataSource.setDeveloperOverlayArtworkInfoEnabled(next)
        }
        coordinator.postMessage(if (next) "Artwork Cache & Size Tags ON." else "Artwork Cache & Size Tags OFF.")
    }

    fun toggleDeveloperOverlayDisplayFocus() {
        val next = !_uiState.value.preferences.developerOverlayDisplayFocusEnabled
        haptics.confirm()
        viewModelScope.launch {
            if (next) preferencesDataSource.setDeveloperModeUnlocked(true)
            preferencesDataSource.setDeveloperOverlayDisplayFocusEnabled(next)
        }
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

    fun startFullAppStressTest(
        target: com.kvn92.arcds.data.model.StressTestTarget = _uiState.value.selectedStressTestTarget
    ) {
        haptics.confirm()
        coordinator.postMessage("Starting ${target.displayLabel} (Hold B to abort)...")
        onStartFullAppStressTest(target)
    }

    fun openDeveloperDiagnosticsModal() {
        viewModelScope.launch {
            preferencesDataSource.setDeveloperModeUnlocked(true)
        }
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
        val prefs = _uiState.value.preferences
        val effectiveCurrent = if (prefs.uiSfxEnabled) prefs.uiSoundPack else UiSoundPack.MUTED
        val idx = values.indexOf(effectiveCurrent).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % values.size else (idx - 1 + values.size) % values.size
        setUiSoundPack(values[next])
    }

    fun setUiSfxVolume(volume: Float) {
        val clamped = ((volume.coerceIn(0f, 1f) * 20f).roundToInt() / 20f)
        viewModelScope.launch { preferencesDataSource.setUiSfxVolume(clamped) }
        haptics.tick()
    }

    fun setMenuMusicVolumePercent(percent: Int) {
        val stepped = ((percent.coerceIn(0, 100) + 5) / 10) * 10
        viewModelScope.launch {
            preferencesDataSource.setMenuMusicVolumePercent(stepped)
        }
        haptics.tick()
    }

    private fun stepMenuMusicVolume(forward: Boolean) {
        val current = _uiState.value.preferences.effectiveMenuMusicPercent
        val next = (current + if (forward) 10 else -10).coerceIn(0, 100)
        if (next == current) {
            haptics.boundaryThud()
        } else {
            setMenuMusicVolumePercent(next)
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
            val installed = withContext(Dispatchers.IO) {
                systemBridge.loadInstalledApps()
            }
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

    private fun canRowStepHorizontally(row: SettingsRow, state: SettingsUiState): Boolean =
        (state.rowPresentations[row] ?: SettingsPresentationBuilder.buildRow(row, state)).canStepHorizontally

    private fun publishCurrentFocus() {
        val state = _uiState.value
        coordinator.publishFocusedPreview(SettingsPresentationBuilder.buildFocusedItemPreview(state))
    }

    fun openBluetoothSettingsOrRequestPermission() {
        if (!systemBridge.systemStatus.value.hasBluetoothPermission) {
            coordinator.requestPermissionAction(LauncherPermissionId.BLUETOOTH_CONNECT)
        } else {
            systemBridge.openBluetoothSettings()
        }
    }

    private fun syncLaunchBoxCatalogNow() {
        viewModelScope.launch(Dispatchers.IO) {
            val activeConsoleIds = runCatching {
                gameDao.getLocalCatalogSlimOnce().map { it.consoleId }.toSet()
            }.getOrDefault(emptySet())
            val targets = if (activeConsoleIds.isNotEmpty()) {
                activeConsoleIds
            } else {
                setOf("nes", "snes", "n64", "gc", "wii", "gba", "nds", "3ds", "switch", "ps1", "ps2", "psp", "genesis", "dc", "xbox")
            }
            val result = artworkScraper.syncLaunchBoxCatalog(
                targetConsoleIds = targets,
                reportToQueueState = true
            )
            result.onSuccess { summary ->
                coordinator.postMessage("LaunchBox synced: ${summary.gamesIndexed} games indexed.")
            }.onFailure { err ->
                coordinator.postMessage(err.message ?: "LaunchBox sync failed.")
            }
        }
    }

    private data class CombinedSettingsData(
        val prefs: LauncherPreferences,
        val display: DisplayEnvironmentState,
        val status: SystemStatusSnapshot,
        val updateState: UpdateFlowState
    )
}
