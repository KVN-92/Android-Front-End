package com.kvn92.arcds.ui.components

import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.data.model.BoxArtAspectMode
import com.kvn92.arcds.data.model.BuiltInLibraryFolderKind
import com.kvn92.arcds.data.model.ConsoleInfo
import com.kvn92.arcds.data.model.ConsoleSortOrder
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.GamePlayStatus
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.data.model.LibraryViewEngine
import com.kvn92.arcds.data.model.SmartFoldersPlacement
import kotlin.math.ceil

/**
 * Pure-Kotlin layout math, 1D/2D/Carousel controller navigation, console sorting,
 * box-art aspect resolution, and built-in Showcase Demo Decks for both the
 * Console Screen and Games Screen. Zero Android dependencies for fast JVM unit tests.
 */
object InterchangeableLibraryLayoutMath {

    /**
     * Resolves active grid columns taking portrait adaptation into account.
     * In portrait orientation, landscape column counts automatically halve (min 2)
     * so covers stay crisp and readable.
     */
    fun effectiveGridColumns(
        config: LibraryScreenCustomizationConfig,
        isPortrait: Boolean
    ): Int {
        val base = config.gridColumns.coerceIn(
            LibraryScreenCustomizationConfig.MIN_GRID_COLUMNS,
            LibraryScreenCustomizationConfig.MAX_GRID_COLUMNS
        )
        return if (isPortrait) {
            maxOf(2, ceil(base / 2.0).toInt())
        } else {
            base
        }
    }

    /**
     * Resolves target box-art aspect ratio (`width / height`) for a tile.
     * When [BoxArtAspectMode.AUTO] is selected, chooses authentic hardware case proportions
     * per console (e.g. 1:1 square for PS1/DC/GB, wide 1.38 for SNES/N64, tall 0.72 for Switch/PS2/GC).
     */
    fun resolveBoxArtAspectRatio(
        mode: BoxArtAspectMode,
        consoleId: String? = null
    ): Float {
        mode.fixedRatio?.let { return it }
        return when (consoleId?.trim()?.lowercase()) {
            "ps1", "psx", "dc", "dreamcast", "saturn", "segacd", "gb", "gbc", "ngp", "pce", "tg16" -> 1.0f
            "snes", "sfc", "n64", "nes", "famicom", "atari2600", "c64" -> 1.36f
            "gba", "ds", "nds", "3ds" -> 1.08f
            "psp", "vita", "switch", "ps2", "ps3", "gc", "gamecube", "wii", "wiiu", "xbox", "genesis", "md" -> 0.72f
            else -> 0.75f
        }
    }

