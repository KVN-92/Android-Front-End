package com.kvn92.arcds.data.remote.impl

import com.kvn92.arcds.core.system.EsdeNaming
import com.kvn92.arcds.data.model.ConsoleInfo
import com.kvn92.arcds.data.remote.ConsoleCatalog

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
 * Curated offline catalog implementing [ConsoleCatalog] for 55 retro and modern
 * handheld, home, arcade, and computer gaming systems.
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
                bio = "Debuting in 1983 as Japan's Famicom, Nintendo's 8-bit cartridge console revived the global living-room game market. It standardized the cross-shaped D-pad, crisp scrolling tile graphics, and five-channel chiptune sound. Super Mario Bros. 3, Zelda, and Metroid forged enduring genres prized by collectors for instant-booting pixel purity."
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
                bio = "Nintendo's 1990 16-bit flagship elevated home gaming with lush 256-color palettes and in-cartridge enhancement chips like Super FX. Its six-button shoulder controller, Mode 7 scaling, and eight-channel Sony wavetable audio set a golden-age benchmark. Collectors revere Chrono Trigger, Super Metroid, and A Link to the Past as timeless 2D masterworks."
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
                bio = "Arriving in 1996 with 64-bit Silicon Graphics hardware, Nintendo kept fast ROM cartridges for zero-load 3D worlds. Its trident controller pioneered precision analog thumbstick movement, Rumble Pak feedback, and built-in four-player ports. Super Mario 64 and Ocarina of Time wrote 3D gaming's grammar, earning lasting collector devotion."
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
                bio = "Nintendo's compact 2001 sixth-generation cube paired PowerPC Gekko silicon with fast 1.5 GB miniDVD optical discs. Dual-stage analog triggers, wireless WaveBird controllers, and crisp 480p output delivered effortless 60fps responsiveness. Collectors cherish Melee, Metroid Prime, and Wind Waker for fearless first-party artistry and unmatched ergonomics."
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
                bio = "Released in 2006, Nintendo's whisper-quiet seventh-generation console turned living rooms into social playgrounds while keeping native GameCube compatibility. Its infrared-tracked Wii Remote and Nunchuk made intuitive motion and pointer controls accessible to everyone. Super Mario Galaxy, Xenoblade, and Wii Sports headline a distinct library collectors love revisiting."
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
                bio = "Debuting in 2012 as Nintendo's first HD system, Wii U bridged eighth-generation living-room and portable play. Its low-latency touchscreen GamePad enabled instant off-TV streaming alongside asymmetric maps and local multiplayer. Collectors treasure its intimate first-party catalog where Mario Kart 8, Splatoon, and Breath of the Wild began."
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
                bio = "Unveiled in 2017 around custom Tegra silicon and flash game cards, Switch erased the wall between handheld and TV consoles. Detachable Joy-Con controllers, tabletop kickstand multiplayer, and instant dock handoff transformed modern play habits. Tears of the Kingdom, Mario Odyssey, and indie classics cement its beloved collector status."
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
                bio = "Launching in 2025, Switch 2 propels Nintendo's hybrid blueprint into the 4K DLSS and 120Hz HDR generation. Magnetic Joy-Con 2 controllers with optical mouse tracking and high-speed game cards modernize portable and docked play. Seamless backward compatibility alongside Mario Kart World and Donkey Kong Bananza makes it an instant collector centerpiece."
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
                bio = "Gunpei Yokoi's 1989 8-bit handheld turned interchangeable cartridge gaming into a worldwide pocket phenomenon. Its four-shade olive dot-matrix LCD, stereo chiptune audio, and Link Cable trading delivered 30-hour endurance anywhere. Tetris, Link's Awakening, and Pokémon Red and Blue fuel enduring collector love for its rugged DMG charm."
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
                bio = "Released in 1998, Game Boy Color doubled its 8-bit clock speed while keeping full backward compatibility with original cartridges. A crisp 56-color reflective TFT display and built-in infrared port brought jewel-toned clarity to pocket play. Pokémon Crystal, Zelda's Oracle duo, and translucent Atomic Purple shells keep collectors enchanted."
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
                bio = "Arriving in 2001 with 32-bit ARM silicon, GBA placed supercharged 16-bit artistry straight into coat pockets. Dedicated shoulder buttons, hardware sprite scaling, and dual Direct Sound channels unlocked deep console-grade action and strategy. Metroid Fusion, Aria of Sorrow, and Pokémon Emerald make it a pinnacle of 2D handheld collecting."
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
                bio = "Launched in 2004, Nintendo's dual-ARM clamshell became the best-selling handheld console in gaming history. Twin backlit screens, precision stylus touch, a built-in microphone, and wireless multiplayer reinvented portable genres overnight. Pokémon HeartGold, Chrono Trigger, and Ace Attorney shine brilliantly for collectors and modern dual-screen handhelds alike."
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
                bio = "Debuting in 2011, Nintendo 3DS brought shader-rich polygonal worlds to a pocketable dual-screen clamshell. Its glasses-free stereoscopic 3D top screen, smooth Circle Pad, and StreetPass wireless encounters created unmistakable magic. Collectors prize A Link Between Worlds, Fire Emblem Awakening, and its diorama-like portable charm."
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
                bio = "Sony's 1994 32-bit debut paired fast 3D polygon hardware with expansive 650 MB black-bottomed CD-ROM discs. DualShock twin-stick rumble controls, CD-quality audio, and Memory Cards propelled video games into cinematic mainstream culture. Final Fantasy VII, Metal Gear Solid, and Symphony of the Night anchor an iconic collector library."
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
                bio = "Unleashed in 2000 with 128-bit Emotion Engine power, PS2 doubled as millions of households' very first DVD player. Seamless PS1 backward compatibility, DualShock 2 ergonomics, and optical surround audio fueled over a decade of dominance. Shadow of the Colossus, San Andreas, and Silent Hill 2 crown gaming's deepest collector catalog."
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
                bio = "Sony's sleek 2004 handheld packed dual 333 MHz MIPS processors and encased 1.8 GB UMD optical discs into pocket form. Its vivid 16:9 widescreen display, analog nub, and XrossMediaBar delivered console-grade 3D gaming anywhere. Collectors adore its industrial elegance and peerless Monster Hunter, Final Fantasy, and JRPG lineup."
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
                bio = "Evolving from Japan's 1985 Mark III, Sega's Z80-powered 8-bit console ran both ROM cartridges and slim Sega Cards. Vivid 32-color simultaneous palettes, optional FM synthesis audio, and shutter-glass 3D hardware outshone contemporaries. Phantasy Star, Wonder Boy III, and iconic red-grid cases make it a European and Brazilian collector staple."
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
                bio = "Debuting in 1988 around a brisk Motorola 68000 CPU, Sega's 16-bit titan brought true arcade velocity home. Its gritty Yamaha YM2612 FM synthesizer, stereo headphone jack, and six-button pad defined rebellious 1990s attitude. Sonic 2, Streets of Rage 2, and sturdy clamshell cases remain collector essentials."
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
                bio = "Engineered in 1994 with dual SH-2 CPUs and twin video processors, Saturn ruled fifth-generation 2D precision alongside bold 3D worlds. Its RAM expansion cartridge slot, 32-channel Yamaha audio, and Model 2 six-button pad set fighting-game perfection. Panzer Dragoon Saga, Radiant Silvergun, and Japanese arcade imports make it collector royalty."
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
                bio = "Arriving in 1998 on arcade-sibling NAOMI architecture with 1 GB GD-ROM discs, Sega's final console stood years ahead of its era. Built-in online modem play, razor-sharp 480p VGA output, and screen-equipped VMU memory cards sparked wild invention. Shenmue, Jet Set Radio, and Soulcalibur cement its status as gaming's ultimate cult swan song."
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
                bio = "Spanning late-1970s discrete logic boards through CPS, System 16, and Neo Geo MVS cabinets, arcades led gaming's technological frontier. Microswitched joysticks, vivid low-lag CRTs, and booming FM stereo sound rewarded split-second mastery. From Pac-Man to Street Fighter III: 3rd Strike, collectors preserve coin-op history as pure pick-up-and-play craft."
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
                bio = "Sony's 2011 portable powerhouse paired quad-core ARM silicon with compact flash game cards years ahead of the curve. Its rich 5-inch OLED touchscreen, dual true analog sticks, and rear touch pad delivered uncompromising handheld precision. Persona 4 Golden, Gravity Rush, and boutique indie gems keep Vita fiercely prized by collectors."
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
                bio = "Launched in 2006 around the multi-core Cell Broadband Engine and 50 GB Blu-ray discs, PS3 ushered in 1080p home cinema gaming. Wireless DualShock 3 controllers and uncompressed 7.1 surround audio elevated seventh-generation storytelling. The Last of Us, Demon's Souls, and Metal Gear Solid 4 remain prized exclusives for physical collectors."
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
                bio = "Released across Japan in 1986, this Famicom expansion replaced costly ROM chips with rewritable 112 KB Quick Disk floppies. Retail Disk Writer kiosks and an extra wavetable audio channel unlocked deeper worlds and warmer soundtracks. Zelda, Metroid, and Castlevania debuted on its bright yellow disks, making it a treasured collector milestone."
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
                bio = "Debuting in 1995 on 32-bit RISC hardware, Virtual Boy stands as Nintendo's boldest tabletop stereoscopic experiment. Oscillating dual red-LED mirror arrays and symmetrical dual-D-pad grips projected razor-sharp parallax depth planes. Virtual Boy Wario Land and Jack Bros. headline a 22-game library coveted as a true collector oddity."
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
                bio = "Weighing just 70 grams at its 2001 launch, Pokémon Mini remains Nintendo's smallest interchangeable-cartridge handheld ever built. Its keychain shell packed force-feedback rumble, a shake accelerometer, real-time clock, and infrared multiplayer. Collectors covet its postage-stamp cartridges and snappy Pokémon Pinball Mini arcade charm."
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
                bio = "Sega's 1990 Z80 handheld challenged monochrome rivals by putting full-color Master System muscle into a landscape grip. Its backlit 4,096-color screen and optional TV Tuner turned portable play into a vivid showcase. Sonic Triple Trouble, Gunstar Heroes, and Defenders of Oasis shine brighter than ever for modern collectors."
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
                bio = "Docking with the Genesis in 1991, Sega CD introduced 500 MB optical discs and a faster 12.5 MHz co-processor. Hardware sprite scaling, rotation, and Red Book CD soundtracks brought sweeping cinematic ambition to 16-bit consoles. Sonic CD, Snatcher, and Lunar: Eternal Blue remain crown jewels for retro collectors."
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
                bio = "Slotting straight into the Genesis cartridge bay in 1994, Sega 32X added twin 32-bit Hitachi SH-2 RISC processors. It composited flat-shaded 3D polygons, 32,768 colors, and stereo PWM audio directly over 16-bit backgrounds. Virtua Racing Deluxe, Knuckles' Chaotix, and its 40-game run fascinate hardware collectors."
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
                bio = "Debuting in Japan on the exact July 1983 day as Nintendo's Famicom, SG-1000 marked Sega's entry into home consoles. Its Z80A CPU and TMS9918A video chip delivered brisk coin-op conversions on compact cartridges. Girl's Garden, Flicky, and Monaco GP make it a prized cornerstone of Sega collector history."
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
                bio = "Co-created by Hudson Soft and NEC in 1987, PC Engine paired a swift 8-bit CPU with dual 16-bit graphics chips. Credit-card-thin HuCards, turbo-fire pads, and punchy wavetable sound turned this tiny console into a shmup powerhouse. Blazing Lazers, Devil's Crush, and pocketable HuCards keep collectors captivated."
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
                bio = "Making history in 1988 as the first CD-ROM console add-on, PC Engine CD grew dramatically through System and Arcade Card upgrades. Streaming Red Book rock scores and voiced anime cutscenes transformed console storytelling overnight. Castlevania: Rondo of Blood, Ys Book I & II, and Lords of Thunder make it legendary among collectors."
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
                bio = "Unleashed in 1990 on identical MVS cabinet silicon, SNK's Neo Geo AES put uncompromised arcade hardware into living rooms. Massive multi-hundred-megabit cartridges, microswitched arcade sticks, and 15-channel Yamaha FM/ADPCM audio dazzled players. Metal Slug, King of Fighters '98, and Garou crown it the ultimate 1990s collector grail."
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
                bio = "Introduced in 1994, Neo Geo CD brought SNK's luxury arcade catalog onto affordable compact discs backed by 7 MB of RAM. It debuted the iconic clicky microswitched control pad alongside studio-rearranged Red Book CD soundtracks. Collectors prize The Last Blade, Neo Turf Masters, and exclusive gem Ironclad for lush audio polish."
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
                bio = "Launched in late 1998 across Japan and Europe, SNK's pocket debut ran crisp 16-bit Toshiba silicon with snap-in cartridges. Its eight-shade monochrome screen and clicky eight-way microswitched thumbstick nailed portable fighting inputs. King of Fighters R-1 and Samurai Shodown! make its brief run a tactile collector gem."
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
                bio = "Arriving in 1999, Neo Geo Pocket Color paired vibrant 146-color reflective visuals with 40-hour AA battery endurance. Its peerless clicky microswitched thumbstick and Dreamcast link support elevated portable fighters to tournament quality. SNK vs. Capcom, Card Fighters' Clash, and expressive chibi sprites earn universal collector adoration."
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
                bio = "Co-designed by Gunpei Yokoi's Koto studio for Bandai in 1999, WonderSwan packed 16-bit power into a featherweight frame. Dual X and Y directional clusters let games play horizontally or rotated vertically for 40 hours on one AA battery. Gunpey, Klonoa, and Yokoi's unmistakable industrial craft make it a cherished import collectible."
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
                bio = "Upgraded in late 2000—and perfected in the SwanCrystal—WonderSwan Color added a 241-color screen and expanded RAM while honoring monochrome carts. Signature dual-orientation button clusters supported both wide RPGs and tall vertical shooters effortlessly. Final Fantasy remakes and rare shmup Judgement Silversword thrill Japanese handheld collectors."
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
                bio = "Born in 1977 as the woodgrain Atari VCS, this 6507-powered icon ignited the interchangeable ROM cartridge revolution. Single-button CX40 joysticks, rotary paddles, and race-the-beam TIA graphics pushed early coders to astonishing feats. Pitfall!, Yars' Revenge, and painted cover art preserve its foundational collector mystique."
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
                bio = "Introduced in 1982, Atari 5200 adapted Atari's 8-bit home computer ANTIC and GTIA silicon into a bold living-room console. Analog 360-degree joysticks with keypad overlays, dedicated pause buttons, and four-channel POKEY audio elevated coin-op ports. Star Raiders, Missile Command, and Space Dungeon reward golden-age arcade collectors."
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
                bio = "Released nationwide in 1986, Atari 7800 ProSystem paired custom MARIA graphics silicon with native Atari 2600 cartridge compatibility. It pushed over a hundred moving sprites flicker-free alongside two-button controls and optional POKEY cartridge sound. Food Fight, Robotron: 2084, and thriving modern homebrew keep enthusiasts hooked."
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
                bio = "Engineered by Amiga veterans and launched in 1989, Atari Lynx debuted as the world's first backlit color handheld console. Twin 16-bit co-processors enabled hardware sprite scaling, eight-player ComLynx linking, and instant left-handed screen flipping. Chip's Challenge, California Games, and fearless portable power make it a collector favorite."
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
                bio = "Marketed boldly in 1993 as the first 64-bit home system, Atari Jaguar teamed custom Tom and Jerry RISC chips inside curved cartridges. Snap-in keypad controller overlays and Gouraud-shaded 3D engines powered wild mid-1990s experiments. Tempest 2000, Alien vs. Predator, and Rayman headline its rebellious cult legacy."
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
                bio = "Bursting onto shelves in 1982 with Z80A power, ColecoVision set a new graphical standard for second-generation consoles. Modular expansion hardware added trackballs, steering wheels, and even Atari 2600 cartridge playback. Near-arcade Donkey Kong, Zaxxon, and Venture conversions keep it beloved by vintage collectors."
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
                bio = "Launched by Mattel in 1979, Intellivision pioneered 16-bit microprocessor gaming before the 1980s even began. Gold-trimmed 16-direction control discs, keypad overlays, and Intellivoice speech synthesis unlocked deeper strategy and sports sims. Utopia, Astrosmash, and mid-century woodgrain styling give it enduring collector appeal."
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
                bio = "Introduced in 1993 across Panasonic, Sanyo, and GoldStar hardware, 3DO paired 32-bit ARM RISC power with double-speed CD-ROM media. Daisy-chained controllers with built-in headphone jacks ushered in texture-mapped 3D and multimedia spectacle. Star Control II, Road Rash, and Return Fire anchor its eclectic collector mystique."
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
                bio = "Spearheaded by ASCII and Microsoft in 1983, MSX unified 8-bit Z80 home computers around dual ROM cartridge slots and disks. MSX2's 256-color graphics and Konami SCC/FM sound cartridges elevated audiovisual craft across Japan, Europe, and Brazil. Metal Gear 2, Vampire Killer, and Snatcher make it sacred ground for collectors."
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
                bio = "Debuting in 1982, Commodore 64 became history's best-selling single home computer model across tapes, floppies, and cartridges. Hardware VIC-II sprites and the legendary three-voice analog/digital SID synthesizer defined 1980s computer gaming. Turrican II, The Last Ninja 2, and a vibrant demoscene keep collectors captivated today."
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
                bio = "Unveiled in 1985 and immortalized by the Amiga 500, Commodore's 16/32-bit marvel outpaced contemporary consoles for years. Custom Agnus, Denise, and Paula co-processors delivered silky blitter scrolling, copper gradients, and four-channel stereo tracker music. Monkey Island, Lemmings, and luminous European pixel art make it a collector treasure."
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
                bio = "Created by Lexaloffle in 2015, PICO-8 is an affectionate 8-bit fantasy console packing entire games inside 32 KB PNG image cartridges. Its cozy 128×128 display, curated 16-color palette, and built-in chiptune tracker spark boundless indie creativity. From Celeste Classic to pocket roguelikes, handheld fans adore its instant shareable magic."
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
                bio = "Spanning 1981 8088 PCs to mid-1990s Pentium towers, MS-DOS presided over PC gaming's most inventive frontier. Evolving through VGA pixel art, Sound Blaster audio, Roland MT-32 MIDI, and early 3D acceleration, it birthed whole genres. Doom, Fallout, and Civilization make big-box DOS classics endlessly rewarding to preserve."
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
                bio = "Founded in 2001, ScummVM natively re-implements classic graphic adventure and RPG engines using original game data files. Touch-ready cursor controls, dynamic iMUSE and MT-32 audio emulation, and crisp scaling revitalize hand-painted worlds. Day of the Tentacle, Broken Sword, and Blade Runner shine timelessly for portable collectors."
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
                bio = "Stretching from Windows 95 DirectX classics to modern indie hits, this shelf brings x86 PC gaming onto ARM handhelds. Vulkan translation layers, XInput controller mapping, and container profiles unlock desktop libraries away from a desk. Half-Life 2, Hollow Knight, and Diablo II unite seamlessly alongside classic console archives."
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
                bio = "Microsoft entered console gaming in 2001 with Pentium III and custom GeForce muscle outclassing sixth-generation rivals. A built-in hard drive, broadband Ethernet for Xbox Live, and dual-trigger Controller S reshaped modern console design. Halo, Ninja Gaiden Black, and Jet Set Radio Future cement its LAN-party collector legend."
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
                bio = "Kickstarting the HD console era in 2005, Xbox 360 paired tri-core PowerPC silicon with unified-shader ATI graphics. Its benchmark wireless controller, Xbox Live party chat, Arcade indies, and Gamerscore Achievements became industry standards. Halo 3, Mass Effect 2, and Forza Horizon headline a celebrated seventh-generation collector shelf."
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
        private val SHARED_INSTANCE: BuiltInConsoleCatalog by lazy { BuiltInConsoleCatalog() }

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

        private val TOP_THREE_GAMES_BY_CONSOLE_ID: Map<String, List<CuratedConsoleGame>> = mapOf(
            "nes" to listOf(
                CuratedConsoleGame("Super Mario Bros. 3", 1988, "Platformer"),
                CuratedConsoleGame("The Legend of Zelda", 1986, "Action-Adventure"),
                CuratedConsoleGame("Metroid", 1986, "Action-Adventure")
            ),
            "snes" to listOf(
                CuratedConsoleGame("Chrono Trigger", 1995, "RPG"),
                CuratedConsoleGame("Super Metroid", 1994, "Action-Adventure"),
                CuratedConsoleGame("The Legend of Zelda: A Link to the Past", 1991, "Action-Adventure")
            ),
            "n64" to listOf(
                CuratedConsoleGame("The Legend of Zelda: Ocarina of Time", 1998, "Action-Adventure"),
                CuratedConsoleGame("Super Mario 64", 1996, "Platformer"),
                CuratedConsoleGame("GoldenEye 007", 1997, "FPS")
            ),
            "gc" to listOf(
                CuratedConsoleGame("Metroid Prime", 2002, "Action-Adventure"),
                CuratedConsoleGame("Super Smash Bros. Melee", 2001, "Fighting"),
                CuratedConsoleGame("The Legend of Zelda: The Wind Waker", 2002, "Action-Adventure")
            ),
            "wii" to listOf(
                CuratedConsoleGame("Super Mario Galaxy", 2007, "Platformer"),
                CuratedConsoleGame("Super Mario Galaxy 2", 2010, "Platformer"),
                CuratedConsoleGame("Xenoblade Chronicles", 2010, "RPG")
            ),
            "wiiu" to listOf(
                CuratedConsoleGame("The Legend of Zelda: Breath of the Wild", 2017, "Action-Adventure"),
                CuratedConsoleGame("Mario Kart 8", 2014, "Racing"),
                CuratedConsoleGame("Super Mario 3D World", 2013, "Platformer")
            ),
            "switch" to listOf(
                CuratedConsoleGame("The Legend of Zelda: Tears of the Kingdom", 2023, "Action-Adventure"),
                CuratedConsoleGame("Super Mario Odyssey", 2017, "Platformer"),
                CuratedConsoleGame("Super Smash Bros. Ultimate", 2018, "Fighting")
            ),
            "switch2" to listOf(
                CuratedConsoleGame("Mario Kart World", 2025, "Racing"),
                CuratedConsoleGame("Donkey Kong Bananza", 2025, "Platformer"),
                CuratedConsoleGame("Metroid Prime 4: Beyond", 2025, "Action-Adventure")
            ),
            "gb" to listOf(
                CuratedConsoleGame("Tetris", 1989, "Puzzle"),
                CuratedConsoleGame("The Legend of Zelda: Link's Awakening", 1993, "Action-Adventure"),
                CuratedConsoleGame("Pokemon Red", 1996, "RPG")
            ),
            "gbc" to listOf(
                CuratedConsoleGame("Pokemon Crystal", 2000, "RPG"),
                CuratedConsoleGame("The Legend of Zelda: Oracle of Ages", 2001, "Action-Adventure"),
                CuratedConsoleGame("Shantae", 2002, "Platformer")
            ),
            "gba" to listOf(
                CuratedConsoleGame("Metroid Fusion", 2002, "Action-Adventure"),
                CuratedConsoleGame("Advance Wars", 2001, "Strategy"),
                CuratedConsoleGame("Pokemon Emerald", 2004, "RPG")
            ),
            "nds" to listOf(
                CuratedConsoleGame("Pokemon HeartGold", 2009, "RPG"),
                CuratedConsoleGame("Mario Kart DS", 2005, "Racing"),
                CuratedConsoleGame("Phoenix Wright: Ace Attorney", 2005, "Adventure")
            ),
            "3ds" to listOf(
                CuratedConsoleGame("The Legend of Zelda: A Link Between Worlds", 2013, "Action-Adventure"),
                CuratedConsoleGame("Fire Emblem Awakening", 2012, "Strategy RPG"),
                CuratedConsoleGame("Super Mario 3D Land", 2011, "Platformer")
            ),
            "psx" to listOf(
                CuratedConsoleGame("Castlevania: Symphony of the Night", 1997, "Action-Adventure"),
                CuratedConsoleGame("Metal Gear Solid", 1998, "Stealth"),
                CuratedConsoleGame("Final Fantasy VII", 1997, "RPG")
            ),
            "ps2" to listOf(
                CuratedConsoleGame("Shadow of the Colossus", 2005, "Action-Adventure"),
                CuratedConsoleGame("Metal Gear Solid 3: Snake Eater", 2004, "Stealth"),
                CuratedConsoleGame("Persona 4", 2008, "RPG")
            ),
            "psp" to listOf(
                CuratedConsoleGame("God of War: Ghost of Sparta", 2010, "Action"),
                CuratedConsoleGame("Persona 3 Portable", 2009, "RPG"),
                CuratedConsoleGame("Metal Gear Solid: Peace Walker", 2010, "Stealth")
            ),
            "sms" to listOf(
                CuratedConsoleGame("Phantasy Star", 1987, "RPG"),
                CuratedConsoleGame("Wonder Boy III: The Dragon's Trap", 1989, "Action-Adventure"),
                CuratedConsoleGame("Alex Kidd in Miracle World", 1986, "Platformer")
            ),
            "genesis" to listOf(
                CuratedConsoleGame("Sonic the Hedgehog 2", 1992, "Platformer"),
                CuratedConsoleGame("Streets of Rage 2", 1992, "Beat 'em Up"),
                CuratedConsoleGame("Gunstar Heroes", 1993, "Run and Gun")
            ),
            "saturn" to listOf(
                CuratedConsoleGame("Panzer Dragoon Saga", 1998, "RPG"),
                CuratedConsoleGame("Radiant Silvergun", 1998, "Shoot 'em Up"),
                CuratedConsoleGame("NiGHTS into Dreams...", 1996, "Action")
            ),
            "dreamcast" to listOf(
                CuratedConsoleGame("Jet Set Radio", 2000, "Action"),
                CuratedConsoleGame("Shenmue", 1999, "Adventure"),
                CuratedConsoleGame("Soulcalibur", 1999, "Fighting")
            ),
            "arcade" to listOf(
                CuratedConsoleGame("Street Fighter II Turbo", 1992, "Fighting"),
                CuratedConsoleGame("Metal Slug X", 1999, "Run and Gun"),
                CuratedConsoleGame("Pac-Man", 1980, "Maze")
            ),
            "psvita" to listOf(
                CuratedConsoleGame("Persona 4 Golden", 2012, "RPG"),
                CuratedConsoleGame("Gravity Rush", 2012, "Action-Adventure"),
                CuratedConsoleGame("Tearaway", 2013, "Platformer")
            ),
            "ps3" to listOf(
                CuratedConsoleGame("The Last of Us", 2013, "Action-Adventure"),
                CuratedConsoleGame("Demon's Souls", 2009, "Action RPG"),
                CuratedConsoleGame("Uncharted 2: Among Thieves", 2009, "Action-Adventure")
            ),
            "fds" to listOf(
                CuratedConsoleGame("The Legend of Zelda", 1986, "Action-Adventure"),
                CuratedConsoleGame("Metroid", 1986, "Action-Adventure"),
                CuratedConsoleGame("Castlevania", 1986, "Action")
            ),
            "virtualboy" to listOf(
                CuratedConsoleGame("Virtual Boy Wario Land", 1995, "Platformer"),
                CuratedConsoleGame("Teleroboxer", 1995, "Fighting"),
                CuratedConsoleGame("Red Alarm", 1995, "Shooter")
            ),
            "pokemini" to listOf(
                CuratedConsoleGame("Pokemon Pinball mini", 2001, "Pinball"),
                CuratedConsoleGame("Pokemon Puzzle Collection", 2001, "Puzzle"),
                CuratedConsoleGame("Pokemon Tetris", 2002, "Puzzle")
            ),
            "gamegear" to listOf(
                CuratedConsoleGame("Sonic the Hedgehog: Triple Trouble", 1994, "Platformer"),
                CuratedConsoleGame("Shinobi II: The Silent Fury", 1992, "Action"),
                CuratedConsoleGame("Defenders of Oasis", 1992, "RPG")
            ),
            "segacd" to listOf(
                CuratedConsoleGame("Sonic CD", 1993, "Platformer"),
                CuratedConsoleGame("Lunar: Eternal Blue", 1994, "RPG"),
                CuratedConsoleGame("Snatcher", 1994, "Adventure")
            ),
            "sega32x" to listOf(
                CuratedConsoleGame("Knuckles' Chaotix", 1995, "Platformer"),
                CuratedConsoleGame("Virtua Fighter", 1994, "Fighting"),
                CuratedConsoleGame("Star Wars Arcade", 1994, "Shooter")
            ),
            "sg1000" to listOf(
                CuratedConsoleGame("Girl's Garden", 1984, "Action"),
                CuratedConsoleGame("Flicky", 1984, "Platformer"),
                CuratedConsoleGame("Star Jacker", 1983, "Shooter")
            ),
            "pcengine" to listOf(
                CuratedConsoleGame("Bonk's Adventure", 1989, "Platformer"),
                CuratedConsoleGame("Blazing Lazers", 1989, "Shoot 'em Up"),
                CuratedConsoleGame("Neutopia", 1989, "Action-Adventure")
            ),
            "pcenginecd" to listOf(
                CuratedConsoleGame("Castlevania: Rondo of Blood", 1993, "Action"),
                CuratedConsoleGame("Ys Book I & II", 1989, "Action RPG"),
                CuratedConsoleGame("Lords of Thunder", 1993, "Shoot 'em Up")
            ),
            "neogeo" to listOf(
                CuratedConsoleGame("Metal Slug 3", 2000, "Run and Gun"),
                CuratedConsoleGame("The King of Fighters '98", 1998, "Fighting"),
                CuratedConsoleGame("Garou: Mark of the Wolves", 1999, "Fighting")
            ),
            "neogeocd" to listOf(
                CuratedConsoleGame("Samurai Shodown II", 1994, "Fighting"),
                CuratedConsoleGame("Metal Slug", 1996, "Run and Gun"),
                CuratedConsoleGame("Pulstar", 1995, "Shoot 'em Up")
            ),
            "ngp" to listOf(
                CuratedConsoleGame("King of Fighters R-1", 1998, "Fighting"),
                CuratedConsoleGame("Samurai Shodown!", 1998, "Fighting"),
                CuratedConsoleGame("Neo Turf Masters", 1999, "Sports")
            ),
            "ngpc" to listOf(
                CuratedConsoleGame("SNK vs. Capcom: Match of the Millennium", 1999, "Fighting"),
                CuratedConsoleGame("Metal Slug: 1st Mission", 1999, "Action"),
                CuratedConsoleGame("Card Fighters' Clash", 1999, "Card")
            ),
            "wonderswan" to listOf(
                CuratedConsoleGame("Klonoa: Moonlight Museum", 1999, "Platformer"),
                CuratedConsoleGame("Meteos", 2000, "Puzzle"),
                CuratedConsoleGame("Gunpey", 1999, "Puzzle")
            ),
            "wonderswancolor" to listOf(
                CuratedConsoleGame("Final Fantasy IV", 2002, "RPG"),
                CuratedConsoleGame("Judgement Silversword", 2004, "Shoot 'em Up"),
                CuratedConsoleGame("Golden Axe", 2002, "Beat 'em Up")
            ),
            "atari2600" to listOf(
                CuratedConsoleGame("Pitfall!", 1982, "Platformer"),
                CuratedConsoleGame("Yars' Revenge", 1982, "Shooter"),
                CuratedConsoleGame("Adventure", 1980, "Action-Adventure")
            ),
            "atari5200" to listOf(
                CuratedConsoleGame("Star Raiders", 1982, "Space Sim"),
                CuratedConsoleGame("Centipede", 1982, "Shooter"),
                CuratedConsoleGame("Pac-Man", 1982, "Maze")
            ),
            "atari7800" to listOf(
                CuratedConsoleGame("Ms. Pac-Man", 1986, "Maze"),
                CuratedConsoleGame("Food Fight", 1986, "Action"),
                CuratedConsoleGame("Ballblazer", 1987, "Sports")
            ),
            "atarilynx" to listOf(
                CuratedConsoleGame("California Games", 1989, "Sports"),
                CuratedConsoleGame("Chip's Challenge", 1989, "Puzzle"),
                CuratedConsoleGame("Klax", 1990, "Puzzle")
            ),
            "atarijaguar" to listOf(
                CuratedConsoleGame("Tempest 2000", 1994, "Shooter"),
                CuratedConsoleGame("Alien vs Predator", 1994, "FPS"),
                CuratedConsoleGame("Rayman", 1995, "Platformer")
            ),
            "colecovision" to listOf(
                CuratedConsoleGame("Donkey Kong", 1982, "Platformer"),
                CuratedConsoleGame("Zaxxon", 1982, "Shooter"),
                CuratedConsoleGame("Montezuma's Revenge", 1984, "Platformer")
            ),
            "intellivision" to listOf(
                CuratedConsoleGame("Advanced Dungeons & Dragons", 1982, "Action-Adventure"),
                CuratedConsoleGame("Astrosmash", 1981, "Shooter"),
                CuratedConsoleGame("Burgertime", 1982, "Arcade")
            ),
            "3do" to listOf(
                CuratedConsoleGame("Road Rash", 1994, "Racing"),
                CuratedConsoleGame("Star Control II", 1994, "Adventure"),
                CuratedConsoleGame("The Need for Speed", 1994, "Racing")
            ),
            "msx" to listOf(
                CuratedConsoleGame("Metal Gear 2: Solid Snake", 1990, "Stealth"),
                CuratedConsoleGame("Gradius 2", 1987, "Shoot 'em Up"),
                CuratedConsoleGame("Vampire Killer", 1986, "Action")
            ),
            "c64" to listOf(
                CuratedConsoleGame("Impossible Mission", 1984, "Action"),
                CuratedConsoleGame("The Last Ninja", 1987, "Action-Adventure"),
                CuratedConsoleGame("Bubble Bobble", 1987, "Platformer")
            ),
            "amiga" to listOf(
                CuratedConsoleGame("Another World", 1991, "Action-Adventure"),
                CuratedConsoleGame("Sensible World of Soccer", 1994, "Sports"),
                CuratedConsoleGame("Turrican II", 1991, "Run and Gun")
            ),
            "pico8" to listOf(
                CuratedConsoleGame("Celeste Classic", 2015, "Platformer"),
                CuratedConsoleGame("Pico Driller", 2018, "Puzzle"),
                CuratedConsoleGame("Slipways", 2017, "Strategy")
            ),
            "dos" to listOf(
                CuratedConsoleGame("Doom", 1993, "FPS"),
                CuratedConsoleGame("Duke Nukem 3D", 1996, "FPS"),
                CuratedConsoleGame("Commander Keen 4", 1991, "Platformer")
            ),
            "scummvm" to listOf(
                CuratedConsoleGame("The Secret of Monkey Island", 1990, "Adventure"),
                CuratedConsoleGame("Day of the Tentacle", 1993, "Adventure"),
                CuratedConsoleGame("Indiana Jones and the Fate of Atlantis", 1992, "Adventure")
            ),
            "windows" to listOf(
                CuratedConsoleGame("Half-Life 2", 2004, "FPS"),
                CuratedConsoleGame("Portal 2", 2011, "Puzzle"),
                CuratedConsoleGame("Baldur's Gate II", 2000, "RPG")
            ),
            "xbox" to listOf(
                CuratedConsoleGame("Halo: Combat Evolved", 2001, "FPS"),
                CuratedConsoleGame("Ninja Gaiden Black", 2005, "Action"),
                CuratedConsoleGame("Star Wars: Knights of the Old Republic", 2003, "RPG")
            ),
            "xbox360" to listOf(
                CuratedConsoleGame("Halo 3", 2007, "FPS"),
                CuratedConsoleGame("Mass Effect 2", 2010, "Action RPG"),
                CuratedConsoleGame("Forza Horizon", 2012, "Racing")
            )
        )

        /**
         * Returns the 3 curated iconic defining games for a real console ID or alias (supports `romm_` prefix).
         */
        fun bestGamesFor(consoleId: String?): List<CuratedConsoleGame> {
            val raw = consoleId?.trim()?.lowercase()?.removePrefix("romm_").orEmpty()
            if (raw.isEmpty()) return emptyList()
            val resolvedId = (SHARED_INSTANCE.getSpecById(raw) ?: SHARED_INSTANCE.findByFolderName(raw))
                ?.info
                ?.id
                ?: raw
            return TOP_THREE_GAMES_BY_CONSOLE_ID[resolvedId].orEmpty()
        }

        /**
         * Resolves the concise 3-sentence (~45-word) collector synopsis for a known console ID/alias,
         * automatically upgrading legacy 1-sentence Room bios, generic RomM sync placeholders,
         * or verbose multi-paragraph/4-sentence cached bios while preserving custom descriptions.
         */
        fun catalogSynopsisFor(consoleId: String?): String? {
            val raw = consoleId?.trim()?.lowercase()?.removePrefix("romm_").orEmpty()
            if (raw.isEmpty()) return null
            return (SHARED_INSTANCE.getSpecById(raw) ?: SHARED_INSTANCE.findByFolderName(raw))
                ?.info
                ?.bio
                ?.takeIf { it.isNotBlank() }
        }

        fun resolveRichSynopsis(consoleId: String?, storedBio: String?): String? {
            val trimmedStored = storedBio?.trim().orEmpty()
            val catalogBio = catalogSynopsisFor(consoleId)
            if (catalogBio != null) {
                val isGenericRommPlaceholder = trimmedStored.startsWith(
                    "Platform synced from your RomM",
                    ignoreCase = true
                )
                if (
                    trimmedStored.isEmpty() ||
                    isGenericRommPlaceholder ||
                    trimmedStored.length < 150 ||
                    trimmedStored.length > 380
                ) {
                    return catalogBio
                }
            }
            return trimmedStored.takeIf { it.isNotEmpty() } ?: catalogBio
        }

        internal fun normalizeFolderKey(raw: String): String =
            raw.lowercase().replace(Regex("[^a-z0-9]"), "")
    }
}

/**
 * Curated defining game entry shown inside Console Metadata's Top 3 Best Games row.
 */
@androidx.compose.runtime.Immutable
data class CuratedConsoleGame(
    val title: String,
    val releaseYear: Int,
    val genre: String
)
