package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.core.system.SystemStatusSnapshot
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import com.kvn92.androidfrontend.viewmodel.QuickSettingControl
import com.kvn92.androidfrontend.viewmodel.QuickSettingsGridModel
import kotlin.math.roundToInt

/**
 * Floating Right-Side Quick Settings Drawer opened via START (Screen 1 only).
 * ~36% floating frosted glass card over a 45% tap-to-close dark scrim with
 * compact vitals strip, Brightness & Volume sliders, and 2x3 essential tiles.
 */
@Composable
fun RightQuickSettingsDrawer(
    visible: Boolean,
    focusedIndex: Int,
    systemStatus: SystemStatusSnapshot,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleAutoBrightness: () -> Unit,
    onToggleHaptics: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onRequestBrightnessPermission: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onOpenSystemSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val reduceMotion = LocalReduceMotion.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val animDuration = if (reduceMotion) 0 else 280

    Box(modifier = modifier.fillMaxSize()) {
        // 45% soft dark tap-to-close scrim
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(animDuration)),
            exit = fadeOut(tween(if (reduceMotion) 0 else 220))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                    .testTag("right_quick_settings_scrim")
            )
        }

        // Right-edge floating frosted glass drawer
        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(
                animationSpec = tween(animDuration, easing = FastOutSlowInEasing),
                initialOffsetX = { it }
            ) + fadeIn(tween(animDuration)),
            exit = slideOutHorizontally(
                animationSpec = tween(if (reduceMotion) 0 else 230, easing = FastOutSlowInEasing),
                targetOffsetX = { it }
            ) + fadeOut(tween(if (reduceMotion) 0 else 190)),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            val safeInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.End)
            val cardShape = RoundedCornerShape(22.dp)
            val cardBrush = Brush.verticalGradient(
                colors = if (isOled) {
                    listOf(
                        Color(0xFF060A12).copy(alpha = 0.96f),
                        Color(0xFF0B1220).copy(alpha = 0.95f)
                    )
                } else {
                    listOf(
                        theme.glassSurfaceStrong.copy(alpha = 0.96f),
                        theme.glassSurface.copy(alpha = 0.93f)
                    )
                }
            )
            var dismissDragX by remember { mutableFloatStateOf(0f) }

            Column(
                modifier = Modifier
                    .windowInsetsPadding(safeInsets)
                    .padding(12.dp)
                    .fillMaxHeight()
                    .fillMaxWidth(0.36f)
                    .widthIn(min = 270.dp, max = 360.dp)
                    .shadow(
                        elevation = 24.dp,
                        shape = cardShape,
                        ambientColor = accent.copy(alpha = 0.25f),
                        spotColor = Color.Black.copy(alpha = 0.72f)
                    )
                    .clip(cardShape)
                    .background(cardBrush)
                    .border(1.dp, accent.copy(alpha = 0.34f), cardShape)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { dismissDragX = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                dismissDragX += dragAmount
                                if (dismissDragX > 64f) {
                                    dismissDragX = -9999f
                                    onDismiss()
                                }
                            }
                        )
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("right_quick_settings_drawer")
            ) {
                // Header: Compact vitals strip + Close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "QUICK SETTINGS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp
                            ),
                            color = accent
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = systemStatus.clockText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = LauncherColors.TextPrimary
                            )
                            Icon(
                                imageVector = Icons.Rounded.Wifi,
                                contentDescription = if (systemStatus.isWifiConnected) "Wi-Fi connected" else "Wi-Fi disconnected",
                                tint = if (systemStatus.isWifiConnected) accent else LauncherColors.TextMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Icon(
                                imageVector = Icons.Rounded.Bluetooth,
                                contentDescription = if (systemStatus.isBluetoothEnabled) "Bluetooth on" else "Bluetooth off",
                                tint = if (systemStatus.isBluetoothEnabled) accent else LauncherColors.TextMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = if (systemStatus.isCharging) {
                                        Icons.Rounded.BatteryChargingFull
                                    } else {
                                        Icons.Rounded.BatteryStd
                                    },
                                    contentDescription = "Battery ${systemStatus.batteryPercent}%",
                                    tint = when {
                                        systemStatus.isCharging -> Color(0xFF34D399)
                                        systemStatus.batteryPercent <= 15 -> Color(0xFFFB7185)
                                        else -> LauncherColors.TextSecondary
                                    },
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${systemStatus.batteryPercent}%",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = LauncherColors.TextSecondary
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("right_quick_settings_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close quick settings",
                            tint = LauncherColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Scrollable body: 2 Sliders + 2x3 Essential Tiles
                val rows = remember { QuickSettingsGridModel.buildRows() }
                val scrollState = rememberScrollState()
                var flatIndex = 0

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    rows.forEach { rowControls ->
                        if (rowControls.size == 1) {
                            val control = rowControls.first()
                            val isFocused = flatIndex == focusedIndex
                            flatIndex += 1
                            when (control) {
                                QuickSettingControl.BRIGHTNESS_SLIDER -> {
                                    val pct = (systemStatus.brightnessFraction * 100f).roundToInt().coerceIn(0, 100)
                                    QuickDrawerSliderRow(
                                        icon = Icons.Rounded.BrightnessMedium,
                                        label = "Brightness",
                                        valueText = if (!systemStatus.canWriteSystemSettings) "Tap A" else "$pct%",
                                        value = ((systemStatus.brightnessFraction - 0.05f) / 0.95f).coerceIn(0f, 1f),
                                        accent = LauncherColors.AccentAmber,
                                        focused = isFocused,
                                        onValueChange = { frac -> onBrightnessChange(0.05f + frac * 0.95f) },
                                        onClick = {
                                            if (!systemStatus.canWriteSystemSettings) {
                                                onRequestBrightnessPermission()
                                            }
                                        },
                                        testTag = "right_quick_brightness_slider"
                                    )
                                }
                                QuickSettingControl.VOLUME_SLIDER -> {
                                    val volPct = (systemStatus.mediaVolumeFraction * 100f).roundToInt().coerceIn(0, 100)
                                    QuickDrawerSliderRow(
                                        icon = if (systemStatus.isMediaMuted) {
                                            Icons.AutoMirrored.Rounded.VolumeOff
                                        } else {
                                            Icons.AutoMirrored.Rounded.VolumeUp
                                        },
                                        label = "Volume",
                                        valueText = if (systemStatus.isMediaMuted) "Muted" else "$volPct%",
                                        value = systemStatus.mediaVolumeFraction.coerceIn(0f, 1f),
                                        accent = if (systemStatus.isMediaMuted) LauncherColors.AccentAmber else accent,
                                        focused = isFocused,
                                        onValueChange = onVolumeChange,
                                        onClick = onToggleMute,
                                        testTag = "right_quick_volume_slider"
                                    )
                                }
                                else -> Unit
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowControls.forEach { control ->
                                    val isFocused = flatIndex == focusedIndex
                                    flatIndex += 1
                                    QuickDrawerTile(
                                        control = control,
                                        focused = isFocused,
                                        accent = accent,
                                        systemStatus = systemStatus,
                                        hapticsEnabled = hapticsEnabled,
                                        onOpenWifi = onOpenWifi,
                                        onOpenBluetooth = onOpenBluetooth,
                                        onToggleMute = onToggleMute,
                                        onToggleAutoBrightness = onToggleAutoBrightness,
                                        onToggleHaptics = onToggleHaptics,
                                        onOpenSystemSettings = onOpenSystemSettings,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Subtle controller legend footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "R-Stick: Bright / Vol",
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    ControllerGlyph(
                        button = "B",
                        actionLabel = "Close",
                        tint = accent,
                        scale = 0.80f
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickDrawerSliderRow(
    icon: ImageVector,
    label: String,
    valueText: String,
    value: Float,
    accent: Color,
    focused: Boolean,
    onValueChange: (Float) -> Unit,
    onClick: () -> Unit,
    testTag: String
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (focused) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f)
            )
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = if (focused) accent else Color.White.copy(alpha = 0.08f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (focused) Color.White else accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = LauncherColors.TextPrimary
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (focused) Color.White else accent
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = accent,
                inactiveTrackColor = Color.White.copy(alpha = 0.16f)
            )
        )
    }
}

@Composable
private fun QuickDrawerTile(
    control: QuickSettingControl,
    focused: Boolean,
    accent: Color,
    systemStatus: SystemStatusSnapshot,
    hapticsEnabled: Boolean,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleAutoBrightness: () -> Unit,
    onToggleHaptics: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (icon, title, subtitle, isActive, onClick) = when (control) {
        QuickSettingControl.WIFI -> QuickTileMeta(
            icon = Icons.Rounded.Wifi,
            title = "Wi-Fi",
            subtitle = if (systemStatus.isWifiConnected) "Connected" else "Off",
            active = systemStatus.isWifiConnected,
            onClick = onOpenWifi
        )
        QuickSettingControl.BLUETOOTH -> QuickTileMeta(
            icon = Icons.Rounded.Bluetooth,
            title = "Bluetooth",
            subtitle = if (systemStatus.isBluetoothEnabled) "On" else "Off",
            active = systemStatus.isBluetoothEnabled,
            onClick = onOpenBluetooth
        )
        QuickSettingControl.MUTE_AUDIO -> QuickTileMeta(
            icon = if (systemStatus.isMediaMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
            title = "Mute",
            subtitle = if (systemStatus.isMediaMuted) "Muted" else "Active",
            active = systemStatus.isMediaMuted,
            onClick = onToggleMute
        )
        QuickSettingControl.AUTO_BRIGHTNESS -> QuickTileMeta(
            icon = Icons.Rounded.BrightnessAuto,
            title = "Auto Bright",
            subtitle = if (systemStatus.isAutoBrightnessEnabled) "Auto" else "Manual",
            active = systemStatus.isAutoBrightnessEnabled,
            onClick = onToggleAutoBrightness
        )
        QuickSettingControl.HAPTICS -> QuickTileMeta(
            icon = Icons.Rounded.Vibration,
            title = "Haptics",
            subtitle = if (hapticsEnabled) "On" else "Muted",
            active = hapticsEnabled,
            onClick = onToggleHaptics
        )
        QuickSettingControl.ANDROID_SETTINGS -> QuickTileMeta(
            icon = Icons.Rounded.Settings,
            title = "Android",
            subtitle = "System",
            active = false,
            onClick = onOpenSystemSettings
        )
        QuickSettingControl.BRIGHTNESS_SLIDER,
        QuickSettingControl.VOLUME_SLIDER -> return
    }

    val shape = RoundedCornerShape(14.dp)
    val bgColor = when {
        focused -> accent.copy(alpha = 0.24f)
        isActive -> accent.copy(alpha = 0.12f)
        else -> Color.White.copy(alpha = 0.05f)
    }
    val borderColor = when {
        focused -> accent
        isActive -> accent.copy(alpha = 0.42f)
        else -> Color.White.copy(alpha = 0.09f)
    }

    Column(
        modifier = modifier
            .heightIn(min = 66.dp)
            .clip(shape)
            .background(bgColor)
            .border(width = if (focused) 1.5.dp else 1.dp, color = borderColor, shape = shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .testTag("right_quick_tile_${control.name.lowercase()}"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (focused || isActive) Color.White else LauncherColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            if (isActive) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = LauncherColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = if (isActive) accent else LauncherColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private data class QuickTileMeta(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val active: Boolean,
    val onClick: () -> Unit
)
