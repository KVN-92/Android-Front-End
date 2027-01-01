package com.kvn92.arcds.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.DeveloperLogCategoryClassifier
import com.kvn92.arcds.data.model.DeveloperLogEntry
import com.kvn92.arcds.data.model.DeveloperLogFilterCategory
import com.kvn92.arcds.data.model.DeveloperLogSeverity
import com.kvn92.arcds.data.model.PerformanceHealthStatus
import com.kvn92.arcds.data.model.PerformanceTelemetrySnapshot
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
import kotlinx.coroutines.flow.SharedFlow
import java.util.Locale

private enum class DeveloperDiagnosticsTab(val label: String) {
    ISSUES("Issues & Crashes"),
    PERFORMANCE("Live Performance")
}

internal object DeveloperLogsFilterEngine {
    fun filterEntries(
        entries: List<DeveloperLogEntry>,
        category: DeveloperLogFilterCategory
    ): List<DeveloperLogEntry> =
        if (category == DeveloperLogFilterCategory.ALL) {
            entries
        } else {
            entries.filter { DeveloperLogCategoryClassifier.matches(it, category) }
        }

    fun countByCategory(entries: List<DeveloperLogEntry>): Map<DeveloperLogFilterCategory, Int> =
        DeveloperLogFilterCategory.entries.associateWith { cat ->
            if (cat == DeveloperLogFilterCategory.ALL) {
                entries.size
            } else {
                entries.count { DeveloperLogCategoryClassifier.matches(it, cat) }
            }
        }

    fun cycleCategory(current: DeveloperLogFilterCategory, delta: Int): DeveloperLogFilterCategory {
        val cats = DeveloperLogFilterCategory.entries
        val idx = cats.indexOf(current).coerceAtLeast(0)
        return cats[(idx + delta + cats.size) % cats.size]
    }
}

