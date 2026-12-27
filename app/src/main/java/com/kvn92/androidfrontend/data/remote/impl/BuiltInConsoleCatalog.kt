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
    val esdeFolderName: String = EsdeNaming.systemFolderForConsoleId(info.id),
    val screenScraperSystemId: Int? = BuiltInConsoleCatalog.screenScraperSystemIdFor(info.id)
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
                id = "switch2",
                name = "Nintendo Switch 2",
                shortName = "NSW2",
                releaseYear = 2025,
                manufacturer = "Nintendo",
                bio = "Next-generation hybrid console with larger 1080p HDR display, magnetic Joy-Con 2 controllers, and 4K docked output."
            ),
            folderAliases = setOf("switch2", "switch-2", "switch_2", "nintendoswitch2", "nintendo-switch-2", "nsw2", "nx2", "ounce"),
            romExtensions = setOf("nsp", "xci", "nro", "nca"),
            libretroSystemName = "Nintendo - Switch 2",
            steamGridPlatformHint = "Nintendo Switch 2"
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
            folderAliases = setOf("arcade", "mame", "fbneo", "fba", "cps", "cps1", "cps2", "cps3"),
            romExtensions = setOf("zip", "7z", "chd"),
            libretroSystemName = "FBNeo - Arcade Games",
            steamGridPlatformHint = "Arcade"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "psvita",
                name = "PlayStation Vita",
                shortName = "PSV",
                releaseYear = 2011,
                manufacturer = "Sony",
                bio = "Sony's sleek OLED portable celebrated for crisp indie hits, JRPGs, and console-grade handheld adventures."
            ),
            folderAliases = setOf("psvita", "vita", "playstationvita"),
            romExtensions = setOf("psvita", "vpk", "zip"),
            libretroSystemName = "Sony - PlayStation Vita",
            steamGridPlatformHint = "PlayStation Vita"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "ps3",
                name = "PlayStation 3",
                shortName = "PS3",
                releaseYear = 2006,
                manufacturer = "Sony",
                bio = "Seventh-generation Blu-ray powerhouse hosting iconic exclusives, HD collections, and cinematic action epics."
            ),
            folderAliases = setOf("ps3", "playstation3"),
            romExtensions = setOf("ps3", "iso", "bin", "pkg"),
            libretroSystemName = "Sony - PlayStation 3",
            steamGridPlatformHint = "PlayStation 3"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "fds",
                name = "Famicom Disk System",
                shortName = "FDS",
                releaseYear = 1986,
                manufacturer = "Nintendo",
                bio = "Magnetic floppy-disk add-on for Japan's Famicom that introduced saveable epics and extra FM sound."
            ),
            folderAliases = setOf("fds", "famicomdisksystem"),
            romExtensions = setOf("fds", "qd", "zip", "7z"),
            libretroSystemName = "Nintendo - Family Computer Disk System",
            steamGridPlatformHint = "Famicom Disk System"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "virtualboy",
                name = "Virtual Boy",
                shortName = "VB",
                releaseYear = 1995,
                manufacturer = "Nintendo",
                bio = "Cult stereoscopic 32-bit red-LED tabletop console featuring standout arcade action games."
            ),
            folderAliases = setOf("virtualboy", "vb"),
            romExtensions = setOf("vb", "vboy", "bin", "zip", "7z"),
            libretroSystemName = "Nintendo - Virtual Boy",
            steamGridPlatformHint = "Virtual Boy"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "pokemini",
                name = "Pokémon Mini",
                shortName = "PKM",
                releaseYear = 2001,
                manufacturer = "Nintendo",
                bio = "Tiny keychain-sized cartridge handheld built specifically for bite-sized Pokémon arcade diversions."
            ),
            folderAliases = setOf("pokemini", "pokemonmini"),
            romExtensions = setOf("min", "zip", "7z"),
            libretroSystemName = "Nintendo - Pokemon Mini",
            steamGridPlatformHint = "Pokemon Mini"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "gamegear",
                name = "Sega Game Gear",
                shortName = "GG",
                releaseYear = 1990,
                manufacturer = "Sega",
                bio = "Sega's full-color backlit handheld bringing 8-bit arcade classics and Sonic adventures into pocket form."
            ),
            folderAliases = setOf("gamegear", "gg", "segagamegear"),
            romExtensions = setOf("gg", "bin", "sms", "zip", "7z"),
            libretroSystemName = "Sega - Game Gear",
            steamGridPlatformHint = "Game Gear"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "segacd",
                name = "Sega CD / Mega-CD",
                shortName = "SCD",
                releaseYear = 1991,
                manufacturer = "Sega",
                bio = "CD-ROM expansion for Genesis adding CD-quality soundtracks, sprite scaling, and cult classics like Sonic CD."
            ),
            folderAliases = setOf("segacd", "megacd", "scd", "mcd"),
            romExtensions = setOf("chd", "cue", "iso", "m3u", "bin"),
            libretroSystemName = "Sega - Mega-CD - Sega CD",
            steamGridPlatformHint = "Sega CD"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "sega32x",
                name = "Sega 32X",
                shortName = "32X",
                releaseYear = 1994,
                manufacturer = "Sega",
                bio = "Dual-SH2 32-bit Genesis booster famous for crisp arcade conversions like Virtua Racing and Doom."
            ),
            folderAliases = setOf("sega32x", "32x", "super32x"),
            romExtensions = setOf("32x", "smd", "bin", "md", "zip", "7z"),
            libretroSystemName = "Sega - 32X",
            steamGridPlatformHint = "Sega 32X"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "sg1000",
                name = "Sega SG-1000",
                shortName = "SG1K",
                releaseYear = 1983,
                manufacturer = "Sega",
                bio = "Sega's very first home game console, laying the foundation for the Master System and arcade hits."
            ),
            folderAliases = setOf("sg1000", "sg-1000", "segasg1000"),
            romExtensions = setOf("sg", "bin", "zip", "7z"),
            libretroSystemName = "Sega - SG-1000",
            steamGridPlatformHint = "SG-1000"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "pcengine",
                name = "TurboGrafx-16 / PC Engine",
                shortName = "PCE",
                releaseYear = 1987,
                manufacturer = "NEC",
                bio = "Compact HuCard powerhouse beloved for razor-sharp shoot-'em-ups, Bonk, and arcade-perfect ports."
            ),
            folderAliases = setOf("pcengine", "tg16", "turbografx16", "pce", "supergrafx"),
            romExtensions = setOf("pce", "sgx", "cue", "chd", "zip", "7z"),
            libretroSystemName = "NEC - PC Engine - TurboGrafx 16",
            steamGridPlatformHint = "TurboGrafx-16"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "pcenginecd",
                name = "TurboGrafx-CD / PC Engine CD",
                shortName = "PCCD",
                releaseYear = 1988,
                manufacturer = "NEC",
                bio = "Pioneer CD-ROM console home to unforgettable anime RPGs and Rondo of Blood."
            ),
            folderAliases = setOf("pcenginecd", "tgcd", "turbografxcd", "pcecd"),
            romExtensions = setOf("chd", "cue", "ccd", "m3u", "pce"),
            libretroSystemName = "NEC - PC Engine CD - TurboGrafx-CD",
            steamGridPlatformHint = "TurboGrafx-CD"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "neogeo",
                name = "SNK Neo Geo",
                shortName = "NG",
                releaseYear = 1990,
                manufacturer = "SNK",
                bio = "Arcade-at-home legend delivering massive 2D sprite fighters, Metal Slug run-and-gun action, and beat-'em-ups."
            ),
            folderAliases = setOf("neogeo", "neogeoaes", "neogeomvs"),
            romExtensions = setOf("zip", "7z", "neo", "chd"),
            libretroSystemName = "SNK - Neo Geo",
            steamGridPlatformHint = "Neo Geo"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "neogeocd",
                name = "SNK Neo Geo CD",
                shortName = "NGCD",
                releaseYear = 1994,
                manufacturer = "SNK",
                bio = "CD-based Neo Geo delivering SNK's prized arcade library with arranged CD soundtracks."
            ),
            folderAliases = setOf("neogeocd", "neocd", "ngcd"),
            romExtensions = setOf("chd", "cue", "iso", "m3u"),
            libretroSystemName = "SNK - Neo Geo CD",
            steamGridPlatformHint = "Neo Geo CD"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "ngp",
                name = "Neo Geo Pocket",
                shortName = "NGP",
                releaseYear = 1998,
                manufacturer = "SNK",
                bio = "Crisp monochrome SNK handheld remembered for its clicky micro-switched thumbstick."
            ),
            folderAliases = setOf("ngp", "neogeopocket"),
            romExtensions = setOf("ngp", "zip", "7z"),
            libretroSystemName = "SNK - Neo Geo Pocket",
            steamGridPlatformHint = "Neo Geo Pocket"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "ngpc",
                name = "Neo Geo Pocket Color",
                shortName = "NGPC",
                releaseYear = 1999,
                manufacturer = "SNK",
                bio = "Beloved pocket fighter haven packing vibrant color charm and SNK vs. Capcom classics."
            ),
            folderAliases = setOf("ngpc", "neogeopocketcolor"),
            romExtensions = setOf("ngc", "ngp", "zip", "7z"),
            libretroSystemName = "SNK - Neo Geo Pocket Color",
            steamGridPlatformHint = "Neo Geo Pocket Color"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "wonderswan",
                name = "WonderSwan",
                shortName = "WS",
                releaseYear = 1999,
                manufacturer = "Bandai",
                bio = "Vertical-and-horizontal Japanese pocket system designed by Gunpei Yokoi with clever puzzle and RPG gems."
            ),
            folderAliases = setOf("wonderswan", "ws"),
            romExtensions = setOf("ws", "zip", "7z"),
            libretroSystemName = "Bandai - WonderSwan",
            steamGridPlatformHint = "WonderSwan"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "wonderswancolor",
                name = "WonderSwan Color",
                shortName = "WSC",
                releaseYear = 2000,
                manufacturer = "Bandai",
                bio = "Color upgrade to the WonderSwan famed for crisp Japanese RPG ports and vertical shooters."
            ),
            folderAliases = setOf("wonderswancolor", "wsc"),
            romExtensions = setOf("wsc", "ws", "zip", "7z"),
            libretroSystemName = "Bandai - WonderSwan Color",
            steamGridPlatformHint = "WonderSwan Color"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "atari2600",
                name = "Atari 2600",
                shortName = "2600",
                releaseYear = 1977,
                manufacturer = "Atari",
                bio = "The wood-paneled pioneer that brought interchangeable cartridge gaming into living rooms worldwide."
            ),
            folderAliases = setOf("atari2600", "2600", "vcs"),
            romExtensions = setOf("a26", "bin", "rom", "zip", "7z"),
            libretroSystemName = "Atari - 2600",
            steamGridPlatformHint = "Atari 2600"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "atari5200",
                name = "Atari 5200",
                shortName = "5200",
                releaseYear = 1982,
                manufacturer = "Atari",
                bio = "Atari's 8-bit home-computer-powered follow-up offering arcade-faithful early 1980s classics."
            ),
            folderAliases = setOf("atari5200", "5200"),
            romExtensions = setOf("a52", "bin", "car", "zip", "7z"),
            libretroSystemName = "Atari - 5200",
            steamGridPlatformHint = "Atari 5200"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "atari7800",
                name = "Atari 7800",
                shortName = "7800",
                releaseYear = 1986,
                manufacturer = "Atari",
                bio = "Sprite-strong Atari console with built-in 2600 compatibility and sharp arcade conversions."
            ),
            folderAliases = setOf("atari7800", "7800"),
            romExtensions = setOf("a78", "bin", "zip", "7z"),
            libretroSystemName = "Atari - 7800",
            steamGridPlatformHint = "Atari 7800"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "atarilynx",
                name = "Atari Lynx",
                shortName = "LYNX",
                releaseYear = 1989,
                manufacturer = "Atari",
                bio = "First backlit color handheld with hardware sprite scaling and reversible left/right ergonomics."
            ),
            folderAliases = setOf("atarilynx", "lynx"),
            romExtensions = setOf("lnx", "o", "zip", "7z"),
            libretroSystemName = "Atari - Lynx",
            steamGridPlatformHint = "Atari Lynx"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "atarijaguar",
                name = "Atari Jaguar",
                shortName = "JAG",
                releaseYear = 1993,
                manufacturer = "Atari",
                bio = "Atari's ambitious mid-'90s system best known for Tempest 2000 and Alien vs Predator."
            ),
            folderAliases = setOf("atarijaguar", "jaguar"),
            romExtensions = setOf("j64", "jag", "rom", "abs", "cof", "bin", "zip", "7z"),
            libretroSystemName = "Atari - Jaguar",
            steamGridPlatformHint = "Atari Jaguar"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "colecovision",
                name = "ColecoVision",
                shortName = "CV",
                releaseYear = 1982,
                manufacturer = "Coleco",
                bio = "Second-generation powerhouse praised for bringing near-arcade Donkey Kong and Zaxxon home."
            ),
            folderAliases = setOf("colecovision", "coleco"),
            romExtensions = setOf("col", "rom", "bin", "zip", "7z"),
            libretroSystemName = "Coleco - ColecoVision",
            steamGridPlatformHint = "ColecoVision"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "intellivision",
                name = "Intellivision",
                shortName = "INTV",
                releaseYear = 1979,
                manufacturer = "Mattel",
                bio = "Early 16-bit sports and strategy pioneer recognized for its keypad-and-disc controller."
            ),
            folderAliases = setOf("intellivision", "intv"),
            romExtensions = setOf("int", "bin", "rom", "zip", "7z"),
            libretroSystemName = "Mattel - Intellivision",
            steamGridPlatformHint = "Intellivision"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "3do",
                name = "3DO Interactive Multiplayer",
                shortName = "3DO",
                releaseYear = 1993,
                manufacturer = "Panasonic",
                bio = "Early 32-bit CD system remembered for Star Control II, Road Rash, and Super Street Fighter II Turbo."
            ),
            folderAliases = setOf("3do", "panasonic3do"),
            romExtensions = setOf("chd", "iso", "cue", "bin", "m3u"),
            libretroSystemName = "The 3DO Company - 3DO",
            steamGridPlatformHint = "3DO"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "msx",
                name = "MSX / MSX2",
                shortName = "MSX",
                releaseYear = 1983,
                manufacturer = "Microsoft / ASCII",
                bio = "Standardized home computer series that birthed Metal Gear and golden-era Konami classics."
            ),
            folderAliases = setOf("msx", "msx2"),
            romExtensions = setOf("rom", "mx1", "mx2", "dsk", "cas", "m3u", "zip", "7z"),
            libretroSystemName = "Microsoft - MSX",
            steamGridPlatformHint = "MSX"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "c64",
                name = "Commodore 64",
                shortName = "C64",
                releaseYear = 1982,
                manufacturer = "Commodore",
                bio = "The best-selling home computer ever, beloved for SID chiptunes and a massive indie/retro catalog."
            ),
            folderAliases = setOf("c64", "commodore64"),
            romExtensions = setOf("d64", "t64", "prg", "crt", "g64", "tap", "m3u", "zip", "7z"),
            libretroSystemName = "Commodore - 64",
            steamGridPlatformHint = "Commodore 64"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "amiga",
                name = "Commodore Amiga",
                shortName = "AMI",
                releaseYear = 1985,
                manufacturer = "Commodore",
                bio = "Multimedia 16/32-bit legend famed for rich pixel art, Paula tracker music, and European classics."
            ),
            folderAliases = setOf("amiga", "amiga500", "amiga1200"),
            romExtensions = setOf("lha", "adf", "hdf", "dms", "ipf", "m3u", "zip", "7z"),
            libretroSystemName = "Commodore - Amiga",
            steamGridPlatformHint = "Amiga"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "pico8",
                name = "PICO-8",
                shortName = "P8",
                releaseYear = 2015,
                manufacturer = "Lexaloffle",
                bio = "Charming fantasy console with 128×128 pixels, 16 colors, and thousands of inventive indie cartridges."
            ),
            folderAliases = setOf("pico8", "pico-8", "lexalofflepico8"),
            romExtensions = setOf("p8", "png", "zip"),
            libretroSystemName = "TIC-80",
            steamGridPlatformHint = "PICO-8"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "dos",
                name = "MS-DOS",
                shortName = "DOS",
                releaseYear = 1981,
                manufacturer = "PC",
                bio = "Golden age of PC gaming spanning classic FPS legends, RPGs, strategy sims, and shareware hits."
            ),
            folderAliases = setOf("dos", "msdos", "pc"),
            romExtensions = setOf("dosz", "zip", "exe", "com", "bat", "conf", "cue", "iso"),
            libretroSystemName = "DOS",
            steamGridPlatformHint = "DOS"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "scummvm",
                name = "ScummVM",
                shortName = "SCUMM",
                releaseYear = 2001,
                manufacturer = "ScummVM",
                bio = "Dedicated interpreter powering timeless point-and-click adventures from LucasArts, Sierra, and more."
            ),
            folderAliases = setOf("scummvm", "scumm"),
            romExtensions = setOf("scummvm", "svm"),
            libretroSystemName = "ScummVM",
            steamGridPlatformHint = "PC"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "windows",
                name = "Windows & PC Ports",
                shortName = "WIN",
                releaseYear = 1995,
                manufacturer = "PC",
                bio = "Shortcut launchers for native ports, Steam games, and Windows titles via Winlator, GameHub, or GameNative."
            ),
            folderAliases = setOf("windows", "winlator", "ports", "pcgames", "steam"),
            romExtensions = setOf("pcgame", "winlator", "steam", "lnk", "desktop"),
            libretroSystemName = "PC",
            steamGridPlatformHint = "PC"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "xbox",
                name = "Microsoft Xbox",
                shortName = "XBOX",
                releaseYear = 2001,
                manufacturer = "Microsoft",
                bio = "Microsoft's bold debut console that popularized built-in hard drives, Ethernet play, and iconic console shooters."
            ),
            folderAliases = setOf("xbox", "microsoftxbox", "microsoft-xbox", "ogxbox", "msxbox"),
            romExtensions = setOf("iso", "xiso", "cci", "xbe", "chd"),
            libretroSystemName = "Microsoft - Xbox",
            steamGridPlatformHint = "Xbox"
        ),
        ConsolePlatformSpec(
            info = ConsoleInfo(
                id = "xbox360",
                name = "Microsoft Xbox 360",
                shortName = "X360",
                releaseYear = 2005,
                manufacturer = "Microsoft",
                bio = "HD-era living-room powerhouse defined by Xbox Live, Achievements, and a landmark generation of action and RPG classics."
            ),
            folderAliases = setOf("xbox360", "xbox-360", "xbox_360", "microsoftxbox360", "microsoft-xbox-360", "x360"),
            romExtensions = setOf("iso", "xex", "god", "zar"),
            libretroSystemName = "Microsoft - Xbox 360",
            steamGridPlatformHint = "Xbox 360"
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
        private val SCREEN_SCRAPER_SYSTEM_IDS: Map<String, Int> = mapOf(
            "nes" to 3,
            "snes" to 4,
            "n64" to 14,
            "gc" to 13,
            "wii" to 16,
            "wiiu" to 18,
            "switch" to 225,
            "switch2" to 225,
            "gb" to 9,
            "gbc" to 10,
            "gba" to 12,
            "nds" to 15,
            "3ds" to 17,
            "psx" to 57,
            "ps2" to 58,
            "psp" to 61,
            "sms" to 2,
            "genesis" to 1,
            "saturn" to 22,
            "dreamcast" to 23,
            "arcade" to 75,
            "psvita" to 62,
            "ps3" to 59,
            "fds" to 106,
            "virtualboy" to 11,
            "pokemini" to 211,
            "gamegear" to 21,
            "segacd" to 20,
            "sega32x" to 19,
            "sg1000" to 109,
            "pcengine" to 31,
            "pcenginecd" to 114,
            "neogeo" to 142,
            "neogeocd" to 70,
            "ngp" to 25,
            "ngpc" to 82,
            "wonderswan" to 45,
            "wonderswancolor" to 46,
            "atari2600" to 26,
            "atari5200" to 40,
            "atari7800" to 41,
            "atarilynx" to 28,
            "atarijaguar" to 27,
            "colecovision" to 48,
            "intellivision" to 115,
            "3do" to 29,
            "msx" to 113,
            "c64" to 66,
            "amiga" to 64,
            "pico8" to 234,
            "dos" to 135,
            "scummvm" to 123,
            "windows" to 138,
            "xbox" to 32,
            "xbox360" to 33
        )

        fun screenScraperSystemIdFor(consoleId: String): Int? =
            SCREEN_SCRAPER_SYSTEM_IDS[consoleId.lowercase().removePrefix("romm_")]

        internal fun normalizeFolderKey(raw: String): String =
            raw.lowercase().replace(Regex("[^a-z0-9]"), "")
    }
}
