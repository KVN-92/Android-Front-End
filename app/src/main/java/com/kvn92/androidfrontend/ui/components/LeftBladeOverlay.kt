package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.R
import com.kvn92.androidfrontend.core.system.SystemStatusSnapshot
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LeftBladeTab
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import com.kvn92.androidfrontend.viewmodel.AppsFilter
import com.kvn92.androidfrontend.viewmodel.LauncherSessionCoordinator

/**
 * Unified frosted dark-glass Left Blade (40% screen width, luminous right spine) hosting:
 * - Top monospace vitals strip (clock, Wi-Fi, Bluetooth, battery)
 * - Segmented blade switcher (`LT` [Pages | Quick] `RT`)
 * - Pages blade: left-aligned, vertically centered hub list with live status count badges
 * - Quick Settings blade: mechanical switches for Wi-Fi / Bluetooth / Apps Filter + sliders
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
    modifier: Modifier = Modifier,
    activeDownloadsCount: Int = 0,
    permissionsMissingCount: Int = 0,
    hasAppUpdateAvailable: Boolean = false,
    showClockAndBattery: Boolean = true
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK

    val dividerColor = if (isOled) {
        LauncherColors.TextPrimary.copy(alpha = 0.48f)
    } else {
        LauncherColors.TextPrimary.copy(alpha = 0.40f)
    }

    val bladeBrush = if (isOled) {
        Brush.horizontalGradient(
            colors = listOf(Color(0xFF000000), Color(0xFF05070A))
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(
                theme.glassSurfaceStrong.copy(alpha = 0.96f),
                theme.glassSurfaceStrong.copy(alpha = 0.88f)
            )
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth(0.40f)
            .fillMaxHeight()
            .consoleClickable { /* trap clicks */ }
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
                .background(bladeBrush)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BladeVitalsHeader(
                systemStatus = systemStatus,
                accent = accent,
                showClockAndBattery = showClockAndBattery
            )

            // Slim pill-free blade switcher: LT  Pages   Quick  RT
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 1.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControllerGlyph(button = "LT", tint = accent)
                BladeTabSegment(
                    label = "Pages",
                    selected = activeTab == LeftBladeTab.PAGES,
                    accent = accent,
                    onClick = { onSelectTab(LeftBladeTab.PAGES) }
                )
                BladeTabSegment(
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
                    .background(theme.glassBorder.copy(alpha = 0.65f))
            )

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(tween(0)).togetherWith(fadeOut(tween(0)))
                    } else {
                        val toQuick = targetState == LeftBladeTab.QUICK_SETTINGS
                        (fadeIn(tween(150)) + slideInHorizontally(tween(160)) { w -> if (toQuick) w / 5 else -w / 5 })
                            .togetherWith(
                                fadeOut(tween(120)) + slideOutHorizontally(tween(140)) { w -> if (toQuick) -w / 6 else w / 6 }
                            )
                    }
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
                        activeDownloadsCount = activeDownloadsCount,
                        permissionsMissingCount = permissionsMissingCount,
                        hasAppUpdateAvailable = hasAppUpdateAvailable,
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
        }

        // Crisp solid 2dp vertical right divider matching the Settings category rail
        Box(
            modifier = Modifier
                .width(2.dp)
                .fillMaxHeight()
                .background(dividerColor)
        )
    }
}

@Composable
private fun BladeVitalsHeader(
    systemStatus: SystemStatusSnapshot,
    accent: Color,
    showClockAndBattery: Boolean = true
) {
    val theme = LocalConsoleTheme.current
    val batteryColor = when {
        systemStatus.isCharging -> LauncherColors.StatusGreen
        systemStatus.batteryPercent <= 15 -> LauncherColors.StatusRed
        systemStatus.batteryPercent <= 30 -> LauncherColors.AccentAmber
        else -> LauncherColors.TextPrimary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("left_blade_brand_header"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .border(0.8.dp, theme.glassBorder, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_background),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = stringResource(id = R.string.app_name),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.42f
                            scaleY = 1.42f
                        }
                )
            }
            Text(
                text = stringResource(id = R.string.app_name),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp
                ),
                color = LauncherColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Wifi,
                contentDescription = "Wi-Fi",
                tint = if (systemStatus.isWifiConnected) accent else LauncherColors.TextMuted.copy(alpha = 0.45f),
                modifier = Modifier.size(14.dp)
            )
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Bluetooth,
                    contentDescription = "Bluetooth",
                    tint = if (systemStatus.isBluetoothEnabled) LauncherColors.FocusCyan else LauncherColors.TextMuted.copy(alpha = 0.45f),
                    modifier = Modifier.size(14.dp)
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
            if (showClockAndBattery) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(1.5.dp),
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
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 10.5.sp
                        ),
                        color = batteryColor,
                        maxLines = 1
                    )
                }
                Text(
                    text = systemStatus.clockText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = LauncherColors.TextPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun BladeTabSegment(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    val underlineProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 150, easing = FastOutSlowInEasing),
        label = "bladeTabUnderline_$label"
    )

    Column(
        modifier = Modifier
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = CollectorDisplayFontFamily,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextMuted,
            maxLines = 1
        )
        Box(
            modifier = Modifier.height(2.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(24.dp * underlineProgress)
                    .height(2.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(accent.copy(alpha = 0.95f * underlineProgress))
            )
        }
    }
}

