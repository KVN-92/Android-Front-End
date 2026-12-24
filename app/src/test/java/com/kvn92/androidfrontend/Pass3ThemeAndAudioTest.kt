package com.kvn92.androidfrontend

import androidx.compose.ui.graphics.Color
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.androidfrontend.ui.audio.ConsoleWaveforms
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class Pass3ThemeAndAudioTest {

    @Test
    fun `console palette covers all 20 built-in platforms custom romm ids and null`() {
        val catalog = BuiltInConsoleCatalog()
        val specs = catalog.allSpecs()
        assertEquals(20, specs.size)

        specs.forEach { spec ->
            val style = ConsolePlatformPalette.forConsoleId(spec.info.id)
            assertNotEquals("Missing dedicated palette for ${spec.info.id}", ConsolePlatformPalette.defaultStyle.key, style.key)
            assertTrue("Transparent primaryAccent for ${spec.info.id}", style.primaryAccent != Color.Transparent && style.primaryAccent.alpha > 0f)
            assertTrue("Transparent secondaryAccent for ${spec.info.id}", style.secondaryAccent != Color.Transparent && style.secondaryAccent.alpha > 0f)
            assertTrue("Blank eraLabel for ${spec.info.id}", style.eraLabel.isNotBlank())
            assertTrue("Blank monogram for ${spec.info.id}", style.monogram.isNotBlank())
        }

        val rommMapped = ConsolePlatformPalette.forConsoleId("romm_snes")
        assertEquals("SNES", rommMapped.monogram)

        val custom = ConsolePlatformPalette.forConsoleId("romm_wonderswan")
        assertTrue(custom.primaryAccent.alpha > 0f)
        assertTrue(custom.secondaryAccent.alpha > 0f)
        assertTrue(custom.eraLabel.isNotBlank())
        assertTrue(custom.monogram.isNotBlank())
        assertEquals("WOND", custom.monogram)

        assertEquals(ConsolePlatformPalette.defaultStyle, ConsolePlatformPalette.forConsoleId(null))
        assertEquals(ConsolePlatformPalette.defaultStyle, ConsolePlatformPalette.forConsoleId("   "))
    }

    @Test
    fun `palette covers all launcher hubs and streaming providers`() {
        LauncherHub.entries.forEach { hub ->
            val style = ConsolePlatformPalette.forHub(hub)
            assertTrue("Transparent primaryAccent for hub $hub", style.primaryAccent.alpha > 0f)
            assertTrue("Transparent secondaryAccent for hub $hub", style.secondaryAccent.alpha > 0f)
            assertTrue("Blank eraLabel for hub $hub", style.eraLabel.isNotBlank())
            assertTrue("Blank monogram for hub $hub", style.monogram.isNotBlank())
        }

        val providerIds = listOf(
            "moonlight",
            "steam_link",
            "pxplay",
            "xbox",
            "geforce_now",
            "parsec",
            "unknown_client"
        )
        providerIds.forEach { id ->
            val style = ConsolePlatformPalette.forStreamProvider(id)
            assertTrue("Transparent primaryAccent for $id", style.primaryAccent.alpha > 0f)
            assertTrue("Transparent secondaryAccent for $id", style.secondaryAccent.alpha > 0f)
            assertTrue("Blank eraLabel for $id", style.eraLabel.isNotBlank())
            assertTrue("Blank monogram for $id", style.monogram.isNotBlank())
        }
        assertEquals("ML", ConsolePlatformPalette.forStreamProvider("moonlight").monogram)
        assertEquals("STM", ConsolePlatformPalette.forStreamProvider("steam_link").monogram)
        assertEquals("PS", ConsolePlatformPalette.forStreamProvider("pxplay").monogram)
        assertEquals("XB", ConsolePlatformPalette.forStreamProvider("xbox").monogram)
        assertEquals("GFN", ConsolePlatformPalette.forStreamProvider("geforce_now").monogram)
        assertEquals("PRC", ConsolePlatformPalette.forStreamProvider("parsec").monogram)
        assertEquals("STR", ConsolePlatformPalette.forStreamProvider("unknown_client").monogram)
    }

    @Test
    fun `procedural waveforms are click-free non-clipping and pitch-distinct`() {
        val tickLow = ConsoleWaveforms.generateFocusTick(0.97f)
        val tickMid = ConsoleWaveforms.generateFocusTick(1.00f)
        val tickHigh = ConsoleWaveforms.generateFocusTick(1.035f)
        val confirm = ConsoleWaveforms.generateConfirmChime()
        val back = ConsoleWaveforms.generateBackChime()
        val swooshUp = ConsoleWaveforms.generateBladeSwoosh(rising = true)
        val swooshDown = ConsoleWaveforms.generateBladeSwoosh(rising = false)

        val all = mapOf(
            "tickLow" to tickLow,
            "tickMid" to tickMid,
            "tickHigh" to tickHigh,
            "confirm" to confirm,
            "back" to back,
            "swooshUp" to swooshUp,
            "swooshDown" to swooshDown
        )

        all.forEach { (name, samples) ->
            assertTrue("$name should not be empty", samples.isNotEmpty())
            assertTrue("$name start sample should be near zero (was ${samples.first()})", abs(samples.first().toInt()) <= 2)
            assertTrue("$name end sample should be near zero (was ${samples.last()})", abs(samples.last().toInt()) <= 2)

            val peak = samples.maxOf { abs(it.toInt()) }
            assertTrue("$name should be audible (peak=$peak)", peak > 100)
            assertTrue("$name should not clip (peak=$peak)", peak < Short.MAX_VALUE)
        }

        assertFalse("Low and mid tick should differ", tickLow.contentEquals(tickMid))
        assertFalse("Mid and high tick should differ", tickMid.contentEquals(tickHigh))
        assertFalse("Low and high tick should differ", tickLow.contentEquals(tickHigh))
        assertFalse("Rising and falling swoosh should differ", swooshUp.contentEquals(swooshDown))
    }
}
