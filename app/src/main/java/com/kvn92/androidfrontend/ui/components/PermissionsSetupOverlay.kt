package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.data.model.LauncherPermissionId
import com.kvn92.androidfrontend.data.model.LauncherPermissionItem
import com.kvn92.androidfrontend.data.model.PermissionTier
import com.kvn92.androidfrontend.data.model.PermissionsReadinessSnapshot
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle

/**
 * Guided Console Setup & Permissions Readiness overlay.
 * 100% D-pad navigable with live GRANTED vs. NEEDS TOGGLE status and 1-line "what to flip" hints.
 */
@Composable
fun PermissionsSetupOverlay(
    snapshot: PermissionsReadinessSnapshot,
    isFirstRun: Boolean,
    focusedIndex: Int,
    onActivatePermission: (LauncherPermissionId) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    val listState = rememberLazyListState()
    val essentialItems = snapshot.items.filter { it.tier == PermissionTier.ESSENTIAL }
    val enhancedItems = snapshot.items.filter { it.tier == PermissionTier.ENHANCED }
    val continueFocused = focusedIndex == snapshot.items.size

    val scrollTargetIndex = when {
        focusedIndex < essentialItems.size -> 1 + focusedIndex
        focusedIndex < snapshot.items.size -> 2 + focusedIndex
        else -> 0
    }
    KeepListItemVisible(state = listState, focusedIndex = if (focusedIndex < snapshot.items.size) scrollTargetIndex else -1)

    ConsoleModalFrame(
        title = if (isFirstRun) "Console Setup & Permissions" else "Permissions & Readiness",
        subtitle = if (isFirstRun) {
            "Turn on the toggles below so folders, Home, Bluetooth, and downloads work smoothly. You can skip any item and change it later in Settings."
        } else {
            "Toggle any item directly. Changes turn green automatically the moment you return."
        },
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 600.dp,
        maxHeight = 420.dp,
        headerTrailing = {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        (if (snapshot.allGranted) LauncherColors.StatusGreen else accent).copy(alpha = 0.16f)
                    )
                    .border(
                        1.dp,
                        (if (snapshot.allGranted) LauncherColors.StatusGreen else accent).copy(alpha = 0.65f),
                        RoundedCornerShape(999.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = if (snapshot.allGranted) LauncherColors.StatusGreen else accent,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "${snapshot.grantedCount} / ${snapshot.totalCount} READY",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (snapshot.allGranted) LauncherColors.StatusGreen else accent
                )
            }
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControllerLegendBar(
                    items = listOf(
                        "A" to "Toggle",
                        "B" to if (isFirstRun) "Skip" else "Close"
                    )
                )
                FocusFrame(
                    focused = continueFocused,
                    onClick = onDismiss,
                    cornerRadius = 999.dp,
                    accentColor = if (snapshot.allEssentialGranted) LauncherColors.StatusGreen else accent,
                    surfaceColor = if (continueFocused) accent.copy(alpha = 0.24f) else theme.surface,
                    focusedScale = 1.03f,
                    unfocusedAlpha = 0.96f
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isFirstRun) "Continue to Library" else "Done",
                            style = MaterialTheme.typography.labelMedium,
                            color = LauncherColors.TextPrimary
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = if (continueFocused) accent else LauncherColors.TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        },
        modifier = modifier
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                        modifier = Modifier.padding(top = 4.dp)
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
    }
}

@Composable
private fun TierSectionLabel(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = accent,
        modifier = modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
        focusedScale = 1.012f,
        unfocusedAlpha = 0.92f
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = if (item.granted) 0.22f else 0.12f))
                    .border(1.dp, statusColor.copy(alpha = 0.72f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (item.granted) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Granted",
                        tint = LauncherColors.StatusGreen,
                        modifier = Modifier.size(13.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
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
                    style = MaterialTheme.typography.titleSmall,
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
