package com.kvn92.androidfrontend.data.model

/**
 * Library game metadata with play tracking fields prepared for Pass 2.
 */
data class GameItem(
    val id: String,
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
    val isPreviewPlaceholder: Boolean = false,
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
    val videoUriOverride: String? = null,
    val storageSource: String = GameStorageSource.INTERNAL,
    val isStorageOffline: Boolean = false
) {
    val displayTitle: String
        get() = customTitle?.takeIf { it.isNotBlank() } ?: title
}
