package com.kvn92.androidfrontend.core.system

import com.kvn92.androidfrontend.core.json.SimpleJson
import com.kvn92.androidfrontend.core.json.str
import com.kvn92.androidfrontend.data.local.dao.EmulatorProfileDao
import com.kvn92.androidfrontend.data.local.entity.EmulatorProfileEntity
import com.kvn92.androidfrontend.data.model.EmulatorProfile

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
 * Curated built-in Android emulator presets mapped across all 52 catalog consoles.
 */
object EmulatorPresetCatalog {

    private const val PKG_RA64 = "com.retroarch.aarch64"
    private const val PKG_RA = "com.retroarch"
    private const val PKG_RA32 = "com.retroarch.ra32"
    private const val RA_ACTIVITY = "com.retroarch.browser.retroactivity.RetroActivityFuture"

    private const val PKG_LEMUROID = "com.swordfish.lemuroid"

    private fun retroArchTriple(
        consoleId: String,
        coreName: String
    ): List<EmulatorProfile> = listOf(
        EmulatorProfile(
            id = "${consoleId}_ra64",
            consoleId = consoleId,
            displayName = "RetroArch 64 ($coreName)",
            packageName = PKG_RA64,
            activityName = RA_ACTIVITY,
            launchAction = "android.intent.action.MAIN",
            extraArgsJson = EmulatorLaunchMeta(EmulatorLaunchMeta.STRATEGY_RETROARCH, coreName).toJson()
        ),
        EmulatorProfile(
            id = "${consoleId}_ra",
            consoleId = consoleId,
            displayName = "RetroArch ($coreName)",
            packageName = PKG_RA,
            activityName = RA_ACTIVITY,
            launchAction = "android.intent.action.MAIN",
            extraArgsJson = EmulatorLaunchMeta(EmulatorLaunchMeta.STRATEGY_RETROARCH, coreName).toJson()
        ),
        EmulatorProfile(
            id = "${consoleId}_ra32",
            consoleId = consoleId,
            displayName = "RetroArch Plus ($coreName)",
            packageName = PKG_RA32,
            activityName = RA_ACTIVITY,
            launchAction = "android.intent.action.MAIN",
            extraArgsJson = EmulatorLaunchMeta(EmulatorLaunchMeta.STRATEGY_RETROARCH, coreName).toJson()
        )
    )

    private fun standalone(
        id: String,
        consoleId: String,
        displayName: String,
        packageName: String,
        activityName: String? = null,
        strategy: String = EmulatorLaunchMeta.STRATEGY_GENERIC_VIEW
    ): EmulatorProfile = EmulatorProfile(
        id = id,
        consoleId = consoleId,
        displayName = displayName,
        packageName = packageName,
        activityName = activityName,
        launchAction = "android.intent.action.VIEW",
        extraArgsJson = EmulatorLaunchMeta(strategy).toJson()
    )

