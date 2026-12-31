package com.kvn92.arcds.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LauncherControllerPalette
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalSwapFaceButtons
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 1:1 AYN Thor lower controller deck rendered below the simulated dual screens
 * in SIMULATED_DUAL_PORTRAIT mode, sized dynamically via BoxWithConstraints
 * to fill available deck space with comfortable touch targets.
 *
 * Physical layout matches AYN Thor hardware:
 * - Wide L2/L1 (left) and R1/R2 (right) shoulder triggers along the hinge edge
 * - Left wing:  Left Analog Stick (cyan LED ring) with L3 & SELECT corner pills | Cross D-Pad
 * - Right wing: X-top/Y-left/A-right/B-bottom diamond with START corner pill | Right Analog Stick (cyan LED ring) with R3 corner pill
 * - Bottom bar: HOME button | sculpted AYN center button | BACK/Return button
 *
 * Emits the exact same ControllerCommand and stick vector inputs as real hardware.
 */
@Composable
fun VirtualControllerStrip(
    onCommand: (ControllerCommand) -> Unit,
    onCommandPress: ((ControllerCommand) -> Unit)? = null,
    onCommandRelease: ((ControllerCommand) -> Unit)? = null,
    onLeftStickChange: (x: Float, y: Float) -> Unit,
    onRightStickChange: (x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier,
    swapFaceButtons: Boolean = LocalSwapFaceButtons.current
) {
    val isLight = LocalConsoleTheme.current.isLight
    val chassisTop = if (isLight) LauncherControllerPalette.PadShellTopLight else LauncherControllerPalette.PadShellTop
    val chassisSurface = if (isLight) LauncherControllerPalette.PadShellBottomLight else LauncherControllerPalette.PadShellBottom
    val bezelLine = if (isLight) LauncherControllerPalette.PadButtonBorderLight else LauncherControllerPalette.PadBezelLine

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(chassisTop, chassisSurface)
                )
            )
            .border(width = 1.dp, color = bezelLine)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        val shoulderBarHeight = (maxHeight * 0.13f).coerceIn(38.dp, 48.dp)
        val bottomBarHeight = (maxHeight * 0.12f).coerceIn(36.dp, 46.dp)
        val wingWidth = ((maxWidth - 20.dp) / 2f).coerceAtLeast(130.dp)
        val slotHeight = ((maxHeight - shoulderBarHeight - bottomBarHeight - 20.dp) / 2f).coerceAtLeast(76.dp)
        val clusterSize = minOf(wingWidth * 0.80f, slotHeight * 0.96f).coerceIn(88.dp, 146.dp)
        val stickSize = minOf(wingWidth * 0.62f, slotHeight * 0.90f).coerceIn(76.dp, 118.dp)

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top Shoulder / Trigger Hinge Bar (wide L2/L1 on left, R1/R2 on right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(shoulderBarHeight),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShoulderKey(
                        label = "L2",
                        isTrigger = true,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onPress = { (onCommandPress ?: onCommand)(ControllerCommand.TRIGGER_L2) },
                        onRelease = { onCommandRelease?.invoke(ControllerCommand.TRIGGER_L2) }
                    ) { onCommand(ControllerCommand.TRIGGER_L2) }
                    ShoulderKey(
                        label = "L1",
                        isTrigger = false,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) { onCommand(ControllerCommand.PREV_HUB) }
                }

                // Compact sculpted hinge accent
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(LauncherControllerPalette.PadHingeFill)
                        .border(0.5.dp, LauncherControllerPalette.PadHingeBorder, RoundedCornerShape(3.dp))
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShoulderKey(
                        label = "R1",
                        isTrigger = false,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) { onCommand(ControllerCommand.NEXT_HUB) }
                    ShoulderKey(
                        label = "R2",
                        isTrigger = true,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onPress = { (onCommandPress ?: onCommand)(ControllerCommand.TRIGGER_R2) },
                        onRelease = { onCommandRelease?.invoke(ControllerCommand.TRIGGER_R2) }
                    ) { onCommand(ControllerCommand.TRIGGER_R2) }
                }
            }

            // Middle Main Controls Row (Left Wing | Right Wing — full width, no dead center column)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Wing: Stick + L3/SELECT corner pills on top -> Cross D-Pad below
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        AnalogThumbstick(
                            size = stickSize,
                            onVectorChange = onLeftStickChange,
                            onStickClick = { onCommand(ControllerCommand.LEFT_STICK_CLICK) },
                            modifier = Modifier.align(Alignment.Center)
                        )
                        StickClickPill(
                            label = "L3",
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .zIndex(1f)
                                .width(46.dp)
                                .height(34.dp)
                        ) { onCommand(ControllerCommand.LEFT_STICK_CLICK) }
                        UtilityPillButton(
                            label = "SELECT",
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .zIndex(1f)
                                .width(52.dp)
                                .height(34.dp)
                        ) { onCommand(ControllerCommand.SELECT) }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        ThorDpad(
                            onDirectionPress = { cmd -> (onCommandPress ?: onCommand)(cmd) },
                            onDirectionRelease = { cmd -> onCommandRelease?.invoke(cmd) },
                            size = clusterSize
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Right Wing: X/Y/A/B Diamond + START corner pill on top -> Right Stick + R3 below
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        ThorAbxyDiamond(
                            onCommand = onCommand,
                            size = clusterSize,
                            swapFaceButtons = swapFaceButtons,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(start = 14.dp)
                        )
                        UtilityPillButton(
                            label = "START",
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .zIndex(1f)
                                .width(50.dp)
                                .height(34.dp)
                        ) { onCommand(ControllerCommand.TOGGLE_QUICK_PANEL) }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        AnalogThumbstick(
                            size = stickSize,
                            onVectorChange = onRightStickChange,
                            onStickClick = { onCommand(ControllerCommand.RIGHT_STICK_CLICK) },
                            modifier = Modifier.align(Alignment.Center)
                        )
                        StickClickPill(
                            label = "R3",
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .zIndex(1f)
                                .width(46.dp)
                                .height(34.dp)
                        ) { onCommand(ControllerCommand.RIGHT_STICK_CLICK) }
                    }
                }
            }

            // Bottom System & Chin Bar (HOME | AYN | BACK)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(bottomBarHeight),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SystemIconPillButton(
                        label = "HOME",
                        icon = Icons.Rounded.Home,
                        tint = LauncherColors.FocusCyan,
                        modifier = Modifier
                            .width(68.dp)
                            .fillMaxHeight(),
                        onClick = { onCommand(ControllerCommand.HOME) }
                    )
                    SpeakerSlit()
                }

                Row(
                    modifier = Modifier.fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChinAccentDot()
                    AynCenterButton(
                        modifier = Modifier
                            .width(76.dp)
                            .fillMaxHeight()
                    ) { onCommand(ControllerCommand.TOGGLE_QUICK_PANEL) }
                    ChinAccentDot()
                }

                Row(
                    modifier = Modifier.fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SpeakerSlit()
                    SystemIconPillButton(
                        label = "BACK",
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        tint = LauncherColors.TextPrimary,
                        modifier = Modifier
                            .width(68.dp)
                            .fillMaxHeight(),
                        onClick = { onCommand(ControllerCommand.BACK) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ShoulderKey(
    label: String,
    isTrigger: Boolean,
    modifier: Modifier = Modifier,
    onPress: (() -> Unit)? = null,
    onRelease: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val clickPressed by interaction.collectIsPressedAsState()
    var holdPressed by remember { mutableStateOf(false) }
    val pressed = if (isTrigger && onPress != null) holdPressed else clickPressed
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnRelease by rememberUpdatedState(onRelease)

    val bg = when {
        pressed -> LauncherColors.FocusCyanSoft
        isTrigger -> LauncherControllerPalette.PadTriggerFill
        else -> LauncherControllerPalette.PadShoulderFill
    }
    val border = if (pressed) LauncherColors.FocusCyan else LauncherControllerPalette.PadButtonBorder

    val pressModifier = if (isTrigger && onPress != null) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                holdPressed = true
                currentOnPress?.invoke()
                try {
                    waitForUpOrCancellation()
                } finally {
                    holdPressed = false
                    currentOnRelease?.invoke()
                }
            }
        }
    } else {
        Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(1.2.dp, border, RoundedCornerShape(9.dp))
            .then(pressModifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            ),
            color = if (pressed) LauncherColors.FocusCyan else LauncherColors.TextPrimary
        )
    }
}

