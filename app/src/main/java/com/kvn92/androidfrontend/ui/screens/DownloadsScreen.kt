package com.kvn92.androidfrontend.ui.screens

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.data.model.DownloadQueueItem
import com.kvn92.androidfrontend.data.model.DownloadQueueStatus
import com.kvn92.androidfrontend.data.model.GameStorageSource
import com.kvn92.androidfrontend.data.remote.impl.RommDownloadState
import com.kvn92.androidfrontend.data.remote.impl.UpdateFlowState
import com.kvn92.androidfrontend.ui.components.ConsoleHardwareEmblem
import com.kvn92.androidfrontend.ui.components.ConsolePlateShapes
import com.kvn92.androidfrontend.ui.components.ConsoleLazyColumnScrollbar
import com.kvn92.androidfrontend.ui.components.ConsoleSegmentedBar
import com.kvn92.androidfrontend.ui.components.FocusFrame
import com.kvn92.androidfrontend.ui.components.KeepListItemVisible
import com.kvn92.androidfrontend.ui.components.StylizedPageTitle
import com.kvn92.androidfrontend.ui.components.consoleClickable
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.viewmodel.DownloadsUiState
import com.kvn92.androidfrontend.viewmodel.DownloadsViewModel

@Composable
fun DownloadsScreen(
    uiState: DownloadsUiState,
    onToggleItem: (String) -> Unit = {},
    onCancelItem: (String) -> Unit = {},
    onPauseAll: () -> Unit = {},
    onResumeAll: () -> Unit = {},
    onClearFinished: () -> Unit = {},
    onOpenRomm: () -> Unit,
    onTriggerAppUpdate: () -> Unit,
    onCancelArtworkQueue: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    showFloatingPrompts: Boolean = true
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val listState = rememberLazyListState()
    val queueSize = uiState.queueItems.size
    val activeHeroIndex = uiState.queueItems.indexOfFirst { it.status == DownloadQueueStatus.DOWNLOADING }
    val activeHeroItem = uiState.queueItems.getOrNull(activeHeroIndex)
    KeepListItemVisible(state = listState, focusedIndex = uiState.focusedIndex)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 8.dp
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StylizedPageTitle(
            title = "Downloads",
            accentColor = accent,
            trailing = {
                Text(
                    text = "${uiState.localGamesCount} local • ${uiState.cloudGamesCount} cloud",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                    color = LauncherColors.TextSecondary
                )
            }
        )

        if (uiState.queueItems.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "QUEUE (${uiState.activeCount} active${if (uiState.pausedCount > 0) " • ${uiState.pausedCount} paused" else ""})",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                    color = accent
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (uiState.activeCount > 0) {
                        QueueToolbarChip(label = "Pause All", tint = LauncherColors.AccentAmber, onClick = onPauseAll)
                    }
                    if (uiState.pausedCount > 0) {
                        QueueToolbarChip(label = "Resume All", tint = accent, onClick = onResumeAll)
                    }
                    if (uiState.completedCount > 0) {
                        QueueToolbarChip(label = "Clear Done", tint = LauncherColors.TextSecondary, onClick = onClearFinished)
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 2.dp,
                    bottom = if (showFloatingPrompts) 52.dp else 28.dp,
                    end = 14.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
            if (activeHeroItem != null) {
                item(key = "hero_${activeHeroItem.id}") {
                    ActiveTransferHeroCard(
                        item = activeHeroItem,
                        artUrl = uiState.gameArtByGameId[activeHeroItem.gameId],
                        focused = uiState.focusedIndex == activeHeroIndex,
                        onToggle = { onToggleItem(activeHeroItem.id) },
                        onCancel = { onCancelItem(activeHeroItem.id) }
                    )
                }
            }

            itemsIndexed(uiState.queueItems, key = { _, item -> "q_${item.id}" }) { index, item ->
                if (index != activeHeroIndex) {
                    DownloadQueueRowCard(
                        item = item,
                        artUrl = uiState.gameArtByGameId[item.gameId],
                        focused = uiState.focusedIndex == index,
                        onToggle = { onToggleItem(item.id) },
                        onCancel = { onCancelItem(item.id) }
                    )
                }
            }

            item(key = "dl_system_hdr") {
                Text(
                    text = "SYSTEM TRANSFERS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 10.sp
                    ),
                    color = accent,
                    modifier = Modifier.padding(start = 2.dp, top = if (uiState.queueItems.isNotEmpty()) 4.dp else 0.dp)
                )
            }

            item(key = "dl_romm") {
                val (badge, detail, progress) = when (val dl = uiState.rommDownloadState) {
                    RommDownloadState.Idle -> Triple(
                        "Browse",
                        "Open RomM to browse, filter, and queue cloud ROM downloads.",
                        null
                    )
                    is RommDownloadState.Downloading -> Triple(
                        "${(dl.progressFraction * 100).toInt()}%",
                        "Downloading ${dl.title}...",
                        dl.progressFraction.coerceIn(0f, 1f)
                    )
                    is RommDownloadState.Error -> Triple("Error", dl.message, null)
                }
                TransferCard(
                    icon = Icons.Rounded.CloudDownload,
                    title = "RomM ROM Downloads",
                    badgeText = badge,
                    detailText = detail,
                    progress = progress,
                    accent = LauncherColors.FocusCyan,
                    focused = uiState.focusedIndex == queueSize + DownloadsViewModel.CARD_ROMM,
                    onClick = onOpenRomm
                )
            }

            item(key = "dl_update") {
                val (badge, detail, progress) = when (val upd = uiState.updateState) {
                    UpdateFlowState.Idle -> Triple("Check", "Press A to check GitHub Releases for a newer signed APK.", null)
                    UpdateFlowState.Checking -> Triple("Checking", "Contacting GitHub Releases...", null)
                    is UpdateFlowState.UpToDate -> Triple("Up to Date", "Running latest build (v${upd.checkedVersionName}).", null)
                    is UpdateFlowState.UpdateAvailable -> Triple("Available", "v${upd.info.versionName} ready — press A to download.", null)
                    is UpdateFlowState.Downloading -> Triple(
                        "${(upd.progressFraction * 100).toInt()}%",
                        "Downloading v${upd.versionName}...",
                        upd.progressFraction.coerceIn(0f, 1f)
                    )
                    is UpdateFlowState.Verifying -> Triple("Verifying", "Checking SHA-256 signature for v${upd.versionName}...", null)
                    is UpdateFlowState.NeedsInstallPermission -> Triple("Permission", "Allow 'Install unknown apps' to finish installing v${upd.versionName}.", null)
                    is UpdateFlowState.ReadyToInstall -> Triple("Install", "v${upd.versionName} verified — press A to install.", 1f)
                    is UpdateFlowState.Error -> Triple("Retry", upd.message, null)
                }
                TransferCard(
                    icon = Icons.Rounded.SystemUpdate,
                    title = "App Update Download",
                    badgeText = badge,
                    detailText = detail,
                    progress = progress,
                    accent = accent,
                    focused = uiState.focusedIndex == queueSize + DownloadsViewModel.CARD_UPDATE,
                    onClick = onTriggerAppUpdate
                )
            }

            item(key = "dl_artwork") {
                val q = uiState.artworkQueueState
                val badge = if (q.isRunning) "${q.completed}/${q.total}" else "Idle"
                val detail = if (q.isRunning) {
                    "Fetching ${q.currentTitle.ifBlank { "artwork" }} — press A to cancel."
                } else {
                    "Offline box art, hero banners, logos, and screenshots (${q.statusMessage})."
                }
                TransferCard(
                    icon = Icons.Rounded.Collections,
                    title = "Artwork Scrape Queue",
                    badgeText = badge,
                    detailText = detail,
                    progress = if (q.isRunning) q.progressFraction else null,
                    accent = LauncherColors.AccentAmber,
                    focused = uiState.focusedIndex == queueSize + DownloadsViewModel.CARD_ARTWORK,
                    onClick = { if (q.isRunning) onCancelArtworkQueue() else onOpenSettings() }
                )
            }
            }
            ConsoleLazyColumnScrollbar(
                state = listState,
                accentColor = accent,
                bottomPadding = if (showFloatingPrompts) 42.dp else 8.dp,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
    }
}

