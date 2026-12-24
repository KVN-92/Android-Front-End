package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.system.SystemStatusSnapshot
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.viewmodel.LauncherSessionCoordinator

/**
 * Frosted obsidian Quick Access Blade accessible from one button or controller Start/AYN.
 * Supports both touch and trapped D-pad focus without losing background context.
 */
@Composable
fun QuickAndroidPanelOverlay(
    systemStatus: SystemStatusSnapshot,
    focusedIndex: Int,
    onDismiss: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onRequestBrightnessPermission: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onOpenSystemSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val backdropInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(interactionSource = backdropInteraction, indication = null, onClick = onDismiss)
    ) {
        val panelInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(316.dp)
                .fillMaxHeight()
                .clickable(interactionSource = panelInteraction, indication = null) { /* trap */ }
        ) {
            // Luminous left blade spine
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                accent.copy(alpha = 0.85f),
                                accent.copy(alpha = 0.35f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(LauncherColors.GlassSurfaceStrong)
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "QUICK GUIDE",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                        Text(
                            text = systemStatus.clockText,
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val batteryColor = when {
                                systemStatus.isCharging -> LauncherColors.StatusGreen
                                systemStatus.batteryPercent <= 15 -> LauncherColors.StatusRed
                                else -> LauncherColors.TextSecondary
                            }
                            Icon(
                                imageVector = if (systemStatus.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                                contentDescription = null,
                                tint = batteryColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${systemStatus.batteryPercent}% ${if (systemStatus.isCharging) "Charging" else "Battery"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = batteryColor
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(LauncherColors.SurfaceVariant)
                            .border(1.dp, LauncherColors.GlassBorder, CircleShape)
                            .clickable(onClick = onDismiss)
                            .padding(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = LauncherColors.TextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(LauncherColors.GlassBorder)
                )

                QuickActionRow(
                    icon = Icons.Rounded.Wifi,
                    title = "Wi-Fi",
                    statusText = when {
                        systemStatus.isWifiConnected -> "Connected"
                        systemStatus.isWifiEnabled -> "Enabled"
                        else -> "Off"
                    },
                    active = systemStatus.isWifiConnected || systemStatus.isWifiEnabled,
                    focused = focusedIndex == LauncherSessionCoordinator.QUICK_ITEM_WIFI,
                    onClick = onOpenWifi
                )

                QuickActionRow(
                    icon = Icons.Rounded.Bluetooth,
                    title = "Bluetooth",
                    statusText = when {
                        !systemStatus.hasBluetoothPermission -> "Open"
                        systemStatus.isBluetoothEnabled -> "On"
                        else -> "Off"
                    },
                    active = systemStatus.isBluetoothEnabled,
                    focused = focusedIndex == LauncherSessionCoordinator.QUICK_ITEM_BLUETOOTH,
                    onClick = onOpenBluetooth
                )

                FocusFrame(
                    focused = focusedIndex == LauncherSessionCoordinator.QUICK_ITEM_BRIGHTNESS,
                    onClick = {
                        if (!systemStatus.canWriteSystemSettings) {
                            onRequestBrightnessPermission()
                        }
                    },
                    cornerRadius = 12.dp,
                    accentColor = LauncherColors.AccentAmber,
                    surfaceColor = LauncherColors.GlassSurface,
                    focusedScale = 1.015f
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BrightnessMedium,
                                    contentDescription = null,
                                    tint = LauncherColors.AccentAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text("Brightness", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                text = "${(systemStatus.brightnessFraction * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = LauncherColors.AccentAmber
                            )
                        }
                        Slider(
                            value = systemStatus.brightnessFraction.coerceIn(0.05f, 1f),
                            onValueChange = onBrightnessChange,
                            valueRange = 0.05f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = LauncherColors.AccentAmber,
                                activeTrackColor = LauncherColors.AccentAmber,
                                inactiveTrackColor = LauncherColors.SurfaceHighlight
                            )
                        )
                        if (!systemStatus.canWriteSystemSettings) {
                            Text(
                                text = "Tap or press A to allow system-wide brightness (window-only active).",
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.AccentAmber
                            )
                        }
                    }
                }

                FocusFrame(
                    focused = focusedIndex == LauncherSessionCoordinator.QUICK_ITEM_VOLUME,
                    onClick = { },
                    cornerRadius = 12.dp,
                    accentColor = accent,
                    surfaceColor = LauncherColors.GlassSurface,
                    focusedScale = 1.015f
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text("Volume", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                text = "${systemStatus.mediaVolumeStep}/${systemStatus.mediaVolumeMax}",
                                style = MaterialTheme.typography.labelLarge,
                                color = accent
                            )
                        }
                        Slider(
                            value = systemStatus.mediaVolumeFraction.coerceIn(0f, 1f),
                            onValueChange = onVolumeChange,
                            colors = SliderDefaults.colors(
                                thumbColor = accent,
                                activeTrackColor = accent,
                                inactiveTrackColor = LauncherColors.SurfaceHighlight
                            )
                        )
                    }
                }

                QuickActionRow(
                    icon = Icons.Rounded.Settings,
                    title = "Android Settings",
                    statusText = "Open",
                    active = false,
                    focused = focusedIndex == LauncherSessionCoordinator.QUICK_ITEM_SETTINGS,
                    onClick = onOpenSystemSettings
                )

                ControllerLegendBar(
                    items = listOf(
                        "A" to "Open",
                        "L2" to "-",
                        "R2" to "+",
                        "B" to "Close"
                    ),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickActionRow(
    icon: ImageVector,
    title: String,
    statusText: String,
    active: Boolean,
    focused: Boolean,
    onClick: () -> Unit
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    FocusFrame(
        focused = focused,
        onClick = onClick,
        cornerRadius = 12.dp,
        accentColor = accent,
        surfaceColor = LauncherColors.GlassSurface,
        focusedScale = 1.015f
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) accent.copy(alpha = 0.20f) else LauncherColors.SurfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (active) accent else LauncherColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(text = title, style = MaterialTheme.typography.titleSmall)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (active) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(LauncherColors.StatusGreen)
                    )
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (active) LauncherColors.StatusGreen else LauncherColors.TextMuted
                )
            }
        }
    }
}