@Composable
private fun StickClickPill(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (pressed) LauncherColors.FocusCyanSoft else if (LocalConsoleTheme.current.isLight) LauncherControllerPalette.PadButtonFillLight else LauncherControllerPalette.PadButtonFill)
            .border(
                width = 1.dp,
                color = if (pressed) LauncherColors.FocusCyan else if (LocalConsoleTheme.current.isLight) LauncherControllerPalette.PadButtonBorderLight else LauncherControllerPalette.PadButtonBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            ),
            color = if (pressed) LauncherColors.FocusCyan else LauncherColors.TextSecondary
        )
    }
}

@Composable
private fun UtilityPillButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (pressed) LauncherColors.FocusCyanSoft else LauncherControllerPalette.PadHingeFill)
            .border(
                width = 1.dp,
                color = if (pressed) LauncherColors.FocusCyan else LauncherControllerPalette.PadButtonBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            ),
            color = if (pressed) LauncherColors.FocusCyan else LauncherColors.TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun SystemIconPillButton(
    label: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (pressed) LauncherColors.FocusCyanSoft else LauncherControllerPalette.PadHingeFill)
            .border(
                width = 1.dp,
                color = if (pressed) LauncherColors.FocusCyan else LauncherControllerPalette.PadButtonBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (pressed) LauncherColors.FocusCyan else tint,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            ),
            color = if (pressed) LauncherColors.FocusCyan else LauncherColors.TextPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun AynCenterButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (pressed) LauncherColors.FocusCyanSoft else LauncherControllerPalette.PadCenterFill)
            .border(
                width = 1.2.dp,
                color = if (pressed) LauncherColors.FocusCyan else LauncherControllerPalette.PadCenterBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "AYN",
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.Bold
            ),
            color = if (pressed) LauncherColors.FocusCyan else LauncherColors.TextPrimary
        )
    }
}

