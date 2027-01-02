package com.kvn92.arcds.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.system.PinpointTelemetry
import com.kvn92.arcds.data.model.AlphabetIndex
import com.kvn92.arcds.data.model.ConsolePhysicalCatalog
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.LibraryDisplayDensity
import com.kvn92.arcds.data.model.PhysicalBoxSpec
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalBatterySaver
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 2-step confirm outcome for [BookshelfGameLibrary]:
 * 1st press of `A` pulls the focused game box off the shelf; 2nd press of `A` launches it.
 */
enum class BookshelfConfirmActionType {
    PULL_OUT,
    LAUNCH
}

/**
 * Immutable physical spine entry placed on an alphabetical [BookshelfRow].
 */
data class BookshelfEntry(
    val gameIndex: Int,
    val gameId: String,
    val title: String,
    val consoleId: String,
    val shelfIndex: Int,
    val slotInShelf: Int,
    val spineWidthDp: Float,
    val spineHeightFraction: Float,
    val centerXDp: Float
)

/**
 * Non-empty alphabetical collector shelf (`#`, `A`..`Z`).
 */
data class BookshelfRow(
    val letter: Char,
    val entries: List<BookshelfEntry>
)

/**
 * Pure-Kotlin layout, physical spine sizing, alphabetical shelf grouping, and controller
 * navigation math for the Games-Only Bookshelf view (zero Android/Compose imports for JVM testing).
 */
object BookshelfLayoutMath {
    const val MIN_SPINE_WIDTH_DP = 26f
    const val MAX_SPINE_WIDTH_DP = 54f
    const val SPINE_GAP_DP = 4f
    const val SHELF_PLANK_HEIGHT_DP = 11f
    const val SHELF_ROW_GAP_DP = 8f
    const val HOVER_PEEK_LIFT_DP = 14f

    fun visibleShelvesFor(density: LibraryDisplayDensity): Int =
        density.coerceForBookshelf().bookshelfVisibleShelves

    /**
     * Computes upright physical `(spineWidthDp, spineHeightFraction)` from real millimeter box
     * dimensions in [ConsolePhysicalCatalog]. Landscape boxes (SNES, N64, GBA, etc.) stand
     * upright vertically on their end-spine on the shelf and rotate into horizontal orientation
     * when pulled out.
     */
    fun computeSpineDimensions(
        consoleId: String,
        shelfInteriorHeightDp: Float
    ): Pair<Float, Float> {
        val spec = ConsolePhysicalCatalog.boxSpecFor(consoleId)
        val uprightMm = max(spec.widthMm, spec.heightMm).coerceIn(95f, 240f)
        // Reference tall DVD / Blu-ray keep-case = 190mm -> ~0.92 of shelf interior.
        val heightFraction = ((uprightMm / 190f) * 0.90f).coerceIn(0.72f, 0.96f)
        val thicknessScale = (spec.depthMm / 15f).coerceIn(0.62f, 2.35f)
        val baseWidth = (shelfInteriorHeightDp * 0.19f).coerceIn(26f, 36f)
        val spineWidthDp = (baseWidth * thicknessScale).coerceIn(MIN_SPINE_WIDTH_DP, MAX_SPINE_WIDTH_DP)
        return spineWidthDp to heightFraction
    }

    /**
     * Groups [games] into non-empty alphabetical shelves ordered `#`, `A`..`Z` (ignoring leading
     * `"The "` via [AlphabetIndex]), sorted alphabetically within each shelf while preserving
     * each game's original index in [games].
     */
    fun buildShelves(
        games: List<GameItem>,
        shelfInteriorHeightDp: Float = 156f,
        spineGapDp: Float = SPINE_GAP_DP
    ): List<BookshelfRow> {
        if (games.isEmpty()) return emptyList()
        val grouped = LinkedHashMap<Char, MutableList<Pair<Int, GameItem>>>()
        for (i in games.indices) {
            val g = games[i]
            val bucket = AlphabetIndex.bucketForTitle(g.displayTitle)
            grouped.getOrPut(bucket) { mutableListOf() }.add(i to g)
        }
        val rows = ArrayList<BookshelfRow>(grouped.size)
        var shelfIdx = 0
        for (letter in AlphabetIndex.ALL_BUCKETS) {
            val bucketGames = grouped[letter] ?: continue
            if (bucketGames.isEmpty()) continue
            val sorted = bucketGames.sortedWith(
                compareBy<Pair<Int, GameItem>> { AlphabetIndex.sortTitleKey(it.second.displayTitle) }
                    .thenBy { it.second.id }
            )
            var cursorX = 0f
            val entries = ArrayList<BookshelfEntry>(sorted.size)
            sorted.forEachIndexed { slotIdx, (origIdx, game) ->
                val (widthDp, heightFrac) = computeSpineDimensions(game.consoleId, shelfInteriorHeightDp)
                val centerX = cursorX + widthDp * 0.5f
                entries.add(
                    BookshelfEntry(
                        gameIndex = origIdx,
                        gameId = game.id,
                        title = game.displayTitle,
                        consoleId = game.consoleId,
                        shelfIndex = shelfIdx,
                        slotInShelf = slotIdx,
                        spineWidthDp = widthDp,
                        spineHeightFraction = heightFrac,
                        centerXDp = centerX
                    )
                )
                cursorX += widthDp + spineGapDp
            }
            rows.add(BookshelfRow(letter = letter, entries = entries))
            shelfIdx++
        }
        return rows
    }

