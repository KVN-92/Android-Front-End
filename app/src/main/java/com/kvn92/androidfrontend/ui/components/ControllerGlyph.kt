package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.data.model.ButtonGlyphStyle
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalButtonGlyphStyle
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.LocalSwapFaceButtons

internal enum class PhysicalGlyphShape {
    FACE_ROUND,
    BUMPER_LEFT,
    BUMPER_RIGHT,
    TRIGGER_LEFT,
    TRIGGER_RIGHT,
    STICK_CLICK,
    NINTENDO_PLUS,
    NINTENDO_MINUS,
    XBOX_VIEW,
    XBOX_MENU,
    PS_LOZENGE,
    DREAMCAST_TRIANGLE,
    SYSTEM_RECT
}

internal enum class GlyphVectorIcon {
    PS_CROSS,
    PS_CIRCLE,
    PS_SQUARE,
    PS_TRIANGLE,
    XBOX_VIEW_WINDOWS,
    XBOX_MENU_LINES
}

internal data class PhysicalCapSpec(
    val label: String,
    val shape: PhysicalGlyphShape,
    val capTopColorHex: Long,
    val capBottomColorHex: Long,
    val borderColorHex: Long,
    val contentColorHex: Long,
    val outerRingColorHex: Long? = null,
    val vectorIcon: GlyphVectorIcon? = null,
    val isFaceButton: Boolean
)

/**
 * Pure-Kotlin resolver mapping canonical controller button tokens onto real-world
 * hardware cap silhouettes and authentic manufacturer color palettes.
 */
internal object ControllerGlyphSpecResolver {
    private val FACE_TOKENS = setOf("A", "B", "X", "Y")

    fun resolveTokens(rawButton: String, swapFaceButtons: Boolean): List<String> {
        val upper = rawButton.trim().uppercase()
        return when (upper) {
            "LB/RB", "L1/R1", "L/R" -> listOf("LB", "RB")
            "LT/RT", "L2/R2", "ZL/ZR" -> listOf("LT", "RT")
            "L3/R3" -> listOf("L3", "R3")
            else -> {
                val mapped = if (swapFaceButtons) {
                    when (upper) {
                        "A" -> "B"
                        "B" -> "A"
                        "X" -> "Y"
                        "Y" -> "X"
                        else -> upper
                    }
                } else {
                    upper
                }
                listOf(mapped)
            }
        }
    }