@Composable
private fun ChinAccentDot() {
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(LauncherControllerPalette.PadTriggerFill)
            .border(0.75.dp, LauncherControllerPalette.PadHingeBorder, CircleShape)
    )
}

@Composable
private fun SpeakerSlit() {
    Box(
        modifier = Modifier
            .width(20.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(LauncherControllerPalette.PadSpeakerFill)
            .border(0.5.dp, LauncherControllerPalette.PadSpeakerBorder, RoundedCornerShape(2.dp))
    )
}

/**
 * Draggable spring-back Hall-effect-style analog thumbstick with cyan LED socket ring.
 * A quick tap (< 180ms and < 8dp drag) fires L3/R3 stick click without interfering with drags.
 */
@Composable
private fun AnalogThumbstick(
    size: Dp,
    onVectorChange: (x: Float, y: Float) -> Unit,
    onStickClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val maxRadiusPx = remember(size, density) { with(density) { (size * 0.28f).toPx() } }
    val tapSlopPx = remember(density) { with(density) { 8.dp.toPx() } }

    var stickOffset by remember { mutableStateOf(Offset.Zero) }
    var isActive by remember { mutableStateOf(false) }

    val currentVectorCallback by rememberUpdatedState(onVectorChange)
    val currentClickCallback by rememberUpdatedState(onStickClick)

    Box(
        modifier = modifier
            .size(size)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downTime = down.uptimeMillis
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    var maxTravel = 0f
                    isActive = true

                    fun dispatch(pos: Offset) {
                        val delta = pos - center
                        val dist = hypot(delta.x, delta.y)
                        maxTravel = maxOf(maxTravel, hypot(pos.x - down.position.x, pos.y - down.position.y))
                        val clamped = if (dist > maxRadiusPx && dist > 0f) {
                            delta * (maxRadiusPx / dist)
                        } else {
                            delta
                        }
                        stickOffset = clamped
                        currentVectorCallback(
                            (clamped.x / maxRadiusPx).coerceIn(-1f, 1f),
                            (clamped.y / maxRadiusPx).coerceIn(-1f, 1f)
                        )
                    }

                    dispatch(down.position)
                    var lastTime = downTime
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        lastTime = change.uptimeMillis
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        dispatch(change.position)
                        change.consume()
                    }

                    val elapsed = lastTime - downTime
                    if (elapsed < 180L && maxTravel < tapSlopPx) {
                        currentClickCallback()
                    }
                    stickOffset = Offset.Zero
                    isActive = false
                    currentVectorCallback(0f, 0f)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Recessed socket + illuminated cyan LED ring matching AYN Thor
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = this.size.minDimension / 2f
            drawCircle(
                color = LauncherControllerPalette.StickWellFill,
                radius = radius
            )
            drawCircle(
                color = LauncherColors.FocusCyan.copy(alpha = if (isActive) 0.42f else 0.16f),
                radius = radius * 0.85f,
                style = Stroke(width = if (isActive) 7.dp.toPx() else 5.dp.toPx())
            )
            drawCircle(
                color = LauncherColors.FocusCyan.copy(alpha = if (isActive) 0.95f else 0.55f),
                radius = radius * 0.79f,
                style = Stroke(width = 1.8.dp.toPx())
            )
        }

        // Concave spring-back thumb cap
        Box(
            modifier = Modifier
                .offset { IntOffset(stickOffset.x.roundToInt(), stickOffset.y.roundToInt()) }
                .size(size * 0.58f)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(LauncherControllerPalette.StickKnobTop, LauncherControllerPalette.StickKnobBottom)
                    )
                )
                .border(
                    width = 1.8.dp,
                    color = if (isActive) LauncherColors.FocusCyan else LauncherControllerPalette.StickKnobBorder,
                    shape = CircleShape
                )
        )
    }
}

