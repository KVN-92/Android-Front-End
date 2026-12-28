package com.kvn92.androidfrontend.core.system

import com.kvn92.androidfrontend.core.json.SimpleJson
import com.kvn92.androidfrontend.core.json.str
import com.kvn92.androidfrontend.data.local.dao.EmulatorProfileDao
import com.kvn92.androidfrontend.data.local.entity.EmulatorProfileEntity
import com.kvn92.androidfrontend.data.model.EmulatorProfile
import com.kvn92.androidfrontend.data.model.PreferredAppScreen

data class KnownPackageLaunchOverride(
    val strategy: String,
    val emulationActivity: String,
    val supportsRetroAchievements: Boolean = false,
    val isRaBestForConsole: Boolean = false,
    val raNote: String? = null,
    val raRank: Int = 1,
    val performanceRank: Int = 1,
    val downloadUrl: String? = null
)

data class EmulatorLaunchMeta(
    val strategy: String,
    val retroArchCore: String? = null,
    val customUriExtraKey: String? = null
) {
    fun toJson(): String = SimpleJson.stringify(
        linkedMapOf<String, Any?>(
            "strategy" to strategy,
            "retroArchCore" to retroArchCore?.takeIf { it.isNotBlank() },
            "customUriExtraKey" to customUriExtraKey?.takeIf { it.isNotBlank() }
        ),
        pretty = false
    )

    companion object {
        const val STRATEGY_RETROARCH = "RETROARCH"
        const val STRATEGY_DOLPHIN = "DOLPHIN"
        const val STRATEGY_DUCKSTATION = "DUCKSTATION"
        const val STRATEGY_AETHERSX2 = "AETHERSX2"
        const val STRATEGY_PPSSPP = "PPSSPP"
        const val STRATEGY_MELONDS = "MELONDS"
        const val STRATEGY_DRASTIC = "DRASTIC"
        const val STRATEGY_AZAHAR_CITRA = "AZAHAR_CITRA"
        const val STRATEGY_M64PLUS = "M64PLUS"
        const val STRATEGY_YABA_SANSHIRO = "YABA_SANSHIRO"
        const val STRATEGY_CEMU = "CEMU"
        const val STRATEGY_SWITCH = "SWITCH"
        const val STRATEGY_VITA3K = "VITA3K"
        const val STRATEGY_PC_SHORTCUT = "PC_SHORTCUT"
        const val STRATEGY_SCUMMVM = "SCUMMVM"
        const val STRATEGY_DOSBOX = "DOSBOX"
        const val STRATEGY_PIZZABOY = "PIZZABOY"
        const val STRATEGY_CUSTOM = "CUSTOM"
        const val STRATEGY_GENERIC_VIEW = "GENERIC_VIEW"

        @Suppress("UNCHECKED_CAST")
        fun fromJson(raw: String): EmulatorLaunchMeta = runCatching {
            val obj = SimpleJson.parse(raw) as? Map<String, Any?>
                ?: return@runCatching EmulatorLaunchMeta(STRATEGY_GENERIC_VIEW)
            EmulatorLaunchMeta(
                strategy = obj.str("strategy")?.takeIf { it.isNotBlank() } ?: STRATEGY_GENERIC_VIEW,
                retroArchCore = obj.str("retroArchCore")?.takeIf { it.isNotBlank() },
                customUriExtraKey = obj.str("customUriExtraKey")?.takeIf { it.isNotBlank() }
            )
        }.getOrDefault(EmulatorLaunchMeta(STRATEGY_GENERIC_VIEW))
    }
}

/**
 * Curated Android emulator & deduplicated RetroArch core catalog aligned with:
 * 1) https://github.com/RJNY/Obtainium-Emulation-Pack (standalone Android emulators + GitHub URLs)
 * 2) Complete RetroArch & RetroAchievements Core Reference (best cores, RA flags, and RA gotcha notes)
 */
object EmulatorPresetCatalog {

    const val PKG_RA64 = "com.retroarch.aarch64"
    const val PKG_RA = "com.retroarch"
    const val PKG_RA32 = "com.retroarch.ra32"
    const val RA_ACTIVITY = "com.retroarch.browser.retroactivity.RetroActivityFuture"

    val RETROARCH_PACKAGES: List<String> = listOf(PKG_RA64, PKG_RA, PKG_RA32)

    private val CONSOLES_WITHOUT_RA: Set<String> = setOf(
        "3ds", "switch", "switch2", "wiiu", "psvita", "ps3", "windows", "scummvm", "pico8", "xbox", "xbox360"
    )

    private data class CuratedPresetEntry(
        val profile: EmulatorProfile,
        val metadata: EmulatorCatalogMetadata
    )

    private fun raCore(
        consoleId: String,
        coreFileStem: String,
        coreLabel: String,
        supportsRa: Boolean = true,
        isRaBest: Boolean = false,
        raNote: String? = null,
        raRank: Int = 20,
        perfRank: Int = 20
    ): CuratedPresetEntry {
        val cleanStem = coreFileStem.trim()
        return CuratedPresetEntry(
            profile = EmulatorProfile(
                id = "${consoleId}_ra_core_${cleanStem.lowercase().replace('-', '_')}",
                consoleId = consoleId,
                displayName = coreLabel,
                packageName = PKG_RA64,
                activityName = RA_ACTIVITY,
                launchAction = "android.intent.action.MAIN",
                extraArgsJson = EmulatorLaunchMeta(EmulatorLaunchMeta.STRATEGY_RETROARCH, cleanStem).toJson()
            ),
            metadata = EmulatorCatalogMetadata(
                supportsRetroAchievements = supportsRa,
                isRaBestForConsole = isRaBest,
                raNote = raNote,
                raRank = raRank,
                performanceRank = perfRank,
                downloadUrl = ObtainiumPackParser.RETROARCH_DOWNLOAD_URL
            )
        )
    }

    private fun standalone(
        id: String,
        consoleId: String,
        displayName: String,
        packageName: String,
        activityName: String? = null,
        strategy: String = EmulatorLaunchMeta.STRATEGY_GENERIC_VIEW,
        supportsRa: Boolean = false,
        isRaBest: Boolean = false,
        raNote: String? = null,
        raRank: Int = 30,
        perfRank: Int = 10,
        downloadUrl: String? = null
    ): CuratedPresetEntry = CuratedPresetEntry(
        profile = EmulatorProfile(
            id = id,
            consoleId = consoleId,
            displayName = displayName,
            packageName = packageName,
            activityName = activityName,
            launchAction = "android.intent.action.VIEW",
            extraArgsJson = EmulatorLaunchMeta(strategy).toJson()
        ),
        metadata = EmulatorCatalogMetadata(
            supportsRetroAchievements = supportsRa,
            isRaBestForConsole = isRaBest,
            raNote = raNote,
            raRank = raRank,
            performanceRank = perfRank,
            downloadUrl = downloadUrl
        )
    )

