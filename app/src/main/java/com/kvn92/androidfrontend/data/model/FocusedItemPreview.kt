package com.kvn92.androidfrontend.data.model

/**
 * Unified immutable metadata snapshot pushed from Screen 1 to Screen 2 (Companion desk).
 */
data class FocusedItemPreview(
    val hub: LauncherHub,
    val title: String,
    val subtitle: String,
    val description: String,
    val badgeText: String? = null,
    val releaseYear: Int? = null,
    val manufacturer: String? = null,
    val playTimeMinutes: Int = 0,
    val isFavorite: Boolean = false,
    val canLaunch: Boolean = false,
    val launchTargetId: String? = null,
    val artUrl: String? = null,
    val emulatorLabel: String? = null,
    val achievementLabel: String? = null,
    val isCloudOnlyRom: Boolean = false,
    val gameId: String? = null,
    val consoleId: String? = null,
    val appPackageName: String? = null,
    val discCount: Int = 1,
    val raGameId: String? = null,
    val guideUri: String? = null,
    val notes: String = "",
    val clearLogoUrl: String? = null,
    val screenshotUrl: String? = null,
    val videoUri: String? = null,
    val developer: String? = null,
    val publisher: String? = null,
    val genre: String? = null,
    val players: String? = null,
    val rating: Float? = null,
    val playStatus: GamePlayStatus = GamePlayStatus.NONE,
    val isStorageOffline: Boolean = false,
    val hasGuide: Boolean = false,
    val settingsCategory: String? = null,
    val settingsValue: String? = null,
    val settingsControlHint: String? = null,
    val settingsCanStep: Boolean = false
)
