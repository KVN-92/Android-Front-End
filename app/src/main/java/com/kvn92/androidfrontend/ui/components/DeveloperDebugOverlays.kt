package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.core.system.ArtworkDebugMeta
import com.kvn92.androidfrontend.core.system.DualScreenDebugState
import com.kvn92.androidfrontend.core.system.LiveInputDebugState
import com.kvn92.androidfrontend.data.model.PerformanceHealthStatus
import com.kvn92.androidfrontend.data.model.PerformanceTelemetrySnapshot
import com.kvn92.androidfrontend.data.model.SpikePulseBadge
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import kotlinx.coroutines.delay
import java.util.Locale

@Immutable
data class ArtworkDebugOverlayState(
    val enabled: Boolean = false,
    val metaByKey: Map<String, ArtworkDebugMeta> = emptyMap()
)

val LocalArtworkDebugState = compositionLocalOf { ArtworkDebugOverlayState() }

private val OverlayBg = Color(0xD9070A10)
private val OverlayPillShape = RoundedCornerShape(7.dp)
private val ArtworkTagShape = RoundedCornerShape(5.dp)

/**
 * Non-focusable, touch-passthrough corner badge showing Coil cache source (`MEM`/`DISK`/`NET`)
 * and decoded bitmap dimensions (`WxH`) on game artwork. Short-circuits with zero layout overhead
 * when the Developer Mode artwork overlay is disabled.
 */
@Composable
fun ArtworkDebugTagOverlay(
    imageKey: String?,
    modifier: Modifier = Modifier
) {
    val state = LocalArtworkDebugState.current
    if (!state.enabled || imageKey.isNullOrBlank()) return
    val meta = state.metaByKey[imageKey.trim()] ?: return
    val totalPixels = meta.widthPx.toLong() * meta.heightPx.toLong()
    val tint = when {
        totalPixels >= 2_000_000L -> LauncherColors.StatusRed
        meta.isOversized -> LauncherColors.AccentAmber
        meta.sourceTag == "NET" -> LauncherColors.FocusCyan
        meta.sourceTag == "DISK" -> Color(0xFF93C5FD)
        else -> LauncherColors.StatusGreen
    }
    Box(
        modifier = modifier
            .padding(4.dp)
            .clip(ArtworkTagShape)
            .background(OverlayBg)
            .border(0.75.dp, tint.copy(alpha = 0.85f), ArtworkTagShape)
            .padding(horizontal = 5.dp, vertical = 2.dp)
            .testTag("dev_overlay_artwork_tag")
    ) {
        Text(
            text = "${meta.sourceTag} ${meta.widthPx}x${meta.heightPx}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = tint,
            maxLines = 1
        )
    }
}

/**
 * Non-focusable, touch-passthrough Developer Mode overlay stack rendered on Screen 1
 * inside safe drawing insets so nothing clips under cutouts or interferes with controller focus.
 */
@Composable
fun DeveloperPrimaryScreenOverlays(
    showHud: Boolean,
    showInputFocus: Boolean,
    showDisplayFocus: Boolean,
    performanceSnapshot: PerformanceTelemetrySnapshot?,
    inputState: LiveInputDebugState?,
    dualScreenState: DualScreenDebugState?,
    modifier: Modifier = Modifier
) {
    if (!showHud && !showInputFocus && !showDisplayFocus) return

    Box(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        // Top-Start: Dual-Screen Display ID & Window Focus Indicator (Screen 1)
        if (showDisplayFocus && dualScreenState != null) {
            DisplayFocusDebugPill(
                displayLabel = "D${dualScreenState.primaryDisplayId} • TOP",
                hasFocus = dualScreenState.primaryHasFocus,
                modeName = dualScreenState.activeModeName,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .testTag("dev_overlay_primary_display_pill")
            )
        }

        // Top-End: Compact FPS, CPU, RAM & Power HUD Pill + 3-second Spike Pulse Badge
        if (showHud) {
            TelemetryHudAndSpikePulse(
                snapshot = performanceSnapshot,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }

        // Bottom-Start: Live Gamepad Key & Active Focus Badge (clear of floating prompts)
        if (showInputFocus && inputState != null) {
            LiveInputFocusDebugPill(
                inputState = inputState,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 36.dp)
                    .testTag("dev_overlay_input_focus_pill")
            )
        }
    }
}

/**
 * Non-focusable, touch-passthrough Dual-Screen Display ID & Window Focus overlay for Screen 2.
 */
@Composable
fun DeveloperCompanionDisplayOverlay(
    showDisplayFocus: Boolean,
    dualScreenState: DualScreenDebugState?,
    modifier: Modifier = Modifier
) {
    if (!showDisplayFocus || dualScreenState == null) return
    Box(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        val displayIdLabel = dualScreenState.companionDisplayId?.let { "D$it" } ?: "D?"
        DisplayFocusDebugPill(
            displayLabel = "$displayIdLabel • COMP",
            hasFocus = dualScreenState.companionHasFocus,
            modeName = dualScreenState.activeModeName,
            unfocusedLabel = "NON-FOCUS",
            modifier = Modifier
                .align(Alignment.TopStart)
                .testTag("dev_overlay_companion_display_pill")
        )
    }
}

