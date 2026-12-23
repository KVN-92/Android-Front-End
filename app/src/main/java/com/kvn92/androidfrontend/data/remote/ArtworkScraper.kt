package com.kvn92.androidfrontend.data.remote

/**
 * Pass 2 contract for scraping box art, logos, and hero artwork into the offline cache.
 * Intentionally interface-only in Pass 1 with no fake or hardcoded implementations.
 */
interface ArtworkScraper {
    suspend fun fetchBoxArtUrl(consoleId: String, title: String): Result<String?>
    suspend fun fetchHeroArtUrl(consoleId: String, title: String): Result<String?>
    suspend fun cacheArtworkLocally(remoteUrl: String, cacheKey: String): Result<String>
    suspend fun clearOfflineCache(): Result<Unit>
}
