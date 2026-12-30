package com.kvn92.arcds.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Grid4x4
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.kvn92.arcds.core.debug.DebugFontFamilyChoice
import com.kvn92.arcds.core.debug.DebugFontWeightBias
import com.kvn92.arcds.core.debug.DebugInspectorUiState
import com.kvn92.arcds.core.debug.DebugStyleInspectorController
import com.kvn92.arcds.core.debug.DebugStylePageId
import com.kvn92.arcds.data.model.LibraryViewEngine
import com.kvn92.arcds.data.model.MetadataPlacement
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun DebugLayoutTab(
    state: DebugInspectorUiState,
    controller: DebugStyleInspectorController,
    accentColor: Color
) {
    val o = state.activePageOverride
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DebugSectionLabel("Padding & Offsets", accentColor)
        DebugSliderRow("Padding Top", o.paddingTopDp, 0f, 0f, 96f, 2f, accentColor, { "${it.roundToInt()}dp" }, { v -> controller.updateActiveOverride { it.copy(paddingTopDp = v) } }, { controller.updateActiveOverride { it.copy(paddingTopDp = null) } })
        DebugSliderRow("Padding Bottom", o.paddingBottomDp, 0f, 0f, 96f, 2f, accentColor, { "${it.roundToInt()}dp" }, { v -> controller.updateActiveOverride { it.copy(paddingBottomDp = v) } }, { controller.updateActiveOverride { it.copy(paddingBottomDp = null) } })
        DebugSliderRow("Padding Start", o.paddingStartDp, 0f, 0f, 96f, 2f, accentColor, { "${it.roundToInt()}dp" }, { v -> controller.updateActiveOverride { it.copy(paddingStartDp = v) } }, { controller.updateActiveOverride { it.copy(paddingStartDp = null) } })
        DebugSliderRow("Padding End", o.paddingEndDp, 0f, 0f, 96f, 2f, accentColor, { "${it.roundToInt()}dp" }, { v -> controller.updateActiveOverride { it.copy(paddingEndDp = v) } }, { controller.updateActiveOverride { it.copy(paddingEndDp = null) } })
        DebugSliderRow("Offset X", o.offsetXDp, 0f, -80f, 80f, 2f, accentColor, { "${it.roundToInt()}dp" }, { v -> controller.updateActiveOverride { it.copy(offsetXDp = v) } }, { controller.updateActiveOverride { it.copy(offsetXDp = null) } })
        DebugSliderRow("Offset Y", o.offsetYDp, 0f, -80f, 80f, 2f, accentColor, { "${it.roundToInt()}dp" }, { v -> controller.updateActiveOverride { it.copy(offsetYDp = v) } }, { controller.updateActiveOverride { it.copy(offsetYDp = null) } })

        DebugSectionLabel("Scale, Geometry & Bars", accentColor)
        DebugSliderRow("Content Scale", o.contentScale, 1f, 0.75f, 1.25f, 0.02f, accentColor, { String.format(Locale.US, "%.2fx", it) }, { v -> controller.updateActiveOverride { it.copy(contentScale = v) } }, { controller.updateActiveOverride { it.copy(contentScale = null) } })
        DebugSliderRow("UI Density Scale", o.uiDensityScale, 1f, 0.70f, 1.40f, 0.02f, accentColor, { String.format(Locale.US, "%.2fx", it) }, { v -> controller.updateActiveOverride { it.copy(uiDensityScale = v) } }, { controller.updateActiveOverride { it.copy(uiDensityScale = null) } })
        DebugSliderRow("Corner Radius", o.cornerRadiusDp, 12f, 0f, 36f, 1f, accentColor, { "${it.roundToInt()}dp" }, { v -> controller.updateActiveOverride { it.copy(cornerRadiusDp = v) } }, { controller.updateActiveOverride { it.copy(cornerRadiusDp = null) } })
        DebugSliderRow("Border Width", o.borderWidthDp, 1f, 0f, 5f, 0.2f, accentColor, { String.format(Locale.US, "%.1fdp", it) }, { v -> controller.updateActiveOverride { it.copy(borderWidthDp = v) } }, { controller.updateActiveOverride { it.copy(borderWidthDp = null) } })
        DebugSliderRow("Spacing Scale", o.spacingScale, 1f, 0.60f, 1.80f, 0.05f, accentColor, { String.format(Locale.US, "%.2fx", it) }, { v -> controller.updateActiveOverride { it.copy(spacingScale = v) } }, { controller.updateActiveOverride { it.copy(spacingScale = null) } })
        DebugSliderRow("Container Max Width", o.containerWidthFraction, 1f, 0.60f, 1f, 0.02f, accentColor, { "${(it * 100).roundToInt()}%" }, { v -> controller.updateActiveOverride { it.copy(containerWidthFraction = v) } }, { controller.updateActiveOverride { it.copy(containerWidthFraction = null) } })
        DebugSliderRow("Top Bar Height", o.topBarHeightDp, 48f, 32f, 110f, 2f, accentColor, { "${it.roundToInt()}dp" }, { v -> controller.updateActiveOverride { it.copy(topBarHeightDp = v) } }, { controller.updateActiveOverride { it.copy(topBarHeightDp = null) } })
        DebugSliderRow("Bottom Bar Height", o.bottomBarHeightDp, 44f, 28f, 110f, 2f, accentColor, { "${it.roundToInt()}dp" }, { v -> controller.updateActiveOverride { it.copy(bottomBarHeightDp = v) } }, { controller.updateActiveOverride { it.copy(bottomBarHeightDp = null) } })
        DebugSliderRow("Card Aspect Ratio", o.cardAspectRatio, 1.0f, 0.55f, 2.0f, 0.05f, accentColor, { String.format(Locale.US, "%.2f", it) }, { v -> controller.updateActiveOverride { it.copy(cardAspectRatio = v) } }, { controller.updateActiveOverride { it.copy(cardAspectRatio = null) } })

        val isLibraryPage = state.activePageId == DebugStylePageId.PRIMARY_CONSOLE_DECK ||
            state.activePageId == DebugStylePageId.PRIMARY_GAMES_LIBRARY ||
            state.activePageId == DebugStylePageId.GLOBAL_APP
        if (isLibraryPage) {
            val lp = o.libraryPreview
            DebugSectionLabel("Debug-Layered Console/Games Preview", LauncherColors.AccentAmber)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                DebugChipButton("Saved Engine", lp.viewEngine == null, LauncherColors.AccentAmber, onClick = {
                    controller.updateActiveOverride { it.copy(libraryPreview = it.libraryPreview.copy(viewEngine = null)) }
                })
                LibraryViewEngine.entries.forEach { engine ->
                    DebugChipButton(engine.name, lp.viewEngine == engine, LauncherColors.AccentAmber, onClick = {
                        controller.updateActiveOverride { it.copy(libraryPreview = it.libraryPreview.copy(viewEngine = engine)) }
                    })
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                DebugChipButton("Saved Meta", lp.metadataPlacement == null, LauncherColors.AccentAmber, onClick = {
                    controller.updateActiveOverride { it.copy(libraryPreview = it.libraryPreview.copy(metadataPlacement = null)) }
                })
                MetadataPlacement.entries.forEach { place ->
                    DebugChipButton(place.name, lp.metadataPlacement == place, LauncherColors.AccentAmber, onClick = {
                        controller.updateActiveOverride { it.copy(libraryPreview = it.libraryPreview.copy(metadataPlacement = place)) }
                    })
                }
            }
            DebugSliderRow("Grid Columns", lp.gridColumns?.toFloat(), 4f, 2f, 8f, 1f, LauncherColors.AccentAmber, { "${it.roundToInt()} cols" }, { v -> controller.updateActiveOverride { it.copy(libraryPreview = it.libraryPreview.copy(gridColumns = v.roundToInt())) } }, { controller.updateActiveOverride { it.copy(libraryPreview = it.libraryPreview.copy(gridColumns = null)) } })
            DebugSliderRow("Card Scale %", lp.cardScalePercent?.toFloat(), 100f, 70f, 140f, 2f, LauncherColors.AccentAmber, { "${it.roundToInt()}%" }, { v -> controller.updateActiveOverride { it.copy(libraryPreview = it.libraryPreview.copy(cardScalePercent = v.roundToInt())) } }, { controller.updateActiveOverride { it.copy(libraryPreview = it.libraryPreview.copy(cardScalePercent = null)) } })
            DebugSliderRow("Tile Spacing", lp.tileSpacingDp, 10f, 2f, 32f, 1f, LauncherColors.AccentAmber, { "${it.roundToInt()}dp" }, { v -> controller.updateActiveOverride { it.copy(libraryPreview = it.libraryPreview.copy(tileSpacingDp = v)) } }, { controller.updateActiveOverride { it.copy(libraryPreview = it.libraryPreview.copy(tileSpacingDp = null)) } })
            DebugSliderRow("Backdrop Dim %", lp.backdropDimPercent?.toFloat(), 45f, 0f, 95f, 5f, LauncherColors.AccentAmber, { "${it.roundToInt()}%" }, { v -> controller.updateActiveOverride { it.copy(libraryPreview = it.libraryPreview.copy(backdropDimPercent = v.roundToInt())) } }, { controller.updateActiveOverride { it.copy(libraryPreview = it.libraryPreview.copy(backdropDimPercent = null)) } })
            DebugSliderRow("Carousel Hero Scale", lp.carouselHeroScale, 1.15f, 0.85f, 1.55f, 0.05f, LauncherColors.AccentAmber, { String.format(Locale.US, "%.2fx", it) }, { v -> controller.updateActiveOverride { it.copy(libraryPreview = it.libraryPreview.copy(carouselHeroScale = v)) } }, { controller.updateActiveOverride { it.copy(libraryPreview = it.libraryPreview.copy(carouselHeroScale = null)) } })
            DebugSliderRow("Carousel Tilt", lp.carouselTiltDegrees, 18f, 0f, 45f, 2f, LauncherColors.AccentAmber, { "${it.roundToInt()}°" }, { v -> controller.updateActiveOverride { it.copy(libraryPreview = it.libraryPreview.copy(carouselTiltDegrees = v)) } }, { controller.updateActiveOverride { it.copy(libraryPreview = it.libraryPreview.copy(carouselTiltDegrees = null)) } })
            DebugSliderRow("Carousel Overlap", lp.carouselOverlapPercent, 0.18f, 0f, 0.55f, 0.02f, LauncherColors.AccentAmber, { "${(it * 100).roundToInt()}%" }, { v -> controller.updateActiveOverride { it.copy(libraryPreview = it.libraryPreview.copy(carouselOverlapPercent = v)) } }, { controller.updateActiveOverride { it.copy(libraryPreview = it.libraryPreview.copy(carouselOverlapPercent = null)) } })
        }
    }
}

