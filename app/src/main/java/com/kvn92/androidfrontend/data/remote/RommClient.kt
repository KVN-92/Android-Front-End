package com.kvn92.androidfrontend.data.remote

import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.GameItem

/**
 * Pass 2 contract for read-only RomM server integration (Client API Token auth).
 * Intentionally interface-only in Pass 1 with no fake or hardcoded implementations.
 */
interface RommClient {
    suspend fun configure(baseUrl: String, readOnlyApiToken: String)
    suspend fun ping(): Result<Boolean>
    suspend fun fetchPlatforms(): Result<List<ConsoleInfo>>
    suspend fun fetchRomsForPlatform(platformId: String): Result<List<GameItem>>
    suspend fun downloadRom(romId: String, targetFolderUri: String): Result<String>
    suspend fun syncArtwork(romId: String): Result<Unit>
}
