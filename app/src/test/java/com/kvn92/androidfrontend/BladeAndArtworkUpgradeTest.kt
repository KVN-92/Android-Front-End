package com.kvn92.androidfrontend

import android.content.ContextWrapper
import com.kvn92.androidfrontend.core.display.DualScreenEngine
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.ControllerInputRouter
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.data.model.CompanionTab
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LeftBladeTab
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.androidfrontend.ui.components.ConsoleBundledArtwork
import com.kvn92.androidfrontend.viewmodel.LauncherSessionCoordinator
import com.kvn92.androidfrontend.viewmodel.QuickSettingControl
import com.kvn92.androidfrontend.viewmodel.QuickSettingsGridModel
import com.kvn92.androidfrontend.viewmodel.SettingsCategory
import com.kvn92.androidfrontend.viewmodel.SettingsRow
import com.kvn92.androidfrontend.viewmodel.SettingsSubSectionId
import com.kvn92.androidfrontend.viewmodel.SettingsUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BladeAndArtworkUpgradeTest {

    @Test
    fun quickSettingsGridModel_hasSlidersFirstAndNoOrphanHalfRowsAcrossAllPermutations() {
        val hubs = listOf(LauncherHub.LIBRARY, LauncherHub.APPS)
        val dualModes = listOf(false, true)

        for (hub in hubs) {
            for (hasDual in dualModes) {
                val rows = QuickSettingsGridModel.buildRows(activeHub = hub, hasDualScreen = hasDual)
                val flat = rows.flatten()

                assertEquals(listOf(QuickSettingControl.BRIGHTNESS_SLIDER), rows[0])
                assertEquals(listOf(QuickSettingControl.VOLUME_SLIDER), rows[1])

                val tileRows = rows.drop(2)
                assertTrue(tileRows.isNotEmpty())
                for ((idx, row) in tileRows.withIndex()) {
                    if (row.size == 1) {
                        assertEquals("Only bottom row may be single-wide", tileRows.lastIndex, idx)
                        assertEquals(
                            "Single-wide bottom row must be ANDROID_SETTINGS",
                            QuickSettingControl.ANDROID_SETTINGS,
                            row.first()
                        )
                    } else {
                        assertEquals(2, row.size)
                    }
                }

                assertFalse(QuickSettingControl.SWAP_SCREENS in flat)
                assertEquals(hub == LauncherHub.APPS, QuickSettingControl.APPS_FILTER in flat)
                assertTrue(QuickSettingControl.WIFI in flat)
                assertTrue(QuickSettingControl.BLUETOOTH in flat)
                assertTrue(QuickSettingControl.MUTE_AUDIO in flat)
                assertFalse(QuickSettingControl.AUTO_BRIGHTNESS in flat)
                assertTrue(QuickSettingControl.HAPTICS in flat)
                assertTrue(QuickSettingControl.MENU_SOUNDS in flat)
                assertFalse(QuickSettingControl.SEARCH_GAMES in flat)
                assertTrue(QuickSettingControl.ANDROID_SETTINGS in flat)
            }
        }
    }

    @Test
    fun quickSettingsGridModel_moveFocusPreservesPreferredColumnAndClampsEdges() {
        val rows = QuickSettingsGridModel.buildRows(
            activeHub = LauncherHub.APPS,
            hasDualScreen = true
        )
        // Row 0: Brightness, Row 1: Volume, Row 2: [WIFI, BT], Row 3: [MUTE, AUTO], ...
        val (rightTile, colAfterRight) = QuickSettingsGridModel.moveFocus(
            rows = rows,
            currentIndex = 2, // WIFI
            direction = ControllerCommand.MOVE_RIGHT,
            preferredColumn = 0
        )
        assertEquals(3, rightTile) // BLUETOOTH
        assertEquals(1, colAfterRight)

        // Clamp on right edge
        val (clampedRight, colAfterClampRight) = QuickSettingsGridModel.moveFocus(
            rows = rows,
            currentIndex = rightTile,
            direction = ControllerCommand.MOVE_RIGHT,
            preferredColumn = colAfterRight
        )
        assertEquals(3, clampedRight)
        assertEquals(1, colAfterClampRight)

        // Up onto full-width Volume slider preserves preferredColumn = 1
        val (volumeIdx, colOnVolume) = QuickSettingsGridModel.moveFocus(
            rows = rows,
            currentIndex = rightTile,
            direction = ControllerCommand.MOVE_UP,
            preferredColumn = colAfterRight
        )
        assertEquals(1, volumeIdx)
        assertEquals(1, colOnVolume)

        // Down back into 2-column grid lands on right column (BLUETOOTH)
        val (backToBt, colBackToBt) = QuickSettingsGridModel.moveFocus(
            rows = rows,
            currentIndex = volumeIdx,
            direction = ControllerCommand.MOVE_DOWN,
            preferredColumn = colOnVolume
        )
        assertEquals(3, backToBt)
        assertEquals(1, colBackToBt)

        // Left switches to WIFI (col 0) and clamps on left edge
        val (wifiIdx, colOnWifi) = QuickSettingsGridModel.moveFocus(
            rows = rows,
            currentIndex = backToBt,
            direction = ControllerCommand.MOVE_LEFT,
            preferredColumn = colBackToBt
        )
        assertEquals(2, wifiIdx)
        assertEquals(0, colOnWifi)
        val (clampedLeft, _) = QuickSettingsGridModel.moveFocus(
            rows = rows,
            currentIndex = wifiIdx,
            direction = ControllerCommand.MOVE_LEFT,
            preferredColumn = colOnWifi
        )
        assertEquals(2, clampedLeft)

        // APPS hub has 7 tiles so the bottom row is single-wide ANDROID_SETTINGS;
        // moving down from right column clamps to col 0 and moving up restores col 1.
        val appsRows = QuickSettingsGridModel.buildRows(
            activeHub = LauncherHub.APPS,
            hasDualScreen = true
        )
        val lastIdx = appsRows.flatten().lastIndex
        assertEquals(listOf(QuickSettingControl.ANDROID_SETTINGS), appsRows.last())
        val (downToSettings, keptCol) = QuickSettingsGridModel.moveFocus(
            rows = appsRows,
            currentIndex = lastIdx - 1, // APPS_FILTER (col 1) above single-wide ANDROID_SETTINGS
            direction = ControllerCommand.MOVE_DOWN,
            preferredColumn = 1
        )
        assertEquals(lastIdx, downToSettings)
        assertEquals(1, keptCol)
        val (upBackRight, _) = QuickSettingsGridModel.moveFocus(
            rows = appsRows,
            currentIndex = downToSettings,
            direction = ControllerCommand.MOVE_UP,
            preferredColumn = keptCol
        )
        assertEquals(lastIdx - 1, upBackRight)
    }

    @Test
    fun sessionCoordinator_bladeSwitchingIsDirectionalAndHomeRestorePreservesCompanionTab() = runTest {
        val context = ContextWrapper(null)
        val inputRouter = ControllerInputRouter(clockMs = { 100L })
        val haptics = HapticFeedbackController(context)
        val bridge = AndroidSystemBridge(context)
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        try {
            val coordinator = LauncherSessionCoordinator(
                inputRouter = inputRouter,
                haptics = haptics,
                systemBridge = bridge,
                scope = scope
            )
            coordinator.selectHub(LauncherHub.SETTINGS)
            coordinator.selectCompanionTab(CompanionTab.GUIDES)

            // START always opens on PAGES
            inputRouter.emitVirtual(ControllerCommand.TOGGLE_QUICK_PANEL)
            runCurrent()
            assertTrue(coordinator.isQuickPanelOpen.value)
            assertEquals(LeftBladeTab.PAGES, coordinator.leftBladeTab.value)

            // RT / NEXT_HUB moves PAGES -> QUICK_SETTINGS and does NOT wrap back
            inputRouter.emitVirtual(ControllerCommand.TRIGGER_R2)
            runCurrent()
            assertEquals(LeftBladeTab.QUICK_SETTINGS, coordinator.leftBladeTab.value)
            inputRouter.emitVirtual(ControllerCommand.TRIGGER_R2)
            runCurrent()
            assertEquals(LeftBladeTab.QUICK_SETTINGS, coordinator.leftBladeTab.value)
            inputRouter.emitVirtual(ControllerCommand.NEXT_HUB)
            runCurrent()
            assertEquals(LeftBladeTab.QUICK_SETTINGS, coordinator.leftBladeTab.value)

            // LT / PREV_HUB moves QUICK_SETTINGS -> PAGES and does NOT wrap back
            inputRouter.emitVirtual(ControllerCommand.TRIGGER_L2)
            runCurrent()
            assertEquals(LeftBladeTab.PAGES, coordinator.leftBladeTab.value)
            inputRouter.emitVirtual(ControllerCommand.TRIGGER_L2)
            runCurrent()
            assertEquals(LeftBladeTab.PAGES, coordinator.leftBladeTab.value)
            inputRouter.emitVirtual(ControllerCommand.PREV_HUB)
            runCurrent()
            assertEquals(LeftBladeTab.PAGES, coordinator.leftBladeTab.value)

            // Directional NEXT_HUB also moves PAGES -> QUICK_SETTINGS
            inputRouter.emitVirtual(ControllerCommand.NEXT_HUB)
            runCurrent()
            assertEquals(LeftBladeTab.QUICK_SETTINGS, coordinator.leftBladeTab.value)

            // Home restore closes quick panel, jumps to Library, preserves companion tab
            coordinator.requestHomeRestore("Test Home Press")
            assertFalse(coordinator.isQuickPanelOpen.value)
            assertEquals(LauncherHub.LIBRARY, coordinator.activeHub.value)
            assertEquals(CompanionTab.GUIDES, coordinator.companionTab.value)

            // Re-opening Left Blade always resets to PAGES
            inputRouter.emitVirtual(ControllerCommand.TOGGLE_QUICK_PANEL)
            runCurrent()
            assertTrue(coordinator.isQuickPanelOpen.value)
            assertEquals(LeftBladeTab.PAGES, coordinator.leftBladeTab.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun dualScreenEngine_tracksCompanionResumedPausedAndStoppedLifecycle() = runTest {
        val engine = DualScreenEngine(ContextWrapper(null))
        assertFalse(engine.isCompanionResumedOn(2))
        assertFalse(engine.state.value.companionActivityActive)

        engine.onCompanionActivityResumed(2)
        assertTrue(engine.isCompanionResumedOn(2))
        assertFalse(engine.isCompanionResumedOn(0))
        assertTrue(engine.state.value.companionActivityActive)

        engine.onCompanionActivityPaused(2)
        assertFalse(engine.isCompanionResumedOn(2))
        assertTrue(engine.state.value.companionActivityActive)

        val stoppedEvent = async(UnconfinedTestDispatcher(testScheduler)) {
            engine.companionStoppedEvents.first()
        }
        engine.onCompanionActivityStopped(2)
        assertEquals(2, stoppedEvent.await())
        assertFalse(engine.isCompanionResumedOn(2))
        assertFalse(engine.state.value.companionActivityActive)
    }

    @Test
    fun consoleBundledArtwork_coversAll55BuiltInConsolesAndNormalizesRommPrefixes() {
        val allConsoles = BuiltInConsoleCatalog().allSpecs().map { it.info }
        assertEquals(55, allConsoles.size)

        for (console in allConsoles) {
            assertNotNull("Missing hardware art for ${console.id}", ConsoleBundledArtwork.hardwareArtRes(console.id))
            assertNotNull("Missing colored logo for ${console.id}", ConsoleBundledArtwork.coloredLogoRes(console.id))
            assertNotNull("Missing white logo for ${console.id}", ConsoleBundledArtwork.whiteLogoRes(console.id))
            for (variant in com.kvn92.androidfrontend.data.model.ConsoleLogoVariant.entries) {
                assertNotNull("Missing $variant logo for ${console.id}", ConsoleBundledArtwork.logoRes(console.id, variant))
            }
            // Black reuses the existing white monochrome drawable tinted black in Compose (zero duplicated black assets)
            assertEquals(
                ConsoleBundledArtwork.whiteLogoRes(console.id),
                ConsoleBundledArtwork.logoRes(console.id, com.kvn92.androidfrontend.data.model.ConsoleLogoVariant.BLACK)
            )
            assertNotNull("Missing monochrome badge for ${console.id}", ConsoleBundledArtwork.monochromeBadgeRes(console.id))
        }

        for (id in listOf("xbox", "xbox360", "switch2", "romm_xbox", "romm_switch2")) {
            assertNotNull("Missing hardware art for $id", ConsoleBundledArtwork.hardwareArtRes(id))
            assertNotNull("Missing colored logo for $id", ConsoleBundledArtwork.coloredLogoRes(id))
            assertNotNull("Missing white logo for $id", ConsoleBundledArtwork.whiteLogoRes(id))
            assertNotNull("Missing logo for $id", ConsoleBundledArtwork.logoRes(id))
            assertNotNull("Missing monochrome badge for $id", ConsoleBundledArtwork.monochromeBadgeRes(id))
        }

        assertEquals("snes", ConsoleBundledArtwork.normalizeConsoleId("romm_snes"))
        assertEquals("3ds", ConsoleBundledArtwork.normalizeConsoleId(" ROMM_3DS "))
        assertEquals("", ConsoleBundledArtwork.normalizeConsoleId(null))
        assertNotNull(ConsoleBundledArtwork.hardwareArtRes("romm_snes"))
        assertNotNull(ConsoleBundledArtwork.logoRes(" ROMM_3DS "))
        assertNotNull(ConsoleBundledArtwork.monochromeBadgeRes("romm_psx"))
        assertNull(ConsoleBundledArtwork.hardwareArtRes("unknown_system"))
        assertNull(ConsoleBundledArtwork.coloredLogoRes("unknown_system"))
        assertNull(ConsoleBundledArtwork.logoRes("unknown_system"))
        assertNull(ConsoleBundledArtwork.monochromeBadgeRes("unknown_system"))
    }

    @Test
    fun consoleBundledArtwork_coversFolderIllustrationsAndWordmarks() {
        for (key in listOf("folder_all", "folder_favourites", "folder_recent", "folder_collection")) {
            assertNotNull("Missing folder art for $key", ConsoleBundledArtwork.folderArtRes(key))
        }
        for (key in listOf("folder_all", "folder_favourites", "folder_recent")) {
            assertNotNull("Missing folder logo for $key", ConsoleBundledArtwork.folderLogoRes(key))
        }
        assertNull(ConsoleBundledArtwork.folderLogoRes("folder_collection"))
        assertNull(ConsoleBundledArtwork.folderArtRes("unknown_folder"))
        assertNull(ConsoleBundledArtwork.folderLogoRes("unknown_folder"))
    }

    @Test
    fun settingsRow_artworkCreditsLivesInSystemAndOpensModalState() {
        assertEquals(
            SettingsCategory.SYSTEM,
            SettingsCategory.categoryForRow(SettingsRow.ARTWORK_CREDITS)
        )
        assertEquals(
            SettingsSubSectionId.SYSTEM,
            SettingsCategory.subSectionForRow(SettingsRow.ARTWORK_CREDITS).id
        )
        assertTrue(SettingsUiState(showCreditsModal = true).hasOpenModal)
        assertFalse(SettingsUiState(showCreditsModal = false).hasOpenModal)
    }
}
