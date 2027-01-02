package com.kvn92.arcds.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.data.model.ArtworkDecodeOffender
import com.kvn92.arcds.data.model.CpuThreadUsage
import com.kvn92.arcds.data.model.FullAppStressReport
import com.kvn92.arcds.data.model.FullAppStressScoring
import com.kvn92.arcds.data.model.FullAppStressUiState
import com.kvn92.arcds.data.model.NativeRamBreakdown
import com.kvn92.arcds.data.model.PhaseRunDiff
import com.kvn92.arcds.data.model.PinpointCulprit
import com.kvn92.arcds.data.model.RecompositionHotspot
import com.kvn92.arcds.data.model.ResourceStatusRating
import com.kvn92.arcds.data.model.StressPhaseGrade
import com.kvn92.arcds.data.model.StressPhaseId
import com.kvn92.arcds.data.model.StressPhaseResult
import com.kvn92.arcds.data.model.StressResourceAudit
import com.kvn92.arcds.data.model.StressRunDelta
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import java.util.Locale
import kotlin.math.roundToInt

private val StressHudSurface = Color(0xEC060A12)
private val StressModalSurface = Color(0xF5070B14)
private val StressCardSurface = Color(0xB80E1524)
private val StressScrim = Color(0xC6020408)
private val StressHudShape = RoundedCornerShape(14.dp)
private val StressModalShape = RoundedCornerShape(18.dp)
private val StressHoldBadgeShape = RoundedCornerShape(10.dp)
private val StressMetricChipShape = RoundedCornerShape(6.dp)

@Composable
fun FullAppStressTestOverlays(
    state: FullAppStressUiState,
    scorecardScrollEvents: SharedFlow<Int>,
    onDismissScorecard: () -> Unit,
    onExportBundleClick: () -> Unit,
    onOpenDiagnosticsClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeScorecardTab: Int = 0,
    onSelectScorecardTab: (Int) -> Unit = {},
    onRetestWorstPhaseClick: () -> Unit = {}
) {
    Box(modifier = modifier.fillMaxSize()) {
        // 1. Compact Floating Live HUD while running (strictly non-interactive; Hold B 1.5s only)
        AnimatedVisibility(
            visible = state.isRunning,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it / 2 },
            exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            FullAppStressFloatingHud(state = state)
        }

        // 2. Sculpted OLED Scorecard Modal on completion or abort
        AnimatedVisibility(
            visible = state.showScorecardModal && state.latestReport != null,
            enter = fadeIn(tween(200)) + scaleIn(tween(220), initialScale = 0.96f),
            exit = fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.97f),
            modifier = Modifier.fillMaxSize()
        ) {
            val report = state.latestReport
            if (report != null) {
                FullAppStressScorecardModal(
                    report = report,
                    delta = state.previousRunDelta,
                    exportStatusMessage = state.exportStatusMessage,
                    scrollEvents = scorecardScrollEvents,
                    activeTabIndex = activeScorecardTab,
                    onSelectTab = onSelectScorecardTab,
                    onDismiss = onDismissScorecard,
                    onExportBundle = onExportBundleClick,
                    onOpenDiagnostics = onOpenDiagnosticsClick,
                    onRetestWorstPhase = onRetestWorstPhaseClick
                )
            }
        }
    }
}

