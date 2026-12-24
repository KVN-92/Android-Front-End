package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.data.model.DownloadQueueItem
import com.kvn92.androidfrontend.data.model.DownloadQueueStatus
import com.kvn92.androidfrontend.data.model.GameStorageSource
import com.kvn92.androidfrontend.data.remote.impl.RommDownloadState
import com.kvn92.androidfrontend.data.remote.impl.UpdateFlowState
import com.kvn92.androidfrontend.ui.components.FocusFrame
import com.kvn92.androidfrontend.ui.components.KeepListItemVisible
import com.kvn92.androidfrontend.ui.components.StylizedPageTitle
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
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
    modifier: Modifier = Modifier
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val listState = rememberLazyListState()
    val queueSize = uiState.queueItems.size
    KeepListItemVisible(state = listState, focusedIndex = uiState.focusedIndex)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StylizedPageTitle(
            title = "Downloads",
            accentColor = accent,
            trailing = {
                Text(
                    text = "${uiState.localGamesCount} local • ${uiState.cloudGamesCount} cloud",
                    style = MaterialTheme.typography.labelSmall,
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
                    style = MaterialTheme.typography.labelSmall,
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

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(uiState.queueItems, key = { _, item -> "q_${item.id}" }) { index, item ->
                DownloadQueueRowCard(
                    item = item,
                    focused = uiState.focusedIndex == index,
                    onToggle = { onToggleItem(item.id) },
                    onCancel = { onCancelItem(item.id) }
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
                    UpdateFlowState.Idle -> Triple("Check", "Tap to check GitHub Releases for a newer signed APK.", null)
                    UpdateFlowState.Checking -> Triple("Checking", "Contacting GitHub Releases...", null)
                    is UpdateFlowState.UpToDate -> Triple("Up to Date", "Running latest build (v${upd.checkedVersionName}).", null)
                    is UpdateFlowState.UpdateAvailable -> Triple("Available", "v${upd.info.versionName} ready — tap to download.", null)
                    is UpdateFlowState.Downloading -> Triple(
                        "${(upd.progressFraction * 100).toInt()}%",
                        "Downloading v${upd.versionName}...",
                        upd.progressFraction.coerceIn(0f, 1f)
                    )
                    is UpdateFlowState.Verifying -> Triple("Verifying", "Checking SHA-256 signature for v${upd.versionName}...", null)
                    is UpdateFlowState.NeedsInstallPermission -> Triple("Permission", "Allow 'Install unknown apps' to finish installing v${upd.versionName}.", null)
                    is UpdateFlowState.ReadyToInstall -> Triple("Install", "v${upd.versionName} verified — tap to install.", 1f)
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
                    "Scraping ${q.currentTitle.ifBlank { "artwork" }} — tap to cancel."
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
            .clip(RoundedCornerShape(999.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 3.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
    }
}

@Composable
private fun DownloadQueueRowCard(
    item: DownloadQueueItem,
    focused: Boolean,
    onToggle: () -> Unit,
    onCancel: () -> Unit
) {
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
        surfaceColor = LauncherColors.GlassSurface,
        focusedScale = 1.012f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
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
                        style = MaterialTheme.typography.labelSmall,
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
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent.copy(alpha = 0.18f))
                                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                .clickable(onClick = onToggle),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(actionIcon, contentDescription = item.status.label, tint = accent, modifier = Modifier.size(16.dp))
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(accent.copy(alpha = 0.16f))
                                .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Saved", style = MaterialTheme.typography.labelSmall, color = accent)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(LauncherColors.SurfaceVariant)
                            .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(8.dp))
                            .clickable(onClick = onCancel),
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
                LinearProgressIndicator(
                    progress = { item.progressFraction.coerceIn(0f, 1f) },
                    color = accent,
                    trackColor = LauncherColors.SurfaceHighlight,
                    modifier = Modifier.fillMaxWidth()
                )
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
    FocusFrame(
        focused = focused,
        onClick = onClick,
        cornerRadius = 12.dp,
        accentColor = accent,
        surfaceColor = LauncherColors.GlassSurface,
        focusedScale = 1.012f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(badgeText, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1)
                }
            }
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    color = accent,
                    trackColor = LauncherColors.SurfaceHighlight,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
