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
     * Arranges Console Deck items cleanly per [sortOrder] while placing
     * built-in/custom Smart Folders at the Top, Bottom, or Hidden per [SmartFoldersPlacement].
     */
    fun sortAndOrderConsoleDeck(
        items: List<LibraryDeckItem>,
        sortOrder: ConsoleSortOrder = ConsoleSortOrder.ALPHABETICAL,
        smartFoldersPlacement: SmartFoldersPlacement = SmartFoldersPlacement.TOP,
        playTimeByConsoleId: Map<String, Int> = emptyMap()
    ): List<LibraryDeckItem> {
        if (items.isEmpty()) return emptyList()

        val builtInFolders = items.filterIsInstance<LibraryDeckItem.BuiltInFolder>()
        val customFolders = items.filterIsInstance<LibraryDeckItem.CustomCollectionFolder>()
        val consoles = items.filterIsInstance<LibraryDeckItem.ConsoleDeck>()

        val sortedConsoles = when (sortOrder) {
            ConsoleSortOrder.ALPHABETICAL -> consoles.sortedWith(
                compareBy<LibraryDeckItem.ConsoleDeck> { it.console.name.lowercase() }
                    .thenBy { it.console.id.lowercase() }
            )
            ConsoleSortOrder.RELEASE_YEAR -> consoles.sortedWith(
                compareBy<LibraryDeckItem.ConsoleDeck> {
                    if (it.console.releaseYear > 0) it.console.releaseYear else Int.MAX_VALUE
                }
                    .thenBy { it.console.name.lowercase() }
                    .thenBy { it.console.id.lowercase() }
            )
            ConsoleSortOrder.BRAND -> consoles.sortedWith(
                compareBy<LibraryDeckItem.ConsoleDeck> {
                    com.kvn92.arcds.data.model.ConsolePhysicalCatalog.brandSortKey(it.console.manufacturer).first
                }
                    .thenBy {
                        com.kvn92.arcds.data.model.ConsolePhysicalCatalog.brandSortKey(it.console.manufacturer).second
                    }
                    .thenBy {
                        if (it.console.releaseYear > 0) it.console.releaseYear else Int.MAX_VALUE
                    }
                    .thenBy { it.console.name.lowercase() }
            )
            ConsoleSortOrder.CONSOLE_TYPE -> consoles.sortedWith(
                compareBy<LibraryDeckItem.ConsoleDeck> {
                    com.kvn92.arcds.data.model.ConsolePhysicalCatalog.categoryFor(it.console.id).order
                }
                    .thenBy {
                        if (it.console.releaseYear > 0) it.console.releaseYear else Int.MAX_VALUE
                    }
                    .thenBy { it.console.name.lowercase() }
            )
            ConsoleSortOrder.MOST_GAMES -> consoles.sortedWith(
                compareByDescending<LibraryDeckItem.ConsoleDeck> { it.console.gameCount }
                    .thenBy { it.console.name.lowercase() }
            )
            ConsoleSortOrder.MOST_PLAYED -> consoles.sortedWith(
                compareByDescending<LibraryDeckItem.ConsoleDeck> { playTimeByConsoleId[it.console.id] ?: 0 }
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

    /**
     * Viewport-adaptive zero-bleed geometry for Grid view preserving `4:3` (console) / `3:4` (game)
     * proportions with unclipped breathing room (`popPaddingDp < spacingDp`) for focus/hover pop-out.
     */
    data class ExactGridMetrics(
        val columns: Int,
        val visibleRows: Int,
        val spacingDp: Float,
        val outerPaddingDp: Float,
        val tileWidthDp: Float,
        val tileHeightDp: Float,
        val titleAreaHeightDp: Float,
        val artHeightDp: Float,
        val popPaddingDp: Float = 4f,
        val lockedWidthDp: Float = 0f,
        val lockedHeightDp: Float = 0f,
        val focusPopScale: Float = 1.06f,
        val verticalSpacingDp: Float = spacingDp
    )

    /**
     * Viewport-adaptive zero-bleed geometry for List view so an exact whole number of rows fits
     * inside `lockedHeightDp` with zero peek or cutoff from adjacent off-screen rows.
     */
    data class ExactListMetrics(
        val visibleRows: Int,
        val spacingDp: Float,
        val outerPaddingDp: Float,
        val rowHeightDp: Float,
        val thumbSizeDp: Float,
        val titleFontSp: Float,
        val metaFontSp: Float,
        val showMetaSubline: Boolean,
        val lockedHeightDp: Float = 0f
    )

    fun computeExactGridMetrics(
        viewportWidthDp: Float,
        viewportHeightDp: Float,
        density: com.kvn92.arcds.data.model.LibraryDisplayDensity,
        isSingleScreen: Boolean,
        outerPaddingDp: Float = 4f,
        isGames: Boolean = false,
        boxAspectOverride: Float? = null
    ): ExactGridMetrics {
        val safeDensity = density.coerceForGrid()
        val targetRows = when (safeDensity) {
            com.kvn92.arcds.data.model.LibraryDisplayDensity.LARGE -> 2
            com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM -> 3
            else -> 4
        }
        val baseSpacingDp = when (safeDensity) {
            com.kvn92.arcds.data.model.LibraryDisplayDensity.LARGE -> 12f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM -> 10f
            else -> 8f
        }
        val popPaddingDp = when (safeDensity) {
            com.kvn92.arcds.data.model.LibraryDisplayDensity.LARGE -> 7f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM -> 6f
            else -> 5f
        }
        val titleH = when (safeDensity) {
            com.kvn92.arcds.data.model.LibraryDisplayDensity.LARGE -> 21f
            com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM -> 19f
            else -> 17f
        }
        val reflectionStripHeightDp = 10f
        val nonArtH = reflectionStripHeightDp + titleH
        val baseAspect = if (isGames) 3f / 4f else 4f / 3f
        val aspect = boxAspectOverride?.coerceIn(0.55f, 1.65f) ?: baseAspect
        val safePad = outerPaddingDp.coerceAtLeast(0f)
        val availW = (viewportWidthDp - safePad * 2f).coerceAtLeast(80f)
        val availH = (viewportHeightDp - safePad * 2f).coerceAtLeast(80f)
        val innerW = (availW - popPaddingDp * 2f).coerceAtLeast(64f)
        val innerH = (availH - popPaddingDp * 2f).coerceAtLeast(64f)

        val rowBudgetH = kotlin.math.floor((innerH - baseSpacingDp * (targetRows - 1)) / targetRows)
        val artHFromRows = (rowBudgetH - nonArtH).coerceAtLeast(36f)
        val idealTileW = artHFromRows * aspect

        val isCompactSplit = isSingleScreen || viewportWidthDp < 560f
        val minCols = when {
            isCompactSplit -> when (safeDensity) {
                com.kvn92.arcds.data.model.LibraryDisplayDensity.LARGE -> 2
                com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM -> 3
                else -> 4
            }
            !isGames || aspect > 1.15f -> when (safeDensity) {
                com.kvn92.arcds.data.model.LibraryDisplayDensity.LARGE -> 3
                com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM -> 4
                else -> 5
            }
            else -> when (safeDensity) {
                com.kvn92.arcds.data.model.LibraryDisplayDensity.LARGE -> 4
                com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM -> 5
                else -> 6
            }
        }
        val maxCols = if (isCompactSplit) {
            when (safeDensity) {
                com.kvn92.arcds.data.model.LibraryDisplayDensity.LARGE -> 4
                com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM -> 6
                else -> 8
            }
        } else {
            when (safeDensity) {
                com.kvn92.arcds.data.model.LibraryDisplayDensity.LARGE -> 6
                com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM -> 9
                else -> 11
            }
        }

        val rawCols = kotlin.math.round((innerW + baseSpacingDp) / (idealTileW + baseSpacingDp)).toInt()
        val cols = rawCols.coerceIn(minCols, maxCols)

        val maxTileWByCols = kotlin.math.floor((innerW - baseSpacingDp * (cols - 1)) / cols).coerceAtLeast(40f)
        val prelimTileW = minOf(kotlin.math.floor(idealTileW), maxTileWByCols).coerceAtLeast(40f)
        val artHeightDp = minOf(artHFromRows, kotlin.math.floor(prelimTileW / aspect)).coerceAtLeast(36f)
        val tileWidthDp = minOf(maxTileWByCols, kotlin.math.round(artHeightDp * aspect)).coerceAtLeast(40f)
        val tileHeightDp = artHeightDp + nonArtH

        val visibleRows = kotlin.math.floor((innerH + baseSpacingDp) / (tileHeightDp + baseSpacingDp))
            .toInt()
            .coerceAtLeast(1)

        val slackW = (innerW - cols * tileWidthDp).coerceAtLeast(0f)
        val hSpacingDp = if (cols > 1) {
            (slackW / (cols - 1)).coerceIn(baseSpacingDp, baseSpacingDp * 2.5f)
        } else {
            baseSpacingDp
        }
        val slackH = (innerH - visibleRows * tileHeightDp).coerceAtLeast(0f)
        val vSpacingDp = if (visibleRows > 1) {
            (slackH / (visibleRows - 1)).coerceIn(baseSpacingDp, baseSpacingDp * 2.2f)
        } else {
            baseSpacingDp
        }

        val lockedWidthDp = (cols * tileWidthDp + (cols - 1) * hSpacingDp + popPaddingDp * 2f)
            .coerceAtMost(availW)
        val lockedHeightDp = (visibleRows * tileHeightDp + (visibleRows - 1) * vSpacingDp + popPaddingDp * 2f)
            .coerceAtMost(availH)
        val focusPopScale = (1f + (2f * (popPaddingDp - 0.5f) / maxOf(tileWidthDp, tileHeightDp)))
            .coerceIn(1.045f, 1.075f)

        return ExactGridMetrics(
            columns = cols,
            visibleRows = visibleRows,
            spacingDp = hSpacingDp,
            outerPaddingDp = safePad,
            tileWidthDp = tileWidthDp,
            tileHeightDp = tileHeightDp,
            titleAreaHeightDp = titleH,
            artHeightDp = artHeightDp,
            popPaddingDp = popPaddingDp,
            lockedWidthDp = lockedWidthDp,
            lockedHeightDp = lockedHeightDp,
            focusPopScale = focusPopScale,
            verticalSpacingDp = vSpacingDp
        )
    }

    fun computeExactListMetrics(
        viewportHeightDp: Float,
        density: com.kvn92.arcds.data.model.LibraryDisplayDensity,
        outerPaddingDp: Float = 6f
    ): ExactListMetrics {
        val safeDensity = density.coerceForList()
        val (targetRowH, spacingDp, titleFontSp, metaFontSp) = when (safeDensity) {
            com.kvn92.arcds.data.model.LibraryDisplayDensity.LARGE -> Quadruple(64f, 6f, 15.5f, 11f)
            else -> Quadruple(48f, 5f, 14f, 10.5f)
        }
        val safePad = outerPaddingDp.coerceAtLeast(0f)
        val availH = (viewportHeightDp - safePad * 2f).coerceAtLeast(80f)
        val visibleRows = maxOf(2, kotlin.math.floor((availH + spacingDp) / (targetRowH + spacingDp)).toInt())
        val rowHeightDp = kotlin.math.floor((availH - spacingDp * (visibleRows - 1)) / visibleRows).coerceAtLeast(36f)
        val thumbSizeDp = (rowHeightDp - if (rowHeightDp >= 52f) 14f else 8f).coerceIn(22f, 76f)
        val lockedHeightDp = (visibleRows * rowHeightDp + (visibleRows - 1) * spacingDp)
            .coerceAtMost(viewportHeightDp.coerceAtLeast(80f))
        return ExactListMetrics(
            visibleRows = visibleRows,
            spacingDp = spacingDp,
            outerPaddingDp = safePad,
            rowHeightDp = rowHeightDp,
            thumbSizeDp = thumbSizeDp,
            titleFontSp = titleFontSp,
            metaFontSp = metaFontSp,
            showMetaSubline = rowHeightDp >= 40f,
            lockedHeightDp = lockedHeightDp
        )
    }

    private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    /**
     * Explicit window top-row tracker guaranteeing [focusedIndex]'s row is always inside
     * `[topRow .. topRow + visibleRows - 1]` when navigating with D-pad (including stepping back up
     * from the bottom row where Compose's raw `firstVisibleItemIndex` can report a sliver of the row above).
     */
    fun resolveWindowTopRow(
        focusedIndex: Int,
        currentTopRow: Int,
        columns: Int,
        visibleRows: Int,
        totalCount: Int
    ): Int {
        if (totalCount <= 0 || columns <= 0 || visibleRows <= 0) return 0
        val safeFocused = focusedIndex.coerceIn(0, totalCount - 1)
        val focusedRow = safeFocused / columns
        val lastRow = (totalCount - 1) / columns
        val maxTopRow = (lastRow - visibleRows + 1).coerceAtLeast(0)
        var nextTop = currentTopRow.coerceIn(0, maxTopRow)
        if (focusedRow < nextTop) nextTop = focusedRow
        if (focusedRow >= nextTop + visibleRows) nextTop = focusedRow - visibleRows + 1
        return nextTop.coerceIn(0, maxTopRow)
    }

    /**
     * Resyncs explicit `topRow` from the first mostly-visible row after free touch dragging.
     */
    fun resolveVisibleTopRowAfterTouchScroll(
        firstVisibleIndex: Int,
        firstVisibleItemScrollOffsetPx: Int,
        rowStridePx: Float,
        columns: Int,
        totalCount: Int,
        visibleRows: Int
    ): Int {
        if (totalCount <= 0 || columns <= 0 || visibleRows <= 0) return 0
        val lastRow = (totalCount - 1) / columns
        val maxTopRow = (lastRow - visibleRows + 1).coerceAtLeast(0)
        val baseRow = firstVisibleIndex.coerceIn(0, totalCount - 1) / columns
        val adjustedRow = if (rowStridePx > 0f && firstVisibleItemScrollOffsetPx > rowStridePx * 0.35f) {
            baseRow + 1
        } else {
            baseRow
        }
        return adjustedRow.coerceIn(0, maxTopRow)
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
