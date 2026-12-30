package com.kvn92.arcds.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kvn92.arcds.core.debug.DebugFontFamilyChoice
import com.kvn92.arcds.core.debug.DebugFontWeightBias
import com.kvn92.arcds.core.debug.DebugPageStyleOverride
import com.kvn92.arcds.core.debug.DebugRulerOptions
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.ConsoleThemeTokens
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import kotlin.math.roundToInt

/**
 * Exposes the active live [DebugPageStyleOverride] to shared cards, headers, and bottom bars
 * so developer tweaks propagate cleanly across the rendered page.
 */
val LocalPageDebugStyle = staticCompositionLocalOf { DebugPageStyleOverride.Empty }

fun parseDebugHexColor(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    return runCatching { Color(AndroidColor.parseColor(hex.trim())) }.getOrNull()
}

fun Color.toDebugHexString(): String {
    val a = (alpha * 255f).roundToInt().coerceIn(0, 255)
    val r = (red * 255f).roundToInt().coerceIn(0, 255)
    val g = (green * 255f).roundToInt().coerceIn(0, 255)
    val b = (blue * 255f).roundToInt().coerceIn(0, 255)
    return String.format("#%02X%02X%02X%02X", a, r, g, b)
}

/**
 * Layers debug-only library preview overrides over a saved [LibraryScreenCustomizationConfig]
 * without mutating the user's persisted preferences.
 */
fun applyDebugLibraryPreview(
    base: LibraryScreenCustomizationConfig,
    override: DebugPageStyleOverride
): LibraryScreenCustomizationConfig {
    val lp = override.libraryPreview
    val hasDirectLayout = override.cornerRadiusDp != null || override.borderWidthDp != null
    if (lp.isEmpty() && !hasDirectLayout) return base

    val nextCarousel = base.carouselConfig.copy(
        heroScale = lp.carouselHeroScale ?: base.carouselConfig.heroScale,
        tiltAngleDegrees = lp.carouselTiltDegrees ?: base.carouselConfig.tiltAngleDegrees,
        overlapPercent = lp.carouselOverlapPercent ?: base.carouselConfig.overlapPercent,
        cardBorderThicknessDp = override.borderWidthDp ?: base.carouselConfig.cardBorderThicknessDp
    )
    return base.copy(
        viewEngine = lp.viewEngine ?: base.viewEngine,
        gridColumns = lp.gridColumns ?: base.gridColumns,
        cardScalePercent = lp.cardScalePercent ?: base.cardScalePercent,
        tileSpacingDp = lp.tileSpacingDp ?: base.tileSpacingDp,
        metadataPlacement = lp.metadataPlacement ?: base.metadataPlacement,
        backdropDimPercent = lp.backdropDimPercent ?: base.backdropDimPercent,
        cornerRadiusDp = override.cornerRadiusDp ?: base.cornerRadiusDp,
        borderThicknessDp = override.borderWidthDp ?: base.borderThicknessDp,
        carouselConfig = nextCarousel
    ).sanitized()
}

