package com.kvn92.arcds.ui.components

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.core.system.SystemStatusSnapshot
import com.kvn92.arcds.data.model.ArcDsBrand
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.LeftPagesMenuLogic
import com.kvn92.arcds.data.model.LeftPagesMenuPhase
import com.kvn92.arcds.data.model.LeftPagesMenuState
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherMenuTypography
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalReduceMotion
import com.kvn92.arcds.ui.theme.PlatformVisualStyle

/**
 * Neon Cyber palette and iconography for the 5-page Left Blade Menu and Dual-Screen live glow sync.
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

@Composable
fun rememberSquaredPageBarShape(): Shape = RectangleShape

/**
 * Legacy-compatible top corner HUD kept exported for callers that embed brand + vitals directly.
 */
@Composable
fun FloatingCornerHud(
    systemStatus: SystemStatusSnapshot,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") accentColor: Color = ArcDsBrandColors.ElectricCyan,
    appName: String = ArcDsBrand.APP_NAME
) {
    val hudTheme = LocalConsoleTheme.current
    val batteryTint = when {
        systemStatus.isCharging -> Color(0xFF00E676)
        systemStatus.batteryPercent <= 15 -> Color(0xFFFF5252)
        systemStatus.batteryPercent <= 30 -> Color(0xFFFFB300)
        else -> hudTheme.textStrong.copy(alpha = 0.95f)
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
                contentDescription = "Wi-Fi",
                tint = when {
                    systemStatus.isWifiConnected -> hudTheme.textStrong.copy(alpha = 0.95f)
                    systemStatus.isWifiEnabled -> hudTheme.textPrimary.copy(alpha = 0.58f)
                    else -> hudTheme.textMuted.copy(alpha = 0.50f)
                },
                modifier = Modifier.size(26.dp)
            )
            Icon(
                imageVector = Icons.Rounded.Bluetooth,
                contentDescription = "Bluetooth",
                tint = if (systemStatus.isBluetoothEnabled) {
                    hudTheme.textStrong.copy(alpha = 0.95f)
                } else {
                    hudTheme.textMuted.copy(alpha = 0.50f)
                },
                modifier = Modifier.size(26.dp)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (systemStatus.isCharging) {
                        Icons.Rounded.BatteryChargingFull
                    } else {
                        Icons.Rounded.BatteryStd
                    },
                    contentDescription = "Battery",
                    tint = batteryTint,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = "${systemStatus.batteryPercent}%",
                    style = TextStyle(
                        color = hudTheme.textStrong.copy(alpha = 0.95f),
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    )
                )
            }
            Text(
                text = systemStatus.clockText,
                style = TextStyle(
                    color = hudTheme.textStrong,
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                )
            )
        }
    }
}

