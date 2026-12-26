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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SwapHoriz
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
import com.kvn92.androidfrontend.core.system.EmulatorOptimizationMode
import com.kvn92.androidfrontend.core.system.EmulatorPresetCatalog
import com.kvn92.androidfrontend.data.model.EmulatorProfile
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.RaHashVerificationStatus
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme

enum class NonRaWarningAction {
    SWITCH_AND_PLAY,
    GET_RECOMMENDED,
    PLAY_ANYWAY,
    CANCEL
}

data class NonRaLaunchWarningState(
    val game: GameItem,
    val overrideRomUri: String? = null,
    val currentEmulatorName: String,
    val recommendedRaProfile: EmulatorProfile?,
    val isRecommendedInstalled: Boolean,
    val raNote: String? = null,
    val downloadUrl: String? = null,
    val obtainiumAppJson: String? = null,
    val skipWarningForThisGame: Boolean = false,
    val focusedActionIndex: Int = 0
) {
    val availableActions: List<NonRaWarningAction>
        get() = buildList {
            if (recommendedRaProfile != null && isRecommendedInstalled) {
                add(NonRaWarningAction.SWITCH_AND_PLAY)
            } else if (recommendedRaProfile != null || !downloadUrl.isNullOrBlank()) {
                add(NonRaWarningAction.GET_RECOMMENDED)
            }
            add(NonRaWarningAction.PLAY_ANYWAY)
            add(NonRaWarningAction.CANCEL)
        }
}

/**
 * Pure Kotlin guardrail policy so unit tests can verify exact RA launch warning rules
 * without Android dependencies.
 */
object NonRaLaunchGuardrail {

    fun shouldWarnBeforeLaunch(
        optimizationMode: EmulatorOptimizationMode,
        consoleId: String,
        gameId: String,
        effectiveProfileSupportsRa: Boolean,
        verificationStatus: RaHashVerificationStatus?,
        skippedGameIds: Set<String>
    ): Boolean {
        if (optimizationMode != EmulatorOptimizationMode.RETRO_ACHIEVEMENTS) return false
        if (effectiveProfileSupportsRa) return false
        if (!EmulatorPresetCatalog.consoleHasRetroAchievementsSupport(consoleId)) return false
        if (verificationStatus == RaHashVerificationStatus.NO_SET) return false
        if (gameId in skippedGameIds) return false
        return true
    }
}

/**
 * Controller-navigable modal warning fired ONLY in Optimize: RA mode when launching
 * an RA-supported game with a non-RA emulator/core.
 */
@Composable
fun NonRaLaunchWarningDialog(
    state: NonRaLaunchWarningState,
    onSwitchAndPlay: () -> Unit,
    onGetRecommended: () -> Unit,
    onPlayAnyway: () -> Unit,
    onToggleSkipForGame: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val actions = state.availableActions
    val safeFocus = state.focusedActionIndex.coerceIn(0, actions.lastIndex)

    BackHandler(enabled = true) { onCancel() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.74f))
            .consoleClickable(onClick = onCancel)
            .testTag("non_ra_launch_warning_dialog"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 340.dp, max = 560.dp)
                .fillMaxWidth(0.78f)
                .clip(RoundedCornerShape(18.dp))
                .background(theme.glassSurfaceStrong)
                .border(1.5.dp, LauncherColors.AccentAmber.copy(alpha = 0.72f), RoundedCornerShape(18.dp))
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
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LauncherColors.AccentAmber.copy(alpha = 0.18f))
                        .border(1.dp, LauncherColors.AccentAmber.copy(alpha = 0.60f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = "RetroAchievements Warning",
                        tint = LauncherColors.AccentAmber,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "RetroAchievements Unsupported",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = LauncherColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${state.game.displayTitle}  •  ${state.currentEmulatorName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = LauncherColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = "${state.currentEmulatorName} does not unlock RetroAchievements for this system. Switch to the recommended RA emulator or continue anyway.",
                style = MaterialTheme.typography.bodyMedium,
                color = LauncherColors.TextPrimary
            )

            if (!state.raNote.isNullOrBlank()) {
                Text(
                    text = state.raNote,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                    color = LauncherColors.AccentAmber,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Per-game "Don't warn again" toggle row (48dp touch target)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.surface.copy(alpha = 0.55f))
                    .border(
                        1.dp,
                        if (state.skipWarningForThisGame) LauncherColors.AccentAmber.copy(alpha = 0.6f) else theme.glassBorder,
                        RoundedCornerShape(10.dp)
                    )
                    .consoleClickable(onClick = onToggleSkipForGame)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("non_ra_warning_skip_toggle"),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (state.skipWarningForThisGame) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = "Skip warning for this game",
                    tint = if (state.skipWarningForThisGame) LauncherColors.AccentAmber else LauncherColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Don't warn again for ${state.game.displayTitle}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                actions.forEachIndexed { idx, action ->
                    val focused = idx == safeFocus
                    val recName = state.recommendedRaProfile?.displayName ?: "Recommended RA Emulator"
                    val label: String
                    val icon: ImageVector?
                    val accentColor: Color
                    val onClick: () -> Unit
                    when (action) {
                        NonRaWarningAction.SWITCH_AND_PLAY -> {
                            label = "Switch to $recName & Play"
                            icon = Icons.Rounded.SwapHoriz
                            accentColor = LauncherColors.StatusGreen
                            onClick = onSwitchAndPlay
                        }
                        NonRaWarningAction.GET_RECOMMENDED -> {
                            label = "Get $recName"
                            icon = Icons.Rounded.CloudDownload
                            accentColor = LauncherColors.FocusCyan
                            onClick = onGetRecommended
                        }
                        NonRaWarningAction.PLAY_ANYWAY -> {
                            label = "Play Anyway"
                            icon = Icons.Rounded.PlayArrow
                            accentColor = LauncherColors.AccentAmber
                            onClick = onPlayAnyway
                        }
                        NonRaWarningAction.CANCEL -> {
                            label = "Cancel"
                            icon = null
                            accentColor = LauncherColors.TextSecondary
                            onClick = onCancel
                        }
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
                            .testTag("non_ra_warning_action_${action.name.lowercase()}"),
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
