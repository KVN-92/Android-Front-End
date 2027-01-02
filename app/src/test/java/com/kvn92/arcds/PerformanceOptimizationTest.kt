package com.kvn92.arcds

import com.kvn92.arcds.core.system.InstalledAppInfo
import com.kvn92.arcds.core.system.LibraryQueryEngine
import com.kvn92.arcds.core.system.ResumeRefreshGate
import com.kvn92.arcds.data.local.LauncherDatabase
import com.kvn92.arcds.data.local.LauncherPreferences
import com.kvn92.arcds.data.model.AnimatedBackgroundStyle
import com.kvn92.arcds.data.model.AppShortcut
import com.kvn92.arcds.data.model.ConsoleInfo
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.ui.components.BackgroundFramePacing
import com.kvn92.arcds.ui.components.CoverFlowDeckMath
import com.kvn92.arcds.viewmodel.SettingsCategory
import com.kvn92.arcds.viewmodel.SettingsRow
import com.kvn92.arcds.viewmodel.SettingsSubSectionId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformanceOptimizationTest {

    @Test
    fun backgroundFramePacing_enforces30FpsCap() {
        val interval = BackgroundFramePacing.FRAME_INTERVAL_30FPS_NS
        assertTrue(BackgroundFramePacing.shouldRenderFrame(frameNanos = 1_000L, lastRenderedNanos = 0L))
        assertFalse(BackgroundFramePacing.shouldRenderFrame(frameNanos = 16_000_000L, lastRenderedNanos = 1_000L))
        assertTrue(BackgroundFramePacing.shouldRenderFrame(frameNanos = 1_000L + interval, lastRenderedNanos = 1_000L))
    }

    @Test
    fun backgroundFramePacing_quantizesSpriteWidthsCleanly() {
        assertEquals(BackgroundFramePacing.MIN_SPRITE_WIDTH_PX, BackgroundFramePacing.quantizeSpriteWidthPx(12f))
        assertEquals(128, BackgroundFramePacing.quantizeSpriteWidthPx(126f))
        assertEquals(BackgroundFramePacing.MAX_SPRITE_WIDTH_PX, BackgroundFramePacing.quantizeSpriteWidthPx(999f))
    }

    @Test
    fun coverFlowRenderIndexRange_clampsWingsWhilePreservingVisibleRangeContract() {
        assertEquals(3..17, CoverFlowDeckMath.visibleIndexRange(centerIndex = 10, itemCount = 20))
        assertEquals(6..14, CoverFlowDeckMath.renderIndexRange(centerIndex = 10, itemCount = 20, maxHalfWindow = 4))
        assertEquals(7..13, CoverFlowDeckMath.renderIndexRange(centerIndex = 10, itemCount = 20, maxHalfWindow = 3))
        assertEquals(0..4, CoverFlowDeckMath.renderIndexRange(centerIndex = 0, itemCount = 20, maxHalfWindow = 4))
        assertEquals(16..19, CoverFlowDeckMath.renderIndexRange(centerIndex = 19, itemCount = 20, maxHalfWindow = 3))
        assertTrue(CoverFlowDeckMath.renderIndexRange(centerIndex = 0, itemCount = 0).isEmpty())
    }

    @Test
    fun resumeRefreshGate_enforcesCooldownsAndForceOverrides() {
        var nowMs = 1_000_000L
        val gate = ResumeRefreshGate(
            storageScanCooldownMs = 300_000L,
            packageQueryCooldownMs = 120_000L,
            clockMs = { nowMs }
        )

        // First call always runs
        assertTrue(gate.shouldRunStorageRefresh())
        assertTrue(gate.shouldRunPackageRefresh())

        // Subsequent calls inside cooldown are skipped
        nowMs += 30_000L
        assertFalse(gate.shouldRunStorageRefresh())
        assertFalse(gate.shouldRunPackageRefresh())

        // Force bypasses cooldown
        assertTrue(gate.shouldRunStorageRefresh(force = true))
        assertFalse(gate.shouldRunStorageRefresh())

        // Package cooldown expires at 120s
        nowMs += 100_000L
        assertTrue(gate.shouldRunPackageRefresh())
        assertFalse(gate.shouldRunStorageRefresh())

        // Storage cooldown expires at 300s after forced run
        nowMs += 200_000L
        assertTrue(gate.shouldRunStorageRefresh())

        // Explicit invalidation resets immediately
        gate.invalidatePackageRefresh()
        assertTrue(gate.shouldRunPackageRefresh())
    }

    @Test
    fun batterySaverPreferenceAndSettingsPlacement_areConsistent() {
        val defaults = LauncherPreferences()
        assertFalse(defaults.batterySaverMode)
        assertFalse(defaults.effectiveBatterySaverMode)
        assertEquals(SettingsCategory.SYSTEM, SettingsCategory.categoryForRow(SettingsRow.PERFORMANCE_MODE))
        assertEquals(SettingsSubSectionId.PERFORMANCE_AND_READINESS, SettingsCategory.subSectionForRow(SettingsRow.PERFORMANCE_MODE).id)
    }

    @Test
    fun launcherDatabase_migration9To10MetadataIsValid() {
        assertEquals(9, LauncherDatabase.MIGRATION_9_10.startVersion)
        assertEquals(10, LauncherDatabase.MIGRATION_9_10.endVersion)
    }

    @Test
    fun backgroundFramePacing_smartTargetFpsAnd15sIdleRestAreEnforced() {
        assertEquals(18, BackgroundFramePacing.smartTargetFps(AnimatedBackgroundStyle.OBSIDIAN_MIST, 60, isIdleAtRest = false))
        assertEquals(20, BackgroundFramePacing.smartTargetFps(AnimatedBackgroundStyle.AURORA_CURTAINS, 60, isIdleAtRest = false))
        assertEquals(20, BackgroundFramePacing.smartTargetFps(AnimatedBackgroundStyle.AMBIENT_ORBS, 30, isIdleAtRest = false))
        assertEquals(15, BackgroundFramePacing.smartTargetFps(AnimatedBackgroundStyle.AMBIENT_ORBS, 15, isIdleAtRest = false))
        assertEquals(60, BackgroundFramePacing.smartTargetFps(AnimatedBackgroundStyle.HORIZON_GRID, 60, isIdleAtRest = false))
        assertEquals(0, BackgroundFramePacing.smartTargetFps(AnimatedBackgroundStyle.OBSIDIAN_MIST, 60, isIdleAtRest = true))
        assertEquals(0, BackgroundFramePacing.smartTargetFps(AnimatedBackgroundStyle.OFF, 60, isIdleAtRest = false))
        assertEquals(0, BackgroundFramePacing.smartTargetFps(AnimatedBackgroundStyle.MONOLITH_TOWERS, 60, isIdleAtRest = false, motionMode = com.kvn92.arcds.data.model.BackgroundMotionMode.STATIC))
        assertEquals(15, BackgroundFramePacing.smartTargetFps(AnimatedBackgroundStyle.DUAL_SPOTLIGHTS, 60, isIdleAtRest = false))
        assertEquals(15, BackgroundFramePacing.smartTargetFps(AnimatedBackgroundStyle.DUAL_SPOTLIGHTS, 60, isIdleAtRest = true))
        assertEquals(10, BackgroundFramePacing.smartTargetFps(AnimatedBackgroundStyle.DUAL_SPOTLIGHTS, 10, isIdleAtRest = false))
        assertEquals(0, BackgroundFramePacing.smartTargetFps(AnimatedBackgroundStyle.DUAL_SPOTLIGHTS, 60, isIdleAtRest = false, motionMode = com.kvn92.arcds.data.model.BackgroundMotionMode.STATIC))
        assertEquals(20, BackgroundFramePacing.smartTargetFps(AnimatedBackgroundStyle.LIQUID_MESH, 60, isIdleAtRest = false))
        assertEquals(20, BackgroundFramePacing.smartTargetFps(AnimatedBackgroundStyle.TOPOGRAPHIC_CONTOURS, 60, isIdleAtRest = false))

        assertEquals(15_000L, BackgroundFramePacing.IDLE_REST_TIMEOUT_MS)
        assertFalse(BackgroundFramePacing.isIdleAtRest(nowElapsedMs = 24_999L, lastInteractionElapsedMs = 10_000L, isStressRunning = false))
        assertTrue(BackgroundFramePacing.isIdleAtRest(nowElapsedMs = 25_000L, lastInteractionElapsedMs = 10_000L, isStressRunning = false))
        assertFalse(BackgroundFramePacing.isIdleAtRest(nowElapsedMs = 99_000L, lastInteractionElapsedMs = 10_000L, isStressRunning = true))
        assertEquals(55L, BackgroundFramePacing.delayMsForFps(18))
        assertEquals(Long.MAX_VALUE, BackgroundFramePacing.delayMsForFps(0))
    }

    @Test
    fun libraryQueryEngine_searchPreparedMatchesSearchAllAcrossQueries() {
        val consoles = listOf(
            ConsoleInfo(id = "snes", name = "Super Nintendo", shortName = "SNES", manufacturer = "Nintendo", releaseYear = 1990, bio = "16-bit console.", gameCount = 2),
            ConsoleInfo(id = "gba", name = "Game Boy Advance", shortName = "GBA", manufacturer = "Nintendo", releaseYear = 2001, bio = "32-bit handheld.", gameCount = 1)
        )
        val games = listOf(
            GameItem(id = "g1", consoleId = "snes", title = "Chrono Trigger", developer = "Square", genre = "RPG", isFavorite = true, lastPlayedEpochMs = 200L),
            GameItem(id = "g2", consoleId = "snes", title = "Super Metroid", developer = "Nintendo", genre = "Action", isFavorite = false, lastPlayedEpochMs = 100L),
            GameItem(id = "g3", consoleId = "gba", title = "Metroid Fusion", developer = "Nintendo", genre = "Action", romUri = "romm://99/Metroid.gba"),
            GameItem(id = "g4", consoleId = "gba", title = "Hidden Game", isHidden = true)
        )
        val apps = listOf(
            InstalledAppInfo(
                shortcut = AppShortcut(
                    packageName = "org.dolphinemu.dolphinemu",
                    activityName = "org.dolphinemu.dolphinemu.ui.main.MainActivity",
                    label = "Dolphin Emulator",
                    isGame = false
                )
            )
        )

        val prepared = LibraryQueryEngine.prepareSearchIndex(consoles, games, apps)
        for (query in listOf("", "  ", "snes", "metroid", "square", "dolphin", "rpg")) {
            val expected = LibraryQueryEngine.searchAll(query, consoles, games, apps)
            val actual = LibraryQueryEngine.searchPrepared(prepared, query)
            assertEquals("Query '$query' mismatch", expected, actual)
        }
    }
}
