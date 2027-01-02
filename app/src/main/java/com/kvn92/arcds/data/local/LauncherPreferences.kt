package com.kvn92.arcds.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kvn92.arcds.core.input.InputModePreference
import com.kvn92.arcds.core.json.SimpleJson
import com.kvn92.arcds.core.system.EmulatorOptimizationMode
import com.kvn92.arcds.core.system.OptimizationProfileMode
import com.kvn92.arcds.core.system.RefreshRateLockMode
import com.kvn92.arcds.core.system.WallpaperPerformanceMode
import com.kvn92.arcds.data.model.AnimatedBackgroundStyle
import com.kvn92.arcds.data.model.AppLaunchScreen
import com.kvn92.arcds.data.model.BackgroundMotionMode
import com.kvn92.arcds.data.model.ButtonGlyphStyle
import com.kvn92.arcds.data.model.CarouselCustomizationConfig
import com.kvn92.arcds.data.model.CompanionGameDimMode
import com.kvn92.arcds.data.model.ConsoleLogoVariant
import com.kvn92.arcds.data.model.ConsoleSortOrder
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.ControllerLayoutPreset
import com.kvn92.arcds.data.model.FloatingPromptMode
import com.kvn92.arcds.data.model.LayoutDensityPreset
import com.kvn92.arcds.data.model.LibraryDisplayDensity
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.data.model.LibraryScreenScope
import com.kvn92.arcds.data.model.LibraryViewMode
import com.kvn92.arcds.data.model.RomDownloadTarget
import com.kvn92.arcds.data.model.RommAuthMode
import com.kvn92.arcds.data.model.ScreenModePreference
import com.kvn92.arcds.data.model.ShortcutSlotAction
import com.kvn92.arcds.data.model.UiSoundPack
import com.kvn92.arcds.data.model.UnifiedLibraryLookBundle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.File
import java.io.IOException

const val ARCDS_PREFS_STORE_NAME = "arcds_settings"
const val LEGACY_PREFS_STORE_NAME = "launcher_settings"

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = ARCDS_PREFS_STORE_NAME
)

/**
 * Immutable snapshot of launcher preferences persisted in DataStore.
 */
data class LauncherPreferences(
    val screenModePreference: ScreenModePreference = ScreenModePreference.AUTO,
    val swapDisplays: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val hapticsIntensity: Float = 0.70f,
    val romRootFolderUri: String? = null,
    val secondaryRomFolderUri: String? = null,
    val romDownloadTarget: RomDownloadTarget = RomDownloadTarget.INTERNAL,
    val artworkFolderUri: String? = null,
    val overlayPromptDismissed: Boolean = false,
    val lastSeenVersionCode: Int = 0,
    val lastSeenChangelogVersion: String = "",
    val autoCheckUpdatesEnabled: Boolean = true,
    val includePrereleases: Boolean = true,
    val steamGridDbApiKey: String = "",
    val screenScraperUsername: String = "",
    val screenScraperPassword: String = "",
    val screenScraperDevId: String = "",
    val screenScraperDevPassword: String = "",
    val launchBoxScraperConfig: com.kvn92.arcds.data.model.LaunchBoxScraperConfig = com.kvn92.arcds.data.model.LaunchBoxScraperConfig(),
    val launchBoxLastSyncEpochMs: Long = 0L,
    val launchBoxIndexedGamesCount: Int = 0,
    val lastRomScanEpochMs: Long = 0L,
    val lastUpdateCheckEpochMs: Long = 0L,
    val rommBaseUrl: String = "",
    val rommUsername: String = "",
    val rommPassword: String = "",
    val rommApiToken: String = "",
    val rommAuthMode: RommAuthMode = RommAuthMode.ACCOUNT,
    val lastRommSyncEpochMs: Long = 0L,
    val raUsername: String = "",
    val raApiKey: String = "",
    val lastRaSyncEpochMs: Long = 0L,
    val themePack: ConsoleThemePack = ConsoleThemePack.DARK,
    val animatedBackground: AnimatedBackgroundStyle = AnimatedBackgroundStyle.DUAL_SPOTLIGHTS,
    val backgroundMotionMode: BackgroundMotionMode = BackgroundMotionMode.ANIMATED,
    val consoleLogoVariant: ConsoleLogoVariant = ConsoleLogoVariant.AUTO,
    val singleScreenCarouselConfig: CarouselCustomizationConfig = CarouselCustomizationConfig.Default,
    val dualScreenCarouselConfig: CarouselCustomizationConfig = CarouselCustomizationConfig.Default,
    val customCarouselSlot1: CarouselCustomizationConfig? = null,
    val customCarouselSlot2: CarouselCustomizationConfig? = null,
    val customCarouselSlot3: CarouselCustomizationConfig? = null,
    val singleScreenConsoleConfig: LibraryScreenCustomizationConfig = LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen,
    val dualScreenConsoleConfig: LibraryScreenCustomizationConfig = LibraryScreenCustomizationConfig.DefaultConsoleDualScreen,
    val singleScreenGamesConfig: LibraryScreenCustomizationConfig = LibraryScreenCustomizationConfig.DefaultGamesSingleScreen,
    val dualScreenGamesConfig: LibraryScreenCustomizationConfig = LibraryScreenCustomizationConfig.DefaultGamesDualScreen,
    val gamesPerConsoleOverrides: Map<String, LibraryScreenCustomizationConfig> = emptyMap(),
    val customConsoleSlot1: LibraryScreenCustomizationConfig? = null,
    val customConsoleSlot2: LibraryScreenCustomizationConfig? = null,
    val customConsoleSlot3: LibraryScreenCustomizationConfig? = null,
    val customGamesSlot1: LibraryScreenCustomizationConfig? = null,
    val customGamesSlot2: LibraryScreenCustomizationConfig? = null,
    val customGamesSlot3: LibraryScreenCustomizationConfig? = null,
    val consoleViewMode: LibraryViewMode = LibraryViewMode.CAROUSEL,
    val consoleGridDensity: LibraryDisplayDensity = LibraryDisplayDensity.MEDIUM,
    val consoleListDensity: LibraryDisplayDensity = LibraryDisplayDensity.MEDIUM,
    val consoleSortOrder: ConsoleSortOrder = ConsoleSortOrder.ALPHABETICAL,
    val prefer3dBoxArt: Boolean = true,
    val gamesViewMode: LibraryViewMode = LibraryViewMode.LIST,
    val gamesGridDensity: LibraryDisplayDensity = LibraryDisplayDensity.MEDIUM,
    val gamesListDensity: LibraryDisplayDensity = LibraryDisplayDensity.MEDIUM,
    val gamesBookshelfDensity: LibraryDisplayDensity = LibraryDisplayDensity.MEDIUM,
    val uiSoundPack: UiSoundPack = UiSoundPack.OBSIDIAN_TACTILE,
    val uiSfxEnabled: Boolean = true,
    val uiSfxVolume: Float = 0.80f,
    val ambientBgmEnabled: Boolean = false,
    val ambientBgmVolume: Float = 0.35f,
    val ambientBgmFolderUri: String? = null,
    val layoutDensity: LayoutDensityPreset = LayoutDensityPreset.BALANCED,
    val customWallpaperUri: String? = null,
    val saveFolderEntriesJson: String = "[]",
    val bundleSavesWithBackup: Boolean = true,
    val immersiveModeEnabled: Boolean = true,
    val defaultAppLaunchScreen: AppLaunchScreen = AppLaunchScreen.TOP_PRIMARY,
    val defaultEmulatorLaunchScreen: AppLaunchScreen = AppLaunchScreen.TOP_PRIMARY,
    val companionGameDimMode: CompanionGameDimMode = CompanionGameDimMode.COMPANION_VIEW,
    val buttonGlyphStyle: ButtonGlyphStyle = ButtonGlyphStyle.AYN,
    val inputModePreference: InputModePreference = InputModePreference.AUTO,
    val swapFaceButtons: Boolean = false,
    val reduceMotion: Boolean = false,
    val batterySaverMode: Boolean = false,
    val keyboardDualThumbMode: Boolean = false,
    val keyboardClipboardJson: String = "",
    val showFloatingPrompts: Boolean = true,
    val floatingPromptMode: FloatingPromptMode = if (showFloatingPrompts) FloatingPromptMode.AUTO_HIDE else FloatingPromptMode.OFF,
    val onboardingCompleted: Boolean = false,
    val permissionsSetupCompleted: Boolean = false,
    val bluetoothPermissionAsked: Boolean = false,
    val notificationsPermissionAsked: Boolean = false,
    val emulatorOptimizationMode: EmulatorOptimizationMode = EmulatorOptimizationMode.RETRO_ACHIEVEMENTS,
    val obtainiumPackSnapshotJson: String = "",
    val obtainiumPackReleaseTag: String = "",
    val obtainiumPackLastSyncedMs: Long = 0L,
    val pinnedRaAchievementsJson: String = "{}",
    val skippedNonRaWarningGameIdsJson: String = "[]",
    val companionSpoilerGuardEnabled: Boolean = false,
    val showLibraryAllFolder: Boolean = true,
    val showLibraryRecentFolder: Boolean = true,
    val showLibraryFavouritesFolder: Boolean = true,
    val shizukuEnabled: Boolean = true,
    val shizukuCloseOnGameSwitch: Boolean = true,
    val shizukuCloseOnLauncherReturn: Boolean = true,
    val shizukuLiveProcessCheck: Boolean = true,
    val shizukuHeavy3dRamClear: Boolean = true,
    val shizukuDualScreenForceLaunch: Boolean = true,
    val shizukuGameModePerformance: Boolean = true,
    val shizukuSilentSelfUpdate: Boolean = true,
    val shizukuDirectWifiToggle: Boolean = true,
    val shizukuExcludedPackagesJson: String = "[]",
    val shizukuWasEverAuthorized: Boolean = false,
    val developerSpikeProfilerEnabled: Boolean = false,
    val developerTraceInputEnabled: Boolean = false,
    val developerTraceLaunchEnabled: Boolean = false,
    val developerTraceNetworkMediaEnabled: Boolean = false,
    val developerTraceDualScreenEnabled: Boolean = false,
    val developerTraceVideoEnabled: Boolean = false,
    val developerOverlayHudEnabled: Boolean = false,
    val developerOverlayInputFocusEnabled: Boolean = false,
    val developerOverlayArtworkInfoEnabled: Boolean = false,
    val developerOverlayDisplayFocusEnabled: Boolean = false,
    val shortcutL3Action: ShortcutSlotAction = ShortcutSlotAction.SMART_CONTEXT,
    val shortcutR3Action: ShortcutSlotAction = ShortcutSlotAction.BATCH_MULTI_SELECT,
    val optimizationProfileMode: OptimizationProfileMode = OptimizationProfileMode.AUTO,
    val wallpaperPerformanceMode: WallpaperPerformanceMode = WallpaperPerformanceMode.AUTO,
    val refreshRateLockMode: RefreshRateLockMode = RefreshRateLockMode.AUTO_60_PLUS,
    val seamlessAutoCloseEmulatorsOnSwitch: Boolean = false,
    val lastAppliedOptimizationPatchVersion: Int = 0,
    val developerModeUnlocked: Boolean = false,
    val devShowAllConsoles: Boolean = false
) {
    val effectiveDevShowAllConsoles: Boolean
        get() = developerModeUnlocked && devShowAllConsoles

    val controllerLayout: ControllerLayoutPreset
        get() = ControllerLayoutPreset.resolve(buttonGlyphStyle, swapFaceButtons)

    val effectiveBatterySaverMode: Boolean
        get() = batterySaverMode || optimizationProfileMode == OptimizationProfileMode.BATTERY_SAVER

    val effectiveMenuMusicPercent: Int
        get() = if (!ambientBgmEnabled) {
            0
        } else {
            (((ambientBgmVolume * 100f).toInt() + 5) / 10 * 10).coerceIn(10, 100)
        }

    val activeDeveloperTracersCount: Int
        get() = listOf(
            developerTraceInputEnabled,
            developerTraceLaunchEnabled,
            developerTraceNetworkMediaEnabled,
            developerTraceDualScreenEnabled,
            developerTraceVideoEnabled
        ).count { it }

    val activeDeveloperOverlaysCount: Int
        get() = listOf(
            developerOverlayHudEnabled,
            developerOverlayInputFocusEnabled,
            developerOverlayArtworkInfoEnabled,
            developerOverlayDisplayFocusEnabled
        ).count { it }

    val hasActiveDeveloperDiagnostic: Boolean
        get() = developerSpikeProfilerEnabled ||
            activeDeveloperTracersCount > 0 ||
            activeDeveloperOverlaysCount > 0 ||
            screenModePreference == ScreenModePreference.SIMULATED_DUAL_PORTRAIT

    val isDeveloperTabVisible: Boolean
        get() = developerModeUnlocked || hasActiveDeveloperDiagnostic
    @Suppress("UNCHECKED_CAST")
    fun pinnedAchievementsByGame(): Map<String, Set<String>> {
        if (pinnedRaAchievementsJson.isBlank() || pinnedRaAchievementsJson == "{}") return emptyMap()
        val parsed = runCatching { SimpleJson.parse(pinnedRaAchievementsJson) as? Map<String, Any?> }.getOrNull()
            ?: return emptyMap()
        return parsed.mapValues { (_, v) ->
            (v as? List<*>)?.mapNotNull { it?.toString()?.takeIf(String::isNotBlank) }?.toSet().orEmpty()
        }.filterValues { it.isNotEmpty() }
    }

    fun skippedNonRaWarningGameIds(): Set<String> {
        if (skippedNonRaWarningGameIdsJson.isBlank() || skippedNonRaWarningGameIdsJson == "[]") return emptySet()
        val parsed = runCatching { SimpleJson.parse(skippedNonRaWarningGameIdsJson) as? List<*> }.getOrNull()
            ?: return emptySet()
        return parsed.mapNotNull { it?.toString()?.takeIf(String::isNotBlank) }.toSet()
    }

    fun shizukuExcludedPackages(): Set<String> {
        if (shizukuExcludedPackagesJson.isBlank() || shizukuExcludedPackagesJson == "[]") return emptySet()
        val parsed = runCatching { SimpleJson.parse(shizukuExcludedPackagesJson) as? List<*> }.getOrNull()
            ?: return emptySet()
        return parsed.mapNotNull { it?.toString()?.trim()?.lowercase()?.takeIf(String::isNotBlank) }.toSet()
    }

    fun customCarouselSlots(): List<CarouselCustomizationConfig?> = listOf(
        customCarouselSlot1,
        customCarouselSlot2,
        customCarouselSlot3
    )

    fun customConsoleSlots(): List<LibraryScreenCustomizationConfig?> = listOf(
        customConsoleSlot1,
        customConsoleSlot2,
        customConsoleSlot3
    )

    fun customGamesSlots(): List<LibraryScreenCustomizationConfig?> = listOf(
        customGamesSlot1,
        customGamesSlot2,
        customGamesSlot3
    )

    fun resolveConsoleScreenConfig(isSingleScreen: Boolean): LibraryScreenCustomizationConfig =
        (if (isSingleScreen) singleScreenConsoleConfig else dualScreenConsoleConfig).sanitized()

    fun resolveGamesScreenConfig(
        isSingleScreen: Boolean,
        consoleId: String? = null
    ): LibraryScreenCustomizationConfig {
        val base = if (isSingleScreen) singleScreenGamesConfig else dualScreenGamesConfig
        val cleanKey = consoleId?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val profileScopedKey = if (cleanKey != null) "${if (isSingleScreen) "single" else "dual"}:$cleanKey" else null
        val override = (profileScopedKey?.let { gamesPerConsoleOverrides[it] }
            ?: cleanKey?.let { gamesPerConsoleOverrides[it] })
        return (override ?: base).sanitized()
    }
}