@Composable
fun PageDebugStyleHost(
    override: DebugPageStyleOverride,
    rulerOptions: DebugRulerOptions,
    showTargetGuides: Boolean,
    pageLabel: String,
    screenBadge: String,
    onResolutionMeasured: (String) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val baseDensity = LocalDensity.current
    val baseTokens = LocalConsoleTheme.current
    val baseColorScheme = MaterialTheme.colorScheme
    val baseTypography = MaterialTheme.typography

    val effectiveDensity = remember(baseDensity, override.uiDensityScale, override.fontScale) {
        val densityScale = (override.uiDensityScale ?: 1f).coerceIn(0.65f, 1.50f)
        val fontScaleMul = (override.fontScale ?: 1f).coerceIn(0.65f, 1.65f)
        if (densityScale == 1f && fontScaleMul == 1f) {
            baseDensity
        } else {
            Density(
                density = baseDensity.density * densityScale,
                fontScale = baseDensity.fontScale * fontScaleMul
            )
        }
    }

    val effectiveTokens = remember(baseTokens, override) {
        applyTokensOverride(baseTokens, override)
    }

    val effectiveColorScheme = remember(baseColorScheme, effectiveTokens, override.textSecondaryAlpha) {
        val onSurfaceVariant = override.textSecondaryAlpha?.let { a ->
            baseColorScheme.onSurfaceVariant.copy(alpha = a.coerceIn(0.15f, 1f))
        } ?: baseColorScheme.onSurfaceVariant
        baseColorScheme.copy(
            primary = effectiveTokens.primaryAccent,
            secondary = effectiveTokens.secondaryAccent,
            background = effectiveTokens.background,
            surface = effectiveTokens.surface,
            surfaceVariant = effectiveTokens.surfaceVariant,
            onPrimary = effectiveTokens.background,
            onSecondary = effectiveTokens.background,
            onSurfaceVariant = onSurfaceVariant,
            outline = effectiveTokens.glassBorder
        )
    }

    val effectiveTypography = remember(baseTypography, override) {
        applyTypographyOverride(baseTypography, override)
    }

    val saturation = (override.saturation ?: 1f).coerceIn(0f, 2f)
    val brightness = (override.brightnessOffset ?: 0f).coerceIn(-0.45f, 0.45f)
    val hasColorFilter = saturation != 1f || brightness != 0f
    val colorFilterPaint = remember(saturation, brightness) {
        if (!hasColorFilter) {
            null
        } else {
            val matrix = ColorMatrix().apply { setToSaturation(saturation) }
            if (brightness != 0f) {
                val delta = brightness * 255f
                val bright = ColorMatrix(
                    floatArrayOf(
                        1f, 0f, 0f, 0f, delta,
                        0f, 1f, 0f, 0f, delta,
                        0f, 0f, 1f, 0f, delta,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                matrix.timesAssign(bright)
            }
            Paint().apply { colorFilter = ColorFilter.colorMatrix(matrix) }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthDp = maxWidth.value.roundToInt()
        val heightDp = maxHeight.value.roundToInt()
        val widthPx = with(baseDensity) { maxWidth.toPx() }.roundToInt()
        val heightPx = with(baseDensity) { maxHeight.toPx() }.roundToInt()
        val dpi = (baseDensity.density * 160f).roundToInt()
        val resolutionLabel = "${widthPx}x${heightPx} (${widthDp}x${heightDp}dp @ ${dpi}dpi)"

        LaunchedEffect(resolutionLabel) {
            onResolutionMeasured(resolutionLabel)
        }

        val widthFraction = (override.containerWidthFraction ?: 1f).coerceIn(0.60f, 1f)
        val scale = (override.contentScale ?: 1f).coerceIn(0.75f, 1.25f)
        val padTop = (override.paddingTopDp ?: 0f).coerceIn(0f, 96f).dp
        val padBottom = (override.paddingBottomDp ?: 0f).coerceIn(0f, 96f).dp
        val padStart = (override.paddingStartDp ?: 0f).coerceIn(0f, 96f).dp
        val padEnd = (override.paddingEndDp ?: 0f).coerceIn(0f, 96f).dp
        val offX = (override.offsetXDp ?: 0f).coerceIn(-80f, 80f).dp
        val offY = (override.offsetYDp ?: 0f).coerceIn(-80f, 80f).dp

        val colorMatrixModifier = if (colorFilterPaint != null) {
            Modifier.drawWithContent {
                drawIntoCanvas { canvas ->
                    canvas.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), colorFilterPaint)
                    drawContent()
                    canvas.restore()
                }
            }
        } else {
            Modifier
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(colorMatrixModifier),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(widthFraction)
                    .fillMaxHeight()
                    .padding(start = padStart, top = padTop, end = padEnd, bottom = padBottom)
                    .offset(x = offX, y = offY)
                    .graphicsLayer {
                        if (scale != 1f) {
                            scaleX = scale
                            scaleY = scale
                        }
                    }
            ) {
                CompositionLocalProvider(
                    LocalDensity provides effectiveDensity,
                    LocalConsoleTheme provides effectiveTokens,
                    LocalPageDebugStyle provides override
                ) {
                    MaterialTheme(
                        colorScheme = effectiveColorScheme,
                        typography = effectiveTypography
                    ) {
                        content()
                    }
                }
            }

            // Optional global/page backdrop dim scrim
            val dimAlpha = (override.backdropDimAlpha ?: 0f).coerceIn(0f, 0.85f)
            if (dimAlpha > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = dimAlpha))
                )
            }

            // Optional atmospheric edge vignette
            val vignetteAlpha = (override.vignetteAlpha ?: 0f).coerceIn(0f, 0.90f)
            if (vignetteAlpha > 0.005f) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val radius = size.maxDimension * 0.72f
                    drawRect(
                        brush = Brush.radialGradient(
                            0.45f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = vignetteAlpha),
                            center = center,
                            radius = radius.coerceAtLeast(1f)
                        )
                    )
                }
            }

            // Optional Ruler & Guides overlay (rendered only on target screen)
            if (showTargetGuides && rulerOptions.anyEnabled) {
                DebugRulerOverlay(
                    options = rulerOptions,
                    resolutionLabel = resolutionLabel,
                    pageLabel = pageLabel,
                    screenBadge = screenBadge,
                    accentColor = effectiveTokens.primaryAccent,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(90f)
                )
            }
        }
    }
}