@Composable
private fun StressLivePulseDot(color: Color) {
    var bright by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(650L)
            bright = !bright
        }
    }
    Box(
        modifier = Modifier
            .size(8.dp)
            .graphicsLayer { alpha = if (bright) 1f else 0.35f }
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun FullAppStressFloatingHud(
    state: FullAppStressUiState
) {
    val accentBorder = if (state.holdAbortProgress > 0.02f) {
        LauncherColors.StatusRed
    } else if (state.recordedIssueCount > 0) {
        LauncherColors.AccentAmber
    } else {
        LauncherColors.FocusCyan
    }

    Column(
        modifier = Modifier
            .widthIn(max = 800.dp)
            .clip(StressHudShape)
            .background(StressHudSurface)
            .border(1.dp, accentBorder.copy(alpha = 0.72f), StressHudShape)
            .testTag("stress_test_floating_hud")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Isolated pulsing live dot so 60 FPS alpha never recomposes the HUD or runs String.format
            StressLivePulseDot(color = accentBorder)

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val phaseTag = if (state.selectedTarget.isFullSuite()) {
                        "STRESS ${state.currentPhase.stepNumber}/${StressPhaseId.entries.size}"
                    } else {
                        "PROBE • ${state.selectedTarget.badgeLabel.uppercase(Locale.US)}"
                    }
                    Text(
                        text = phaseTag,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.6.sp
                        ),
                        color = LauncherColors.FocusCyan,
                        maxLines = 1
                    )
                    Text(
                        text = "• ${state.currentPhase.title}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (state.holdAbortProgress > 0.02f) {
                        "Holding B to abort (${(state.holdAbortProgress * 100).toInt()}%)..."
                    } else {
                        state.currentActionLabel.ifBlank { "Running surgical pinpoint profiler..." }
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (state.holdAbortProgress > 0.02f) {
                        LauncherColors.StatusRed
                    } else {
                        Color(0xFFB7C4D8)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Monospace telemetry pills
            HudMetricChip(
                label = FullAppStressScoring.formatCountdown(state.remainingMs),
                tint = Color.White
            )
            HudMetricChip(
                label = if (state.liveFps > 0f) "${state.liveFps.toInt()} FPS" else "-- FPS",
                tint = when {
                    state.liveFps <= 0f -> Color(0xFF94A3B8)
                    state.liveFps < FullAppStressScoring.FPS_FAIL_THRESHOLD -> LauncherColors.StatusRed
                    state.liveFps < FullAppStressScoring.FPS_WARN_THRESHOLD -> LauncherColors.AccentAmber
                    else -> LauncherColors.StatusGreen
                }
            )
            HudMetricChip(
                label = if (state.liveCpuPercent > 0f) "CPU ${state.liveCpuPercent.toInt()}%" else "CPU --",
                tint = when {
                    state.liveCpuPercent <= 0f -> Color(0xFF94A3B8)
                    state.liveCpuPercent >= FullAppStressScoring.CPU_CORE_FAIL_PCT -> LauncherColors.StatusRed
                    state.liveCpuPercent >= FullAppStressScoring.CPU_CORE_WARN_PCT -> LauncherColors.AccentAmber
                    else -> LauncherColors.StatusGreen
                }
            )
            HudMetricChip(
                label = if (state.liveGpuMs > 0f) {
                    val tenths = (state.liveGpuMs * 10f).roundToInt()
                    "GPU ${tenths / 10}.${tenths % 10}ms"
                } else {
                    "GPU --"
                },
                tint = when {
                    state.liveGpuMs <= 0f -> Color(0xFF94A3B8)
                    state.liveGpuMs >= FullAppStressScoring.GPU_FRAME_FAIL_MS -> LauncherColors.StatusRed
                    state.liveGpuMs >= FullAppStressScoring.GPU_FRAME_WARN_MS -> LauncherColors.AccentAmber
                    else -> LauncherColors.StatusGreen
                }
            )
            HudMetricChip(
                label = if (state.liveRamMb > 0f) "${state.liveRamMb.toInt()} MB" else "-- MB",
                tint = Color(0xFF93C5FD)
            )
            if (state.recordedIssueCount > 0) {
                HudMetricChip(
                    label = "${state.recordedIssueCount}!",
                    tint = LauncherColors.AccentAmber
                )
            }

            // Non-interactive LOCKED • Hold B (1.5s) badge with 360° crimson circular ring fill
            val holdProgress = state.holdAbortProgress.coerceIn(0f, 1f)
            val isHoldingAbort = holdProgress > 0.01f
            val badgeBorderColor = if (isHoldingAbort) {
                LauncherColors.StatusRed
            } else {
                LauncherColors.StatusRed.copy(alpha = 0.55f)
            }
            Row(
                modifier = Modifier
                    .clip(StressHoldBadgeShape)
                    .background(
                        if (isHoldingAbort) {
                            LauncherColors.StatusRed.copy(alpha = 0.24f)
                        } else {
                            LauncherColors.StatusRed.copy(alpha = 0.14f)
                        }
                    )
                    .border(1.dp, badgeBorderColor, StressHoldBadgeShape)
                    .padding(horizontal = 9.dp, vertical = 5.dp)
                    .testTag("stress_test_hold_b_badge"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                // Circular B cap surrounded by 360° crimson hold ring
                Box(
                    modifier = Modifier.size(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 2.8.dp.toPx()
                        val inset = strokePx / 2f
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        val topLeft = Offset(inset, inset)
                        // Subtle recessed track ring
                        drawArc(
                            color = Color(0x40FFFFFF),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        // 360° crimson ring fill while holding B
                        if (holdProgress > 0.005f) {
                            drawArc(
                                color = LauncherColors.StatusRed,
                                startAngle = -90f,
                                sweepAngle = 360f * holdProgress,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(19.dp)
                            .clip(CircleShape)
                            .background(
                                if (isHoldingAbort) LauncherColors.StatusRed else Color(0xFF1A2234)
                            )
                            .border(
                                width = 0.75.dp,
                                color = if (isHoldingAbort) Color.White.copy(alpha = 0.85f) else LauncherColors.StatusRed.copy(alpha = 0.75f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "B",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.Start) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Input locked during stress test",
                            tint = LauncherColors.StatusRed,
                            modifier = Modifier.size(10.dp)
                        )
                        Text(
                            text = if (isHoldingAbort) "ABORTING" else "LOCKED",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                letterSpacing = 0.4.sp
                            ),
                            color = LauncherColors.StatusRed,
                            maxLines = 1
                        )
                    }
                    val remainingHoldSec = ((1f - holdProgress) * (FullAppStressScoring.HOLD_ABORT_DURATION_MS / 1000f))
                        .coerceAtLeast(0f)
                    Text(
                        text = if (isHoldingAbort) {
                            val tenths = (remainingHoldSec * 10f).roundToInt()
                            "Hold ${tenths / 10}.${tenths % 10}s"
                        } else {
                            "Hold B (1.5s)"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 8.5.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = Color(0xFFE2E8F0),
                        maxLines = 1
                    )
                }
            }
        }

        // Bottom overall progress or Hold-B abort fill bar
        val displayProgress = if (state.holdAbortProgress > 0.02f) {
            state.holdAbortProgress
        } else {
            state.overallProgressFraction
        }
        LinearProgressIndicator(
            progress = { displayProgress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp),
            color = if (state.holdAbortProgress > 0.02f) LauncherColors.StatusRed else LauncherColors.FocusCyan,
            trackColor = Color(0x33FFFFFF)
        )
    }
}

@Composable
private fun HudMetricChip(
    label: String,
    tint: Color
) {
    Box(
        modifier = Modifier
            .clip(StressMetricChipShape)
            .background(Color(0x55111827))
            .border(0.75.dp, tint.copy(alpha = 0.35f), StressMetricChipShape)
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                fontFeatureSettings = "tnum"
            ),
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
fun FullAppStressScorecardModal(
    report: FullAppStressReport,
    delta: StressRunDelta?,
    exportStatusMessage: String?,
    scrollEvents: SharedFlow<Int> = remember { MutableSharedFlow() },
    activeTabIndex: Int = 0,
    onSelectTab: (Int) -> Unit = {},
    onDismiss: () -> Unit = {},
    onExportBundle: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {},
    onRetestWorstPhase: () -> Unit = {}
) {
    val overviewListState = rememberLazyListState()
    val pinpointListState = rememberLazyListState()
    val currentListState = if (activeTabIndex == 0) overviewListState else pinpointListState

    LaunchedEffect(scrollEvents, activeTabIndex) {
        scrollEvents.collect { step ->
            val maxIdx = (currentListState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
            val current = currentListState.firstVisibleItemIndex
            val target = (current + step).coerceIn(0, maxIdx)
            currentListState.animateScrollToItem(target)
        }
    }

    val gradeTint = when {
        report.wasAborted -> LauncherColors.AccentAmber
        report.overallScore >= 90 -> LauncherColors.StatusGreen
        report.overallScore >= 74 -> LauncherColors.FocusCyan
        report.overallScore >= 55 -> LauncherColors.AccentAmber
        else -> LauncherColors.StatusRed
    }
    val worstPhase = remember(report.phases) { FullAppStressScoring.findWorstEvaluatedPhase(report.phases) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StressScrim)
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.94f)
                .clip(StressModalShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xF809101C),
                            StressModalSurface
                        )
                    )
                )
                .border(1.dp, gradeTint.copy(alpha = 0.55f), StressModalShape)
                .padding(14.dp)
                .testTag("stress_test_scorecard_modal")
        ) {
            // Header with Letter Grade Medal & Overall Score
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(gradeTint.copy(alpha = 0.16f))
                        .border(2.dp, gradeTint, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = report.letterGrade,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 19.sp
                        ),
                        color = gradeTint
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Surgical Pinpoint Scorecard • ${report.target.badgeLabel}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        StatusPillBadge(
                            text = if (report.wasAborted) "STOPPED" else "COMPLETE",
                            tint = if (report.wasAborted) LauncherColors.AccentAmber else LauncherColors.StatusGreen
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Safety guard verified",
                            tint = LauncherColors.FocusCyan,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = buildString {
                                append(report.formattedTimestamp)
                                append(" • ")
                                append(FullAppStressScoring.formatCountdown(report.totalDurationMs))
                                append(" • Zero-I/O Profiler")
                                if (report.runFolderPath.isNotBlank()) {
                                    append(" • ")
                                    append(report.runFolderPath.substringAfterLast('/'))
                                }
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = Color(0xFFB7C4D8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${report.overallScore}/100",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 19.sp
                        ),
                        color = Color.White
                    )
                    Text(
                        text = if (report.issues.isEmpty()) "0 Issues" else "${report.issues.size} Issues",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 10.5.sp
                        ),
                        color = if (report.issues.isEmpty()) LauncherColors.StatusGreen else LauncherColors.AccentAmber
                    )
                }
            }

            if (report.wasAborted && !report.abortReason.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Stopped early: ${report.abortReason} — all Developer Mode toggles were restored.",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                    color = LauncherColors.AccentAmber
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Top KPI Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                ScorecardKpiTile(
                    title = "AVG FPS",
                    value = if (report.avgFps > 0f) String.format(Locale.US, "%.1f", report.avgFps) else "--",
                    tint = LauncherColors.FocusCyan,
                    modifier = Modifier.weight(1f)
                )
                ScorecardKpiTile(
                    title = "AVG JANK",
                    value = String.format(Locale.US, "%.1f%%", report.avgJankPercent),
                    tint = if (report.avgJankPercent >= FullAppStressScoring.JANK_WARN_PERCENT) {
                        LauncherColors.AccentAmber
                    } else {
                        LauncherColors.StatusGreen
                    },
                    modifier = Modifier.weight(1f)
                )
                ScorecardKpiTile(
                    title = "WORST HITCH",
                    value = "${report.worstFrameMs.toInt()} ms",
                    tint = if (report.worstFrameMs >= FullAppStressScoring.WORST_FRAME_WARN_MS) {
                        LauncherColors.AccentAmber
                    } else {
                        Color.White
                    },
                    modifier = Modifier.weight(1f)
                )
                ScorecardKpiTile(
                    title = "PEAK RAM",
                    value = "${report.peakRamMb.toInt()} MB",
                    tint = Color(0xFF93C5FD),
                    modifier = Modifier.weight(1f)
                )
                ScorecardKpiTile(
                    title = "LEAK AUDIT",
                    value = if (report.leakSuspected) "FLAGGED" else "CLEAN",
                    tint = if (report.leakSuspected) LauncherColors.StatusRed else LauncherColors.StatusGreen,
                    modifier = Modifier.weight(1f)
                )
            }

            // Run-to-Run Comparison Strip (when a previous run exists)
            if (delta != null) {
                Spacer(modifier = Modifier.height(6.dp))
                RunDeltaComparisonStrip(delta = delta)
            }

            // 2-Tab Switcher: Overview & Phases (LB) | Pinpoint Culprits (RB)
            Spacer(modifier = Modifier.height(8.dp))
            ScorecardTabSwitcher(
                activeTabIndex = activeTabIndex,
                culpritCount = report.culprits.count { it.severity != "INFO" },
                onSelectTab = onSelectTab
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (activeTabIndex == 0) {
                // Tab 0: Overview & Per-Phase Results
                LazyColumn(
                    state = overviewListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("stress_scorecard_phase_list"),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 6.dp)
                ) {
                    if (report.baselineContaminated) {
                        item(key = "baseline_contamination_banner") {
                            BaselineContaminationBanner(
                                note = report.baselineContaminationNote
                                    ?: "Pre-run RAM already exceeded device PSS threshold — phases graded by delta."
                            )
                        }
                    }
                    item(key = "resource_profile_row") {
                        ResourceProfileRow(audit = report.resourceAudit)
                    }
                    item(key = "pipeline_offload_card") {
                        PipelineOffloadCard(audit = report.resourceAudit)
                    }
                    if (report.resourceAudit.optimizationHints.isNotEmpty()) {
                        item(key = "optimization_hints_card") {
                            OptimizationHintsCard(
                                hints = report.resourceAudit.optimizationHints,
                                hasWarning = report.resourceAudit.cpuStatus != ResourceStatusRating.OPTIMAL ||
                                    report.resourceAudit.gpuStatus != ResourceStatusRating.OPTIMAL ||
                                    report.resourceAudit.ramStatus != ResourceStatusRating.OPTIMAL
                            )
                        }
                    }
                    items(report.phases, key = { it.phase.name }) { phaseResult ->
                        PhaseResultRow(result = phaseResult)
                    }
                }
            } else {
                // Tab 1: 5-Layer Pinpoint Culprits, Native RAM Map, Top CPU Threads, Artwork & Recompositions
                LazyColumn(
                    state = pinpointListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("stress_scorecard_pinpoint_list"),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 6.dp)
                ) {
                    if (report.baselineContaminated) {
                        item(key = "pinpoint_baseline_banner") {
                            BaselineContaminationBanner(
                                note = report.baselineContaminationNote
                                    ?: "Pre-run RAM already exceeded device PSS threshold — phases graded by delta."
                            )
                        }
                    }
                    if (report.qualityInvariants.isNotEmpty()) {
                        item(key = "quality_invariants_strip") {
                            QualityInvariantsCard(invariants = report.qualityInvariants)
                        }
                    }
                    item(key = "ranked_culprits_card") {
                        PinpointCulpritsCard(culprits = report.culprits)
                    }
                    val ramSnaps = listOfNotNull(report.nativeRamPreflight, report.nativeRamPeak, report.nativeRamPostGc)
                    if (ramSnaps.isNotEmpty()) {
                        item(key = "native_ram_map_card") {
                            NativeRamSubsystemCard(snapshots = ramSnaps)
                        }
                    }
                    if (report.sessionTopCpuThreads.isNotEmpty()) {
                        item(key = "top_cpu_threads_card") {
                            TopCpuThreadsCard(threads = report.sessionTopCpuThreads)
                        }
                    }
                    item(key = "artwork_audit_card") {
                        ArtworkAuditCard(
                            totalDecodes = report.totalArtworkDecodes,
                            memoryHits = report.artworkMemoryHits,
                            diskDecodes = report.artworkDiskDecodes,
                            offenders = report.artworkOffenders
                        )
                    }
                    if (report.recompositionHotspots.isNotEmpty()) {
                        item(key = "recomposition_hotspots_card") {
                            RecompositionHotspotsCard(hotspots = report.recompositionHotspots)
                        }
                    }
                    if (delta != null && delta.phaseDiffs.isNotEmpty()) {
                        item(key = "phase_diffs_card") {
                            PerPhaseDiffCard(
                                previousTimestamp = delta.previousTimestamp,
                                diffs = delta.phaseDiffs
                            )
                        }
                    }
                }
            }

            if (!exportStatusMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = exportStatusMessage,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 10.5.sp
                    ),
                    color = LauncherColors.FocusCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = Color(0x22FFFFFF))
            Spacer(modifier = Modifier.height(8.dp))

            // Bottom Action Bar (all buttons >= 48dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ScorecardActionButton(
                    glyph = "START",
                    label = if (worstPhase != null) "Re-Test ${worstPhase.shortLabel}" else "Re-Test",
                    icon = Icons.Rounded.Replay,
                    tint = LauncherColors.AccentAmber,
                    onClick = onRetestWorstPhase,
                    modifier = Modifier
                        .weight(1.1f)
                        .testTag("stress_scorecard_retest_button")
                )
                ScorecardActionButton(
                    glyph = "X",
                    label = "Export",
                    icon = Icons.Rounded.IosShare,
                    tint = LauncherColors.FocusCyan,
                    onClick = onExportBundle,
                    modifier = Modifier
                        .weight(0.95f)
                        .testTag("stress_scorecard_export_button")
                )
                ScorecardActionButton(
                    glyph = "Y",
                    label = "Diagnostics",
                    icon = Icons.Rounded.BugReport,
                    tint = Color(0xFFA78BFA),
                    onClick = onOpenDiagnostics,
                    modifier = Modifier
                        .weight(1.05f)
                        .testTag("stress_scorecard_diagnostics_button")
                )
                ScorecardActionButton(
                    glyph = "A / B",
                    label = "Close",
                    icon = Icons.Rounded.Close,
                    tint = LauncherColors.StatusGreen,
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("stress_scorecard_close_button")
                )
            }
        }
    }
}

