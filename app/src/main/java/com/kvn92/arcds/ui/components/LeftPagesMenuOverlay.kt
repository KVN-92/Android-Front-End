package com.kvn92.arcds.ui.components

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import kotlinx.coroutines.delay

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
 * Sharp 90-degree squared-off slab shape (no chamfer) for the Left Pages Menu bars.
 */
@Composable
fun rememberSquaredPageBarShape(): Shape = RectangleShape

/**
 * Enlarged (+25%), box-free top-corner ArcDS brand and live system vitals HUD shown exclusively
 * when the Left Pages Menu is open.
 *
 * Colors stay strictly locked to the default ArcDS palette across all 5 pages:
 * - Top-left: Unboxed 42.dp ArcDS glowing vector emblem (locked Cyan-Cobalt) + 29.sp white wordmark.
 * - Top-right: Enlarged 29.dp white Wi-Fi & Bluetooth icons, semantic battery alert icon + 20.sp %,
 *   and 23.sp white clock.
 */
@Composable
fun FloatingCornerHud(
    systemStatus: SystemStatusSnapshot,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") accentColor: Color = ArcDsBrandColors.ElectricCyan,
    appName: String = ArcDsBrand.APP_NAME
) {
    val batteryTint = when {
        systemStatus.isCharging -> Color(0xFF00E676)
        systemStatus.batteryPercent <= 15 -> Color(0xFFFF5252)
        systemStatus.batteryPercent <= 30 -> Color(0xFFFFB300)
        else -> Color.White.copy(alpha = 0.95f)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.statusBars
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
            .padding(horizontal = 26.dp, vertical = 14.dp)
            .testTag("floating_corner_hud"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Top-Left: Enlarged (+25%) box-free ArcDS brand emblem (locked Cyan-Cobalt) + wordmark
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.testTag("floating_corner_hud_brand")
        ) {
            ArcDsBrandMark(
                size = 42.dp,
                primaryGlow = ArcDsBrandColors.ElectricCyan,
                secondaryGlow = ArcDsBrandColors.CobaltGlow
            )
            Spacer(modifier = Modifier.width(14.dp))
            val hudTheme = LocalConsoleTheme.current
            Text(
                text = appName,
                style = TextStyle(
                    color = hudTheme.textStrong,
                    fontFamily = CollectorDisplayFontFamily,
                    fontSize = 29.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.4.sp,
                    shadow = if (hudTheme.isLight) null else Shadow(
                        color = Color.Black.copy(alpha = 0.80f),
                        offset = Offset(0f, 2f),
                        blurRadius = 10f
                    )
                )
            )
        }

        // Top-Right: Enlarged (+25%) live Wi-Fi, Bluetooth, Battery %, and Clock (locked white + battery alerts)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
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
                    systemStatus.isWifiConnected -> LocalConsoleTheme.current.textStrong.copy(alpha = 0.95f)
                    systemStatus.isWifiEnabled -> LocalConsoleTheme.current.textPrimary.copy(alpha = 0.58f)
                    else -> LocalConsoleTheme.current.textMuted.copy(alpha = 0.50f)
                },
                modifier = Modifier.size(29.dp)
            )

            Icon(
                imageVector = Icons.Rounded.Bluetooth,
                contentDescription = if (systemStatus.isBluetoothEnabled) {
                    "Bluetooth enabled"
                } else {
                    "Bluetooth off"
                },
                tint = if (systemStatus.isBluetoothEnabled) {
                    LocalConsoleTheme.current.textStrong.copy(alpha = 0.95f)
                } else {
                    LocalConsoleTheme.current.textMuted.copy(alpha = 0.50f)
                },
                modifier = Modifier.size(29.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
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
                    modifier = Modifier.size(29.dp)
                )
                Text(
                    text = "${systemStatus.batteryPercent}%",
                    style = TextStyle(
                        color = LocalConsoleTheme.current.textStrong.copy(alpha = 0.95f),
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        shadow = if (LocalConsoleTheme.current.isLight) null else Shadow(
                            color = Color.Black.copy(alpha = 0.80f),
                            offset = Offset(0f, 1.5f),
                            blurRadius = 7f
                        )
                    )
                )
            }

            Text(
                text = systemStatus.clockText,
                style = TextStyle(
                    color = LocalConsoleTheme.current.textStrong,
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    shadow = if (LocalConsoleTheme.current.isLight) null else Shadow(
                        color = Color.Black.copy(alpha = 0.82f),
                        offset = Offset(0f, 1.5f),
                        blurRadius = 7f
                    )
                )
            )
        }
    }
}

