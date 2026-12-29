package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.TopPageVisorPhase
import com.kvn92.androidfrontend.data.model.TopPageVisorState
import com.kvn92.androidfrontend.data.model.TriggerPulseSide
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay

/**
 * Flush top-edge curved visor for LT / RT page switching across the 5 ArcDS hubs:
 * Library, RomM, RetroAchievements, Downloads, and Settings.
 */
@Composable
fun TopPageVisorOverlay(
    state: TopPageVisorState,
    activeHub: LauncherHub,
    hasActiveDownloadsOrScrape: Boolean,
    hasAppUpdateReady: Boolean,
    onSelectHubTouch: (LauncherHub) -> Unit,
    onTriggerTouchStep: (Int) -> Unit,
    onOpenFromTouch: () -> Unit,
    onCancelTouch: () -> Unit,
    modifier: Modifier = Modifier,
    showAutoHideGrabber: Boolean = true
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK

    val targetStyle = remember(state.hoveredHub, activeHub, state.isVisible) {
        ConsolePlatformPalette.forHub(if (state.isVisible) state.hoveredHub else activeHub)
    }
    val visorAccent by animateColorAsState(
        targetValue = targetStyle.primaryAccent,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 240, easing = FastOutSlowInEasing),
        label = "topVisorAccent"
    )
    val visorSecondary by animateColorAsState(
        targetValue = targetStyle.secondaryAccent,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 240, easing = FastOutSlowInEasing),
        label = "topVisorSecondary"
    )

    // Smooth trigger glow pulses on LT / RT pull
    val leftPulseAnim = remember { Animatable(0f) }
    val rightPulseAnim = remember { Animatable(0f) }
    LaunchedEffect(state.triggerPulseToken, state.triggerPulseSide) {
        when (state.triggerPulseSide) {
            TriggerPulseSide.LEFT -> {
                leftPulseAnim.snapTo(1f)
                leftPulseAnim.animateTo(0f, tween(if (reduceMotion) 0 else 360, easing = FastOutSlowInEasing))
            }
            TriggerPulseSide.RIGHT -> {
                rightPulseAnim.snapTo(1f)
                rightPulseAnim.animateTo(0f, tween(if (reduceMotion) 0 else 360, easing = FastOutSlowInEasing))
            }
            TriggerPulseSide.NONE -> Unit
        }
    }

    // Glowing dwell progress ring around the focused icon
    val dwellProgress = remember { Animatable(0f) }
    LaunchedEffect(state.phase, state.countdownToken, state.dwellDurationMs, state.isSameAsActiveHub) {
        when (state.phase) {
            TopPageVisorPhase.HIDDEN -> dwellProgress.snapTo(0f)
            TopPageVisorPhase.CONFIRMING -> dwellProgress.snapTo(1f)
            TopPageVisorPhase.BROWSING -> {
                dwellProgress.snapTo(0f)
                if (!state.isSameAsActiveHub && state.dwellDurationMs > 0L) {
                    dwellProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = state.dwellDurationMs.toInt().coerceAtLeast(100),
                            easing = LinearEasing
                        )
                    )
                }
            }
        }
    }

    val confirmGlowAlpha by animateFloatAsState(
        targetValue = if (state.phase == TopPageVisorPhase.CONFIRMING) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 180),
        label = "topVisorConfirmGlow"
    )

    // Subtle auto-hiding top-edge grabber pill (appears briefly on hub change, fades to minimal whisper)
    val grabberAlpha = remember { Animatable(0.45f) }
    LaunchedEffect(activeHub, state.isVisible) {
        if (state.isVisible) {
            grabberAlpha.snapTo(0f)
        } else if (showAutoHideGrabber) {
            grabberAlpha.animateTo(0.45f, tween(220))
            delay(2_800L)
            grabberAlpha.animateTo(0.14f, tween(700))
        }
    }

    val topSafeInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        // Invisible top-edge swipe-down & tap trigger strip when visor is hidden
        if (!state.isVisible) {
            var swipeAccum by remember { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(topSafeInsets)
                    .height(26.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { swipeAccum = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                swipeAccum += dragAmount
                                if (swipeAccum > 30f) {
                                    swipeAccum = -9999f
                                    onOpenFromTouch()
                                }
                            }
                        )
                    }
                    .testTag("top_page_visor_touch_trigger"),
                contentAlignment = Alignment.TopCenter
            ) {
                if (showAutoHideGrabber) {
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .width(44.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = grabberAlpha.value))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onOpenFromTouch
                            )
                            .testTag("top_page_visor_grabber")
                    )
                }
            }
        }

        // Gliding Top Page Visor
        AnimatedVisibility(
            visible = state.isVisible,
            enter = if (reduceMotion) {
                fadeIn(tween(80))
            } else {
                slideInVertically(
                    animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
                    initialOffsetY = { -it }
                ) + fadeIn(tween(durationMillis = 240, easing = FastOutSlowInEasing))
            },
            exit = if (reduceMotion) {
                fadeOut(tween(80))
            } else {
                slideOutVertically(
                    animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
                    targetOffsetY = { -(it * 1.15f).toInt() }
                ) + fadeOut(tween(durationMillis = 500, easing = FastOutSlowInEasing))
            }
        ) {
            val visorShape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)
            val surfaceBrush = Brush.verticalGradient(
                colors = if (isOled) {
                    listOf(
                        Color(0xFF04070D).copy(alpha = 0.96f),
                        Color(0xFF09111E).copy(alpha = 0.93f)
                    )
                } else {
                    listOf(
                        theme.glassSurfaceStrong.copy(alpha = 0.95f),
                        theme.glassSurface.copy(alpha = 0.92f)
                    )
                }
            )

            var closeDragAccum by remember { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .windowInsetsPadding(topSafeInsets)
                    .padding(horizontal = 14.dp)
                    .widthIn(min = 320.dp, max = 660.dp)
                    .shadow(
                        elevation = 18.dp,
                        shape = visorShape,
                        ambientColor = visorAccent.copy(alpha = 0.42f),
                        spotColor = visorAccent.copy(alpha = 0.50f)
                    )
                    .clip(visorShape)
                    .background(surfaceBrush)
                    .border(
                        width = if (confirmGlowAlpha > 0.2f) 1.5.dp else 1.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                visorAccent.copy(alpha = 0.30f + 0.45f * confirmGlowAlpha),
                                visorSecondary.copy(alpha = 0.55f + 0.35f * confirmGlowAlpha),
                                visorAccent.copy(alpha = 0.30f + 0.45f * confirmGlowAlpha)
                            )
                        ),
                        shape = visorShape
                    )
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { closeDragAccum = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                closeDragAccum += dragAmount
                                if (closeDragAccum < -36f) {
                                    closeDragAccum = 9999f
                                    onCancelTouch()
                                }
                            }
                        )
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("top_page_visor_bar")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Left Trigger physical badge (tap steps left)
                    VisorTriggerCapButton(
                        token = "LT",
                        pulse = leftPulseAnim.value,
                        accent = visorAccent,
                        onClick = { onTriggerTouchStep(-1) },
                        testTag = "top_page_visor_lt_button"
                    )

                    // 5 Hub Icons with horizontally expanding focused label & circular dwell ring
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LauncherHub.entries.forEach { hub ->
                            val isHovered = hub == state.hoveredHub
                            val isCurrent = hub == activeHub
                            val showDot = when (hub) {
                                LauncherHub.DOWNLOADS -> hasActiveDownloadsOrScrape
                                LauncherHub.SETTINGS -> hasAppUpdateReady
                                else -> false
                            }
                            VisorHubIconItem(
                                hub = hub,
                                isFocused = isHovered,
                                isCurrentActive = isCurrent,
                                isConfirming = isHovered && state.phase == TopPageVisorPhase.CONFIRMING,
                                isSameHubPause = isHovered && state.isSameAsActiveHub,
                                dwellProgress = if (isHovered) dwellProgress.value else 0f,
                                showStatusDot = showDot,
                                accent = visorAccent,
                                secondaryAccent = visorSecondary,
                                reduceMotion = reduceMotion,
                                onClick = { onSelectHubTouch(hub) }
                            )
                        }
                    }

                    // Right Trigger physical badge (tap steps right)
                    VisorTriggerCapButton(
                        token = "RT",
                        pulse = rightPulseAnim.value,
                        accent = visorAccent,
                        onClick = { onTriggerTouchStep(1) },
                        testTag = "top_page_visor_rt_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun VisorTriggerCapButton(
    token: String,
    pulse: Float,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val scale = 1f + 0.10f * pulse
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.08f + 0.24f * pulse))
            .border(
                width = 1.dp,
                color = accent.copy(alpha = 0.22f + 0.58f * pulse),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
        ) {
            ControllerGlyph(
                button = token,
                tint = accent,
                scale = 0.96f
            )
        }
    }
}