@Composable
private fun ScorecardKpiTile(
    title: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(StressCardSurface)
            .border(0.75.dp, Color(0x24FFFFFF), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 9.sp,
                letterSpacing = 0.5.sp
            ),
            color = Color(0xFF94A3B8),
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                fontFeatureSettings = "tnum"
            ),
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
private fun RunDeltaComparisonStrip(delta: StressRunDelta) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x660B172A))
            .border(0.75.dp, LauncherColors.FocusCyan.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text(
            text = "VS PREV (${delta.previousTimestamp.takeLast(8)})",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp
            ),
            color = LauncherColors.FocusCyan,
            maxLines = 1
        )
        DeltaChip(
            label = "Score ${if (delta.scoreDelta >= 0) "+" else ""}${delta.scoreDelta}",
            improved = delta.scoreDelta >= 0
        )
        DeltaChip(
            label = "FPS ${FullAppStressScoring.formatSignedDelta(delta.avgFpsDelta, "")}",
            improved = delta.avgFpsDelta >= 0f
        )
        if (kotlin.math.abs(delta.peakCpuPercentDelta) >= 0.5f) {
            DeltaChip(
                label = "CPU ${FullAppStressScoring.formatSignedDelta(delta.peakCpuPercentDelta, "%", 0)}",
                improved = delta.peakCpuPercentDelta <= 0f
            )
        }
        if (kotlin.math.abs(delta.avgGpuMsDelta) >= 0.1f) {
            DeltaChip(
                label = "GPU ${FullAppStressScoring.formatSignedDelta(delta.avgGpuMsDelta, "ms")}",
                improved = delta.avgGpuMsDelta <= 0f
            )
        }
        DeltaChip(
            label = "Jank ${FullAppStressScoring.formatSignedDelta(delta.jankPercentDelta, "%")}",
            improved = delta.jankPercentDelta <= 0f
        )
        DeltaChip(
            label = "RAM ${FullAppStressScoring.formatSignedDelta(delta.peakRamMbDelta, "MB", 0)}",
            improved = delta.peakRamMbDelta <= 0f
        )
    }
}

