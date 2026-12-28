package com.kvn92.androidfrontend

import android.content.ContextWrapper
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.ControllerInputRouter
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.core.system.LibraryQueryEngine
import com.kvn92.androidfrontend.data.model.APP_DETAILS_DRAWER_ROW_COUNT
import com.kvn92.androidfrontend.data.model.AppQuickDrawerRow
import com.kvn92.androidfrontend.data.model.ConsoleDecksLayoutMath
import com.kvn92.androidfrontend.data.model.ConsoleHardwareSilhouette
import com.kvn92.androidfrontend.data.model.ConsoleMediaFormat
import com.kvn92.androidfrontend.data.model.GAME_DETAILS_DRAWER_ROW_COUNT
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.GameQuickDrawerRow
import com.kvn92.androidfrontend.data.model.LaunchIgnitionState
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.SearchResultItem
import com.kvn92.androidfrontend.data.model.buildAppQuickDrawerRows
import com.kvn92.androidfrontend.data.model.buildGameQuickDrawerRows
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.androidfrontend.viewmodel.HubInputHandler
import com.kvn92.androidfrontend.viewmodel.LauncherSessionCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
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
class UiPass2StageAndDrawersTest {

    @Test
    fun consoleDecksLayoutMath_fitsFourByTwoWithoutRowCutoff() {
        assertEquals(4, ConsoleDecksLayoutMath.COLUMNS)
        assertEquals(2, ConsoleDecksLayoutMath.VISIBLE_ROWS)
        assertEquals(8, ConsoleDecksLayoutMath.ITEMS_PER_PAGE)

        listOf(180f, 240f, 300f, 420f).forEach { viewportHeight ->
            val metrics = ConsoleDecksLayoutMath.computeMetrics(viewportHeightDp = viewportHeight)
            assertEquals(4, metrics.columns)
            assertEquals(2, metrics.visibleRows)
            assertEquals(
                metrics.tileHeightDp,
                metrics.stageHeightDp + metrics.footerHeightDp,
                0.01f
            )
            val rawTileHeight = (viewportHeight - 4f * 2f - 8f * (metrics.visibleRows - 1)) / metrics.visibleRows
            if (rawTileHeight >= 76f) {
                val totalHeight = metrics.visibleRows * metrics.tileHeightDp + 8f * (metrics.visibleRows - 1) + 4f * 2f
                assertTrue(
                    "Expected totalHeight=$totalHeight <= viewport=$viewportHeight",
                    totalHeight <= viewportHeight + 0.01f
                )
            }
        }

        assertEquals(1, ConsoleDecksLayoutMath.pageCount(0))
        assertEquals(1, ConsoleDecksLayoutMath.pageCount(8))
        assertEquals(2, ConsoleDecksLayoutMath.pageCount(9))
        assertEquals(7, ConsoleDecksLayoutMath.pageCount(55))
        assertEquals(0, ConsoleDecksLayoutMath.pageForIndex(0))
        assertEquals(0, ConsoleDecksLayoutMath.pageForIndex(7))
        assertEquals(1, ConsoleDecksLayoutMath.pageForIndex(8))
        assertEquals(16, ConsoleDecksLayoutMath.pageStartIndex(2))
    }

    @Test
    fun silhouettesAndMediaFormats_coverAllFiftyFivePlatformsAndPrefixes() {
        val specs = BuiltInConsoleCatalog().allSpecs()
        assertEquals(55, specs.size)

        val silhouettes = specs.map { ConsoleHardwareSilhouette.forConsoleId(it.info.id) }.toSet()
        val mediaFormats = specs.map { ConsoleMediaFormat.forConsoleId(it.info.id) }.toSet()

        val folderOnlySilhouettes = setOf(
            ConsoleHardwareSilhouette.LIBRARY_VAULT,
            ConsoleHardwareSilhouette.CHRONO_DIAL,
            ConsoleHardwareSilhouette.FAVOURITE_CREST,
            ConsoleHardwareSilhouette.COLLECTION_BINDER
        )
        assertEquals(ConsoleHardwareSilhouette.entries.toSet() - folderOnlySilhouettes, silhouettes)
        assertEquals(ConsoleMediaFormat.entries.toSet(), mediaFormats)

        assertEquals(
            ConsoleHardwareSilhouette.TOP_LID_DISC_DECK,
            ConsoleHardwareSilhouette.forConsoleId("romm_psx")
        )
        assertEquals(
            ConsoleMediaFormat.OPTICAL_DISC,
            ConsoleMediaFormat.forConsoleId("romm_psx")
        )
        assertEquals(
            ConsoleHardwareSilhouette.DUAL_SCREEN_CLAMSHELL,
            ConsoleHardwareSilhouette.forConsoleId("romm_nds")
        )
        assertEquals(
            ConsoleMediaFormat.GAME_CARD,
            ConsoleMediaFormat.forConsoleId("romm_nds")
        )
        assertEquals(
            ConsoleHardwareSilhouette.TOP_LID_DISC_DECK,
            ConsoleHardwareSilhouette.forConsoleId("romm_customcd")
        )
        assertEquals(
            ConsoleMediaFormat.OPTICAL_DISC,
            ConsoleMediaFormat.forConsoleId("romm_customcd")
        )
        assertEquals(
            ConsoleHardwareSilhouette.TOP_SLOT_CART_DECK,
            ConsoleHardwareSilhouette.forConsoleId(null)
        )
        assertEquals(
            ConsoleMediaFormat.CARTRIDGE,
            ConsoleMediaFormat.forConsoleId(null)
        )
    }

