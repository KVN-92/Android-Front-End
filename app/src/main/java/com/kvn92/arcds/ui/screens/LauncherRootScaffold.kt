package com.kvn92.arcds.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.data.model.ActiveScreenMode
import com.kvn92.arcds.data.model.AynThorSpecs
import com.kvn92.arcds.ui.components.VirtualControllerStrip
import com.kvn92.arcds.ui.components.consoleClickable
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LauncherControllerPalette

/**
 * Root layout switcher with permanently locked screen roles (Top = Primary, Bottom = Companion):
 * - SINGLE_LANDSCAPE: Full-screen Primary surface
 * - REAL_DUAL_DISPLAY: Primary surface on Display 0; CompanionActivity owns Display 1
 * - SIMULATED_DUAL_PORTRAIT: Exact AYN Thor physical screen proportions & scaled dp density,
 *   with a toggleable compact virtual gamepad overlay at the bottom for testing.
 */
@Composable
fun LauncherRootScaffold(
    activeMode: ActiveScreenMode,
    primaryContent: @Composable (compact: Boolean, modifier: Modifier) -> Unit,
    companionContent: @Composable (modifier: Modifier) -> Unit,
    onVirtualCommand: (ControllerCommand) -> Unit,
    onVirtualCommandPress: ((ControllerCommand) -> Unit)? = null,
    onVirtualCommandRelease: ((ControllerCommand) -> Unit)? = null,
    onLeftStickChange: (Float, Float) -> Unit = { _, _ -> },
    onRightStickChange: (Float, Float) -> Unit = { _, _ -> },
    swapFaceButtons: Boolean = false,
    modifier: Modifier = Modifier
) {
    when (activeMode) {
        ActiveScreenMode.SIMULATED_DUAL_PORTRAIT -> {
            var showVirtualPad by rememberSaveable { mutableStateOf(true) }

            BoxWithConstraints(
                modifier = modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                LauncherControllerPalette.SimulatorBackdropTop,
                                LauncherControllerPalette.SimulatorBackdropMid,
                                LauncherControllerPalette.SimulatorBackdropBottom
                            )
                        )
                    )
            ) {
                val dims = AynThorSpecs.solvePortraitSimulatorLayout(
                    availableWidthDp = maxWidth.value,
                    availableHeightDp = maxHeight.value
                )
                val baseDensity = LocalDensity.current

                val topWidthPx = with(baseDensity) { dims.topWidthDp.dp.toPx() }
                val topScaledDensity = Density(
                    density = (topWidthPx / AynThorSpecs.TOP_LOGICAL_WIDTH_DP).coerceAtLeast(0.5f),
                    fontScale = 1f
                )

                val expandedBottomWidthDp = if (showVirtualPad) dims.bottomWidthDp else (maxWidth.value - 12f).coerceAtLeast(dims.bottomWidthDp)
                val expandedBottomHeightDp = if (showVirtualPad) {
                    dims.bottomHeightDp
                } else {
                    (maxHeight.value - dims.topHeightDp - 64f).coerceAtLeast(dims.bottomHeightDp)
                }
                val bottomWidthPx = with(baseDensity) { expandedBottomWidthDp.dp.toPx() }
                val bottomScaledDensity = Density(
                    density = (bottomWidthPx / AynThorSpecs.BOTTOM_LOGICAL_WIDTH_DP).coerceAtLeast(0.5f),
                    fontScale = 1f
                )

                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(4.dp))

                    // Top 6.0" 16:9 Screen Frame (locked Primary)
                    Box(
                        modifier = Modifier
                            .width(dims.topWidthDp.dp)
                            .height(dims.topHeightDp.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.2.dp, LauncherColors.GlassBorder, RoundedCornerShape(10.dp))
                    ) {
                        CompositionLocalProvider(LocalDensity provides topScaledDensity) {
                            primaryContent(false, Modifier.fillMaxSize())
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Bottom Companion Screen Frame (expands gracefully when virtual pad is hidden)
                    Box(
                        modifier = Modifier
                            .width(expandedBottomWidthDp.dp)
                            .height(expandedBottomHeightDp.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, LauncherColors.GlassBorder.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                    ) {
                        CompositionLocalProvider(LocalDensity provides bottomScaledDensity) {
                            companionContent(Modifier.fillMaxSize())
                        }
                    }

                    if (showVirtualPad) {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }

                // Compact toggleable virtual gamepad overlaid at the bottom of Portrait Simulator
                AnimatedVisibility(
                    visible = showVirtualPad,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height((maxHeight.value - dims.topHeightDp - dims.bottomHeightDp - 14f).coerceIn(190f, 320f).dp)
                        .zIndex(10f)
                ) {
                    VirtualControllerStrip(
                        onCommand = onVirtualCommand,
                        onCommandPress = onVirtualCommandPress,
                        onCommandRelease = onVirtualCommandRelease,
                        onLeftStickChange = onLeftStickChange,
                        onRightStickChange = onRightStickChange,
                        swapFaceButtons = swapFaceButtons,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Quick 48dp toggle pill for Virtual Gamepad in Portrait Simulator
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 10.dp, bottom = 8.dp)
                        .zIndex(20f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .background(LauncherControllerPalette.SimulatorToggleSurface)
                            .border(1.dp, LauncherColors.FocusCyan.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                            .consoleClickable { showVirtualPad = !showVirtualPad }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("portrait_sim_virtual_pad_toggle"),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (showVirtualPad) Icons.Rounded.VisibilityOff else Icons.Rounded.SportsEsports,
                            contentDescription = if (showVirtualPad) "Hide Virtual Gamepad" else "Show Virtual Gamepad",
                            tint = LauncherColors.FocusCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (showVirtualPad) "Hide Pad" else "Pad",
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
            }
        }
        ActiveScreenMode.REAL_DUAL_DISPLAY -> {
            primaryContent(false, modifier.fillMaxSize())
        }
        ActiveScreenMode.SINGLE_LANDSCAPE -> {
            primaryContent(false, modifier.fillMaxSize())
        }
    }
}