/**
 * Left-Side 5-Page Squared 3D Menu Overlay + Menu-Only Enlarged Corner HUD +
 * Left-Edge Swipe Trigger + Touch-Only Pill.
 *
 * Background blur is applied directly to the live underlying stage container in
 * `PrimaryLauncherSurface` (and synchronized softly on Screen 2), while this overlay adds
 * only a sheer 15% translucent glass tint so the bright console color wash glows through.
 */
@Composable
fun LeftPagesMenuOverlay(
    state: LeftPagesMenuState,
    activeHub: LauncherHub,
    systemStatus: SystemStatusSnapshot,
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
    val isOled = theme.isOled
    val density = LocalDensity.current

    if (state.isPresenting) {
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

    val canLiveBlurStage = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        !reduceMotion &&
        !batterySaverMode

    // Glass veil progress: rises smoothly on open/confirming, clears smoothly during 1-by-1 exit
    val glassProgress by animateFloatAsState(
        targetValue = if (state.isPresenting) 1f else 0f,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(
                durationMillis = if (state.isPresenting) 260 else 480,
                easing = FastOutSlowInEasing
            )
        },
        label = "leftMenuGlassProgress"
    )

    // Enlarged Corner HUD top slide-down + fade choreography
    val hudAlpha by animateFloatAsState(
        targetValue = if (state.isPresenting) 1f else 0f,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(
                durationMillis = if (state.isPresenting) 240 else 320,
                easing = FastOutSlowInEasing
            )
        },
        label = "leftMenuCornerHudAlpha"
    )
    val hudSlideDp by animateDpAsState(
        targetValue = if (state.isPresenting || reduceMotion) 0.dp else (-22).dp,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(
                durationMillis = if (state.isPresenting) 260 else 320,
                easing = FastOutSlowInEasing
            )
        },
        label = "leftMenuCornerHudSlide"
    )
    val hudSlidePx = with(density) { hudSlideDp.toPx() }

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
                val pillShape = rememberSquaredPageBarShape()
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
                            .height(52.dp)
                            .shadow(
                                elevation = 8.dp,
                                shape = pillShape,
                                spotColor = activeConsoleAccent.copy(alpha = 0.45f)
                            )
                            .clip(pillShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        when { isOled -> Color.Black.copy(alpha = 0.88f); theme.isLight -> Color(0xEBF8FAFC); else -> Color(0xFF0C121D).copy(alpha = 0.86f) },
                                        activeConsoleAccent.copy(alpha = 0.24f)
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
                            tint = theme.textPrimary.copy(alpha = 0.92f),
                            modifier = Modifier
                                .padding(start = 2.dp)
                                .size(16.dp)
                        )
                    }
                }
            }
        }

        // 2. Open / Pulsing / Exiting Overlay: 15% Light Glass Tint + Menu-Only Corner HUD + 5 Squared 44dp Bars
        if (state.isVisible) {
            // Pure blur on the underlying stage + light 15% glass tint (0.38f translucent frost fallback below API 31)
            val baseTintAlpha = (if (canLiveBlurStage) 0.15f else 0.38f) * glassProgress
            val neonBloomAlpha = (if (isOled) 0.16f else 0.13f) * glassProgress

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("left_pages_menu_overlay")
            ) {
                // Sheer 15% glass tint over the live blurred launcher stage (tap outside dismisses)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background((if (theme.isLight) Color(0xFFE8EEF6) else Color(0xFF060A12)).copy(alpha = baseTintAlpha))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    dynamicAccent.copy(alpha = neonBloomAlpha),
                                    Color.Transparent
                                ),
                                center = Offset(220f, 520f),
                                radius = 980f
                            )
                        )
                        .then(
                            if (state.isPresenting) {
                                Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onCancelTouch
                                )
                            } else {
                                Modifier
                            }
                        )
                        .testTag("left_pages_menu_scrim")
                )

                // Menu-Exclusive Enlarged Box-Free Corner HUD (locked Cyan-Cobalt & White palette)
                if (hudAlpha > 0.005f) {
                    FloatingCornerHud(
                        systemStatus = systemStatus,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .graphicsLayer {
                                alpha = hudAlpha
                                translationY = hudSlidePx
                            }
                    )
                }

                // Flush Left-Edge 5-Page Squared 44dp Stack (6dp visual gap between bars)
                // Each item uses a 48dp accessible hit row (2dp top + 44dp visual bar + 2dp bottom)
                // spaced by 2dp so adjacent 44dp visual bars sit at an exact 6dp visual gap.
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .padding(top = 68.dp, bottom = 36.dp)
                        .testTag("left_pages_menu_column"),
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.Start
                ) {
                    LeftPagesMenuLogic.ORDERED_HUBS.forEachIndexed { index, hub ->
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
                            index = index,
                            hub = hub,
                            phase = state.phase,
                            openGeneration = state.openGeneration,
                            exitGeneration = state.exitGeneration,
                            confirmGlowToken = state.confirmGlowToken,
                            isActive = isHoveredOrFocused,
                            isCurrentActiveHub = isCurrentActiveHub,
                            isConfirmingPulse = isConfirmingThis,
                            isPulsingActivity = isPulsingActivity,
                            activityPulseAlpha = activityPulseAlpha,
                            isOled = isOled,
                            isLight = theme.isLight,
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

@Composable
private fun LeftEdgePageCard(
    index: Int,
    hub: LauncherHub,
    phase: LeftPagesMenuPhase,
    openGeneration: Long,
    exitGeneration: Long,
    confirmGlowToken: Long,
    isActive: Boolean,
    isCurrentActiveHub: Boolean,
    isConfirmingPulse: Boolean,
    isPulsingActivity: Boolean,
    activityPulseAlpha: Float,
    isOled: Boolean,
    isLight: Boolean,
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
    val secondaryAccent = remember(hub) { LeftPagesNeonPalette.secondaryAccentForHub(hub) }
    val icon = remember(hub) { LeftPagesNeonPalette.iconForHub(hub) }
    val density = LocalDensity.current

    // 1. Staggered 1-by-1 Top-to-Bottom Cascade Progress (0f = off-screen left, 1f = on-screen)
    val cascadeProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(openGeneration, exitGeneration, phase == LeftPagesMenuPhase.EXITING, reduceMotion) {
        if (reduceMotion) {
            cascadeProgress.snapTo(if (phase == LeftPagesMenuPhase.EXITING) 0f else 1f)
            return@LaunchedEffect
        }
        val staggerDelayMs = LeftPagesMenuLogic.staggerDelayMsForIndex(index)
        if (phase == LeftPagesMenuPhase.EXITING) {
            if (staggerDelayMs > 0L) delay(staggerDelayMs)
            cascadeProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = LeftPagesMenuLogic.ITEM_SLIDE_MS.toInt(),
                    easing = FastOutSlowInEasing
                )
            )
        } else if (phase == LeftPagesMenuPhase.BROWSING) {
            if (cascadeProgress.value <= 0.02f) {
                cascadeProgress.snapTo(0f)
            }
            if (staggerDelayMs > 0L) delay(staggerDelayMs)
            cascadeProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = LeftPagesMenuLogic.ITEM_SLIDE_MS.toInt(),
                    easing = FastOutSlowInEasing
                )
            )
        } else if (phase == LeftPagesMenuPhase.CONFIRMING) {
            if (cascadeProgress.value < 1f) {
                cascadeProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    // 2. Fast 260ms Neon Comet Border Light Chase + 120ms Bright End Flash (380ms total)
    val confirmClock = remember { Animatable(0f) }
    LaunchedEffect(isConfirmingPulse, confirmGlowToken, reduceMotion) {
        if (!isConfirmingPulse || reduceMotion) {
            confirmClock.snapTo(0f)
            return@LaunchedEffect
        }
        confirmClock.snapTo(0f)
        confirmClock.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = LeftPagesMenuLogic.CONFIRM_GLOW_MS.toInt(),
                easing = LinearEasing
            )
        )
    }
    val clockValue = if (isConfirmingPulse && !reduceMotion) confirmClock.value else 0f
    val chaseProgress = if (isConfirmingPulse && !reduceMotion) {
        LeftPagesMenuLogic.borderChaseProgress(clockValue)
    } else {
        0f
    }
    val isBorderChasing = isConfirmingPulse && !reduceMotion &&
        clockValue > 0f && clockValue <= LeftPagesMenuLogic.CONFIRM_CHASE_SPLIT
    val flashIntensity = when {
        isConfirmingPulse && reduceMotion -> 0.72f
        isConfirmingPulse -> LeftPagesMenuLogic.endFlashIntensity(clockValue)
        else -> 0f
    }

    // Reusable paths for zero-allocation perimeter comet tracing
    val perimeterPath = remember { Path() }
    val segmentPath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }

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

    // Outward slide along the left edge when active; flush 0.dp at rest
    val focusOffsetX by animateDpAsState(
        targetValue = if (isActive) 42.dp else 0.dp,
        animationSpec = dpSpring,
        label = "leftPageFocusOffsetX"
    )

    val cardWidth by animateDpAsState(
        targetValue = if (isActive) 272.dp else 218.dp,
        animationSpec = dpSpring,
        label = "leftPageWidth"
    )

    // -16 degrees 3D perspective fold at rest flattening to 0 degrees when active
    val rotationY by animateFloatAsState(
        targetValue = when {
            reduceMotion -> 0f
            isActive -> 0f
            else -> -16f
        },
        animationSpec = floatSpring,
        label = "leftPageRotationY"
    )

    val baseScale by animateFloatAsState(
        targetValue = if (isActive && !reduceMotion) 1.05f else 1.0f,
        animationSpec = floatSpring,
        label = "leftPageScale"
    )
    val effectiveScale = baseScale + if (reduceMotion) 0f else (0.048f * flashIntensity)

    val cardShape = rememberSquaredPageBarShape()
    val restingSurface = when {
        isOled -> Color(0xFF0A0F18).copy(alpha = 0.86f)
        isLight -> Color(0xF0FFFFFF)
        else -> Color(0xFF141B28).copy(alpha = 0.78f)
    }

    val backgroundBrush = if (isActive || isConfirmingPulse) {
        val leadColor = lerp(accent.copy(alpha = 0.46f), Color.White.copy(alpha = 0.94f), flashIntensity * 0.68f)
        val tailColor = lerp(
            (if (isLight) Color(0xF5E2E8F0) else Color(0xFF0E1420).copy(alpha = 0.94f)),
            accent.copy(alpha = 0.82f),
            flashIntensity * 0.74f
        )
        Brush.horizontalGradient(colors = listOf(leadColor, tailColor))
    } else {
        Brush.horizontalGradient(
            colors = listOf(
                restingSurface,
                when { isOled -> Color(0xFF060910).copy(alpha = 0.80f); isLight -> Color(0xE8F1F5F9); else -> Color(0xFF0E141F).copy(alpha = 0.68f) }
            )
        )
    }

    val borderBrush = when {
        isConfirmingPulse && flashIntensity > 0.01f -> {
            val rimStart = lerp(accent, Color.White, 0.45f + 0.55f * flashIntensity)
            val rimEnd = lerp(secondaryAccent, Color.White, 0.35f + 0.65f * flashIntensity)
            Brush.horizontalGradient(colors = listOf(rimStart, rimEnd))
        }
        isConfirmingPulse -> Brush.horizontalGradient(
            colors = listOf(accent.copy(alpha = 0.42f), accent.copy(alpha = 0.70f))
        )
        isActive -> Brush.horizontalGradient(
            colors = listOf(accent.copy(alpha = 0.55f), accent)
        )
        isPulsingActivity -> Brush.horizontalGradient(
            colors = listOf(
                accent.copy(alpha = 0.30f * activityPulseAlpha),
                accent.copy(alpha = 0.92f * activityPulseAlpha)
            )
        )
        isCurrentActiveHub -> Brush.horizontalGradient(
            colors = listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.58f))
        )
        else -> Brush.horizontalGradient(
            colors = listOf(
                if (isLight) Color(0x180F172A) else Color.White.copy(alpha = 0.08f),
                if (isLight) Color(0x300F172A) else Color.White.copy(alpha = 0.20f)
            )
        )
    }

    val borderWidth = when {
        isConfirmingPulse && flashIntensity > 0.01f -> (1.8f + 1.8f * flashIntensity).dp
        isActive || isConfirmingPulse -> 1.8.dp
        isPulsingActivity -> 1.4.dp
        else -> 1.dp
    }

    val offscreenParkingPx = with(density) { (-348).dp.toPx() }
    val focusOffsetPx = with(density) { focusOffsetX.toPx() }
    val cascadeFrac = cascadeProgress.value.coerceIn(0f, 1f)

    // Outer 48dp-tall accessible touch target row framing the 44dp-tall squared visual bar
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                val slideInX = offscreenParkingPx * (1f - cascadeFrac)
                translationX = slideInX + (focusOffsetPx * cascadeFrac)
                alpha = (cascadeFrac * 1.35f).coerceIn(0f, 1f)
                this.rotationY = rotationY
                this.scaleX = effectiveScale
                this.scaleY = effectiveScale
                transformOrigin = TransformOrigin(0f, 0.5f)
                cameraDistance = 14f * density.density
            }
            .width(cardWidth)
            .height(48.dp)
            .hoverable(interactionSource = interactionSource)
            .then(
                if (phase == LeftPagesMenuPhase.BROWSING) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
            .semantics { contentDescription = "${hub.label} page" }
            .testTag("left_pages_card_${hub.name.lowercase()}"),
        contentAlignment = Alignment.CenterStart
    ) {
        // Inner 44dp-tall sharp 90-degree squared bar (exact 6dp visual gap between adjacent bars)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .drawBehind {
                    if (flashIntensity > 0.01f) {
                        val spread = (16.dp.toPx()) * flashIntensity
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.58f * flashIntensity),
                                    accent.copy(alpha = 0.68f * flashIntensity),
                                    secondaryAccent.copy(alpha = 0.28f * flashIntensity),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.48f, size.height * 0.5f),
                                radius = maxOf(size.width * 0.78f, 92f) + spread
                            ),
                            topLeft = Offset(-spread, -spread),
                            size = Size(size.width + spread * 2f, size.height + spread * 2f),
                            cornerRadius = CornerRadius.Zero
                        )
                    }
                }
                .drawWithContent {
                    drawContent()

                    if (isBorderChasing || flashIntensity > 0.01f) {
                        val inset = 1.dp.toPx()
                        val right = (size.width - inset).coerceAtLeast(inset + 1f)
                        val bottom = (size.height - inset).coerceAtLeast(inset + 1f)
                        perimeterPath.reset()
                        perimeterPath.moveTo(inset, inset)
                        perimeterPath.lineTo(right, inset)
                        perimeterPath.lineTo(right, bottom)
                        perimeterPath.lineTo(inset, bottom)
                        perimeterPath.close()

                        if (isBorderChasing) {
                            pathMeasure.setPath(perimeterPath, forceClosed = true)
                            val totalLen = pathMeasure.length
                            if (totalLen > 1f) {
                                val headDist = (chaseProgress * totalLen).coerceIn(0f, totalLen)
                                val tailLen = totalLen * 0.36f

                                fun drawWrappedCometSegment(
                                    segLength: Float,
                                    color: Color,
                                    strokeWidthPx: Float
                                ) {
                                    val startDist = headDist - segLength
                                    val stroke = Stroke(
                                        width = strokeWidthPx,
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Miter
                                    )
                                    if (startDist >= 0f) {
                                        segmentPath.reset()
                                        pathMeasure.getSegment(startDist, headDist, segmentPath, true)
                                        drawPath(path = segmentPath, color = color, style = stroke)
                                    } else {
                                        // Tail wraps from end of perimeter cleanly through 0
                                        segmentPath.reset()
                                        pathMeasure.getSegment(
                                            (totalLen + startDist).coerceIn(0f, totalLen),
                                            totalLen,
                                            segmentPath,
                                            true
                                        )
                                        drawPath(path = segmentPath, color = color, style = stroke)
                                        if (headDist > 0.5f) {
                                            segmentPath.reset()
                                            pathMeasure.getSegment(0f, headDist, segmentPath, true)
                                            drawPath(path = segmentPath, color = color, style = stroke)
                                        }
                                    }
                                }

                                // 1. Soft wide neon halo tail
                                drawWrappedCometSegment(
                                    segLength = tailLen,
                                    color = accent.copy(alpha = 0.44f),
                                    strokeWidthPx = 7.dp.toPx()
                                )
                                // 2. Vibrant mid neon streak
                                drawWrappedCometSegment(
                                    segLength = tailLen * 0.68f,
                                    color = lerp(accent, secondaryAccent, 0.5f).copy(alpha = 0.94f),
                                    strokeWidthPx = 3.4.dp.toPx()
                                )
                                // 3. Blazing hot-white leading filament
                                drawWrappedCometSegment(
                                    segLength = tailLen * 0.24f,
                                    color = Color.White.copy(alpha = 0.98f),
                                    strokeWidthPx = 2.4.dp.toPx()
                                )

                                // 4. Radiant comet spark at the leading point
                                val headPos = pathMeasure.getPosition(headDist)
                                if (headPos != Offset.Unspecified) {
                                    val sparkRadius = 13.dp.toPx()
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                Color.White,
                                                secondaryAccent.copy(alpha = 0.90f),
                                                accent.copy(alpha = 0.45f),
                                                Color.Transparent
                                            ),
                                            center = headPos,
                                            radius = sparkRadius
                                        ),
                                        radius = sparkRadius,
                                        center = headPos
                                    )
                                }
                            }
                        }

                        if (flashIntensity > 0.01f) {
                            // Full-bar bright interior flash wash
                            drawRect(
                                color = lerp(accent, Color.White, 0.78f).copy(alpha = 0.48f * flashIntensity),
                                topLeft = Offset.Zero,
                                size = size
                            )
                            // Blazing white-neon perimeter burst
                            drawPath(
                                path = perimeterPath,
                                color = lerp(accent, Color.White, 0.88f).copy(alpha = flashIntensity),
                                style = Stroke(
                                    width = (2.4f + 2.6f * flashIntensity).dp.toPx(),
                                    join = StrokeJoin.Miter
                                )
                            )
                        }
                    }
                }
                .shadow(
                    elevation = when {
                        isConfirmingPulse -> (18f + 16f * flashIntensity).dp
                        isActive -> 18.dp
                        else -> 5.dp
                    },
                    shape = cardShape,
                    spotColor = if (isActive || isConfirmingPulse) accent else Color.Black,
                    ambientColor = if (isActive || isConfirmingPulse) accent else Color.Black
                )
                .clip(cardShape)
                .background(backgroundBrush)
                .border(width = borderWidth, brush = borderBrush, shape = cardShape)
        ) {
            // Left-edge glowing cyber accent spine
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(if (isActive || isConfirmingPulse) 5.dp else 3.5.dp)
                    .background(
                        when {
                            isConfirmingPulse -> lerp(accent, Color.White, 0.30f + 0.70f * flashIntensity)
                            isActive -> accent
                            isCurrentActiveHub || isPulsingActivity -> accent.copy(alpha = 0.80f)
                            else -> accent.copy(alpha = 0.45f)
                        }
                    )
            )

            // Strictly single-line interior: Icon + Bold Uppercase Title
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 16.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = when {
                        isConfirmingPulse -> Color.White
                        isActive -> if (isLight) Color(0xFF0F172A) else Color.White
                        isCurrentActiveHub -> accent.copy(alpha = 0.94f)
                        else -> if (isLight) Color(0xFF334155) else Color.White.copy(alpha = 0.72f)
                    },
                    modifier = Modifier.size(if (isActive || isConfirmingPulse) 22.dp else 19.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = hub.label.uppercase(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        color = if (isActive || isConfirmingPulse) {
                            if (isLight && !isConfirmingPulse) Color(0xFF0F172A) else Color.White
                        } else {
                            if (isLight) Color(0xFF1E293B).copy(alpha = if (isCurrentActiveHub) 0.95f else 0.80f) else Color.White.copy(alpha = if (isCurrentActiveHub) 0.92f else 0.78f)
                        },
                        fontFamily = CollectorDisplayFontFamily,
                        fontSize = if (isActive || isConfirmingPulse) 14.5.sp else 12.5.sp,
                        fontWeight = if (isActive || isConfirmingPulse) FontWeight.ExtraBold else FontWeight.SemiBold,
                        letterSpacing = 0.85.sp,
                        shadow = if (isActive || isConfirmingPulse) {
                            Shadow(
                                color = lerp(accent, Color.White, flashIntensity * 0.65f).copy(alpha = 0.88f),
                                offset = Offset(0f, 0f),
                                blurRadius = 12f + 12f * flashIntensity
                            )
                        } else {
                            null
                        }
                    )
                )
            }
        }
    }
}