@Composable
private fun ThorDpad(
    onDirectionPress: (ControllerCommand) -> Unit,
    onDirectionRelease: (ControllerCommand) -> Unit,
    size: Dp
) {
    val armSize = size * 0.36f
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        // Center hub plate
        Box(
            modifier = Modifier
                .size(armSize)
                .background(LauncherControllerPalette.PadButtonFill)
        )
        DpadArm(
            direction = DpadDirection.UP,
            armSize = armSize,
            modifier = Modifier.align(Alignment.TopCenter),
            onPress = { onDirectionPress(ControllerCommand.MOVE_UP) },
            onRelease = { onDirectionRelease(ControllerCommand.MOVE_UP) }
        )
        DpadArm(
            direction = DpadDirection.DOWN,
            armSize = armSize,
            modifier = Modifier.align(Alignment.BottomCenter),
            onPress = { onDirectionPress(ControllerCommand.MOVE_DOWN) },
            onRelease = { onDirectionRelease(ControllerCommand.MOVE_DOWN) }
        )
        DpadArm(
            direction = DpadDirection.LEFT,
            armSize = armSize,
            modifier = Modifier.align(Alignment.CenterStart),
            onPress = { onDirectionPress(ControllerCommand.MOVE_LEFT) },
            onRelease = { onDirectionRelease(ControllerCommand.MOVE_LEFT) }
        )
        DpadArm(
            direction = DpadDirection.RIGHT,
            armSize = armSize,
            modifier = Modifier.align(Alignment.CenterEnd),
            onPress = { onDirectionPress(ControllerCommand.MOVE_RIGHT) },
            onRelease = { onDirectionRelease(ControllerCommand.MOVE_RIGHT) }
        )
    }
}

private enum class DpadDirection { UP, DOWN, LEFT, RIGHT }

