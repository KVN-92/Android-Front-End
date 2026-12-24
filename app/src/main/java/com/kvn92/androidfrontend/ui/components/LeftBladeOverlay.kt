package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.core.system.SystemStatusSnapshot
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LeftBladeTab
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.viewmodel.AppsFilter
import com.kvn92.androidfrontend.viewmodel.LauncherSessionCoordinator

/**
 * Unified frosted dark-glass Left Blade (40% screen width, luminous right spine) hosting:
 * - Top vitals strip (clock, Wi-Fi, Bluetooth, battery)
 * - Blade switcher (`LT` Pages | Quick `RT`)
 * - Pages blade: left-aligned, vertically centered hub list
 * - Quick Settings blade: Wi-Fi, Bluetooth, Brightness, Volume, Android Settings, + contextual Apps Filter
 */
@Composable
fun LeftBladeOverlay(
    activeHub: LauncherHub,
    activeTab: LeftBladeTab,
    pageFocusedIndex: Int,
    quickFocusedIndex: Int,
    appsFilter: AppsFilter,
    systemStatus: SystemStatusSnapshot,
    onSelectTab: (LeftBladeTab) -> Unit,
    onSelectHub: (LauncherHub) -> Unit,
    onDismiss: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onRequestBrightnessPermission: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onOpenSystemSettings: () -> Unit,
    onToggleAppsFilter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val panelInteraction = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .fillMaxWidth(0.40f)
            .fillMaxHeight()
            .clickable(interactionSource = panelInteraction, indication = null) { /* trap clicks */ }
            .pointerInput(activeTab) {
                var dragAccum = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                    onDragEnd = {
                        if (dragAccum > 48f) {
                            if (activeTab == LeftBladeTab.PAGES) {
                                onSelectTab(LeftBladeTab.QUICK_SETTINGS)
                            }
                        } else if (dragAccum < -48f) {
                            if (activeTab == LeftBladeTab.QUICK_SETTINGS) {
                                onSelectTab(LeftBladeTab.PAGES)
                            } else {
                                onDismiss()
                            }
                        }
                    }
                )
            }
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            LauncherColors.GlassSurfaceStrong.copy(alpha = 0.96f),
                            LauncherColors.GlassSurfaceStrong.copy(alpha = 0.88f)
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top vitals bar (clock left, Wi-Fi / BT / Battery right)
            BladeVitalsHeader(
                systemStatus = systemStatus,
                accent = accent
            )

            // Blade switcher row: LT  [Pages] [Quick]  RT
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControllerGlyph(button = "LT", tint = accent)
                BladeTabPill(
                    label = "Pages",
                    selected = activeTab == LeftBladeTab.PAGES,
                    accent = accent,
                    onClick = { onSelectTab(LeftBladeTab.PAGES) }
                )
                BladeTabPill(
                    label = "Quick",
                    selected = activeTab == LeftBladeTab.QUICK_SETTINGS,
                    accent = accent,
                    onClick = { onSelectTab(LeftBladeTab.QUICK_SETTINGS) }
                )
                ControllerGlyph(button = "RT", tint = accent)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(LauncherColors.GlassBorder)
            )

            // Active blade content
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    val toQuick = targetState == LeftBladeTab.QUICK_SETTINGS
                    (fadeIn(tween(150)) + slideInHorizontally(tween(160)) { w -> if (toQuick) w / 5 else -w / 5 })
                        .togetherWith(
                            fadeOut(tween(120)) + slideOutHorizontally(tween(140)) { w -> if (toQuick) -w / 6 else w / 6 }
                        )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                label = "leftBladeTabTransition"
            ) { tab ->
                when (tab) {
                    LeftBladeTab.PAGES -> PagesBladeContent(
                        activeHub = activeHub,
                        focusedIndex = pageFocusedIndex,
                        onSelectHub = onSelectHub
                    )
                    LeftBladeTab.QUICK_SETTINGS -> QuickSettingsBladeContent(
                        activeHub = activeHub,
                        appsFilter = appsFilter,
                        systemStatus = systemStatus,
                        focusedIndex = quickFocusedIndex,
                        onOpenWifi = onOpenWifi,
                        onOpenBluetooth = onOpenBluetooth,
                        onBrightnessChange = onBrightnessChange,
                        onRequestBrightnessPermission = onRequestBrightnessPermission,
                        onVolumeChange = onVolumeChange,
                        onOpenSystemSettings = onOpenSystemSettings,
                        onToggleAppsFilter = onToggleAppsFilter
                    )
                }
            }

            ControllerLegendBar(
                items = listOf(
                    "A" to if (activeTab == LeftBladeTab.PAGES) "Open" else "Toggle",
                    "LT/RT" to "Swap",
                    "B" to "Close"
                )
            )
        }

        // Luminous right blade spine
        Box(
            modifier = Modifier
                .width(2.dp)
                .fillMaxHeight()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            accent.copy(alpha = 0.88f),
                            accent.copy(alpha = 0.35f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

@Composable
private fun BladeVitalsHeader(
    systemStatus: SystemStatusSnapshot,
    accent: Color
) {
    val batteryColor = when {
        systemStatus.isCharging -> LauncherColors.StatusGreen
        systemStatus.batteryPercent <= 15 -> LauncherColors.StatusRed
        systemStatus.batteryPercent <= 30 -> LauncherColors.AccentAmber
        else -> LauncherColors.TextPrimary
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = systemStatus.clockText,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = LauncherColors.TextPrimary
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Wifi,
                contentDescription = "Wi-Fi",
                tint = if (systemStatus.isWifiConnected) accent else LauncherColors.TextMuted.copy(alpha = 0.45f),
                modifier = Modifier.size(15.dp)
            )
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Bluetooth,
                    contentDescription = "Bluetooth",
                    tint = if (systemStatus.isBluetoothEnabled) LauncherColors.FocusCyan else LauncherColors.TextMuted.copy(alpha = 0.45f),
                    modifier = Modifier.size(15.dp)
                )
                if (systemStatus.isBluetoothEnabled) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(4.5.dp)
                            .clip(CircleShape)
                            .background(LauncherColors.StatusGreen)
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (systemStatus.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    contentDescription = "Battery",
                    tint = batteryColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${systemStatus.batteryPercent}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = batteryColor
                )
            }
        }
    }
}

