package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.androidfrontend.viewmodel.ConsoleEmulatorAssignment
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardController
import com.kvn92.androidfrontend.viewmodel.EmulatorBrandGroup
import com.kvn92.androidfrontend.viewmodel.EmulatorCardSubAction
import com.kvn92.androidfrontend.viewmodel.EmulatorOptionUi
import com.kvn92.androidfrontend.viewmodel.EmulatorProfilesPaneFocus
import com.kvn92.androidfrontend.viewmodel.EmulatorRailEntry
import com.kvn92.androidfrontend.viewmodel.KeyboardClipboardItem
import com.kvn92.androidfrontend.viewmodel.KeyboardClipboardStore
import com.kvn92.androidfrontend.viewmodel.SettingsUiState
import com.kvn92.androidfrontend.viewmodel.buildEmulatorRailEntries
import com.kvn92.androidfrontend.viewmodel.resolveEmulatorCardSubActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmulatorBrandsAndClipboardTest {

    // ---------- Keyboard clipboard store ----------

    @Test
    fun clipboardStoreCapsDedupesPinsAndRoundTrips() {
        var items = emptyList<KeyboardClipboardItem>()
        repeat(30) { i -> items = KeyboardClipboardStore.upsert(items, "clip $i", nowEpochMs = i.toLong()) }
        assertEquals(KeyboardClipboardStore.MAX_UNPINNED_ITEMS, items.size)
        assertEquals("clip 29", items.first().text)

        // Exact duplicate bumps to the front instead of adding a new entry
        items = KeyboardClipboardStore.upsert(items, "clip 10", nowEpochMs = 100L)
        assertEquals(25, items.size)
        assertEquals("clip 10", items.first().text)
        assertEquals(1, items.count { it.text == "clip 10" })

        // Pinned favourites sort first and survive the unpinned cap
        val pinTarget = items.last()
        items = KeyboardClipboardStore.togglePin(items, pinTarget.id, nowEpochMs = 5L)
        assertTrue(items.first().pinned)
        assertEquals(pinTarget.text, items.first().text)
        repeat(30) { i -> items = KeyboardClipboardStore.upsert(items, "new $i", nowEpochMs = 200L + i) }
        assertTrue(items.any { it.pinned && it.text == pinTarget.text })
        assertEquals(26, items.size)

        // JSON round-trip preserves order, ids and pins
        val decoded = KeyboardClipboardStore.decode(KeyboardClipboardStore.encode(items))
        assertEquals(items, decoded)

        // Clear Unpinned first, then Clear All
        val onlyPinned = KeyboardClipboardStore.clearUnpinnedOrAll(items)
        assertEquals(1, onlyPinned.size)
        assertTrue(onlyPinned.single().pinned)
        assertTrue(KeyboardClipboardStore.clearUnpinnedOrAll(onlyPinned).isEmpty())
        assertTrue(KeyboardClipboardStore.decode("not json").isEmpty())
    }

    // ---------- Keyboard selection / copy / cut / paste ----------

    @Test
    fun selectAllThenTypingPasteAndBackspaceReplaceSelection() {
        var systemClip = ""
        val controller = ConsoleKeyboardController(
            readClipboardText = { systemClip },
            writeClipboardText = { systemClip = it }
        )
        controller.open(fieldId = "f", title = "Name", initialText = "hello", onTextChanged = {})

        controller.selectAll()
        assertTrue(controller.state.value.isAllSelected)
        assertTrue(controller.state.value.isPreviewMenuOpen)

        controller.copySelectionOrAll()
        assertEquals("hello", systemClip)
        assertFalse(controller.state.value.hasSelection)
        assertEquals("hello", controller.state.value.clipboardItems.first().text)

        controller.selectAll()
        controller.handleCommand(ControllerCommand.ACTION_X) // backspace deletes the whole selection
        assertEquals("", controller.state.value.text)

        controller.pasteFromClipboard()
        assertEquals("hello", controller.state.value.text)

        controller.selectAll()
        systemClip = "world"
        controller.pasteFromClipboard()
        assertEquals("world", controller.state.value.text)
    }

    @Test
    fun cutWithoutSelectionTakesWholeFieldAndSecretFieldsNeverEnterHistory() {
        var systemClip = ""
        val controller = ConsoleKeyboardController(
            readClipboardText = { systemClip },
            writeClipboardText = { systemClip = it }
        )
        controller.open(fieldId = "f", title = "Notes", initialText = "abc", onTextChanged = {})
        controller.cutSelectionOrAll()
        assertEquals("", controller.state.value.text)
        assertEquals("abc", systemClip)
        assertEquals(listOf("abc"), controller.state.value.clipboardItems.map { it.text })
        controller.closeKeepingText()

        controller.open(fieldId = "pw", title = "Password", initialText = "s3cret", isSecret = true, onTextChanged = {})
        controller.copySelectionOrAll()
        assertEquals("s3cret", systemClip)
        assertFalse(controller.state.value.clipboardItems.any { it.text == "s3cret" })
        controller.closeKeepingText()

        // Re-opening a normal field must not auto-import the secret from the system clipboard
        controller.open(fieldId = "f2", title = "Search", initialText = "", onTextChanged = {})
        assertFalse(controller.state.value.clipboardItems.any { it.text == "s3cret" })
    }

    @Test
    fun clipboardTrayNavigatesTwoColumnsPinsDeletesAndPasteReturnsToKeys() {
        var clock = 0L
        val controller = ConsoleKeyboardController(clockEpochMs = { clock++ })
        val seeded = (0 until 5).fold(emptyList<KeyboardClipboardItem>()) { acc, i ->
            KeyboardClipboardStore.upsert(acc, "item $i", nowEpochMs = i.toLong())
        }
        controller.syncStoredClipboardJson(KeyboardClipboardStore.encode(seeded))
        clock = 100L
        controller.open(fieldId = "f", title = "Search", initialText = "", onTextChanged = {})

        controller.toggleClipboardTray()
        assertTrue(controller.state.value.isClipboardOpen)
        assertEquals(0, controller.state.value.clipboardFocusedIndex)

        controller.handleCommand(ControllerCommand.MOVE_RIGHT)
        assertEquals(1, controller.state.value.clipboardFocusedIndex)
        controller.handleCommand(ControllerCommand.MOVE_DOWN)
        assertEquals(3, controller.state.value.clipboardFocusedIndex)
        controller.handleCommand(ControllerCommand.MOVE_UP)
        assertEquals(1, controller.state.value.clipboardFocusedIndex)

        // Y pins the focused clip (moves to the front, focus follows)
        val pinnedText = controller.state.value.clipboardItems[1].text
        controller.handleCommand(ControllerCommand.ACTION_Y)
        assertEquals(pinnedText, controller.state.value.clipboardItems.first().text)
        assertTrue(controller.state.value.clipboardItems.first().pinned)
        assertEquals(0, controller.state.value.clipboardFocusedIndex)

        // X deletes the focused clip
        controller.handleCommand(ControllerCommand.MOVE_RIGHT)
        val doomed = controller.state.value.clipboardItems[1].text
        controller.handleCommand(ControllerCommand.ACTION_X)
        assertFalse(controller.state.value.clipboardItems.any { it.text == doomed })

        // B returns to keys without closing the keyboard
        controller.handleCommand(ControllerCommand.BACK)
        assertFalse(controller.state.value.isClipboardOpen)
        assertTrue(controller.state.value.isOpen)

        // A pastes and automatically switches back to the keys
        controller.toggleClipboardTray()
        controller.handleCommand(ControllerCommand.CONFIRM)
        assertEquals(pinnedText, controller.state.value.text)
        assertFalse(controller.state.value.isClipboardOpen)
        assertTrue(controller.state.value.isOpen)
    }

    // ---------- Emulator Profiles brand accordion ----------

    private fun allCatalogRows(): List<ConsoleEmulatorAssignment> =
        BuiltInConsoleCatalog().allSpecs().map { spec ->
            ConsoleEmulatorAssignment(
                consoleId = spec.info.id,
                consoleName = spec.info.name,
                shortName = spec.info.shortName,
                selectedProfileId = "p_${spec.info.id}",
                selectedEmulatorName = "Emu",
                isInstalled = spec.info.id.length % 2 == 0,
                availableOptions = emptyList(),
                manufacturer = spec.info.manufacturer
            )
        }

    @Test
    fun everyCatalogConsoleLandsInTheExpectedBrandFolder() {
        val rows = allCatalogRows()
        assertTrue(rows.size >= 50)
        val byBrand = rows.groupBy { EmulatorBrandGroup.forConsole(it.consoleId, it.manufacturer) }
        val nintendo = byBrand[EmulatorBrandGroup.NINTENDO].orEmpty().map { it.consoleId }
        assertTrue("snes" in nintendo && "3ds" in nintendo && "switch" in nintendo)
        assertTrue(byBrand[EmulatorBrandGroup.SONY].orEmpty().any { it.consoleId == "psp" })
        assertTrue(byBrand[EmulatorBrandGroup.SEGA].orEmpty().any { it.consoleId == "dreamcast" })
        rows.filter { it.manufacturer.contains("Microsoft", ignoreCase = true) && it.consoleId.startsWith("xbox") }
            .forEach { assertEquals(EmulatorBrandGroup.MICROSOFT, EmulatorBrandGroup.forConsole(it.consoleId, it.manufacturer)) }
        // Every console is reachable through exactly one brand
        assertEquals(rows.size, byBrand.values.sumOf { it.size })
    }

    @Test
    fun railEntriesAreSingleAccordionWithInstalledCounts() {
        val rows = allCatalogRows()
        val collapsed = buildEmulatorRailEntries(rows, expandedBrand = null)
        assertTrue(collapsed.all { it is EmulatorRailEntry.BrandHeader })
        assertTrue(collapsed.size <= EmulatorBrandGroup.entries.size)
        assertEquals(rows.size, collapsed.sumOf { (it as EmulatorRailEntry.BrandHeader).consoleCount })
        assertEquals(EmulatorBrandGroup.NINTENDO, (collapsed.first() as EmulatorRailEntry.BrandHeader).brand)

        val expanded = buildEmulatorRailEntries(rows, expandedBrand = EmulatorBrandGroup.SONY)
        val sonyHeader = expanded.filterIsInstance<EmulatorRailEntry.BrandHeader>().first { it.brand == EmulatorBrandGroup.SONY }
        assertTrue(sonyHeader.isExpanded)
        val consoleItems = expanded.filterIsInstance<EmulatorRailEntry.ConsoleItem>()
        assertEquals(sonyHeader.consoleCount, consoleItems.size)
        assertTrue(consoleItems.all { it.brand == EmulatorBrandGroup.SONY })
        consoleItems.forEach { assertEquals(it.assignment, rows[it.flatConsoleIndex]) }
        val sonyRows = rows.filter { EmulatorBrandGroup.forConsole(it.consoleId, it.manufacturer) == EmulatorBrandGroup.SONY }
        assertEquals(sonyRows.count { it.isInstalled }, sonyHeader.installedCount)
        assertTrue(buildEmulatorRailEntries(emptyList(), null).isEmpty())
    }

    @Test
    fun cardSubActionsMatchCustomMissingAndRetroArchState() {
        fun opt(
            custom: Boolean = false,
            installed: Boolean = true,
            core: Boolean = false,
            url: String? = null
        ) = EmulatorOptionUi(
            profileId = "id",
            displayName = "Emu",
            packageName = "pkg",
            isInstalled = installed,
            isCustom = custom,
            strategy = if (core) "retroarch" else "generic",
            isRetroArchCore = core,
            downloadUrl = url
        )
        assertEquals(listOf(EmulatorCardSubAction.MAIN), resolveEmulatorCardSubActions(null, true))
        assertEquals(
            listOf(EmulatorCardSubAction.MAIN, EmulatorCardSubAction.SCREEN),
            resolveEmulatorCardSubActions(opt(), true)
        )
        assertEquals(
            listOf(EmulatorCardSubAction.MAIN, EmulatorCardSubAction.SCREEN, EmulatorCardSubAction.REMOVE),
            resolveEmulatorCardSubActions(opt(custom = true), true)
        )
        assertEquals(
            listOf(EmulatorCardSubAction.MAIN, EmulatorCardSubAction.SCREEN, EmulatorCardSubAction.GET),
            resolveEmulatorCardSubActions(opt(installed = false, url = "https://x"), true)
        )
        assertEquals(
            listOf(EmulatorCardSubAction.MAIN, EmulatorCardSubAction.SCREEN, EmulatorCardSubAction.GET_RETROARCH),
            resolveEmulatorCardSubActions(opt(installed = false, core = true), isRetroArchInstalled = false)
        )
        assertEquals(
            listOf(EmulatorCardSubAction.MAIN, EmulatorCardSubAction.SCREEN),
            resolveEmulatorCardSubActions(opt(installed = false, core = true), isRetroArchInstalled = true)
        )
    }

    @Test
    fun settingsStateDefaultsKeepEmulatorProfilesCollapsedOnConsoles() {
        val state = SettingsUiState()
        assertEquals(EmulatorProfilesPaneFocus.CONSOLES, state.emulatorPaneFocus)
        assertNull(state.emulatorExpandedBrand)
        assertEquals(0, state.emulatorRailFocusedIndex)
        assertEquals(0, state.emulatorCardSubActionIndex)
        assertEquals(EmulatorProfilesPaneFocus.CONSOLES, state.emulatorHeaderReturnPane)
    }
}