    fun findLocation(shelves: List<BookshelfRow>, gameIndex: Int): BookshelfEntry? {
        for (row in shelves) {
            for (entry in row.entries) {
                if (entry.gameIndex == gameIndex) return entry
            }
        }
        return shelves.firstOrNull()?.entries?.firstOrNull()
    }

    /**
     * Controller navigation across alphabetical shelves:
     * - `LEFT/RIGHT`: slides along the active shelf and flows naturally across shelf boundaries.
     * - `UP/DOWN`: jumps shelves while matching horizontal `centerXDp` (disabled while inspecting a pulled-out box).
     * - `PREV_HUB` (`LB`) / `NEXT_HUB` (`RB`): jumps directly to the previous / next letter shelf.
     */
    fun navigate(
        shelves: List<BookshelfRow>,
        currentGameIndex: Int,
        command: ControllerCommand,
        isPulledOut: Boolean
    ): Int? {
        if (shelves.isEmpty()) return null
        val cur = findLocation(shelves, currentGameIndex) ?: return null
        val shelf = shelves[cur.shelfIndex]
        return when (command) {
            ControllerCommand.MOVE_LEFT, ControllerCommand.RIGHT_STICK_LEFT -> {
                if (cur.slotInShelf > 0) {
                    shelf.entries[cur.slotInShelf - 1].gameIndex
                } else if (cur.shelfIndex > 0) {
                    shelves[cur.shelfIndex - 1].entries.last().gameIndex
                } else {
                    cur.gameIndex
                }
            }
            ControllerCommand.MOVE_RIGHT, ControllerCommand.RIGHT_STICK_RIGHT -> {
                if (cur.slotInShelf < shelf.entries.lastIndex) {
                    shelf.entries[cur.slotInShelf + 1].gameIndex
                } else if (cur.shelfIndex < shelves.lastIndex) {
                    shelves[cur.shelfIndex + 1].entries.first().gameIndex
                } else {
                    cur.gameIndex
                }
            }
            ControllerCommand.MOVE_UP, ControllerCommand.RIGHT_STICK_UP -> {
                if (isPulledOut) return null
                if (cur.shelfIndex <= 0) return cur.gameIndex
                val targetShelf = shelves[cur.shelfIndex - 1]
                targetShelf.entries.minByOrNull { abs(it.centerXDp - cur.centerXDp) }?.gameIndex ?: cur.gameIndex
            }
            ControllerCommand.MOVE_DOWN, ControllerCommand.RIGHT_STICK_DOWN -> {
                if (isPulledOut) return null
                if (cur.shelfIndex >= shelves.lastIndex) return cur.gameIndex
                val targetShelf = shelves[cur.shelfIndex + 1]
                targetShelf.entries.minByOrNull { abs(it.centerXDp - cur.centerXDp) }?.gameIndex ?: cur.gameIndex
            }
            ControllerCommand.PREV_HUB -> {
                if (cur.shelfIndex <= 0) {
                    shelf.entries.first().gameIndex
                } else {
                    shelves[cur.shelfIndex - 1].entries.first().gameIndex
                }
            }
            ControllerCommand.NEXT_HUB -> {
                if (cur.shelfIndex >= shelves.lastIndex) {
                    shelf.entries.last().gameIndex
                } else {
                    shelves[cur.shelfIndex + 1].entries.first().gameIndex
                }
            }
            else -> null
        }
    }

    /**
     * 2-step confirm state machine: 1st `A` pulls box off shelf; 2nd `A` launches game.
     */
    fun resolveConfirm(
        focusedGameId: String,
        pulledOutGameId: String?
    ): BookshelfConfirmActionType =
        if (pulledOutGameId == focusedGameId) {
            BookshelfConfirmActionType.LAUNCH
        } else {
            BookshelfConfirmActionType.PULL_OUT
        }
}

private val BookshelfLetterBadgeShape = RoundedCornerShape(10.dp)
private val BookshelfSpineShape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 2.dp, bottomEnd = 2.dp)
private val BookshelfPlankShape = RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp, topStart = 2.dp, topEnd = 2.dp)
private val BookshelfPillShape = RoundedCornerShape(999.dp)
private val BookshelfSidePanelShape = RoundedCornerShape(16.dp)

/**
 * Games-Only Alphabetical Collector Bookshelf view:
 * - Full `100%` screen width in both Dual-Screen and Single-Screen modes.
 * - Theme-matched (`OLED`, `Dark`, `Light`) collector shelves grouped by `#`, `A`..`Z`
 *   (empty letters skipped), with upright per-console physical spines.
 * - Focused spine peeks forward (`~14dp`) under a tight vertical stage spotlight with a compact
 *   floating Clear Logo header at top.
 * - 2-Step Pull (`A`) → Launch (`A`): pressing `A` pulls the box off the shelf (leaving a dark gap)
 *   into a full 6-sided [PhysicalBox3DCanvas] inspection stage (supporting Right Stick rotate,
 *   LT/RT zoom, R3 reset, Left/Right box swap, and Single-Screen side metadata + 2s video preview).
 */
