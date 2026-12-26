package com.kvn92.androidfrontend.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.R
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.ui.components.ConsoleActionPillButton
import com.kvn92.androidfrontend.ui.components.ConsolePlateShapes
import com.kvn92.androidfrontend.ui.components.ConsoleDarkTextField
import com.kvn92.androidfrontend.ui.components.ConsoleScrollStateScrollbar
import com.kvn92.androidfrontend.ui.components.StylizedPageTitle
import com.kvn92.androidfrontend.ui.components.consoleClickable
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardInputMode
import com.kvn92.androidfrontend.viewmodel.CredentialFormNavigator
import com.kvn92.androidfrontend.viewmodel.CredentialFormSlot
import kotlinx.coroutines.flow.SharedFlow

data class CredentialFieldSpec(
    val label: String,
    val placeholder: String,
    val icon: ImageVector,
    val initialValue: String,
    val isSecret: Boolean = false,
    val keyboardMode: ConsoleKeyboardInputMode = if (isSecret) {
        ConsoleKeyboardInputMode.SECRET_TOKEN
    } else {
        ConsoleKeyboardInputMode.GENERAL
    }
)

/**
 * Shared full-screen 40% illustration / 60% obsidian glass credential page used for
 * RomM, RetroAchievements, ScreenScraper, and SteamGridDB inside Settings.
 */
