package com.kvn92.androidfrontend.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.data.model.HeroStageMode
import com.kvn92.androidfrontend.ui.components.AppShortcutCard
import com.kvn92.androidfrontend.ui.components.ConsoleFolderCard
import com.kvn92.androidfrontend.ui.components.ControllerLegendBar
import com.kvn92.androidfrontend.ui.components.GameBoxArtCard
import com.kvn92.androidfrontend.ui.components.HeroVideoSnapPlayer
import com.kvn92.androidfrontend.ui.components.KeepListItemVisible
import com.kvn92.androidfrontend.ui.components.StylizedPageTitle
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.PlatformVisualStyle
import com.kvn92.androidfrontend.viewmodel.HomeUiState

private data class HeroSpotlightModel(
    val key: String,
    val badge: String,
    val metaText: String,
    val title: String,
    val description: String,
    val style: PlatformVisualStyle,
    val artUrl: String? = null,
    val clearLogoUrl: String? = null,
    val videoUri: String? = null,
    val appIcon: ImageBitmap? = null,
    val playTimeLabel: String? = null,
    val isFavorite: Boolean = false,
    val isCloud: Boolean = false,
    val legend: List<Pair<String, String>> = emptyList()
)

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onRecentAppClick: (Int) -> Unit,
    onRecentGameClick: (Int) -> Unit,
    onConsoleClick: (Int) -> Unit,
    onPinnedCollectionClick: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val spotlight = resolveHeroSpotlight(uiState)
    val row0Total = uiState.recentApps.size + uiState.recentGames.size
    val homeCardWidth = uiState.layoutDensity.homeCardWidthDp.dp
    val homeArtHeight = uiState.layoutDensity.cardArtHeightDp.dp

    val shelfState = rememberLazyListState()
    val row0State = rememberLazyListState()
    val row1State = rememberLazyListState()
    val row2State = rememberLazyListState()

    KeepListItemVisible(state = shelfState, focusedIndex = uiState.focusedRow)
    KeepListItemVisible(state = row0State, focusedIndex = if (uiState.focusedRow == 0) uiState.focusedCol else -1)
    KeepListItemVisible(state = row1State, focusedIndex = if (uiState.focusedRow == 1) uiState.focusedCol else -1)
    KeepListItemVisible(state = row2State, focusedIndex = if (uiState.focusedRow == 2) uiState.focusedCol else -1)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StylizedPageTitle(
            title = "Home",
            accentColor = spotlight.style.primaryAccent
        )

        // Pinned Upper Hero Stage (Full / Compact / Hidden)
        if (uiState.heroStageMode != HeroStageMode.HIDDEN) {
            HeroStageBanner(
                spotlight = spotlight,
                mode = uiState.heroStageMode
            )
        }

        // Lower Scrollable Ribbon Shelf
        LazyColumn(
            state = shelfState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "row_continue") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShelfHeader(
                        title = "CONTINUE PLAYING",
                        active = uiState.focusedRow == 0,
                        counterText = if (row0Total > 0) "${(uiState.focusedCol + 1).coerceIn(1, row0Total)} / $row0Total" else "0",
                        accentColor = spotlight.style.primaryAccent
                    )

                    if (uiState.recentApps.isEmpty() && uiState.recentGames.isEmpty()) {
                        Text(
                            text = "Launch any app from Apps, scan a ROM folder in Settings, or sync your RomM library to populate this shelf.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LauncherColors.TextMuted,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                        )
                    } else {
                        LazyRow(
                            state = row0State,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            itemsIndexed(uiState.recentApps) { index, app ->
                                AppShortcutCard(
                                    appInfo = app,
                                    focused = uiState.focusedRow == 0 && uiState.focusedCol == index,
                                    onClick = { onRecentAppClick(index) },
                                    modifier = Modifier.width((homeCardWidth - 10.dp).coerceAtLeast(100.dp))
                                )
                            }
                            itemsIndexed(uiState.recentGames) { index, game ->
                                val colIndex = uiState.recentApps.size + index
                                GameBoxArtCard(
                                    game = game,
                                    focused = uiState.focusedRow == 0 && uiState.focusedCol == colIndex,
                                    onClick = { onRecentGameClick(index) },
                                    artHeight = homeArtHeight,
                                    modifier = Modifier.width(homeCardWidth)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "row_consoles") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShelfHeader(
                        title = "CONSOLE DECKS",
                        active = uiState.focusedRow == 1,
                        counterText = if (uiState.highlightedConsoles.isNotEmpty()) {
                            "${if (uiState.focusedRow == 1) (uiState.focusedCol + 1).coerceIn(1, uiState.highlightedConsoles.size) else uiState.highlightedConsoles.size} / ${uiState.highlightedConsoles.size}"
                        } else {
                            "0"
                        },
                        accentColor = spotlight.style.primaryAccent
                    )

                    if (uiState.highlightedConsoles.isEmpty()) {
                        Text(
                            text = "Console deck plates appear once a ROM folder is scanned or RomM syncs in Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LauncherColors.TextMuted,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                        )
                    } else {
                        LazyRow(
                            state = row1State,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            itemsIndexed(uiState.highlightedConsoles) { index, console ->
                                ConsoleFolderCard(
                                    console = console,
                                    focused = uiState.focusedRow == 1 && uiState.focusedCol == index,
                                    onClick = { onConsoleClick(index) },
                                    modifier = Modifier.width(214.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.pinnedCollections.isNotEmpty()) {
                item(key = "row_collections") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ShelfHeader(
                            title = "PINNED COLLECTIONS",
                            active = uiState.focusedRow == 2,
                            counterText = "${if (uiState.focusedRow == 2) (uiState.focusedCol + 1).coerceIn(1, uiState.pinnedCollections.size) else uiState.pinnedCollections.size} / ${uiState.pinnedCollections.size}",
                            accentColor = spotlight.style.primaryAccent
                        )
                        LazyRow(
                            state = row2State,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            itemsIndexed(uiState.pinnedCollections) { index, col ->
                                val focused = uiState.focusedRow == 2 && uiState.focusedCol == index
                                com.kvn92.androidfrontend.ui.components.FocusFrame(
                                    focused = focused,
                                    onClick = { onPinnedCollectionClick(index) },
                                    cornerRadius = 11.dp,
                                    accentColor = spotlight.style.primaryAccent,
                                    surfaceColor = LauncherColors.GlassSurface
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .width(168.dp)
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = col.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = LauncherColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${col.itemKeys.size} items • Pinned",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = spotlight.style.primaryAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStageBanner(
    spotlight: HeroSpotlightModel,
    mode: HeroStageMode,
    modifier: Modifier = Modifier
) {
    val isCompact = mode == HeroStageMode.COMPACT
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(if (isCompact) 76.dp else 126.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        LauncherColors.GlassSurfaceStrong,
                        spotlight.style.primaryAccent.copy(alpha = 0.14f),
                        LauncherColors.GlassSurface
                    )
                )
            )
            .border(1.dp, spotlight.style.primaryAccent.copy(alpha = 0.36f), RoundedCornerShape(16.dp))
    ) {
        if (!isCompact && !spotlight.videoUri.isNullOrBlank()) {
            HeroVideoSnapPlayer(
                videoUri = spotlight.videoUri,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                LauncherColors.Background.copy(alpha = 0.90f),
                                LauncherColors.Background.copy(alpha = 0.72f),
                                LauncherColors.Background.copy(alpha = 0.25f)
                            )
                        )
                    )
            )
        }

        AnimatedContent(
            targetState = spotlight,
            transitionSpec = {
                (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 6 })
                    .togetherWith(fadeOut(tween(130)) + slideOutVertically(tween(130)) { -it / 8 })
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = if (isCompact) 8.dp else 12.dp),
            label = "heroSpotlightTransition"
        ) { item ->
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(if (isCompact) 2.dp else 5.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(item.style.primaryAccent.copy(alpha = 0.22f))
                                .border(1.dp, item.style.primaryAccent.copy(alpha = 0.65f), RoundedCornerShape(5.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = item.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = item.style.primaryAccent
                            )
                        }
                        if (item.isCloud) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(LauncherColors.FocusCyanSoft)
                                    .border(1.dp, LauncherColors.FocusCyan.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "CLOUD",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LauncherColors.FocusCyan
                                )
                            }
                        }
                        Text(
                            text = item.metaText,
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        item.playTimeLabel?.let { pt ->
                            Text(
                                text = "• $pt",
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.AccentAmber
                            )
                        }
                        if (item.isFavorite) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Favorite",
                                tint = LauncherColors.AccentAmber,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    if (!item.clearLogoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = item.clearLogoUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.CenterStart,
                            modifier = Modifier
                                .height(if (isCompact) 26.dp else 36.dp)
                                .width(if (isCompact) 180.dp else 240.dp)
                        )
                    } else {
                        Text(
                            text = item.title,
                            style = if (isCompact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!isCompact) {
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LauncherColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (item.legend.isNotEmpty()) {
                            ControllerLegendBar(items = item.legend)
                        }
                    }
                }

                // Right floating cover / app icon / monogram preview
                Box(
                    modifier = Modifier
                        .width(if (isCompact) 48.dp else 72.dp)
                        .height(if (isCompact) 58.dp else 94.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    item.style.primaryAccent.copy(alpha = 0.30f),
                                    LauncherColors.SurfaceVariant
                                )
                            )
                        )
                        .border(1.dp, LauncherColors.GlassRimLight, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        !item.artUrl.isNullOrBlank() -> AsyncImage(
                            model = item.artUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        item.appIcon != null -> Image(
                            bitmap = item.appIcon,
                            contentDescription = item.title,
                            modifier = Modifier
                                .size(if (isCompact) 36.dp else 50.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        else -> Text(
                            text = item.style.monogram,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                            color = item.style.primaryAccent.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShelfHeader(
    title: String,
    active: Boolean,
    counterText: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(12.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (active) accentColor else LauncherColors.TextMuted.copy(alpha = 0.4f))
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) LauncherColors.TextPrimary else LauncherColors.TextSecondary
            )
        }
        Text(
            text = counterText,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) accentColor else LauncherColors.TextMuted
        )
    }
}

private fun resolveHeroSpotlight(uiState: HomeUiState): HeroSpotlightModel {
    if (uiState.focusedRow == 0) {
        val appsSize = uiState.recentApps.size
        if (uiState.focusedCol < appsSize) {
            val app = uiState.recentApps[uiState.focusedCol]
            val style = ConsolePlatformPalette.forHub(com.kvn92.androidfrontend.data.model.LauncherHub.APPS)
            return HeroSpotlightModel(
                key = "app:${app.shortcut.packageName}",
                badge = if (app.shortcut.isGame) "ANDROID GAME" else "ANDROID APP",
                metaText = app.shortcut.packageName,
                title = app.shortcut.label,
                description = "Recently opened shortcut ready for instant launch directly from your Home sanctuary.",
                style = style,
                appIcon = app.icon,
                legend = listOf("A" to "Launch", "X" to "Info")
            )
        }
        val game = uiState.recentGames.getOrNull(uiState.focusedCol - appsSize)
        if (game != null) {
            val style = ConsolePlatformPalette.forConsoleId(game.consoleId)
            val isCloud = game.romUri?.startsWith("romm://") == true
            val playTime = if (game.playTimeMinutes > 0) {
                val h = game.playTimeMinutes / 60
                val m = game.playTimeMinutes % 60
                if (h > 0) "${h}h ${m}m" else "${m}m"
            } else null
            return HeroSpotlightModel(
                key = "game:${game.id}",
                badge = style.monogram,
                metaText = listOfNotNull(
                    style.eraLabel,
                    game.releaseYear?.toString()
                ).joinToString(" • "),
                title = game.displayTitle,
                description = game.description.ifBlank { "Ready to launch from your console library." },
                style = style,
                artUrl = game.heroArtUrl ?: game.boxArtUrl,
                clearLogoUrl = game.clearLogoUrl,
                videoUri = if (uiState.heroStageMode == HeroStageMode.FULL && !game.isPreviewPlaceholder) {
                    uiState.activeHeroVideoUri
                } else null,
                playTimeLabel = playTime,
                isFavorite = game.isFavorite,
                isCloud = isCloud,
                legend = listOf(
                    "A" to if (isCloud) "Download & Play" else if (game.isPreviewPlaceholder) "Open Deck" else "Play",
                    "Y" to if (game.isFavorite) "Unfavorite" else "Favorite",
                    "X" to if (game.isPreviewPlaceholder) "Console" else "Options",
                    "L3" to "Search"
                )
            )
        }
    } else if (uiState.focusedRow == 1) {
        val console = uiState.highlightedConsoles.getOrNull(uiState.focusedCol)
        if (console != null) {
            val style = ConsolePlatformPalette.forConsoleId(console.id)
            return HeroSpotlightModel(
                key = "console:${console.id}",
                badge = console.shortName,
                metaText = "${console.manufacturer} • ${if (console.releaseYear > 0) console.releaseYear else style.eraLabel} • ${console.gameCount} ROMs",
                title = console.name,
                description = console.bio,
                style = style,
                artUrl = console.photoUrl ?: console.logoUrl,
                legend = listOf("A" to "Open Deck", "L3" to "Search")
            )
        }
    } else {
        val col = uiState.pinnedCollections.getOrNull(uiState.focusedCol)
        if (col != null) {
            return HeroSpotlightModel(
                key = "col:${col.id}",
                badge = "PLAYLIST",
                metaText = "PINNED COLLECTION • ${col.itemKeys.size} ITEMS",
                title = col.name,
                description = "Jump directly into your pinned collection of ROMs and Android games in Library.",
                style = ConsolePlatformPalette.defaultStyle,
                legend = listOf("A" to "Open Collection", "L3" to "Search")
            )
        }
    }

    return HeroSpotlightModel(
        key = "welcome",
        badge = "HOME",
        metaText = "CONSOLE FRONT-END",
        title = "Your Gaming Sanctuary",
        description = "Press START or swipe from the left edge to switch pages and quick settings, L3 to search, or connect your ROM folder and RomM server in Settings.",
        style = ConsolePlatformPalette.defaultStyle,
        legend = listOf("START" to "Menu", "L3" to "Search", "SELECT" to "Settings")
    )
}
