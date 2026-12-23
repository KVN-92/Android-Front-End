package com.kvn92.androidfrontend.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.kvn92.androidfrontend.data.model.AppShortcut
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.EmulatorProfile
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.StreamShortcut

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

@Entity(tableName = "games")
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
    val isFavorite: Boolean = false
)

@Entity(tableName = "emulator_profiles")
data class EmulatorProfileEntity(
    @PrimaryKey val id: String,
    val consoleId: String,
    val displayName: String,
    val packageName: String,
    val activityName: String? = null,
    val launchAction: String = "android.intent.action.VIEW",
    val extraArgsJson: String = "{}",
    val isDefault: Boolean = false
)

@Entity(tableName = "app_shortcuts")
data class AppShortcutEntity(
    @PrimaryKey val packageName: String,
    val activityName: String,
    val label: String,
    val isGame: Boolean,
    val isPinnedToHome: Boolean = false,
    val lastLaunchedEpochMs: Long? = null
)

@Entity(tableName = "stream_shortcuts")
data class StreamShortcutEntity(
    @PrimaryKey val id: String,
    val label: String,
    val providerName: String,
    val packageName: String? = null,
    val hostHint: String = "",
    val isInstalled: Boolean = false,
    val isPlaceholder: Boolean = false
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
    gameCount = gameCount,
    isPreviewPlaceholder = false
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
    isPreviewPlaceholder = false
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
    isFavorite = isFavorite
)

fun EmulatorProfileEntity.toModel(): EmulatorProfile = EmulatorProfile(
    id = id,
    consoleId = consoleId,
    displayName = displayName,
    packageName = packageName,
    activityName = activityName,
    launchAction = launchAction,
    extraArgsJson = extraArgsJson,
    isDefault = isDefault
)

fun EmulatorProfile.toEntity(): EmulatorProfileEntity = EmulatorProfileEntity(
    id = id,
    consoleId = consoleId,
    displayName = displayName,
    packageName = packageName,
    activityName = activityName,
    launchAction = launchAction,
    extraArgsJson = extraArgsJson,
    isDefault = isDefault
)

fun AppShortcutEntity.toModel(): AppShortcut = AppShortcut(
    packageName = packageName,
    activityName = activityName,
    label = label,
    isGame = isGame,
    isPinnedToHome = isPinnedToHome,
    lastLaunchedEpochMs = lastLaunchedEpochMs
)

fun AppShortcut.toEntity(): AppShortcutEntity = AppShortcutEntity(
    packageName = packageName,
    activityName = activityName,
    label = label,
    isGame = isGame,
    isPinnedToHome = isPinnedToHome,
    lastLaunchedEpochMs = lastLaunchedEpochMs
)

fun StreamShortcutEntity.toModel(): StreamShortcut = StreamShortcut(
    id = id,
    label = label,
    providerName = providerName,
    packageName = packageName,
    hostHint = hostHint,
    isInstalled = isInstalled,
    isPlaceholder = isPlaceholder
)