class LauncherPreferencesDataSource(context: Context) {
    private val appContext = context.applicationContext

    init {
        migrateLegacyPreferencesIfNeeded(appContext)
    }

    private val dataStore = appContext.launcherDataStore

    companion object {
        private val migrationLock = Any()
        @Volatile
        private var lastCheckedTargetPath: String? = null

        fun migrateLegacyPreferencesIfNeeded(context: Context): Boolean {
            val appCtx = context.applicationContext
            val dsDir = File(appCtx.filesDir, "datastore")
            val newFile = File(dsDir, "$ARCDS_PREFS_STORE_NAME.preferences_pb")
            val targetPath = newFile.path
            if (lastCheckedTargetPath == targetPath) return false
            return synchronized(migrationLock) {
                if (lastCheckedTargetPath == targetPath) return@synchronized false
                val legacyFile = File(dsDir, "$LEGACY_PREFS_STORE_NAME.preferences_pb")
                lastCheckedTargetPath = targetPath
                if (newFile.exists() || !legacyFile.exists()) return@synchronized false

                dsDir.mkdirs()
                runCatching {
                    if (legacyFile.renameTo(newFile)) return@runCatching true
                    legacyFile.copyTo(newFile, overwrite = false)
                    legacyFile.delete()
                    true
                }.getOrDefault(false)
            }
        }
    }

