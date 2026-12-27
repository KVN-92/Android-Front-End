package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.data.model.AnimatedBackgroundStyle
import com.kvn92.androidfrontend.ui.components.AtmosphericBackdrop
import com.kvn92.androidfrontend.ui.components.consoleClickable
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.viewmodel.CompanionUiState

/**
 * Minimal blank Companion canvas shown on Screen 2 (and simulated portrait bottom screen)
 * while the full Companion desk awaits revamp:
 * - Matching theme + user-selected Animated Background (pure black on OLED Pitch Black).
 * - Quiet top status bar with Wi-Fi, Bluetooth, battery, and clock.
 * - Solid black sleep/dim curtain during games (tap anywhere to wake).
 */
@Composable
fun CompanionScreen(
    uiState: CompanionUiState,
    animatedBackground: AnimatedBackgroundStyle = AnimatedBackgroundStyle.THEME_DEFAULT,
    onWakeCompanion: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val status = uiState.systemStatus
    val platformStyle = uiState.syncedConsoleId?.let { ConsolePlatformPalette.forConsoleId(it) }
        ?: ConsolePlatformPalette.forHub(uiState.activeHub)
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
        AtmosphericBackdrop(
            artUrl = null,
            platformStyle = platformStyle,
            wallpaperUrl = null,
            animatedBackground = animatedBackground,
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
    }
}
