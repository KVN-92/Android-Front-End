package com.kvn92.arcds.data.model

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Identifies which screen in the Library/RomM browsing hierarchy is being customized.
 */
enum class LibraryScreenScope(
    val label: String,
    val shortLabel: String,
    val studioTitle: String
) {
    CONSOLE_SCREEN("Console Screen", "Consoles", "Console Screen Studio"),
    GAMES_SCREEN("Games Screen", "Games", "Games Screen Studio")
}

/**
 * Interchangeable presentation engine selectable on BOTH the Console Screen and the Games Screen.
 */
enum class LibraryViewEngine(
    val label: String,
    val shortLabel: String,
    val summary: String
) {
    CAROUSEL_3D("3D Carousel", "3D Carousel", "3D CoverFlow cards with tilt, depth, and physics"),
    GRID("Grid", "Grid", "Multi-column cover-art grid with 2D controller navigation"),
    LIST("List", "List", "Clean vertical rows with optional thumbnails and banners"),
    COVER_STRIP("Cover Strip", "Strip", "Single-row horizontal poster showcase"),
    BOOKSHELF("Bookshelf", "Bookshelf", "Alphabetical collector shelves with 3D pull-out game boxes");

    companion object {
        fun fromStored(raw: String?): LibraryViewEngine =
            entries.firstOrNull { it.name == raw } ?: LIST
    }
}

/**
 * Presentation mode shared by Console Menu (Carousel/Grid/List) and Game Library
 * (Carousel/Grid/List/Bookshelf).
 */
enum class LibraryViewMode(val label: String) {
    CAROUSEL("Carousel"),
    GRID("Grid"),
    LIST("List"),
    BOOKSHELF("Bookshelf");

    fun toViewEngine(): LibraryViewEngine = when (this) {
        CAROUSEL -> LibraryViewEngine.CAROUSEL_3D
        GRID -> LibraryViewEngine.GRID
        LIST -> LibraryViewEngine.LIST
        BOOKSHELF -> LibraryViewEngine.BOOKSHELF
    }

    fun coerceForConsoles(): LibraryViewMode = if (this == BOOKSHELF) CAROUSEL else this

    companion object {
        val consoleEntries: List<LibraryViewMode> = listOf(CAROUSEL, GRID, LIST)
        val gameEntries: List<LibraryViewMode> = listOf(CAROUSEL, GRID, LIST, BOOKSHELF)

        fun fromStored(raw: String?, default: LibraryViewMode = CAROUSEL): LibraryViewMode = when (raw) {
            "CAROUSEL", "CAROUSEL_3D", "COVER_STRIP" -> CAROUSEL
            "GRID" -> GRID
            "LIST" -> LIST
            "BOOKSHELF" -> BOOKSHELF
            else -> default
        }

        fun fromStoredForConsoles(raw: String?, default: LibraryViewMode = CAROUSEL): LibraryViewMode =
            fromStored(raw, default).coerceForConsoles()
    }
}

/**
 * Adaptive exact-fit viewport densities for Grid (Large..Small), List (Large..Medium + 3D Cylinder),
 * and Bookshelf (Large = 2 shelves, Medium = 3 shelves, Small = 4 shelves).
 */
enum class LibraryDisplayDensity(
    val label: String,
    val dualGridColumns: Int,
    val dualGridRows: Int,
    val singleGridColumns: Int,
    val singleGridRows: Int,
    val listVisibleRows: Int,
    val bookshelfVisibleShelves: Int = 3
) {
    LARGE("Large", 4, 2, 2, 3, 6, 2),
    MEDIUM("Medium", 5, 3, 3, 3, 8, 3),
    SMALL("Small", 6, 3, 3, 4, 8, 4),
    CYLINDER("Cylinder", 5, 3, 3, 3, 7, 3);

    fun gridColumns(isSingleScreen: Boolean): Int =
        if (isSingleScreen) singleGridColumns else dualGridColumns

    fun gridRows(isSingleScreen: Boolean): Int =
        if (isSingleScreen) singleGridRows else dualGridRows

    fun coerceForGrid(): LibraryDisplayDensity = if (this in gridEntries) this else MEDIUM

    fun coerceForList(): LibraryDisplayDensity = if (this in listEntries) this else MEDIUM

    fun coerceForBookshelf(): LibraryDisplayDensity = if (this in bookshelfEntries) this else MEDIUM

    companion object {
        val gridEntries: List<LibraryDisplayDensity> = listOf(LARGE, MEDIUM, SMALL)
        val listEntries: List<LibraryDisplayDensity> = listOf(LARGE, MEDIUM, CYLINDER)
        val bookshelfEntries: List<LibraryDisplayDensity> = listOf(LARGE, MEDIUM, SMALL)

        fun fromStored(raw: String?): LibraryDisplayDensity = when (raw) {
            "XSMALL" -> SMALL
            "CYLINDER" -> CYLINDER
            else -> entries.firstOrNull { it.name == raw } ?: MEDIUM
        }

        fun fromStoredForGrid(raw: String?): LibraryDisplayDensity = when (raw) {
            "XSMALL" -> SMALL
            "CYLINDER" -> MEDIUM
            else -> gridEntries.firstOrNull { it.name == raw } ?: MEDIUM
        }

        fun fromStoredForList(raw: String?): LibraryDisplayDensity = when (raw) {
            "SMALL", "XSMALL" -> MEDIUM
            "CYLINDER" -> CYLINDER
            else -> listEntries.firstOrNull { it.name == raw } ?: MEDIUM
        }

        fun fromStoredForBookshelf(raw: String?): LibraryDisplayDensity = when (raw) {
            "XSMALL" -> SMALL
            "CYLINDER" -> MEDIUM
            else -> bookshelfEntries.firstOrNull { it.name == raw } ?: MEDIUM
        }
    }
}

/**
 * Independent metadata / details pane placement usable with ANY [LibraryViewEngine].
 */
enum class MetadataPlacement(
    val label: String,
    val summary: String
) {
    SIDE_SPLIT("Side Split", "Art & metadata panel alongside the browse area"),
    BOTTOM_COMPACT("Bottom Compact", "Full-width browse area with sleek single-line footer"),
    BOTTOM_DETAILED("Bottom Detailed", "Full-width browse area with rich info strip underneath"),
    OFF("Off (Hidden)", "Pure full-screen artwork with metadata pane removed");

    val hasSidePane: Boolean get() = this == SIDE_SPLIT
    val hasBottomBar: Boolean get() = this == BOTTOM_COMPACT || this == BOTTOM_DETAILED

    companion object {
        fun fromStored(raw: String?): MetadataPlacement =
            entries.firstOrNull { it.name == raw } ?: SIDE_SPLIT
    }
}

enum class MetadataPaneSide(val label: String) {
    LEFT("Left Side"),
    RIGHT("Right Side");

    companion object {
        fun fromStored(raw: String?): MetadataPaneSide =
            entries.firstOrNull { it.name == raw } ?: LEFT
    }
}

