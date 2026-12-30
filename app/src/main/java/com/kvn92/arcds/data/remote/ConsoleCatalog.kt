package com.kvn92.arcds.data.remote

import com.kvn92.arcds.data.model.ConsoleInfo

/**
 * Pass 2 contract supplying verified console metadata (release year, manufacturer, bio, photo, logo).
 * Intentionally interface-only in Pass 1 with no fake or hardcoded implementations.
 */
interface ConsoleCatalog {
    suspend fun getAllConsoles(): Result<List<ConsoleInfo>>
    suspend fun getConsoleById(consoleId: String): Result<ConsoleInfo?>
}
