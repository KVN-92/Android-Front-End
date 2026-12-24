package com.kvn92.androidfrontend.data.local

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
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.HeroStageMode
import com.kvn92.androidfrontend.data.model.LayoutDensityPreset
import com.kvn92.androidfrontend.data.model.RomDownloadTarget
import com.kvn92.androidfrontend.data.model.ScreenModePreference
import com.kvn92.androidfrontend.data.model.UiSoundPack
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "launcher_settings"
)

/**
 * Immutable snapshot of launcher preferences persisted in DataStore.
 */
data class LauncherPreferences(
    val screenModePreference: ScreenModePreference = ScreenModePreference.AUTO,
    val swapDisplays: Boolean = false,
    val showLayoutPreviewPlaceholders: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val romRootFolderUri: String? = null,
    val secondaryRomFolderUri: String? = null,
    val romDownloadTarget: RomDownloadTarget = RomDownloadTarget.INTERNAL,
    val artworkFolderUri: String? = null,
    val overlayPromptDismissed: Boolean = false,
    val lastSeenVersionCode: Int = 0,
    val lastSeenChangelogVersion: String = "",
    val includePrereleases: Boolean = true,
    val steamGridDbApiKey: String = "",
    val lastRomScanEpochMs: Long = 0L,
    val lastUpdateCheckEpochMs: Long = 0L,
    val rommBaseUrl: String = "",
    val rommApiToken: String = "",
    val lastRommSyncEpochMs: Long = 0L,
    val raUsername: String = "",
    val raApiKey: String = "",
    val lastRaSyncEpochMs: Long = 0L,
    val themePack: ConsoleThemePack = ConsoleThemePack.OBSIDIAN_GLASS,
    val uiSoundPack: UiSoundPack = UiSoundPack.OBSIDIAN_TACTILE,
    val uiSfxVolume: Float = 0.80f,
    val ambientBgmEnabled: Boolean = false,
    val ambientBgmVolume: Float = 0.35f,
    val ambientBgmFolderUri: String? = null,
    val layoutDensity: LayoutDensityPreset = LayoutDensityPreset.BALANCED,
    val heroStageMode: HeroStageMode = HeroStageMode.FULL,
    val customWallpaperUri: String? = null,
    val saveFolderEntriesJson: String = "[]",
    val bundleSavesWithBackup: Boolean = true,
    val immersiveModeEnabled: Boolean = true
)

class LauncherPreferencesDataSource(context: Context) {
    private val dataStore = context.applicationContext.launcherDataStore

    private object Keys {
        val SCREEN_MODE = stringPreferencesKey("screen_mode_preference")
        val SWAP_DISPLAYS = booleanPreferencesKey("swap_displays")
        val SHOW_PREVIEW_PLACEHOLDERS = booleanPreferencesKey("show_layout_preview_placeholders")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val ROM_ROOT_FOLDER_URI = stringPreferencesKey("rom_root_folder_uri")
        val SECONDARY_ROM_FOLDER_URI = stringPreferencesKey("secondary_rom_folder_uri")
        val ROM_DOWNLOAD_TARGET = stringPreferencesKey("rom_download_target")
        val ARTWORK_FOLDER_URI = stringPreferencesKey("artwork_folder_uri")
        val OVERLAY_PROMPT_DISMISSED = booleanPreferencesKey("overlay_prompt_dismissed")
        val LAST_SEEN_VERSION_CODE = intPreferencesKey("last_seen_version_code")
        val LAST_SEEN_CHANGELOG_VERSION = stringPreferencesKey("last_seen_changelog_version")
        val INCLUDE_PRERELEASES = booleanPreferencesKey("include_prereleases")
        val STEAMGRIDDB_API_KEY = stringPreferencesKey("steamgriddb_api_key")
        val LAST_ROM_SCAN_EPOCH_MS = longPreferencesKey("last_rom_scan_epoch_ms")
        val LAST_UPDATE_CHECK_EPOCH_MS = longPreferencesKey("last_update_check_epoch_ms")
        val ROMM_BASE_URL = stringPreferencesKey("romm_base_url")
        val ROMM_API_TOKEN = stringPreferencesKey("romm_api_token")
        val LAST_ROMM_SYNC_EPOCH_MS = longPreferencesKey("last_romm_sync_epoch_ms")
        val RA_USERNAME = stringPreferencesKey("ra_username")
        val RA_API_KEY = stringPreferencesKey("ra_api_key")
        val LAST_RA_SYNC_EPOCH_MS = longPreferencesKey("last_ra_sync_epoch_ms")
        val THEME_PACK = stringPreferencesKey("theme_pack")
        val UI_SOUND_PACK = stringPreferencesKey("ui_sound_pack")
        val UI_SFX_VOLUME = floatPreferencesKey("ui_sfx_volume")
        val AMBIENT_BGM_ENABLED = booleanPreferencesKey("ambient_bgm_enabled")
        val AMBIENT_BGM_VOLUME = floatPreferencesKey("ambient_bgm_volume")
        val AMBIENT_BGM_FOLDER_URI = stringPreferencesKey("ambient_bgm_folder_uri")
        val LAYOUT_DENSITY = stringPreferencesKey("layout_density")
        val HERO_STAGE_MODE = stringPreferencesKey("hero_stage_mode")
        val CUSTOM_WALLPAPER_URI = stringPreferencesKey("custom_wallpaper_uri")
        val SAVE_FOLDER_ENTRIES_JSON = stringPreferencesKey("save_folder_entries_json")
        val BUNDLE_SAVES_WITH_BACKUP = booleanPreferencesKey("bundle_saves_with_backup")
        val IMMERSIVE_MODE_ENABLED = booleanPreferencesKey("immersive_mode_enabled")
    }