@Composable
fun DebugTypographyTab(
    state: DebugInspectorUiState,
    controller: DebugStyleInspectorController,
    accentColor: Color
) {
    val o = state.activePageOverride
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DebugSectionLabel("Live Font Family Switcher", accentColor)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val activeFamily = o.fontFamilyChoice ?: DebugFontFamilyChoice.DEFAULT
            DebugFontFamilyChoice.entries.forEach { choice ->
                DebugChipButton(
                    label = choice.label,
                    selected = activeFamily == choice,
                    accentColor = accentColor,
                    onClick = {
                        controller.updateActiveOverride {
                            it.copy(fontFamilyChoice = if (choice == DebugFontFamilyChoice.DEFAULT) null else choice)
                        }
                    },
                    testTag = "debug_font_family_${choice.name.lowercase()}"
                )
            }
        }

        DebugSectionLabel("Scale & Rhythm", accentColor)
        DebugSliderRow("Global Font Scale", o.fontScale, 1f, 0.70f, 1.55f, 0.05f, accentColor, { String.format(Locale.US, "%.2fx", it) }, { v -> controller.updateActiveOverride { it.copy(fontScale = v) } }, { controller.updateActiveOverride { it.copy(fontScale = null) } })
        DebugSliderRow("Title Scale", o.titleFontScale, 1f, 0.70f, 1.60f, 0.05f, accentColor, { String.format(Locale.US, "%.2fx", it) }, { v -> controller.updateActiveOverride { it.copy(titleFontScale = v) } }, { controller.updateActiveOverride { it.copy(titleFontScale = null) } })
        DebugSliderRow("Body & Label Scale", o.bodyFontScale, 1f, 0.70f, 1.50f, 0.05f, accentColor, { String.format(Locale.US, "%.2fx", it) }, { v -> controller.updateActiveOverride { it.copy(bodyFontScale = v) } }, { controller.updateActiveOverride { it.copy(bodyFontScale = null) } })
        DebugSliderRow("Letter Spacing", o.letterSpacingDeltaSp, 0f, -1.5f, 3.0f, 0.1f, accentColor, { String.format(Locale.US, "%+.1fsp", it) }, { v -> controller.updateActiveOverride { it.copy(letterSpacingDeltaSp = v) } }, { controller.updateActiveOverride { it.copy(letterSpacingDeltaSp = null) } })
        DebugSliderRow("Line Height Scale", o.lineHeightScale, 1f, 0.80f, 1.50f, 0.05f, accentColor, { String.format(Locale.US, "%.2fx", it) }, { v -> controller.updateActiveOverride { it.copy(lineHeightScale = v) } }, { controller.updateActiveOverride { it.copy(lineHeightScale = null) } })

        DebugSectionLabel("Weight Bias", accentColor)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val activeBias = o.fontWeightBias ?: DebugFontWeightBias.NORMAL
            DebugFontWeightBias.entries.forEach { bias ->
                DebugChipButton(
                    label = bias.label,
                    selected = activeBias == bias,
                    accentColor = accentColor,
                    onClick = {
                        controller.updateActiveOverride {
                            it.copy(fontWeightBias = if (bias == DebugFontWeightBias.NORMAL) null else bias)
                        }
                    }
                )
            }
        }
    }
}