@Composable
private fun DpadArm(
    direction: DpadDirection,
    armSize: Dp,
    modifier: Modifier = Modifier,
    onPress: () -> Unit,
    onRelease: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnRelease by rememberUpdatedState(onRelease)
    val arrowColor = if (pressed) LauncherColors.FocusCyan else LauncherColors.TextSecondary

    Box(
        modifier = modifier
            .size(armSize)
            .clip(RoundedCornerShape(8.dp))
            .background(if (pressed) LauncherColors.FocusCyanSoft else if (LocalConsoleTheme.current.isLight) LauncherControllerPalette.PadButtonFillLight else LauncherControllerPalette.PadButtonFillAlt)
            .border(
                width = 1.2.dp,
                color = if (pressed) LauncherColors.FocusCyan else if (LocalConsoleTheme.current.isLight) LauncherControllerPalette.PadButtonBorderLight else LauncherControllerPalette.PadButtonBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    currentOnPress()
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        pressed = false
                        currentOnRelease()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(15.dp)) {
            val w = this.size.width
            val h = this.size.height
            val path = Path().apply {
                when (direction) {
                    DpadDirection.UP -> {
                        moveTo(w / 2f, 0f)
                        lineTo(w, h)
                        lineTo(0f, h)
                    }
                    DpadDirection.DOWN -> {
                        moveTo(0f, 0f)
                        lineTo(w, 0f)
                        lineTo(w / 2f, h)
                    }
                    DpadDirection.LEFT -> {
                        moveTo(w, 0f)
                        lineTo(w, h)
                        lineTo(0f, h / 2f)
                    }
                    DpadDirection.RIGHT -> {
                        moveTo(0f, 0f)
                        lineTo(w, h / 2f)
                        lineTo(0f, h)
                    }
                }
                close()
            }
            drawPath(path = path, color = arrowColor)
        }
    }
}

/**
 * Exact AYN Thor printed face-button diamond:
 * X (top), Y (left), A (right), B (bottom).
 */
@Composable
private fun ThorAbxyDiamond(
    onCommand: (ControllerCommand) -> Unit,
    size: Dp,
    swapFaceButtons: Boolean = false,
    modifier: Modifier = Modifier
) {
    val btnSize = size * 0.36f
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        FaceDiamondButton(
            label = "X",
            accent = LauncherControllerPalette.FaceBlue,
            buttonSize = btnSize,
            modifier = Modifier.align(Alignment.TopCenter),
            onClick = {
                onCommand(if (swapFaceButtons) ControllerCommand.ACTION_Y else ControllerCommand.ACTION_X)
            }
        )
        FaceDiamondButton(
            label = "Y",
            accent = LauncherControllerPalette.FaceGreen,
            buttonSize = btnSize,
            modifier = Modifier.align(Alignment.CenterStart),
            onClick = {
                onCommand(if (swapFaceButtons) ControllerCommand.ACTION_X else ControllerCommand.ACTION_Y)
            }
        )
        FaceDiamondButton(
            label = "A",
            accent = LauncherControllerPalette.FaceRed,
            buttonSize = btnSize,
            modifier = Modifier.align(Alignment.CenterEnd),
            onClick = {
                onCommand(if (swapFaceButtons) ControllerCommand.BACK else ControllerCommand.CONFIRM)
            }
        )
        FaceDiamondButton(
            label = "B",
            accent = LauncherControllerPalette.FaceYellow,
            buttonSize = btnSize,
            modifier = Modifier.align(Alignment.BottomCenter),
            onClick = {
                onCommand(if (swapFaceButtons) ControllerCommand.CONFIRM else ControllerCommand.BACK)
            }
        )
    }
}

@Composable
private fun FaceDiamondButton(
    label: String,
    accent: Color,
    buttonSize: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(if (pressed) accent.copy(alpha = 0.28f) else LauncherControllerPalette.PadButtonFill)
            .border(
                width = 1.6.dp,
                color = if (pressed) accent else accent.copy(alpha = 0.78f),
                shape = CircleShape
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            ),
            color = if (pressed) Color.White else accent
        )
    }
}