@Composable
fun IllustratedCredentialFullScreenPage(
    pageTitle: String,
    @DrawableRes illustrationResId: Int,
    illustrationContentDescription: String,
    serviceBadge: String,
    artHeadline: String,
    artTagline: String,
    formSubtitle: String,
    fields: List<CredentialFieldSpec>,
    setupHint: String,
    saveButtonLabel: String,
    hasInitialCredentials: Boolean,
    testTagPrefix: String,
    subPageCommands: SharedFlow<ControllerCommand>,
    onSave: (List<String>) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {},
    onHapticBoundary: () -> Unit = {}
) {
    BackHandler(onBack = onDismiss)

    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val panelBg = if (isOled) Color(0xFF000000) else theme.background.copy(alpha = 0.98f)
    val cardBg = if (isOled) Color(0xFF07090E) else theme.glassSurfaceStrong.copy(alpha = 0.92f)
    val previewPainter = if (LocalInspectionMode.current) painterResource(illustrationResId) else null
    val buttonTextColor = if (accent.luminance() > 0.45f) Color(0xFF0A0D12) else Color.White

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequesters = remember(fields.size) { List(fields.size) { FocusRequester() } }
    val keyboardPulses = remember(fields.size) {
        mutableStateListOf<Long>().apply {
            repeat(fields.size) { add(0L) }
        }
    }
    val maskedIndices = remember(fields) {
        fields.mapIndexedNotNull { idx, spec -> if (spec.isSecret) idx else null }.toSet()
    }
    val values = remember(fields) {
        mutableStateListOf<String>().apply {
            fields.forEach { add(it.initialValue) }
        }
    }
    val revealed = remember(fields) {
        mutableStateListOf<Boolean>().apply {
            repeat(fields.size) { add(false) }
        }
    }

    var focusedSlot by remember { mutableStateOf<CredentialFormSlot>(CredentialFormSlot.Field(0)) }

    fun submitSave() {
        focusManager.clearFocus()
        keyboardController?.hide()
        onHapticConfirm()
        onSave(values.toList())
    }

    fun submitClear() {
        focusManager.clearFocus()
        keyboardController?.hide()
        onHapticConfirm()
        onClear()
    }

    LaunchedEffect(subPageCommands, fields.size, hasInitialCredentials) {
        subPageCommands.collect { command ->
            val step = CredentialFormNavigator.step(
                current = focusedSlot,
                command = command,
                fieldCount = fields.size,
                maskedFieldIndices = maskedIndices,
                hasClear = hasInitialCredentials
            )
            val activated = step.activatedSlot
            if (activated != null) {
                when (activated) {
                    is CredentialFormSlot.Field -> {
                        onHapticConfirm()
                        if (activated.index in keyboardPulses.indices) {
                            keyboardPulses[activated.index] = keyboardPulses[activated.index] + 1L
                        }
                    }
                    is CredentialFormSlot.EyeToggle -> {
                        if (activated.index in revealed.indices) {
                            revealed[activated.index] = !revealed[activated.index]
                            onHapticConfirm()
                        }
                    }
                    CredentialFormSlot.ClearButton -> submitClear()
                    CredentialFormSlot.SaveButton -> submitSave()
                }
            } else if (step.nextSlot != focusedSlot) {
                focusManager.clearFocus()
                keyboardController?.hide()
                focusedSlot = step.nextSlot
                onHapticTick()
            } else if (step.hitBoundary) {
                onHapticBoundary()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(panelBg)
            .testTag("${testTagPrefix}_fullscreen_config_page")
    ) {
        // Unified 26sp Header + Back Pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)
        ) {
            StylizedPageTitle(
                title = pageTitle,
                accentColor = accent,
                trailing = {
                    ConsoleActionPillButton(
                        label = "Back",
                        accentColor = accent,
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${testTagPrefix}_config_back_button")
                    )
                }
            )
        }

        // 40% Illustration Left / 60% Credential Card Right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            // Left 40%: Bespoke Dark Neon Illustration
            BoxWithConstraints(
                modifier = Modifier
                    .weight(0.40f)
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

                // Soft right-edge feather blending into obsidian background
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.56f to Color.Transparent,
                                    0.86f to panelBg.copy(alpha = 0.65f),
                                    1.0f to panelBg
                                )
                            )
                        )
                )

                // Bottom gradient scrim for crisp badge & headline legibility
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.50f to Color.Transparent,
                                    0.82f to Color(0xCC04060A),
                                    1.0f to Color(0xF204060A)
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(ConsolePlateShapes.Badge)
                            .background(accent.copy(alpha = 0.22f))
                            .border(1.dp, accent.copy(alpha = 0.72f), ConsolePlateShapes.Badge)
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
                            color = accent
                        )
                    }
                    Text(
                        text = artHeadline,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontSize = 18.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = LauncherColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = artTagline,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.5.sp,
                            lineHeight = 15.5.sp
                        ),
                        color = LauncherColors.TextSecondary.copy(alpha = 0.90f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Right 60%: Centered Scrollable Obsidian Credential Form Card
            val formScrollState = rememberScrollState()
            Box(
                modifier = Modifier
                    .weight(0.60f)
                    .fillMaxHeight()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 500.dp)
                        .verticalScroll(formScrollState)
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardBg)
                        .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 22.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = formSubtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = LauncherColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    fields.forEachIndexed { idx, spec ->
                        val isFieldFocused = focusedSlot == CredentialFormSlot.Field(idx)
                        val isEyeFocused = focusedSlot == CredentialFormSlot.EyeToggle(idx)
                        val isSecretRevealed = revealed.getOrElse(idx) { false }
                        val isLastField = idx == fields.lastIndex

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = spec.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.9.sp
                                ),
                                color = if (isFieldFocused || isEyeFocused) Color.White else accent
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ConsoleDarkTextField(
                                    value = values.getOrElse(idx) { "" },
                                    onValueChange = { if (idx in values.indices) values[idx] = it },
                                    placeholder = spec.placeholder,
                                    keyboardTitle = spec.label,
                                    keyboardMode = spec.keyboardMode,
                                    accentColor = accent,
                                    controllerFocused = isFieldFocused,
                                    openKeyboardPulse = keyboardPulses.getOrElse(idx) { 0L },
                                    focusRequester = focusRequesters[idx],
                                    onInputFocusChanged = { hasFocus ->
                                        if (hasFocus) {
                                            focusedSlot = CredentialFormSlot.Field(idx)
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        imeAction = if (isLastField) ImeAction.Done else ImeAction.Next
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = {
                                            val nextIdx = (idx + 1).coerceAtMost(fields.lastIndex)
                                            focusedSlot = CredentialFormSlot.Field(nextIdx)
                                            if (nextIdx in keyboardPulses.indices) {
                                                keyboardPulses[nextIdx] = keyboardPulses[nextIdx] + 1L
                                            }
                                        },
                                        onDone = {
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            focusedSlot = CredentialFormSlot.SaveButton
                                        }
                                    ),
                                    visualTransformation = if (spec.isSecret && !isSecretRevealed) {
                                        PasswordVisualTransformation()
                                    } else {
                                        VisualTransformation.None
                                    },
                                    leading = {
                                        Icon(
                                            imageVector = spec.icon,
                                            contentDescription = null,
                                            tint = if (isFieldFocused) accent else LauncherColors.TextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    clearable = !spec.isSecret,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("${testTagPrefix}_field_$idx")
                                )

                                if (spec.isSecret) {
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(38.dp)
                                            .clip(ConsolePlateShapes.Control)
                                            .background(
                                                when {
                                                    isEyeFocused -> accent.copy(alpha = 0.24f)
                                                    isOled -> Color(0xFF0C1018)
                                                    else -> theme.backgroundElevated.copy(alpha = 0.92f)
                                                }
                                            )
                                            .border(
                                                width = if (isEyeFocused) 2.dp else 1.dp,
                                                color = when {
                                                    isEyeFocused -> accent
                                                    isSecretRevealed -> accent.copy(alpha = 0.72f)
                                                    else -> theme.glassBorder
                                                },
                                                shape = ConsolePlateShapes.Control
                                            )
                                            .consoleClickable {
                                                focusedSlot = CredentialFormSlot.EyeToggle(idx)
                                                if (idx in revealed.indices) {
                                                    revealed[idx] = !revealed[idx]
                                                }
                                            }
                                            .testTag("${testTagPrefix}_eye_$idx"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isSecretRevealed) {
                                                Icons.Rounded.VisibilityOff
                                            } else {
                                                Icons.Rounded.Visibility
                                            },
                                            contentDescription = if (isSecretRevealed) {
                                                "Hide ${spec.label}"
                                            } else {
                                                "Show ${spec.label}"
                                            },
                                            tint = when {
                                                isEyeFocused -> Color.White
                                                isSecretRevealed -> accent
                                                else -> LauncherColors.TextSecondary
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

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

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hasInitialCredentials) {
                            val clearFocused = focusedSlot == CredentialFormSlot.ClearButton
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(ConsolePlateShapes.Control)
                                    .background(LauncherColors.StatusRed.copy(alpha = if (clearFocused) 0.24f else 0.14f))
                                    .border(
                                        width = if (clearFocused) 2.dp else 1.dp,
                                        color = if (clearFocused) Color.White else LauncherColors.StatusRed.copy(alpha = 0.65f),
                                        shape = ConsolePlateShapes.Control
                                    )
                                    .consoleClickable {
                                        focusedSlot = CredentialFormSlot.ClearButton
                                        submitClear()
                                    }
                                    .padding(horizontal = 18.dp, vertical = 10.dp)
                                    .testTag("${testTagPrefix}_clear_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = LauncherColors.StatusRed
                                )
                            }
                        }

                        val saveFocused = focusedSlot == CredentialFormSlot.SaveButton
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(ConsolePlateShapes.Control)
                                .background(accent)
                                .border(
                                    width = if (saveFocused) 2.5.dp else 0.dp,
                                    color = if (saveFocused) Color.White else Color.Transparent,
                                    shape = ConsolePlateShapes.Control
                                )
                                .consoleClickable {
                                    focusedSlot = CredentialFormSlot.SaveButton
                                    submitSave()
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("${testTagPrefix}_save_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = saveButtonLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.4.sp
                                ),
                                color = buttonTextColor,
                                maxLines = 1
                            )
                        }
                    }
                }
                ConsoleScrollStateScrollbar(
                    state = formScrollState,
                    accentColor = accent,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }
}

