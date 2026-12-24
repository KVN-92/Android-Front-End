package com.kvn92.androidfrontend.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.viewmodel.CompanionUiState

/**
 * Shared Personal Tactile Desk rendered 1:1 on BOTH:
 * 1) Real secondary display (AYN Thor via CompanionActivity / CompanionPresentation)
 * 2) Middle 3.92" 31:27 pane of portrait-mode dual-screen phone simulator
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
    val hubStyle = ConsolePlatformPalette.forHub(uiState.activeHub)
    val accent by animateColorAsState(
        targetValue = hubStyle.primaryAccent,
        animationSpec = tween(260),
        label = "companionAccent"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.14f),
                        LauncherColors.BackgroundElevated,
                        LauncherColors.Background
                    )
                )
            )
            .border(width = 1.dp, color = LauncherColors.GlassBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Desk Vitals Bar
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
                            .clip(RoundedCornerShape(999.dp))
                            .background(accent.copy(alpha = 0.18f))
                            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "COMPANION DESK",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                    }
                    Text(
                        text = "${uiState.displayState.displayCount}D",
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.TextMuted
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val batteryColor = when {
                        uiState.systemStatus.isCharging -> LauncherColors.StatusGreen
                        uiState.systemStatus.batteryPercent <= 15 -> LauncherColors.StatusRed
                        else -> LauncherColors.TextSecondary
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (uiState.systemStatus.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                            contentDescription = null,
                            tint = batteryColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${uiState.systemStatus.batteryPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = batteryColor
                        )
                    }
                    Text(
                        text = uiState.systemStatus.clockText,
                        style = MaterialTheme.typography.labelLarge,
                        color = LauncherColors.TextPrimary
                    )
                }
            }

            // Center Diorama Inspector Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(LauncherColors.GlassSurface)
                    .border(1.dp, accent.copy(alpha = 0.34f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .width(68.dp)
                            .height(88.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        accent.copy(alpha = 0.28f),
                                        LauncherColors.SurfaceVariant
                                    )
                                )
                            )
                            .border(1.dp, LauncherColors.GlassRimLight, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!preview?.artUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = preview?.artUrl,
                                contentDescription = preview?.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = (preview?.badgeText ?: hubStyle.monogram).take(4),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                                color = accent.copy(alpha = 0.85f)
                            )
                        }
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
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            preview?.badgeText?.let { badge ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(LauncherColors.SurfaceVariant)
                                        .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(5.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(badge, style = MaterialTheme.typography.labelSmall, color = LauncherColors.AccentAmber)
                                }
                            }
                        }

                        Text(
                            text = preview?.description ?: "Screen 2 acts as your personal control desk while physical gamepad focus glides across Screen 1.",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (!preview?.emulatorLabel.isNullOrBlank() ||
                            (preview?.playTimeMinutes ?: 0) > 0 ||
                            !preview?.achievementLabel.isNullOrBlank()
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                preview?.emulatorLabel?.let { emu ->
                                    DeskChip(text = emu, tint = accent)
                                }
                                preview?.achievementLabel?.let { ach ->
                                    DeskChip(text = ach, tint = LauncherColors.AccentAmber)
                                }
                                val mins = preview?.playTimeMinutes ?: 0
                                if (mins > 0) {
                                    val hours = mins / 60
                                    val rem = mins % 60
                                    val formatted = if (hours > 0) "${hours}h ${rem}m" else "${rem}m"
                                    DeskChip(text = formatted, tint = LauncherColors.TextPrimary)
                                }
                            }
                        }
                    }
                }

                // RetroAchievements Trophy Ticker
                uiState.raProfileFeed?.let { ra ->
                    val rankPart = ra.rank?.let { " • #$it" }.orEmpty()
                    val latestAch = ra.recentAchievements.firstOrNull()
                    val subtitleLine = if (latestAch != null) {
                        "${latestAch.title} (${latestAch.points}p)"
                    } else {
                        ra.motto.ifBlank { "Profile synced" }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(LauncherColors.BackgroundElevated.copy(alpha = 0.85f))
                            .border(1.dp, LauncherColors.AccentAmber.copy(alpha = 0.35f), RoundedCornerShape(9.dp))
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = LauncherColors.AccentAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${ra.username} • ${ra.totalPoints} pts$rankPart",
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.AccentAmber,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = subtitleLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }

                // Full-width Ignition Launch Bar
                if (preview?.canLaunch == true) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(accent, hubStyle.secondaryAccent)
                                )
                            )
                            .clickable(onClick = onLaunchFocused)
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (preview.isCloudOnlyRom) Icons.Rounded.CloudDownload else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = LauncherColors.Background,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (preview.isCloudOnlyRom) " Download & Play" else " Open / Launch",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = LauncherColors.Background
                        )
                    }
                }
            }

            // Bottom Touch Control Deck
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    LauncherHub.entries.forEach { hub ->
                        val selected = hub == uiState.activeHub
                        val thisAccent = ConsolePlatformPalette.forHub(hub).primaryAccent
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (selected) thisAccent.copy(alpha = 0.22f) else LauncherColors.GlassSurface)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) thisAccent else LauncherColors.GlassBorder,
                                    shape = RoundedCornerShape(9.dp)
                                )
                                .clickable { onSelectHub(hub) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = hub.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    DeskActionPill(
                        icon = Icons.Rounded.Wifi,
                        label = "Wi-Fi",
                        active = uiState.systemStatus.isWifiConnected,
                        accentColor = accent,
                        onClick = onOpenWifi,
                        modifier = Modifier.weight(1f)
                    )
                    DeskActionPill(
                        icon = Icons.Rounded.Bluetooth,
                        label = "BT",
                        active = uiState.systemStatus.isBluetoothEnabled,
                        accentColor = accent,
                        onClick = onOpenBluetooth,
                        modifier = Modifier.weight(1f)
                    )
                    DeskActionPill(
                        icon = Icons.Rounded.Tune,
                        label = if (uiState.isQuickPanelOpen) "Close" else "Guide",
                        active = uiState.isQuickPanelOpen,
                        accentColor = accent,
                        onClick = onToggleQuickPanel,
                        modifier = Modifier.weight(1f)
                    )
                    DeskActionPill(
                        icon = Icons.Rounded.Settings,
                        label = "Sys",
                        active = false,
                        accentColor = accent,
                        onClick = onOpenSystemSettings,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DeskChip(
    text: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(0.8.dp, tint.copy(alpha = 0.42f), RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DeskActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) accentColor.copy(alpha = 0.20f) else LauncherColors.GlassSurface)
            .border(
                width = 1.dp,
                color = if (active) accentColor else LauncherColors.GlassBorder,
                shape = RoundedCornerShape(9.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (active) {
            Box(
                modifier = Modifier
                    .padding(end = 4.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(LauncherColors.StatusGreen)
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) accentColor else LauncherColors.TextSecondary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = " $label",
            style = MaterialTheme.typography.labelSmall,
            color = if (active) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
            maxLines = 1
        )
    }
}
