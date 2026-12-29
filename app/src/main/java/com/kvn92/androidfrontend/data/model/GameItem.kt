package com.kvn92.androidfrontend.data.model

/**
 * User-assigned play progress status for games across the Library.
 */
enum class GamePlayStatus(val label: String, val badgeText: String?) {
    NONE("None", null),
    PLAYING("Playing", "PLAYING"),
    BACKLOG("Backlog", "BACKLOG"),
    BEATEN("Beaten", "BEATEN");

    companion object {
        fun fromStored(raw: String?): GamePlayStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: NONE
    }
}

/**
 * Library game metadata with play tracking and rich scraped details.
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
) {
    val displayTitle: String
        get() = customTitle?.takeIf { it.isNotBlank() } ?: title

    val playStatusEnum: GamePlayStatus
        get() = GamePlayStatus.fromStored(playStatus)
}
