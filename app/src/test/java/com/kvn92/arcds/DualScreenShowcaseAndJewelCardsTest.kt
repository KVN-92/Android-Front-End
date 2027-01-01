package com.kvn92.arcds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.kvn92.arcds.data.remote.impl.RommJsonParser
import com.kvn92.arcds.data.remote.impl.ScreenScraperJsonParser
import com.kvn92.arcds.ui.components.CompanionPrimaryMedia
import com.kvn92.arcds.ui.components.CompanionRatingBadge
import com.kvn92.arcds.ui.components.CompanionShowcaseLogic
import com.kvn92.arcds.ui.components.DetailsLogoSizing
import com.kvn92.arcds.ui.components.MetacriticTier
import com.kvn92.arcds.ui.components.SplitLeftPaneMode
import com.kvn92.arcds.ui.components.VerticalCarouselMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DualScreenShowcaseAndJewelCardsTest {

    @Test
    fun `details pane logo sizing keeps consoles and folders at uniform compact optical height`() {
        val (_, consoleHeightDp) = DetailsLogoSizing.computeBoxDp(
            aspectRatio = 2.6f,
            isFullScreenShowcase = false,
            isCompactHeight = false
        )
        val (wideFolderWidthDp, _) = DetailsLogoSizing.computeBoxDp(
            aspectRatio = 6.4f,
            isFullScreenShowcase = false,
            isCompactHeight = false
        )
        assertTrue(
            "Single-screen console logo height ($consoleHeightDp) should stay <= ${DetailsLogoSizing.SINGLE_SCREEN_SLOT_HEIGHT_DP}dp",
            consoleHeightDp <= DetailsLogoSizing.SINGLE_SCREEN_SLOT_HEIGHT_DP + 0.01f
        )
        assertTrue(
            "Single-screen wide folder logo should be width-bounded within ${DetailsLogoSizing.SINGLE_SCREEN_DETAILS_MAX_WIDTH_DP}dp",
            wideFolderWidthDp <= DetailsLogoSizing.SINGLE_SCREEN_DETAILS_MAX_WIDTH_DP + 0.01f
        )
        assertTrue(
            "Full-screen showcase logo slot should be slightly taller than single-screen",
            DetailsLogoSizing.FULL_SCREEN_SLOT_HEIGHT_DP > DetailsLogoSizing.SINGLE_SCREEN_SLOT_HEIGHT_DP
        )
        assertEquals(0.94f, DetailsLogoSizing.FULL_SCREEN_WIDTH_FRACTION, 0.001f)
        assertEquals(10f, DetailsLogoSizing.FULL_SCREEN_TOP_ANCHOR_PADDING_DP, 0.001f)
        assertEquals(1180f, DetailsLogoSizing.FULL_SCREEN_DETAILS_MAX_WIDTH_DP, 0.001f)
        assertEquals(0.56f, CompanionShowcaseLogic.TOP_HALF_WEIGHT, 0.001f)
        assertEquals(0.44f, CompanionShowcaseLogic.BOTTOM_HALF_WEIGHT, 0.001f)
        assertEquals(1.0f, CompanionShowcaseLogic.TOP_HALF_WEIGHT + CompanionShowcaseLogic.BOTTOM_HALF_WEIGHT, 0.001f)
        assertEquals(1.0f, CompanionShowcaseLogic.TOP_LEFT_MEDIA_WEIGHT + CompanionShowcaseLogic.TOP_RIGHT_META_WEIGHT, 0.001f)
        assertEquals(10f, CompanionShowcaseLogic.OUTER_HORIZONTAL_PADDING_DP, 0.001f)
        assertEquals(10f, CompanionShowcaseLogic.OUTER_TOP_PADDING_DP, 0.001f)
        assertEquals(8f, CompanionShowcaseLogic.OUTER_BOTTOM_PADDING_DP, 0.001f)
        assertEquals(0.50f, DetailsLogoSizing.SINGLE_SCREEN_CAROUSEL_WEIGHT, 0.001f)
        assertEquals(0.50f, DetailsLogoSizing.SINGLE_SCREEN_DETAILS_WEIGHT, 0.001f)
        assertEquals(
            1.0f,
            DetailsLogoSizing.SINGLE_SCREEN_CAROUSEL_WEIGHT + DetailsLogoSizing.SINGLE_SCREEN_DETAILS_WEIGHT,
            0.001f
        )
        assertTrue(
            "Metadata font should be prominently larger than synopsis font",
            DetailsLogoSizing.SINGLE_SCREEN_META_FONT_SP > DetailsLogoSizing.SINGLE_SCREEN_SYNOPSIS_FONT_SP + 2.5f &&
                DetailsLogoSizing.FULL_SCREEN_META_FONT_SP > DetailsLogoSizing.FULL_SCREEN_SYNOPSIS_FONT_SP + 3.5f
        )
    }

    @Test
    fun `jewel diagonal console card gradient is opaque rich and luminance-safe`() {
        val samplePalettes = listOf(
            Color(0xFFE60012) to Color(0xFF0AB9E6), // Switch red/cyan
            Color(0xFFEAB308) to Color(0xFF22C55E), // GBC bright yellow
            Color(0xFFD4D4D8) to Color(0xFF71717A), // NDS metallic silver
            Color(0xFF6B5CE7) to Color(0xFF9381FF)  // SNES/GC indigo
        )

        for ((primary, secondary) in samplePalettes) {
            val (topLeft, centerCore, bottomRight) = VerticalCarouselMath.computeJewelCardGradientColors(
                primaryAccent = primary,
                secondaryAccent = secondary
            )
            assertEquals(1f, topLeft.alpha, 0.001f)
            assertEquals(1f, centerCore.alpha, 0.001f)
            assertEquals(1f, bottomRight.alpha, 0.001f)
            assertTrue(
                "Diagonal jewel gradient should deepen from topLeft (${topLeft.luminance()}) to bottomRight (${bottomRight.luminance()})",
                topLeft.luminance() > bottomRight.luminance()
            )
            assertTrue(
                "Top-left highlight should stay rich jewel-toned rather than washed-out white (${topLeft.luminance()})",
                topLeft.luminance() <= 0.42f
            )

            val bevel = VerticalCarouselMath.computeJewelBevelBaseColor(primary, secondary)
            assertEquals(1f, bevel.alpha, 0.001f)
            assertTrue("Bevel wall should be darker than the card face", bevel.luminance() < topLeft.luminance())
        }
    }

    @Test
    fun `companion media resolver enforces Video then Screenshot then FanArt then ConsoleEmblem order`() {
        val videoPrimary = CompanionShowcaseLogic.resolvePrimaryMedia(
            videoUri = "https://cdn.example/clip.mp4",
            screenshotUrl = "https://cdn.example/ss.png",
            heroArtUrl = "https://cdn.example/fanart.jpg",
            consoleId = "snes"
        )
        assertEquals(
            CompanionPrimaryMedia.Video(
                uri = "https://cdn.example/clip.mp4",
                posterUrl = "https://cdn.example/ss.png"
            ),
            videoPrimary
        )

        val videoWithFanArtPoster = CompanionShowcaseLogic.resolvePrimaryMedia(
            videoUri = "content://videos/1",
            screenshotUrl = "  ",
            heroArtUrl = "https://cdn.example/fanart.jpg",
            consoleId = "psx"
        )
        assertEquals(
            CompanionPrimaryMedia.Video(
                uri = "content://videos/1",
                posterUrl = "https://cdn.example/fanart.jpg"
            ),
            videoWithFanArtPoster
        )

        val screenshotFallback = CompanionShowcaseLogic.resolvePrimaryMedia(
            videoUri = null,
            screenshotUrl = "https://cdn.example/ss.png",
            heroArtUrl = "https://cdn.example/fanart.jpg",
            consoleId = "n64"
        )
        assertEquals(CompanionPrimaryMedia.Screenshot("https://cdn.example/ss.png"), screenshotFallback)

        val fanArtFallback = CompanionShowcaseLogic.resolvePrimaryMedia(
            videoUri = "",
            screenshotUrl = null,
            heroArtUrl = "https://cdn.example/fanart.jpg",
            consoleId = "gc"
        )
        assertEquals(CompanionPrimaryMedia.FanArt("https://cdn.example/fanart.jpg"), fanArtFallback)

        val emblemFallback = CompanionShowcaseLogic.resolvePrimaryMedia(
            videoUri = null,
            screenshotUrl = null,
            heroArtUrl = " ",
            consoleId = "gba"
        )
        assertEquals(CompanionPrimaryMedia.ConsoleEmblem("gba"), emblemFallback)
        assertEquals(2_000L, CompanionShowcaseLogic.VIDEO_SETTLE_DELAY_MS)
        assertEquals(2, SplitLeftPaneMode.entries.size)
    }

    @Test
    fun `companion rating resolver prefers color-coded Metacritic and falls back to general rating`() {
        assertEquals(
            CompanionRatingBadge.Metacritic(score = 92, tier = MetacriticTier.GREEN),
            CompanionShowcaseLogic.resolveRatingBadge(metacriticScore = 92, generalRating = 4.5f)
        )
        assertEquals(
            CompanionRatingBadge.Metacritic(score = 75, tier = MetacriticTier.GREEN),
            CompanionShowcaseLogic.resolveRatingBadge(metacriticScore = 75, generalRating = null)
        )
        assertEquals(
            CompanionRatingBadge.Metacritic(score = 68, tier = MetacriticTier.AMBER),
            CompanionShowcaseLogic.resolveRatingBadge(metacriticScore = 68, generalRating = 3.4f)
        )
        assertEquals(
            CompanionRatingBadge.Metacritic(score = 44, tier = MetacriticTier.RED),
            CompanionShowcaseLogic.resolveRatingBadge(metacriticScore = 44, generalRating = 2.1f)
        )

        val generalFallback = CompanionShowcaseLogic.resolveRatingBadge(
            metacriticScore = null,
            generalRating = 4.4f
        )
        assertEquals(
            CompanionRatingBadge.General(formattedScore = "4.4", outOfFive = 4.4f),
            generalFallback
        )

        val scaledGeneral = CompanionShowcaseLogic.resolveRatingBadge(
            metacriticScore = 0,
            generalRating = 86f
        )
        assertEquals(
            CompanionRatingBadge.General(formattedScore = "4.3", outOfFive = 4.3f),
            scaledGeneral
        )

        assertEquals(
            CompanionRatingBadge.None,
            CompanionShowcaseLogic.resolveRatingBadge(metacriticScore = null, generalRating = null)
        )
    }

    @Test
    fun `marquee duration scales cleanly with overflow distance`() {
        assertEquals(0, CompanionShowcaseLogic.computeMarqueeDurationMs(0f))
        val shortScroll = CompanionShowcaseLogic.computeMarqueeDurationMs(90f)
        val longScroll = CompanionShowcaseLogic.computeMarqueeDurationMs(360f)
        assertTrue("Longer descriptions should take longer to scroll ($shortScroll vs $longScroll)", longScroll > shortScroll)
        assertTrue("Marquee duration should be bounded", CompanionShowcaseLogic.computeMarqueeDurationMs(5000f) <= 45_000)
    }

    @Test
    fun `RomM and ScreenScraper parsers extract Metacritic screenshot and video preview URLs`() {
        assertEquals(89, RommJsonParser.normalizeMetacriticScore(89.0))
        assertEquals(84, RommJsonParser.normalizeMetacriticScore(8.4))
        assertNull(RommJsonParser.normalizeMetacriticScore(0.0))

        val romJson = """
            {
              "items": [
                {
                  "id": 42,
                  "fs_name": "Chrono Trigger (USA).sfc",
                  "name": "Chrono Trigger",
                  "summary": "A timeless time-traveling RPG adventure.",
                  "path_cover_small": "/assets/cover_small.png",
                  "path_cover_large": "/assets/cover_large.png",
                  "url_screenshots": ["/assets/ss1.png"],
                  "url_video": "/assets/preview.mp4",
                  "metadatum": {
                    "metacritic": 95,
                    "average_rating": 94.0,
                    "genres": ["RPG"],
                    "developer": "Square"
                  }
                }
              ],
              "total": 1
            }
        """.trimIndent()
        val page = RommJsonParser.parseRoms(romJson, "https://romm.local", "snes")
        val game = page.items.first().gameItem
        assertEquals(95, game.metacriticScore)
        assertEquals("https://romm.local/assets/ss1.png", game.screenshotUrl)
        assertEquals("https://romm.local/assets/preview.mp4", game.videoPreviewUrl)

        val ssJson = """
            {
              "response": {
                "jeu": {
                  "medias": [
                    { "type": "video", "region": "us", "url": "https://ss.example/raw.mp4" },
                    { "type": "video-normalized", "region": "us", "url": "https://ss.example/norm.mp4" },
                    { "type": "ss", "region": "us", "url": "https://ss.example/ss.png" }
                  ]
                }
              }
            }
        """.trimIndent()
        val scraped = ScreenScraperJsonParser.parseGameInfo(ssJson)
        assertNotNull(scraped)
        assertEquals("https://ss.example/norm.mp4", scraped?.videoPreviewUrl)
        assertEquals("https://ss.example/ss.png", scraped?.screenshotUrl)
    }
}