/**
 * Full-height, 35%-width curved Left Pages Blade paired symmetrically with the right-side twin blades.
 * Slides in/out as a single unified piece (~220ms) with a sweeping 28dp convex right edge, glowing
 * per-page neon rim, top ArcDS brand header, 5 centered box-free contoured page rows, and bottom
 * docked Wi-Fi / Bluetooth / Battery % / Clock footer.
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
    val isLight = theme.isLight
    val density = LocalDensity.current

    if (state.isPresenting) {
        BackHandler(onBack = onCancelTouch)
    }

    val targetNeonAccent = remember(state.hoveredHub) {
        LeftPagesNeonPalette.accentForHub(state.hoveredHub)
    }
    val dynamicAccent by animateColorAsState(
        targetValue = targetNeonAccent,
        animationSpec = if (reduceMotion) snap() else spring(stiffness = Spring.StiffnessMediumLow),
        label = "leftBladeAccent"
    )

    // Unified single-piece 220ms blade slide (0f = off-screen left, 1f = docked flush left)
    val slideAnim = remember { Animatable(if (state.isPresenting) 1f else 0f) }
    LaunchedEffect(state.phase, state.openGeneration, state.exitGeneration, reduceMotion) {
        val target = if (state.phase == LeftPagesMenuPhase.EXITING || state.phase == LeftPagesMenuPhase.HIDDEN) 0f else 1f
        if (reduceMotion) {
            slideAnim.snapTo(target)
        } else {
            slideAnim.animateTo(
                targetValue = target,
                animationSpec = tween(
                    durationMillis = LeftPagesMenuLogic.ITEM_SLIDE_MS.toInt(),
                    easing = FastOutSlowInEasing
                )
            )
        }
    }

    // Brief 110ms neon rim confirm flash before immediate close
    val confirmClock = remember { Animatable(0f) }
    val isConfirming = state.phase == LeftPagesMenuPhase.CONFIRMING
    LaunchedEffect(isConfirming, state.confirmGlowToken, reduceMotion) {
        if (!isConfirming || reduceMotion) {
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
    val confirmFlash = if (isConfirming && !reduceMotion) {
        LeftPagesMenuLogic.endFlashIntensity(confirmClock.value)
    } else if (isConfirming) {
        0.65f
    } else {
        0f
    }

    val shouldAnimateActivityPulse = !reduceMotion &&
        state.isVisible &&
        (hasActiveDownloadsOrScrape || hasAppUpdateReady)
    val activityPulseAlpha = if (shouldAnimateActivityPulse) {
        val infinite = rememberInfiniteTransition(label = "leftBladeActivityPulse")
        val anim by infinite.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "leftBladeActivityBorderAlpha"
        )
        anim
    } else {
        0.85f
    }

    val canLiveBlurStage = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        !reduceMotion &&
        !batterySaverMode

    val bladeBow = SIDE_BLADE_CURVE_BOW_DP
    val bladeShape = remember { LeftCurvedGuideBladeShape(bladeBow) }
    val bladeTokens = remember(theme.themePack, dynamicAccent) {
        FrostedBladeVisualTokens.forTheme(theme, dynamicAccent)
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Closed Left-Edge Swipe-In Strip & Touch-Only Floating Menu Trigger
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
                                        when {
                                            isOled -> Color.Black.copy(alpha = 0.88f)
                                            isLight -> Color(0xEBF8FAFC)
                                            else -> Color(0xFF0C121D).copy(alpha = 0.86f)
                                        },
                                        activeConsoleAccent.copy(alpha = 0.24f)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = activeConsoleAccent.copy(alpha = 0.62f),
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

        // 2. Open / Confirming / Exiting Full-Height 34% Frosted Concave Left Blade
        if (state.isVisible) {
            val openProgress = slideAnim.value
            val scrimAlpha = bladeTokens.scrimAlpha * openProgress

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("left_pages_menu_overlay")
            ) {
                // Soft dim scrim over uncovered stage (tap outside dismisses)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(bladeTokens.scrimColor.copy(alpha = scrimAlpha))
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

                // 34% full-height frosted left blade with sweeping 30dp inward concave right curve
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .fillMaxWidth(SIDE_BLADE_OPEN_WIDTH_FRACTION)
                        .widthIn(min = SIDE_BLADE_MIN_WIDTH_DP)
                        .graphicsLayer {
                            translationX = -size.width * (1f - slideAnim.value)
                        }
                        .clip(bladeShape)
                        .background(Brush.verticalGradient(listOf(bladeTokens.fillTop, bladeTokens.fillBottom)))
                        .drawWithContent {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        bladeTokens.outerGlow,
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.24f, size.height * 0.50f),
                                    radius = maxOf(size.width, size.height) * 0.72f
                                )
                            )
                            drawContent()
                            drawLeftGuideBladeRim(
                                bowDp = bladeBow,
                                accentColor = dynamicAccent,
                                isLight = isLight,
                                confirmFlash = confirmFlash,
                                tokens = bladeTokens
                            )
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .testTag("left_pages_menu_column")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(
                                WindowInsets.statusBars
                                    .union(WindowInsets.displayCutout)
                                    .only(WindowInsetsSides.Top + WindowInsetsSides.Start)
                            )
                            .padding(end = 36.dp, top = 18.dp, bottom = 14.dp)
                    ) {
                        // Top unboxed ArcDS emblem + wordmark
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(start = 20.dp, bottom = 12.dp)
                        ) {
                            ArcDsBrandMark(
                                size = 32.dp,
                                primaryGlow = ArcDsBrandColors.ElectricCyan,
                                secondaryGlow = ArcDsBrandColors.CobaltGlow
                            )
                            Text(
                                text = ArcDsBrand.APP_NAME,
                                style = TextStyle(
                                    color = theme.textStrong,
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.8.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                        }
                        ConsoleHairlineDivider(
                            modifier = Modifier.padding(start = 20.dp),
                            color = bladeTokens.dividerColor
                        )

                        // Vertically centered 5 open contoured page rows (flush far-left accent bar)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.Start
                        ) {
                            LeftPagesMenuLogic.ORDERED_HUBS.forEach { hub ->
                                val isHoveredOrFocused = state.hoveredHub == hub
                                val isCurrentActiveHub = activeHub == hub
                                val isConfirmingThis = isConfirming && isHoveredOrFocused
                                val isPulsingActivity = when (hub) {
                                    LauncherHub.DOWNLOADS -> hasActiveDownloadsOrScrape
                                    LauncherHub.SETTINGS -> hasAppUpdateReady
                                    else -> false
                                }
                                LeftBladePageRow(
                                    hub = hub,
                                    isActive = isHoveredOrFocused,
                                    isCurrentActiveHub = isCurrentActiveHub,
                                    isConfirmingPulse = isConfirmingThis,
                                    confirmFlash = confirmFlash,
                                    isPulsingActivity = isPulsingActivity,
                                    activityPulseAlpha = activityPulseAlpha,
                                    isLight = isLight,
                                    reduceMotion = reduceMotion,
                                    onHover = { onHoverHubTouch(hub) },
                                    onClick = { onSelectHubTouch(hub) }
                                )
                            }
                        }

                        ConsoleHairlineDivider(
                            modifier = Modifier.padding(start = 20.dp),
                            color = bladeTokens.dividerColor
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        // Docked system vitals footer (Wi-Fi, Bluetooth, Battery %, Clock)
                        val batteryTint = when {
                            systemStatus.isCharging -> Color(0xFF00C853)
                            systemStatus.batteryPercent <= 15 -> Color(0xFFFF5252)
                            systemStatus.batteryPercent <= 30 -> Color(0xFFFFB300)
                            else -> theme.textSecondary
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (systemStatus.isWifiEnabled || systemStatus.isWifiConnected) {
                                        Icons.Rounded.Wifi
                                    } else {
                                        Icons.Rounded.WifiOff
                                    },
                                    contentDescription = "Wi-Fi",
                                    tint = if (systemStatus.isWifiConnected) theme.textStrong else theme.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Bluetooth,
                                    contentDescription = "Bluetooth",
                                    tint = if (systemStatus.isBluetoothEnabled) theme.textStrong else theme.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (systemStatus.isCharging) {
                                            Icons.Rounded.BatteryChargingFull
                                        } else {
                                            Icons.Rounded.BatteryStd
                                        },
                                        contentDescription = "Battery",
                                        tint = batteryTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "${systemStatus.batteryPercent}%",
                                        style = TextStyle(
                                            color = theme.textPrimary,
                                            fontFamily = CollectorHudMonoFontFamily,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                            Text(
                                text = systemStatus.clockText,
                                style = TextStyle(
                                    color = theme.textStrong,
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                maxLines = 1
                            )
                        }

                        if (!isTouchOnlyMode) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ControllerGlyph(button = "A", actionLabel = "Open", tint = dynamicAccent, scale = 0.78f)
                                ControllerGlyph(button = "B", actionLabel = "Close", tint = theme.textMuted, scale = 0.78f)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeftBladePageRow(
    hub: LauncherHub,
    isActive: Boolean,
    isCurrentActiveHub: Boolean,
    isConfirmingPulse: Boolean,
    confirmFlash: Float,
    isPulsingActivity: Boolean,
    activityPulseAlpha: Float,
    isLight: Boolean,
    reduceMotion: Boolean,
    onHover: () -> Unit,
    onClick: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPointerHovered by interactionSource.collectIsHoveredAsState()
    LaunchedEffect(isPointerHovered) {
        if (isPointerHovered) onHover()
    }

    val accent = remember(hub) { LeftPagesNeonPalette.accentForHub(hub) }
    val icon = remember(hub) { LeftPagesNeonPalette.iconForHub(hub) }
    val focusProgress by animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(150, easing = FastOutSlowInEasing),
        label = "leftBladeRowFocus"
    )
    val flash = if (isConfirmingPulse) confirmFlash else 0f
    val washAlpha = (if (isLight) 0.14f else 0.22f) * focusProgress + flash * 0.24f
    val titleColor = when {
        isActive -> theme.textStrong
        isCurrentActiveHub -> theme.textPrimary
        else -> theme.textSecondary
    }
    val iconTint = when {
        isActive -> lerp(accent, if (isLight) theme.textStrong else Color.White, flash * 0.55f)
        isCurrentActiveHub -> accent.copy(alpha = 0.85f)
        else -> theme.textMuted
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .hoverable(interactionSource)
            .background(
                if (washAlpha > 0.005f) {
                    Brush.horizontalGradient(
                        0.0f to accent.copy(alpha = washAlpha.coerceAtMost(0.50f)),
                        0.82f to accent.copy(alpha = (washAlpha * 0.36f).coerceAtMost(0.28f)),
                        1.0f to Color.Transparent
                    )
                } else {
                    SolidColorTransparent
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag("left_pages_card_${hub.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Flush far-left 4dp vertical accent indicator bar matching reference design
        Box(
            modifier = Modifier
                .width(4.dp)
                .height((40f * focusProgress.coerceAtLeast(if (isCurrentActiveHub) 0.45f else 0f)).dp)
                .background(
                    when {
                        isActive -> lerp(accent, Color.White, flash * 0.6f)
                        isCurrentActiveHub -> accent.copy(alpha = 0.55f)
                        else -> Color.Transparent
                    }
                )
        )

        SlidingCenterRailRowLayout(
            centerProgress = 0f,
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            mainContent = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(LauncherMenuTypography.iconSizeDp(focusProgress).dp)
                    )
                    Text(
                        text = hub.label,
                        style = LauncherMenuTypography.labelStyle(
                            focusProgress = focusProgress,
                            highlighted = isActive || isCurrentActiveHub
                        ),
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }
            },
            trailingContent = {
                if (isPulsingActivity) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = activityPulseAlpha))
                    )
                } else if (isCurrentActiveHub && !isActive) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.65f))
                    )
                }
            }
        )
    }
}

private val SolidColorTransparent = Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