    /**
     * Computes next focused item index for ANY interchangeable engine (`CAROUSEL_3D`, `GRID`, `LIST`, `COVER_STRIP`)
     * given a [ControllerCommand]. Returns `null` if the command is not a directional navigation command for
     * the current engine (allowing the caller to handle cross-axis shortcuts or ignore).
     */
    fun moveFocus(
        currentIndex: Int,
        totalCount: Int,
        command: ControllerCommand,
        config: LibraryScreenCustomizationConfig,
        isSingleScreen: Boolean,
        isPortrait: Boolean = false
    ): Int? {
        if (totalCount <= 0) return null
        val cur = currentIndex.coerceIn(0, totalCount - 1)
        if (totalCount == 1) return 0

        return when (config.viewEngine) {
            LibraryViewEngine.CAROUSEL_3D -> {
                val isHorizontal = config.carouselConfig.orientationMode.resolveIsHorizontal(isSingleScreen)
                val rawDelta = if (isHorizontal) {
                    when (command) {
                        ControllerCommand.MOVE_LEFT, ControllerCommand.RIGHT_STICK_LEFT -> -1
                        ControllerCommand.MOVE_RIGHT, ControllerCommand.RIGHT_STICK_RIGHT -> +1
                        else -> return null
                    }
                } else {
                    when (command) {
                        ControllerCommand.MOVE_UP, ControllerCommand.RIGHT_STICK_UP -> -1
                        ControllerCommand.MOVE_DOWN, ControllerCommand.RIGHT_STICK_DOWN -> +1
                        else -> return null
                    }
                }
                val signedDelta = if (config.carouselConfig.reverseScroll) -rawDelta else rawDelta
                if (config.carouselConfig.infiniteLoop) {
                    VerticalCarouselMath.stepIndex(cur, signedDelta, totalCount)
                } else {
                    (cur + signedDelta).coerceIn(0, totalCount - 1)
                }
            }

            LibraryViewEngine.COVER_STRIP -> {
                val delta = when (command) {
                    ControllerCommand.MOVE_LEFT, ControllerCommand.RIGHT_STICK_LEFT -> -1
                    ControllerCommand.MOVE_RIGHT, ControllerCommand.RIGHT_STICK_RIGHT -> +1
                    else -> return null
                }
                if (config.wrapRowEdges) {
                    VerticalCarouselMath.stepIndex(cur, delta, totalCount)
                } else {
                    (cur + delta).coerceIn(0, totalCount - 1)
                }
            }

            LibraryViewEngine.LIST -> {
                val delta = when (command) {
                    ControllerCommand.MOVE_UP, ControllerCommand.RIGHT_STICK_UP -> -1
                    ControllerCommand.MOVE_DOWN, ControllerCommand.RIGHT_STICK_DOWN -> +1
                    else -> return null
                }
                if (config.wrapRowEdges) {
                    VerticalCarouselMath.stepIndex(cur, delta, totalCount)
                } else {
                    (cur + delta).coerceIn(0, totalCount - 1)
                }
            }

            LibraryViewEngine.GRID -> {
                val cols = effectiveGridColumns(config, isPortrait).coerceAtLeast(1)
                when (command) {
                    ControllerCommand.MOVE_LEFT, ControllerCommand.RIGHT_STICK_LEFT -> {
                        if (cur > 0) {
                            cur - 1
                        } else if (config.wrapRowEdges) {
                            totalCount - 1
                        } else {
                            0
                        }
                    }
                    ControllerCommand.MOVE_RIGHT, ControllerCommand.RIGHT_STICK_RIGHT -> {
                        if (cur < totalCount - 1) {
                            cur + 1
                        } else if (config.wrapRowEdges) {
                            0
                        } else {
                            totalCount - 1
                        }
                    }
                    ControllerCommand.MOVE_UP, ControllerCommand.RIGHT_STICK_UP -> {
                        val target = cur - cols
                        when {
                            target >= 0 -> target
                            config.wrapRowEdges -> {
                                val col = cur % cols
                                val lastRowStart = ((totalCount - 1) / cols) * cols
                                (lastRowStart + col).coerceAtMost(totalCount - 1)
                            }
                            else -> cur
                        }
                    }
                    ControllerCommand.MOVE_DOWN, ControllerCommand.RIGHT_STICK_DOWN -> {
                        val target = cur + cols
                        when {
                            target < totalCount -> target
                            // If we're on the second-to-last row and the last row is partial, jump to last item
                            (cur / cols) < ((totalCount - 1) / cols) -> totalCount - 1
                            config.wrapRowEdges -> (cur % cols).coerceAtMost(totalCount - 1)
                            else -> cur
                        }
                    }
                    else -> null
                }
            }
        }
    }

    /**
     * Sorts and arranges Console Deck items according to [ConsoleSortOrder] and [SmartFoldersPlacement].
     * Built-in folders (`All`, `Recent`, `Favourites`) and custom collections can be placed at the
     * Top, Bottom, or Hidden cleanly without losing console sort order.
     */
    fun sortAndOrderConsoleDeck(
        items: List<LibraryDeckItem>,
        sortOrder: ConsoleSortOrder,
        smartFoldersPlacement: SmartFoldersPlacement,
        playTimeByConsoleId: Map<String, Int> = emptyMap()
    ): List<LibraryDeckItem> {
        if (items.isEmpty()) return emptyList()

        val builtInFolders = items.filterIsInstance<LibraryDeckItem.BuiltInFolder>()
        val customFolders = items.filterIsInstance<LibraryDeckItem.CustomCollectionFolder>()
        val consoles = items.filterIsInstance<LibraryDeckItem.ConsoleDeck>()

        val sortedConsoles = when (sortOrder) {
            ConsoleSortOrder.ALPHABETICAL -> consoles.sortedBy { it.console.name.lowercase() }
            ConsoleSortOrder.RELEASE_YEAR -> consoles.sortedWith(
                compareBy<LibraryDeckItem.ConsoleDeck> { it.console.releaseYear }
                    .thenBy { it.console.name.lowercase() }
            )
            ConsoleSortOrder.MOST_GAMES -> consoles.sortedWith(
                compareByDescending<LibraryDeckItem.ConsoleDeck> { it.gameCount }
                    .thenBy { it.console.name.lowercase() }
            )
            ConsoleSortOrder.MOST_PLAYED -> consoles.sortedWith(
                compareByDescending<LibraryDeckItem.ConsoleDeck> { playTimeByConsoleId[it.console.id] ?: 0 }
                    .thenByDescending { it.gameCount }
                    .thenBy { it.console.name.lowercase() }
            )
        }

        val smartSection = builtInFolders + customFolders
        return when (smartFoldersPlacement) {
            SmartFoldersPlacement.TOP -> smartSection + sortedConsoles
            SmartFoldersPlacement.BOTTOM -> sortedConsoles + smartSection
            SmartFoldersPlacement.HIDDEN -> sortedConsoles.ifEmpty { smartSection }
        }
    }

