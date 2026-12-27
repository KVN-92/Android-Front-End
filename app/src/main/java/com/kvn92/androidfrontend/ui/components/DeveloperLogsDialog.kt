package com.kvn92.androidfrontend.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.DeveloperLogEntry
import com.kvn92.androidfrontend.data.model.DeveloperLogSeverity
import com.kvn92.androidfrontend.data.model.PerformanceHealthStatus
import com.kvn92.androidfrontend.data.model.PerformanceTelemetrySnapshot
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import kotlinx.coroutines.flow.SharedFlow
import java.util.Locale

private enum class DeveloperDiagnosticsTab(val label: String) {
    ISSUES("Issues & Crashes"),
    PERFORMANCE("Live Performance")
}

/**
 * Full-screen controller-friendly Developer Diagnostics viewer accessible from
 * Settings -> Developer. Includes two tabs:
 * - Issues & Crashes (master-detail viewer with one-press copy)
 * - Live Performance (RAM/PSS, Java/Native heap, GPU memory, CPU %, FrameMetrics GPU/jank)
 */
@Composable
fun DeveloperLogsDialog(
    entries: List<DeveloperLogEntry>,
    performanceSnapshot: PerformanceTelemetrySnapshot,
    logFolderDisplay: String,
    statusMessage: String,
    onCopyEntry: (DeveloperLogEntry) -> Unit,
    onCopyAll: () -> Unit,
    onCopyPerformanceReport: () -> Unit,
    onExportLogs: () -> Unit,
    onClearLogs: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subPageCommands: SharedFlow<ControllerCommand>? = null,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {},
    onHapticBoundary: () -> Unit = {}
) {
    BackHandler(onBack = onDismiss)

    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val pageBg = if (isOled) Color(0xFF000000) else theme.background.copy(alpha = 0.98f)
    val panelBg = if (isOled) Color(0xFF080A0F) else theme.backgroundElevated.copy(alpha = 0.88f)
    val listState = rememberLazyListState()
    val detailScrollState = rememberScrollState()
    val perfScrollState = rememberScrollState()
    var activeTabIndex by remember { mutableIntStateOf(0) }
    var focusedIndex by remember(entries.size) { mutableIntStateOf(0) }

    val activeTab = DeveloperDiagnosticsTab.entries.getOrElse(activeTabIndex) { DeveloperDiagnosticsTab.ISSUES }
    val safeIndex = if (entries.isNotEmpty()) focusedIndex.coerceIn(0, entries.lastIndex) else 0
    val selectedEntry = entries.getOrNull(safeIndex)

    KeepListItemVisible(state = listState, focusedIndex = safeIndex)

    LaunchedEffect(selectedEntry?.id) {
        detailScrollState.scrollTo(0)
    }

    LaunchedEffect(subPageCommands, entries, activeTab) {
        subPageCommands?.collect { cmd ->
            when (cmd) {
                ControllerCommand.PREV_HUB -> {
                    activeTabIndex = (activeTabIndex - 1 + DeveloperDiagnosticsTab.entries.size) % DeveloperDiagnosticsTab.entries.size
                    onHapticTick()
                }
                ControllerCommand.NEXT_HUB -> {
                    activeTabIndex = (activeTabIndex + 1) % DeveloperDiagnosticsTab.entries.size
                    onHapticTick()
                }
                ControllerCommand.MOVE_UP -> {
                    if (activeTab == DeveloperDiagnosticsTab.ISSUES) {
                        if (entries.isEmpty() || safeIndex <= 0) {
                            onHapticBoundary()
                        } else {
                            focusedIndex = safeIndex - 1
                            onHapticTick()
                        }
                    } else {
                        perfScrollState.scrollTo((perfScrollState.value - 180).coerceAtLeast(0))
                        onHapticTick()
                    }
                }
                ControllerCommand.MOVE_DOWN -> {
                    if (activeTab == DeveloperDiagnosticsTab.ISSUES) {
                        if (entries.isEmpty() || safeIndex >= entries.lastIndex) {
                            onHapticBoundary()
                        } else {
                            focusedIndex = safeIndex + 1
                            onHapticTick()
                        }
                    } else {
                        perfScrollState.scrollTo((perfScrollState.value + 180).coerceAtMost(perfScrollState.maxValue))
                        onHapticTick()
                    }
                }
                ControllerCommand.MOVE_LEFT -> {
                    if (activeTab == DeveloperDiagnosticsTab.ISSUES) {
                        detailScrollState.scrollTo((detailScrollState.value - 180).coerceAtLeast(0))
                        onHapticTick()
                    }
                }
                ControllerCommand.MOVE_RIGHT -> {
                    if (activeTab == DeveloperDiagnosticsTab.ISSUES) {
                        detailScrollState.scrollTo((detailScrollState.value + 180).coerceAtMost(detailScrollState.maxValue))
                        onHapticTick()
                    }
                }
                ControllerCommand.CONFIRM -> {
                    if (activeTab == DeveloperDiagnosticsTab.PERFORMANCE) {
                        onHapticConfirm()
                        onCopyPerformanceReport()
                    } else {
                        entries.getOrNull(safeIndex)?.let { entry ->
                            onHapticConfirm()
                            onCopyEntry(entry)
                        } ?: onHapticBoundary()
                    }
                }
                ControllerCommand.ACTION_Y -> {
                    onHapticConfirm()
                    if (activeTab == DeveloperDiagnosticsTab.PERFORMANCE) {
                        onCopyPerformanceReport()
                    } else {
                        onCopyAll()
                    }
                }
                ControllerCommand.ACTION_X -> {
                    onHapticConfirm()
                    onClearLogs()
                }
                ControllerCommand.BACK -> onDismiss()
                else -> Unit
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .testTag("developer_logs_dialog"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header + actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.BugReport,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "Developer Diagnostics",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = LauncherColors.TextPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = "${entries.size} issues • $logFolderDisplay",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 10.sp
                        ),
                        color = LauncherColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (activeTab == DeveloperDiagnosticsTab.PERFORMANCE) {
                    DevLogActionButton(
                        label = "Copy Perf",
                        buttonHint = "Y",
                        icon = Icons.Rounded.ContentCopy,
                        accent = accent,
                        enabled = true,
                        onClick = onCopyPerformanceReport
                    )
                } else {
                    DevLogActionButton(
                        label = "Copy All",
                        buttonHint = "Y",
                        icon = Icons.Rounded.ContentCopy,
                        accent = accent,
                        enabled = entries.isNotEmpty() || performanceSnapshot.latest != null,
                        onClick = onCopyAll
                    )
                }
                DevLogActionButton(
                    label = "Write File",
                    buttonHint = null,
                    icon = Icons.Rounded.SaveAlt,
                    accent = LauncherColors.FocusCyan,
                    enabled = true,
                    onClick = onExportLogs
                )
                DevLogActionButton(
                    label = "Clear",
                    buttonHint = "X",
                    icon = Icons.Rounded.DeleteSweep,
                    accent = LauncherColors.AccentAmber,
                    enabled = entries.isNotEmpty() || performanceSnapshot.history.isNotEmpty(),
                    onClick = onClearLogs
                )
                DevLogActionButton(
                    label = "Close",
                    buttonHint = "B",
                    icon = null,
                    accent = LauncherColors.TextSecondary,
                    enabled = true,
                    onClick = onDismiss
                )
            }
        }

        // Clean tab strip (zero pill boxes)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ControllerGlyph(button = "LB/RB")
            DeveloperDiagnosticsTab.entries.forEachIndexed { idx, tab ->
                val selected = idx == activeTabIndex
                val healthColor = performanceSnapshot.latest?.let { healthColor(it.health) } ?: LauncherColors.TextMuted
                val tabLabel = if (tab == DeveloperDiagnosticsTab.ISSUES) {
                    "${tab.label} (${entries.size})"
                } else {
                    val statusTag = performanceSnapshot.latest?.health?.label ?: "Sampling"
                    "${tab.label} • $statusTag"
                }
                Row(
                    modifier = Modifier
                        .clip(ConsolePlateShapes.Control)
                        .background(if (selected) accent.copy(alpha = 0.20f) else panelBg)
                        .border(
                            width = if (selected) 1.5.dp else 0.75.dp,
                            color = if (selected) accent else theme.glassBorder,
                            shape = ConsolePlateShapes.Control
                        )
                        .consoleClickable {
                            activeTabIndex = idx
                            onHapticTick()
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (tab == DeveloperDiagnosticsTab.ISSUES) Icons.Rounded.BugReport else Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = when {
                            selected -> accent
                            tab == DeveloperDiagnosticsTab.PERFORMANCE -> healthColor
                            else -> LauncherColors.TextSecondary
                        },
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = tabLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                        ),
                        color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.25f), Color.Transparent)
                    )
                )
        )

        if (statusMessage.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ConsolePlateShapes.Control)
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.55f), ConsolePlateShapes.Control)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (activeTab == DeveloperDiagnosticsTab.ISSUES) {
            IssuesLogTabContent(
                entries = entries,
                selectedEntry = selectedEntry,
                safeIndex = safeIndex,
                accent = accent,
                panelBg = panelBg,
                logFolderDisplay = logFolderDisplay,
                listState = listState,
                detailScrollState = detailScrollState,
                onSelectIndex = { idx ->
                    focusedIndex = idx
                    onHapticTick()
                },
                onCopyEntry = onCopyEntry,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        } else {
            PerformanceTelemetryTabContent(
                snapshot = performanceSnapshot,
                accent = accent,
                panelBg = panelBg,
                scrollState = perfScrollState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            ControllerLegendBar(
                items = if (activeTab == DeveloperDiagnosticsTab.PERFORMANCE) {
                    listOf(
                        "LB/RB" to "Tab",
                        "A" to "Copy Report",
                        "X" to "Clear",
                        "B" to "Close"
                    )
                } else {
                    listOf(
                        "LB/RB" to "Tab",
                        "A" to "Copy Issue",
                        "Y" to "Copy All",
                        "X" to "Clear",
                        "B" to "Close"
                    )
                }
            )
        }
    }
}

