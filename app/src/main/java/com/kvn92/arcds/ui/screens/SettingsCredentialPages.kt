package com.kvn92.arcds.ui.screens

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.kvn92.arcds.R
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.ui.components.ConsoleActionPillButton
import com.kvn92.arcds.ui.components.ConsolePlateShapes
import com.kvn92.arcds.ui.components.ConsoleDarkTextField
import com.kvn92.arcds.ui.components.ConsoleScrollStateScrollbar
import com.kvn92.arcds.ui.components.LocalConsoleKeyboard
import com.kvn92.arcds.ui.components.StylizedPageTitle
import com.kvn92.arcds.ui.components.consoleClickable
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
import com.kvn92.arcds.viewmodel.ConsoleKeyboardInputMode
import com.kvn92.arcds.viewmodel.CredentialFormNavigator
import com.kvn92.arcds.viewmodel.CredentialFormSlot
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
    onHapticBoundary: () -> Unit = {},
    isBusy: Boolean = false,
    statusError: String? = null,
    failedFieldIndices: Set<Int> = emptySet(),
    errorFocusFieldIndex: Int? = null,
    errorPulse: Long = 0L
) {
    val localConsoleKeyboard = LocalConsoleKeyboard.current
    val isConsoleKbOpen = localConsoleKeyboard?.state?.collectAsState()?.value?.isOpen == true
    val isNativeImeOpen = localConsoleKeyboard?.isNativeImeOpen?.collectAsState()?.value == true
    BackHandler(enabled = !isConsoleKbOpen && !isNativeImeOpen, onBack = onDismiss)

    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val panelBg = theme.pageBackground
    val cardBg = theme.cardSurfaceStrong
    val previewPainter = if (LocalInspectionMode.current) painterResource(illustrationResId) else null
    val buttonTextColor = theme.onAccentColor(accent)

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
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
    var localFailedIndices by remember(failedFieldIndices, errorPulse) { mutableStateOf(failedFieldIndices) }

    LaunchedEffect(errorPulse) {
        if (errorPulse > 0L && errorFocusFieldIndex != null && errorFocusFieldIndex in fields.indices) {
            focusedSlot = CredentialFormSlot.Field(errorFocusFieldIndex)
        }
    }

    fun submitSave() {
        if (isBusy) return
        focusManager.clearFocus()
        keyboardController?.hide()
        onHapticConfirm()
        onSave(values.toList())
    }

    fun submitClear() {
        if (isBusy) return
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
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = artTagline,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.5.sp,
                            lineHeight = 15.5.sp
                        ),
                        color = Color.White.copy(alpha = 0.86f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Right 60%: Open unboxed credential form (pins near top above Gboard on landscape phones)
            val formScrollState = rememberScrollState()
            val isCredImeVisible = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
            Box(
                modifier = Modifier
                    .weight(0.60f)
                    .fillMaxHeight()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                    .imePadding()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                contentAlignment = if (isCredImeVisible) Alignment.TopCenter else Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 500.dp)
                        .verticalScroll(formScrollState)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = formSubtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = theme.textSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Clip
                    )
                    com.kvn92.arcds.ui.components.ConsoleHairlineDivider()

                    fields.forEachIndexed { idx, spec ->
                        val isFieldFocused = focusedSlot == CredentialFormSlot.Field(idx)
                        val isFieldError = idx in localFailedIndices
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
                                color = when {
                                    isFieldError -> LauncherColors.StatusRed
                                    isFieldFocused || isEyeFocused -> theme.textStrong
                                    else -> accent
                                }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ConsoleDarkTextField(
                                    value = values.getOrElse(idx) { "" },
                                    onValueChange = {
                                        if (idx in values.indices) values[idx] = it
                                        if (idx in localFailedIndices) localFailedIndices = localFailedIndices - idx
                                    },
                                    placeholder = spec.placeholder,
                                    keyboardTitle = spec.label,
                                    keyboardMode = spec.keyboardMode,
                                    accentColor = accent,
                                    controllerFocused = isFieldFocused,
                                    isError = isFieldError,
                                    openKeyboardPulse = keyboardPulses.getOrElse(idx) { 0L },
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
                                            tint = when {
                                                isFieldError -> LauncherColors.StatusRed
                                                isFieldFocused -> accent
                                                else -> theme.textSecondary
                                            },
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
                                                if (isEyeFocused) {
                                                    accent.copy(alpha = if (theme.isLight) 0.16f else 0.24f)
                                                } else {
                                                    theme.subtleFillColor()
                                                }
                                            )
                                            .border(
                                                width = if (isEyeFocused) 2.dp else 1.dp,
                                                color = when {
                                                    isEyeFocused -> accent
                                                    isSecretRevealed -> accent.copy(alpha = 0.72f)
                                                    else -> theme.hairlineBorder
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
                                                isEyeFocused -> theme.textStrong
                                                isSecretRevealed -> accent
                                                else -> theme.textSecondary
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
                        color = theme.textMuted,
                        maxLines = 3,
                        overflow = TextOverflow.Clip
                    )

                    if (!statusError.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ConsolePlateShapes.Control)
                                .background(LauncherColors.StatusRed.copy(alpha = 0.14f))
                                .border(1.dp, LauncherColors.StatusRed.copy(alpha = 0.78f), ConsolePlateShapes.Control)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("${testTagPrefix}_login_error_banner"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = LauncherColors.StatusRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = statusError,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = if (theme.isLight) Color(0xFF991B1B) else Color(0xFFFCA5A5),
                                maxLines = 4,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }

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
                                    .background(LauncherColors.StatusRed.copy(alpha = if (clearFocused) 0.24f else 0.12f))
                                    .border(
                                        width = if (clearFocused) 2.dp else 1.dp,
                                        color = if (clearFocused) theme.textStrong else LauncherColors.StatusRed.copy(alpha = 0.60f),
                                        shape = ConsolePlateShapes.Control
                                    )
                                    .consoleClickable(enabled = !isBusy) {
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
                                .background(if (isBusy) accent.copy(alpha = 0.65f) else accent)
                                .border(
                                    width = if (saveFocused) 2.5.dp else 0.dp,
                                    color = if (saveFocused) theme.textStrong else Color.Transparent,
                                    shape = ConsolePlateShapes.Control
                                )
                                .consoleClickable(enabled = !isBusy) {
                                    focusedSlot = CredentialFormSlot.SaveButton
                                    submitSave()
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("${testTagPrefix}_save_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isBusy) "Verifying..." else saveButtonLabel,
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
fun RommAuthSplitPage(
    initialUrl: String,
    initialUsername: String,
    initialPassword: String,
    initialToken: String,
    initialAuthMode: com.kvn92.arcds.data.model.RommAuthMode,
    testTagPrefix: String,
    onSave: (String, String, String, String, com.kvn92.arcds.data.model.RommAuthMode) -> Unit,
    modifier: Modifier = Modifier,
    pageTitle: String? = null,
    formTitle: String = "Connect to RomM Server",
    saveButtonLabel: String = "Test & Save",
    isBusy: Boolean = false,
    statusError: String? = null,
    subPageCommands: SharedFlow<ControllerCommand>? = null,
    externalFocusedSlot: com.kvn92.arcds.viewmodel.RommLoginSlot? = null,
    externalAuthMode: com.kvn92.arcds.data.model.RommAuthMode? = null,
    externalActivationPulse: Long = 0L,
    externalActivatedSlot: com.kvn92.arcds.viewmodel.RommLoginSlot? = null,
    onFocusSlotChanged: (com.kvn92.arcds.viewmodel.RommLoginSlot) -> Unit = {},
    onAuthModeChanged: (com.kvn92.arcds.data.model.RommAuthMode) -> Unit = {},
    onDismiss: (() -> Unit)? = null,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {},
    onHapticBoundary: () -> Unit = {},
    showDownloadTargetRow: Boolean = false,
    downloadTargetLabel: String = "Internal Storage",
    hasSecondaryRomFolder: Boolean = false,
    onToggleDownloadTarget: () -> Unit = {},
    failedSlots: Set<com.kvn92.arcds.viewmodel.RommLoginSlot> = emptySet(),
    errorFocusSlot: com.kvn92.arcds.viewmodel.RommLoginSlot? = null,
    errorPulse: Long = 0L
) {
    if (onDismiss != null) {
        val localConsoleKeyboard = LocalConsoleKeyboard.current
        val isConsoleKbOpen = localConsoleKeyboard?.state?.collectAsState()?.value?.isOpen == true
        val isNativeImeOpen = localConsoleKeyboard?.isNativeImeOpen?.collectAsState()?.value == true
        BackHandler(enabled = !isConsoleKbOpen && !isNativeImeOpen, onBack = onDismiss)
    }

    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val panelBg = theme.pageBackground
    val cardBg = theme.cardSurfaceStrong
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_romm_login_art_1798170912484)
    } else null
    val buttonTextColor = theme.onAccentColor(accent)

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    var localAuthMode by remember(initialAuthMode) { mutableStateOf(initialAuthMode) }
    val authMode = externalAuthMode ?: localAuthMode

    var localFocusedSlot by remember {
        mutableStateOf(com.kvn92.arcds.viewmodel.RommLoginSlot.SERVER_URL)
    }
    val focusedSlot = externalFocusedSlot ?: localFocusedSlot

    fun setAuthMode(mode: com.kvn92.arcds.data.model.RommAuthMode) {
        localAuthMode = mode
        onAuthModeChanged(mode)
    }

    fun setFocusSlot(slot: com.kvn92.arcds.viewmodel.RommLoginSlot) {
        localFocusedSlot = slot
        onFocusSlotChanged(slot)
    }

    var serverUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    var username by remember(initialUsername) { mutableStateOf(initialUsername) }
    var password by remember(initialPassword) { mutableStateOf(initialPassword) }
    var apiToken by remember(initialToken) { mutableStateOf(initialToken) }
    var secretRevealed by remember { mutableStateOf(false) }
    var localFailedSlots by remember(failedSlots, errorPulse) { mutableStateOf(failedSlots) }

    var urlPulse by remember { mutableStateOf(0L) }
    var userPulse by remember { mutableStateOf(0L) }
    var secretPulse by remember { mutableStateOf(0L) }

    val hasClear = initialUrl.isNotBlank() || initialUsername.isNotBlank() ||
        initialPassword.isNotBlank() || initialToken.isNotBlank()

    LaunchedEffect(errorPulse) {
        if (errorPulse > 0L && errorFocusSlot != null) {
            setFocusSlot(errorFocusSlot)
        }
    }

    fun submitSave() {
        if (isBusy) return
        localFailedSlots = emptySet()
        focusManager.clearFocus()
        keyboardController?.hide()
        onHapticConfirm()
        onSave(serverUrl, username, password, apiToken, authMode)
    }

    fun submitClear() {
        if (isBusy) return
        localFailedSlots = emptySet()
        focusManager.clearFocus()
        keyboardController?.hide()
        onHapticConfirm()
        onSave("", "", "", "", authMode)
    }

    fun handleActivated(slot: com.kvn92.arcds.viewmodel.RommLoginSlot) {
        when (slot) {
            com.kvn92.arcds.viewmodel.RommLoginSlot.TAB_ACCOUNT -> {
                setAuthMode(com.kvn92.arcds.data.model.RommAuthMode.ACCOUNT)
                onHapticConfirm()
            }
            com.kvn92.arcds.viewmodel.RommLoginSlot.TAB_TOKEN -> {
                setAuthMode(com.kvn92.arcds.data.model.RommAuthMode.API_TOKEN)
                onHapticConfirm()
            }
            com.kvn92.arcds.viewmodel.RommLoginSlot.SERVER_URL -> {
                onHapticConfirm()
                urlPulse += 1L
            }
            com.kvn92.arcds.viewmodel.RommLoginSlot.USERNAME -> {
                onHapticConfirm()
                userPulse += 1L
            }
            com.kvn92.arcds.viewmodel.RommLoginSlot.SECRET_FIELD -> {
                onHapticConfirm()
                secretPulse += 1L
            }
            com.kvn92.arcds.viewmodel.RommLoginSlot.SECRET_EYE_TOGGLE -> {
                secretRevealed = !secretRevealed
                onHapticConfirm()
            }
            com.kvn92.arcds.viewmodel.RommLoginSlot.CLEAR_BUTTON -> submitClear()
            com.kvn92.arcds.viewmodel.RommLoginSlot.CONNECT_BUTTON -> submitSave()
        }
    }

    if (subPageCommands != null) {
        val latestFocusedSlot by rememberUpdatedState(focusedSlot)
        val latestAuthMode by rememberUpdatedState(authMode)
        val latestHasClear by rememberUpdatedState(hasClear)
        val latestShowDownloadTarget by rememberUpdatedState(showDownloadTargetRow)
        LaunchedEffect(subPageCommands) {
            subPageCommands.collect { command ->
                if (command == ControllerCommand.ACTION_X && latestShowDownloadTarget) {
                    onToggleDownloadTarget()
                    onHapticConfirm()
                    return@collect
                }
                val currentSlot = latestFocusedSlot
                val currentMode = latestAuthMode
                val currentHasClear = latestHasClear
                val step = com.kvn92.arcds.viewmodel.RommLoginNavigator.step(
                    current = currentSlot,
                    command = command,
                    authMode = currentMode,
                    hasClear = currentHasClear
                )
                step.nextAuthMode?.let { mode ->
                    if (mode != currentMode) {
                        setAuthMode(mode)
                        onHapticTick()
                    }
                }
                if (step.activatedSlot != null) {
                    handleActivated(step.activatedSlot)
                } else if (step.nextSlot != currentSlot) {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                    setFocusSlot(step.nextSlot)
                    onHapticTick()
                } else if (step.hitBoundary && step.nextAuthMode == null) {
                    onHapticBoundary()
                }
            }
        }
    }

    LaunchedEffect(externalActivationPulse) {
        if (externalActivationPulse > 0L && externalActivatedSlot != null) {
            handleActivated(externalActivatedSlot)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(panelBg)
            .testTag("${testTagPrefix}_fullscreen_config_page")
    ) {
        if (pageTitle != null && onDismiss != null) {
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
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(0.40f)
                    .fillMaxHeight()
            ) {
                AsyncImage(
                    model = R.drawable.img_romm_login_art_1798170912484,
                    contentDescription = "RomM dark neon cloud vault illustration",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(maxWidth)
                        .height(maxHeight)
                )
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
                            text = "ROMM CLOUD VAULT",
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
                        text = "Your Self-Hosted ROM Vault",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )
                    Text(
                        text = "Sign in with your RomM account or use an optional read-only API token.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.86f)
                    )
                }
            }

            val formScrollState = rememberScrollState()
            val isRommImeVisible = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
            Box(
                modifier = Modifier
                    .weight(0.60f)
                    .fillMaxHeight()
                    .background(panelBg)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                    .imePadding()
                    .padding(horizontal = 24.dp, vertical = if (isRommImeVisible) 8.dp else 16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 500.dp)
                        .align(if (isRommImeVisible) Alignment.TopCenter else Alignment.Center)
                        .verticalScroll(formScrollState)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = formTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp
                            ),
                            color = theme.textStrong
                        )
                        Text(
                            text = if (authMode == com.kvn92.arcds.data.model.RommAuthMode.ACCOUNT) {
                                "Log in with your RomM username and password."
                            } else {
                                "Optional: authenticate with a read-only client API token."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary
                        )
                    }

                    com.kvn92.arcds.ui.components.ConsoleUnderlineTabStrip(
                        tabs = listOf(
                            com.kvn92.arcds.data.model.RommAuthMode.ACCOUNT.label,
                            com.kvn92.arcds.data.model.RommAuthMode.API_TOKEN.label
                        ),
                        selectedIndex = if (authMode == com.kvn92.arcds.data.model.RommAuthMode.ACCOUNT) 0 else 1,
                        accentColor = accent,
                        onSelect = { idx ->
                            val mode = if (idx == 0) {
                                com.kvn92.arcds.data.model.RommAuthMode.ACCOUNT
                            } else {
                                com.kvn92.arcds.data.model.RommAuthMode.API_TOKEN
                            }
                            val slot = if (idx == 0) {
                                com.kvn92.arcds.viewmodel.RommLoginSlot.TAB_ACCOUNT
                            } else {
                                com.kvn92.arcds.viewmodel.RommLoginSlot.TAB_TOKEN
                            }
                            setFocusSlot(slot)
                            setAuthMode(mode)
                            onHapticConfirm()
                        },
                        prevGlyph = "LB",
                        nextGlyph = "RB"
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val urlError = com.kvn92.arcds.viewmodel.RommLoginSlot.SERVER_URL in localFailedSlots
                        Text(
                            text = "SERVER ADDRESS / IP",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = when {
                                urlError -> LauncherColors.StatusRed
                                focusedSlot == com.kvn92.arcds.viewmodel.RommLoginSlot.SERVER_URL -> accent
                                else -> LauncherColors.TextMuted
                            }
                        )
                        ConsoleDarkTextField(
                            value = serverUrl,
                            onValueChange = {
                                serverUrl = it
                                if (urlError) {
                                    localFailedSlots = localFailedSlots - com.kvn92.arcds.viewmodel.RommLoginSlot.SERVER_URL
                                }
                            },
                            placeholder = "192.168.1.50:8080 or romm.example.com",
                            accentColor = accent,
                            controllerFocused = focusedSlot == com.kvn92.arcds.viewmodel.RommLoginSlot.SERVER_URL,
                            isError = urlError,
                            leading = {
                                Icon(
                                    imageVector = Icons.Rounded.Cloud,
                                    contentDescription = null,
                                    tint = when {
                                        urlError -> LauncherColors.StatusRed
                                        focusedSlot == com.kvn92.arcds.viewmodel.RommLoginSlot.SERVER_URL -> accent
                                        else -> LauncherColors.TextMuted
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            keyboardTitle = "RomM Server Address or IP",
                            keyboardMode = ConsoleKeyboardInputMode.SERVER_URL,
                            openKeyboardPulse = urlPulse,
                            onInputFocusChanged = { focused ->
                                if (focused) setFocusSlot(com.kvn92.arcds.viewmodel.RommLoginSlot.SERVER_URL)
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(
                                onNext = {
                                    if (authMode == com.kvn92.arcds.data.model.RommAuthMode.ACCOUNT) {
                                        setFocusSlot(com.kvn92.arcds.viewmodel.RommLoginSlot.USERNAME)
                                        userPulse += 1L
                                    } else {
                                        setFocusSlot(com.kvn92.arcds.viewmodel.RommLoginSlot.SECRET_FIELD)
                                        secretPulse += 1L
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("${testTagPrefix}_server_url_field")
                        )
                    }

                    if (authMode == com.kvn92.arcds.data.model.RommAuthMode.ACCOUNT) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            val userError = com.kvn92.arcds.viewmodel.RommLoginSlot.USERNAME in localFailedSlots
                            Text(
                                text = "USERNAME",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = when {
                                    userError -> LauncherColors.StatusRed
                                    focusedSlot == com.kvn92.arcds.viewmodel.RommLoginSlot.USERNAME -> accent
                                    else -> LauncherColors.TextMuted
                                }
                            )
                            ConsoleDarkTextField(
                                value = username,
                                onValueChange = {
                                    username = it
                                    if (userError) {
                                        localFailedSlots = localFailedSlots - com.kvn92.arcds.viewmodel.RommLoginSlot.USERNAME
                                    }
                                },
                                placeholder = "Your RomM username",
                                accentColor = accent,
                                controllerFocused = focusedSlot == com.kvn92.arcds.viewmodel.RommLoginSlot.USERNAME,
                                isError = userError,
                                leading = {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = when {
                                            userError -> LauncherColors.StatusRed
                                            focusedSlot == com.kvn92.arcds.viewmodel.RommLoginSlot.USERNAME -> accent
                                            else -> LauncherColors.TextMuted
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                keyboardTitle = "RomM Username",
                                keyboardMode = ConsoleKeyboardInputMode.USERNAME,
                                openKeyboardPulse = userPulse,
                                onInputFocusChanged = { focused ->
                                    if (focused) setFocusSlot(com.kvn92.arcds.viewmodel.RommLoginSlot.USERNAME)
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(
                                    onNext = {
                                        setFocusSlot(com.kvn92.arcds.viewmodel.RommLoginSlot.SECRET_FIELD)
                                        secretPulse += 1L
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("${testTagPrefix}_username_field")
                            )
                        }
                    }

                    val isAccount = authMode == com.kvn92.arcds.data.model.RommAuthMode.ACCOUNT
                    val secretFocused = focusedSlot == com.kvn92.arcds.viewmodel.RommLoginSlot.SECRET_FIELD
                    val secretError = com.kvn92.arcds.viewmodel.RommLoginSlot.SECRET_FIELD in localFailedSlots
                    val eyeFocused = focusedSlot == com.kvn92.arcds.viewmodel.RommLoginSlot.SECRET_EYE_TOGGLE
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isAccount) "PASSWORD" else "CLIENT API TOKEN",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = when {
                                secretError -> LauncherColors.StatusRed
                                secretFocused -> accent
                                else -> LauncherColors.TextMuted
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ConsoleDarkTextField(
                                value = if (isAccount) password else apiToken,
                                onValueChange = { next ->
                                    if (isAccount) password = next else apiToken = next
                                    if (secretError) {
                                        localFailedSlots = localFailedSlots - com.kvn92.arcds.viewmodel.RommLoginSlot.SECRET_FIELD
                                    }
                                },
                                placeholder = if (isAccount) "Enter your RomM password" else "Paste read-only RomM token",
                                accentColor = accent,
                                controllerFocused = secretFocused,
                                isError = secretError,
                                leading = {
                                    Icon(
                                        imageVector = if (isAccount) Icons.Rounded.Lock else Icons.Rounded.Key,
                                        contentDescription = null,
                                        tint = when {
                                            secretError -> LauncherColors.StatusRed
                                            secretFocused -> accent
                                            else -> LauncherColors.TextMuted
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                visualTransformation = if (secretRevealed) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                keyboardTitle = if (isAccount) "RomM Password" else "RomM API Token",
                                keyboardMode = ConsoleKeyboardInputMode.SECRET_TOKEN,
                                openKeyboardPulse = secretPulse,
                                onInputFocusChanged = { focused ->
                                    if (focused) setFocusSlot(com.kvn92.arcds.viewmodel.RommLoginSlot.SECRET_FIELD)
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                        setFocusSlot(com.kvn92.arcds.viewmodel.RommLoginSlot.CONNECT_BUTTON)
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("${testTagPrefix}_secret_field")
                            )
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(44.dp)
                                    .clip(ConsolePlateShapes.Control)
                                    .background(if (eyeFocused) accent.copy(alpha = 0.22f) else theme.backgroundElevated)
                                    .border(
                                        width = if (eyeFocused) 1.5.dp else 1.dp,
                                        color = if (eyeFocused) accent else theme.glassBorder,
                                        shape = ConsolePlateShapes.Control
                                    )
                                    .consoleClickable {
                                        setFocusSlot(com.kvn92.arcds.viewmodel.RommLoginSlot.SECRET_EYE_TOGGLE)
                                        secretRevealed = !secretRevealed
                                        onHapticConfirm()
                                    }
                                    .testTag("${testTagPrefix}_secret_eye_toggle"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (secretRevealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (secretRevealed) "Hide secret" else "Show secret",
                                    tint = if (eyeFocused) accent else LauncherColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (showDownloadTargetRow) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(ConsolePlateShapes.Control)
                                .background(theme.backgroundElevated)
                                .border(1.dp, theme.glassBorder, ConsolePlateShapes.Control)
                                .consoleClickable {
                                    onToggleDownloadTarget()
                                    onHapticConfirm()
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("${testTagPrefix}_download_target_row"),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (downloadTargetLabel.contains("SD", ignoreCase = true)) {
                                    Icons.Rounded.SdStorage
                                } else {
                                    Icons.Rounded.Folder
                                },
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "New Downloads Folder",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = LauncherColors.TextPrimary
                                )
                                Text(
                                    text = if (!hasSecondaryRomFolder && downloadTargetLabel.contains("SD", ignoreCase = true)) {
                                        "Choose an SD Card ROM folder in Library & Media first"
                                    } else {
                                        "Where new RomM games are saved when downloaded"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                    color = LauncherColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                com.kvn92.arcds.ui.components.ControllerGlyph(
                                    button = "X",
                                    tint = accent
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(ConsolePlateShapes.Badge)
                                        .background(accent.copy(alpha = 0.20f))
                                        .border(1.dp, accent.copy(alpha = 0.72f), ConsolePlateShapes.Badge)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = downloadTargetLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = CollectorDisplayFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = LauncherColors.TextPrimary
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = if (isAccount) {
                            "Tip: Passwords stay strictly on-device and are never included in backups."
                        } else {
                            "Tip: Create a read-only token inside RomM → Settings → API Tokens."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = LauncherColors.TextMuted
                    )

                    if (!statusError.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ConsolePlateShapes.Control)
                                .background(LauncherColors.StatusRed.copy(alpha = 0.14f))
                                .border(1.dp, LauncherColors.StatusRed.copy(alpha = 0.78f), ConsolePlateShapes.Control)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("${testTagPrefix}_login_error_banner"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = LauncherColors.StatusRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = statusError,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = if (theme.isLight) Color(0xFF991B1B) else Color(0xFFFCA5A5),
                                maxLines = 4,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hasClear) {
                            val clearFocused = focusedSlot == com.kvn92.arcds.viewmodel.RommLoginSlot.CLEAR_BUTTON
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(ConsolePlateShapes.Control)
                                    .background(LauncherColors.StatusRed.copy(alpha = if (clearFocused) 0.28f else 0.14f))
                                    .border(
                                        width = if (clearFocused) 1.5.dp else 1.dp,
                                        color = LauncherColors.StatusRed.copy(alpha = if (clearFocused) 0.95f else 0.55f),
                                        shape = ConsolePlateShapes.Control
                                    )
                                    .consoleClickable(enabled = !isBusy) {
                                        setFocusSlot(com.kvn92.arcds.viewmodel.RommLoginSlot.CLEAR_BUTTON)
                                        submitClear()
                                    }
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = LauncherColors.StatusRed
                                )
                            }
                        }

                        val saveFocused = focusedSlot == com.kvn92.arcds.viewmodel.RommLoginSlot.CONNECT_BUTTON
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(ConsolePlateShapes.Control)
                                .background(if (isBusy) accent.copy(alpha = 0.45f) else accent)
                                .border(
                                    width = if (saveFocused) 2.dp else 1.dp,
                                    color = if (saveFocused) theme.textStrong else accent,
                                    shape = ConsolePlateShapes.Control
                                )
                                .consoleClickable(enabled = !isBusy) {
                                    setFocusSlot(com.kvn92.arcds.viewmodel.RommLoginSlot.CONNECT_BUTTON)
                                    submitSave()
                                }
                                .padding(horizontal = 20.dp)
                                .testTag("${testTagPrefix}_save_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isBusy) "Verifying..." else saveButtonLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = buttonTextColor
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
    initialUsername: String,
    initialPassword: String,
    initialToken: String,
    initialAuthMode: com.kvn92.arcds.data.model.RommAuthMode,
    subPageCommands: SharedFlow<ControllerCommand>,
    onSave: (String, String, String, String, com.kvn92.arcds.data.model.RommAuthMode) -> Unit,
    onDismiss: () -> Unit,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {},
    onHapticBoundary: () -> Unit = {},
    showDownloadTargetRow: Boolean = false,
    downloadTargetLabel: String = "Internal Storage",
    hasSecondaryRomFolder: Boolean = false,
    onToggleDownloadTarget: () -> Unit = {},
    isBusy: Boolean = false,
    statusError: String? = null,
    failedSlots: Set<com.kvn92.arcds.viewmodel.RommLoginSlot> = emptySet(),
    errorFocusSlot: com.kvn92.arcds.viewmodel.RommLoginSlot? = null,
    errorPulse: Long = 0L
) {
    RommAuthSplitPage(
        pageTitle = "RomM Server & Login",
        formTitle = "RomM Server & Login",
        initialUrl = initialUrl,
        initialUsername = initialUsername,
        initialPassword = initialPassword,
        initialToken = initialToken,
        initialAuthMode = initialAuthMode,
        testTagPrefix = "settings_romm",
        saveButtonLabel = "Test & Save",
        isBusy = isBusy,
        statusError = statusError,
        failedSlots = failedSlots,
        errorFocusSlot = errorFocusSlot,
        errorPulse = errorPulse,
        subPageCommands = subPageCommands,
        onSave = onSave,
        onDismiss = onDismiss,
        onHapticTick = onHapticTick,
        onHapticConfirm = onHapticConfirm,
        onHapticBoundary = onHapticBoundary,
        showDownloadTargetRow = showDownloadTargetRow,
        downloadTargetLabel = downloadTargetLabel,
        hasSecondaryRomFolder = hasSecondaryRomFolder,
        onToggleDownloadTarget = onToggleDownloadTarget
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
    onHapticBoundary: () -> Unit = {},
    isBusy: Boolean = false,
    statusError: String? = null,
    failedSlots: Set<com.kvn92.arcds.viewmodel.ServiceLoginFocusSlot> = emptySet(),
    errorFocusSlot: com.kvn92.arcds.viewmodel.ServiceLoginFocusSlot? = null,
    errorPulse: Long = 0L
) {
    val failedIndices = failedSlots.mapNotNull { slot ->
        when (slot) {
            com.kvn92.arcds.viewmodel.ServiceLoginFocusSlot.PRIMARY_FIELD -> 0
            com.kvn92.arcds.viewmodel.ServiceLoginFocusSlot.SECRET_FIELD -> 1
            else -> null
        }
    }.toSet()
    val focusIndex = when (errorFocusSlot) {
        com.kvn92.arcds.viewmodel.ServiceLoginFocusSlot.PRIMARY_FIELD -> 0
        com.kvn92.arcds.viewmodel.ServiceLoginFocusSlot.SECRET_FIELD -> 1
        else -> null
    }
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
        onHapticBoundary = onHapticBoundary,
        isBusy = isBusy,
        statusError = statusError,
        failedFieldIndices = failedIndices,
        errorFocusFieldIndex = focusIndex,
        errorPulse = errorPulse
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
