package com.kvn92.arcds.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors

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
 * Sculpted OLED Glass modal surfaced whenever direct ROM handoff fails,
 * with direct A/Y/X/B button-glyph recovery actions.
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
    val actions = state.availableActions
    val safeFocus = state.focusedActionIndex.coerceIn(0, actions.lastIndex)
    val artUrl = state.game.boxArtUrl ?: state.game.heroArtUrl

    BackHandler(enabled = true) { onDismiss() }

    ConsoleModalFrame(
        title = state.headline,
        subtitle = buildString {
            append(state.game.displayTitle)
            if (!state.emulatorName.isNullOrBlank()) {
                append(" • ").append(state.emulatorName)
            }
        },
        accentColor = LauncherColors.StatusRed,
        onDismiss = onDismiss,
        maxWidth = 540.dp,
        maxHeight = 480.dp,
        modifier = modifier.testTag("game_launch_error_dialog"),
        headerThumbnail = {
            Box(
                modifier = Modifier
                    .width(46.dp)
                    .height(60.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(LauncherColors.StatusRed.copy(alpha = 0.14f))
                    .border(1.dp, LauncherColors.StatusRed.copy(alpha = 0.55f), RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (!artUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artUrl,
                        contentDescription = state.game.displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = "Launch Error",
                        tint = LauncherColors.StatusRed,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    ) {
        Text(
            text = state.reason,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
            color = LauncherColors.TextPrimary
        )

        if (!state.technicalDetail.isNullOrBlank()) {
            val theme = com.kvn92.arcds.ui.theme.LocalConsoleTheme.current
            val detailScroll = rememberScrollState()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 96.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.subtleFillColor())
                    .border(1.dp, theme.hairlineBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp)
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
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            actions.forEachIndexed { idx, action ->
                val focused = idx == safeFocus
                val spec: ErrorActionSpec = when (action) {
                    LaunchErrorAction.RETRY -> ErrorActionSpec(
                        glyph = "A",
                        label = "Retry Direct Launch",
                        icon = Icons.Rounded.Refresh,
                        color = LauncherColors.StatusGreen,
                        onClick = onRetry
                    )
                    LaunchErrorAction.OPEN_APP_DIRECTLY -> ErrorActionSpec(
                        glyph = "Y",
                        label = "Open ${state.emulatorName ?: "Emulator"} Directly",
                        icon = Icons.Rounded.Launch,
                        color = LauncherColors.FocusCyan,
                        onClick = onOpenEmulatorApp
                    )
                    LaunchErrorAction.CHANGE_EMULATOR -> ErrorActionSpec(
                        glyph = "X",
                        label = "Change Emulator / Core",
                        icon = Icons.Rounded.Tune,
                        color = LauncherColors.AccentAmber,
                        onClick = onChangeEmulator
                    )
                    LaunchErrorAction.DISMISS -> ErrorActionSpec(
                        glyph = "B",
                        label = "Dismiss",
                        icon = null,
                        color = LauncherColors.TextSecondary,
                        onClick = onDismiss
                    )
                }

                ConsoleModalActionButton(
                    glyphButton = spec.glyph,
                    label = spec.label,
                    icon = spec.icon,
                    accentColor = spec.color,
                    focused = focused,
                    onClick = spec.onClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("launch_error_action_${action.name.lowercase()}")
                )
            }
        }
    }
}

private data class ErrorActionSpec(
    val glyph: String,
    val label: String,
    val icon: ImageVector?,
    val color: Color,
    val onClick: () -> Unit
)
