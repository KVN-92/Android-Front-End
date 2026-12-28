package com.kvn92.androidfrontend.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.core.system.EmulatorOptimizationMode
import com.kvn92.androidfrontend.core.system.EmulatorPresetCatalog
import com.kvn92.androidfrontend.data.model.EmulatorProfile
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.RaHashVerificationStatus
import com.kvn92.androidfrontend.ui.theme.LauncherColors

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
 * Sculpted OLED Glass modal warning fired ONLY in Optimize: RA mode when launching
 * an RA-supported game with a non-RA emulator/core. Supports direct A/X/Y/B shortcuts.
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
    val actions = state.availableActions
    val safeFocus = state.focusedActionIndex.coerceIn(0, actions.lastIndex)
    val artUrl = state.game.boxArtUrl ?: state.game.heroArtUrl

    BackHandler(enabled = true) { onCancel() }

    ConsoleModalFrame(
        title = "RetroAchievements Unsupported",
        subtitle = "${state.game.displayTitle}  •  ${state.currentEmulatorName}",
        accentColor = LauncherColors.AccentAmber,
        onDismiss = onCancel,
        maxWidth = 540.dp,
        maxHeight = 460.dp,
        modifier = modifier.testTag("non_ra_launch_warning_dialog"),
        headerThumbnail = {
            Box(
                modifier = Modifier
                    .width(46.dp)
                    .height(60.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(LauncherColors.AccentAmber.copy(alpha = 0.14f))
                    .border(1.dp, LauncherColors.AccentAmber.copy(alpha = 0.55f), RoundedCornerShape(7.dp)),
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
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = "RetroAchievements Warning",
                        tint = LauncherColors.AccentAmber,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    ) {
        Text(
            text = "${state.currentEmulatorName} does not unlock RetroAchievements for this system. Switch to the recommended RA emulator or continue anyway.",
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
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

        // Per-game "Don't warn again" toggle row with direct Y glyph shortcut
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF0A0E16))
                .border(
                    1.dp,
                    if (state.skipWarningForThisGame) LauncherColors.AccentAmber.copy(alpha = 0.65f) else LauncherColors.TextPrimary.copy(alpha = 0.14f),
                    RoundedCornerShape(8.dp)
                )
                .consoleClickable(onClick = onToggleSkipForGame)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("non_ra_warning_skip_toggle"),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ControllerGlyph(
                button = "Y",
                tint = LauncherColors.AccentAmber,
                scale = 0.85f
            )
            Icon(
                imageVector = if (state.skipWarningForThisGame) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                contentDescription = "Skip warning for this game",
                tint = if (state.skipWarningForThisGame) LauncherColors.AccentAmber else LauncherColors.TextSecondary,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = "Don't warn again for ${state.game.displayTitle}",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = LauncherColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            actions.forEachIndexed { idx, action ->
                val focused = idx == safeFocus
                val recName = state.recommendedRaProfile?.displayName ?: "Recommended RA Emulator"
                val glyph: String
                val label: String
                val icon: androidx.compose.ui.graphics.vector.ImageVector?
                val accentColor: Color
                val onClick: () -> Unit
                when (action) {
                    NonRaWarningAction.SWITCH_AND_PLAY -> {
                        glyph = "A"
                        label = "Switch to $recName & Play"
                        icon = Icons.Rounded.SwapHoriz
                        accentColor = LauncherColors.StatusGreen
                        onClick = onSwitchAndPlay
                    }
                    NonRaWarningAction.GET_RECOMMENDED -> {
                        glyph = "A"
                        label = "Get $recName"
                        icon = Icons.Rounded.CloudDownload
                        accentColor = LauncherColors.FocusCyan
                        onClick = onGetRecommended
                    }
                    NonRaWarningAction.PLAY_ANYWAY -> {
                        glyph = "X"
                        label = "Play Anyway"
                        icon = Icons.Rounded.PlayArrow
                        accentColor = LauncherColors.AccentAmber
                        onClick = onPlayAnyway
                    }
                    NonRaWarningAction.CANCEL -> {
                        glyph = "B"
                        label = "Cancel"
                        icon = null
                        accentColor = LauncherColors.TextSecondary
                        onClick = onCancel
                    }
                }

                ConsoleModalActionButton(
                    glyphButton = glyph,
                    label = label,
                    icon = icon,
                    accentColor = accentColor,
                    focused = focused,
                    onClick = onClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("non_ra_warning_action_${action.name.lowercase()}")
                )
            }
        }
    }
}
