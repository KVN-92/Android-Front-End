package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.system.RomFilenameParser
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsoleCatalogAndScannerTest {

    private val catalog = BuiltInConsoleCatalog()

    @Test
    fun catalogContainsAllFiftyFivePlatforms() {
        val specs = catalog.allSpecs()
        assertEquals(55, specs.size)
        val expectedIds = setOf(
            "nes", "snes", "n64", "gc", "wii", "wiiu", "switch", "switch2",
            "gb", "gbc", "gba", "nds", "3ds",
            "psx", "ps2", "psp",
            "xbox", "xbox360",
            "sms", "genesis", "saturn", "dreamcast", "arcade",
            "psvita", "ps3", "fds", "virtualboy", "pokemini",
            "gamegear", "segacd", "sega32x", "sg1000",
            "pcengine", "pcenginecd",
            "neogeo", "neogeocd", "ngp", "ngpc",
            "wonderswan", "wonderswancolor",
            "atari2600", "atari5200", "atari7800", "atarilynx", "atarijaguar",
            "colecovision", "intellivision", "3do",
            "msx", "c64", "amiga", "pico8", "dos", "scummvm", "windows"
        )
        assertEquals(expectedIds, specs.map { it.info.id }.toSet())
    }

    @Test
    fun catalogResolvesCommonFolderAliases() {
        assertEquals("snes", catalog.findByFolderName("SNES")?.info?.id)
        assertEquals("snes", catalog.findByFolderName("Super Nintendo")?.info?.id)
        assertEquals("snes", catalog.findByFolderName("sfc")?.info?.id)
        assertEquals("psx", catalog.findByFolderName("ps1")?.info?.id)
        assertEquals("psx", catalog.findByFolderName("PSX")?.info?.id)
        assertEquals("nds", catalog.findByFolderName("nds")?.info?.id)
        assertEquals("3ds", catalog.findByFolderName("3ds")?.info?.id)
        assertEquals("gba", catalog.findByFolderName("gba")?.info?.id)
        assertEquals("switch", catalog.findByFolderName("switch")?.info?.id)
        assertEquals("switch2", catalog.findByFolderName("switch2")?.info?.id)
        assertEquals("switch2", catalog.findByFolderName("nsw2")?.info?.id)
        assertEquals("switch2", catalog.findByFolderName("nintendo switch 2")?.info?.id)
        assertEquals("xbox", catalog.findByFolderName("xbox")?.info?.id)
        assertEquals("xbox", catalog.findByFolderName("ogxbox")?.info?.id)
        assertEquals("xbox360", catalog.findByFolderName("xbox360")?.info?.id)
        assertEquals("xbox360", catalog.findByFolderName("x360")?.info?.id)
        assertEquals("genesis", catalog.findByFolderName("megadrive")?.info?.id)
        assertEquals("gc", catalog.findByFolderName("GameCube")?.info?.id)
        assertEquals("neogeo", catalog.findByFolderName("neogeo")?.info?.id)
        assertEquals("sg1000", catalog.findByFolderName("sg-1000")?.info?.id)
        assertEquals("psvita", catalog.findByFolderName("vita")?.info?.id)
        assertEquals("dos", catalog.findByFolderName("msdos")?.info?.id)
        assertEquals("scummvm", catalog.findByFolderName("scumm")?.info?.id)
        assertEquals("windows", catalog.findByFolderName("winlator")?.info?.id)
        assertEquals("pico8", catalog.findByFolderName("pico-8")?.info?.id)
        assertNotNull(catalog.getSpecById("dreamcast"))
    }

    @Test
    fun romFilenameParserCleansTagsAndPreservesDiscNumber() {
        assertEquals("Chrono Trigger", RomFilenameParser.cleanDisplayTitle("Chrono Trigger (USA) [!].sfc"))
        assertEquals("Final Fantasy VII (Disc 1)", RomFilenameParser.cleanDisplayTitle("Final_Fantasy_VII (USA) (Disc 1).chd"))
        assertEquals("Metroid Zero Mission", RomFilenameParser.cleanDisplayTitle("Metroid_Zero_Mission_(USA, Europe)_(Rev 1).gba"))
    }

    @Test
    fun romFilenameParserFiltersMetadataAndBinWhenCuePresent() {
        assertTrue(RomFilenameParser.shouldIgnoreFileName(".hidden.sfc", setOf("sfc")))
        assertTrue(RomFilenameParser.shouldIgnoreFileName("game.srm", setOf("srm", "sfc")))
        assertTrue(RomFilenameParser.shouldIgnoreFileName("cover.png", setOf("png", "iso")))
        assertFalse(RomFilenameParser.shouldIgnoreFileName("celeste.p8.png", setOf("png")))
        assertTrue(RomFilenameParser.shouldIgnoreFileName("track01.bin", setOf("bin", "cue")))
        assertFalse(RomFilenameParser.shouldIgnoreFileName("game.cue", setOf("bin", "cue")))
        assertFalse(RomFilenameParser.shouldIgnoreFileName("game.bin", setOf("bin")))
    }

    @Test
    fun stableGameIdIsDeterministicAndUnique() {
        val id1 = RomFilenameParser.stableGameId("snes", "snes/Chrono Trigger (USA).sfc")
        val id2 = RomFilenameParser.stableGameId("snes", "SNES/chrono trigger (usa).sfc")
        val id3 = RomFilenameParser.stableGameId("snes", "snes/EarthBound (USA).sfc")
        assertEquals(id1, id2)
        assertNotEquals(id1, id3)
        assertTrue(id1.startsWith("snes_"))
    }
}