@Composable
private fun ActiveTransferHeroCard(
    item: DownloadQueueItem,
    artUrl: String?,
    focused: Boolean,
    onToggle: () -> Unit,
    onCancel: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val style = ConsolePlatformPalette.forConsoleId(item.consoleId)
    val accent = LauncherColors.FocusCyan
    val destLabel = if (item.storageSource == GameStorageSource.SECONDARY) "SD Card" else "Internal"
    val pct = (item.progressFraction * 100).toInt().coerceIn(0, 100)

    FocusFrame(
        focused = focused,
        onClick = onToggle,
        cornerRadius = 14.dp,
        accentColor = accent,
        surfaceColor = theme.glassSurfaceStrong,
        focusedScale = 1.012f
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.16f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 13.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(60.dp)
                    .height(78.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.backgroundElevated)
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (!artUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(3.dp)
                    )
                } else {
                    ConsoleHardwareEmblem(
                        consoleId = item.consoleId,
                        primaryAccent = style.primaryAccent,
                        secondaryAccent = style.secondaryAccent,
                        strokeAlpha = 0.78f,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "ACTIVE TRANSFER",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = accent
                        )
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${style.monogram} • $destLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.TextSecondary
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent.copy(alpha = 0.20f))
                                .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                .consoleClickable(onClick = onToggle),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = accent, modifier = Modifier.size(16.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.surfaceVariant)
                                .border(1.dp, theme.glassBorder, RoundedCornerShape(8.dp))
                                .consoleClickable(onClick = onCancel),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = LauncherColors.TextSecondary, modifier = Modifier.size(15.dp))
                        }
                    }
                }

                ConsoleSegmentedBar(
                    progress = item.progressFraction.coerceIn(0f, 1f),
                    accentColor = accent,
                    segments = 20,
                    height = 9.dp,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.progressDetailLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                        color = LauncherColors.TextSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accent
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueToolbarChip(
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(ConsolePlateShapes.Chip)
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.5f), ConsolePlateShapes.Chip)
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 3.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
    }
}

