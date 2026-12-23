package com.kvn92.androidfrontend.core.system

import com.kvn92.androidfrontend.data.local.dao.GameDao
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class ActivePlaySession(
    val gameId: String,
    val gameTitle: String,
    val startedAtEpochMs: Long
)

/**
 * Tracks active game launch duration and persists rounded play minutes into Room
 * when the user returns to the launcher.
 */
class PlaySessionTracker(
    private val gameDao: GameDao,
    private val clockMs: () -> Long = System::currentTimeMillis
) {
    private val mutex = Mutex()
    private var activeSession: ActivePlaySession? = null

    suspend fun onGameLaunched(gameId: String, gameTitle: String) {
        val now = clockMs()
        mutex.withLock {
            activeSession = ActivePlaySession(
                gameId = gameId,
                gameTitle = gameTitle,
                startedAtEpochMs = now
            )
        }
        gameDao.recordLaunched(gameId, now)
    }

    suspend fun finishActiveSessionIfAny(): Int {
        val session = mutex.withLock {
            activeSession.also { activeSession = null }
        } ?: return 0

        val now = clockMs()
        val elapsedMs = (now - session.startedAtEpochMs).coerceAtLeast(0L)
        if (elapsedMs < MIN_COUNTED_DURATION_MS) return 0

        val minutes = ((elapsedMs + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
        gameDao.addPlayTime(session.gameId, minutes, now)
        return minutes
    }

    companion object {
        private const val MIN_COUNTED_DURATION_MS = 30_000L
    }
}