    fun resolveCap(canonicalToken: String, style: ButtonGlyphStyle): PhysicalCapSpec {
        val token = canonicalToken.trim().uppercase()
        val isFace = token in FACE_TOKENS
        return when (style) {
            ButtonGlyphStyle.AYN -> when (token) {
                "A", "B", "X", "Y" -> PhysicalCapSpec(
                    label = token,
                    shape = PhysicalGlyphShape.FACE_ROUND,
                    capTopColorHex = 0xFF2B313D,
                    capBottomColorHex = 0xFF171B22,
                    borderColorHex = 0xFF64748B,
                    contentColorHex = 0xFFF8FAFC,
                    isFaceButton = true
                )
                "LB" -> darkShoulderCap("LB", PhysicalGlyphShape.BUMPER_LEFT, 0xFF2B313D, 0xFF171B22, 0xFF64748B)
                "RB" -> darkShoulderCap("RB", PhysicalGlyphShape.BUMPER_RIGHT, 0xFF2B313D, 0xFF171B22, 0xFF64748B)
                "LT" -> darkShoulderCap("LT", PhysicalGlyphShape.TRIGGER_LEFT, 0xFF2B313D, 0xFF171B22, 0xFF64748B)
                "RT" -> darkShoulderCap("RT", PhysicalGlyphShape.TRIGGER_RIGHT, 0xFF2B313D, 0xFF171B22, 0xFF64748B)
                "L3", "R3" -> darkStickCap(token, 0xFF2B313D, 0xFF171B22, 0xFF64748B)
                "SELECT" -> darkSystemCap("SEL", 0xFF2B313D, 0xFF171B22, 0xFF64748B)
                "START" -> darkSystemCap("START", 0xFF2B313D, 0xFF171B22, 0xFF64748B)
                else -> PhysicalCapSpec(
                    label = token,
                    shape = PhysicalGlyphShape.SYSTEM_RECT,
                    capTopColorHex = 0xFF2B313D,
                    capBottomColorHex = 0xFF171B22,
                    borderColorHex = 0xFF64748B,
                    contentColorHex = 0xFFF8FAFC,
                    isFaceButton = isFace
                )
            }
            ButtonGlyphStyle.NINTENDO -> when (token) {
                "A" -> PhysicalCapSpec(
                    label = "A",
                    shape = PhysicalGlyphShape.FACE_ROUND,
                    capTopColorHex = 0xFFEF233C,
                    capBottomColorHex = 0xFFB91C1C,
                    borderColorHex = 0xFFFF6B7A,
                    contentColorHex = 0xFFFFFFFF,
                    isFaceButton = true
                )
                "B" -> PhysicalCapSpec(
                    label = "B",
                    shape = PhysicalGlyphShape.FACE_ROUND,
                    capTopColorHex = 0xFFEAB308,
                    capBottomColorHex = 0xFFA16207,
                    borderColorHex = 0xFFFDE047,
                    contentColorHex = 0xFFFFFFFF,
                    isFaceButton = true
                )
                "X" -> PhysicalCapSpec(
                    label = "X",
                    shape = PhysicalGlyphShape.FACE_ROUND,
                    capTopColorHex = 0xFF2563EB,
                    capBottomColorHex = 0xFF1E40AF,
                    borderColorHex = 0xFF60A5FA,
                    contentColorHex = 0xFFFFFFFF,
                    isFaceButton = true
                )
                "Y" -> PhysicalCapSpec(
                    label = "Y",
                    shape = PhysicalGlyphShape.FACE_ROUND,
                    capTopColorHex = 0xFF16A34A,
                    capBottomColorHex = 0xFF15803D,
                    borderColorHex = 0xFF4ADE80,
                    contentColorHex = 0xFFFFFFFF,
                    isFaceButton = true
                )
                "LB" -> darkShoulderCap("L", PhysicalGlyphShape.BUMPER_LEFT, 0xFF2C313C, 0xFF191D24, 0xFF64748B)
                "RB" -> darkShoulderCap("R", PhysicalGlyphShape.BUMPER_RIGHT, 0xFF2C313C, 0xFF191D24, 0xFF64748B)
                "LT" -> darkShoulderCap("ZL", PhysicalGlyphShape.TRIGGER_LEFT, 0xFF2C313C, 0xFF191D24, 0xFF64748B)
                "RT" -> darkShoulderCap("ZR", PhysicalGlyphShape.TRIGGER_RIGHT, 0xFF2C313C, 0xFF191D24, 0xFF64748B)
                "L3", "R3" -> darkStickCap(token, 0xFF2C313C, 0xFF191D24, 0xFF64748B)
                "START" -> PhysicalCapSpec(
                    label = "+",
                    shape = PhysicalGlyphShape.NINTENDO_PLUS,
                    capTopColorHex = 0xFF2E3440,
                    capBottomColorHex = 0xFF1A1E26,
                    borderColorHex = 0xFF94A3B8,
                    contentColorHex = 0xFFF8FAFC,
                    isFaceButton = false
                )
                "SELECT" -> PhysicalCapSpec(
                    label = "−",
                    shape = PhysicalGlyphShape.NINTENDO_MINUS,
                    capTopColorHex = 0xFF2E3440,
                    capBottomColorHex = 0xFF1A1E26,
                    borderColorHex = 0xFF94A3B8,
                    contentColorHex = 0xFFF8FAFC,
                    isFaceButton = false
                )
                else -> darkSystemCap(token, 0xFF2C313C, 0xFF191D24, 0xFF64748B)
            }
            ButtonGlyphStyle.PLAYSTATION -> when (token) {
                "A" -> PhysicalCapSpec(
                    label = "✕",
                    shape = PhysicalGlyphShape.FACE_ROUND,
                    capTopColorHex = 0xFF262B36,
                    capBottomColorHex = 0xFF13161D,
                    borderColorHex = 0xFF525B6C,
                    contentColorHex = 0xFF60A5FA,
                    vectorIcon = GlyphVectorIcon.PS_CROSS,
                    isFaceButton = true
                )
                "B" -> PhysicalCapSpec(
                    label = "○",
                    shape = PhysicalGlyphShape.FACE_ROUND,
                    capTopColorHex = 0xFF262B36,
                    capBottomColorHex = 0xFF13161D,
                    borderColorHex = 0xFF525B6C,
                    contentColorHex = 0xFFF87171,
                    vectorIcon = GlyphVectorIcon.PS_CIRCLE,
                    isFaceButton = true
                )
                "X" -> PhysicalCapSpec(
                    label = "□",
                    shape = PhysicalGlyphShape.FACE_ROUND,
                    capTopColorHex = 0xFF262B36,
                    capBottomColorHex = 0xFF13161D,
                    borderColorHex = 0xFF525B6C,
                    contentColorHex = 0xFFF472B6,
                    vectorIcon = GlyphVectorIcon.PS_SQUARE,
                    isFaceButton = true
                )
                "Y" -> PhysicalCapSpec(
                    label = "△",
                    shape = PhysicalGlyphShape.FACE_ROUND,
                    capTopColorHex = 0xFF262B36,
                    capBottomColorHex = 0xFF13161D,
                    borderColorHex = 0xFF525B6C,
                    contentColorHex = 0xFF34D399,
                    vectorIcon = GlyphVectorIcon.PS_TRIANGLE,
                    isFaceButton = true
                )
                "LB" -> darkShoulderCap("L1", PhysicalGlyphShape.BUMPER_LEFT, 0xFF262B36, 0xFF13161D, 0xFF525B6C)
                "RB" -> darkShoulderCap("R1", PhysicalGlyphShape.BUMPER_RIGHT, 0xFF262B36, 0xFF13161D, 0xFF525B6C)
                "LT" -> darkShoulderCap("L2", PhysicalGlyphShape.TRIGGER_LEFT, 0xFF262B36, 0xFF13161D, 0xFF525B6C)
                "RT" -> darkShoulderCap("R2", PhysicalGlyphShape.TRIGGER_RIGHT, 0xFF262B36, 0xFF13161D, 0xFF525B6C)
                "L3", "R3" -> darkStickCap(token, 0xFF262B36, 0xFF13161D, 0xFF525B6C)
                "START" -> PhysicalCapSpec(
                    label = "OPT",
                    shape = PhysicalGlyphShape.PS_LOZENGE,
                    capTopColorHex = 0xFF262B36,
                    capBottomColorHex = 0xFF13161D,
                    borderColorHex = 0xFF6B7280,
                    contentColorHex = 0xFFF8FAFC,
                    isFaceButton = false
                )
                "SELECT" -> PhysicalCapSpec(
                    label = "SHARE",
                    shape = PhysicalGlyphShape.PS_LOZENGE,
                    capTopColorHex = 0xFF262B36,
                    capBottomColorHex = 0xFF13161D,
                    borderColorHex = 0xFF6B7280,
                    contentColorHex = 0xFFF8FAFC,
                    isFaceButton = false
                )
                else -> darkSystemCap(token, 0xFF262B36, 0xFF13161D, 0xFF525B6C)
            }
            ButtonGlyphStyle.XBOX -> when (token) {
                "A" -> PhysicalCapSpec(
                    label = "A",
                    shape = PhysicalGlyphShape.FACE_ROUND,
                    capTopColorHex = 0xFF22C55E,
                    capBottomColorHex = 0xFF15803D,
                    borderColorHex = 0xFF4ADE80,
                    contentColorHex = 0xFFFFFFFF,
                    isFaceButton = true
                )
                "B" -> PhysicalCapSpec(
                    label = "B",
                    shape = PhysicalGlyphShape.FACE_ROUND,
                    capTopColorHex = 0xFFEF4444,
                    capBottomColorHex = 0xFF991B1B,
                    borderColorHex = 0xFFF87171,
                    contentColorHex = 0xFFFFFFFF,
                    isFaceButton = true
                )
                "X" -> PhysicalCapSpec(
                    label = "X",
                    shape = PhysicalGlyphShape.FACE_ROUND,
                    capTopColorHex = 0xFF3B82F6,
                    capBottomColorHex = 0xFF1E40AF,
                    borderColorHex = 0xFF60A5FA,
                    contentColorHex = 0xFFFFFFFF,
                    isFaceButton = true
                )
                "Y" -> PhysicalCapSpec(
                    label = "Y",
                    shape = PhysicalGlyphShape.FACE_ROUND,
                    capTopColorHex = 0xFFEAB308,
                    capBottomColorHex = 0xFFA16207,
                    borderColorHex = 0xFFFDE047,
                    contentColorHex = 0xFFFFFFFF,
                    isFaceButton = true
                )
                "LB" -> darkShoulderCap("LB", PhysicalGlyphShape.BUMPER_LEFT, 0xFF272B33, 0xFF14171D, 0xFF5E6673)
                "RB" -> darkShoulderCap("RB", PhysicalGlyphShape.BUMPER_RIGHT, 0xFF272B33, 0xFF14171D, 0xFF5E6673)
                "LT" -> darkShoulderCap("LT", PhysicalGlyphShape.TRIGGER_LEFT, 0xFF272B33, 0xFF14171D, 0xFF5E6673)
                "RT" -> darkShoulderCap("RT", PhysicalGlyphShape.TRIGGER_RIGHT, 0xFF272B33, 0xFF14171D, 0xFF5E6673)
                "L3", "R3" -> darkStickCap(token, 0xFF272B33, 0xFF14171D, 0xFF5E6673)
                "SELECT" -> PhysicalCapSpec(
                    label = "VIEW",
                    shape = PhysicalGlyphShape.XBOX_VIEW,
                    capTopColorHex = 0xFF272B33,
                    capBottomColorHex = 0xFF14171D,
                    borderColorHex = 0xFF7B8494,
                    contentColorHex = 0xFFF8FAFC,
                    vectorIcon = GlyphVectorIcon.XBOX_VIEW_WINDOWS,
                    isFaceButton = false
                )
                "START" -> PhysicalCapSpec(
                    label = "MENU",
                    shape = PhysicalGlyphShape.XBOX_MENU,
                    capTopColorHex = 0xFF272B33,
                    capBottomColorHex = 0xFF14171D,
                    borderColorHex = 0xFF7B8494,
                    contentColorHex = 0xFFF8FAFC,
                    vectorIcon = GlyphVectorIcon.XBOX_MENU_LINES,
                    isFaceButton = false
                )
                else -> darkSystemCap(token, 0xFF272B33, 0xFF14171D, 0xFF5E6673)
            }
            ButtonGlyphStyle.DREAMCAST -> when (token) {
                "A" -> PhysicalCapSpec(
                    label = "A",
                    shape = PhysicalGlyphShape.FACE_ROUND,
                    capTopColorHex = 0xFFE53935,
                    capBottomColorHex = 0xFFB71C1C,
                    borderColorHex = 0xFFF87171,
                    contentColorHex = 0xFFFFFFFF,
                    outerRingColorHex = 0xFF94A3B8,
                    isFaceButton = true
                )
                "B" -> PhysicalCapSpec(
                    label = "B",
                    shape = PhysicalGlyphShape.FACE_ROUND,
                    capTopColorHex = 0xFF1E88E5,
                    capBottomColorHex = 0xFF1565C0,
                    borderColorHex = 0xFF60A5FA,
                    contentColorHex = 0xFFFFFFFF,
                    outerRingColorHex = 0xFF94A3B8,
                    isFaceButton = true
                )
                "X" -> PhysicalCapSpec(
                    label = "X",
                    shape = PhysicalGlyphShape.FACE_ROUND,
                    capTopColorHex = 0xFFEAB308,
                    capBottomColorHex = 0xFFA16207,
                    borderColorHex = 0xFFFDE047,
                    contentColorHex = 0xFFFFFFFF,
                    outerRingColorHex = 0xFF94A3B8,
                    isFaceButton = true
                )
                "Y" -> PhysicalCapSpec(
                    label = "Y",
                    shape = PhysicalGlyphShape.FACE_ROUND,
                    capTopColorHex = 0xFF22C55E,
                    capBottomColorHex = 0xFF15803D,
                    borderColorHex = 0xFF4ADE80,
                    contentColorHex = 0xFFFFFFFF,
                    outerRingColorHex = 0xFF94A3B8,
                    isFaceButton = true
                )
                "LB", "LT" -> darkShoulderCap("L", PhysicalGlyphShape.TRIGGER_LEFT, 0xFF3B4454, 0xFF252B37, 0xFF94A3B8)
                "RB", "RT" -> darkShoulderCap("R", PhysicalGlyphShape.TRIGGER_RIGHT, 0xFF3B4454, 0xFF252B37, 0xFF94A3B8)
                "L3", "R3" -> darkStickCap(token, 0xFF3B4454, 0xFF252B37, 0xFF94A3B8)
                "START" -> PhysicalCapSpec(
                    label = "START",
                    shape = PhysicalGlyphShape.DREAMCAST_TRIANGLE,
                    capTopColorHex = 0xFF3B4454,
                    capBottomColorHex = 0xFF252B37,
                    borderColorHex = 0xFFCBD5E1,
                    contentColorHex = 0xFFF8FAFC,
                    isFaceButton = false
                )
                "SELECT" -> darkSystemCap("SEL", 0xFF3B4454, 0xFF252B37, 0xFF94A3B8)
                else -> darkSystemCap(token, 0xFF3B4454, 0xFF252B37, 0xFF94A3B8)
            }
        }
    }