@Composable
private fun TelemetryHudAndSpikePulse(
    snapshot: PerformanceTelemetrySnapshot?,
    modifier: Modifier = Modifier
) {
    val latest = snapshot?.latest
    val health = latest?.health ?: PerformanceHealthStatus.OPTIMAL
    val accent = when (health) {
        PerformanceHealthStatus.OPTIMAL -> LauncherColors.StatusGreen
        PerformanceHealthStatus.ELEVATED -> LauncherColors.AccentAmber
        PerformanceHealthStatus.HIGH -> LauncherColors.StatusRed
    }

    val spikeBadge: SpikePulseBadge? = snapshot?.lastSpikeBadge
    var visibleSpikeBadge by remember { mutableStateOf<SpikePulseBadge?>(null) }

    LaunchedEffect(spikeBadge?.timestampEpochMs) {
        if (spikeBadge == null) {
            visibleSpikeBadge = null
            return@LaunchedEffect
        }
        val ageMs = (System.currentTimeMillis() - spikeBadge.timestampEpochMs).coerceAtLeast(0L)
        val remainingMs = (3_000L - ageMs).coerceAtLeast(0L)
        if (remainingMs <= 0L) {
            visibleSpikeBadge = null
            return@LaunchedEffect
        }
        visibleSpikeBadge = spikeBadge
        delay(remainingMs)
        visibleSpikeBadge = null
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .clip(OverlayPillShape)
                .background(OverlayBg)
                .border(0.75.dp, accent.copy(alpha = 0.78f), OverlayPillShape)
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .testTag("dev_overlay_telemetry_hud_pill"),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            val hudText = if (latest == null) {
                "HUD sampling…"
            } else {
                val fpsPart = if (latest.measuredFrames > 0) {
                    "${fmt0(latest.estimatedFps)} FPS"
                } else {
                    "${fmt0(latest.displayRefreshHz)}Hz"
                }
                val cpuPart = "CPU ${fmt0(latest.cpuCoreUsagePercent)}%"
                val ramPart = "RAM ${fmt0(latest.totalPssMb)}M"
                val powerPart = when {
                    latest.powerDrawWatts > 0.05f && latest.batteryTempC > 0f ->
                        "${fmt1(latest.powerDrawWatts)}W ${fmt0(latest.batteryTempC)}°C"
                    latest.batteryTempC > 0f ->
                        "${fmt0(latest.batteryTempC)}°C"
                    else -> ""
                }
                val pausedPart = if (snapshot.profilerPausedForGameplay) "PAUSED" else ""
                listOf(fpsPart, cpuPart, ramPart, powerPart, pausedPart)
                    .filter { it.isNotEmpty() }
                    .joinToString(" · ")
            }
            Text(
                text = hudText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = LauncherColors.TextPrimary,
                maxLines = 1
            )
        }

        AnimatedVisibility(
            visible = visibleSpikeBadge != null,
            enter = fadeIn() + slideInVertically(initialOffsetY = { -it / 2 }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { -it / 2 })
        ) {
            val badge = visibleSpikeBadge ?: return@AnimatedVisibility
            val badgeColor = if (badge.isCritical) LauncherColors.StatusRed else LauncherColors.AccentAmber
            Row(
                modifier = Modifier
                    .clip(OverlayPillShape)
                    .background(badgeColor.copy(alpha = 0.24f))
                    .border(1.dp, badgeColor.copy(alpha = 0.92f), OverlayPillShape)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .testTag("dev_overlay_spike_pulse_pill"),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(badgeColor)
                )
                Text(
                    text = "SPIKE • ${badge.label}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = LauncherColors.TextPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun LiveInputFocusDebugPill(
    inputState: LiveInputDebugState,
    modifier: Modifier = Modifier
) {
    val latencyColor = when {
        inputState.dispatchLatencyMs >= 40f -> LauncherColors.StatusRed
        inputState.dispatchLatencyMs >= 16f -> LauncherColors.AccentAmber
        else -> LauncherColors.FocusCyan
    }
    Row(
        modifier = modifier
            .widthIn(max = 420.dp)
            .clip(OverlayPillShape)
            .background(OverlayBg)
            .border(0.75.dp, latencyColor.copy(alpha = 0.72f), OverlayPillShape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${inputState.lastKeyLabel} (${fmt1(inputState.dispatchLatencyMs)}ms)",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum"
            ),
            color = latencyColor,
            maxLines = 1
        )
        Text(
            text = "${inputState.activeHub} · ${inputState.focusedTargetLabel}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium
            ),
            color = LauncherColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DisplayFocusDebugPill(
    displayLabel: String,
    hasFocus: Boolean,
    modeName: String,
    modifier: Modifier = Modifier,
    unfocusedLabel: String = "UNFOCUSED"
) {
    val focusColor = if (hasFocus) LauncherColors.StatusGreen else LauncherColors.AccentAmber
    val shortMode = when (modeName) {
        "SINGLE_LANDSCAPE" -> "SINGLE"
        "DUAL_ACTIVITY" -> "DUAL_ACT"
        "DUAL_PRESENTATION" -> "DUAL_PRES"
        else -> modeName.take(10)
    }
    Row(
        modifier = modifier
            .clip(OverlayPillShape)
            .background(OverlayBg)
            .border(0.75.dp, focusColor.copy(alpha = 0.78f), OverlayPillShape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(focusColor)
        )
        Text(
            text = "$displayLabel • ${if (hasFocus) "FOCUSED" else unfocusedLabel} • $shortMode",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = LauncherColors.TextPrimary,
            maxLines = 1
        )
    }
}

private fun fmt0(v: Float): String = String.format(Locale.US, "%.0f", v)
private fun fmt1(v: Float): String = String.format(Locale.US, "%.1f", v)