@Composable
fun RommConfigFullScreenPage(
    initialUrl: String,
    initialToken: String,
    subPageCommands: SharedFlow<ControllerCommand>,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {},
    onHapticBoundary: () -> Unit = {}
) {
    IllustratedCredentialFullScreenPage(
        pageTitle = "RomM Server & Token",
        illustrationResId = R.drawable.img_romm_login_art_1798170912484,
        illustrationContentDescription = "RomM dark neon cloud vault illustration",
        serviceBadge = "RomM Cloud Vault",
        artHeadline = "Self-Hosted ROM Vault",
        artTagline = "Connect your RomM instance to browse remote platforms, sync offline artwork, and queue downloads.",
        formSubtitle = "Enter your RomM server URL and read-only client API token.",
        fields = listOf(
            CredentialFieldSpec(
                label = "Server URL",
                placeholder = "https://romm.example.com",
                icon = Icons.Rounded.Cloud,
                initialValue = initialUrl,
                isSecret = false,
                keyboardMode = ConsoleKeyboardInputMode.SERVER_URL
            ),
            CredentialFieldSpec(
                label = "Client API Token",
                placeholder = "Paste your read-only RomM token",
                icon = Icons.Rounded.Key,
                initialValue = initialToken,
                isSecret = true,
                keyboardMode = ConsoleKeyboardInputMode.SECRET_TOKEN
            )
        ),
        setupHint = "Tip: Create a read-only token inside RomM → Settings → API Tokens.",
        saveButtonLabel = "Test & Save",
        hasInitialCredentials = initialUrl.isNotBlank() || initialToken.isNotBlank(),
        testTagPrefix = "settings_romm",
        subPageCommands = subPageCommands,
        onSave = { vals -> onSave(vals.getOrElse(0) { "" }, vals.getOrElse(1) { "" }) },
        onClear = { onSave("", "") },
        onDismiss = onDismiss,
        onHapticTick = onHapticTick,
        onHapticConfirm = onHapticConfirm,
        onHapticBoundary = onHapticBoundary
    )
}