@Composable
private fun PagesBladeContent(
    activeHub: LauncherHub,
    focusedIndex: Int,
    activeDownloadsCount: Int,
    permissionsMissingCount: Int,
    hasAppUpdateAvailable: Boolean,
    onSelectHub: (LauncherHub) -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    val popAnimMs = if (reduceMotion) 0 else 200
    val scrollState = rememberScrollState()
    val currentHubAccent = ConsolePlatformPalette.forHub(activeHub).primaryAccent

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(vertical = 4.dp)
                .testTag("left_blade_pages_rail"),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.Start
        ) {
            LauncherHub.entries.forEachIndexed { index, hub ->
                val interactionSource = remember { MutableInteractionSource() }
                val isHovered by interactionSource.collectIsHoveredAsState()
                val focused = index == focusedIndex
                val highlighted = focused || isHovered
                val isCurrent = hub == activeHub
                val hubAccent = ConsolePlatformPalette.forHub(hub).primaryAccent
                val badgeText = when (hub) {
                    LauncherHub.DOWNLOADS -> when {
                        hasAppUpdateAvailable && activeDownloadsCount > 0 -> "$activeDownloadsCount • UPD"
                        hasAppUpdateAvailable -> "UPD"
                        activeDownloadsCount > 0 -> "$activeDownloadsCount"
                        else -> null
                    }
                    LauncherHub.SETTINGS -> when {
                        hasAppUpdateAvailable && permissionsMissingCount > 0 -> "UPD • ${permissionsMissingCount}!"
                        hasAppUpdateAvailable -> "UPD"
                        permissionsMissingCount > 0 -> "${permissionsMissingCount}!"
                        else -> null
                    }
                    else -> null
                }
                val badgeColor = when {
                    hasAppUpdateAvailable && (hub == LauncherHub.DOWNLOADS || hub == LauncherHub.SETTINGS) -> hubAccent
                    hub == LauncherHub.SETTINGS -> LauncherColors.AccentAmber
                    else -> hubAccent
                }

                val popProgress by animateFloatAsState(
                    targetValue = if (highlighted) 1f else 0f,
                    animationSpec = tween(durationMillis = popAnimMs, easing = FastOutSlowInEasing),
                    label = "bladePagePop_${hub.name}"
                )
                val iconSize by animateDpAsState(
                    targetValue = (16f + 3.5f * popProgress).dp,
                    animationSpec = tween(durationMillis = popAnimMs, easing = FastOutSlowInEasing),
                    label = "bladePageIconSize_${hub.name}"
                )
                val labelFontSize = (13.5f + 2f * popProgress).sp
                val rowShape = RoundedCornerShape(8.dp)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 36.dp)
                        .clip(rowShape)
                        .background(
                            if (popProgress > 0.01f) {
                                Brush.horizontalGradient(
                                    colorStops = arrayOf(
                                        0.0f to hubAccent.copy(alpha = 0.34f * popProgress),
                                        0.52f to hubAccent.copy(alpha = 0.12f * popProgress),
                                        1.0f to Color.Transparent
                                    )
                                )
                            } else {
                                Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                            }
                        )
                        .hoverable(interactionSource)
                        .consoleClickable { onSelectHub(hub) }
                        .testTag("left_blade_page_${hub.name.lowercase()}"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    // Crisp 3dp left-edge glow bar in this page's signature color
                    if (popProgress > 0.02f) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .width(3.dp)
                                .height(20.dp)
                                .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                                .background(hubAccent.copy(alpha = 0.95f * popProgress))
                        )
                    }

                    SlidingCenterRailRowLayout(
                        centerProgress = popProgress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
                        trailingGap = 8.dp,
                        mainContent = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = hubIcon(hub),
                                    contentDescription = hub.label,
                                    tint = when {
                                        highlighted -> hubAccent
                                        isCurrent -> hubAccent.copy(alpha = 0.92f)
                                        else -> hubAccent.copy(alpha = 0.76f)
                                    },
                                    modifier = Modifier.size(iconSize)
                                )
                                Text(
                                    text = hub.label,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontSize = labelFontSize,
                                        fontWeight = when {
                                            highlighted -> FontWeight.ExtraBold
                                            isCurrent -> FontWeight.SemiBold
                                            else -> FontWeight.Medium
                                        }
                                    ),
                                    color = when {
                                        highlighted -> Color.White
                                        isCurrent -> LauncherColors.TextPrimary.copy(alpha = 0.90f)
                                        else -> LauncherColors.TextSecondary.copy(alpha = 0.78f)
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                        },
                        trailingContent = {
                            if (isCurrent || badgeText != null) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isCurrent) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(hubAccent)
                                        )
                                    }
                                    if (badgeText != null) {
                                        Box(
                                            modifier = Modifier
                                                .clip(ConsolePlateShapes.Badge)
                                                .background(badgeColor.copy(alpha = 0.22f))
                                                .border(0.8.dp, badgeColor.copy(alpha = 0.80f), ConsolePlateShapes.Badge)
                                                .padding(horizontal = 6.dp, vertical = 1.5.dp)
                                                .testTag("left_blade_badge_${hub.name.lowercase()}")
                                        ) {
                                            Text(
                                                text = badgeText,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = CollectorHudMonoFontFamily,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = badgeColor,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }

        ConsoleScrollStateScrollbar(
            state = scrollState,
            accentColor = currentHubAccent,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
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
    val scrollState = rememberScrollState()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.Start
        ) {
            BladeQuickSwitchRow(
                icon = Icons.Rounded.Wifi,
                title = "Wi-Fi",
                checked = systemStatus.isWifiConnected || systemStatus.isWifiEnabled,
                subtitle = when {
                    systemStatus.isWifiConnected -> "Connected"
                    systemStatus.isWifiEnabled -> "Enabled"
                    else -> "Off"
                },
                focused = focusedIndex == LauncherSessionCoordinator.QUICK_ITEM_WIFI,
                onClick = onOpenWifi,
                testTag = "left_blade_quick_wifi"
            )
            BladeQuickSwitchRow(
                icon = Icons.Rounded.Bluetooth,
                title = "Bluetooth",
                checked = systemStatus.isBluetoothEnabled,
                subtitle = when {
                    !systemStatus.hasBluetoothPermission -> "Allow permission"
                    systemStatus.isBluetoothEnabled -> "On"
                    else -> "Off"
                },
                subtitleTint = if (!systemStatus.hasBluetoothPermission) LauncherColors.AccentAmber else null,
                focused = focusedIndex == LauncherSessionCoordinator.QUICK_ITEM_BLUETOOTH,
                onClick = onOpenBluetooth,
                testTag = "left_blade_quick_bluetooth"
            )
            BladeQuickSliderRow(
                icon = Icons.Rounded.BrightnessMedium,
                title = "Brightness",
                valueText = "${(systemStatus.brightnessFraction * 100).toInt()}%",
                value = ((systemStatus.brightnessFraction - 0.05f) / 0.95f).coerceIn(0f, 1f),
                onValueChange = { frac -> onBrightnessChange(0.05f + frac * 0.95f) },
                accentColor = LauncherColors.AccentAmber,
                focused = focusedIndex == LauncherSessionCoordinator.QUICK_ITEM_BRIGHTNESS,
                onClick = {
                    if (!systemStatus.canWriteSystemSettings) {
                        onRequestBrightnessPermission()
                    }
                },
                inlineHint = if (!systemStatus.canWriteSystemSettings) "Press A: System" else null,
                testTag = "left_blade_quick_brightness"
            )
            BladeQuickSliderRow(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                title = "Volume",
                valueText = "${systemStatus.mediaVolumeStep}/${systemStatus.mediaVolumeMax}",
                value = systemStatus.mediaVolumeFraction.coerceIn(0f, 1f),
                onValueChange = onVolumeChange,
                accentColor = accent,
                focused = focusedIndex == LauncherSessionCoordinator.QUICK_ITEM_VOLUME,
                onClick = { },
                testTag = "left_blade_quick_volume"
            )
            BladeQuickActionRow(
                icon = Icons.Rounded.Settings,
                title = "Android Settings",
                statusText = "Open",
                active = false,
                focused = focusedIndex == LauncherSessionCoordinator.QUICK_ITEM_SETTINGS,
                onClick = onOpenSystemSettings,
                testTag = "left_blade_quick_settings"
            )
            if (activeHub == LauncherHub.APPS) {
                BladeQuickSwitchRow(
                    icon = Icons.Rounded.FilterList,
                    title = "Apps Filter",
                    checked = appsFilter == AppsFilter.GAMES,
                    subtitle = appsFilter.label,
                    focused = focusedIndex == LauncherSessionCoordinator.QUICK_ITEM_APPS_FILTER,
                    onClick = onToggleAppsFilter,
                    testTag = "left_blade_quick_apps_filter"
                )
            }
        }

        ConsoleScrollStateScrollbar(
            state = scrollState,
            accentColor = accent,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
    }
}

@Composable
private fun BladeQuickRowContainer(
    focused: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    barHeight: Dp = 20.dp,
    content: @Composable () -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val highlighted = focused || isHovered
    val highlightProgress by animateFloatAsState(
        targetValue = if (highlighted) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 160, easing = FastOutSlowInEasing),
        label = "bladeQuickHighlight_$testTag"
    )
    val shape = RoundedCornerShape(8.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (highlightProgress > 0.01f) {
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to accentColor.copy(alpha = 0.32f * highlightProgress),
                            0.52f to accentColor.copy(alpha = 0.11f * highlightProgress),
                            1.0f to Color.Transparent
                        )
                    )
                } else {
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                }
            )
            .hoverable(interactionSource)
            .consoleClickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.CenterStart
    ) {
        content()
        if (highlightProgress > 0.02f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.dp)
                    .height(barHeight)
                    .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                    .background(accentColor.copy(alpha = 0.95f * highlightProgress))
            )
        }
    }
}