private val CURATED_SWATCHES = listOf(
    "#FF38BDF8", "#FF60C5FF", "#FF22D3EE", "#FF4ADE80",
    "#FFF59E0B", "#FFF43F5E", "#FFA78BFA", "#FFEC4899",
    "#FFFFFFFF", "#FF000000", "#FF06090F", "#FF0D1320",
    "#FF141B2D", "#FF1E293B"
)

@Composable
fun DebugColorsGlassTab(
    state: DebugInspectorUiState,
    controller: DebugStyleInspectorController,
    accentColor: Color
) {
    val o = state.activePageOverride
    var selectedSlot by rememberSaveable { mutableIntStateOf(0) }
    val slots = listOf(
        Triple("primaryAccentHex", "Primary Accent", o.primaryAccentHex),
        Triple("secondaryAccentHex", "Secondary Accent", o.secondaryAccentHex),
        Triple("backgroundHex", "Background", o.backgroundHex),
        Triple("surfaceHex", "Surface", o.surfaceHex)
    )
    val (slotKey, slotLabel, currentHex) = slots[selectedSlot.coerceIn(0, slots.lastIndex)]
    val parsedColor = parseDebugHexColor(currentHex) ?: accentColor
    val hsl = colorToHsl(parsedColor)

    fun setSlotHex(hex: String?) {
        controller.updateActiveOverride { cur ->
            when (slotKey) {
                "primaryAccentHex" -> cur.copy(primaryAccentHex = hex)
                "secondaryAccentHex" -> cur.copy(secondaryAccentHex = hex)
                "backgroundHex" -> cur.copy(backgroundHex = hex)
                "surfaceHex" -> cur.copy(surfaceHex = hex)
                else -> cur
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DebugSectionLabel("Color Target & Quick Actions", accentColor)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            slots.forEachIndexed { idx, (_, label, hex) ->
                DebugChipButton(
                    label = if (hex != null) "$label *" else label,
                    selected = selectedSlot == idx,
                    accentColor = parseDebugHexColor(hex) ?: accentColor,
                    onClick = { selectedSlot = idx }
                )
            }
        }

        // Direct Hex Input + Match Console Color + Reset Color
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DebugChipButton(
                label = currentHex ?: "Hex Input",
                selected = currentHex != null,
                accentColor = parsedColor,
                icon = Icons.Rounded.Tag,
                onClick = { controller.openInlineEditorForHexColor(slotKey, slotLabel, currentHex) },
                testTag = "debug_color_hex_input"
            )
            state.runtimeContext.activeConsoleAccentHex?.let { consoleHex ->
                DebugChipButton(
                    label = "Match Console",
                    selected = false,
                    accentColor = parseDebugHexColor(consoleHex) ?: accentColor,
                    icon = Icons.Rounded.AutoFixHigh,
                    onClick = { setSlotHex(consoleHex) },
                    testTag = "debug_color_match_console"
                )
            }
            if (currentHex != null) {
                DebugChipButton(
                    label = "Reset $slotLabel",
                    selected = false,
                    accentColor = LauncherColors.StatusRed,
                    icon = Icons.Rounded.RestartAlt,
                    onClick = { setSlotHex(null) }
                )
            }
        }

        // Curated swatches
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CURATED_SWATCHES.forEach { hex ->
                val swatchColor = parseDebugHexColor(hex) ?: Color.White
                val isSelected = currentHex.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.35f),
                            shape = CircleShape
                        )
                        .consoleClickable { setSlotHex(hex) }
                )
            }
        }

        // HSL + Alpha sliders for exact live tuning
        DebugSliderRow("Hue", if (currentHex != null) hsl[0] else null, hsl[0], 0f, 360f, 3f, parsedColor, { "${it.roundToInt()}°" }, { h -> setSlotHex(hslToColor(h, hsl[1], hsl[2], parsedColor.alpha).toDebugHexString()) }, { setSlotHex(null) })
        DebugSliderRow("Saturation", if (currentHex != null) hsl[1] else null, hsl[1], 0f, 1f, 0.03f, parsedColor, { "${(it * 100).roundToInt()}%" }, { s -> setSlotHex(hslToColor(hsl[0], s, hsl[2], parsedColor.alpha).toDebugHexString()) }, { setSlotHex(null) })
        DebugSliderRow("Lightness", if (currentHex != null) hsl[2] else null, hsl[2], 0f, 1f, 0.03f, parsedColor, { "${(it * 100).roundToInt()}%" }, { l -> setSlotHex(hslToColor(hsl[0], hsl[1], l, parsedColor.alpha).toDebugHexString()) }, { setSlotHex(null) })
        DebugSliderRow("Color Alpha", if (currentHex != null) parsedColor.alpha else null, parsedColor.alpha, 0.05f, 1f, 0.05f, parsedColor, { "${(it * 100).roundToInt()}%" }, { a -> setSlotHex(parsedColor.copy(alpha = a).toDebugHexString()) }, { setSlotHex(null) })

        DebugSectionLabel("Glass, Rim & Opacity Tokens", accentColor)
        DebugSliderRow("Glass Surface Alpha", o.glassSurfaceAlpha, 0.80f, 0.05f, 1f, 0.03f, accentColor, { "${(it * 100).roundToInt()}%" }, { v -> controller.updateActiveOverride { it.copy(glassSurfaceAlpha = v) } }, { controller.updateActiveOverride { it.copy(glassSurfaceAlpha = null) } })
        DebugSliderRow("Glass Border Alpha", o.glassBorderAlpha, 0.16f, 0f, 1f, 0.03f, accentColor, { "${(it * 100).roundToInt()}%" }, { v -> controller.updateActiveOverride { it.copy(glassBorderAlpha = v) } }, { controller.updateActiveOverride { it.copy(glassBorderAlpha = null) } })
        DebugSliderRow("Rim Light Alpha", o.rimLightAlpha, 0.26f, 0f, 1f, 0.03f, accentColor, { "${(it * 100).roundToInt()}%" }, { v -> controller.updateActiveOverride { it.copy(rimLightAlpha = v) } }, { controller.updateActiveOverride { it.copy(rimLightAlpha = null) } })
        DebugSliderRow("Scrim Alpha", o.scrimAlpha, 0.65f, 0f, 1f, 0.03f, accentColor, { "${(it * 100).roundToInt()}%" }, { v -> controller.updateActiveOverride { it.copy(scrimAlpha = v) } }, { controller.updateActiveOverride { it.copy(scrimAlpha = null) } })
        DebugSliderRow("Secondary Text Alpha", o.textSecondaryAlpha, 0.72f, 0.20f, 1f, 0.03f, accentColor, { "${(it * 100).roundToInt()}%" }, { v -> controller.updateActiveOverride { it.copy(textSecondaryAlpha = v) } }, { controller.updateActiveOverride { it.copy(textSecondaryAlpha = null) } })
        DebugSliderRow("Bloom Multiplier", o.bloomMultiplier, 1f, 0f, 2.5f, 0.1f, accentColor, { String.format(Locale.US, "%.1fx", it) }, { v -> controller.updateActiveOverride { it.copy(bloomMultiplier = v) } }, { controller.updateActiveOverride { it.copy(bloomMultiplier = null) } })
    }
}

