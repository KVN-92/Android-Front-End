package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.cache.ArtworkDiskCache
import com.kvn92.androidfrontend.core.cache.ArtworkKeyMapper
import com.kvn92.androidfrontend.core.system.AppStorageLayout
import com.kvn92.androidfrontend.core.system.EsdeNaming
import com.kvn92.androidfrontend.core.system.StorageUriUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppStorageLayoutTest {

    @Test
    fun definesExpectedEsdeRootAndSubfolderConstants() {
        assertEquals("ConsoleFrontEnd", AppStorageLayout.ROOT_FOLDER_NAME)
        assertEquals(".nomedia", AppStorageLayout.NOMEDIA_FILE_NAME)
        assertEquals(
            listOf("ROMs", "downloaded_media", "music", "backups", "updates", "logs"),
            AppStorageLayout.allTopLevelSubdirs
        )
        assertEquals(
            listOf("covers", "fanart", "marquees", "screenshots", "videos", "manuals", "custom"),
            AppStorageLayout.esdePrecreatedSystemMediaDirs
        )
    }

    @Test
    fun clearableImageDirsNeverIncludeUserMediaFolders() {
        assertTrue(AppStorageLayout.esdeClearableImageDirs.contains("covers"))
        assertTrue(AppStorageLayout.esdeClearableImageDirs.contains("fanart"))
        assertTrue(AppStorageLayout.esdeClearableImageDirs.contains("marquees"))
        assertTrue(AppStorageLayout.esdeClearableImageDirs.contains("screenshots"))
        assertTrue(AppStorageLayout.esdeClearableImageDirs.contains("titlescreens"))
        assertTrue(AppStorageLayout.esdeClearableImageDirs.contains("3dboxes"))
        assertTrue(AppStorageLayout.esdeClearableImageDirs.contains("backcovers"))
        assertTrue(AppStorageLayout.esdeClearableImageDirs.contains("miximages"))
        assertTrue(AppStorageLayout.esdeClearableImageDirs.contains("physicalmedia"))
        assertTrue(AppStorageLayout.esdeClearableImageDirs.contains("misc"))

        assertFalse(AppStorageLayout.esdeClearableImageDirs.contains("videos"))
        assertFalse(AppStorageLayout.esdeClearableImageDirs.contains("manuals"))
        assertFalse(AppStorageLayout.esdeClearableImageDirs.contains("custom"))
    }

    @Test
    fun mapsConsoleIdsAndRomStemsToEsdeNames() {
        assertEquals("n3ds", EsdeNaming.systemFolderForConsoleId("3ds"))
        assertEquals("n3ds", EsdeNaming.systemFolderForConsoleId("romm_3ds"))
        assertEquals("mastersystem", EsdeNaming.systemFolderForConsoleId("sms"))
        assertEquals("mastersystem", EsdeNaming.systemFolderForConsoleId("ROMM_SMS"))
        assertEquals("snes", EsdeNaming.systemFolderForConsoleId("snes"))
        assertEquals("psx", EsdeNaming.systemFolderForConsoleId("romm_psx"))

        assertEquals(
            "Super Mario World (USA) [!]",
            EsdeNaming.extractRomStem(
                "file:///storage/emulated/0/ConsoleFrontEnd/ROMs/snes/Super%20Mario%20World%20(USA)%20%5B!%5D.sfc",
                "Fallback"
            )
        )
        assertEquals(
            "Chrono Trigger (USA)",
            EsdeNaming.extractRomStem("romm://42/Chrono%20Trigger%20(USA).sfc", "Fallback")
        )
        assertEquals(
            "Mario Kart 7 (USA)",
            EsdeNaming.extractRomStem(
                "content://com.android.externalstorage.documents/tree/primary%3AROMs/document/primary%3AROMs%2Fn3ds%2FMario%20Kart%207%20(USA).3ds",
                "Fallback"
            )
        )
        assertEquals(
            "Final Fantasy VII_ Disc 1",
            EsdeNaming.extractRomStem(null, "Final Fantasy VII: Disc 1")
        )
        assertEquals(
            "esde:covers:snes:Chrono Trigger (USA)",
            EsdeNaming.mediaCacheKey("covers", "snes", "Chrono Trigger (USA)")
        )
        assertEquals(
            "custom_esde:covers:n3ds:Mario Kart 7",
            EsdeNaming.customMediaCacheKey("covers", "n3ds", "Mario Kart 7")
        )
    }

    @Test
    fun roundTripsSpecialCharactersInFileUris() {
        val tricky = File("/storage/emulated/0/ConsoleFrontEnd/ROMs/snes/Super Mario #1 [!] (USA) 100%?.sfc")
        val uriString = StorageUriUtils.fileToUriString(tricky)
        assertTrue(uriString.startsWith("file:///"))
        assertTrue(StorageUriUtils.isFileUri(uriString))
        assertFalse(StorageUriUtils.isContentUri(uriString))
        val parsed = StorageUriUtils.fileFromUriString(uriString)
        assertEquals(tricky.path, parsed?.path)
    }

    @Test
    fun shortTreeLabelExtractsCleanFolderNameFromSafUri() {
        assertEquals(
            "Games/ROMs",
            StorageUriUtils.shortTreeLabel("content://com.android.externalstorage.documents/tree/primary%3AGames%2FROMs")
        )
        assertEquals(
            "SDCard/Emulation",
            StorageUriUtils.shortTreeLabel("content://com.android.externalstorage.documents/tree/1234-5678%3ASDCard%2FEmulation")
        )
    }

    @Test
    fun mapsEsdeAndLegacyArtworkCacheKeysToNestedFolders() {
        val esdeCover = ArtworkKeyMapper.map("esde:covers:snes:Super Mario World (USA) [!]")
        assertEquals(listOf("snes", "covers"), esdeCover.relativeDirSegments)
        assertEquals("Super Mario World (USA) [!]", esdeCover.baseName)
        assertFalse(esdeCover.isCustom)

        val esdeColonStem = ArtworkKeyMapper.map("esde:fanart:n3ds:Mario: Kart 7")
        assertEquals(listOf("n3ds", "fanart"), esdeColonStem.relativeDirSegments)
        assertEquals("Mario_ Kart 7", esdeColonStem.baseName)
        assertFalse(esdeColonStem.isCustom)

        val esdeCustom = ArtworkKeyMapper.map("custom_esde:covers:snes:Chrono Trigger (USA)")
        assertEquals(listOf("snes", "custom"), esdeCustom.relativeDirSegments)
        assertEquals("custom_covers_Chrono Trigger (USA)", esdeCustom.baseName)
        assertTrue(esdeCustom.isCustom)

        // Legacy compatibility mappings
        val box = ArtworkKeyMapper.map("box:snes_1234abcd")
        assertEquals(listOf("misc", "covers"), box.relativeDirSegments)
        assertEquals("snes_1234abcd", box.baseName)
        assertFalse(box.isCustom)

        val hero = ArtworkKeyMapper.map("hero:psx_final/fantasy:7")
        assertEquals(listOf("misc", "fanart"), hero.relativeDirSegments)
        assertEquals("psx_final_fantasy_7", hero.baseName)
        assertFalse(hero.isCustom)

        val logo = ArtworkKeyMapper.map("logo:gba_metroid")
        assertEquals(listOf("misc", "marquees"), logo.relativeDirSegments)
        assertFalse(logo.isCustom)

        val snap = ArtworkKeyMapper.map("snap:n64_oot")
        assertEquals(listOf("misc", "screenshots"), snap.relativeDirSegments)
        assertFalse(snap.isCustom)

        val customBox = ArtworkKeyMapper.map("custom_box:snes_chrono")
        assertEquals(listOf("custom"), customBox.relativeDirSegments)
        assertEquals("custom_box_snes_chrono", customBox.baseName)
        assertTrue(customBox.isCustom)

        val customWall = ArtworkKeyMapper.map("custom_wallpaper:fallback")
        assertEquals(listOf("custom"), customWall.relativeDirSegments)
        assertEquals("custom_wallpaper_fallback", customWall.baseName)
        assertTrue(customWall.isCustom)
    }

    @Test
    fun detectsImageExtensionsFromMagicBytes() {
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val jpg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val webp = "RIFF\u0000\u0000\u0000\u0000WEBP".toByteArray(Charsets.US_ASCII)
        val gif = "GIF89a".toByteArray(Charsets.US_ASCII)
        val unknown = byteArrayOf(1, 2, 3, 4)

        assertEquals("png", ArtworkKeyMapper.detectImageExtension(png))
        assertEquals("jpg", ArtworkKeyMapper.detectImageExtension(jpg))
        assertEquals("webp", ArtworkKeyMapper.detectImageExtension(webp))
        assertEquals("gif", ArtworkKeyMapper.detectImageExtension(gif))
        assertEquals("png", ArtworkKeyMapper.detectImageExtension(unknown))
    }

    @Test
    fun identifiesCustomAndLocalArtworkUrisAcrossLegacyDirectAndSaf() {
        // Legacy app-private hashed custom art
        assertTrue(ArtworkDiskCache.isCustomArtworkUri("file:///data/user/0/app/files/artwork_cache/custom_abcdef.img"))
        assertFalse(ArtworkDiskCache.isCustomArtworkUri("file:///data/user/0/app/files/artwork_cache/abcdef.img"))

        // ES-DE /ConsoleFrontEnd/downloaded_media/<system>/ layout
        assertTrue(
            ArtworkDiskCache.isCustomArtworkUri(
                "file:///storage/emulated/0/ConsoleFrontEnd/downloaded_media/snes/custom/custom_covers_Chrono%20Trigger.png"
            )
        )
        assertTrue(
            ArtworkDiskCache.isCustomArtworkUri(
                "file:///storage/emulated/0/ConsoleFrontEnd/downloaded_media/snes/custom/my_pick.jpg"
            )
        )
        assertFalse(
            ArtworkDiskCache.isCustomArtworkUri(
                "file:///storage/emulated/0/ConsoleFrontEnd/downloaded_media/snes/covers/Chrono%20Trigger.png"
            )
        )
        assertTrue(
            ArtworkDiskCache.isLocalArtworkUri(
                "file:///storage/emulated/0/ConsoleFrontEnd/downloaded_media/snes/covers/Chrono%20Trigger.png"
            )
        )

        // Custom SAF ES-DE downloaded_media folder
        assertTrue(
            ArtworkDiskCache.isCustomArtworkUri(
                "content://com.android.externalstorage.documents/tree/primary%3Adownloaded_media/document/primary%3Adownloaded_media%2Fsnes%2Fcustom%2Fcustom_covers_snes.png"
            )
        )
        assertTrue(
            ArtworkDiskCache.isLocalArtworkUri(
                "content://com.android.externalstorage.documents/tree/primary%3Adownloaded_media/document/primary%3Adownloaded_media%2Fsnes%2Fcovers%2Fsnes.png"
            )
        )
        assertFalse(
            ArtworkDiskCache.isCustomArtworkUri(
                "content://com.android.externalstorage.documents/tree/primary%3Adownloaded_media/document/primary%3Adownloaded_media%2Fsnes%2Fcovers%2Fsnes.png"
            )
        )

        // Remote HTTP URLs
        assertFalse(ArtworkDiskCache.isLocalArtworkUri("https://example.com/custom_abcdef.img"))
        assertFalse(ArtworkDiskCache.isCustomArtworkUri("https://example.com/custom_abcdef.img"))
        assertFalse(ArtworkDiskCache.isLocalArtworkUri(null))
    }
}
