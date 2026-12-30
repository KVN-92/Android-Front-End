package com.kvn92.arcds

import com.kvn92.arcds.core.debug.DebugDisplayProfile
import com.kvn92.arcds.core.debug.DebugFontFamilyChoice
import com.kvn92.arcds.core.debug.DebugFontWeightBias
import com.kvn92.arcds.core.debug.DebugInspectorUiState
import com.kvn92.arcds.core.debug.DebugLibraryPreviewOverride
import com.kvn92.arcds.core.debug.DebugPageProfileKey
import com.kvn92.arcds.core.debug.DebugPageStyleOverride
import com.kvn92.arcds.core.debug.DebugRuntimeContext
import com.kvn92.arcds.core.debug.DebugStyleLogFormatter
import com.kvn92.arcds.core.debug.DebugStylePageId
import com.kvn92.arcds.core.debug.DebugStyleStore
import com.kvn92.arcds.core.debug.DebugTargetScreen
import com.kvn92.arcds.core.debug.DebugVoiceEntrySource
import com.kvn92.arcds.core.debug.DebugVoiceJournalEntry
import com.kvn92.arcds.core.debug.DebugVoiceTag
import com.kvn92.arcds.core.debug.PersistedDebugSession
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.input.ControllerInputRouter
import com.kvn92.arcds.data.model.LibraryViewEngine
import com.kvn92.arcds.data.model.MetadataPlacement
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DebugStyleInspectorTest {

    @Test
    fun selectPlusStartChordEmitsToggleWithoutSingleTaps() = runTest {
        val router = ControllerInputRouter().apply {
            isDebugChordEnabled = { true }
        }
        val received = mutableListOf<ControllerCommand>()
        val collectJob = launch {
            router.events.collect { received.add(it.command) }
        }
        runCurrent()

        router.onVirtualButtonPress(ControllerCommand.SELECT, this)
        advanceTimeBy(40L)
        router.onVirtualButtonPress(ControllerCommand.TOGGLE_QUICK_PANEL, this)
        runCurrent()

        router.onVirtualButtonRelease(ControllerCommand.SELECT)
        router.onVirtualButtonRelease(ControllerCommand.TOGGLE_QUICK_PANEL)
        advanceTimeBy(200L)
        runCurrent()

        assertEquals(listOf(ControllerCommand.TOGGLE_DEBUG_INSPECTOR), received)
        collectJob.cancel()
    }

    @Test
    fun singleSelectFiresImmediatelyWhenDebugChordDisabled() = runTest {
        val router = ControllerInputRouter().apply {
            isDebugChordEnabled = { false }
        }
        val received = mutableListOf<ControllerCommand>()
        val collectJob = launch {
            router.events.collect { received.add(it.command) }
        }
        runCurrent()

        router.onVirtualButtonPress(ControllerCommand.SELECT, this)
        runCurrent()
        router.onVirtualButtonRelease(ControllerCommand.SELECT)
        runCurrent()

        assertEquals(listOf(ControllerCommand.SELECT), received)
        collectJob.cancel()
    }

    @Test
    fun l3RoutesToHoldToTalkWhenDebugInspectorOpen() = runTest {
        val holdEvents = mutableListOf<Boolean>()
        val router = ControllerInputRouter().apply {
            isDebugChordEnabled = { true }
            isDebugInspectorOpen = { true }
            onDebugVoiceHoldChanged = { holdEvents.add(it) }
        }
        val received = mutableListOf<ControllerCommand>()
        val collectJob = launch {
            router.events.collect { received.add(it.command) }
        }
        runCurrent()

        router.onVirtualButtonPress(ControllerCommand.LEFT_STICK_CLICK, this)
        router.onVirtualButtonRelease(ControllerCommand.LEFT_STICK_CLICK)
        runCurrent()

        assertEquals(listOf(true, false), holdEvents)
        assertTrue(received.isEmpty())
        collectJob.cancel()
    }

    @Test
    fun pageOverrideReplacesGlobalAndSeparatesSingleVsDualProfiles() {
        val globalSingle = DebugPageStyleOverride(
            paddingTopDp = 12f,
            contentScale = 0.92f,
            fontFamilyChoice = DebugFontFamilyChoice.SPACE_GROTESK
        )
        val gamesSingle = DebugPageStyleOverride(
            contentScale = 1.08f,
            topBarHeightDp = 56f
        )
        val gamesDual = DebugPageStyleOverride(
            paddingTopDp = 24f,
            cardAspectRatio = 1.35f
        )

        val state = DebugInspectorUiState(
            isDevModeEnabled = true,
            profiles = mapOf(
                DebugPageProfileKey(DebugStylePageId.GLOBAL_APP, DebugDisplayProfile.SINGLE_SCREEN).storageKey to globalSingle,
                DebugPageProfileKey(DebugStylePageId.PRIMARY_GAMES_LIBRARY, DebugDisplayProfile.SINGLE_SCREEN).storageKey to gamesSingle,
                DebugPageProfileKey(DebugStylePageId.PRIMARY_GAMES_LIBRARY, DebugDisplayProfile.DUAL_SCREEN).storageKey to gamesDual
            )
        )

        val resolvedSingle = state.effectiveOverrideFor(DebugStylePageId.PRIMARY_GAMES_LIBRARY, DebugDisplayProfile.SINGLE_SCREEN)
        assertEquals(12f, resolvedSingle.paddingTopDp)
        assertEquals(1.08f, resolvedSingle.contentScale) // Replaced, never multiplied
        assertEquals(56f, resolvedSingle.topBarHeightDp)
        assertEquals(DebugFontFamilyChoice.SPACE_GROTESK, resolvedSingle.fontFamilyChoice)

        val resolvedDual = state.effectiveOverrideFor(DebugStylePageId.PRIMARY_GAMES_LIBRARY, DebugDisplayProfile.DUAL_SCREEN)
        assertEquals(24f, resolvedDual.paddingTopDp)
        assertEquals(1.35f, resolvedDual.cardAspectRatio)
        assertNull(resolvedDual.contentScale)

        val comparingState = state.copy(isComparingOriginal = true)
        assertEquals(
            DebugPageStyleOverride.Empty,
            comparingState.effectiveOverrideFor(DebugStylePageId.PRIMARY_GAMES_LIBRARY, DebugDisplayProfile.SINGLE_SCREEN)
        )
    }

    @Test
    fun dualScreenDrawerRendersOnOppositeDisplay() {
        val editingPrimaryDual = DebugInspectorUiState(
            isDevModeEnabled = true,
            isOpen = true,
            targetScreen = DebugTargetScreen.PRIMARY,
            runtimeContext = DebugRuntimeContext(displayProfile = DebugDisplayProfile.DUAL_SCREEN)
        )
        assertFalse(editingPrimaryDual.shouldRenderDrawerOn(DebugTargetScreen.PRIMARY))
        assertTrue(editingPrimaryDual.shouldRenderDrawerOn(DebugTargetScreen.SECONDARY))

        val editingSecondaryDual = editingPrimaryDual.copy(targetScreen = DebugTargetScreen.SECONDARY)
        assertTrue(editingSecondaryDual.shouldRenderDrawerOn(DebugTargetScreen.PRIMARY))
        assertFalse(editingSecondaryDual.shouldRenderDrawerOn(DebugTargetScreen.SECONDARY))

        val singleScreen = editingPrimaryDual.copy(
            runtimeContext = DebugRuntimeContext(displayProfile = DebugDisplayProfile.SINGLE_SCREEN)
        )
        assertTrue(singleScreen.shouldRenderDrawerOn(DebugTargetScreen.PRIMARY))
        assertFalse(singleScreen.shouldRenderDrawerOn(DebugTargetScreen.SECONDARY))
    }

    @Test
    fun spokenAutoTagParsesAndStripsPrefixes() {
        assertEquals(DebugVoiceTag.BUG to "Card clips on bottom right", DebugVoiceTag.parseSpokenPrefix("Bug: card clips on bottom right"))
        assertEquals(DebugVoiceTag.FIX to "Tighten top padding", DebugVoiceTag.parseSpokenPrefix("Fix tighten top padding"))
        assertEquals(DebugVoiceTag.FEATURE to "Add quick sort badge", DebugVoiceTag.parseSpokenPrefix("Feature, add quick sort badge"))
        assertEquals(DebugVoiceTag.UI to "Raise glass opacity", DebugVoiceTag.parseSpokenPrefix("UI - raise glass opacity"))
        assertEquals(null to "Looks super crisp here", DebugVoiceTag.parseSpokenPrefix("Looks super crisp here"))
    }

    @Test
    fun storeRoundTripAndLogFormatterOutputsChecklistAndDiffBlocks() {
        val profileKey = DebugPageProfileKey(DebugStylePageId.SETTINGS_EMULATOR_PROFILES, DebugDisplayProfile.DUAL_SCREEN)
        val override = DebugPageStyleOverride(
            paddingTopDp = 16f,
            topBarHeightDp = 52f,
            bottomBarHeightDp = 46f,
            cardAspectRatio = 1.25f,
            fontFamilyChoice = DebugFontFamilyChoice.JETBRAINS_MONO,
            fontWeightBias = DebugFontWeightBias.BOLDER,
            primaryAccentHex = "#FF38BDF8",
            showScanlinesOverride = true,
            libraryPreview = DebugLibraryPreviewOverride(
                viewEngine = LibraryViewEngine.CAROUSEL_3D,
                gridColumns = 5,
                metadataPlacement = MetadataPlacement.SIDE_SPLIT
            ),
            developerNote = "Align header with Screen 2 cards",
            linkedScreenshots = listOf("arcds_debug_shot_SETTINGS_EMULATOR_PROFILES_20261230.png")
        )
        val entry = DebugVoiceJournalEntry(
            id = "entry-1",
            createdAtEpochMs = 1_767_000_000_000L,
            formattedTimestamp = "2026-12-30 12:00:00",
            category = DebugVoiceTag.UI,
            targetScreen = DebugTargetScreen.PRIMARY,
            pageId = DebugStylePageId.SETTINGS_EMULATOR_PROFILES,
            pageLabel = DebugStylePageId.SETTINGS_EMULATOR_PROFILES.displayName,
            displayProfile = DebugDisplayProfile.DUAL_SCREEN,
            resolutionDpiLabel = "1920x1080 (960x540dp @ 320dpi)",
            activeConsoleName = "Nintendo 3DS",
            focusedItemLabel = "Azahar RF",
            activeViewEngine = "CAROUSEL_3D",
            transcriptText = "Make the emulator header slightly taller",
            screenshotFileName = "arcds_debug_shot_SETTINGS_EMULATOR_PROFILES_20261230.png",
            source = DebugVoiceEntrySource.VOICE
        )
        val session = PersistedDebugSession(
            lastSavedVersionCode = 44,
            lastSavedVersionName = "0.1.0-alpha.44",
            isDevModeEnabled = true,
            drawerOpacity = 0.78f,
            isCompactHeight = false,
            profiles = mapOf(profileKey.storageKey to override),
            journalEntries = listOf(entry)
        )

        val encoded = DebugStyleStore.encode(session)
        val decoded = DebugStyleStore.decode(encoded)
        assertEquals(session.lastSavedVersionCode, decoded.lastSavedVersionCode)
        assertEquals(session.drawerOpacity, decoded.drawerOpacity, 0.001f)
        assertEquals(session.isCompactHeight, decoded.isCompactHeight)
        assertEquals(override, decoded.profiles[profileKey.storageKey])
        assertEquals(1, decoded.journalEntries.size)
        assertEquals(entry.transcriptText, decoded.journalEntries.first().transcriptText)

        val uiState = DebugInspectorUiState(
            isDevModeEnabled = true,
            profiles = decoded.profiles,
            journalEntries = decoded.journalEntries,
            runtimeContext = DebugRuntimeContext(
                displayProfile = DebugDisplayProfile.DUAL_SCREEN,
                primaryPageId = DebugStylePageId.SETTINGS_EMULATOR_PROFILES,
                primaryResolutionLabel = "1920x1080 (960x540dp @ 320dpi)"
            )
        )

        val markdown = DebugStyleLogFormatter.formatVoiceJournalMarkdown(decoded.journalEntries)
        assertTrue(markdown.contains("- [ ] **[UI]**"))
        assertTrue(markdown.contains("Nintendo 3DS"))
        assertTrue(markdown.contains("Make the emulator header slightly taller"))

        val styleLog = DebugStyleLogFormatter.formatStyleTweaksLog(uiState)
        assertTrue(styleLog.contains("[PAGE_STYLE::SETTINGS_EMULATOR_PROFILES::DUAL_SCREEN]"))
        assertTrue(styleLog.contains("DIFF topBarHeightDp = 52.00dp   (was default)"))
        assertTrue(styleLog.contains("fontFamilyChoice = JETBRAINS_MONO"))
        assertTrue(styleLog.contains("Make the emulator header slightly taller"))
    }
}
