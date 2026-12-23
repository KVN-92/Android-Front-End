package com.kvn92.androidfrontend.data.model

/**
 * Console platform metadata used by folder cards, companion details, and Pass 2 ConsoleCatalog.
 */
data class ConsoleInfo(
    val id: String,
    val name: String,
    val shortName: String,
    val releaseYear: Int,
    val manufacturer: String,
    val bio: String,
    val photoUrl: String? = null,
    val logoUrl: String? = null,
    val romFolderUri: String? = null,
    val gameCount: Int = 0,
    val isPreviewPlaceholder: Boolean = false
)
