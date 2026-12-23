package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 1:1 AYN Thor lower controller deck rendered below the simulated dual screens
 * in SIMULATED_DUAL_PORTRAIT mode.
 *
 * Physical layout matches AYN Thor hardware:
 * - Stacked L2/L1 (left) and R1/R2 (right) shoulder triggers along the hinge edge
 * - Left wing:  L3 pill + Left Analog Stick (cyan LED ring) + Select | Cross D-Pad | Home + speaker slit
 * - Center:     Raised sculpted chin bar with recessed dots flanking the AYN button
 * - Right wing: Start + X-top/Y-left/A-right/B-bottom diamond | Right Analog Stick (cyan LED ring) + R3 pill | Back/Return + speaker slit
 *
 * Emits the exact same ControllerCommand and stick vector inputs as real hardware.
 */
@Composable
fun VirtualControllerStrip(
    onCommand: (ControllerCommand) -> Unit,
    onLeftStickChange: (x: Float, y: Float) -> Unit,
    onRightStickChange: (x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val chassisSurface = Color(0xFF0E1219)
    val bezelLine = Color(0xFF232B3A)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF090C12), chassisSurface)
                )
            )
            .border(width = 1.dp, color = bezelLine)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Shoulder / Trigger Hinge Bar (stacked L2/L1 on left, R1/R2 on right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShoulderKey("L2", width = 48.dp, isTrigger = true) { onCommand(ControllerCommand.TRIGGER_L2) }
                ShoulderKey("L1", width = 48.dp, isTrigger = false) { onCommand(ControllerCommand.PREV_HUB) }
            }

            // Clean sculpted hinge bar (no telemetry readout pill)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF1A212E))
                    .border(0.5.dp, Color(0xFF2E3749), RoundedCornerShape(3.dp))
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShoulderKey("R1", width = 48.dp, isTrigger = false) { onCommand(ControllerCommand.NEXT_HUB) }
                ShoulderKey("R2", width = 48.dp, isTrigger = true) { onCommand(ControllerCommand.TRIGGER_R2) }
            }
        }

        // Main Control Deck (Left Wing | Center Chin | Right Wing)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Wing: Stick+L3+Select on top -> D-Pad middle -> Speaker+Home bottom
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StickClickPill("L3") { onCommand(ControllerCommand.LEFT_STICK_CLICK) }
                    }

                    AnalogThumbstick(
                        size = 54.dp,
                        onVectorChange = onLeftStickChange,
                        onStickClick = { onCommand(ControllerCommand.LEFT_STICK_CLICK) }
                    )

                    SmallUtilityButton(
                        label = "SEL",
                        onClick = { onCommand(ControllerCommand.SELECT) }
                    )
                }

                ThorDpad(
                    onDirection = onCommand,
                    size = 76.dp
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SpeakerSlit()
                    RoundIconButton(
                        icon = Icons.Rounded.Home,
                        contentDescription = "Home",
                        tint = LauncherColors.FocusCyan,
                        onClick = { onCommand(ControllerCommand.HOME) }
                    )
                }
            }

            // Center Sculpted Chin Column (AYN center button)
            Column(
                modifier = Modifier
                    .width(92.dp)
                    .fillMaxHeight()
                    .padding(horizontal = 6.dp),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChinAccentDot()
                    AynCenterButton { onCommand(ControllerCommand.TOGGLE_QUICK_PANEL) }
                    ChinAccentDot()
                }
            }

            // Right Wing: Start+ABXY on top -> Right Stick+R3 middle -> Back+Speaker bottom
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SmallUtilityButton(
                        label = "ST",
                        onClick = { onCommand(ControllerCommand.TOGGLE_QUICK_PANEL) }
                    )

                    ThorAbxyDiamond(
                        onCommand = onCommand,
                        size = 76.dp
                    )

                    Spacer(modifier = Modifier.width(12.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.width(24.dp))
                    AnalogThumbstick(
                        size = 54.dp,
                        onVectorChange = onRightStickChange,
                        onStickClick = { onCommand(ControllerCommand.RIGHT_STICK_CLICK) }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    StickClickPill("R3") { onCommand(ControllerCommand.RIGHT_STICK_CLICK) }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoundIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = LauncherColors.TextPrimary,
                        onClick = { onCommand(ControllerCommand.BACK) }
                    )
                    SpeakerSlit()
                }
            }
        }
    }
}

@Composable
private fun ShoulderKey(
    label: String,
    width: Dp,
    isTrigger: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val bg = when {
        pressed -> LauncherColors.FocusCyanSoft
        isTrigger -> Color(0xFF171D28)
        else -> Color(0xFF1E2634)
    }
    val border = if (pressed) LauncherColors.FocusCyan else Color(0xFF333E52)

    Box(
        modifier = Modifier
            .width(width)
            .height(if (isTrigger) 26.dp else 24.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(7.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (pressed) LauncherColors.FocusCyan else LauncherColors.TextPrimary
        )
    }
}

@Composable
private fun StickClickPill(
    label: String,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (pressed) LauncherColors.FocusCyanSoft else Color(0xFF18202D))
            .border(
                width = 1.dp,
                color = if (pressed) LauncherColors.FocusCyan else Color(0xFF313C50),
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            color = if (pressed) LauncherColors.FocusCyan else LauncherColors.TextSecondary
        )
    }
}

@Composable
private fun SmallUtilityButton(
    label: String,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (pressed) LauncherColors.FocusCyanSoft else Color(0xFF1A212E))
            .border(1.dp, if (pressed) LauncherColors.FocusCyan else Color(0xFF333F54), CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
            color = if (pressed) LauncherColors.FocusCyan else LauncherColors.TextSecondary
        )
    }
}

