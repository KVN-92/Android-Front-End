package com.kvn92.arcds.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.data.model.ArcDsBrand
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import kotlinx.coroutines.delay

object ArcDsBrandColors {
    val ObsidianCanvas = Color(0xFF060B0F)
    val ElectricCyan = Color(0xFF22D3EE)
    val CobaltGlow = Color(0xFF3B82F6)
    val GlassFillTop = Color(0xFF0F1826)
    val GlassFillBottom = Color(0xFF070C14)
}

/**
 * Crisp precision vector dual-screen emblem matching the ArcDS adaptive launcher icon:
 * two stacked matte obsidian glass rounded panes with luminous electric cyan & cobalt rim.
 */
@Composable
fun ArcDsBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    primaryGlow: Color = ArcDsBrandColors.ElectricCyan,
    secondaryGlow: Color = ArcDsBrandColors.CobaltGlow,
    paneMode: ArcDsPaneMode = ArcDsPaneMode.BOTH,
    revealProgress: Float = 1f
) {
    val clamped = revealProgress.coerceIn(0f, 1f)
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "${ArcDsBrand.APP_NAME} emblem" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val strokeW = (w * 0.055f).coerceAtLeast(1.4.dp.toPx())
        val cornerR = CornerRadius(w * 0.14f, w * 0.14f)

        val rimBrush = Brush.linearGradient(
            colors = listOf(primaryGlow, secondaryGlow, primaryGlow.copy(alpha = 0.85f)),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
        val glassBrush = Brush.linearGradient(
            colors = listOf(
                ArcDsBrandColors.GlassFillTop.copy(alpha = 0.94f * clamped),
                ArcDsBrandColors.GlassFillBottom.copy(alpha = 0.96f * clamped)
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )

        fun drawDisplayPane(topY: Float, paneH: Float, horizontalInset: Float, glowAlpha: Float) {
            val paneW = w - horizontalInset * 2f
            val rectTopLeft = Offset(horizontalInset, topY)
            val rectSize = Size(paneW, paneH)

            // Soft outer neon halo
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = 0.24f * glowAlpha * clamped),
                        secondaryGlow.copy(alpha = 0.20f * glowAlpha * clamped)
                    ),
                    start = rectTopLeft,
                    end = Offset(horizontalInset + paneW, topY + paneH)
                ),
                topLeft = Offset(horizontalInset - strokeW * 0.7f, topY - strokeW * 0.7f),
                size = Size(paneW + strokeW * 1.4f, paneH + strokeW * 1.4f),
                cornerRadius = CornerRadius(cornerR.x + strokeW * 0.5f, cornerR.y + strokeW * 0.5f),
                style = Stroke(width = strokeW * 1.6f)
            )

            // Obsidian glass interior
            drawRoundRect(
                brush = glassBrush,
                topLeft = rectTopLeft,
                size = rectSize,
                cornerRadius = cornerR
            )

            // Diagonal specular glass prism reflection
            val sheen = Path().apply {
                moveTo(horizontalInset + paneW * 0.08f, topY + paneH * 0.08f)
                lineTo(horizontalInset + paneW * 0.64f, topY + paneH * 0.08f)
                lineTo(horizontalInset + paneW * 0.34f, topY + paneH * 0.92f)
                lineTo(horizontalInset + paneW * 0.08f, topY + paneH * 0.92f)
                close()
            }
            drawPath(
                path = sheen,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.14f * clamped),
                        primaryGlow.copy(alpha = 0.04f * clamped),
                        Color.Transparent
                    ),
                    start = Offset(horizontalInset, topY),
                    end = Offset(horizontalInset + paneW * 0.55f, topY + paneH)
                )
            )

            // Crisp neon rim
            drawRoundRect(
                brush = rimBrush,
                topLeft = rectTopLeft,
                size = rectSize,
                cornerRadius = cornerR,
                alpha = clamped,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
        }

        val upperH = h * 0.38f
        val lowerH = h * 0.38f
        val upperY = h * 0.08f
        val lowerY = h * 0.54f

        if (paneMode == ArcDsPaneMode.BOTH || paneMode == ArcDsPaneMode.UPPER_ONLY) {
            drawDisplayPane(
                topY = if (paneMode == ArcDsPaneMode.UPPER_ONLY) h * 0.30f else upperY,
                paneH = upperH,
                horizontalInset = w * 0.10f,
                glowAlpha = 1f
            )
        }

        if (paneMode == ArcDsPaneMode.BOTH) {
            // Luminous center hinge beam linking Screen 1 & Screen 2
            val beamY = h * 0.50f
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        primaryGlow.copy(alpha = 0.85f * clamped),
                        secondaryGlow.copy(alpha = 0.85f * clamped),
                        Color.Transparent
                    )
                ),
                start = Offset(w * 0.24f, beamY),
                end = Offset(w * 0.76f, beamY),
                strokeWidth = strokeW * 0.72f,
                cap = StrokeCap.Round
            )
        }

        if (paneMode == ArcDsPaneMode.BOTH || paneMode == ArcDsPaneMode.LOWER_ONLY) {
            drawDisplayPane(
                topY = if (paneMode == ArcDsPaneMode.LOWER_ONLY) h * 0.30f else lowerY,
                paneH = lowerH,
                horizontalInset = w * 0.06f,
                glowAlpha = 0.92f
            )
        }
    }
}

