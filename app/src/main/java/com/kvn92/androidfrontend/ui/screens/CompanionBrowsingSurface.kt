package com.kvn92.androidfrontend.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.data.model.CompanionDeskResolver
import com.kvn92.androidfrontend.data.model.CompanionTrophyFilter
import com.kvn92.androidfrontend.data.model.DownloadQueueItem
import com.kvn92.androidfrontend.data.model.DownloadQueueStatus
import com.kvn92.androidfrontend.data.model.DownloadsCancelGuardState
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LibraryDeckItem
import com.kvn92.androidfrontend.data.remote.impl.UpdateFlowState
import com.kvn92.androidfrontend.ui.components.ConsoleHardwareEmblem
import com.kvn92.androidfrontend.ui.components.ConsolePlateShapes
import com.kvn92.androidfrontend.ui.components.ConsolePulsingLoader
import com.kvn92.androidfrontend.ui.components.KeepListItemVisible
import com.kvn92.androidfrontend.ui.components.consoleClickable
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.viewmodel.AppsUiState
import com.kvn92.androidfrontend.viewmodel.DownloadsCategory
import com.kvn92.androidfrontend.viewmodel.DownloadsUiState
import com.kvn92.androidfrontend.viewmodel.LibraryUiState
import com.kvn92.androidfrontend.viewmodel.RetroAchievementsUiState
import com.kvn92.androidfrontend.viewmodel.RommUiState
import com.kvn92.androidfrontend.viewmodel.SettingsUiState
import kotlinx.coroutines.delay

/**
 * Snapshot of locked-page browsing context passed from BoundCompanionSurface into Screen 2.
 */
data class CompanionBrowsingContext(
    val libraryState: LibraryUiState = LibraryUiState(),
    val rommState: RommUiState = RommUiState(),
    val raState: RetroAchievementsUiState = RetroAchievementsUiState(),
    val downloadsState: DownloadsUiState = DownloadsUiState(),
    val settingsState: SettingsUiState = SettingsUiState(),
    val appsState: AppsUiState = AppsUiState(),
    val recentGamesByConsoleId: Map<String, List<GameItem>> = emptyMap(),
    val focusedPreview: FocusedItemPreview? = null
)

/**
 * Interactive touch shortcuts available on Screen 2 while browsing locked launcher pages.
 */
data class CompanionBrowsingActions(
    val onLaunchRecentGame: (GameItem) -> Unit = {},
    val onSelectRaFilter: (CompanionTrophyFilter) -> Unit = {},
    val onTogglePinRaAchievement: (raGameId: String, achievementId: String) -> Unit = { _, _ -> },
    val onRefreshRaChecklist: () -> Unit = {},
    val onToggleDownloadItem: (String) -> Unit = {},
    val onCancelDownloadItem: (String) -> Unit = {}
)

/**
 * Locked two-screen hub expansion surface for Screen 2.
 * Transitions in lockstep with Top Screen using the exact same subtle horizontal slide + fade,
 * with a blank top-left so the matching hub color theme communicates locked pages cleanly.
 */
@Composable
fun CompanionBrowsingSurface(
    activeHub: LauncherHub,
    context: CompanionBrowsingContext,
    actions: CompanionBrowsingActions,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = activeHub,
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(tween(0)).togetherWith(fadeOut(tween(0)))
            } else {
                val forward = targetState.ordinal >= initialState.ordinal
                val slideOffset = { fullWidth: Int ->
                    if (forward) fullWidth / 12 else -fullWidth / 12
                }
                (fadeIn(tween(170, easing = FastOutSlowInEasing)) +
                    slideInHorizontally(tween(170, easing = FastOutSlowInEasing), slideOffset))
                    .togetherWith(
                        fadeOut(tween(120)) +
                            slideOutHorizontally(tween(120)) { fullWidth ->
                                if (forward) -fullWidth / 16 else fullWidth / 16
                            }
                    )
            }
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("companion_browsing_hub_${activeHub.name.lowercase()}"),
        label = "companionLockedHubTransition"
    ) { hub ->
        val accent = ConsolePlatformPalette.forHub(hub).primaryAccent
        when (hub) {
            LauncherHub.LIBRARY -> CompanionLibraryExpansion(
                libraryState = context.libraryState,
                recentGamesByConsoleId = context.recentGamesByConsoleId,
                preview = context.focusedPreview,
                accent = accent,
                onLaunchRecentGame = actions.onLaunchRecentGame
            )
            LauncherHub.ROMM -> CompanionRommExpansion(
                rommState = context.rommState,
                preview = context.focusedPreview,
                accent = accent
            )
            LauncherHub.RETRO_ACHIEVEMENTS -> CompanionRaExpansion(
                raState = context.raState,
                accent = accent,
                onSelectFilter = actions.onSelectRaFilter,
                onTogglePin = actions.onTogglePinRaAchievement,
                onRefresh = actions.onRefreshRaChecklist
            )
            LauncherHub.DOWNLOADS -> CompanionDownloadsExpansion(
                downloadsState = context.downloadsState,
                preview = context.focusedPreview,
                accent = accent,
                onToggleItem = actions.onToggleDownloadItem,
                onCancelItem = actions.onCancelDownloadItem
            )
            LauncherHub.SETTINGS -> CompanionSettingsExpansion(
                settingsState = context.settingsState,
                preview = context.focusedPreview,
                accent = accent
            )
            LauncherHub.APPS -> CompanionAppsExpansion(
                appsState = context.appsState,
                preview = context.focusedPreview,
                accent = accent
            )
        }
    }
}

