package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.system.EmulatorLaunchMeta
import com.kvn92.androidfrontend.core.system.EmulatorOptimizationMode
import com.kvn92.androidfrontend.core.system.EmulatorPresetCatalog
import com.kvn92.androidfrontend.core.system.ObtainiumPackParser
import com.kvn92.androidfrontend.core.system.RomHashEngine
import com.kvn92.androidfrontend.data.local.dao.EmulatorProfileDao
import com.kvn92.androidfrontend.data.local.entity.EmulatorProfileEntity
import com.kvn92.androidfrontend.data.model.CompanionDeskResolver
import com.kvn92.androidfrontend.data.model.CompanionDimPolicy
import com.kvn92.androidfrontend.data.model.CompanionGameDimMode
import com.kvn92.androidfrontend.data.model.CompanionTrophyFilter
import com.kvn92.androidfrontend.data.model.RaAchievementItem
import com.kvn92.androidfrontend.data.model.RaAchievementType
import com.kvn92.androidfrontend.data.model.RaCatalogGame
import com.kvn92.androidfrontend.data.model.RaGameChecklist
import com.kvn92.androidfrontend.data.model.RaHashVerificationStatus
import com.kvn92.androidfrontend.data.model.RecentRaGame
import com.kvn92.androidfrontend.data.model.RetroAchievementsProfileFeed
import com.kvn92.androidfrontend.data.model.TrophyRoomTab
import com.kvn92.androidfrontend.data.remote.impl.RetroAchievementsJsonParser
import com.kvn92.androidfrontend.ui.components.NonRaLaunchGuardrail
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class AchievementHunterAndObtainiumTest {

    @Test
    fun obtainiumPackParserParsesAndInfersConsolesAndDeepLinks() {
        val json = """
            {
              "apps": [
                {
                  "id": "io.github.azahar_emu.azahar",
                  "name": "Azahar",
                  "url": "https://github.com/azahar-emu/azahar",
                  "categories": ["3DS"]
                },
                {
                  "id": "org.dolphinemu.dolphinemu",
                  "name": "Dolphin",
                  "url": "https://github.com/dolphin-emu/dolphin",
                  "categories": ["GameCube", "Wii"]
                },
                {
                  "id": "xyz.brandnew.ps2emu",
                  "name": "NovaPS2",
                  "url": "https://github.com/example/novaps2",
                  "categories": ["PS2"]
                },
                {
                  "id": "dev.imranr.obtainium",
                  "name": "Obtainium",
                  "url": "https://github.com/ImranR98/Obtainium"
                }
              ]
            }
        """.trimIndent()

        val entries = ObtainiumPackParser.parsePackJson(json)
        assertEquals(4, entries.size)
        assertEquals(listOf("3ds"), ObtainiumPackParser.inferConsoleIds(entries[0]))
        assertEquals(listOf("gc", "wii"), ObtainiumPackParser.inferConsoleIds(entries[1]))
        assertEquals(listOf("ps2"), ObtainiumPackParser.inferConsoleIds(entries[2]))
        assertTrue(ObtainiumPackParser.inferConsoleIds(entries[3]).isEmpty())

        // Obtainium installed -> obtainium://app/<encoded> deep link
        val obtainiumLink = ObtainiumPackParser.buildGetTargetUri(
            downloadUrl = entries[0].url,
            packageId = entries[0].packageId,
            displayName = entries[0].name,
            obtainiumAppJson = entries[0].rawAppJson,
            isObtainiumInstalled = true
        )
        assertNotNull(obtainiumLink)
        assertTrue(obtainiumLink!!.startsWith("obtainium://app/"))

        // Obtainium absent -> direct browser fallback URL
        val browserFallback = ObtainiumPackParser.buildGetTargetUri(
            downloadUrl = entries[0].url,
            packageId = entries[0].packageId,
            displayName = entries[0].name,
            obtainiumAppJson = entries[0].rawAppJson,
            isObtainiumInstalled = false
        )
        assertEquals("https://github.com/azahar-emu/azahar", browserFallback)
    }

    @Test
    fun retroArchCoresAreDeduplicatedAndMatchCompleteRaCoreReference() {
        // Every RetroArch core appears ONCE per console (no duplicate 64-bit/Standard/32-bit rows)
        val snesCores = EmulatorPresetCatalog.presetsForConsole("snes")
            .filter { EmulatorPresetCatalog.isRetroArchProfile(it) }
        val snesCoreStems = snesCores.mapNotNull { EmulatorLaunchMeta.fromJson(it.extraArgsJson).retroArchCore }
        assertEquals(snesCoreStems.size, snesCoreStems.distinct().size)
        assertTrue("bsnes" in snesCoreStems)
        assertTrue("snes9x" in snesCoreStems)

        // GBA: mGBA supports RA, gpSP does NOT support RA
        val gbaPresets = EmulatorPresetCatalog.presetsForConsole("gba")
        val mgba = gbaPresets.first { EmulatorLaunchMeta.fromJson(it.extraArgsJson).retroArchCore == "mgba" }
        val gpsp = gbaPresets.first { EmulatorLaunchMeta.fromJson(it.extraArgsJson).retroArchCore == "gpsp" }
        assertTrue(EmulatorPresetCatalog.metadataForProfile(mgba).supportsRetroAchievements)
        assertFalse(EmulatorPresetCatalog.metadataForProfile(gpsp).supportsRetroAchievements)

        // GameCube & Wii: Standalone Dolphin supports RA; RetroArch Dolphin core does NOT
        val gcDolphinStandalone = EmulatorPresetCatalog.presetsForConsole("gc").first { it.id == "gc_dolphin" }
        val gcDolphinCore = EmulatorPresetCatalog.presetsForConsole("gc").first { EmulatorPresetCatalog.isRetroArchProfile(it) }
        assertTrue(EmulatorPresetCatalog.metadataForProfile(gcDolphinStandalone).supportsRetroAchievements)
        assertFalse(EmulatorPresetCatalog.metadataForProfile(gcDolphinCore).supportsRetroAchievements)

        // PS2: ARMSX2 standalone supports RA; LRPS2 core does NOT
        val ps2Presets = EmulatorPresetCatalog.presetsForConsole("ps2")
        val armsx2 = ps2Presets.first { it.displayName.contains("ARMSX2", ignoreCase = true) }
        val lrps2 = ps2Presets.first {
            EmulatorLaunchMeta.fromJson(it.extraArgsJson).retroArchCore == "pcsx2" &&
                it.displayName.contains("LRPS2", ignoreCase = true)
        }
        assertTrue(EmulatorPresetCatalog.metadataForProfile(armsx2).supportsRetroAchievements)
        assertFalse(EmulatorPresetCatalog.metadataForProfile(lrps2).supportsRetroAchievements)

        // Non-RA systems skip RA support
        assertFalse(EmulatorPresetCatalog.consoleHasRetroAchievementsSupport("3ds"))
        assertFalse(EmulatorPresetCatalog.consoleHasRetroAchievementsSupport("switch"))
        assertFalse(EmulatorPresetCatalog.consoleHasRetroAchievementsSupport("wiiu"))
        assertTrue(EmulatorPresetCatalog.consoleHasRetroAchievementsSupport("snes"))
        assertTrue(EmulatorPresetCatalog.consoleHasRetroAchievementsSupport("ps2"))
    }

    @Test
    fun optimizeForRaAndPerformanceSparesCustomDeviceApps() = runBlocking {
        val fakeDao = InMemoryEmulatorProfileDao()
        val installed = setOf(
            EmulatorPresetCatalog.PKG_RA64,
            "org.mupen64plusae.v3.fzurita",
            "com.custom.myemu"
        )

        EmulatorPresetCatalog.syncProfilesToDatabase(
            installedPackages = installed,
            emulatorProfileDao = fakeDao,
            optimizationMode = EmulatorOptimizationMode.PERFORMANCE
        )

        // User picks a custom device app on SNES
        fakeDao.upsert(
            EmulatorProfileEntity(
                id = "custom_snes_myemu",
                consoleId = "snes",
                displayName = "My Custom SNES App",
                packageName = "com.custom.myemu",
                activityName = null,
                launchAction = "android.intent.action.VIEW",
                extraArgsJson = EmulatorLaunchMeta(EmulatorLaunchMeta.STRATEGY_GENERIC_VIEW).toJson(),
                isDefault = false,
                isCustom = true
            )
        )
        fakeDao.setDefaultForConsole("snes", "custom_snes_myemu")

        // Optimize for RA: N64 switches from M64Plus FZ (perf) to Mupen64Plus-Next (RA),
        // while SNES keeps user's custom device app untouched!
        val updatedCount = EmulatorPresetCatalog.optimizeConsolesForMode(
            mode = EmulatorOptimizationMode.RETRO_ACHIEVEMENTS,
            installedPackages = installed,
            emulatorProfileDao = fakeDao
        )
        assertTrue(updatedCount >= 1)

        val snesDefault = fakeDao.getAllOnce().first { it.consoleId == "snes" && it.isDefault }
        assertEquals("custom_snes_myemu", snesDefault.id)
        assertTrue(snesDefault.isCustom)

        val n64Default = fakeDao.getAllOnce().first { it.consoleId == "n64" && it.isDefault }
        assertTrue(EmulatorPresetCatalog.isRetroArchProfile(n64Default.toProfile()))
        assertEquals(
            "mupen64plus_next_gles3",
            EmulatorLaunchMeta.fromJson(n64Default.extraArgsJson).retroArchCore
        )
    }

    @Test
    fun romHashEngineInspectsZipArchivesAndEvaluatesRaVerification() {
        val rawSnesPayload = ByteArray(2048) { (it % 251).toByte() }
        val directHash = RomHashEngine.computeStreamHash(
            consoleId = "snes",
            fileName = "Chrono Trigger (USA).sfc",
            input = ByteArrayInputStream(rawSnesPayload),
            knownSizeBytes = rawSnesPayload.size.toLong()
        )
        assertNotNull(directHash)

        // Wrap same SNES payload inside a ZIP alongside a readme.txt — hash MUST match!
        val zipBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("readme.txt"))
                zos.write("ignore me".toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("Chrono Trigger (USA).sfc"))
                zos.write(rawSnesPayload)
                zos.closeEntry()
            }
            baos.toByteArray()
        }
        val zipHash = RomHashEngine.computeStreamHash(
            consoleId = "snes",
            fileName = "Chrono Trigger (USA).zip",
            input = ByteArrayInputStream(zipBytes),
            knownSizeBytes = zipBytes.size.toLong()
        )
        assertEquals(directHash, zipHash)

        val catalog = listOf(
            RaCatalogGame(
                gameId = "319",
                title = "Chrono Trigger",
                consoleId = 3,
                numAchievements = 64,
                points = 500,
                hashes = listOf(directHash!!)
            )
        )

        val verified = RetroAchievementsJsonParser.evaluateRomVerification(
            gameId = "g1",
            consoleId = "snes",
            gameTitle = "Chrono Trigger (USA)",
            computedHash = zipHash,
            catalog = catalog
        )
        assertEquals(RaHashVerificationStatus.VERIFIED, verified.status)
        assertEquals("https://retroachievements.org/game/319/hashes", verified.supportedFilesUrl)

        val mismatch = RetroAchievementsJsonParser.evaluateRomVerification(
            gameId = "g2",
            consoleId = "snes",
            gameTitle = "Chrono Trigger (Bad Dump)",
            computedHash = "00000000000000000000000000000000",
            catalog = catalog
        )
        assertEquals(RaHashVerificationStatus.MISMATCH, mismatch.status)
        assertEquals("https://retroachievements.org/game/319/hashes", mismatch.supportedFilesUrl)
    }

    @Test
    fun nonRaLaunchGuardrailRespectsModeConsoleVerificationAndPerGameSkip() {
        // Warns in RA mode on RA-supported console with non-RA emulator
        assertTrue(
            NonRaLaunchGuardrail.shouldWarnBeforeLaunch(
                optimizationMode = EmulatorOptimizationMode.RETRO_ACHIEVEMENTS,
                consoleId = "gba",
                gameId = "gba_metroid",
                effectiveProfileSupportsRa = false,
                verificationStatus = RaHashVerificationStatus.VERIFIED,
                skippedGameIds = emptySet()
            )
        )

        // Skips in Performance mode
        assertFalse(
            NonRaLaunchGuardrail.shouldWarnBeforeLaunch(
                optimizationMode = EmulatorOptimizationMode.PERFORMANCE,
                consoleId = "gba",
                gameId = "gba_metroid",
                effectiveProfileSupportsRa = false,
                verificationStatus = RaHashVerificationStatus.VERIFIED,
                skippedGameIds = emptySet()
            )
        )

        // Skips consoles without RA support yet (3DS, Switch, Wii U)
        assertFalse(
            NonRaLaunchGuardrail.shouldWarnBeforeLaunch(
                optimizationMode = EmulatorOptimizationMode.RETRO_ACHIEVEMENTS,
                consoleId = "3ds",
                gameId = "3ds_zelda",
                effectiveProfileSupportsRa = false,
                verificationStatus = null,
                skippedGameIds = emptySet()
            )
        )

        // Skips games with NO_SET
        assertFalse(
            NonRaLaunchGuardrail.shouldWarnBeforeLaunch(
                optimizationMode = EmulatorOptimizationMode.RETRO_ACHIEVEMENTS,
                consoleId = "gba",
                gameId = "gba_homebrew",
                effectiveProfileSupportsRa = false,
                verificationStatus = RaHashVerificationStatus.NO_SET,
                skippedGameIds = emptySet()
            )
        )

        // Skips when user remembered "Don't warn again" for this game
        assertFalse(
            NonRaLaunchGuardrail.shouldWarnBeforeLaunch(
                optimizationMode = EmulatorOptimizationMode.RETRO_ACHIEVEMENTS,
                consoleId = "gba",
                gameId = "gba_metroid",
                effectiveProfileSupportsRa = false,
                verificationStatus = RaHashVerificationStatus.VERIFIED,
                skippedGameIds = setOf("gba_metroid")
            )
        )
    }

    @Test
    fun hardcoreFirstTrophyRoomNextUpAndUnlockDiffBehaveAccurately() {
        val feed = RetroAchievementsProfileFeed(
            username = "Hunter",
            totalPoints = 9000,
            softcorePoints = 200,
            rank = 123,
            motto = "Master everything",
            recentGames = listOf(
                RecentRaGame("1", "Almost Done", "SNES", unlockedCount = 9, totalCount = 10, hardcoreUnlockedCount = 9),
                RecentRaGame("2", "Halfway", "GBA", unlockedCount = 5, totalCount = 10, hardcoreUnlockedCount = 5),
                RecentRaGame("3", "Mastered Gem", "NES", unlockedCount = 10, totalCount = 10, hardcoreUnlockedCount = 10, highestAwardKind = "mastered"),
                RecentRaGame("4", "Zero Progress", "PS1", unlockedCount = 0, totalCount = 20, hardcoreUnlockedCount = 0)
            ),
            recentAchievements = emptyList()
        )

        val closest = CompanionDeskResolver.filterTrophyRoomGames(feed, TrophyRoomTab.CLOSEST_TO_MASTERY)
        assertEquals(listOf("1", "2"), closest.map { it.gameId })

        val mastered = CompanionDeskResolver.filterTrophyRoomGames(feed, TrophyRoomTab.MASTERED)
        assertEquals(listOf("3"), mastered.map { it.gameId })

        // Next Up hides Hardcore unlocks, retains Softcore-only unlocks, and prioritizes Pinned -> Missable -> Progression -> Win -> Standard
        val items = listOf(
            RaAchievementItem("hc", "Done HC", "", 10, isUnlocked = true, isHardcore = true, dateEarned = "2026", badgeName = "1"),
            RaAchievementItem("std", "Standard Locked", "", 5, isUnlocked = false, isHardcore = false, dateEarned = null, badgeName = "2"),
            RaAchievementItem("soft", "Softcore Only", "", 10, isUnlocked = true, isHardcore = false, dateEarned = "2026", badgeName = "3"),
            RaAchievementItem("prog", "Beat Boss", "", 15, isUnlocked = false, isHardcore = false, dateEarned = null, badgeName = "4", type = RaAchievementType.PROGRESSION),
            RaAchievementItem("miss", "Secret Chest", "", 25, isUnlocked = false, isHardcore = false, dateEarned = null, badgeName = "5", type = RaAchievementType.MISSABLE),
            RaAchievementItem("pin", "Pinned Target", "", 5, isUnlocked = false, isHardcore = false, dateEarned = null, badgeName = "6")
        )
        val nextUp = CompanionDeskResolver.filterAchievements(
            items = items,
            filter = CompanionTrophyFilter.NEXT_UP,
            pinnedIds = setOf("pin")
        )
        assertFalse(nextUp.any { it.id == "hc" })
        assertTrue(nextUp.any { it.id == "soft" })
        assertEquals(listOf("pin", "miss", "prog", "std", "soft"), nextUp.map { it.id })

        // Unlock diff detects newly unlocked or Hardcore-upgraded achievements
        val before = RaGameChecklist("319", "Chrono Trigger", "SNES", 1, 2, 10, 35, listOf(items[0], items[4]))
        val after = RaGameChecklist(
            "319",
            "Chrono Trigger",
            "SNES",
            2,
            2,
            35,
            35,
            listOf(items[0], items[4].copy(isUnlocked = true, isHardcore = true))
        )
        val newlyUnlocked = CompanionDeskResolver.detectNewlyUnlockedAchievements(before, after)
        assertEquals(listOf("miss"), newlyUnlocked.map { it.id })
    }

    @Test
    fun companionViewActivatesOnlyOnSingleScreenConsolesInCompanionViewMode() {
        // Active single-screen game (SNES) + COMPANION_VIEW -> active & NOT sleeping
        assertTrue(
            CompanionDimPolicy.shouldShowCompanionView(
                hasActiveSession = true,
                isAndroidAppSession = false,
                consoleId = "snes",
                dimMode = CompanionGameDimMode.COMPANION_VIEW
            )
        )
        assertFalse(
            CompanionDimPolicy.shouldSleepCompanion(
                hasActiveSession = true,
                isAndroidAppSession = false,
                consoleId = "snes",
                dimMode = CompanionGameDimMode.COMPANION_VIEW,
                awakeOverrideForSession = false
            )
        )

        // Dual-screen consoles (NDS / 3DS / Wii U) bypass Active-Game Companion View
        assertFalse(
            CompanionDimPolicy.shouldShowCompanionView(
                hasActiveSession = true,
                isAndroidAppSession = false,
                consoleId = "nds",
                dimMode = CompanionGameDimMode.COMPANION_VIEW
            )
        )
        assertFalse(
            CompanionDimPolicy.shouldShowCompanionView(
                hasActiveSession = true,
                isAndroidAppSession = false,
                consoleId = "3ds",
                dimMode = CompanionGameDimMode.COMPANION_VIEW
            )
        )

        // BLACKOUT mode does not activate Companion View
        assertFalse(
            CompanionDimPolicy.shouldShowCompanionView(
                hasActiveSession = true,
                isAndroidAppSession = false,
                consoleId = "snes",
                dimMode = CompanionGameDimMode.BLACKOUT
            )
        )
    }

    private fun EmulatorProfileEntity.toProfile() = com.kvn92.androidfrontend.data.model.EmulatorProfile(
        id = id,
        consoleId = consoleId,
        displayName = displayName,
        packageName = packageName,
        activityName = activityName,
        launchAction = launchAction,
        extraArgsJson = extraArgsJson,
        isDefault = isDefault,
        isCustom = isCustom
    )

    private class InMemoryEmulatorProfileDao : EmulatorProfileDao {
        private val items = LinkedHashMap<String, EmulatorProfileEntity>()
        private val flow = MutableStateFlow<List<EmulatorProfileEntity>>(emptyList())

        private fun emit() {
            flow.value = items.values.toList()
        }

        override fun observeAll(): Flow<List<EmulatorProfileEntity>> = flow

        override suspend fun getAllOnce(): List<EmulatorProfileEntity> = items.values.toList()

        override suspend fun getCustomProfilesOnce(): List<EmulatorProfileEntity> =
            items.values.filter { it.isCustom }

        override suspend fun getByConsole(consoleId: String): List<EmulatorProfileEntity> =
            items.values.filter { it.consoleId == consoleId }

        override suspend fun setDefaultForConsole(consoleId: String, profileId: String) {
            items.values.filter { it.consoleId == consoleId }.forEach {
                items[it.id] = it.copy(isDefault = it.id == profileId)
            }
            emit()
        }

        override suspend fun setPreferredLaunchScreen(profileId: String, preferredScreen: String?) {
            items[profileId]?.let { existing ->
                items[profileId] = existing.copy(preferredLaunchScreen = preferredScreen)
                emit()
            }
        }

        override suspend fun upsertAll(profiles: List<EmulatorProfileEntity>) {
            profiles.forEach { items[it.id] = it }
            emit()
        }

        override suspend fun upsert(profile: EmulatorProfileEntity) {
            items[profile.id] = profile
            emit()
        }

        override suspend fun deleteById(profileId: String) {
            items.remove(profileId)
            emit()
        }
    }
}
