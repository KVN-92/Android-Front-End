package com.kvn92.androidfrontend.core.system

import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.dao.ShortcutDao
import com.kvn92.androidfrontend.data.model.GameItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class ActivePlaySession(
    val gameId: String,
    val gameTitle: String,
    val startedAtEpochMs: Long,
    val appPackageName: String? = null,
    val consoleId: String? = null,
    val artUrl: String? = null,
    val raGameId: String? = null,
    val guideUri: String? = null,
    val emulatorLabel: String? = null,
    val emulatorPackageName: String? = null,
    val launchedOnBottomScreen: Boolean = false
)

data class LastStandaloneLaunch(
    val gameId: String,
    val packageName: String,
    val launchedAtEpochMs: Long
)

/**
 * Tracks active game or Android app launch duration, exposes it to the live
 * In-Game Companion screen, and persists rounded play minutes into Room on return.
 */
class PlaySessionTracker(
    private val gameDao: GameDao,
    private val shortcutDao: ShortcutDao? = null,
    private val clockMs: () -> Long = System::currentTimeMillis
) {
    private val mutex = Mutex()
    private val _activeSession = MutableStateFlow<ActivePlaySession?>(null)
    val activeSession: StateFlow<ActivePlaySession?> = _activeSession.asStateFlow()

    private val _lastStandaloneLaunch = MutableStateFlow<LastStandaloneLaunch?>(null)
    val lastStandaloneLaunch: StateFlow<LastStandaloneLaunch?> = _lastStandaloneLaunch.asStateFlow()

    fun shouldShowDolphinSwitchTip(nextGameId: String, nextPackageName: String): Boolean =
        isDolphinSwitch(_lastStandaloneLaunch.value, nextGameId, nextPackageName)

    fun recordStandaloneLaunch(gameId: String, packageName: String) {
        _lastStandaloneLaunch.value = LastStandaloneLaunch(
            gameId = gameId,
            packageName = packageName,
            launchedAtEpochMs = clockMs()
        )
    }

    suspend fun onGameLaunched(gameId: String, gameTitle: String) {
        val now = clockMs()
        val session = ActivePlaySession(
            gameId = gameId,
            gameTitle = gameTitle,
            startedAtEpochMs = now
        )
        mutex.withLock {
            _activeSession.value = session
        }
        gameDao.recordLaunched(gameId, now)
    }

    suspend fun onGameLaunched(
        game: GameItem,
        emulatorLabel: String? = null,
        emulatorPackageName: String? = null,
        launchedOnBottomScreen: Boolean = false
    ) {
        val now = clockMs()
        val session = ActivePlaySession(
            gameId = game.id,
            gameTitle = game.displayTitle,
            startedAtEpochMs = now,
            consoleId = game.consoleId,
            artUrl = game.boxArtUrl ?: game.heroArtUrl,
            raGameId = game.raGameIdOverride,
            guideUri = game.guideUriOverride,
            emulatorLabel = emulatorLabel,
            emulatorPackageName = emulatorPackageName,
            launchedOnBottomScreen = launchedOnBottomScreen
        )
        mutex.withLock {
            _activeSession.value = session
        }
        gameDao.recordLaunched(game.id, now)
    }

    suspend fun onAppLaunched(
        packageName: String,
        label: String,
        launchedOnBottomScreen: Boolean = false
    ) {
        val now = clockMs()
        val session = ActivePlaySession(
            gameId = "app:$packageName",
            gameTitle = label,
            startedAtEpochMs = now,
            appPackageName = packageName,
            emulatorLabel = "Android App",
            launchedOnBottomScreen = launchedOnBottomScreen
        )
        mutex.withLock {
            _activeSession.value = session
        }
        shortcutDao?.recordAppLaunch(packageName, now)
    }

    suspend fun finishActiveSessionIfAny(): Int {
        val session = mutex.withLock {
            _activeSession.value.also { _activeSession.value = null }
        } ?: return 0

        val now = clockMs()
        val elapsedMs = (now - session.startedAtEpochMs).coerceAtLeast(0L)
        if (elapsedMs < MIN_COUNTED_DURATION_MS) return 0

        val minutes = ((elapsedMs + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
        val appPkg = session.appPackageName
        if (appPkg != null) {
            shortcutDao?.addAppPlayTime(appPkg, minutes, now)
        } else {
            gameDao.addPlayTime(session.gameId, minutes, now)
        }
        return minutes
    }

    companion object {
        private const val MIN_COUNTED_DURATION_MS = 30_000L

        fun isDolphinSwitch(
            previous: LastStandaloneLaunch?,
            nextGameId: String,
            nextPackageName: String
        ): Boolean {
            if (previous == null) return false
            if (!nextPackageName.contains("dolphin", ignoreCase = true)) return false
            return previous.packageName.equals(nextPackageName, ignoreCase = true) &&
                previous.gameId != nextGameId
        }
    }
}