    fun sortAndOrderConsoleDeck(
        items: List<LibraryDeckItem>,
        config: LibraryScreenCustomizationConfig,
        playTimeByConsoleId: Map<String, Int> = emptyMap()
    ): List<LibraryDeckItem> = sortAndOrderConsoleDeck(
        items = items,
        sortOrder = config.consoleSortOrder,
        smartFoldersPlacement = config.smartFoldersPlacement,
        playTimeByConsoleId = playTimeByConsoleId
    )

    /**
     * Computes A–Z rail bucket index map for a list of game titles.
     */
    fun buildAlphabetIndexMap(games: List<GameItem>): Map<Char, Int> {
        val result = LinkedHashMap<Char, Int>()
        games.forEachIndexed { index, game ->
            val first = game.displayTitle.trim().firstOrNull()?.uppercaseChar()
            val key = if (first != null && first in 'A'..'Z') first else '#'
            if (!result.containsKey(key)) {
                result[key] = index
            }
        }
        return result
    }
}

/**
 * Rich built-in Showcase Demo Decks used when the user enables "Demo Deck" inside
 * the Library Customization Hub or Studios (or when no ROMs have been scanned yet),
 * so every visual control can be previewed cleanly without requiring scanned files.
 */
object LibraryStudioDemoData {

    val demoConsoles: List<LibraryDeckItem> = listOf(
        LibraryDeckItem.BuiltInFolder(BuiltInLibraryFolderKind.ALL, gameCount = 148),
        LibraryDeckItem.BuiltInFolder(BuiltInLibraryFolderKind.FAVOURITES, gameCount = 24),
        LibraryDeckItem.ConsoleDeck(
            ConsoleInfo(
                id = "snes",
                name = "Super Nintendo",
                shortName = "SNES",
                releaseYear = 1990,
                manufacturer = "Nintendo",
                bio = "16-bit golden era icon featuring Mode 7 graphics, orchestral SPC700 audio, and timeless RPGs.",
                gameCount = 34
            )
        ),
        LibraryDeckItem.ConsoleDeck(
            ConsoleInfo(
                id = "ps1",
                name = "PlayStation",
                shortName = "PS1",
                releaseYear = 1994,
                manufacturer = "Sony",
                bio = "Pioneering CD-ROM 3D console that defined cinematic action adventures and JRPGs.",
                gameCount = 28
            )
        ),
        LibraryDeckItem.ConsoleDeck(
            ConsoleInfo(
                id = "gba",
                name = "Game Boy Advance",
                shortName = "GBA",
                releaseYear = 2001,
                manufacturer = "Nintendo",
                bio = "32-bit handheld powerhouse packed with razor-sharp pixel art and legendary tactics titles.",
                gameCount = 41
            )
        ),
        LibraryDeckItem.ConsoleDeck(
            ConsoleInfo(
                id = "gc",
                name = "Nintendo GameCube",
                shortName = "GC",
                releaseYear = 2001,
                manufacturer = "Nintendo",
                bio = "Compact optical-disc powerhouse celebrated for silky 60fps first-party classics.",
                gameCount = 19
            )
        ),
        LibraryDeckItem.ConsoleDeck(
            ConsoleInfo(
                id = "psp",
                name = "PlayStation Portable",
                shortName = "PSP",
                releaseYear = 2004,
                manufacturer = "Sony",
                bio = "Widescreen handheld marvel bringing console-grade 3D worlds anywhere.",
                gameCount = 26
            )
        ),
        LibraryDeckItem.ConsoleDeck(
            ConsoleInfo(
                id = "dc",
                name = "Sega Dreamcast",
                shortName = "DC",
                releaseYear = 1998,
                manufacturer = "Sega",
                bio = "Arcade-perfect NAOMI hardware with bold blue-sky creativity ahead of its time.",
                gameCount = 16
            )
        )
    )

