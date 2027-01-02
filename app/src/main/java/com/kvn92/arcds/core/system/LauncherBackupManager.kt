package com.kvn92.arcds.core.system

import android.content.Context
import android.net.Uri
import com.kvn92.arcds.BuildConfig
import com.kvn92.arcds.core.json.SimpleJson
import com.kvn92.arcds.core.json.arr
import com.kvn92.arcds.core.json.boolVal
import com.kvn92.arcds.core.json.doubleVal
import com.kvn92.arcds.core.json.intVal
import com.kvn92.arcds.core.json.longVal
import com.kvn92.arcds.core.json.obj
import com.kvn92.arcds.core.json.str
import com.kvn92.arcds.data.local.LauncherPreferencesDataSource
import com.kvn92.arcds.data.local.dao.CollectionDao
import com.kvn92.arcds.data.local.dao.EmulatorProfileDao
import com.kvn92.arcds.data.local.dao.GameDao
import com.kvn92.arcds.data.local.dao.ShortcutDao
import com.kvn92.arcds.data.local.entity.AppShortcutEntity
import com.kvn92.arcds.data.local.entity.CollectionEntity
import com.kvn92.arcds.data.local.entity.CollectionItemEntity
import com.kvn92.arcds.data.local.entity.EmulatorProfileEntity
import com.kvn92.arcds.data.model.AnimatedBackgroundStyle
import com.kvn92.arcds.data.model.AppLaunchScreen
import com.kvn92.arcds.data.model.BackgroundMotionMode
import com.kvn92.arcds.data.model.ButtonGlyphStyle
import com.kvn92.arcds.data.model.CompanionGameDimMode
import com.kvn92.arcds.data.model.ConsoleLogoVariant
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.FloatingPromptMode
import com.kvn92.arcds.data.model.GamePlayStatus
import com.kvn92.arcds.data.model.LayoutDensityPreset
import com.kvn92.arcds.data.model.RomDownloadTarget
import com.kvn92.arcds.data.model.RommAuthMode
import com.kvn92.arcds.data.model.ScreenModePreference
import com.kvn92.arcds.data.model.CarouselCustomizationConfig
import com.kvn92.arcds.data.model.LibraryDisplayDensity
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.data.model.LibraryScreenScope
import com.kvn92.arcds.data.model.LibraryViewMode
import com.kvn92.arcds.data.model.UiSoundPack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

data class BackupPreferencesSnapshot(
    val screenMode: String,
    val swapDisplays: Boolean,
    val showPreviewPlaceholders: Boolean = false,
    val hapticsEnabled: Boolean,
    val hapticsIntensity: Float = 0.70f,
    val includePrereleases: Boolean,
    val rommBaseUrl: String,
    val rommUsername: String = "",
    val rommAuthMode: String = RommAuthMode.ACCOUNT.name,
    val raUsername: String,
    val themePack: String = ConsoleThemePack.DARK.name,
    val animatedBackground: String = AnimatedBackgroundStyle.DUAL_SPOTLIGHTS.name,
    val backgroundMotionMode: String = BackgroundMotionMode.ANIMATED.name,
    val consoleLogoVariant: String = ConsoleLogoVariant.AUTO.name,
    val uiSoundPack: String = UiSoundPack.OBSIDIAN_TACTILE.name,
    val uiSfxVolume: Float = 0.80f,
    val ambientBgmEnabled: Boolean = false,
    val ambientBgmVolume: Float = 0.35f,
    val layoutDensity: String = LayoutDensityPreset.BALANCED.name,
    val heroStageMode: String = "FULL",
    val bundleSavesWithBackup: Boolean = true,
    val immersiveModeEnabled: Boolean = true,
    val romDownloadTarget: String = RomDownloadTarget.INTERNAL.name,
    val defaultAppLaunchScreen: String = AppLaunchScreen.TOP_PRIMARY.name,
    val defaultEmulatorLaunchScreen: String = AppLaunchScreen.TOP_PRIMARY.name,
    val companionGameDimMode: String = CompanionGameDimMode.COMPANION_VIEW.name,
    val buttonGlyphStyle: String = ButtonGlyphStyle.AYN.name,
    val swapFaceButtons: Boolean = false,
    val screenScraperUsername: String = "",
    val reduceMotion: Boolean = false,
    val keyboardDualThumbMode: Boolean = false,
    val showFloatingPrompts: Boolean = true,
    val floatingPromptMode: String = if (showFloatingPrompts) FloatingPromptMode.AUTO_HIDE.name else FloatingPromptMode.OFF.name,
    val showLibraryAllFolder: Boolean = true,
    val showLibraryRecentFolder: Boolean = true,
    val showLibraryFavouritesFolder: Boolean = true,
    val optimizationProfileMode: String? = null,
    val seamlessAutoCloseEmulatorsOnSwitch: Boolean? = null,
    val singleScreenCarouselConfigJson: String? = null,
    val dualScreenCarouselConfigJson: String? = null,
    val customCarouselSlot1Json: String? = null,
    val customCarouselSlot2Json: String? = null,
    val customCarouselSlot3Json: String? = null,
    val singleScreenConsoleConfigJson: String? = null,
    val dualScreenConsoleConfigJson: String? = null,
    val singleScreenGamesConfigJson: String? = null,
    val dualScreenGamesConfigJson: String? = null,
    val gamesPerConsoleOverridesJson: String? = null,
    val customConsoleSlot1Json: String? = null,
    val customConsoleSlot2Json: String? = null,
    val customConsoleSlot3Json: String? = null,
    val customGamesSlot1Json: String? = null,
    val customGamesSlot2Json: String? = null,
    val customGamesSlot3Json: String? = null,
    val consoleViewMode: String? = null,
    val consoleGridDensity: String? = null,
    val consoleListDensity: String? = null,
    val consoleSortOrder: String? = null,
    val prefer3dBoxArt: Boolean? = null,
    val gamesViewMode: String? = null,
    val gamesGridDensity: String? = null,
    val gamesListDensity: String? = null,
    val gamesBookshelfDensity: String? = null,
    val launchBoxScraperConfigJson: String? = null
)

data class BackupGameMetadata(
    val id: String,
    val consoleId: String,
    val title: String,
    val isFavorite: Boolean,
    val playTimeMinutes: Int,
    val lastPlayedEpochMs: Long?,
    val description: String,
    val releaseYear: Int?,
    val customTitle: String? = null,
    val isHidden: Boolean = false,
    val overrideEmulatorProfileId: String? = null,
    val overrideRetroArchCore: String? = null,
    val raGameIdOverride: String? = null,
    val notes: String = "",
    val playStatus: String = GamePlayStatus.NONE.name,
    val developer: String? = null,
    val publisher: String? = null,
    val genre: String? = null,
    val players: String? = null,
    val rating: Float? = null
)

