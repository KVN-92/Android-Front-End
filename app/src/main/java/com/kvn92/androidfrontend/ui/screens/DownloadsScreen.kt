package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Collections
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
import com.kvn92.androidfrontend.data.remote.impl.RommDownloadState
import com.kvn92.androidfrontend.data.remote.impl.UpdateFlowState
import com.kvn92.androidfrontend.ui.components.FocusFrame
import com.kvn92.androidfrontend.ui.components.StylizedPageTitle
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.viewmodel.DownloadsUiState
import com.kvn92.androidfrontend.viewmodel.DownloadsViewModel

@Composable
fun DownloadsScreen(
    uiState: DownloadsUiState,
    onOpenRomm: () -> Unit,
    onTriggerAppUpdate: () -> Unit,
    onCancelArtworkQueue: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalPlatformStyle.current.primaryAccent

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

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "dl_romm") {
                val (badge, detail, progress) = when (val dl = uiState.rommDownloadState) {
                    RommDownloadState.Idle -> Triple(
                        "Idle",
                        "Open RomM to browse and download cloud ROMs directly to your ROM folder.",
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
                    focused = uiState.focusedIndex == DownloadsViewModel.CARD_ROMM,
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
                    focused = uiState.focusedIndex == DownloadsViewModel.CARD_UPDATE,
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
                    focused = uiState.focusedIndex == DownloadsViewModel.CARD_ARTWORK,
                    onClick = { if (q.isRunning) onCancelArtworkQueue() else onOpenSettings() }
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