    val demoGames: List<GameItem> = listOf(
        GameItem(
            id = "demo_chrono",
            consoleId = "snes",
            title = "Chrono Trigger",
            description = "Travel across eras from 65,000,000 BC to the ruined future to avert a global cataclysm with an unforgettable cast.",
            releaseYear = 1995,
            playTimeMinutes = 740,
            isFavorite = true,
            developer = "Square",
            publisher = "Square",
            genre = "RPG",
            players = "1 Player",
            rating = 9.8f,
            playStatus = GamePlayStatus.PLAYING.name
        ),
        GameItem(
            id = "demo_metroid",
            consoleId = "snes",
            title = "Super Metroid",
            description = "Explore the haunting depths of Planet Zebes in an atmospheric non-linear sci-fi masterpiece.",
            releaseYear = 1994,
            playTimeMinutes = 420,
            isFavorite = true,
            developer = "Nintendo R&D1",
            publisher = "Nintendo",
            genre = "Action Adventure",
            players = "1 Player",
            rating = 9.7f,
            playStatus = GamePlayStatus.BEATEN.name
        ),
        GameItem(
            id = "demo_symphony",
            consoleId = "ps1",
            title = "Castlevania: Symphony of the Night",
            description = "Guide Alucard through Dracula's ever-shifting gothic castle packed with secret relics and lush 2D art.",
            releaseYear = 1997,
            playTimeMinutes = 615,
            isFavorite = true,
            developer = "Konami",
            publisher = "Konami",
            genre = "Action RPG",
            players = "1 Player",
            rating = 9.6f,
            playStatus = GamePlayStatus.BEATEN.name
        ),
        GameItem(
            id = "demo_ff7",
            consoleId = "ps1",
            title = "Final Fantasy VII",
            description = "Join Cloud Strife and AVALANCHE in Midgar as a rebellion against Shinra unveils a planet-spanning destiny.",
            releaseYear = 1997,
            playTimeMinutes = 1280,
            isFavorite = true,
            discUrisJson = """["disc1.chd","disc2.chd","disc3.chd"]""",
            developer = "Square",
            publisher = "Sony",
            genre = "JRPG",
            players = "1 Player",
            rating = 9.5f,
            playStatus = GamePlayStatus.PLAYING.name
        ),
        GameItem(
            id = "demo_minish",
            consoleId = "gba",
            title = "The Legend of Zelda: The Minish Cap",
            description = "Shrink down to the size of the Picori to restore the Sacred Blade and uncover tiny secrets across Hyrule.",
            releaseYear = 2004,
            playTimeMinutes = 310,
            developer = "Capcom / Flagship",
            publisher = "Nintendo",
            genre = "Adventure",
            players = "1 Player",
            rating = 9.2f,
            playStatus = GamePlayStatus.BACKLOG.name
        ),
        GameItem(
            id = "demo_windwaker",
            consoleId = "gc",
            title = "The Legend of Zelda: The Wind Waker",
            description = "Set sail across the Great Sea in vibrant cel-shaded style to rescue your sister and awaken ancient legends.",
            releaseYear = 2002,
            playTimeMinutes = 530,
            developer = "Nintendo EAD",
            publisher = "Nintendo",
            genre = "Adventure",
            players = "1 Player",
            rating = 9.5f,
            playStatus = GamePlayStatus.PLAYING.name
        ),
        GameItem(
            id = "demo_persona3",
            consoleId = "psp",
            title = "Persona 3 Portable",
            description = "Balance high-school life by day and ascend the mysterious tower of Tartarus during the Dark Hour.",
            releaseYear = 2009,
            playTimeMinutes = 890,
            developer = "Atlus",
            publisher = "Atlus",
            genre = "RPG",
            players = "1 Player",
            rating = 9.3f,
            playStatus = GamePlayStatus.BACKLOG.name
        ),
        GameItem(
            id = "demo_jetset",
            consoleId = "dc",
            title = "Jet Set Radio",
            description = "Skate, grind, and tag Tokyo-to to an infectious funk soundtrack in Sega's cel-shaded street classic.",
            releaseYear = 2000,
            playTimeMinutes = 195,
            developer = "Smilebit",
            publisher = "Sega",
            genre = "Action",
            players = "1 Player",
            rating = 9.1f,
            playStatus = GamePlayStatus.NONE.name
        )
    )
}
