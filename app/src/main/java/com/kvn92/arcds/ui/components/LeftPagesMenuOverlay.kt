package com.kvn92.arcds.ui.components

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.core.system.SystemStatusSnapshot
import com.kvn92.arcds.data.model.ArcDsBrand
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.LeftPagesMenuLogic
import com.kvn92.arcds.data.model.LeftPagesMenuPhase
import com.kvn92.arcds.data.model.LeftPagesMenuState
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalReduceMotion
import com.kvn92.arcds.ui.theme.PlatformVisualStyle

/**
 * Neon Cyber palette and iconography for the 5-page Left-Side Menu and Dual-Screen live glow sync.
 */
object LeftPagesNeonPalette {
    val LibraryCyan = Color(0xFF00E5FF)
    val RommPink = Color(0xFFFF2A85)
    val AchievementsAmber = Color(0xFFFFB300)
    val DownloadsGreen = Color(0xFF00E676)
    val SettingsViolet = Color(0xFF9D4EDD)

    fun accentForHub(hub: LauncherHub): Color =
        Color(LeftPagesMenuLogic.neonAccentArgb(hub))

    fun secondaryAccentForHub(hub: LauncherHub): Color =
        Color(LeftPagesMenuLogic.neonSecondaryAccentArgb(hub))

    fun iconForHub(hub: LauncherHub): ImageVector = when (hub) {
        LauncherHub.LIBRARY -> Icons.Rounded.SportsEsports
        LauncherHub.ROMM -> Icons.Rounded.CloudSync
        LauncherHub.RETRO_ACHIEVEMENTS -> Icons.Rounded.EmojiEvents
        LauncherHub.DOWNLOADS -> Icons.Rounded.Download
        LauncherHub.SETTINGS -> Icons.Rounded.Settings
    }

    fun platformStyleForHub(hub: LauncherHub): PlatformVisualStyle = PlatformVisualStyle(
        key = "left_menu_${hub.name.lowercase()}",
        primaryAccent = accentForHub(hub),
        secondaryAccent = secondaryAccentForHub(hub),
        eraLabel = hub.label.uppercase(),
        monogram = hub.label.take(3).uppercase()
    )
}

/**
 * Flush on the left screen edge, with density-scaled diagonal chamfered cuts on the right corners.
 */
@Composable
fun rememberCyberChamferedSlabShape(chamferSize: Dp = 16.dp): Shape {
    val density = LocalDensity.current
    val chamferPx = with(density) { chamferSize.toPx() }
    return remember(chamferPx) {
        GenericShape { size, _ ->
            val cut = chamferPx.coerceAtMost(minOf(size.width * 0.42f, size.height * 0.48f))
            moveTo(0f, 0f)
            lineTo(size.width - cut, 0f)
            lineTo(size.width, cut)
            lineTo(size.width, size.height - cut)
            lineTo(size.width - cut, size.height)
            lineTo(0f, size.height)
            close()
        }
    }
}

/**
 * Persistent top-corner ArcDS brand and live system vitals HUD floating across all 5 launcher pages.
 * Top-left: ArcDS glowing cut-corner emblem badge + ArcDS wordmark.
 * Top-right: Real live Wi-Fi, Bluetooth, Battery % + charging icon, and system clock.
 */
