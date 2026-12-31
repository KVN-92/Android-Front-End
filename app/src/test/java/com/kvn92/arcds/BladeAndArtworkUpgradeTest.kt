package com.kvn92.arcds

import android.content.ContextWrapper
import com.kvn92.arcds.core.display.DualScreenEngine
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.input.ControllerInputRouter
import com.kvn92.arcds.core.input.HapticFeedbackController
import com.kvn92.arcds.core.system.AndroidSystemBridge
import com.kvn92.arcds.data.model.CompanionTab
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.LeftPagesMenuPhase
import com.kvn92.arcds.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.arcds.ui.components.ConsoleBundledArtwork
import com.kvn92.arcds.viewmodel.LauncherSessionCoordinator
import com.kvn92.arcds.viewmodel.QuickSettingControl
import com.kvn92.arcds.viewmodel.QuickSettingsGridModel
import com.kvn92.arcds.viewmodel.SettingsCategory
import com.kvn92.arcds.viewmodel.SettingsRow
import com.kvn92.arcds.viewmodel.SettingsSubSectionId
import com.kvn92.arcds.viewmodel.SettingsUiState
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
    fun quickSettingsGridModel_hasSlidersFirstAndExact2x3EssentialTiles() {
        val hubs = listOf(LauncherHub.LIBRARY, LauncherHub.ROMM, LauncherHub.SETTINGS)
        val dualModes = listOf(false, true)

        for (hub in hubs) {
            for (hasDual in dualModes) {
                val rows = QuickSettingsGridModel.buildRows(activeHub = hub, hasDualScreen = hasDual)
                val flat = rows.flatten()

                assertEquals(5, rows.size)
                assertEquals(listOf(QuickSettingControl.BRIGHTNESS_SLIDER), rows[0])
                assertEquals(listOf(QuickSettingControl.VOLUME_SLIDER), rows[1])
                assertEquals(listOf(QuickSettingControl.WIFI, QuickSettingControl.BLUETOOTH), rows[2])
                assertEquals(listOf(QuickSettingControl.MUTE_AUDIO, QuickSettingControl.AUTO_BRIGHTNESS), rows[3])
                assertEquals(listOf(QuickSettingControl.HAPTICS, QuickSettingControl.ANDROID_SETTINGS), rows[4])
                assertEquals(8, flat.size)
            }
        }
    }

    @Test
    fun quickSettingsGridModel_moveFocusPreservesPreferredColumnAndClampsEdges() {
        val rows = QuickSettingsGridModel.buildRows(
            activeHub = LauncherHub.LIBRARY,
            hasDualScreen = true
        )
        // Row 0: Brightness, Row 1: Volume, Row 2: [WIFI, BT], Row 3: [MUTE, AUTO], Row 4: [HAPTICS, SETTINGS]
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

        // Down twice from BLUETOOTH lands on ANDROID_SETTINGS (last index = 7)
        val (downToAuto, colAuto) = QuickSettingsGridModel.moveFocus(
            rows = rows,
            currentIndex = 3,
            direction = ControllerCommand.MOVE_DOWN,
            preferredColumn = 1
        )
        assertEquals(5, downToAuto)
        val (downToSettings, keptCol) = QuickSettingsGridModel.moveFocus(
            rows = rows,
            currentIndex = downToAuto,
            direction = ControllerCommand.MOVE_DOWN,
            preferredColumn = colAuto
        )
        assertEquals(7, downToSettings)
        assertEquals(1, keptCol)
    }

    @Test
    fun sessionCoordinator_rightQuickSettingsHandsOffToVisorAndHomeRestorePreservesCompanionTab() = runTest {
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

            // SELECT opens Floating Right Quick Settings on index 0
            inputRouter.emitVirtual(ControllerCommand.SELECT)
            runCurrent()
            assertTrue(coordinator.isQuickPanelOpen.value)
            assertEquals(0, coordinator.quickPanelFocusedIndex.value)

            // START while Quick Settings is open hands off cleanly to Left Pages Menu and closes Quick Settings
            inputRouter.emitVirtual(ControllerCommand.TOGGLE_QUICK_PANEL)
            runCurrent()
            assertFalse(coordinator.isQuickPanelOpen.value)
            assertEquals(LeftPagesMenuPhase.BROWSING, coordinator.leftPagesMenuState.value.phase)
            assertEquals(LauncherHub.SETTINGS, coordinator.leftPagesMenuState.value.hoveredHub)

            // D-Pad Down steps from Settings -> Library while Left Pages Menu is open
            inputRouter.emitVirtual(ControllerCommand.MOVE_DOWN)
            runCurrent()
            assertEquals(LauncherHub.LIBRARY, coordinator.leftPagesMenuState.value.hoveredHub)

            // B cancels Left Pages Menu via 1-by-1 left exit without switching pages
            inputRouter.emitVirtual(ControllerCommand.BACK)
            runCurrent()
            assertEquals(LeftPagesMenuPhase.EXITING, coordinator.leftPagesMenuState.value.phase)
            assertEquals(LauncherHub.SETTINGS, coordinator.activeHub.value)
            testScheduler.advanceTimeBy(com.kvn92.arcds.data.model.LeftPagesMenuLogic.EXIT_TOTAL_MS)
            runCurrent()
            assertEquals(LeftPagesMenuPhase.HIDDEN, coordinator.leftPagesMenuState.value.phase)
            assertEquals(LauncherHub.SETTINGS, coordinator.activeHub.value)

            // Home restore closes overlays, jumps to Library, preserves companion tab
            inputRouter.emitVirtual(ControllerCommand.SELECT)
            runCurrent()
            assertTrue(coordinator.isQuickPanelOpen.value)
            coordinator.requestHomeRestore("Test Home Press")
            assertFalse(coordinator.isQuickPanelOpen.value)
            assertEquals(LauncherHub.LIBRARY, coordinator.activeHub.value)
            assertEquals(CompanionTab.GUIDES, coordinator.companionTab.value)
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
            for (variant in com.kvn92.arcds.data.model.ConsoleLogoVariant.entries) {
                assertNotNull("Missing $variant logo for ${console.id}", ConsoleBundledArtwork.logoRes(console.id, variant))
            }
            // Black reuses the existing white monochrome drawable tinted black in Compose (zero duplicated black assets)
            assertEquals(
                ConsoleBundledArtwork.whiteLogoRes(console.id),
                ConsoleBundledArtwork.logoRes(console.id, com.kvn92.arcds.data.model.ConsoleLogoVariant.BLACK)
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
    fun settingsRow_aboutArcDsLivesInSystemAndOpensModalState() {
        assertEquals(
            SettingsCategory.SYSTEM,
            SettingsCategory.categoryForRow(SettingsRow.ABOUT_ARCDS)
        )
        assertEquals(
            SettingsSubSectionId.UPDATES_AND_ABOUT,
            SettingsCategory.subSectionForRow(SettingsRow.ABOUT_ARCDS).id
        )
        assertTrue(SettingsUiState(showAboutArcDsModal = true).hasOpenModal)
        assertFalse(SettingsUiState(showAboutArcDsModal = false).hasOpenModal)
    }
}
