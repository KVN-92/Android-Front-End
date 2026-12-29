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
                bio = "Launched in 1983 as the Famicom and redesigned for global living rooms, Nintendo's 8-bit Ricoh 2A03 cartridge system revived the home console market. It standardized the cross-shaped D-pad, responsive two-button layout, and unmistakable five-channel chiptune audio. Landmark releases like Super Mario Bros. 3, The Legend of Zelda, Metroid, and Mega Man 2 codified modern action and adventure design. Collectors prize its instant-booting cartridges and foundational pixel-art craftsmanship."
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
                bio = "Nintendo's 1990 16-bit cartridge flagship paired custom Ricoh 5A22 graphics with enhancement chips like Super FX inside ROM paks. Its six-button shoulder controller, Mode 7 background scaling, and Sony SPC700 eight-channel wavetable audio set a new audiovisual benchmark. Super Metroid, Chrono Trigger, A Link to the Past, and Super Mario World remain golden-age masterpieces. Revered by enthusiasts as the pinnacle of 2D sprite artistry and JRPG storytelling."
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
                bio = "Debuting in 1996 with a 64-bit NEC VR4300 processor and Silicon Graphics Reality Coprocessor, Nintendo retained high-speed ROM cartridges for zero-load 3D worlds. Its trident controller introduced precision analog thumbstick movement, the Z-trigger, Rumble Pak force feedback, and built-in four-player ports. Super Mario 64, Ocarina of Time, GoldenEye 007, and Mario Kart 64 wrote the grammar of 3D camera control and couch multiplayer. Collectors cherish its rugged hardware and unmistakable low-poly charm."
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
                bio = "Arriving in 2001, this compact sixth-generation cube packed an IBM PowerPC Gekko CPU, ATI Flipper GPU, and fast 1.5 GB miniDVD optical discs. Its sculpted controller paired dual-stage analog triggers, an octagonal-gated thumbstick, and wireless WaveBird freedom with crisp 480p progressive output. Super Smash Bros. Melee, Metroid Prime, The Wind Waker, and Resident Evil 4 showcase its silky 60fps arcade pedigree. Beloved today for bold first-party experimentation and timeless controller ergonomics."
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
                bio = "Released in 2006 with PowerPC Broadway silicon and full-size optical discs, Wii retained native GameCube ports inside a whisper-quiet living-room frame. The infrared-tracked Wii Remote and Nunchuk transformed spatial motion and pointer controls into an effortless language for all ages. Super Mario Galaxy, Twilight Princess, Xenoblade Chronicles, and Wii Sports headline a catalog balancing casual phenomenon with deep core adventures. Collectors value its inventive peripherals and unmatched family-room appeal."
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
                bio = "Nintendo's first HD console arrived in 2012 running tri-core Espresso hardware, Radeon Latte graphics, and smooth-edged 25 GB optical discs. Its signature Wii U GamePad streamed low-latency 480p off-TV play while enabling asymmetric touchscreen maps and inventory management. Breath of the Wild, Mario Kart 8, Splatoon, and Super Mario 3D World debuted here with radiant HD color and orchestral polish. Enthusiasts treasure its intimate library and pivotal role bridging home and portable play."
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
                bio = "Unveiled in 2017 around custom NVIDIA Tegra X1 silicon and compact flash game cards, Switch erased the divide between handheld and TV consoles. Detachable Joy-Con controllers with HD Rumble, tabletop kickstand multiplayer, and instant dock handoff reshaped modern gaming habits. Tears of the Kingdom, Super Mario Odyssey, Animal Crossing: New Horizons, and Metroid Dread anchor a historic first-party and indie catalog. Celebrated worldwide for uniting Nintendo's portable and home creative teams."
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
                bio = "Launched in 2025 with custom NVIDIA Ampere graphics, DLSS upscaling, and high-speed red flash game cards, Switch 2 elevates hybrid gaming into the 4K era. Its 7.9-inch 1080p 120Hz HDR display, magnetic Joy-Con 2 controllers with optical mouse mode, and 3D spatial audio modernize every interaction. Mario Kart World, Donkey Kong Bananza, Metroid Prime 4: Beyond, and upgraded Switch editions lead its generational leap. Prized for seamless backward compatibility and refined portable power."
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
                bio = "Designed by Gunpei Yokoi in 1989 around an 8-bit Sharp LR35902 CPU and compact ROM cartridges, Game Boy made handheld gaming a global pastime. Its reflective four-shade olive dot-matrix LCD, stereo four-channel chiptune headphone jack, and Link Cable trading prioritized rugged 30-hour battery life. Tetris, Link's Awakening, Super Mario Land 2, and Pokémon Red and Blue proved brilliance thrives within minimalist constraints. Collectors adore its indestructible DMG shell and iconic chiptune legacy."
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
                bio = "Released in 1998, Game Boy Color doubled its 8-bit processor clock speed and expanded RAM while honoring existing Game Boy cartridges. Its crisp 56-color reflective TFT screen and built-in infrared communication port delivered jewel-like clarity in sunlit pocket play. Pokémon Crystal, Zelda: Oracle of Ages and Seasons, Shantae, and Metal Gear Solid showcase remarkable late-8-bit ambition. Translucent Atomic Purple shells and vibrant pixel palettes keep it a collector centerpiece."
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
                bio = "Debuting in 2001 with a 32-bit ARM7TDMI processor and half-height ROM cartridges, GBA put supercharged 16-bit artistry into coat pockets. Dedicated L and R shoulder buttons, multi-layer affine sprite scaling, and dual Direct Sound audio channels unlocked deep console-style mechanics. Metroid Fusion, Castlevania: Aria of Sorrow, Advance Wars, and Pokémon Emerald headline a golden age of 2D craftsmanship. Collectors revere its expressive pixel art and timeless GBA SP clamshell evolution."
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
                bio = "Arriving in 2004 with dual ARM processors and compact flash game cards, Nintendo DS became the best-selling handheld in gaming history. Its hinged clamshell paired twin backlit LCDs, a resistive stylus touchscreen, built-in microphone, and local PictoChat wireless play. Mario Kart DS, Pokémon HeartGold and SoulSilver, Chrono Trigger, and Ace Attorney reimagined portable genres across stacked screens. Its vertical dual-display layout feels right at home on modern clamshell handhelds."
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
                bio = "Launched in 2011 with dual-core ARM11 silicon, PICA200 shaders, and high-capacity 3DS game cards, this handheld brought rich polygonal worlds to dual screens. A glasses-free parallax-barrier 3D widescreen top display, smooth analog Circle Pad, gyroscope, and StreetPass wireless encounters set it apart. A Link Between Worlds, Super Mario 3D Land, Fire Emblem Awakening, and Animal Crossing: New Leaf define its celebrated library. Beloved for tactile menus, diorama depth, and deep RPG longevity."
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
                bio = "Sony's 1994 32-bit debut paired a MIPS R3000A CPU and Geometry Transformation Engine with affordable 650 MB black-bottomed CD-ROM discs. The DualShock controller standardized twin analog sticks and dual rumble motors alongside 24-channel ADPCM Red Book audio and removable Memory Cards. Final Fantasy VII, Metal Gear Solid, Castlevania: Symphony of the Night, and Gran Turismo transformed games into cinematic mainstream culture. Collectors celebrate its iconic boot chime, jewel cases, and fearless creative risk-taking."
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
                bio = "Unleashed in 2000 around the 128-bit Emotion Engine, Graphics Synthesizer, and 4.7 GB DVD-ROM drive, PS2 doubled as millions of homes' first DVD player. Pressure-sensitive DualShock 2 buttons, optical Dolby Digital surround audio, and seamless PS1 backward compatibility fueled unprecedented longevity. Shadow of the Colossus, Grand Theft Auto: San Andreas, Metal Gear Solid 3, and Silent Hill 2 anchor history's deepest console catalog. Over 160 million units sold cement its untouchable collector stature."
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
                bio = "Sony's 2004 handheld marvel squeezed twin 333 MHz MIPS processors and encased 1.8 GB Universal Media Discs into a glossy pocket cinema. Its vivid 4.3-inch 16:9 widescreen LCD, sliding analog nub, and XrossMediaBar interface delivered sixth-generation 3D fidelity on the move. Crisis Core: Final Fantasy VII, Monster Hunter Freedom Unite, God of War: Chains of Olympus, and Lumines showcase its range. Collectors prize its industrial design and unmatched portable JRPG catalog."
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
                bio = "Evolving from Japan's Mark III in 1985, Sega's Z80-powered 8-bit console accepted both standard ROM cartridges and credit-card-thin Sega Cards. Superior 32-color simultaneous palettes, optional YM2413 FM synthesis audio, and shutter-glass SegaScope 3-D set its hardware apart. Phantasy Star, Alex Kidd in Miracle World, Wonder Boy III: The Dragon's Trap, and R-Type shine with punchy arcade color. Revered across Europe and Brazil, its crisp red-grid box art thrills collectors."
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
                bio = "Debuting in 1988 with a brisk 7.67 MHz Motorola 68000 CPU and Z80 co-processor, Sega's 16-bit cartridge titan brought coin-op velocity home. Its gritty Yamaha YM2612 six-channel FM synthesizer, front headphone volume slider, and six-button arcade pad defined 1990s attitude. Sonic the Hedgehog 2, Streets of Rage 2, Gunstar Heroes, and Phantasy Star IV showcase blistering parallax speed and basslines. Collectors love its clamshell cases and uncompromising arcade spirit."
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
                bio = "Engineered in 1994 around dual Hitachi SH-2 RISC CPUs, dual VDP graphics processors, and CD-ROM media, Saturn dominated 2D arcade precision while forging bold 3D worlds. Its RAM expansion cartridge slot, 32-channel Yamaha SCSP sound chip, and sublime Model 2 six-button fight pad remain legendary. Panzer Dragoon Saga, Radiant Silvergun, NiGHTS into Dreams, and Castlevania: Nocturne in the Moonlight headline an elite library. Collectors revere its import exclusives and peerless fighting conversions."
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
                bio = "Launched in 1998 on NAOMI-sibling Hitachi SH-4 and PowerVR2 hardware with 1 GB GD-ROM discs, Sega's final home console arrived years ahead of its time. Built-in online modem play, crisp 480p VGA output, and LCD-equipped Visual Memory Units turned every controller into a miniature screen. Shenmue, Jet Set Radio, Soulcalibur, and Crazy Taxi radiate unmistakable blue-sky creativity and arcade exuberance. Cherished by collectors as gaming's boldest cult swan song."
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
                bio = "Spanning late-1970s discrete logic boards through Capcom CPS, Sega System 16, and Neo Geo MVS ROM hardware, coin-op cabinets pushed custom silicon far beyond contemporaneous home consoles. Sanwa and Seimitsu microswitched joysticks, bright low-persistence CRT monitors, and booming stereo FM synthesis rewarded split-second mastery. Street Fighter III: 3rd Strike, Pac-Man, OutRun, and Metal Slug X represent decades of quarter-munching brilliance. Collectors celebrate arcade preservation as the purest expression of pick-up-and-play game design."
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
                bio = "Sony's 2011 portable flagship paired quad-core ARM Cortex-A9 processing and SGX543MP4 graphics with compact flash PlayStation Vita game cards. Its dazzling 5-inch OLED touchscreen on PCH-1000 models, dual true analog sticks, and rear capacitive touch pad felt generations ahead. Persona 4 Golden, Gravity Rush, Tearaway, and Uncharted: Golden Abyss highlight an intimate yet devoted library. Handheld collectors prize its boutique JRPGs, indie gems, and jewel-like build quality."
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
                bio = "Introduced in 2006 around the asymmetric multi-SPU Cell Broadband Engine, RSX Reality Synthesizer, and high-capacity 50 GB Blu-ray discs, PS3 ushered in true 1080p HD home cinema. Wireless Bluetooth DualShock 3 controllers with Sixaxis motion sensing and uncompressed 7.1 LPCM surround sound elevated blockbuster presentation. The Last of Us, Demon's Souls, Uncharted 2: Among Thieves, and Metal Gear Solid 4 defined seventh-generation ambition. Collectors value its exclusive masterworks and enduring Blu-ray craftsmanship."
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
                bio = "Released across Japan in 1986, this RAM-equipped Famicom peripheral swapped costly ROM chips for rewritable 112 KB Quick Disk magnetic floppies. It expanded Famicom audio with a rich wavetable modulation channel while letting players rewrite new games at retail Disk Writer kiosks. The Legend of Zelda, Metroid, Castlevania, and Super Mario Bros.: The Lost Levels all premiered on its bright yellow disks. Collectors treasure its rich audio warmth and pioneering save-file heritage."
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
                bio = "Conceived in 1995 around a 32-bit NEC V810 RISC processor and ROM cartridges, Virtual Boy remains Nintendo's most eccentric tabletop experiment. Oscillating dual red-LED mirror arrays projected razor-sharp true stereoscopic 3D depth paired with symmetrical dual-D-pad grips. Virtual Boy Wario Land, Jack Bros., Red Alarm, and Mario's Tennis prove how inventively developers used layered depth planes. Its tiny 22-game catalog makes it an endlessly fascinating collector oddity."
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
                bio = "Weighing just 70 grams upon its 2001 debut, Pokémon Mini remains Nintendo's smallest interchangeable-cartridge handheld ever built. Despite keychain dimensions, it packed an internal rumble motor, shock accelerometer for shake controls, real-time clock, and infrared multiplayer. Pokémon Pinball Mini, Pokémon Puzzle Collection, Zany Cards, and Pikachu's Rocket Start deliver snappy arcade thrills in seconds. Collectors covet its jewel-tiny cartridges and charming hardware ingenuity."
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
                bio = "Launched in 1990 with Z80 Master System heritage and compact ROM cartridges, Game Gear challenged monochrome rivals with unabashed portable color. Its fluorescent-backlit 4,096-color palette, contoured landscape grip, and optional TV Tuner accessory turned heads everywhere. Sonic Triple Trouble, Shinobi: The GG Shinobi, Defenders of Oasis, and Columns shine with vivid handheld personality. Modern OLED screens let its rich 8-bit palettes sparkle minus the six-AA battery appetite."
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
                bio = "Docking onto the Genesis in 1991, Sega CD added a faster 12.5 MHz 68000 co-processor, custom ASIC hardware, and 500 MB CD-ROM storage. Hardware sprite scaling and rotation joined eight-channel Ricoh PCM sampling and Red Book CD soundtracks for dramatic audiovisual upgrades. Sonic CD, Snatcher, Lunar: Eternal Blue, and Final Fight CD remain crown jewels of early optical console gaming. Collectors prize its sweeping CD scores and atmospheric cult adventures."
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
                bio = "Slotting straight into the Genesis cartridge port in late 1994, this mushroom-shaped booster added twin 32-bit Hitachi SH-2 RISC processors. It layered 32,768-color flat-shaded polygons, scaled sprites, and stereo PWM digital audio directly atop 16-bit Genesis backgrounds. Virtua Racing Deluxe, Knuckles' Chaotix, Star Wars Arcade, and Doom showcase crisp early-3D arcade speed. Though short-lived at 40 releases, collectors cherish its unique hybrid engineering."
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
                bio = "Debuting in Japan on the exact same July 1983 day as Nintendo's Famicom, SG-1000 marked Sega's inaugural leap into home cartridge hardware. Built around a NEC Z80A CPU, Texas Instruments TMS9918A video chip, and hardwired joystick, it brought brisk coin-op conversions home. Girl's Garden, Congo Bongo, Monaco GP, and Flicky previewed Sega's signature arcade flair and Yu Suzuki's early era. Historians and collectors prize it as the genesis of every Sega console that followed."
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
                bio = "Co-developed by Hudson Soft and NEC in 1987, PC Engine paired a nimble 8-bit HuC6280 CPU with dual 16-bit graphics chips and credit-card-sized HuCards. Its 482-color simultaneous output, built-in turbo-fire controller switches, and punchy six-channel programmable wavetable audio dazzled arcade fans. Blazing Lazers, Bonk's Revenge, Devil's Crush, and R-Type turned the tiny white box into a shoot-'em-up powerhouse. Collectors adore its pocketable HuCards and razor-sharp sprite velocity."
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
                bio = "Making history in December 1988 as the world's first CD-ROM console expansion, PC Engine CD evolved through System Card and Arcade Card RAM upgrades. Streaming Red Book CD rock soundtracks, full-voice anime cutscenes, and ADPCM audio sampling revolutionized home storytelling overnight. Castlevania: Rondo of Blood, Ys Book I & II, Lords of Thunder, and Snatcher remain legendary audiovisual showcases. Revered by collectors as a foundational pillar of Japanese optical gaming."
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
                bio = "Unleashed in 1990 on identical Motorola 68000 and Z80 silicon to SNK's MVS arcade cabinets, Neo Geo AES brought literal arcade boards home on massive multi-hundred-megabit cartridges. Its four-button microswitched arcade stick, 4,096-color hardware sprite scaling, and 15-channel Yamaha YM2610 FM/ADPCM sound were untouchable. Metal Slug, Garou: Mark of the Wolves, The King of Fighters '98, and Samurai Shodown II exemplify peak 2D animation. Long the ultimate holy grail of 1990s hardware collectors."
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
                bio = "Introduced in 1994 with 7 MB of onboard RAM and standard CD-ROM discs, Neo Geo CD made SNK's luxury arcade catalog accessible to home players. It debuted the beloved clicky microswitched Neo Geo CD control pad alongside lush studio-rearranged Red Book CD soundtracks. Metal Slug 2, The Last Blade, Pulstar, and Neo Turf Masters shine with upgraded musical arrangements. Collectors prize its exclusive Ironclad release and superb arranged audio mixes."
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
                bio = "Released across Japan and Europe in late 1998, SNK's pocket debut ran a 16-bit Toshiba TLCS-900H processor with snap-in flash cartridges. Its crisp eight-shade monochrome screen and tactile eight-way microswitched thumbstick delivered effortless quarter-circle fighting inputs on the go. King of Fighters R-1, Samurai Shodown!, Baseball Stars, and Melon Chan's Growth Diary highlight its brisk charm. Collectors admire its brief run and unmatched pocket joystick feel."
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
                bio = "Following rapidly in 1999, Neo Geo Pocket Color paired 16-bit Toshiba processing and 40-hour AA battery endurance with vibrant 146-color reflective visuals. Its legendary clicky microswitched thumbstick and Dreamcast link-cable connectivity turned portable fighters into tournament-worthy experiences. SNK vs Capcom: The Match of the Millennium, Card Fighters' Clash, Sonic the Hedgehog Pocket Adventure, and Metal Slug: 1st Mission headline a zero-filler catalog. Beloved by collectors for expressive chibi sprite work and tactile perfection."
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
                bio = "Co-designed by Gunpei Yokoi's Koto Laboratory and launched by Bandai in 1999, WonderSwan packed a 16-bit NEC V30 MZ CPU and slim ROM cartridges. Twin X and Y directional button clusters let games play horizontally or rotated 90 degrees vertically for up to 40 hours on a single AA cell. Gunpey, Klonoa: Moonlight Museum, Buffers Evolution, and Rockman & Forte showcase inventive monochrome design. Collectors treasure its dual-orientation ergonomics and Yokoi design pedigree."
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
                bio = "Upgraded in late 2000—and refined further in the glare-free SwanCrystal—WonderSwan Color expanded system RAM and added a 241-color display while keeping full monochrome compatibility. It preserved signature horizontal-and-vertical dual button clusters alongside crisp four-channel wavetable chiptunes. Final Fantasy I, II, and IV remakes, Judgement Silversword, Dicing Knight, and Front Mission anchor a remarkable Japanese library. Import collectors prize its Squaresoft partnership and vertical shmup gems."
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
                bio = "Born in 1977 as the Atari VCS with a 1.19 MHz MOS 6507 CPU, 128 bytes of RAM, and ROM cartridges, this woodgrain icon sparked the home video game revolution. Its single-button CX40 rubber joystick, rotary paddle dials, and direct-to-scanline TIA video/audio chip pushed programmers to astonishing feats. Pitfall!, River Raid, Yars' Revenge, and Adventure birthed entire action and exploration genres from pure abstraction. Collectors revere its painted cover art and foundational cultural legacy."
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
                bio = "Introduced in 1982 as the SuperSystem, Atari 5200 adapted Atari's 8-bit 400/800 computer GTIA and ANTIC chipset into a sleek cartridge console. Non-centering 360-degree analog joysticks with numeric keypads, pause buttons, and four-channel POKEY audio targeted precision arcade control. Space Dungeon, Missile Command, Star Raiders, and Berzerk shine with crisp arcade fidelity and synthesized speech. Collectors appreciate its ambitious industrial design and golden-age coin-op conversions."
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
                bio = "Engineered by General Computer Corporation and released nationwide in 1986, Atari 7800 ProSystem paired custom MARIA graphics silicon with backward-compatible cartridge hardware. Capable of pushing over a hundred moving sprites without flicker, it supported two-button Pro-Line joysticks and optional POKEY cartridge audio. Food Fight, Ninja Golf, Ballblazer, and Robotron: 2084 showcase its effortless arcade swarm handling. Enthusiasts love its seamless 2600 compatibility and spirited homebrew scene."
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
                bio = "Created by Amiga veterans at Epyx and launched by Atari in 1989, Lynx debuted as the world's first backlit color handheld console using wafer-thin ROM cards. Its 16-bit Mikey and Suzy co-processors enabled hardware sprite scaling, eight-player ComLynx networking, and an ambidextrous screen-flip mode for left-handed play. California Games, Chip's Challenge, Blue Lightning, and S.T.U.N. Runner delivered remarkable portable speed. Collectors admire its futuristic engineering and arcade ambition."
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
                bio = "Marketed boldly in 1993 as the first 64-bit home system, Atari Jaguar combined custom Tom and Jerry RISC processors with a 68000 coordinator and curved ROM cartridges. Its 15-button numeric-keypad controller supported snap-in plastic game overlays alongside smooth Gouraud-shaded polygon rendering. Tempest 2000, Alien vs Predator, Rayman, and Iron Soldier remain standout showcases of its untamed silicon. Collectors prize its rebellious 1990s edge and Jeff Minter psychedelic brilliance."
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
                bio = "Bursting onto shelves in 1982 with a 3.58 MHz Zilog Z80A CPU and Texas Instruments video hardware, ColecoVision set a new bar for second-generation cartridge graphics. Its telephone-style keypad controller, Roller Controller trackball, Driving Module wheel, and Atari 2600 Expansion Module made it wildly versatile. Donkey Kong, Zaxxon, Pepper II, and Venture stunned players with near-coin-op detail at home. Collectors celebrate its arcade faithfulness and modular ambition."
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
                bio = "Launched by Mattel Electronics in 1979 around the General Instrument CP1610 microprocessor, Intellivision pioneered 16-bit cartridge gaming before the 1980s even began. Its gold-accented 16-direction control disc, slide-in keypad overlays, and Intellivoice speech synthesizer enabled deeper tactical play. Astrosmash, Utopia, Advanced Dungeons & Dragons: Cloudy Mountain, and Major League Baseball broke ground in strategy and team sports. Collectors cherish its cerebral catalog and distinctive mid-century aesthetic."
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
                bio = "Conceived by Trip Hawkins in 1993 and manufactured by Panasonic, Sanyo, and GoldStar, 3DO paired a 32-bit ARM60 RISC CPU and twin Cel engines with double-speed CD-ROM media. Daisy-chained controllers—complete with built-in headphone jacks and volume dials—delivered early texture-mapped 3D worlds and full-motion video flair. Star Control II, Road Rash, Return Fire, and Super Street Fighter II Turbo remain definitive 3DO experiences. Collectors love its luxury multimedia era ethos and eclectic library."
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
                bio = "Spearheaded by ASCII and Microsoft in 1983 across Sony, Yamaha, and Panasonic hardware, MSX unified 8-bit Z80 home computers around dual ROM cartridge slots and 3.5-inch disks. MSX2 upgraded video to crisp 256-color Yamaha V9938 graphics alongside optional SCC and MSX-MUSIC FM sound cartridges. Metal Gear 2: Solid Snake, Vampire Killer, Space Manbow, and Snatcher showcase legendary early Konami and Kojima design. Revered across Japan, Europe, and South America as a cradle of game history."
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
                bio = "Debuting in 1982 with 64 KB of RAM, a MOS 6510 processor, and cassette, 1541 floppy disk, and instant-boot cartridge media, Commodore 64 became the best-selling single home computer model in history. Its VIC-II hardware sprites and Bob Yannes's legendary three-voice analog/digital SID 6581 synthesizer defined computer audio for a decade. The Last Ninja 2, Turrican II, Impossible Mission, and Maniac Mansion headline thousands of classics. Collectors and demoscene artists keep new C64 releases thriving today."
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
                bio = "Unveiled in 1985 and popularized by the 1987 Amiga 500, Commodore's Motorola 68000 powerhouse ran games from 880 KB 3.5-inch floppies and hard-drive WHDLoad archives. Custom Agnus, Denise, and Paula co-processors unlocked silky copper-bar gradients, hardware blitter scrolling, and four-channel stereo 8-bit PCM tracker music. Lemmings, The Secret of Monkey Island, Shadow of the Beast, and Sensible World of Soccer define its golden European era. Beloved by collectors for luminous pixel art and demoscene mastery."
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
                bio = "Created by Lexaloffle in 2015, PICO-8 is an affectionate 8-bit fantasy console distributing entire games inside tiny 32 KB PNG image cartridges. Deliberate constraints—a 128×128 display, curated 16-color palette, two action buttons, and a built-in four-channel chiptune tracker—spark boundless indie invention. Celeste Classic, Mai Chan's Sweet Buns, Porklike, and Picotron-era arcade gems prove how magical tight limits feel on handheld screens. Beloved by modern collectors for instant charm and open source-cartridge sharing."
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
                bio = "Spanning 1981 8088 PCs through mid-1990s Pentium towers running floppy disks and CD-ROMs, MS-DOS presided over PC gaming's most transformative era. Evolving from EGA/VGA pixel art and 3dfx Voodoo acceleration to AdLib FM, Sound Blaster digital audio, and Roland MT-32 MIDI synthesis, it forged modern genres. Doom, Fallout, Civilization, and Star Wars: TIE Fighter remain towering PC milestones. Collectors treasure its big-box craftsmanship and effortless handheld remapping."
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
                bio = "Founded in 2001 as an open-source preservation engine, ScummVM natively re-implements classic 2D adventure and RPG interpreters using original floppy and CD-ROM game data files. Touch-friendly cursor mapping, Roland MT-32 and iMUSE dynamic MIDI audio emulation, and crisp aspect-corrected scaling breathe fresh life into hand-painted worlds. Day of the Tentacle, King's Quest VI, Broken Sword, and Blade Runner shine better than ever on portable screens. Celebrated by collectors for preserving graphic adventure storytelling across generations."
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
                bio = "Tracing from Windows 95 DirectX CD-ROM classics to modern digital DRM-free and Steam installers, this shelf bridges x86 PC gaming onto ARM handhelds via Winlator, GameHub, and native ports. Direct3D/Vulkan translation layers, XInput controller mapping, and customizable per-title container profiles unlock full desktop experiences away from a desk. Half-Life 2, Hollow Knight, Hades, and Diablo II exemplify decades of PC excellence playable in handheld form. Enthusiasts love unifying PC favorites alongside classic console libraries."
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
                bio = "Microsoft stormed living rooms in 2001 with a 733 MHz Intel Pentium III CPU, custom NVIDIA NV2A GPU, and dual-layer DVD-ROM drive far outmuscling sixth-generation peers. A standard internal 8 GB hard drive for custom soundtracks and saves, built-in broadband Ethernet for Xbox Live, and Controller S dual-trigger ergonomics reshaped console design. Halo: Combat Evolved, Ninja Gaiden Black, Star Wars: Knights of the Old Republic, and Jet Set Radio Future headline an iconic lineup. Collectors prize its raw 480p/720p muscle and LAN-party legacy."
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
                bio = "Kickstarting the HD console generation in 2005, Xbox 360 paired a tri-core PowerPC Xenon CPU and unified-shader ATI Xenos GPU with DVD-ROM discs and digital Xbox Live Arcade downloads. Its benchmark asymmetric wireless controller, Guide button dashboard, party voice chat, and Gamerscore Achievements became industry standards overnight. Halo 3, Gears of War, Mass Effect 2, and Forza Horizon anchor a monumental seventh-generation library. Collectors celebrate its golden online era and razor-sharp action catalog."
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

        /**
         * Resolves the rich 3-to-4 sentence collector synopsis for a known console ID/alias,
         * automatically upgrading legacy 1-sentence Room bios or generic RomM sync placeholders
         * while preserving custom multi-sentence user/server descriptions.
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
                if (trimmedStored.isEmpty() || isGenericRommPlaceholder || trimmedStored.length < 180) {
                    return catalogBio
                }
            }
            return trimmedStored.takeIf { it.isNotEmpty() } ?: catalogBio
        }

        internal fun normalizeFolderKey(raw: String): String =
            raw.lowercase().replace(Regex("[^a-z0-9]"), "")
    }
}
