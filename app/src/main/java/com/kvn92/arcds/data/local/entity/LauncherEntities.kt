package com.kvn92.arcds.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.kvn92.arcds.data.model.AppShortcut
import com.kvn92.arcds.data.model.ConsoleInfo
import com.kvn92.arcds.data.model.EmulatorProfile
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.GamePlayStatus
import com.kvn92.arcds.data.model.GameStorageSource

@Entity(tableName = "consoles")
data class ConsoleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val shortName: String,
    val releaseYear: Int,
    val manufacturer: String,
    val bio: String,
    val photoUrl: String? = null,
    val logoUrl: String? = null,
    val romFolderUri: String? = null,
    val gameCount: Int = 0
)

@Entity(
    tableName = "games",
    indices = [
        Index(value = ["consoleId", "isHidden"], name = "index_games_consoleId_isHidden"),
        Index(value = ["isFavorite"], name = "index_games_isFavorite"),
        Index(value = ["lastPlayedEpochMs"], name = "index_games_lastPlayedEpochMs")
    ]
)
data class GameEntity(
    @PrimaryKey val id: String,
    val consoleId: String,
    val title: String,
    val romUri: String? = null,
    val boxArtUrl: String? = null,
    val heroArtUrl: String? = null,
    val description: String = "",
    val releaseYear: Int? = null,
    val lastPlayedEpochMs: Long? = null,
    val playTimeMinutes: Int = 0,
    val isFavorite: Boolean = false,
    val customTitle: String? = null,
    val isHidden: Boolean = false,
    val overrideEmulatorProfileId: String? = null,
    val overrideRetroArchCore: String? = null,
    val discUrisJson: String = "[]",
    val raGameIdOverride: String? = null,
    val guideUriOverride: String? = null,
    val guideBookmarkPage: Int = 0,
    val notes: String = "",
    val clearLogoUrl: String? = null,
    val screenshotUrl: String? = null,
    val box3dArtUrl: String? = null,
    val spineArtUrl: String? = null,
    val boxBackArtUrl: String? = null,
    val boxFullArtUrl: String? = null,
    val cartDiscArtUrl: String? = null,
    val titleScreenUrl: String? = null,
    val bannerArtUrl: String? = null,
    val launchboxDbId: Int? = null,
    val videoUriOverride: String? = null,
    val videoPreviewUrl: String? = null,
    val storageSource: String = GameStorageSource.INTERNAL,
    val isStorageOffline: Boolean = false,
    val romMd5Hash: String? = null,
    val developer: String? = null,
    val publisher: String? = null,
    val genre: String? = null,
    val players: String? = null,
    val rating: Float? = null,
    val metacriticScore: Int? = null,
    val playStatus: String = GamePlayStatus.NONE.name
)

@Entity(
    tableName = "download_queue",
    indices = [
        Index(value = ["status"], name = "index_download_queue_status")
    ]
)
data class DownloadQueueEntity(
    @PrimaryKey val id: String,
    val gameId: String,
    val rommRomId: String,
    val consoleId: String,
    val title: String,
    val fileName: String,
    val targetFolderUri: String,
    val storageSource: String,
    val partFilePath: String? = null,
    val downloadedUri: String? = null,
    val status: String = com.kvn92.arcds.data.model.DownloadQueueStatus.QUEUED.name,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val errorMessage: String? = null,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

@Entity(tableName = "ra_cache")
data class RaCacheEntity(
    @PrimaryKey val cacheKey: String,
    val payloadJson: String,
    val updatedAtEpochMs: Long = 0L
)

@Entity(
    tableName = "emulator_profiles",
    indices = [
        Index(value = ["consoleId"], name = "index_emulator_profiles_consoleId")
    ]
)
data class EmulatorProfileEntity(
    @PrimaryKey val id: String,
    val consoleId: String,
    val displayName: String,
    val packageName: String,
    val activityName: String? = null,
    val launchAction: String = "android.intent.action.VIEW",
    val extraArgsJson: String = "{}",
    val isDefault: Boolean = false,
    val isCustom: Boolean = false,
    val preferredLaunchScreen: String? = null
)

@Entity(tableName = "app_shortcuts")
data class AppShortcutEntity(
    @PrimaryKey val packageName: String,
    val activityName: String,
    val label: String,
    val isGame: Boolean,
    val isPinnedToHome: Boolean = false,
    val lastLaunchedEpochMs: Long? = null,
    val playTimeMinutes: Int = 0,
    val preferredLaunchScreen: String? = null,
    val customCategory: String? = null
)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isPinnedToHome: Boolean = false,
    val createdAtEpochMs: Long = 0L
)