@Composable
private fun ResourceProfileRow(audit: StressResourceAudit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stress_resource_profile_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ResourceProfileCard(
            title = "CPU",
            status = audit.cpuStatus,
            primaryMetric = String.format(Locale.US, "Avg %.0f%% • Pk %.0f%%", audit.avgCpuCorePercent, audit.peakCpuCorePercent),
            detailLine = String.format(Locale.US, "Total %.0f%% (%dc) • %d thr", audit.avgCpuTotalCapacityPercent, audit.cpuCores, audit.peakThreadCount),
            hotspotLabel = "Hotspot: ${audit.heaviestCpuPhase?.shortLabel ?: "N/A"}",
            modifier = Modifier.weight(1f)
        )
        ResourceProfileCard(
            title = "GPU",
            status = audit.gpuStatus,
            primaryMetric = if (audit.avgGpuMs > 0f || audit.peakGpuMs > 0f) {
                String.format(Locale.US, "%.1fms • Pk %.1fms", audit.avgGpuMs, audit.peakGpuMs)
            } else {
                String.format(Locale.US, "VRAM %.0f MB", audit.peakGraphicsMb)
            },
            detailLine = if (audit.avgSyncUploadMs > 0f) {
                String.format(
                    Locale.US,
                    "%.0f%%@%.0fHz • Sync %.1fms • %.0fMB",
                    audit.avgGpuBudgetPercent,
                    audit.displayRefreshHz,
                    audit.avgSyncUploadMs,
                    audit.peakGraphicsMb
                )
            } else {
                String.format(
                    Locale.US,
                    "%.0f%%@%.0fHz • VRAM %.0f MB",
                    audit.avgGpuBudgetPercent,
                    audit.displayRefreshHz,
                    audit.peakGraphicsMb
                )
            },
            hotspotLabel = "Hotspot: ${audit.heaviestGpuPhase?.shortLabel ?: "N/A"}",
            modifier = Modifier.weight(1f)
        )
        ResourceProfileCard(
            title = "RAM",
            status = audit.ramStatus,
            primaryMetric = String.format(Locale.US, "Pk %.0f MB • End %.0f", audit.peakRamMb, audit.finalRamMb),
            detailLine = String.format(
                Locale.US,
                "Java %.0f%% • Nat %.0f • Coil %.0f",
                audit.peakJavaHeapPercent,
                audit.peakNativeHeapMb,
                audit.peakCoilCacheMb
            ),
            hotspotLabel = "Hotspot: ${audit.heaviestRamPhase?.shortLabel ?: "N/A"}",
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun PipelineOffloadCard(audit: StressResourceAudit) {
    val totalMs = (audit.avgUiDrawMs + audit.avgSyncUploadMs + audit.avgGpuMs).coerceAtLeast(0f)
    val uiWeight = if (totalMs > 0.01f) (audit.avgUiDrawMs / totalMs).coerceIn(0f, 1f) else 0.34f
    val syncWeight = if (totalMs > 0.01f) (audit.avgSyncUploadMs / totalMs).coerceIn(0f, 1f) else 0.16f
    val gpuWeight = if (totalMs > 0.01f) (audit.avgGpuMs / totalMs).coerceIn(0f, 1f) else 0.50f
    val badgeTint = if (audit.bottleneckClassification == "Balanced") {
        LauncherColors.StatusGreen
    } else {
        LauncherColors.AccentAmber
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StressCardSurface)
            .border(0.85.dp, badgeTint.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("stress_pipeline_offload_card"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CPU vs. GPU PIPELINE BALANCE",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.6.sp
                ),
                color = Color(0xFFCBD5E1),
                maxLines = 1
            )
            StatusPillBadge(text = audit.bottleneckClassification, tint = badgeTint)
        }

        // Horizontal ratio bar: CPU UI (cyan) / Sync-Upload (amber) / GPU Render (green)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0x331E293B))
        ) {
            if (uiWeight > 0.005f) {
                Box(
                    modifier = Modifier
                        .weight(uiWeight)
                        .fillMaxHeight()
                        .background(LauncherColors.FocusCyan)
                )
            }
            if (syncWeight > 0.005f) {
                Box(
                    modifier = Modifier
                        .weight(syncWeight)
                        .fillMaxHeight()
                        .background(LauncherColors.AccentAmber)
                )
            }
            if (gpuWeight > 0.005f) {
                Box(
                    modifier = Modifier
                        .weight(gpuWeight)
                        .fillMaxHeight()
                        .background(LauncherColors.StatusGreen)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = String.format(Locale.US, "UI %.1fms", audit.avgUiDrawMs),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 9.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = LauncherColors.FocusCyan
            )
            Text(
                text = String.format(Locale.US, "Sync %.1fms", audit.avgSyncUploadMs),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 9.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = LauncherColors.AccentAmber
            )
            Text(
                text = String.format(
                    Locale.US,
                    "GPU %.1fms (%.0f%%)",
                    audit.avgGpuMs,
                    audit.gpuOffloadSharePercent
                ),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 9.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = LauncherColors.StatusGreen
            )
        }

        if (audit.activeGpuOffloadFeatures.isNotEmpty()) {
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                audit.activeGpuOffloadFeatures.forEach { feature ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(LauncherColors.FocusCyan.copy(alpha = 0.12f))
                            .border(0.65.dp, LauncherColors.FocusCyan.copy(alpha = 0.38f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = feature,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = LauncherColors.FocusCyan,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResourceProfileCard(
    title: String,
    status: ResourceStatusRating,
    primaryMetric: String,
    detailLine: String,
    hotspotLabel: String,
    modifier: Modifier = Modifier
) {
    val tint = when (status) {
        ResourceStatusRating.OPTIMAL -> LauncherColors.StatusGreen
        ResourceStatusRating.ELEVATED -> LauncherColors.AccentAmber
        ResourceStatusRating.CRITICAL -> LauncherColors.StatusRed
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(StressCardSurface)
            .border(0.85.dp, tint.copy(alpha = 0.40f), RoundedCornerShape(10.dp))
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.6.sp
                ),
                color = Color(0xFFCBD5E1),
                maxLines = 1
            )
            StatusPillBadge(text = status.label, tint = tint)
        }
        Text(
            text = primaryMetric,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                fontFeatureSettings = "tnum"
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = detailLine,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 9.2.sp,
                fontFeatureSettings = "tnum"
            ),
            color = Color(0xFF94A3B8),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = hotspotLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.2.sp,
                fontWeight = FontWeight.Medium
            ),
            color = tint.copy(alpha = 0.90f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OptimizationHintsCard(
    hints: List<String>,
    hasWarning: Boolean
) {
    val accent = if (hasWarning) LauncherColors.AccentAmber else LauncherColors.StatusGreen
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.08f))
            .border(0.75.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag("stress_optimization_hints_card"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = if (hasWarning) "OPTIMIZATION FINDINGS" else "RESOURCE HEALTH",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                letterSpacing = 0.6.sp
            ),
            color = accent,
            maxLines = 1
        )
        hints.forEach { hint ->
            Text(
                text = "• $hint",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = Color(0xFFE2E8F0)
            )
        }
    }
}

@Composable
private fun DeltaChip(label: String, improved: Boolean) {
    val tint = if (improved) LauncherColors.StatusGreen else LauncherColors.AccentAmber
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = CollectorHudMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp
        ),
        color = tint,
        maxLines = 1
    )
}

