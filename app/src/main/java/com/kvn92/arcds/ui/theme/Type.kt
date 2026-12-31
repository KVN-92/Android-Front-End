package com.kvn92.arcds.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.R

/**
 * Bundled SIL OFL collector font pairing:
 * - Space Grotesk: crisp geometric display lettering for titles, decks, and prose
 * - JetBrains Mono (`tnum`): razor-aligned tabular numerals and HUD telemetry
 */
val CollectorDisplayFontFamily = FontFamily(
    Font(resId = R.font.space_grotesk_regular, weight = FontWeight.Normal),
    Font(resId = R.font.space_grotesk_medium, weight = FontWeight.Medium),
    Font(resId = R.font.space_grotesk_medium, weight = FontWeight.SemiBold),
    Font(resId = R.font.space_grotesk_bold, weight = FontWeight.Bold),
    Font(resId = R.font.space_grotesk_bold, weight = FontWeight.ExtraBold),
    Font(resId = R.font.space_grotesk_bold, weight = FontWeight.Black)
)

val CollectorHudMonoFontFamily = FontFamily(
    Font(resId = R.font.jetbrains_mono_medium, weight = FontWeight.Normal),
    Font(resId = R.font.jetbrains_mono_medium, weight = FontWeight.Medium),
    Font(resId = R.font.jetbrains_mono_semibold, weight = FontWeight.SemiBold),
    Font(resId = R.font.jetbrains_mono_bold, weight = FontWeight.Bold),
    Font(resId = R.font.jetbrains_mono_bold, weight = FontWeight.ExtraBold)
)

fun launcherTypographyFor(tokens: ConsoleThemeTokens): Typography = Typography(
    headlineLarge = TextStyle(
        fontFamily = CollectorDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.5).sp,
        color = tokens.textPrimary
    ),
    headlineMedium = TextStyle(
        fontFamily = CollectorDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.3).sp,
        color = tokens.textPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = CollectorDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.15).sp,
        color = tokens.textPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = CollectorDisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 19.sp,
        letterSpacing = (-0.05).sp,
        color = tokens.textPrimary
    ),
    titleSmall = TextStyle(
        fontFamily = CollectorDisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 17.sp,
        color = tokens.textPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = CollectorDisplayFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
        color = tokens.textSecondary
    ),
    bodySmall = TextStyle(
        fontFamily = CollectorDisplayFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        color = tokens.textSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = CollectorHudMonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        fontFeatureSettings = "tnum",
        letterSpacing = 0.25.sp,
        color = tokens.textPrimary
    ),
    labelMedium = TextStyle(
        fontFamily = CollectorHudMonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum",
        letterSpacing = 0.35.sp,
        color = tokens.textSecondary
    ),
    labelSmall = TextStyle(
        fontFamily = CollectorHudMonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp,
        lineHeight = 13.5.sp,
        fontFeatureSettings = "tnum",
        letterSpacing = 0.45.sp,
        color = tokens.textMuted
    )
)

val LauncherTypography: Typography = launcherTypographyFor(
    ConsoleThemeCatalog.forPack(com.kvn92.arcds.data.model.ConsoleThemePack.DARK)
)

/**
 * Shared typography for every left-hand menu rail (Blades menu, Downloads left pane, Settings left
 * pane) so the same label looks identical wherever it appears. `focusProgress` is the 0..1 pop
 * animation of the highlighted row.
 */
object LauncherMenuTypography {
    const val LABEL_SIZE_SP = 17f
    const val LABEL_FOCUS_GROWTH_SP = 2f
    const val ICON_SIZE_DP = 20f
    const val ICON_FOCUS_GROWTH_DP = 4f

    fun iconSizeDp(focusProgress: Float): Float = ICON_SIZE_DP + ICON_FOCUS_GROWTH_DP * focusProgress

    fun labelStyle(focusProgress: Float, highlighted: Boolean, current: Boolean = false): TextStyle = TextStyle(
        fontFamily = CollectorDisplayFontFamily,
        fontSize = (LABEL_SIZE_SP + LABEL_FOCUS_GROWTH_SP * focusProgress).sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
        fontWeight = when {
            highlighted -> FontWeight.ExtraBold
            current -> FontWeight.Bold
            else -> FontWeight.Medium
        }
    )

    val badgeStyle = TextStyle(
        fontFamily = CollectorHudMonoFontFamily,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
        letterSpacing = 0.45.sp
    )
}
