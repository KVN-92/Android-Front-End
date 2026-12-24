package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.LocalSwapFaceButtons

/**
 * Sculpted hardware controller glyph badge paired with an optional action label.
 * Replaces raw `[A]` / `[LB]` bracket text with tactile console button caps.
 */
@Composable
fun ControllerGlyph(
    button: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    tint: Color = LocalPlatformStyle.current.primaryAccent
) {
    val swapFaceButtons = LocalSwapFaceButtons.current
    val rawUpper = button.uppercase()
    val upper = if (swapFaceButtons) {
        when (rawUpper) {
            "A" -> "B"
            "B" -> "A"
            "X" -> "Y"
            "Y" -> "X"
            else -> rawUpper
        }
    } else {
        rawUpper
    }
    val isFaceButton = upper in setOf("A", "B", "X", "Y")
    val capAccent = when (upper) {
        "A" -> Color(0xFF34D399)
        "B" -> Color(0xFFFB7185)
        "X" -> Color(0xFF60A5FA)
        "Y" -> Color(0xFFFBBF24)
        else -> tint
    }
    val shape = when {
        isFaceButton -> CircleShape
        upper == "START" || upper == "SELECT" || upper == "AYN" -> RoundedCornerShape(999.dp)
        else -> RoundedCornerShape(5.dp)
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .sizeIn(
                    minWidth = if (isFaceButton) 18.dp else 24.dp,
                    minHeight = 18.dp
                )
                .clip(shape)
                .background(capAccent.copy(alpha = if (isFaceButton) 0.20f else 0.14f))
                .border(1.dp, capAccent.copy(alpha = 0.72f), shape)
                .padding(horizontal = if (isFaceButton) 4.dp else 6.dp, vertical = 1.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = upper,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (isFaceButton) 9.5.sp else 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp
                ),
                color = if (isFaceButton) capAccent else LauncherColors.TextPrimary,
                maxLines = 1
            )
        }
        if (!actionLabel.isNullOrBlank()) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                color = LauncherColors.TextSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ControllerLegendBar(
    items: List<Pair<String, String>>,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (button, label) ->
            ControllerGlyph(button = button, actionLabel = label)
        }
    }
}
