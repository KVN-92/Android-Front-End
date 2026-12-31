package com.kvn92.arcds.ui.components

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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.material3.HorizontalDivider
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
import com.kvn92.arcds.data.model.ConsoleThemePack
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
 * Flush full-height Right Quick Settings Drawer opened via START (Screen 1 only).
 * Edge-to-edge top, right, and bottom with a crisp 1.dp left vertical divider over
 * frosted obsidian glass — zero floating box margins or rounded outer card borders.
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
    val animDuration = if (reduceMotion) 0 else 240

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(animDuration)),
            exit = fadeOut(tween(if (reduceMotion) 0 else 190))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(theme.scrim)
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
            ) + fadeIn(tween(animDuration)),
            exit = slideOutHorizontally(
                animationSpec = tween(if (reduceMotion) 0 else 210, easing = FastOutSlowInEasing),
                targetOffsetX = { it }
            ) + fadeOut(tween(if (reduceMotion) 0 else 170)),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            // Insets applied INSIDE the edge-to-edge glass panel so backdrop fills under bars/cutouts.
            val safeInnerInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.End)
            val panelBrush = Brush.horizontalGradient(
                colors = listOf(theme.drawerPanelStart, theme.drawerPanelEnd)
            )
            var dismissDragX by remember { mutableFloatStateOf(0f) }

            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.35f)
                    .widthIn(min = 268.dp, max = 348.dp)
                    .background(panelBrush)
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
                    .testTag("right_quick_settings_drawer")
            ) {
                // Single crisp vertical divider edge on the left side only (no floating box border).
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.16f),
                                    accent.copy(alpha = 0.50f),
                                    accent.copy(alpha = 0.16f)
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .windowInsetsPadding(safeInnerInsets)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    // Compact vitals header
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
                                text = "QUICK",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.4.sp
                                ),
                                color = accent
                            )
                            Text(
                                text = systemStatus.clockText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = LauncherColors.TextPrimary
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
                                    modifier = Modifier.size(13.dp)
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

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(30.dp)
                                .testTag("right_quick_settings_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close quick settings",
                                tint = LauncherColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    HorizontalDivider(
                        color = theme.hairlineBorder,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )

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
                        val target = (y - 64).coerceIn(0, scrollState.maxValue)
                        if (reduceMotion) scrollState.scrollTo(target) else scrollState.animateScrollTo(target)
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(scrollState),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                HorizontalDivider(
                                    color = theme.hairlineBorder,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                                Text(
                                    text = if (libraryContext.isInDetailView) "GAME LIBRARY" else "CONSOLE MENU",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = LauncherColors.TextMuted,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            } else if (isSystemControl && !addedSystemDivider) {
                                addedSystemDivider = true
                                HorizontalDivider(
                                    color = theme.hairlineBorder,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                                Text(
                                    text = "SYSTEM",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = LauncherColors.TextMuted,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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

                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.padding(top = 6.dp, bottom = 5.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "D-Pad / ◄► Step",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = LauncherColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        ControllerGlyph(
                            button = "B",
                            actionLabel = "Close",
                            tint = accent,
                            scale = 0.78f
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
    val shape = RoundedCornerShape(6.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (focused) accent.copy(alpha = 0.16f) else LocalConsoleTheme.current.subtleFillColor())
            .border(
                width = if (focused) 1.2.dp else 0.5.dp,
                color = if (focused) accent else LocalConsoleTheme.current.hairlineBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (focused) LocalConsoleTheme.current.textStrong else accent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = LauncherColors.TextPrimary,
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
                color = if (focused) LocalConsoleTheme.current.textStrong else accent
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp),
            colors = SliderDefaults.colors(
                thumbColor = if (LocalConsoleTheme.current.isLight) accent else Color.White,
                activeTrackColor = accent,
                inactiveTrackColor = LocalConsoleTheme.current.hairlineBorder
            )
        )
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
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(shape)
            .background(if (focused) accent.copy(alpha = 0.18f) else LocalConsoleTheme.current.subtleFillColor())
            .border(
                width = if (focused) 1.2.dp else 0.5.dp,
                color = if (focused) accent else LocalConsoleTheme.current.hairlineBorder,
                shape = shape
            )
            .clickable(onClick = onStepForward)
            .padding(start = 9.dp, end = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (focused) LocalConsoleTheme.current.textStrong else LauncherColors.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = LauncherColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "Previous $label",
                tint = if (focused) LocalConsoleTheme.current.textStrong else LauncherColors.TextMuted,
                modifier = Modifier
                    .size(20.dp)
                    .clip(ConsolePlateShapes.Badge)
                    .clickable(onClick = onStepBackward)
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                ),
                color = if (focused) LocalConsoleTheme.current.textStrong else accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 94.dp)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Next $label",
                tint = if (focused) LocalConsoleTheme.current.textStrong else LauncherColors.TextMuted,
                modifier = Modifier
                    .size(20.dp)
                    .clip(ConsolePlateShapes.Badge)
                    .clickable(onClick = onStepForward)
            )
        }
    }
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
    val meta = when (control) {
        QuickSettingControl.WIFI -> QuickActionMeta(
            icon = Icons.Rounded.Wifi,
            title = "Wi-Fi",
            status = if (systemStatus.isWifiConnected) "ON" else "OFF",
            active = systemStatus.isWifiConnected,
            onClick = onOpenWifi
        )
        QuickSettingControl.BLUETOOTH -> QuickActionMeta(
            icon = Icons.Rounded.Bluetooth,
            title = "Bluetooth",
            status = if (systemStatus.isBluetoothEnabled) "ON" else "OFF",
            active = systemStatus.isBluetoothEnabled,
            onClick = onOpenBluetooth
        )
        QuickSettingControl.MUTE_AUDIO -> QuickActionMeta(
            icon = if (systemStatus.isMediaMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
            title = "Mute",
            status = if (systemStatus.isMediaMuted) "MUTED" else "ACTIVE",
            active = systemStatus.isMediaMuted,
            onClick = onToggleMute
        )
        QuickSettingControl.AUTO_BRIGHTNESS -> QuickActionMeta(
            icon = Icons.Rounded.BrightnessAuto,
            title = "Auto Brightness",
            status = if (systemStatus.isAutoBrightnessEnabled) "AUTO" else "MANUAL",
            active = systemStatus.isAutoBrightnessEnabled,
            onClick = onToggleAutoBrightness
        )
        QuickSettingControl.HAPTICS -> QuickActionMeta(
            icon = Icons.Rounded.Vibration,
            title = "Haptics",
            status = if (hapticsEnabled) "ON" else "OFF",
            active = hapticsEnabled,
            onClick = onToggleHaptics
        )
        QuickSettingControl.ANDROID_SETTINGS -> QuickActionMeta(
            icon = Icons.Rounded.Settings,
            title = "Android Settings",
            status = "OPEN",
            active = false,
            onClick = onOpenSystemSettings
        )
        else -> return
    }

    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(35.dp)
            .clip(shape)
            .background(
                when {
                    focused -> accent.copy(alpha = 0.18f)
                    meta.active -> accent.copy(alpha = 0.08f)
                    else -> LocalConsoleTheme.current.subtleFillColor()
                }
            )
            .border(
                width = if (focused) 1.2.dp else 0.5.dp,
                color = if (focused) accent else LocalConsoleTheme.current.hairlineBorder,
                shape = shape
            )
            .clickable(onClick = meta.onClick)
            .padding(horizontal = 9.dp)
            .testTag("right_quick_tile_${control.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = meta.icon,
                contentDescription = meta.title,
                tint = if (focused || meta.active) LocalConsoleTheme.current.textStrong else LauncherColors.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = meta.title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = LauncherColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .clip(ConsolePlateShapes.Badge)
                .background(
                    when {
                        meta.active -> accent.copy(alpha = 0.24f)
                        focused -> LocalConsoleTheme.current.hairlineBorder
                        else -> LocalConsoleTheme.current.subtleFillColor()
                    }
                )
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = meta.status,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    letterSpacing = 0.6.sp
                ),
                color = if (meta.active || focused) LocalConsoleTheme.current.textStrong else LauncherColors.TextMuted
            )
        }
    }
}

private data class QuickActionMeta(
    val icon: ImageVector,
    val title: String,
    val status: String,
    val active: Boolean,
    val onClick: () -> Unit
)
