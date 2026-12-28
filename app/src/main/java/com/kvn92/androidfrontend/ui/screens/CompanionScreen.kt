package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Wifi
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.core.shizuku.TrackedEmulatorSession
import com.kvn92.androidfrontend.data.model.AnimatedBackgroundStyle
import com.kvn92.androidfrontend.ui.components.AtmosphericBackdrop
import com.kvn92.androidfrontend.ui.components.ConsolePlateShapes
import com.kvn92.androidfrontend.ui.components.consoleClickable
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.viewmodel.CompanionUiState
import kotlinx.coroutines.delay

/**
 * Minimal Companion canvas shown on Screen 2 (and simulated portrait bottom screen):
 * - Matching theme + user-selected Animated Background (pure black on OLED Pitch Black).
 * - Quiet top status bar with Wi-Fi, Bluetooth, battery, and clock.
 * - Solid black sleep/dim curtain during games (tap anywhere to wake).
 * - Optional low-glare Live Emulator Strip at bottom ONLY when Shizuku is active and an emulator
 *   is genuinely running (two-tap confirm guard prevents accidental thumb taps).
 */
@Composable
fun CompanionScreen(
    uiState: CompanionUiState,
    animatedBackground: AnimatedBackgroundStyle = AnimatedBackgroundStyle.THEME_DEFAULT,
    onWakeCompanion: () -> Unit = {},
    onSleepCompanion: () -> Unit = {},
    onCloseRunningEmulator: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val status = uiState.systemStatus
    val platformStyle = ConsolePlatformPalette.forHub(uiState.activeHub)
    val accent = platformStyle.primaryAccent

    if (uiState.isCompanionSleeping) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black)
                .consoleClickable(onClick = onWakeCompanion)
                .testTag("companion_sleep_curtain")
        )
        return
    }

    val batteryColor = when {
        status.isCharging -> LauncherColors.StatusGreen
        status.batteryPercent <= 15 -> LauncherColors.StatusRed
        status.batteryPercent <= 30 -> LauncherColors.AccentAmber
        else -> LauncherColors.TextPrimary.copy(alpha = 0.85f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("companion_blank_canvas")
    ) {
        // Static theme canvas on Screen 2 (zero secondary animation loop on dual-screen handhelds).
        AtmosphericBackdrop(
            artUrl = null,
            platformStyle = platformStyle,
            wallpaperUrl = null,
            animatedBackground = AnimatedBackgroundStyle.OFF,
            pauseAnimation = true,
            modifier = Modifier.fillMaxSize()
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("companion_minimal_vitals_bar"),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Wifi,
                    contentDescription = "Wi-Fi",
                    tint = if (status.isWifiConnected) accent else LauncherColors.TextMuted.copy(alpha = 0.45f),
                    modifier = Modifier.size(15.dp)
                )
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Bluetooth,
                        contentDescription = "Bluetooth",
                        tint = if (status.isBluetoothEnabled) LauncherColors.FocusCyan else LauncherColors.TextMuted.copy(alpha = 0.45f),
                        modifier = Modifier.size(15.dp)
                    )
                    if (status.isBluetoothEnabled) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(4.5.dp)
                                .clip(CircleShape)
                                .background(LauncherColors.StatusGreen)
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (status.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        contentDescription = "Battery",
                        tint = batteryColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${status.batteryPercent}%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = batteryColor,
                        maxLines = 1
                    )
                }
                Text(
                    text = status.clockText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = LauncherColors.TextPrimary.copy(alpha = 0.88f),
                    maxLines = 1
                )
            }
        }

        // Only appears when Shizuku is active AND an emulator is live (zero clutter for non-Shizuku users).
        val runningSession = uiState.activeRunningEmulator
        if (uiState.canManualCloseEmulator && runningSession != null) {
            CompanionLiveEmulatorStrip(
                session = runningSession,
                accent = accent,
                onConfirmClose = onCloseRunningEmulator,
                onSleep = onSleepCompanion,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            )
        }
    }
}

@Composable
private fun CompanionLiveEmulatorStrip(
    session: TrackedEmulatorSession,
    accent: Color,
    onConfirmClose: () -> Unit,
    onSleep: () -> Unit,
    modifier: Modifier = Modifier
) {
    var armedClose by remember(session.packageName, session.launchedAtMs) { mutableStateOf(false) }
    var armedSecondsLeft by remember(session.packageName, session.launchedAtMs) { mutableIntStateOf(0) }

    LaunchedEffect(armedClose) {
        if (!armedClose) return@LaunchedEffect
        for (sec in 4 downTo 1) {
            armedSecondsLeft = sec
            delay(1_000L)
        }
        armedClose = false
        armedSecondsLeft = 0
    }

    val closeTint = if (armedClose) LauncherColors.StatusRed else LauncherColors.AccentAmber
    val closeBg = if (armedClose) LauncherColors.StatusRed.copy(alpha = 0.24f) else LauncherColors.Surface.copy(alpha = 0.92f)

    Row(
        modifier = modifier
            .clip(ConsolePlateShapes.Banner)
            .background(LauncherColors.BackgroundElevated.copy(alpha = 0.92f))
            .border(1.dp, accent.copy(alpha = 0.45f), ConsolePlateShapes.Banner)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("companion_live_emulator_strip"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(LauncherColors.StatusGreen)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = session.gameTitle,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = LauncherColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${session.displayName} • LIVE",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 10.5.sp
                ),
                color = LauncherColors.StatusGreen,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Two-tap guard prevents accidental thumb bumps on the bottom touch screen.
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(ConsolePlateShapes.Chip)
                .background(closeBg)
                .border(1.2.dp, closeTint.copy(alpha = 0.85f), ConsolePlateShapes.Chip)
                .consoleClickable {
                    if (armedClose) {
                        armedClose = false
                        onConfirmClose()
                    } else {
                        armedClose = true
                    }
                }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("companion_close_emulator_button"),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = "Close Emulator",
                tint = closeTint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (armedClose) "Tap Again (${armedSecondsLeft}s)" else "Close Emulator",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = closeTint,
                maxLines = 1
            )
        }

        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(ConsolePlateShapes.Chip)
                .background(LauncherColors.Surface.copy(alpha = 0.82f))
                .border(1.dp, LauncherColors.TextMuted.copy(alpha = 0.35f), ConsolePlateShapes.Chip)
                .consoleClickable(onClick = onSleep)
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .testTag("companion_sleep_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Bedtime,
                contentDescription = "Sleep Companion Screen",
                tint = LauncherColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