    private fun darkShoulderCap(
        label: String,
        shape: PhysicalGlyphShape,
        topHex: Long,
        bottomHex: Long,
        borderHex: Long
    ) = PhysicalCapSpec(
        label = label,
        shape = shape,
        capTopColorHex = topHex,
        capBottomColorHex = bottomHex,
        borderColorHex = borderHex,
        contentColorHex = 0xFFF1F5F9,
        isFaceButton = false
    )

    private fun darkStickCap(
        label: String,
        topHex: Long,
        bottomHex: Long,
        borderHex: Long
    ) = PhysicalCapSpec(
        label = label,
        shape = PhysicalGlyphShape.STICK_CLICK,
        capTopColorHex = topHex,
        capBottomColorHex = bottomHex,
        borderColorHex = borderHex,
        contentColorHex = 0xFFF1F5F9,
        isFaceButton = false
    )

    private fun darkSystemCap(
        label: String,
        topHex: Long,
        bottomHex: Long,
        borderHex: Long
    ) = PhysicalCapSpec(
        label = label,
        shape = PhysicalGlyphShape.SYSTEM_RECT,
        capTopColorHex = topHex,
        capBottomColorHex = bottomHex,
        borderColorHex = borderHex,
        contentColorHex = 0xFFF1F5F9,
        isFaceButton = false
    )
}

