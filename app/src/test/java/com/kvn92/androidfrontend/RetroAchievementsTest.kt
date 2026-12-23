package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.data.remote.impl.RetroAchievementsJsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RetroAchievementsTest {

    @Test
    fun parsesUserSummaryPointsRankRecentGamesAndAchievements() {
        val json = """
            {
              "User": "PlayerOne",
              "TotalPoints": 12450,
              "TotalSoftcorePoints": 320,
              "Rank": 4821,
              "Motto": "100% or bust",
              "RecentlyPlayed": [
                {
                  "GameID": 319,
                  "Title": "Chrono Trigger",
                  "ConsoleName": "SNES"
                }
              ],
              "Awarded": {
                "319": {
                  "NumPossibleAchievements": 64,
                  "NumAchieved": 18,
                  "NumAchievedHardcore": 22
                }
              },
              "RecentAchievements": {
                "319": {
                  "5001": {
                    "Title": "Hero of 600 AD",
                    "GameTitle": "Chrono Trigger",
                    "Points": 10,
                    "HardcoreAchieved": 1,
                    "DateAwarded": "2026-12-23 18:10:00"
                  }
                }
              }
            }
        """.trimIndent()

        val feed = RetroAchievementsJsonParser.parseUserSummary(json, "Fallback")
        assertEquals("PlayerOne", feed.username)
        assertEquals(12450, feed.totalPoints)
        assertEquals(320, feed.softcorePoints)
        assertEquals(4821, feed.rank)
        assertEquals(1, feed.recentGames.size)
        assertEquals(22, feed.recentGames[0].unlockedCount)
        assertEquals(64, feed.recentGames[0].totalCount)
        assertEquals(1, feed.recentAchievements.size)
        assertTrue(feed.recentAchievements[0].isHardcore)
        assertEquals("Hero of 600 AD", feed.recentAchievements[0].title)

        val match = RetroAchievementsJsonParser.findMatchingRecentGame(feed, "Chrono Trigger (USA)")
        assertNotNull(match)
        assertEquals("319", match?.gameId)
    }

    @Test
    fun parsesGameProgressUsingHighestAwardedCount() {
        val json = """
            {
              "NumAchievements": 40,
              "NumAwardedToUser": 12,
              "NumAwardedToUserHardcore": 15
            }
        """.trimIndent()

        val progress = RetroAchievementsJsonParser.parseGameProgress(json, "14402")
        assertEquals("14402", progress.gameId)
        assertEquals(15, progress.unlockedCount)
        assertEquals(40, progress.totalCount)
    }
}
