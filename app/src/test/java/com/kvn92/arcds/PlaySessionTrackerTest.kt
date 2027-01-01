package com.kvn92.arcds

import com.kvn92.arcds.core.system.PlaySessionTracker
import com.kvn92.arcds.data.local.dao.GameDao
import com.kvn92.arcds.data.local.dao.ShortcutDao
import com.kvn92.arcds.data.local.entity.AppShortcutEntity
import com.kvn92.arcds.data.local.entity.GameEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PlaySessionTrackerTest {

    private class FakeGameDao : GameDao {
        var lastLaunchedGameId: String? = null
        var lastLaunchedTs: Long = 0L
        val addedMinutes = mutableMapOf<String, Int>()

        override fun observeAll(): Flow<List<GameEntity>> = MutableStateFlow(emptyList())
        override fun observeLocalOnly(): Flow<List<GameEntity>> = MutableStateFlow(emptyList())
        override fun observeLocalCatalogSlim(): Flow<List<GameEntity>> = MutableStateFlow(emptyList())
        override suspend fun getLocalCatalogSlimOnce(): List<GameEntity> = emptyList()
        override suspend fun countAllGamesOnce(): Int = 0
        override suspend fun getLocalOnlyOnce(): List<GameEntity> = emptyList()
        override fun observeCloudForRomm(): Flow<List<GameEntity>> = MutableStateFlow(emptyList())
        override fun observeVisibleLocalCount(): Flow<Int> = MutableStateFlow(0)
        override fun observeVisibleCloudCount(): Flow<Int> = MutableStateFlow(0)
        override suspend fun getByIdsOnce(ids: List<String>): List<GameEntity> = emptyList()
        override fun observeByConsole(consoleId: String): Flow<List<GameEntity>> = MutableStateFlow(emptyList())
        override suspend fun getAllOnce(): List<GameEntity> = emptyList()
        override suspend fun getById(gameId: String): GameEntity? = null
        override suspend fun upsertAll(games: List<GameEntity>) = Unit
        override suspend fun setFavorite(gameId: String, isFavorite: Boolean) = Unit
        override suspend fun setHidden(gameId: String, isHidden: Boolean) = Unit
        override suspend fun setCustomTitle(gameId: String, customTitle: String?) = Unit
        override suspend fun setEmulatorOverride(gameId: String, profileId: String?, retroArchCore: String?) = Unit
        override suspend fun setRaGameIdOverride(gameId: String, raGameId: String?) = Unit
        override suspend fun setRomMd5Hash(gameId: String, md5Hash: String?) = Unit
        override suspend fun setGuideOverride(gameId: String, guideUri: String?, bookmarkPage: Int) = Unit
        override suspend fun setGuideBookmark(gameId: String, bookmarkPage: Int) = Unit
        override suspend fun setNotes(gameId: String, notes: String) = Unit
        override suspend fun recordLaunched(gameId: String, timestampMs: Long) {
            lastLaunchedGameId = gameId
            lastLaunchedTs = timestampMs
        }
        override suspend fun addPlayTime(gameId: String, deltaMinutes: Int, timestampMs: Long) {
            addedMinutes[gameId] = (addedMinutes[gameId] ?: 0) + deltaMinutes
            lastLaunchedTs = timestampMs
        }
        override suspend fun updateArtwork(gameId: String, boxArtUrl: String?, heroArtUrl: String?) = Unit
        override suspend fun updateExtendedArtwork(
            gameId: String,
            boxArtUrl: String?,
            heroArtUrl: String?,
            clearLogoUrl: String?,
            screenshotUrl: String?
        ) = Unit
        override suspend fun setVideoOverride(gameId: String, videoUri: String?) = Unit
        override suspend fun updateRomUri(gameId: String, romUri: String?) = Unit
        override suspend fun updateRomLocation(
            gameId: String,
            romUri: String?,
            storageSource: String,
            isStorageOffline: Boolean
        ) = Unit
        override suspend fun restoreUserProgress(
            gameId: String,
            isFavorite: Boolean,
            playTimeMinutes: Int,
            lastPlayedEpochMs: Long?
        ) = Unit
        override suspend fun restorePass4Metadata(
            gameId: String,
            customTitle: String?,
            isHidden: Boolean,
            overrideEmulatorProfileId: String?,
            overrideRetroArchCore: String?,
            raGameIdOverride: String?,
            notes: String
        ) = Unit
        override suspend fun setPlayStatus(gameId: String, playStatus: String) = Unit
        override suspend fun updateScrapedArtworkAndMetadata(
            gameId: String,
            boxArtUrl: String?,
            heroArtUrl: String?,
            clearLogoUrl: String?,
            screenshotUrl: String?,
            description: String,
            releaseYear: Int?,
            developer: String?,
            publisher: String?,
            genre: String?,
            players: String?,
            rating: Float?,
            videoPreviewUrl: String?,
            metacriticScore: Int?,
            box3dArtUrl: String?,
            spineArtUrl: String?,
            boxBackArtUrl: String?,
            boxFullArtUrl: String?,
            cartDiscArtUrl: String?,
            titleScreenUrl: String?,
            bannerArtUrl: String?,
            launchboxDbId: Int?
        ) = Unit
        override suspend fun restoreExtendedMetadata(
            gameId: String,
            playStatus: String,
            developer: String?,
            publisher: String?,
            genre: String?,
            players: String?,
            rating: Float?
        ) = Unit
        override suspend fun getByConsoleOnce(consoleId: String): List<GameEntity> = emptyList()
        override suspend fun getAllCloudGameIds(): List<String> = emptyList()
        override suspend fun deleteByIdsChunk(ids: List<String>) = Unit
        override suspend fun deleteAllCloudGames() = Unit
        override suspend fun deleteCloudGamesNotIn(keepIds: List<String>) = Unit
        override suspend fun deleteNotIn(keepIds: List<String>) = Unit
        override suspend fun deleteAll() = Unit
    }

    private class FakeShortcutDao : ShortcutDao {
        val addedAppMinutes = mutableMapOf<String, Int>()
        override fun observeAppShortcuts(): Flow<List<AppShortcutEntity>> = MutableStateFlow(emptyList())
        override suspend fun getAppShortcutsOnce(): List<AppShortcutEntity> = emptyList()
        override suspend fun upsertAppShortcut(shortcut: AppShortcutEntity) = Unit
        override suspend fun upsertAppShortcuts(shortcuts: List<AppShortcutEntity>) = Unit
        override suspend fun recordAppLaunch(packageName: String, timestampMs: Long) = Unit
        override suspend fun setPinnedToHome(packageName: String, pinned: Boolean) = Unit
        override suspend fun addAppPlayTime(packageName: String, deltaMinutes: Int, timestampMs: Long) {
            addedAppMinutes[packageName] = (addedAppMinutes[packageName] ?: 0) + deltaMinutes
        }
        override suspend fun setPreferredLaunchScreen(packageName: String, preferredScreen: String?) = Unit
        override suspend fun setCustomCategory(packageName: String, category: String?) = Unit
    }

    @Test
    fun finishActiveSessionAppliesThirtySecondRoundingRule() = runTest {
        var fakeClock = 1_000L
        val dao = FakeGameDao()
        val tracker = PlaySessionTracker(gameDao = dao, clockMs = { fakeClock })

        assertNull(tracker.activeSession.value)

        // < 30s adds 0 minutes
        tracker.onGameLaunched("snes_1", "Chrono Trigger")
        assertNotNull(tracker.activeSession.value)
        fakeClock += 29_000L
        assertEquals(0, tracker.finishActiveSessionIfAny())
        assertNull(tracker.activeSession.value)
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

    @Test
    fun tracksNativeAppPlayTimeAndLiveSessionState() = runTest {
        var fakeClock = 5_000L
        val gameDao = FakeGameDao()
        val shortcutDao = FakeShortcutDao()
        val tracker = PlaySessionTracker(gameDao = gameDao, shortcutDao = shortcutDao, clockMs = { fakeClock })

        tracker.onAppLaunched("com.example.game", "Indie Game")
        assertEquals("com.example.game", tracker.activeSession.value?.appPackageName)
        fakeClock += 125_000L
        val minutes = tracker.finishActiveSessionIfAny()
        assertEquals(2, minutes)
        assertEquals(2, shortcutDao.addedAppMinutes["com.example.game"])
        assertNull(tracker.activeSession.value)
    }
}