    @Test
    fun resolveContinuePlaying_excludesHiddenAndUnplayedAndRanksOnlineFirst() {
        val games = listOf(
            GameItem(id = "hidden", consoleId = "snes", title = "Hidden Gem", lastPlayedEpochMs = 10_000L, isHidden = true),
            GameItem(id = "never", consoleId = "nes", title = "Never Played", lastPlayedEpochMs = null),
            GameItem(id = "offline", consoleId = "psx", title = "SD Card Game", lastPlayedEpochMs = 9_000L, isStorageOffline = true),
            GameItem(id = "g1", consoleId = "gba", title = "Alpha", lastPlayedEpochMs = 1_000L),
            GameItem(id = "g2", consoleId = "snes", title = "Beta", lastPlayedEpochMs = 5_000L),
            GameItem(id = "g3", consoleId = "n64", title = "Gamma", lastPlayedEpochMs = 3_000L),
            GameItem(id = "g4", consoleId = "gc", title = "Delta", lastPlayedEpochMs = 4_000L),
            GameItem(id = "g5", consoleId = "ps2", title = "Epsilon", lastPlayedEpochMs = 2_000L)
        )

        val topFour = LibraryQueryEngine.resolveContinuePlaying(games, maxItems = 4)
        assertEquals(listOf("g2", "g4", "g3", "g5"), topFour.map { it.id })

        val topSix = LibraryQueryEngine.resolveContinuePlaying(games, maxItems = 6)
        assertEquals(listOf("g2", "g4", "g3", "g5", "g1", "offline"), topSix.map { it.id })
    }

    @Test
    fun drawerRowBuilders_matchDeterministicNavigationOrder() {
        assertEquals(
            listOf(
                GameQuickDrawerRow.Play,
                GameQuickDrawerRow.Favorite,
                GameQuickDrawerRow.PlayStatus,
                GameQuickDrawerRow.Emulator,
                GameQuickDrawerRow.NewCollection,
                GameQuickDrawerRow.SurpriseMe
            ),
            buildGameQuickDrawerRows(discCount = 1, hasRetroArchCores = false, collectionIds = emptyList())
        )

        assertEquals(
            listOf(
                GameQuickDrawerRow.Play,
                GameQuickDrawerRow.ChooseDisc,
                GameQuickDrawerRow.Favorite,
                GameQuickDrawerRow.PlayStatus,
                GameQuickDrawerRow.Emulator,
                GameQuickDrawerRow.RetroArchCore,
                GameQuickDrawerRow.Collection("c1"),
                GameQuickDrawerRow.Collection("c2"),
                GameQuickDrawerRow.NewCollection,
                GameQuickDrawerRow.SurpriseMe
            ),
            buildGameQuickDrawerRows(discCount = 3, hasRetroArchCores = true, collectionIds = listOf("c1", "c2"))
        )

        assertEquals(
            listOf(
                AppQuickDrawerRow.LaunchTop,
                AppQuickDrawerRow.LaunchBottom,
                AppQuickDrawerRow.AlwaysOpenOn,
                AppQuickDrawerRow.Category,
                AppQuickDrawerRow.PinApp,
                AppQuickDrawerRow.Collection("c1")
            ),
            buildAppQuickDrawerRows(listOf("c1"))
        )

        assertEquals(11, GAME_DETAILS_DRAWER_ROW_COUNT)
        assertEquals(2, APP_DETAILS_DRAWER_ROW_COUNT)
    }