data class BackupAppShortcut(
    val packageName: String,
    val activityName: String,
    val label: String,
    val isGame: Boolean,
    val isPinnedToHome: Boolean,
    val lastLaunchedEpochMs: Long?,
    val playTimeMinutes: Int = 0,
    val preferredLaunchScreen: String? = null
)

data class BackupCollection(
    val id: String,
    val name: String,
    val isPinnedToHome: Boolean,
    val createdAtEpochMs: Long,
    val itemKeys: List<String>
)

data class BackupCustomEmulator(
    val id: String,
    val consoleId: String,
    val displayName: String,
    val packageName: String,
    val activityName: String?,
    val launchAction: String,
    val extraArgsJson: String,
    val isDefault: Boolean
)

data class LauncherBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtEpochMs: Long,
    val appVersionName: String,
    val preferences: BackupPreferencesSnapshot,
    val emulatorDefaults: Map<String, String>,
    val games: List<BackupGameMetadata>,
    val appShortcuts: List<BackupAppShortcut>,
    val collections: List<BackupCollection> = emptyList(),
    val customEmulators: List<BackupCustomEmulator> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

data class BackupExportSummary(
    val gameCount: Int,
    val emulatorDefaultCount: Int,
    val shortcutCount: Int,
    val collectionCount: Int = 0
)

data class BackupRestoreSummary(
    val gamesUpdated: Int,
    val emulatorDefaultsRestored: Int,
    val shortcutsRestored: Int,
    val collectionsRestored: Int = 0,
    val customEmulatorsRestored: Int = 0
)

