package com.kvn92.androidfrontend.data.remote.impl

import com.kvn92.androidfrontend.core.system.EsdeNaming
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.remote.ConsoleCatalog

/**
 * Extended platform specification pairing display metadata with SAF/ES-DE folder aliases,
 * ROM file extensions, and artwork lookup identifiers.
 */
data class ConsolePlatformSpec(
    val info: ConsoleInfo,
    val folderAliases: Set<String>,
    val romExtensions: Set<String>,
    val libretroSystemName: String,
    val steamGridPlatformHint: String,
    val esdeFolderName: String = EsdeNaming.systemFolderForConsoleId(info.id)
)

/**
 * Pass 2A curated offline catalog implementing [ConsoleCatalog] for 20 major
 * retro and modern handheld/home gaming systems.
 */
class BuiltInConsoleCatalog : ConsoleCatalog {

    private val specs: List<ConsolePlatformSpec> = listOf(
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "nes",
                name = "Nintendo Entertainment System",
                shortName = "NES",
                releaseYear = 1983,
                manufacturer = "Nintendo",
                bio = "The 8-bit home console that revived console gaming worldwide and launched iconic series including Mario, Zelda, and Metroid."
            ),
            folderAliases = setOf("nes", "fc", "famicom", "nintendo", "nintendoentertainmentsystem", "nintendones"),
            romExtensions = setOf("nes", "unf", "unif", "fds", "zip", "7z"),
            libretroSystemName = "Nintendo - Nintendo Entertainment System",
            steamGridPlatformHint = "NES"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "snes",
                name = "Super Nintendo",
                shortName = "SNES",
                releaseYear = 1990,
                manufacturer = "Nintendo",
                bio = "Nintendo's 16-bit powerhouse famed for Mode 7 visuals, warm synthesized audio, and timeless RPG and platforming classics."
            ),
            folderAliases = setOf("snes", "sfc", "superfamicom", "supernintendo", "supernintendoentertainmentsystem", "snesmsu1"),
            romExtensions = setOf("sfc", "smc", "fig", "swc", "bs", "zip", "7z"),
            libretroSystemName = "Nintendo - Super Nintendo Entertainment System",
            steamGridPlatformHint = "SNES"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "n64",
                name = "Nintendo 64",
                shortName = "N64",
                releaseYear = 1996,
                manufacturer = "Nintendo",
                bio = "Pioneered 3D analog thumbstick movement and four-player couch multiplayer with cartridge-based speed."
            ),
            folderAliases = setOf("n64", "nintendo64", "n64dd"),
            romExtensions = setOf("n64", "z64", "v64", "ndd", "zip", "7z"),
            libretroSystemName = "Nintendo - Nintendo 64",
            steamGridPlatformHint = "Nintendo 64"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "gc",
                name = "Nintendo GameCube",
                shortName = "GC",
                releaseYear = 2001,
                manufacturer = "Nintendo",
                bio = "Compact sixth-generation cube built around crisp 60fps arcade games, miniature optical discs, and ergonomic controllers."
            ),
            folderAliases = setOf("gc", "ngc", "gcn", "gamecube", "nintendogamecube"),
            romExtensions = setOf("iso", "rvz", "gcm", "gcz", "ciso", "dol", "m3u", "elf"),
            libretroSystemName = "Nintendo - GameCube",
            steamGridPlatformHint = "GameCube"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "wii",
                name = "Nintendo Wii",
                shortName = "WII",
                releaseYear = 2006,
                manufacturer = "Nintendo",
                bio = "A living-room phenomenon combining accessible motion play with celebrated first-party adventures and classic controller hits."
            ),
            folderAliases = setOf("wii", "nintendowii"),
            romExtensions = setOf("iso", "rvz", "wbfs", "gcz", "ciso", "wia", "wad", "m3u"),
            libretroSystemName = "Nintendo - Wii",
            steamGridPlatformHint = "Wii"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "wiiu",
                name = "Nintendo Wii U",
                shortName = "WII U",
                releaseYear = 2012,
                manufacturer = "Nintendo",
                bio = "Nintendo's dual-screen HD console pairing a GamePad touchscreen with an acclaimed library of bright HD originals."
            ),
            folderAliases = setOf("wiiu", "nintendowiiu", "wii-u"),
            romExtensions = setOf("wua", "wud", "wux", "rpx", "iso"),
            libretroSystemName = "Nintendo - Wii U",
            steamGridPlatformHint = "Wii U"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "switch",
                name = "Nintendo Switch",
                shortName = "NSW",
                releaseYear = 2017,
                manufacturer = "Nintendo",
                bio = "Hybrid console bridging docked living-room play and portable handheld sessions across a vast indie and first-party catalog."
            ),
            folderAliases = setOf("switch", "nsw", "nx", "nintendoswitch"),
            romExtensions = setOf("nsp", "xci", "nro", "nso", "nca"),
            libretroSystemName = "Nintendo - Switch",
            steamGridPlatformHint = "Nintendo Switch"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "gb",
                name = "Game Boy",
                shortName = "GB",
                releaseYear = 1989,
                manufacturer = "Nintendo",
                bio = "The rugged pocket console that defined portable gaming with marathon battery life and unforgettable monochrome classics."
            ),
            folderAliases = setOf("gb", "gameboy", "nintendogameboy"),
            romExtensions = setOf("gb", "dmg", "zip", "7z"),
            libretroSystemName = "Nintendo - Game Boy",
            steamGridPlatformHint = "Game Boy"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "gbc",
                name = "Game Boy Color",
                shortName = "GBC",
                releaseYear = 1998,
                manufacturer = "Nintendo",
                bio = "Brought vibrant color palettes and full backward compatibility to the Game Boy library inside an enduring pocket form factor."
            ),
            folderAliases = setOf("gbc", "gameboycolor", "nintendogameboycolor"),
            romExtensions = setOf("gbc", "gb", "cgb", "zip", "7z"),
            libretroSystemName = "Nintendo - Game Boy Color",
            steamGridPlatformHint = "Game Boy Color"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "gba",
                name = "Game Boy Advance",
                shortName = "GBA",
                releaseYear = 2001,
                manufacturer = "Nintendo",
                bio = "A 32-bit portable studio famed for crisp pixel art, deep tactical RPGs, and arcade-faithful handheld adaptations."
            ),
            folderAliases = setOf("gba", "gameboyadvance", "nintendogameboyadvance"),
            romExtensions = setOf("gba", "agb", "bin", "zip", "7z"),
            libretroSystemName = "Nintendo - Game Boy Advance",
            steamGridPlatformHint = "Game Boy Advance"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "nds",
                name = "Nintendo DS",
                shortName = "NDS",
                releaseYear = 2004,
                manufacturer = "Nintendo",
                bio = "Clamshell dual-screen legend ideally matched to vertical dual-display handhelds like the AYN Thor."
            ),
            folderAliases = setOf("nds", "ds", "nintendods", "dsi"),
            romExtensions = setOf("nds", "dsi", "ids", "zip", "7z"),
            libretroSystemName = "Nintendo - Nintendo DS",
            steamGridPlatformHint = "Nintendo DS"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "3ds",
                name = "Nintendo 3DS",
                shortName = "3DS",
                releaseYear = 2011,
                manufacturer = "Nintendo",
                bio = "Dual-screen handheld successor combining widescreen top-panel adventures with instant bottom-screen touch tools."
            ),
            folderAliases = setOf("3ds", "n3ds", "nintendo3ds", "new3ds", "citra"),
            romExtensions = setOf("3ds", "3dsx", "cci", "cxi", "cia", "app", "zip", "7z"),
            libretroSystemName = "Nintendo - Nintendo 3DS",
            steamGridPlatformHint = "Nintendo 3DS"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "psx",
                name = "PlayStation",
                shortName = "PS1",
                releaseYear = 1994,
                manufacturer = "Sony",
                bio = "Sony's landmark CD-ROM debut that brought cinematic 3D storytelling and sprawling multi-disc RPGs into homes."
            ),
            folderAliases = setOf("psx", "ps1", "psone", "playstation", "sonyplaystation", "playstation1"),
            romExtensions = setOf("chd", "cue", "pbp", "m3u", "iso", "img", "bin", "ecm"),
            libretroSystemName = "Sony - PlayStation",
            steamGridPlatformHint = "PlayStation"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "ps2",
                name = "PlayStation 2",
                shortName = "PS2",
                releaseYear = 2000,
                manufacturer = "Sony",
                bio = "The best-selling console ever made, spanning an unrivaled library of action, racing, horror, and RPG masterpieces."
            ),
            folderAliases = setOf("ps2", "playstation2", "sonyplaystation2"),
            romExtensions = setOf("chd", "iso", "cso", "gz", "bin", "cue", "m3u", "mdf"),
            libretroSystemName = "Sony - PlayStation 2",
            steamGridPlatformHint = "PlayStation 2"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "psp",
                name = "PlayStation Portable",
                shortName = "PSP",
                releaseYear = 2004,
                manufacturer = "Sony",
                bio = "Sleek widescreen handheld delivering near-console 3D experiences, crisp fighters, and deep portable RPGs."
            ),
            folderAliases = setOf("psp", "ppsspp", "playstationportable", "sonypsp"),
            romExtensions = setOf("iso", "cso", "chd", "pbp", "elf"),
            libretroSystemName = "Sony - PlayStation Portable",
            steamGridPlatformHint = "PSP"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "sms",
                name = "Sega Master System",
                shortName = "SMS",
                releaseYear = 1985,
                manufacturer = "Sega",
                bio = "Sega's colorful 8-bit console featuring bright arcade conversions and cult favorites across Europe and Brazil."
            ),
            folderAliases = setOf("sms", "mastersystem", "segamastersystem", "markiii"),
            romExtensions = setOf("sms", "sg", "zip", "7z"),
            libretroSystemName = "Sega - Master System - Mark III",
            steamGridPlatformHint = "Master System"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "genesis",
                name = "Sega Genesis / Mega Drive",
                shortName = "MD",
                releaseYear = 1988,
                manufacturer = "Sega",
                bio = "High-speed 16-bit arcade powerhouse celebrated for punchy FM synth music, Sonic, and bold action games."
            ),
            folderAliases = setOf("genesis", "md", "megadrive", "segagenesis", "segamegadrive", "gen"),
            romExtensions = setOf("md", "gen", "bin", "smd", "sg", "zip", "7z"),
            libretroSystemName = "Sega - Mega Drive - Genesis",
            steamGridPlatformHint = "Genesis"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "saturn",
                name = "Sega Saturn",
                shortName = "SAT",
                releaseYear = 1994,
                manufacturer = "Sega",
                bio = "A 2D sprite-scaling juggernaut beloved for razor-sharp arcade fighters, shmups, and atmospheric Japanese exclusives."
            ),
            folderAliases = setOf("saturn", "segasaturn", "sat"),
            romExtensions = setOf("chd", "cue", "iso", "m3u", "mds", "mdf", "bin"),
            libretroSystemName = "Sega - Saturn",
            steamGridPlatformHint = "Sega Saturn"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "dreamcast",
                name = "Sega Dreamcast",
                shortName = "DC",
                releaseYear = 1998,
                manufacturer = "Sega",
                bio = "Ahead-of-its-time arcade console celebrated for crisp 480p visuals, inventive originals, and joyful blue-sky energy."
            ),
            folderAliases = setOf("dreamcast", "dc", "segadreamcast"),
            romExtensions = setOf("chd", "cdi", "gdi", "cue", "m3u", "iso", "bin"),
            libretroSystemName = "Sega - Dreamcast",
            steamGridPlatformHint = "Dreamcast"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "arcade",
                name = "Arcade",
                shortName = "ARC",
                releaseYear = 1978,
                manufacturer = "Various",
                bio = "Coin-op arcade cabinets powered by FinalBurn Neo and MAME romsets—built for instant pick-up-and-play sessions."
            ),
            folderAliases = setOf("arcade", "mame", "fbneo", "fba", "cps", "cps1", "cps2", "cps3", "neogeo"),
            romExtensions = setOf("zip", "7z", "chd"),
            libretroSystemName = "FBNeo - Arcade Games",
            steamGridPlatformHint = "Arcade"
        )
    )

    private val specsById: Map<String, ConsolePlatformSpec> = specs.associateBy { it.info.id }

    private val specsByNormalizedAlias: Map<String, ConsolePlatformSpec> = buildMap {
        specs.forEach { spec ->
            put(normalizeFolderKey(spec.info.id), spec)
            put(normalizeFolderKey(spec.info.name), spec)
            put(normalizeFolderKey(spec.info.shortName), spec)
            spec.folderAliases.forEach { alias ->
                put(normalizeFolderKey(alias), spec)
            }
        }
    }

    override suspend fun getAllConsoles(): Result<List<ConsoleInfo>> =
        Result.success(specs.map { it.info })

    override suspend fun getConsoleById(consoleId: String): Result<ConsoleInfo?> =
        Result.success(specsById[consoleId.lowercase()]?.info)

    fun allSpecs(): List<ConsolePlatformSpec> = specs

    fun getSpecById(consoleId: String): ConsolePlatformSpec? =
        specsById[consoleId.lowercase()]

    fun esdeFolderForConsoleId(consoleId: String): String =
        getSpecById(consoleId)?.esdeFolderName ?: EsdeNaming.systemFolderForConsoleId(consoleId)

    fun findByFolderName(folderName: String): ConsolePlatformSpec? {
        val normalized = normalizeFolderKey(folderName)
        if (normalized.isEmpty()) return null
        return specsByNormalizedAlias[normalized]
    }

    companion object {
        internal fun normalizeFolderKey(raw: String): String =
            raw.lowercase().replace(Regex("[^a-z0-9]"), "")
    }
}
