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
    val isPreviewPlaceholder: Boolean = false
)
