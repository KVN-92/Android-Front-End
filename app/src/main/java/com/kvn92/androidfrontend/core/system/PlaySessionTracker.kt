package com.kvn92.androidfrontend.core.system

import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.dao.ShortcutDao
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.SuspendedGameSession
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
    val launchedOnBottomScreen: Boolean = false,
    val emulatorPackageName: String? = null,
    val romUri: String? = null,
    val retroArchCore: String? = null,
    val clearLogoUrl: String? = null,
    val accumulatedElapsedMs: Long = 0L
)

/**
 * Tracks active game or Android app launch duration, exposes it to the live
 * In-Game Companion screen, manages suspended emulator sessions across Home returns,
 * tracks open emulator packages for clean switching, and persists rounded play minutes into Room.
 */
class PlaySessionTracker(
    private val gameDao: GameDao,
    private val shortcutDao: ShortcutDao? = null,
    private val clockMs: () -> Long = System::currentTimeMillis
) {
    private val mutex = Mutex()
    private val _activeSession = MutableStateFlow<ActivePlaySession?>(null)
    val activeSession: StateFlow<ActivePlaySession?> = _activeSession.asStateFlow()

    private val _suspendedSession = MutableStateFlow<SuspendedGameSession?>(null)
    val suspendedSession: StateFlow<SuspendedGameSession?> = _suspendedSession.asStateFlow()

    private val _trackedOpenEmulatorPackages = MutableStateFlow<Set<String>>(emptySet())
    val trackedOpenEmulatorPackages: StateFlow<Set<String>> = _trackedOpenEmulatorPackages.asStateFlow()

    suspend fun onGameLaunched(gameId: String, gameTitle: String) {
        val now = clockMs()
        val session = ActivePlaySession(
            gameId = gameId,
            gameTitle = gameTitle,
            startedAtEpochMs = now
        )
        mutex.withLock {
            _activeSession.value = session
            _suspendedSession.value = null
        }
        gameDao.recordLaunched(gameId, now)
    }

    suspend fun onGameLaunched(
        game: GameItem,
        emulatorLabel: String? = null,
        emulatorPackageName: String? = null,
        romUri: String? = game.romUri,
        retroArchCore: String? = game.overrideRetroArchCore,
        isResume: Boolean = false
    ) {
        val now = clockMs()
        val session = mutex.withLock {
            val currentSuspended = _suspendedSession.value
            val priorElapsedMs = if (isResume && currentSuspended?.gameId == game.id) {
                currentSuspended.sessionElapsedMs
            } else {
                0L
            }
            val nextSession = ActivePlaySession(
                gameId = game.id,
                gameTitle = game.displayTitle,
                startedAtEpochMs = now,
                consoleId = game.consoleId,
                artUrl = game.heroArtUrl ?: game.screenshotUrl ?: game.boxArtUrl,
                raGameId = game.raGameIdOverride,
                guideUri = game.guideUriOverride,
                emulatorLabel = emulatorLabel,
                emulatorPackageName = emulatorPackageName,
                romUri = romUri,
                retroArchCore = retroArchCore,
                clearLogoUrl = game.clearLogoUrl,
                accumulatedElapsedMs = priorElapsedMs
            )
            _activeSession.value = nextSession
            _suspendedSession.value = null
            if (!emulatorPackageName.isNullOrBlank()) {
                _trackedOpenEmulatorPackages.value = _trackedOpenEmulatorPackages.value + emulatorPackageName
            }
            nextSession
        }
        if (!isResume) {
            gameDao.recordLaunched(session.gameId, now)
        }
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

    suspend fun suspendActiveSessionIfAny(): Int {
        val now = clockMs()
        val session = mutex.withLock {
            val active = _activeSession.value ?: return 0
            _activeSession.value = null
            val segmentElapsedMs = (now - active.startedAtEpochMs).coerceAtLeast(0L)
            val totalElapsedMs = active.accumulatedElapsedMs + segmentElapsedMs
            if (active.appPackageName == null &&
                !active.emulatorPackageName.isNullOrBlank() &&
                !active.romUri.isNullOrBlank()
            ) {
                _suspendedSession.value = SuspendedGameSession(
                    gameId = active.gameId,
                    gameTitle = active.gameTitle,
                    consoleId = active.consoleId.orEmpty(),
                    romUri = active.romUri,
                    emulatorPackageName = active.emulatorPackageName,
                    emulatorLabel = active.emulatorLabel ?: active.emulatorPackageName,
                    retroArchCore = active.retroArchCore,
                    artUrl = active.artUrl,
                    clearLogoUrl = active.clearLogoUrl,
                    suspendedAtEpochMs = now,
                    sessionElapsedMs = totalElapsedMs
                )
                _trackedOpenEmulatorPackages.value = _trackedOpenEmulatorPackages.value + active.emulatorPackageName
            }
            active
        }
        return persistSegmentPlayTime(session, now)
    }

    suspend fun finishActiveSessionIfAny(clearSuspendedIfActivePresent: Boolean = true): Int {
        val now = clockMs()
        val session = mutex.withLock {
            val active = _activeSession.value ?: return 0
            _activeSession.value = null
            if (clearSuspendedIfActivePresent) {
                _suspendedSession.value = null
                active.emulatorPackageName?.takeIf { it.isNotBlank() }?.let { pkg ->
                    _trackedOpenEmulatorPackages.value = _trackedOpenEmulatorPackages.value - pkg
                }
            }
            active
        }
        return persistSegmentPlayTime(session, now)
    }

    fun dismissSuspendedSession(): Set<String> {
        val packages = LinkedHashSet<String>()
        _suspendedSession.value?.emulatorPackageName?.takeIf { it.isNotBlank() }?.let(packages::add)
        _activeSession.value?.emulatorPackageName?.takeIf { it.isNotBlank() }?.let(packages::add)
        packages.addAll(_trackedOpenEmulatorPackages.value)
        _suspendedSession.value = null
        _activeSession.value = null
        _trackedOpenEmulatorPackages.value = emptySet()
        return packages
    }

    fun clearSuspendedAndOpenPackages(closedPackages: Collection<String> = emptyList()) {
        if (closedPackages.isEmpty()) {
            _suspendedSession.value = null
            _trackedOpenEmulatorPackages.value = emptySet()
            return
        }
        markPackagesClosed(closedPackages)
    }

    fun markPackagesClosed(packages: Collection<String>) {
        if (packages.isEmpty()) return
        val pkgSet = packages.toSet()
        _trackedOpenEmulatorPackages.value = _trackedOpenEmulatorPackages.value - pkgSet
        if (_suspendedSession.value?.emulatorPackageName in pkgSet) {
            _suspendedSession.value = null
        }
    }

    private suspend fun persistSegmentPlayTime(session: ActivePlaySession, now: Long): Int {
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
    }
}