/**
 * Hardware-faithful controller glyph badge paired with an optional action label.
 * Renders real-world button colors and molded physical silhouettes (convex face domes,
 * asymmetric bumpers, flared triggers, thumbstick caps, Switch +/- buttons, Xbox View/Menu
 * icon caps, PlayStation oval lozenges, and the Dreamcast triangular START button).
 */
@Composable
fun ControllerGlyph(
    button: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    tint: Color = LocalPlatformStyle.current.primaryAccent,
    uniformThemeAccent: Boolean = false,
    dropShadow: Boolean = false,
    scale: Float = 1f
) {
    val swapFaceButtons = LocalSwapFaceButtons.current
    val glyphStyle = LocalButtonGlyphStyle.current
    val tokens = ControllerGlyphSpecResolver.resolveTokens(button, swapFaceButtons)
    val clampedScale = scale.coerceIn(0.45f, 1.5f)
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
        horizontalArrangement = Arrangement.spacedBy(5.dp * clampedScale),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.5.dp * clampedScale),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tokens.forEach { token ->
                val spec = ControllerGlyphSpecResolver.resolveCap(token, glyphStyle)
                PhysicalButtonCap(
                    spec = spec,
                    uniformThemeAccent = uniformThemeAccent,
                    tint = tint,
                    textShadow = textShadow,
                    scale = clampedScale
                )
            }
        }
        if (!actionLabel.isNullOrBlank()) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = if (dropShadow || uniformThemeAccent) {
                        CollectorDisplayFontFamily
                    } else {
                        MaterialTheme.typography.labelSmall.fontFamily
                    },
                    fontSize = (12.5f * clampedScale).sp,
                    lineHeight = (15f * clampedScale).sp,
                    fontWeight = if (dropShadow || uniformThemeAccent) {
                        FontWeight.Medium
                    } else {
                        MaterialTheme.typography.labelSmall.fontWeight
                    },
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
private fun PhysicalButtonCap(
    spec: PhysicalCapSpec,
    uniformThemeAccent: Boolean,
    tint: Color,
    textShadow: Shadow?,
    scale: Float = 1f
) {
    val s = scale.coerceIn(0.45f, 1.5f)
    val topColor = if (uniformThemeAccent) tint.copy(alpha = 0.34f) else Color(spec.capTopColorHex)
    val bottomColor = if (uniformThemeAccent) tint.copy(alpha = 0.16f) else Color(spec.capBottomColorHex)
    val borderColor = if (uniformThemeAccent) tint.copy(alpha = 0.90f) else Color(spec.borderColorHex)
    val contentColor = if (uniformThemeAccent) tint else Color(spec.contentColorHex)
    val outerRingColor = if (uniformThemeAccent) null else spec.outerRingColorHex?.let(::Color)

    val capWidth: Dp
    val capHeight: Dp
    val hPad: Dp
    val fontSizeSp: Float
    when (spec.shape) {
        PhysicalGlyphShape.FACE_ROUND -> {
            capWidth = (if (outerRingColor != null) 25.dp else 24.dp) * s
            capHeight = (if (outerRingColor != null) 25.dp else 24.dp) * s
            hPad = 0.dp
            fontSizeSp = 11.5f * s
        }
        PhysicalGlyphShape.XBOX_VIEW,
        PhysicalGlyphShape.XBOX_MENU -> {
            capWidth = 24.dp * s
            capHeight = 24.dp * s
            hPad = 0.dp
            fontSizeSp = 9.5f * s
        }
        PhysicalGlyphShape.STICK_CLICK -> {
            capWidth = 25.dp * s
            capHeight = 25.dp * s
            hPad = 0.dp
            fontSizeSp = 8.8f * s
        }
        PhysicalGlyphShape.NINTENDO_PLUS -> {
            capWidth = 22.dp * s
            capHeight = 22.dp * s
            hPad = 0.dp
            fontSizeSp = 10.5f * s
        }
        PhysicalGlyphShape.NINTENDO_MINUS -> {
            capWidth = 22.dp * s
            capHeight = 22.dp * s
            hPad = 0.dp
            fontSizeSp = 10.5f * s
        }
        PhysicalGlyphShape.DREAMCAST_TRIANGLE -> {
            capWidth = 34.dp * s
            capHeight = 22.dp * s
            hPad = 4.dp * s
            fontSizeSp = 7.4f * s
        }
        PhysicalGlyphShape.PS_LOZENGE -> {
            capWidth = (if (spec.label.length >= 5) 40.dp else 31.dp) * s
            capHeight = 18.dp * s
            hPad = 6.dp * s
            fontSizeSp = 8.0f * s
        }
        PhysicalGlyphShape.BUMPER_LEFT,
        PhysicalGlyphShape.BUMPER_RIGHT -> {
            capWidth = 27.dp * s
            capHeight = 20.dp * s
            hPad = 5.dp * s
            fontSizeSp = 9.2f * s
        }
        PhysicalGlyphShape.TRIGGER_LEFT,
        PhysicalGlyphShape.TRIGGER_RIGHT -> {
            capWidth = 27.dp * s
            capHeight = 22.dp * s
            hPad = 5.dp * s
            fontSizeSp = 9.2f * s
        }
        PhysicalGlyphShape.SYSTEM_RECT -> {
            capWidth = 30.dp * s
            capHeight = 21.dp * s
            hPad = 6.dp * s
            fontSizeSp = 8.8f * s
        }
    }

    val boxModifier = when (spec.shape) {
        PhysicalGlyphShape.SYSTEM_RECT,
        PhysicalGlyphShape.PS_LOZENGE -> Modifier
            .sizeIn(minWidth = capWidth, minHeight = capHeight)
            .height(capHeight)
        else -> Modifier.size(width = capWidth, height = capHeight)
    }

    Box(
        modifier = boxModifier
            .drawWithCache {
                val fillBrush = Brush.verticalGradient(listOf(topColor, bottomColor))
                val strokePx = (1.dp * s).toPx().coerceAtLeast(0.75f)
                val inset = strokePx * 0.6f
                val w = size.width
                val h = size.height
                val outlinePath = buildCapPath(spec.shape, w, h, inset)
                onDrawBehind {
                    if (spec.shape == PhysicalGlyphShape.FACE_ROUND && outerRingColor != null) {
                        val ringRadius = (minOf(w, h) * 0.5f - strokePx * 0.35f).coerceAtLeast(1f)
                        drawCircle(
                            color = outerRingColor.copy(alpha = 0.88f),
                            radius = ringRadius,
                            center = Offset(w * 0.5f, h * 0.5f),
                            style = Stroke(width = (1.25.dp * s).toPx().coerceAtLeast(0.8f))
                        )
                    }
                    when (spec.shape) {
                        PhysicalGlyphShape.FACE_ROUND,
                        PhysicalGlyphShape.XBOX_VIEW,
                        PhysicalGlyphShape.XBOX_MENU,
                        PhysicalGlyphShape.STICK_CLICK -> {
                            val bezelInset = if (outerRingColor != null) (2.dp * s).toPx() else inset
                            val r = (minOf(w, h) * 0.5f - bezelInset).coerceAtLeast(1f)
                            val cx = w * 0.5f
                            val cy = h * 0.5f
                            drawCircle(brush = fillBrush, radius = r, center = Offset(cx, cy))
                            // Subtle top dome specular highlight for tactile 3D cap depth
                            drawArc(
                                color = Color.White.copy(alpha = if (uniformThemeAccent) 0.14f else 0.24f),
                                startAngle = 205f,
                                sweepAngle = 130f,
                                useCenter = false,
                                topLeft = Offset(cx - r * 0.78f, cy - r * 0.78f),
                                size = Size(r * 1.56f, r * 1.56f),
                                style = Stroke(width = (1.dp * s).toPx().coerceAtLeast(0.6f), cap = StrokeCap.Round)
                            )
                            if (spec.shape == PhysicalGlyphShape.STICK_CLICK) {
                                // Inner recessed concave thumbstick ring
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.16f),
                                    radius = (r * 0.72f).coerceAtLeast(1f),
                                    center = Offset(cx, cy),
                                    style = Stroke(width = (0.9.dp * s).toPx().coerceAtLeast(0.6f))
                                )
                            }
                            drawCircle(
                                color = borderColor,
                                radius = r,
                                center = Offset(cx, cy),
                                style = Stroke(width = strokePx)
                            )
                        }
                        else -> {
                            if (outlinePath != null) {
                                drawPath(path = outlinePath, brush = fillBrush)
                                // Subtle upper edge highlight along bumpers and triggers
                                if (spec.shape == PhysicalGlyphShape.BUMPER_LEFT ||
                                    spec.shape == PhysicalGlyphShape.BUMPER_RIGHT ||
                                    spec.shape == PhysicalGlyphShape.TRIGGER_LEFT ||
                                    spec.shape == PhysicalGlyphShape.TRIGGER_RIGHT
                                ) {
                                    drawLine(
                                        color = Color.White.copy(alpha = if (uniformThemeAccent) 0.14f else 0.22f),
                                        start = Offset(w * 0.24f, inset + (1.4.dp * s).toPx()),
                                        end = Offset(w * 0.76f, inset + (1.4.dp * s).toPx()),
                                        strokeWidth = (0.9.dp * s).toPx().coerceAtLeast(0.6f),
                                        cap = StrokeCap.Round
                                    )
                                }
                                drawPath(
                                    path = outlinePath,
                                    color = borderColor,
                                    style = Stroke(width = strokePx, join = StrokeJoin.Round, cap = StrokeCap.Round)
                                )
                            }
                        }
                    }
                }
            }
            .then(
                if (spec.shape == PhysicalGlyphShape.DREAMCAST_TRIANGLE) {
                    Modifier.padding(start = hPad, end = hPad, bottom = 5.dp * s)
                } else if (hPad > 0.dp) {
                    Modifier.padding(horizontal = hPad)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        when {
            spec.shape == PhysicalGlyphShape.NINTENDO_PLUS || spec.shape == PhysicalGlyphShape.NINTENDO_MINUS -> {
                // Shape itself IS the physical + / - button.
            }
            spec.vectorIcon != null -> {
                GlyphVectorArtwork(
                    icon = spec.vectorIcon,
                    color = contentColor,
                    modifier = Modifier.size(10.dp * s)
                )
            }
            else -> {
                Text(
                    text = spec.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp + 1f).sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = if (spec.shape == PhysicalGlyphShape.DREAMCAST_TRIANGLE) 0.sp else 0.2.sp,
                        shadow = textShadow
                    ),
                    color = contentColor,
                    maxLines = 1
                )
            }
        }
    }
}