@Composable
private fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (pressed) LauncherColors.FocusCyanSoft else Color(0xFF1A212E))
            .border(1.dp, if (pressed) LauncherColors.FocusCyan else Color(0xFF333F54), CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (pressed) LauncherColors.FocusCyan else tint,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun AynCenterButton(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .width(44.dp)
            .height(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (pressed) LauncherColors.FocusCyanSoft else Color(0xFF1A2230))
            .border(
                width = 1.dp,
                color = if (pressed) LauncherColors.FocusCyan else Color(0xFF3A465D),
                shape = RoundedCornerShape(6.dp)
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "AYN",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold),
            color = if (pressed) LauncherColors.FocusCyan else LauncherColors.TextPrimary
        )
    }
}

@Composable
private fun ChinAccentDot() {
    Box(
        modifier = Modifier
            .size(9.dp)
            .clip(CircleShape)
            .background(Color(0xFF171E2A))
            .border(0.75.dp, Color(0xFF2D374A), CircleShape)
    )
}

@Composable
private fun SpeakerSlit() {
    Box(
        modifier = Modifier
            .width(34.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0xFF05070A))
            .border(0.5.dp, Color(0xFF222A38), RoundedCornerShape(2.dp))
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
                color = Color(0xFF070A0F),
                radius = radius
            )
            drawCircle(
                color = LauncherColors.FocusCyan.copy(alpha = if (isActive) 0.42f else 0.16f),
                radius = radius * 0.84f,
                style = Stroke(width = if (isActive) 6.dp.toPx() else 4.dp.toPx())
            )
            drawCircle(
                color = LauncherColors.FocusCyan.copy(alpha = if (isActive) 0.95f else 0.55f),
                radius = radius * 0.78f,
                style = Stroke(width = 1.6.dp.toPx())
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
                        colors = listOf(Color(0xFF1F2735), Color(0xFF10151E))
                    )
                )
                .border(
                    width = 1.5.dp,
                    color = if (isActive) LauncherColors.FocusCyan else Color(0xFF3A455A),
                    shape = CircleShape
                )
        )
    }
}

@Composable
private fun ThorDpad(
    onDirection: (ControllerCommand) -> Unit,
    size: Dp
) {
    val armSize = size * 0.34f
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        // Center hub plate
        Box(
            modifier = Modifier
                .size(armSize)
                .background(Color(0xFF19202D))
        )
        DpadArm(
            direction = DpadDirection.UP,
            armSize = armSize,
            modifier = Modifier.align(Alignment.TopCenter),
            onClick = { onDirection(ControllerCommand.MOVE_UP) }
        )
        DpadArm(
            direction = DpadDirection.DOWN,
            armSize = armSize,
            modifier = Modifier.align(Alignment.BottomCenter),
            onClick = { onDirection(ControllerCommand.MOVE_DOWN) }
        )
        DpadArm(
            direction = DpadDirection.LEFT,
            armSize = armSize,
            modifier = Modifier.align(Alignment.CenterStart),
            onClick = { onDirection(ControllerCommand.MOVE_LEFT) }
        )
        DpadArm(
            direction = DpadDirection.RIGHT,
            armSize = armSize,
            modifier = Modifier.align(Alignment.CenterEnd),
            onClick = { onDirection(ControllerCommand.MOVE_RIGHT) }
        )
    }
}

private enum class DpadDirection { UP, DOWN, LEFT, RIGHT }

@Composable
private fun DpadArm(
    direction: DpadDirection,
    armSize: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val arrowColor = if (pressed) LauncherColors.FocusCyan else LauncherColors.TextSecondary

    Box(
        modifier = modifier
            .size(armSize)
            .clip(RoundedCornerShape(6.dp))
            .background(if (pressed) LauncherColors.FocusCyanSoft else Color(0xFF1C2432))
            .border(
                width = 1.dp,
                color = if (pressed) LauncherColors.FocusCyan else Color(0xFF313D52),
                shape = RoundedCornerShape(6.dp)
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(10.dp)) {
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
    size: Dp
) {
    val btnSize = size * 0.34f
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        FaceDiamondButton(
            label = "X",
            accent = Color(0xFF38BDF8),
            buttonSize = btnSize,
            modifier = Modifier.align(Alignment.TopCenter),
            onClick = { onCommand(ControllerCommand.ACTION_X) }
        )
        FaceDiamondButton(
            label = "Y",
            accent = Color(0xFF34D399),
            buttonSize = btnSize,
            modifier = Modifier.align(Alignment.CenterStart),
            onClick = { onCommand(ControllerCommand.ACTION_Y) }
        )
        FaceDiamondButton(
            label = "A",
            accent = Color(0xFFF87171),
            buttonSize = btnSize,
            modifier = Modifier.align(Alignment.CenterEnd),
            onClick = { onCommand(ControllerCommand.CONFIRM) }
        )
        FaceDiamondButton(
            label = "B",
            accent = Color(0xFFFBBF24),
            buttonSize = btnSize,
            modifier = Modifier.align(Alignment.BottomCenter),
            onClick = { onCommand(ControllerCommand.BACK) }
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
            .background(if (pressed) accent.copy(alpha = 0.28f) else Color(0xFF19202D))
            .border(
                width = 1.4.dp,
                color = if (pressed) accent else accent.copy(alpha = 0.72f),
                shape = CircleShape
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (pressed) Color.White else accent
        )
    }
}
