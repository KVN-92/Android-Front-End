package com.kvn92.arcds

import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.system.BackupPreferencesSnapshot
import com.kvn92.arcds.core.system.LauncherBackupCodec
import com.kvn92.arcds.core.system.LauncherBackupPayload
import com.kvn92.arcds.data.local.LauncherPreferences
import com.kvn92.arcds.data.model.BoxArtAspectMode
import com.kvn92.arcds.data.model.CarouselOrientationMode
import com.kvn92.arcds.data.model.ConsoleSortOrder
import com.kvn92.arcds.data.model.FocusBorderStyle
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.data.model.LibraryScreenScope
import com.kvn92.arcds.data.model.LibraryViewEngine
import com.kvn92.arcds.data.model.MetadataPaneSide
import com.kvn92.arcds.data.model.MetadataPlacement
import com.kvn92.arcds.data.model.QuickFolderViewPreset
import com.kvn92.arcds.data.model.SmartFoldersPlacement
import com.kvn92.arcds.data.model.UnifiedLibraryLookBundle
import com.kvn92.arcds.ui.components.InterchangeableLibraryLayoutMath
import com.kvn92.arcds.ui.components.LibraryStudioDemoData
import com.kvn92.arcds.data.model.ConsoleLogoVariant
import com.kvn92.arcds.viewmodel.ScreenStudioRow
import com.kvn92.arcds.viewmodel.StudioTab
import com.kvn92.arcds.viewmodel.UnifiedScreenStudioReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InterchangeableLibraryStudioTest {

    @Test
    fun configJsonAndShareCodeRoundTripPreserveAllInterchangeableFields() {
        val custom = LibraryScreenCustomizationConfig.DefaultGamesSingleScreen.copy(
            viewEngine = LibraryViewEngine.CAROUSEL_3D,
            metadataPlacement = MetadataPlacement.BOTTOM_DETAILED,
            metadataPaneSide = MetadataPaneSide.RIGHT,
            gridColumns = 6,
            boxArtAspect = BoxArtAspectMode.SQUARE_1_1,
            focusBorderStyle = FocusBorderStyle.CORNER_BRACKETS,
            animatedBorderLightSweep = true,
            unfocusedMonochromeFade = true,
            showAlphabetRail = false,
            consoleSortOrder = ConsoleSortOrder.ALPHABETICAL,
            smartFoldersPlacement = SmartFoldersPlacement.BOTTOM,
            carouselConfig = LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen.carouselConfig.copy(
                orientationMode = CarouselOrientationMode.HORIZONTAL,
                visibleCardCount = 7,
                tiltAngleDegrees = 40f
            )
        ).sanitized()

        val json = custom.toJson()
        val fromJson = LibraryScreenCustomizationConfig.fromJson(
            json,
            LibraryScreenCustomizationConfig.DefaultGamesSingleScreen
        )
        assertEquals(custom, fromJson)

        val shareCode = custom.toShareCode()
        assertTrue(shareCode.startsWith("ARCDS1:"))
        val fromShareCode = LibraryScreenCustomizationConfig.fromShareCode(
            shareCode,
            LibraryScreenCustomizationConfig.DefaultGamesSingleScreen
        )
        assertNotNull(fromShareCode)
        assertEquals(custom, fromShareCode)
        assertNull(LibraryScreenCustomizationConfig.fromShareCode("INVALID_CODE", custom))
    }

    @Test
    fun perConsoleOverrideResolutionPrefersMatchingProfileAndConsole() {
        val globalSingle = LibraryScreenCustomizationConfig.DefaultGamesSingleScreen.copy(
            viewEngine = LibraryViewEngine.LIST
        )
        val ps1SingleOverride = globalSingle.copy(
            viewEngine = LibraryViewEngine.GRID,
            boxArtAspect = BoxArtAspectMode.SQUARE_1_1,
            gridColumns = 5
        )
        val prefs = LauncherPreferences(
            singleScreenGamesConfig = globalSingle,
            gamesPerConsoleOverrides = mapOf("single:ps1" to ps1SingleOverride)
        )

        val resolvedPs1Single = prefs.resolveGamesScreenConfig(isSingleScreen = true, consoleId = "PS1")
        assertEquals(LibraryViewEngine.GRID, resolvedPs1Single.viewEngine)
        assertEquals(BoxArtAspectMode.SQUARE_1_1, resolvedPs1Single.boxArtAspect)
        assertEquals(5, resolvedPs1Single.gridColumns)

        // Different console or Dual-Screen falls back cleanly to its global profile
        val resolvedSnesSingle = prefs.resolveGamesScreenConfig(isSingleScreen = true, consoleId = "snes")
        assertEquals(LibraryViewEngine.LIST, resolvedSnesSingle.viewEngine)

        val resolvedPs1Dual = prefs.resolveGamesScreenConfig(isSingleScreen = false, consoleId = "ps1")
        assertEquals(prefs.dualScreenGamesConfig.sanitized(), resolvedPs1Dual)
    }

    @Test
    fun backupCodecPreservesInterchangeableConfigsOverridesAndSlots() {
        val consoleCfg = UnifiedLibraryLookBundle.FULL_POSTER_WALL.consoleConfig(isSingleScreen = true)
        val gamesCfg = UnifiedLibraryLookBundle.COVERFLOW_EVERYWHERE.gamesConfig(isSingleScreen = false)
        val overrideMapJson = LibraryScreenCustomizationConfig.encodeOverrideMap(
            mapOf("single:ps1" to gamesCfg)
        )

        val payload = LauncherBackupPayload(
            exportedAtEpochMs = 1_700_000_000_000L,
            appVersionName = "1.0.0-test",
            preferences = BackupPreferencesSnapshot(
                screenMode = "AUTO",
                swapDisplays = false,
                hapticsEnabled = true,
                includePrereleases = false,
                rommBaseUrl = "",
                raUsername = "",
                singleScreenConsoleConfigJson = consoleCfg.toJson(),
                dualScreenGamesConfigJson = gamesCfg.toJson(),
                gamesPerConsoleOverridesJson = overrideMapJson,
                customConsoleSlot1Json = consoleCfg.toJson(),
                customGamesSlot2Json = gamesCfg.toJson()
            ),
            emulatorDefaults = emptyMap(),
            games = emptyList(),
            appShortcuts = emptyList()
        )
        val encoded = LauncherBackupCodec.encode(payload)
        val decoded = LauncherBackupCodec.decode(encoded).getOrThrow()

        assertEquals(consoleCfg.toJson(), decoded.preferences.singleScreenConsoleConfigJson)
        assertEquals(gamesCfg.toJson(), decoded.preferences.dualScreenGamesConfigJson)
        assertEquals(overrideMapJson, decoded.preferences.gamesPerConsoleOverridesJson)
        assertEquals(consoleCfg.toJson(), decoded.preferences.customConsoleSlot1Json)
        assertEquals(gamesCfg.toJson(), decoded.preferences.customGamesSlot2Json)
    }

    @Test
    fun consoleMenuStudioEmbedsConsoleLogoStyleInCardTabAndGamesStudioOmitsIt() {
        var consoleStudio = UnifiedScreenStudioReducer.open(
            scope = LibraryScreenScope.CONSOLE_SCREEN,
            isSingleScreen = true,
            savedSingle = LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen,
            savedDual = LibraryScreenCustomizationConfig.DefaultConsoleDualScreen,
            savedOverrides = emptyMap(),
            customSlots = listOf(null, null, null),
            availableOverrideConsoles = emptyList(),
            savedConsoleLogoVariant = ConsoleLogoVariant.COLORED
        )
        consoleStudio = UnifiedScreenStudioReducer.selectTab(consoleStudio, StudioTab.CARD)
        assertTrue(ScreenStudioRow.CONSOLE_LOGO_STYLE in consoleStudio.visibleRows)
        assertFalse(consoleStudio.hasUnsavedChanges)

        consoleStudio = UnifiedScreenStudioReducer.adjustRow(consoleStudio, ScreenStudioRow.CONSOLE_LOGO_STYLE, +1)
        assertEquals(ConsoleLogoVariant.WHITE, consoleStudio.draftConsoleLogoVariant)
        assertTrue(consoleStudio.hasUnsavedChanges)

        consoleStudio = UnifiedScreenStudioReducer.resetRow(consoleStudio, ScreenStudioRow.CONSOLE_LOGO_STYLE)
        assertEquals(ConsoleLogoVariant.COLORED, consoleStudio.draftConsoleLogoVariant)

        var gamesStudio = UnifiedScreenStudioReducer.open(
            scope = LibraryScreenScope.GAMES_SCREEN,
            isSingleScreen = true,
            savedSingle = LibraryScreenCustomizationConfig.DefaultGamesSingleScreen,
            savedDual = LibraryScreenCustomizationConfig.DefaultGamesDualScreen,
            savedOverrides = emptyMap(),
            customSlots = listOf(null, null, null),
            availableOverrideConsoles = emptyList()
        )
        gamesStudio = UnifiedScreenStudioReducer.selectTab(gamesStudio, StudioTab.CARD)
        assertFalse(ScreenStudioRow.CONSOLE_LOGO_STYLE in gamesStudio.visibleRows)
    }

    @Test
    fun studioReducerDynamicallySwitchesEngineRowsAndSupportsModifiedFilterAndOverrides() {
        var studio = UnifiedScreenStudioReducer.open(
            scope = LibraryScreenScope.GAMES_SCREEN,
            isSingleScreen = true,
            savedSingle = LibraryScreenCustomizationConfig.DefaultGamesSingleScreen,
            savedDual = LibraryScreenCustomizationConfig.DefaultGamesDualScreen,
            savedOverrides = emptyMap(),
            customSlots = listOf(null, null, null),
            availableOverrideConsoles = listOf("ps1" to "PlayStation", "snes" to "Super Nintendo")
        )

        // Default Games Screen engine is LIST -> Engine tab shows LIST rows, not 3D Carousel rows
        studio = UnifiedScreenStudioReducer.selectTab(studio, StudioTab.ENGINE)
        assertTrue(ScreenStudioRow.LIST_ROW_STYLE in studio.visibleRows)
        assertFalse(ScreenStudioRow.CAROUSEL_ORIENTATION in studio.visibleRows)

        // Switch Games Screen to 3D Carousel -> Engine tab dynamically exposes 3D Carousel controls!
        studio = UnifiedScreenStudioReducer.updateActiveConfig(studio) {
            it.copy(viewEngine = LibraryViewEngine.CAROUSEL_3D)
        }
        assertTrue(ScreenStudioRow.CAROUSEL_ORIENTATION in studio.visibleRows)
        assertFalse(ScreenStudioRow.LIST_ROW_STYLE in studio.visibleRows)

        // Modified filter shows only tweaked controls in LAYOUT tab
        studio = UnifiedScreenStudioReducer.selectTab(studio, StudioTab.LAYOUT).copy(showModifiedOnly = true)
        assertEquals(listOf(ScreenStudioRow.VIEW_ENGINE), studio.visibleRows)

        // Single-row reset restores VIEW_ENGINE to default LIST
        studio = UnifiedScreenStudioReducer.resetRow(studio, ScreenStudioRow.VIEW_ENGINE)
        assertEquals(LibraryViewEngine.LIST, studio.activeDraftConfig.viewEngine)

        // Copy to other profile clones Single -> Dual
        studio = UnifiedScreenStudioReducer.updateActiveConfig(studio) {
            it.copy(viewEngine = LibraryViewEngine.GRID, gridColumns = 6)
        }
        studio = UnifiedScreenStudioReducer.copyToOtherProfile(studio)
        assertEquals(LibraryViewEngine.GRID, studio.draftDualConfig.viewEngine)
        assertEquals(6, studio.draftDualConfig.gridColumns)

        // Per-console override create + clear
        studio = studio.copy(overrideConsoleId = "ps1")
        studio = UnifiedScreenStudioReducer.updateActiveConfig(studio) {
            it.copy(boxArtAspect = BoxArtAspectMode.SQUARE_1_1)
        }
        assertTrue(studio.hasActiveConsoleOverride)
        assertEquals(BoxArtAspectMode.SQUARE_1_1, studio.activeDraftConfig.boxArtAspect)

        studio = UnifiedScreenStudioReducer.clearActiveConsoleOverride(studio)
        assertFalse(studio.hasActiveConsoleOverride)
        assertEquals(BoxArtAspectMode.AUTO, studio.activeDraftConfig.boxArtAspect)
    }

    @Test
    fun interchangeableLayoutMathHandlesGridWrapCarouselOrientationAndDeckSorting() {
        val gridConfig = LibraryScreenCustomizationConfig.DefaultGamesSingleScreen.copy(
            viewEngine = LibraryViewEngine.GRID,
            gridColumns = 4,
            wrapRowEdges = true
        )
        // Portrait halves 4 cols -> 2 cols
        assertEquals(2, InterchangeableLibraryLayoutMath.effectiveGridColumns(gridConfig, isPortrait = true))
        assertEquals(4, InterchangeableLibraryLayoutMath.effectiveGridColumns(gridConfig, isPortrait = false))

        // Grid 2D navigation with wrap edges
        assertEquals(4, InterchangeableLibraryLayoutMath.moveFocus(0, 10, ControllerCommand.MOVE_DOWN, gridConfig, isSingleScreen = true))
        assertEquals(1, InterchangeableLibraryLayoutMath.moveFocus(0, 10, ControllerCommand.MOVE_RIGHT, gridConfig, isSingleScreen = true))
        assertEquals(9, InterchangeableLibraryLayoutMath.moveFocus(0, 10, ControllerCommand.MOVE_LEFT, gridConfig, isSingleScreen = true))
        // Effective rendered column override (e.g. narrow/portrait container halving 4 -> 2 cols)
        assertEquals(
            2,
            InterchangeableLibraryLayoutMath.moveFocus(
                currentIndex = 0,
                totalCount = 10,
                command = ControllerCommand.MOVE_DOWN,
                config = gridConfig,
                isSingleScreen = true,
                effectiveColumnsOverride = 2
            )
        )
        assertEquals(
            0,
            InterchangeableLibraryLayoutMath.moveFocus(
                currentIndex = 2,
                totalCount = 10,
                command = ControllerCommand.MOVE_UP,
                config = gridConfig,
                isSingleScreen = true,
                effectiveColumnsOverride = 2
            )
        )

        // Horizontal 3D Carousel responds to Left/Right, ignores Up/Down
        val horizCarousel = LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen.copy(
            viewEngine = LibraryViewEngine.CAROUSEL_3D,
            carouselConfig = LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen.carouselConfig.copy(
                orientationMode = CarouselOrientationMode.HORIZONTAL
            )
        )
        assertEquals(1, InterchangeableLibraryLayoutMath.moveFocus(0, 6, ControllerCommand.MOVE_RIGHT, horizCarousel, isSingleScreen = true))
        assertNull(InterchangeableLibraryLayoutMath.moveFocus(0, 6, ControllerCommand.MOVE_DOWN, horizCarousel, isSingleScreen = true))

        // Legacy non-alphabetical console sort orders normalize cleanly to ALPHABETICAL
        val legacyReleaseYear = LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen.copy(
            consoleSortOrder = ConsoleSortOrder.RELEASE_YEAR
        ).sanitized()
        assertEquals(ConsoleSortOrder.ALPHABETICAL, legacyReleaseYear.consoleSortOrder)

        // Deck sorting always keeps consoles A-Z alphabetical and places smart folders at bottom or hides them cleanly
        val demoDeck = LibraryStudioDemoData.demoConsoles
        val hiddenSmart = InterchangeableLibraryLayoutMath.sortAndOrderConsoleDeck(
            demoDeck,
            LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen.copy(
                smartFoldersPlacement = SmartFoldersPlacement.HIDDEN,
                consoleSortOrder = ConsoleSortOrder.RELEASE_YEAR
            )
        )
        assertTrue(hiddenSmart.all { it is LibraryDeckItem.ConsoleDeck })
        val consoleNames = hiddenSmart.map { it.title.lowercase() }
        assertEquals(consoleNames.sorted(), consoleNames)

        // Sequential Grid & Carousel navigation follows exact displayed alphabetical order
        var focusIdx = 0
        val visited = mutableListOf(hiddenSmart[focusIdx].title)
        val gridConsoleCfg = LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen.copy(
            viewEngine = LibraryViewEngine.GRID,
            gridColumns = 3,
            wrapRowEdges = false
        )
        repeat(hiddenSmart.lastIndex) {
            focusIdx = InterchangeableLibraryLayoutMath.moveFocus(
                currentIndex = focusIdx,
                totalCount = hiddenSmart.size,
                command = ControllerCommand.MOVE_RIGHT,
                config = gridConsoleCfg,
                isSingleScreen = true
            )!!
            visited += hiddenSmart[focusIdx].title
        }
        assertEquals(hiddenSmart.map { it.title }, visited)

        // QuickFolderViewPreset applies cleanly
        val fullGridApplied = QuickFolderViewPreset.FULL_GRID.applyTo(LibraryScreenCustomizationConfig.DefaultGamesSingleScreen)
        assertEquals(LibraryViewEngine.GRID, fullGridApplied.viewEngine)
        assertEquals(MetadataPlacement.BOTTOM_COMPACT, fullGridApplied.metadataPlacement)

        val fullListApplied = QuickFolderViewPreset.FULL_LIST.applyTo(LibraryScreenCustomizationConfig.DefaultGamesSingleScreen)
        assertEquals(LibraryViewEngine.LIST, fullListApplied.viewEngine)
        assertEquals(MetadataPlacement.OFF, fullListApplied.metadataPlacement)
    }
}