private fun buildCapPath(shape: PhysicalGlyphShape, w: Float, h: Float, inset: Float): Path? {
    val l = inset
    val t = inset
    val r = (w - inset).coerceAtLeast(l + 1f)
    val b = (h - inset).coerceAtLeast(t + 1f)
    val cw = r - l
    val ch = b - t
    val cx = (l + r) * 0.5f
    val cy = (t + b) * 0.5f
    return when (shape) {
        PhysicalGlyphShape.FACE_ROUND,
        PhysicalGlyphShape.XBOX_VIEW,
        PhysicalGlyphShape.XBOX_MENU,
        PhysicalGlyphShape.STICK_CLICK -> null

        PhysicalGlyphShape.BUMPER_LEFT -> Path().apply {
            val outerCurve = ch * 0.62f
            val innerR = ch * 0.18f
            val botR = ch * 0.16f
            moveTo(l, t + outerCurve)
            quadraticTo(l, t, l + outerCurve, t)
            lineTo(r - innerR, t)
            quadraticTo(r, t, r, t + innerR)
            lineTo(r, b - botR)
            quadraticTo(r, b, r - botR, b)
            lineTo(l + botR, b)
            quadraticTo(l, b, l, b - botR)
            close()
        }

        PhysicalGlyphShape.BUMPER_RIGHT -> Path().apply {
            val outerCurve = ch * 0.62f
            val innerR = ch * 0.18f
            val botR = ch * 0.16f
            moveTo(l + innerR, t)
            lineTo(r - outerCurve, t)
            quadraticTo(r, t, r, t + outerCurve)
            lineTo(r, b - botR)
            quadraticTo(r, b, r - botR, b)
            lineTo(l + botR, b)
            quadraticTo(l, b, l, b - botR)
            lineTo(l, t + innerR)
            quadraticTo(l, t, l + innerR, t)
            close()
        }

        PhysicalGlyphShape.TRIGGER_LEFT -> Path().apply {
            val topInset = cw * 0.14f
            val topR = ch * 0.28f
            val botR = ch * 0.22f
            moveTo(l + topInset, t + topR)
            quadraticTo(l + topInset, t, l + topInset + topR, t)
            lineTo(r - topR, t)
            quadraticTo(r, t, r, t + topR)
            lineTo(r, b - botR)
            quadraticTo(r, b, r - botR, b)
            lineTo(l + botR * 0.9f, b)
            quadraticTo(l, b, l + topInset * 0.25f, b - botR * 1.1f)
            close()
        }

        PhysicalGlyphShape.TRIGGER_RIGHT -> Path().apply {
            val topInset = cw * 0.14f
            val topR = ch * 0.28f
            val botR = ch * 0.22f
            moveTo(l + topR, t)
            lineTo(r - topInset - topR, t)
            quadraticTo(r - topInset, t, r - topInset, t + topR)
            lineTo(r - topInset * 0.25f, b - botR * 1.1f)
            quadraticTo(r, b, r - botR * 0.9f, b)
            lineTo(l + botR, b)
            quadraticTo(l, b, l, b - botR)
            lineTo(l, t + topR)
            quadraticTo(l, t, l + topR, t)
            close()
        }

        PhysicalGlyphShape.NINTENDO_PLUS -> Path().apply {
            val arm = minOf(cw, ch) * 0.34f
            val halfArm = arm * 0.5f
            val pad = minOf(cw, ch) * 0.08f
            val x0 = cx - halfArm
            val x1 = cx + halfArm
            val y0 = cy - halfArm
            val y1 = cy + halfArm
            val left = l + pad
            val right = r - pad
            val top = t + pad
            val bottom = b - pad
            moveTo(x0, top)
            lineTo(x1, top)
            lineTo(x1, y0)
            lineTo(right, y0)
            lineTo(right, y1)
            lineTo(x1, y1)
            lineTo(x1, bottom)
            lineTo(x0, bottom)
            lineTo(x0, y1)
            lineTo(left, y1)
            lineTo(left, y0)
            lineTo(x0, y0)
            close()
        }

        PhysicalGlyphShape.NINTENDO_MINUS -> Path().apply {
            val barH = ch * 0.36f
            val barTop = cy - barH * 0.5f
            val barBot = cy + barH * 0.5f
            val pad = cw * 0.08f
            val cr = barH * 0.24f
            addRoundRect(
                RoundRect(
                    rect = Rect(l + pad, barTop, r - pad, barBot),
                    cornerRadius = CornerRadius(cr, cr)
                )
            )
        }

        PhysicalGlyphShape.PS_LOZENGE -> Path().apply {
            val cr = ch * 0.5f
            addRoundRect(
                RoundRect(
                    rect = Rect(l, t, r, b),
                    cornerRadius = CornerRadius(cr, cr)
                )
            )
        }

        PhysicalGlyphShape.DREAMCAST_TRIANGLE -> Path().apply {
            val cornerR = ch * 0.20f
            moveTo(l + cornerR, t + ch * 0.06f)
            quadraticTo(cx, t - ch * 0.02f, r - cornerR, t + ch * 0.06f)
            quadraticTo(r, t + ch * 0.08f, r - cw * 0.06f, t + ch * 0.34f)
            lineTo(cx + cw * 0.10f, b - ch * 0.10f)
            quadraticTo(cx, b + ch * 0.04f, cx - cw * 0.10f, b - ch * 0.10f)
            lineTo(l + cw * 0.06f, t + ch * 0.34f)
            quadraticTo(l, t + ch * 0.08f, l + cornerR, t + ch * 0.06f)
            close()
        }

        PhysicalGlyphShape.SYSTEM_RECT -> Path().apply {
            val cr = ch * 0.24f
            addRoundRect(
                RoundRect(
                    rect = Rect(l, t, r, b),
                    cornerRadius = CornerRadius(cr, cr)
                )
            )
        }
    }
}