@Composable
fun DebugFxGuidesTab(
    state: DebugInspectorUiState,
    controller: DebugStyleInspectorController,
    accentColor: Color
) {
    val o = state.activePageOverride
    val r = state.rulerOptions
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DebugSectionLabel("Ruler & Alignment Guides (4 Selectable)", accentColor)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DebugChipButton("8dp Grid", r.showGrid8dp, accentColor, icon = Icons.Rounded.Grid4x4, onClick = {
                controller.updateRulerOptions { it.copy(showGrid8dp = !it.showGrid8dp) }
            }, testTag = "debug_ruler_grid_8dp")
            DebugChipButton("Safe Area", r.showSafeAreaBounds, LauncherColors.AccentAmber, icon = Icons.Rounded.ViewQuilt, onClick = {
                controller.updateRulerOptions { it.copy(showSafeAreaBounds = !it.showSafeAreaBounds) }
            }, testTag = "debug_ruler_safe_area")
            DebugChipButton("dp/px/dpi HUD", r.showResolutionReadout, LauncherColors.StatusGreen, icon = Icons.Rounded.Straighten, onClick = {
                controller.updateRulerOptions { it.copy(showResolutionReadout = !it.showResolutionReadout) }
            }, testTag = "debug_ruler_resolution")
            DebugChipButton("Crosshairs", r.showCenterCrosshairs, Color(0xFFFF4D94), icon = Icons.Rounded.MyLocation, onClick = {
                controller.updateRulerOptions { it.copy(showCenterCrosshairs = !it.showCenterCrosshairs) }
            }, testTag = "debug_ruler_crosshairs")
        }

        DebugSectionLabel("Atmosphere & Color Grade", accentColor)
        DebugSliderRow("Backdrop Dim Overlay", o.backdropDimAlpha, 0f, 0f, 0.85f, 0.03f, accentColor, { "${(it * 100).roundToInt()}%" }, { v -> controller.updateActiveOverride { it.copy(backdropDimAlpha = v) } }, { controller.updateActiveOverride { it.copy(backdropDimAlpha = null) } })
        DebugSliderRow("Edge Vignette", o.vignetteAlpha, 0f, 0f, 0.90f, 0.03f, accentColor, { "${(it * 100).roundToInt()}%" }, { v -> controller.updateActiveOverride { it.copy(vignetteAlpha = v) } }, { controller.updateActiveOverride { it.copy(vignetteAlpha = null) } })
        DebugSliderRow("Saturation", o.saturation, 1f, 0f, 2f, 0.05f, accentColor, { String.format(Locale.US, "%.2fx", it) }, { v -> controller.updateActiveOverride { it.copy(saturation = v) } }, { controller.updateActiveOverride { it.copy(saturation = null) } })
        DebugSliderRow("Brightness Offset", o.brightnessOffset, 0f, -0.40f, 0.40f, 0.02f, accentColor, { String.format(Locale.US, "%+.0f%%", it * 100f) }, { v -> controller.updateActiveOverride { it.copy(brightnessOffset = v) } }, { controller.updateActiveOverride { it.copy(brightnessOffset = null) } })
        DebugSliderRow("Wave Intensity", o.waveIntensity, 1f, 0f, 2.5f, 0.1f, accentColor, { String.format(Locale.US, "%.1fx", it) }, { v -> controller.updateActiveOverride { it.copy(waveIntensity = v) } }, { controller.updateActiveOverride { it.copy(waveIntensity = null) } })

        DebugTriStateRow(
            label = "Silk Waves",
            value = o.showSilkWavesOverride,
            accentColor = accentColor,
            onChange = { v -> controller.updateActiveOverride { it.copy(showSilkWavesOverride = v) } }
        )
        DebugTriStateRow(
            label = "Bokeh Motes",
            value = o.showBokehOverride,
            accentColor = accentColor,
            onChange = { v -> controller.updateActiveOverride { it.copy(showBokehOverride = v) } }
        )
        DebugTriStateRow(
            label = "CRT Scanlines",
            value = o.showScanlinesOverride,
            accentColor = accentColor,
            onChange = { v -> controller.updateActiveOverride { it.copy(showScanlinesOverride = v) } }
        )
    }
}