enum class ArcDsPaneMode {
    BOTH,
    UPPER_ONLY,
    LOWER_ONLY
}

/**
 * Stylized ArcDS wordmark paired with optional "HANDHELD OS" monospace tagline.
 */
@Composable
fun ArcDsWordmark(
    modifier: Modifier = Modifier,
    showTagline: Boolean = true,
    showEmblem: Boolean = true,
    emblemSize: Dp = 36.dp,
    titleSize: TextUnit = 22.sp,
    versionLabel: String? = null,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start
) {
    Row(
        modifier = modifier.testTag("arcds_wordmark"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showEmblem) {
            ArcDsBrandMark(size = emblemSize)
        }
        Column(horizontalAlignment = horizontalAlignment) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                color = LauncherColors.TextPrimary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        ) {
                            append("Arc")
                        }
                        withStyle(
                            SpanStyle(
                                color = ArcDsBrandColors.ElectricCyan,
                                fontWeight = FontWeight.Black
                            )
                        ) {
                            append("DS")
                        }
                    },
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontSize = titleSize,
                        letterSpacing = 0.8.sp
                    )
                )
                if (!versionLabel.isNullOrBlank()) {
                    Text(
                        text = versionLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp
                        ),
                        color = ArcDsBrandColors.ElectricCyan.copy(alpha = 0.82f)
                    )
                }
            }
            if (showTagline) {
                Text(
                    text = ArcDsBrand.TAGLINE.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 10.sp,
                        letterSpacing = 2.6.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = LauncherColors.TextSecondary.copy(alpha = 0.78f)
                )
            }
        }
    }
}

/**
 * Coordinated cold-boot OLED logo reveal for Screen 1 (primary) or Screen 2 (companion).
 * In Dual-Screen mode Screen 1 illuminates the upper prism arc + wordmark while Screen 2
 * illuminates the synchronized lower prism arc + subtle cyan sweep.
 */
/**
 * Pure-Kotlin cold boot reveal timing constants (420ms total vs 860ms previously).
 */
object BootRevealTiming {
    const val HOLD_MS: Long = 240L
    const val FADE_OUT_MS: Long = 180L
    const val ENTER_FADE_MS: Int = 180
    const val SCALE_MS: Int = 240
    const val TOTAL_MS: Long = HOLD_MS + FADE_OUT_MS
}

@Composable
fun ArcDsBootRevealOverlay(
    isPrimaryDisplay: Boolean,
    isDualScreenActive: Boolean,
    versionLabel: String,
    reduceMotion: Boolean,
    onFinished: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var phase by remember { mutableStateOf(0) }

    LaunchedEffect(reduceMotion, isPrimaryDisplay) {
        if (reduceMotion) {
            if (isPrimaryDisplay) onFinished()
            return@LaunchedEffect
        }
        phase = 1
        delay(BootRevealTiming.HOLD_MS)
        phase = 2
        delay(BootRevealTiming.FADE_OUT_MS)
        if (isPrimaryDisplay) onFinished()
    }

    val revealAlpha by animateFloatAsState(
        targetValue = when (phase) {
            1 -> 1f
            2 -> 0f
            else -> 0f
        },
        animationSpec = tween(
            durationMillis = if (phase == 2) BootRevealTiming.FADE_OUT_MS.toInt() else BootRevealTiming.ENTER_FADE_MS,
            easing = FastOutSlowInEasing
        ),
        label = "arcdsBootRevealAlpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (phase >= 1) 1f else 0.94f,
        animationSpec = tween(durationMillis = BootRevealTiming.SCALE_MS, easing = FastOutSlowInEasing),
        label = "arcdsBootRevealScale"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ArcDsBrandColors.ObsidianCanvas.copy(alpha = revealAlpha))
            .testTag(if (isPrimaryDisplay) "arcds_boot_reveal_primary" else "arcds_boot_reveal_companion"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .graphicsLayer {
                    alpha = revealAlpha
                    scaleX = scale
                    scaleY = scale
                }
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isPrimaryDisplay) {
                ArcDsBrandMark(
                    size = if (isDualScreenActive) 84.dp else 76.dp,
                    paneMode = if (isDualScreenActive) ArcDsPaneMode.UPPER_ONLY else ArcDsPaneMode.BOTH,
                    revealProgress = revealAlpha
                )
                Spacer(Modifier.height(14.dp))
                ArcDsWordmark(
                    showEmblem = false,
                    showTagline = true,
                    titleSize = 30.sp,
                    horizontalAlignment = Alignment.CenterHorizontally
                )
            } else {
                ArcDsBrandMark(
                    size = 84.dp,
                    paneMode = ArcDsPaneMode.LOWER_ONLY,
                    revealProgress = revealAlpha
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "DUAL DISPLAY • $versionLabel",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 11.sp,
                        letterSpacing = 2.2.sp
                    ),
                    color = ArcDsBrandColors.ElectricCyan.copy(alpha = 0.72f)
                )
            }
        }
    }
}
