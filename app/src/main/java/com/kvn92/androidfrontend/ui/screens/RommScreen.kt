package com.kvn92.androidfrontend.ui.screens

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.imageLoader
import coil.request.Disposable
import coil.request.ImageRequest
import coil.size.Precision
import com.kvn92.androidfrontend.data.model.DownloadQueueItem
import com.kvn92.androidfrontend.data.model.GamesGridLayoutMath
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LibraryDeckItem
import com.kvn92.androidfrontend.data.model.RommAuthMode
import com.kvn92.androidfrontend.ui.components.AlphabetFastScrollBar
import com.kvn92.androidfrontend.ui.components.ConsoleCoverFlowDeck
import com.kvn92.androidfrontend.ui.components.ConsolePlateShapes
import com.kvn92.androidfrontend.ui.components.ConsolePulsingLoader
import com.kvn92.androidfrontend.ui.components.ConsoleSegmentedBar
import com.kvn92.androidfrontend.ui.components.GAME_LOW_RES_HEIGHT
import com.kvn92.androidfrontend.ui.components.GAME_LOW_RES_WIDTH
import com.kvn92.androidfrontend.ui.components.GAME_THUMB_TARGET_HEIGHT
import com.kvn92.androidfrontend.ui.components.GAME_THUMB_TARGET_WIDTH
import com.kvn92.androidfrontend.ui.components.GameBoxArtCard
import com.kvn92.androidfrontend.ui.components.StylizedPageTitle
import com.kvn92.androidfrontend.ui.components.consoleClickable
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import com.kvn92.androidfrontend.viewmodel.RommInstallFilter
import com.kvn92.androidfrontend.viewmodel.RommLoginSlot
import com.kvn92.androidfrontend.viewmodel.RommUiState
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun RommScreen(
    uiState: RommUiState,
    onSyncClick: () -> Unit,
    onGameClick: (Int) -> Unit,
    onDeckItemClick: (Int) -> Unit = {},
    onVisualDeckIndexChange: (Int?) -> Unit = {},
    onBackToConsoles: () -> Unit = {},
    onCycleSort: () -> Unit = {},
    onCycleFilter: () -> Unit = {},
    onSelectSystemFilter: (String?) -> Unit = {},
    onToggleBatchMode: () -> Unit = {},
    onToggleSelectAll: () -> Unit = {},
    onDownloadSelectedBatch: () -> Unit = {},
    onSelectAlphabetBucket: (Char) -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenDownloads: () -> Unit,
    onConnectRomm: (String, String, String, String, RommAuthMode) -> Unit = { _, _, _, _, _ -> },
    onLoginFocusSlotChange: (RommLoginSlot) -> Unit = {},
    onAuthModeChange: (RommAuthMode) -> Unit = {},
    onPrioritizeVisibleCovers: (Collection<String>) -> Unit = {},
    onCheckHighResCached: (String?) -> Boolean = { false },
    modifier: Modifier = Modifier,
    showFloatingPrompts: Boolean = true
) {
    if (!uiState.isConfigured) {
        RommAuthSplitPage(
            initialUrl = uiState.serverUrl,
            initialUsername = uiState.username,
            initialPassword = uiState.password,
            initialToken = uiState.apiToken,
            initialAuthMode = uiState.rommLoginAuthMode,
            testTagPrefix = "romm",
            formTitle = "Connect to RomM Server",
            saveButtonLabel = "Connect Server",
            isBusy = uiState.isSyncing,
            statusError = uiState.statusMessage.takeIf { it.isNotBlank() && !uiState.isSyncing },
            externalFocusedSlot = uiState.rommLoginSlot,
            externalAuthMode = uiState.rommLoginAuthMode,
            externalActivationPulse = uiState.rommLoginActivationPulse,
            externalActivatedSlot = uiState.rommLoginActivatedSlot,
            onFocusSlotChanged = onLoginFocusSlotChange,
            onAuthModeChanged = onAuthModeChange,
            onSave = onConnectRomm,
            modifier = modifier
        )
        return
    }

    var visualDeckIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(uiState.deckFocusedIndex, uiState.isInDetailView, uiState.deckItems.size) {
        visualDeckIndex = null
        onVisualDeckIndexChange(null)
    }

    val selectedConsole = uiState.selectedConsole
    val landingActiveIndex = visualDeckIndex ?: uiState.deckFocusedIndex
    val activeStyle = ConsolePlatformPalette.forHub(LauncherHub.ROMM)
    val reduceMotion = LocalReduceMotion.current
    val showRightBar = uiState.isInDetailView && uiState.alphabetBar.visible

    CompositionLocalProvider(LocalPlatformStyle provides activeStyle) {
        AnimatedContent(
            targetState = uiState.isInDetailView,
            transitionSpec = {
                if (reduceMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else if (!initialState && targetState) {
                    (fadeIn(tween(190)) + scaleIn(tween(200, easing = FastOutSlowInEasing), initialScale = 0.94f))
                        .togetherWith(fadeOut(tween(130)) + scaleOut(tween(160), targetScale = 1.05f))
                } else {
                    (fadeIn(tween(170)) + scaleIn(tween(180, easing = FastOutSlowInEasing), initialScale = 1.05f))
                        .togetherWith(fadeOut(tween(120)) + scaleOut(tween(150), targetScale = 0.94f))
                }
            },
            modifier = modifier
                .fillMaxSize()
                .padding(
                    start = if (uiState.isInDetailView) 10.dp else 0.dp,
                    end = when {
                        !uiState.isInDetailView -> 0.dp
                        showRightBar -> 4.dp
                        else -> 10.dp
                    },
                    top = if (uiState.isInDetailView) 6.dp else 8.dp,
                    bottom = if (uiState.isInDetailView) 6.dp else 8.dp
                ),
            label = "rommFolderDepthZoom"
        ) { inDetail ->
            if (!inDetail) {
                RommLandingContent(
                    uiState = uiState,
                    activeAccent = activeStyle.primaryAccent,
                    reduceMotion = reduceMotion,
                    visualDeckIndex = visualDeckIndex,
                    onVisualDeckIndexChange = { idx ->
                        visualDeckIndex = idx
                        onVisualDeckIndexChange(idx)
                    },
                    onDeckItemClick = onDeckItemClick,
                    onSyncClick = onSyncClick,
                    onOpenDownloads = onOpenDownloads
                )
            } else {
                RommDetailContent(
                    uiState = uiState,
                    activeAccent = activeStyle.primaryAccent,
                    activeSecondaryAccent = activeStyle.secondaryAccent,
                    reduceMotion = reduceMotion,
                    onBackToConsoles = onBackToConsoles,
                    onCycleSort = onCycleSort,
                    onCycleFilter = onCycleFilter,
                    onToggleBatchMode = onToggleBatchMode,
                    onToggleSelectAll = onToggleSelectAll,
                    onDownloadSelectedBatch = onDownloadSelectedBatch,
                    onSyncClick = onSyncClick,
                    onOpenDownloads = onOpenDownloads,
                    onGameClick = onGameClick,
                    onSelectAlphabetBucket = onSelectAlphabetBucket,
                    onPrioritizeVisibleCovers = onPrioritizeVisibleCovers,
                    onCheckHighResCached = onCheckHighResCached
                )
            }
        }
    }
}

@Composable
private fun RommLandingContent(
    uiState: RommUiState,
    activeAccent: Color,
    reduceMotion: Boolean,
    visualDeckIndex: Int?,
    onVisualDeckIndexChange: (Int?) -> Unit,
    onDeckItemClick: (Int) -> Unit,
    onSyncClick: () -> Unit,
    onOpenDownloads: () -> Unit
) {
    val context = LocalContext.current
    val theme = LocalConsoleTheme.current
    val totalDecks = uiState.deckItems.size
    val displayIndex = (visualDeckIndex ?: uiState.deckFocusedIndex)
        .coerceIn(0, (totalDecks - 1).coerceAtLeast(0))
    val activeDeckId = uiState.deckItems.getOrNull(displayIndex)?.id

    // Pre-warm Page 1's 20 ultra-lightweight low-res covers after hovering 120ms on a console folder.
    LaunchedEffect(activeDeckId, uiState.previewCoverUrlsByDeckId) {
        val urls = activeDeckId?.let { uiState.previewCoverUrlsByDeckId[it] }.orEmpty()
        if (urls.isEmpty()) return@LaunchedEffect
        delay(120L)
        val loader = context.imageLoader
        val disposables = mutableListOf<Disposable>()
        try {
            urls.forEach { url ->
                disposables += loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(url)
                        .size(GAME_LOW_RES_WIDTH, GAME_LOW_RES_HEIGHT)
                        .precision(Precision.INEXACT)
                        .allowRgb565(true)
                        .crossfade(false)
                        .build()
                )
            }
            kotlinx.coroutines.awaitCancellation()
        } finally {
            disposables.forEach { it.dispose() }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(modifier = Modifier.padding(horizontal = 18.dp)) {
            StylizedPageTitle(
                title = "RomM",
                accentColor = activeAccent,
                trailing = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(ConsolePlateShapes.Chip)
                                .background(activeAccent.copy(alpha = 0.20f))
                                .border(1.dp, activeAccent.copy(alpha = 0.70f), ConsolePlateShapes.Chip)
                                .consoleClickable(onClick = onSyncClick)
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (uiState.isSyncing) {
                                ConsolePulsingLoader(accentColor = activeAccent, compact = true)
                            } else {
                                Icon(Icons.Rounded.CloudSync, null, tint = activeAccent, modifier = Modifier.size(13.dp))
                            }
                            Text(
                                text = if (uiState.isSyncing) "Syncing..." else "Sync",
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.TextPrimary
                            )
                        }
                        val dlLabel = if (uiState.activeQueueCount > 0) {
                            "Queue (${uiState.activeQueueCount})"
                        } else {
                            "Queue"
                        }
                        Row(
                            modifier = Modifier
                                .clip(ConsolePlateShapes.Chip)
                                .background(
                                    if (uiState.activeQueueCount > 0) LauncherColors.FocusCyan.copy(alpha = 0.18f)
                                    else theme.surfaceVariant
                                )
                                .border(
                                    1.dp,
                                    if (uiState.activeQueueCount > 0) LauncherColors.FocusCyan.copy(alpha = 0.65f)
                                    else theme.glassBorder,
                                    ConsolePlateShapes.Chip
                                )
                                .consoleClickable(onClick = onOpenDownloads)
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Download,
                                null,
                                tint = if (uiState.activeQueueCount > 0) LauncherColors.FocusCyan else LauncherColors.TextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = dlLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.activeQueueCount > 0) LauncherColors.TextPrimary else LauncherColors.TextSecondary
                            )
                        }
                        if (totalDecks > 1) {
                            Text(
                                text = String.format(Locale.US, "%02d / %02d", displayIndex + 1, totalDecks),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = LauncherColors.TextSecondary
                            )
                        }
                    }
                }
            )
        }

        uiState.activeDownloadItem?.let { activeItem ->
            Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                ActiveRommDownloadBar(
                    activeItem = activeItem,
                    activeQueueCount = uiState.activeQueueCount,
                    accent = activeAccent,
                    onClick = onOpenDownloads
                )
            }
        }

        if (uiState.deckItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 24.dp)
                ) {
                    if (uiState.isSyncing) {
                        ConsolePulsingLoader(accentColor = activeAccent, compact = false)
                    }
                    Text(
                        text = when {
                            uiState.isSyncing -> uiState.statusMessage.ifBlank { "Syncing your RomM server..." }
                            uiState.statusMessage.isNotBlank() -> uiState.statusMessage
                            else -> "No cloud ROMs synced yet. Press Sync (or Y) to pull your RomM server."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = LauncherColors.TextMuted
                    )
                    if (!uiState.isSyncing) {
                        Row(
                            modifier = Modifier
                                .clip(ConsolePlateShapes.Control)
                                .background(activeAccent.copy(alpha = 0.22f))
                                .border(1.dp, activeAccent.copy(alpha = 0.80f), ConsolePlateShapes.Control)
                                .consoleClickable(onClick = onSyncClick)
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CloudSync, null, tint = activeAccent, modifier = Modifier.size(15.dp))
                            Text(
                                text = "Sync Server",
                                style = MaterialTheme.typography.labelMedium,
                                color = LauncherColors.TextPrimary
                            )
                        }
                    }
                }
            }
        } else {
            ConsoleCoverFlowDeck(
                items = uiState.deckItems,
                focusedIndex = uiState.deckFocusedIndex,
                reduceMotion = reduceMotion,
                onDeckItemClick = onDeckItemClick,
                onVisualCenterIndexChange = onVisualDeckIndexChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

@Composable
private fun RommDetailContent(
    uiState: RommUiState,
    activeAccent: Color,
    activeSecondaryAccent: Color,
    reduceMotion: Boolean,
    onBackToConsoles: () -> Unit,
    onCycleSort: () -> Unit,
    onCycleFilter: () -> Unit,
    onToggleBatchMode: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onDownloadSelectedBatch: () -> Unit,
    onSyncClick: () -> Unit,
    onOpenDownloads: () -> Unit,
    onGameClick: (Int) -> Unit,
    onSelectAlphabetBucket: (Char) -> Unit,
    onPrioritizeVisibleCovers: (Collection<String>) -> Unit = {},
    onCheckHighResCached: (String?) -> Boolean = { false }
) {
    val context = LocalContext.current
    val theme = LocalConsoleTheme.current
    val selectedConsole = uiState.selectedConsole
    val totalGames = uiState.cloudGames.size
    val columns = GamesGridLayoutMath.COLUMNS
    val rows = GamesGridLayoutMath.VISIBLE_ROWS
    val totalPages = GamesGridLayoutMath.pageCount(totalGames)
    val focusedPage = GamesGridLayoutMath.pageForIndex(uiState.focusedIndex).coerceIn(0, totalPages - 1)

    val detailKey = selectedConsole?.id ?: "romm_all"
    var displayPage by remember(detailKey, uiState.installFilter, uiState.sortOption, totalPages) {
        mutableIntStateOf(focusedPage)
    }
    var lastPageChangeMs by remember { mutableLongStateOf(0L) }
    var skipPageAnimation by remember { mutableStateOf(false) }

    LaunchedEffect(focusedPage) {
        if (focusedPage != displayPage) {
            val now = SystemClock.uptimeMillis()
            skipPageAnimation = reduceMotion || uiState.alphabetBar.isFocused || (lastPageChangeMs > 0L && now - lastPageChangeMs < 220L)
            lastPageChangeMs = now
            displayPage = focusedPage
        }
    }

    LaunchedEffect(detailKey, displayPage, totalGames) {
        val start = GamesGridLayoutMath.pageStartIndex(displayPage)
        val end = (start + GamesGridLayoutMath.ITEMS_PER_PAGE).coerceAtMost(totalGames)
        val visibleUrls = buildList {
            for (i in start until end) {
                val game = uiState.cloudGames[i]
                game.boxArtUrl?.takeIf { it.isNotBlank() }?.let(::add)
                game.heroArtUrl?.takeIf { it.isNotBlank() }?.let(::add)
            }
        }
        onPrioritizeVisibleCovers(visibleUrls)
    }

    // Quietly prefetch next page's 20 ultra-low-res thumbnails when idle.
    LaunchedEffect(displayPage, detailKey, totalGames) {
        val nextPageStart = GamesGridLayoutMath.pageStartIndex(displayPage + 1)
        if (nextPageStart >= totalGames) return@LaunchedEffect
        delay(300L)
        val loader = context.imageLoader
        val end = (nextPageStart + GamesGridLayoutMath.ITEMS_PER_PAGE).coerceAtMost(totalGames)
        val disposables = mutableListOf<Disposable>()
        try {
            for (i in nextPageStart until end) {
                val url = uiState.cloudGames[i].boxArtUrl?.takeIf { it.isNotBlank() } ?: continue
                disposables += loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(url)
                        .size(GAME_LOW_RES_WIDTH, GAME_LOW_RES_HEIGHT)
                        .precision(Precision.INEXACT)
                        .allowRgb565(true)
                        .crossfade(false)
                        .build()
                )
            }
            kotlinx.coroutines.awaitCancellation()
        } finally {
            disposables.forEach { it.dispose() }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        uiState.activeDownloadItem?.let { activeItem ->
            ActiveRommDownloadBar(
                activeItem = activeItem,
                activeQueueCount = uiState.activeQueueCount,
                accent = activeAccent,
                onClick = onOpenDownloads
            )
        }

        if (uiState.isBatchMode) {
            val allVisibleSelected = uiState.cloudGames.isNotEmpty() &&
                uiState.cloudGames.all { it.id in uiState.selectedGameIds }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(activeAccent.copy(alpha = 0.14f))
                    .border(1.dp, activeAccent.copy(alpha = 0.50f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${uiState.selectedGameIds.size} selected",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = CollectorHudMonoFontFamily),
                    color = LauncherColors.TextPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (allVisibleSelected) "Clear Visible" else "Select All",
                        style = MaterialTheme.typography.labelSmall,
                        color = activeAccent,
                        modifier = Modifier
                            .clip(ConsolePlateShapes.Chip)
                            .consoleClickable(onClick = onToggleSelectAll)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                    Row(
                        modifier = Modifier
                            .clip(ConsolePlateShapes.Chip)
                            .background(
                                if (uiState.selectedGameIds.isNotEmpty()) activeAccent.copy(alpha = 0.28f)
                                else theme.surfaceVariant
                            )
                            .border(
                                1.dp,
                                if (uiState.selectedGameIds.isNotEmpty()) activeAccent else theme.glassBorder,
                                ConsolePlateShapes.Chip
                            )
                            .consoleClickable(
                                enabled = uiState.selectedGameIds.isNotEmpty(),
                                onClick = onDownloadSelectedBatch
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CloudDownload, null, tint = LauncherColors.TextPrimary, modifier = Modifier.size(13.dp))
                        Text(
                            text = "Download (${uiState.selectedGameIds.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.TextPrimary
                        )
                    }
                }
            }
        }

        if (totalGames == 0) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (uiState.isLoadingConsole || uiState.isSyncing) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ConsolePulsingLoader(accentColor = activeAccent, compact = false)
                        Text(
                            text = "Loading ${selectedConsole?.name ?: "RomM games"}...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LauncherColors.TextSecondary
                        )
                    }
                } else {
                    Text(
                        text = when (uiState.installFilter) {
                            RommInstallFilter.ON_DEVICE -> "No cloud ROMs from this view are downloaded yet."
                            RommInstallFilter.NOT_DOWNLOADED -> "Every ROM in this view is already on your device!"
                            RommInstallFilter.ALL -> "No matching cloud ROMs in this view."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = LauncherColors.TextMuted
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pointerInput(totalPages, displayPage) {
                            var dragAccum = 0f
                            detectVerticalDragGestures(
                                onDragStart = { dragAccum = 0f },
                                onVerticalDrag = { _, dragAmount -> dragAccum += dragAmount },
                                onDragEnd = {
                                    if (dragAccum < -42f && displayPage < totalPages - 1) {
                                        skipPageAnimation = reduceMotion
                                        lastPageChangeMs = SystemClock.uptimeMillis()
                                        displayPage += 1
                                    } else if (dragAccum > 42f && displayPage > 0) {
                                        skipPageAnimation = reduceMotion
                                        lastPageChangeMs = SystemClock.uptimeMillis()
                                        displayPage -= 1
                                    }
                                }
                            )
                        }
                ) {
                    val spacingDp = 6f
                    val innerPaddingDp = 4f
                    val metrics = GamesGridLayoutMath.computeMetrics(
                        viewportHeightDp = maxHeight.value,
                        spacingDp = spacingDp,
                        innerPaddingDp = innerPaddingDp
                    )

                    AnimatedContent(
                        targetState = displayPage,
                        transitionSpec = {
                            if (reduceMotion || skipPageAnimation || uiState.alphabetBar.isFocused) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                val movingDown = targetState > initialState
                                (fadeIn(tween(150)) + slideInVertically(tween(180)) { h ->
                                    if (movingDown) h / 5 else -h / 5
                                }).togetherWith(
                                    fadeOut(tween(110)) + slideOutVertically(tween(140)) { h ->
                                        if (movingDown) -h / 6 else h / 6
                                    }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                        label = "rommPagedGridTransition"
                    ) { page ->
                        val startIndex = GamesGridLayoutMath.pageStartIndex(page)
                        val visibleEnd = (startIndex + GamesGridLayoutMath.ITEMS_PER_PAGE).coerceAtMost(totalGames)
                        val visibleNeedLowResCount = remember(detailKey, page, totalGames) {
                            var count = 0
                            for (i in startIndex until visibleEnd) {
                                val g = uiState.cloudGames[i]
                                if (!g.boxArtUrl.isNullOrBlank() &&
                                    !g.heroArtUrl.isNullOrBlank() &&
                                    !onCheckHighResCached(g.heroArtUrl)
                                ) {
                                    count++
                                }
                            }
                            count
                        }
                        val lowResDoneIds = remember(detailKey, page) { mutableStateMapOf<String, Boolean>() }
                        var allowHighResUpgrade by remember(detailKey, page) {
                            mutableStateOf(visibleNeedLowResCount == 0)
                        }
                        LaunchedEffect(detailKey, page, visibleNeedLowResCount) {
                            if (visibleNeedLowResCount == 0) {
                                allowHighResUpgrade = true
                            } else {
                                delay(240L)
                                allowHighResUpgrade = true
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = innerPaddingDp.dp, horizontal = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(spacingDp.dp)
                        ) {
                            for (row in 0 until rows) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(metrics.tileHeightDp.dp),
                                    horizontalArrangement = Arrangement.spacedBy(spacingDp.dp)
                                ) {
                                    for (col in 0 until columns) {
                                        val globalIndex = startIndex + row * columns + col
                                        if (globalIndex < totalGames) {
                                            val game = uiState.cloudGames[globalIndex]
                                            val preCached = remember(game.heroArtUrl, page) {
                                                onCheckHighResCached(game.heroArtUrl)
                                            }
                                            GameBoxArtCard(
                                                game = game,
                                                focused = !uiState.alphabetBar.isFocused && globalIndex == uiState.focusedIndex,
                                                onClick = { onGameClick(globalIndex) },
                                                isBatchSelected = game.id in uiState.selectedGameIds,
                                                showBatchCheckbox = uiState.isBatchMode,
                                                artHeight = metrics.artHeightDp.dp,
                                                footerHeight = metrics.footerHeightDp.dp,
                                                tileHeight = metrics.tileHeightDp.dp,
                                                consoleBadgeText = if (selectedConsole == null) {
                                                    ConsolePlatformPalette.forConsoleId(game.consoleId).monogram
                                                } else {
                                                    null
                                                },
                                                downloadQueueItem = uiState.queueStatusesByGameId[game.id],
                                                isInstalledLocally = game.id in uiState.locallyInstalledGameIds,
                                                highResArtUrl = game.heroArtUrl,
                                                allowHighResUpgrade = allowHighResUpgrade,
                                                isHighResPreCached = preCached,
                                                onLowResLoaded = {
                                                    lowResDoneIds[game.id] = true
                                                    if (lowResDoneIds.size >= visibleNeedLowResCount) {
                                                        allowHighResUpgrade = true
                                                    }
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (uiState.alphabetBar.visible) {
                    AlphabetFastScrollBar(
                        state = uiState.alphabetBar,
                        accentColor = activeAccent,
                        onSelectBucket = onSelectAlphabetBucket,
                        modifier = Modifier.fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveRommDownloadBar(
    activeItem: DownloadQueueItem,
    activeQueueCount: Int,
    accent: Color,
    onClick: () -> Unit
) {
    val waitingCount = (activeQueueCount - 1).coerceAtLeast(0)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = buildString {
                append("DL: ${activeItem.title}")
                if (waitingCount > 0) append(" (+$waitingCount)")
            },
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = LauncherColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.45f)
        )
        ConsoleSegmentedBar(
            progress = activeItem.progressFraction.coerceIn(0f, 1f),
            accentColor = accent,
            segments = 16,
            height = 6.dp,
            modifier = Modifier.weight(0.45f)
        )
        Text(
            text = "${(activeItem.progressFraction * 100).toInt()}%",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
            color = accent
        )
    }
}