@Composable
fun DebugLogExportTab(
    state: DebugInspectorUiState,
    controller: DebugStyleInspectorController,
    accentColor: Color
) {
    val activeDiffs = state.activePageOverride.diffMap()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Export + Share primary actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DebugChipButton(
                label = "Save All Logs",
                selected = true,
                accentColor = LauncherColors.StatusGreen,
                icon = Icons.Rounded.Save,
                onClick = { controller.exportAllLogs() },
                testTag = "debug_export_save_all"
            )
            DebugChipButton(
                label = "Share Style Log",
                selected = false,
                accentColor = accentColor,
                icon = Icons.Rounded.Share,
                onClick = { controller.shareLatestLog(journalOnly = false) },
                testTag = "debug_export_share_style"
            )
            DebugChipButton(
                label = "Share Journal",
                selected = false,
                accentColor = LauncherColors.AccentAmber,
                icon = Icons.Rounded.Share,
                onClick = { controller.shareLatestLog(journalOnly = true) },
                testTag = "debug_export_share_journal"
            )
            DebugChipButton(
                label = "Page Note",
                selected = state.activePageOverride.developerNote.isNotBlank(),
                accentColor = accentColor,
                icon = Icons.Rounded.EditNote,
                onClick = { controller.openInlineEditorForPageNote() },
                testTag = "debug_export_page_note"
            )
        }

        // Reset & New Session actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DebugChipButton(
                label = "Reset Page",
                selected = false,
                accentColor = LauncherColors.AccentAmber,
                icon = Icons.Rounded.RestartAlt,
                onClick = { controller.resetActivePage() },
                testTag = "debug_export_reset_page"
            )
            DebugChipButton(
                label = "Reset All Styles",
                selected = false,
                accentColor = LauncherColors.StatusRed,
                icon = Icons.Rounded.DeleteSweep,
                onClick = { controller.resetAllPages() },
                testTag = "debug_export_reset_all"
            )
            DebugChipButton(
                label = "Start New Session",
                selected = false,
                accentColor = LauncherColors.StatusRed,
                icon = Icons.Rounded.Palette,
                onClick = { controller.archiveAndStartNewSession() },
                testTag = "debug_export_new_session"
            )
        }

        // Session summary & live DIFF preview
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.04f))
                .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "SESSION: ${state.totalModifiedProfilesCount} pages modified • ${state.totalStyleChangesCount} tweaks • ${state.journalEntries.size} voice notes",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor
            )
            if (state.lastExportStylePath != null) {
                Text(
                    text = "Style Log: ${state.lastExportStylePath}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily, fontSize = 9.5.sp),
                    color = LauncherColors.StatusGreen
                )
            }
            if (state.lastExportJournalPath != null) {
                Text(
                    text = "Journal: ${state.lastExportJournalPath}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily, fontSize = 9.5.sp),
                    color = LauncherColors.StatusGreen
                )
            }
            if (state.activePageOverride.developerNote.isNotBlank()) {
                Text(
                    text = "Page Note: ${state.activePageOverride.developerNote}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = LauncherColors.AccentAmber
                )
            }
            DebugSectionLabel("Active Page DIFF (${state.activeProfileKey.displayLabel})", accentColor)
            if (activeDiffs.isEmpty()) {
                Text(
                    text = "(No changes on this page yet)",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily, fontSize = 10.sp),
                    color = LauncherColors.TextMuted
                )
            } else {
                activeDiffs.forEach { (key, pair) ->
                    Text(
                        text = "$key: ${pair.second} -> ${pair.first}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily, fontSize = 10.sp),
                        color = LauncherColors.TextPrimary
                    )
                }
            }
        }
    }
}

private fun colorToHsl(color: Color): FloatArray {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val l = (max + min) / 2f
    val d = max - min
    if (d == 0f) return floatArrayOf(0f, 0f, l)
    val s = d / (1f - abs(2f * l - 1f)).coerceAtLeast(0.0001f)
    val h = when (max) {
        r -> ((g - b) / d + (if (g < b) 6f else 0f)) * 60f
        g -> ((b - r) / d + 2f) * 60f
        else -> ((r - g) / d + 4f) * 60f
    }
    return floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

private fun hslToColor(h: Float, s: Float, l: Float, alpha: Float): Color {
    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = alpha.coerceIn(0f, 1f)
    )
}
