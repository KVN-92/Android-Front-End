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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
    debugModeEnabled: Boolean = false,
    isDebugOpen: Boolean = false,
    onToggleDebugInspector: () -> Unit = {},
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

                val expandedBottomWidthDp = if (showVirtualPad) dims.bottomWidthDp else (maxWidth.value - 12f).coerceAtLeast(dims.bottomWidthDp)
                val expandedBottomHeightDp = if (showVirtualPad) {
                    dims.bottomHeightDp
                } else {
                    (maxHeight.value - dims.topHeightDp - 24f).coerceAtLeast(dims.bottomHeightDp)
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

                // Quick 48dp toggle pills for Debug Inspector + Virtual Gamepad in Portrait Simulator
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = 8.dp)
                        .zIndex(20f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (debugModeEnabled) {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isDebugOpen) LauncherColors.AccentAmber.copy(alpha = 0.28f) else Color(0xE60C111B))
                                .border(
                                    1.dp,
                                    if (isDebugOpen) LauncherColors.AccentAmber else LauncherColors.AccentAmber.copy(alpha = 0.55f),
                                    RoundedCornerShape(999.dp)
                                )
                                .consoleClickable { onToggleDebugInspector() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("portrait_sim_debug_toggle"),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BugReport,
                                contentDescription = "Toggle Debug Style Inspector",
                                tint = LauncherColors.AccentAmber,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Debug",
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

                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xE60C111B))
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
            var cornerTapCount by remember { mutableIntStateOf(0) }
            var lastCornerTapMs by remember { mutableLongStateOf(0L) }
            Box(modifier = modifier.fillMaxSize()) {
                primaryContent(false, Modifier.fillMaxSize())
                // Optional discreet top-right 3-tap touch trigger for single-screen devices without gamepad
                if (debugModeEnabled && !isDebugOpen) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(48.dp)
                            .zIndex(15f)
                            .consoleClickable {
                                val now = android.os.SystemClock.elapsedRealtime()
                                if (now - lastCornerTapMs > 900L) {
                                    cornerTapCount = 1
                                } else {
                                    cornerTapCount += 1
                                }
                                lastCornerTapMs = now
                                if (cornerTapCount >= 3) {
                                    cornerTapCount = 0
                                    onToggleDebugInspector()
                                }
                            }
                            .testTag("single_screen_debug_corner_trigger")
                    )
                }
            }
        }
    }
}
