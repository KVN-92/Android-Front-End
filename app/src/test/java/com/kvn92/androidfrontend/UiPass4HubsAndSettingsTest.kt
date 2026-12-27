package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.data.model.AppShortcut
import com.kvn92.androidfrontend.data.model.FloatingPromptMode
import com.kvn92.androidfrontend.data.model.FloatingPromptOrder
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.RecentRaGame
import com.kvn92.androidfrontend.data.model.SettingsPaneFocus
import com.kvn92.androidfrontend.data.model.TrophyRoomMatcher
import com.kvn92.androidfrontend.viewmodel.ConsoleEmulatorAssignment
import com.kvn92.androidfrontend.viewmodel.CredentialFormNavigator
import com.kvn92.androidfrontend.viewmodel.CredentialFormSlot
import com.kvn92.androidfrontend.viewmodel.CustomEmulatorBuilderPane
import com.kvn92.androidfrontend.viewmodel.CustomEmulatorFormField
import com.kvn92.androidfrontend.viewmodel.CustomEmulatorFormNavigator
import com.kvn92.androidfrontend.viewmodel.CustomEmulatorNavState
import com.kvn92.androidfrontend.viewmodel.EmulatorFilterTab
import com.kvn92.androidfrontend.viewmodel.EmulatorOptionUi
import com.kvn92.androidfrontend.viewmodel.EmulatorProfilesPaneFocus
import com.kvn92.androidfrontend.viewmodel.RommViewModel
import com.kvn92.androidfrontend.viewmodel.SaveFoldersNavState
import com.kvn92.androidfrontend.viewmodel.SaveFoldersPageNavigator
import com.kvn92.androidfrontend.viewmodel.SaveFoldersPane
import com.kvn92.androidfrontend.viewmodel.ServiceLoginFocusSlot
import com.kvn92.androidfrontend.viewmodel.ServiceLoginNavigator
import com.kvn92.androidfrontend.viewmodel.SettingsCategory
import com.kvn92.androidfrontend.viewmodel.SettingsRow
import com.kvn92.androidfrontend.viewmodel.SettingsSubSectionId
import com.kvn92.androidfrontend.viewmodel.SettingsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UiPass4HubsAndSettingsTest {

    @Test
    fun settingsCategoriesPartitionAllRowsExactlyOnce() {
        assertEquals(
            listOf(
                SettingsCategory.APPEARANCE,
                SettingsCategory.AUDIO,
                SettingsCategory.DISPLAY,
                SettingsCategory.CONTROLS,
                SettingsCategory.LIBRARY,
                SettingsCategory.ARTWORK_SCRAPING,
                SettingsCategory.EMULATORS,
                SettingsCategory.ONLINE_SERVICES,
                SettingsCategory.BACKUPS_SAVES,
                SettingsCategory.SYSTEM_UPDATES,
                SettingsCategory.DEVELOPER
            ),
            SettingsCategory.entries
        )

        val allSections = SettingsCategory.entries.flatMap { it.sections }
        assertEquals(13, SettingsSubSectionId.entries.size)
        assertEquals(SettingsSubSectionId.entries.size, allSections.size)
        assertTrue(allSections.all { it.rows.isNotEmpty() })

        val multiSectionCategories = SettingsCategory.entries.filter { it.sections.size > 1 }
        assertEquals(
            listOf(SettingsCategory.LIBRARY, SettingsCategory.BACKUPS_SAVES),
            multiSectionCategories
        )

        val flattened = SettingsCategory.entries.flatMap { it.rows }
        assertEquals(46, SettingsRow.entries.size)
        assertEquals(SettingsRow.entries.size, flattened.size)
        assertEquals(flattened.size, flattened.toSet().size)
        assertEquals(SettingsRow.entries.toSet(), flattened.toSet())

        for (row in SettingsRow.entries) {
            val category = SettingsCategory.categoryForRow(row)
            val section = SettingsCategory.subSectionForRow(row)
            assertTrue("Expected $row in ${category.name}", row in category.rows)
            assertTrue("Expected $row in ${section.id.name}", row in section.rows)
        }

        // Verify relocated & flat category placements
        assertEquals(SettingsCategory.APPEARANCE, SettingsCategory.categoryForRow(SettingsRow.ANIMATED_BACKGROUND))
        assertEquals(SettingsSubSectionId.APPEARANCE, SettingsCategory.subSectionForRow(SettingsRow.ANIMATED_BACKGROUND).id)
        assertEquals(SettingsCategory.AUDIO, SettingsCategory.categoryForRow(SettingsRow.UI_SOUND_PACK))
        assertEquals(SettingsSubSectionId.AUDIO, SettingsCategory.subSectionForRow(SettingsRow.UI_SOUND_PACK).id)
        assertEquals(SettingsCategory.DISPLAY, SettingsCategory.categoryForRow(SettingsRow.COMPANION_GAME_DIM))
        assertEquals(SettingsSubSectionId.DISPLAY, SettingsCategory.subSectionForRow(SettingsRow.COMPANION_GAME_DIM).id)
        assertEquals(SettingsCategory.CONTROLS, SettingsCategory.categoryForRow(SettingsRow.BUTTON_GLYPH_STYLE))
        assertEquals(SettingsSubSectionId.CONTROLS, SettingsCategory.subSectionForRow(SettingsRow.BUTTON_GLYPH_STYLE).id)
        assertEquals(SettingsCategory.CONTROLS, SettingsCategory.categoryForRow(SettingsRow.FLOATING_PROMPTS))
        assertEquals(SettingsSubSectionId.CONTROLS, SettingsCategory.subSectionForRow(SettingsRow.FLOATING_PROMPTS).id)
        assertEquals(SettingsCategory.CONTROLS, SettingsCategory.categoryForRow(SettingsRow.HAPTICS_INTENSITY))
        assertEquals(SettingsSubSectionId.CONTROLS, SettingsCategory.subSectionForRow(SettingsRow.HAPTICS_INTENSITY).id)
        assertEquals(SettingsCategory.LIBRARY, SettingsCategory.categoryForRow(SettingsRow.SHOW_LIBRARY_ALL_FOLDER))
        assertEquals(SettingsSubSectionId.LIBRARY_FOLDERS, SettingsCategory.subSectionForRow(SettingsRow.SHOW_LIBRARY_ALL_FOLDER).id)
        assertEquals(SettingsCategory.LIBRARY, SettingsCategory.categoryForRow(SettingsRow.SHOW_LIBRARY_RECENT_FOLDER))
        assertEquals(SettingsSubSectionId.LIBRARY_FOLDERS, SettingsCategory.subSectionForRow(SettingsRow.SHOW_LIBRARY_RECENT_FOLDER).id)
        assertEquals(SettingsCategory.LIBRARY, SettingsCategory.categoryForRow(SettingsRow.SHOW_LIBRARY_FAVOURITES_FOLDER))
        assertEquals(SettingsSubSectionId.LIBRARY_FOLDERS, SettingsCategory.subSectionForRow(SettingsRow.SHOW_LIBRARY_FAVOURITES_FOLDER).id)
        assertEquals(SettingsCategory.LIBRARY, SettingsCategory.categoryForRow(SettingsRow.ROM_FOLDER))
        assertEquals(SettingsSubSectionId.ROM_FOLDERS_SCANNING, SettingsCategory.subSectionForRow(SettingsRow.ROM_FOLDER).id)
        assertEquals(SettingsCategory.ARTWORK_SCRAPING, SettingsCategory.categoryForRow(SettingsRow.ARTWORK_FOLDER))
        assertEquals(SettingsSubSectionId.ARTWORK_SCRAPING, SettingsCategory.subSectionForRow(SettingsRow.ARTWORK_FOLDER).id)
        assertEquals(SettingsCategory.ARTWORK_SCRAPING, SettingsCategory.categoryForRow(SettingsRow.SCREENSCRAPER_ACCOUNT))
        assertEquals(SettingsSubSectionId.ARTWORK_SCRAPING, SettingsCategory.subSectionForRow(SettingsRow.SCREENSCRAPER_ACCOUNT).id)
        assertEquals(SettingsCategory.ARTWORK_SCRAPING, SettingsCategory.categoryForRow(SettingsRow.STEAMGRIDDB_KEY))
        assertEquals(SettingsSubSectionId.ARTWORK_SCRAPING, SettingsCategory.subSectionForRow(SettingsRow.STEAMGRIDDB_KEY).id)
        assertEquals(SettingsCategory.EMULATORS, SettingsCategory.categoryForRow(SettingsRow.EMULATOR_PROFILES))
        assertEquals(SettingsSubSectionId.EMULATORS, SettingsCategory.subSectionForRow(SettingsRow.EMULATOR_PROFILES).id)
        assertEquals(SettingsCategory.ONLINE_SERVICES, SettingsCategory.categoryForRow(SettingsRow.ROMM_SERVER))
        assertEquals(SettingsSubSectionId.ONLINE_SERVICES, SettingsCategory.subSectionForRow(SettingsRow.ROMM_SERVER).id)
        assertEquals(SettingsCategory.ONLINE_SERVICES, SettingsCategory.categoryForRow(SettingsRow.RETRO_ACHIEVEMENTS))
        assertEquals(SettingsSubSectionId.ONLINE_SERVICES, SettingsCategory.subSectionForRow(SettingsRow.RETRO_ACHIEVEMENTS).id)
        assertEquals(SettingsCategory.BACKUPS_SAVES, SettingsCategory.categoryForRow(SettingsRow.BACKUP_EXPORT))
        assertEquals(SettingsCategory.BACKUPS_SAVES, SettingsCategory.categoryForRow(SettingsRow.SAVE_FOLDERS))
        assertEquals(SettingsCategory.SYSTEM_UPDATES, SettingsCategory.categoryForRow(SettingsRow.PERMISSIONS_CHECKLIST))
        assertEquals(SettingsCategory.SYSTEM_UPDATES, SettingsCategory.categoryForRow(SettingsRow.CHECK_UPDATES))
        assertEquals(SettingsCategory.SYSTEM_UPDATES, SettingsCategory.categoryForRow(SettingsRow.WHATS_NEW))
        assertEquals(SettingsCategory.SYSTEM_UPDATES, SettingsCategory.categoryForRow(SettingsRow.ARTWORK_CREDITS))
        for (devRow in listOf(
            SettingsRow.DEVELOPER_VIEW_LOGS,
            SettingsRow.DEVELOPER_COPY_PERFORMANCE,
            SettingsRow.DEVELOPER_COPY_LATEST,
            SettingsRow.DEVELOPER_EXPORT_LOGS,
            SettingsRow.DEVELOPER_CLEAR_LOGS
        )) {
            assertEquals(SettingsCategory.DEVELOPER, SettingsCategory.categoryForRow(devRow))
            assertEquals(SettingsSubSectionId.DEVELOPER, SettingsCategory.subSectionForRow(devRow).id)
        }
        assertTrue(SettingsUiState(showDeveloperLogsModal = true).hasOpenModal)
        assertEquals(SettingsSubSectionId.SYSTEM_UPDATES, SettingsCategory.subSectionForRow(SettingsRow.ARTWORK_CREDITS).id)
    }

    @Test
    fun emulatorFilterTabsPartitionInstalledAndMissingRows() {
        val sampleRows = listOf(
            ConsoleEmulatorAssignment("snes", "Super Nintendo", "SNES", "retroarch", "RetroArch", true, emptyList()),
            ConsoleEmulatorAssignment("ps2", "PlayStation 2", "PS2", "nethersx2", "NetherSX2", false, emptyList()),
            ConsoleEmulatorAssignment("gba", "Game Boy Advance", "GBA", "mgba", "mGBA", true, emptyList())
        )
        val base = SettingsUiState(consoleEmulatorRows = sampleRows)
        assertEquals(3, base.copy(emulatorFilterTab = EmulatorFilterTab.ALL).filteredEmulatorRows.size)
        assertEquals(listOf("snes", "gba"), base.copy(emulatorFilterTab = EmulatorFilterTab.INSTALLED).filteredEmulatorRows.map { it.consoleId })
        assertEquals(listOf("ps2"), base.copy(emulatorFilterTab = EmulatorFilterTab.MISSING).filteredEmulatorRows.map { it.consoleId })
        assertTrue(base.copy(emulatorFilterTab = EmulatorFilterTab.CUSTOM).filteredEmulatorRows.isEmpty())
    }

    @Test
    fun settingsDefaultsToExpandedRailFocus() {
        val state = SettingsUiState()
        assertEquals(SettingsPaneFocus.RAIL, state.paneFocus)
        assertEquals(SettingsCategory.APPEARANCE, state.selectedCategory)
        assertEquals(SettingsRow.THEME_PACK, state.focusedRow)
    }

    @Test
    fun floatingPromptModeSupportsAllFiveOptionsAndLegacyMigration() {
        assertEquals(5, FloatingPromptMode.entries.size)
        assertEquals(500L, FloatingPromptMode.IDLE_500MS.idleDelayMs)
        assertEquals(800L, FloatingPromptMode.IDLE_800MS.idleDelayMs)
        assertEquals(1000L, FloatingPromptMode.IDLE_1000MS.idleDelayMs)
        assertEquals(0L, FloatingPromptMode.ALWAYS_ON.idleDelayMs)
        assertNull(FloatingPromptMode.OFF.idleDelayMs)
        assertFalse(FloatingPromptMode.OFF.enabled)

        assertEquals(FloatingPromptMode.IDLE_500MS, FloatingPromptMode.fromStored(null, legacyEnabled = true))
        assertEquals(FloatingPromptMode.OFF, FloatingPromptMode.fromStored(null, legacyEnabled = false))
        assertEquals(FloatingPromptMode.IDLE_800MS, FloatingPromptMode.fromStored("IDLE_800MS", legacyEnabled = false))
        assertEquals(FloatingPromptMode.ALWAYS_ON, FloatingPromptMode.fromStored("always_on", legacyEnabled = true))
    }

    @Test
    fun floatingPromptOrderEnforcesFixedLeftAndRightOrderAndHidesUnused() {
        val (leftAll, rightAll) = FloatingPromptOrder.orderPrompts(
            mapOf(
                "A" to "Play",
                "L3" to "Search",
                "START" to "Guide",
                "B" to "Back",
                "LT/RT" to "A–Z",
                "Y" to "Fav",
                "SELECT" to "Settings",
                "R3" to "Jump",
                "LB/RB" to "Sort",
                "X" to "Options"
            )
        )
        assertEquals(
            listOf("LT/RT" to "A–Z", "LB/RB" to "Sort", "SELECT" to "Settings", "L3" to "Search"),
            leftAll
        )
        assertEquals(
            listOf("START" to "Guide", "R3" to "Jump", "Y" to "Fav", "X" to "Options", "B" to "Back", "A" to "Play"),
            rightAll
        )

        val (leftPartial, rightPartial) = FloatingPromptOrder.orderPrompts(
            mapOf(
                "A" to "Change",
                "B" to "Categories",
                "START" to "Guide"
            )
        )
        assertTrue(leftPartial.isEmpty())
        assertEquals(
            listOf("START" to "Guide", "B" to "Categories", "A" to "Change"),
            rightPartial
        )
    }

    @Test
    fun trophyRoomMatcherPrioritizesOverrideThenExactWithArtThenSubstring() {
        val recent = listOf(
            RecentRaGame("101", "Chrono Trigger (USA)", "SNES", 10, 40),
            RecentRaGame("202", "Super Metroid", "SNES", 50, 50),
            RecentRaGame("303", "Metal Gear Solid", "PlayStation", 5, 25)
        )
        val localGames = listOf(
            GameItem(
                id = "g_override",
                consoleId = "snes",
                title = "Unrelated Title",
                raGameIdOverride = "101",
                boxArtUrl = "file:///override.png"
            ),
            GameItem(
                id = "g_exact_no_art",
                consoleId = "snes",
                title = "Super Metroid"
            ),
            GameItem(
                id = "g_exact_with_art",
                consoleId = "snes",
                title = "Super Metroid (Japan, USA)",
                boxArtUrl = "file:///metroid.png"
            ),
            GameItem(
                id = "g_sub_art",
                consoleId = "psx",
                title = "Metal Gear Solid: Integral",
                heroArtUrl = "file:///mgs_hero.png"
            )
        )

        val matched = TrophyRoomMatcher.matchLocalGames(recent, localGames)
        assertEquals("g_override", matched["101"]?.id)
        assertEquals("g_exact_with_art", matched["202"]?.id)
        assertEquals("g_sub_art", matched["303"]?.id)
    }

    @Test
    fun trophyRoomMatcherCountsMasteredAndResolvesSpecificConsolesFirst() {
        val games = listOf(
            RecentRaGame("1", "A", "SNES", 10, 10),
            RecentRaGame("2", "B", "NES", 12, 10),
            RecentRaGame("3", "C", "GBA", 4, 10),
            RecentRaGame("4", "D", "PSX", 0, 0)
        )
        assertEquals(2, TrophyRoomMatcher.countMasteredGames(games))

        assertEquals("ps2", TrophyRoomMatcher.resolveConsoleIdForRaName("PlayStation 2"))
        assertEquals("psp", TrophyRoomMatcher.resolveConsoleIdForRaName("PlayStation Portable"))
        assertEquals("psx", TrophyRoomMatcher.resolveConsoleIdForRaName("PlayStation"))
        assertEquals("gba", TrophyRoomMatcher.resolveConsoleIdForRaName("Game Boy Advance"))
        assertEquals("gbc", TrophyRoomMatcher.resolveConsoleIdForRaName("Game Boy Color"))
        assertEquals("gb", TrophyRoomMatcher.resolveConsoleIdForRaName("Game Boy"))
        assertEquals("3ds", TrophyRoomMatcher.resolveConsoleIdForRaName("Nintendo 3DS"))
        assertEquals("nds", TrophyRoomMatcher.resolveConsoleIdForRaName("Nintendo DS"))
        assertEquals("ngpc", TrophyRoomMatcher.resolveConsoleIdForRaName("Neo Geo Pocket Color"))
        assertEquals("neogeo", TrophyRoomMatcher.resolveConsoleIdForRaName("Neo Geo"))
    }

    @Test
    fun rommGridConstantsMatch5x4Storefront() {
        assertEquals(5, RommViewModel.ROMM_COLUMNS)
        assertEquals(20, RommViewModel.ROMM_ITEMS_PER_PAGE)
    }

    @Test
    fun installedAppInfoDefaultsIconAndBannerToNull() {
        val info = InstalledAppInfo(
            shortcut = AppShortcut(
                packageName = "com.example.app",
                activityName = "com.example.app.MainActivity",
                label = "Example",
                isGame = false
            )
        )
        assertNull(info.icon)
        assertNull(info.banner)
    }

    @Test
    fun serviceLoginNavigatorHandlesFieldsEyeToggleAndBoundaries() {
        // Top boundary on PRIMARY_FIELD
        val topBounce = ServiceLoginNavigator.step(ServiceLoginFocusSlot.PRIMARY_FIELD, ControllerCommand.MOVE_UP)
        assertEquals(ServiceLoginFocusSlot.PRIMARY_FIELD, topBounce.nextSlot)
        assertTrue(topBounce.hitBoundary)

        // Down: PRIMARY -> SECRET -> CONNECT
        val toSecret = ServiceLoginNavigator.step(ServiceLoginFocusSlot.PRIMARY_FIELD, ControllerCommand.MOVE_DOWN)
        assertEquals(ServiceLoginFocusSlot.SECRET_FIELD, toSecret.nextSlot)
        assertFalse(toSecret.hitBoundary)

        // Right from SECRET hits EYE toggle; Left returns to SECRET
        val toEye = ServiceLoginNavigator.step(ServiceLoginFocusSlot.SECRET_FIELD, ControllerCommand.MOVE_RIGHT)
        assertEquals(ServiceLoginFocusSlot.SECRET_EYE_TOGGLE, toEye.nextSlot)
        assertFalse(toEye.hitBoundary)

        val backToSecret = ServiceLoginNavigator.step(ServiceLoginFocusSlot.SECRET_EYE_TOGGLE, ControllerCommand.MOVE_LEFT)
        assertEquals(ServiceLoginFocusSlot.SECRET_FIELD, backToSecret.nextSlot)

        // Up/Down from EYE toggle move to PRIMARY / CONNECT
        assertEquals(
            ServiceLoginFocusSlot.PRIMARY_FIELD,
            ServiceLoginNavigator.step(ServiceLoginFocusSlot.SECRET_EYE_TOGGLE, ControllerCommand.MOVE_UP).nextSlot
        )
        assertEquals(
            ServiceLoginFocusSlot.CONNECT_BUTTON,
            ServiceLoginNavigator.step(ServiceLoginFocusSlot.SECRET_EYE_TOGGLE, ControllerCommand.MOVE_DOWN).nextSlot
        )

        // Bottom boundary on CONNECT_BUTTON
        val bottomBounce = ServiceLoginNavigator.step(ServiceLoginFocusSlot.CONNECT_BUTTON, ControllerCommand.MOVE_DOWN)
        assertEquals(ServiceLoginFocusSlot.CONNECT_BUTTON, bottomBounce.nextSlot)
        assertTrue(bottomBounce.hitBoundary)

        // Confirm activates focused slot
        for (slot in ServiceLoginFocusSlot.entries) {
            val act = ServiceLoginNavigator.step(slot, ControllerCommand.CONFIRM)
            assertEquals(slot, act.activatedSlot)
            assertFalse(act.hitBoundary)
        }
    }

    @Test
    fun credentialFormNavigatorHandlesSingleDualAndQuadFieldServices() {
        // 1-field SteamGridDB (masked index 0, with Clear button)
        val sgEye = CredentialFormNavigator.step(
            current = CredentialFormSlot.Field(0),
            command = ControllerCommand.MOVE_RIGHT,
            fieldCount = 1,
            maskedFieldIndices = setOf(0),
            hasClear = true
        )
        assertEquals(CredentialFormSlot.EyeToggle(0), sgEye.nextSlot)
        val sgSave = CredentialFormNavigator.step(
            current = CredentialFormSlot.EyeToggle(0),
            command = ControllerCommand.MOVE_DOWN,
            fieldCount = 1,
            maskedFieldIndices = setOf(0),
            hasClear = true
        )
        assertEquals(CredentialFormSlot.SaveButton, sgSave.nextSlot)
        val sgClear = CredentialFormNavigator.step(
            current = CredentialFormSlot.SaveButton,
            command = ControllerCommand.MOVE_LEFT,
            fieldCount = 1,
            maskedFieldIndices = setOf(0),
            hasClear = true
        )
        assertEquals(CredentialFormSlot.ClearButton, sgClear.nextSlot)

        // 4-field ScreenScraper (masked indices 1 and 3, no Clear button)
        val ssNoEye = CredentialFormNavigator.step(
            current = CredentialFormSlot.Field(0),
            command = ControllerCommand.MOVE_RIGHT,
            fieldCount = 4,
            maskedFieldIndices = setOf(1, 3),
            hasClear = false
        )
        assertTrue(ssNoEye.hitBoundary)
        val ssDevEye = CredentialFormNavigator.step(
            current = CredentialFormSlot.Field(3),
            command = ControllerCommand.MOVE_RIGHT,
            fieldCount = 4,
            maskedFieldIndices = setOf(1, 3),
            hasClear = false
        )
        assertEquals(CredentialFormSlot.EyeToggle(3), ssDevEye.nextSlot)
        val ssNoClearBounce = CredentialFormNavigator.step(
            current = CredentialFormSlot.SaveButton,
            command = ControllerCommand.MOVE_LEFT,
            fieldCount = 4,
            maskedFieldIndices = setOf(1, 3),
            hasClear = false
        )
        assertTrue(ssNoClearBounce.hitBoundary)
        val ssConfirm = CredentialFormNavigator.step(
            current = CredentialFormSlot.SaveButton,
            command = ControllerCommand.CONFIRM,
            fieldCount = 4,
            maskedFieldIndices = setOf(1, 3),
            hasClear = false
        )
        assertEquals(CredentialFormSlot.SaveButton, ssConfirm.activatedSlot)
    }

    @Test
    fun customEmulatorFormNavigatorStepsPlatformAndHopsBetweenPanes() {
        val initial = CustomEmulatorNavState()
        val nextPlatform = CustomEmulatorFormNavigator.step(initial, ControllerCommand.MOVE_RIGHT, installedAppCount = 5)
        assertEquals(1, nextPlatform.stepPlatformDelta)
        assertEquals(CustomEmulatorBuilderPane.FORM, nextPlatform.nextState.pane)

        val downToName = CustomEmulatorFormNavigator.step(initial, ControllerCommand.MOVE_DOWN, installedAppCount = 5)
        assertEquals(CustomEmulatorFormField.DISPLAY_NAME, downToName.nextState.formField)

        val hopToApps = CustomEmulatorFormNavigator.step(downToName.nextState, ControllerCommand.MOVE_RIGHT, installedAppCount = 5)
        assertEquals(CustomEmulatorBuilderPane.INSTALLED_APPS, hopToApps.nextState.pane)
        assertEquals(0, hopToApps.nextState.appIndex)

        val nextApp = CustomEmulatorFormNavigator.step(hopToApps.nextState, ControllerCommand.MOVE_DOWN, installedAppCount = 5)
        assertEquals(1, nextApp.nextState.appIndex)

        val backToForm = CustomEmulatorFormNavigator.step(nextApp.nextState, ControllerCommand.MOVE_LEFT, installedAppCount = 5)
        assertEquals(CustomEmulatorBuilderPane.FORM, backToForm.nextState.pane)
    }

    @Test
    fun saveFoldersPageNavigatorSwitchesBetweenSummaryAndFoldersPane() {
        val start = SaveFoldersNavState()
        assertEquals(SaveFoldersPane.FOLDERS_LIST, start.pane)

        val downToFirstFolder = SaveFoldersPageNavigator.step(start, ControllerCommand.MOVE_DOWN, folderCount = 2)
        assertEquals(1, downToFirstFolder.nextState.rightIndex)

        val leftToSummary = SaveFoldersPageNavigator.step(downToFirstFolder.nextState, ControllerCommand.MOVE_LEFT, folderCount = 2)
        assertEquals(SaveFoldersPane.SUMMARY_ACTIONS, leftToSummary.nextState.pane)
        assertEquals(0, leftToSummary.nextState.leftIndex)

        val downToExport = SaveFoldersPageNavigator.step(leftToSummary.nextState, ControllerCommand.MOVE_DOWN, folderCount = 2)
        assertEquals(1, downToExport.nextState.leftIndex)
        val confirmExport = SaveFoldersPageNavigator.step(downToExport.nextState, ControllerCommand.CONFIRM, folderCount = 2)
        assertTrue(confirmExport.activated)
    }

    @Test
    fun emulatorProfilesMasterDetailDefaultsAndCoreMetadata() {
        val state = SettingsUiState()
        assertEquals(EmulatorProfilesPaneFocus.CONSOLES, state.emulatorPaneFocus)
        assertEquals(0, state.emulatorCoreFocusedIndex)

        val option = EmulatorOptionUi(
            profileId = "retroarch_snes9x",
            displayName = "RetroArch (Snes9x Current)",
            packageName = "com.retroarch.aarch64",
            isInstalled = true,
            coreName = "snes9x_libretro_android.so"
        )
        assertEquals("snes9x_libretro_android.so", option.coreName)
        assertTrue(option.isInstalled)
    }

    @Test
    fun settingsUiStateTracksFocusedCustomFolderOverrideAndResetModal() {
        val prefs = com.kvn92.androidfrontend.data.local.LauncherPreferences(
            romRootFolderUri = "content://roms",
            secondaryRomFolderUri = "content://sd_roms",
            artworkFolderUri = "content://art",
            ambientBgmFolderUri = "content://music"
        )
        assertTrue(
            SettingsUiState(
                preferences = prefs,
                focusedIndex = SettingsRow.ROM_FOLDER.ordinal
            ).hasFocusedCustomFolderOverride
        )
        assertTrue(
            SettingsUiState(
                preferences = prefs,
                focusedIndex = SettingsRow.SECONDARY_ROM_FOLDER.ordinal
            ).hasFocusedCustomFolderOverride
        )
        assertTrue(
            SettingsUiState(
                preferences = prefs,
                focusedIndex = SettingsRow.ARTWORK_FOLDER.ordinal
            ).hasFocusedCustomFolderOverride
        )
        assertTrue(
            SettingsUiState(
                preferences = prefs,
                focusedIndex = SettingsRow.AMBIENT_BGM_FOLDER.ordinal
            ).hasFocusedCustomFolderOverride
        )
        assertFalse(
            SettingsUiState(
                preferences = prefs,
                focusedIndex = SettingsRow.THEME_PACK.ordinal
            ).hasFocusedCustomFolderOverride
        )
        assertFalse(
            SettingsUiState(
                focusedIndex = SettingsRow.ROM_FOLDER.ordinal
            ).hasFocusedCustomFolderOverride
        )
        assertFalse(SettingsUiState().hasOpenModal)
        assertTrue(SettingsUiState(pendingFolderResetRow = SettingsRow.ROM_FOLDER).hasOpenModal)
    }

    @Test
    fun computeGlidingRailMainXGlidesToCenterAndPreventsTrailingOverlap() {
        // Flush-left at rest
        assertEquals(
            0,
            com.kvn92.androidfrontend.ui.components.computeGlidingRailMainX(
                containerWidth = 300,
                mainWidth = 100,
                trailingWidth = 0,
                trailingGapPx = 8,
                centerProgress = 0f
            )
        )
        // Dead center when highlighted with no trailing badge
        assertEquals(
            100,
            com.kvn92.androidfrontend.ui.components.computeGlidingRailMainX(
                containerWidth = 300,
                mainWidth = 100,
                trailingWidth = 0,
                trailingGapPx = 8,
                centerProgress = 1f
            )
        )
        // Smooth halfway interpolation
        assertEquals(
            50,
            com.kvn92.androidfrontend.ui.components.computeGlidingRailMainX(
                containerWidth = 300,
                mainWidth = 100,
                trailingWidth = 0,
                trailingGapPx = 8,
                centerProgress = 0.5f
            )
        )
        // Tight container with trailing badge clamps so mainContent never overlaps trailingContent
        val clampedX = com.kvn92.androidfrontend.ui.components.computeGlidingRailMainX(
            containerWidth = 220,
            mainWidth = 120,
            trailingWidth = 60,
            trailingGapPx = 8,
            centerProgress = 1f
        )
        assertEquals(32, clampedX)
        assertTrue(clampedX + 120 + 8 <= 220 - 60)
    }
}
