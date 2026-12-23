package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.data.remote.impl.LibretroThumbnailUrlBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkScraperTest {

    @Test
    fun sanitizeNameReplacesInvalidCharactersWithUnderscore() {
        assertEquals(
            "The Legend of Zelda_ A Link to the Past",
            LibretroThumbnailUrlBuilder.sanitizeName("The Legend of Zelda: A Link to the Past")
        )
        assertEquals(
            "Sonic _ Knuckles",
            LibretroThumbnailUrlBuilder.sanitizeName("Sonic & Knuckles")
        )
        assertEquals(
            "A_B_C_D_E_F",
            LibretroThumbnailUrlBuilder.sanitizeName("A*B/C<D>E?F")
        )
    }

    @Test
    fun candidateBoxArtUrlsAddRegionFallbacksForUntaggedTitles() {
        val urls = LibretroThumbnailUrlBuilder.candidateBoxArtUrls(
            libretroSystemName = "Nintendo - Super Nintendo Entertainment System",
            gameTitle = "The Legend of Zelda: A Link to the Past"
        )
        assertTrue(urls.size >= 5)
        assertEquals(
            "https://thumbnails.libretro.com/Nintendo%20-%20Super%20Nintendo%20Entertainment%20System/Named_Boxarts/The%20Legend%20of%20Zelda_%20A%20Link%20to%20the%20Past.png",
            urls[0]
        )
        assertTrue(urls.any { it.endsWith("%28USA%29.png") })
        assertTrue(urls.any { it.endsWith("%28World%29.png") })
        assertTrue(urls.any { it.endsWith("%28Europe%29.png") })
    }

    @Test
    fun candidateBoxArtUrlsSkipRegionFallbacksWhenAlreadyTagged() {
        val urls = LibretroThumbnailUrlBuilder.candidateBoxArtUrls(
            libretroSystemName = "Sony - PlayStation",
            gameTitle = "Metal Gear Solid (USA)"
        )
        assertEquals(1, urls.size)
        assertTrue(urls[0].contains("/Named_Boxarts/"))
        assertFalse(urls[0].contains("%28USA%29%20%28USA%29"))
    }
}