    @Test
    fun sessionCoordinator_handlesSearchNavigationAndLaunchIgnitionTrap() = runTest {
        val context = ContextWrapper(null)
        val inputRouter = ControllerInputRouter(clockMs = { 100L })
        val haptics = HapticFeedbackController(context)
        val bridge = AndroidSystemBridge(context)
        val coordinatorScope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        try {
            val coordinator = LauncherSessionCoordinator(
                inputRouter = inputRouter,
                haptics = haptics,
                systemBridge = bridge,
                scope = coordinatorScope
            )

            val receivedCommands = mutableListOf<ControllerCommand>()
            coordinator.registerHandler(
                LauncherHub.LIBRARY,
                object : HubInputHandler {
                    override fun onDirectionOrConfirm(command: ControllerCommand) {
                        receivedCommands += command
                    }

                    override fun onSecondaryAction(command: ControllerCommand) {
                        receivedCommands += command
                    }

                    override fun onHubActivated() = Unit
                }
            )

            val item0 = SearchResultItem(
                id = "game:1",
                title = "Chrono Trigger",
                subtitle = "SNES",
                badgeText = "ROM",
                consoleId = "snes",
                isGame = true,
                targetKey = "game:1"
            )
            val item1 = SearchResultItem(
                id = "game:2",
                title = "Super Metroid",
                subtitle = "SNES",
                badgeText = "ROM",
                consoleId = "snes",
                isGame = true,
                targetKey = "game:2"
            )

            val activated = mutableListOf<SearchResultItem>()
            val collectorJob = launch(UnconfinedTestDispatcher(testScheduler)) {
                coordinator.activateSearchResultEvents.collect { activated += it }
            }

            coordinator.openSearchOverlay()
            coordinator.updateVisibleSearchResults(listOf(item0, item1))
            assertTrue(coordinator.isSearchOverlayOpen.value)
            assertEquals(0, coordinator.searchOverlayFocusedIndex.value)

            inputRouter.emitVirtual(ControllerCommand.MOVE_DOWN)
            runCurrent()
            assertEquals(1, coordinator.searchOverlayFocusedIndex.value)

            inputRouter.emitVirtual(ControllerCommand.MOVE_DOWN)
            runCurrent()
            assertEquals(1, coordinator.searchOverlayFocusedIndex.value)

            inputRouter.emitVirtual(ControllerCommand.MOVE_UP)
            runCurrent()
            assertEquals(0, coordinator.searchOverlayFocusedIndex.value)

            inputRouter.emitVirtual(ControllerCommand.CONFIRM)
            runCurrent()
            assertFalse(coordinator.isSearchOverlayOpen.value)
            assertEquals(listOf(item0), activated)

            coordinator.openSearchOverlay()
            assertTrue(coordinator.isSearchOverlayOpen.value)
            inputRouter.emitVirtual(ControllerCommand.BACK)
            runCurrent()
            assertFalse(coordinator.isSearchOverlayOpen.value)

            receivedCommands.clear()
            coordinator.beginLaunchIgnition(
                LaunchIgnitionState(
                    title = "Metroid",
                    subtitle = "NES",
                    consoleId = "nes",
                    startedAtMs = 500L
                )
            )
            assertNotNull(coordinator.launchIgnition.value)

            inputRouter.emitVirtual(ControllerCommand.MOVE_RIGHT)
            inputRouter.emitVirtual(ControllerCommand.CONFIRM)
            inputRouter.emitVirtual(ControllerCommand.NEXT_HUB)
            runCurrent()
            assertTrue(receivedCommands.isEmpty())
            assertNotNull(coordinator.launchIgnition.value)

            inputRouter.emitVirtual(ControllerCommand.HOME)
            runCurrent()
            assertNull(coordinator.launchIgnition.value)

            collectorJob.cancel()
        } finally {
            coordinatorScope.cancel()
        }
    }

    @Test
    fun sessionCoordinator_keepsCurrentHubOnRootBackAndDisablesSelectJump() = runTest {
        val context = ContextWrapper(null)
        val inputRouter = ControllerInputRouter(clockMs = { 100L })
        val haptics = HapticFeedbackController(context)
        val bridge = AndroidSystemBridge(context)
        val coordinatorScope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        try {
            val coordinator = LauncherSessionCoordinator(
                inputRouter = inputRouter,
                haptics = haptics,
                systemBridge = bridge,
                scope = coordinatorScope
            )

            // SELECT at Library does not jump to Settings
            assertEquals(LauncherHub.LIBRARY, coordinator.activeHub.value)
            inputRouter.emitVirtual(ControllerCommand.SELECT)
            runCurrent()
            assertEquals(LauncherHub.LIBRARY, coordinator.activeHub.value)

            // Switch to RomM via Left Blade selection; root BACK must stay on RomM and open Pages blade
            coordinator.selectHub(LauncherHub.ROMM)
            assertEquals(LauncherHub.ROMM, coordinator.activeHub.value)

            inputRouter.emitVirtual(ControllerCommand.BACK)
            runCurrent()
            assertEquals(LauncherHub.ROMM, coordinator.activeHub.value)
            assertTrue(coordinator.isQuickPanelOpen.value)
            assertEquals(com.kvn92.androidfrontend.data.model.LeftBladeTab.PAGES, coordinator.leftBladeTab.value)

            // Pressing BACK again closes the Pages blade
            inputRouter.emitVirtual(ControllerCommand.BACK)
            runCurrent()
            assertFalse(coordinator.isQuickPanelOpen.value)
            assertEquals(LauncherHub.ROMM, coordinator.activeHub.value)

            // SELECT on RomM also does not jump hubs
            inputRouter.emitVirtual(ControllerCommand.SELECT)
            runCurrent()
            assertEquals(LauncherHub.ROMM, coordinator.activeHub.value)

            // Switch to Settings; root BACK stays on Settings and opens Pages blade
            coordinator.selectHub(LauncherHub.SETTINGS)
            inputRouter.emitVirtual(ControllerCommand.BACK)
            runCurrent()
            assertEquals(LauncherHub.SETTINGS, coordinator.activeHub.value)
            assertTrue(coordinator.isQuickPanelOpen.value)
            assertEquals(com.kvn92.androidfrontend.data.model.LeftBladeTab.PAGES, coordinator.leftBladeTab.value)
        } finally {
            coordinatorScope.cancel()
        }
    }
}