@Composable
private fun PhaseResultRow(result: StressPhaseResult) {
    val gradeTint = when (result.grade) {
        StressPhaseGrade.PASS -> LauncherColors.StatusGreen
        StressPhaseGrade.WARN -> LauncherColors.AccentAmber
        StressPhaseGrade.FAIL -> LauncherColors.StatusRed
        StressPhaseGrade.SKIPPED -> Color(0xFF94A3B8)
        StressPhaseGrade.ABORTED -> Color(0xFF64748B)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StressCardSurface)
            .border(0.75.dp, gradeTint.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatusPillBadge(text = result.grade.label, tint = gradeTint)

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${result.phase.stepNumber}. ${result.phase.title}",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (result.notes.isNotBlank()) {
                Text(
                    text = result.notes,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = Color(0xFFAAB8CC),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            val metricsLine = if (result.grade == StressPhaseGrade.SKIPPED || result.grade == StressPhaseGrade.ABORTED) {
                "--"
            } else {
                val fpsTxt = if (result.avgFps > 0f) String.format(Locale.US, "%.0f FPS", result.avgFps) else "-- FPS"
                val cpuTxt = if (result.avgCpuPercent > 0f) " • CPU ${result.avgCpuPercent.toInt()}%" else ""
                "$fpsTxt • ${result.worstFrameMs.toInt()}ms$cpuTxt"
            }
            Text(
                text = metricsLine,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.2.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = Color.White,
                maxLines = 1
            )
            if (result.grade != StressPhaseGrade.SKIPPED && result.grade != StressPhaseGrade.ABORTED) {
                val gpuPart = when {
                    result.avgGpuMs > 0f && result.peakGraphicsMb > 0f ->
                        String.format(Locale.US, "GPU %.1fms (%.0fMB) • ", result.avgGpuMs, result.peakGraphicsMb)
                    result.avgGpuMs > 0f ->
                        String.format(Locale.US, "GPU %.1fms • ", result.avgGpuMs)
                    result.peakGraphicsMb > 0f ->
                        String.format(Locale.US, "VRAM %.0fMB • ", result.peakGraphicsMb)
                    else -> ""
                }
                val s2Part = if (result.companionAvgFrameMs > 0f || result.companionJankPercent > 0f) {
                    String.format(Locale.US, " • S2 %.1fms/%.0f%%", result.companionAvgFrameMs, result.companionJankPercent)
                } else {
                    ""
                }
                Text(
                    text = "${gpuPart}${result.peakRamMb.toInt()} MB • ${String.format(Locale.US, "%.1f%%", result.jankPercent)} jank$s2Part",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 9.3.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color(0xFF94A3B8),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun StatusPillBadge(text: String, tint: Color) {
    Box(
        modifier = Modifier
            .widthIn(min = 48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(tint.copy(alpha = 0.16f))
            .border(0.75.dp, tint.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp
            ),
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
private fun ScorecardActionButton(
    glyph: String,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.14f),
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, tint.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(tint.copy(alpha = 0.25f))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = glyph,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp
                    ),
                    color = tint
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ScorecardTabSwitcher(
    activeTabIndex: Int,
    culpritCount: Int,
    onSelectTab: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x880B1220))
            .border(0.75.dp, Color(0x28FFFFFF), RoundedCornerShape(10.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ScorecardTabPill(
            glyph = "LB",
            label = "Overview & Phases",
            selected = activeTabIndex == 0,
            accent = LauncherColors.FocusCyan,
            onClick = { onSelectTab(0) },
            modifier = Modifier
                .weight(1f)
                .testTag("stress_scorecard_tab_overview")
        )
        ScorecardTabPill(
            glyph = "RB",
            label = if (culpritCount > 0) "Pinpoint Culprits ($culpritCount)" else "Pinpoint Profiler (5 Layers)",
            selected = activeTabIndex == 1,
            accent = if (culpritCount > 0) LauncherColors.AccentAmber else LauncherColors.StatusGreen,
            onClick = { onSelectTab(1) },
            modifier = Modifier
                .weight(1f)
                .testTag("stress_scorecard_tab_pinpoint")
        )
    }
}

@Composable
private fun ScorecardTabPill(
    glyph: String,
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent.copy(alpha = 0.18f) else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) accent.copy(alpha = 0.65f) else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(if (selected) accent.copy(alpha = 0.28f) else Color(0x22FFFFFF))
                .padding(horizontal = 5.dp, vertical = 1.dp)
        ) {
            Text(
                text = glyph,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp
                ),
                color = if (selected) accent else Color(0xFF94A3B8)
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.5.sp
            ),
            color = if (selected) Color.White else Color(0xFF94A3B8),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BaselineContaminationBanner(note: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(LauncherColors.AccentAmber.copy(alpha = 0.12f))
            .border(0.85.dp, LauncherColors.AccentAmber.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatusPillBadge(text = "PRE-RUN RAM", tint = LauncherColors.AccentAmber)
        Text(
            text = note,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = Color(0xFFFDE68A),
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun QualityInvariantsCard(invariants: List<String>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StressCardSurface)
            .border(0.75.dp, LauncherColors.StatusGreen.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = "ACTIVE VISUAL QUALITY INVARIANTS (ZERO REGRESSION)",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.2.sp,
                letterSpacing = 0.5.sp
            ),
            color = LauncherColors.StatusGreen
        )
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            invariants.forEach { badge ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(LauncherColors.StatusGreen.copy(alpha = 0.12f))
                        .border(0.65.dp, LauncherColors.StatusGreen.copy(alpha = 0.42f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 8.8.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color(0xFFD1FAE5),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun PinpointCulpritsCard(culprits: List<PinpointCulprit>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StressCardSurface)
            .border(0.85.dp, LauncherColors.AccentAmber.copy(alpha = 0.38f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "RANKED ROOT-CAUSE CULPRITS",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                letterSpacing = 0.6.sp
            ),
            color = Color(0xFFE2E8F0)
        )
        culprits.forEach { c ->
            val tint = when (c.severity) {
                "HIGH" -> LauncherColors.StatusRed
                "WARN" -> LauncherColors.AccentAmber
                else -> LauncherColors.StatusGreen
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(tint.copy(alpha = 0.08f))
                    .border(0.75.dp, tint.copy(alpha = 0.38f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPillBadge(text = "#${c.rank} ${c.category}", tint = tint)
                    Text(
                        text = c.title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = c.evidence,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.8.sp),
                    color = Color(0xFFCBD5E1)
                )
                Text(
                    text = "Fix: ${c.actionHint}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = LauncherColors.FocusCyan
                )
            }
        }
    }
}

@Composable
private fun NativeRamSubsystemCard(snapshots: List<NativeRamBreakdown>) {
    val peak = snapshots.maxByOrNull { it.totalPssMb } ?: snapshots.first()
    val total = peak.totalPssMb.coerceAtLeast(1f)
    val segments = listOf(
        Triple("WebView", peak.webViewChromiumMb, Color(0xFFEF4444)),
        Triple("GPU/Gralloc", peak.gpuGrallocKgslMb, Color(0xFFF59E0B)),
        Triple("Skia/Native", peak.skiaHwuiNativeHeapMb, Color(0xFF38BDF8)),
        Triple("Bitmaps", peak.bitmapsAshmemMb, Color(0xFFA78BFA)),
        Triple("ART/DEX", peak.artDexCodeMb, Color(0xFF34D399)),
        Triple("SQLite/Other", peak.sqliteRoomMb + peak.otherMb, Color(0xFF64748B))
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StressCardSurface)
            .border(0.75.dp, Color(0x3360A5FA), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "NATIVE RAM SUBSYSTEM MAP (/proc/self/smaps)",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.5.sp
                ),
                color = Color(0xFF93C5FD)
            )
            Text(
                text = "Peak ${peak.totalPssMb.roundToInt()} MB PSS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.8.sp
                ),
                color = Color.White
            )
        }
        // Stacked horizontal bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0x331E293B))
        ) {
            segments.forEach { (_, mb, color) ->
                val weight = (mb / total).coerceIn(0f, 1f)
                if (weight > 0.008f) {
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .fillMaxHeight()
                            .background(color)
                    )
                }
            }
        }
        // Legend row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            segments.forEach { (name, mb, color) ->
                Text(
                    text = "$name ${mb.roundToInt()}M",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 8.8.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = color,
                    maxLines = 1
                )
            }
        }
        // Preflight -> Peak -> Post-GC lines
        snapshots.forEach { snap ->
            Text(
                text = String.format(
                    Locale.US,
                    "%-9s: %4.0fMB  (WebView %.0f • GPU %.0f • Skia %.0f • Bmp %.0f • ART %.0f)",
                    snap.label.ifBlank { "Snap" },
                    snap.totalPssMb,
                    snap.webViewChromiumMb,
                    snap.gpuGrallocKgslMb,
                    snap.skiaHwuiNativeHeapMb,
                    snap.bitmapsAshmemMb,
                    snap.artDexCodeMb
                ),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 9.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = Color(0xFFCBD5E1),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TopCpuThreadsCard(threads: List<CpuThreadUsage>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StressCardSurface)
            .border(0.75.dp, Color(0x28FFFFFF), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = "TOP CPU THREADS (/proc/self/task)",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                letterSpacing = 0.5.sp
            ),
            color = LauncherColors.FocusCyan
        )
        threads.take(6).forEachIndexed { idx, t ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${idx + 1}. ${t.threadName} (tid ${t.tid})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 9.5.sp
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = String.format(Locale.US, "%.1f%% 1-core • %.0fms", t.cpuCorePercent, t.cpuTimeMs),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 9.2.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (t.cpuCorePercent >= 50f) LauncherColors.AccentAmber else LauncherColors.StatusGreen
                )
            }
        }
    }
}

