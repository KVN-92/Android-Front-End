package com.kvn92.androidfrontend.ui.components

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
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.LauncherPermissionId
import com.kvn92.androidfrontend.data.model.LauncherPermissionItem
import com.kvn92.androidfrontend.data.model.PermissionTier
import com.kvn92.androidfrontend.data.model.PermissionsReadinessSnapshot
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle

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
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val pageBg = if (isOled) Color(0xFF000000) else theme.background.copy(alpha = 0.98f)
    val listState = rememberLazyListState()
    val essentialItems = snapshot.items.filter { it.tier == PermissionTier.ESSENTIAL }
    val enhancedItems = snapshot.items.filter { it.tier == PermissionTier.ENHANCED }
    val continueFocused = focusedIndex == snapshot.items.size
    val readyColor = if (snapshot.allGranted) LauncherColors.StatusGreen else accent

    val scrollTargetIndex = when {
        focusedIndex < essentialItems.size -> 1 + focusedIndex
        focusedIndex < snapshot.items.size -> 2 + focusedIndex
        else -> 0
    }
    KeepListItemVisible(
        state = listState,
        focusedIndex = if (focusedIndex < snapshot.items.size) scrollTargetIndex else -1
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("permissions_fullscreen_page"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Unified 26sp Page Title + Readiness Shield + Optional Shizuku Auto-Grant + Back/Skip Pill
        StylizedPageTitle(
            title = if (isFirstRun) "Console Setup & Permissions" else "Permissions & Readiness",
            accentColor = accent,
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showShizukuAutoGrant && !snapshot.allGranted) {
                        ConsoleActionPillButton(
                            label = "Auto-Grant (Shizuku)",
                            accentColor = LauncherColors.StatusGreen,
                            onClick = onShizukuAutoGrantAll,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("permissions_shizuku_auto_grant_button")
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(ConsolePlateShapes.Chip)
                            .background(readyColor.copy(alpha = 0.16f))
                            .border(1.dp, readyColor.copy(alpha = 0.65f), ConsolePlateShapes.Chip)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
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
            overflow = TextOverflow.Ellipsis
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 2.dp, bottom = 28.dp, end = 14.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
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
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    val baseIdx = essentialItems.size
                    enhancedItems.forEachIndexed { idx, perm ->
                        item(key = "perm_${perm.id.name}") {
                            PermissionRowCard(
                                item = perm,
                                focused = focusedIndex == baseIdx + idx,
                                accent = accent,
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

        // Clean Bottom Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ControllerLegendBar(
                items = listOf(
                    "A" to "Toggle",
                    "B" to if (isFirstRun) "Skip" else "Back"
                )
            )
            FocusFrame(
                focused = continueFocused,
                onClick = onDismiss,
                chamferSize = 6.dp,
                accentColor = if (snapshot.allEssentialGranted) LauncherColors.StatusGreen else accent,
                surfaceColor = if (continueFocused) accent.copy(alpha = 0.24f) else theme.surface,
                focusedScale = 1.03f,
                unfocusedAlpha = 0.96f,
                modifier = Modifier.testTag("permissions_continue_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isFirstRun) "Continue to Library" else "Done",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = LauncherColors.TextPrimary
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = if (continueFocused) accent else LauncherColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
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
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = CollectorHudMonoFontFamily,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.9.sp
        ),
        color = accent,
        modifier = modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

@Composable
private fun PermissionRowCard(
    item: LauncherPermissionItem,
    focused: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val statusColor = if (item.granted) LauncherColors.StatusGreen else LauncherColors.AccentAmber
    FocusFrame(
        focused = focused,
        onClick = onClick,
        cornerRadius = 11.dp,
        accentColor = if (item.granted) LauncherColors.StatusGreen else accent,
        surfaceColor = theme.surface.copy(alpha = 0.88f),
        focusedScale = 1.01f,
        unfocusedAlpha = 0.92f,
        modifier = Modifier.testTag("permission_row_${item.id.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(ConsolePlateShapes.Badge)
                    .background(statusColor.copy(alpha = if (item.granted) 0.22f else 0.12f))
                    .border(1.dp, statusColor.copy(alpha = 0.72f), ConsolePlateShapes.Badge),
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
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (item.granted) item.reason else "${item.reason} ${item.flipHint}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.granted) LauncherColors.TextMuted else LauncherColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ConsoleMechanicalSwitch(
                checked = item.granted,
                accentColor = LauncherColors.StatusGreen,
                onLabel = "READY",
                offLabel = "ENABLE"
            )
        }
    }
}
