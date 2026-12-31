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
        isPortrait: Boolean = false,
        effectiveColumnsOverride: Int? = null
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
                val cols = (effectiveColumnsOverride?.takeIf { it > 0 } ?: effectiveGridColumns(config, isPortrait))
                    .coerceAtLeast(1)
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
     * Arranges Console Deck items cleanly in A–Z alphabetical console order while placing
     * built-in/custom Smart Folders at the Top, Bottom, or Hidden per [SmartFoldersPlacement].
     */
    fun sortAndOrderConsoleDeck(
        items: List<LibraryDeckItem>,
        @Suppress("UNUSED_PARAMETER") sortOrder: ConsoleSortOrder = ConsoleSortOrder.ALPHABETICAL,
        smartFoldersPlacement: SmartFoldersPlacement = SmartFoldersPlacement.TOP,
        @Suppress("UNUSED_PARAMETER") playTimeByConsoleId: Map<String, Int> = emptyMap()
    ): List<LibraryDeckItem> {
        if (items.isEmpty()) return emptyList()

        val builtInFolders = items.filterIsInstance<LibraryDeckItem.BuiltInFolder>()
        val customFolders = items.filterIsInstance<LibraryDeckItem.CustomCollectionFolder>()
        val consoles = items.filterIsInstance<LibraryDeckItem.ConsoleDeck>()

        val sortedConsoles = consoles.sortedWith(
            compareBy<LibraryDeckItem.ConsoleDeck> { it.console.name.lowercase() }
                .thenBy { it.console.id.lowercase() }
        )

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
        sortOrder = ConsoleSortOrder.ALPHABETICAL,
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

    /**
     * Exact-fit viewport geometry for Grid view so whole columns and rows fit with zero cutoff.
     */
    data class ExactGridMetrics(
        val columns: Int,
        val visibleRows: Int,
        val spacingDp: Float,
        val outerPaddingDp: Float,
        val tileWidthDp: Float,
        val tileHeightDp: Float,
        val titleAreaHeightDp: Float,
        val artHeightDp: Float
    )

    /**
     * Exact-fit viewport geometry for List view so an exact whole number of rows fits with zero bottom cutoff.
     */
    data class ExactListMetrics(
        val visibleRows: Int,
        val spacingDp: Float,
        val outerPaddingDp: Float,
        val rowHeightDp: Float,
        val thumbSizeDp: Float,
        val titleFontSp: Float,
        val metaFontSp: Float,
        val showMetaSubline: Boolean
    )

    fun computeExactGridMetrics(
        viewportWidthDp: Float,
        viewportHeightDp: Float,
        density: com.kvn92.arcds.data.model.LibraryDisplayDensity,
        isSingleScreen: Boolean,
        outerPaddingDp: Float = 8f
    ): ExactGridMetrics {
        val cols = density.gridColumns(isSingleScreen).coerceAtLeast(1)
        val rows = density.gridRows(isSingleScreen).coerceAtLeast(1)
        val spacingDp = when (density) {
            com.kvn92.arcds.data.model.LibraryDisplayDensity.XLARGE -> 12f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.LARGE -> 10f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM -> 8f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.SMALL -> 6f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.XSMALL -> 5f
        }
        val safePad = outerPaddingDp.coerceAtLeast(0f)
        val availW = (viewportWidthDp - safePad * 2f).coerceAtLeast(80f)
        val availH = (viewportHeightDp - safePad * 2f).coerceAtLeast(80f)
        val tileWidthDp = kotlin.math.floor(((availW - spacingDp * (cols - 1)) / cols - 0.25f).coerceAtLeast(36f))
        val tileHeightDp = kotlin.math.floor(((availH - spacingDp * (rows - 1)) / rows - 0.25f).coerceAtLeast(36f))
        val desiredTitleDp = when (density) {
            com.kvn92.arcds.data.model.LibraryDisplayDensity.XLARGE -> 24f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.LARGE -> 22f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM -> 20f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.SMALL -> 18f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.XSMALL -> 16f
        }
        val titleAreaHeightDp = desiredTitleDp.coerceAtMost((tileHeightDp * 0.28f).coerceAtLeast(14f))
        val artHeightDp = (tileHeightDp - titleAreaHeightDp).coerceAtLeast(20f)
        return ExactGridMetrics(
            columns = cols,
            visibleRows = rows,
            spacingDp = spacingDp,
            outerPaddingDp = safePad,
            tileWidthDp = tileWidthDp,
            tileHeightDp = tileHeightDp,
            titleAreaHeightDp = titleAreaHeightDp,
            artHeightDp = artHeightDp
        )
    }

    fun computeExactListMetrics(
        viewportHeightDp: Float,
        density: com.kvn92.arcds.data.model.LibraryDisplayDensity,
        outerPaddingDp: Float = 8f
    ): ExactListMetrics {
        val visibleRows = density.listVisibleRows.coerceAtLeast(1)
        val spacingDp = when (density) {
            com.kvn92.arcds.data.model.LibraryDisplayDensity.XLARGE -> 8f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.LARGE -> 6f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM -> 5f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.SMALL -> 4f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.XSMALL -> 3f
        }
        val safePad = outerPaddingDp.coerceAtLeast(0f)
        val availH = (viewportHeightDp - safePad * 2f).coerceAtLeast(80f)
        val rowHeightDp = kotlin.math.floor(((availH - spacingDp * (visibleRows - 1)) / visibleRows - 0.25f).coerceAtLeast(24f))
        val thumbSizeDp = (rowHeightDp - if (rowHeightDp >= 52f) 14f else 8f).coerceIn(18f, 76f)
        val titleFontSp = when (density) {
            com.kvn92.arcds.data.model.LibraryDisplayDensity.XLARGE -> 18f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.LARGE -> 15.5f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM -> 14f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.SMALL -> 12.5f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.XSMALL -> 11.5f
        }
        val metaFontSp = when (density) {
            com.kvn92.arcds.data.model.LibraryDisplayDensity.XLARGE -> 12f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.LARGE -> 11f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM -> 10f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.SMALL -> 9.5f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.XSMALL -> 9f
        }
        return ExactListMetrics(
            visibleRows = visibleRows,
            spacingDp = spacingDp,
            outerPaddingDp = safePad,
            rowHeightDp = rowHeightDp,
            thumbSizeDp = thumbSizeDp,
            titleFontSp = titleFontSp,
            metaFontSp = metaFontSp,
            showMetaSubline = rowHeightDp >= 38f
        )
    }

    /**
     * Returns a row-aligned `firstVisibleItemIndex` (`scrollOffset = 0`) when [focusedIndex] steps
     * outside the currently visible `[firstVisibleRow .. firstVisibleRow + visibleRows - 1]` window,
     * or `null` when it is already cleanly visible. Guarantees zero half-cut top/bottom rows.
     */
    fun targetRowAlignedFirstVisibleIndex(
        focusedIndex: Int,
        firstVisibleIndex: Int,
        columns: Int,
        visibleRows: Int,
        totalCount: Int
    ): Int? {
        if (totalCount <= 0 || columns <= 0 || visibleRows <= 0) return null
        val safeFocused = focusedIndex.coerceIn(0, totalCount - 1)
        val safeFirst = firstVisibleIndex.coerceIn(0, totalCount - 1)
        val focusedRow = safeFocused / columns
        val firstRow = safeFirst / columns
        val lastRow = (totalCount - 1) / columns
        val maxStartRow = (lastRow - visibleRows + 1).coerceAtLeast(0)
        val targetRow = when {
            focusedRow < firstRow -> focusedRow
            focusedRow >= firstRow + visibleRows -> focusedRow - visibleRows + 1
            firstRow > maxStartRow -> maxStartRow
            else -> return null
        }.coerceIn(0, maxStartRow)
        return (targetRow * columns).coerceIn(0, totalCount - 1)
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