@Composable
fun FloatingCornerHud(
    systemStatus: SystemStatusSnapshot,
    accentColor: Color,
    modifier: Modifier = Modifier,
    appName: String = ArcDsBrand.APP_NAME
) {
    val reduceMotion = LocalReduceMotion.current
    val animatedAccent by animateColorAsState(
        targetValue = accentColor,
        animationSpec = if (reduceMotion) snap() else spring(stiffness = Spring.StiffnessMediumLow),
        label = "floatingHudAccent"
    )
    val badgeShape = remember { CutCornerShape(8.dp) }
    val batteryTint = when {
        systemStatus.isCharging -> Color(0xFF00E676)
        systemStatus.batteryPercent <= 15 -> Color(0xFFFF5252)
        systemStatus.batteryPercent <= 30 -> Color(0xFFFFB300)
        else -> Color.White.copy(alpha = 0.90f)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.statusBars
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .testTag("floating_corner_hud"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Top-Left: ArcDS brand emblem + wordmark
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.testTag("floating_corner_hud_brand")
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .shadow(
                        elevation = 12.dp,
                        shape = badgeShape,
                        spotColor = animatedAccent,
                        ambientColor = animatedAccent
                    )
                    .clip(badgeShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                animatedAccent.copy(alpha = 0.28f),
                                Color(0xFF0A101B).copy(alpha = 0.92f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = animatedAccent.copy(alpha = 0.65f),
                        shape = badgeShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                ArcDsBrandMark(
                    size = 22.dp,
                    primaryGlow = animatedAccent,
                    secondaryGlow = animatedAccent.copy(alpha = 0.78f)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = appName,
                style = TextStyle(
                    color = Color.White,
                    fontFamily = CollectorDisplayFontFamily,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.8.sp,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.82f),
                        offset = Offset(0f, 2f),
                        blurRadius = 6f
                    )
                )
            )
        }

        // Top-Right: Real live Wi-Fi, Bluetooth, Battery %, and Clock
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.testTag("floating_corner_hud_vitals")
        ) {
            Icon(
                imageVector = if (systemStatus.isWifiEnabled || systemStatus.isWifiConnected) {
                    Icons.Rounded.Wifi
                } else {
                    Icons.Rounded.WifiOff
                },
                contentDescription = when {
                    systemStatus.isWifiConnected -> "Wi-Fi connected"
                    systemStatus.isWifiEnabled -> "Wi-Fi enabled"
                    else -> "Wi-Fi off"
                },
                tint = when {
                    systemStatus.isWifiConnected -> Color.White.copy(alpha = 0.90f)
                    systemStatus.isWifiEnabled -> Color.White.copy(alpha = 0.52f)
                    else -> Color.White.copy(alpha = 0.34f)
                },
                modifier = Modifier.size(18.dp)
            )

            Icon(
                imageVector = Icons.Rounded.Bluetooth,
                contentDescription = if (systemStatus.isBluetoothEnabled) {
                    "Bluetooth enabled"
                } else {
                    "Bluetooth off"
                },
                tint = if (systemStatus.isBluetoothEnabled) {
                    animatedAccent
                } else {
                    Color.White.copy(alpha = 0.32f)
                },
                modifier = Modifier.size(18.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = if (systemStatus.isCharging) {
                        Icons.Rounded.BatteryChargingFull
                    } else {
                        Icons.Rounded.BatteryStd
                    },
                    contentDescription = if (systemStatus.isCharging) {
                        "Battery charging ${systemStatus.batteryPercent} percent"
                    } else {
                        "Battery ${systemStatus.batteryPercent} percent"
                    },
                    tint = batteryTint,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "${systemStatus.batteryPercent}%",
                    style = TextStyle(
                        color = Color.White.copy(alpha = 0.90f),
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.80f),
                            offset = Offset(0f, 1f),
                            blurRadius = 4f
                        )
                    )
                )
            }

            Text(
                text = systemStatus.clockText,
                style = TextStyle(
                    color = Color.White,
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.82f),
                        offset = Offset(0f, 1f),
                        blurRadius = 4f
                    )
                )
            )
        }
    }
}

/**
 * Left-Side 5-Page Cyber-Chamfered Menu Overlay + Left-Edge Swipe Trigger + Touch-Only Pill.
 */
