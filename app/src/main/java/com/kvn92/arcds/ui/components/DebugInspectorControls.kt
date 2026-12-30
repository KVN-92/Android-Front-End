package com.kvn92.arcds.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DebugSectionLabel(
    title: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = title.uppercase(Locale.US),
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = CollectorHudMonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.8.sp
        ),
        color = accentColor,
        modifier = modifier.padding(top = 6.dp, bottom = 2.dp)
    )
}

@Composable
fun DebugChipButton(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    testTag: String? = null
) {
    val shape = RoundedCornerShape(8.dp)
    val bg = if (selected) accentColor.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f)
    val border = if (selected) accentColor.copy(alpha = 0.90f) else Color.White.copy(alpha = 0.16f)
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) accentColor else LauncherColors.TextSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 10.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun DebugSliderRow(
    label: String,
    value: Float?,
    defaultValue: Float,
    min: Float,
    max: Float,
    step: Float,
    accentColor: Color,
    formatValue: (Float) -> String,
    onValueChange: (Float) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeVal = (value ?: defaultValue).coerceIn(min, max)
    val fraction = if (max > min) ((activeVal - min) / (max - min)).coerceIn(0f, 1f) else 0f
    val isModified = value != null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isModified) accentColor.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.03f))
            .border(
                width = 0.8.dp,
                color = if (isModified) accentColor.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.09f),
                shape = RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = if (isModified) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (isModified) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isModified) formatValue(activeVal) else "Def (${formatValue(defaultValue)})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (isModified) accentColor else LauncherColors.TextMuted,
                    maxLines = 1
                )
                if (isModified) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .consoleClickable(onClick = onReset),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reset $label",
                            tint = LauncherColors.TextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.07f))
                    .border(0.7.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                    .consoleClickable {
                        val next = snapStep((activeVal - step).coerceIn(min, max), step)
                        onValueChange(next)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Decrease $label",
                    tint = LauncherColors.TextPrimary,
                    modifier = Modifier.size(14.dp)
                )
            }

            ConsoleMechanicalSlider(
                value = fraction,
                onValueChange = { f ->
                    val raw = min + (max - min) * f
                    onValueChange(snapStep(raw.coerceIn(min, max), step))
                },
                accentColor = if (isModified) accentColor else LauncherColors.TextSecondary,
                segments = 16,
                barHeight = 9.dp,
                touchHeight = 28.dp,
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.07f))
                    .border(0.7.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                    .consoleClickable {
                        val next = snapStep((activeVal + step).coerceIn(min, max), step)
                        onValueChange(next)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase $label",
                    tint = LauncherColors.TextPrimary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun DebugTriStateRow(
    label: String,
    value: Boolean?,
    accentColor: Color,
    onChange: (Boolean?) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.03f))
            .border(0.8.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = LauncherColors.TextPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            DebugChipButton("Def", value == null, accentColor, onClick = { onChange(null) })
            DebugChipButton("On", value == true, LauncherColors.StatusGreen, onClick = { onChange(true) })
            DebugChipButton("Off", value == false, LauncherColors.StatusRed, onClick = { onChange(false) })
        }
    }
}

@Composable
fun DebugHoldToTalkButton(
    label: String,
    isRecording: Boolean,
    rmsLevel: Float,
    accentColor: Color,
    onHoldStart: () -> Unit,
    onHoldEnd: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "debug_hold_to_talk_button"
) {
    val startRef by rememberUpdatedState(onHoldStart)
    val endRef by rememberUpdatedState(onHoldEnd)
    val pulseTransition = rememberInfiniteTransition(label = "micPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "micPulseAlpha"
    )
    val shape = RoundedCornerShape(10.dp)
    val activeColor = if (isRecording) LauncherColors.StatusRed else accentColor

    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clip(shape)
            .background(
                if (isRecording) {
                    LauncherColors.StatusRed.copy(alpha = 0.28f + 0.16f * rmsLevel.coerceIn(0f, 1f))
                } else {
                    accentColor.copy(alpha = 0.18f)
                }
            )
            .border(
                width = if (isRecording) 1.5.dp else 1.dp,
                color = if (isRecording) LauncherColors.StatusRed.copy(alpha = pulseAlpha) else activeColor.copy(alpha = 0.72f),
                shape = shape
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    startRef()
                    waitForUpOrCancellation()
                    endRef()
                }
            }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isRecording) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
            contentDescription = label,
            tint = if (isRecording) LauncherColors.StatusRed else activeColor,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = if (isRecording) "REC..." else label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold
            ),
            color = LauncherColors.TextPrimary,
            maxLines = 1
        )
    }
}

@Composable
fun DebugHoldToCompareButton(
    isComparing: Boolean,
    accentColor: Color,
    onComparingChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val callbackRef by rememberUpdatedState(onComparingChanged)
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("debug_hold_to_compare_button")
            .clip(shape)
            .background(if (isComparing) LauncherColors.AccentAmber.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f))
            .border(
                width = 1.dp,
                color = if (isComparing) LauncherColors.AccentAmber else Color.White.copy(alpha = 0.20f),
                shape = shape
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    callbackRef(true)
                    waitForUpOrCancellation()
                    callbackRef(false)
                }
            }
            .padding(horizontal = 9.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Compare,
            contentDescription = "Hold to Compare Before and After",
            tint = if (isComparing) LauncherColors.AccentAmber else accentColor,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = if (isComparing) "ORIG" else "Compare",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            ),
            color = LauncherColors.TextPrimary,
            maxLines = 1
        )
    }
}

private fun snapStep(value: Float, step: Float): Float {
    if (step <= 0f) return value
    return ((value / step).roundToInt() * step * 1000f).roundToInt() / 1000f
}