@Composable
private fun CompanionLibraryExpansion(
    libraryState: LibraryUiState,
    recentGamesByConsoleId: Map<String, List<GameItem>>,
    preview: FocusedItemPreview?,
    accent: Color,
    onLaunchRecentGame: (GameItem) -> Unit
) {
    val inDetail = libraryState.selectedConsole != null ||
        libraryState.selectedSmartCollection != null ||
        libraryState.selectedCustomCollection != null
    if (!inDetail) {
        val deckItem = libraryState.deckItems.getOrNull(libraryState.savedConsoleDeckIndex)
            ?: libraryState.deckItems.getOrNull(libraryState.focusedIndex)
        val consoleId = when (deckItem) {
            is LibraryDeckItem.ConsoleDeck -> deckItem.console.id
            else -> preview?.consoleId
        }
        val title = when (deckItem) {
            is LibraryDeckItem.ConsoleDeck -> deckItem.console.name
            is LibraryDeckItem.BuiltInFolder -> deckItem.kind.title
            is LibraryDeckItem.CustomCollectionFolder -> deckItem.collection.name
            else -> preview?.title ?: "Library"
        }
        val subtitle = when (deckItem) {
            is LibraryDeckItem.ConsoleDeck -> {
                val count = deckItem.console.gameCount
                val mfr = deckItem.console.manufacturer.takeIf { it.isNotBlank() }
                listOfNotNull(mfr, "$count ${if (count == 1) "Game" else "Games"}").joinToString(" • ")
            }
            is LibraryDeckItem.BuiltInFolder -> "${deckItem.gameCount} Games"
            is LibraryDeckItem.CustomCollectionFolder -> "${deckItem.gameCount} Items"
            else -> preview?.subtitle.orEmpty()
        }
        val recents = if (consoleId != null) {
            recentGamesByConsoleId[consoleId].orEmpty()
        } else {
            libraryState.continuePlayingGames.take(6)
        }
        CompanionCoverFlowExpansion(
            consoleId = consoleId,
            title = title,
            subtitle = subtitle,
            description = preview?.description.orEmpty(),
            recentGames = recents,
            accent = accent,
            onLaunchRecentGame = onLaunchRecentGame
        )
        return
    }

    val totalGames = libraryState.gamesInConsole.size
    val focusedApp = if (libraryState.selectedCustomCollection != null && libraryState.focusedIndex >= totalGames) {
        libraryState.collectionApps.getOrNull(libraryState.focusedIndex - totalGames)
    } else {
        null
    }
    if (focusedApp != null) {
        CompanionFocusedAppShowcase(
            app = focusedApp,
            categoryLabel = "Collection App",
            accent = accent
        )
        return
    }
    val focusedGame = libraryState.gamesInConsole.getOrNull(libraryState.focusedIndex)
    CompanionGameArtAndMetadataPane(
        title = focusedGame?.displayTitle ?: preview?.title ?: "Select a Game",
        artUrl = focusedGame?.boxArtUrl ?: focusedGame?.heroArtUrl ?: preview?.artUrl,
        clearLogoUrl = focusedGame?.clearLogoUrl ?: preview?.clearLogoUrl,
        consoleId = focusedGame?.consoleId ?: libraryState.selectedConsole?.id ?: preview?.consoleId,
        releaseYear = focusedGame?.releaseYear ?: preview?.releaseYear,
        studio = focusedGame?.developer?.takeIf { it.isNotBlank() }
            ?: focusedGame?.publisher?.takeIf { it.isNotBlank() }
            ?: preview?.developer
            ?: preview?.publisher,
        genre = focusedGame?.genre ?: preview?.genre,
        rating = focusedGame?.rating ?: preview?.rating,
        playTimeMinutes = focusedGame?.playTimeMinutes ?: preview?.playTimeMinutes ?: 0,
        discCount = preview?.discCount ?: 1,
        hasRa = focusedGame?.let { it.id in libraryState.raTrackedGameIds || !it.raGameIdOverride.isNullOrBlank() }
            ?: !preview?.raGameId.isNullOrBlank(),
        description = focusedGame?.description?.takeIf { it.isNotBlank() } ?: preview?.description.orEmpty(),
        downloadItem = null,
        accent = accent
    )
}

