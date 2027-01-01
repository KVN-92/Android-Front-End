package com.kvn92.arcds.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.core.system.SystemStatusSnapshot
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
import com.kvn92.arcds.ui.theme.LocalReduceMotion
import com.kvn92.arcds.viewmodel.QuickPanelLibraryContext
import com.kvn92.arcds.viewmodel.QuickSettingControl
import com.kvn92.arcds.viewmodel.QuickSettingsGridModel
import kotlin.math.roundToInt

/**
 * Bundled Library/RomM context passed to [RightQuickSettingsDrawer] so composable
 * parameter counts remain compact (well below JVM slot limits).
 */
data class QuickSettingsLibraryContext(
    val activeHub: LauncherHub = LauncherHub.LIBRARY,
    val isAvailable: Boolean = false,
    val isInDetailView: Boolean = false,
    val viewLabel: String = "",
    val densityLabel: String? = null,
    val sortLabel: String = "",
    val onStepView: (Boolean) -> Unit = {},
    val onStepDensity: (Boolean) -> Unit = {},
    val onStepSort: (Boolean) -> Unit = {},
    val themeLabel: String = "Dark",
    val onStepTheme: (Boolean) -> Unit = {}
) {
    fun toCoordinatorContext(): QuickPanelLibraryContext = QuickPanelLibraryContext(
        isAvailable = isAvailable,
        isInDetailView = isInDetailView,
        showDensityRow = densityLabel != null
    )
}