@Composable
fun LeftPagesMenuOverlay(
    state: LeftPagesMenuState,
    activeHub: LauncherHub,
    hasActiveDownloadsOrScrape: Boolean,
    hasAppUpdateReady: Boolean,
    isTouchOnlyMode: Boolean,
    batterySaverMode: Boolean,
    allowSwipeAndTouchCue: Boolean,
    activeConsoleAccent: Color,
    onOpenFromTouch: () -> Unit,
    onHoverHubTouch: (LauncherHub) -> Unit,
    onSelectHubTouch: (LauncherHub) -> Unit,
    onCancelTouch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val density = LocalDensity.current

    if (state.isVisible) {
        BackHandler(onBack = onCancelTouch)
    }

    val targetNeonAccent = remember(state.hoveredHub) {
        LeftPagesNeonPalette.accentForHub(state.hoveredHub)
    }
    val dynamicAccent by animateColorAsState(
        targetValue = targetNeonAccent,
        animationSpec = if (reduceMotion) snap() else spring(stiffness = Spring.StiffnessLow),
        label = "leftMenuBgAccent"
    )

    // Gentle breathing border pulse for active Downloads/Scraping or ready App Update
    val shouldAnimateActivityPulse = !reduceMotion &&
        state.isVisible &&
        (hasActiveDownloadsOrScrape || hasAppUpdateReady)
    val activityPulseAlpha = if (shouldAnimateActivityPulse) {
        val infinite = rememberInfiniteTransition(label = "leftMenuActivityPulse")
        val anim by infinite.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "leftMenuActivityBorderAlpha"
        )
        anim
    } else {
        0.85f
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Closed Left-Edge Swipe-In Strip & Touch-Only Floating Menu Pill
        if (!state.isVisible && allowSwipeAndTouchCue) {
            val swipeThresholdPx = with(density) { 28.dp.toPx() }
            var dragAccumPx by remember { mutableFloatStateOf(0f) }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(22.dp)
                    .pointerInput(swipeThresholdPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragAccumPx = 0f },
                            onDragEnd = { dragAccumPx = 0f },
                            onDragCancel = { dragAccumPx = 0f }
                        ) { change, dragAmount ->
                            if (dragAmount > 0f) {
                                dragAccumPx += dragAmount
                                if (dragAccumPx >= swipeThresholdPx) {
                                    change.consume()
                                    dragAccumPx = 0f
                                    onOpenFromTouch()
                                }
                            }
                        }
                    }
                    .testTag("left_pages_menu_edge_swipe_zone")
            )

            if (isTouchOnlyMode) {
                val pillShape = rememberCyberChamferedSlabShape(chamferSize = 10.dp)
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .minimumInteractiveComponentSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onOpenFromTouch
                        )
                        .pointerInput(swipeThresholdPx) {
                            detectHorizontalDragGestures(
                                onDragStart = { dragAccumPx = 0f },
                                onDragEnd = { dragAccumPx = 0f },
                                onDragCancel = { dragAccumPx = 0f }
                            ) { change, dragAmount ->
                                if (dragAmount > 0f) {
                                    dragAccumPx += dragAmount
                                    if (dragAccumPx >= swipeThresholdPx * 0.7f) {
                                        change.consume()
                                        dragAccumPx = 0f
                                        onOpenFromTouch()
                                    }
                                }
                            }
                        }
                        .semantics { contentDescription = "Open Pages Menu" }
                        .testTag("left_pages_menu_touch_pill"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(56.dp)
                            .shadow(
                                elevation = 8.dp,
                                shape = pillShape,
                                spotColor = activeConsoleAccent.copy(alpha = 0.45f)
                            )
                            .clip(pillShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        if (isOled) Color.Black.copy(alpha = 0.90f) else Color(0xFF0C121D).copy(alpha = 0.88f),
                                        activeConsoleAccent.copy(alpha = 0.22f)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                brush = Brush.horizontalGradient(
                                    listOf(
                                        activeConsoleAccent.copy(alpha = 0.45f),
                                        activeConsoleAccent.copy(alpha = 0.82f)
                                    )
                                ),
                                shape = pillShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .fillMaxHeight()
                                .width(3.dp)
                                .background(activeConsoleAccent)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier
                                .padding(start = 2.dp)
                                .size(16.dp)
                        )
                    }
                }
            }
        }

        // 2. Open Overlay: Blurred Tinted Neon / OLED Backdrop + 5 Flush Cyber-Chamfered Slabs
        AnimatedVisibility(
            visible = state.isVisible,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(130)),
            modifier = Modifier.fillMaxSize()
        ) {
            val baseVoid = if (isOled) Color.Black else Color(0xFF07090E)
            val scrimAlpha = if (isOled) 0.90f else 0.84f
            val glowAlpha = if (isOled) 0.22f else 0.28f
            val canBlurBackdrop = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                !reduceMotion &&
                !batterySaverMode

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("left_pages_menu_overlay")
            ) {
                // Full-screen blurred tinted backdrop (tap outside dismisses)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(baseVoid.copy(alpha = scrimAlpha))
                        .then(if (canBlurBackdrop) Modifier.blur(24.dp) else Modifier)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    dynamicAccent.copy(alpha = glowAlpha),
                                    baseVoid.copy(alpha = 0.94f)
                                ),
                                center = Offset(240f, 520f),
                                radius = 1150f
                            )
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onCancelTouch
                        )
                        .testTag("left_pages_menu_scrim")
                )

                // Flush Left-Edge 5-Page Cyber-Chamfered Stack
                AnimatedVisibility(
                    visible = state.isVisible,
                    enter = if (reduceMotion) {
                        EnterTransition.None
                    } else {
                        slideInHorizontally(tween(180, easing = FastOutSlowInEasing)) { -it / 2 } +
                            fadeIn(tween(150))
                    },
                    exit = if (reduceMotion) {
                        ExitTransition.None
                    } else {
                        slideOutHorizontally(tween(140)) { -it / 2 } +
                            fadeOut(tween(120))
                    },
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(vertical = 52.dp)
                            .testTag("left_pages_menu_column"),
                        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.Start
                    ) {
                        LeftPagesMenuLogic.ORDERED_HUBS.forEach { hub ->
                            val isHoveredOrFocused = state.hoveredHub == hub
                            val isCurrentActiveHub = activeHub == hub
                            val isConfirmingThis = state.phase == LeftPagesMenuPhase.CONFIRMING &&
                                isHoveredOrFocused
                            val isPulsingActivity = when (hub) {
                                LauncherHub.DOWNLOADS -> hasActiveDownloadsOrScrape
                                LauncherHub.SETTINGS -> hasAppUpdateReady
                                else -> false
                            }

                            LeftEdgePageCard(
                                hub = hub,
                                isActive = isHoveredOrFocused,
                                isCurrentActiveHub = isCurrentActiveHub,
                                isConfirmingPulse = isConfirmingThis,
                                isPulsingActivity = isPulsingActivity,
                                activityPulseAlpha = activityPulseAlpha,
                                isOled = isOled,
                                reduceMotion = reduceMotion,
                                onHover = { onHoverHubTouch(hub) },
                                onClick = { onSelectHubTouch(hub) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeftEdgePageCard(
    hub: LauncherHub,
    isActive: Boolean,
    isCurrentActiveHub: Boolean,
    isConfirmingPulse: Boolean,
    isPulsingActivity: Boolean,
    activityPulseAlpha: Float,
    isOled: Boolean,
    reduceMotion: Boolean,
    onHover: () -> Unit,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPointerHovered by interactionSource.collectIsHoveredAsState()
    LaunchedEffect(isPointerHovered) {
        if (isPointerHovered) {
            onHover()
        }
    }

    val accent = remember(hub) { LeftPagesNeonPalette.accentForHub(hub) }
    val icon = remember(hub) { LeftPagesNeonPalette.iconForHub(hub) }
    val density = LocalDensity.current

    val dpSpring = if (reduceMotion) {
        snap<Dp>()
    } else {
        spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }
    val floatSpring = if (reduceMotion) {
        snap<Float>()
    } else {
        spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    // Subtle 48.dp outward slide along the left edge when active; flush 0.dp at rest
    val offsetX by animateDpAsState(
        targetValue = if (isActive) 48.dp else 0.dp,
        animationSpec = dpSpring,
        label = "leftPageOffsetX"
    )

    val cardWidth by animateDpAsState(
        targetValue = if (isActive) 290.dp else 230.dp,
        animationSpec = dpSpring,
        label = "leftPageWidth"
    )

    // -16 degrees angled fold at rest flattening to 0 degrees when active
    val rotationY by animateFloatAsState(
        targetValue = when {
            reduceMotion -> 0f
            isActive -> 0f
            else -> -16f
        },
        animationSpec = floatSpring,
        label = "leftPageRotationY"
    )

    val scale by animateFloatAsState(
        targetValue = when {
            isConfirmingPulse && !reduceMotion -> 1.10f
            isActive && !reduceMotion -> 1.06f
            else -> 1.0f
        },
        animationSpec = floatSpring,
        label = "leftPageScale"
    )

    val confirmFlashBoost by animateFloatAsState(
        targetValue = if (isConfirmingPulse) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 120),
        label = "leftPageConfirmFlash"
    )

    val cardShape = rememberCyberChamferedSlabShape(chamferSize = 16.dp)
    val restingSurface = if (isOled) {
        Color(0xFF0A0F18).copy(alpha = 0.88f)
    } else {
        Color(0xFF141A26).copy(alpha = 0.72f)
    }

    val backgroundBrush = if (isActive) {
        val leadAlpha = (0.42f + 0.36f * confirmFlashBoost).coerceAtMost(0.85f)
        Brush.horizontalGradient(
            colors = listOf(
                accent.copy(alpha = leadAlpha),
                Color(0xFF0D121D).copy(alpha = 0.96f)
            )
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(
                restingSurface,
                if (isOled) Color(0xFF05080E).copy(alpha = 0.82f) else Color(0xFF0E131D).copy(alpha = 0.62f)
            )
        )
    }

    val borderBrush = when {
        isConfirmingPulse -> Brush.horizontalGradient(
            colors = listOf(Color.White, accent)
        )
        isActive -> Brush.horizontalGradient(
            colors = listOf(accent.copy(alpha = 0.50f), accent)
        )
        isPulsingActivity -> Brush.horizontalGradient(
            colors = listOf(
                accent.copy(alpha = 0.30f * activityPulseAlpha),
                accent.copy(alpha = 0.92f * activityPulseAlpha)
            )
        )
        isCurrentActiveHub -> Brush.horizontalGradient(
            colors = listOf(accent.copy(alpha = 0.25f), accent.copy(alpha = 0.55f))
        )
        else -> Brush.horizontalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.06f),
                Color.White.copy(alpha = 0.16f)
            )
        )
    }

    val borderWidth = when {
        isConfirmingPulse -> 2.4.dp
        isActive -> 1.8.dp
        isPulsingActivity -> 1.4.dp
        else -> 1.dp
    }

    Box(
        modifier = Modifier
            .offset(x = offsetX)
            .graphicsLayer {
                this.rotationY = rotationY
                this.scaleX = scale
                this.scaleY = scale
                transformOrigin = TransformOrigin(0f, 0.5f)
                cameraDistance = 14f * density.density
            }
            .width(cardWidth)
            .height(58.dp)
            .shadow(
                elevation = when {
                    isConfirmingPulse -> 26.dp
                    isActive -> 20.dp
                    else -> 6.dp
                },
                shape = cardShape,
                spotColor = if (isActive || isConfirmingPulse) accent else Color.Black,
                ambientColor = if (isActive || isConfirmingPulse) accent else Color.Black
            )
            .clip(cardShape)
            .background(backgroundBrush)
            .border(width = borderWidth, brush = borderBrush, shape = cardShape)
            .hoverable(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .semantics { contentDescription = "${hub.label} page" }
            .testTag("left_pages_card_${hub.name.lowercase()}")
    ) {
        // Left-edge glowing cyber accent spine
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(if (isActive) 6.dp else 4.dp)
                .background(
                    when {
                        isConfirmingPulse -> Color.White
                        isActive -> accent
                        isCurrentActiveHub || isPulsingActivity -> accent.copy(alpha = 0.78f)
                        else -> accent.copy(alpha = 0.42f)
                    }
                )
        )

        // Clean subtitle-free interior: Icon + Bold Uppercase Title
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 18.dp, end = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = when {
                    isConfirmingPulse -> Color.White
                    isActive -> Color.White
                    isCurrentActiveHub -> accent.copy(alpha = 0.92f)
                    else -> Color.White.copy(alpha = 0.68f)
                },
                modifier = Modifier.size(if (isActive) 25.dp else 21.dp)
            )

            Spacer(modifier = Modifier.width(14.dp))

            Text(
                text = hub.label.uppercase(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    color = if (isActive || isConfirmingPulse) {
                        Color.White
                    } else {
                        Color.White.copy(alpha = if (isCurrentActiveHub) 0.92f else 0.76f)
                    },
                    fontFamily = CollectorDisplayFontFamily,
                    fontSize = if (isActive) 15.sp else 13.sp,
                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                    shadow = if (isActive) {
                        Shadow(
                            color = accent.copy(alpha = 0.80f),
                            offset = Offset(0f, 0f),
                            blurRadius = 12f
                        )
                    } else {
                        null
                    }
                )
            )
        }
    }
}