    private object Keys {
        val SCREEN_MODE = stringPreferencesKey("screen_mode_preference")
        val SWAP_DISPLAYS = booleanPreferencesKey("swap_displays")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val HAPTICS_INTENSITY = floatPreferencesKey("haptics_intensity")
        val ROM_ROOT_FOLDER_URI = stringPreferencesKey("rom_root_folder_uri")
        val SECONDARY_ROM_FOLDER_URI = stringPreferencesKey("secondary_rom_folder_uri")
        val ROM_DOWNLOAD_TARGET = stringPreferencesKey("rom_download_target")
        val ARTWORK_FOLDER_URI = stringPreferencesKey("artwork_folder_uri")
        val OVERLAY_PROMPT_DISMISSED = booleanPreferencesKey("overlay_prompt_dismissed")
        val LAST_SEEN_VERSION_CODE = intPreferencesKey("last_seen_version_code")
        val LAST_SEEN_CHANGELOG_VERSION = stringPreferencesKey("last_seen_changelog_version")
        val AUTO_CHECK_UPDATES_ENABLED = booleanPreferencesKey("auto_check_updates_enabled")
        val INCLUDE_PRERELEASES = booleanPreferencesKey("include_prereleases")
        val STEAMGRIDDB_API_KEY = stringPreferencesKey("steamgriddb_api_key")
        val SCREENSCRAPER_USERNAME = stringPreferencesKey("screenscraper_username")
        val SCREENSCRAPER_PASSWORD = stringPreferencesKey("screenscraper_password")
        val SCREENSCRAPER_DEV_ID = stringPreferencesKey("screenscraper_dev_id")
        val SCREENSCRAPER_DEV_PASSWORD = stringPreferencesKey("screenscraper_dev_password")
        val LAST_ROM_SCAN_EPOCH_MS = longPreferencesKey("last_rom_scan_epoch_ms")
        val LAST_UPDATE_CHECK_EPOCH_MS = longPreferencesKey("last_update_check_epoch_ms")
        val ROMM_BASE_URL = stringPreferencesKey("romm_base_url")
        val ROMM_USERNAME = stringPreferencesKey("romm_username")
        val ROMM_PASSWORD = stringPreferencesKey("romm_password")
        val ROMM_API_TOKEN = stringPreferencesKey("romm_api_token")
        val ROMM_AUTH_MODE = stringPreferencesKey("romm_auth_mode")
        val LAST_ROMM_SYNC_EPOCH_MS = longPreferencesKey("last_romm_sync_epoch_ms")
        val RA_USERNAME = stringPreferencesKey("ra_username")
        val RA_API_KEY = stringPreferencesKey("ra_api_key")
        val LAST_RA_SYNC_EPOCH_MS = longPreferencesKey("last_ra_sync_epoch_ms")
        val THEME_PACK = stringPreferencesKey("theme_pack")
        val ANIMATED_BACKGROUND = stringPreferencesKey("animated_background")
        val BACKGROUND_MOTION_MODE = stringPreferencesKey("background_motion_mode")
        val CONSOLE_LOGO_VARIANT = stringPreferencesKey("console_logo_variant")
        val SINGLE_SCREEN_CAROUSEL_CONFIG_JSON = stringPreferencesKey("single_screen_carousel_config_json")
        val DUAL_SCREEN_CAROUSEL_CONFIG_JSON = stringPreferencesKey("dual_screen_carousel_config_json")
        val CUSTOM_CAROUSEL_SLOT_1_JSON = stringPreferencesKey("custom_carousel_slot_1_json")
        val CUSTOM_CAROUSEL_SLOT_2_JSON = stringPreferencesKey("custom_carousel_slot_2_json")
        val CUSTOM_CAROUSEL_SLOT_3_JSON = stringPreferencesKey("custom_carousel_slot_3_json")
        val SINGLE_SCREEN_CONSOLE_CONFIG_JSON = stringPreferencesKey("single_screen_console_config_json")
        val DUAL_SCREEN_CONSOLE_CONFIG_JSON = stringPreferencesKey("dual_screen_console_config_json")
        val SINGLE_SCREEN_GAMES_CONFIG_JSON = stringPreferencesKey("single_screen_games_config_json")
        val DUAL_SCREEN_GAMES_CONFIG_JSON = stringPreferencesKey("dual_screen_games_config_json")
        val GAMES_PER_CONSOLE_OVERRIDES_JSON = stringPreferencesKey("games_per_console_overrides_json")
        val CUSTOM_CONSOLE_SLOT_1_JSON = stringPreferencesKey("custom_console_slot_1_json")
        val CUSTOM_CONSOLE_SLOT_2_JSON = stringPreferencesKey("custom_console_slot_2_json")
        val CUSTOM_CONSOLE_SLOT_3_JSON = stringPreferencesKey("custom_console_slot_3_json")
        val CUSTOM_GAMES_SLOT_1_JSON = stringPreferencesKey("custom_games_slot_1_json")
        val CUSTOM_GAMES_SLOT_2_JSON = stringPreferencesKey("custom_games_slot_2_json")
        val CUSTOM_GAMES_SLOT_3_JSON = stringPreferencesKey("custom_games_slot_3_json")
        val CONSOLE_VIEW_MODE = stringPreferencesKey("console_view_mode")
        val CONSOLE_GRID_DENSITY = stringPreferencesKey("console_grid_density")
        val CONSOLE_LIST_DENSITY = stringPreferencesKey("console_list_density")
        val CONSOLE_SORT_ORDER = stringPreferencesKey("console_sort_order")
        val PREFER_3D_BOX_ART = booleanPreferencesKey("prefer_3d_box_art")
        val GAMES_VIEW_MODE = stringPreferencesKey("games_view_mode")
        val GAMES_GRID_DENSITY = stringPreferencesKey("games_grid_density")
        val GAMES_LIST_DENSITY = stringPreferencesKey("games_list_density")
        val GAMES_BOOKSHELF_DENSITY = stringPreferencesKey("games_bookshelf_density")
        val UI_SOUND_PACK = stringPreferencesKey("ui_sound_pack")
        val UI_SFX_ENABLED = booleanPreferencesKey("ui_sfx_enabled")
        val UI_SFX_VOLUME = floatPreferencesKey("ui_sfx_volume")
        val AMBIENT_BGM_ENABLED = booleanPreferencesKey("ambient_bgm_enabled")
        val AMBIENT_BGM_VOLUME = floatPreferencesKey("ambient_bgm_volume")
        val AMBIENT_BGM_FOLDER_URI = stringPreferencesKey("ambient_bgm_folder_uri")
        val LAYOUT_DENSITY = stringPreferencesKey("layout_density")
        val CUSTOM_WALLPAPER_URI = stringPreferencesKey("custom_wallpaper_uri")
        val SAVE_FOLDER_ENTRIES_JSON = stringPreferencesKey("save_folder_entries_json")
        val BUNDLE_SAVES_WITH_BACKUP = booleanPreferencesKey("bundle_saves_with_backup")
        val IMMERSIVE_MODE_ENABLED = booleanPreferencesKey("immersive_mode_enabled")
        val DEFAULT_APP_LAUNCH_SCREEN = stringPreferencesKey("default_app_launch_screen")
        val DEFAULT_EMULATOR_LAUNCH_SCREEN = stringPreferencesKey("default_emulator_launch_screen")
        val COMPANION_GAME_DIM_MODE = stringPreferencesKey("companion_game_dim_mode")
        val BUTTON_GLYPH_STYLE = stringPreferencesKey("button_glyph_style")
        val INPUT_MODE_PREFERENCE = stringPreferencesKey("input_mode_preference")
        val SWAP_FACE_BUTTONS = booleanPreferencesKey("swap_face_buttons")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val BATTERY_SAVER_MODE = booleanPreferencesKey("battery_saver_mode")
        val KEYBOARD_DUAL_THUMB_MODE = booleanPreferencesKey("keyboard_dual_thumb_mode")
        val KEYBOARD_CLIPBOARD_JSON = stringPreferencesKey("keyboard_clipboard_json")
        val SHOW_FLOATING_PROMPTS = booleanPreferencesKey("show_floating_prompts")
        val FLOATING_PROMPT_MODE = stringPreferencesKey("floating_prompt_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val PERMISSIONS_SETUP_COMPLETED = booleanPreferencesKey("permissions_setup_completed")
        val BLUETOOTH_PERMISSION_ASKED = booleanPreferencesKey("bluetooth_permission_asked")
        val NOTIFICATIONS_PERMISSION_ASKED = booleanPreferencesKey("notifications_permission_asked")
        val EMULATOR_OPTIMIZATION_MODE = stringPreferencesKey("emulator_optimization_mode")
        val OBTAINIUM_PACK_SNAPSHOT_JSON = stringPreferencesKey("obtainium_pack_snapshot_json")
        val OBTAINIUM_PACK_RELEASE_TAG = stringPreferencesKey("obtainium_pack_release_tag")
        val OBTAINIUM_PACK_LAST_SYNCED_MS = longPreferencesKey("obtainium_pack_last_synced_ms")
        val PINNED_RA_ACHIEVEMENTS_JSON = stringPreferencesKey("pinned_ra_achievements_json")
        val SKIPPED_NON_RA_WARNING_GAME_IDS_JSON = stringPreferencesKey("skipped_non_ra_warning_game_ids_json")
        val COMPANION_SPOILER_GUARD_ENABLED = booleanPreferencesKey("companion_spoiler_guard_enabled")
        val SHOW_LIBRARY_ALL_FOLDER = booleanPreferencesKey("show_library_all_folder")
        val SHOW_LIBRARY_RECENT_FOLDER = booleanPreferencesKey("show_library_recent_folder")
        val SHOW_LIBRARY_FAVOURITES_FOLDER = booleanPreferencesKey("show_library_favourites_folder")
        val OLED_CONTROLLERS_DEFAULT_MIGRATED = booleanPreferencesKey("oled_controllers_default_migrated")
        val CALM_MIST_DEFAULT_MIGRATED = booleanPreferencesKey("calm_mist_default_migrated")
        val BRIGHT_CONSOLE_WASH_DEFAULT_MIGRATED = booleanPreferencesKey("bright_console_wash_default_migrated")
        val MIGRATED_DUAL_SPOTLIGHTS_DEFAULT_V1 = booleanPreferencesKey("migrated_dual_spotlights_default_v1")
        val MIGRATED_AUTO_LOGO_VARIANT_V1 = booleanPreferencesKey("migrated_auto_logo_variant_v1")
        val SHIZUKU_ENABLED = booleanPreferencesKey("shizuku_enabled")
        val SHIZUKU_CLOSE_ON_GAME_SWITCH = booleanPreferencesKey("shizuku_close_on_game_switch")
        val SHIZUKU_CLOSE_ON_LAUNCHER_RETURN = booleanPreferencesKey("shizuku_close_on_launcher_return")
        val SHIZUKU_LIVE_PROCESS_CHECK = booleanPreferencesKey("shizuku_live_process_check")
        val SHIZUKU_HEAVY_3D_RAM_CLEAR = booleanPreferencesKey("shizuku_heavy_3d_ram_clear")
        val SHIZUKU_DUAL_SCREEN_FORCE_LAUNCH = booleanPreferencesKey("shizuku_dual_screen_force_launch")
        val SHIZUKU_GAME_MODE_PERFORMANCE = booleanPreferencesKey("shizuku_game_mode_performance")
        val SHIZUKU_SILENT_SELF_UPDATE = booleanPreferencesKey("shizuku_silent_self_update")
        val SHIZUKU_DIRECT_WIFI_TOGGLE = booleanPreferencesKey("shizuku_direct_wifi_toggle")
        val SHIZUKU_EXCLUDED_PACKAGES_JSON = stringPreferencesKey("shizuku_excluded_packages_json")
        val SHIZUKU_WAS_EVER_AUTHORIZED = booleanPreferencesKey("shizuku_was_ever_authorized")
        val DEV_SPIKE_PROFILER = booleanPreferencesKey("dev_spike_profiler_enabled")
        val DEV_TRACE_INPUT = booleanPreferencesKey("dev_trace_input_enabled")
        val DEV_TRACE_LAUNCH = booleanPreferencesKey("dev_trace_launch_enabled")
        val DEV_TRACE_NETWORK_MEDIA = booleanPreferencesKey("dev_trace_network_media_enabled")
        val DEV_TRACE_DUAL_SCREEN = booleanPreferencesKey("dev_trace_dual_screen_enabled")
        val DEV_TRACE_VIDEO = booleanPreferencesKey("dev_trace_video_enabled")
        val DEV_OVERLAY_HUD = booleanPreferencesKey("dev_overlay_hud_enabled")
        val DEV_OVERLAY_INPUT_FOCUS = booleanPreferencesKey("dev_overlay_input_focus_enabled")
        val DEV_OVERLAY_ARTWORK_INFO = booleanPreferencesKey("dev_overlay_artwork_info_enabled")
        val DEV_OVERLAY_DISPLAY_FOCUS = booleanPreferencesKey("dev_overlay_display_focus_enabled")
        val SHORTCUT_L3_ACTION = stringPreferencesKey("shortcut_l3_action")
        val SHORTCUT_R3_ACTION = stringPreferencesKey("shortcut_r3_action")
        val OPTIMIZATION_PROFILE_MODE = stringPreferencesKey("optimization_profile_mode")
        val WALLPAPER_PERFORMANCE_MODE = stringPreferencesKey("wallpaper_performance_mode")
        val REFRESH_RATE_LOCK_MODE = stringPreferencesKey("refresh_rate_lock_mode")
        val SEAMLESS_AUTO_CLOSE_EMULATORS = booleanPreferencesKey("seamless_auto_close_emulators")
        val LAST_APPLIED_OPT_PATCH_VERSION = intPreferencesKey("last_applied_opt_patch_version")
        val DEVELOPER_MODE_UNLOCKED = booleanPreferencesKey("developer_mode_unlocked")
        val DEV_SHOW_ALL_CONSOLES = booleanPreferencesKey("dev_show_all_consoles")
        val LAUNCHBOX_SCRAPER_CONFIG_JSON = stringPreferencesKey("launchbox_scraper_config_json")
        val LAUNCHBOX_LAST_SYNC_EPOCH_MS = longPreferencesKey("launchbox_last_sync_epoch_ms")
        val LAUNCHBOX_INDEXED_GAMES_COUNT = intPreferencesKey("launchbox_indexed_games_count")
    }

    val preferencesFlow: Flow<LauncherPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            val modeName = prefs[Keys.SCREEN_MODE]
            val parsedMode = ScreenModePreference.entries.firstOrNull { it.name == modeName }
                ?: ScreenModePreference.AUTO
            val parsedTheme = ConsoleThemePack.fromStored(prefs[Keys.THEME_PACK])
            val rawBg = prefs[Keys.ANIMATED_BACKGROUND]
            val dualSpotlightsMigrated = prefs[Keys.MIGRATED_DUAL_SPOTLIGHTS_DEFAULT_V1] ?: false
            val parsedBg = if (!dualSpotlightsMigrated &&
                (rawBg == null || rawBg.equals(AnimatedBackgroundStyle.OBSIDIAN_MIST.name, ignoreCase = true) || rawBg.equals("THEME_DEFAULT", ignoreCase = true))
            ) {
                AnimatedBackgroundStyle.DUAL_SPOTLIGHTS
            } else {
                AnimatedBackgroundStyle.fromStored(rawBg)
            }
            val parsedMotion = BackgroundMotionMode.fromStored(prefs[Keys.BACKGROUND_MOTION_MODE])
            val autoLogoMigrated = prefs[Keys.MIGRATED_AUTO_LOGO_VARIANT_V1] ?: false
            val logoVariantName = prefs[Keys.CONSOLE_LOGO_VARIANT]
            val parsedLogoVariant = if (!autoLogoMigrated) {
                ConsoleLogoVariant.AUTO
            } else {
                ConsoleLogoVariant.fromStored(logoVariantName)
            }
            val soundName = prefs[Keys.UI_SOUND_PACK]
            val parsedSound = UiSoundPack.entries.firstOrNull { it.name == soundName }
                ?: UiSoundPack.OBSIDIAN_TACTILE
            val glyphName = prefs[Keys.BUTTON_GLYPH_STYLE]
            val parsedGlyph = ButtonGlyphStyle.entries.firstOrNull { it.name == glyphName }
                ?: ButtonGlyphStyle.AYN
            val densityName = prefs[Keys.LAYOUT_DENSITY]
            val parsedDensity = LayoutDensityPreset.entries.firstOrNull { it.name == densityName }
                ?: LayoutDensityPreset.BALANCED
            val downloadTargetName = prefs[Keys.ROM_DOWNLOAD_TARGET]
            val parsedDownloadTarget = RomDownloadTarget.entries.firstOrNull { it.name == downloadTargetName }
                ?: RomDownloadTarget.INTERNAL
            val appScreenName = prefs[Keys.DEFAULT_APP_LAUNCH_SCREEN]
            val parsedAppScreen = AppLaunchScreen.entries.firstOrNull { it.name == appScreenName }
                ?: AppLaunchScreen.TOP_PRIMARY
            val emuScreenName = prefs[Keys.DEFAULT_EMULATOR_LAUNCH_SCREEN]
            val parsedEmuScreen = AppLaunchScreen.entries.firstOrNull { it.name == emuScreenName }
                ?: AppLaunchScreen.TOP_PRIMARY
            val dimModeName = prefs[Keys.COMPANION_GAME_DIM_MODE]
            val parsedDimMode = CompanionGameDimMode.fromStored(dimModeName)
            val parsedPromptMode = FloatingPromptMode.fromStored(
                name = prefs[Keys.FLOATING_PROMPT_MODE],
                legacyEnabled = prefs[Keys.SHOW_FLOATING_PROMPTS]
            )
            val savedRommToken = prefs[Keys.ROMM_API_TOKEN] ?: ""
            val savedRommUsername = prefs[Keys.ROMM_USERNAME] ?: ""
            val savedRommAuthMode = prefs[Keys.ROMM_AUTH_MODE]?.let { raw ->
                RommAuthMode.entries.firstOrNull { it.name == raw }
            } ?: if (savedRommToken.isNotBlank() && savedRommUsername.isBlank()) {
                RommAuthMode.API_TOKEN
            } else {
                RommAuthMode.ACCOUNT
            }

