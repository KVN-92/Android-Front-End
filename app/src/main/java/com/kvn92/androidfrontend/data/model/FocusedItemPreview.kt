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
    val isCloudOnlyRom: Boolean = false
)