    val preferencesFlow: Flow<LauncherPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            val modeName = prefs[Keys.SCREEN_MODE]
            val parsedMode = ScreenModePreference.entries.firstOrNull { it.name == modeName }
                ?: ScreenModePreference.AUTO
            val themeName = prefs[Keys.THEME_PACK]
            val parsedTheme = ConsoleThemePack.entries.firstOrNull { it.name == themeName }
                ?: ConsoleThemePack.OBSIDIAN_GLASS
            val soundName = prefs[Keys.UI_SOUND_PACK]
            val parsedSound = UiSoundPack.entries.firstOrNull { it.name == soundName }
                ?: UiSoundPack.OBSIDIAN_TACTILE
            val densityName = prefs[Keys.LAYOUT_DENSITY]
            val parsedDensity = LayoutDensityPreset.entries.firstOrNull { it.name == densityName }
                ?: LayoutDensityPreset.BALANCED
            val heroName = prefs[Keys.HERO_STAGE_MODE]
            val parsedHero = HeroStageMode.entries.firstOrNull { it.name == heroName }
                ?: HeroStageMode.FULL
            val downloadTargetName = prefs[Keys.ROM_DOWNLOAD_TARGET]
            val parsedDownloadTarget = RomDownloadTarget.entries.firstOrNull { it.name == downloadTargetName }
                ?: RomDownloadTarget.INTERNAL

            LauncherPreferences(
                screenModePreference = parsedMode,
                swapDisplays = prefs[Keys.SWAP_DISPLAYS] ?: false,
                showLayoutPreviewPlaceholders = prefs[Keys.SHOW_PREVIEW_PLACEHOLDERS] ?: false,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                romRootFolderUri = prefs[Keys.ROM_ROOT_FOLDER_URI],
                secondaryRomFolderUri = prefs[Keys.SECONDARY_ROM_FOLDER_URI],
                romDownloadTarget = parsedDownloadTarget,
                artworkFolderUri = prefs[Keys.ARTWORK_FOLDER_URI],
                overlayPromptDismissed = prefs[Keys.OVERLAY_PROMPT_DISMISSED] ?: false,
                lastSeenVersionCode = prefs[Keys.LAST_SEEN_VERSION_CODE] ?: 0,
                lastSeenChangelogVersion = prefs[Keys.LAST_SEEN_CHANGELOG_VERSION] ?: "",
                includePrereleases = prefs[Keys.INCLUDE_PRERELEASES] ?: true,
                steamGridDbApiKey = prefs[Keys.STEAMGRIDDB_API_KEY] ?: "",
                lastRomScanEpochMs = prefs[Keys.LAST_ROM_SCAN_EPOCH_MS] ?: 0L,
                lastUpdateCheckEpochMs = prefs[Keys.LAST_UPDATE_CHECK_EPOCH_MS] ?: 0L,
                rommBaseUrl = prefs[Keys.ROMM_BASE_URL] ?: "",
                rommApiToken = prefs[Keys.ROMM_API_TOKEN] ?: "",
                lastRommSyncEpochMs = prefs[Keys.LAST_ROMM_SYNC_EPOCH_MS] ?: 0L,
                raUsername = prefs[Keys.RA_USERNAME] ?: "",
                raApiKey = prefs[Keys.RA_API_KEY] ?: "",
                lastRaSyncEpochMs = prefs[Keys.LAST_RA_SYNC_EPOCH_MS] ?: 0L,
                themePack = parsedTheme,
                uiSoundPack = parsedSound,
                uiSfxVolume = (prefs[Keys.UI_SFX_VOLUME] ?: 0.80f).coerceIn(0f, 1f),
                ambientBgmEnabled = prefs[Keys.AMBIENT_BGM_ENABLED] ?: false,
                ambientBgmVolume = (prefs[Keys.AMBIENT_BGM_VOLUME] ?: 0.35f).coerceIn(0f, 1f),
                ambientBgmFolderUri = prefs[Keys.AMBIENT_BGM_FOLDER_URI],
                layoutDensity = parsedDensity,
                heroStageMode = parsedHero,
                customWallpaperUri = prefs[Keys.CUSTOM_WALLPAPER_URI],
                saveFolderEntriesJson = prefs[Keys.SAVE_FOLDER_ENTRIES_JSON] ?: "[]",
                bundleSavesWithBackup = prefs[Keys.BUNDLE_SAVES_WITH_BACKUP] ?: true,
                immersiveModeEnabled = prefs[Keys.IMMERSIVE_MODE_ENABLED] ?: true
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

    suspend fun setShowLayoutPreviewPlaceholders(enabled: Boolean) {
        dataStore.edit { it[Keys.SHOW_PREVIEW_PLACEHOLDERS] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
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

    suspend fun setUiSoundPack(soundPack: UiSoundPack) {
        dataStore.edit { it[Keys.UI_SOUND_PACK] = soundPack.name }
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

    suspend fun setHeroStageMode(mode: HeroStageMode) {
        dataStore.edit { it[Keys.HERO_STAGE_MODE] = mode.name }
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
}
