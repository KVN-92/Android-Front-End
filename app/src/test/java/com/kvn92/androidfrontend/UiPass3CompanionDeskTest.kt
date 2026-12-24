package com.kvn92.androidfrontend

import android.content.ContextWrapper
import com.kvn92.androidfrontend.core.input.ControllerInputRouter
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.data.model.CompanionDeskResolver
import com.kvn92.androidfrontend.data.model.CompanionMediaMode
import com.kvn92.androidfrontend.data.model.CompanionSearchFilter
import com.kvn92.androidfrontend.data.model.CompanionTrophyFilter
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GuideFontScale
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.RaAchievementItem
import com.kvn92.androidfrontend.data.model.SearchResultItem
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UiPass3CompanionDeskTest {

    @Test
    fun resolveSyncedConsoleId_prioritizesActiveConsoleGameThenFocusedPreview() {
        val psxPreview = FocusedItemPreview(
            hub = LauncherHub.LIBRARY,
            title = "Final Fantasy VII",
            subtitle = "PS1",
            description = "",
            consoleId = "psx"
        )
        assertEquals(
            "snes",
            CompanionDeskResolver.resolveSyncedConsoleId(
                activeSessionConsoleId = "snes",
                activeSessionIsAndroidApp = false,
                focusedPreview = psxPreview
            )
        )

        val gcPreview = psxPreview.copy(consoleId = "gc")
        assertEquals(
            "gc",
            CompanionDeskResolver.resolveSyncedConsoleId(
                activeSessionConsoleId = "snes",
                activeSessionIsAndroidApp = true,
                focusedPreview = gcPreview
            )
        )

        assertEquals(
            "gc",
            CompanionDeskResolver.resolveSyncedConsoleId(
                activeSessionConsoleId = null,
                activeSessionIsAndroidApp = false,
                focusedPreview = gcPreview
            )
        )

        val settingsPreview = FocusedItemPreview(
            hub = LauncherHub.SETTINGS,
            title = "Display Mode",
            subtitle = "System",
            description = ""
        )
        assertNull(
            CompanionDeskResolver.resolveSyncedConsoleId(
                activeSessionConsoleId = null,
                activeSessionIsAndroidApp = false,
                focusedPreview = settingsPreview
            )
        )
    }

    @Test
    fun isLiveSettingsInspectorActive_requiresSettingsHubWithoutActiveGameSession() {
        val settingsPreview = FocusedItemPreview(
            hub = LauncherHub.SETTINGS,
            title = "Theme Pack",
            subtitle = "THEME & SOUND",
            description = "Pick a visual console theme."
        )
        assertTrue(
            CompanionDeskResolver.isLiveSettingsInspectorActive(
                activeHub = LauncherHub.SETTINGS,
                hasActiveGameSession = false,
                focusedPreview = settingsPreview
            )
        )
        assertFalse(
            CompanionDeskResolver.isLiveSettingsInspectorActive(
                activeHub = LauncherHub.SETTINGS,
                hasActiveGameSession = true,
                focusedPreview = settingsPreview
            )
        )
        assertFalse(
            CompanionDeskResolver.isLiveSettingsInspectorActive(
                activeHub = LauncherHub.LIBRARY,
                hasActiveGameSession = false,
                focusedPreview = settingsPreview
            )
        )
        assertFalse(
            CompanionDeskResolver.isLiveSettingsInspectorActive(
                activeHub = LauncherHub.SETTINGS,
                hasActiveGameSession = false,
                focusedPreview = settingsPreview.copy(hub = LauncherHub.LIBRARY)
            )
        )
    }

    @Test
    fun mediaModeSelection_respectsVideoAndReduceMotion() {
        assertEquals(
            CompanionMediaMode.VIDEO,
            CompanionDeskResolver.selectDefaultMediaMode(
                hasCover = true,
                hasSnap = true,
                hasVideo = true,
                reduceMotion = false
            )
        )
        assertEquals(
            listOf(CompanionMediaMode.COVER, CompanionMediaMode.SNAP, CompanionMediaMode.VIDEO),
            CompanionDeskResolver.availableMediaModes(
                hasCover = true,
                hasSnap = true,
                hasVideo = true,
                reduceMotion = false
            )
        )

        assertEquals(
            CompanionMediaMode.COVER,
            CompanionDeskResolver.selectDefaultMediaMode(
                hasCover = true,
                hasSnap = true,
                hasVideo = true,
                reduceMotion = true
            )
        )
        assertEquals(
            CompanionMediaMode.SNAP,
            CompanionDeskResolver.selectDefaultMediaMode(
                hasCover = false,
                hasSnap = true,
                hasVideo = true,
                reduceMotion = true
            )
        )
        assertEquals(
            listOf(CompanionMediaMode.COVER, CompanionMediaMode.SNAP),
            CompanionDeskResolver.availableMediaModes(
                hasCover = true,
                hasSnap = true,
                hasVideo = true,
                reduceMotion = true
            )
        )
    }

    @Test
    fun guideHelpers_detectAsciiWalkthroughsFindLinesAndClampFontScale() {
        assertTrue(CompanionDeskResolver.looksLikeAsciiWalkthrough("zelda.txt", "Welcome!"))
        assertTrue(
            CompanionDeskResolver.looksLikeAsciiWalkthrough(
                "guide.md",
                "+--------+\n| MAP 01 |\n+--------+"
            )
        )
        assertTrue(
            CompanionDeskResolver.looksLikeAsciiWalkthrough(
                "notes.md",
                "Section 1\n=========\nStart in the village."
            )
        )
        assertFalse(
            CompanionDeskResolver.looksLikeAsciiWalkthrough(
                "walkthrough.md",
                "# Chapter One\nHead north past the old bridge and collect the brass key."
            )
        )

        val lines = listOf("Intro", "Find the Golden Key", "Open the gate", "Second key fragment")
        assertEquals(emptyList<Int>(), CompanionDeskResolver.findMatchingGuideLineIndices(lines, "   "))
        assertEquals(listOf(1, 3), CompanionDeskResolver.findMatchingGuideLineIndices(lines, "key"))

        assertEquals(GuideFontScale.SMALL, GuideFontScale.SMALL.smaller())
        assertEquals(GuideFontScale.NORMAL, GuideFontScale.SMALL.larger())
        assertEquals(GuideFontScale.LARGE, GuideFontScale.NORMAL.larger())
        assertEquals(GuideFontScale.XL, GuideFontScale.LARGE.larger())
        assertEquals(GuideFontScale.XL, GuideFontScale.XL.larger())
        assertEquals(GuideFontScale.LARGE, GuideFontScale.XL.smaller())
    }

    @Test
    fun trophyBadgesAndFilters_andSearchFilters_partitionAccurately() {
        assertEquals(
            "https://media.retroachievements.org/Badge/12345.png",
            CompanionDeskResolver.buildRaBadgeUrl("12345", isUnlocked = true)
        )
        assertEquals(
            "https://media.retroachievements.org/Badge/12345_lock.png",
            CompanionDeskResolver.buildRaBadgeUrl(" 12345 ", isUnlocked = false)
        )
        assertNull(CompanionDeskResolver.buildRaBadgeUrl("   ", isUnlocked = true))

        val achievements = listOf(
            RaAchievementItem("1", "First Step", "Clear stage 1", 5, isUnlocked = true, isHardcore = true, dateEarned = "2026-01-01", badgeName = "100"),
            RaAchievementItem("2", "Treasure Hunter", "Open 10 chests", 10, isUnlocked = false, isHardcore = false, dateEarned = null, badgeName = "101"),
            RaAchievementItem("3", "Champion", "Beat final boss", 25, isUnlocked = true, isHardcore = false, dateEarned = "2026-01-02", badgeName = "102")
        )
        assertEquals(3, CompanionDeskResolver.filterAchievements(achievements, CompanionTrophyFilter.ALL).size)
        assertEquals(listOf("2"), CompanionDeskResolver.filterAchievements(achievements, CompanionTrophyFilter.LOCKED).map { it.id })
        assertEquals(listOf("1", "3"), CompanionDeskResolver.filterAchievements(achievements, CompanionTrophyFilter.UNLOCKED).map { it.id })

        val results = listOf(
            SearchResultItem("g1", "Super Metroid", "SNES", "ROM", consoleId = "snes", isGame = true, targetKey = "game:1"),
            SearchResultItem("c1", "Super Nintendo", "Nintendo", "SNES", consoleId = "snes", targetKey = "console:snes"),
            SearchResultItem("a1", "RetroArch", "Emulator", "APP", targetKey = "app:com.retroarch")
        )
        assertEquals(3, CompanionDeskResolver.filterSearchResults(results, CompanionSearchFilter.ALL).size)
        assertEquals(listOf("g1"), CompanionDeskResolver.filterSearchResults(results, CompanionSearchFilter.GAMES).map { it.id })
        assertEquals(listOf("c1"), CompanionDeskResolver.filterSearchResults(results, CompanionSearchFilter.CONSOLES).map { it.id })
        assertEquals(listOf("a1"), CompanionDeskResolver.filterSearchResults(results, CompanionSearchFilter.APPS).map { it.id })
    }

    @Test
    fun sessionCoordinator_emitsStepFocusedSettingEvents() = runTest {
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
            val steps = mutableListOf<Boolean>()
            val job = launch(UnconfinedTestDispatcher(testScheduler)) {
                coordinator.stepFocusedSettingEvents.collect { steps += it }
            }

            coordinator.requestStepFocusedSetting(true)
            coordinator.requestStepFocusedSetting(false)
            runCurrent()

            assertEquals(listOf(true, false), steps)
            job.cancel()
        } finally {
            coordinatorScope.cancel()
        }
    }
}
