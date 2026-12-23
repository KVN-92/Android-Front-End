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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.system.SystemStatusSnapshot
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.viewmodel.LauncherSessionCoordinator

/**
 * Lightweight slide-out Android quick panel overlay accessible via one button
 * or the controller Start button. Supports both touch and trapped D-pad focus.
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
    val backdropInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(interactionSource = backdropInteraction, indication = null, onClick = onDismiss)
    ) {
        val panelInteraction = remember { MutableInteractionSource() }
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(300.dp)
                .fillMaxHeight()
                .background(LauncherColors.BackgroundElevated)
                .border(1.dp, LauncherColors.BorderSubtle)
                .clickable(interactionSource = panelInteraction, indication = null) { /* trap */ }
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Quick Android Panel",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (systemStatus.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                            contentDescription = null,
                            tint = if (systemStatus.isCharging) LauncherColors.StatusGreen else LauncherColors.TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${systemStatus.batteryPercent}% • ${systemStatus.clockText}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(LauncherColors.SurfaceVariant)
                        .clickable(onClick = onDismiss)
                        .padding(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = LauncherColors.TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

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
                    !systemStatus.hasBluetoothPermission -> "Open settings"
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
                cornerRadius = 10.dp,
                surfaceColor = LauncherColors.Surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BrightnessMedium,
                                contentDescription = null,
                                tint = LauncherColors.AccentAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Text("Brightness", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "${(systemStatus.brightnessFraction * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Slider(
                        value = systemStatus.brightnessFraction.coerceIn(0.05f, 1f),
                        onValueChange = onBrightnessChange,
                        valueRange = 0.05f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = LauncherColors.FocusCyan,
                            activeTrackColor = LauncherColors.FocusCyan
                        )
                    )
                    if (!systemStatus.canWriteSystemSettings) {
                        Text(
                            text = "Tap here (or press A) to grant global brightness access. Currently adjusting window brightness.",
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.AccentAmber
                        )
                    }
                }
            }

            FocusFrame(
                focused = focusedIndex == LauncherSessionCoordinator.QUICK_ITEM_VOLUME,
                onClick = { },
                cornerRadius = 10.dp,
                surfaceColor = LauncherColors.Surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = LauncherColors.FocusCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Text("Media Volume", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "${systemStatus.mediaVolumeStep}/${systemStatus.mediaVolumeMax}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Slider(
                        value = systemStatus.mediaVolumeFraction.coerceIn(0f, 1f),
                        onValueChange = onVolumeChange,
                        colors = SliderDefaults.colors(
                            thumbColor = LauncherColors.FocusCyan,
                            activeTrackColor = LauncherColors.FocusCyan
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

            Text(
                text = "D-Pad Up/Down selects • Left/Right adjusts sliders • B/Start closes",
                style = MaterialTheme.typography.labelSmall,
                color = LauncherColors.TextMuted
            )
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
    FocusFrame(
        focused = focused,
        onClick = onClick,
        cornerRadius = 10.dp,
        surfaceColor = LauncherColors.Surface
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
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) LauncherColors.FocusCyan else LauncherColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(text = title, style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) LauncherColors.StatusGreen else LauncherColors.TextMuted
            )
        }
    }
}
