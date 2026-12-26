package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.data.model.ButtonGlyphStyle
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalButtonGlyphStyle
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.LocalSwapFaceButtons

private enum class PlayStationFaceSymbol { CROSS, CIRCLE, SQUARE, TRIANGLE }

private data class MappedButtonGlyph(
    val displayLabel: String,
    val color: Color,
    val isFaceButton: Boolean,
    val psSymbol: PlayStationFaceSymbol? = null
)

private fun mapButtonGlyph(
    canonicalUpper: String,
    style: ButtonGlyphStyle,
    defaultTint: Color
): MappedButtonGlyph {
    val isFace = canonicalUpper in setOf("A", "B", "X", "Y")
    return when (style) {
        ButtonGlyphStyle.AYN -> MappedButtonGlyph(
            displayLabel = canonicalUpper,
            color = when (canonicalUpper) {
                "A" -> Color(0xFF34D399)
                "B" -> Color(0xFFFB7185)
                "X" -> Color(0xFF60A5FA)
                "Y" -> Color(0xFFFBBF24)
                else -> defaultTint
            },
            isFaceButton = isFace
        )
        ButtonGlyphStyle.NINTENDO -> MappedButtonGlyph(
            displayLabel = when (canonicalUpper) {
                "LB" -> "L"
                "RB" -> "R"
                "LT" -> "ZL"
                "RT" -> "ZR"
                "LB/RB" -> "L/R"
                "LT/RT" -> "ZL/ZR"
                "SELECT" -> "−"
                "START" -> "+"
                else -> canonicalUpper
            },
            color = when (canonicalUpper) {
                "A" -> Color(0xFFE11D48)
                "B" -> Color(0xFFFACC15)
                "X" -> Color(0xFF2563EB)
                "Y" -> Color(0xFF22C55E)
                else -> defaultTint
            },
            isFaceButton = isFace
        )
        ButtonGlyphStyle.PLAYSTATION -> MappedButtonGlyph(
            displayLabel = when (canonicalUpper) {
                "LB" -> "L1"
                "RB" -> "R1"
                "LT" -> "L2"
                "RT" -> "R2"
                "LB/RB" -> "L1/R1"
                "LT/RT" -> "L2/R2"
                "SELECT" -> "SHARE"
                "START" -> "OPT"
                else -> canonicalUpper
            },
            color = when (canonicalUpper) {
                "A" -> Color(0xFF60A5FA)
                "B" -> Color(0xFFF87171)
                "X" -> Color(0xFFF472B6)
                "Y" -> Color(0xFF34D399)
                else -> defaultTint
            },
            isFaceButton = isFace,
            psSymbol = when (canonicalUpper) {
                "A" -> PlayStationFaceSymbol.CROSS
                "B" -> PlayStationFaceSymbol.CIRCLE
                "X" -> PlayStationFaceSymbol.SQUARE
                "Y" -> PlayStationFaceSymbol.TRIANGLE
                else -> null
            }
        )
        ButtonGlyphStyle.XBOX -> MappedButtonGlyph(
            displayLabel = when (canonicalUpper) {
                "SELECT" -> "VIEW"
                "START" -> "MENU"
                else -> canonicalUpper
            },
            color = when (canonicalUpper) {
                "A" -> Color(0xFF22C55E)
                "B" -> Color(0xFFEF4444)
                "X" -> Color(0xFF3B82F6)
                "Y" -> Color(0xFFFACC15)
                else -> defaultTint
            },
            isFaceButton = isFace
        )
        ButtonGlyphStyle.DREAMCAST -> MappedButtonGlyph(
            displayLabel = when (canonicalUpper) {
                "LB", "LT" -> "L"
                "RB", "RT" -> "R"
                "LB/RB", "LT/RT" -> "L/R"
                "SELECT" -> "SEL"
                else -> canonicalUpper
            },
            color = when (canonicalUpper) {
                "A" -> Color(0xFFEF4444)
                "B" -> Color(0xFF2563EB)
                "X" -> Color(0xFFFACC15)
                "Y" -> Color(0xFF22C55E)
                else -> defaultTint
            },
            isFaceButton = isFace
        )
    }
}

/**
 * Sculpted hardware controller glyph badge paired with an optional action label.
 * Supports AYN (default), Nintendo, PlayStation (Canvas vector shapes), Xbox, and Dreamcast styles.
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
    val glyphStyle = LocalButtonGlyphStyle.current
    val rawUpper = button.uppercase()
    val canonicalUpper = if (swapFaceButtons) {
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
    val mapped = mapButtonGlyph(canonicalUpper, glyphStyle, tint)
    val isFaceButton = mapped.isFaceButton
    val capAccent = if (uniformThemeAccent) tint else mapped.color
    val shape = if (isFaceButton) CircleShape else RoundedCornerShape(5.dp)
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
            if (mapped.psSymbol != null) {
                PlayStationFaceGlyphIcon(
                    symbol = mapped.psSymbol,
                    color = if (uniformThemeAccent) tint else capAccent,
                    modifier = Modifier.size(10.dp)
                )
            } else {
                Text(
                    text = mapped.displayLabel,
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
private fun PlayStationFaceGlyphIcon(
    symbol: PlayStationFaceSymbol,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 1.65.dp.toPx()
        val pad = strokeWidth * 0.65f
        val left = pad
        val top = pad
        val right = size.width - pad
        val bottom = size.height - pad
        when (symbol) {
            PlayStationFaceSymbol.CROSS -> {
                drawLine(color, Offset(left, top), Offset(right, bottom), strokeWidth, StrokeCap.Round)
                drawLine(color, Offset(right, top), Offset(left, bottom), strokeWidth, StrokeCap.Round)
            }
            PlayStationFaceSymbol.CIRCLE -> {
                drawCircle(
                    color = color,
                    radius = (minOf(right - left, bottom - top) / 2f).coerceAtLeast(1f),
                    center = Offset(size.width / 2f, size.height / 2f),
                    style = Stroke(width = strokeWidth)
                )
            }
            PlayStationFaceSymbol.SQUARE -> {
                drawRect(
                    color = color,
                    topLeft = Offset(left, top),
                    size = Size((right - left).coerceAtLeast(1f), (bottom - top).coerceAtLeast(1f)),
                    style = Stroke(width = strokeWidth, join = StrokeJoin.Round)
                )
            }
            PlayStationFaceSymbol.TRIANGLE -> {
                val path = Path().apply {
                    moveTo(size.width / 2f, top)
                    lineTo(right, bottom)
                    lineTo(left, bottom)
                    close()
                }
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = strokeWidth, join = StrokeJoin.Round, cap = StrokeCap.Round)
                )
            }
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
