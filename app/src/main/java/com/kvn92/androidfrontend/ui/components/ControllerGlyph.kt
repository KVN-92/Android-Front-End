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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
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
    tint: Color = LocalPlatformStyle.current.primaryAccent,
    uniformThemeAccent: Boolean = false,
    dropShadow: Boolean = false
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
    val capAccent = if (uniformThemeAccent) {
        tint
    } else {
        when (upper) {
            "A" -> Color(0xFF34D399)
            "B" -> Color(0xFFFB7185)
            "X" -> Color(0xFF60A5FA)
            "Y" -> Color(0xFFFBBF24)
            else -> tint
        }
    }
    val shape = when {
        isFaceButton -> CircleShape
        upper == "START" || upper == "SELECT" || upper == "AYN" -> RoundedCornerShape(999.dp)
        else -> RoundedCornerShape(5.dp)
    }
    val textShadow = if (dropShadow) {
        Shadow(
            color = Color.Black.copy(alpha = 0.90f),
            offset = Offset(0f, 1.5f),
            blurRadius = 5f
        )
    } else {
        null
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .sizeIn(
                    minWidth = if (isFaceButton) 19.dp else 25.dp,
                    minHeight = 19.dp
                )
                .then(
                    if (dropShadow) {
                        Modifier.shadow(
                            elevation = 4.dp,
                            shape = shape,
                            ambientColor = Color.Black,
                            spotColor = Color.Black
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(shape)
                .then(
                    if (dropShadow) {
                        Modifier.background(Color.Black.copy(alpha = 0.46f))
                    } else {
                        Modifier
                    }
                )
                .background(
                    capAccent.copy(
                        alpha = when {
                            uniformThemeAccent -> 0.24f
                            isFaceButton -> 0.20f
                            else -> 0.14f
                        }
                    )
                )
                .border(
                    width = 1.dp,
                    color = capAccent.copy(alpha = if (uniformThemeAccent) 0.88f else 0.72f),
                    shape = shape
                )
                .padding(horizontal = if (isFaceButton) 4.dp else 6.dp, vertical = 1.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = upper,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (isFaceButton) 9.5.sp else 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp,
                    shadow = textShadow
                ),
                color = if (isFaceButton || uniformThemeAccent) capAccent else LauncherColors.TextPrimary,
                maxLines = 1
            )
        }
        if (!actionLabel.isNullOrBlank()) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = if (uniformThemeAccent) CollectorDisplayFontFamily else MaterialTheme.typography.labelSmall.fontFamily,
                    fontWeight = if (uniformThemeAccent) FontWeight.Medium else MaterialTheme.typography.labelSmall.fontWeight,
                    letterSpacing = 0.2.sp,
                    shadow = textShadow
                ),
                color = if (dropShadow) LauncherColors.TextPrimary.copy(alpha = 0.94f) else LauncherColors.TextSecondary,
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