            val legacySingleCarousel = CarouselCustomizationConfig.fromJson(
                prefs[Keys.SINGLE_SCREEN_CAROUSEL_CONFIG_JSON]
            )
            val legacyDualCarousel = CarouselCustomizationConfig.fromJson(
                prefs[Keys.DUAL_SCREEN_CAROUSEL_CONFIG_JSON]
            )
            val parsedSingleConsoleConfig = prefs[Keys.SINGLE_SCREEN_CONSOLE_CONFIG_JSON]
                ?.takeIf { it.isNotBlank() }
                ?.let {
                    LibraryScreenCustomizationConfig.fromJson(
                        it,
                        LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen
                    )
                }
                ?: LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen.copy(
                    carouselConfig = legacySingleCarousel
                ).sanitized()
            val parsedDualConsoleConfig = prefs[Keys.DUAL_SCREEN_CONSOLE_CONFIG_JSON]
                ?.takeIf { it.isNotBlank() }
                ?.let {
                    LibraryScreenCustomizationConfig.fromJson(
                        it,
                        LibraryScreenCustomizationConfig.DefaultConsoleDualScreen
                    )
                }
                ?: LibraryScreenCustomizationConfig.DefaultConsoleDualScreen.copy(
                    carouselConfig = legacyDualCarousel
                ).sanitized()
            val parsedSingleGamesConfig = LibraryScreenCustomizationConfig.fromJson(
                prefs[Keys.SINGLE_SCREEN_GAMES_CONFIG_JSON],
                LibraryScreenCustomizationConfig.DefaultGamesSingleScreen
            )
            val parsedDualGamesConfig = LibraryScreenCustomizationConfig.fromJson(
                prefs[Keys.DUAL_SCREEN_GAMES_CONFIG_JSON],
                LibraryScreenCustomizationConfig.DefaultGamesDualScreen
            )
            val parsedOverrides = LibraryScreenCustomizationConfig.decodeOverrideMap(
                prefs[Keys.GAMES_PER_CONSOLE_OVERRIDES_JSON],
                LibraryScreenCustomizationConfig.DefaultGamesSingleScreen
            )

            LauncherPreferences(
                screenModePreference = parsedMode,
                swapDisplays = prefs[Keys.SWAP_DISPLAYS] ?: false,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                hapticsIntensity = (prefs[Keys.HAPTICS_INTENSITY] ?: 0.70f).coerceIn(0f, 1f),
                romRootFolderUri = prefs[Keys.ROM_ROOT_FOLDER_URI],
                secondaryRomFolderUri = prefs[Keys.SECONDARY_ROM_FOLDER_URI],
                romDownloadTarget = parsedDownloadTarget,
                artworkFolderUri = prefs[Keys.ARTWORK_FOLDER_URI],
                overlayPromptDismissed = prefs[Keys.OVERLAY_PROMPT_DISMISSED] ?: false,
                lastSeenVersionCode = prefs[Keys.LAST_SEEN_VERSION_CODE] ?: 0,
                lastSeenChangelogVersion = prefs[Keys.LAST_SEEN_CHANGELOG_VERSION] ?: "",
                autoCheckUpdatesEnabled = prefs[Keys.AUTO_CHECK_UPDATES_ENABLED] ?: true,
                includePrereleases = prefs[Keys.INCLUDE_PRERELEASES] ?: true,
                steamGridDbApiKey = prefs[Keys.STEAMGRIDDB_API_KEY] ?: "",
                screenScraperUsername = prefs[Keys.SCREENSCRAPER_USERNAME] ?: "",
                screenScraperPassword = prefs[Keys.SCREENSCRAPER_PASSWORD] ?: "",
                screenScraperDevId = prefs[Keys.SCREENSCRAPER_DEV_ID] ?: "",
                screenScraperDevPassword = prefs[Keys.SCREENSCRAPER_DEV_PASSWORD] ?: "",
                launchBoxScraperConfig = com.kvn92.arcds.data.model.LaunchBoxScraperConfig.fromJson(
                    prefs[Keys.LAUNCHBOX_SCRAPER_CONFIG_JSON]
                ),
                launchBoxLastSyncEpochMs = prefs[Keys.LAUNCHBOX_LAST_SYNC_EPOCH_MS] ?: 0L,
                launchBoxIndexedGamesCount = prefs[Keys.LAUNCHBOX_INDEXED_GAMES_COUNT] ?: 0,
                lastRomScanEpochMs = prefs[Keys.LAST_ROM_SCAN_EPOCH_MS] ?: 0L,
                lastUpdateCheckEpochMs = prefs[Keys.LAST_UPDATE_CHECK_EPOCH_MS] ?: 0L,
                rommBaseUrl = prefs[Keys.ROMM_BASE_URL] ?: "",
                rommUsername = savedRommUsername,
                rommPassword = prefs[Keys.ROMM_PASSWORD] ?: "",
                rommApiToken = savedRommToken,
                rommAuthMode = savedRommAuthMode,
                lastRommSyncEpochMs = prefs[Keys.LAST_ROMM_SYNC_EPOCH_MS] ?: 0L,
                raUsername = prefs[Keys.RA_USERNAME] ?: "",
                raApiKey = prefs[Keys.RA_API_KEY] ?: "",
                lastRaSyncEpochMs = prefs[Keys.LAST_RA_SYNC_EPOCH_MS] ?: 0L,
                themePack = parsedTheme,
                animatedBackground = parsedBg,
                backgroundMotionMode = parsedMotion,
                consoleLogoVariant = parsedLogoVariant,
                singleScreenCarouselConfig = parsedSingleConsoleConfig.carouselConfig,
                dualScreenCarouselConfig = parsedDualConsoleConfig.carouselConfig,
                customCarouselSlot1 = prefs[Keys.CUSTOM_CAROUSEL_SLOT_1_JSON]
                    ?.takeIf { it.isNotBlank() }
                    ?.let { CarouselCustomizationConfig.fromJson(it) },
                customCarouselSlot2 = prefs[Keys.CUSTOM_CAROUSEL_SLOT_2_JSON]
                    ?.takeIf { it.isNotBlank() }
                    ?.let { CarouselCustomizationConfig.fromJson(it) },
                customCarouselSlot3 = prefs[Keys.CUSTOM_CAROUSEL_SLOT_3_JSON]
                    ?.takeIf { it.isNotBlank() }
                    ?.let { CarouselCustomizationConfig.fromJson(it) },
                singleScreenConsoleConfig = parsedSingleConsoleConfig,
                dualScreenConsoleConfig = parsedDualConsoleConfig,
                singleScreenGamesConfig = parsedSingleGamesConfig,
                dualScreenGamesConfig = parsedDualGamesConfig,
                gamesPerConsoleOverrides = parsedOverrides,
                customConsoleSlot1 = prefs[Keys.CUSTOM_CONSOLE_SLOT_1_JSON]
                    ?.takeIf { it.isNotBlank() }
                    ?.let { LibraryScreenCustomizationConfig.fromJson(it, LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen) },
                customConsoleSlot2 = prefs[Keys.CUSTOM_CONSOLE_SLOT_2_JSON]
                    ?.takeIf { it.isNotBlank() }
                    ?.let { LibraryScreenCustomizationConfig.fromJson(it, LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen) },
                customConsoleSlot3 = prefs[Keys.CUSTOM_CONSOLE_SLOT_3_JSON]
                    ?.takeIf { it.isNotBlank() }
                    ?.let { LibraryScreenCustomizationConfig.fromJson(it, LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen) },
                customGamesSlot1 = prefs[Keys.CUSTOM_GAMES_SLOT_1_JSON]
                    ?.takeIf { it.isNotBlank() }
                    ?.let { LibraryScreenCustomizationConfig.fromJson(it, LibraryScreenCustomizationConfig.DefaultGamesSingleScreen) },
                customGamesSlot2 = prefs[Keys.CUSTOM_GAMES_SLOT_2_JSON]
                    ?.takeIf { it.isNotBlank() }
                    ?.let { LibraryScreenCustomizationConfig.fromJson(it, LibraryScreenCustomizationConfig.DefaultGamesSingleScreen) },
                customGamesSlot3 = prefs[Keys.CUSTOM_GAMES_SLOT_3_JSON]
                    ?.takeIf { it.isNotBlank() }
                    ?.let { LibraryScreenCustomizationConfig.fromJson(it, LibraryScreenCustomizationConfig.DefaultGamesSingleScreen) },
                consoleViewMode = LibraryViewMode.fromStoredForConsoles(prefs[Keys.CONSOLE_VIEW_MODE], LibraryViewMode.CAROUSEL),
                consoleGridDensity = LibraryDisplayDensity.fromStoredForGrid(prefs[Keys.CONSOLE_GRID_DENSITY]),
                consoleListDensity = LibraryDisplayDensity.fromStoredForList(prefs[Keys.CONSOLE_LIST_DENSITY]),
                consoleSortOrder = ConsoleSortOrder.fromStored(prefs[Keys.CONSOLE_SORT_ORDER]),
                prefer3dBoxArt = prefs[Keys.PREFER_3D_BOX_ART] ?: true,
                gamesViewMode = LibraryViewMode.fromStored(prefs[Keys.GAMES_VIEW_MODE], LibraryViewMode.LIST),
                gamesGridDensity = LibraryDisplayDensity.fromStoredForGrid(prefs[Keys.GAMES_GRID_DENSITY]),
                gamesListDensity = LibraryDisplayDensity.fromStoredForList(prefs[Keys.GAMES_LIST_DENSITY]),
                gamesBookshelfDensity = LibraryDisplayDensity.fromStoredForBookshelf(prefs[Keys.GAMES_BOOKSHELF_DENSITY]),
                uiSoundPack = parsedSound,
                uiSfxEnabled = prefs[Keys.UI_SFX_ENABLED] ?: true,
                uiSfxVolume = (prefs[Keys.UI_SFX_VOLUME] ?: 0.80f).coerceIn(0f, 1f),
                ambientBgmEnabled = prefs[Keys.AMBIENT_BGM_ENABLED] ?: false,
                ambientBgmVolume = (prefs[Keys.AMBIENT_BGM_VOLUME] ?: 0.35f).coerceIn(0f, 1f),
                ambientBgmFolderUri = prefs[Keys.AMBIENT_BGM_FOLDER_URI],
                layoutDensity = parsedDensity,
                customWallpaperUri = prefs[Keys.CUSTOM_WALLPAPER_URI],
                saveFolderEntriesJson = prefs[Keys.SAVE_FOLDER_ENTRIES_JSON] ?: "[]",
                bundleSavesWithBackup = prefs[Keys.BUNDLE_SAVES_WITH_BACKUP] ?: true,
                immersiveModeEnabled = prefs[Keys.IMMERSIVE_MODE_ENABLED] ?: true,
                defaultAppLaunchScreen = parsedAppScreen,
                defaultEmulatorLaunchScreen = parsedEmuScreen,
                companionGameDimMode = parsedDimMode,
                buttonGlyphStyle = parsedGlyph,
                inputModePreference = InputModePreference.AUTO,
                swapFaceButtons = prefs[Keys.SWAP_FACE_BUTTONS] ?: false,
                reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
                batterySaverMode = (prefs[Keys.BATTERY_SAVER_MODE] ?: false) ||
                    OptimizationProfileMode.fromStored(prefs[Keys.OPTIMIZATION_PROFILE_MODE]) == OptimizationProfileMode.BATTERY_SAVER,
                keyboardDualThumbMode = prefs[Keys.KEYBOARD_DUAL_THUMB_MODE] ?: false,
                keyboardClipboardJson = prefs[Keys.KEYBOARD_CLIPBOARD_JSON] ?: "",
                showFloatingPrompts = parsedPromptMode.enabled,
                floatingPromptMode = parsedPromptMode,
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                permissionsSetupCompleted = prefs[Keys.PERMISSIONS_SETUP_COMPLETED] ?: false,
                bluetoothPermissionAsked = prefs[Keys.BLUETOOTH_PERMISSION_ASKED] ?: false,
                notificationsPermissionAsked = prefs[Keys.NOTIFICATIONS_PERMISSION_ASKED] ?: false,
                emulatorOptimizationMode = EmulatorOptimizationMode.fromStored(prefs[Keys.EMULATOR_OPTIMIZATION_MODE]),
                obtainiumPackSnapshotJson = prefs[Keys.OBTAINIUM_PACK_SNAPSHOT_JSON] ?: "",
                obtainiumPackReleaseTag = prefs[Keys.OBTAINIUM_PACK_RELEASE_TAG] ?: "",
                obtainiumPackLastSyncedMs = prefs[Keys.OBTAINIUM_PACK_LAST_SYNCED_MS] ?: 0L,
                pinnedRaAchievementsJson = prefs[Keys.PINNED_RA_ACHIEVEMENTS_JSON] ?: "{}",
                skippedNonRaWarningGameIdsJson = prefs[Keys.SKIPPED_NON_RA_WARNING_GAME_IDS_JSON] ?: "[]",
                companionSpoilerGuardEnabled = prefs[Keys.COMPANION_SPOILER_GUARD_ENABLED] ?: false,
                showLibraryAllFolder = prefs[Keys.SHOW_LIBRARY_ALL_FOLDER] ?: true,
                showLibraryRecentFolder = prefs[Keys.SHOW_LIBRARY_RECENT_FOLDER] ?: true,
                showLibraryFavouritesFolder = prefs[Keys.SHOW_LIBRARY_FAVOURITES_FOLDER] ?: true,
                shizukuEnabled = prefs[Keys.SHIZUKU_ENABLED] ?: true,
                shizukuCloseOnGameSwitch = prefs[Keys.SHIZUKU_CLOSE_ON_GAME_SWITCH] ?: true,
                shizukuCloseOnLauncherReturn = prefs[Keys.SHIZUKU_CLOSE_ON_LAUNCHER_RETURN] ?: true,
                shizukuLiveProcessCheck = prefs[Keys.SHIZUKU_LIVE_PROCESS_CHECK] ?: true,
                shizukuHeavy3dRamClear = prefs[Keys.SHIZUKU_HEAVY_3D_RAM_CLEAR] ?: true,
                shizukuDualScreenForceLaunch = prefs[Keys.SHIZUKU_DUAL_SCREEN_FORCE_LAUNCH] ?: true,
                shizukuGameModePerformance = prefs[Keys.SHIZUKU_GAME_MODE_PERFORMANCE] ?: true,
                shizukuSilentSelfUpdate = prefs[Keys.SHIZUKU_SILENT_SELF_UPDATE] ?: true,
                shizukuDirectWifiToggle = prefs[Keys.SHIZUKU_DIRECT_WIFI_TOGGLE] ?: true,
                shizukuExcludedPackagesJson = prefs[Keys.SHIZUKU_EXCLUDED_PACKAGES_JSON] ?: "[]",
                shizukuWasEverAuthorized = prefs[Keys.SHIZUKU_WAS_EVER_AUTHORIZED] ?: false,
                developerSpikeProfilerEnabled = prefs[Keys.DEV_SPIKE_PROFILER] ?: false,
                developerTraceInputEnabled = prefs[Keys.DEV_TRACE_INPUT] ?: false,
                developerTraceLaunchEnabled = prefs[Keys.DEV_TRACE_LAUNCH] ?: false,
                developerTraceNetworkMediaEnabled = prefs[Keys.DEV_TRACE_NETWORK_MEDIA] ?: false,
                developerTraceDualScreenEnabled = prefs[Keys.DEV_TRACE_DUAL_SCREEN] ?: false,
                developerTraceVideoEnabled = prefs[Keys.DEV_TRACE_VIDEO] ?: false,
                developerOverlayHudEnabled = prefs[Keys.DEV_OVERLAY_HUD] ?: false,
                developerOverlayInputFocusEnabled = prefs[Keys.DEV_OVERLAY_INPUT_FOCUS] ?: false,
                developerOverlayArtworkInfoEnabled = prefs[Keys.DEV_OVERLAY_ARTWORK_INFO] ?: false,
                developerOverlayDisplayFocusEnabled = prefs[Keys.DEV_OVERLAY_DISPLAY_FOCUS] ?: false,
                shortcutL3Action = ShortcutSlotAction.fromStored(
                    prefs[Keys.SHORTCUT_L3_ACTION],
                    ShortcutSlotAction.SMART_CONTEXT
                ),
                shortcutR3Action = ShortcutSlotAction.fromStored(
                    prefs[Keys.SHORTCUT_R3_ACTION],
                    ShortcutSlotAction.BATCH_MULTI_SELECT
                ),
                optimizationProfileMode = run {
                    val rawOpt = prefs[Keys.OPTIMIZATION_PROFILE_MODE]
                    val legacyBatterySaver = prefs[Keys.BATTERY_SAVER_MODE] ?: false
                    val parsedWall = WallpaperPerformanceMode.fromStored(prefs[Keys.WALLPAPER_PERFORMANCE_MODE])
                    if (rawOpt == null && (legacyBatterySaver || parsedWall == WallpaperPerformanceMode.STATIC_ONLY)) {
                        OptimizationProfileMode.BATTERY_SAVER
                    } else {
                        OptimizationProfileMode.fromStored(rawOpt)
                    }
                },
                wallpaperPerformanceMode = WallpaperPerformanceMode.fromStored(
                    prefs[Keys.WALLPAPER_PERFORMANCE_MODE]
                ),
                refreshRateLockMode = RefreshRateLockMode.fromStored(
                    prefs[Keys.REFRESH_RATE_LOCK_MODE]
                ),
                seamlessAutoCloseEmulatorsOnSwitch = prefs[Keys.SEAMLESS_AUTO_CLOSE_EMULATORS] ?: false,
                lastAppliedOptimizationPatchVersion = prefs[Keys.LAST_APPLIED_OPT_PATCH_VERSION] ?: 0,
                developerModeUnlocked = prefs[Keys.DEVELOPER_MODE_UNLOCKED] ?: false,
                devShowAllConsoles = prefs[Keys.DEV_SHOW_ALL_CONSOLES] ?: false
            )
        }