@Composable
private fun IssuesLogTabContent(
    entries: List<DeveloperLogEntry>,
    selectedEntry: DeveloperLogEntry?,
    safeIndex: Int,
    accent: Color,
    panelBg: Color,
    logFolderDisplay: String,
    listState: androidx.compose.foundation.lazy.LazyListState,
    detailScrollState: androidx.compose.foundation.ScrollState,
    onSelectIndex: (Int) -> Unit,
    onCopyEntry: (DeveloperLogEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    if (entries.isEmpty()) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(10.dp))
                .background(panelBg)
                .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "No crashes, errors, or resource warnings recorded",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = LauncherColors.TextPrimary
                )
                Text(
                    text = "Uncaught crashes, failed launches, RomM errors, and high RAM/CPU/GPU alerts appear here and save to $logFolderDisplay.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LauncherColors.TextSecondary
                )
            }
        }
        return
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(0.42f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .background(panelBg)
                .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp))
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(entries, key = { _, e -> e.id }) { idx, entry ->
                    val isFocused = idx == safeIndex
                    val sevColor = severityColor(entry.severity)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ConsolePlateShapes.Control)
                            .background(if (isFocused) accent.copy(alpha = 0.16f) else Color.Transparent)
                            .border(
                                width = if (isFocused) 1.5.dp else 0.75.dp,
                                color = if (isFocused) accent else theme.glassBorder.copy(alpha = 0.55f),
                                shape = ConsolePlateShapes.Control
                            )
                            .consoleClickable {
                                if (isFocused) onCopyEntry(entry) else onSelectIndex(idx)
                            }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(ConsolePlateShapes.Badge)
                                    .background(sevColor.copy(alpha = 0.18f))
                                    .border(0.75.dp, sevColor.copy(alpha = 0.72f), ConsolePlateShapes.Badge)
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = entry.severity.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = sevColor
                                )
                            }
                            Text(
                                text = entry.formattedTime,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 8.5.sp
                                ),
                                color = LauncherColors.TextMuted,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = entry.source,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = if (isFocused) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = entry.summary,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, lineHeight = 13.5.sp),
                            color = LauncherColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            ConsoleLazyColumnScrollbar(
                state = listState,
                accentColor = accent,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }

        selectedEntry?.let { entry ->
            val sevColor = severityColor(entry.severity)
            Column(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(panelBg)
                    .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "[${entry.severity.label}] ${entry.source}",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = sevColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${entry.formattedTime} • ${entry.appVersion} • ${entry.deviceInfo}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 9.sp
                            ),
                            color = LauncherColors.TextMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DevLogActionButton(
                        label = "Copy",
                        buttonHint = "A",
                        icon = Icons.Rounded.ContentCopy,
                        accent = accent,
                        enabled = true,
                        onClick = { onCopyEntry(entry) }
                    )
                }

                Text(
                    text = entry.summary,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = LauncherColors.TextPrimary
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.50f))
                        .border(0.75.dp, theme.glassBorder, RoundedCornerShape(6.dp))
                        .padding(8.dp)
                ) {
                    Text(
                        text = entry.details.ifBlank { "No stack trace or additional details captured." },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 14.sp
                        ),
                        color = LauncherColors.TextSecondary,
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(detailScrollState)
                    )
                }
            }
        }
    }
}

