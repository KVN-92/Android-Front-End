package com.kvn92.androidfrontend.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme

enum class LaunchErrorAction {
    RETRY,
    OPEN_APP_DIRECTLY,
    CHANGE_EMULATOR,
    DISMISS
}

data class GameLaunchErrorState(
    val game: GameItem,
    val overrideRomUri: String? = null,
    val emulatorName: String?,
    val packageName: String?,
    val headline: String,
    val reason: String,
    val technicalDetail: String? = null,
    val canOpenAppDirectly: Boolean = false,
    val focusedActionIndex: Int = 0
) {
    val availableActions: List<LaunchErrorAction>
        get() = buildList {
            add(LaunchErrorAction.RETRY)
            if (canOpenAppDirectly && !packageName.isNullOrBlank()) {
                add(LaunchErrorAction.OPEN_APP_DIRECTLY)
            }
            add(LaunchErrorAction.CHANGE_EMULATOR)
            add(LaunchErrorAction.DISMISS)
        }
}

/**
 * Controller-navigable modal dialog surfaced whenever direct ROM handoff fails,
 * explaining the exact failure reason and providing 1-click recovery actions.
 */
@Composable
fun GameLaunchErrorDialog(
    state: GameLaunchErrorState,
    onRetry: () -> Unit,
    onOpenEmulatorApp: () -> Unit,
    onChangeEmulator: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val actions = state.availableActions
    val safeFocus = state.focusedActionIndex.coerceIn(0, actions.lastIndex)

    BackHandler(enabled = true) { onDismiss() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .consoleClickable(onClick = onDismiss)
            .testTag("game_launch_error_dialog"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 340.dp, max = 560.dp)
                .fillMaxWidth(0.76f)
                .clip(RoundedCornerShape(18.dp))
                .background(theme.glassSurfaceStrong)
                .border(1.5.dp, LauncherColors.StatusRed.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                .consoleClickable { /* consume click inside card */ }
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LauncherColors.StatusRed.copy(alpha = 0.18f))
                        .border(1.dp, LauncherColors.StatusRed.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = "Launch Error",
                        tint = LauncherColors.StatusRed,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.headline,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = LauncherColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(state.game.displayTitle)
                            if (!state.emulatorName.isNullOrBlank()) {
                                append(" • ").append(state.emulatorName)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = LauncherColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = state.reason,
                style = MaterialTheme.typography.bodyMedium,
                color = LauncherColors.TextPrimary
            )

            if (!state.technicalDetail.isNullOrBlank()) {
                val detailScroll = rememberScrollState()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 104.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.36f))
                        .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = state.technicalDetail,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp
                        ),
                        color = LauncherColors.TextSecondary,
                        modifier = Modifier.verticalScroll(detailScroll)
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                actions.forEachIndexed { idx, action ->
                    val focused = idx == safeFocus
                    val (label, icon, accentColor, onClick) = when (action) {
                        LaunchErrorAction.RETRY -> Quad(
                            "Retry Direct Launch",
                            Icons.Rounded.Refresh,
                            LauncherColors.StatusGreen,
                            onRetry
                        )
                        LaunchErrorAction.OPEN_APP_DIRECTLY -> Quad(
                            "Open ${state.emulatorName ?: "Emulator"} Directly",
                            Icons.Rounded.Launch,
                            LauncherColors.FocusCyan,
                            onOpenEmulatorApp
                        )
                        LaunchErrorAction.CHANGE_EMULATOR -> Quad(
                            "Change Emulator / Core",
                            Icons.Rounded.Tune,
                            LauncherColors.AccentAmber,
                            onChangeEmulator
                        )
                        LaunchErrorAction.DISMISS -> Quad(
                            "Dismiss",
                            null,
                            LauncherColors.TextSecondary,
                            onDismiss
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (focused) accentColor.copy(alpha = 0.24f) else theme.surface.copy(alpha = 0.72f)
                            )
                            .border(
                                width = if (focused) 1.5.dp else 1.dp,
                                color = if (focused) accentColor else theme.glassBorder,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .consoleClickable(onClick = onClick)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("launch_error_action_${action.name.lowercase()}"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (focused) Color.White else accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (focused) Color.White else LauncherColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        if (focused) {
                            ControllerGlyph(button = "A", tint = accentColor)
                        }
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