    suspend fun setScreenModePreference(mode: ScreenModePreference) {
        dataStore.edit { it[Keys.SCREEN_MODE] = mode.name }
    }

    suspend fun setSwapDisplays(enabled: Boolean) {
        dataStore.edit { it[Keys.SWAP_DISPLAYS] = enabled }
    }

    suspend fun setImmersiveModeEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.IMMERSIVE_MODE_ENABLED] = enabled }
    }

    suspend fun setConsoleViewMode(mode: LibraryViewMode) {
        dataStore.edit { it[Keys.CONSOLE_VIEW_MODE] = mode.coerceForConsoles().name }
    }

    suspend fun setConsoleGridDensity(density: LibraryDisplayDensity) {
        dataStore.edit { it[Keys.CONSOLE_GRID_DENSITY] = density.coerceForGrid().name }
    }

    suspend fun setConsoleListDensity(density: LibraryDisplayDensity) {
        dataStore.edit { it[Keys.CONSOLE_LIST_DENSITY] = density.coerceForList().name }
    }

    suspend fun setConsoleSortOrder(order: ConsoleSortOrder) {
        dataStore.edit { it[Keys.CONSOLE_SORT_ORDER] = order.name }
    }

    suspend fun setPrefer3dBoxArt(prefer3d: Boolean) {
        dataStore.edit { it[Keys.PREFER_3D_BOX_ART] = prefer3d }
    }

    suspend fun setGamesViewMode(mode: LibraryViewMode) {
        dataStore.edit { it[Keys.GAMES_VIEW_MODE] = mode.name }
    }

    suspend fun setGamesGridDensity(density: LibraryDisplayDensity) {
        dataStore.edit { it[Keys.GAMES_GRID_DENSITY] = density.coerceForGrid().name }
    }

    suspend fun setGamesListDensity(density: LibraryDisplayDensity) {
        dataStore.edit { it[Keys.GAMES_LIST_DENSITY] = density.coerceForList().name }
    }

    suspend fun setGamesBookshelfDensity(density: LibraryDisplayDensity) {
        dataStore.edit { it[Keys.GAMES_BOOKSHELF_DENSITY] = density.coerceForBookshelf().name }
    }

    suspend fun setDefaultAppLaunchScreen(screen: AppLaunchScreen) {
        dataStore.edit { it[Keys.DEFAULT_APP_LAUNCH_SCREEN] = screen.name }
    }

    suspend fun setDefaultEmulatorLaunchScreen(screen: AppLaunchScreen) {
        dataStore.edit { it[Keys.DEFAULT_EMULATOR_LAUNCH_SCREEN] = screen.name }
    }

    suspend fun setCompanionGameDimMode(mode: CompanionGameDimMode) {
        dataStore.edit { it[Keys.COMPANION_GAME_DIM_MODE] = mode.name }
    }

    suspend fun setSwapFaceButtons(enabled: Boolean) {
        dataStore.edit { it[Keys.SWAP_FACE_BUTTONS] = enabled }
    }

    suspend fun setReduceMotion(enabled: Boolean) {
        dataStore.edit { it[Keys.REDUCE_MOTION] = enabled }
    }

    suspend fun setBatterySaverMode(enabled: Boolean) {
        dataStore.edit { it[Keys.BATTERY_SAVER_MODE] = enabled }
    }

    suspend fun setShowFloatingPrompts(enabled: Boolean) {
        dataStore.edit {
            val mode = if (enabled) FloatingPromptMode.AUTO_HIDE else FloatingPromptMode.OFF
            it[Keys.SHOW_FLOATING_PROMPTS] = enabled
            it[Keys.FLOATING_PROMPT_MODE] = mode.name
        }
    }

    suspend fun setFloatingPromptMode(mode: FloatingPromptMode) {
        dataStore.edit {
            it[Keys.FLOATING_PROMPT_MODE] = mode.name
            it[Keys.SHOW_FLOATING_PROMPTS] = mode.enabled
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit {
            it[Keys.ONBOARDING_COMPLETED] = completed
            if (completed) {
                it[Keys.PERMISSIONS_SETUP_COMPLETED] = true
            }
        }
    }

    suspend fun setPermissionsSetupCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.PERMISSIONS_SETUP_COMPLETED] = completed }
    }

    suspend fun setBluetoothPermissionAsked(asked: Boolean) {
        dataStore.edit { it[Keys.BLUETOOTH_PERMISSION_ASKED] = asked }
    }

    suspend fun setNotificationsPermissionAsked(asked: Boolean) {
        dataStore.edit { it[Keys.NOTIFICATIONS_PERMISSION_ASKED] = asked }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setHapticsIntensity(intensity: Float) {
        dataStore.edit { it[Keys.HAPTICS_INTENSITY] = intensity.coerceIn(0f, 1f) }
    }

    suspend fun setButtonGlyphStyle(style: ButtonGlyphStyle) {
        dataStore.edit { it[Keys.BUTTON_GLYPH_STYLE] = style.name }
    }

    suspend fun setInputModePreference(mode: InputModePreference) {
        dataStore.edit { it[Keys.INPUT_MODE_PREFERENCE] = mode.name }
    }

    suspend fun setAnimatedBackground(style: AnimatedBackgroundStyle) {
        dataStore.edit {
            it[Keys.ANIMATED_BACKGROUND] = style.name
            it[Keys.MIGRATED_DUAL_SPOTLIGHTS_DEFAULT_V1] = true
        }
    }

    suspend fun setBackgroundMotionMode(mode: BackgroundMotionMode) {
        dataStore.edit { it[Keys.BACKGROUND_MOTION_MODE] = mode.name }
    }

    suspend fun setConsoleLogoVariant(variant: ConsoleLogoVariant) {
        dataStore.edit {
            it[Keys.CONSOLE_LOGO_VARIANT] = variant.name
            it[Keys.MIGRATED_AUTO_LOGO_VARIANT_V1] = true
        }
    }

    suspend fun setKeyboardDualThumbMode(enabled: Boolean) {
        dataStore.edit { it[Keys.KEYBOARD_DUAL_THUMB_MODE] = enabled }
    }

    suspend fun setKeyboardClipboardJson(json: String) {
        dataStore.edit {
            if (json.isBlank()) {
                it.remove(Keys.KEYBOARD_CLIPBOARD_JSON)
            } else {
                it[Keys.KEYBOARD_CLIPBOARD_JSON] = json
            }
        }
    }

    suspend fun setRomRootFolderUri(uri: String?) {
        dataStore.edit {
            if (uri.isNullOrBlank()) {
                it.remove(Keys.ROM_ROOT_FOLDER_URI)
            } else {
                it[Keys.ROM_ROOT_FOLDER_URI] = uri
            }
        }
    }

    suspend fun setSecondaryRomFolderUri(uri: String?) {
        dataStore.edit {
            if (uri.isNullOrBlank()) {
                it.remove(Keys.SECONDARY_ROM_FOLDER_URI)
            } else {
                it[Keys.SECONDARY_ROM_FOLDER_URI] = uri
            }
        }
    }

    suspend fun setRomDownloadTarget(target: RomDownloadTarget) {
        dataStore.edit { it[Keys.ROM_DOWNLOAD_TARGET] = target.name }
    }

    suspend fun setArtworkFolderUri(uri: String?) {
        dataStore.edit {
            if (uri.isNullOrBlank()) {
                it.remove(Keys.ARTWORK_FOLDER_URI)
            } else {
                it[Keys.ARTWORK_FOLDER_URI] = uri
            }
        }
    }

    suspend fun setOverlayPromptDismissed(dismissed: Boolean) {
        dataStore.edit { it[Keys.OVERLAY_PROMPT_DISMISSED] = dismissed }
    }

    suspend fun markVersionSeen(versionCode: Int, versionName: String) {
        dataStore.edit {
            it[Keys.LAST_SEEN_VERSION_CODE] = versionCode
            it[Keys.LAST_SEEN_CHANGELOG_VERSION] = versionName
        }
    }

    suspend fun setAutoCheckUpdatesEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_CHECK_UPDATES_ENABLED] = enabled }
    }

    suspend fun setIncludePrereleases(enabled: Boolean) {
        dataStore.edit { it[Keys.INCLUDE_PRERELEASES] = enabled }
    }

    suspend fun setSteamGridDbApiKey(apiKey: String) {
        val trimmed = apiKey.trim()
        dataStore.edit {
            if (trimmed.isEmpty()) {
                it.remove(Keys.STEAMGRIDDB_API_KEY)
            } else {
                it[Keys.STEAMGRIDDB_API_KEY] = trimmed
            }
        }
    }

    suspend fun setLastRomScanEpochMs(timestampMs: Long) {
        dataStore.edit { it[Keys.LAST_ROM_SCAN_EPOCH_MS] = timestampMs }
    }

    suspend fun setLastUpdateCheckEpochMs(timestampMs: Long) {
        dataStore.edit { it[Keys.LAST_UPDATE_CHECK_EPOCH_MS] = timestampMs }
    }

    suspend fun setRommConfig(baseUrl: String, apiToken: String) {
        val cleanUrl = baseUrl.trim()
        val cleanToken = apiToken.trim()
        dataStore.edit {
            if (cleanUrl.isEmpty()) it.remove(Keys.ROMM_BASE_URL) else it[Keys.ROMM_BASE_URL] = cleanUrl
            if (cleanToken.isEmpty()) it.remove(Keys.ROMM_API_TOKEN) else it[Keys.ROMM_API_TOKEN] = cleanToken
            if (cleanToken.isNotEmpty()) {
                it[Keys.ROMM_AUTH_MODE] = RommAuthMode.API_TOKEN.name
            }
        }
    }

    suspend fun setRommConfig(
        baseUrl: String,
        username: String,
        password: String,
        apiToken: String,
        authMode: RommAuthMode
    ) {
        val cleanUrl = baseUrl.trim()
        val cleanUser = username.trim()
        val cleanPass = password
        val cleanToken = apiToken.trim()
        dataStore.edit {
            if (cleanUrl.isEmpty()) it.remove(Keys.ROMM_BASE_URL) else it[Keys.ROMM_BASE_URL] = cleanUrl
            if (cleanUser.isEmpty()) it.remove(Keys.ROMM_USERNAME) else it[Keys.ROMM_USERNAME] = cleanUser
            if (cleanPass.isEmpty()) it.remove(Keys.ROMM_PASSWORD) else it[Keys.ROMM_PASSWORD] = cleanPass
            if (cleanToken.isEmpty()) it.remove(Keys.ROMM_API_TOKEN) else it[Keys.ROMM_API_TOKEN] = cleanToken
            it[Keys.ROMM_AUTH_MODE] = authMode.name
        }
    }

    suspend fun setLastRommSyncEpochMs(timestampMs: Long) {
        dataStore.edit { it[Keys.LAST_ROMM_SYNC_EPOCH_MS] = timestampMs }
    }

    suspend fun setRetroAchievementsConfig(username: String, apiKey: String) {
        val cleanUser = username.trim()
        val cleanKey = apiKey.trim()
        dataStore.edit {
            if (cleanUser.isEmpty()) it.remove(Keys.RA_USERNAME) else it[Keys.RA_USERNAME] = cleanUser
            if (cleanKey.isEmpty()) it.remove(Keys.RA_API_KEY) else it[Keys.RA_API_KEY] = cleanKey
        }
    }

    suspend fun setLastRaSyncEpochMs(timestampMs: Long) {
        dataStore.edit { it[Keys.LAST_RA_SYNC_EPOCH_MS] = timestampMs }
    }

    suspend fun setThemePack(themePack: ConsoleThemePack) {
        dataStore.edit { it[Keys.THEME_PACK] = themePack.name }
    }

    suspend fun setCarouselConfigs(
        singleScreenConfig: CarouselCustomizationConfig,
        dualScreenConfig: CarouselCustomizationConfig
    ) {
        val cleanSingle = singleScreenConfig.sanitized()
        val cleanDual = dualScreenConfig.sanitized()
        dataStore.edit { prefs ->
            prefs[Keys.SINGLE_SCREEN_CAROUSEL_CONFIG_JSON] = cleanSingle.toJson()
            prefs[Keys.DUAL_SCREEN_CAROUSEL_CONFIG_JSON] = cleanDual.toJson()
            val curSingleConsole = LibraryScreenCustomizationConfig.fromJson(
                prefs[Keys.SINGLE_SCREEN_CONSOLE_CONFIG_JSON],
                LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen
            ).copy(carouselConfig = cleanSingle).sanitized()
            val curDualConsole = LibraryScreenCustomizationConfig.fromJson(
                prefs[Keys.DUAL_SCREEN_CONSOLE_CONFIG_JSON],
                LibraryScreenCustomizationConfig.DefaultConsoleDualScreen
            ).copy(carouselConfig = cleanDual).sanitized()
            prefs[Keys.SINGLE_SCREEN_CONSOLE_CONFIG_JSON] = curSingleConsole.toJson()
            prefs[Keys.DUAL_SCREEN_CONSOLE_CONFIG_JSON] = curDualConsole.toJson()
        }
    }

    suspend fun setConsoleScreenConfigs(
        singleScreenConfig: LibraryScreenCustomizationConfig,
        dualScreenConfig: LibraryScreenCustomizationConfig
    ) {
        val cleanSingle = singleScreenConfig.sanitized()
        val cleanDual = dualScreenConfig.sanitized()
        dataStore.edit { prefs ->
            prefs[Keys.SINGLE_SCREEN_CONSOLE_CONFIG_JSON] = cleanSingle.toJson()
            prefs[Keys.DUAL_SCREEN_CONSOLE_CONFIG_JSON] = cleanDual.toJson()
            prefs[Keys.SINGLE_SCREEN_CAROUSEL_CONFIG_JSON] = cleanSingle.carouselConfig.toJson()
            prefs[Keys.DUAL_SCREEN_CAROUSEL_CONFIG_JSON] = cleanDual.carouselConfig.toJson()
        }
    }

    suspend fun setConsoleScreenConfig(
        isSingleScreen: Boolean,
        config: LibraryScreenCustomizationConfig
    ) {
        val clean = config.sanitized()
        dataStore.edit { prefs ->
            if (isSingleScreen) {
                prefs[Keys.SINGLE_SCREEN_CONSOLE_CONFIG_JSON] = clean.toJson()
                prefs[Keys.SINGLE_SCREEN_CAROUSEL_CONFIG_JSON] = clean.carouselConfig.toJson()
            } else {
                prefs[Keys.DUAL_SCREEN_CONSOLE_CONFIG_JSON] = clean.toJson()
                prefs[Keys.DUAL_SCREEN_CAROUSEL_CONFIG_JSON] = clean.carouselConfig.toJson()
            }
        }
    }

    suspend fun setGamesScreenConfigs(
        singleScreenConfig: LibraryScreenCustomizationConfig,
        dualScreenConfig: LibraryScreenCustomizationConfig
    ) {
        val cleanSingle = singleScreenConfig.sanitized()
        val cleanDual = dualScreenConfig.sanitized()
        dataStore.edit { prefs ->
            prefs[Keys.SINGLE_SCREEN_GAMES_CONFIG_JSON] = cleanSingle.toJson()
            prefs[Keys.DUAL_SCREEN_GAMES_CONFIG_JSON] = cleanDual.toJson()
        }
    }

    suspend fun setGamesScreenConfig(
        isSingleScreen: Boolean,
        config: LibraryScreenCustomizationConfig
    ) {
        val clean = config.sanitized()
        dataStore.edit { prefs ->
            if (isSingleScreen) {
                prefs[Keys.SINGLE_SCREEN_GAMES_CONFIG_JSON] = clean.toJson()
            } else {
                prefs[Keys.DUAL_SCREEN_GAMES_CONFIG_JSON] = clean.toJson()
            }
        }
    }

    suspend fun setGamesPerConsoleOverrides(overrides: Map<String, LibraryScreenCustomizationConfig>) {
        dataStore.edit { prefs ->
            if (overrides.isEmpty()) {
                prefs.remove(Keys.GAMES_PER_CONSOLE_OVERRIDES_JSON)
            } else {
                prefs[Keys.GAMES_PER_CONSOLE_OVERRIDES_JSON] =
                    LibraryScreenCustomizationConfig.encodeOverrideMap(overrides)
            }
        }
    }

    suspend fun setGamesConsoleOverride(
        consoleId: String,
        isSingleScreen: Boolean,
        config: LibraryScreenCustomizationConfig?
    ) {
        val cleanId = consoleId.trim().lowercase()
        if (cleanId.isEmpty()) return
        val scopedKey = "${if (isSingleScreen) "single" else "dual"}:$cleanId"
        dataStore.edit { prefs ->
            val current = LibraryScreenCustomizationConfig.decodeOverrideMap(
                prefs[Keys.GAMES_PER_CONSOLE_OVERRIDES_JSON],
                LibraryScreenCustomizationConfig.DefaultGamesSingleScreen
            ).toMutableMap()
            if (config == null) {
                current.remove(scopedKey)
                current.remove(cleanId)
            } else {
                current[scopedKey] = config.sanitized()
            }
            if (current.isEmpty()) {
                prefs.remove(Keys.GAMES_PER_CONSOLE_OVERRIDES_JSON)
            } else {
                prefs[Keys.GAMES_PER_CONSOLE_OVERRIDES_JSON] =
                    LibraryScreenCustomizationConfig.encodeOverrideMap(current)
            }
        }
    }

    suspend fun setCustomScreenPresetSlot(
        scope: LibraryScreenScope,
        slotIndex: Int,
        config: LibraryScreenCustomizationConfig?
    ) {
        val key = when (scope) {
            LibraryScreenScope.CONSOLE_SCREEN -> when (slotIndex) {
                0 -> Keys.CUSTOM_CONSOLE_SLOT_1_JSON
                1 -> Keys.CUSTOM_CONSOLE_SLOT_2_JSON
                2 -> Keys.CUSTOM_CONSOLE_SLOT_3_JSON
                else -> return
            }
            LibraryScreenScope.GAMES_SCREEN -> when (slotIndex) {
                0 -> Keys.CUSTOM_GAMES_SLOT_1_JSON
                1 -> Keys.CUSTOM_GAMES_SLOT_2_JSON
                2 -> Keys.CUSTOM_GAMES_SLOT_3_JSON
                else -> return
            }
        }
        dataStore.edit { prefs ->
            if (config == null) {
                prefs.remove(key)
            } else {
                prefs[key] = config.sanitized().toJson()
            }
        }
    }

    suspend fun setCustomScreenPresetSlots(
        scope: LibraryScreenScope,
        slot1: LibraryScreenCustomizationConfig?,
        slot2: LibraryScreenCustomizationConfig?,
        slot3: LibraryScreenCustomizationConfig?
    ) {
        val k1 = if (scope == LibraryScreenScope.CONSOLE_SCREEN) Keys.CUSTOM_CONSOLE_SLOT_1_JSON else Keys.CUSTOM_GAMES_SLOT_1_JSON
        val k2 = if (scope == LibraryScreenScope.CONSOLE_SCREEN) Keys.CUSTOM_CONSOLE_SLOT_2_JSON else Keys.CUSTOM_GAMES_SLOT_2_JSON
        val k3 = if (scope == LibraryScreenScope.CONSOLE_SCREEN) Keys.CUSTOM_CONSOLE_SLOT_3_JSON else Keys.CUSTOM_GAMES_SLOT_3_JSON
        dataStore.edit { prefs ->
            if (slot1 == null) prefs.remove(k1) else prefs[k1] = slot1.sanitized().toJson()
            if (slot2 == null) prefs.remove(k2) else prefs[k2] = slot2.sanitized().toJson()
            if (slot3 == null) prefs.remove(k3) else prefs[k3] = slot3.sanitized().toJson()
        }
    }

    suspend fun applyUnifiedLibraryBundle(
        bundle: UnifiedLibraryLookBundle,
        isSingleScreen: Boolean
    ) {
        val consoleCfg = bundle.consoleConfig(isSingleScreen).sanitized()
        val gamesCfg = bundle.gamesConfig(isSingleScreen).sanitized()
        dataStore.edit { prefs ->
            if (isSingleScreen) {
                prefs[Keys.SINGLE_SCREEN_CONSOLE_CONFIG_JSON] = consoleCfg.toJson()
                prefs[Keys.SINGLE_SCREEN_CAROUSEL_CONFIG_JSON] = consoleCfg.carouselConfig.toJson()
                prefs[Keys.SINGLE_SCREEN_GAMES_CONFIG_JSON] = gamesCfg.toJson()
            } else {
                prefs[Keys.DUAL_SCREEN_CONSOLE_CONFIG_JSON] = consoleCfg.toJson()
                prefs[Keys.DUAL_SCREEN_CAROUSEL_CONFIG_JSON] = consoleCfg.carouselConfig.toJson()
                prefs[Keys.DUAL_SCREEN_GAMES_CONFIG_JSON] = gamesCfg.toJson()
            }
        }
    }

    suspend fun resetAllLibraryCustomizations() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.SINGLE_SCREEN_CAROUSEL_CONFIG_JSON)
            prefs.remove(Keys.DUAL_SCREEN_CAROUSEL_CONFIG_JSON)
            prefs.remove(Keys.SINGLE_SCREEN_CONSOLE_CONFIG_JSON)
            prefs.remove(Keys.DUAL_SCREEN_CONSOLE_CONFIG_JSON)
            prefs.remove(Keys.SINGLE_SCREEN_GAMES_CONFIG_JSON)
            prefs.remove(Keys.DUAL_SCREEN_GAMES_CONFIG_JSON)
            prefs.remove(Keys.GAMES_PER_CONSOLE_OVERRIDES_JSON)
            prefs.remove(Keys.CUSTOM_CAROUSEL_SLOT_1_JSON)
            prefs.remove(Keys.CUSTOM_CAROUSEL_SLOT_2_JSON)
            prefs.remove(Keys.CUSTOM_CAROUSEL_SLOT_3_JSON)
            prefs.remove(Keys.CUSTOM_CONSOLE_SLOT_1_JSON)
            prefs.remove(Keys.CUSTOM_CONSOLE_SLOT_2_JSON)
            prefs.remove(Keys.CUSTOM_CONSOLE_SLOT_3_JSON)
            prefs.remove(Keys.CUSTOM_GAMES_SLOT_1_JSON)
            prefs.remove(Keys.CUSTOM_GAMES_SLOT_2_JSON)
            prefs.remove(Keys.CUSTOM_GAMES_SLOT_3_JSON)
        }
    }

    suspend fun setCustomCarouselPresetSlot(slotIndex: Int, config: CarouselCustomizationConfig?) {
        val key = when (slotIndex) {
            0 -> Keys.CUSTOM_CAROUSEL_SLOT_1_JSON
            1 -> Keys.CUSTOM_CAROUSEL_SLOT_2_JSON
            2 -> Keys.CUSTOM_CAROUSEL_SLOT_3_JSON
            else -> return
        }
        dataStore.edit {
            if (config == null) {
                it.remove(key)
            } else {
                it[key] = config.sanitized().toJson()
            }
        }
    }

    suspend fun setCustomCarouselPresetSlots(
        slot1: CarouselCustomizationConfig?,
        slot2: CarouselCustomizationConfig?,
        slot3: CarouselCustomizationConfig?
    ) {
        dataStore.edit {
            if (slot1 == null) it.remove(Keys.CUSTOM_CAROUSEL_SLOT_1_JSON)
            else it[Keys.CUSTOM_CAROUSEL_SLOT_1_JSON] = slot1.sanitized().toJson()
            if (slot2 == null) it.remove(Keys.CUSTOM_CAROUSEL_SLOT_2_JSON)
            else it[Keys.CUSTOM_CAROUSEL_SLOT_2_JSON] = slot2.sanitized().toJson()
            if (slot3 == null) it.remove(Keys.CUSTOM_CAROUSEL_SLOT_3_JSON)
            else it[Keys.CUSTOM_CAROUSEL_SLOT_3_JSON] = slot3.sanitized().toJson()
        }
    }

    suspend fun setUiSoundPack(soundPack: UiSoundPack) {
        dataStore.edit { it[Keys.UI_SOUND_PACK] = soundPack.name }
    }

    suspend fun setUiSfxEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.UI_SFX_ENABLED] = enabled }
    }

    suspend fun setUiSfxVolume(volume: Float) {
        dataStore.edit { it[Keys.UI_SFX_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setAmbientBgmEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AMBIENT_BGM_ENABLED] = enabled }
    }

    suspend fun setAmbientBgmVolume(volume: Float) {
        dataStore.edit { it[Keys.AMBIENT_BGM_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setAmbientBgmFolderUri(uri: String?) {
        dataStore.edit {
            if (uri.isNullOrBlank()) {
                it.remove(Keys.AMBIENT_BGM_FOLDER_URI)
            } else {
                it[Keys.AMBIENT_BGM_FOLDER_URI] = uri
            }
        }
    }

    suspend fun setLayoutDensity(preset: LayoutDensityPreset) {
        dataStore.edit { it[Keys.LAYOUT_DENSITY] = preset.name }
    }

    suspend fun setScreenScraperConfig(
        username: String,
        password: String,
        devId: String,
        devPassword: String
    ) {
        val cleanUser = username.trim()
        val cleanPass = password.trim()
        val cleanDevId = devId.trim()
        val cleanDevPass = devPassword.trim()
        dataStore.edit {
            if (cleanUser.isEmpty()) it.remove(Keys.SCREENSCRAPER_USERNAME) else it[Keys.SCREENSCRAPER_USERNAME] = cleanUser
            if (cleanPass.isEmpty()) it.remove(Keys.SCREENSCRAPER_PASSWORD) else it[Keys.SCREENSCRAPER_PASSWORD] = cleanPass
            if (cleanDevId.isEmpty()) it.remove(Keys.SCREENSCRAPER_DEV_ID) else it[Keys.SCREENSCRAPER_DEV_ID] = cleanDevId
            if (cleanDevPass.isEmpty()) it.remove(Keys.SCREENSCRAPER_DEV_PASSWORD) else it[Keys.SCREENSCRAPER_DEV_PASSWORD] = cleanDevPass
        }
    }

    suspend fun setCustomWallpaperUri(uri: String?) {
        dataStore.edit {
            if (uri.isNullOrBlank()) {
                it.remove(Keys.CUSTOM_WALLPAPER_URI)
            } else {
                it[Keys.CUSTOM_WALLPAPER_URI] = uri
            }
        }
    }

    suspend fun setSaveFolderEntriesJson(json: String) {
        dataStore.edit { it[Keys.SAVE_FOLDER_ENTRIES_JSON] = json.ifBlank { "[]" } }
    }

    suspend fun setBundleSavesWithBackup(enabled: Boolean) {
        dataStore.edit { it[Keys.BUNDLE_SAVES_WITH_BACKUP] = enabled }
    }

    suspend fun setEmulatorOptimizationMode(mode: EmulatorOptimizationMode) {
        dataStore.edit { it[Keys.EMULATOR_OPTIMIZATION_MODE] = mode.name }
    }

    suspend fun saveObtainiumPackSnapshot(rawJson: String, releaseTag: String, syncedAtMs: Long) {
        dataStore.edit {
            it[Keys.OBTAINIUM_PACK_SNAPSHOT_JSON] = rawJson
            it[Keys.OBTAINIUM_PACK_RELEASE_TAG] = releaseTag
            it[Keys.OBTAINIUM_PACK_LAST_SYNCED_MS] = syncedAtMs
        }
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun togglePinnedRaAchievement(raGameId: String, achievementId: String): Boolean {
        val cleanGame = raGameId.trim()
        val cleanAch = achievementId.trim()
        if (cleanGame.isEmpty() || cleanAch.isEmpty()) return false
        var nowPinned = false
        dataStore.edit { prefs ->
            val currentRaw = prefs[Keys.PINNED_RA_ACHIEVEMENTS_JSON] ?: "{}"
            val parsed = runCatching { SimpleJson.parse(currentRaw) as? Map<String, Any?> }.getOrNull().orEmpty()
            val mutableMap = LinkedHashMap<String, MutableList<String>>()
            for ((k, v) in parsed) {
                val list = (v as? List<*>)?.mapNotNull { it?.toString()?.takeIf(String::isNotBlank) }
                    ?.toMutableList() ?: mutableListOf()
                if (list.isNotEmpty()) mutableMap[k] = list
            }
            val target = mutableMap.getOrPut(cleanGame) { mutableListOf() }
            if (cleanAch in target) {
                target.remove(cleanAch)
                nowPinned = false
            } else {
                target.add(cleanAch)
                nowPinned = true
            }
            if (target.isEmpty()) mutableMap.remove(cleanGame)
            prefs[Keys.PINNED_RA_ACHIEVEMENTS_JSON] = SimpleJson.stringify(mutableMap, pretty = false)
        }
        return nowPinned
    }

    suspend fun addSkippedNonRaWarningGameId(gameId: String) {
        val clean = gameId.trim()
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val currentRaw = prefs[Keys.SKIPPED_NON_RA_WARNING_GAME_IDS_JSON] ?: "[]"
            val existing = runCatching { SimpleJson.parse(currentRaw) as? List<*> }.getOrNull()
                ?.mapNotNull { it?.toString()?.takeIf(String::isNotBlank) }
                ?.toMutableSet() ?: LinkedHashSet()
            existing.add(clean)
            prefs[Keys.SKIPPED_NON_RA_WARNING_GAME_IDS_JSON] = SimpleJson.stringify(existing.toList(), pretty = false)
        }
    }

    suspend fun setCompanionSpoilerGuardEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.COMPANION_SPOILER_GUARD_ENABLED] = enabled }
    }

    suspend fun setShowLibraryAllFolder(enabled: Boolean) {
        dataStore.edit { it[Keys.SHOW_LIBRARY_ALL_FOLDER] = enabled }
    }

    suspend fun setShowLibraryRecentFolder(enabled: Boolean) {
        dataStore.edit { it[Keys.SHOW_LIBRARY_RECENT_FOLDER] = enabled }
    }

    suspend fun setShowLibraryFavouritesFolder(enabled: Boolean) {
        dataStore.edit { it[Keys.SHOW_LIBRARY_FAVOURITES_FOLDER] = enabled }
    }

    suspend fun applyOledControllersDefaultIfNeeded() {
        dataStore.edit { prefs ->
            if (prefs[Keys.OLED_CONTROLLERS_DEFAULT_MIGRATED] != true) {
                prefs[Keys.THEME_PACK] = ConsoleThemePack.DARK.name
                prefs[Keys.ANIMATED_BACKGROUND] = AnimatedBackgroundStyle.DUAL_SPOTLIGHTS.name
                prefs[Keys.OLED_CONTROLLERS_DEFAULT_MIGRATED] = true
                prefs[Keys.CALM_MIST_DEFAULT_MIGRATED] = true
                prefs[Keys.BRIGHT_CONSOLE_WASH_DEFAULT_MIGRATED] = true
                prefs[Keys.MIGRATED_DUAL_SPOTLIGHTS_DEFAULT_V1] = true
                prefs[Keys.CONSOLE_LOGO_VARIANT] = ConsoleLogoVariant.AUTO.name
                prefs[Keys.MIGRATED_AUTO_LOGO_VARIANT_V1] = true
            } else {
                if (prefs[Keys.CALM_MIST_DEFAULT_MIGRATED] != true) {
                    val existingBg = prefs[Keys.ANIMATED_BACKGROUND]
                    if (existingBg == null || existingBg == AnimatedBackgroundStyle.FLOATING_CONTROLLERS.name) {
                        prefs[Keys.ANIMATED_BACKGROUND] = AnimatedBackgroundStyle.DUAL_SPOTLIGHTS.name
                    }
                    prefs[Keys.CALM_MIST_DEFAULT_MIGRATED] = true
                }
                if (prefs[Keys.BRIGHT_CONSOLE_WASH_DEFAULT_MIGRATED] != true) {
                    val migratedTheme = prefs[Keys.THEME_PACK]
                    if (migratedTheme == "OLED_PITCH_BLACK" || migratedTheme == null) {
                        prefs[Keys.THEME_PACK] = ConsoleThemePack.DARK.name
                    } else {
                        prefs[Keys.THEME_PACK] = ConsoleThemePack.fromStored(migratedTheme).name
                    }
                    prefs[Keys.BRIGHT_CONSOLE_WASH_DEFAULT_MIGRATED] = true
                }
                if (prefs[Keys.MIGRATED_DUAL_SPOTLIGHTS_DEFAULT_V1] != true) {
                    val existingBg = prefs[Keys.ANIMATED_BACKGROUND]
                    if (existingBg == null ||
                        existingBg.equals(AnimatedBackgroundStyle.OBSIDIAN_MIST.name, ignoreCase = true) ||
                        existingBg.equals("THEME_DEFAULT", ignoreCase = true)
                    ) {
                        prefs[Keys.ANIMATED_BACKGROUND] = AnimatedBackgroundStyle.DUAL_SPOTLIGHTS.name
                    }
                    prefs[Keys.MIGRATED_DUAL_SPOTLIGHTS_DEFAULT_V1] = true
                }
                if (prefs[Keys.MIGRATED_AUTO_LOGO_VARIANT_V1] != true) {
                    prefs[Keys.CONSOLE_LOGO_VARIANT] = ConsoleLogoVariant.AUTO.name
                    prefs[Keys.MIGRATED_AUTO_LOGO_VARIANT_V1] = true
                }
            }
        }
    }

    suspend fun setShizukuEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SHIZUKU_ENABLED] = enabled }
    }

    suspend fun setShizukuCloseOnGameSwitch(enabled: Boolean) {
        dataStore.edit { it[Keys.SHIZUKU_CLOSE_ON_GAME_SWITCH] = enabled }
    }

    suspend fun setShizukuCloseOnLauncherReturn(enabled: Boolean) {
        dataStore.edit { it[Keys.SHIZUKU_CLOSE_ON_LAUNCHER_RETURN] = enabled }
    }

    suspend fun setShizukuLiveProcessCheck(enabled: Boolean) {
        dataStore.edit { it[Keys.SHIZUKU_LIVE_PROCESS_CHECK] = enabled }
    }

    suspend fun setShizukuHeavy3dRamClear(enabled: Boolean) {
        dataStore.edit { it[Keys.SHIZUKU_HEAVY_3D_RAM_CLEAR] = enabled }
    }

    suspend fun setShizukuDualScreenForceLaunch(enabled: Boolean) {
        dataStore.edit { it[Keys.SHIZUKU_DUAL_SCREEN_FORCE_LAUNCH] = enabled }
    }

    suspend fun setShizukuGameModePerformance(enabled: Boolean) {
        dataStore.edit { it[Keys.SHIZUKU_GAME_MODE_PERFORMANCE] = enabled }
    }

    suspend fun setShizukuSilentSelfUpdate(enabled: Boolean) {
        dataStore.edit { it[Keys.SHIZUKU_SILENT_SELF_UPDATE] = enabled }
    }

    suspend fun setShizukuDirectWifiToggle(enabled: Boolean) {
        dataStore.edit { it[Keys.SHIZUKU_DIRECT_WIFI_TOGGLE] = enabled }
    }

    suspend fun setShizukuWasEverAuthorized(authorized: Boolean) {
        dataStore.edit { it[Keys.SHIZUKU_WAS_EVER_AUTHORIZED] = authorized }
    }

    suspend fun toggleShizukuExcludedPackage(packageName: String): Boolean {
        val clean = packageName.trim().lowercase()
        if (clean.isEmpty()) return false
        var nowExcluded = false
        dataStore.edit { prefs ->
            val currentRaw = prefs[Keys.SHIZUKU_EXCLUDED_PACKAGES_JSON] ?: "[]"
            val existing = runCatching { SimpleJson.parse(currentRaw) as? List<*> }.getOrNull()
                ?.mapNotNull { it?.toString()?.trim()?.lowercase()?.takeIf(String::isNotBlank) }
                ?.toMutableSet() ?: LinkedHashSet()
            if (clean in existing) {
                existing.remove(clean)
                nowExcluded = false
            } else {
                existing.add(clean)
                nowExcluded = true
            }
            prefs[Keys.SHIZUKU_EXCLUDED_PACKAGES_JSON] = SimpleJson.stringify(existing.toList(), pretty = false)
        }
        return nowExcluded
    }

    suspend fun setDeveloperSpikeProfilerEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DEV_SPIKE_PROFILER] = enabled }
    }

    suspend fun setDeveloperTraceInputEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DEV_TRACE_INPUT] = enabled }
    }

    suspend fun setDeveloperTraceLaunchEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DEV_TRACE_LAUNCH] = enabled }
    }

    suspend fun setDeveloperTraceNetworkMediaEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DEV_TRACE_NETWORK_MEDIA] = enabled }
    }

    suspend fun setDeveloperTraceDualScreenEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DEV_TRACE_DUAL_SCREEN] = enabled }
    }

    suspend fun setDeveloperTraceVideoEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DEV_TRACE_VIDEO] = enabled }
    }

    suspend fun setDeveloperOverlayHudEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DEV_OVERLAY_HUD] = enabled }
    }

    suspend fun setDeveloperOverlayInputFocusEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DEV_OVERLAY_INPUT_FOCUS] = enabled }
    }

    suspend fun setDeveloperOverlayArtworkInfoEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DEV_OVERLAY_ARTWORK_INFO] = enabled }
    }

    suspend fun setDeveloperOverlayDisplayFocusEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DEV_OVERLAY_DISPLAY_FOCUS] = enabled }
    }

    suspend fun setShortcutL3Action(action: ShortcutSlotAction) {
        dataStore.edit { it[Keys.SHORTCUT_L3_ACTION] = action.name }
    }

    suspend fun setShortcutR3Action(action: ShortcutSlotAction) {
        dataStore.edit { it[Keys.SHORTCUT_R3_ACTION] = action.name }
    }

    suspend fun setOptimizationProfileMode(mode: OptimizationProfileMode) {
        dataStore.edit { it[Keys.OPTIMIZATION_PROFILE_MODE] = mode.name }
    }

    suspend fun setWallpaperPerformanceMode(mode: WallpaperPerformanceMode) {
        dataStore.edit { it[Keys.WALLPAPER_PERFORMANCE_MODE] = mode.name }
    }

    suspend fun setRefreshRateLockMode(mode: RefreshRateLockMode) {
        dataStore.edit { it[Keys.REFRESH_RATE_LOCK_MODE] = mode.name }
    }

    suspend fun setSeamlessAutoCloseEmulatorsOnSwitch(enabled: Boolean) {
        dataStore.edit { it[Keys.SEAMLESS_AUTO_CLOSE_EMULATORS] = enabled }
    }

    suspend fun setAutoCloseBackgroundEmulators(enabled: Boolean) {
        dataStore.edit {
            it[Keys.SEAMLESS_AUTO_CLOSE_EMULATORS] = enabled
            it[Keys.SHIZUKU_CLOSE_ON_GAME_SWITCH] = enabled
        }
    }

    suspend fun setPerformanceMode(mode: OptimizationProfileMode) {
        dataStore.edit {
            it[Keys.OPTIMIZATION_PROFILE_MODE] = mode.name
            it[Keys.BATTERY_SAVER_MODE] = (mode == OptimizationProfileMode.BATTERY_SAVER)
            it[Keys.WALLPAPER_PERFORMANCE_MODE] = when (mode) {
                OptimizationProfileMode.AUTO -> WallpaperPerformanceMode.AUTO.name
                OptimizationProfileMode.HIGH_END -> WallpaperPerformanceMode.ULTRA_60FPS.name
                OptimizationProfileMode.BALANCED -> WallpaperPerformanceMode.BALANCED_30FPS.name
                OptimizationProfileMode.LITE_HANDHELD -> WallpaperPerformanceMode.ECO_15FPS.name
                OptimizationProfileMode.BATTERY_SAVER -> WallpaperPerformanceMode.STATIC_ONLY.name
            }
        }
    }

    suspend fun setControllerLayout(preset: ControllerLayoutPreset) {
        dataStore.edit {
            it[Keys.BUTTON_GLYPH_STYLE] = preset.glyphStyle.name
            it[Keys.SWAP_FACE_BUTTONS] = preset.swapFaceButtons
        }
    }

    suspend fun setMenuMusicVolumePercent(percent: Int) {
        val clamped = (percent / 10 * 10).coerceIn(0, 100)
        dataStore.edit {
            if (clamped <= 0) {
                it[Keys.AMBIENT_BGM_ENABLED] = false
            } else {
                it[Keys.AMBIENT_BGM_ENABLED] = true
                it[Keys.AMBIENT_BGM_VOLUME] = (clamped / 100f).coerceIn(0.1f, 1f)
            }
        }
    }

    suspend fun setDeveloperModeUnlocked(unlocked: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.DEVELOPER_MODE_UNLOCKED] = unlocked
            if (!unlocked) {
                prefs[Keys.DEV_SHOW_ALL_CONSOLES] = false
            }
        }
    }

    suspend fun setDevShowAllConsoles(enabled: Boolean) {
        dataStore.edit { it[Keys.DEV_SHOW_ALL_CONSOLES] = enabled }
    }

    suspend fun hideDeveloperOptionsAndResetDiagnostics() {
        dataStore.edit { prefs ->
            prefs[Keys.DEVELOPER_MODE_UNLOCKED] = false
            prefs[Keys.DEV_SHOW_ALL_CONSOLES] = false
            prefs[Keys.DEV_SPIKE_PROFILER] = false
            prefs[Keys.DEV_TRACE_INPUT] = false
            prefs[Keys.DEV_TRACE_LAUNCH] = false
            prefs[Keys.DEV_TRACE_NETWORK_MEDIA] = false
            prefs[Keys.DEV_TRACE_DUAL_SCREEN] = false
            prefs[Keys.DEV_TRACE_VIDEO] = false
            prefs[Keys.DEV_OVERLAY_HUD] = false
            prefs[Keys.DEV_OVERLAY_INPUT_FOCUS] = false
            prefs[Keys.DEV_OVERLAY_ARTWORK_INFO] = false
            prefs[Keys.DEV_OVERLAY_DISPLAY_FOCUS] = false
            if (prefs[Keys.SCREEN_MODE] == ScreenModePreference.SIMULATED_DUAL_PORTRAIT.name) {
                prefs[Keys.SCREEN_MODE] = ScreenModePreference.AUTO.name
            }
        }
    }

    suspend fun markOptimizationPatchApplied(patchVersion: Int) {
        dataStore.edit { it[Keys.LAST_APPLIED_OPT_PATCH_VERSION] = patchVersion }
    }

    suspend fun setLaunchBoxScraperConfig(config: com.kvn92.arcds.data.model.LaunchBoxScraperConfig) {
        dataStore.edit { it[Keys.LAUNCHBOX_SCRAPER_CONFIG_JSON] = config.toJson() }
    }

    suspend fun setLaunchBoxSyncStats(lastSyncEpochMs: Long, indexedGamesCount: Int) {
        dataStore.edit {
            it[Keys.LAUNCHBOX_LAST_SYNC_EPOCH_MS] = lastSyncEpochMs
            it[Keys.LAUNCHBOX_INDEXED_GAMES_COUNT] = indexedGamesCount.coerceAtLeast(0)
        }
    }
}
