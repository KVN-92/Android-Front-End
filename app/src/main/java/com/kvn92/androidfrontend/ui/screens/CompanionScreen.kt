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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.viewmodel.CompanionUiState

/**
 * Shared Companion desk rendered 1:1 on BOTH:
 * 1) Real secondary display (AYN Thor via CompanionActivity / CompanionPresentation)
 * 2) Middle pane of portrait-mode dual-screen phone simulator
 */
@Composable
fun CompanionScreen(
    uiState: CompanionUiState,
    onSelectHub: (LauncherHub) -> Unit,
    onToggleQuickPanel: () -> Unit,
    onLaunchFocused: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preview = uiState.focusedPreview
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LauncherColors.BackgroundElevated)
            .border(width = 1.dp, color = LauncherColors.BorderSubtle)
            .padding(12.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Status header + dual-screen badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(LauncherColors.FocusCyanSoft)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "COMPANION",
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.FocusCyan
                    )
                }
                Text(
                    text = "${uiState.displayState.activeMode.name} • ${uiState.displayState.displayCount}D",
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextMuted
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (uiState.systemStatus.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        contentDescription = null,
                        tint = if (uiState.systemStatus.isCharging) LauncherColors.StatusGreen else LauncherColors.TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text("${uiState.systemStatus.batteryPercent}%", style = MaterialTheme.typography.labelSmall)
                }
                Text(
                    text = uiState.systemStatus.clockText,
                    style = MaterialTheme.typography.labelMedium,
                    color = LauncherColors.TextPrimary
                )
            }
        }

        // Live details card mirrored from Screen 1 focus
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(LauncherColors.Surface)
                .border(1.dp, LauncherColors.BorderSubtle, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (!preview?.artUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = preview?.artUrl,
                        contentDescription = preview?.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(56.dp)
                            .height(72.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, LauncherColors.BorderSubtle, RoundedCornerShape(8.dp))
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preview?.title ?: "Ready",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = preview?.subtitle ?: "Navigate on Screen 1 to inspect details here",
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.FocusCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        preview?.badgeText?.let { badge ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(LauncherColors.SurfaceVariant)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(badge, style = MaterialTheme.typography.labelSmall, color = LauncherColors.AccentAmber)
                            }
                        }
                    }

                    Text(
                        text = preview?.description ?: "Screen 2 mirrors metadata and quick touch controls while physical gamepad focus stays on Screen 1.",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (!preview?.emulatorLabel.isNullOrBlank() ||
                        (preview?.playTimeMinutes ?: 0) > 0 ||
                        !preview?.achievementLabel.isNullOrBlank()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            preview?.emulatorLabel?.let { emu ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(LauncherColors.FocusCyanSoft)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = emu,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LauncherColors.FocusCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            preview?.achievementLabel?.let { ach ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(LauncherColors.AccentAmberSoft)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = ach,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LauncherColors.AccentAmber,
                                        maxLines = 1
                                    )
                                }
                            }
                            val mins = preview?.playTimeMinutes ?: 0
                            if (mins > 0) {
                                val hours = mins / 60
                                val rem = mins % 60
                                val formatted = if (hours > 0) "${hours}h ${rem}m" else "${rem}m"
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(LauncherColors.SurfaceVariant)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = formatted,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LauncherColors.AccentAmber
                                    )
                                }
                            }
                        }
                    }
                }
            }

            uiState.raProfileFeed?.let { ra ->
                val rankPart = ra.rank?.let { " • #$it" }.orEmpty()
                val latestAch = ra.recentAchievements.firstOrNull()
                val subtitleLine = if (latestAch != null) {
                    "Latest: ${latestAch.title} (${latestAch.points}p)"
                } else {
                    ra.motto.ifBlank { "RetroAchievements synced" }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(7.dp))
                        .background(LauncherColors.BackgroundElevated)
                        .border(1.dp, LauncherColors.BorderSubtle, RoundedCornerShape(7.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RA: ${ra.username} • ${ra.totalPoints} pts$rankPart",
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.AccentAmber,
                        maxLines = 1
                    )
                    Text(
                        text = subtitleLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }

            if (preview?.canLaunch == true) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(LauncherColors.FocusCyan)
                        .clickable(onClick = onLaunchFocused)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = LauncherColors.Background,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (preview.isCloudOnlyRom) "Download & Play" else "Open / Launch",
                        style = MaterialTheme.typography.labelMedium,
                        color = LauncherColors.Background
                    )
                }
            }
        }

        // Touch Hub Switcher row
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LauncherHub.entries.forEach { hub ->
                    val selected = hub == uiState.activeHub
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) LauncherColors.FocusCyanSoft else LauncherColors.Surface)
                            .border(
                                width = 1.dp,
                                color = if (selected) LauncherColors.FocusCyan else LauncherColors.BorderSubtle,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectHub(hub) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = hub.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) LauncherColors.FocusCyan else LauncherColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            // Touch quick action strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DeskActionPill(
                    icon = Icons.Rounded.Wifi,
                    label = if (uiState.systemStatus.isWifiConnected) "Wi-Fi On" else "Wi-Fi",
                    active = uiState.systemStatus.isWifiConnected,
                    onClick = onOpenWifi,
                    modifier = Modifier.weight(1f)
                )
                DeskActionPill(
                    icon = Icons.Rounded.Bluetooth,
                    label = if (uiState.systemStatus.isBluetoothEnabled) "BT On" else "BT",
                    active = uiState.systemStatus.isBluetoothEnabled,
                    onClick = onOpenBluetooth,
                    modifier = Modifier.weight(1f)
                )
                DeskActionPill(
                    icon = Icons.Rounded.Tune,
                    label = if (uiState.isQuickPanelOpen) "Close" else "Quick",
                    active = uiState.isQuickPanelOpen,
                    onClick = onToggleQuickPanel,
                    modifier = Modifier.weight(1f)
                )
                DeskActionPill(
                    icon = Icons.Rounded.Settings,
                    label = "Sys",
                    active = false,
                    onClick = onOpenSystemSettings,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DeskActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) LauncherColors.FocusCyanSoft else LauncherColors.Surface)
            .border(
                width = 1.dp,
                color = if (active) LauncherColors.FocusCyan else LauncherColors.BorderSubtle,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) LauncherColors.FocusCyan else LauncherColors.TextSecondary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = " $label",
            style = MaterialTheme.typography.labelSmall,
            color = if (active) LauncherColors.FocusCyan else LauncherColors.TextPrimary,
            maxLines = 1
        )
    }
}