@Composable
private fun DebugRulerOverlay(
    options: DebugRulerOptions,
    resolutionLabel: String,
    pageLabel: String,
    screenBadge: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val safeInsets = WindowInsets.safeDrawing
    val insetTop = safeInsets.getTop(density).toFloat()
    val insetBottom = safeInsets.getBottom(density).toFloat()
    val insetLeft = safeInsets.getLeft(density, androidx.compose.ui.unit.LayoutDirection.Ltr).toFloat()
    val insetRight = safeInsets.getRight(density, androidx.compose.ui.unit.LayoutDirection.Ltr).toFloat()
    val step8dpPx = with(density) { 8.dp.toPx() }.coerceAtLeast(4f)
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (options.showGrid8dp) {
                var x = step8dpPx
                var idx = 1
                while (x < size.width) {
                    val major = idx % 4 == 0
                    drawLine(
                        color = accentColor.copy(alpha = if (major) 0.24f else 0.10f),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = if (major) 1.2f else 0.7f
                    )
                    x += step8dpPx
                    idx++
                }
                var y = step8dpPx
                idx = 1
                while (y < size.height) {
                    val major = idx % 4 == 0
                    drawLine(
                        color = accentColor.copy(alpha = if (major) 0.24f else 0.10f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = if (major) 1.2f else 0.7f
                    )
                    y += step8dpPx
                    idx++
                }
            }

            if (options.showSafeAreaBounds) {
                val safeLeft = insetLeft.coerceAtLeast(with(density) { 12.dp.toPx() })
                val safeTop = insetTop.coerceAtLeast(with(density) { 8.dp.toPx() })
                val safeRight = (size.width - insetRight.coerceAtLeast(with(density) { 12.dp.toPx() }))
                    .coerceAtLeast(safeLeft + 1f)
                val safeBottom = (size.height - insetBottom.coerceAtLeast(with(density) { 8.dp.toPx() }))
                    .coerceAtLeast(safeTop + 1f)
                drawRect(
                    color = LauncherColors.AccentAmber.copy(alpha = 0.85f),
                    topLeft = Offset(safeLeft, safeTop),
                    size = Size(safeRight - safeLeft, safeBottom - safeTop),
                    style = Stroke(width = 2f, pathEffect = dashEffect)
                )
            }

            if (options.showCenterCrosshairs) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                drawLine(
                    color = Color(0xCCFF4D94),
                    start = Offset(cx, 0f),
                    end = Offset(cx, size.height),
                    strokeWidth = 1.6f,
                    pathEffect = dashEffect
                )
                drawLine(
                    color = Color(0xCCFF4D94),
                    start = Offset(0f, cy),
                    end = Offset(size.width, cy),
                    strokeWidth = 1.6f,
                    pathEffect = dashEffect
                )
                drawCircle(
                    color = Color(0xEEFF4D94),
                    radius = 6f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2f)
                )
            }
        }

        if (options.showResolutionReadout) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 10.dp, bottom = 10.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xD905080F))
                    .border(1.dp, accentColor.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "$screenBadge • $pageLabel • $resolutionLabel",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = LauncherColors.TextPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

private fun applyTokensOverride(
    base: ConsoleThemeTokens,
    override: DebugPageStyleOverride
): ConsoleThemeTokens {
    if (override == DebugPageStyleOverride.Empty) return base
    val bg = parseDebugHexColor(override.backgroundHex) ?: base.background
    val surf = parseDebugHexColor(override.surfaceHex) ?: base.surface
    val pri = parseDebugHexColor(override.primaryAccentHex) ?: base.primaryAccent
    val sec = parseDebugHexColor(override.secondaryAccentHex) ?: base.secondaryAccent

    val glassSurface = override.glassSurfaceAlpha?.let { a ->
        base.glassSurface.copy(alpha = a.coerceIn(0f, 1f))
    } ?: base.glassSurface
    val glassStrong = override.glassSurfaceAlpha?.let { a ->
        base.glassSurfaceStrong.copy(alpha = (a + 0.10f).coerceIn(0f, 1f))
    } ?: base.glassSurfaceStrong
    val glassBorder = override.glassBorderAlpha?.let { a ->
        base.glassBorder.copy(alpha = a.coerceIn(0f, 1f))
    } ?: base.glassBorder
    val rimLight = override.rimLightAlpha?.let { a ->
        base.glassRimLight.copy(alpha = a.coerceIn(0f, 1f))
    } ?: base.glassRimLight
    val scrim = override.scrimAlpha?.let { a ->
        base.scrim.copy(alpha = a.coerceIn(0f, 1f))
    } ?: base.scrim

    return base.copy(
        background = bg,
        backgroundElevated = if (override.backgroundHex != null) bg else base.backgroundElevated,
        surface = surf,
        surfaceVariant = if (override.surfaceHex != null) surf else base.surfaceVariant,
        glassSurface = glassSurface,
        glassSurfaceStrong = glassStrong,
        glassBorder = glassBorder,
        glassRimLight = rimLight,
        scrim = scrim,
        primaryAccent = pri,
        secondaryAccent = sec,
        showSilkWaves = override.showSilkWavesOverride ?: base.showSilkWaves,
        waveIntensity = override.waveIntensity ?: base.waveIntensity,
        showBokehMotes = override.showBokehOverride ?: base.showBokehMotes,
        showScanlines = override.showScanlinesOverride ?: base.showScanlines,
        bloomAlphaMultiplier = override.bloomMultiplier ?: base.bloomAlphaMultiplier
    )
}

private fun applyTypographyOverride(
    base: Typography,
    override: DebugPageStyleOverride
): Typography {
    val familyChoice = override.fontFamilyChoice
    val titleScale = override.titleFontScale ?: 1f
    val bodyScale = override.bodyFontScale ?: 1f
    val letterDelta = override.letterSpacingDeltaSp ?: 0f
    val lineScale = override.lineHeightScale ?: 1f
    val weightBias = override.fontWeightBias ?: DebugFontWeightBias.NORMAL
    val textSecAlpha = override.textSecondaryAlpha

    val hasAnyTypeOverride = (familyChoice != null && familyChoice != DebugFontFamilyChoice.DEFAULT) ||
        titleScale != 1f ||
        bodyScale != 1f ||
        letterDelta != 0f ||
        lineScale != 1f ||
        weightBias != DebugFontWeightBias.NORMAL ||
        textSecAlpha != null
    if (!hasAnyTypeOverride) return base

    val mappedFamily: FontFamily? = when (familyChoice) {
        null, DebugFontFamilyChoice.DEFAULT -> null
        DebugFontFamilyChoice.SPACE_GROTESK -> CollectorDisplayFontFamily
        DebugFontFamilyChoice.JETBRAINS_MONO -> CollectorHudMonoFontFamily
        DebugFontFamilyChoice.SYSTEM_SANS -> FontFamily.SansSerif
        DebugFontFamilyChoice.EDITORIAL_SERIF -> FontFamily.Serif
        DebugFontFamilyChoice.SYSTEM_MONO -> FontFamily.Monospace
    }

    fun transform(style: TextStyle, sizeScale: Float, isSecondaryText: Boolean): TextStyle {
        val nextFontSize = if (style.fontSize.isSpecified && sizeScale != 1f) {
            (style.fontSize.value * sizeScale).coerceIn(7f, 64f).sp
        } else {
            style.fontSize
        }
        val nextLineHeight = if (style.lineHeight.isSpecified && (lineScale != 1f || sizeScale != 1f)) {
            (style.lineHeight.value * sizeScale * lineScale).coerceIn(9f, 80f).sp
        } else {
            style.lineHeight
        }
        val nextLetterSpacing: TextUnit = if (letterDelta != 0f) {
            val baseLs = if (style.letterSpacing.isSpecified) style.letterSpacing.value else 0f
            (baseLs + letterDelta).sp
        } else {
            style.letterSpacing
        }
        val nextWeight = shiftFontWeight(style.fontWeight, weightBias)
        val nextColor = if (isSecondaryText && textSecAlpha != null && style.color != Color.Unspecified) {
            style.color.copy(alpha = textSecAlpha.coerceIn(0.15f, 1f))
        } else {
            style.color
        }
        return style.copy(
            fontFamily = mappedFamily ?: style.fontFamily,
            fontSize = nextFontSize,
            lineHeight = nextLineHeight,
            letterSpacing = nextLetterSpacing,
            fontWeight = nextWeight,
            color = nextColor
        )
    }

    return base.copy(
        headlineLarge = transform(base.headlineLarge, titleScale, false),
        headlineMedium = transform(base.headlineMedium, titleScale, false),
        titleLarge = transform(base.titleLarge, titleScale, false),
        titleMedium = transform(base.titleMedium, titleScale, false),
        titleSmall = transform(base.titleSmall, titleScale, false),
        bodyLarge = transform(base.bodyLarge, bodyScale, true),
        bodyMedium = transform(base.bodyMedium, bodyScale, true),
        bodySmall = transform(base.bodySmall, bodyScale, true),
        labelLarge = transform(base.labelLarge, bodyScale, false),
        labelMedium = transform(base.labelMedium, bodyScale, true),
        labelSmall = transform(base.labelSmall, bodyScale, true)
    )
}

private fun shiftFontWeight(base: FontWeight?, bias: DebugFontWeightBias): FontWeight? {
    if (bias == DebugFontWeightBias.NORMAL) return base
    val raw = (base ?: FontWeight.Normal).weight
    val delta = when (bias) {
        DebugFontWeightBias.LIGHTER -> -200
        DebugFontWeightBias.NORMAL -> 0
        DebugFontWeightBias.BOLDER -> 200
    }
    return when ((raw + delta).coerceIn(300, 900)) {
        in 0..350 -> FontWeight.Light
        in 351..450 -> FontWeight.Normal
        in 451..550 -> FontWeight.Medium
        in 551..650 -> FontWeight.SemiBold
        in 651..750 -> FontWeight.Bold
        in 751..850 -> FontWeight.ExtraBold
        else -> FontWeight.Black
    }
}