@Composable
private fun VisorHubIconItem(
    hub: LauncherHub,
    isFocused: Boolean,
    isCurrentActive: Boolean,
    isConfirming: Boolean,
    isSameHubPause: Boolean,
    dwellProgress: Float,
    showStatusDot: Boolean,
    accent: Color,
    secondaryAccent: Color,
    reduceMotion: Boolean,
    onClick: () -> Unit
) {
    val hubStyle = remember(hub) { ConsolePlatformPalette.forHub(hub) }
    val itemAccent = if (isFocused) accent else hubStyle.primaryAccent
    val iconScale by animateFloatAsState(
        targetValue = when {
            isConfirming -> 1.16f
            isFocused -> 1.08f
            else -> 0.96f
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 180, easing = FastOutSlowInEasing),
        label = "visorIconScale_${hub.name}"
    )

    val pillShape = RoundedCornerShape(24.dp)
    val bgColor by animateColorAsState(
        targetValue = when {
            isConfirming -> itemAccent.copy(alpha = 0.30f)
            isFocused -> itemAccent.copy(alpha = 0.16f)
            isCurrentActive -> Color.White.copy(alpha = 0.06f)
            else -> Color.Transparent
        },
        animationSpec = tween(if (reduceMotion) 0 else 180),
        label = "visorPillBg_${hub.name}"
    )

    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(pillShape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = if (isFocused) 10.dp else 4.dp)
            .testTag("top_page_visor_hub_${hub.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Icon + glowing circular dwell progress ring + optional status dot
        Box(
            modifier = Modifier.size(40.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isFocused) {
                Canvas(modifier = Modifier.size(38.dp)) {
                    val strokePx = 2.6.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    // Subtle base track
                    drawArc(
                        color = itemAccent.copy(alpha = if (isSameHubPause) 0.45f else 0.22f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    // Active glowing progress ring filling around focused icon
                    val sweep = if (isSameHubPause) 360f else (dwellProgress.coerceIn(0f, 1f) * 360f)
                    if (sweep > 0.5f) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(itemAccent, secondaryAccent, Color.White, itemAccent)
                            ),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(
                                width = if (isConfirming) strokePx * 1.35f else strokePx,
                                cap = StrokeCap.Round
                            )
                        )
                    }
                }
            }

            Icon(
                imageVector = visorHubIcon(hub),
                contentDescription = hub.label,
                tint = when {
                    isConfirming -> Color.White
                    isFocused -> Color.White
                    isCurrentActive -> itemAccent
                    else -> LauncherColors.TextSecondary
                },
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )

            // Active page subtle anchor indicator when another hub is hovered
            if (isCurrentActive && !isFocused) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 2.dp)
                        .size(width = 10.dp, height = 2.5.dp)
                        .clip(CircleShape)
                        .background(itemAccent.copy(alpha = 0.85f))
                )
            }

            // Subtle notification dot strictly on Downloads (active queue/scrape) & Settings (app update ready)
            if (showStatusDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 4.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            if (hub == LauncherHub.SETTINGS) Color(0xFF34D399) else Color(0xFF38BDF8)
                        )
                        .border(1.dp, Color(0xFF04070D), CircleShape)
                        .testTag("top_page_visor_dot_${hub.name.lowercase()}")
                )
            }
        }

        // Focused icon expands horizontally to reveal the hub title
        AnimatedVisibility(
            visible = isFocused,
            enter = if (reduceMotion) fadeIn(tween(0)) else expandHorizontally(tween(200)) + fadeIn(tween(180)),
            exit = if (reduceMotion) fadeOut(tween(0)) else shrinkHorizontally(tween(160)) + fadeOut(tween(120))
        ) {
            Text(
                text = visorShortLabel(hub),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 0.4.sp
                ),
                color = if (isConfirming) Color.White else LauncherColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 4.dp)
            )
        }
    }
}

private fun visorHubIcon(hub: LauncherHub): ImageVector = when (hub) {
    LauncherHub.LIBRARY -> Icons.Rounded.SportsEsports
    LauncherHub.ROMM -> Icons.Rounded.CloudSync
    LauncherHub.RETRO_ACHIEVEMENTS -> Icons.Rounded.EmojiEvents
    LauncherHub.DOWNLOADS -> Icons.Rounded.Download
    LauncherHub.SETTINGS -> Icons.Rounded.Settings
}

private fun visorShortLabel(hub: LauncherHub): String = when (hub) {
    LauncherHub.RETRO_ACHIEVEMENTS -> "Achievements"
    else -> hub.label
}