/**
 * Pure Kotlin JSON encoder/decoder for launcher backups (zero Android imports).
 * Supports schema v1 & v2 on decode; explicitly omits API keys and tokens.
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
                "hapticsIntensity" to payload.preferences.hapticsIntensity.toDouble(),
                "includePrereleases" to payload.preferences.includePrereleases,
                "rommBaseUrl" to payload.preferences.rommBaseUrl,
                "rommUsername" to payload.preferences.rommUsername,
                "rommAuthMode" to payload.preferences.rommAuthMode,
                "raUsername" to payload.preferences.raUsername,
                "themePack" to payload.preferences.themePack,
                "animatedBackground" to payload.preferences.animatedBackground,
                "backgroundMotionMode" to payload.preferences.backgroundMotionMode,
                "consoleLogoVariant" to payload.preferences.consoleLogoVariant,
                "uiSoundPack" to payload.preferences.uiSoundPack,
                "uiSfxVolume" to payload.preferences.uiSfxVolume.toDouble(),
                "ambientBgmEnabled" to payload.preferences.ambientBgmEnabled,
                "ambientBgmVolume" to payload.preferences.ambientBgmVolume.toDouble(),
                "layoutDensity" to payload.preferences.layoutDensity,
                "heroStageMode" to payload.preferences.heroStageMode,
                "bundleSavesWithBackup" to payload.preferences.bundleSavesWithBackup,
                "immersiveModeEnabled" to payload.preferences.immersiveModeEnabled,
                "romDownloadTarget" to payload.preferences.romDownloadTarget,
                "defaultAppLaunchScreen" to payload.preferences.defaultAppLaunchScreen,
                "defaultEmulatorLaunchScreen" to payload.preferences.defaultEmulatorLaunchScreen,
                "companionGameDimMode" to payload.preferences.companionGameDimMode,
                "buttonGlyphStyle" to payload.preferences.buttonGlyphStyle,
                "swapFaceButtons" to payload.preferences.swapFaceButtons,
                "screenScraperUsername" to payload.preferences.screenScraperUsername,
                "reduceMotion" to payload.preferences.reduceMotion,
                "keyboardDualThumbMode" to payload.preferences.keyboardDualThumbMode,
                "showFloatingPrompts" to payload.preferences.showFloatingPrompts,
                "floatingPromptMode" to payload.preferences.floatingPromptMode,
                "showLibraryAllFolder" to payload.preferences.showLibraryAllFolder,
                "showLibraryRecentFolder" to payload.preferences.showLibraryRecentFolder,
                "showLibraryFavouritesFolder" to payload.preferences.showLibraryFavouritesFolder,
                "optimizationProfileMode" to payload.preferences.optimizationProfileMode,
                "seamlessAutoCloseEmulatorsOnSwitch" to payload.preferences.seamlessAutoCloseEmulatorsOnSwitch,
                "singleScreenCarouselConfigJson" to payload.preferences.singleScreenCarouselConfigJson,
                "dualScreenCarouselConfigJson" to payload.preferences.dualScreenCarouselConfigJson,
                "customCarouselSlot1Json" to payload.preferences.customCarouselSlot1Json,
                "customCarouselSlot2Json" to payload.preferences.customCarouselSlot2Json,
                "customCarouselSlot3Json" to payload.preferences.customCarouselSlot3Json,
                "singleScreenConsoleConfigJson" to payload.preferences.singleScreenConsoleConfigJson,
                "dualScreenConsoleConfigJson" to payload.preferences.dualScreenConsoleConfigJson,
                "singleScreenGamesConfigJson" to payload.preferences.singleScreenGamesConfigJson,
                "dualScreenGamesConfigJson" to payload.preferences.dualScreenGamesConfigJson,
                "gamesPerConsoleOverridesJson" to payload.preferences.gamesPerConsoleOverridesJson,
                "customConsoleSlot1Json" to payload.preferences.customConsoleSlot1Json,
                "customConsoleSlot2Json" to payload.preferences.customConsoleSlot2Json,
                "customConsoleSlot3Json" to payload.preferences.customConsoleSlot3Json,
                "customGamesSlot1Json" to payload.preferences.customGamesSlot1Json,
                "customGamesSlot2Json" to payload.preferences.customGamesSlot2Json,
                "customGamesSlot3Json" to payload.preferences.customGamesSlot3Json,
                "consoleViewMode" to payload.preferences.consoleViewMode,
                "consoleGridDensity" to payload.preferences.consoleGridDensity,
                "consoleListDensity" to payload.preferences.consoleListDensity,
                "consoleSortOrder" to payload.preferences.consoleSortOrder,
                "prefer3dBoxArt" to payload.preferences.prefer3dBoxArt,
                "gamesViewMode" to payload.preferences.gamesViewMode,
                "gamesGridDensity" to payload.preferences.gamesGridDensity,
                "gamesListDensity" to payload.preferences.gamesListDensity,
                "gamesBookshelfDensity" to payload.preferences.gamesBookshelfDensity,
                "launchBoxScraperConfigJson" to payload.preferences.launchBoxScraperConfigJson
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
                    "releaseYear" to game.releaseYear,
                    "customTitle" to game.customTitle,
                    "isHidden" to game.isHidden,
                    "overrideEmulatorProfileId" to game.overrideEmulatorProfileId,
                    "overrideRetroArchCore" to game.overrideRetroArchCore,
                    "raGameIdOverride" to game.raGameIdOverride,
                    "notes" to game.notes,
                    "playStatus" to game.playStatus,
                    "developer" to game.developer,
                    "publisher" to game.publisher,
                    "genre" to game.genre,
                    "players" to game.players,
                    "rating" to game.rating?.toDouble()
                )
            },
            "appShortcuts" to payload.appShortcuts.map { shortcut ->
                linkedMapOf<String, Any?>(
                    "packageName" to shortcut.packageName,
                    "activityName" to shortcut.activityName,
                    "label" to shortcut.label,
                    "isGame" to shortcut.isGame,
                    "isPinnedToHome" to shortcut.isPinnedToHome,
                    "lastLaunchedEpochMs" to shortcut.lastLaunchedEpochMs,
                    "playTimeMinutes" to shortcut.playTimeMinutes,
                    "preferredLaunchScreen" to shortcut.preferredLaunchScreen
                )
            },
            "collections" to payload.collections.map { col ->
                linkedMapOf<String, Any?>(
                    "id" to col.id,
                    "name" to col.name,
                    "isPinnedToHome" to col.isPinnedToHome,
                    "createdAtEpochMs" to col.createdAtEpochMs,
                    "itemKeys" to col.itemKeys
                )
            },
            "customEmulators" to payload.customEmulators.map { emu ->
                linkedMapOf<String, Any?>(
                    "id" to emu.id,
                    "consoleId" to emu.consoleId,
                    "displayName" to emu.displayName,
                    "packageName" to emu.packageName,
                    "activityName" to emu.activityName,
                    "launchAction" to emu.launchAction,
                    "extraArgsJson" to emu.extraArgsJson,
                    "isDefault" to emu.isDefault
                )
            }
        )
        return SimpleJson.stringify(root, pretty = true)
    }

    @Suppress("UNCHECKED_CAST")
    fun decode(jsonText: String): Result<LauncherBackupPayload> = runCatching {
        val root = SimpleJson.parse(jsonText) as? Map<String, Any?>
            ?: error("Selected file is not a valid ArcDS JSON backup.")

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
            showPreviewPlaceholders = prefsObj.boolVal("showPreviewPlaceholders") ?: false,
            hapticsEnabled = prefsObj.boolVal("hapticsEnabled") ?: true,
            hapticsIntensity = (prefsObj.doubleVal("hapticsIntensity")?.toFloat() ?: 0.70f).coerceIn(0f, 1f),
            includePrereleases = prefsObj.boolVal("includePrereleases") ?: true,
            rommBaseUrl = prefsObj.str("rommBaseUrl").orEmpty(),
            rommUsername = prefsObj.str("rommUsername").orEmpty(),
            rommAuthMode = RommAuthMode.entries.firstOrNull { it.name == prefsObj.str("rommAuthMode") }?.name
                ?: RommAuthMode.ACCOUNT.name,
            raUsername = prefsObj.str("raUsername").orEmpty(),
            themePack = ConsoleThemePack.fromStored(prefsObj.str("themePack")).name,
            animatedBackground = AnimatedBackgroundStyle.fromStored(prefsObj.str("animatedBackground")).name,
            backgroundMotionMode = BackgroundMotionMode.fromStored(prefsObj.str("backgroundMotionMode")).name,
            consoleLogoVariant = ConsoleLogoVariant.fromStored(prefsObj.str("consoleLogoVariant")).name,
            uiSoundPack = prefsObj.str("uiSoundPack") ?: UiSoundPack.OBSIDIAN_TACTILE.name,
            uiSfxVolume = (prefsObj.doubleVal("uiSfxVolume")?.toFloat() ?: 0.80f).coerceIn(0f, 1f),
            ambientBgmEnabled = prefsObj.boolVal("ambientBgmEnabled") ?: false,
            ambientBgmVolume = (prefsObj.doubleVal("ambientBgmVolume")?.toFloat() ?: 0.35f).coerceIn(0f, 1f),
            layoutDensity = prefsObj.str("layoutDensity") ?: LayoutDensityPreset.BALANCED.name,
            heroStageMode = prefsObj.str("heroStageMode") ?: "FULL",
            bundleSavesWithBackup = prefsObj.boolVal("bundleSavesWithBackup") ?: true,
            immersiveModeEnabled = prefsObj.boolVal("immersiveModeEnabled") ?: true,
            romDownloadTarget = prefsObj.str("romDownloadTarget") ?: RomDownloadTarget.INTERNAL.name,
            defaultAppLaunchScreen = prefsObj.str("defaultAppLaunchScreen") ?: AppLaunchScreen.TOP_PRIMARY.name,
            defaultEmulatorLaunchScreen = prefsObj.str("defaultEmulatorLaunchScreen") ?: AppLaunchScreen.TOP_PRIMARY.name,
            companionGameDimMode = CompanionGameDimMode.fromStored(prefsObj.str("companionGameDimMode")).name,
            buttonGlyphStyle = ButtonGlyphStyle.entries.firstOrNull { it.name == prefsObj.str("buttonGlyphStyle") }?.name
                ?: ButtonGlyphStyle.AYN.name,
            swapFaceButtons = prefsObj.boolVal("swapFaceButtons") ?: false,
            screenScraperUsername = prefsObj.str("screenScraperUsername").orEmpty(),
            reduceMotion = prefsObj.boolVal("reduceMotion") ?: false,
            keyboardDualThumbMode = prefsObj.boolVal("keyboardDualThumbMode") ?: false,
            showFloatingPrompts = FloatingPromptMode.fromStored(
                name = prefsObj.str("floatingPromptMode"),
                legacyEnabled = prefsObj.boolVal("showFloatingPrompts")
            ).enabled,
            floatingPromptMode = FloatingPromptMode.fromStored(
                name = prefsObj.str("floatingPromptMode"),
                legacyEnabled = prefsObj.boolVal("showFloatingPrompts")
            ).name,
            showLibraryAllFolder = prefsObj.boolVal("showLibraryAllFolder") ?: true,
            showLibraryRecentFolder = prefsObj.boolVal("showLibraryRecentFolder") ?: true,
            showLibraryFavouritesFolder = prefsObj.boolVal("showLibraryFavouritesFolder") ?: true,
            optimizationProfileMode = prefsObj.str("optimizationProfileMode"),
            seamlessAutoCloseEmulatorsOnSwitch = prefsObj.boolVal("seamlessAutoCloseEmulatorsOnSwitch"),
            singleScreenCarouselConfigJson = prefsObj.str("singleScreenCarouselConfigJson"),
            dualScreenCarouselConfigJson = prefsObj.str("dualScreenCarouselConfigJson"),
            customCarouselSlot1Json = prefsObj.str("customCarouselSlot1Json"),
            customCarouselSlot2Json = prefsObj.str("customCarouselSlot2Json"),
            customCarouselSlot3Json = prefsObj.str("customCarouselSlot3Json"),
            singleScreenConsoleConfigJson = prefsObj.str("singleScreenConsoleConfigJson"),
            dualScreenConsoleConfigJson = prefsObj.str("dualScreenConsoleConfigJson"),
            singleScreenGamesConfigJson = prefsObj.str("singleScreenGamesConfigJson"),
            dualScreenGamesConfigJson = prefsObj.str("dualScreenGamesConfigJson"),
            gamesPerConsoleOverridesJson = prefsObj.str("gamesPerConsoleOverridesJson"),
            customConsoleSlot1Json = prefsObj.str("customConsoleSlot1Json"),
            customConsoleSlot2Json = prefsObj.str("customConsoleSlot2Json"),
            customConsoleSlot3Json = prefsObj.str("customConsoleSlot3Json"),
            customGamesSlot1Json = prefsObj.str("customGamesSlot1Json"),
            customGamesSlot2Json = prefsObj.str("customGamesSlot2Json"),
            customGamesSlot3Json = prefsObj.str("customGamesSlot3Json"),
            consoleViewMode = prefsObj.str("consoleViewMode"),
            consoleGridDensity = prefsObj.str("consoleGridDensity"),
            consoleListDensity = prefsObj.str("consoleListDensity"),
            consoleSortOrder = prefsObj.str("consoleSortOrder"),
            prefer3dBoxArt = prefsObj["prefer3dBoxArt"] as? Boolean,
            gamesViewMode = prefsObj.str("gamesViewMode"),
            gamesGridDensity = prefsObj.str("gamesGridDensity"),
            gamesListDensity = prefsObj.str("gamesListDensity"),
            gamesBookshelfDensity = prefsObj.str("gamesBookshelfDensity"),
            launchBoxScraperConfigJson = prefsObj.str("launchBoxScraperConfigJson")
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
                releaseYear = obj.intVal("releaseYear"),
                customTitle = obj.str("customTitle")?.takeIf { it.isNotBlank() },
                isHidden = obj.boolVal("isHidden") ?: false,
                overrideEmulatorProfileId = obj.str("overrideEmulatorProfileId")?.takeIf { it.isNotBlank() },
                overrideRetroArchCore = obj.str("overrideRetroArchCore")?.takeIf { it.isNotBlank() },
                raGameIdOverride = obj.str("raGameIdOverride")?.takeIf { it.isNotBlank() },
                notes = obj.str("notes").orEmpty(),
                playStatus = GamePlayStatus.fromStored(obj.str("playStatus")).name,
                developer = obj.str("developer")?.takeIf { it.isNotBlank() },
                publisher = obj.str("publisher")?.takeIf { it.isNotBlank() },
                genre = obj.str("genre")?.takeIf { it.isNotBlank() },
                players = obj.str("players")?.takeIf { it.isNotBlank() },
                rating = obj.doubleVal("rating")?.toFloat()?.coerceIn(0f, 5f)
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
                lastLaunchedEpochMs = obj.longVal("lastLaunchedEpochMs"),
                playTimeMinutes = (obj.intVal("playTimeMinutes") ?: 0).coerceAtLeast(0),
                preferredLaunchScreen = obj.str("preferredLaunchScreen")?.takeIf { it.isNotBlank() }
            )
        }

        val collections = root.arr("collections").orEmpty().mapNotNull { entry ->
            val obj = entry as? Map<String, Any?> ?: return@mapNotNull null
            val id = obj.str("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val name = obj.str("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val itemKeys = obj.arr("itemKeys").orEmpty().mapNotNull { it?.toString()?.takeIf(String::isNotBlank) }
            BackupCollection(
                id = id,
                name = name,
                isPinnedToHome = obj.boolVal("isPinnedToHome") ?: false,
                createdAtEpochMs = obj.longVal("createdAtEpochMs") ?: 0L,
                itemKeys = itemKeys
            )
        }

        val customEmulators = root.arr("customEmulators").orEmpty().mapNotNull { entry ->
            val obj = entry as? Map<String, Any?> ?: return@mapNotNull null
            val id = obj.str("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val consoleId = obj.str("consoleId")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val pkg = obj.str("packageName")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            BackupCustomEmulator(
                id = id,
                consoleId = consoleId,
                displayName = obj.str("displayName").orEmpty().ifEmpty { pkg },
                packageName = pkg,
                activityName = obj.str("activityName")?.takeIf { it.isNotBlank() },
                launchAction = obj.str("launchAction").orEmpty().ifEmpty { "android.intent.action.VIEW" },
                extraArgsJson = obj.str("extraArgsJson").orEmpty().ifEmpty { "{}" },
                isDefault = obj.boolVal("isDefault") ?: false
            )
        }

        LauncherBackupPayload(
            schemaVersion = schemaVersion,
            exportedAtEpochMs = root.longVal("exportedAtEpochMs") ?: 0L,
            appVersionName = root.str("appVersionName").orEmpty(),
            preferences = preferences,
            emulatorDefaults = emulatorDefaults,
            games = games,
            appShortcuts = appShortcuts,
            collections = collections,
            customEmulators = customEmulators
        )
    }
}

/**
 * Exports and imports launcher settings, emulator defaults, custom emulators,
 * collections, pinned shortcuts, and game metadata using Android SAF document URIs.
 * Never exports secret API keys or tokens.
 */