@Composable
private fun PerformanceTelemetryTabContent(
    snapshot: PerformanceTelemetrySnapshot,
    accent: Color,
    panelBg: Color,
    scrollState: androidx.compose.foundation.ScrollState,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val latest = snapshot.latest
    if (latest == null) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(10.dp))
                .background(panelBg)
                .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ConsolePulsingLoader(accentColor = accent, compact = false)
                Text(
                    text = "Collecting live RAM, CPU & GPU frame metrics...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LauncherColors.TextSecondary
                )
            }
        }
        return
    }

    val statusColor = healthColor(latest.health)
    Column(
        modifier = modifier
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Active warnings banner
        if (latest.activeWarnings.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ConsolePlateShapes.Control)
                    .background(statusColor.copy(alpha = 0.14f))
                    .border(1.dp, statusColor.copy(alpha = 0.65f), ConsolePlateShapes.Control)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "ACTIVE ALERTS (${latest.health.label})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = statusColor
                )
                latest.activeWarnings.forEach { warning ->
                    Text(
                        text = "• $warning",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = LauncherColors.TextPrimary
                    )
                }
            }
        }

        // 3 Resource cards side-by-side
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TelemetryCard(
                title = "MEMORY & RAM",
                icon = Icons.Rounded.Memory,
                accent = accent,
                panelBg = panelBg,
                progress = (latest.javaHeapPercent / 100f).coerceIn(0f, 1f),
                progressLabel = "Java Heap ${f0(latest.javaHeapPercent)}%",
                rows = listOf(
                    "Total PSS" to "${f1(latest.totalPssMb)} MB (pk ${f0(snapshot.peakTotalPssMb)})",
                    "Java Heap" to "${f1(latest.javaHeapUsedMb)} / ${f0(latest.javaHeapMaxMb)} MB",
                    "Native Heap" to "${f1(latest.nativeHeapMb)} MB",
                    "GPU Mem" to "${f1(latest.graphicsMemoryMb)} MB (pk ${f0(snapshot.peakGraphicsMemoryMb)})",
                    "Art Cache" to "${f1(latest.coilMemCacheMb)} / ${f0(latest.coilMemCacheMaxMb)} MB",
                    "System Free" to "${f0(latest.deviceAvailRamMb)} / ${f0(latest.deviceTotalRamMb)} MB"
                ),
                modifier = Modifier.weight(1f)
            )
            TelemetryCard(
                title = "CPU & THREADS",
                icon = Icons.Rounded.Speed,
                accent = if (latest.cpuCoreUsagePercent >= 85f) LauncherColors.AccentAmber else accent,
                panelBg = panelBg,
                progress = (latest.cpuTotalCapacityPercent / 100f).coerceIn(0f, 1f),
                progressLabel = "Total ${f0(latest.cpuTotalCapacityPercent)}% (${latest.cpuCores} cores)",
                rows = listOf(
                    "App Core %" to "${f0(latest.cpuCoreUsagePercent)}% (pk ${f0(snapshot.peakCpuCorePercent)}%)",
                    "All Cores %" to "${f0(latest.cpuTotalCapacityPercent)}%",
                    "Threads" to "${latest.activeThreadCount}",
                    "Alerts" to "${snapshot.alertCount} this session",
                    "Context" to latest.activeContext.ifBlank { "launcher" },
                    "Sampled" to latest.formattedTime
                ),
                modifier = Modifier.weight(1f)
            )
            TelemetryCard(
                title = "GPU & FRAMES",
                icon = Icons.Rounded.Speed,
                accent = if (latest.jankPercent >= 18f) LauncherColors.AccentAmber else accent,
                panelBg = panelBg,
                progress = if (latest.measuredFrames > 0) (1f - latest.jankPercent / 100f).coerceIn(0f, 1f) else 1f,
                progressLabel = if (latest.measuredFrames > 0) "${f0(latest.estimatedFps)} FPS • ${f0(latest.jankPercent)}% jank" else "Idle (${f0(latest.displayRefreshHz)} Hz)",
                rows = listOf(
                    "Refresh" to "${f0(latest.displayRefreshHz)} Hz (${f1(latest.frameBudgetMs)} ms)",
                    "Avg Frame" to "${f1(latest.avgFrameMs)} ms",
                    "P95 / Max" to "${f1(latest.p95FrameMs)} / ${f1(latest.maxFrameMs)} ms",
                    "GPU / Sync" to "${f1(latest.avgGpuMs)} / ${f1(latest.avgSyncUploadMs)} ms",
                    "Jank Win" to "${latest.jankyFrames}/${latest.measuredFrames} (${f0(latest.jankPercent)}%)",
                    "Total Jank" to "${snapshot.totalJankyFrames} / ${snapshot.totalFramesMeasured}"
                ),
                modifier = Modifier.weight(1f)
            )
        }

        // Rolling 5s history table
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(panelBg)
                .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "RECENT SAMPLES (5s FOREGROUND INTERVAL)",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            )
            snapshot.history.take(15).forEach { sample ->
                val c = healthColor(sample.health)
                Text(
                    text = "${sample.formattedTime}  [${sample.health.label.padEnd(10)}]  PSS ${f1(sample.totalPssMb)}MB  Heap ${f0(sample.javaHeapPercent)}%  GPU ${f1(sample.graphicsMemoryMb)}MB  CPU ${f0(sample.cpuCoreUsagePercent)}%  Avg ${f1(sample.avgFrameMs)}ms  Jank ${f0(sample.jankPercent)}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 9.sp
                    ),
                    color = if (sample.health == PerformanceHealthStatus.OPTIMAL) LauncherColors.TextSecondary else c,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TelemetryCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    panelBg: Color,
    progress: Float,
    progressLabel: String,
    rows: List<Pair<String, String>>,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(panelBg)
            .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 9.5.sp
                ),
                color = accent,
                maxLines = 1
            )
        }
        ConsoleSegmentedBar(
            progress = progress,
            accentColor = accent,
            segments = 14,
            height = 4.dp,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = progressLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 9.sp
            ),
            color = LauncherColors.TextPrimary,
            maxLines = 1
        )
        rows.forEach { (label, value) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = LauncherColors.TextMuted,
                    maxLines = 1
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DevLogActionButton(
    label: String,
    buttonHint: String?,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val effAlpha = if (enabled) 1f else 0.42f
    Row(
        modifier = Modifier
            .clip(ConsolePlateShapes.Control)
            .background(accent.copy(alpha = 0.14f * effAlpha))
            .border(1.dp, accent.copy(alpha = 0.58f * effAlpha), ConsolePlateShapes.Control)
            .consoleClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (buttonHint != null) {
            ControllerGlyph(button = buttonHint)
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent.copy(alpha = effAlpha),
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = LauncherColors.TextPrimary.copy(alpha = effAlpha),
            maxLines = 1
        )
    }
}

private fun severityColor(severity: DeveloperLogSeverity): Color = when (severity) {
    DeveloperLogSeverity.CRASH -> LauncherColors.StatusRed
    DeveloperLogSeverity.ERROR -> LauncherColors.AccentAmber
    DeveloperLogSeverity.WARNING -> Color(0xFFFACC15)
    DeveloperLogSeverity.INFO -> LauncherColors.FocusCyan
}

private fun healthColor(status: PerformanceHealthStatus): Color = when (status) {
    PerformanceHealthStatus.OPTIMAL -> LauncherColors.StatusGreen
    PerformanceHealthStatus.ELEVATED -> LauncherColors.AccentAmber
    PerformanceHealthStatus.HIGH -> LauncherColors.StatusRed
}

private fun f0(v: Float): String = String.format(Locale.US, "%.0f", v)
private fun f1(v: Float): String = String.format(Locale.US, "%.1f", v)
