package com.kvn92.androidfrontend.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kvn92.androidfrontend.data.model.ScreenModePreference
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
    val showLayoutPreviewPlaceholders: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val romRootFolderUri: String? = null,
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
    val lastRaSyncEpochMs: Long = 0L
)

class LauncherPreferencesDataSource(context: Context) {
    private val dataStore = context.applicationContext.launcherDataStore

    private object Keys {
        val SCREEN_MODE = stringPreferencesKey("screen_mode_preference")
        val SWAP_DISPLAYS = booleanPreferencesKey("swap_displays")
        val SHOW_PREVIEW_PLACEHOLDERS = booleanPreferencesKey("show_layout_preview_placeholders")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val ROM_ROOT_FOLDER_URI = stringPreferencesKey("rom_root_folder_uri")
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
    }

    val preferencesFlow: Flow<LauncherPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            val modeName = prefs[Keys.SCREEN_MODE]
            val parsedMode = ScreenModePreference.entries.firstOrNull { it.name == modeName }
                ?: ScreenModePreference.AUTO

            LauncherPreferences(
                screenModePreference = parsedMode,
                swapDisplays = prefs[Keys.SWAP_DISPLAYS] ?: false,
                showLayoutPreviewPlaceholders = prefs[Keys.SHOW_PREVIEW_PLACEHOLDERS] ?: true,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                romRootFolderUri = prefs[Keys.ROM_ROOT_FOLDER_URI],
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
                lastRaSyncEpochMs = prefs[Keys.LAST_RA_SYNC_EPOCH_MS] ?: 0L
            )
        }

    suspend fun setScreenModePreference(mode: ScreenModePreference) {
        dataStore.edit { it[Keys.SCREEN_MODE] = mode.name }
    }

    suspend fun setSwapDisplays(enabled: Boolean) {
        dataStore.edit { it[Keys.SWAP_DISPLAYS] = enabled }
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
}