    // Ordered by preference per console (highest priority first).
    val allPresets: List<EmulatorProfile> = buildList {
        // NES & Famicom Disk System
        addAll(retroArchTriple("nes", "nestopia"))
        add(standalone("nes_lemuroid", "nes", "Lemuroid", PKG_LEMUROID))

        addAll(retroArchTriple("fds", "nestopia"))

        // SNES
        addAll(retroArchTriple("snes", "snes9x"))
        add(standalone("snes_lemuroid", "snes", "Lemuroid", PKG_LEMUROID))

        // N64
        add(
            standalone(
                id = "n64_mupen64_fz",
                consoleId = "n64",
                displayName = "M64Plus FZ",
                packageName = "org.mupen64plusae.v3.fzurita",
                strategy = EmulatorLaunchMeta.STRATEGY_M64PLUS
            )
        )
        add(
            standalone(
                id = "n64_mupen64_fz_pro",
                consoleId = "n64",
                displayName = "M64Plus FZ Pro",
                packageName = "org.mupen64plusae.v3.fzurita.pro",
                strategy = EmulatorLaunchMeta.STRATEGY_M64PLUS
            )
        )
        addAll(retroArchTriple("n64", "mupen64plus_next_gles3"))
        add(standalone("n64_lemuroid", "n64", "Lemuroid", PKG_LEMUROID))

        // GameCube & Wii
        add(
            standalone(
                id = "gc_dolphin",
                consoleId = "gc",
                displayName = "Dolphin Emulator",
                packageName = "org.dolphinemu.dolphinemu",
                activityName = "org.dolphinemu.dolphinemu.ui.main.EmulationActivity",
                strategy = EmulatorLaunchMeta.STRATEGY_DOLPHIN
            )
        )
        add(
            standalone(
                id = "gc_dolphin_mmjr",
                consoleId = "gc",
                displayName = "Dolphin MMJR",
                packageName = "org.dolphinemu.mmjr",
                activityName = "org.dolphinemu.dolphinemu.ui.main.EmulationActivity",
                strategy = EmulatorLaunchMeta.STRATEGY_DOLPHIN
            )
        )
        add(
            standalone(
                id = "gc_dolphin_mmjr2",
                consoleId = "gc",
                displayName = "Dolphin MMJR2",
                packageName = "org.mmjr.dolphinemu",
                activityName = "org.dolphinemu.dolphinemu.ui.main.EmulationActivity",
                strategy = EmulatorLaunchMeta.STRATEGY_DOLPHIN
            )
        )
        add(
            standalone(
                id = "wii_dolphin",
                consoleId = "wii",
                displayName = "Dolphin Emulator",
                packageName = "org.dolphinemu.dolphinemu",
                activityName = "org.dolphinemu.dolphinemu.ui.main.EmulationActivity",
                strategy = EmulatorLaunchMeta.STRATEGY_DOLPHIN
            )
        )
        add(
            standalone(
                id = "wii_dolphin_mmjr",
                consoleId = "wii",
                displayName = "Dolphin MMJR",
                packageName = "org.dolphinemu.mmjr",
                activityName = "org.dolphinemu.dolphinemu.ui.main.EmulationActivity",
                strategy = EmulatorLaunchMeta.STRATEGY_DOLPHIN
            )
        )
        add(
            standalone(
                id = "wii_dolphin_mmjr2",
                consoleId = "wii",
                displayName = "Dolphin MMJR2",
                packageName = "org.mmjr.dolphinemu",
                activityName = "org.dolphinemu.dolphinemu.ui.main.EmulationActivity",
                strategy = EmulatorLaunchMeta.STRATEGY_DOLPHIN
            )
        )

        // Wii U
        add(
            standalone(
                id = "wiiu_cemu",
                consoleId = "wiiu",
                displayName = "Cemu",
                packageName = "info.cemu.cemu",
                activityName = "info.cemu.cemu.emulation.EmulationActivity",
                strategy = EmulatorLaunchMeta.STRATEGY_CEMU
            )
        )

        // Switch
        add(standalone("switch_eden", "switch", "Eden", "dev.eden.eden_emulator", strategy = EmulatorLaunchMeta.STRATEGY_SWITCH))
        add(standalone("switch_sudachi", "switch", "Sudachi", "org.sudachi.sudachi_emu", strategy = EmulatorLaunchMeta.STRATEGY_SWITCH))
        add(standalone("switch_citron", "switch", "Citron", "org.citron.citron_emu", strategy = EmulatorLaunchMeta.STRATEGY_SWITCH))
        add(standalone("switch_yuzu", "switch", "Yuzu", "org.yuzu.yuzu_emu", strategy = EmulatorLaunchMeta.STRATEGY_SWITCH))
        add(standalone("switch_suyu", "switch", "Suyu", "dev.suyu.suyu_emu", strategy = EmulatorLaunchMeta.STRATEGY_SWITCH))
        add(standalone("switch_kenjinx", "switch", "Kenji-NX", "org.kenjinx.android", strategy = EmulatorLaunchMeta.STRATEGY_SWITCH))

        // Game Boy & Game Boy Color
        addAll(retroArchTriple("gb", "gambatte"))
        add(standalone("gb_pizzaboy_c", "gb", "Pizza Boy C Pro", "it.dbtecno.pizzaboy"))
        add(standalone("gb_lemuroid", "gb", "Lemuroid", PKG_LEMUROID))

        addAll(retroArchTriple("gbc", "gambatte"))
        add(standalone("gbc_pizzaboy_c", "gbc", "Pizza Boy C Pro", "it.dbtecno.pizzaboy"))
        add(standalone("gbc_lemuroid", "gbc", "Lemuroid", PKG_LEMUROID))

        // Game Boy Advance
        addAll(retroArchTriple("gba", "mgba"))
        add(standalone("gba_pizzaboy_a", "gba", "Pizza Boy A Pro", "it.dbtecno.pizzaboygba"))
        add(standalone("gba_lemuroid", "gba", "Lemuroid", PKG_LEMUROID))

        // Virtual Boy & Pokémon Mini
        addAll(retroArchTriple("virtualboy", "mednafen_vb"))
        addAll(retroArchTriple("pokemini", "pokemini"))

        // Nintendo DS
        add(standalone("nds_melonds", "nds", "melonDS", "me.magnum.melonds", strategy = EmulatorLaunchMeta.STRATEGY_MELONDS))
        add(standalone("nds_melonds_nightly", "nds", "melonDS Nightly", "me.magnum.melonds.nightly", strategy = EmulatorLaunchMeta.STRATEGY_MELONDS))
        add(standalone("nds_drastic", "nds", "DraStic", "com.dsemu.drastic", strategy = EmulatorLaunchMeta.STRATEGY_DRASTIC))
        addAll(retroArchTriple("nds", "melondsds"))

        // Nintendo 3DS
        add(standalone("3ds_azahar", "3ds", "Azahar", "org.azahar_emu.azahar", strategy = EmulatorLaunchMeta.STRATEGY_AZAHAR_CITRA))
        add(standalone("3ds_azahar_plus", "3ds", "AzaharPlus", "io.github.azaharplus.android", strategy = EmulatorLaunchMeta.STRATEGY_AZAHAR_CITRA))
        add(standalone("3ds_lime3ds", "3ds", "Lime3DS", "io.github.lime3ds.android", strategy = EmulatorLaunchMeta.STRATEGY_AZAHAR_CITRA))
        add(standalone("3ds_mandarine", "3ds", "Mandarine", "io.github.mandarine3ds.mandarine", strategy = EmulatorLaunchMeta.STRATEGY_AZAHAR_CITRA))
        add(standalone("3ds_citra_mmj", "3ds", "Citra MMJ", "org.citra.emu", strategy = EmulatorLaunchMeta.STRATEGY_AZAHAR_CITRA))
        add(standalone("3ds_citra", "3ds", "Citra", "org.citra.citra_emu", strategy = EmulatorLaunchMeta.STRATEGY_AZAHAR_CITRA))

        // PlayStation
        add(
            standalone(
                id = "psx_duckstation",
                consoleId = "psx",
                displayName = "DuckStation",
                packageName = "com.github.stenzek.duckstation",
                activityName = "com.github.stenzek.duckstation.EmulationActivity",
                strategy = EmulatorLaunchMeta.STRATEGY_DUCKSTATION
            )
        )
        addAll(retroArchTriple("psx", "swanstation"))
        add(standalone("psx_lemuroid", "psx", "Lemuroid", PKG_LEMUROID))

        // PlayStation 2
        add(
            standalone(
                id = "ps2_nethersx2",
                consoleId = "ps2",
                displayName = "NetherSX2 / AetherSX2",
                packageName = "xyz.aethersx2.android",
                activityName = "xyz.aethersx2.android.EmulationActivity",
                strategy = EmulatorLaunchMeta.STRATEGY_AETHERSX2
            )
        )
        add(
            standalone(
                id = "ps2_armsx2",
                consoleId = "ps2",
                displayName = "ARMSX2",
                packageName = "com.armsx2.android",
                strategy = EmulatorLaunchMeta.STRATEGY_AETHERSX2
            )
        )

        // PSP
        add(
            standalone(
                id = "psp_ppsspp",
                consoleId = "psp",
                displayName = "PPSSPP",
                packageName = "org.ppsspp.ppsspp",
                activityName = "org.ppsspp.ppsspp.PpssppActivity",
                strategy = EmulatorLaunchMeta.STRATEGY_PPSSPP
            )
        )
        add(
            standalone(
                id = "psp_ppsspp_gold",
                consoleId = "psp",
                displayName = "PPSSPP Gold",
                packageName = "org.ppsspp.ppssppgold",
                activityName = "org.ppsspp.ppsspp.PpssppActivity",
                strategy = EmulatorLaunchMeta.STRATEGY_PPSSPP
            )
        )

        // PlayStation Vita
        add(
            standalone(
                id = "psvita_vita3k",
                consoleId = "psvita",
                displayName = "Vita3K",
                packageName = "org.vita3k.emulator",
                activityName = "org.vita3k.emulator.Emulator",
                strategy = EmulatorLaunchMeta.STRATEGY_VITA3K
            )
        )
        add(
            standalone(
                id = "psvita_vita3k_zx",
                consoleId = "psvita",
                displayName = "Vita3K ZX",
                packageName = "org.vita3k.emulator.zx",
                activityName = "org.vita3k.emulator.Emulator",
                strategy = EmulatorLaunchMeta.STRATEGY_VITA3K
            )
        )

        // PlayStation 3
        add(standalone("ps3_aps3e", "ps3", "aPS3e", "aenu.aps3e"))
        add(standalone("ps3_rpcsx", "ps3", "RPCSX", "org.rpcsx.android"))

        // Sega Systems
        addAll(retroArchTriple("sms", "genesis_plus_gx"))
        add(standalone("sms_lemuroid", "sms", "Lemuroid", PKG_LEMUROID))

        addAll(retroArchTriple("genesis", "genesis_plus_gx"))
        add(standalone("genesis_lemuroid", "genesis", "Lemuroid", PKG_LEMUROID))

        addAll(retroArchTriple("gamegear", "genesis_plus_gx"))
        add(standalone("gamegear_lemuroid", "gamegear", "Lemuroid", PKG_LEMUROID))

        addAll(retroArchTriple("segacd", "genesis_plus_gx"))
        add(standalone("segacd_lemuroid", "segacd", "Lemuroid", PKG_LEMUROID))

        addAll(retroArchTriple("sega32x", "picodrive"))
        add(standalone("sega32x_lemuroid", "sega32x", "Lemuroid", PKG_LEMUROID))

        addAll(retroArchTriple("sg1000", "genesis_plus_gx"))

        // Sega Saturn
        add(
            standalone(
                id = "saturn_yabasanshiro",
                consoleId = "saturn",
                displayName = "Yaba Sanshiro 2",
                packageName = "org.devmiyax.yabasanshioro2",
                strategy = EmulatorLaunchMeta.STRATEGY_YABA_SANSHIRO
            )
        )
        add(
            standalone(
                id = "saturn_yabasanshiro_pro",
                consoleId = "saturn",
                displayName = "Yaba Sanshiro 2 Pro",
                packageName = "org.devmiyax.yabasanshioro2.pro",
                strategy = EmulatorLaunchMeta.STRATEGY_YABA_SANSHIRO
            )
        )
        addAll(retroArchTriple("saturn", "yabasanshiro"))

        // Sega Dreamcast
        add(standalone("dreamcast_flycast", "dreamcast", "Flycast", "com.flycast.emulator"))
        add(standalone("dreamcast_redream", "dreamcast", "Redream", "io.recompiled.redream"))
        addAll(retroArchTriple("dreamcast", "flycast"))

        // NEC / PC Engine
        addAll(retroArchTriple("pcengine", "mednafen_pce_fast"))
        add(standalone("pcengine_lemuroid", "pcengine", "Lemuroid", PKG_LEMUROID))

        addAll(retroArchTriple("pcenginecd", "mednafen_pce_fast"))

        // SNK / Neo Geo
        addAll(retroArchTriple("neogeo", "fbneo"))
        add(standalone("neogeo_lemuroid", "neogeo", "Lemuroid", PKG_LEMUROID))

        addAll(retroArchTriple("neogeocd", "neocd"))

        addAll(retroArchTriple("ngp", "mednafen_ngp"))
        add(standalone("ngp_lemuroid", "ngp", "Lemuroid", PKG_LEMUROID))

        addAll(retroArchTriple("ngpc", "mednafen_ngp"))
        add(standalone("ngpc_lemuroid", "ngpc", "Lemuroid", PKG_LEMUROID))

        // Bandai WonderSwan
        addAll(retroArchTriple("wonderswan", "mednafen_wswan"))
        add(standalone("wonderswan_lemuroid", "wonderswan", "Lemuroid", PKG_LEMUROID))

        addAll(retroArchTriple("wonderswancolor", "mednafen_wswan"))
        add(standalone("wonderswancolor_lemuroid", "wonderswancolor", "Lemuroid", PKG_LEMUROID))

        // Arcade
        addAll(retroArchTriple("arcade", "fbneo"))
        add(standalone("arcade_lemuroid", "arcade", "Lemuroid", PKG_LEMUROID))

        // Atari
        addAll(retroArchTriple("atari2600", "stella"))
        add(standalone("atari2600_lemuroid", "atari2600", "Lemuroid", PKG_LEMUROID))

        addAll(retroArchTriple("atari5200", "atari800"))

        addAll(retroArchTriple("atari7800", "prosystem"))
        add(standalone("atari7800_lemuroid", "atari7800", "Lemuroid", PKG_LEMUROID))

        addAll(retroArchTriple("atarilynx", "handy"))
        add(standalone("atarilynx_lemuroid", "atarilynx", "Lemuroid", PKG_LEMUROID))

        addAll(retroArchTriple("atarijaguar", "virtualjaguar"))

        // Classic Consoles & Home Computers
        addAll(retroArchTriple("colecovision", "bluemsx"))
        addAll(retroArchTriple("intellivision", "freeintv"))
        addAll(retroArchTriple("3do", "opera"))
        addAll(retroArchTriple("msx", "bluemsx"))
        addAll(retroArchTriple("c64", "vice_x64sc"))
        addAll(retroArchTriple("amiga", "puae"))
        addAll(retroArchTriple("pico8", "retro8"))

        // MS-DOS
        add(standalone("dos_magicbox", "dos", "Magic DosBox", "bruenor.magicbox", strategy = EmulatorLaunchMeta.STRATEGY_DOSBOX))
        add(standalone("dos_magicbox_free", "dos", "Magic DosBox Free", "bruenor.magicbox.free", strategy = EmulatorLaunchMeta.STRATEGY_DOSBOX))
        addAll(retroArchTriple("dos", "dosbox_pure"))

        // ScummVM
        add(standalone("scummvm_standalone", "scummvm", "ScummVM", "org.scummvm.scummvm", strategy = EmulatorLaunchMeta.STRATEGY_SCUMMVM))
        addAll(retroArchTriple("scummvm", "scummvm"))

        // Windows & PC Ports
        add(standalone("windows_winlator", "windows", "Winlator", "com.winlator", strategy = EmulatorLaunchMeta.STRATEGY_PC_SHORTCUT))
        add(standalone("windows_winlator_cmod", "windows", "Winlator Cmod", "com.winlator.cmod", strategy = EmulatorLaunchMeta.STRATEGY_PC_SHORTCUT))
        add(standalone("windows_winlator_frost", "windows", "Winlator Frost", "com.winlator.frost", strategy = EmulatorLaunchMeta.STRATEGY_PC_SHORTCUT))
        add(standalone("windows_gamehub", "windows", "GameHub", "com.xiaoji.egggame", strategy = EmulatorLaunchMeta.STRATEGY_PC_SHORTCUT))
        add(standalone("windows_gamenative", "windows", "GameNative", "app.gamenative", strategy = EmulatorLaunchMeta.STRATEGY_PC_SHORTCUT))
    }

