package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.system.PlaySessionTracker
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.entity.GameEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaySessionTrackerTest {

    private class FakeGameDao : GameDao {
        var lastLaunchedGameId: String? = null
        var lastLaunchedTs: Long = 0L
        val addedMinutes = mutableMapOf<String, Int>()

        override fun observeAll(): Flow<List<GameEntity>> = MutableStateFlow(emptyList())
        override fun observeByConsole(consoleId: String): Flow<List<GameEntity>> = MutableStateFlow(emptyList())
        override suspend fun getAllOnce(): List<GameEntity> = emptyList()
        override suspend fun getById(gameId: String): GameEntity? = null
        override suspend fun upsertAll(games: List<GameEntity>) = Unit
        override suspend fun setFavorite(gameId: String, isFavorite: Boolean) = Unit
        override suspend fun recordLaunched(gameId: String, timestampMs: Long) {
            lastLaunchedGameId = gameId
            lastLaunchedTs = timestampMs
        }
        override suspend fun addPlayTime(gameId: String, deltaMinutes: Int, timestampMs: Long) {
            addedMinutes[gameId] = (addedMinutes[gameId] ?: 0) + deltaMinutes
            lastLaunchedTs = timestampMs
        }
        override suspend fun updateArtwork(gameId: String, boxArtUrl: String?, heroArtUrl: String?) = Unit
        override suspend fun updateRomUri(gameId: String, romUri: String?) = Unit
        override suspend fun restoreUserProgress(
            gameId: String,
            isFavorite: Boolean,
            playTimeMinutes: Int,
            lastPlayedEpochMs: Long?
        ) = Unit
        override suspend fun deleteNotIn(keepIds: List<String>) = Unit
        override suspend fun deleteAll() = Unit
    }

    @Test
    fun finishActiveSessionAppliesThirtySecondRoundingRule() = runTest {
        var fakeClock = 1_000L
        val dao = FakeGameDao()
        val tracker = PlaySessionTracker(gameDao = dao, clockMs = { fakeClock })

        // < 30s adds 0 minutes
        tracker.onGameLaunched("snes_1", "Chrono Trigger")
        fakeClock += 29_000L
        assertEquals(0, tracker.finishActiveSessionIfAny())
        assertEquals(null, dao.addedMinutes["snes_1"])

        // 45s rounds to 1 minute
        tracker.onGameLaunched("snes_1", "Chrono Trigger")
        fakeClock += 45_000L
        assertEquals(1, tracker.finishActiveSessionIfAny())
        assertEquals(1, dao.addedMinutes["snes_1"])

        // 155s rounds to 3 minutes (cumulative 4)
        tracker.onGameLaunched("snes_1", "Chrono Trigger")
        fakeClock += 155_000L
        assertEquals(3, tracker.finishActiveSessionIfAny())
        assertEquals(4, dao.addedMinutes["snes_1"])

        // Calling finish again with no active session is a no-op
        assertEquals(0, tracker.finishActiveSessionIfAny())
        assertEquals(4, dao.addedMinutes["snes_1"])
    }
}