@Composable
fun RetroAchievementsConfigFullScreenPage(
    initialUsername: String,
    initialApiKey: String,
    subPageCommands: SharedFlow<ControllerCommand>,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {},
    onHapticBoundary: () -> Unit = {}
) {
    IllustratedCredentialFullScreenPage(
        pageTitle = "RetroAchievements Account",
        illustrationResId = R.drawable.img_ra_login_art_1798170912804,
        illustrationContentDescription = "RetroAchievements neon trophy hall illustration",
        serviceBadge = "RetroAchievements",
        artHeadline = "Trophy Hall & Mastery",
        artTagline = "Track hardcore unlocks, completion progress, and game checklists directly inside your console frontend.",
        formSubtitle = "Sign in with your RetroAchievements username and Web API key.",
        fields = listOf(
            CredentialFieldSpec(
                label = "Username",
                placeholder = "Your RetroAchievements handle",
                icon = Icons.Rounded.Person,
                initialValue = initialUsername,
                isSecret = false,
                keyboardMode = ConsoleKeyboardInputMode.USERNAME
            ),
            CredentialFieldSpec(
                label = "Web API Key",
                placeholder = "Paste your RA Web API key",
                icon = Icons.Rounded.Key,
                initialValue = initialApiKey,
                isSecret = true,
                keyboardMode = ConsoleKeyboardInputMode.SECRET_TOKEN
            )
        ),
        setupHint = "Find your key at retroachievements.org → Settings → Keys → Web API Key.",
        saveButtonLabel = "Save & Sync",
        hasInitialCredentials = initialUsername.isNotBlank() || initialApiKey.isNotBlank(),
        testTagPrefix = "settings_ra",
        subPageCommands = subPageCommands,
        onSave = { vals -> onSave(vals.getOrElse(0) { "" }, vals.getOrElse(1) { "" }) },
        onClear = { onSave("", "") },
        onDismiss = onDismiss,
        onHapticTick = onHapticTick,
        onHapticConfirm = onHapticConfirm,
        onHapticBoundary = onHapticBoundary
    )
}

