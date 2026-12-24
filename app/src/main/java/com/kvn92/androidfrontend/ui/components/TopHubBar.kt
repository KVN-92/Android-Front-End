package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.system.SystemStatusSnapshot
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle

@Composable
fun TopHubBar(
    activeHub: LauncherHub,
    systemStatus: SystemStatusSnapshot,
    compact: Boolean,
    onSelectHub: (LauncherHub) -> Unit,
    onOpenQuickPanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeAccent by animateColorAsState(
        targetValue = LocalPlatformStyle.current.primaryAccent,
        animationSpec = tween(durationMillis = 280),
        label = "topBarAccent"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(LauncherColors.GlassSurfaceStrong)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 8.dp else 14.dp, vertical = if (compact) 6.dp else 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!compact) {
                    ControllerGlyph(button = "LB", tint = activeAccent)
                }
                LauncherHub.entries.forEach { hub ->
                    val selected = hub == activeHub
                    val interaction = remember { MutableInteractionSource() }
                    val bg by animateColorAsState(
                        targetValue = if (selected) activeAccent.copy(alpha = 0.22f) else Color.Transparent,
                        animationSpec = tween(durationMillis = 160),
                        label = "hubTabBg"
                    )
                    val borderCol by animateColorAsState(
                        targetValue = if (selected) activeAccent.copy(alpha = 0.85f) else Color.Transparent,
                        animationSpec = tween(durationMillis = 160),
                        label = "hubTabBorder"
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(bg)
                            .border(width = 1.dp, color = borderCol, shape = RoundedCornerShape(999.dp))
                            .clickable(interactionSource = interaction, indication = null) {
                                onSelectHub(hub)
                            }
                            .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = hubIcon(hub),
                            contentDescription = null,
                            tint = if (selected) activeAccent else LauncherColors.TextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = hub.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                }
                if (!compact) {
                    ControllerGlyph(button = "RB", tint = activeAccent)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!compact) {
                    // Hardware vitals glass capsule
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(LauncherColors.GlassSurface)
                            .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wifi,
                            contentDescription = "Wi-Fi",
                            tint = if (systemStatus.isWifiConnected) activeAccent else LauncherColors.TextMuted.copy(alpha = 0.45f),
                            modifier = Modifier.size(13.dp)
                        )
                        Box(
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bluetooth,
                                contentDescription = "Bluetooth",
                                tint = if (systemStatus.isBluetoothEnabled) LauncherColors.FocusCyan else LauncherColors.TextMuted.copy(alpha = 0.45f),
                                modifier = Modifier.size(13.dp)
                            )
                            if (systemStatus.isBluetoothEnabled) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(LauncherColors.StatusGreen)
                                )
                            }
                        }

                        val batteryColor = when {
                            systemStatus.isCharging -> LauncherColors.StatusGreen
                            systemStatus.batteryPercent <= 15 -> LauncherColors.StatusRed
                            systemStatus.batteryPercent <= 30 -> LauncherColors.AccentAmber
                            else -> LauncherColors.TextPrimary
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (systemStatus.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                                contentDescription = "Battery",
                                tint = batteryColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${systemStatus.batteryPercent}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = batteryColor
                            )
                        }

                        Text(
                            text = systemStatus.clockText,
                            style = MaterialTheme.typography.labelLarge,
                            color = LauncherColors.TextPrimary
                        )
                    }
                }

                val interaction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(LauncherColors.SurfaceVariant.copy(alpha = 0.85f))
                        .border(1.dp, activeAccent.copy(alpha = 0.40f), RoundedCornerShape(999.dp))
                        .clickable(interactionSource = interaction, indication = null, onClick = onOpenQuickPanel)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!compact) {
                        ControllerGlyph(button = "START", tint = activeAccent)
                    }
                    Text(
                        text = "Guide",
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.TextPrimary
                    )
                }
            }
        }

        // Precision luminous accent hairline beneath the floating crossbar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            activeAccent.copy(alpha = 0.45f),
                            LauncherColors.GlassBorder,
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

private fun hubIcon(hub: LauncherHub): ImageVector = when (hub) {
    LauncherHub.HOME -> Icons.Rounded.Home
    LauncherHub.LIBRARY -> Icons.Rounded.SportsEsports
    LauncherHub.APPS -> Icons.Rounded.Apps
    LauncherHub.STREAMING -> Icons.Rounded.Cast
    LauncherHub.SETTINGS -> Icons.Rounded.Settings
}
