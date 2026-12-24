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
 * Curated built-in Android emulator presets mapped across all 20 catalog consoles.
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
        // NES
        addAll(retroArchTriple("nes", "nestopia"))
        add(standalone("nes_lemuroid", "nes", "Lemuroid", PKG_LEMUROID))

        // SNES
        addAll(retroArchTriple("snes", "snes9x"))
        add(standalone("snes_lemuroid", "snes", "Lemuroid", PKG_LEMUROID))

        // N64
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
                id = "wii_dolphin_mmjr2",
                consoleId = "wii",
                displayName = "Dolphin MMJR2",
                packageName = "org.mmjr.dolphinemu",
                activityName = "org.dolphinemu.dolphinemu.ui.main.EmulationActivity",
                strategy = EmulatorLaunchMeta.STRATEGY_DOLPHIN
            )
        )

        // Wii U
        add(standalone("wiiu_cemu", "wiiu", "Cemu", "info.cemu.cemu"))

        // Switch
        add(standalone("switch_eden", "switch", "Eden", "dev.eden.eden_emulator"))
        add(standalone("switch_sudachi", "switch", "Sudachi", "org.sudachi.sudachi_emu"))
        add(standalone("switch_citron", "switch", "Citron", "org.citron.citron_emu"))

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

        // Nintendo DS
        add(standalone("nds_melonds", "nds", "melonDS", "me.magnum.melonds"))
        add(standalone("nds_drastic", "nds", "DraStic", "com.dsemu.drastic"))
        addAll(retroArchTriple("nds", "melondsds"))

        // Nintendo 3DS
        add(standalone("3ds_azahar", "3ds", "Azahar", "org.azahar_emu.azahar"))
        add(standalone("3ds_lime3ds", "3ds", "Lime3DS", "io.github.lime3ds.android"))
        add(standalone("3ds_citra", "3ds", "Citra MMJ", "org.citra.emu"))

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

        // Sega Master System & Genesis
        addAll(retroArchTriple("sms", "genesis_plus_gx"))
        add(standalone("sms_lemuroid", "sms", "Lemuroid", PKG_LEMUROID))

        addAll(retroArchTriple("genesis", "genesis_plus_gx"))
        add(standalone("genesis_lemuroid", "genesis", "Lemuroid", PKG_LEMUROID))

        // Sega Saturn
        addAll(retroArchTriple("saturn", "yabasanshiro"))

        // Sega Dreamcast
        add(standalone("dreamcast_flycast", "dreamcast", "Flycast", "com.flycast.emulator"))
        add(standalone("dreamcast_redream", "dreamcast", "Redream", "io.recompiled.redream"))
        addAll(retroArchTriple("dreamcast", "flycast"))

        // Arcade
        addAll(retroArchTriple("arcade", "fbneo"))
        add(standalone("arcade_lemuroid", "arcade", "Lemuroid", PKG_LEMUROID))
    }

    val retroArchCoresByConsole: Map<String, List<String>> = mapOf(
        "nes" to listOf("nestopia", "fceumm", "mesen"),
        "snes" to listOf("snes9x", "bsnes", "mesen-s", "snes9x2010"),
        "n64" to listOf("mupen64plus_next_gles3", "parallel_n64"),
        "gc" to listOf("dolphin"),
        "wii" to listOf("dolphin"),
        "gb" to listOf("gambatte", "sameboy", "mgba"),
        "gbc" to listOf("gambatte", "sameboy", "mgba"),
        "gba" to listOf("mgba", "vba_next", "gpsp"),
        "nds" to listOf("melondsds", "desmume"),
        "psx" to listOf("swanstation", "pcsx_rearmed", "beetle_psx_hw"),
        "psp" to listOf("ppsspp"),
        "sms" to listOf("genesis_plus_gx", "picodrive"),
        "genesis" to listOf("genesis_plus_gx", "picodrive"),
        "saturn" to listOf("yabasanshiro", "beetle_saturn"),
        "dreamcast" to listOf("flycast"),
        "arcade" to listOf("fbneo", "mame2003_plus")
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
