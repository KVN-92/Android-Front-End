package com.kvn92.arcds.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kvn92.arcds.data.model.AnimatedBackgroundStyle
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalReduceMotion
import com.kvn92.arcds.viewmodel.CarouselCustomizerUiState

private val CURATED_PREVIEW_CONSOLE_IDS = listOf(
    "snes",
    "psx",
    "n64",
    "gba",
    "nds",
    "gc",
    "ps2",
    "psp",
    "dreamcast",
    "genesis",
    "nes",
    "saturn"
)

/**
 * Resolves the console deck shown inside the 3D Carousel Customizer live preview.
 * Uses the player's real Library console cards whenever at least 5 exist, otherwise pads with
 * iconic curated platforms from [BuiltInConsoleCatalog] so 5-, 7-, and 9-card layouts stay lush.
 */
fun resolveCarouselPreviewDeckItems(libraryDeckItems: List<LibraryDeckItem>): List<LibraryDeckItem> {
    val realConsoles = libraryDeckItems.filterIsInstance<LibraryDeckItem.ConsoleDeck>()
    if (realConsoles.size >= 5) return realConsoles

    val catalog = BuiltInConsoleCatalog()
    val existingIds = realConsoles.mapTo(HashSet()) { it.console.id.lowercase() }
    val merged = ArrayList<LibraryDeckItem>(maxOf(9, realConsoles.size))
    merged.addAll(realConsoles)

    for (id in CURATED_PREVIEW_CONSOLE_IDS) {
        if (merged.size >= 9) break
        if (id in existingIds) continue
        val spec = catalog.getSpecById(id) ?: continue
        merged += LibraryDeckItem.ConsoleDeck(spec.info.copy(gameCount = 12))
        existingIds.add(id)
    }
    if (merged.size < 9) {
        for (spec in catalog.allSpecs()) {
            if (merged.size >= 9) break
            val lower = spec.info.id.lowercase()
            if (lower in existingIds) continue
            merged += LibraryDeckItem.ConsoleDeck(spec.info.copy(gameCount = 8))
            existingIds.add(lower)
        }
    }
    return merged
}

/**
 * Live full-bleed 3D Carousel Preview Stage shared by:
 * - **Single-Screen Mode**: Left 52% preview pane inside [CarouselCustomizerWindow]
 * - **Dual-Screen Mode**: Full-screen dedicated live stage on **Screen 2** (`CompanionBrowsingSurface`),
 *   automatically flipping between Vertical and Horizontal orientation to match `state.editingProfile`.
 */
@Composable
fun CarouselCustomizerPreviewStage(
    state: CarouselCustomizerUiState,
    libraryDeckItems: List<LibraryDeckItem>,
    animatedBackground: AnimatedBackgroundStyle,
    onPreviewFocusChanged: (index: Int, itemCount: Int) -> Unit,
    onSpinFeedback: () -> Unit,
    isDedicatedSecondScreen: Boolean = false,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val previewItems = remember(libraryDeckItems) {
        resolveCarouselPreviewDeckItems(libraryDeckItems)
    }
    if (previewItems.isEmpty()) return

    val displayedConfig = state.displayedConfig
    val safeIndex = if (displayedConfig.infiniteLoop) {
        VerticalCarouselMath.wrapIndex(state.previewFocusedIndex, previewItems.size)
    } else {
        state.previewFocusedIndex.coerceIn(0, previewItems.lastIndex)
    }

    var visualCenterIndex by remember(previewItems.size) { mutableStateOf<Int?>(null) }
    LaunchedEffect(previewItems.size) {
        if (state.previewItemCount != previewItems.size) {
            onPreviewFocusChanged(safeIndex, previewItems.size)
        }
    }

    val activeIdx = (visualCenterIndex ?: safeIndex).coerceIn(0, previewItems.lastIndex)
    val activeItem = previewItems[activeIdx]
    val activeConsoleId = (activeItem as? LibraryDeckItem.ConsoleDeck)?.console?.id
    val platformStyle = remember(activeConsoleId) {
        ConsolePlatformPalette.forConsoleId(activeConsoleId)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF070910))
            .testTag(
                if (isDedicatedSecondScreen) "carousel_customizer_screen2_preview"
                else "carousel_customizer_live_preview"
            )
    ) {
        AtmosphericBackdrop(
            artUrl = null,
            platformStyle = platformStyle,
            animatedBackground = animatedBackground,
            backdropBrightnessPercent = displayedConfig.backdropBrightnessPercent,
            modifier = Modifier.fillMaxSize()
        )

        VerticalConsoleCarousel(
            items = previewItems,
            focusedIndex = safeIndex,
            reduceMotion = reduceMotion,
            isSingleScreenMode = state.editingProfile.isVertical,
            carouselConfig = displayedConfig,
            showDetailsInSingleScreen = false,
            onDeckItemFocus = { idx ->
                onPreviewFocusChanged(idx, previewItems.size)
            },
            onDeckItemClick = { idx ->
                // Tapping the already-centered card gives a gentle preview step forward so users can test feel quickly
                val next = CarouselDynamicMath.stepIndex(
                    currentIndex = idx,
                    delta = 1,
                    count = previewItems.size,
                    infiniteLoop = displayedConfig.infiniteLoop
                )
                onSpinFeedback()
                onPreviewFocusChanged(next, previewItems.size)
            },
            onVisualCenterIndexChange = { centerIdx ->
                visualCenterIndex = centerIdx
            },
            onSpinFeedback = onSpinFeedback,
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = if (isDedicatedSecondScreen) 18.dp else 10.dp)
        )

        // Compact top-left live profile & active console telemetry pill
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color(0xCC0A0E17),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, platformStyle.primaryAccent.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(platformStyle.primaryAccent)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "${state.editingProfile.shortLabel} • ${state.editingProfile.orientationLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${activeItem.title} • ${displayedConfig.animationStyle.shortLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (state.isComparingSaved) {
                Surface(
                    color = Color(0xE6332200),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.2.dp, Color(0xFFFFB74D)),
                    modifier = Modifier.testTag("carousel_compare_saved_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Compare,
                            contentDescription = "Comparing saved carousel",
                            tint = Color(0xFFFFCC80),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "SAVED PREVIEW",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFFE0B2)
                        )
                    }
                }
            }
        }

        // Subtle bottom-center live interaction hint pill
        Surface(
            color = Color(0xB3090D16),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, theme.glassBorder.copy(alpha = 0.55f)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.ViewCarousel,
                    contentDescription = null,
                    tint = platformStyle.primaryAccent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (isDedicatedSecondScreen) {
                        "Drag or tap any card • L1 / R1 or Right Stick to spin"
                    } else {
                        "Drag / tap card • L1/R1 spin"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