class LauncherBackupManager(
    private val context: Context,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val gameDao: GameDao,
    private val emulatorProfileDao: EmulatorProfileDao,
    private val shortcutDao: ShortcutDao,
    private val collectionDao: CollectionDao
) {
    suspend fun buildBackupJsonString(): String = withContext(Dispatchers.IO) {
        LauncherBackupCodec.encode(buildPayload().first)
    }

    suspend fun exportToUri(targetUri: Uri): Result<BackupExportSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (payload, summary) = buildPayload()
                val json = LauncherBackupCodec.encode(payload)
                context.contentResolver.openOutputStream(targetUri)?.use { output ->
                    output.write(json.toByteArray(Charsets.UTF_8))
                    output.flush()
                } ?: error("Could not write backup file to the selected location.")
                summary
            }
        }

    suspend fun exportToFile(targetFile: File): Result<BackupExportSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                targetFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
                val (payload, summary) = buildPayload()
                val json = LauncherBackupCodec.encode(payload)
                targetFile.writeText(json, Charsets.UTF_8)
                summary
            }
        }

    suspend fun inspectBackupUri(sourceUri: Uri): Result<LauncherBackupPayload> =
        withContext(Dispatchers.IO) {
            runCatching {
                val jsonText = context.contentResolver.openInputStream(sourceUri)?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    ?: error("Could not read the selected backup file.")
                LauncherBackupCodec.decode(jsonText).getOrThrow()
            }
        }

    suspend fun restoreFromUri(sourceUri: Uri): Result<BackupRestoreSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val jsonText = context.contentResolver.openInputStream(sourceUri)?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    ?: error("Could not read the selected backup file.")
                restoreFromJsonString(jsonText).getOrThrow()
            }
        }

    suspend fun restoreFromJsonString(jsonText: String): Result<BackupRestoreSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = LauncherBackupCodec.decode(jsonText).getOrThrow()

                // Restore non-secret preferences without overwriting saved API keys or tokens.
                val existingPrefs = preferencesDataSource.preferencesFlow.first()
                val restoredMode = ScreenModePreference.entries.firstOrNull {
                    it.name == payload.preferences.screenMode
                } ?: existingPrefs.screenModePreference
                val restoredTheme = ConsoleThemePack.fromStored(payload.preferences.themePack)
                val restoredSound = UiSoundPack.entries.firstOrNull {
                    it.name == payload.preferences.uiSoundPack
                } ?: existingPrefs.uiSoundPack
                val restoredDensity = LayoutDensityPreset.entries.firstOrNull {
                    it.name == payload.preferences.layoutDensity
                } ?: existingPrefs.layoutDensity

                preferencesDataSource.setScreenModePreference(restoredMode)
                preferencesDataSource.setSwapDisplays(payload.preferences.swapDisplays)
                preferencesDataSource.setHapticsEnabled(payload.preferences.hapticsEnabled)
                preferencesDataSource.setHapticsIntensity(payload.preferences.hapticsIntensity)
                preferencesDataSource.setIncludePrereleases(payload.preferences.includePrereleases)
                preferencesDataSource.setThemePack(restoredTheme)
                val restoredBg = AnimatedBackgroundStyle.fromStored(payload.preferences.animatedBackground)
                preferencesDataSource.setAnimatedBackground(restoredBg)
                val restoredMotion = BackgroundMotionMode.fromStored(payload.preferences.backgroundMotionMode)
                preferencesDataSource.setBackgroundMotionMode(restoredMotion)
                val restoredLogoVariant = ConsoleLogoVariant.fromStored(payload.preferences.consoleLogoVariant)
                preferencesDataSource.setConsoleLogoVariant(restoredLogoVariant)
                val restoredSingleCarousel = payload.preferences.singleScreenCarouselConfigJson
                    ?.let { CarouselCustomizationConfig.fromJson(it) }
                    ?: existingPrefs.singleScreenCarouselConfig
                val restoredDualCarousel = payload.preferences.dualScreenCarouselConfigJson
                    ?.let { CarouselCustomizationConfig.fromJson(it) }
                    ?: existingPrefs.dualScreenCarouselConfig
                preferencesDataSource.setCarouselConfigs(restoredSingleCarousel, restoredDualCarousel)
                val restoredSingleConsole = payload.preferences.singleScreenConsoleConfigJson
                    ?.takeIf { it.isNotBlank() }
                    ?.let { LibraryScreenCustomizationConfig.fromJson(it, LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen) }
                    ?: existingPrefs.singleScreenConsoleConfig.copy(carouselConfig = restoredSingleCarousel)
                val restoredDualConsole = payload.preferences.dualScreenConsoleConfigJson
                    ?.takeIf { it.isNotBlank() }
                    ?.let { LibraryScreenCustomizationConfig.fromJson(it, LibraryScreenCustomizationConfig.DefaultConsoleDualScreen) }
                    ?: existingPrefs.dualScreenConsoleConfig.copy(carouselConfig = restoredDualCarousel)
                preferencesDataSource.setConsoleScreenConfigs(restoredSingleConsole, restoredDualConsole)
                val restoredSingleGames = payload.preferences.singleScreenGamesConfigJson
                    ?.takeIf { it.isNotBlank() }
                    ?.let { LibraryScreenCustomizationConfig.fromJson(it, LibraryScreenCustomizationConfig.DefaultGamesSingleScreen) }
                    ?: existingPrefs.singleScreenGamesConfig
                val restoredDualGames = payload.preferences.dualScreenGamesConfigJson
                    ?.takeIf { it.isNotBlank() }
                    ?.let { LibraryScreenCustomizationConfig.fromJson(it, LibraryScreenCustomizationConfig.DefaultGamesDualScreen) }
                    ?: existingPrefs.dualScreenGamesConfig
                preferencesDataSource.setGamesScreenConfigs(restoredSingleGames, restoredDualGames)
                payload.preferences.gamesPerConsoleOverridesJson?.let { raw ->
                    val decoded = LibraryScreenCustomizationConfig.decodeOverrideMap(
                        raw,
                        LibraryScreenCustomizationConfig.DefaultGamesSingleScreen
                    )
                    preferencesDataSource.setGamesPerConsoleOverrides(decoded)
                }
                val restoredSlot1 = payload.preferences.customCarouselSlot1Json
                    ?.takeIf { it.isNotBlank() }
                    ?.let { CarouselCustomizationConfig.fromJson(it) }
                    ?: existingPrefs.customCarouselSlot1
                val restoredSlot2 = payload.preferences.customCarouselSlot2Json
                    ?.takeIf { it.isNotBlank() }
                    ?.let { CarouselCustomizationConfig.fromJson(it) }
                    ?: existingPrefs.customCarouselSlot2
                val restoredSlot3 = payload.preferences.customCarouselSlot3Json
                    ?.takeIf { it.isNotBlank() }
                    ?.let { CarouselCustomizationConfig.fromJson(it) }
                    ?: existingPrefs.customCarouselSlot3
                preferencesDataSource.setCustomCarouselPresetSlots(restoredSlot1, restoredSlot2, restoredSlot3)
                preferencesDataSource.setCustomScreenPresetSlots(
                    scope = LibraryScreenScope.CONSOLE_SCREEN,
                    slot1 = payload.preferences.customConsoleSlot1Json?.takeIf { it.isNotBlank() }
                        ?.let { LibraryScreenCustomizationConfig.fromJson(it, LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen) }
                        ?: existingPrefs.customConsoleSlot1,
                    slot2 = payload.preferences.customConsoleSlot2Json?.takeIf { it.isNotBlank() }
                        ?.let { LibraryScreenCustomizationConfig.fromJson(it, LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen) }
                        ?: existingPrefs.customConsoleSlot2,
                    slot3 = payload.preferences.customConsoleSlot3Json?.takeIf { it.isNotBlank() }
                        ?.let { LibraryScreenCustomizationConfig.fromJson(it, LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen) }
                        ?: existingPrefs.customConsoleSlot3
                )
                preferencesDataSource.setCustomScreenPresetSlots(
                    scope = LibraryScreenScope.GAMES_SCREEN,
                    slot1 = payload.preferences.customGamesSlot1Json?.takeIf { it.isNotBlank() }
                        ?.let { LibraryScreenCustomizationConfig.fromJson(it, LibraryScreenCustomizationConfig.DefaultGamesSingleScreen) }
                        ?: existingPrefs.customGamesSlot1,
                    slot2 = payload.preferences.customGamesSlot2Json?.takeIf { it.isNotBlank() }
                        ?.let { LibraryScreenCustomizationConfig.fromJson(it, LibraryScreenCustomizationConfig.DefaultGamesSingleScreen) }
                        ?: existingPrefs.customGamesSlot2,
                    slot3 = payload.preferences.customGamesSlot3Json?.takeIf { it.isNotBlank() }
                        ?.let { LibraryScreenCustomizationConfig.fromJson(it, LibraryScreenCustomizationConfig.DefaultGamesSingleScreen) }
                        ?: existingPrefs.customGamesSlot3
                )
                preferencesDataSource.setConsoleViewMode(
                    payload.preferences.consoleViewMode?.let { LibraryViewMode.fromStored(it, existingPrefs.consoleViewMode) }
                        ?: existingPrefs.consoleViewMode
                )
                preferencesDataSource.setConsoleGridDensity(
                    payload.preferences.consoleGridDensity?.let { LibraryDisplayDensity.fromStoredForGrid(it) }
                        ?: existingPrefs.consoleGridDensity
                )
                preferencesDataSource.setConsoleListDensity(
                    payload.preferences.consoleListDensity?.let { LibraryDisplayDensity.fromStoredForList(it) }
                        ?: existingPrefs.consoleListDensity
                )
                preferencesDataSource.setConsoleSortOrder(
                    payload.preferences.consoleSortOrder?.let { com.kvn92.arcds.data.model.ConsoleSortOrder.fromStored(it) }
                        ?: existingPrefs.consoleSortOrder
                )
                preferencesDataSource.setPrefer3dBoxArt(
                    payload.preferences.prefer3dBoxArt ?: existingPrefs.prefer3dBoxArt
                )
                payload.preferences.launchBoxScraperConfigJson?.takeIf { it.isNotBlank() }?.let { raw ->
                    preferencesDataSource.setLaunchBoxScraperConfig(
                        com.kvn92.arcds.data.model.LaunchBoxScraperConfig.fromJson(raw)
                    )
                }
                preferencesDataSource.setGamesViewMode(
                    payload.preferences.gamesViewMode?.let { LibraryViewMode.fromStored(it, existingPrefs.gamesViewMode) }
                        ?: existingPrefs.gamesViewMode
                )
                preferencesDataSource.setGamesGridDensity(
                    payload.preferences.gamesGridDensity?.let { LibraryDisplayDensity.fromStoredForGrid(it) }
                        ?: existingPrefs.gamesGridDensity
                )
                preferencesDataSource.setGamesListDensity(
                    payload.preferences.gamesListDensity?.let { LibraryDisplayDensity.fromStoredForList(it) }
                        ?: existingPrefs.gamesListDensity
                )
                preferencesDataSource.setGamesBookshelfDensity(
                    payload.preferences.gamesBookshelfDensity?.let { LibraryDisplayDensity.fromStoredForBookshelf(it) }
                        ?: existingPrefs.gamesBookshelfDensity
                )
                preferencesDataSource.setUiSoundPack(restoredSound)
                preferencesDataSource.setUiSfxVolume(payload.preferences.uiSfxVolume)
                preferencesDataSource.setAmbientBgmEnabled(payload.preferences.ambientBgmEnabled)
                preferencesDataSource.setAmbientBgmVolume(payload.preferences.ambientBgmVolume)
                preferencesDataSource.setLayoutDensity(restoredDensity)
                preferencesDataSource.setBundleSavesWithBackup(payload.preferences.bundleSavesWithBackup)
                preferencesDataSource.setImmersiveModeEnabled(payload.preferences.immersiveModeEnabled)
                val restoredDownloadTarget = RomDownloadTarget.entries.firstOrNull {
                    it.name == payload.preferences.romDownloadTarget
                } ?: existingPrefs.romDownloadTarget
                preferencesDataSource.setRomDownloadTarget(restoredDownloadTarget)
                val restoredAppLaunchScreen = AppLaunchScreen.entries.firstOrNull {
                    it.name == payload.preferences.defaultAppLaunchScreen
                } ?: existingPrefs.defaultAppLaunchScreen
                preferencesDataSource.setDefaultAppLaunchScreen(restoredAppLaunchScreen)
                val restoredEmuLaunchScreen = AppLaunchScreen.entries.firstOrNull {
                    it.name == payload.preferences.defaultEmulatorLaunchScreen
                } ?: existingPrefs.defaultEmulatorLaunchScreen
                preferencesDataSource.setDefaultEmulatorLaunchScreen(restoredEmuLaunchScreen)
                val restoredDimMode = CompanionGameDimMode.fromStored(payload.preferences.companionGameDimMode)
                preferencesDataSource.setCompanionGameDimMode(restoredDimMode)
                val restoredGlyphStyle = ButtonGlyphStyle.entries.firstOrNull {
                    it.name == payload.preferences.buttonGlyphStyle
                } ?: existingPrefs.buttonGlyphStyle
                preferencesDataSource.setButtonGlyphStyle(restoredGlyphStyle)
                preferencesDataSource.setSwapFaceButtons(payload.preferences.swapFaceButtons)
                preferencesDataSource.setReduceMotion(payload.preferences.reduceMotion)
                preferencesDataSource.setKeyboardDualThumbMode(payload.preferences.keyboardDualThumbMode)
                val restoredPromptMode = FloatingPromptMode.fromStored(
                    name = payload.preferences.floatingPromptMode,
                    legacyEnabled = payload.preferences.showFloatingPrompts
                )
                preferencesDataSource.setFloatingPromptMode(restoredPromptMode)
                preferencesDataSource.setShowLibraryAllFolder(payload.preferences.showLibraryAllFolder)
                preferencesDataSource.setShowLibraryRecentFolder(payload.preferences.showLibraryRecentFolder)
                preferencesDataSource.setShowLibraryFavouritesFolder(payload.preferences.showLibraryFavouritesFolder)
                payload.preferences.optimizationProfileMode?.let { modeName ->
                    preferencesDataSource.setPerformanceMode(OptimizationProfileMode.fromStored(modeName))
                }
                payload.preferences.seamlessAutoCloseEmulatorsOnSwitch?.let { autoClose ->
                    preferencesDataSource.setAutoCloseBackgroundEmulators(autoClose)
                }

                val restoredRommAuthMode = RommAuthMode.entries.firstOrNull {
                    it.name == payload.preferences.rommAuthMode
                } ?: existingPrefs.rommAuthMode
                if (existingPrefs.rommBaseUrl.isBlank() && payload.preferences.rommBaseUrl.isNotBlank()) {
                    preferencesDataSource.setRommConfig(
                        baseUrl = payload.preferences.rommBaseUrl,
                        username = existingPrefs.rommUsername.ifBlank { payload.preferences.rommUsername },
                        password = existingPrefs.rommPassword,
                        apiToken = existingPrefs.rommApiToken,
                        authMode = restoredRommAuthMode
                    )
                } else if (existingPrefs.rommUsername.isBlank() && payload.preferences.rommUsername.isNotBlank()) {
                    preferencesDataSource.setRommConfig(
                        baseUrl = existingPrefs.rommBaseUrl,
                        username = payload.preferences.rommUsername,
                        password = existingPrefs.rommPassword,
                        apiToken = existingPrefs.rommApiToken,
                        authMode = restoredRommAuthMode
                    )
                }
                if (existingPrefs.raUsername.isBlank() && payload.preferences.raUsername.isNotBlank()) {
                    preferencesDataSource.setRetroAchievementsConfig(payload.preferences.raUsername, existingPrefs.raApiKey)
                }
                if (existingPrefs.screenScraperUsername.isBlank() && payload.preferences.screenScraperUsername.isNotBlank()) {
                    preferencesDataSource.setScreenScraperConfig(
                        username = payload.preferences.screenScraperUsername,
                        password = existingPrefs.screenScraperPassword,
                        devId = existingPrefs.screenScraperDevId,
                        devPassword = existingPrefs.screenScraperDevPassword
                    )
                }

                // Restore custom emulators before restoring console default selections.
                if (payload.customEmulators.isNotEmpty()) {
                    emulatorProfileDao.upsertAll(
                        payload.customEmulators.map { emu ->
                            EmulatorProfileEntity(
                                id = emu.id,
                                consoleId = emu.consoleId,
                                displayName = emu.displayName,
                                packageName = emu.packageName,
                                activityName = emu.activityName,
                                launchAction = emu.launchAction,
                                extraArgsJson = emu.extraArgsJson,
                                isDefault = false,
                                isCustom = true
                            )
                        }
                    )
                }

                val existingProfilesByConsole = emulatorProfileDao.getAllOnce().groupBy { it.consoleId }
                var emuRestored = 0
                for ((consoleId, profileId) in payload.emulatorDefaults) {
                    val exists = existingProfilesByConsole[consoleId].orEmpty().any { it.id == profileId }
                    if (exists) {
                        emulatorProfileDao.setDefaultForConsole(consoleId, profileId)
                        emuRestored++
                    }
                }

                // Restore app shortcuts / Home pins / play time.
                if (payload.appShortcuts.isNotEmpty()) {
                    val existingByPkg = shortcutDao.getAppShortcutsOnce().associateBy { it.packageName }
                    shortcutDao.upsertAppShortcuts(
                        payload.appShortcuts.map { item ->
                            val prev = existingByPkg[item.packageName]
                            AppShortcutEntity(
                                packageName = item.packageName,
                                activityName = item.activityName,
                                label = item.label,
                                isGame = item.isGame,
                                isPinnedToHome = item.isPinnedToHome,
                                lastLaunchedEpochMs = listOfNotNull(prev?.lastLaunchedEpochMs, item.lastLaunchedEpochMs).maxOrNull(),
                                playTimeMinutes = maxOf(prev?.playTimeMinutes ?: 0, item.playTimeMinutes),
                                preferredLaunchScreen = item.preferredLaunchScreen ?: prev?.preferredLaunchScreen
                            )
                        }
                    )
                }

                // Restore collections and memberships.
                var collectionsRestored = 0
                for (col in payload.collections) {
                    collectionDao.upsertCollection(
                        CollectionEntity(
                            id = col.id,
                            name = col.name,
                            isPinnedToHome = col.isPinnedToHome,
                            createdAtEpochMs = col.createdAtEpochMs
                        )
                    )
                    if (col.itemKeys.isNotEmpty()) {
                        collectionDao.upsertItems(
                            col.itemKeys.map { key ->
                                CollectionItemEntity(
                                    collectionId = col.id,
                                    itemKey = key,
                                    addedAtEpochMs = System.currentTimeMillis()
                                )
                            }
                        )
                    }
                    collectionsRestored++
                }

                // Restore game progress and Pass 4A metadata on matching games.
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
                    if (payload.schemaVersion >= 2) {
                        gameDao.restorePass4Metadata(
                            gameId = match.id,
                            customTitle = backupGame.customTitle,
                            isHidden = backupGame.isHidden,
                            overrideEmulatorProfileId = backupGame.overrideEmulatorProfileId,
                            overrideRetroArchCore = backupGame.overrideRetroArchCore,
                            raGameIdOverride = backupGame.raGameIdOverride,
                            notes = backupGame.notes
                        )
                        gameDao.restoreExtendedMetadata(
                            gameId = match.id,
                            playStatus = GamePlayStatus.fromStored(backupGame.playStatus).name,
                            developer = backupGame.developer,
                            publisher = backupGame.publisher,
                            genre = backupGame.genre,
                            players = backupGame.players,
                            rating = backupGame.rating
                        )
                    }
                    gamesUpdated++
                }

                BackupRestoreSummary(
                    gamesUpdated = gamesUpdated,
                    emulatorDefaultsRestored = emuRestored,
                    shortcutsRestored = payload.appShortcuts.size,
                    collectionsRestored = collectionsRestored,
                    customEmulatorsRestored = payload.customEmulators.size
                )
            }
        }

    private suspend fun buildPayload(): Pair<LauncherBackupPayload, BackupExportSummary> {
        val prefs = preferencesDataSource.preferencesFlow.first()
        val games = gameDao.getAllOnce().filter {
            it.romUri?.startsWith("romm://") != true &&
                it.storageSource != com.kvn92.arcds.data.model.GameStorageSource.CLOUD
        }
        val profiles = emulatorProfileDao.getAllOnce()
        val shortcuts = shortcutDao.getAppShortcutsOnce()
        val collections = collectionDao.getCollectionsOnce()
        val collectionItems = collectionDao.getAllItemsOnce().groupBy { it.collectionId }

        val emulatorDefaults = profiles
            .filter { it.isDefault }
            .associate { it.consoleId to it.id }

        val customEmulators = profiles
            .filter { it.isCustom }
            .map { emu ->
                BackupCustomEmulator(
                    id = emu.id,
                    consoleId = emu.consoleId,
                    displayName = emu.displayName,
                    packageName = emu.packageName,
                    activityName = emu.activityName,
                    launchAction = emu.launchAction,
                    extraArgsJson = emu.extraArgsJson,
                    isDefault = emu.isDefault
                )
            }

        val payload = LauncherBackupPayload(
            schemaVersion = LauncherBackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = System.currentTimeMillis(),
            appVersionName = BuildConfig.VERSION_NAME,
            preferences = BackupPreferencesSnapshot(
                screenMode = prefs.screenModePreference.name,
                swapDisplays = prefs.swapDisplays,
                showPreviewPlaceholders = false,
                hapticsEnabled = prefs.hapticsEnabled,
                hapticsIntensity = prefs.hapticsIntensity,
                includePrereleases = prefs.includePrereleases,
                rommBaseUrl = prefs.rommBaseUrl,
                rommUsername = prefs.rommUsername,
                rommAuthMode = prefs.rommAuthMode.name,
                raUsername = prefs.raUsername,
                themePack = prefs.themePack.name,
                animatedBackground = prefs.animatedBackground.name,
                backgroundMotionMode = prefs.backgroundMotionMode.name,
                consoleLogoVariant = prefs.consoleLogoVariant.name,
                uiSoundPack = prefs.uiSoundPack.name,
                uiSfxVolume = prefs.uiSfxVolume,
                ambientBgmEnabled = prefs.ambientBgmEnabled,
                ambientBgmVolume = prefs.ambientBgmVolume,
                layoutDensity = prefs.layoutDensity.name,
                heroStageMode = "FULL",
                bundleSavesWithBackup = prefs.bundleSavesWithBackup,
                immersiveModeEnabled = prefs.immersiveModeEnabled,
                romDownloadTarget = prefs.romDownloadTarget.name,
                defaultAppLaunchScreen = prefs.defaultAppLaunchScreen.name,
                defaultEmulatorLaunchScreen = prefs.defaultEmulatorLaunchScreen.name,
                companionGameDimMode = prefs.companionGameDimMode.name,
                buttonGlyphStyle = prefs.buttonGlyphStyle.name,
                swapFaceButtons = prefs.swapFaceButtons,
                screenScraperUsername = prefs.screenScraperUsername,
                reduceMotion = prefs.reduceMotion,
                keyboardDualThumbMode = prefs.keyboardDualThumbMode,
                showFloatingPrompts = prefs.floatingPromptMode.enabled,
                floatingPromptMode = prefs.floatingPromptMode.name,
                showLibraryAllFolder = prefs.showLibraryAllFolder,
                showLibraryRecentFolder = prefs.showLibraryRecentFolder,
                showLibraryFavouritesFolder = prefs.showLibraryFavouritesFolder,
                optimizationProfileMode = prefs.optimizationProfileMode.name,
                seamlessAutoCloseEmulatorsOnSwitch = prefs.seamlessAutoCloseEmulatorsOnSwitch,
                singleScreenCarouselConfigJson = prefs.singleScreenCarouselConfig.toJson(),
                dualScreenCarouselConfigJson = prefs.dualScreenCarouselConfig.toJson(),
                customCarouselSlot1Json = prefs.customCarouselSlot1?.toJson(),
                customCarouselSlot2Json = prefs.customCarouselSlot2?.toJson(),
                customCarouselSlot3Json = prefs.customCarouselSlot3?.toJson(),
                singleScreenConsoleConfigJson = prefs.singleScreenConsoleConfig.toJson(),
                dualScreenConsoleConfigJson = prefs.dualScreenConsoleConfig.toJson(),
                singleScreenGamesConfigJson = prefs.singleScreenGamesConfig.toJson(),
                dualScreenGamesConfigJson = prefs.dualScreenGamesConfig.toJson(),
                gamesPerConsoleOverridesJson = LibraryScreenCustomizationConfig.encodeOverrideMap(prefs.gamesPerConsoleOverrides),
                customConsoleSlot1Json = prefs.customConsoleSlot1?.toJson(),
                customConsoleSlot2Json = prefs.customConsoleSlot2?.toJson(),
                customConsoleSlot3Json = prefs.customConsoleSlot3?.toJson(),
                customGamesSlot1Json = prefs.customGamesSlot1?.toJson(),
                customGamesSlot2Json = prefs.customGamesSlot2?.toJson(),
                customGamesSlot3Json = prefs.customGamesSlot3?.toJson(),
                consoleViewMode = prefs.consoleViewMode.name,
                consoleGridDensity = prefs.consoleGridDensity.name,
                consoleListDensity = prefs.consoleListDensity.name,
                consoleSortOrder = prefs.consoleSortOrder.name,
                prefer3dBoxArt = prefs.prefer3dBoxArt,
                gamesViewMode = prefs.gamesViewMode.name,
                gamesGridDensity = prefs.gamesGridDensity.name,
                gamesListDensity = prefs.gamesListDensity.name,
                gamesBookshelfDensity = prefs.gamesBookshelfDensity.name,
                launchBoxScraperConfigJson = prefs.launchBoxScraperConfig.toJson()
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
                    releaseYear = game.releaseYear,
                    customTitle = game.customTitle,
                    isHidden = game.isHidden,
                    overrideEmulatorProfileId = game.overrideEmulatorProfileId,
                    overrideRetroArchCore = game.overrideRetroArchCore,
                    raGameIdOverride = game.raGameIdOverride,
                    notes = game.notes,
                    playStatus = GamePlayStatus.fromStored(game.playStatus).name,
                    developer = game.developer,
                    publisher = game.publisher,
                    genre = game.genre,
                    players = game.players,
                    rating = game.rating
                )
            },
            appShortcuts = shortcuts.map { shortcut ->
                BackupAppShortcut(
                    packageName = shortcut.packageName,
                    activityName = shortcut.activityName,
                    label = shortcut.label,
                    isGame = shortcut.isGame,
                    isPinnedToHome = shortcut.isPinnedToHome,
                    lastLaunchedEpochMs = shortcut.lastLaunchedEpochMs,
                    playTimeMinutes = shortcut.playTimeMinutes,
                    preferredLaunchScreen = shortcut.preferredLaunchScreen
                )
            },
            collections = collections.map { col ->
                BackupCollection(
                    id = col.id,
                    name = col.name,
                    isPinnedToHome = col.isPinnedToHome,
                    createdAtEpochMs = col.createdAtEpochMs,
                    itemKeys = collectionItems[col.id].orEmpty().map { it.itemKey }
                )
            },
            customEmulators = customEmulators
        )

        val summary = BackupExportSummary(
            gameCount = payload.games.size,
            emulatorDefaultCount = payload.emulatorDefaults.size,
            shortcutCount = payload.appShortcuts.size,
            collectionCount = payload.collections.size
        )
        return payload to summary
    }

    private fun normalizeKey(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9]"), "")
}
