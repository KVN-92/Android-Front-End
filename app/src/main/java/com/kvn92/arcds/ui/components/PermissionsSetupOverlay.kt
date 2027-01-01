package com.kvn92.arcds.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.LauncherPermissionId
import com.kvn92.arcds.data.model.LauncherPermissionItem
import com.kvn92.arcds.data.model.PermissionTier
import com.kvn92.arcds.data.model.PermissionsReadinessSnapshot
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle

/**
 * Full-screen Console Setup & Permissions Readiness page.
 * 100% D-pad navigable with live GRANTED vs. ENABLE status and 1-line "what to flip" hints.
 */
@Composable
fun PermissionsSetupOverlay(
    snapshot: PermissionsReadinessSnapshot,
    isFirstRun: Boolean,
    focusedIndex: Int,
    onActivatePermission: (LauncherPermissionId) -> Unit,
    onDismiss: () -> Unit,
    showShizukuAutoGrant: Boolean = false,
    onShizukuAutoGrantAll: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    val pageBg = theme.pageBackground
    val listState = rememberLazyListState()
    val essentialItems = snapshot.items.filter { it.tier == PermissionTier.ESSENTIAL }
    val enhancedItems = snapshot.items.filter { it.tier == PermissionTier.ENHANCED }
    val canAutoGrant = showShizukuAutoGrant && !snapshot.allGranted
    val autoGrantFocused = canAutoGrant && focusedIndex == -1
    val continueFocused = focusedIndex == snapshot.items.size
    val readyColor = if (snapshot.allGranted) LauncherColors.StatusGreen else accent

    val scrollTargetIndex = when {
        focusedIndex < 0 -> 0
        focusedIndex < essentialItems.size -> 1 + focusedIndex
        focusedIndex < snapshot.items.size -> 2 + focusedIndex
        else -> 0
    }
    KeepListItemVisible(
        state = listState,
        focusedIndex = if (focusedIndex in 0 until snapshot.items.size) scrollTargetIndex else -1
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .testTag("permissions_fullscreen_page"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Unified 26sp Page Title + Readiness Status + Optional Shizuku Auto-Grant + Back/Skip Pill
        StylizedPageTitle(
            title = if (isFirstRun) "Console Setup & Permissions" else "Permissions & Readiness",
            accentColor = accent,
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canAutoGrant) {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(ConsolePlateShapes.Control)
                                .background(
                                    LauncherColors.StatusGreen.copy(alpha = if (autoGrantFocused) 0.24f else 0.12f)
                                )
                                .border(
                                    width = if (autoGrantFocused) 2.dp else 1.dp,
                                    color = if (autoGrantFocused) LauncherColors.StatusGreen else LauncherColors.StatusGreen.copy(alpha = 0.55f),
                                    shape = ConsolePlateShapes.Control
                                )
                                .consoleClickable(onClick = onShizukuAutoGrantAll)
                                .padding(horizontal = 11.dp, vertical = 7.dp)
                                .testTag("permissions_shizuku_auto_grant_button"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ControllerGlyph(button = "Y", tint = LauncherColors.StatusGreen, scale = 0.78f)
                            Text(
                                text = "Auto-Grant (Shizuku)",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (autoGrantFocused) theme.textStrong else LauncherColors.StatusGreen,
                                maxLines = 1
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = readyColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${snapshot.grantedCount} / ${snapshot.totalCount} READY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = readyColor
                        )
                    }
                    ConsoleActionPillButton(
                        label = if (isFirstRun) "Skip" else "Back",
                        accentColor = accent,
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("permissions_back_button")
                    )
                }
            }
        )

        Text(
            text = if (isFirstRun) {
                "Turn on the toggles below so folders, Home, Bluetooth, and downloads work smoothly. You can skip any item and change it later in Settings."
            } else {
                "Toggle any item directly. Status badges turn green automatically the moment you return from Android settings."
            },
            style = MaterialTheme.typography.bodySmall,
            color = LauncherColors.TextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Clip
        )

        ConsoleHairlineDivider()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 2.dp, bottom = 28.dp, end = 14.dp)
            ) {
                if (essentialItems.isNotEmpty()) {
                    item(key = "tier_essential") {
                        TierSectionLabel(
                            text = PermissionTier.ESSENTIAL.label,
                            accent = LauncherColors.StatusGreen
                        )
                    }
                    essentialItems.forEachIndexed { idx, perm ->
                        item(key = "perm_${perm.id.name}") {
                            PermissionRowCard(
                                item = perm,
                                focused = focusedIndex == idx,
                                accent = accent,
                                showDivider = idx < essentialItems.lastIndex,
                                onClick = { onActivatePermission(perm.id) }
                            )
                        }
                    }
                }
                if (enhancedItems.isNotEmpty()) {
                    item(key = "tier_enhanced") {
                        TierSectionLabel(
                            text = PermissionTier.ENHANCED.label,
                            accent = accent,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                    val baseIdx = essentialItems.size
                    enhancedItems.forEachIndexed { idx, perm ->
                        item(key = "perm_${perm.id.name}") {
                            PermissionRowCard(
                                item = perm,
                                focused = focusedIndex == baseIdx + idx,
                                accent = accent,
                                showDivider = idx < enhancedItems.lastIndex,
                                onClick = { onActivatePermission(perm.id) }
                            )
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

        ConsoleHairlineDivider()

        // Clean Bottom Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ControllerLegendBar(
                items = buildList {
                    add("▲▼" to "Select")
                    add("A" to "Toggle")
                    if (canAutoGrant) add("Y" to "Auto-Grant")
                    add("B" to if (isFirstRun) "Skip" else "Back")
                }
            )
            val continueAccent = if (snapshot.allEssentialGranted) LauncherColors.StatusGreen else accent
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(ConsolePlateShapes.Control)
                    .background(continueAccent.copy(alpha = if (continueFocused) 0.24f else 0.10f))
                    .border(
                        width = if (continueFocused) 2.dp else 1.dp,
                        color = if (continueFocused) continueAccent else theme.hairlineBorder,
                        shape = ConsolePlateShapes.Control
                    )
                    .consoleClickable(onClick = onDismiss)
                    .padding(horizontal = 18.dp, vertical = 9.dp)
                    .testTag("permissions_continue_button"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isFirstRun) "Continue to Library" else "Done",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = theme.textStrong
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = if (continueFocused) continueAccent else LauncherColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun TierSectionLabel(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.9.sp
            ),
            color = accent,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        ConsoleHairlineDivider()
    }
}

@Composable
private fun PermissionRowCard(
    item: LauncherPermissionItem,
    focused: Boolean,
    accent: Color,
    showDivider: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val statusColor = if (item.granted) LauncherColors.StatusGreen else LauncherColors.AccentAmber
    val rowAccent = if (item.granted) LauncherColors.StatusGreen else accent
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (focused) {
                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                            listOf(rowAccent.copy(alpha = 0.22f), rowAccent.copy(alpha = 0.04f))
                        )
                    } else {
                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.Transparent)
                        )
                    }
                )
                .consoleClickable(onClick = onClick)
                .padding(end = 12.dp)
                .testTag("permission_row_${item.id.name.lowercase()}"),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .size(width = 3.dp, height = 38.dp)
                    .background(if (focused) rowAccent else Color.Transparent)
            )
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = if (item.granted) 0.20f else 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                if (item.granted) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Granted",
                        tint = LauncherColors.StatusGreen,
                        modifier = Modifier.size(14.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = theme.textStrong,
                    maxLines = 2,
                    overflow = TextOverflow.Clip
                )
                Text(
                    text = if (item.granted) item.reason else "${item.reason} ${item.flipHint}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.granted) LauncherColors.TextMuted else LauncherColors.TextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Clip
                )
            }
            ConsoleMechanicalSwitch(
                checked = item.granted,
                accentColor = LauncherColors.StatusGreen,
                onLabel = "READY",
                offLabel = "ENABLE"
            )
        }
        if (showDivider) {
            ConsoleHairlineDivider()
        }
    }
}
