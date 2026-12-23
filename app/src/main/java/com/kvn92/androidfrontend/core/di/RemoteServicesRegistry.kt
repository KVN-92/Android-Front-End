package com.kvn92.androidfrontend.core.di

import com.kvn92.androidfrontend.data.remote.AppUpdater
import com.kvn92.androidfrontend.data.remote.ArtworkScraper
import com.kvn92.androidfrontend.data.remote.ConsoleCatalog
import com.kvn92.androidfrontend.data.remote.RetroAchievementsClient
import com.kvn92.androidfrontend.data.remote.RommClient

/**
 * Typed slot holder for Pass 2 remote implementations.
 * All entries remain null in Pass 1 (zero fake hardcoded implementations).
 */
data class RemoteServicesRegistry(
    val rommClient: RommClient? = null,
    val retroAchievementsClient: RetroAchievementsClient? = null,
    val artworkScraper: ArtworkScraper? = null,
    val consoleCatalog: ConsoleCatalog? = null,
    val appUpdater: AppUpdater? = null
) {
    val connectedCount: Int
        get() = listOf(
            rommClient,
            retroAchievementsClient,
            artworkScraper,
            consoleCatalog,
            appUpdater
        ).count { it != null }
}
