package com.kvn92.arcds

import com.kvn92.arcds.core.cache.ArtworkDiskCache
import com.kvn92.arcds.core.cache.ArtworkKeyMapper
import com.kvn92.arcds.core.system.AppStorageLayout
import com.kvn92.arcds.core.system.EsdeNaming
import com.kvn92.arcds.core.system.StorageUriUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppStorageLayoutTest {

    @Test
    fun definesExpectedEsdeRootAndSubfolderConstants() {
        assertEquals("ArcDS", AppStorageLayout.ROOT_FOLDER_NAME)
        assertEquals("ConsoleFrontEnd", AppStorageLayout.LEGACY_ROOT_FOLDER_NAME)
        assertEquals("arcds_issues.log", AppStorageLayout.ISSUES_LOG_NAME)
        assertEquals("console_frontend_issues.log", AppStorageLayout.LEGACY_ISSUES_LOG_NAME)
        assertEquals(".nomedia", AppStorageLayout.NOMEDIA_FILE_NAME)
        assertEquals(
            listOf("ROMs", "downloaded_media", "music", "backups", "updates", "logs"),
            AppStorageLayout.allTopLevelSubdirs
        )
        assertEquals(
            listOf("covers", "fanart", "marquees", "screenshots", "3dboxes", "spines", "videos", "manuals", "custom"),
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
        assertTrue(AppStorageLayout.esdeClearableImageDirs.contains("spines"))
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
                "file:///storage/emulated/0/ArcDS/ROMs/snes/Super%20Mario%20World%20(USA)%20%5B!%5D.sfc",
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
        val tricky = File("/storage/emulated/0/ArcDS/ROMs/snes/Super Mario #1 [!] (USA) 100%?.sfc")
        val uriString = StorageUriUtils.fileToUriString(tricky)
        assertTrue(uriString.startsWith("file:///"))
        assertTrue(StorageUriUtils.isFileUri(uriString))
        assertFalse(StorageUriUtils.isContentUri(uriString))
        val parsed = StorageUriUtils.fileFromUriString(uriString)
        assertEquals(tricky.path, parsed?.path)
    }

    @Test
    fun normalizeLegacyPathAndLegacyUriFallbackMapConsoleFrontEndToArcDs() {
        assertEquals(
            "/storage/emulated/0/ArcDS/ROMs/snes",
            AppStorageLayout.normalizeLegacyPath("/storage/emulated/0/ConsoleFrontEnd/ROMs/snes")
        )
        assertEquals(
            "/storage/emulated/0/ArcDS/logs/arcds_issues.log",
            AppStorageLayout.normalizeLegacyPath("/storage/emulated/0/ConsoleFrontEnd/logs/console_frontend_issues.log")
        )
        assertEquals(
            "/storage/emulated/0/ArcDS",
            AppStorageLayout.normalizeLegacyPath("/storage/emulated/0/ConsoleFrontEnd")
        )

        val tempParent = java.nio.file.Files.createTempDirectory("arcds_uri_fallback").toFile()
        try {
            val migratedFile = File(tempParent, "ArcDS/ROMs/snes/Chrono.sfc").apply {
                parentFile?.mkdirs()
                writeText("rom")
            }
            val legacyUri = "file://${File(tempParent, "ConsoleFrontEnd/ROMs/snes/Chrono.sfc").path}"
            val resolved = StorageUriUtils.fileFromUriString(legacyUri)
            assertEquals(migratedFile.path, resolved?.path)
        } finally {
            tempParent.deleteRecursively()
        }
    }

    @Test
    fun migrateLegacyRootDirRenamesWhenAbsentAndNonDestructivelyMergesWhenBothExist() {
        val sandbox = java.nio.file.Files.createTempDirectory("arcds_storage_mig").toFile()
        try {
            // Case 1: Clean atomic rename when /ArcDS does not exist yet
            val legacyClean = File(sandbox, "case1/ConsoleFrontEnd")
            val targetClean = File(sandbox, "case1/ArcDS")
            File(legacyClean, "ROMs/snes").mkdirs()
            File(legacyClean, "ROMs/snes/SuperMario.sfc").writeText("snes-rom")
            File(legacyClean, "logs").mkdirs()
            File(legacyClean, "logs/console_frontend_issues.log").writeText("old-log")

            val report1 = AppStorageLayout.migrateLegacyRootDir(legacyClean, targetClean)
            assertTrue(report1.renamedWholeFolder)
            assertTrue(report1.migratedIssuesLog)
            assertFalse(legacyClean.exists())
            assertTrue(File(targetClean, "ROMs/snes/SuperMario.sfc").exists())
            assertTrue(File(targetClean, "logs/arcds_issues.log").exists())
            assertFalse(File(targetClean, "logs/console_frontend_issues.log").exists())

            // Case 2: Merge missing subfolders/files into existing /ArcDS without overwriting conflicts
            val legacyMerge = File(sandbox, "case2/ConsoleFrontEnd")
            val targetMerge = File(sandbox, "case2/ArcDS")
            File(legacyMerge, "ROMs/gba").mkdirs()
            File(legacyMerge, "ROMs/gba/Metroid.gba").writeText("gba-rom")
            File(legacyMerge, "ROMs/snes").mkdirs()
            File(legacyMerge, "ROMs/snes/Conflict.sfc").writeText("legacy-copy")
            File(legacyMerge, "logs").mkdirs()
            File(legacyMerge, "logs/console_frontend_issues.log").writeText("legacy-issues")

            File(targetMerge, "ROMs/snes").mkdirs()
            File(targetMerge, "ROMs/snes/Conflict.sfc").writeText("new-arcds-copy")

            val report2 = AppStorageLayout.migrateLegacyRootDir(legacyMerge, targetMerge)
            assertFalse(report2.renamedWholeFolder)
            assertTrue(report2.mergedFilesOrDirs >= 2)
            assertEquals(1, report2.skippedExistingConflicts)
            assertTrue(report2.migratedIssuesLog)
            assertEquals("gba-rom", File(targetMerge, "ROMs/gba/Metroid.gba").readText())
            assertEquals("new-arcds-copy", File(targetMerge, "ROMs/snes/Conflict.sfc").readText())
            assertEquals("legacy-issues", File(targetMerge, "logs/arcds_issues.log").readText())
        } finally {
            sandbox.deleteRecursively()
        }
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

        // ES-DE /ArcDS/downloaded_media/<system>/ layout
        assertTrue(
            ArtworkDiskCache.isCustomArtworkUri(
                "file:///storage/emulated/0/ArcDS/downloaded_media/snes/custom/custom_covers_Chrono%20Trigger.png"
            )
        )
        assertTrue(
            ArtworkDiskCache.isCustomArtworkUri(
                "file:///storage/emulated/0/ArcDS/downloaded_media/snes/custom/my_pick.jpg"
            )
        )
        assertFalse(
            ArtworkDiskCache.isCustomArtworkUri(
                "file:///storage/emulated/0/ArcDS/downloaded_media/snes/covers/Chrono%20Trigger.png"
            )
        )
        assertTrue(
            ArtworkDiskCache.isLocalArtworkUri(
                "file:///storage/emulated/0/ArcDS/downloaded_media/snes/covers/Chrono%20Trigger.png"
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