enum class BoxArtAspectMode(
    val label: String,
    val fixedRatio: Float?
) {
    AUTO("Auto (Native)", null),
    PORTRAIT_2_3("2:3 Portrait", 2f / 3f),
    SQUARE_1_1("1:1 Square", 1f),
    WIDE_16_9("16:9 Wide", 16f / 9f),
    CLASSIC_4_3("4:3 Classic", 4f / 3f);

    companion object {
        fun fromStored(raw: String?): BoxArtAspectMode =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

enum class MixedAspectAlignment(val label: String) {
    UNIFORM("Uniform Cells"),
    NATURAL("Natural Per-Game");

    companion object {
        fun fromStored(raw: String?): MixedAspectAlignment =
            entries.firstOrNull { it.name == raw } ?: UNIFORM
    }
}

enum class TileArtSource(val label: String) {
    PRIMARY_ART("Box / Hardware Art"),
    SECONDARY_ART("Screenshot / Logo"),
    HERO_BANNER("Hero Banner");

    companion object {
        fun fromStored(raw: String?): TileArtSource =
            entries.firstOrNull { it.name == raw } ?: PRIMARY_ART
    }
}

enum class BoxArtFitMode(val label: String) {
    FILL_CROP("Fill / Crop"),
    FIT_WHOLE("Fit Whole Cover");

    companion object {
        fun fromStored(raw: String?): BoxArtFitMode =
            entries.firstOrNull { it.name == raw } ?: FILL_CROP
    }
}

enum class MissingArtFallbackStyle(val label: String) {
    JEWEL_PLATE("Platform Jewel"),
    RETRO_CARTRIDGE("Retro Cartridge"),
    MINIMAL_TEXT("Minimal Text"),
    SOLID_GLASS("Solid Glass");

    companion object {
        fun fromStored(raw: String?): MissingArtFallbackStyle =
            entries.firstOrNull { it.name == raw } ?: JEWEL_PLATE
    }
}

enum class ListRowStyle(val label: String) {
    GLASS_PILLS("Glass Pills"),
    MINIMAL_CLEAN("Minimal Clean"),
    ART_BANNERS("Art Banners"),
    STRIPED("Subtle Striped");

    companion object {
        fun fromStored(raw: String?): ListRowStyle =
            entries.firstOrNull { it.name == raw } ?: GLASS_PILLS
    }
}

enum class ListRowDensity(
    val label: String,
    val rowHeightDp: Float
) {
    COMPACT("Compact", 46f),
    COMFORTABLE("Comfortable", 58f),
    SPACIOUS("Spacious", 72f);

    companion object {
        fun fromStored(raw: String?): ListRowDensity =
            entries.firstOrNull { it.name == raw } ?: COMFORTABLE
    }
}

enum class FocusBorderStyle(val label: String) {
    NEON("Neon Glow"),
    GLASS("Glass Bevel"),
    CHROME("Chrome Rim"),
    CORNER_BRACKETS("Corner Brackets"),
    NONE("Borderless");

    companion object {
        fun fromStored(raw: String?): FocusBorderStyle =
            entries.firstOrNull { it.name == raw } ?: NEON
    }
}

enum class AccentColorSource(val label: String) {
    PLATFORM_AUTO("Platform Auto"),
    GLOBAL_THEME("Global Theme"),
    MONOCHROME_WHITE("Monochrome White");

    companion object {
        fun fromStored(raw: String?): AccentColorSource =
            entries.firstOrNull { it.name == raw } ?: PLATFORM_AUTO
    }
}

enum class TitleDisplayMode(val label: String) {
    BELOW_TILE("Below Tile"),
    OVERLAY_GRADIENT("Overlay Gradient"),
    FOCUSED_ONLY("Focused Only"),
    OFF("Hidden");

    companion object {
        fun fromStored(raw: String?): TitleDisplayMode =
            entries.firstOrNull { it.name == raw } ?: BELOW_TILE
    }
}

enum class LongTitleMode(val label: String) {
    MARQUEE("Marquee Scroll"),
    TWO_LINE_WRAP("2-Line Wrap"),
    SINGLE_LINE("1-Line Ellipsis");

    companion object {
        fun fromStored(raw: String?): LongTitleMode =
            entries.firstOrNull { it.name == raw } ?: MARQUEE
    }
}

enum class BadgeVisibilityMode(val label: String) {
    FOCUSED_ONLY("Focused Only"),
    ALL_TILES("All Tiles");

    companion object {
        fun fromStored(raw: String?): BadgeVisibilityMode =
            entries.firstOrNull { it.name == raw } ?: ALL_TILES
    }
}

enum class BadgeCornerPlacement(val label: String) {
    TOP_RIGHT("Top-Right"),
    BOTTOM_RIGHT("Bottom-Right"),
    BOTTOM_BAR("Bottom Strip");

    companion object {
        fun fromStored(raw: String?): BadgeCornerPlacement =
            entries.firstOrNull { it.name == raw } ?: TOP_RIGHT
    }
}

enum class BackdropMotionMode(val label: String) {
    CROSSFADE("Smooth Crossfade"),
    KEN_BURNS("Slow Ken Burns"),
    PARALLAX("Subtle Parallax"),
    STATIC("Static Instant");

    companion object {
        fun fromStored(raw: String?): BackdropMotionMode =
            entries.firstOrNull { it.name == raw } ?: CROSSFADE
    }
}

enum class LibraryFocusAnimation(
    val label: String,
    val summary: String
) {
    SMOOTH_GLIDE("Smooth Glide", "Clean critically-damped focus glide"),
    ARCADE_POP("Arcade Pop", "Punchy elastic bounce on focused card"),
    SNAPPY_DETENT("Snappy Detent", "Fast mechanical arcade click-stop"),
    TILT_SHIFT_3D("3D Tilt Shift", "Focused cover leans slightly in 3D space"),
    CASCADE_REVEAL("Cascade Reveal", "Staggered entrance wave when opening folder");

    companion object {
        fun fromStored(raw: String?): LibraryFocusAnimation =
            entries.firstOrNull { it.name == raw } ?: SMOOTH_GLIDE
    }
}

enum class GridScrollBehavior(val label: String) {
    SMOOTH_FREE("Smooth Free"),
    SNAPPED_PAGING("Snapped Rows");

    companion object {
        fun fromStored(raw: String?): GridScrollBehavior =
            entries.firstOrNull { it.name == raw } ?: SMOOTH_FREE
    }
}

enum class ScrollAnchorMode(val label: String) {
    ALWAYS_CENTERED("Center Focused"),
    EDGE_PINNED("Natural Edges");

    companion object {
        fun fromStored(raw: String?): ScrollAnchorMode =
            entries.firstOrNull { it.name == raw } ?: EDGE_PINNED
    }
}

enum class FolderTransitionStyle(val label: String) {
    ZOOM_MORPH("Zoom Morph"),
    CROSSFADE("Crossfade"),
    SLIDE_PUSH("Slide Push"),
    INSTANT_CUT("Instant Cut");

    companion object {
        fun fromStored(raw: String?): FolderTransitionStyle =
            entries.firstOrNull { it.name == raw } ?: ZOOM_MORPH
    }
}

enum class TileTapBehavior(val label: String) {
    FOCUS_THEN_LAUNCH("Focus Then Launch"),
    INSTANT_LAUNCH("Instant Launch");

    companion object {
        fun fromStored(raw: String?): TileTapBehavior =
            entries.firstOrNull { it.name == raw } ?: FOCUS_THEN_LAUNCH
    }
}

enum class TopHubBarMode(val label: String) {
    ALWAYS_VISIBLE("Always Visible"),
    AUTO_HIDE("Auto-Hide"),
    COMPACT_PILL("Compact Pill"),
    HIDDEN("Hidden");

    companion object {
        fun fromStored(raw: String?): TopHubBarMode =
            entries.firstOrNull { it.name == raw } ?: ALWAYS_VISIBLE
    }
}

enum class DualScreenCompanionMode(val label: String) {
    FULL_INFO("Full Art & Info"),
    ART_ONLY("Full Box Art"),
    QUICK_LAUNCH("Quick Launch Card"),
    OFF("Minimal / Off");

    companion object {
        fun fromStored(raw: String?): DualScreenCompanionMode =
            entries.firstOrNull { it.name == raw } ?: FULL_INFO
    }
}

enum class ConsoleSortOrder(val label: String) {
    ALPHABETICAL("A–Z"),
    RELEASE_YEAR("Release Year"),
    BRAND("Brand"),
    CONSOLE_TYPE("Console Type"),
    MOST_GAMES("Most Games"),
    MOST_PLAYED("Most Played");

    companion object {
        val userEntries: List<ConsoleSortOrder> = listOf(
            ALPHABETICAL,
            RELEASE_YEAR,
            BRAND,
            CONSOLE_TYPE
        )

        fun fromStored(raw: String?): ConsoleSortOrder =
            entries.firstOrNull { it.name == raw } ?: ALPHABETICAL
    }
}

enum class SmartFoldersPlacement(val label: String) {
    TOP("Start of List"),
    BOTTOM("End of List"),
    HIDDEN("Hidden");

    companion object {
        fun fromStored(raw: String?): SmartFoldersPlacement =
            entries.firstOrNull { it.name == raw } ?: TOP
    }
}

enum class MetadataHeaderStyle(val label: String) {
    CLEAR_LOGO("Clear Logo"),
    PLAIN_TITLE("Plain Title");

    companion object {
        fun fromStored(raw: String?): MetadataHeaderStyle =
            entries.firstOrNull { it.name == raw } ?: CLEAR_LOGO
    }
}

/**
 * Quick view-mode presets surfaced in the in-folder `L3` Sort & Filter overlay for instant toggling.
 */
enum class QuickFolderViewPreset(
    val label: String,
    val viewEngine: LibraryViewEngine,
    val metadataPlacement: MetadataPlacement
) {
    SPLIT_LIST("Split List", LibraryViewEngine.LIST, MetadataPlacement.SIDE_SPLIT),
    SPLIT_GRID("Split Grid", LibraryViewEngine.GRID, MetadataPlacement.SIDE_SPLIT),
    FULL_GRID("Full Grid", LibraryViewEngine.GRID, MetadataPlacement.BOTTOM_COMPACT),
    FULL_LIST("Full List", LibraryViewEngine.LIST, MetadataPlacement.OFF),
    COVER_STRIP("Cover Strip", LibraryViewEngine.COVER_STRIP, MetadataPlacement.BOTTOM_DETAILED),
    CAROUSEL_3D("3D Carousel", LibraryViewEngine.CAROUSEL_3D, MetadataPlacement.BOTTOM_COMPACT);

    fun applyTo(config: LibraryScreenCustomizationConfig): LibraryScreenCustomizationConfig =
        config.copy(
            viewEngine = viewEngine,
            metadataPlacement = metadataPlacement
        ).sanitized()

    companion object {
        fun fromConfig(config: LibraryScreenCustomizationConfig): QuickFolderViewPreset = when (config.viewEngine) {
            LibraryViewEngine.CAROUSEL_3D -> CAROUSEL_3D
            LibraryViewEngine.COVER_STRIP -> COVER_STRIP
            LibraryViewEngine.GRID -> if (config.metadataPlacement.hasSidePane) SPLIT_GRID else FULL_GRID
            LibraryViewEngine.LIST -> if (config.metadataPlacement.hasSidePane) SPLIT_LIST else FULL_LIST
            LibraryViewEngine.BOOKSHELF -> FULL_LIST
        }
    }
}

/**
 * Starter presets selectable inside the Studio Presets tab for either Console Screen or Games Screen.
 */
enum class LibraryScreenStarterPreset(
    val label: String,
    val summary: String
) {
    ARCDS_CLASSIC("ArcDS Classic", "Signature balanced split layout"),
    FULL_POSTER_WALL("Full Poster Wall", "Edge-to-edge box-art grid with sleek footer"),
    COMPACT_SPLIT_GRID("Compact Split Grid", "Side details paired with crisp cover grid"),
    CLEAN_FULL_LIST("Clean Full List", "Uncluttered full-width list rows"),
    CINEMA_COVER_STRIP("Cinema Cover Strip", "Sweeping horizontal poster showcase"),
    COVERFLOW_3D("3D CoverFlow", "Dramatic 3D angled CoverFlow carousel"),
    ARCADE_POP_3D("Arcade Pop 3D", "Bold outward 3D carousel with neon sweep")
}

/**
 * Five curated one-tap full-frontend bundles that style BOTH Console Screen and Games Screen together.
 */
enum class UnifiedLibraryLookBundle(
    val label: String,
    val summary: String
) {
    ARCDS_CLASSIC(
        "ArcDS Classic",
        "Console 3D CoverFlow + Games Split List"
    ),
    COVERFLOW_EVERYWHERE(
        "CoverFlow Everywhere",
        "3D CoverFlow on both Console & Games screens"
    ),
    FULL_POSTER_WALL(
        "Full Poster Wall",
        "Full-Width Console Grid + 5-Col Game Poster Wall"
    ),
    NEON_ARCADE(
        "Neon Arcade",
        "Arcade Pop 3D + Neon Sweep Split Game Grid"
    ),
    MINIMAL_HANDHELD(
        "Minimal Handheld",
        "Ultra-clean Full-Width Lists with zero clutter"
    );

    fun consoleConfig(isSingleScreen: Boolean): LibraryScreenCustomizationConfig = when (this) {
        ARCDS_CLASSIC -> LibraryScreenCustomizationConfig.defaultFor(LibraryScreenScope.CONSOLE_SCREEN, isSingleScreen)
        COVERFLOW_EVERYWHERE -> LibraryScreenCustomizationConfig.defaultFor(LibraryScreenScope.CONSOLE_SCREEN, isSingleScreen).copy(
            viewEngine = LibraryViewEngine.CAROUSEL_3D,
            metadataPlacement = if (isSingleScreen) MetadataPlacement.SIDE_SPLIT else MetadataPlacement.OFF,
            carouselConfig = CarouselCustomizationConfig.forPreset(CarouselStarterPreset.CLASSIC_COVERFLOW)
        )
        FULL_POSTER_WALL -> LibraryScreenCustomizationConfig.defaultFor(LibraryScreenScope.CONSOLE_SCREEN, isSingleScreen).copy(
            viewEngine = LibraryViewEngine.GRID,
            metadataPlacement = MetadataPlacement.BOTTOM_COMPACT,
            gridColumns = if (isSingleScreen) 4 else 5,
            boxArtAspect = BoxArtAspectMode.CLASSIC_4_3,
            cardFinish = CarouselCardFinish.OBSIDIAN_DARK,
            focusBorderStyle = FocusBorderStyle.NEON,
            backdropBlurDp = 12f,
            backdropDimPercent = 52
        )
        NEON_ARCADE -> LibraryScreenCustomizationConfig.defaultFor(LibraryScreenScope.CONSOLE_SCREEN, isSingleScreen).copy(
            viewEngine = LibraryViewEngine.CAROUSEL_3D,
            metadataPlacement = if (isSingleScreen) MetadataPlacement.SIDE_SPLIT else MetadataPlacement.OFF,
            carouselConfig = CarouselCustomizationConfig.forPreset(CarouselStarterPreset.ARCADE_POP),
            animatedBorderLightSweep = true,
            focusGlowPercent = 135,
            showAmbientTileGlow = true
        )
        MINIMAL_HANDHELD -> LibraryScreenCustomizationConfig.defaultFor(LibraryScreenScope.CONSOLE_SCREEN, isSingleScreen).copy(
            viewEngine = LibraryViewEngine.LIST,
            metadataPlacement = MetadataPlacement.OFF,
            listRowStyle = ListRowStyle.MINIMAL_CLEAN,
            listRowDensity = ListRowDensity.COMPACT,
            showDynamicBackdrop = false,
            showControllerHints = false,
            topHubBarMode = TopHubBarMode.COMPACT_PILL
        )
    }

    fun gamesConfig(isSingleScreen: Boolean): LibraryScreenCustomizationConfig = when (this) {
        ARCDS_CLASSIC -> LibraryScreenCustomizationConfig.defaultFor(LibraryScreenScope.GAMES_SCREEN, isSingleScreen)
        COVERFLOW_EVERYWHERE -> LibraryScreenCustomizationConfig.defaultFor(LibraryScreenScope.GAMES_SCREEN, isSingleScreen).copy(
            viewEngine = LibraryViewEngine.CAROUSEL_3D,
            metadataPlacement = MetadataPlacement.BOTTOM_COMPACT,
            carouselConfig = CarouselCustomizationConfig.forPreset(CarouselStarterPreset.CLASSIC_COVERFLOW).copy(
                orientationMode = CarouselOrientationMode.HORIZONTAL,
                cardAspect = CarouselCardAspect.TALL_3_4,
                showHeroConsoleTitle = true
            )
        )
        FULL_POSTER_WALL -> LibraryScreenCustomizationConfig.defaultFor(LibraryScreenScope.GAMES_SCREEN, isSingleScreen).copy(
            viewEngine = LibraryViewEngine.GRID,
            metadataPlacement = MetadataPlacement.BOTTOM_COMPACT,
            gridColumns = if (isSingleScreen) 5 else 6,
            boxArtAspect = BoxArtAspectMode.PORTRAIT_2_3,
            tileSpacingDp = 10f,
            cornerRadiusDp = 10f,
            titleDisplayMode = TitleDisplayMode.FOCUSED_ONLY,
            backdropDimPercent = 56,
            backdropBlurDp = 14f,
            focusZoomScale = 1.09f
        )
        NEON_ARCADE -> LibraryScreenCustomizationConfig.defaultFor(LibraryScreenScope.GAMES_SCREEN, isSingleScreen).copy(
            viewEngine = LibraryViewEngine.GRID,
            metadataPlacement = MetadataPlacement.SIDE_SPLIT,
            gridColumns = if (isSingleScreen) 3 else 4,
            focusBorderStyle = FocusBorderStyle.NEON,
            animatedBorderLightSweep = true,
            focusGlowPercent = 140,
            subtle3DTiltOnFocus = true,
            focusAnimation = LibraryFocusAnimation.ARCADE_POP,
            showAmbientTileGlow = true
        )
        MINIMAL_HANDHELD -> LibraryScreenCustomizationConfig.defaultFor(LibraryScreenScope.GAMES_SCREEN, isSingleScreen).copy(
            viewEngine = LibraryViewEngine.LIST,
            metadataPlacement = MetadataPlacement.OFF,
            listRowStyle = ListRowStyle.MINIMAL_CLEAN,
            listRowDensity = ListRowDensity.COMPACT,
            showDynamicBackdrop = false,
            showControllerHints = false,
            showListThumbnails = false,
            topHubBarMode = TopHubBarMode.COMPACT_PILL
        )
    }
}

/**
 * Complete interchangeable presentation configuration shared identically by BOTH
 * the Console Screen and the Games Screen (with distinct screen defaults).
 */
data class LibraryScreenCustomizationConfig(
    // --- Layout & Interchangeable View Engine ---
    val viewEngine: LibraryViewEngine = LibraryViewEngine.LIST,
    val metadataPlacement: MetadataPlacement = MetadataPlacement.SIDE_SPLIT,
    val metadataPaneSide: MetadataPaneSide = MetadataPaneSide.LEFT,
    val splitLeftPaneWeight: Float = DEFAULT_SPLIT_PANE_WEIGHT,
    val artMetadataHeightSplit: Float = DEFAULT_ART_METADATA_SPLIT,
    val outerMarginDp: Float = DEFAULT_OUTER_MARGIN_DP,
    val topHubBarMode: TopHubBarMode = TopHubBarMode.ALWAYS_VISIBLE,
    val dualScreenCompanionMode: DualScreenCompanionMode = DualScreenCompanionMode.FULL_INFO,
    val consoleSortOrder: ConsoleSortOrder = ConsoleSortOrder.ALPHABETICAL,
    val smartFoldersPlacement: SmartFoldersPlacement = SmartFoldersPlacement.TOP,
    // --- Grid, List & Cover Strip Engine ---
    val gridColumns: Int = DEFAULT_GRID_COLUMNS,
    val cardScalePercent: Int = DEFAULT_CARD_SCALE_PERCENT,
    val boxArtAspect: BoxArtAspectMode = BoxArtAspectMode.AUTO,
    val mixedAspectAlignment: MixedAspectAlignment = MixedAspectAlignment.UNIFORM,
    val tileSpacingDp: Float = DEFAULT_TILE_SPACING_DP,
    val listRowStyle: ListRowStyle = ListRowStyle.GLASS_PILLS,
    val listRowDensity: ListRowDensity = ListRowDensity.COMFORTABLE,
    val gridDensity: LibraryDisplayDensity = LibraryDisplayDensity.MEDIUM,
    val listDisplayDensity: LibraryDisplayDensity = LibraryDisplayDensity.MEDIUM,
    val bookshelfDensity: LibraryDisplayDensity = LibraryDisplayDensity.MEDIUM,
    val tileArtSource: TileArtSource = TileArtSource.PRIMARY_ART,
    val boxArtFitMode: BoxArtFitMode = BoxArtFitMode.FILL_CROP,
    val missingArtFallback: MissingArtFallbackStyle = MissingArtFallbackStyle.JEWEL_PLATE,
    // --- Card Frame, Surface & Typography ---
    val cardFinish: CarouselCardFinish = CarouselCardFinish.JEWEL,
    val accentColorSource: AccentColorSource = AccentColorSource.PLATFORM_AUTO,
    val focusBorderStyle: FocusBorderStyle = FocusBorderStyle.NEON,
    val borderThicknessDp: Float = DEFAULT_BORDER_THICKNESS_DP,
    val cornerRadiusDp: Float = DEFAULT_CORNER_RADIUS_DP,
    val focusZoomScale: Float = DEFAULT_FOCUS_ZOOM_SCALE,
    val focusGlowPercent: Int = DEFAULT_FOCUS_GLOW_PERCENT,
    val animatedBorderLightSweep: Boolean = false,
    val cardDropShadowPercent: Int = DEFAULT_DROP_SHADOW_PERCENT,
    val subtle3DTiltOnFocus: Boolean = false,
    val showClearLogoOverlayOnTiles: Boolean = false,
    val titleFontScalePercent: Int = DEFAULT_TITLE_FONT_SCALE_PERCENT,
    val longTitleMode: LongTitleMode = LongTitleMode.MARQUEE,
    // --- Dynamic Backdrop & Atmosphere ---
    val showDynamicBackdrop: Boolean = true,
    val backdropMotionMode: BackdropMotionMode = BackdropMotionMode.CROSSFADE,
    val backdropDimPercent: Int = DEFAULT_BACKDROP_DIM_PERCENT,
    val backdropBlurDp: Float = DEFAULT_BACKDROP_BLUR_DP,
    val showAmbientTileGlow: Boolean = true,
    val unfocusedDimPercent: Int = DEFAULT_UNFOCUSED_DIM_PERCENT,
    val unfocusedMonochromeFade: Boolean = false,
    // --- Motion, Scrolling & Interaction ---
    val focusAnimation: LibraryFocusAnimation = LibraryFocusAnimation.SMOOTH_GLIDE,
    val scrollBehavior: GridScrollBehavior = GridScrollBehavior.SMOOTH_FREE,
    val scrollAnchorMode: ScrollAnchorMode = ScrollAnchorMode.EDGE_PINNED,
    val wrapRowEdges: Boolean = false,
    val folderTransition: FolderTransitionStyle = FolderTransitionStyle.ZOOM_MORPH,
    val tileTapBehavior: TileTapBehavior = TileTapBehavior.FOCUS_THEN_LAUNCH,
    val idleScreenshotCycle: Boolean = false,
    // --- Modular HUD & Screen Element Toggles ---
    val titleDisplayMode: TitleDisplayMode = TitleDisplayMode.BELOW_TILE,
    val badgeVisibilityMode: BadgeVisibilityMode = BadgeVisibilityMode.ALL_TILES,
    val badgeCornerPlacement: BadgeCornerPlacement = BadgeCornerPlacement.TOP_RIGHT,
    val showFolderHeaderBar: Boolean = true,
    val showGameCountBadges: Boolean = true,
    val showConsoleSpecsAndYear: Boolean = true,
    val showRecentlyPlayedShelf: Boolean = true,
    val showControllerHints: Boolean = true,
    val showSortFilterChip: Boolean = true,
    val showAlphabetRail: Boolean = true,
    val showSynopsisInPane: Boolean = true,
    val metadataHeaderStyle: MetadataHeaderStyle = MetadataHeaderStyle.CLEAR_LOGO,
    val showPlaytimeAndRaStats: Boolean = true,
    val showStatusBadges: Boolean = true,
    val showRatingYearPill: Boolean = true,
    val showRaProgressBadge: Boolean = true,
    val showMultiDiscBadge: Boolean = true,
    val showEmulatorPill: Boolean = false,
    val showListThumbnails: Boolean = true,
    val showPositionCounter: Boolean = true,
    // --- Embedded 3D Carousel Tuning (active whenever viewEngine == CAROUSEL_3D) ---
    val carouselConfig: CarouselCustomizationConfig = CarouselCustomizationConfig.Default
) {
    fun sanitized(): LibraryScreenCustomizationConfig = copy(
        splitLeftPaneWeight = round2(splitLeftPaneWeight.coerceIn(MIN_SPLIT_PANE_WEIGHT, MAX_SPLIT_PANE_WEIGHT)),
        artMetadataHeightSplit = round2(artMetadataHeightSplit.coerceIn(MIN_ART_METADATA_SPLIT, MAX_ART_METADATA_SPLIT)),
        outerMarginDp = outerMarginDp.coerceIn(MIN_OUTER_MARGIN_DP, MAX_OUTER_MARGIN_DP).roundToInt().toFloat(),
        gridColumns = gridColumns.coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS),
        cardScalePercent = cardScalePercent.coerceIn(MIN_CARD_SCALE_PERCENT, MAX_CARD_SCALE_PERCENT),
        tileSpacingDp = tileSpacingDp.coerceIn(MIN_TILE_SPACING_DP, MAX_TILE_SPACING_DP).roundToInt().toFloat(),
        borderThicknessDp = round1(borderThicknessDp.coerceIn(MIN_BORDER_THICKNESS_DP, MAX_BORDER_THICKNESS_DP)),
        cornerRadiusDp = cornerRadiusDp.coerceIn(MIN_CORNER_RADIUS_DP, MAX_CORNER_RADIUS_DP).roundToInt().toFloat(),
        focusZoomScale = round2(focusZoomScale.coerceIn(MIN_FOCUS_ZOOM_SCALE, MAX_FOCUS_ZOOM_SCALE)),
        focusGlowPercent = focusGlowPercent.coerceIn(MIN_PERCENT_0, MAX_PERCENT_150),
        cardDropShadowPercent = cardDropShadowPercent.coerceIn(MIN_PERCENT_0, MAX_PERCENT_150),
        titleFontScalePercent = titleFontScalePercent.coerceIn(MIN_TITLE_FONT_SCALE, MAX_TITLE_FONT_SCALE),
        backdropDimPercent = backdropDimPercent.coerceIn(MIN_BACKDROP_DIM, MAX_BACKDROP_DIM),
        backdropBlurDp = backdropBlurDp.coerceIn(MIN_BACKDROP_BLUR_DP, MAX_BACKDROP_BLUR_DP).roundToInt().toFloat(),
        unfocusedDimPercent = unfocusedDimPercent.coerceIn(MIN_UNFOCUSED_DIM, MAX_UNFOCUSED_DIM),
        gridDensity = gridDensity.coerceForGrid(),
        listDisplayDensity = listDisplayDensity.coerceForList(),
        carouselConfig = carouselConfig.sanitized()
    )

    fun visuallyEquals(other: LibraryScreenCustomizationConfig): Boolean {
        val a = sanitized()
        val b = other.sanitized()
        return a.viewEngine == b.viewEngine &&
            a.metadataPlacement == b.metadataPlacement &&
            a.metadataPaneSide == b.metadataPaneSide &&
            abs(a.splitLeftPaneWeight - b.splitLeftPaneWeight) < 0.005f &&
            abs(a.artMetadataHeightSplit - b.artMetadataHeightSplit) < 0.005f &&
            abs(a.outerMarginDp - b.outerMarginDp) < 0.5f &&
            a.topHubBarMode == b.topHubBarMode &&
            a.dualScreenCompanionMode == b.dualScreenCompanionMode &&
            a.consoleSortOrder == b.consoleSortOrder &&
            a.smartFoldersPlacement == b.smartFoldersPlacement &&
            a.gridColumns == b.gridColumns &&
            a.cardScalePercent == b.cardScalePercent &&
            a.boxArtAspect == b.boxArtAspect &&
            a.mixedAspectAlignment == b.mixedAspectAlignment &&
            abs(a.tileSpacingDp - b.tileSpacingDp) < 0.5f &&
            a.listRowStyle == b.listRowStyle &&
            a.listRowDensity == b.listRowDensity &&
            a.gridDensity == b.gridDensity &&
            a.listDisplayDensity == b.listDisplayDensity &&
            a.tileArtSource == b.tileArtSource &&
            a.boxArtFitMode == b.boxArtFitMode &&
            a.missingArtFallback == b.missingArtFallback &&
            a.cardFinish == b.cardFinish &&
            a.accentColorSource == b.accentColorSource &&
            a.focusBorderStyle == b.focusBorderStyle &&
            abs(a.borderThicknessDp - b.borderThicknessDp) < 0.05f &&
            abs(a.cornerRadiusDp - b.cornerRadiusDp) < 0.5f &&
            abs(a.focusZoomScale - b.focusZoomScale) < 0.005f &&
            a.focusGlowPercent == b.focusGlowPercent &&
            a.animatedBorderLightSweep == b.animatedBorderLightSweep &&
            a.cardDropShadowPercent == b.cardDropShadowPercent &&
            a.subtle3DTiltOnFocus == b.subtle3DTiltOnFocus &&
            a.showClearLogoOverlayOnTiles == b.showClearLogoOverlayOnTiles &&
            a.titleFontScalePercent == b.titleFontScalePercent &&
            a.longTitleMode == b.longTitleMode &&
            a.showDynamicBackdrop == b.showDynamicBackdrop &&
            a.backdropMotionMode == b.backdropMotionMode &&
            a.backdropDimPercent == b.backdropDimPercent &&
            abs(a.backdropBlurDp - b.backdropBlurDp) < 0.5f &&
            a.showAmbientTileGlow == b.showAmbientTileGlow &&
            a.unfocusedDimPercent == b.unfocusedDimPercent &&
            a.unfocusedMonochromeFade == b.unfocusedMonochromeFade &&
            a.focusAnimation == b.focusAnimation &&
            a.scrollBehavior == b.scrollBehavior &&
            a.scrollAnchorMode == b.scrollAnchorMode &&
            a.wrapRowEdges == b.wrapRowEdges &&
            a.folderTransition == b.folderTransition &&
            a.tileTapBehavior == b.tileTapBehavior &&
            a.idleScreenshotCycle == b.idleScreenshotCycle &&
            a.titleDisplayMode == b.titleDisplayMode &&
            a.badgeVisibilityMode == b.badgeVisibilityMode &&
            a.badgeCornerPlacement == b.badgeCornerPlacement &&
            a.showFolderHeaderBar == b.showFolderHeaderBar &&
            a.showGameCountBadges == b.showGameCountBadges &&
            a.showConsoleSpecsAndYear == b.showConsoleSpecsAndYear &&
            a.showRecentlyPlayedShelf == b.showRecentlyPlayedShelf &&
            a.showControllerHints == b.showControllerHints &&
            a.showSortFilterChip == b.showSortFilterChip &&
            a.showAlphabetRail == b.showAlphabetRail &&
            a.showSynopsisInPane == b.showSynopsisInPane &&
            a.metadataHeaderStyle == b.metadataHeaderStyle &&
            a.showPlaytimeAndRaStats == b.showPlaytimeAndRaStats &&
            a.showStatusBadges == b.showStatusBadges &&
            a.showRatingYearPill == b.showRatingYearPill &&
            a.showRaProgressBadge == b.showRaProgressBadge &&
            a.showMultiDiscBadge == b.showMultiDiscBadge &&
            a.showEmulatorPill == b.showEmulatorPill &&
            a.showListThumbnails == b.showListThumbnails &&
            a.showPositionCounter == b.showPositionCounter &&
            a.carouselConfig.visuallyEquals(b.carouselConfig)
    }

    /**
     * Copies shared visual, engine, card, backdrop, motion, and carousel styling from another screen
     * while keeping destination-appropriate screen scope intact.
     */
    fun copyVisualStyleFrom(source: LibraryScreenCustomizationConfig): LibraryScreenCustomizationConfig =
        source.sanitized()

    fun summaryBadge(): String = when (viewEngine) {
        LibraryViewEngine.CAROUSEL_3D -> {
            val preset = carouselConfig.matchingPreset()?.label ?: "3D Carousel"
            val meta = if (metadataPlacement == MetadataPlacement.OFF) "Full" else metadataPlacement.label
            "$preset • $meta"
        }
        LibraryViewEngine.GRID -> {
            val mode = if (metadataPlacement.hasSidePane) "Split Grid" else "Full Grid"
            "$mode • ${gridColumns} Cols"
        }
        LibraryViewEngine.LIST -> {
            val mode = if (metadataPlacement.hasSidePane) "Split List" else "Full List"
            "$mode • ${listRowStyle.label}"
        }
        LibraryViewEngine.COVER_STRIP -> "Cover Strip • ${boxArtAspect.label}"
        LibraryViewEngine.BOOKSHELF -> "Bookshelf • ${bookshelfDensity.coerceForBookshelf().bookshelfVisibleShelves} Shelves"
    }

    fun shortSummary(): String = summaryBadge()

    fun toJson(): String {
        val c = sanitized()
        return buildString {
            append('{')
            append("\"viewEngine\":\""); append(c.viewEngine.name); append("\",")
            append("\"metadataPlacement\":\""); append(c.metadataPlacement.name); append("\",")
            append("\"metadataPaneSide\":\""); append(c.metadataPaneSide.name); append("\",")
            append("\"splitLeftPaneWeight\":"); append(c.splitLeftPaneWeight); append(',')
            append("\"artMetadataHeightSplit\":"); append(c.artMetadataHeightSplit); append(',')
            append("\"outerMarginDp\":"); append(c.outerMarginDp); append(',')
            append("\"topHubBarMode\":\""); append(c.topHubBarMode.name); append("\",")
            append("\"dualScreenCompanionMode\":\""); append(c.dualScreenCompanionMode.name); append("\",")
            append("\"consoleSortOrder\":\""); append(c.consoleSortOrder.name); append("\",")
            append("\"smartFoldersPlacement\":\""); append(c.smartFoldersPlacement.name); append("\",")
            append("\"gridColumns\":"); append(c.gridColumns); append(',')
            append("\"cardScalePercent\":"); append(c.cardScalePercent); append(',')
            append("\"boxArtAspect\":\""); append(c.boxArtAspect.name); append("\",")
            append("\"mixedAspectAlignment\":\""); append(c.mixedAspectAlignment.name); append("\",")
            append("\"tileSpacingDp\":"); append(c.tileSpacingDp); append(',')
            append("\"listRowStyle\":\""); append(c.listRowStyle.name); append("\",")
            append("\"listRowDensity\":\""); append(c.listRowDensity.name); append("\",")
            append("\"gridDensity\":\""); append(c.gridDensity.name); append("\",")
            append("\"listDisplayDensity\":\""); append(c.listDisplayDensity.name); append("\",")
            append("\"bookshelfDensity\":\""); append(c.bookshelfDensity.coerceForBookshelf().name); append("\",")
            append("\"tileArtSource\":\""); append(c.tileArtSource.name); append("\",")
            append("\"boxArtFitMode\":\""); append(c.boxArtFitMode.name); append("\",")
            append("\"missingArtFallback\":\""); append(c.missingArtFallback.name); append("\",")
            append("\"cardFinish\":\""); append(c.cardFinish.name); append("\",")
            append("\"accentColorSource\":\""); append(c.accentColorSource.name); append("\",")
            append("\"focusBorderStyle\":\""); append(c.focusBorderStyle.name); append("\",")
            append("\"borderThicknessDp\":"); append(c.borderThicknessDp); append(',')
            append("\"cornerRadiusDp\":"); append(c.cornerRadiusDp); append(',')
            append("\"focusZoomScale\":"); append(c.focusZoomScale); append(',')
            append("\"focusGlowPercent\":"); append(c.focusGlowPercent); append(',')
            append("\"animatedBorderLightSweep\":"); append(c.animatedBorderLightSweep); append(',')
            append("\"cardDropShadowPercent\":"); append(c.cardDropShadowPercent); append(',')
            append("\"subtle3DTiltOnFocus\":"); append(c.subtle3DTiltOnFocus); append(',')
            append("\"showClearLogoOverlayOnTiles\":"); append(c.showClearLogoOverlayOnTiles); append(',')
            append("\"titleFontScalePercent\":"); append(c.titleFontScalePercent); append(',')
            append("\"longTitleMode\":\""); append(c.longTitleMode.name); append("\",")
            append("\"showDynamicBackdrop\":"); append(c.showDynamicBackdrop); append(',')
            append("\"backdropMotionMode\":\""); append(c.backdropMotionMode.name); append("\",")
            append("\"backdropDimPercent\":"); append(c.backdropDimPercent); append(',')
            append("\"backdropBlurDp\":"); append(c.backdropBlurDp); append(',')
            append("\"showAmbientTileGlow\":"); append(c.showAmbientTileGlow); append(',')
            append("\"unfocusedDimPercent\":"); append(c.unfocusedDimPercent); append(',')
            append("\"unfocusedMonochromeFade\":"); append(c.unfocusedMonochromeFade); append(',')
            append("\"focusAnimation\":\""); append(c.focusAnimation.name); append("\",")
            append("\"scrollBehavior\":\""); append(c.scrollBehavior.name); append("\",")
            append("\"scrollAnchorMode\":\""); append(c.scrollAnchorMode.name); append("\",")
            append("\"wrapRowEdges\":"); append(c.wrapRowEdges); append(',')
            append("\"folderTransition\":\""); append(c.folderTransition.name); append("\",")
            append("\"tileTapBehavior\":\""); append(c.tileTapBehavior.name); append("\",")
            append("\"idleScreenshotCycle\":"); append(c.idleScreenshotCycle); append(',')
            append("\"titleDisplayMode\":\""); append(c.titleDisplayMode.name); append("\",")
            append("\"badgeVisibilityMode\":\""); append(c.badgeVisibilityMode.name); append("\",")
            append("\"badgeCornerPlacement\":\""); append(c.badgeCornerPlacement.name); append("\",")
            append("\"showFolderHeaderBar\":"); append(c.showFolderHeaderBar); append(',')
            append("\"showGameCountBadges\":"); append(c.showGameCountBadges); append(',')
            append("\"showConsoleSpecsAndYear\":"); append(c.showConsoleSpecsAndYear); append(',')
            append("\"showRecentlyPlayedShelf\":"); append(c.showRecentlyPlayedShelf); append(',')
            append("\"showControllerHints\":"); append(c.showControllerHints); append(',')
            append("\"showSortFilterChip\":"); append(c.showSortFilterChip); append(',')
            append("\"showAlphabetRail\":"); append(c.showAlphabetRail); append(',')
            append("\"showSynopsisInPane\":"); append(c.showSynopsisInPane); append(',')
            append("\"metadataHeaderStyle\":\""); append(c.metadataHeaderStyle.name); append("\",")
            append("\"showPlaytimeAndRaStats\":"); append(c.showPlaytimeAndRaStats); append(',')
            append("\"showStatusBadges\":"); append(c.showStatusBadges); append(',')
            append("\"showRatingYearPill\":"); append(c.showRatingYearPill); append(',')
            append("\"showRaProgressBadge\":"); append(c.showRaProgressBadge); append(',')
            append("\"showMultiDiscBadge\":"); append(c.showMultiDiscBadge); append(',')
            append("\"showEmulatorPill\":"); append(c.showEmulatorPill); append(',')
            append("\"showListThumbnails\":"); append(c.showListThumbnails); append(',')
            append("\"showPositionCounter\":"); append(c.showPositionCounter); append(',')
            append("\"carouselConfig\":"); append(c.carouselConfig.toJson())
            append('}')
        }
    }

    /**
     * Compact human-pasteable layout share code with version prefix (`ARCDS1:`).
     */
    fun toShareCode(): String = "$SHARE_CODE_PREFIX${toJson()}"

    companion object {
        const val SHARE_CODE_PREFIX = "ARCDS1:"

        const val MIN_SPLIT_PANE_WEIGHT = 0.30f
        const val MAX_SPLIT_PANE_WEIGHT = 0.65f
        const val DEFAULT_SPLIT_PANE_WEIGHT = 0.45f

        const val MIN_ART_METADATA_SPLIT = 0.35f
        const val MAX_ART_METADATA_SPLIT = 0.70f
        const val DEFAULT_ART_METADATA_SPLIT = 0.50f

        const val MIN_OUTER_MARGIN_DP = 0f
        const val MAX_OUTER_MARGIN_DP = 28f
        const val DEFAULT_OUTER_MARGIN_DP = 10f

        const val MIN_GRID_COLUMNS = 2
        const val MAX_GRID_COLUMNS = 8
        const val DEFAULT_GRID_COLUMNS = 4

        const val MIN_CARD_SCALE_PERCENT = 75
        const val MAX_CARD_SCALE_PERCENT = 135
        const val DEFAULT_CARD_SCALE_PERCENT = 100

        const val MIN_TILE_SPACING_DP = 4f
        const val MAX_TILE_SPACING_DP = 24f
        const val DEFAULT_TILE_SPACING_DP = 12f

        const val MIN_BORDER_THICKNESS_DP = 0.5f
        const val MAX_BORDER_THICKNESS_DP = 4.0f
        const val DEFAULT_BORDER_THICKNESS_DP = 2.0f

        const val MIN_CORNER_RADIUS_DP = 0f
        const val MAX_CORNER_RADIUS_DP = 24f
        const val DEFAULT_CORNER_RADIUS_DP = 12f

        const val MIN_FOCUS_ZOOM_SCALE = 1.00f
        const val MAX_FOCUS_ZOOM_SCALE = 1.18f
        const val DEFAULT_FOCUS_ZOOM_SCALE = 1.06f

        const val MIN_PERCENT_0 = 0
        const val MAX_PERCENT_150 = 150
        const val DEFAULT_FOCUS_GLOW_PERCENT = 100
        const val DEFAULT_DROP_SHADOW_PERCENT = 90

        const val MIN_TITLE_FONT_SCALE = 85
        const val MAX_TITLE_FONT_SCALE = 125
        const val DEFAULT_TITLE_FONT_SCALE_PERCENT = 100

        const val MIN_BACKDROP_DIM = 0
        const val MAX_BACKDROP_DIM = 85
        const val DEFAULT_BACKDROP_DIM_PERCENT = 45

        const val MIN_BACKDROP_BLUR_DP = 0f
        const val MAX_BACKDROP_BLUR_DP = 24f
        const val DEFAULT_BACKDROP_BLUR_DP = 0f

        const val MIN_UNFOCUSED_DIM = 0
        const val MAX_UNFOCUSED_DIM = 65
        const val DEFAULT_UNFOCUSED_DIM_PERCENT = 18

        val DefaultConsoleSingleScreen: LibraryScreenCustomizationConfig = LibraryScreenCustomizationConfig(
            viewEngine = LibraryViewEngine.CAROUSEL_3D,
            metadataPlacement = MetadataPlacement.SIDE_SPLIT,
            metadataPaneSide = MetadataPaneSide.RIGHT,
            splitLeftPaneWeight = 0.50f,
            gridColumns = 3,
            gridDensity = LibraryDisplayDensity.MEDIUM,
            listDisplayDensity = LibraryDisplayDensity.MEDIUM,
            boxArtAspect = BoxArtAspectMode.CLASSIC_4_3,
            showFolderHeaderBar = false,
            showRecentlyPlayedShelf = false,
            carouselConfig = CarouselCustomizationConfig.Default.copy(
                orientationMode = CarouselOrientationMode.AUTO,
                cardAspect = CarouselCardAspect.CLASSIC_4_3
            )
        )

        val DefaultConsoleDualScreen: LibraryScreenCustomizationConfig = LibraryScreenCustomizationConfig(
            viewEngine = LibraryViewEngine.CAROUSEL_3D,
            metadataPlacement = MetadataPlacement.OFF,
            metadataPaneSide = MetadataPaneSide.RIGHT,
            splitLeftPaneWeight = 0.50f,
            gridColumns = 5,
            gridDensity = LibraryDisplayDensity.MEDIUM,
            listDisplayDensity = LibraryDisplayDensity.MEDIUM,
            boxArtAspect = BoxArtAspectMode.CLASSIC_4_3,
            showFolderHeaderBar = false,
            showRecentlyPlayedShelf = false,
            carouselConfig = CarouselCustomizationConfig.Default.copy(
                orientationMode = CarouselOrientationMode.AUTO,
                cardAspect = CarouselCardAspect.CLASSIC_4_3
            )
        )

        val DefaultGamesSingleScreen: LibraryScreenCustomizationConfig = LibraryScreenCustomizationConfig(
            viewEngine = LibraryViewEngine.LIST,
            metadataPlacement = MetadataPlacement.SIDE_SPLIT,
            metadataPaneSide = MetadataPaneSide.LEFT,
            splitLeftPaneWeight = 0.50f,
            gridColumns = 3,
            gridDensity = LibraryDisplayDensity.MEDIUM,
            listDisplayDensity = LibraryDisplayDensity.MEDIUM,
            boxArtAspect = BoxArtAspectMode.AUTO,
            showFolderHeaderBar = false,
            showRecentlyPlayedShelf = false,
            carouselConfig = CarouselCustomizationConfig.Default.copy(
                orientationMode = CarouselOrientationMode.AUTO,
                cardAspect = CarouselCardAspect.TALL_3_4,
                showHeroConsoleTitle = true
            )
        )

        val DefaultGamesDualScreen: LibraryScreenCustomizationConfig = LibraryScreenCustomizationConfig(
            viewEngine = LibraryViewEngine.LIST,
            metadataPlacement = MetadataPlacement.OFF,
            metadataPaneSide = MetadataPaneSide.LEFT,
            splitLeftPaneWeight = 0.50f,
            gridColumns = 5,
            gridDensity = LibraryDisplayDensity.MEDIUM,
            listDisplayDensity = LibraryDisplayDensity.MEDIUM,
            boxArtAspect = BoxArtAspectMode.AUTO,
            showFolderHeaderBar = false,
            showRecentlyPlayedShelf = false,
            carouselConfig = CarouselCustomizationConfig.Default.copy(
                orientationMode = CarouselOrientationMode.AUTO,
                cardAspect = CarouselCardAspect.TALL_3_4,
                showHeroConsoleTitle = true
            )
        )

        fun defaultFor(
            scope: LibraryScreenScope,
            isSingleScreen: Boolean
        ): LibraryScreenCustomizationConfig = when (scope) {
            LibraryScreenScope.CONSOLE_SCREEN -> if (isSingleScreen) DefaultConsoleSingleScreen else DefaultConsoleDualScreen
            LibraryScreenScope.GAMES_SCREEN -> if (isSingleScreen) DefaultGamesSingleScreen else DefaultGamesDualScreen
        }

        fun forUserSelection(
            scope: LibraryScreenScope,
            isSingleScreen: Boolean,
            viewMode: LibraryViewMode,
            gridDensity: LibraryDisplayDensity,
            listDensity: LibraryDisplayDensity,
            consoleSortOrder: ConsoleSortOrder = ConsoleSortOrder.ALPHABETICAL,
            bookshelfDensity: LibraryDisplayDensity = LibraryDisplayDensity.MEDIUM
        ): LibraryScreenCustomizationConfig {
            val base = defaultFor(scope, isSingleScreen)
            val effectiveViewMode = if (scope == LibraryScreenScope.CONSOLE_SCREEN) {
                viewMode.coerceForConsoles()
            } else {
                viewMode
            }
            val safeGridDensity = gridDensity.coerceForGrid()
            val safeListDensity = listDensity.coerceForList()
            val safeBookshelfDensity = bookshelfDensity.coerceForBookshelf()
            val metadataPlacement = when {
                effectiveViewMode == LibraryViewMode.BOOKSHELF -> MetadataPlacement.OFF
                isSingleScreen -> MetadataPlacement.SIDE_SPLIT
                else -> MetadataPlacement.OFF
            }
            return base.copy(
                viewEngine = effectiveViewMode.toViewEngine(),
                consoleSortOrder = consoleSortOrder,
                metadataPlacement = metadataPlacement,
                metadataPaneSide = if (scope == LibraryScreenScope.CONSOLE_SCREEN) MetadataPaneSide.RIGHT else MetadataPaneSide.LEFT,
                splitLeftPaneWeight = 0.50f,
                gridDensity = safeGridDensity,
                listDisplayDensity = safeListDensity,
                bookshelfDensity = safeBookshelfDensity,
                gridColumns = safeGridDensity.gridColumns(isSingleScreen),
                showFolderHeaderBar = false,
                showRecentlyPlayedShelf = false,
                carouselConfig = base.carouselConfig.copy(
                    orientationMode = CarouselOrientationMode.AUTO,
                    cardAspect = if (scope == LibraryScreenScope.CONSOLE_SCREEN) {
                        CarouselCardAspect.CLASSIC_4_3
                    } else {
                        CarouselCardAspect.TALL_3_4
                    }
                )
            ).sanitized()
        }

        fun forStarterPreset(
            preset: LibraryScreenStarterPreset,
            scope: LibraryScreenScope,
            isSingleScreen: Boolean
        ): LibraryScreenCustomizationConfig {
            val base = defaultFor(scope, isSingleScreen)
            return when (preset) {
                LibraryScreenStarterPreset.ARCDS_CLASSIC -> base
                LibraryScreenStarterPreset.FULL_POSTER_WALL -> base.copy(
                    viewEngine = LibraryViewEngine.GRID,
                    metadataPlacement = MetadataPlacement.BOTTOM_COMPACT,
                    gridColumns = if (scope == LibraryScreenScope.CONSOLE_SCREEN) {
                        if (isSingleScreen) 4 else 5
                    } else {
                        if (isSingleScreen) 5 else 6
                    },
                    boxArtAspect = if (scope == LibraryScreenScope.CONSOLE_SCREEN) BoxArtAspectMode.CLASSIC_4_3 else BoxArtAspectMode.PORTRAIT_2_3,
                    tileSpacingDp = 10f,
                    cornerRadiusDp = 10f,
                    focusZoomScale = 1.08f,
                    titleDisplayMode = TitleDisplayMode.FOCUSED_ONLY,
                    backdropDimPercent = 54,
                    backdropBlurDp = 12f
                )
                LibraryScreenStarterPreset.COMPACT_SPLIT_GRID -> base.copy(
                    viewEngine = LibraryViewEngine.GRID,
                    metadataPlacement = MetadataPlacement.SIDE_SPLIT,
                    metadataPaneSide = if (scope == LibraryScreenScope.CONSOLE_SCREEN) MetadataPaneSide.RIGHT else MetadataPaneSide.LEFT,
                    splitLeftPaneWeight = 0.40f,
                    gridColumns = 3,
                    tileSpacingDp = 10f,
                    focusBorderStyle = FocusBorderStyle.GLASS,
                    titleDisplayMode = TitleDisplayMode.BELOW_TILE
                )
                LibraryScreenStarterPreset.CLEAN_FULL_LIST -> base.copy(
                    viewEngine = LibraryViewEngine.LIST,
                    metadataPlacement = MetadataPlacement.OFF,
                    listRowStyle = ListRowStyle.MINIMAL_CLEAN,
                    listRowDensity = ListRowDensity.COMPACT,
                    showDynamicBackdrop = false,
                    showListThumbnails = true
                )
                LibraryScreenStarterPreset.CINEMA_COVER_STRIP -> base.copy(
                    viewEngine = LibraryViewEngine.COVER_STRIP,
                    metadataPlacement = MetadataPlacement.BOTTOM_DETAILED,
                    cardScalePercent = 112,
                    focusZoomScale = 1.12f,
                    subtle3DTiltOnFocus = true,
                    focusGlowPercent = 130,
                    backdropDimPercent = 50,
                    backdropBlurDp = 10f
                )
                LibraryScreenStarterPreset.COVERFLOW_3D -> base.copy(
                    viewEngine = LibraryViewEngine.CAROUSEL_3D,
                    metadataPlacement = if (scope == LibraryScreenScope.CONSOLE_SCREEN && isSingleScreen) {
                        MetadataPlacement.SIDE_SPLIT
                    } else {
                        MetadataPlacement.BOTTOM_COMPACT
                    },
                    carouselConfig = CarouselCustomizationConfig.forPreset(CarouselStarterPreset.CLASSIC_COVERFLOW).copy(
                        orientationMode = if (scope == LibraryScreenScope.GAMES_SCREEN) {
                            CarouselOrientationMode.HORIZONTAL
                        } else {
                            CarouselOrientationMode.AUTO
                        },
                        cardAspect = if (scope == LibraryScreenScope.GAMES_SCREEN) {
                            CarouselCardAspect.TALL_3_4
                        } else {
                            CarouselCardAspect.CLASSIC_4_3
                        }
                    )
                )
                LibraryScreenStarterPreset.ARCADE_POP_3D -> base.copy(
                    viewEngine = LibraryViewEngine.CAROUSEL_3D,
                    metadataPlacement = if (scope == LibraryScreenScope.CONSOLE_SCREEN && isSingleScreen) {
                        MetadataPlacement.SIDE_SPLIT
                    } else {
                        MetadataPlacement.BOTTOM_COMPACT
                    },
                    carouselConfig = CarouselCustomizationConfig.forPreset(CarouselStarterPreset.ARCADE_POP),
                    animatedBorderLightSweep = true,
                    focusGlowPercent = 135
                )
            }.sanitized()
        }

        private val FIELD_REGEX = Regex("\"([A-Za-z0-9_]+)\"\\s*:\\s*(\"([^\"]*)\"|true|false|-?[0-9]+(?:\\.[0-9]+)?)")

        private fun extractNestedJsonObject(raw: String, key: String): String? {
            val token = "\"$key\""
            val keyIdx = raw.indexOf(token)
            if (keyIdx < 0) return null
            val openIdx = raw.indexOf('{', startIndex = keyIdx + token.length)
            if (openIdx < 0) return null
            var depth = 0
            var inString = false
            var escaped = false
            for (i in openIdx until raw.length) {
                val ch = raw[i]
                if (escaped) {
                    escaped = false
                    continue
                }
                if (ch == '\\') {
                    escaped = true
                    continue
                }
                if (ch == '"') {
                    inString = !inString
                    continue
                }
                if (!inString) {
                    if (ch == '{') depth++
                    else if (ch == '}') {
                        depth--
                        if (depth == 0) return raw.substring(openIdx, i + 1)
                    }
                }
            }
            return null
        }

        private fun stripNestedJsonObject(raw: String, key: String): String {
            val nested = extractNestedJsonObject(raw, key) ?: return raw
            return raw.replace(nested, "\"\"")
        }

        fun fromShareCode(
            raw: String?,
            fallback: LibraryScreenCustomizationConfig
        ): LibraryScreenCustomizationConfig? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            val json = if (trimmed.startsWith(SHARE_CODE_PREFIX)) {
                trimmed.removePrefix(SHARE_CODE_PREFIX).trim()
            } else if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
                trimmed
            } else {
                return null
            }
            if (!json.contains("\"viewEngine\"") && !json.contains("\"heroScale\"")) return null
            // Allow importing either a full screen config or a raw CarouselCustomizationConfig JSON
            return if (json.contains("\"viewEngine\"")) {
                fromJson(json, fallback)
            } else {
                fallback.copy(
                    viewEngine = LibraryViewEngine.CAROUSEL_3D,
                    carouselConfig = CarouselCustomizationConfig.fromJson(json)
                ).sanitized()
            }
        }

        fun fromJson(
            raw: String?,
            fallback: LibraryScreenCustomizationConfig = DefaultGamesSingleScreen
        ): LibraryScreenCustomizationConfig {
            if (raw.isNullOrBlank()) return fallback
            val nestedCarouselJson = extractNestedJsonObject(raw, "carouselConfig")
            val topLevelOnly = stripNestedJsonObject(raw, "carouselConfig")
            val values = HashMap<String, String>(72)
            FIELD_REGEX.findAll(topLevelOnly).forEach { match ->
                val key = match.groupValues[1]
                val strGroup = match.groupValues[3]
                val rawToken = match.groupValues[2]
                values[key] = if (rawToken.startsWith("\"")) strGroup else rawToken
            }
            if (values.isEmpty() && nestedCarouselJson == null) return fallback
            val parsedCarousel = if (nestedCarouselJson != null) {
                CarouselCustomizationConfig.fromJson(nestedCarouselJson)
            } else {
                fallback.carouselConfig
            }
            return LibraryScreenCustomizationConfig(
                viewEngine = values["viewEngine"]?.let { LibraryViewEngine.fromStored(it) } ?: fallback.viewEngine,
                metadataPlacement = values["metadataPlacement"]?.let { MetadataPlacement.fromStored(it) } ?: fallback.metadataPlacement,
                metadataPaneSide = values["metadataPaneSide"]?.let { MetadataPaneSide.fromStored(it) } ?: fallback.metadataPaneSide,
                splitLeftPaneWeight = values["splitLeftPaneWeight"]?.toFloatOrNull() ?: fallback.splitLeftPaneWeight,
                artMetadataHeightSplit = values["artMetadataHeightSplit"]?.toFloatOrNull() ?: fallback.artMetadataHeightSplit,
                outerMarginDp = values["outerMarginDp"]?.toFloatOrNull() ?: fallback.outerMarginDp,
                topHubBarMode = values["topHubBarMode"]?.let { TopHubBarMode.fromStored(it) } ?: fallback.topHubBarMode,
                dualScreenCompanionMode = values["dualScreenCompanionMode"]?.let { DualScreenCompanionMode.fromStored(it) }
                    ?: fallback.dualScreenCompanionMode,
                consoleSortOrder = values["consoleSortOrder"]?.let { ConsoleSortOrder.fromStored(it) } ?: fallback.consoleSortOrder,
                smartFoldersPlacement = values["smartFoldersPlacement"]?.let { SmartFoldersPlacement.fromStored(it) }
                    ?: fallback.smartFoldersPlacement,
                gridColumns = values["gridColumns"]?.toIntOrNull() ?: fallback.gridColumns,
                cardScalePercent = values["cardScalePercent"]?.toIntOrNull() ?: fallback.cardScalePercent,
                boxArtAspect = values["boxArtAspect"]?.let { BoxArtAspectMode.fromStored(it) } ?: fallback.boxArtAspect,
                mixedAspectAlignment = values["mixedAspectAlignment"]?.let { MixedAspectAlignment.fromStored(it) }
                    ?: fallback.mixedAspectAlignment,
                tileSpacingDp = values["tileSpacingDp"]?.toFloatOrNull() ?: fallback.tileSpacingDp,
                listRowStyle = values["listRowStyle"]?.let { ListRowStyle.fromStored(it) } ?: fallback.listRowStyle,
                listRowDensity = values["listRowDensity"]?.let { ListRowDensity.fromStored(it) } ?: fallback.listRowDensity,
                gridDensity = values["gridDensity"]?.let { LibraryDisplayDensity.fromStoredForGrid(it) } ?: fallback.gridDensity,
                listDisplayDensity = values["listDisplayDensity"]?.let { LibraryDisplayDensity.fromStoredForList(it) } ?: fallback.listDisplayDensity,
                bookshelfDensity = values["bookshelfDensity"]?.let { LibraryDisplayDensity.fromStoredForBookshelf(it) } ?: fallback.bookshelfDensity,
                tileArtSource = values["tileArtSource"]?.let { TileArtSource.fromStored(it) } ?: fallback.tileArtSource,
                boxArtFitMode = values["boxArtFitMode"]?.let { BoxArtFitMode.fromStored(it) } ?: fallback.boxArtFitMode,
                missingArtFallback = values["missingArtFallback"]?.let { MissingArtFallbackStyle.fromStored(it) }
                    ?: fallback.missingArtFallback,
                cardFinish = values["cardFinish"]?.let { CarouselCardFinish.fromStored(it) } ?: fallback.cardFinish,
                accentColorSource = values["accentColorSource"]?.let { AccentColorSource.fromStored(it) }
                    ?: fallback.accentColorSource,
                focusBorderStyle = values["focusBorderStyle"]?.let { FocusBorderStyle.fromStored(it) } ?: fallback.focusBorderStyle,
                borderThicknessDp = values["borderThicknessDp"]?.toFloatOrNull() ?: fallback.borderThicknessDp,
                cornerRadiusDp = values["cornerRadiusDp"]?.toFloatOrNull() ?: fallback.cornerRadiusDp,
                focusZoomScale = values["focusZoomScale"]?.toFloatOrNull() ?: fallback.focusZoomScale,
                focusGlowPercent = values["focusGlowPercent"]?.toIntOrNull() ?: fallback.focusGlowPercent,
                animatedBorderLightSweep = values["animatedBorderLightSweep"]?.toBooleanStrictOrNull()
                    ?: fallback.animatedBorderLightSweep,
                cardDropShadowPercent = values["cardDropShadowPercent"]?.toIntOrNull() ?: fallback.cardDropShadowPercent,
                subtle3DTiltOnFocus = values["subtle3DTiltOnFocus"]?.toBooleanStrictOrNull() ?: fallback.subtle3DTiltOnFocus,
                showClearLogoOverlayOnTiles = values["showClearLogoOverlayOnTiles"]?.toBooleanStrictOrNull()
                    ?: fallback.showClearLogoOverlayOnTiles,
                titleFontScalePercent = values["titleFontScalePercent"]?.toIntOrNull() ?: fallback.titleFontScalePercent,
                longTitleMode = values["longTitleMode"]?.let { LongTitleMode.fromStored(it) } ?: fallback.longTitleMode,
                showDynamicBackdrop = values["showDynamicBackdrop"]?.toBooleanStrictOrNull() ?: fallback.showDynamicBackdrop,
                backdropMotionMode = values["backdropMotionMode"]?.let { BackdropMotionMode.fromStored(it) }
                    ?: fallback.backdropMotionMode,
                backdropDimPercent = values["backdropDimPercent"]?.toIntOrNull() ?: fallback.backdropDimPercent,
                backdropBlurDp = values["backdropBlurDp"]?.toFloatOrNull() ?: fallback.backdropBlurDp,
                showAmbientTileGlow = values["showAmbientTileGlow"]?.toBooleanStrictOrNull() ?: fallback.showAmbientTileGlow,
                unfocusedDimPercent = values["unfocusedDimPercent"]?.toIntOrNull() ?: fallback.unfocusedDimPercent,
                unfocusedMonochromeFade = values["unfocusedMonochromeFade"]?.toBooleanStrictOrNull()
                    ?: fallback.unfocusedMonochromeFade,
                focusAnimation = values["focusAnimation"]?.let { LibraryFocusAnimation.fromStored(it) } ?: fallback.focusAnimation,
                scrollBehavior = values["scrollBehavior"]?.let { GridScrollBehavior.fromStored(it) } ?: fallback.scrollBehavior,
                scrollAnchorMode = values["scrollAnchorMode"]?.let { ScrollAnchorMode.fromStored(it) } ?: fallback.scrollAnchorMode,
                wrapRowEdges = values["wrapRowEdges"]?.toBooleanStrictOrNull() ?: fallback.wrapRowEdges,
                folderTransition = values["folderTransition"]?.let { FolderTransitionStyle.fromStored(it) }
                    ?: fallback.folderTransition,
                tileTapBehavior = values["tileTapBehavior"]?.let { TileTapBehavior.fromStored(it) } ?: fallback.tileTapBehavior,
                idleScreenshotCycle = values["idleScreenshotCycle"]?.toBooleanStrictOrNull() ?: fallback.idleScreenshotCycle,
                titleDisplayMode = values["titleDisplayMode"]?.let { TitleDisplayMode.fromStored(it) } ?: fallback.titleDisplayMode,
                badgeVisibilityMode = values["badgeVisibilityMode"]?.let { BadgeVisibilityMode.fromStored(it) }
                    ?: fallback.badgeVisibilityMode,
                badgeCornerPlacement = values["badgeCornerPlacement"]?.let { BadgeCornerPlacement.fromStored(it) }
                    ?: fallback.badgeCornerPlacement,
                showFolderHeaderBar = values["showFolderHeaderBar"]?.toBooleanStrictOrNull() ?: fallback.showFolderHeaderBar,
                showGameCountBadges = values["showGameCountBadges"]?.toBooleanStrictOrNull() ?: fallback.showGameCountBadges,
                showConsoleSpecsAndYear = values["showConsoleSpecsAndYear"]?.toBooleanStrictOrNull()
                    ?: fallback.showConsoleSpecsAndYear,
                showRecentlyPlayedShelf = values["showRecentlyPlayedShelf"]?.toBooleanStrictOrNull()
                    ?: fallback.showRecentlyPlayedShelf,
                showControllerHints = values["showControllerHints"]?.toBooleanStrictOrNull() ?: fallback.showControllerHints,
                showSortFilterChip = values["showSortFilterChip"]?.toBooleanStrictOrNull() ?: fallback.showSortFilterChip,
                showAlphabetRail = values["showAlphabetRail"]?.toBooleanStrictOrNull() ?: fallback.showAlphabetRail,
                showSynopsisInPane = values["showSynopsisInPane"]?.toBooleanStrictOrNull() ?: fallback.showSynopsisInPane,
                metadataHeaderStyle = values["metadataHeaderStyle"]?.let { MetadataHeaderStyle.fromStored(it) }
                    ?: fallback.metadataHeaderStyle,
                showPlaytimeAndRaStats = values["showPlaytimeAndRaStats"]?.toBooleanStrictOrNull()
                    ?: fallback.showPlaytimeAndRaStats,
                showStatusBadges = values["showStatusBadges"]?.toBooleanStrictOrNull() ?: fallback.showStatusBadges,
                showRatingYearPill = values["showRatingYearPill"]?.toBooleanStrictOrNull() ?: fallback.showRatingYearPill,
                showRaProgressBadge = values["showRaProgressBadge"]?.toBooleanStrictOrNull() ?: fallback.showRaProgressBadge,
                showMultiDiscBadge = values["showMultiDiscBadge"]?.toBooleanStrictOrNull() ?: fallback.showMultiDiscBadge,
                showEmulatorPill = values["showEmulatorPill"]?.toBooleanStrictOrNull() ?: fallback.showEmulatorPill,
                showListThumbnails = values["showListThumbnails"]?.toBooleanStrictOrNull() ?: fallback.showListThumbnails,
                showPositionCounter = values["showPositionCounter"]?.toBooleanStrictOrNull() ?: fallback.showPositionCounter,
                carouselConfig = parsedCarousel
            ).sanitized()
        }

        /**
         * Encodes a sparse per-console override map (`"single:psx"` -> config) cleanly to JSON.
         */
        fun encodeOverrideMap(overrides: Map<String, LibraryScreenCustomizationConfig>): String {
            if (overrides.isEmpty()) return ""
            return buildString {
                append('{')
                overrides.entries.forEachIndexed { idx, (key, value) ->
                    if (idx > 0) append(',')
                    val safeKey = key.replace("\\", "").replace("\"", "")
                    append('"'); append(safeKey); append("\":")
                    append(value.toJson())
                }
                append('}')
            }
        }

        /**
         * Decodes a sparse per-console override map safely from JSON.
         */
        fun decodeOverrideMap(
            raw: String?,
            defaultFallback: LibraryScreenCustomizationConfig? = null
        ): Map<String, LibraryScreenCustomizationConfig> {
            if (raw.isNullOrBlank()) return emptyMap()
            val trimmed = raw.trim()
            if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return emptyMap()
            val result = LinkedHashMap<String, LibraryScreenCustomizationConfig>()
            var i = 1
            val n = trimmed.length - 1
            while (i < n) {
                while (i < n && (trimmed[i].isWhitespace() || trimmed[i] == ',')) i++
                if (i >= n || trimmed[i] != '"') break
                val keyStart = i + 1
                val keyEnd = trimmed.indexOf('"', keyStart)
                if (keyEnd < 0) break
                val key = trimmed.substring(keyStart, keyEnd)
                val objStart = trimmed.indexOf('{', keyEnd + 1)
                if (objStart < 0) break
                var depth = 0
                var inStr = false
                var esc = false
                var objEnd = -1
                for (j in objStart until n) {
                    val ch = trimmed[j]
                    if (esc) {
                        esc = false
                        continue
                    }
                    if (ch == '\\') {
                        esc = true
                        continue
                    }
                    if (ch == '"') {
                        inStr = !inStr
                        continue
                    }
                    if (!inStr) {
                        if (ch == '{') depth++
                        else if (ch == '}') {
                            depth--
                            if (depth == 0) {
                                objEnd = j
                                break
                            }
                        }
                    }
                }
                if (objEnd < 0) break
                val objJson = trimmed.substring(objStart, objEnd + 1)
                val fallback = defaultFallback ?: if (key.startsWith("dual:")) DefaultGamesDualScreen else DefaultGamesSingleScreen
                result[key] = fromJson(objJson, fallback)
                i = objEnd + 1
            }
            return result
        }

        fun overrideKey(profile: CarouselProfileTarget, consoleId: String): String {
            val prefix = if (profile == CarouselProfileTarget.SINGLE_SCREEN) "single" else "dual"
            return "$prefix:${consoleId.trim().lowercase()}"
        }

        fun overrideKey(isSingleScreen: Boolean, consoleId: String): String =
            overrideKey(
                if (isSingleScreen) CarouselProfileTarget.SINGLE_SCREEN else CarouselProfileTarget.DUAL_SCREEN,
                consoleId
            )

        private fun round1(value: Float): Float = (value * 10f).roundToInt() / 10f
        private fun round2(value: Float): Float = (value * 100f).roundToInt() / 100f
    }
}
