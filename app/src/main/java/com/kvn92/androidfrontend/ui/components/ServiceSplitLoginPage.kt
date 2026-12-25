package com.kvn92.androidfrontend.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme

/**
 * Full-viewport 50/50 split login experience for signed-out cloud services (RomM & RetroAchievements).
 * Left 50%: dark neon console illustration with soft obsidian vignette + service identity badge.
 * Right 50%: modern glass login card with live inputs, masked secret eye toggle, setup hint, and Connect CTA.
 */
@Composable
fun ServiceSplitLoginPage(
    @DrawableRes illustrationResId: Int,
    illustrationContentDescription: String,
    serviceBadge: String,
    artHeadline: String,
    artTagline: String,
    formTitle: String,
    formSubtitle: String,
    primaryFieldLabel: String,
    primaryFieldPlaceholder: String,
    primaryFieldIcon: ImageVector,
    initialPrimaryValue: String,
    secretFieldLabel: String,
    secretFieldPlaceholder: String,
    secretFieldIcon: ImageVector,
    setupHint: String,
    connectButtonLabel: String,
    accentColor: Color,
    isBusy: Boolean,
    statusError: String?,
    testTagPrefix: String,
    onConnect: (primaryValue: String, secretValue: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val panelBg = if (isOled) Color(0xFF000000) else theme.background.copy(alpha = 0.96f)
    val cardBg = if (isOled) Color(0xFF07090E) else theme.glassSurfaceStrong.copy(alpha = 0.92f)
    val previewPainter = if (LocalInspectionMode.current) painterResource(illustrationResId) else null

    var primaryValue by remember(initialPrimaryValue) { mutableStateOf(initialPrimaryValue) }
    var secretValue by remember { mutableStateOf("") }
    var secretVisible by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val activeError = validationError ?: statusError?.takeIf { it.isNotBlank() }
    val buttonTextColor = if (accentColor.luminance() > 0.45f) Color(0xFF0A0D12) else Color.White

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(panelBg)
            .testTag("${testTagPrefix}_split_login_page")
    ) {
        // Left 50%: Full-bleed dark neon illustration with soft obsidian edge blending
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            AsyncImage(
                model = illustrationResId,
                contentDescription = illustrationContentDescription,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(maxWidth)
                    .height(maxHeight)
            )

            // Soft right-edge feather blending seamlessly into the obsidian login column
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.58f to Color.Transparent,
                                0.86f to panelBg.copy(alpha = 0.65f),
                                1.0f to panelBg
                            )
                        )
                    )
            )

            // Bottom gradient scrim for crisp identity overlay legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.55f to Color.Transparent,
                                0.84f to Color(0xCC04060A),
                                1.0f to Color(0xF004060A)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(accentColor.copy(alpha = 0.22f))
                        .border(1.dp, accentColor.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = serviceBadge.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.1.sp
                        ),
                        color = accentColor
                    )
                }
                Text(
                    text = artHeadline,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = artTagline,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    ),
                    color = LauncherColors.TextSecondary.copy(alpha = 0.90f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Right 50%: Sleek modern inline obsidian login card fitting cleanly inside the viewport
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(horizontal = 22.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 390.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(1.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(20.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(accentColor)
                        )
                        Text(
                            text = formTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = LauncherColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = formSubtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = LauncherColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Field 1: Server URL or Username
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = primaryFieldLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp
                        ),
                        color = accentColor
                    )
                    ConsoleDarkTextField(
                        value = primaryValue,
                        onValueChange = {
                            primaryValue = it
                            if (validationError != null) validationError = null
                        },
                        placeholder = primaryFieldPlaceholder,
                        accentColor = accentColor,
                        leading = {
                            Icon(
                                imageVector = primaryFieldIcon,
                                contentDescription = null,
                                tint = LauncherColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        clearable = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTagPrefix}_primary_input")
                    )
                }

                // Field 2: Masked Token / Web API Key with Show/Hide Eye Toggle
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = secretFieldLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp
                        ),
                        color = accentColor
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ConsoleDarkTextField(
                            value = secretValue,
                            onValueChange = {
                                secretValue = it
                                if (validationError != null) validationError = null
                            },
                            placeholder = secretFieldPlaceholder,
                            accentColor = accentColor,
                            visualTransformation = if (secretVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            leading = {
                                Icon(
                                    imageVector = secretFieldIcon,
                                    contentDescription = null,
                                    tint = LauncherColors.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("${testTagPrefix}_secret_input")
                        )

                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isOled) Color(0xFF0C1018)
                                    else theme.backgroundElevated.copy(alpha = 0.92f)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (secretVisible) accentColor.copy(alpha = 0.72f) else theme.glassBorder,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .consoleClickable { secretVisible = !secretVisible }
                                .testTag("${testTagPrefix}_toggle_secret_visibility"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (secretVisible) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = if (secretVisible) {
                                    "Hide $secretFieldLabel"
                                } else {
                                    "Show $secretFieldLabel"
                                },
                                tint = if (secretVisible) accentColor else LauncherColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Short Setup Hint
                Text(
                    text = setupHint,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 14.5.sp
                    ),
                    color = LauncherColors.TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // Inline Validation / Connection Error
                if (activeError != null) {
                    Text(
                        text = activeError,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = LauncherColors.AccentAmber,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Primary Connect CTA
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isBusy) accentColor.copy(alpha = 0.70f) else accentColor)
                        .consoleClickable(enabled = !isBusy) {
                            val cleanPrimary = primaryValue.trim()
                            val cleanSecret = secretValue.trim()
                            when {
                                cleanPrimary.isEmpty() -> {
                                    validationError = "Please enter your $primaryFieldLabel."
                                }
                                cleanSecret.isEmpty() -> {
                                    validationError = "Please enter your $secretFieldLabel."
                                }
                                else -> {
                                    validationError = null
                                    onConnect(cleanPrimary, cleanSecret)
                                }
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("${testTagPrefix}_connect_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isBusy) {
                            ConsolePulsingLoader(accentColor = buttonTextColor, compact = true)
                        }
                        Text(
                            text = if (isBusy) "Connecting..." else connectButtonLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp
                            ),
                            color = buttonTextColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
