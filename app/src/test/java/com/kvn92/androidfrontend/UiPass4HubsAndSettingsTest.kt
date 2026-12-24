package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.data.model.AppShortcut
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.RecentRaGame
import com.kvn92.androidfrontend.data.model.TrophyRoomMatcher
import com.kvn92.androidfrontend.viewmodel.RommViewModel
import com.kvn92.androidfrontend.viewmodel.SettingsCategory
import com.kvn92.androidfrontend.viewmodel.SettingsRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UiPass4HubsAndSettingsTest {

    @Test
    fun settingsCategoriesPartitionAllRowsExactlyOnce() {
        assertEquals(6, SettingsCategory.entries.size)
        val flattened = SettingsCategory.entries.flatMap { it.rows }
        assertEquals(43, SettingsRow.entries.size)
        assertEquals(SettingsRow.entries.size, flattened.size)
        assertEquals(flattened.size, flattened.toSet().size)
        assertEquals(SettingsRow.entries.toSet(), flattened.toSet())

        for (row in SettingsRow.entries) {
            val category = SettingsCategory.categoryForRow(row)
            assertTrue("Expected $row in ${category.name}", row in category.rows)
        }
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
    fun rommGridConstantsMatch4x3Storefront() {
        assertEquals(4, RommViewModel.ROMM_COLUMNS)
        assertEquals(12, RommViewModel.ROMM_ITEMS_PER_PAGE)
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
}