    val retroArchCoresByConsole: Map<String, List<String>> = mapOf(
        "nes" to listOf("nestopia", "fceumm", "mesen"),
        "fds" to listOf("nestopia", "fceumm"),
        "snes" to listOf("snes9x", "bsnes", "mesen-s", "snes9x2010"),
        "n64" to listOf("mupen64plus_next_gles3", "parallel_n64"),
        "gc" to listOf("dolphin"),
        "wii" to listOf("dolphin"),
        "gb" to listOf("gambatte", "sameboy", "mgba"),
        "gbc" to listOf("gambatte", "sameboy", "mgba"),
        "gba" to listOf("mgba", "vba_next", "gpsp"),
        "virtualboy" to listOf("mednafen_vb"),
        "pokemini" to listOf("pokemini"),
        "nds" to listOf("melondsds", "desmume"),
        "psx" to listOf("swanstation", "pcsx_rearmed", "beetle_psx_hw"),
        "psp" to listOf("ppsspp"),
        "sms" to listOf("genesis_plus_gx", "picodrive"),
        "genesis" to listOf("genesis_plus_gx", "picodrive"),
        "gamegear" to listOf("genesis_plus_gx", "picodrive"),
        "segacd" to listOf("genesis_plus_gx", "picodrive"),
        "sega32x" to listOf("picodrive"),
        "sg1000" to listOf("genesis_plus_gx", "bluemsx"),
        "saturn" to listOf("yabasanshiro", "beetle_saturn"),
        "dreamcast" to listOf("flycast"),
        "pcengine" to listOf("mednafen_pce_fast", "mednafen_pce"),
        "pcenginecd" to listOf("mednafen_pce_fast", "mednafen_pce"),
        "neogeo" to listOf("fbneo", "mame2003_plus"),
        "neogeocd" to listOf("neocd"),
        "ngp" to listOf("mednafen_ngp"),
        "ngpc" to listOf("mednafen_ngp"),
        "wonderswan" to listOf("mednafen_wswan"),
        "wonderswancolor" to listOf("mednafen_wswan"),
        "arcade" to listOf("fbneo", "mame2003_plus"),
        "atari2600" to listOf("stella"),
        "atari5200" to listOf("atari800", "a5200"),
        "atari7800" to listOf("prosystem"),
        "atarilynx" to listOf("handy", "mednafen_lynx"),
        "atarijaguar" to listOf("virtualjaguar"),
        "colecovision" to listOf("bluemsx"),
        "intellivision" to listOf("freeintv"),
        "3do" to listOf("opera"),
        "msx" to listOf("bluemsx", "fmsx"),
        "c64" to listOf("vice_x64sc", "vice_x64"),
        "amiga" to listOf("puae"),
        "pico8" to listOf("retro8", "fake08"),
        "dos" to listOf("dosbox_pure", "dosbox_svn"),
        "scummvm" to listOf("scummvm")
    )