@Composable
private fun BladeTabPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) accent.copy(alpha = 0.24f) else LauncherColors.Surface)
            .border(
                width = 1.dp,
                color = if (selected) accent.copy(alpha = 0.85f) else LauncherColors.GlassBorder,
                shape = RoundedCornerShape(999.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun PagesBladeContent(
    activeHub: LauncherHub,
    focusedIndex: Int,
    onSelectHub: (LauncherHub) -> Unit
) {
    // Left-aligned, vertically centered hub list
    Box(
        modifier = Modifier.fillMaxWidth().fillMaxHeight(),
        contentAlignment = Alignment.CenterStart
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            horizontalAlignment = Alignment.Start
        ) {
            LauncherHub.entries.forEachIndexed { index, hub ->
                val focused = index == focusedIndex
                val isCurrent = hub == activeHub
                val hubAccent = ConsolePlatformPalette.forHub(hub).primaryAccent

                FocusFrame(
                    focused = focused,
                    onClick = { onSelectHub(hub) },
                    cornerRadius = 9.dp,
                    accentColor = hubAccent,
                    surfaceColor = if (isCurrent) hubAccent.copy(alpha = 0.14f) else Color.Transparent,
                    focusedScale = 1.015f,
                    unfocusedAlpha = 0.96f,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .height(16.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    when {
                                        focused -> hubAccent
                                        isCurrent -> hubAccent.copy(alpha = 0.7f)
                                        else -> Color.Transparent
                                    }
                                )
                        )
                        Icon(
                            imageVector = hubIcon(hub),
                            contentDescription = null,
                            tint = when {
                                focused || isCurrent -> hubAccent
                                else -> LauncherColors.TextSecondary
                            },
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = hub.label,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = if (focused || isCurrent) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (focused || isCurrent) LauncherColors.TextPrimary else LauncherColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSettingsBladeContent(
    activeHub: LauncherHub,
    appsFilter: AppsFilter,
    systemStatus: SystemStatusSnapshot,
    focusedIndex: Int,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onRequestBrightnessPermission: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onOpenSystemSettings: () -> Unit,
    onToggleAppsFilter: () -> Unit
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val listState = rememberLazyListState()
    KeepListItemVisible(state = listState, focusedIndex = focusedIndex)

    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().fillMaxHeight()
    ) {
        item {
            BladeQuickActionRow(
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
        }
        item {
            BladeQuickActionRow(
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
        }
        item {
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
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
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
                            text = "Tap or press A to allow system-wide brightness.",
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.AccentAmber
                        )
                    }
                }
            }
        }
        item {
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
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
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
        }
        item {
            BladeQuickActionRow(
                icon = Icons.Rounded.Settings,
                title = "Android Settings",
                statusText = "Open",
                active = false,
                focused = focusedIndex == LauncherSessionCoordinator.QUICK_ITEM_SETTINGS,
                onClick = onOpenSystemSettings
            )
        }
        if (activeHub == LauncherHub.APPS) {
            item {
                BladeQuickActionRow(
                    icon = Icons.Rounded.FilterList,
                    title = "Apps Filter",
                    statusText = appsFilter.label,
                    active = appsFilter == AppsFilter.GAMES,
                    focused = focusedIndex == LauncherSessionCoordinator.QUICK_ITEM_APPS_FILTER,
                    onClick = onToggleAppsFilter
                )
            }
        }
    }
}

@Composable
private fun BladeQuickActionRow(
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
                        .size(28.dp)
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

private fun hubIcon(hub: LauncherHub): ImageVector = when (hub) {
    LauncherHub.LIBRARY -> Icons.Rounded.SportsEsports
    LauncherHub.APPS -> Icons.Rounded.Apps
    LauncherHub.ROMM -> Icons.Rounded.CloudSync
    LauncherHub.RETRO_ACHIEVEMENTS -> Icons.Rounded.EmojiEvents
    LauncherHub.DOWNLOADS -> Icons.Rounded.Download
    LauncherHub.SETTINGS -> Icons.Rounded.Settings
}