@Composable
private fun GlyphVectorArtwork(
    icon: GlyphVectorIcon,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        when (icon) {
            GlyphVectorIcon.PS_CROSS -> drawPlayStationCross(color)
            GlyphVectorIcon.PS_CIRCLE -> drawPlayStationCircle(color)
            GlyphVectorIcon.PS_SQUARE -> drawPlayStationSquare(color)
            GlyphVectorIcon.PS_TRIANGLE -> drawPlayStationTriangle(color)
            GlyphVectorIcon.XBOX_VIEW_WINDOWS -> drawXboxViewWindows(color)
            GlyphVectorIcon.XBOX_MENU_LINES -> drawXboxMenuLines(color)
        }
    }
}

private fun DrawScope.drawPlayStationCross(color: Color) {
    val strokeWidth = 1.65.dp.toPx()
    val pad = strokeWidth * 0.65f
    drawLine(color, Offset(pad, pad), Offset(size.width - pad, size.height - pad), strokeWidth, StrokeCap.Round)
    drawLine(color, Offset(size.width - pad, pad), Offset(pad, size.height - pad), strokeWidth, StrokeCap.Round)
}

private fun DrawScope.drawPlayStationCircle(color: Color) {
    val strokeWidth = 1.65.dp.toPx()
    val pad = strokeWidth * 0.65f
    val radius = (minOf(size.width - pad * 2f, size.height - pad * 2f) * 0.5f).coerceAtLeast(1f)
    drawCircle(
        color = color,
        radius = radius,
        center = Offset(size.width * 0.5f, size.height * 0.5f),
        style = Stroke(width = strokeWidth)
    )
}