@Composable
private fun ArtworkAuditCard(
    totalDecodes: Int,
    memoryHits: Int,
    diskDecodes: Int,
    offenders: List<ArtworkDecodeOffender>
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StressCardSurface)
            .border(0.75.dp, Color(0x28FFFFFF), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "ARTWORK DECODE AUDIT (COIL)",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.5.sp
                ),
                color = Color(0xFFC4B5FD)
            )
            Text(
                text = "Total $totalDecodes • Mem $memoryHits • Disk/Net $diskDecodes",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 9.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = Color(0xFF94A3B8)
            )
        }
        if (offenders.isEmpty()) {
            Text(
                text = "0 oversized, 0 duplicate-size, and 0 slow (>40ms) decodes recorded.",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = LauncherColors.StatusGreen
            )
        } else {
            offenders.take(6).forEach { o ->
                val tint = when (o.reason) {
                    "OVERSIZED" -> LauncherColors.StatusRed
                    "DUPLICATE" -> LauncherColors.AccentAmber
                    else -> LauncherColors.FocusCyan
                }
                Text(
                    text = "[${o.reason}] ${o.key} — ${o.detail}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 9.2.sp
                    ),
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RecompositionHotspotsCard(hotspots: List<RecompositionHotspot>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StressCardSurface)
            .border(0.75.dp, Color(0x28FFFFFF), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = "TOP COMPOSE RECOMPOSITIONS (R8-SAFE)",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                letterSpacing = 0.5.sp
            ),
            color = LauncherColors.FocusCyan
        )
        hotspots.take(6).forEach { h ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = h.componentName,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 9.5.sp
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${h.count}x",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (h.count >= 180L) LauncherColors.AccentAmber else LauncherColors.StatusGreen
                )
            }
        }
    }
}

@Composable
private fun PerPhaseDiffCard(
    previousTimestamp: String,
    diffs: List<PhaseRunDiff>
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StressCardSurface)
            .border(0.75.dp, LauncherColors.FocusCyan.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = "PER-PHASE BEFORE / AFTER DIFF (VS $previousTimestamp)",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.2.sp,
                letterSpacing = 0.5.sp
            ),
            color = LauncherColors.FocusCyan
        )
        diffs.forEach { d ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = d.phase.shortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.2.sp
                    ),
                    color = Color.White,
                    modifier = Modifier.width(86.dp),
                    maxLines = 1
                )
                DeltaChip("FPS ${FullAppStressScoring.formatSignedDelta(d.fpsDelta, "")}", d.fpsDelta >= 0f)
                DeltaChip("Jank ${FullAppStressScoring.formatSignedDelta(d.jankDelta, "%")}", d.jankDelta <= 0f)
                DeltaChip("GPU ${FullAppStressScoring.formatSignedDelta(d.gpuMsDelta, "ms")}", d.gpuMsDelta <= 0f)
                DeltaChip("RAM ${FullAppStressScoring.formatSignedDelta(d.ramDeltaMb, "M", 0)}", d.ramDeltaMb <= 0f)
            }
        }
    }
}