@Composable
fun BookshelfGameLibrary(
    games: List<GameItem>,
    focusedIndex: Int,
    pulledOutGameId: String?,
    bookshelfDensity: LibraryDisplayDensity,
    isSingleScreenMode: Boolean,
    reduceMotion: Boolean,
    onGameFocus: (Int) -> Unit,
    onGameClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isCloudRomm: Boolean = false,
    onGameLongPress: (Int) -> Unit = {},
    onReturnToShelf: () -> Unit = {}
) {
    PinpointTelemetry.recordRecomposition("BookshelfGameLibrary")
    if (games.isEmpty()) return

    val theme = LocalConsoleTheme.current
    val isLightTheme = theme.isLight
    val isOledTheme = theme.isOled
    val safeIndex = focusedIndex.coerceIn(0, games.lastIndex)
    val focusedGame = games[safeIndex]
    val focusedAccent = remember(focusedGame.consoleId) {
        ConsolePlatformPalette.forConsoleId(focusedGame.consoleId).primaryAccent
    }
    val pulledOutGame = remember(games, pulledOutGameId) {
        if (pulledOutGameId.isNullOrBlank()) null else games.firstOrNull { it.id == pulledOutGameId }
    }

    val visibleShelfCount = BookshelfLayoutMath.visibleShelvesFor(bookshelfDensity)
    val verticalListState = rememberLazyListState()

    val isVertScrolling = verticalListState.isScrollInProgress
    DisposableEffect(isVertScrolling) {
        if (isVertScrolling) {
            BackdropMotionCoordinator.acquireScrollPause()
            onDispose { BackdropMotionCoordinator.releaseScrollPause() }
        } else {
            onDispose { }
        }
    }

    var secondaryArtSettled by remember { mutableStateOf(true) }
    LaunchedEffect(safeIndex, isVertScrolling) {
        if (isVertScrolling) {
            secondaryArtSettled = false
        } else {
            delay(120L)
            secondaryArtSettled = true
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("bookshelf_game_library")
    ) {
        val headerHeightDp = 50f
        val topPadDp = 6f
        val bottomPadDp = 8f
        val availableShelvesHeightDp = (maxHeight.value - headerHeightDp - topPadDp - bottomPadDp).coerceAtLeast(180f)
        val totalGapsDp = BookshelfLayoutMath.SHELF_ROW_GAP_DP * (visibleShelfCount - 1).coerceAtLeast(0)
        val shelfRowHeightDp = ((availableShelvesHeightDp - totalGapsDp) / visibleShelfCount.toFloat()).coerceAtLeast(92f)
        val shelfInteriorHeightDp = (shelfRowHeightDp - BookshelfLayoutMath.SHELF_PLANK_HEIGHT_DP - 18f).coerceAtLeast(66f)

        val shelves = remember(games, shelfInteriorHeightDp) {
            BookshelfLayoutMath.buildShelves(
                games = games,
                shelfInteriorHeightDp = shelfInteriorHeightDp
            )
        }
        val activeEntry = remember(shelves, safeIndex) {
            BookshelfLayoutMath.findLocation(shelves, safeIndex)
        }
        val activeShelfIndex = activeEntry?.shelfIndex ?: 0
        val activeShelf = shelves.getOrNull(activeShelfIndex)

        LaunchedEffect(activeShelfIndex, shelves.size, reduceMotion) {
            if (shelves.isEmpty()) return@LaunchedEffect
            val targetTop = (activeShelfIndex - (visibleShelfCount / 2))
                .coerceIn(0, (shelves.size - visibleShelfCount).coerceAtLeast(0))
            if (reduceMotion) {
                verticalListState.scrollToItem(targetTop)
            } else {
                verticalListState.animateScrollToItem(targetTop)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp)
                .padding(top = topPadDp.dp, bottom = bottomPadDp.dp)
        ) {
            // Compact floating Clear Logo & shelf position header
            BookshelfTopHeader(
                game = focusedGame,
                activeLetter = activeShelf?.letter ?: '#',
                shelfSlotLabel = if (activeEntry != null && activeShelf != null) {
                    "${activeEntry.slotInShelf + 1} / ${activeShelf.entries.size}"
                } else {
                    "${safeIndex + 1} / ${games.size}"
                },
                accent = focusedAccent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(headerHeightDp.dp)
            )

            // Alphabetical Collector Shelves
            LazyColumn(
                state = verticalListState,
                verticalArrangement = Arrangement.spacedBy(BookshelfLayoutMath.SHELF_ROW_GAP_DP.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("bookshelf_shelves_column")
            ) {
                itemsIndexed(
                    items = shelves,
                    key = { _, row -> "shelf_${row.letter}" }
                ) { shelfIdx, shelfRow ->
                    val isShelfActive = shelfIdx == activeShelfIndex && pulledOutGame == null
                    BookshelfRowSection(
                        shelfRow = shelfRow,
                        games = games,
                        isShelfActive = isShelfActive,
                        focusedGameIndex = safeIndex,
                        pulledOutGameId = pulledOutGameId,
                        shelfRowHeightDp = shelfRowHeightDp,
                        shelfInteriorHeightDp = shelfInteriorHeightDp,
                        reduceMotion = reduceMotion,
                        secondaryArtSettled = secondaryArtSettled,
                        isLightTheme = isLightTheme,
                        isOledTheme = isOledTheme,
                        activeAccent = focusedAccent,
                        onGameFocus = onGameFocus,
                        onGameClick = onGameClick,
                        onGameLongPress = onGameLongPress
                    )
                }
            }
        }

        // 2-Step Pulled-Out 3D Box Inspection Stage (Press A to Pull -> Press A again to Launch)
        AnimatedVisibility(
            visible = pulledOutGame != null,
            enter = if (reduceMotion) fadeIn(tween(1)) else fadeIn(tween(220)) + scaleIn(tween(240, easing = FastOutSlowInEasing), initialScale = 0.88f),
            exit = if (reduceMotion) fadeOut(tween(1)) else fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.90f),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(10f)
        ) {
            val inspected = pulledOutGame ?: return@AnimatedVisibility
            BookshelfPulledOutStage(
                game = inspected,
                isSingleScreenMode = isSingleScreenMode,
                isCloudRomm = isCloudRomm,
                reduceMotion = reduceMotion,
                onLaunchClick = { onGameClick(safeIndex) },
                onReturnClick = onReturnToShelf,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun BookshelfTopHeader(
    game: GameItem,
    activeLetter: Char,
    shelfSlotLabel: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    Row(
        modifier = modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Shelf letter badge pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .clip(BookshelfPillShape)
                .background(if (theme.isLight) Color(0xE8FFFFFF) else theme.glassSurfaceStrong.copy(alpha = 0.82f))
                .border(1.dp, accent.copy(alpha = 0.55f), BookshelfPillShape)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = "SHELF $activeLetter",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.1.sp
                ),
                color = theme.readableAccent(accent),
                maxLines = 1
            )
            Text(
                text = shelfSlotLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = theme.textSecondary,
                maxLines = 1
            )
        }

        // Center: Clear Logo or Crisp Game Title
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            NormalizedGameClearLogo(
                logoUrl = game.clearLogoUrl,
                contentDescription = "${game.displayTitle} logo",
                preset = GameClearLogoPreset.COMPANION_DOSSIER,
                alignment = Alignment.Center,
                fillSlotWidth = false,
                imageTestTag = "bookshelf_header_clear_logo",
                fallback = {
                    Text(
                        text = game.displayTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = theme.textStrong,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("bookshelf_header_title")
                    )
                }
            )
        }

        // Right: Console ID & Year micro pill
        val metaText = remember(game.consoleId, game.releaseYear) {
            val sys = game.consoleId.uppercase()
            val yr = game.releaseYear?.takeIf { it > 1950 }?.toString()
            if (yr != null) "$sys • $yr" else sys
        }
        Box(
            modifier = Modifier
                .clip(BookshelfPillShape)
                .background(if (theme.isLight) Color(0xE8FFFFFF) else theme.glassSurfaceStrong.copy(alpha = 0.72f))
                .border(1.dp, theme.glassBorder, BookshelfPillShape)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = metaText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = theme.textSecondary,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookshelfRowSection(
    shelfRow: BookshelfRow,
    games: List<GameItem>,
    isShelfActive: Boolean,
    focusedGameIndex: Int,
    pulledOutGameId: String?,
    shelfRowHeightDp: Float,
    shelfInteriorHeightDp: Float,
    reduceMotion: Boolean,
    secondaryArtSettled: Boolean,
    isLightTheme: Boolean,
    isOledTheme: Boolean,
    activeAccent: Color,
    onGameFocus: (Int) -> Unit,
    onGameClick: (Int) -> Unit,
    onGameLongPress: (Int) -> Unit
) {
    val theme = LocalConsoleTheme.current
    val rowListState = rememberLazyListState()
    val focusedSlotInRow = remember(shelfRow, focusedGameIndex) {
        shelfRow.entries.indexOfFirst { it.gameIndex == focusedGameIndex }
    }

    LaunchedEffect(focusedSlotInRow, isShelfActive, reduceMotion) {
        if (focusedSlotInRow >= 0 && isShelfActive) {
            val target = (focusedSlotInRow - 3).coerceAtLeast(0)
            if (reduceMotion) {
                rowListState.scrollToItem(target)
            } else {
                rowListState.animateScrollToItem(target)
            }
        }
    }

    val plankBrush = remember(isLightTheme, isOledTheme, isShelfActive, activeAccent) {
        when {
            isLightTheme -> Brush.verticalGradient(
                listOf(
                    Color(0xFFE6ECF4),
                    Color(0xFFCBD5E1),
                    Color(0xFF94A3B8)
                )
            )
            isOledTheme -> Brush.verticalGradient(
                listOf(
                    if (isShelfActive) activeAccent.copy(alpha = 0.24f) else Color(0xFF1A202C),
                    Color(0xFF0A0D12),
                    Color(0xFF030406)
                )
            )
            else -> Brush.verticalGradient(
                listOf(
                    if (isShelfActive) Color(0xFF283449) else Color(0xFF1C2434),
                    Color(0xFF111724),
                    Color(0xFF090D16)
                )
            )
        }
    }

    val shelfBackingColor = when {
        isLightTheme -> Color(0x140F172A)
        isOledTheme -> Color(0xFF040508)
        else -> Color(0x44070B13)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(shelfRowHeightDp.dp)
            .testTag("bookshelf_row_${shelfRow.letter}")
    ) {
        // Recessed shelf bay background behind the spines
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(bottom = (BookshelfLayoutMath.SHELF_PLANK_HEIGHT_DP - 2f).dp)
                .clip(RoundedCornerShape(10.dp))
                .background(shelfBackingColor)
                .border(
                    width = 0.75.dp,
                    color = if (isShelfActive) activeAccent.copy(alpha = 0.34f) else theme.hairlineBorder,
                    shape = RoundedCornerShape(10.dp)
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = BookshelfLayoutMath.SHELF_PLANK_HEIGHT_DP.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            // Left illuminated Alphabetical Shelf Letter Badge
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .width(42.dp)
                    .fillMaxHeight()
                    .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                    .clip(BookshelfLetterBadgeShape)
                    .background(
                        when {
                            isShelfActive -> activeAccent.copy(alpha = if (isLightTheme) 0.22f else 0.26f)
                            isLightTheme -> Color(0xCCFFFFFF)
                            isOledTheme -> Color(0xFF0B0E15)
                            else -> Color(0x99121926)
                        }
                    )
                    .border(
                        width = if (isShelfActive) 1.25.dp else 0.75.dp,
                        color = if (isShelfActive) activeAccent.copy(alpha = 0.85f) else theme.glassBorder,
                        shape = BookshelfLetterBadgeShape
                    )
                    .testTag("bookshelf_letter_badge_${shelfRow.letter}")
            ) {
                Text(
                    text = shelfRow.letter.toString(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp
                    ),
                    color = if (isShelfActive) theme.readableAccent(activeAccent) else theme.textStrong,
                    maxLines = 1
                )
                Text(
                    text = shelfRow.entries.size.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (isShelfActive) theme.textStrong else theme.textMuted,
                    maxLines = 1
                )
            }

            // Horizontal row of upright physical game box spines sitting flush on the shelf plank
            LazyRow(
                state = rowListState,
                contentPadding = PaddingValues(start = 8.dp, end = 24.dp, top = 14.dp, bottom = 0.dp),
                horizontalArrangement = Arrangement.spacedBy(BookshelfLayoutMath.SPINE_GAP_DP.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                itemsIndexed(
                    items = shelfRow.entries,
                    key = { _, entry -> entry.gameId }
                ) { _, entry ->
                    val game = games.getOrNull(entry.gameIndex) ?: return@itemsIndexed
                    val isFocused = entry.gameIndex == focusedGameIndex && pulledOutGameId == null
                    val isPulledOutSlot = game.id == pulledOutGameId
                    BookshelfSpineItem(
                        game = game,
                        entry = entry,
                        shelfInteriorHeightDp = shelfInteriorHeightDp,
                        isFocused = isFocused,
                        isPulledOutSlot = isPulledOutSlot,
                        reduceMotion = reduceMotion,
                        secondaryArtSettled = secondaryArtSettled,
                        isLightTheme = isLightTheme,
                        onClick = {
                            if (entry.gameIndex == focusedGameIndex) {
                                onGameClick(entry.gameIndex)
                            } else {
                                onGameFocus(entry.gameIndex)
                            }
                        },
                        onLongClick = { onGameLongPress(entry.gameIndex) }
                    )
                }
            }
        }

        // Solid collector shelf plank underneath the row of spines
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(BookshelfLayoutMath.SHELF_PLANK_HEIGHT_DP.dp)
                .shadow(
                    elevation = if (isLightTheme) 4.dp else 8.dp,
                    shape = BookshelfPlankShape,
                    ambientColor = Color.Black.copy(alpha = 0.65f),
                    spotColor = Color.Black.copy(alpha = 0.80f),
                    clip = false
                )
                .clip(BookshelfPlankShape)
                .background(plankBrush)
                .drawBehind {
                    // Crisp top specular edge along the shelf lip
                    drawLine(
                        color = if (isShelfActive) {
                            activeAccent.copy(alpha = if (isLightTheme) 0.55f else 0.72f)
                        } else if (isLightTheme) {
                            Color.White.copy(alpha = 0.85f)
                        } else {
                            Color.White.copy(alpha = 0.16f)
                        },
                        start = Offset(0f, 0.75f),
                        end = Offset(size.width, 0.75f),
                        strokeWidth = 1.5f
                    )
                }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookshelfSpineItem(
    game: GameItem,
    entry: BookshelfEntry,
    shelfInteriorHeightDp: Float,
    isFocused: Boolean,
    isPulledOutSlot: Boolean,
    reduceMotion: Boolean,
    secondaryArtSettled: Boolean,
    isLightTheme: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    val spec = remember(game.consoleId) { ConsolePhysicalCatalog.boxSpecFor(game.consoleId) }
    val spineHeightDp = (shelfInteriorHeightDp * entry.spineHeightFraction).coerceAtLeast(56f)
    val spineWidthDp = entry.spineWidthDp
    val spineBgColor = remember(spec) { Color(spec.spineBackgroundArgb) }
    val spineAccentColor = remember(spec) { Color(spec.spineAccentArgb) }
    val spineTextColor = remember(spec) { Color(spec.spineTextArgb) }

    val peekLiftDp by animateDpAsState(
        targetValue = if (isFocused) BookshelfLayoutMath.HOVER_PEEK_LIFT_DP.dp else 0.dp,
        animationSpec = if (reduceMotion) tween(1) else spring(dampingRatio = 0.74f, stiffness = 520f),
        label = "bookshelfSpineLift"
    )
    val focusScale by animateFloatAsState(
        targetValue = if (isFocused) 1.07f else 1.0f,
        animationSpec = if (reduceMotion) tween(1) else spring(dampingRatio = 0.74f, stiffness = 520f),
        label = "bookshelfSpineScale"
    )

    // Empty recessed gap left behind on the shelf while this box is pulled out!
    if (isPulledOutSlot) {
        Box(
            modifier = Modifier
                .width(spineWidthDp.dp)
                .height(spineHeightDp.dp)
                .clip(BookshelfSpineShape)
                .background(if (isLightTheme) Color(0x280F172A) else Color(0xCC020306))
                .border(
                    width = 1.dp,
                    color = spineAccentColor.copy(alpha = 0.42f),
                    shape = BookshelfSpineShape
                )
                .testTag("bookshelf_empty_slot_${game.id}")
        )
        return
    }

    val spineUrl = game.spineArtUrl?.trim()?.takeIf { it.isNotEmpty() }
    val activeSpineUrl = if (isFocused || secondaryArtSettled) spineUrl else null
    val spineRequest = remember(activeSpineUrl, context) {
        if (activeSpineUrl == null) {
            null
        } else {
            ImageRequest.Builder(context)
                .data(activeSpineUrl)
                .size(384, 384)
                .scale(Scale.FIT)
                .precision(Precision.INEXACT)
                .allowRgb565(true)
                .crossfade(false)
                .build()
        }
    }

    Box(
        modifier = Modifier
            .zIndex(if (isFocused) 4f else 0f)
            .width(spineWidthDp.dp)
            .height(spineHeightDp.dp)
            .graphicsLayer {
                translationY = -peekLiftDp.toPx()
                scaleX = focusScale
                scaleY = focusScale
            }
            .drawBehind {
                // Soft, tight radial stage halo centered behind the peeking focused spine (no hard box edges)
                if (isFocused && !isLightTheme) {
                    val rx = (size.width * 1.15f).coerceAtLeast(24f)
                    val ry = (size.height * 0.64f).coerceAtLeast(48f)
                    drawOval(
                        brush = Brush.radialGradient(
                            0.00f to spineAccentColor.copy(alpha = 0.42f),
                            0.55f to spineAccentColor.copy(alpha = 0.16f),
                            1.00f to Color.Transparent,
                            center = Offset(size.width * 0.5f, size.height * 0.46f),
                            radius = maxOf(rx, ry)
                        ),
                        topLeft = Offset(size.width * 0.5f - rx, size.height * 0.46f - ry),
                        size = Size(rx * 2f, ry * 2f)
                    )
                }
            }
            .shadow(
                elevation = if (isFocused) 12.dp else 3.dp,
                shape = BookshelfSpineShape,
                ambientColor = Color.Black.copy(alpha = 0.72f),
                spotColor = if (isFocused) spineAccentColor.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.80f),
                clip = false
            )
            .clip(BookshelfSpineShape)
            .background(spineBgColor)
            .drawBehind {
                // Realistic cylindrical spine bevel lighting (left highlight rib + right crease shadow)
                drawRect(
                    brush = Brush.horizontalGradient(
                        0.00f to Color.White.copy(alpha = 0.20f),
                        0.16f to Color.White.copy(alpha = 0.05f),
                        0.72f to Color.Transparent,
                        1.00f to Color.Black.copy(alpha = 0.38f)
                    )
                )
                if (!isFocused && !isLightTheme) {
                    drawRect(color = Color.Black.copy(alpha = 0.26f))
                }
            }
            .border(
                width = if (isFocused) 1.5.dp else 0.6.dp,
                color = if (isFocused) {
                    Color.White.copy(alpha = 0.92f)
                } else {
                    Color.White.copy(alpha = 0.14f)
                },
                shape = BookshelfSpineShape
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("bookshelf_spine_${game.id}"),
        contentAlignment = Alignment.Center
    ) {
        if (spineRequest != null) {
            AsyncImage(
                model = spineRequest,
                contentDescription = "${game.displayTitle} spine",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Authentic console-branded procedural spine fallback
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top console brand accent band
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .background(spineAccentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = game.consoleId.uppercase().take(4),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 6.5.sp,
                            fontWeight = FontWeight.Black
                        ),
                        color = Color.White,
                        maxLines = 1
                    )
                }

                // Vertical rotated game title along the full spine height
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = game.displayTitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontSize = (if (spineWidthDp >= 36f) 10.5f else 9.0f).sp,
                            fontWeight = if (isFocused) FontWeight.ExtraBold else FontWeight.Bold
                        ),
                        color = spineTextColor,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .requiredWidth((spineHeightDp - 30f).coerceAtLeast(36f).dp)
                            .graphicsLayer { rotationZ = 90f }
                    )
                }

                // Bottom publisher / material foot stripe
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .background(spineAccentColor.copy(alpha = 0.65f))
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookshelfPulledOutStage(
    game: GameItem,
    isSingleScreenMode: Boolean,
    isCloudRomm: Boolean,
    reduceMotion: Boolean,
    onLaunchClick: () -> Unit,
    onReturnClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val isLightTheme = theme.isLight
    val batterySaver = LocalBatterySaver.current
    val density = LocalDensity.current
    val spec = remember(game.consoleId) { ConsolePhysicalCatalog.boxSpecFor(game.consoleId) }
    val platformStyle = remember(game.consoleId) { ConsolePlatformPalette.forConsoleId(game.consoleId) }
    val accent = platformStyle.primaryAccent
    val inspection = LocalBox3DInspectionState.current

    val reelItem = remember(game, spec, accent) {
        ReelCardItem(
            id = game.id,
            title = game.displayTitle,
            subtitle = game.genre?.takeIf { it.isNotBlank() } ?: game.consoleId.uppercase(),
            accent = accent,
            imageUrl = game.boxArtUrl?.takeIf { it.isNotBlank() } ?: game.box3dArtUrl,
            bundledArtRes = null,
            consoleId = game.consoleId,
            silhouette = null,
            fitArtwork = true,
            fallbackLabel = game.consoleId.uppercase(),
            isConsole = false,
            isFolder = false,
            boxSpec = spec,
            spineArtUrl = game.spineArtUrl,
            clearLogoUrl = game.clearLogoUrl,
            isPhysicalGameBox = true,
            backArtUrl = game.boxBackArtUrl,
            screenshotUrl = game.screenshotUrl,
            description = game.description,
            developer = game.developer,
            publisher = game.publisher,
            releaseYear = game.releaseYear,
            players = game.players
        )
    }

    // Smoothly turn the box from its vertical spine edge (-62° yaw) toward the viewer (0° yaw) on pull-out!
    val entranceYaw = remember(game.id) { Animatable(if (reduceMotion) 0f else -62f) }
    LaunchedEffect(game.id, reduceMotion) {
        if (!reduceMotion) {
            entranceYaw.snapTo(-62f)
            entranceYaw.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
            )
        } else {
            entranceYaw.snapTo(0f)
        }
    }

    var userYawDeg by remember(game.id) { mutableFloatStateOf(0f) }
    var userPitchDeg by remember(game.id) { mutableFloatStateOf(0f) }
    var zoomFactor by remember(game.id) { mutableFloatStateOf(1.0f) }

    // Wire Right Stick 360° orbit + LT/RT zoom + R3 reset pulse
    LaunchedEffect(inspection, game.id) {
        val ctrl = inspection ?: return@LaunchedEffect
        var lastResetPulse = ctrl.resetPulseFlow.value
        var lastFrameNs = 0L
        var lastRotatedReport = false
        while (true) {
            withFrameNanos { nowNs ->
                val dt = if (lastFrameNs == 0L) 0f else ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastFrameNs = nowNs

                val currentPulse = ctrl.resetPulseFlow.value
                if (currentPulse != lastResetPulse) {
                    lastResetPulse = currentPulse
                    userYawDeg = 0f
                    userPitchDeg = 0f
                    zoomFactor = 1.0f
                }

                val stick = ctrl.rightStickVectorFlow.value
                if (abs(stick.x) > PhysicalBox3DMath.STICK_DEADZONE) {
                    userYawDeg = PhysicalBox3DMath.wrap180(userYawDeg + stick.x * PhysicalBox3DMath.YAW_SPEED_DEG_PER_SEC * dt)
                }
                if (abs(stick.y) > PhysicalBox3DMath.STICK_DEADZONE) {
                    userPitchDeg = (userPitchDeg - stick.y * PhysicalBox3DMath.PITCH_SPEED_DEG_PER_SEC * dt)
                        .coerceIn(-PhysicalBox3DMath.MAX_PITCH_DEG, PhysicalBox3DMath.MAX_PITCH_DEG)
                }
                val zoomVec = ctrl.triggerZoomVectorFlow.value
                val zoomDelta = zoomVec.netZoomInput
                if (abs(zoomDelta) > PhysicalBox3DMath.ZOOM_DEADZONE) {
                    zoomFactor = (zoomFactor + zoomDelta * PhysicalBox3DMath.ZOOM_SPEED_PER_SEC * dt)
                        .coerceIn(PhysicalBox3DMath.MIN_ZOOM, PhysicalBox3DMath.MAX_ZOOM)
                }
                val isRotatedNow = abs(userYawDeg) > 2f || abs(userPitchDeg) > 2f || abs(zoomFactor - 1f) > 0.03f
                if (isRotatedNow != lastRotatedReport) {
                    lastRotatedReport = isRotatedNow
                    ctrl.onRotatedStateChanged(isRotatedNow)
                }
            }
        }
    }
    DisposableEffect(inspection, game.id) {
        onDispose { inspection?.onRotatedStateChanged(false) }
    }

    val scrimColor = if (isLightTheme) {
        Color(0xE8F1F5F9)
    } else {
        Color(0xDD03050A)
    }

    Box(
        modifier = modifier
            .background(scrimColor)
            .testTag("bookshelf_pulled_out_stage")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 3D Box Spotlight Hero Column (100% width in Dual-Screen, 52% width in Single-Screen)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(if (isSingleScreenMode) 0.52f else 1f)
                    .fillMaxHeight()
            ) {
                val stageW = maxWidth
                val stageH = maxHeight
                val maxBoxW = (stageW.value * (if (isSingleScreenMode) 0.80f else 0.44f)).coerceIn(140f, 340f)
                val maxBoxH = (stageH.value * 0.62f).coerceIn(150f, 310f)
                val cachedCoverAr = remember(reelItem.imageUrl) {
                    com.kvn92.arcds.data.model.GameCoverAspectCache.get(reelItem.imageUrl)
                }
                val aspect = remember(spec, cachedCoverAr) {
                    ConsolePhysicalCatalog.resolveMorphedBoxAspect(spec, cachedCoverAr)
                }
                val (boxWDp, boxHDp) = if (maxBoxW / maxBoxH > aspect) {
                    (maxBoxH * aspect) to maxBoxH
                } else {
                    maxBoxW to (maxBoxW / aspect)
                }
                val boxWPx = with(density) { boxWDp.dp.toPx() }
                val boxHPx = with(density) { boxHDp.dp.toPx() }
                val cameraDistPx = maxOf(boxWPx, boxHPx) * 3.1f

                // Tight focused stage spotlight locked directly around the pulled-out 3D box
                val spotlightRenderer = rememberStageSpotlightRenderer(
                    accent = accent,
                    isLightTheme = isLightTheme
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            if (!isLightTheme) {
                                val cy = size.height * 0.52f
                                val halfH = (boxHPx * zoomFactor) * 0.5f
                                spotlightRenderer.drawStageBeamAndPool(
                                    scope = this,
                                    heroCenterX = size.width * 0.5f,
                                    heroTopY = (cy - halfH).coerceAtLeast(16f),
                                    heroBottomY = (cy + halfH).coerceAtMost(size.height),
                                    heroWidth = boxWPx * zoomFactor,
                                    intensity = 1.0f,
                                    isHorizontal = true
                                )
                            }
                        }
                )

                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top Clear Logo above the pulled-out 3D box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        NormalizedGameClearLogo(
                            logoUrl = game.clearLogoUrl,
                            contentDescription = "${game.displayTitle} logo",
                            preset = GameClearLogoPreset.CAROUSEL_TOP_HORIZONTAL,
                            alignment = Alignment.Center,
                            fillSlotWidth = false,
                            imageTestTag = "bookshelf_pulled_out_clear_logo",
                            fallback = {
                                Text(
                                    text = game.displayTitle,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = theme.textStrong,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        )
                    }

                    // 6-sided Physical 3D Game Box (true horizontal landscape for SNES/N64/GBA!)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        PhysicalBox3DCanvas(
                            item = reelItem,
                            spec = spec,
                            boxWidthPx = boxWPx,
                            boxHeightPx = boxHPx,
                            yawDeg = PhysicalBox3DMath.wrap180(entranceYaw.value + userYawDeg),
                            pitchDeg = userPitchDeg,
                            cameraDistPx = cameraDistPx,
                            modifier = Modifier
                                .size(width = (boxWDp * 1.48f).dp, height = (boxHDp * 1.38f).dp)
                                .graphicsLayer {
                                    scaleX = zoomFactor
                                    scaleY = zoomFactor
                                }
                                .testTag("bookshelf_pulled_out_3d_box")
                        )
                    }

                    // Action controls footer pill
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(BookshelfPillShape)
                                .background(accent)
                                .combinedClickable(onClick = onLaunchClick)
                                .padding(horizontal = 16.dp, vertical = 7.dp)
                                .testTag("bookshelf_launch_button")
                        ) {
                            Text(
                                text = if (isCloudRomm) "A  Download / Play" else "A  Launch Game",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = theme.onAccentColor(accent),
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(BookshelfPillShape)
                                .background(theme.cardSurfaceStrong)
                                .border(1.dp, theme.glassBorder, BookshelfPillShape)
                                .combinedClickable(onClick = onReturnClick)
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                                .testTag("bookshelf_return_button")
                        ) {
                            Text(
                                text = "B  Return to Shelf",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = theme.textPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Single-Screen Mode: Sleek side metadata + 2s idle video preview panel
            if (isSingleScreenMode) {
                BookshelfSingleScreenInfoPanel(
                    game = game,
                    accent = accent,
                    disableAutoPlay = reduceMotion || batterySaver,
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun BookshelfSingleScreenInfoPanel(
    game: GameItem,
    accent: Color,
    disableAutoPlay: Boolean,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val context = LocalContext.current
    val activeVideoUri = game.videoUriOverride?.takeIf { it.isNotBlank() }
        ?: game.videoPreviewUrl?.takeIf { it.isNotBlank() }
    val posterUrl = game.screenshotUrl?.takeIf { it.isNotBlank() }
        ?: game.heroArtUrl?.takeIf { it.isNotBlank() }

    Column(
        modifier = modifier
            .clip(BookshelfSidePanelShape)
            .background(theme.cardSurface.copy(alpha = 0.92f))
            .border(1.dp, theme.glassBorder, BookshelfSidePanelShape)
            .padding(14.dp)
            .testTag("bookshelf_single_screen_info_panel"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Gameplay screenshot + 2s idle muted 100%-fit video preview
        if (posterUrl != null || activeVideoUri != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black)
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            ) {
                if (posterUrl != null) {
                    val req = remember(posterUrl, context) {
                        ImageRequest.Builder(context)
                            .data(posterUrl)
                            .size(640, 360)
                            .scale(Scale.FIT)
                            .precision(Precision.INEXACT)
                            .allowRgb565(true)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = "${game.displayTitle} screenshot",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (activeVideoUri != null) {
                    IdleGameVideoPreviewLayer(
                        gameKey = game.id,
                        title = game.displayTitle,
                        videoUri = activeVideoUri,
                        accent = accent,
                        disableAutoPlay = disableAutoPlay,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Title + console header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(accent.copy(alpha = if (theme.isLight) 0.16f else 0.24f))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = game.consoleId.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp
                    ),
                    color = theme.readableAccent(accent),
                    maxLines = 1
                )
            }
            NormalizedGameClearLogo(
                logoUrl = game.clearLogoUrl,
                contentDescription = "${game.displayTitle} logo",
                preset = GameClearLogoPreset.SPLIT_PANE_HEADER,
                alignment = Alignment.CenterStart,
                fillSlotWidth = false,
                reserveSlotHeight = false,
                maxHeightCapDp = 42f,
                imageTestTag = "bookshelf_info_clear_logo",
                modifier = Modifier.weight(1f),
                fallback = {
                    Text(
                        text = game.displayTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = theme.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
        }

        // Metadata badges (deduplicated Players label)
        val infoChips = remember(game.developer, game.releaseYear, game.genre, game.players) {
            listOfNotNull(
                game.developer?.takeIf { it.isNotBlank() },
                game.releaseYear?.takeIf { it > 1950 }?.toString(),
                game.genre?.takeIf { it.isNotBlank() },
                game.players?.takeIf { it.isNotBlank() }?.let { raw ->
                    if (raw.contains("player", ignoreCase = true)) raw else "$raw Players"
                }
            )
        }
        if (infoChips.isNotEmpty()) {
            Text(
                text = infoChips.joinToString("  •  "),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = theme.readableAccent(accent),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(theme.glassBorder.copy(alpha = 0.7f))
        )

        // Description body
        val cleanDesc = game.description.trim().ifBlank { "Press A again to launch, or rotate the 3D box with the Right Stick." }
        Text(
            text = cleanDesc,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
            color = theme.textSecondary,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        )

        // 3D inspection & launch legend footer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(if (theme.isLight) Color(0x120F172A) else Color(0x55000000))
                .border(1.dp, theme.glassBorder.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Text(
                text = "R-Stick Rotate 3D Box  •  LT / RT Zoom  •  A Launch  •  B Return",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 10.sp
                ),
                color = theme.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