@Composable
fun ScreenScraperFullScreenPage(
    initialUsername: String,
    initialPassword: String,
    initialDevId: String,
    initialDevPassword: String,
    subPageCommands: SharedFlow<ControllerCommand>,
    onSave: (String, String, String, String) -> Unit,
    onDismiss: () -> Unit,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {},
    onHapticBoundary: () -> Unit = {}
) {
    IllustratedCredentialFullScreenPage(
        pageTitle = "ScreenScraper Account",
        illustrationResId = R.drawable.img_screenscraper_art_1798211574472,
        illustrationContentDescription = "ScreenScraper dark neon box art archive illustration",
        serviceBadge = "ScreenScraper.fr",
        artHeadline = "Retro Box Art & Metadata",
        artTagline = "Primary metadata source for high-resolution 2D/3D box art, screenshots, clear logos, and game synopses.",
        formSubtitle = "Enter your ScreenScraper member credentials and developer API pair.",
        fields = listOf(
            CredentialFieldSpec(
                label = "Username",
                placeholder = "ScreenScraper username",
                icon = Icons.Rounded.Person,
                initialValue = initialUsername,
                isSecret = false,
                keyboardMode = ConsoleKeyboardInputMode.USERNAME
            ),
            CredentialFieldSpec(
                label = "Password",
                placeholder = "ScreenScraper password",
                icon = Icons.Rounded.Lock,
                initialValue = initialPassword,
                isSecret = true,
                keyboardMode = ConsoleKeyboardInputMode.SECRET_TOKEN
            ),
            CredentialFieldSpec(
                label = "Developer ID",
                placeholder = "devid (from ScreenScraper API)",
                icon = Icons.Rounded.Code,
                initialValue = initialDevId,
                isSecret = false,
                keyboardMode = ConsoleKeyboardInputMode.USERNAME
            ),
            CredentialFieldSpec(
                label = "Developer Password",
                placeholder = "devpassword",
                icon = Icons.Rounded.Badge,
                initialValue = initialDevPassword,
                isSecret = true,
                keyboardMode = ConsoleKeyboardInputMode.SECRET_TOKEN
            )
        ),
        setupHint = "Credentials stay stored locally on-device for direct HTTPS queries to ScreenScraper.fr.",
        saveButtonLabel = "Save Account",
        hasInitialCredentials = initialUsername.isNotBlank() || initialDevId.isNotBlank(),
        testTagPrefix = "settings_screenscraper",
        subPageCommands = subPageCommands,
        onSave = { vals ->
            onSave(
                vals.getOrElse(0) { "" },
                vals.getOrElse(1) { "" },
                vals.getOrElse(2) { "" },
                vals.getOrElse(3) { "" }
            )
        },
        onClear = { onSave("", "", "", "") },
        onDismiss = onDismiss,
        onHapticTick = onHapticTick,
        onHapticConfirm = onHapticConfirm,
        onHapticBoundary = onHapticBoundary
    )
}

@Composable
fun SteamGridDbFullScreenPage(
    initialKey: String,
    subPageCommands: SharedFlow<ControllerCommand>,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {},
    onHapticBoundary: () -> Unit = {}
) {
    IllustratedCredentialFullScreenPage(
        pageTitle = "SteamGridDB API Key",
        illustrationResId = R.drawable.img_steamgriddb_art_1798211573440,
        illustrationContentDescription = "SteamGridDB dark neon hero banner gallery illustration",
        serviceBadge = "SteamGridDB",
        artHeadline = "Widescreen Heroes & Grids",
        artTagline = "Enriches your library with crisp widescreen hero backdrops, transparent logos, and modern box grids.",
        formSubtitle = "Paste your personal SteamGridDB API key to unlock automatic hero banner enrichment.",
        fields = listOf(
            CredentialFieldSpec(
                label = "SteamGridDB API Key",
                placeholder = "Paste your API key from steamgriddb.com",
                icon = Icons.Rounded.Key,
                initialValue = initialKey,
                isSecret = true,
                keyboardMode = ConsoleKeyboardInputMode.SECRET_TOKEN
            )
        ),
        setupHint = "Generate a free personal API key at steamgriddb.com/profile/preferences/api.",
        saveButtonLabel = "Save Key",
        hasInitialCredentials = initialKey.isNotBlank(),
        testTagPrefix = "settings_steamgriddb",
        subPageCommands = subPageCommands,
        onSave = { vals -> onSave(vals.getOrElse(0) { "" }) },
        onClear = { onSave("") },
        onDismiss = onDismiss,
        onHapticTick = onHapticTick,
        onHapticConfirm = onHapticConfirm,
        onHapticBoundary = onHapticBoundary
    )
}
