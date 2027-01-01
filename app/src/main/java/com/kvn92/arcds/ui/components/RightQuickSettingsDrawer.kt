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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.rounded.BugReport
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
import androidx.compose.ui.draw.shadow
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
    val onStepTheme: (Boolean) -> Unit = {},
    val showDevAllConsolesToggle: Boolean = false,
    val devShowAllConsolesEnabled: Boolean = false,
    val onToggleDevShowAllConsoles: () -> Unit = {}
) {
    fun toCoordinatorContext(): QuickPanelLibraryContext = QuickPanelLibraryContext(
        isAvailable = isAvailable,
        isInDetailView = isInDetailView,
        showDensityRow = densityLabel != null,
        showDevAllConsolesToggle = showDevAllConsolesToggle
    )
}

/**
 * Floating rounded 34%-width frosted curved Right Quick Settings panel pairing with [LeftPagesMenuOverlay].
 * Uses pill toggle switches, chevron value steppers, inline focus descriptions, and hairline dividers.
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
    val animDuration = if (reduceMotion) 0 else 220
    val bladeShape = remember { FloatingRightCurvedBladeShape() }
    val tokens = remember(theme.themePack, accent) {
        FrostedBladeVisualTokens.forTheme(theme, accent)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val verticalInsetDp = (maxHeight * RIGHT_FLOATING_BLADE_VERTICAL_INSET_FRAC).coerceIn(14.dp, 40.dp)

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(animDuration)),
            exit = fadeOut(tween(if (reduceMotion) 0 else 180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tokens.scrimColor.copy(alpha = tokens.scrimAlpha))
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
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(vertical = verticalInsetDp)
        ) {
            val safeInnerInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.End)
            var dismissDragX by remember { mutableFloatStateOf(0f) }

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(SIDE_BLADE_OPEN_WIDTH_FRACTION)
                    .widthIn(min = SIDE_BLADE_MIN_WIDTH_DP)
                    .shadow(
                        elevation = 16.dp,
                        shape = bladeShape,
                        ambientColor = tokens.scrimColor.copy(alpha = tokens.ambientShadowAlpha),
                        spotColor = tokens.scrimColor.copy(alpha = tokens.ambientShadowAlpha)
                    )
                    .clip(bladeShape)
                    .background(Brush.verticalGradient(listOf(tokens.fillTop, tokens.fillBottom)))
                    .drawWithContent {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(tokens.outerGlow, Color.Transparent),
                                center = Offset(size.width * 0.72f, size.height * 0.50f),
                                radius = maxOf(size.width, size.height) * 0.72f
                            )
                        )
                        drawContent()
                        drawFloatingRightBladeRim(tokens = tokens, accentColor = accent)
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
                        .padding(start = 26.dp, end = 16.dp, top = 14.dp, bottom = 12.dp)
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
                                color = if (tokens.isLight) theme.textSecondary else accent,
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

                    ConsoleHairlineDivider(
                        modifier = Modifier.padding(vertical = 6.dp),
                        color = tokens.dividerColor
                    )

                    val rows = remember(
                        libraryContext.activeHub,
                        libraryContext.isAvailable,
                        libraryContext.isInDetailView,
                        libraryContext.densityLabel != null,
                        libraryContext.showDevAllConsolesToggle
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
                                control == QuickSettingControl.DEV_SHOW_ALL_CONSOLES ||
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
                                    color = theme.textMuted,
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
                                    color = theme.textMuted,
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
                                            dividerColor = tokens.dividerColor,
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
                                            dividerColor = tokens.dividerColor,
                                            onValueChange = onVolumeChange,
                                            onClick = onToggleMute,
                                            testTag = "right_quick_volume_slider"
                                        )
                                    }
                                    QuickSettingControl.VIEW_MODE -> {
                                        QuickDrawerStepperRow(
                                            icon = Icons.Rounded.ViewCarousel,
                                            label = if (libraryContext.isInDetailView) "Game View" else "Console View",
                                            description = "Switch between Carousel, Grid, and List layouts",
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
                                            description = "Adjust card size and row density on screen",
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
                                            description = "Change sorting order for the current list",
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
                                            description = "Cycle between OLED, Dark, and Light appearances",
                                            valueText = libraryContext.themeLabel,
                                            accent = accent,
                                            focused = isFocused,
                                            onStepBackward = { libraryContext.onStepTheme(false) },
                                            onStepForward = { libraryContext.onStepTheme(true) },
                                            testTag = "quick_setting_stepper_theme"
                                        )
                                    }
                                    QuickSettingControl.DEV_SHOW_ALL_CONSOLES,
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
                                            devShowAllConsolesEnabled = libraryContext.devShowAllConsolesEnabled,
                                            onToggleDevShowAllConsoles = libraryContext.onToggleDevShowAllConsoles,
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

                    ConsoleHairlineDivider(
                        modifier = Modifier.padding(top = 6.dp, bottom = 5.dp),
                        color = tokens.dividerColor
                    )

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
    dividerColor: Color,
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
        ConsoleHairlineDivider(color = dividerColor)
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
    testTag: String,
    description: String? = null
) {
    ConsoleOpenOptionRow(
        title = label,
        description = description,
        icon = icon,
        accentColor = accent,
        isFocused = focused,
        onClick = onStepForward,
        modifier = Modifier.testTag(testTag),
        trailing = {
            ConsoleChevronStepper(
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
    devShowAllConsolesEnabled: Boolean,
    onToggleDevShowAllConsoles: () -> Unit,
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
        QuickSettingControl.DEV_SHOW_ALL_CONSOLES -> ConsoleOpenOptionRow(
            title = "Show All Consoles (Testing)",
            description = "Display all 55 built-in console folders to inspect artwork and logos",
            icon = Icons.Rounded.BugReport,
            accentColor = accent,
            isFocused = focused,
            onClick = onToggleDevShowAllConsoles,
            modifier = Modifier.testTag(testTag),
            trailing = {
                ConsolePillSwitch(
                    checked = devShowAllConsolesEnabled,
                    accentColor = accent
                )
            }
        )
        QuickSettingControl.WIFI -> ConsoleOpenOptionRow(
            title = "Wi-Fi",
            description = "Open wireless network settings",
            icon = Icons.Rounded.Wifi,
            accentColor = accent,
            isFocused = focused,
            onClick = onOpenWifi,
            modifier = Modifier.testTag(testTag),
            trailing = {
                ConsolePillSwitch(
                    checked = systemStatus.isWifiConnected,
                    accentColor = accent
                )
            }
        )
        QuickSettingControl.BLUETOOTH -> ConsoleOpenOptionRow(
            title = "Bluetooth",
            description = "Manage wireless controllers and audio devices",
            icon = Icons.Rounded.Bluetooth,
            accentColor = accent,
            isFocused = focused,
            onClick = onOpenBluetooth,
            modifier = Modifier.testTag(testTag),
            trailing = {
                ConsolePillSwitch(
                    checked = systemStatus.isBluetoothEnabled,
                    accentColor = accent
                )
            }
        )
        QuickSettingControl.MUTE_AUDIO -> ConsoleOpenOptionRow(
            title = "Mute",
            description = "Silence media and launcher sound effects",
            icon = if (systemStatus.isMediaMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
            accentColor = accent,
            isFocused = focused,
            onClick = onToggleMute,
            modifier = Modifier.testTag(testTag),
            trailing = {
                ConsolePillSwitch(
                    checked = systemStatus.isMediaMuted,
                    accentColor = accent
                )
            }
        )
        QuickSettingControl.AUTO_BRIGHTNESS -> ConsoleOpenOptionRow(
            title = "Auto Brightness",
            description = "Adjust display brightness from ambient light",
            icon = Icons.Rounded.BrightnessAuto,
            accentColor = accent,
            isFocused = focused,
            onClick = onToggleAutoBrightness,
            modifier = Modifier.testTag(testTag),
            trailing = {
                ConsolePillSwitch(
                    checked = systemStatus.isAutoBrightnessEnabled,
                    accentColor = accent
                )
            }
        )
        QuickSettingControl.HAPTICS -> ConsoleOpenOptionRow(
            title = "Haptics",
            description = "Tactile feedback on navigation and detents",
            icon = Icons.Rounded.Vibration,
            accentColor = accent,
            isFocused = focused,
            onClick = onToggleHaptics,
            modifier = Modifier.testTag(testTag),
            trailing = {
                ConsolePillSwitch(
                    checked = hapticsEnabled,
                    accentColor = accent
                )
            }
        )
        QuickSettingControl.ANDROID_SETTINGS -> ConsoleOpenOptionRow(
            title = "Android Settings",
            description = "Open device system settings",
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