private fun DrawScope.drawPlayStationSquare(color: Color) {
    val strokeWidth = 1.65.dp.toPx()
    val pad = strokeWidth * 0.65f
    drawRect(
        color = color,
        topLeft = Offset(pad, pad),
        size = Size((size.width - pad * 2f).coerceAtLeast(1f), (size.height - pad * 2f).coerceAtLeast(1f)),
        style = Stroke(width = strokeWidth, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawPlayStationTriangle(color: Color) {
    val strokeWidth = 1.65.dp.toPx()
    val pad = strokeWidth * 0.65f
    val path = Path().apply {
        moveTo(size.width * 0.5f, pad)
        lineTo(size.width - pad, size.height - pad)
        lineTo(pad, size.height - pad)
        close()
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth, join = StrokeJoin.Round, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawXboxViewWindows(color: Color) {
    val sw = 1.15.dp.toPx()
    val backPath = Path().apply {
        moveTo(size.width * 0.14f, size.height * 0.62f)
        lineTo(size.width * 0.14f, size.height * 0.16f)
        lineTo(size.width * 0.64f, size.height * 0.16f)
    }
    drawPath(backPath, color = color, style = Stroke(width = sw, cap = StrokeCap.Square, join = StrokeJoin.Miter))
    drawRect(
        color = color,
        topLeft = Offset(size.width * 0.36f, size.height * 0.38f),
        size = Size(size.width * 0.50f, size.height * 0.46f),
        style = Stroke(width = sw, join = StrokeJoin.Miter)
    )
}

private fun DrawScope.drawXboxMenuLines(color: Color) {
    val sw = 1.3.dp.toPx()
    val left = size.width * 0.12f
    val right = size.width * 0.88f
    drawLine(color, Offset(left, size.height * 0.24f), Offset(right, size.height * 0.24f), sw, StrokeCap.Round)
    drawLine(color, Offset(left, size.height * 0.50f), Offset(right, size.height * 0.50f), sw, StrokeCap.Round)
    drawLine(color, Offset(left, size.height * 0.76f), Offset(right, size.height * 0.76f), sw, StrokeCap.Round)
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
