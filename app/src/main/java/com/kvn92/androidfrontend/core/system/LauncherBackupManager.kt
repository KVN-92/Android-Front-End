package com.kvn92.androidfrontend.core.system

import android.content.Context
import android.net.Uri
import com.kvn92.androidfrontend.BuildConfig
import com.kvn92.androidfrontend.core.json.SimpleJson
import com.kvn92.androidfrontend.core.json.arr
import com.kvn92.androidfrontend.core.json.boolVal
import com.kvn92.androidfrontend.core.json.intVal
import com.kvn92.androidfrontend.core.json.longVal
import com.kvn92.androidfrontend.core.json.obj
import com.kvn92.androidfrontend.core.json.str
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.EmulatorProfileDao
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.dao.ShortcutDao
import com.kvn92.androidfrontend.data.local.entity.AppShortcutEntity
import com.kvn92.androidfrontend.data.model.ScreenModePreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

data class BackupPreferencesSnapshot(
    val screenMode: String,
    val swapDisplays: Boolean,
    val showPreviewPlaceholders: Boolean,
    val hapticsEnabled: Boolean,
    val includePrereleases: Boolean,
    val rommBaseUrl: String,
    val raUsername: String
)

data class BackupGameMetadata(
    val id: String,
    val consoleId: String,
    val title: String,
    val isFavorite: Boolean,
    val playTimeMinutes: Int,
    val lastPlayedEpochMs: Long?,
    val description: String,
    val releaseYear: Int?
)

data class BackupAppShortcut(
    val packageName: String,
    val activityName: String,
    val label: String,
    val isGame: Boolean,
    val isPinnedToHome: Boolean,
    val lastLaunchedEpochMs: Long?
)

data class LauncherBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtEpochMs: Long,
    val appVersionName: String,
    val preferences: BackupPreferencesSnapshot,
    val emulatorDefaults: Map<String, String>,
    val games: List<BackupGameMetadata>,
    val appShortcuts: List<BackupAppShortcut>
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

data class BackupExportSummary(
    val gameCount: Int,
    val emulatorDefaultCount: Int,
    val shortcutCount: Int
)

data class BackupRestoreSummary(
    val gamesUpdated: Int,
    val emulatorDefaultsRestored: Int,
    val shortcutsRestored: Int
)

/**
 * Pure Kotlin JSON encoder/decoder for launcher backups (zero Android imports).
 * Explicitly omits API keys and tokens (`rommApiToken`, `raApiKey`, `steamGridDbApiKey`).
 */
object LauncherBackupCodec {

    fun encode(payload: LauncherBackupPayload): String {
        val root = linkedMapOf<String, Any?>(
            "schemaVersion" to payload.schemaVersion,
            "exportedAtEpochMs" to payload.exportedAtEpochMs,
            "appVersionName" to payload.appVersionName,
            "preferences" to linkedMapOf<String, Any?>(
                "screenMode" to payload.preferences.screenMode,
                "swapDisplays" to payload.preferences.swapDisplays,
                "showPreviewPlaceholders" to payload.preferences.showPreviewPlaceholders,
                "hapticsEnabled" to payload.preferences.hapticsEnabled,
                "includePrereleases" to payload.preferences.includePrereleases,
                "rommBaseUrl" to payload.preferences.rommBaseUrl,
                "raUsername" to payload.preferences.raUsername
            ),
            "emulatorDefaults" to payload.emulatorDefaults,
            "games" to payload.games.map { game ->
                linkedMapOf<String, Any?>(
                    "id" to game.id,
                    "consoleId" to game.consoleId,
                    "title" to game.title,
                    "isFavorite" to game.isFavorite,
                    "playTimeMinutes" to game.playTimeMinutes,
                    "lastPlayedEpochMs" to game.lastPlayedEpochMs,
                    "description" to game.description,
                    "releaseYear" to game.releaseYear
                )
            },
            "appShortcuts" to payload.appShortcuts.map { shortcut ->
                linkedMapOf<String, Any?>(
                    "packageName" to shortcut.packageName,
                    "activityName" to shortcut.activityName,
                    "label" to shortcut.label,
                    "isGame" to shortcut.isGame,
                    "isPinnedToHome" to shortcut.isPinnedToHome,
                    "lastLaunchedEpochMs" to shortcut.lastLaunchedEpochMs
                )
            }
        )
        return SimpleJson.stringify(root, pretty = true)
    }