@Composable
private fun CompanionRommExpansion(
    rommState: RommUiState,
    preview: FocusedItemPreview?,
    accent: Color
) {
    if (!rommState.isInDetailView) {
        val deckItem = rommState.deckItems.getOrNull(rommState.deckFocusedIndex)
        val consoleId = (deckItem as? LibraryDeckItem.ConsoleDeck)?.console?.id ?: preview?.consoleId
        val title = when (deckItem) {
            is LibraryDeckItem.ConsoleDeck -> deckItem.console.name
            is LibraryDeckItem.BuiltInFolder -> deckItem.kind.title
            else -> preview?.title ?: "RomM Cloud Library"
        }
        val subtitle = when (deckItem) {
            is LibraryDeckItem.ConsoleDeck -> "${deckItem.console.gameCount} Cloud ROMs"
            else -> preview?.subtitle ?: "${rommState.totalCloudCount} Cloud ROMs"
        }
        CompanionCoverFlowExpansion(
            consoleId = consoleId,
            title = title,
            subtitle = subtitle,
            description = preview?.description.orEmpty().ifBlank { "Browse server platforms and queue ROMs directly to storage." },
            recentGames = emptyList(),
            accent = accent,
            onLaunchRecentGame = {}
        )
        return
    }

    val focusedGame = rommState.cloudGames.getOrNull(rommState.focusedIndex)
    val queueItem = focusedGame?.let { rommState.queueStatusesByGameId[it.id] }
    CompanionGameArtAndMetadataPane(
        title = focusedGame?.displayTitle ?: preview?.title ?: "Cloud ROM",
        artUrl = focusedGame?.boxArtUrl ?: focusedGame?.heroArtUrl ?: preview?.artUrl,
        clearLogoUrl = focusedGame?.clearLogoUrl ?: preview?.clearLogoUrl,
        consoleId = focusedGame?.consoleId ?: rommState.selectedConsole?.id ?: preview?.consoleId,
        releaseYear = focusedGame?.releaseYear ?: preview?.releaseYear,
        studio = focusedGame?.developer ?: focusedGame?.publisher ?: preview?.developer,
        genre = focusedGame?.genre ?: preview?.genre,
        rating = focusedGame?.rating ?: preview?.rating,
        playTimeMinutes = focusedGame?.playTimeMinutes ?: 0,
        discCount = preview?.discCount ?: 1,
        hasRa = false,
        description = focusedGame?.description?.takeIf { it.isNotBlank() } ?: preview?.description.orEmpty(),
        downloadItem = queueItem,
        accent = accent
    )
}