/**
 * Symmetrical full-height 35%-width curved Right Quick Settings Blade mirroring [LeftPagesMenuOverlay].
 * Uses sweeping 28dp convex left curve, neon accent rim, open hairline-divided rows, and zero boxes.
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
    modifier: Modifier = Modifier,
    libraryContext: QuickSettingsLibraryContext = QuickSettingsLibraryContext()
) {
    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val reduceMotion = LocalReduceMotion.current
    val isOled = theme.isOled
    val isLight = theme.isLight
    val animDuration = if (reduceMotion) 0 else 220
    val bladeBow = SIDE_BLADE_CURVE_BOW_DP
    val bladeShape = remember { RightCurvedGuideBladeShape(bladeBow) }
    val bladeBgTop = when {
        isOled -> Color(0xF505070C)
        isLight -> Color(0xF7F8FAFC)
        else -> Color(0xF20C111C)
    }
    val bladeBgBottom = when {
        isOled -> Color(0xF7020306)
        isLight -> Color(0xF7EEF2F8)
        else -> Color(0xF4080C15)
    }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(animDuration)),
            exit = fadeOut(tween(if (reduceMotion) 0 else 180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background((if (isLight) Color(0xFF0F172A) else Color.Black).copy(alpha = if (isLight) 0.22f else 0.48f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                    .testTag("right_quick_settings_scrim")
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(
                animationSpec = tween(animDuration, easing = FastOutSlowInEasing),
                initialOffsetX = { it }
            ),
            exit = slideOutHorizontally(
                animationSpec = tween(animDuration, easing = FastOutSlowInEasing),
                targetOffsetX = { it }
            ),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            val safeInnerInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.End)
            var dismissDragX by remember { mutableFloatStateOf(0f) }

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(SIDE_BLADE_OPEN_WIDTH_FRACTION)
                    .clip(bladeShape)
                    .background(Brush.verticalGradient(listOf(bladeBgTop, bladeBgBottom)))
                    .drawWithContent {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accent.copy(alpha = if (isLight) 0.12f else 0.18f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.72f, size.height * 0.50f),
                                radius = maxOf(size.width, size.height) * 0.72f
                            )
                        )
                        drawContent()
                        drawRightGuideBladeRim(bowDp = bladeBow, accentColor = accent, isLight = isLight)
                    }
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
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .testTag("right_quick_settings_drawer")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(safeInnerInsets)
                        .padding(start = 40.dp, end = 16.dp, top = 14.dp, bottom = 12.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "QUICK SETTINGS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp
                                ),
                                color = accent,
                                maxLines = 1
                            )
                            Text(
                                text = systemStatus.clockText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = theme.textPrimary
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
                                        systemStatus.isCharging -> Color(0xFF00C853)
                                        systemStatus.batteryPercent <= 15 -> Color(0xFFFF5252)
                                        else -> theme.textSecondary
                                    },
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "${systemStatus.batteryPercent}%",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = theme.textSecondary
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(28.dp)
                                .testTag("right_quick_settings_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close quick settings",
                                tint = theme.textSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    ConsoleHairlineDivider(modifier = Modifier.padding(vertical = 6.dp))

                    val rows = remember(
                        libraryContext.activeHub,
                        libraryContext.isAvailable,
                        libraryContext.isInDetailView,
                        libraryContext.densityLabel != null
                    ) {
                        QuickSettingsGridModel.buildRows(
                            activeHub = libraryContext.activeHub,
                            libraryContext = libraryContext.toCoordinatorContext()
                        )
                    }
                    val scrollState = rememberScrollState()
                    val rowTopOffsets = remember { mutableStateMapOf<Int, Int>() }

                    LaunchedEffect(focusedIndex, rows.size) {
                        val y = rowTopOffsets[focusedIndex] ?: return@LaunchedEffect
                        val target = (y - 56).coerceIn(0, scrollState.maxValue)
                        if (reduceMotion) scrollState.scrollTo(target) else scrollState.animateScrollTo(target)
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(scrollState)
                    ) {
                        var flatIndex = 0
                        var addedLibraryHeader = false
                        var addedSystemDivider = false

                        rows.forEach { rowControls ->
                            val control = rowControls.first()
                            val isLibraryControl = control == QuickSettingControl.VIEW_MODE ||
                                control == QuickSettingControl.VIEW_DENSITY ||
                                control == QuickSettingControl.SORT_BY
                            val isSystemControl = control == QuickSettingControl.THEME_MODE ||
                                control == QuickSettingControl.WIFI ||
                                control == QuickSettingControl.BLUETOOTH ||
                                control == QuickSettingControl.MUTE_AUDIO ||
                                control == QuickSettingControl.AUTO_BRIGHTNESS ||
                                control == QuickSettingControl.HAPTICS ||
                                control == QuickSettingControl.ANDROID_SETTINGS

                            if (isLibraryControl && !addedLibraryHeader) {
                                addedLibraryHeader = true
                                Text(
                                    text = if (libraryContext.isInDetailView) "GAME LIBRARY" else "CONSOLE MENU",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = accent.copy(alpha = 0.85f),
                                    modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 2.dp)
                                )
                            } else if (isSystemControl && !addedSystemDivider) {
                                addedSystemDivider = true
                                Text(
                                    text = "SYSTEM",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = accent.copy(alpha = 0.85f),
                                    modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 2.dp)
                                )
                            }

                            val itemIdx = flatIndex
                            val isFocused = itemIdx == focusedIndex
                            flatIndex += 1

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { coords ->
                                        rowTopOffsets[itemIdx] = coords.positionInParent().y.roundToInt()
                                    }
                            ) {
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
                                    QuickSettingControl.VIEW_MODE -> {
                                        QuickDrawerStepperRow(
                                            icon = Icons.Rounded.ViewCarousel,
                                            label = if (libraryContext.isInDetailView) "Game View" else "Console View",
                                            valueText = libraryContext.viewLabel,
                                            accent = accent,
                                            focused = isFocused,
                                            onStepBackward = { libraryContext.onStepView(false) },
                                            onStepForward = { libraryContext.onStepView(true) },
                                            testTag = "right_quick_view_mode"
                                        )
                                    }
                                    QuickSettingControl.VIEW_DENSITY -> {
                                        QuickDrawerStepperRow(
                                            icon = Icons.Rounded.GridView,
                                            label = "Density",
                                            valueText = libraryContext.densityLabel.orEmpty(),
                                            accent = accent,
                                            focused = isFocused,
                                            onStepBackward = { libraryContext.onStepDensity(false) },
                                            onStepForward = { libraryContext.onStepDensity(true) },
                                            testTag = "right_quick_view_density"
                                        )
                                    }
                                    QuickSettingControl.SORT_BY -> {
                                        QuickDrawerStepperRow(
                                            icon = Icons.AutoMirrored.Rounded.Sort,
                                            label = "Sort By",
                                            valueText = libraryContext.sortLabel,
                                            accent = accent,
                                            focused = isFocused,
                                            onStepBackward = { libraryContext.onStepSort(false) },
                                            onStepForward = { libraryContext.onStepSort(true) },
                                            testTag = "right_quick_sort_by"
                                        )
                                    }
                                    QuickSettingControl.THEME_MODE -> {
                                        QuickDrawerStepperRow(
                                            icon = Icons.Rounded.Palette,
                                            label = "Theme",
                                            valueText = libraryContext.themeLabel,
                                            accent = accent,
                                            focused = isFocused,
                                            onStepBackward = { libraryContext.onStepTheme(false) },
                                            onStepForward = { libraryContext.onStepTheme(true) },
                                            testTag = "quick_setting_stepper_theme"
                                        )
                                    }
                                    QuickSettingControl.WIFI,
                                    QuickSettingControl.BLUETOOTH,
                                    QuickSettingControl.MUTE_AUDIO,
                                    QuickSettingControl.AUTO_BRIGHTNESS,
                                    QuickSettingControl.HAPTICS,
                                    QuickSettingControl.ANDROID_SETTINGS -> {
                                        QuickDrawerCompactActionRow(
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
                                            onOpenSystemSettings = onOpenSystemSettings
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ConsoleHairlineDivider(modifier = Modifier.padding(top = 6.dp, bottom = 5.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "◄► Step • D-Pad Move",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = theme.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                        ControllerGlyph(
                            button = "B",
                            actionLabel = "Close",
                            tint = accent,
                            scale = 0.76f
                        )
                    }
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
    val theme = LocalConsoleTheme.current
    val washAlpha = if (focused) (if (theme.isLight) 0.11f else 0.16f) else 0f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (focused) {
                    Modifier.background(
                        Brush.horizontalGradient(
                            0f to accent.copy(alpha = washAlpha),
                            1f to Color.Transparent
                        )
                    )
                } else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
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
                    tint = if (focused) accent else theme.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (focused) theme.textStrong else theme.textPrimary,
                    maxLines = 1
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (focused) theme.textStrong else accent
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp),
            colors = SliderDefaults.colors(
                thumbColor = if (theme.isLight) accent else Color.White,
                activeTrackColor = accent,
                inactiveTrackColor = theme.hairlineBorder
            )
        )
        ConsoleHairlineDivider()
    }
}

@Composable
private fun QuickDrawerStepperRow(
    icon: ImageVector,
    label: String,
    valueText: String,
    accent: Color,
    focused: Boolean,
    onStepBackward: () -> Unit,
    onStepForward: () -> Unit,
    testTag: String
) {
    ConsoleOpenOptionRow(
        title = label,
        icon = icon,
        accentColor = accent,
        isFocused = focused,
        onClick = onStepForward,
        modifier = Modifier.testTag(testTag),
        trailing = {
            ConsoleValueStepper(
                valueText = valueText,
                focused = focused,
                accentColor = accent,
                onStepPrev = onStepBackward,
                onStepNext = onStepForward
            )
        }
    )
}

@Composable
private fun QuickDrawerCompactActionRow(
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
    onOpenSystemSettings: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val testTag = "right_quick_tile_${control.name.lowercase()}"
    when (control) {
        QuickSettingControl.WIFI -> ConsoleOpenOptionRow(
            title = "Wi-Fi",
            icon = Icons.Rounded.Wifi,
            accentColor = accent,
            isFocused = focused,
            onClick = onOpenWifi,
            modifier = Modifier.testTag(testTag),
            trailing = {
                ConsoleMechanicalSwitch(
                    checked = systemStatus.isWifiConnected,
                    accentColor = accent,
                    compact = true
                )
            }
        )
        QuickSettingControl.BLUETOOTH -> ConsoleOpenOptionRow(
            title = "Bluetooth",
            icon = Icons.Rounded.Bluetooth,
            accentColor = accent,
            isFocused = focused,
            onClick = onOpenBluetooth,
            modifier = Modifier.testTag(testTag),
            trailing = {
                ConsoleMechanicalSwitch(
                    checked = systemStatus.isBluetoothEnabled,
                    accentColor = accent,
                    compact = true
                )
            }
        )
        QuickSettingControl.MUTE_AUDIO -> ConsoleOpenOptionRow(
            title = "Mute",
            icon = if (systemStatus.isMediaMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
            accentColor = accent,
            isFocused = focused,
            onClick = onToggleMute,
            modifier = Modifier.testTag(testTag),
            trailing = {
                ConsoleMechanicalSwitch(
                    checked = systemStatus.isMediaMuted,
                    accentColor = accent,
                    onLabel = "MUTED",
                    offLabel = "ON",
                    compact = true
                )
            }
        )
        QuickSettingControl.AUTO_BRIGHTNESS -> ConsoleOpenOptionRow(
            title = "Auto Brightness",
            icon = Icons.Rounded.BrightnessAuto,
            accentColor = accent,
            isFocused = focused,
            onClick = onToggleAutoBrightness,
            modifier = Modifier.testTag(testTag),
            trailing = {
                ConsoleMechanicalSwitch(
                    checked = systemStatus.isAutoBrightnessEnabled,
                    accentColor = accent,
                    onLabel = "AUTO",
                    offLabel = "MAN",
                    compact = true
                )
            }
        )
        QuickSettingControl.HAPTICS -> ConsoleOpenOptionRow(
            title = "Haptics",
            icon = Icons.Rounded.Vibration,
            accentColor = accent,
            isFocused = focused,
            onClick = onToggleHaptics,
            modifier = Modifier.testTag(testTag),
            trailing = {
                ConsoleMechanicalSwitch(
                    checked = hapticsEnabled,
                    accentColor = accent,
                    compact = true
                )
            }
        )
        QuickSettingControl.ANDROID_SETTINGS -> ConsoleOpenOptionRow(
            title = "Android Settings",
            icon = Icons.Rounded.Settings,
            accentColor = accent,
            isFocused = focused,
            onClick = onOpenSystemSettings,
            showDivider = false,
            modifier = Modifier.testTag(testTag),
            trailing = {
                Text(
                    text = "Open ›",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (focused) accent else theme.textSecondary
                )
            }
        )
        else -> return
    }
}