@Composable
private fun DownloadQueueRowCard(
    item: DownloadQueueItem,
    artUrl: String?,
    focused: Boolean,
    onToggle: () -> Unit,
    onCancel: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val style = ConsolePlatformPalette.forConsoleId(item.consoleId)
    val accent = when (item.status) {
        DownloadQueueStatus.DOWNLOADING -> LauncherColors.FocusCyan
        DownloadQueueStatus.COMPLETED -> LauncherColors.StatusGreen
        DownloadQueueStatus.PAUSED,
        DownloadQueueStatus.FAILED -> LauncherColors.AccentAmber
        else -> style.primaryAccent
    }
    val destLabel = if (item.storageSource == GameStorageSource.SECONDARY) "SD Card" else "Internal"
    val showProgress = item.status == DownloadQueueStatus.DOWNLOADING ||
        item.status == DownloadQueueStatus.PAUSED ||
        item.status == DownloadQueueStatus.COMPLETED

    FocusFrame(
        focused = focused,
        onClick = onToggle,
        cornerRadius = 12.dp,
        accentColor = accent,
        surfaceColor = theme.glassSurface,
        focusedScale = 1.012f
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(38.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(theme.backgroundElevated)
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (!artUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(2.dp)
                    )
                } else {
                    ConsoleHardwareEmblem(
                        consoleId = item.consoleId,
                        primaryAccent = style.primaryAccent,
                        secondaryAccent = style.secondaryAccent,
                        strokeAlpha = 0.68f,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.errorMessage?.takeIf { it.isNotBlank() }
                                ?: "${style.monogram} • $destLabel • ${item.progressDetailLabel}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                            color = if (item.status == DownloadQueueStatus.FAILED) LauncherColors.AccentAmber else LauncherColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.status != DownloadQueueStatus.COMPLETED) {
                            val actionIcon = when {
                                item.status.canPause -> Icons.Rounded.Pause
                                item.status.canRetry -> Icons.Rounded.Refresh
                                else -> Icons.Rounded.PlayArrow
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(ConsolePlateShapes.Chip)
                                    .background(accent.copy(alpha = 0.18f))
                                    .border(1.dp, accent.copy(alpha = 0.55f), ConsolePlateShapes.Chip)
                                    .consoleClickable(onClick = onToggle),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(actionIcon, contentDescription = item.status.label, tint = accent, modifier = Modifier.size(16.dp))
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(ConsolePlateShapes.Badge)
                                    .background(accent.copy(alpha = 0.16f))
                                    .border(1.dp, accent.copy(alpha = 0.5f), ConsolePlateShapes.Badge)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Saved", style = MaterialTheme.typography.labelSmall, color = accent)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(ConsolePlateShapes.Chip)
                                .background(theme.surfaceVariant)
                                .border(1.dp, theme.glassBorder, ConsolePlateShapes.Chip)
                                .consoleClickable(onClick = onCancel),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Cancel",
                                tint = LauncherColors.TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
                if (showProgress) {
                    ConsoleSegmentedBar(
                        progress = item.progressFraction.coerceIn(0f, 1f),
                        accentColor = accent,
                        segments = 18,
                        height = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun TransferCard(
    icon: ImageVector,
    title: String,
    badgeText: String,
    detailText: String,
    progress: Float?,
    accent: Color,
    focused: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    FocusFrame(
        focused = focused,
        onClick = onClick,
        cornerRadius = 12.dp,
        accentColor = accent,
        surfaceColor = theme.glassSurface,
        focusedScale = 1.012f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = detailText,
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(ConsolePlateShapes.Badge)
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.5f), ConsolePlateShapes.Badge)
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                        color = accent,
                        maxLines = 1
                    )
                }
            }
            if (progress != null) {
                ConsoleSegmentedBar(
                    progress = progress.coerceIn(0f, 1f),
                    accentColor = accent,
                    segments = 18,
                    height = 7.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