@Composable
private fun CompanionCoverFlowExpansion(
    consoleId: String?,
    title: String,
    subtitle: String,
    description: String,
    recentGames: List<GameItem>,
    accent: Color,
    onLaunchRecentGame: (GameItem) -> Unit
) {
    val theme = LocalConsoleTheme.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 20.dp, end = 20.dp, top = 40.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(theme.glassSurfaceStrong.copy(alpha = 0.72f))
                .border(1.dp, accent.copy(alpha = 0.36f), RoundedCornerShape(16.dp))
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (!consoleId.isNullOrBlank()) {
                    ConsoleHardwareEmblem(
                        consoleId = consoleId,
                        primaryAccent = accent,
                        modifier = Modifier.size(50.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (description.isNotBlank()) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = LauncherColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (recentGames.isNotEmpty()) {
            Text(
                text = "RECENT PLAYS • TAP TO LAUNCH",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = LauncherColors.TextMuted
            )
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("companion_coverflow_recent_shelf"),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(recentGames, key = { it.id }) { game ->
                    Column(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .width(106.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(theme.glassSurface.copy(alpha = 0.78f))
                            .border(1.dp, theme.glassBorder, RoundedCornerShape(12.dp))
                            .consoleClickable { onLaunchRecentGame(game) }
                            .padding(8.dp)
                            .testTag("companion_recent_play_${game.id}"),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.75f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(LauncherColors.BackgroundElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            val art = game.boxArtUrl ?: game.heroArtUrl
                            if (!art.isNullOrBlank()) {
                                AsyncImage(
                                    model = art,
                                    contentDescription = game.displayTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                ConsoleHardwareEmblem(
                                    consoleId = game.consoleId,
                                    primaryAccent = accent,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        Text(
                            text = game.displayTitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = LauncherColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun CompanionGameArtAndMetadataPane(
    title: String,
    artUrl: String?,
    clearLogoUrl: String?,
    consoleId: String?,
    releaseYear: Int?,
    studio: String?,
    genre: String?,
    rating: Float?,
    playTimeMinutes: Int,
    discCount: Int,
    hasRa: Boolean,
    description: String,
    downloadItem: DownloadQueueItem?,
    accent: Color
) {
    val theme = LocalConsoleTheme.current
    val metaParts = remember(releaseYear, studio, genre, rating, playTimeMinutes) {
        buildList {
            releaseYear?.takeIf { it > 1950 }?.let { add(it.toString()) }
            studio?.takeIf { it.isNotBlank() }?.let { add(it) }
            genre?.takeIf { it.isNotBlank() }?.let { add(it) }
            rating?.takeIf { it > 0f }?.let { add("★ ${"%.1f".format(it)}") }
            if (playTimeMinutes > 0) {
                val hrs = playTimeMinutes / 60
                val mins = playTimeMinutes % 60
                add(if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m")
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 20.dp, end = 20.dp, top = 40.dp, bottom = 16.dp)
            .testTag("companion_game_art_metadata_pane")
    ) {
        val isCompactWidth = maxWidth < 520.dp
        val artFraction = if (isCompactWidth) 0.40f else 0.36f

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left shadowed natural-ratio Box Art
            Box(
                modifier = Modifier
                    .fillMaxWidth(artFraction)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                if (!artUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artUrl,
                        contentDescription = "$title box art",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .shadow(14.dp, RoundedCornerShape(14.dp), clip = false)
                            .clip(RoundedCornerShape(14.dp))
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .aspectRatio(0.75f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(accent.copy(alpha = 0.20f), theme.glassSurfaceStrong)
                                )
                            )
                            .border(1.2.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (!consoleId.isNullOrBlank()) {
                            ConsoleHardwareEmblem(
                                consoleId = consoleId,
                                primaryAccent = accent,
                                modifier = Modifier.size(56.dp)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = LauncherColors.TextPrimary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Right Clear Logo + Metadata + Synopsis (+ RomM transfer card if active)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
            ) {
                if (!clearLogoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = clearLogoUrl,
                        contentDescription = "$title logo",
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.CenterStart,
                        modifier = Modifier
                            .fillMaxWidth(0.82f)
                            .heightIn(max = 58.dp)
                    )
                } else {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = LauncherColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (metaParts.isNotEmpty() || discCount > 1 || hasRa) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (metaParts.isNotEmpty()) {
                            Text(
                                text = metaParts.joinToString(" • "),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        if (discCount > 1) {
                            CompanionMiniBadge(text = "$discCount DISCS", color = LauncherColors.FocusCyan)
                        }
                        if (hasRa) {
                            CompanionMiniBadge(text = "RA", color = LauncherColors.AccentAmber)
                        }
                    }
                }

                if (description.isNotBlank()) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                        color = LauncherColors.TextSecondary,
                        maxLines = if (downloadItem != null) 3 else 5,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (downloadItem != null) {
                    val pct = (downloadItem.progressFraction * 100f).toInt().coerceIn(0, 100)
                    val dlColor = when (downloadItem.status) {
                        DownloadQueueStatus.FAILED -> LauncherColors.StatusRed
                        DownloadQueueStatus.PAUSED -> LauncherColors.AccentAmber
                        DownloadQueueStatus.COMPLETED -> LauncherColors.StatusGreen
                        else -> accent
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(theme.glassSurfaceStrong.copy(alpha = 0.85f))
                            .border(1.dp, dlColor.copy(alpha = 0.50f), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = downloadItem.status.name,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = dlColor
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = LauncherColors.TextPrimary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { downloadItem.progressFraction.coerceIn(0f, 1f) },
                            color = dlColor,
                            trackColor = LauncherColors.Surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompanionRaExpansion(
    raState: RetroAchievementsUiState,
    accent: Color,
    onSelectFilter: (CompanionTrophyFilter) -> Unit,
    onTogglePin: (String, String) -> Unit,
    onRefresh: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val activeGame = raState.effectiveDualScreenGame
    val checklist = raState.effectiveDualScreenChecklist
    val isDpadActiveHere = raState.selectedGame != null
    val listState = rememberLazyListState()

    if (activeGame == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (raState.isConfigured) {
                    "Highlight any game on Top to inspect its live RetroAchievements checklist."
                } else {
                    "Sign in to RetroAchievements on Top to browse live checklists here."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = LauncherColors.TextMuted
            )
        }
        return
    }

    val pinnedIds = raState.pinnedIdsByGame[activeGame.gameId].orEmpty()
    val filteredItems = remember(checklist, raState.checklistFilter, pinnedIds) {
        checklist?.let {
            CompanionDeskResolver.filterAchievements(
                items = it.achievements,
                filter = raState.checklistFilter,
                pinnedIds = pinnedIds
            )
        }.orEmpty()
    }

    if (isDpadActiveHere) {
        KeepListItemVisible(state = listState, focusedIndex = raState.checklistFocusedIndex)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, top = 38.dp, bottom = 12.dp)
            .testTag("companion_ra_live_checklist"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(theme.glassSurfaceStrong.copy(alpha = 0.80f))
                .border(
                    width = if (isDpadActiveHere) 1.6.dp else 1.dp,
                    color = if (isDpadActiveHere) LauncherColors.FocusCyan else accent.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(12.dp)
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = LauncherColors.AccentAmber,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeGame.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${activeGame.consoleName} • ${activeGame.hardcoreUnlockedCount}/${activeGame.totalCount} HC",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                    color = LauncherColors.AccentAmber,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(ConsolePlateShapes.Chip)
                    .background(accent.copy(alpha = 0.18f))
                    .border(1.dp, accent.copy(alpha = 0.65f), ConsolePlateShapes.Chip)
                    .consoleClickable(onClick = onRefresh)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("companion_ra_refresh_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh checklist",
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(CompanionTrophyFilter.TROPHY_ROOM_FILTERS, key = { it.name }) { filter ->
                val selected = filter == raState.checklistFilter
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(ConsolePlateShapes.Chip)
                        .background(if (selected) accent else theme.glassSurface)
                        .border(1.dp, if (selected) accent else theme.glassBorder, ConsolePlateShapes.Chip)
                        .consoleClickable { onSelectFilter(filter) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("companion_ra_filter_${filter.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) Color(0xFF0A0D12) else LauncherColors.TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        if ((raState.isChecklistLoading || raState.isPreviewChecklistLoading) && checklist == null) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                ConsolePulsingLoader(accentColor = accent)
            }
        } else if (filteredItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    text = raState.checklistError ?: "No achievements match this filter.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LauncherColors.TextMuted
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                itemsIndexed(filteredItems, key = { _, item -> item.id }) { idx, ach ->
                    val isFocused = isDpadActiveHere && idx == raState.checklistFocusedIndex
                    val isPinned = ach.id in pinnedIds
                    val rowColor = when {
                        ach.isHardcore -> LauncherColors.AccentAmber
                        ach.isSoftcoreOnly -> LauncherColors.FocusCyan
                        else -> LauncherColors.TextMuted
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isFocused) accent.copy(alpha = 0.22f)
                                else theme.glassSurface.copy(alpha = 0.72f)
                            )
                            .border(
                                width = if (isFocused) 1.5.dp else 1.dp,
                                color = if (isFocused) LauncherColors.FocusCyan else theme.glassBorder,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .consoleClickable { onTogglePin(activeGame.gameId, ach.id) }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("companion_ra_ach_${ach.id}"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Rounded.EmojiEvents,
                            contentDescription = if (isPinned) "Pinned" else "Achievement",
                            tint = if (isPinned) LauncherColors.FocusCyan else rowColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ach.title,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = LauncherColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (ach.description.isNotBlank()) {
                                Text(
                                    text = ach.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LauncherColors.TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = "${ach.points}p",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = rowColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompanionDownloadsExpansion(
    downloadsState: DownloadsUiState,
    preview: FocusedItemPreview?,
    accent: Color,
    onToggleItem: (String) -> Unit,
    onCancelItem: (String) -> Unit
) {
    val theme = LocalConsoleTheme.current
    var cancelGuard by remember { mutableStateOf(DownloadsCancelGuardState()) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(cancelGuard.armedGameId, cancelGuard.armedAtEpochMs) {
        if (cancelGuard.armedGameId == null) return@LaunchedEffect
        while (cancelGuard.isArmedFor(cancelGuard.armedGameId.orEmpty(), System.currentTimeMillis())) {
            nowMs = System.currentTimeMillis()
            delay(250L)
        }
        cancelGuard = DownloadsCancelGuardState()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 20.dp, end = 20.dp, top = 40.dp, bottom = 16.dp)
            .testTag("companion_downloads_inspector"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (downloadsState.selectedCategory) {
            DownloadsCategory.QUEUE -> {
                val item = downloadsState.queueItems.getOrNull(downloadsState.focusedIndex)
                    ?: downloadsState.queueItems.firstOrNull()
                if (item == null) {
                    CompanionEmptyInspectorCard(
                        icon = Icons.Rounded.CloudDownload,
                        title = "ROM Queue Clear",
                        subtitle = "${downloadsState.completedCount} completed • ${downloadsState.cloudGamesCount} cloud ROMs indexed",
                        accent = accent
                    )
                } else {
                    val pct = (item.progressFraction * 100f).toInt().coerceIn(0, 100)
                    val isArmed = cancelGuard.isArmedFor(item.gameId, nowMs)
                    val armedLeft = cancelGuard.remainingSecondsFor(item.gameId, nowMs)
                    val statusColor = when (item.status) {
                        DownloadQueueStatus.FAILED -> LauncherColors.StatusRed
                        DownloadQueueStatus.PAUSED -> LauncherColors.AccentAmber
                        DownloadQueueStatus.COMPLETED -> LauncherColors.StatusGreen
                        else -> accent
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(theme.glassSurfaceStrong.copy(alpha = 0.80f))
                            .border(1.dp, statusColor.copy(alpha = 0.48f), RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = LauncherColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.status.name} • $pct% • ${formatBytesCompact(item.bytesDownloaded)} / ${formatBytesCompact(item.totalBytes)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = CollectorHudMonoFontFamily),
                            color = statusColor
                        )
                        LinearProgressIndicator(
                            progress = { item.progressFraction.coerceIn(0f, 1f) },
                            color = statusColor,
                            trackColor = LauncherColors.Surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                        if (item.status != DownloadQueueStatus.COMPLETED) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val toggleLabel = when (item.status) {
                                    DownloadQueueStatus.DOWNLOADING -> "Pause"
                                    DownloadQueueStatus.PAUSED -> "Resume"
                                    DownloadQueueStatus.FAILED -> "Retry"
                                    else -> "Pause"
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(ConsolePlateShapes.Control)
                                        .background(accent.copy(alpha = 0.20f))
                                        .border(1.dp, accent.copy(alpha = 0.72f), ConsolePlateShapes.Control)
                                        .consoleClickable { onToggleItem(item.gameId) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("companion_dl_toggle_button"),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (item.status == DownloadQueueStatus.DOWNLOADING) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = toggleLabel,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = toggleLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = LauncherColors.TextPrimary
                                    )
                                }

                                val cancelColor = if (isArmed) LauncherColors.StatusRed else LauncherColors.AccentAmber
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(ConsolePlateShapes.Control)
                                        .background(cancelColor.copy(alpha = if (isArmed) 0.26f else 0.14f))
                                        .border(1.2.dp, cancelColor.copy(alpha = 0.85f), ConsolePlateShapes.Control)
                                        .consoleClickable {
                                            val tapTime = System.currentTimeMillis()
                                            val (nextState, confirmed) = cancelGuard.onCancelTapped(item.gameId, tapTime)
                                            cancelGuard = nextState
                                            nowMs = tapTime
                                            if (confirmed) {
                                                onCancelItem(item.gameId)
                                            }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("companion_dl_cancel_button"),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Cancel,
                                        contentDescription = "Cancel download",
                                        tint = cancelColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isArmed) "Tap Again (${armedLeft}s)" else "Cancel",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = cancelColor,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
            DownloadsCategory.UPDATES -> {
                val subtitle = when (val st = downloadsState.updateState) {
                    is UpdateFlowState.UpdateAvailable -> "v${st.info.versionName} ready to install"
                    is UpdateFlowState.Downloading -> "Downloading update (${(st.progressFraction * 100).toInt()}%)"
                    is UpdateFlowState.UpToDate -> "Running latest build v${downloadsState.currentVersionName}"
                    is UpdateFlowState.Error -> st.message
                    else -> "Current version v${downloadsState.currentVersionName}"
                }
                CompanionEmptyInspectorCard(
                    icon = Icons.Rounded.Verified,
                    title = "App Updates",
                    subtitle = subtitle,
                    accent = accent
                )
            }
            DownloadsCategory.ARTWORK -> {
                val q = downloadsState.artworkQueueState
                val subtitle = if (q.isRunning) {
                    "Scraping ${q.completed}/${q.total} • ${q.currentTitle}"
                } else {
                    "${downloadsState.localGamesCount} local games ready for artwork scraping"
                }
                CompanionEmptyInspectorCard(
                    icon = Icons.Rounded.Star,
                    title = "Artwork Scrape Queue",
                    subtitle = subtitle,
                    accent = accent
                )
            }
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun CompanionSettingsExpansion(
    settingsState: SettingsUiState,
    preview: FocusedItemPreview?,
    accent: Color
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 20.dp, end = 20.dp, top = 40.dp, bottom = 16.dp)
            .testTag("companion_settings_inspector"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when {
            settingsState.showShizukuGuide -> {
                val shizuku = settingsState.shizukuStatus
                val statusLabel = when {
                    shizuku.isReady -> "CONNECTED & AUTHORIZED"
                    shizuku.isServiceRunning -> "RUNNING • PERMISSION NEEDED"
                    shizuku.isInstalled -> "INSTALLED • SERVICE STOPPED"
                    else -> "NOT INSTALLED"
                }
                val statusColor = if (shizuku.isReady) LauncherColors.StatusGreen else LauncherColors.AccentAmber
                CompanionRichDetailCard(
                    title = settingsState.shizukuGuideChapter.label,
                    badge = statusLabel,
                    badgeColor = statusColor,
                    body = settingsState.shizukuGuideChapter.subtitle +
                        "\n\nShizuku empowers clean emulator switching, live running-process checks, and 2-tap Close Emulator controls inside the Clock & Timer Companion tab.",
                    footer = "Active Chapter • ${settingsState.shizukuExcludedEmulators.count { it.isExcluded }} excluded emulators",
                    accent = accent
                )
            }
            settingsState.showEmulatorDialog -> {
                val focusedConsole = settingsState.consoleEmulatorRows.getOrNull(settingsState.emulatorDialogFocusedIndex)
                val core = focusedConsole?.availableOptions?.getOrNull(settingsState.emulatorCoreFocusedIndex)
                val coreBadge = when {
                    core?.isRetroArchCore == true -> "RETROARCH CORE"
                    core != null -> "STANDALONE"
                    else -> focusedConsole?.selectedEmulatorName ?: "AUTO"
                }
                CompanionRichDetailCard(
                    title = focusedConsole?.consoleName ?: "Emulator Profiles",
                    badge = coreBadge,
                    badgeColor = if (core?.supportsRetroAchievements == true) LauncherColors.AccentAmber else accent,
                    body = core?.let {
                        buildString {
                            append(it.displayName)
                            if (it.supportsRetroAchievements) append(" • RetroAchievements Supported")
                            append("\nPackage: ${it.packageName}")
                            append(if (it.isInstalled) "\nStatus: Installed & ready" else "\nStatus: Not installed")
                        }
                    } ?: "Pick a console on Top to configure standalone emulators or RetroArch cores.",
                    footer = "Optimization Mode: ${settingsState.preferences.emulatorOptimizationMode.label}",
                    accent = accent
                )
            }
            else -> {
                CompanionRichDetailCard(
                    title = preview?.title ?: settingsState.focusedRow.title,
                    badge = preview?.settingsValue?.takeIf { it.isNotBlank() }
                        ?: settingsState.selectedCategory.label,
                    badgeColor = accent,
                    body = preview?.description?.takeIf { it.isNotBlank() }
                        ?: "Adjust settings on the Top Screen. Changes apply live across both screens.",
                    footer = preview?.settingsControlHint?.takeIf { it.isNotBlank() }
                        ?: "Display Mode: ${settingsState.displayState.activeMode.friendlyLabel} • v${settingsState.versionName}",
                    accent = accent
                )
            }
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun CompanionAppsExpansion(
    appsState: AppsUiState,
    preview: FocusedItemPreview?,
    accent: Color
) {
    val focusedApp = appsState.filteredApps.getOrNull(appsState.focusedIndex)
    if (focusedApp != null) {
        val catLabel = appsState.resolvedCategoriesByPackage[focusedApp.shortcut.packageName]?.label ?: "App"
        CompanionFocusedAppShowcase(
            app = focusedApp,
            categoryLabel = catLabel,
            accent = accent
        )
    } else {
        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            CompanionEmptyInspectorCard(
                icon = Icons.Rounded.Apps,
                title = preview?.title ?: "Android Apps",
                subtitle = preview?.subtitle ?: "${appsState.allApps.size} installed apps",
                accent = accent
            )
        }
    }
}

@Composable
private fun CompanionFocusedAppShowcase(
    app: InstalledAppInfo,
    categoryLabel: String,
    accent: Color
) {
    val theme = LocalConsoleTheme.current
    val iconBitmap = app.icon
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 18.dp)
            .testTag("companion_app_showcase"),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(116.dp)
                .shadow(12.dp, RoundedCornerShape(24.dp), clip = false)
                .clip(RoundedCornerShape(24.dp))
                .background(theme.glassSurfaceStrong)
                .border(1.2.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = app.shortcut.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = app.shortcut.label,
                    tint = accent,
                    modifier = Modifier.size(48.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = app.shortcut.label,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = LauncherColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CompanionMiniBadge(text = categoryLabel.uppercase(), color = accent)
                val screenBadge = app.shortcut.preferredScreen.shortBadge ?: "DEFAULT"
                CompanionMiniBadge(text = "SCREEN: $screenBadge", color = LauncherColors.FocusCyan)
                if (app.shortcut.playTimeMinutes > 0) {
                    val hrs = app.shortcut.playTimeMinutes / 60
                    val mins = app.shortcut.playTimeMinutes % 60
                    val pt = if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
                    CompanionMiniBadge(text = pt, color = LauncherColors.AccentAmber)
                }
            }
            Text(
                text = app.shortcut.packageName,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                color = LauncherColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompanionRichDetailCard(
    title: String,
    badge: String,
    badgeColor: Color,
    body: String,
    footer: String,
    accent: Color
) {
    val theme = LocalConsoleTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(theme.glassSurfaceStrong.copy(alpha = 0.80f))
            .border(1.dp, accent.copy(alpha = 0.40f), RoundedCornerShape(16.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = LauncherColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            CompanionMiniBadge(text = badge, color = badgeColor)
        }
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
            color = LauncherColors.TextSecondary,
            maxLines = 6,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = footer,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
            color = LauncherColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompanionEmptyInspectorCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: Color
) {
    val theme = LocalConsoleTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(theme.glassSurfaceStrong.copy(alpha = 0.78f))
            .border(1.dp, accent.copy(alpha = 0.36f), RoundedCornerShape(16.dp))
            .padding(18.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(32.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = LauncherColors.TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = LauncherColors.TextSecondary
            )
        }
    }
}

@Composable
internal fun CompanionMiniBadge(
    text: String,
    color: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            ),
            color = color,
            maxLines = 1
        )
    }
}

private fun formatBytesCompact(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) "%.2f GB".format(mb / 1024.0) else "%.1f MB".format(mb)
}