    fun allPackageNames(): Set<String> = allPresets.mapTo(HashSet()) { it.packageName }

    fun presetsForConsole(consoleId: String): List<EmulatorProfile> =
        allPresets.filter { it.consoleId == consoleId.lowercase() }

    fun coresForConsole(consoleId: String): List<String> =
        retroArchCoresByConsole[consoleId.lowercase()].orEmpty()

    /**
     * Upserts curated presets into Room while preserving any existing user-selected
     * default per console and all user-created custom emulator profiles (`isCustom = true`).
     */
    suspend fun syncProfilesToDatabase(
        installedPackages: Set<String>,
        emulatorProfileDao: EmulatorProfileDao
    ) {
        val existingAll = emulatorProfileDao.getAllOnce()
        val existingByConsole = existingAll.groupBy { it.consoleId }
        val presetsByConsole = allPresets.groupBy { it.consoleId }

        val merged = mutableListOf<EmulatorProfileEntity>()
        for ((consoleId, presets) in presetsByConsole) {
            val existing = existingByConsole[consoleId].orEmpty()
            val previousDefault = existing.firstOrNull { it.isDefault }
            val hasCustomDefault = previousDefault != null && previousDefault.isCustom

            val keepPreviousPresetDefault = !hasCustomDefault &&
                previousDefault != null &&
                presets.any { it.id == previousDefault.id } &&
                (previousDefault.packageName in installedPackages ||
                    presets.none { it.packageName in installedPackages })

            val chosenDefaultId = when {
                hasCustomDefault -> previousDefault!!.id
                keepPreviousPresetDefault -> previousDefault!!.id
                else -> presets.firstOrNull { it.packageName in installedPackages }?.id
                    ?: presets.first().id
            }

            for (preset in presets) {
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
                        isCustom = false
                    )
                )
            }
        }
        emulatorProfileDao.upsertAll(merged)
    }
}
