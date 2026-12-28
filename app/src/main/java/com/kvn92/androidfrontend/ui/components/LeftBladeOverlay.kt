package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kvn92.androidfrontend.R
import com.kvn92.androidfrontend.core.system.SystemStatusSnapshot
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LeftBladeTab
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LauncherMenuTypography
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import com.kvn92.androidfrontend.viewmodel.AppsFilter
import com.kvn92.androidfrontend.viewmodel.QuickSettingControl
import com.kvn92.androidfrontend.viewmodel.QuickSettingsGridModel

/**
 * Sleek convex Xbox 360–inspired curved blade outline along the right spine edge
 * (and optional gentle left edge when Quick Settings glides over Pages).
 */
internal class XboxCurvedBladeShape(
    private val rightCurveDepthDp: Dp = 14.dp,
    private val leftCurveDepthDp: Dp = 0.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val rc = with(density) { rightCurveDepthDp.toPx() }.coerceAtMost(size.width * 0.14f)
        val lc = with(density) { leftCurveDepthDp.toPx() }.coerceAtMost(size.width * 0.14f)
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width - rc, 0f)
            quadraticTo(size.width + rc * 0.35f, size.height * 0.5f, size.width - rc, size.height)
            lineTo(0f, size.height)
            if (lc > 0.5f) {
                quadraticTo(lc * 0.9f, size.height * 0.5f, 0f, 0f)
            } else {
                close()
            }
        }
        return Outline.Generic(path)
    }
}

