package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.data.model.ActiveScreenMode
import com.kvn92.androidfrontend.data.model.AynThorSpecs
import com.kvn92.androidfrontend.ui.components.VirtualControllerStrip
import com.kvn92.androidfrontend.ui.theme.LauncherColors

/**
 * Root layout switcher supporting:
 * - SINGLE_LANDSCAPE: Full-screen Primary surface
 * - REAL_DUAL_DISPLAY: Primary surface (or swapped Companion surface when swapDisplays = true)
 * - SIMULATED_DUAL_PORTRAIT: Exact AYN Thor physical screen proportions & scaled dp density:
 *   Top 6.0" 16:9 (1920x1080 -> 853.33x480dp),
 *   Middle 3.92" 31:27 (1240x1080 -> 472.38x411.43dp, 56.53% physical width),
 *   Bottom full-width 1:1 AYN Thor virtual controller deck.
 */
@Composable
fun LauncherRootScaffold(
    activeMode: ActiveScreenMode,
    swapDisplays: Boolean,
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
            BoxWithConstraints(
                modifier = modifier
                    .fillMaxSize()
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(Color(0xFF04060A), Color(0xFF090D14), Color(0xFF06090F))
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

                val bottomWidthPx = with(baseDensity) { dims.bottomWidthDp.dp.toPx() }
                val bottomScaledDensity = Density(
                    density = (bottomWidthPx / AynThorSpecs.BOTTOM_LOGICAL_WIDTH_DP).coerceAtLeast(0.5f),
                    fontScale = 1f
                )

                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(4.dp))

                    // Top 6.0" 16:9 Screen Frame (scaled to 853.33x480dp AYN Thor logical viewport)
                    Box(
                        modifier = Modifier
                            .width(dims.topWidthDp.dp)
                            .height(dims.topHeightDp.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.2.dp, LauncherColors.GlassBorder, RoundedCornerShape(10.dp))
                    ) {
                        CompositionLocalProvider(LocalDensity provides topScaledDensity) {
                            if (swapDisplays) {
                                companionContent(Modifier.fillMaxSize())
                            } else {
                                primaryContent(false, Modifier.fillMaxSize())
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Middle 3.92" 31:27 Screen Frame (56.53% of top width, scaled to 472.38x411.43dp)
                    Box(
                        modifier = Modifier
                            .width(dims.bottomWidthDp.dp)
                            .height(dims.bottomHeightDp.dp)
                            .then(
                                if (swapDisplays) {
                                    Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(1.2.dp, LauncherColors.GlassBorder, RoundedCornerShape(10.dp))
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        CompositionLocalProvider(LocalDensity provides bottomScaledDensity) {
                            if (swapDisplays) {
                                primaryContent(false, Modifier.fillMaxSize())
                            } else {
                                companionContent(Modifier.fillMaxSize())
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Full-width 1:1 AYN Thor Virtual Controller Deck
                    VirtualControllerStrip(
                        onCommand = onVirtualCommand,
                        onCommandPress = onVirtualCommandPress,
                        onCommandRelease = onVirtualCommandRelease,
                        onLeftStickChange = onLeftStickChange,
                        onRightStickChange = onRightStickChange,
                        swapFaceButtons = swapFaceButtons,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
        ActiveScreenMode.REAL_DUAL_DISPLAY -> {
            if (swapDisplays) {
                companionContent(modifier.fillMaxSize())
            } else {
                primaryContent(false, modifier.fillMaxSize())
            }
        }
        ActiveScreenMode.SINGLE_LANDSCAPE -> {
            primaryContent(false, modifier.fillMaxSize())
        }
    }
}
