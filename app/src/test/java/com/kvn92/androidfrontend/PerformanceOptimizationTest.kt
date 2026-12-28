package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.system.ResumeRefreshGate
import com.kvn92.androidfrontend.data.local.LauncherDatabase
import com.kvn92.androidfrontend.data.local.LauncherPreferences
import com.kvn92.androidfrontend.ui.components.BackgroundFramePacing
import com.kvn92.androidfrontend.ui.components.CoverFlowDeckMath
import com.kvn92.androidfrontend.viewmodel.SettingsCategory
import com.kvn92.androidfrontend.viewmodel.SettingsRow
import com.kvn92.androidfrontend.viewmodel.SettingsSubSectionId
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
        assertEquals(SettingsCategory.APPEARANCE, SettingsCategory.categoryForRow(SettingsRow.BATTERY_SAVER_MODE))
        assertEquals(SettingsSubSectionId.APPEARANCE, SettingsCategory.subSectionForRow(SettingsRow.BATTERY_SAVER_MODE).id)
    }

    @Test
    fun launcherDatabase_migration9To10MetadataIsValid() {
        assertEquals(9, LauncherDatabase.MIGRATION_9_10.startVersion)
        assertEquals(10, LauncherDatabase.MIGRATION_9_10.endVersion)
    }
}