/**
 * Xbox 360–inspired split-edge overlapping Left Blade (44% screen width, zero top tab bar,
 * zero pill boxes):
 * - Pages active: Pages sits in front with a glowing curved right spine; Quick Settings peeks
 *   out on the right with vertical label + RT glyph.
 * - Quick Settings active: Quick Settings glides over top, tucking Pages into a slim left spine
 *   with vertical label + LT glyph.
 * - Shared app logo/name + status vitals header on both blades.
 * - Bold enlarged Pages list (~18sp -> ~21sp focused).
 * - Quick Settings with Brightness & Volume sliders first, then illuminated 2-column toggle grid.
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
    onToggleMute: () -> Unit = {},
    onToggleAutoBrightness: () -> Unit = {},
    onToggleHaptics: () -> Unit = {},
    onToggleMenuSounds: () -> Unit = {},
    onToggleSwapScreens: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onBrightnessChange: (Float) -> Unit,
    onRequestBrightnessPermission: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onOpenSystemSettings: () -> Unit,
    onToggleAppsFilter: () -> Unit,
    modifier: Modifier = Modifier,
    hapticsEnabled: Boolean = true,
    menuSoundsEnabled: Boolean = true,
    swapDisplays: Boolean = false,
    hasDualScreen: Boolean = false,
    activeDownloadsCount: Int = 0,
    permissionsMissingCount: Int = 0,
    hasAppUpdateAvailable: Boolean = false,
    showClockAndBattery: Boolean = true,
    showTouchCloseButton: Boolean = false
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK

    val slideProgress by animateFloatAsState(
        targetValue = if (activeTab == LeftBladeTab.QUICK_SETTINGS) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else 200,
            easing = FastOutSlowInEasing
        ),
        label = "xboxBladeOverlapProgress"
    )

    val pagesSurfaceBrush = remember(theme.glassSurfaceStrong, isOled) {
        if (isOled) {
            Brush.horizontalGradient(
                0.0f to Color(0xFA000000),
                0.78f to Color(0xF504060B),
                1.0f to Color(0xF20A101B)
            )
        } else {
            Brush.horizontalGradient(
                listOf(
                    theme.glassSurfaceStrong.copy(alpha = 0.96f),
                    theme.glassSurfaceStrong.copy(alpha = 0.88f)
                )
            )
        }
    }
    val quickSurfaceBrush = remember(theme.glassSurfaceStrong, isOled) {
        if (isOled) {
            Brush.horizontalGradient(
                0.0f to Color(0xFA020408),
                0.78f to Color(0xF5060912),
                1.0f to Color(0xF20B1220)
            )
        } else {
            Brush.horizontalGradient(
                listOf(
                    theme.glassSurfaceStrong.copy(alpha = 0.96f),
                    theme.glassSurfaceStrong.copy(alpha = 0.88f)
                )
            )
        }
    }

    val rightCurveDepth = 24.dp
    val leftCurveDepth = 16.dp
    val rightCurveShape = remember { XboxCurvedBladeShape(rightCurveDepthDp = rightCurveDepth) }
    val quickCurveShape = remember { XboxCurvedBladeShape(rightCurveDepthDp = rightCurveDepth, leftCurveDepthDp = leftCurveDepth) }
    val pagesEdgeAccent = ConsolePlatformPalette.forHub(activeHub).primaryAccent
    val quickEdgeAccent = LauncherColors.FocusCyan

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth(if (hasDualScreen) 0.42f else 0.48f)
            .fillMaxHeight()
            .graphicsLayer { clip = true }
            .consoleClickable { /* trap clicks behind blade */ }
            .pointerInput(activeTab, hasDualScreen) {
                var dragAccum = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                    onDragEnd = {
                        if (dragAccum > 52f && !hasDualScreen) {
                            if (activeTab == LeftBladeTab.PAGES) {
                                onSelectTab(LeftBladeTab.QUICK_SETTINGS)
                            }
                        } else if (dragAccum < -52f) {
                            if (!hasDualScreen && activeTab == LeftBladeTab.QUICK_SETTINGS) {
                                onSelectTab(LeftBladeTab.PAGES)
                            } else {
                                onDismiss()
                            }
                        }
                    }
                )
            }
            .testTag("left_blade_overlapping_stack")
    ) {
        if (hasDualScreen) {
            // Dual Screen mode: Pages Blade owns Top Screen; Quick Settings expands full-width on Screen 2.
            val topPagesFocused = activeTab == LeftBladeTab.PAGES
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(rightCurveShape)
                    .background(pagesSurfaceBrush)
                    .drawWithContent {
                        drawContent()
                        val rcPx = rightCurveDepth.toPx()
                        drawRightCurvedHighlight(
                            curveDepthPx = rcPx,
                            color = pagesEdgeAccent.copy(alpha = if (topPagesFocused) 0.40f else 0.16f),
                            strokeWidthPx = 6.dp.toPx()
                        )
                        drawRightCurvedHighlight(
                            curveDepthPx = rcPx,
                            color = pagesEdgeAccent.copy(alpha = if (topPagesFocused) 0.94f else 0.42f),
                            strokeWidthPx = (if (topPagesFocused) 1.9.dp else 1.15.dp).toPx()
                        )
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start))
                        .padding(start = 20.dp, end = 28.dp, top = 16.dp, bottom = 14.dp)
                        .graphicsLayer { alpha = if (topPagesFocused) 1f else 0.62f },
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BladeVitalsHeader(
                        bladeTitle = "PAGES",
                        systemStatus = systemStatus,
                        accent = pagesEdgeAccent,
                        showClockAndBattery = showClockAndBattery,
                        showTouchCloseButton = showTouchCloseButton,
                        onDismiss = onDismiss
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        pagesEdgeAccent.copy(alpha = 0.52f),
                                        theme.glassBorder.copy(alpha = 0.32f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    PagesBladeContent(
                        activeHub = activeHub,
                        focusedIndex = if (topPagesFocused) pageFocusedIndex else -1,
                        activeDownloadsCount = activeDownloadsCount,
                        permissionsMissingCount = permissionsMissingCount,
                        hasAppUpdateAvailable = hasAppUpdateAvailable,
                        onSelectHub = onSelectHub,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ConsolePlateShapes.Chip)
                            .background(
                                if (!topPagesFocused) quickEdgeAccent.copy(alpha = 0.22f)
                                else Color.White.copy(alpha = 0.05f)
                            )
                            .border(
                                1.dp,
                                if (!topPagesFocused) quickEdgeAccent.copy(alpha = 0.72f)
                                else theme.glassBorder.copy(alpha = 0.40f),
                                ConsolePlateShapes.Chip
                            )
                            .consoleClickable {
                                onSelectTab(
                                    if (topPagesFocused) LeftBladeTab.QUICK_SETTINGS else LeftBladeTab.PAGES
                                )
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag("left_blade_dual_quick_hint"),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ControllerGlyph(
                            button = if (topPagesFocused) "RT" else "LT",
                            tint = quickEdgeAccent,
                            scale = 0.82f
                        )
                        Text(
                            text = if (topPagesFocused) "Quick Settings on Bottom (→)" else "Quick Settings Active on Bottom",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp
                            ),
                            color = if (!topPagesFocused) quickEdgeAccent else LauncherColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            return@BoxWithConstraints
        }

        val spineWidth = 44.dp
        val bladeWidth = (maxWidth - spineWidth).coerceAtLeast(240.dp)
        val bladeWidthPx = with(density) { bladeWidth.toPx() }

        // QUICK SETTINGS BLADE (tucked right at progress=0, glides left over top of Pages at progress=1)
        Box(
            modifier = Modifier
                .zIndex(if (activeTab == LeftBladeTab.QUICK_SETTINGS) 2f else 1f)
                .width(bladeWidth + spineWidth)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = if (activeTab == LeftBladeTab.QUICK_SETTINGS) {
                        (1f - slideProgress) * (bladeWidthPx * 0.24f)
                    } else {
                        0f
                    }
                }
        ) {
            if (slideProgress > 0.04f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = (spineWidth - 14.dp).coerceAtLeast(0.dp))
                        .width(24.dp)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.68f * slideProgress)
                                )
                            )
                        )
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(bladeWidth)
                    .fillMaxHeight()
                    .clip(quickCurveShape)
                    .background(quickSurfaceBrush)
                    .drawWithContent {
                        drawContent()
                        val rcPx = rightCurveDepth.toPx()
                        // Soft outer neon glow + crisp razor-sharp rim along the sweeping curve
                        drawRightCurvedHighlight(
                            curveDepthPx = rcPx,
                            color = quickEdgeAccent.copy(alpha = 0.18f + 0.20f * slideProgress),
                            strokeWidthPx = 6.dp.toPx()
                        )
                        drawRightCurvedHighlight(
                            curveDepthPx = rcPx,
                            color = quickEdgeAccent.copy(alpha = 0.52f + 0.44f * slideProgress),
                            strokeWidthPx = (1.25.dp + 0.65.dp * slideProgress).toPx()
                        )
                        if (slideProgress > 0.06f) {
                            val lcPx = leftCurveDepth.toPx()
                            drawLeftCurvedHighlight(
                                curveDepthPx = lcPx,
                                color = quickEdgeAccent.copy(alpha = 0.18f * slideProgress),
                                strokeWidthPx = 4.dp.toPx()
                            )
                            drawLeftCurvedHighlight(
                                curveDepthPx = lcPx,
                                color = Color.White.copy(alpha = 0.42f * slideProgress),
                                strokeWidthPx = 1.15.dp.toPx()
                            )
                        }
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            drawContent()
                            val tuckedDim = (1f - slideProgress) * 0.44f
                            if (tuckedDim > 0.01f) {
                                drawRect(Color.Black.copy(alpha = tuckedDim))
                            }
                        }
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start))
                        .padding(start = 24.dp, end = 28.dp, top = 16.dp, bottom = 14.dp)
                        .graphicsLayer { alpha = (0.12f + 0.88f * slideProgress).coerceIn(0f, 1f) },
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BladeVitalsHeader(
                        bladeTitle = "QUICK SETTINGS",
                        systemStatus = systemStatus,
                        accent = quickEdgeAccent,
                        showClockAndBattery = showClockAndBattery,
                        showTouchCloseButton = showTouchCloseButton,
                        onDismiss = onDismiss
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        quickEdgeAccent.copy(alpha = 0.52f),
                                        theme.glassBorder.copy(alpha = 0.32f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    QuickSettingsBladeContent(
                        activeHub = activeHub,
                        appsFilter = appsFilter,
                        systemStatus = systemStatus,
                        focusedIndex = quickFocusedIndex,
                        hapticsEnabled = hapticsEnabled,
                        menuSoundsEnabled = menuSoundsEnabled,
                        swapDisplays = swapDisplays,
                        hasDualScreen = hasDualScreen,
                        onOpenWifi = onOpenWifi,
                        onOpenBluetooth = onOpenBluetooth,
                        onToggleMute = onToggleMute,
                        onToggleAutoBrightness = onToggleAutoBrightness,
                        onToggleHaptics = onToggleHaptics,
                        onToggleMenuSounds = onToggleMenuSounds,
                        onToggleSwapScreens = onToggleSwapScreens,
                        onOpenSearch = onOpenSearch,
                        onBrightnessChange = onBrightnessChange,
                        onRequestBrightnessPermission = onRequestBrightnessPermission,
                        onVolumeChange = onVolumeChange,
                        onOpenSystemSettings = onOpenSystemSettings,
                        onToggleAppsFilter = onToggleAppsFilter,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Tucked right peeking spine clickable zone (when Pages is active)
                if (activeTab == LeftBladeTab.PAGES) {
                    BladePeekingSpine(
                        label = "QUICK SETTINGS",
                        buttonGlyph = "RT",
                        accent = quickEdgeAccent,
                        onClick = { onSelectTab(LeftBladeTab.QUICK_SETTINGS) },
                        testTag = "left_blade_spine_quick",
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(spineWidth + 10.dp)
                            .fillMaxHeight()
                            .padding(end = 4.dp)
                    )
                }
            }
        }

        // PAGES BLADE (active front at progress=0, tucks into slim left spine at progress=1)
        Box(
            modifier = Modifier
                .zIndex(if (activeTab == LeftBladeTab.PAGES) 2f else 1f)
                .width(bladeWidth + 24.dp)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = if (activeTab == LeftBladeTab.PAGES) {
                        -slideProgress * (bladeWidthPx * 0.24f)
                    } else {
                        0f
                    }
                }
        ) {
            if (slideProgress < 0.96f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(26.dp)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.68f * (1f - slideProgress)),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(bladeWidth)
                    .fillMaxHeight()
                    .clip(rightCurveShape)
                    .background(pagesSurfaceBrush)
                    .drawWithContent {
                        drawContent()
                        val rcPx = rightCurveDepth.toPx()
                        // Soft outer neon glow + crisp razor-sharp rim along the sweeping curve
                        drawRightCurvedHighlight(
                            curveDepthPx = rcPx,
                            color = pagesEdgeAccent.copy(alpha = 0.18f + 0.22f * (1f - slideProgress)),
                            strokeWidthPx = 6.dp.toPx()
                        )
                        drawRightCurvedHighlight(
                            curveDepthPx = rcPx,
                            color = pagesEdgeAccent.copy(alpha = 0.52f + 0.44f * (1f - slideProgress)),
                            strokeWidthPx = (1.25.dp + 0.70.dp * (1f - slideProgress)).toPx()
                        )
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            drawContent()
                            val tuckedDim = slideProgress * 0.46f
                            if (tuckedDim > 0.01f) {
                                drawRect(Color.Black.copy(alpha = tuckedDim))
                            }
                        }
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start))
                        .padding(start = 20.dp, end = 28.dp, top = 16.dp, bottom = 14.dp)
                        .graphicsLayer { alpha = (0.12f + 0.88f * (1f - slideProgress)).coerceIn(0f, 1f) },
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BladeVitalsHeader(
                        bladeTitle = "PAGES",
                        systemStatus = systemStatus,
                        accent = pagesEdgeAccent,
                        showClockAndBattery = showClockAndBattery,
                        showTouchCloseButton = showTouchCloseButton,
                        onDismiss = onDismiss
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        pagesEdgeAccent.copy(alpha = 0.52f),
                                        theme.glassBorder.copy(alpha = 0.32f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    PagesBladeContent(
                        activeHub = activeHub,
                        focusedIndex = pageFocusedIndex,
                        activeDownloadsCount = activeDownloadsCount,
                        permissionsMissingCount = permissionsMissingCount,
                        hasAppUpdateAvailable = hasAppUpdateAvailable,
                        onSelectHub = onSelectHub,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Tucked left peeking spine clickable zone (when Quick Settings is active)
                if (activeTab == LeftBladeTab.QUICK_SETTINGS) {
                    BladePeekingSpine(
                        label = "PAGES",
                        buttonGlyph = "LT",
                        accent = pagesEdgeAccent,
                        onClick = { onSelectTab(LeftBladeTab.PAGES) },
                        testTag = "left_blade_spine_pages",
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(spineWidth + 6.dp)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}

internal fun androidx.compose.ui.graphics.drawscope.ContentDrawScope.drawRightCurvedHighlight(
    curveDepthPx: Float,
    color: Color,
    strokeWidthPx: Float
) {
    val rc = curveDepthPx.coerceAtMost(size.width * 0.14f)
    val path = Path().apply {
        moveTo(size.width - rc, 0f)
        quadraticTo(size.width + rc * 0.35f, size.height * 0.5f, size.width - rc, size.height)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
    )
}

private fun androidx.compose.ui.graphics.drawscope.ContentDrawScope.drawLeftCurvedHighlight(
    curveDepthPx: Float,
    color: Color,
    strokeWidthPx: Float
) {
    val lc = curveDepthPx.coerceAtMost(size.width * 0.14f)
    val path = Path().apply {
        moveTo(0f, 0f)
        quadraticTo(lc * 0.9f, size.height * 0.5f, 0f, size.height)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
    )
}

@Composable
private fun BladePeekingSpine(
    label: String,
    buttonGlyph: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .consoleClickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            modifier = Modifier.padding(horizontal = 2.dp)
        ) {
            ControllerGlyph(button = buttonGlyph, tint = accent)
            Box(
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(
                            constraints.copy(
                                minWidth = 0,
                                maxWidth = constraints.maxHeight.coerceAtLeast(180),
                                minHeight = 0,
                                maxHeight = constraints.maxWidth.coerceAtLeast(24)
                            )
                        )
                        layout(placeable.height, placeable.width) {
                            placeable.place(
                                x = (placeable.height - placeable.width) / 2,
                                y = (placeable.width - placeable.height) / 2
                            )
                        }
                    }
                    .graphicsLayer { rotationZ = -90f },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.0.sp
                    ),
                    color = LauncherColors.TextPrimary.copy(alpha = 0.86f),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun BladeVitalsHeader(
    bladeTitle: String,
    systemStatus: SystemStatusSnapshot,
    accent: Color,
    showClockAndBattery: Boolean = true,
    showTouchCloseButton: Boolean = false,
    onDismiss: () -> Unit = {}
) {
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
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent)
            )
            Text(
                text = bladeTitle,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontSize = 19.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.6.sp
                ),
                color = Color.White,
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
            if (showTouchCloseButton) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("left_blade_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Menu",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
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
    onSelectHub: (LauncherHub) -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    val popAnimMs = if (reduceMotion) 0 else 200
    val scrollState = rememberScrollState()
    val currentHubAccent = ConsolePlatformPalette.forHub(activeHub).primaryAccent

    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(vertical = 4.dp)
                .testTag("left_blade_pages_rail"),
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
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
                    targetValue = LauncherMenuTypography.iconSizeDp(popProgress).dp,
                    animationSpec = tween(durationMillis = popAnimMs, easing = FastOutSlowInEasing),
                    label = "bladePageIconSize_${hub.name}"
                )
                val rowShape = RoundedCornerShape(6.dp)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .clip(rowShape)
                        .background(
                            if (popProgress > 0.01f) {
                                Brush.horizontalGradient(
                                    colorStops = arrayOf(
                                        0.0f to hubAccent.copy(alpha = 0.36f * popProgress),
                                        0.52f to hubAccent.copy(alpha = 0.14f * popProgress),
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
                    if (popProgress > 0.02f) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .width(4.dp)
                                .height(30.dp)
                                .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                                .background(hubAccent.copy(alpha = 0.98f * popProgress))
                        )
                    }

                    SlidingCenterRailRowLayout(
                        centerProgress = popProgress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
                        trailingGap = 8.dp,
                        mainContent = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = hubIcon(hub),
                                    contentDescription = hub.label,
                                    tint = when {
                                        highlighted -> hubAccent
                                        isCurrent -> hubAccent.copy(alpha = 0.94f)
                                        else -> hubAccent.copy(alpha = 0.78f)
                                    },
                                    modifier = Modifier.size(iconSize)
                                )
                                Text(
                                    text = hub.label,
                                    style = LauncherMenuTypography.labelStyle(
                                        focusProgress = popProgress,
                                        highlighted = highlighted,
                                        current = isCurrent
                                    ),
                                    color = when {
                                        highlighted -> Color.White
                                        isCurrent -> LauncherColors.TextPrimary.copy(alpha = 0.92f)
                                        else -> LauncherColors.TextSecondary.copy(alpha = 0.80f)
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
                                                style = LauncherMenuTypography.badgeStyle,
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
fun QuickSettingsBladeContent(
    activeHub: LauncherHub,
    appsFilter: AppsFilter,
    systemStatus: SystemStatusSnapshot,
    focusedIndex: Int,
    hapticsEnabled: Boolean,
    menuSoundsEnabled: Boolean,
    swapDisplays: Boolean,
    hasDualScreen: Boolean,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleAutoBrightness: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleMenuSounds: () -> Unit,
    onToggleSwapScreens: () -> Unit,
    onOpenSearch: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onRequestBrightnessPermission: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onOpenSystemSettings: () -> Unit,
    onToggleAppsFilter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val scrollState = rememberScrollState()
    val rows = remember(activeHub, hasDualScreen) {
        QuickSettingsGridModel.buildRows(activeHub, hasDualScreen)
    }
    var flatCursor = 0

    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.Start
        ) {
            rows.forEach { rowControls ->
                if (rowControls.size == 1) {
                    val control = rowControls.first()
                    val isFocused = flatCursor == focusedIndex
                    flatCursor += 1
                    when (control) {
                        QuickSettingControl.BRIGHTNESS_SLIDER -> BladeQuickSliderRow(
                            icon = Icons.Rounded.BrightnessMedium,
                            title = "Brightness",
                            valueText = "${(systemStatus.brightnessFraction * 100).toInt()}%",
                            value = ((systemStatus.brightnessFraction - 0.05f) / 0.95f).coerceIn(0f, 1f),
                            onValueChange = { frac -> onBrightnessChange(0.05f + frac * 0.95f) },
                            accentColor = LauncherColors.AccentAmber,
                            focused = isFocused,
                            onClick = {
                                if (!systemStatus.canWriteSystemSettings) {
                                    onRequestBrightnessPermission()
                                }
                            },
                            inlineHint = if (!systemStatus.canWriteSystemSettings) "Press A: Allow" else null,
                            testTag = "left_blade_quick_brightness"
                        )
                        QuickSettingControl.VOLUME_SLIDER -> BladeQuickSliderRow(
                            icon = if (systemStatus.isMediaMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            title = "Volume",
                            valueText = if (systemStatus.isMediaMuted) "Muted" else "${systemStatus.mediaVolumeStep}/${systemStatus.mediaVolumeMax}",
                            value = systemStatus.mediaVolumeFraction.coerceIn(0f, 1f),
                            onValueChange = onVolumeChange,
                            accentColor = if (systemStatus.isMediaMuted) LauncherColors.AccentAmber else accent,
                            focused = isFocused,
                            onClick = onToggleMute,
                            testTag = "left_blade_quick_volume"
                        )
                        else -> RenderQuickTile(
                            control = control,
                            focused = isFocused,
                            accent = accent,
                            appsFilter = appsFilter,
                            systemStatus = systemStatus,
                            hapticsEnabled = hapticsEnabled,
                            menuSoundsEnabled = menuSoundsEnabled,
                            swapDisplays = swapDisplays,
                            onOpenWifi = onOpenWifi,
                            onOpenBluetooth = onOpenBluetooth,
                            onToggleMute = onToggleMute,
                            onToggleAutoBrightness = onToggleAutoBrightness,
                            onToggleHaptics = onToggleHaptics,
                            onToggleMenuSounds = onToggleMenuSounds,
                            onToggleSwapScreens = onToggleSwapScreens,
                            onOpenSearch = onOpenSearch,
                            onToggleAppsFilter = onToggleAppsFilter,
                            onOpenSystemSettings = onOpenSystemSettings,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowControls.forEach { control ->
                            val isFocused = flatCursor == focusedIndex
                            flatCursor += 1
                            RenderQuickTile(
                                control = control,
                                focused = isFocused,
                                accent = accent,
                                appsFilter = appsFilter,
                                systemStatus = systemStatus,
                                hapticsEnabled = hapticsEnabled,
                                menuSoundsEnabled = menuSoundsEnabled,
                                swapDisplays = swapDisplays,
                                onOpenWifi = onOpenWifi,
                                onOpenBluetooth = onOpenBluetooth,
                                onToggleMute = onToggleMute,
                                onToggleAutoBrightness = onToggleAutoBrightness,
                                onToggleHaptics = onToggleHaptics,
                                onToggleMenuSounds = onToggleMenuSounds,
                                onToggleSwapScreens = onToggleSwapScreens,
                                onOpenSearch = onOpenSearch,
                                onToggleAppsFilter = onToggleAppsFilter,
                                onOpenSystemSettings = onOpenSystemSettings,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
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
private fun RenderQuickTile(
    control: QuickSettingControl,
    focused: Boolean,
    accent: Color,
    appsFilter: AppsFilter,
    systemStatus: SystemStatusSnapshot,
    hapticsEnabled: Boolean,
    menuSoundsEnabled: Boolean,
    swapDisplays: Boolean,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleAutoBrightness: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleMenuSounds: () -> Unit,
    onToggleSwapScreens: () -> Unit,
    onOpenSearch: () -> Unit,
    onToggleAppsFilter: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (control) {
        QuickSettingControl.WIFI -> {
            val active = systemStatus.isWifiConnected || systemStatus.isWifiEnabled
            BladeQuickTileButton(
                icon = Icons.Rounded.Wifi,
                title = "Wi-Fi",
                status = when {
                    systemStatus.isWifiConnected -> "Connected"
                    systemStatus.isWifiEnabled -> "On"
                    else -> "Off"
                },
                active = active,
                focused = focused,
                accentColor = accent,
                onClick = onOpenWifi,
                testTag = "left_blade_quick_wifi",
                modifier = modifier
            )
        }
        QuickSettingControl.BLUETOOTH -> {
            BladeQuickTileButton(
                icon = Icons.Rounded.Bluetooth,
                title = "Bluetooth",
                status = when {
                    !systemStatus.hasBluetoothPermission -> "Allow"
                    systemStatus.isBluetoothEnabled -> "On"
                    else -> "Off"
                },
                active = systemStatus.isBluetoothEnabled,
                focused = focused,
                accentColor = if (!systemStatus.hasBluetoothPermission) LauncherColors.AccentAmber else LauncherColors.FocusCyan,
                statusTintOverride = if (!systemStatus.hasBluetoothPermission) LauncherColors.AccentAmber else null,
                onClick = onOpenBluetooth,
                testTag = "left_blade_quick_bluetooth",
                modifier = modifier
            )
        }
        QuickSettingControl.MUTE_AUDIO -> {
            BladeQuickTileButton(
                icon = if (systemStatus.isMediaMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                title = "Mute",
                status = if (systemStatus.isMediaMuted) "Muted" else "Sound On",
                active = systemStatus.isMediaMuted,
                focused = focused,
                accentColor = LauncherColors.AccentAmber,
                onClick = onToggleMute,
                testTag = "left_blade_quick_mute",
                modifier = modifier
            )
        }
        QuickSettingControl.AUTO_BRIGHTNESS -> {
            BladeQuickTileButton(
                icon = Icons.Rounded.BrightnessAuto,
                title = "Auto-Bright",
                status = if (systemStatus.isAutoBrightnessEnabled) "Auto" else "Manual",
                active = systemStatus.isAutoBrightnessEnabled,
                focused = focused,
                accentColor = LauncherColors.AccentAmber,
                onClick = onToggleAutoBrightness,
                testTag = "left_blade_quick_autobright",
                modifier = modifier
            )
        }
        QuickSettingControl.HAPTICS -> {
            BladeQuickTileButton(
                icon = Icons.Rounded.Vibration,
                title = "Haptics",
                status = if (hapticsEnabled) "On" else "Off",
                active = hapticsEnabled,
                focused = focused,
                accentColor = accent,
                onClick = onToggleHaptics,
                testTag = "left_blade_quick_haptics",
                modifier = modifier
            )
        }
        QuickSettingControl.MENU_SOUNDS -> {
            BladeQuickTileButton(
                icon = Icons.Rounded.GraphicEq,
                title = "Menu SFX",
                status = if (menuSoundsEnabled) "On" else "Muted",
                active = menuSoundsEnabled,
                focused = focused,
                accentColor = accent,
                onClick = onToggleMenuSounds,
                testTag = "left_blade_quick_sfx",
                modifier = modifier
            )
        }
        QuickSettingControl.SWAP_SCREENS -> Unit
        QuickSettingControl.SEARCH_GAMES -> {
            BladeQuickTileButton(
                icon = Icons.Rounded.Search,
                title = "Search",
                status = "Find Games",
                active = false,
                isActionTile = true,
                focused = focused,
                accentColor = accent,
                onClick = onOpenSearch,
                testTag = "left_blade_quick_search",
                modifier = modifier
            )
        }
        QuickSettingControl.APPS_FILTER -> {
            BladeQuickTileButton(
                icon = Icons.Rounded.FilterList,
                title = "Apps Filter",
                status = appsFilter.label,
                active = appsFilter == AppsFilter.GAMES,
                focused = focused,
                accentColor = accent,
                onClick = onToggleAppsFilter,
                testTag = "left_blade_quick_apps_filter",
                modifier = modifier
            )
        }
        QuickSettingControl.ANDROID_SETTINGS -> {
            BladeQuickTileButton(
                icon = Icons.Rounded.Settings,
                title = "Android Settings",
                status = "System",
                active = false,
                isActionTile = true,
                focused = focused,
                accentColor = accent,
                onClick = onOpenSystemSettings,
                testTag = "left_blade_quick_settings",
                modifier = modifier
            )
        }
        else -> Unit
    }
}

@Composable
private fun BladeQuickTileButton(
    icon: ImageVector,
    title: String,
    status: String,
    active: Boolean,
    focused: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    isActionTile: Boolean = false,
    statusTintOverride: Color? = null
) {
    val theme = LocalConsoleTheme.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val highlighted = focused || isHovered
    val litProgress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 150, easing = FastOutSlowInEasing),
        label = "quickTileLit_$testTag"
    )
    val shape = RoundedCornerShape(8.dp)

    val offSurface = if (isOled) Color(0xFF0A0D14).copy(alpha = 0.86f) else theme.backgroundElevated.copy(alpha = 0.56f)
    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            if (active || litProgress > 0.02f) {
                accentColor.copy(alpha = 0.34f * litProgress + if (highlighted) 0.12f else 0f)
            } else {
                offSurface.copy(alpha = if (highlighted) 0.95f else offSurface.alpha)
            },
            if (active || litProgress > 0.02f) {
                accentColor.copy(alpha = 0.16f * litProgress)
            } else {
                offSurface
            }
        )
    )
    val borderColor = when {
        highlighted -> Color.White.copy(alpha = 0.96f)
        active -> accentColor.copy(alpha = 0.62f)
        else -> Color.White.copy(alpha = 0.06f)
    }
    val borderWidth = when {
        highlighted -> 1.6.dp
        active -> 1.0.dp
        else -> 0.5.dp
    }
    val iconTint = when {
        active -> accentColor
        highlighted -> Color.White
        isActionTile -> LauncherColors.TextPrimary.copy(alpha = 0.82f)
        else -> LauncherColors.TextMuted.copy(alpha = 0.58f)
    }
    val titleColor = when {
        active || highlighted -> Color.White
        isActionTile -> LauncherColors.TextPrimary.copy(alpha = 0.88f)
        else -> LauncherColors.TextSecondary.copy(alpha = 0.62f)
    }
    val statusColor = statusTintOverride ?: when {
        active -> accentColor.copy(alpha = 0.95f)
        highlighted -> LauncherColors.TextPrimary.copy(alpha = 0.82f)
        else -> LauncherColors.TextMuted.copy(alpha = 0.52f)
    }

    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(bgBrush)
            .border(borderWidth, borderColor, shape)
            .hoverable(interactionSource)
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = iconTint,
            modifier = Modifier.size(18.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontSize = 12.sp,
                    fontWeight = if (active || highlighted) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                ),
                color = statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BladeQuickRowContainer(
    focused: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    barHeight: Dp = 24.dp,
    content: @Composable () -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    val theme = LocalConsoleTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val highlighted = focused || isHovered
    val highlightProgress by animateFloatAsState(
        targetValue = if (highlighted) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 150, easing = FastOutSlowInEasing),
        label = "bladeQuickHighlight_$testTag"
    )
    val shape = RoundedCornerShape(8.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (highlightProgress > 0.01f) {
                    accentColor.copy(alpha = 0.16f * highlightProgress)
                } else {
                    theme.backgroundElevated.copy(alpha = 0.44f)
                }
            )
            .border(
                width = if (highlighted) 1.5.dp else 0.8.dp,
                color = if (highlighted) Color.White.copy(alpha = 0.90f) else theme.glassBorder.copy(alpha = 0.40f),
                shape = shape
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
        barHeight = 28.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 11.dp, end = 11.dp, top = 7.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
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
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontSize = 13.sp,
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
                segments = 16,
                barHeight = 9.dp,
                touchHeight = 20.dp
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