    private val curatedEntries: List<CuratedPresetEntry> = buildList {
        // ────────────────────── Nintendo Consoles & Handhelds ──────────────────────

        // NES / Famicom
        add(standalone("nes_emu", "nes", "NES.emu", "com.explusalpha.NesEmu", supportsRa = false, raRank = 60, perfRank = 18, downloadUrl = "https://github.com/Rakashazi/emu-ex-plus-alpha"))
        add(raCore("nes", "mesen", "Mesen", supportsRa = true, isRaBest = true, raNote = "Top NES pick for accuracy & RA; headered ROMs required.", raRank = 1, perfRank = 10))
        add(raCore("nes", "fceumm", "FCEUmm", supportsRa = true, isRaBest = true, raNote = "Lighter NES core with full RA support; headered ROMs required.", raRank = 2, perfRank = 5))
        add(raCore("nes", "nestopia", "Nestopia UE", supportsRa = true, raNote = "Compatible fallback core; headered ROMs required for RA.", raRank = 5, perfRank = 8))

        // Famicom Disk System
        add(raCore("fds", "mesen", "Mesen", supportsRa = true, isRaBest = true, raNote = "FDS is tracked separately on RA; headered ROMs required.", raRank = 1, perfRank = 10))
        add(raCore("fds", "fceumm", "FCEUmm", supportsRa = true, isRaBest = true, raNote = "FDS is tracked separately on RA; headered ROMs required.", raRank = 2, perfRank = 5))

        // SNES / Super Famicom
        add(standalone("snes_snes9x_ex", "snes", "Snes9x EX+", "com.explusalpha.Snes9xPlus", supportsRa = false, raRank = 60, perfRank = 15, downloadUrl = "https://github.com/Rakashazi/emu-ex-plus-alpha"))
        add(raCore("snes", "bsnes", "bsnes", supportsRa = true, isRaBest = true, raNote = "Best overall SNES accuracy with full RA support.", raRank = 1, perfRank = 12))
        add(raCore("snes", "snes9x", "Snes9x", supportsRa = true, isRaBest = true, raNote = "Lighter SNES core widely tested for RetroAchievements sets.", raRank = 2, perfRank = 4))

        // Nintendo 64
        add(standalone("n64_mupen64_fz", "n64", "M64Plus FZ", "org.mupen64plusae.v3.fzurita", strategy = EmulatorLaunchMeta.STRATEGY_M64PLUS, supportsRa = false, raNote = "Fast standalone N64; use Mupen64Plus-Next core for RA.", raRank = 50, perfRank = 1, downloadUrl = "https://github.com/mupen64plus-ae/mupen64plus-ae"))
        add(standalone("n64_mupen64_fz_pro", "n64", "M64Plus FZ Pro", "org.mupen64plusae.v3.fzurita.pro", strategy = EmulatorLaunchMeta.STRATEGY_M64PLUS, supportsRa = false, raNote = "Fast standalone N64; use Mupen64Plus-Next core for RA.", raRank = 51, perfRank = 2))
        add(raCore("n64", "mupen64plus_next_gles3", "Mupen64Plus-Next", supportsRa = true, isRaBest = true, raNote = "Standard N64 core for RetroAchievements.", raRank = 1, perfRank = 10))
        add(raCore("n64", "parallel_n64", "ParaLLEl N64", supportsRa = true, raNote = "Also supports RA; Mupen64Plus-Next is the standard.", raRank = 3, perfRank = 14))

        // GameCube
        add(standalone("gc_dolphin", "gc", "Dolphin", "org.dolphinemu.dolphinemu", activityName = "org.dolphinemu.dolphinemu.ui.main.MainActivity", strategy = EmulatorLaunchMeta.STRATEGY_DOLPHIN, supportsRa = true, isRaBest = true, raNote = "Best for GameCube & RA; disable Dual Core in Dolphin settings.", raRank = 1, perfRank = 1, downloadUrl = "https://github.com/dolphin-emu/dolphin"))
        add(standalone("gc_dolphin_mmjr2", "gc", "Dolphin MMJR2", "org.mmjr.dolphinemu", activityName = "org.dolphinemu.dolphinemu.ui.main.MainActivity", strategy = EmulatorLaunchMeta.STRATEGY_DOLPHIN, supportsRa = false, raNote = "Performance fork; use official Dolphin for RA.", raRank = 45, perfRank = 4))
        add(raCore("gc", "dolphin", "Dolphin (Core)", supportsRa = false, raNote = "RetroArch Dolphin core does not support RA; use standalone Dolphin.", raRank = 60, perfRank = 20))

        // Wii / WiiWare
        add(standalone("wii_dolphin", "wii", "Dolphin", "org.dolphinemu.dolphinemu", activityName = "org.dolphinemu.dolphinemu.ui.main.MainActivity", strategy = EmulatorLaunchMeta.STRATEGY_DOLPHIN, supportsRa = true, isRaBest = true, raNote = "Requires standalone Dolphin v2603a / 2603-81 or newer for Wii RA.", raRank = 1, perfRank = 1, downloadUrl = "https://github.com/dolphin-emu/dolphin"))
        add(standalone("wii_dolphin_mmjr2", "wii", "Dolphin MMJR2", "org.mmjr.dolphinemu", activityName = "org.dolphinemu.dolphinemu.ui.main.MainActivity", strategy = EmulatorLaunchMeta.STRATEGY_DOLPHIN, supportsRa = false, raNote = "Performance fork; use official Dolphin for Wii RA.", raRank = 45, perfRank = 4))
        add(raCore("wii", "dolphin", "Dolphin (Core)", supportsRa = false, raNote = "RetroArch Dolphin core does not support RA; use standalone Dolphin.", raRank = 60, perfRank = 20))

        // Wii U (Obtainium Pack)
        add(standalone("wiiu_cemu", "wiiu", "Cemu", "info.cemu.cemu", activityName = "info.cemu.cemu.emulation.EmulationActivity", strategy = EmulatorLaunchMeta.STRATEGY_CEMU, supportsRa = false, raRank = 1, perfRank = 1, downloadUrl = "https://github.com/SSimco/Cemu"))

        // Nintendo Switch (Obtainium Pack)
        add(standalone("switch_eden_duo", "switch", "Eden Duo", "dev.igawa6.edenduo", activityName = "org.yuzu.yuzu_emu.activities.EmulationActivity", strategy = EmulatorLaunchMeta.STRATEGY_SWITCH, supportsRa = false, raRank = 1, perfRank = 1, downloadUrl = "https://github.com/igawa6/eden-duo"))
        add(standalone("switch_eden", "switch", "Eden", "dev.eden.eden_emulator", strategy = EmulatorLaunchMeta.STRATEGY_SWITCH, supportsRa = false, raRank = 2, perfRank = 2, downloadUrl = "https://github.com/eden-emulator/Releases"))
        add(standalone("switch_citron", "switch", "Citron", "org.citron.citron_emu", strategy = EmulatorLaunchMeta.STRATEGY_SWITCH, supportsRa = false, raRank = 3, perfRank = 3, downloadUrl = "https://git.citron-emu.org/Citron/Citron"))
        add(standalone("switch_kenjinx", "switch", "Kenji-NX", "org.kenjinx.android", strategy = EmulatorLaunchMeta.STRATEGY_SWITCH, supportsRa = false, raRank = 4, perfRank = 4, downloadUrl = "https://github.com/Kenji-NX/Android-Releases"))
        add(standalone("switch_sudachi", "switch", "Sudachi", "org.sudachi.sudachi_emu", strategy = EmulatorLaunchMeta.STRATEGY_SWITCH, supportsRa = false, raRank = 5, perfRank = 5))

        // Game Boy & Game Boy Color
        add(standalone("gb_pizzaboy_c", "gb", "Pizza Boy C Pro", "it.dbtecno.pizzaboy", strategy = EmulatorLaunchMeta.STRATEGY_PIZZABOY, supportsRa = false, raRank = 40, perfRank = 6))
        add(standalone("gb_gbc_emu", "gb", "GBC.emu", "com.explusalpha.GbcEmu", supportsRa = false, raRank = 45, perfRank = 10, downloadUrl = "https://github.com/Rakashazi/emu-ex-plus-alpha"))
        add(raCore("gb", "gambatte", "Gambatte", supportsRa = true, isRaBest = true, raNote = "Most recommended by RetroAchievements for GB/GBC.", raRank = 1, perfRank = 4))
        add(raCore("gb", "sameboy", "SameBoy", supportsRa = true, isRaBest = true, raNote = "Top accuracy GB/GBC core with RA support.", raRank = 2, perfRank = 10))
        add(raCore("gb", "mgba", "mGBA", supportsRa = true, raNote = "Also supports GB/GBC RetroAchievements.", raRank = 3, perfRank = 8))

        add(standalone("gbc_pizzaboy_c", "gbc", "Pizza Boy C Pro", "it.dbtecno.pizzaboy", strategy = EmulatorLaunchMeta.STRATEGY_PIZZABOY, supportsRa = false, raRank = 40, perfRank = 6))
        add(standalone("gbc_gbc_emu", "gbc", "GBC.emu", "com.explusalpha.GbcEmu", supportsRa = false, raRank = 45, perfRank = 10, downloadUrl = "https://github.com/Rakashazi/emu-ex-plus-alpha"))
        add(raCore("gbc", "gambatte", "Gambatte", supportsRa = true, isRaBest = true, raNote = "Most recommended by RetroAchievements for GB/GBC.", raRank = 1, perfRank = 4))
        add(raCore("gbc", "sameboy", "SameBoy", supportsRa = true, isRaBest = true, raNote = "Top accuracy GB/GBC core with RA support.", raRank = 2, perfRank = 10))
        add(raCore("gbc", "mgba", "mGBA", supportsRa = true, raNote = "Also supports GB/GBC RetroAchievements.", raRank = 3, perfRank = 8))

        // Game Boy Advance
        add(standalone("gba_pizzaboy_a", "gba", "Pizza Boy A Pro", "it.dbtecno.pizzaboygba", strategy = EmulatorLaunchMeta.STRATEGY_PIZZABOY, supportsRa = false, raRank = 45, perfRank = 4))
        add(standalone("gba_linkboy", "gba", "Linkboy", "com.pixelrespawn.linkboy", supportsRa = false, raRank = 46, perfRank = 5))
        add(standalone("gba_gba_emu", "gba", "GBA.emu", "com.explusalpha.GbaEmu", supportsRa = false, raRank = 48, perfRank = 8, downloadUrl = "https://github.com/Rakashazi/emu-ex-plus-alpha"))
        add(raCore("gba", "mgba", "mGBA", supportsRa = true, isRaBest = true, raNote = "Top GBA pick for both accuracy and RetroAchievements.", raRank = 1, perfRank = 6))
        add(raCore("gba", "gpsp", "gpSP", supportsRa = false, raNote = "Fast GBA core, but gpSP does not support RetroAchievements.", raRank = 60, perfRank = 2))

        // Virtual Boy & Pokémon Mini
        add(raCore("virtualboy", "mednafen_vb", "Beetle VB", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for Virtual Boy RA.", raRank = 1, perfRank = 1))
        add(raCore("pokemini", "pokemini", "PokeMini", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for Pokémon Mini RA.", raRank = 1, perfRank = 1))

        // Nintendo DS / DSi
        add(standalone("nds_watermelonds", "nds", "WatermelonDS", "me.magnum.melondualds", activityName = "me.magnum.melonds.ui.emulator.EmulatorActivity", strategy = EmulatorLaunchMeta.STRATEGY_MELONDS, supportsRa = true, isRaBest = true, raNote = "Best dual-screen DS/DSi emulator with native RetroAchievements support.", raRank = 1, perfRank = 2, downloadUrl = "https://github.com/SapphireRhodonite/WatermelonDS"))
        add(standalone("nds_watermelonds_nightly", "nds", "WatermelonDS Nightly", "me.magnum.melondualds.nightly", activityName = "me.magnum.melonds.ui.emulator.EmulatorActivity", strategy = EmulatorLaunchMeta.STRATEGY_MELONDS, supportsRa = true, raNote = "Nightly WatermelonDS build with dual-screen & RA support.", raRank = 2, perfRank = 3, downloadUrl = "https://github.com/SapphireRhodonite/WatermelonDS"))
        add(standalone("nds_watermelonds_play", "nds", "WatermelonDS (Play Store)", "me.magnum.melondualds.playstore", activityName = "me.magnum.melonds.ui.emulator.EmulatorActivity", strategy = EmulatorLaunchMeta.STRATEGY_MELONDS, supportsRa = true, raNote = "Google Play WatermelonDS build with dual-screen & RA support.", raRank = 2, perfRank = 3, downloadUrl = "https://github.com/SapphireRhodonite/WatermelonDS"))
        add(raCore("nds", "melondsds", "melonDS DS", supportsRa = true, isRaBest = true, raNote = "Preferred DS/DSi RA core (save states disabled for DSi).", raRank = 3, perfRank = 8))
        add(standalone("nds_melonds", "nds", "melonDS", "me.magnum.melonds", activityName = "me.magnum.melonds.ui.emulator.EmulatorActivity", strategy = EmulatorLaunchMeta.STRATEGY_MELONDS, supportsRa = true, isRaBest = true, raNote = "Standalone melonDS supports RetroAchievements & DSi.", raRank = 4, perfRank = 4, downloadUrl = "https://github.com/rafaelvcaetano/melonDS-android"))
        add(standalone("nds_melonds_nightly", "nds", "melonDS Nightly", "me.magnum.melonds.nightly", activityName = "me.magnum.melonds.ui.emulator.EmulatorActivity", strategy = EmulatorLaunchMeta.STRATEGY_MELONDS, supportsRa = true, raNote = "Nightly Android melonDS build with RA support.", raRank = 5, perfRank = 5, downloadUrl = "https://github.com/rafaelvcaetano/melonDS-android"))
        add(raCore("nds", "desmume", "DeSmuME", supportsRa = true, raNote = "Supports RA; WatermelonDS / melonDS DS is preferred.", raRank = 6, perfRank = 12))
        add(standalone("nds_drastic", "nds", "DraStic", "com.dsemu.drastic", strategy = EmulatorLaunchMeta.STRATEGY_DRASTIC, supportsRa = false, raNote = "Fastest DS emulator, but DraStic does not support RA.", raRank = 60, perfRank = 1))

        // Nintendo 3DS (Obtainium Pack — No RA support yet)
        add(standalone("3ds_azahar_rf", "3ds", "Azahar RF", "io.github.rfandango.azahar", activityName = "org.citra.citra_emu.activities.EmulationActivity", strategy = EmulatorLaunchMeta.STRATEGY_AZAHAR_CITRA, supportsRa = false, raNote = "Top Adreno/dual-screen 3DS build; 3DS has no RetroAchievements support yet.", raRank = 1, perfRank = 1, downloadUrl = "https://github.com/rfandango/azahar-rf"))
        add(standalone("3ds_azahar", "3ds", "Azahar", "org.azahar_emu.azahar", activityName = "org.citra.citra_emu.activities.EmulationActivity", strategy = EmulatorLaunchMeta.STRATEGY_AZAHAR_CITRA, supportsRa = false, raNote = "3DS is not yet live for achievements on RetroArch or standalone.", raRank = 2, perfRank = 2, downloadUrl = "https://github.com/azahar-emu/azahar"))
        add(standalone("3ds_azahar_plus", "3ds", "AzaharPlus", "io.github.azaharplus.android", activityName = "org.citra.citra_emu.activities.EmulationActivity", strategy = EmulatorLaunchMeta.STRATEGY_AZAHAR_CITRA, supportsRa = false, raNote = "3DS is not yet live for achievements.", raRank = 3, perfRank = 3, downloadUrl = "https://github.com/AzaharPlus/AzaharPlus"))
        add(standalone("3ds_lime3ds", "3ds", "Lime3DS", "io.github.lime3ds.android", activityName = "org.citra.citra_emu.activities.EmulationActivity", strategy = EmulatorLaunchMeta.STRATEGY_AZAHAR_CITRA, supportsRa = false, raRank = 4, perfRank = 4))
        add(standalone("3ds_citra_mmj", "3ds", "Citra MMJ", "org.citra.emu", strategy = EmulatorLaunchMeta.STRATEGY_AZAHAR_CITRA, supportsRa = false, raRank = 5, perfRank = 5, downloadUrl = "https://github.com/weihuoya/citra"))
        add(raCore("3ds", "citra", "Citra (Deprecated)", supportsRa = false, raNote = "Deprecated core; 3DS has no RetroAchievements support yet.", raRank = 50, perfRank = 50))

        // ────────────────────── Sega Consoles & Handhelds ──────────────────────

        // SG-1000 / Master System
        add(raCore("sg1000", "genesis_plus_gx", "Genesis Plus GX", supportsRa = true, isRaBest = true, raNote = "Best RA core for SG-1000; PicoDrive & SMS Plus GX unsupported.", raRank = 1, perfRank = 1))
        add(raCore("sg1000", "gearsystem", "Gearsystem", supportsRa = true, raNote = "Solid secondary RA option for SG-1000 / SMS.", raRank = 2, perfRank = 4))

        add(raCore("sms", "genesis_plus_gx", "Genesis Plus GX", supportsRa = true, isRaBest = true, raNote = "Best Master System RA core; PicoDrive & SMS Plus GX unsupported.", raRank = 1, perfRank = 1))
        add(raCore("sms", "gearsystem", "Gearsystem", supportsRa = true, raNote = "Solid secondary RA option for Master System.", raRank = 2, perfRank = 4))

        // Game Gear
        add(raCore("gamegear", "genesis_plus_gx", "Genesis Plus GX", supportsRa = true, isRaBest = true, raNote = "Best overall & RA core for Game Gear.", raRank = 1, perfRank = 1))
        add(raCore("gamegear", "gearsystem", "Gearsystem", supportsRa = true, raNote = "Solid secondary RA option for Game Gear.", raRank = 2, perfRank = 4))

        // Genesis / Mega Drive
        add(standalone("genesis_md_emu", "genesis", "MD.emu", "com.explusalpha.MdEmu", supportsRa = false, raRank = 50, perfRank = 8, downloadUrl = "https://github.com/Rakashazi/emu-ex-plus-alpha"))
        add(raCore("genesis", "genesis_plus_gx", "Genesis Plus GX", supportsRa = true, isRaBest = true, raNote = "Most recommended Genesis / Mega Drive RA core.", raRank = 1, perfRank = 1))
        add(raCore("genesis", "picodrive", "PicoDrive", supportsRa = true, raNote = "Also supported for Genesis RA; lighter on older chips.", raRank = 2, perfRank = 3))

        // Sega CD
        add(standalone("segacd_md_emu", "segacd", "MD.emu", "com.explusalpha.MdEmu", supportsRa = false, raRank = 50, perfRank = 8, downloadUrl = "https://github.com/Rakashazi/emu-ex-plus-alpha"))
        add(raCore("segacd", "genesis_plus_gx", "Genesis Plus GX", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for Sega CD RA.", raRank = 1, perfRank = 1))

        // Sega 32X
        add(raCore("sega32x", "picodrive", "PicoDrive", supportsRa = true, isRaBest = true, raNote = "Required core for Sega 32X in RetroArch.", raRank = 1, perfRank = 1))

        // Sega Saturn
        add(standalone("saturn_yabasanshiro", "saturn", "Yaba Sanshiro 2", "org.devmiyax.yabasanshioro2", strategy = EmulatorLaunchMeta.STRATEGY_YABA_SANSHIRO, supportsRa = false, raNote = "Fast standalone Saturn; use Beetle Saturn core for RA.", raRank = 45, perfRank = 1, downloadUrl = "https://github.com/devmiyax/yabause"))
        add(standalone("saturn_yabasanshiro_pro", "saturn", "Yaba Sanshiro 2 Pro", "org.devmiyax.yabasanshioro2.pro", strategy = EmulatorLaunchMeta.STRATEGY_YABA_SANSHIRO, supportsRa = false, raNote = "Fast standalone Saturn; use Beetle Saturn core for RA.", raRank = 46, perfRank = 2))
        add(standalone("saturn_emu", "saturn", "Saturn.emu", "com.explusalpha.SaturnEmu", supportsRa = false, raRank = 48, perfRank = 6, downloadUrl = "https://github.com/Rakashazi/emu-ex-plus-alpha"))
        add(raCore("saturn", "mednafen_saturn", "Beetle Saturn", supportsRa = true, isRaBest = true, raNote = "Standard Saturn core for accuracy & RetroAchievements.", raRank = 1, perfRank = 8))
        add(raCore("saturn", "kronos", "Kronos", supportsRa = true, raNote = "Also supported for Saturn RA on compatible setups.", raRank = 2, perfRank = 12))

        // Sega Dreamcast
        add(standalone("dreamcast_flycast", "dreamcast", "Flycast", "com.flycast.emulator", supportsRa = true, raNote = "Fast standalone Dreamcast; libretro Flycast preferred for RA troubleshooting.", raRank = 2, perfRank = 1, downloadUrl = "https://github.com/flyinghead/flycast"))
        add(standalone("dreamcast_redream", "dreamcast", "Redream", "io.recompiled.redream", supportsRa = false, raNote = "Very fast standalone Dreamcast, but no RA support.", raRank = 50, perfRank = 2))
        add(raCore("dreamcast", "flycast", "Flycast", supportsRa = true, isRaBest = true, raNote = "Libretro core is preferred over standalone for RA troubleshooting.", raRank = 1, perfRank = 6))

        // ────────────────────── Sony Consoles & Handhelds ──────────────────────

        // PlayStation 1
        add(standalone("psx_duckstation", "psx", "DuckStation", "com.github.stenzek.duckstation", activityName = "com.github.stenzek.duckstation.EmulationActivity", strategy = EmulatorLaunchMeta.STRATEGY_DUCKSTATION, supportsRa = true, isRaBest = true, raNote = "Top standalone PS1 emulator with full Hardcore RA support.", raRank = 1, perfRank = 1, downloadUrl = "https://github.com/stenzek/duckstation"))
        add(raCore("psx", "swanstation", "SwanStation", supportsRa = true, isRaBest = true, raNote = "Best RetroArch PS1 core for performance & RA.", raRank = 2, perfRank = 4))
        add(raCore("psx", "mednafen_psx_hw", "Beetle PSX HW", supportsRa = true, isRaBest = true, raNote = "High-accuracy PS1 core with full RA support.", raRank = 3, perfRank = 8))
        add(raCore("psx", "pcsx_rearmed", "PCSX ReARMed", supportsRa = true, raNote = "Supported RA fallback for weaker chips.", raRank = 4, perfRank = 3))

        // PlayStation 2
        add(standalone("ps2_armsx2", "ps2", "ARMSX2", "com.armsx2.android", strategy = EmulatorLaunchMeta.STRATEGY_AETHERSX2, supportsRa = true, isRaBest = true, raNote = "RetroAchievements on Android PS2 requires standalone ARMSX2.", raRank = 1, perfRank = 3, downloadUrl = "https://github.com/ARMSX2/ARMSX2"))
        add(standalone("ps2_nethersx2", "ps2", "NetherSX2", "xyz.aethersx2.android", activityName = "xyz.aethersx2.android.EmulationActivity", strategy = EmulatorLaunchMeta.STRATEGY_AETHERSX2, supportsRa = false, raNote = "Fastest Android PS2 emulator; use ARMSX2 for RetroAchievements.", raRank = 40, perfRank = 1, downloadUrl = "https://github.com/Trixarian/NetherSX2-patch"))
        add(raCore("ps2", "pcsx2", "LRPS2", supportsRa = false, raNote = "RetroAchievements requires standalone PS2 emulators (ARMSX2).", raRank = 60, perfRank = 20))

        // PSP
        add(standalone("psp_ppsspp", "psp", "PPSSPP", "org.ppsspp.ppsspp", activityName = "org.ppsspp.ppsspp.PpssppActivity", strategy = EmulatorLaunchMeta.STRATEGY_PPSSPP, supportsRa = true, isRaBest = true, raNote = "Standalone PPSSPP is favored for speed and full RA support.", raRank = 1, perfRank = 1, downloadUrl = "https://github.com/hrydgard/ppsspp"))
        add(standalone("psp_ppsspp_gold", "psp", "PPSSPP Gold", "org.ppsspp.ppssppgold", activityName = "org.ppsspp.ppsspp.PpssppActivity", strategy = EmulatorLaunchMeta.STRATEGY_PPSSPP, supportsRa = true, isRaBest = true, raNote = "Standalone PPSSPP is favored for speed and full RA support.", raRank = 2, perfRank = 2))
        add(raCore("psp", "ppsspp", "PPSSPP", supportsRa = true, raNote = "Libretro core works; standalone PPSSPP is favored for speed & RA.", raRank = 3, perfRank = 8))

        // PlayStation Vita & PlayStation 3 (Obtainium Pack)
        add(standalone("psvita_vita3k", "psvita", "Vita3K", "org.vita3k.emulator", activityName = "org.vita3k.emulator.Emulator", strategy = EmulatorLaunchMeta.STRATEGY_VITA3K, supportsRa = false, raRank = 1, perfRank = 1, downloadUrl = "https://github.com/Vita3K/Vita3K-Android"))
        add(standalone("psvita_vita3k_zx", "psvita", "Vita3K ZX", "org.vita3k.emulator.zx", activityName = "org.vita3k.emulator.Emulator", strategy = EmulatorLaunchMeta.STRATEGY_VITA3K, supportsRa = false, raRank = 2, perfRank = 2, downloadUrl = "https://github.com/ikhoeyZX/Vita3K-Android"))

        add(standalone("ps3_rpcsx", "ps3", "RPCSX", "org.rpcsx.android", supportsRa = false, raRank = 1, perfRank = 1, downloadUrl = "https://github.com/RPCSX/rpcsx-ui-android"))
        add(standalone("ps3_aps3e", "ps3", "aPS3e", "aenu.aps3e", supportsRa = false, raRank = 2, perfRank = 2, downloadUrl = "https://github.com/aenu1/aps3e"))

        // ────────────────────── Arcade, NEC, Atari & Other Systems ──────────────────────

        // Arcade / CPS / Neo Geo
        add(raCore("arcade", "fbneo", "FinalBurn Neo", supportsRa = true, isRaBest = true, raNote = "Standard RA core for arcade/CPS/Neo Geo; disable UniBIOS & cheats for Hardcore.", raRank = 1, perfRank = 1))
        add(raCore("arcade", "flycast", "Flycast (Naomi / AW)", supportsRa = true, raNote = "Use Flycast for Naomi & Atomiswave arcade titles with RA.", raRank = 2, perfRank = 4))
        add(raCore("arcade", "mame2003_plus", "MAME 2003-Plus", supportsRa = false, raNote = "Fallback arcade core; use FinalBurn Neo for RetroAchievements.", raRank = 50, perfRank = 6))

        add(raCore("neogeo", "fbneo", "FinalBurn Neo", supportsRa = true, isRaBest = true, raNote = "Disable UniBIOS and cheats for Hardcore RetroAchievements.", raRank = 1, perfRank = 1))
        add(raCore("neogeocd", "neocd", "NeoCD", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for Neo Geo CD.", raRank = 1, perfRank = 1))

        // Neo Geo Pocket / Color
        add(raCore("ngp", "mednafen_ngp", "Beetle NeoPop", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for Neo Geo Pocket RA.", raRank = 1, perfRank = 1))
        add(raCore("ngpc", "mednafen_ngp", "Beetle NeoPop", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for Neo Geo Pocket Color RA.", raRank = 1, perfRank = 1))

        // PC Engine / SuperGrafx / CD
        add(raCore("pcengine", "mednafen_supergrafx", "Beetle SuperGrafx", supportsRa = true, isRaBest = true, raNote = "Covers all NEC HuCard and CD formats in one RA core.", raRank = 1, perfRank = 1))
        add(raCore("pcengine", "mednafen_pce_fast", "Beetle PCE Fast", supportsRa = true, raNote = "Lighter NEC fallback; Beetle SuperGrafx covers all formats.", raRank = 2, perfRank = 3))
        add(raCore("pcenginecd", "mednafen_supergrafx", "Beetle SuperGrafx", supportsRa = true, isRaBest = true, raNote = "Covers all NEC HuCard and CD formats in one RA core.", raRank = 1, perfRank = 1))
        add(raCore("pcenginecd", "mednafen_pce_fast", "Beetle PCE Fast", supportsRa = true, raRank = 2, perfRank = 3))

        // WonderSwan / Color
        add(raCore("wonderswan", "mednafen_wswan", "Beetle Cygne", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for WonderSwan RA.", raRank = 1, perfRank = 1))
        add(raCore("wonderswancolor", "mednafen_wswan", "Beetle Cygne", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for WonderSwan Color RA.", raRank = 1, perfRank = 1))

        // 3DO & Intellivision
        add(raCore("3do", "opera", "Opera", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for 3DO RA.", raRank = 1, perfRank = 1))
        add(raCore("intellivision", "freeintv", "FreeIntv", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for Intellivision RA.", raRank = 1, perfRank = 1))

        // Atari Family
        add(raCore("atari2600", "stella", "Stella", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for Atari 2600 RA.", raRank = 1, perfRank = 1))
        add(raCore("atari5200", "atari800", "Atari800", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for Atari 5200 RA.", raRank = 1, perfRank = 1))
        add(raCore("atari7800", "prosystem", "ProSystem", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for Atari 7800 RA.", raRank = 1, perfRank = 1))
        add(raCore("atarilynx", "handy", "Handy", supportsRa = true, isRaBest = true, raNote = "Best RetroAchievements core for Atari Lynx.", raRank = 1, perfRank = 2))
        add(raCore("atarilynx", "mednafen_lynx", "Beetle Lynx", supportsRa = false, raNote = "Accurate core; use Handy for RetroAchievements.", raRank = 40, perfRank = 4))
        add(raCore("atarijaguar", "virtualjaguar", "Virtual Jaguar", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for Atari Jaguar RA.", raRank = 1, perfRank = 1))

        // Classic Home Computers
        add(raCore("colecovision", "bluemsx", "blueMSX", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for ColecoVision RA.", raRank = 1, perfRank = 1))
        add(raCore("msx", "bluemsx", "blueMSX", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for MSX RA.", raRank = 1, perfRank = 1))
        add(raCore("c64", "vice_x64sc", "VICE (x64sc)", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for Commodore 64/128 RA.", raRank = 1, perfRank = 1))
        add(raCore("amiga", "puae", "PUAE", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for Amiga RA.", raRank = 1, perfRank = 1))
        add(raCore("pico8", "retro8", "Retro8", supportsRa = false, raRank = 1, perfRank = 1))

        // MS-DOS
        add(standalone("dos_magicbox", "dos", "Magic DosBox", "bruenor.magicbox", strategy = EmulatorLaunchMeta.STRATEGY_DOSBOX, supportsRa = false, raNote = "Use DOSBox-Pure core for RetroAchievements.", raRank = 40, perfRank = 4))
        add(standalone("dos_magicbox_free", "dos", "Magic DosBox Free", "bruenor.magicbox.free", strategy = EmulatorLaunchMeta.STRATEGY_DOSBOX, supportsRa = false, raRank = 41, perfRank = 5))
        add(raCore("dos", "dosbox_pure", "DOSBox-Pure", supportsRa = true, isRaBest = true, raNote = "Supported in RetroArch for MS-DOS RA.", raRank = 1, perfRank = 2))

        // ScummVM
        add(standalone("scummvm_standalone", "scummvm", "ScummVM", "org.scummvm.scummvm", strategy = EmulatorLaunchMeta.STRATEGY_SCUMMVM, supportsRa = false, raRank = 1, perfRank = 1, downloadUrl = "https://github.com/scummvm/scummvm"))
        add(raCore("scummvm", "scummvm", "ScummVM", supportsRa = false, raRank = 2, perfRank = 2))

        // Windows & PC Ports (Obtainium Pack)
        add(standalone("windows_winlator", "windows", "Winlator", "com.winlator", strategy = EmulatorLaunchMeta.STRATEGY_PC_SHORTCUT, supportsRa = false, raRank = 1, perfRank = 1, downloadUrl = "https://github.com/brunodev85/winlator"))
        add(standalone("windows_winlator_cmod", "windows", "Winlator Cmod", "com.winlator.cmod", strategy = EmulatorLaunchMeta.STRATEGY_PC_SHORTCUT, supportsRa = false, raRank = 2, perfRank = 2, downloadUrl = "https://github.com/coffincolors/winlator"))
        add(standalone("windows_winlator_frost", "windows", "Winlator Frost", "com.winlator.frost", strategy = EmulatorLaunchMeta.STRATEGY_PC_SHORTCUT, supportsRa = false, raRank = 3, perfRank = 3))
        add(standalone("windows_gamehub", "windows", "GameHub", "com.xiaoji.egggame", strategy = EmulatorLaunchMeta.STRATEGY_PC_SHORTCUT, supportsRa = false, raRank = 4, perfRank = 4))
        add(standalone("windows_gamenative", "windows", "GameNative", "app.gamenative", strategy = EmulatorLaunchMeta.STRATEGY_PC_SHORTCUT, supportsRa = false, raRank = 5, perfRank = 5, downloadUrl = "https://github.com/utkarshdalal/GameNative"))

        // Nintendo Switch 2
        add(standalone("switch2_eden_duo", "switch2", "Eden Duo", "dev.igawa6.edenduo", activityName = "org.yuzu.yuzu_emu.activities.EmulationActivity", strategy = EmulatorLaunchMeta.STRATEGY_SWITCH, supportsRa = false, raRank = 1, perfRank = 1, downloadUrl = "https://github.com/igawa6/eden-duo"))
        add(standalone("switch2_eden", "switch2", "Eden", "dev.eden.eden_emulator", strategy = EmulatorLaunchMeta.STRATEGY_SWITCH, supportsRa = false, raRank = 2, perfRank = 2))
        add(standalone("switch2_citron", "switch2", "Citron", "org.citron.citron_emu", strategy = EmulatorLaunchMeta.STRATEGY_SWITCH, supportsRa = false, raRank = 3, perfRank = 3))

        // Microsoft Xbox & Xbox 360
        add(standalone("xbox_xemu", "xbox", "xemu", "app.xemu.android", strategy = EmulatorLaunchMeta.STRATEGY_GENERIC_VIEW, supportsRa = false, raRank = 1, perfRank = 1, downloadUrl = "https://xemu.app/"))
        add(standalone("xbox_retro_xemu", "xbox", "Xemu (Android Port)", "com.xemu.android", strategy = EmulatorLaunchMeta.STRATEGY_GENERIC_VIEW, supportsRa = false, raRank = 2, perfRank = 2))
        add(standalone("xbox360_xenia", "xbox360", "Xenia", "jp.xenia.emulator", strategy = EmulatorLaunchMeta.STRATEGY_GENERIC_VIEW, supportsRa = false, raRank = 1, perfRank = 1, downloadUrl = "https://xenia.jp/"))
        add(standalone("xbox360_ax360e", "xbox360", "aX360e", "aenu.ax360e", strategy = EmulatorLaunchMeta.STRATEGY_GENERIC_VIEW, supportsRa = false, raRank = 2, perfRank = 2))
    }

    val allPresets: List<EmulatorProfile> = curatedEntries.map { it.profile }

    private val metadataByProfileId: Map<String, EmulatorCatalogMetadata> =
        curatedEntries.associate { it.profile.id to it.metadata }

    private val metadataByPackageLower: Map<String, EmulatorCatalogMetadata> =
        curatedEntries
            .filter { !isRetroArchProfile(it.profile) }
            .associate { it.profile.packageName.lowercase() to it.metadata }

    val retroArchCoresByConsole: Map<String, List<String>> = curatedEntries
        .filter { isRetroArchProfile(it.profile) }
        .groupBy { it.profile.consoleId }
        .mapValues { (_, list) ->
            list.mapNotNull { EmulatorLaunchMeta.fromJson(it.profile.extraArgsJson).retroArchCore }
        }

    fun allPackageNames(): Set<String> = buildSet {
        addAll(RETROARCH_PACKAGES)
        add(ObtainiumPackParser.OBTAINIUM_PACKAGE_PRIMARY)
        add(ObtainiumPackParser.OBTAINIUM_PACKAGE_FDROID)
        allPresets.forEach { add(it.packageName) }
    }

    fun presetsForConsole(consoleId: String): List<EmulatorProfile> =
        allPresets.filter { it.consoleId == consoleId.lowercase() }

    fun coresForConsole(consoleId: String): List<String> =
        retroArchCoresByConsole[consoleId.lowercase()].orEmpty()

    fun isRetroArchProfile(profile: EmulatorProfile): Boolean =
        EmulatorLaunchMeta.fromJson(profile.extraArgsJson).strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH ||
            profile.packageName in RETROARCH_PACKAGES

    fun resolveDetectedRetroArchBuild(installedPackages: Set<String>): DetectedRetroArchBuild? = when {
        PKG_RA64 in installedPackages -> DetectedRetroArchBuild(PKG_RA64, "RetroArch 64-bit")
        PKG_RA in installedPackages -> DetectedRetroArchBuild(PKG_RA, "RetroArch")
        PKG_RA32 in installedPackages -> DetectedRetroArchBuild(PKG_RA32, "RetroArch 32-bit")
        else -> null
    }

    fun isProfileInstalled(profile: EmulatorProfile, installedPackages: Set<String>): Boolean =
        if (isRetroArchProfile(profile)) {
            resolveDetectedRetroArchBuild(installedPackages) != null
        } else {
            profile.packageName in installedPackages
        }

    fun consoleHasRetroAchievementsSupport(consoleId: String): Boolean =
        consoleId.trim().lowercase().removePrefix("romm_") !in CONSOLES_WITHOUT_RA

    fun inferKnownPackageOverrides(packageName: String): KnownPackageLaunchOverride? {
        val pkg = packageName.trim().lowercase()
        return when {
            pkg.startsWith("me.magnum.melondualds") ||
                pkg.startsWith("me.magnum.melonds") ||
                pkg.startsWith("io.github.pruefsumme.widemelon") -> KnownPackageLaunchOverride(
                strategy = EmulatorLaunchMeta.STRATEGY_MELONDS,
                emulationActivity = "me.magnum.melonds.ui.emulator.EmulatorActivity",
                supportsRetroAchievements = true,
                isRaBestForConsole = true,
                raNote = "Supports RetroAchievements directly inside WatermelonDS/melonDS.",
                raRank = 1,
                performanceRank = 2,
                downloadUrl = "https://github.com/SapphireRhodonite/WatermelonDS"
            )
            pkg.startsWith("io.github.rfandango.azahar") -> KnownPackageLaunchOverride(
                strategy = EmulatorLaunchMeta.STRATEGY_AZAHAR_CITRA,
                emulationActivity = "org.citra.citra_emu.activities.EmulationActivity",
                supportsRetroAchievements = false,
                isRaBestForConsole = false,
                raRank = 1,
                performanceRank = 1,
                downloadUrl = "https://github.com/rfandango/azahar-rf"
            )
            pkg.startsWith("org.azahar_emu.azahar") ||
                pkg.startsWith("io.github.azaharplus") ||
                pkg.startsWith("org.lime3ds") -> KnownPackageLaunchOverride(
                strategy = EmulatorLaunchMeta.STRATEGY_AZAHAR_CITRA,
                emulationActivity = "org.citra.citra_emu.activities.EmulationActivity",
                supportsRetroAchievements = false,
                isRaBestForConsole = false,
                raRank = 2,
                performanceRank = 2
            )
            pkg.startsWith("dev.igawa6.edenduo") -> KnownPackageLaunchOverride(
                strategy = EmulatorLaunchMeta.STRATEGY_SWITCH,
                emulationActivity = "org.yuzu.yuzu_emu.activities.EmulationActivity",
                supportsRetroAchievements = false,
                isRaBestForConsole = false,
                raRank = 1,
                performanceRank = 1,
                downloadUrl = "https://github.com/igawa6/eden-duo"
            )
            pkg.startsWith("dev.eden.eden_emulator") ||
                pkg.startsWith("org.citron.citron_emu") ||
                pkg.startsWith("org.sudachi.sudachi_emu") -> KnownPackageLaunchOverride(
                strategy = EmulatorLaunchMeta.STRATEGY_SWITCH,
                emulationActivity = "org.yuzu.yuzu_emu.activities.EmulationActivity",
                supportsRetroAchievements = false,
                isRaBestForConsole = false,
                raRank = 2,
                performanceRank = 2
            )
            else -> null
        }
    }

    fun metadataForProfile(
        profile: EmulatorProfile,
        obtainiumEntriesByPackage: Map<String, ObtainiumPackEntry> = emptyMap()
    ): EmulatorCatalogMetadata {
        val knownOverride = if (!isRetroArchProfile(profile)) {
            inferKnownPackageOverrides(profile.packageName)
        } else {
            null
        }
        val base = metadataByProfileId[profile.id]
            ?: (if (!isRetroArchProfile(profile)) metadataByPackageLower[profile.packageName.lowercase()] else null)
            ?: knownOverride?.let {
                EmulatorCatalogMetadata(
                    supportsRetroAchievements = it.supportsRetroAchievements,
                    isRaBestForConsole = it.isRaBestForConsole,
                    raNote = it.raNote,
                    raRank = it.raRank,
                    performanceRank = it.performanceRank,
                    downloadUrl = it.downloadUrl
                )
            }
            ?: EmulatorCatalogMetadata(
                supportsRetroAchievements = false,
                raRank = if (profile.isCustom) 5 else 80,
                performanceRank = if (profile.isCustom) 5 else 80
            )
        val liveEntry = obtainiumEntriesByPackage[profile.packageName.lowercase()]
        return if (liveEntry != null) {
            base.copy(
                downloadUrl = liveEntry.url.ifBlank { base.downloadUrl },
                obtainiumAppJson = liveEntry.rawAppJson.ifBlank { base.obtainiumAppJson },
                isFromObtainiumRefresh = profile.id.startsWith("obtainium_") || base.isFromObtainiumRefresh
            )
        } else {
            base
        }
    }

    fun recommendedRaProfileForConsole(
        consoleId: String,
        profiles: List<EmulatorProfile>,
        installedPackages: Set<String>,
        obtainiumEntriesByPackage: Map<String, ObtainiumPackEntry> = emptyMap()
    ): EmulatorProfile? {
        val consoleProfiles = profiles.filter { it.consoleId.equals(consoleId, ignoreCase = true) }
        val raSupported = consoleProfiles.filter {
            metadataForProfile(it, obtainiumEntriesByPackage).supportsRetroAchievements
        }
        if (raSupported.isEmpty()) return null
        val sorted = raSupported.sortedWith(
            compareByDescending<EmulatorProfile> { isProfileInstalled(it, installedPackages) }
                .thenBy { metadataForProfile(it, obtainiumEntriesByPackage).raRank }
                .thenBy { it.displayName.lowercase() }
        )
        return sorted.firstOrNull()
    }

    fun rankForMode(
        profile: EmulatorProfile,
        mode: EmulatorOptimizationMode,
        obtainiumEntriesByPackage: Map<String, ObtainiumPackEntry> = emptyMap()
    ): Int {
        val meta = metadataForProfile(profile, obtainiumEntriesByPackage)
        return when (mode) {
            EmulatorOptimizationMode.RETRO_ACHIEVEMENTS -> meta.raRank
            EmulatorOptimizationMode.PERFORMANCE -> meta.performanceRank
        }
    }

    /**
     * Upserts curated presets + any newly discovered Obtainium Emulation Pack emulators into Room,
     * cleans up legacy duplicate multi-variant RetroArch rows (remapping defaults cleanly),
     * and preserves all user-created custom device apps (`isCustom = true`).
     */
    suspend fun syncProfilesToDatabase(
        installedPackages: Set<String>,
        emulatorProfileDao: EmulatorProfileDao,
        optimizationMode: EmulatorOptimizationMode = EmulatorOptimizationMode.RETRO_ACHIEVEMENTS,
        obtainiumEntries: List<ObtainiumPackEntry> = emptyList()
    ) {
        val detectedRetroArch = resolveDetectedRetroArchBuild(installedPackages)
        val effectiveRaPackage = detectedRetroArch?.packageName ?: PKG_RA64
        val obtainiumByPkg = obtainiumEntries.associateBy { it.packageId.lowercase() }

        val dynamicPresetsByConsole = LinkedHashMap<String, MutableList<EmulatorProfile>>()
        for (preset in allPresets) {
            val resolved = if (isRetroArchProfile(preset)) {
                preset.copy(packageName = effectiveRaPackage)
            } else {
                preset
            }
            dynamicPresetsByConsole.getOrPut(resolved.consoleId) { mutableListOf() }.add(resolved)
        }

        // Auto-add newly discovered Obtainium Emulation Pack emulators to matching consoles.
        for (entry in obtainiumEntries) {
            val inferredConsoles = ObtainiumPackParser.inferConsoleIds(entry)
            for (consoleId in inferredConsoles) {
                val list = dynamicPresetsByConsole.getOrPut(consoleId) { mutableListOf() }
                val alreadyExists = list.any { it.packageName.equals(entry.packageId, ignoreCase = true) }
                if (!alreadyExists) {
                    val strategy = ObtainiumPackParser.inferLaunchStrategy(entry, consoleId)
                    val safePkg = entry.packageId.lowercase().replace(Regex("[^a-z0-9_]+"), "_")
                    list.add(
                        EmulatorProfile(
                            id = "obtainium_${consoleId}_$safePkg",
                            consoleId = consoleId,
                            displayName = entry.name,
                            packageName = entry.packageId,
                            activityName = null,
                            launchAction = "android.intent.action.VIEW",
                            extraArgsJson = EmulatorLaunchMeta(strategy).toJson()
                        )
                    )
                }
            }
        }

        val existingAll = emulatorProfileDao.getAllOnce()
        val existingByConsole = existingAll.groupBy { it.consoleId }

        val merged = mutableListOf<EmulatorProfileEntity>()
        val obsoleteIdsToDelete = mutableListOf<String>()

        for ((consoleId, presets) in dynamicPresetsByConsole) {
            val existing = existingByConsole[consoleId].orEmpty()
            val presetIds = presets.mapTo(HashSet()) { it.id }

            // Delete obsolete non-custom rows (e.g., legacy duplicate _ra64/_ra/_ra32 rows)
            for (row in existing) {
                if (!row.isCustom && row.id !in presetIds) {
                    obsoleteIdsToDelete.add(row.id)
                }
            }

            val previousDefault = existing.firstOrNull { it.isDefault }
            val hasCustomDefault = previousDefault != null && previousDefault.isCustom

            // Remap legacy _ra64/_ra/_ra32 default cleanly to the first deduplicated RetroArch core
            val remappedLegacyRaDefaultId = if (
                previousDefault != null &&
                !previousDefault.isCustom &&
                previousDefault.id !in presetIds &&
                (previousDefault.id.endsWith("_ra64") ||
                    previousDefault.id.endsWith("_ra") ||
                    previousDefault.id.endsWith("_ra32"))
            ) {
                val oldCore = EmulatorLaunchMeta.fromJson(previousDefault.extraArgsJson).retroArchCore
                presets.firstOrNull {
                    isRetroArchProfile(it) &&
                        EmulatorLaunchMeta.fromJson(it.extraArgsJson).retroArchCore.equals(oldCore, ignoreCase = true)
                }?.id ?: presets.firstOrNull { isRetroArchProfile(it) }?.id
            } else {
                null
            }

            val keepPreviousPresetDefault = !hasCustomDefault &&
                previousDefault != null &&
                previousDefault.id in presetIds &&
                (isProfileInstalled(
                    EmulatorProfile(
                        id = previousDefault.id,
                        consoleId = previousDefault.consoleId,
                        displayName = previousDefault.displayName,
                        packageName = previousDefault.packageName,
                        activityName = previousDefault.activityName,
                        launchAction = previousDefault.launchAction,
                        extraArgsJson = previousDefault.extraArgsJson,
                        isDefault = previousDefault.isDefault,
                        isCustom = previousDefault.isCustom
                    ),
                    installedPackages
                ) || presets.none { isProfileInstalled(it, installedPackages) })

            val rankedForMode = presets.sortedBy { rankForMode(it, optimizationMode, obtainiumByPkg) }
            val chosenDefaultId = when {
                hasCustomDefault -> previousDefault!!.id
                keepPreviousPresetDefault -> previousDefault!!.id
                remappedLegacyRaDefaultId != null -> remappedLegacyRaDefaultId
                else -> rankedForMode.firstOrNull { isProfileInstalled(it, installedPackages) }?.id
                    ?: rankedForMode.first().id
            }

            val existingById = existing.associateBy { it.id }
            for (preset in presets) {
                val existingRow = existingById[preset.id]
                merged.add(
                    EmulatorProfileEntity(
                        id = preset.id,
                        consoleId = preset.consoleId,
                        displayName = preset.displayName,
                        packageName = preset.packageName,
                        activityName = preset.activityName,
                        launchAction = preset.launchAction,
                        extraArgsJson = preset.extraArgsJson,
                        isDefault = preset.id == chosenDefaultId,
                        isCustom = false,
                        preferredLaunchScreen = existingRow?.preferredLaunchScreen
                    )
                )
            }
        }

        for (obsoleteId in obsoleteIdsToDelete) {
            emulatorProfileDao.deleteById(obsoleteId)
        }
        emulatorProfileDao.upsertAll(merged)
    }

    /**
     * One-tap bulk optimization for RA Mode or Performance Mode.
     * Preserves any console whose current default is a user-picked custom device app untouched.
     * Returns the number of consoles whose default actually changed.
     */
    suspend fun optimizeConsolesForMode(
        mode: EmulatorOptimizationMode,
        installedPackages: Set<String>,
        emulatorProfileDao: EmulatorProfileDao,
        obtainiumEntriesByPackage: Map<String, ObtainiumPackEntry> = emptyMap()
    ): Int {
        val allEntities = emulatorProfileDao.getAllOnce()
        val byConsole = allEntities.groupBy { it.consoleId }
        var updatedCount = 0

        for ((consoleId, entities) in byConsole) {
            val currentDefault = entities.firstOrNull { it.isDefault }
            // User decision: always preserve consoles with a custom device app untouched!
            if (currentDefault != null && currentDefault.isCustom) {
                continue
            }

            val models = entities.map {
                EmulatorProfile(
                    id = it.id,
                    consoleId = it.consoleId,
                    displayName = it.displayName,
                    packageName = it.packageName,
                    activityName = it.activityName,
                    launchAction = it.launchAction,
                    extraArgsJson = it.extraArgsJson,
                    isDefault = it.isDefault,
                    isCustom = it.isCustom,
                    preferredScreen = PreferredAppScreen.fromStored(it.preferredLaunchScreen)
                )
            }
            val nonCustom = models.filter { !it.isCustom }
            if (nonCustom.isEmpty()) continue

            val sorted = nonCustom.sortedWith(
                compareByDescending<EmulatorProfile> { isProfileInstalled(it, installedPackages) }
                    .thenBy { rankForMode(it, mode, obtainiumEntriesByPackage) }
                    .thenBy { it.displayName.lowercase() }
            )
            val best = sorted.firstOrNull() ?: continue
            if (currentDefault?.id != best.id) {
                emulatorProfileDao.setDefaultForConsole(consoleId, best.id)
                updatedCount++
            }
        }
        return updatedCount
    }
}