@Entity(
    tableName = "collection_items",
    primaryKeys = ["collectionId", "itemKey"]
)
data class CollectionItemEntity(
    val collectionId: String,
    val itemKey: String,
    val addedAtEpochMs: Long = 0L
)

fun ConsoleEntity.toModel(): ConsoleInfo = ConsoleInfo(
    id = id,
    name = name,
    shortName = shortName,
    releaseYear = releaseYear,
    manufacturer = manufacturer,
    bio = bio,
    photoUrl = photoUrl,
    logoUrl = logoUrl,
    romFolderUri = romFolderUri,
    gameCount = gameCount
)

fun ConsoleInfo.toEntity(): ConsoleEntity = ConsoleEntity(
    id = id,
    name = name,
    shortName = shortName,
    releaseYear = releaseYear,
    manufacturer = manufacturer,
    bio = bio,
    photoUrl = photoUrl,
    logoUrl = logoUrl,
    romFolderUri = romFolderUri,
    gameCount = gameCount
)

fun GameEntity.toModel(): GameItem = GameItem(
    id = id,
    consoleId = consoleId,
    title = title,
    romUri = romUri,
    boxArtUrl = boxArtUrl,
    heroArtUrl = heroArtUrl,
    description = description,
    releaseYear = releaseYear,
    lastPlayedEpochMs = lastPlayedEpochMs,
    playTimeMinutes = playTimeMinutes,
    isFavorite = isFavorite,
    customTitle = customTitle,
    isHidden = isHidden,
    overrideEmulatorProfileId = overrideEmulatorProfileId,
    overrideRetroArchCore = overrideRetroArchCore,
    discUrisJson = discUrisJson,
    raGameIdOverride = raGameIdOverride,
    guideUriOverride = guideUriOverride,
    guideBookmarkPage = guideBookmarkPage,
    notes = notes,
    clearLogoUrl = clearLogoUrl,
    screenshotUrl = screenshotUrl,
    box3dArtUrl = box3dArtUrl,
    spineArtUrl = spineArtUrl,
    boxBackArtUrl = boxBackArtUrl,
    boxFullArtUrl = boxFullArtUrl,
    cartDiscArtUrl = cartDiscArtUrl,
    titleScreenUrl = titleScreenUrl,
    bannerArtUrl = bannerArtUrl,
    launchboxDbId = launchboxDbId,
    videoUriOverride = videoUriOverride,
    videoPreviewUrl = videoPreviewUrl,
    storageSource = storageSource,
    isStorageOffline = isStorageOffline,
    romMd5Hash = romMd5Hash,
    developer = developer,
    publisher = publisher,
    genre = genre,
    players = players,
    rating = rating,
    metacriticScore = metacriticScore,
    playStatus = playStatus
)

fun GameItem.toEntity(): GameEntity = GameEntity(
    id = id,
    consoleId = consoleId,
    title = title,
    romUri = romUri,
    boxArtUrl = boxArtUrl,
    heroArtUrl = heroArtUrl,
    description = description,
    releaseYear = releaseYear,
    lastPlayedEpochMs = lastPlayedEpochMs,
    playTimeMinutes = playTimeMinutes,
    isFavorite = isFavorite,
    customTitle = customTitle,
    isHidden = isHidden,
    overrideEmulatorProfileId = overrideEmulatorProfileId,
    overrideRetroArchCore = overrideRetroArchCore,
    discUrisJson = discUrisJson,
    raGameIdOverride = raGameIdOverride,
    guideUriOverride = guideUriOverride,
    guideBookmarkPage = guideBookmarkPage,
    notes = notes,
    clearLogoUrl = clearLogoUrl,
    screenshotUrl = screenshotUrl,
    box3dArtUrl = box3dArtUrl,
    spineArtUrl = spineArtUrl,
    boxBackArtUrl = boxBackArtUrl,
    boxFullArtUrl = boxFullArtUrl,
    cartDiscArtUrl = cartDiscArtUrl,
    titleScreenUrl = titleScreenUrl,
    bannerArtUrl = bannerArtUrl,
    launchboxDbId = launchboxDbId,
    videoUriOverride = videoUriOverride,
    videoPreviewUrl = videoPreviewUrl,
    storageSource = storageSource,
    isStorageOffline = isStorageOffline,
    romMd5Hash = romMd5Hash,
    developer = developer,
    publisher = publisher,
    genre = genre,
    players = players,
    rating = rating,
    metacriticScore = metacriticScore,
    playStatus = playStatus
)