    @Suppress("UNCHECKED_CAST")
    fun decode(jsonText: String): Result<LauncherBackupPayload> = runCatching {
        val root = SimpleJson.parse(jsonText) as? Map<String, Any?>
            ?: error("Selected file is not a valid Console Front-End JSON backup.")

        val schemaVersion = root.intVal("schemaVersion")
            ?: error("Backup file is missing its schema version.")
        if (schemaVersion !in 1..LauncherBackupPayload.CURRENT_SCHEMA_VERSION) {
            error("Unsupported backup version ($schemaVersion).")
        }

        val prefsObj = root.obj("preferences")
            ?: error("Backup file is missing preferences data.")

        val preferences = BackupPreferencesSnapshot(
            screenMode = prefsObj.str("screenMode") ?: ScreenModePreference.AUTO.name,
            swapDisplays = prefsObj.boolVal("swapDisplays") ?: false,
            showPreviewPlaceholders = prefsObj.boolVal("showPreviewPlaceholders") ?: true,
            hapticsEnabled = prefsObj.boolVal("hapticsEnabled") ?: true,
            includePrereleases = prefsObj.boolVal("includePrereleases") ?: true,
            rommBaseUrl = prefsObj.str("rommBaseUrl").orEmpty(),
            raUsername = prefsObj.str("raUsername").orEmpty()
        )

        val emulatorDefaults = root.obj("emulatorDefaults")
            ?.entries
            ?.mapNotNull { (consoleId, profileId) ->
                val idStr = profileId as? String ?: return@mapNotNull null
                if (consoleId.isBlank() || idStr.isBlank()) null else consoleId to idStr
            }
            ?.toMap()
            .orEmpty()

        val games = root.arr("games").orEmpty().mapNotNull { entry ->
            val obj = entry as? Map<String, Any?> ?: return@mapNotNull null
            val id = obj.str("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val consoleId = obj.str("consoleId")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val title = obj.str("title").orEmpty()
            BackupGameMetadata(
                id = id,
                consoleId = consoleId,
                title = title,
                isFavorite = obj.boolVal("isFavorite") ?: false,
                playTimeMinutes = (obj.intVal("playTimeMinutes") ?: 0).coerceAtLeast(0),
                lastPlayedEpochMs = obj.longVal("lastPlayedEpochMs"),
                description = obj.str("description").orEmpty(),
                releaseYear = obj.intVal("releaseYear")
            )
        }

        val appShortcuts = root.arr("appShortcuts").orEmpty().mapNotNull { entry ->
            val obj = entry as? Map<String, Any?> ?: return@mapNotNull null
            val pkg = obj.str("packageName")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            BackupAppShortcut(
                packageName = pkg,
                activityName = obj.str("activityName").orEmpty(),
                label = obj.str("label").orEmpty().ifEmpty { pkg },
                isGame = obj.boolVal("isGame") ?: false,
                isPinnedToHome = obj.boolVal("isPinnedToHome") ?: false,
                lastLaunchedEpochMs = obj.longVal("lastLaunchedEpochMs")
            )
        }

        LauncherBackupPayload(
            schemaVersion = schemaVersion,
            exportedAtEpochMs = root.longVal("exportedAtEpochMs") ?: 0L,
            appVersionName = root.str("appVersionName").orEmpty(),
            preferences = preferences,
            emulatorDefaults = emulatorDefaults,
            games = games,
            appShortcuts = appShortcuts
        )
    }
}

/**
 * Exports and imports launcher settings, emulator defaults, pinned shortcuts,
 * and game favorites/play time using Android SAF document URIs.
 * Never exports secret API keys or tokens.
 */
class LauncherBackupManager(
    private val context: Context,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val gameDao: GameDao,
    private val emulatorProfileDao: EmulatorProfileDao,
    private val shortcutDao: ShortcutDao
) {
    suspend fun exportToUri(targetUri: Uri): Result<BackupExportSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val prefs = preferencesDataSource.preferencesFlow.first()
                val games = gameDao.getAllOnce()
                val profiles = emulatorProfileDao.getAllOnce()
                val shortcuts = shortcutDao.getAppShortcutsOnce()

                val emulatorDefaults = profiles
                    .filter { it.isDefault }
                    .associate { it.consoleId to it.id }

                val payload = LauncherBackupPayload(
                    exportedAtEpochMs = System.currentTimeMillis(),
                    appVersionName = BuildConfig.VERSION_NAME,
                    preferences = BackupPreferencesSnapshot(
                        screenMode = prefs.screenModePreference.name,
                        swapDisplays = prefs.swapDisplays,
                        showPreviewPlaceholders = prefs.showLayoutPreviewPlaceholders,
                        hapticsEnabled = prefs.hapticsEnabled,
                        includePrereleases = prefs.includePrereleases,
                        rommBaseUrl = prefs.rommBaseUrl,
                        raUsername = prefs.raUsername
                    ),
                    emulatorDefaults = emulatorDefaults,
                    games = games.map { game ->
                        BackupGameMetadata(
                            id = game.id,
                            consoleId = game.consoleId,
                            title = game.title,
                            isFavorite = game.isFavorite,
                            playTimeMinutes = game.playTimeMinutes,
                            lastPlayedEpochMs = game.lastPlayedEpochMs,
                            description = game.description,
                            releaseYear = game.releaseYear
                        )
                    },
                    appShortcuts = shortcuts.map { shortcut ->
                        BackupAppShortcut(
                            packageName = shortcut.packageName,
                            activityName = shortcut.activityName,
                            label = shortcut.label,
                            isGame = shortcut.isGame,
                            isPinnedToHome = shortcut.isPinnedToHome,
                            lastLaunchedEpochMs = shortcut.lastLaunchedEpochMs
                        )
                    }
                )

                val json = LauncherBackupCodec.encode(payload)
                context.contentResolver.openOutputStream(targetUri)?.use { output ->
                    output.write(json.toByteArray(Charsets.UTF_8))
                    output.flush()
                } ?: error("Could not write backup file to the selected location.")

                BackupExportSummary(
                    gameCount = payload.games.size,
                    emulatorDefaultCount = payload.emulatorDefaults.size,
                    shortcutCount = payload.appShortcuts.size
                )
            }
        }

    suspend fun restoreFromUri(sourceUri: Uri): Result<BackupRestoreSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val jsonText = context.contentResolver.openInputStream(sourceUri)?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    ?: error("Could not read the selected backup file.")

                val payload = LauncherBackupCodec.decode(jsonText).getOrThrow()

                // Restore non-secret preferences without overwriting saved API keys or tokens.
                val existingPrefs = preferencesDataSource.preferencesFlow.first()
                val restoredMode = ScreenModePreference.entries.firstOrNull {
                    it.name == payload.preferences.screenMode
                } ?: existingPrefs.screenModePreference
                preferencesDataSource.setScreenModePreference(restoredMode)
                preferencesDataSource.setSwapDisplays(payload.preferences.swapDisplays)
                preferencesDataSource.setShowLayoutPreviewPlaceholders(payload.preferences.showPreviewPlaceholders)
                preferencesDataSource.setHapticsEnabled(payload.preferences.hapticsEnabled)
                preferencesDataSource.setIncludePrereleases(payload.preferences.includePrereleases)
                if (existingPrefs.rommBaseUrl.isBlank() && payload.preferences.rommBaseUrl.isNotBlank()) {
                    preferencesDataSource.setRommConfig(payload.preferences.rommBaseUrl, existingPrefs.rommApiToken)
                }
                if (existingPrefs.raUsername.isBlank() && payload.preferences.raUsername.isNotBlank()) {
                    preferencesDataSource.setRetroAchievementsConfig(payload.preferences.raUsername, existingPrefs.raApiKey)
                }

                // Restore emulator defaults only for profile IDs that exist in the catalog.
                val existingProfilesByConsole = emulatorProfileDao.getAllOnce().groupBy { it.consoleId }
                var emuRestored = 0
                for ((consoleId, profileId) in payload.emulatorDefaults) {
                    val exists = existingProfilesByConsole[consoleId].orEmpty().any { it.id == profileId }
                    if (exists) {
                        emulatorProfileDao.setDefaultForConsole(consoleId, profileId)
                        emuRestored++
                    }
                }

                // Restore app shortcuts / Home pins.
                if (payload.appShortcuts.isNotEmpty()) {
                    shortcutDao.upsertAppShortcuts(
                        payload.appShortcuts.map { item ->
                            AppShortcutEntity(
                                packageName = item.packageName,
                                activityName = item.activityName,
                                label = item.label,
                                isGame = item.isGame,
                                isPinnedToHome = item.isPinnedToHome,
                                lastLaunchedEpochMs = item.lastLaunchedEpochMs
                            )
                        }
                    )
                }

                // Restore game favorites, play time, and last-played timestamps on matching games.
                val existingGames = gameDao.getAllOnce()
                val existingById = existingGames.associateBy { it.id }
                val existingByConsoleTitle = existingGames.associateBy {
                    "${it.consoleId}:${normalizeKey(it.title)}"
                }
                var gamesUpdated = 0
                for (backupGame in payload.games) {
                    val match = existingById[backupGame.id]
                        ?: existingByConsoleTitle["${backupGame.consoleId}:${normalizeKey(backupGame.title)}"]
                        ?: continue
                    gameDao.restoreUserProgress(
                        gameId = match.id,
                        isFavorite = backupGame.isFavorite,
                        playTimeMinutes = maxOf(match.playTimeMinutes, backupGame.playTimeMinutes),
                        lastPlayedEpochMs = listOfNotNull(match.lastPlayedEpochMs, backupGame.lastPlayedEpochMs).maxOrNull()
                    )
                    gamesUpdated++
                }

                BackupRestoreSummary(
                    gamesUpdated = gamesUpdated,
                    emulatorDefaultsRestored = emuRestored,
                    shortcutsRestored = payload.appShortcuts.size
                )
            }
        }

    private fun normalizeKey(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9]"), "")
}