/**
 * Full-screen controller-friendly Developer Diagnostics viewer accessible from
 * Settings -> Developer. Includes two tabs:
 * - Issues & Crashes (filterable 250-entry master-detail viewer with one-press copy)
 * - Live Performance (RAM/PSS, CPU, GPU FrameMetrics stage breakdown, Power/Thermal, Leak Watchdog)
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
    onExportFullDiagnosticBundle: () -> Unit = {},
    onForceGcAndLeakCheck: () -> Unit = {},
    subPageCommands: SharedFlow<ControllerCommand>? = null,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {},
    onHapticBoundary: () -> Unit = {}
) {
    BackHandler(onBack = onDismiss)

    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    val pageBg = theme.pageBackground
    val panelBg = theme.cardSurface
    val listState = rememberLazyListState()
    val detailScrollState = rememberScrollState()
    val perfScrollState = rememberScrollState()
    var activeTabIndex by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf(DeveloperLogFilterCategory.ALL) }
    var isToolbarFocused by remember { mutableStateOf(false) }
    var toolbarIndex by remember { mutableIntStateOf(0) }
    val toolbarCount = 5 // Copy All/Perf, Bundle, Write File, Clear, Close

    val filteredEntries = remember(entries, selectedCategory) {
        DeveloperLogsFilterEngine.filterEntries(entries, selectedCategory)
    }
    val categoryCounts = remember(entries) {
        DeveloperLogsFilterEngine.countByCategory(entries)
    }

    var focusedIndex by remember(filteredEntries.size, selectedCategory) { mutableIntStateOf(0) }

    val activeTab = DeveloperDiagnosticsTab.entries.getOrElse(activeTabIndex) { DeveloperDiagnosticsTab.ISSUES }
    val safeIndex = if (filteredEntries.isNotEmpty()) focusedIndex.coerceIn(0, filteredEntries.lastIndex) else 0
    val selectedEntry = filteredEntries.getOrNull(safeIndex)

    KeepListItemVisible(state = listState, focusedIndex = safeIndex)

    LaunchedEffect(selectedEntry?.id) {
        detailScrollState.scrollTo(0)
    }

    LaunchedEffect(subPageCommands, filteredEntries, activeTab, selectedCategory, isToolbarFocused, toolbarIndex) {
        subPageCommands?.collect { cmd ->
            when (cmd) {
                ControllerCommand.PREV_HUB -> {
                    activeTabIndex = (activeTabIndex - 1 + DeveloperDiagnosticsTab.entries.size) % DeveloperDiagnosticsTab.entries.size
                    isToolbarFocused = false
                    onHapticTick()
                }
                ControllerCommand.NEXT_HUB -> {
                    activeTabIndex = (activeTabIndex + 1) % DeveloperDiagnosticsTab.entries.size
                    isToolbarFocused = false
                    onHapticTick()
                }
                ControllerCommand.TRIGGER_L2 -> {
                    if (activeTab == DeveloperDiagnosticsTab.ISSUES) {
                        selectedCategory = DeveloperLogsFilterEngine.cycleCategory(selectedCategory, -1)
                        focusedIndex = 0
                        isToolbarFocused = false
                        onHapticTick()
                    }
                }
                ControllerCommand.TRIGGER_R2 -> {
                    if (activeTab == DeveloperDiagnosticsTab.ISSUES) {
                        selectedCategory = DeveloperLogsFilterEngine.cycleCategory(selectedCategory, 1)
                        focusedIndex = 0
                        isToolbarFocused = false
                        onHapticTick()
                    }
                }
                ControllerCommand.MOVE_UP -> {
                    if (isToolbarFocused) {
                        onHapticBoundary()
                    } else if (activeTab == DeveloperDiagnosticsTab.ISSUES) {
                        if (filteredEntries.isEmpty() || safeIndex <= 0) {
                            isToolbarFocused = true
                            onHapticTick()
                        } else {
                            focusedIndex = safeIndex - 1
                            onHapticTick()
                        }
                    } else if (perfScrollState.value <= 0) {
                        isToolbarFocused = true
                        onHapticTick()
                    } else {
                        perfScrollState.scrollTo((perfScrollState.value - 180).coerceAtLeast(0))
                        onHapticTick()
                    }
                }
                ControllerCommand.MOVE_DOWN -> {
                    if (isToolbarFocused) {
                        isToolbarFocused = false
                        onHapticTick()
                    } else if (activeTab == DeveloperDiagnosticsTab.ISSUES) {
                        if (filteredEntries.isEmpty() || safeIndex >= filteredEntries.lastIndex) {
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
                    if (isToolbarFocused) {
                        val next = (toolbarIndex - 1).coerceAtLeast(0)
                        if (next == toolbarIndex) onHapticBoundary() else {
                            toolbarIndex = next
                            onHapticTick()
                        }
                    } else if (activeTab == DeveloperDiagnosticsTab.ISSUES) {
                        detailScrollState.scrollTo((detailScrollState.value - 180).coerceAtLeast(0))
                        onHapticTick()
                    }
                }
                ControllerCommand.MOVE_RIGHT -> {
                    if (isToolbarFocused) {
                        val next = (toolbarIndex + 1).coerceAtMost(toolbarCount - 1)
                        if (next == toolbarIndex) onHapticBoundary() else {
                            toolbarIndex = next
                            onHapticTick()
                        }
                    } else if (activeTab == DeveloperDiagnosticsTab.ISSUES) {
                        detailScrollState.scrollTo((detailScrollState.value + 180).coerceAtMost(detailScrollState.maxValue))
                        onHapticTick()
                    }
                }
                ControllerCommand.CONFIRM -> {
                    if (isToolbarFocused) {
                        onHapticConfirm()
                        when (toolbarIndex) {
                            0 -> if (activeTab == DeveloperDiagnosticsTab.PERFORMANCE) onCopyPerformanceReport() else onCopyAll()
                            1 -> onExportFullDiagnosticBundle()
                            2 -> onExportLogs()
                            3 -> onClearLogs()
                            else -> onDismiss()
                        }
                    } else if (activeTab == DeveloperDiagnosticsTab.PERFORMANCE) {
                        onHapticConfirm()
                        onCopyPerformanceReport()
                    } else {
                        filteredEntries.getOrNull(safeIndex)?.let { entry ->
                            onHapticConfirm()
                            onCopyEntry(entry)
                        } ?: onHapticBoundary()
                    }
                }
                ControllerCommand.LEFT_STICK_CLICK -> {
                    onHapticConfirm()
                    onExportFullDiagnosticBundle()
                }
                ControllerCommand.RIGHT_STICK_CLICK -> {
                    onHapticConfirm()
                    onExportLogs()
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
                ControllerCommand.BACK -> {
                    if (isToolbarFocused) {
                        isToolbarFocused = false
                        onHapticTick()
                    } else {
                        onDismiss()
                    }
                }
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
        // Header + focusable toolbar actions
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
                        color = theme.textStrong,
                        maxLines = 1
                    )
                    Text(
                        text = "${entries.size} / 250 logs • $logFolderDisplay",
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

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (activeTab == DeveloperDiagnosticsTab.PERFORMANCE) {
                    DevLogActionButton(
                        label = "Copy Perf",
                        buttonHint = "Y",
                        icon = Icons.Rounded.ContentCopy,
                        accent = accent,
                        enabled = true,
                        focused = isToolbarFocused && toolbarIndex == 0,
                        onClick = onCopyPerformanceReport
                    )
                } else {
                    DevLogActionButton(
                        label = "Copy All",
                        buttonHint = "Y",
                        icon = Icons.Rounded.ContentCopy,
                        accent = accent,
                        enabled = entries.isNotEmpty() || performanceSnapshot.latest != null,
                        focused = isToolbarFocused && toolbarIndex == 0,
                        onClick = onCopyAll
                    )
                }
                DevLogActionButton(
                    label = "Bundle",
                    buttonHint = "L3",
                    icon = Icons.Rounded.FolderZip,
                    accent = LauncherColors.FocusCyan,
                    enabled = true,
                    focused = isToolbarFocused && toolbarIndex == 1,
                    onClick = onExportFullDiagnosticBundle,
                    testTagName = "dev_logs_export_bundle_button"
                )
                DevLogActionButton(
                    label = "Write File",
                    buttonHint = "R3",
                    icon = Icons.Rounded.SaveAlt,
                    accent = LauncherColors.FocusCyan,
                    enabled = true,
                    focused = isToolbarFocused && toolbarIndex == 2,
                    onClick = onExportLogs
                )
                DevLogActionButton(
                    label = "Clear",
                    buttonHint = "X",
                    icon = Icons.Rounded.DeleteSweep,
                    accent = LauncherColors.AccentAmber,
                    enabled = entries.isNotEmpty() || performanceSnapshot.history.isNotEmpty(),
                    focused = isToolbarFocused && toolbarIndex == 3,
                    onClick = onClearLogs
                )
                DevLogActionButton(
                    label = "Close",
                    buttonHint = "B",
                    icon = null,
                    accent = LauncherColors.TextSecondary,
                    enabled = true,
                    focused = isToolbarFocused && toolbarIndex == 4,
                    onClick = onDismiss
                )
            }
        }

        // Open underline tab strip
        val statusTag = performanceSnapshot.latest?.health?.label ?: "Sampling"
        ConsoleUnderlineTabStrip(
            tabs = listOf(
                "${DeveloperDiagnosticsTab.ISSUES.label} (${entries.size})",
                "${DeveloperDiagnosticsTab.PERFORMANCE.label} • $statusTag"
            ),
            selectedIndex = activeTabIndex,
            accentColor = accent,
            prevGlyph = "LB",
            nextGlyph = "RB",
            onSelect = { idx ->
                activeTabIndex = idx
                isToolbarFocused = false
                onHapticTick()
            }
        )

        ConsoleHairlineDivider()

        if (statusMessage.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accent.copy(alpha = 0.12f))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = theme.textStrong,
                    maxLines = 2,
                    overflow = TextOverflow.Clip
                )
            }
        }

        if (activeTab == DeveloperDiagnosticsTab.ISSUES) {
            IssuesLogTabContent(
                entries = filteredEntries,
                totalEntryCount = entries.size,
                selectedCategory = selectedCategory,
                categoryCounts = categoryCounts,
                onSelectCategory = { cat ->
                    selectedCategory = cat
                    focusedIndex = 0
                    isToolbarFocused = false
                    onHapticTick()
                },
                selectedEntry = selectedEntry,
                safeIndex = if (isToolbarFocused) -1 else safeIndex,
                accent = accent,
                panelBg = panelBg,
                logFolderDisplay = logFolderDisplay,
                listState = listState,
                detailScrollState = detailScrollState,
                onSelectIndex = { idx ->
                    isToolbarFocused = false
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
                onForceGcAndLeakCheck = onForceGcAndLeakCheck,
                onExportFullDiagnosticBundle = onExportFullDiagnosticBundle,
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
                items = if (isToolbarFocused) {
                    listOf(
                        "◄►" to "Toolbar",
                        "A" to "Activate",
                        "▼" to "Back to List",
                        "B" to "Close"
                    )
                } else if (activeTab == DeveloperDiagnosticsTab.PERFORMANCE) {
                    listOf(
                        "LB/RB" to "Tab",
                        "▲" to "Toolbar",
                        "A" to "Copy Report",
                        "L3" to "Bundle",
                        "R3" to "Write",
                        "X" to "Clear",
                        "B" to "Close"
                    )
                } else {
                    listOf(
                        "LB/RB" to "Tab",
                        "LT/RT" to "Filter",
                        "A" to "Copy Issue",
                        "Y" to "Copy All",
                        "L3" to "Bundle",
                        "R3" to "Write",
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
    totalEntryCount: Int,
    selectedCategory: DeveloperLogFilterCategory,
    categoryCounts: Map<DeveloperLogFilterCategory, Int>,
    onSelectCategory: (DeveloperLogFilterCategory) -> Unit,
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
    val chipScroll = rememberScrollState()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Scrollable category filter bar (48dp touch targets)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(chipScroll)
                .testTag("dev_logs_filter_chip_row"),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ControllerGlyph(button = "LT/RT")
            DeveloperLogFilterCategory.entries.forEach { category ->
                val isSelected = category == selectedCategory
                val count = categoryCounts[category] ?: 0
                val chipAccent = when (category) {
                    DeveloperLogFilterCategory.CRASH -> LauncherColors.StatusRed
                    DeveloperLogFilterCategory.CPU -> LauncherColors.AccentAmber
                    DeveloperLogFilterCategory.GPU -> Color(0xFFA855F7)
                    DeveloperLogFilterCategory.RAM_LEAK -> Color(0xFFF97316)
                    DeveloperLogFilterCategory.POWER -> Color(0xFFFACC15)
                    DeveloperLogFilterCategory.TRACES -> LauncherColors.FocusCyan
                    DeveloperLogFilterCategory.ALL -> accent
                }
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(ConsolePlateShapes.Control)
                        .background(if (isSelected) chipAccent.copy(alpha = 0.22f) else panelBg)
                        .border(
                            width = if (isSelected) 1.5.dp else 0.75.dp,
                            color = if (isSelected) chipAccent else theme.glassBorder,
                            shape = ConsolePlateShapes.Control
                        )
                        .consoleClickable { onSelectCategory(category) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("dev_logs_filter_${category.name.lowercase(Locale.US)}"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${category.label} ($count)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (isSelected) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(panelBg)
                    .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 24.dp)
                ) {
                    Text(
                        text = if (totalEntryCount == 0) {
                            "No crashes, spikes, leaks, or traces recorded"
                        } else {
                            "No entries matching ${selectedCategory.label}"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = LauncherColors.TextPrimary
                    )
                    Text(
                        text = if (totalEntryCount == 0) {
                            "Uncaught crashes, process OOM kills, CPU/GPU/RAM/Power spikes, leaks, and enabled subsystem traces appear here and save to $logFolderDisplay."
                        } else {
                            "Switch filter categories with LT/RT or tap All to view all $totalEntryCount recorded entries."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = LauncherColors.TextSecondary
                    )
                }
            }
            return
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight()
            ) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(vertical = 2.dp, horizontal = 2.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(entries, key = { _, e -> e.id }) { idx, entry ->
                        val isFocused = idx == safeIndex
                        val sevColor = severityColor(entry.severity)
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .background(
                                        if (isFocused) {
                                            Brush.horizontalGradient(
                                                listOf(accent.copy(alpha = 0.22f), accent.copy(alpha = 0.04f))
                                            )
                                        } else {
                                            Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                        }
                                    )
                                    .consoleClickable {
                                        if (isFocused) onCopyEntry(entry) else onSelectIndex(idx)
                                    }
                                    .padding(end = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 3.dp, height = 40.dp)
                                        .background(if (isFocused) accent else sevColor.copy(alpha = 0.45f))
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = entry.severity.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = CollectorHudMonoFontFamily,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = sevColor
                                        )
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
                                            fontSize = 10.5.sp
                                        ),
                                        color = if (isFocused) theme.textStrong else LauncherColors.TextSecondary,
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
                            if (idx < entries.lastIndex) {
                                ConsoleHairlineDivider()
                            }
                        }
                    }
                }
                ConsoleLazyColumnScrollbar(
                    state = listState,
                    accentColor = accent,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(theme.hairlineBorder)
            )

            selectedEntry?.let { entry ->
                val sevColor = severityColor(entry.severity)
                Column(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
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
                        color = theme.textStrong
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(theme.subtleFillColor())
                            .border(0.75.dp, theme.hairlineBorder, RoundedCornerShape(6.dp))
                            .padding(8.dp)
                    ) {
                        Text(
                            text = entry.details.ifBlank { "No stack trace or additional details captured." },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp
                            ),
                            color = theme.textSecondary,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(detailScrollState)
                        )
                    }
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
    onForceGcAndLeakCheck: () -> Unit,
    onExportFullDiagnosticBundle: () -> Unit,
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
                    text = "Collecting live RAM, CPU, GPU & power telemetry...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LauncherColors.TextSecondary
                )
            }
        }
        return
    }

    val statusColor = healthColor(latest.health)
    val profilerModeLabel = when {
        snapshot.profilerPausedForGameplay -> "PAUSED (GAMEPLAY)"
        snapshot.profilerActive -> "FAST SPIKE PROFILER (1.5s)"
        else -> "STANDARD SAMPLER (15s)"
    }
    Column(
        modifier = modifier
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Profiler mode + quick diagnostic actions row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ConsolePlateShapes.Control)
                .background(panelBg)
                .border(1.dp, theme.glassBorder, ConsolePlateShapes.Control)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = "PROFILER: $profilerModeLabel",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 9.5.sp
                    ),
                    color = if (snapshot.profilerActive && !snapshot.profilerPausedForGameplay) accent else LauncherColors.TextSecondary,
                    maxLines = 1
                )
                Text(
                    text = snapshot.leakCheckSummary ?: "Leak watchdog ready • 250-log rolling retention",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 9.sp
                    ),
                    color = LauncherColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                DevLogActionButton(
                    label = "GC + Leak Check",
                    buttonHint = null,
                    icon = Icons.Rounded.CleaningServices,
                    accent = LauncherColors.StatusGreen,
                    enabled = true,
                    onClick = onForceGcAndLeakCheck,
                    testTagName = "dev_perf_force_gc_button"
                )
                DevLogActionButton(
                    label = "Export Bundle",
                    buttonHint = null,
                    icon = Icons.Rounded.FolderZip,
                    accent = LauncherColors.FocusCyan,
                    enabled = true,
                    onClick = onExportFullDiagnosticBundle,
                    testTagName = "dev_perf_export_bundle_button"
                )
            }
        }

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
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 10.sp
                        ),
                        color = LauncherColors.TextPrimary
                    )
                }
            }
        }

        // Row 1: 3 Primary Resource cards side-by-side (Memory, CPU, GPU)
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

        // Row 2: Power/Thermal + FrameMetrics Pipeline Stages & Leak Watchdog
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val powerAccent = when {
                latest.thermalStatusCode >= 3 || (!latest.isCharging && latest.powerDrawWatts >= 4.5f) -> LauncherColors.StatusRed
                latest.thermalStatusCode >= 2 || (!latest.isCharging && latest.powerDrawWatts >= 3.5f) -> LauncherColors.AccentAmber
                else -> accent
            }
            val powerProgress = if (latest.isCharging) {
                (latest.batteryLevelPct.coerceIn(0, 100) / 100f)
            } else {
                (latest.powerDrawWatts / 6f).coerceIn(0f, 1f)
            }
            val powerLabel = if (latest.isCharging) {
                "Charging (${latest.batteryLevelPct.coerceAtLeast(0)}%) • ${f1(latest.batteryTempC)}°C"
            } else {
                "${f2(latest.powerDrawWatts)} W • ${f1(latest.batteryTempC)}°C"
            }
            TelemetryCard(
                title = "POWER & THERMAL",
                icon = Icons.Rounded.BatteryChargingFull,
                accent = powerAccent,
                panelBg = panelBg,
                progress = powerProgress,
                progressLabel = powerLabel,
                rows = listOf(
                    "Power Draw" to "${f2(latest.powerDrawWatts)} W (pk ${f2(snapshot.peakPowerDrawWatts)} W)",
                    "Current / Volt" to "${f0(latest.batteryCurrentMa)} mA / ${latest.batteryVoltageMv} mV",
                    "Battery / Rate" to "${latest.batteryLevelPct.coerceAtLeast(0)}% (${f1(latest.drainRatePctPerHr)} %/hr)",
                    "Battery Temp" to "${f1(latest.batteryTempC)}°C (pk ${f1(snapshot.peakBatteryTempC)}°C)",
                    "Thermal State" to latest.thermalStatusLabel.removePrefix("THERMAL_STATUS_"),
                    "Worst Thermal" to snapshot.worstThermalStatusLabel.removePrefix("THERMAL_STATUS_")
                ),
                modifier = Modifier.weight(1f)
            )

            val worst = latest.worstFrameBreakdown
            val stageAccent = when {
                !latest.suspectedLeakSummary.isNullOrBlank() -> LauncherColors.StatusRed
                worst != null && worst.totalMs >= 100f -> LauncherColors.AccentAmber
                else -> accent
            }
            val stageProgress = if (worst != null && worst.deadlineMs > 0f) {
                (worst.totalMs / (worst.deadlineMs * 3f)).coerceIn(0f, 1f)
            } else {
                (latest.avgFrameMs / latest.frameBudgetMs.coerceAtLeast(1f)).coerceIn(0f, 1f)
            }
            val stageLabel = worst?.let {
                "Worst ${f1(it.totalMs)}ms (${it.dominantStage.removeSuffix("_DURATION")})"
            } ?: "Avg Input ${f1(latest.avgInputMs)} / Draw ${f1(latest.avgDrawMs)}ms"
            TelemetryCard(
                title = "FRAME STAGES & LEAKS",
                icon = Icons.Rounded.Timeline,
                accent = stageAccent,
                panelBg = panelBg,
                progress = stageProgress,
                progressLabel = stageLabel,
                rows = listOf(
                    "IN / ANIM" to "${f1(worst?.inputMs ?: latest.avgInputMs)} / ${f1(worst?.animMs ?: latest.avgAnimMs)} ms",
                    "LAY / DRW" to "${f1(worst?.layoutMeasureMs ?: latest.avgLayoutMeasureMs)} / ${f1(worst?.drawMs ?: latest.avgDrawMs)} ms",
                    "SYNC / CMD" to "${f1(worst?.syncMs ?: latest.avgSyncUploadMs)} / ${f1(worst?.commandIssueMs ?: latest.avgCommandIssueMs)} ms",
                    "SWP / GPU" to "${f1(worst?.swapBuffersMs ?: latest.avgSwapBuffersMs)} / ${f1(worst?.gpuMs ?: latest.avgGpuMs)} ms",
                    "Leak Slope" to (latest.suspectedLeakSummary?.take(28) ?: "None detected"),
                    "WeakRef Sweep" to (snapshot.leakCheckSummary?.take(28) ?: "Idle")
                ),
                modifier = Modifier.weight(1f)
            )
        }

        // Rolling history table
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
                text = "RECENT SAMPLES ($profilerModeLabel)",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            )
            snapshot.history.take(15).forEach { sample ->
                val c = healthColor(sample.health)
                Text(
                    text = "${sample.formattedTime}  [${sample.health.label.padEnd(10)}]  PSS ${f1(sample.totalPssMb)}M  Heap ${f0(sample.javaHeapPercent)}%  GPU ${f1(sample.graphicsMemoryMb)}M  CPU ${f0(sample.cpuCoreUsagePercent)}%  Avg ${f1(sample.avgFrameMs)}ms  Jank ${f0(sample.jankPercent)}%  ${f1(sample.powerDrawWatts)}W ${f0(sample.batteryTempC)}C",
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
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
    onClick: () -> Unit,
    focused: Boolean = false,
    testTagName: String? = null
) {
    val theme = LocalConsoleTheme.current
    val effAlpha = if (enabled) 1f else 0.42f
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .then(if (testTagName != null) Modifier.testTag(testTagName) else Modifier)
            .clip(ConsolePlateShapes.Control)
            .background(accent.copy(alpha = (if (focused) 0.28f else 0.12f) * effAlpha))
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = (if (focused) accent else accent.copy(alpha = 0.48f)).copy(alpha = effAlpha),
                shape = ConsolePlateShapes.Control
            )
            .consoleClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (buttonHint != null) {
            ControllerGlyph(button = buttonHint, tint = accent, scale = 0.78f)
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
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (focused) FontWeight.ExtraBold else FontWeight.Bold
            ),
            color = theme.textStrong.copy(alpha = effAlpha),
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
private fun f2(v: Float): String = String.format(Locale.US, "%.2f", v)