fun DownloadQueueEntity.toModel(): com.kvn92.arcds.data.model.DownloadQueueItem =
    com.kvn92.arcds.data.model.DownloadQueueItem(
        id = id,
        gameId = gameId,
        rommRomId = rommRomId,
        consoleId = consoleId,
        title = title,
        fileName = fileName,
        targetFolderUri = targetFolderUri,
        storageSource = storageSource,
        partFilePath = partFilePath,
        downloadedUri = downloadedUri,
        status = runCatching {
            com.kvn92.arcds.data.model.DownloadQueueStatus.valueOf(status)
        }.getOrDefault(com.kvn92.arcds.data.model.DownloadQueueStatus.QUEUED),
        bytesDownloaded = bytesDownloaded,
        totalBytes = totalBytes,
        errorMessage = errorMessage,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs
    )

fun com.kvn92.arcds.data.model.DownloadQueueItem.toEntity(): DownloadQueueEntity =
    DownloadQueueEntity(
        id = id,
        gameId = gameId,
        rommRomId = rommRomId,
        consoleId = consoleId,
        title = title,
        fileName = fileName,
        targetFolderUri = targetFolderUri,
        storageSource = storageSource,
        partFilePath = partFilePath,
        downloadedUri = downloadedUri,
        status = status.name,
        bytesDownloaded = bytesDownloaded,
        totalBytes = totalBytes,
        errorMessage = errorMessage,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs
    )

fun EmulatorProfileEntity.toModel(): EmulatorProfile = EmulatorProfile(
    id = id,
    consoleId = consoleId,
    displayName = displayName,
    packageName = packageName,
    activityName = activityName,
    launchAction = launchAction,
    extraArgsJson = extraArgsJson,
    isDefault = isDefault,
    isCustom = isCustom,
    preferredScreen = com.kvn92.arcds.data.model.PreferredAppScreen.fromStored(preferredLaunchScreen)
)

fun EmulatorProfile.toEntity(): EmulatorProfileEntity = EmulatorProfileEntity(
    id = id,
    consoleId = consoleId,
    displayName = displayName,
    packageName = packageName,
    activityName = activityName,
    launchAction = launchAction,
    extraArgsJson = extraArgsJson,
    isDefault = isDefault,
    isCustom = isCustom,
    preferredLaunchScreen = if (preferredScreen == com.kvn92.arcds.data.model.PreferredAppScreen.DEFAULT) {
        null
    } else {
        preferredScreen.name
    }
)

fun AppShortcutEntity.toModel(): AppShortcut = AppShortcut(
    packageName = packageName,
    activityName = activityName,
    label = label,
    isGame = isGame,
    isPinnedToHome = isPinnedToHome,
    lastLaunchedEpochMs = lastLaunchedEpochMs,
    playTimeMinutes = playTimeMinutes,
    preferredLaunchScreen = preferredLaunchScreen,
    customCategory = customCategory
)

fun AppShortcut.toEntity(): AppShortcutEntity = AppShortcutEntity(
    packageName = packageName,
    activityName = activityName,
    label = label,
    isGame = isGame,
    isPinnedToHome = isPinnedToHome,
    lastLaunchedEpochMs = lastLaunchedEpochMs,
    playTimeMinutes = playTimeMinutes,
    preferredLaunchScreen = preferredLaunchScreen,
    customCategory = customCategory
)