@Composable
private fun BladeQuickSwitchRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    subtitle: String,
    focused: Boolean,
    onClick: () -> Unit,
    subtitleTint: Color? = null,
    testTag: String = ""
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val showInlineSubtitle = subtitle.isNotBlank() &&
        !subtitle.equals("On", ignoreCase = true) &&
        !subtitle.equals("Off", ignoreCase = true)

    BladeQuickRowContainer(
        focused = focused,
        accentColor = accent,
        onClick = onClick,
        testTag = testTag
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 34.dp)
                .padding(start = 10.dp, end = 9.dp, top = 5.dp, bottom = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked || focused) accent else LauncherColors.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = if (focused) Color.White else LauncherColors.TextPrimary,
                maxLines = 1
            )
            if (showInlineSubtitle) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = subtitleTint ?: if (checked) accent.copy(alpha = 0.90f) else LauncherColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
            ConsoleMechanicalSwitch(
                checked = checked,
                accentColor = accent,
                compact = true
            )
        }
    }
}

@Composable
private fun BladeQuickSliderRow(
    icon: ImageVector,
    title: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    accentColor: Color,
    focused: Boolean,
    onClick: () -> Unit,
    inlineHint: String? = null,
    testTag: String = ""
) {
    BladeQuickRowContainer(
        focused = focused,
        accentColor = accentColor,
        onClick = onClick,
        testTag = testTag,
        barHeight = 24.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 9.dp, top = 5.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = if (focused) Color.White else LauncherColors.TextPrimary,
                    maxLines = 1
                )
                if (!inlineHint.isNullOrBlank()) {
                    Text(
                        text = inlineHint,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = LauncherColors.AccentAmber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = accentColor,
                    maxLines = 1
                )
            }
            ConsoleMechanicalSlider(
                value = value,
                onValueChange = onValueChange,
                accentColor = accentColor,
                segments = 14,
                barHeight = 5.dp,
                touchHeight = 15.dp
            )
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
    onClick: () -> Unit,
    testTag: String = ""
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    BladeQuickRowContainer(
        focused = focused,
        accentColor = accent,
        onClick = onClick,
        testTag = testTag
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 34.dp)
                .padding(start = 10.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active || focused) accent else LauncherColors.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = if (focused) Color.White else LauncherColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = if (active) LauncherColors.StatusGreen else if (focused) accent else LauncherColors.TextMuted,
                maxLines = 1
            )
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
