package com.kvn92.arcds.ui.components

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
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalDensity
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
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.viewmodel.ConsoleKeyboardInputMode
import com.kvn92.arcds.viewmodel.ServiceLoginFocusSlot

/**
 * Full-viewport 40/60 split login experience for signed-out cloud services (RomM & RetroAchievements).
 * - Left 40%: dark neon console illustration with soft obsidian vignette + service identity badge.
 * - Right 60%: spacious obsidian glass login card with full controller navigation (Up/Down fields,
 *   Right to Eye toggle, A to open keyboard / toggle eye / connect) and synchronized touch support.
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
    primaryKeyboardMode: ConsoleKeyboardInputMode = ConsoleKeyboardInputMode.GENERAL,
    secretKeyboardMode: ConsoleKeyboardInputMode = ConsoleKeyboardInputMode.SECRET_TOKEN,
    setupHint: String,
    connectButtonLabel: String,
    accentColor: Color,
    isBusy: Boolean,
    statusError: String?,
    testTagPrefix: String,
    onConnect: (primaryValue: String, secretValue: String) -> Unit,
    modifier: Modifier = Modifier,
    focusedSlot: ServiceLoginFocusSlot = ServiceLoginFocusSlot.PRIMARY_FIELD,
    activationPulse: Long = 0L,
    activatedSlot: ServiceLoginFocusSlot? = null,
    onFocusSlotChanged: (ServiceLoginFocusSlot) -> Unit = {},
    failedSlots: Set<ServiceLoginFocusSlot> = emptySet(),
    errorFocusSlot: ServiceLoginFocusSlot? = null,
    errorPulse: Long = 0L
) {
    val theme = LocalConsoleTheme.current
    val panelBg = theme.pageBackground
    val cardBg = theme.cardSurfaceStrong
    val previewPainter = if (LocalInspectionMode.current) painterResource(illustrationResId) else null

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val primaryFocusRequester = remember { FocusRequester() }
    val secretFocusRequester = remember { FocusRequester() }

    var primaryValue by remember(initialPrimaryValue) { mutableStateOf(initialPrimaryValue) }
    var secretValue by remember { mutableStateOf("") }
    var secretVisible by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var localFailedSlots by remember(failedSlots, errorPulse) { mutableStateOf(failedSlots) }
    var isPrimaryImeFocused by remember { mutableStateOf(false) }
    var isSecretImeFocused by remember { mutableStateOf(false) }
    var primaryKeyboardPulse by remember { mutableStateOf(0L) }
    var secretKeyboardPulse by remember { mutableStateOf(0L) }

    val activeError = validationError ?: statusError?.takeIf { it.isNotBlank() }
    val buttonTextColor = theme.onAccentColor(accentColor)

    LaunchedEffect(errorPulse) {
        if (errorPulse > 0L && errorFocusSlot != null) {
            onFocusSlotChanged(errorFocusSlot)
        }
    }

    fun submitConnect() {
        if (isBusy) return
        val cleanPrimary = primaryValue.trim()
        val cleanSecret = secretValue.trim()
        when {
            cleanPrimary.isEmpty() -> {
                validationError = "Please enter your $primaryFieldLabel."
                localFailedSlots = setOf(ServiceLoginFocusSlot.PRIMARY_FIELD)
                onFocusSlotChanged(ServiceLoginFocusSlot.PRIMARY_FIELD)
            }
            cleanSecret.isEmpty() -> {
                validationError = "Please enter your $secretFieldLabel."
                localFailedSlots = setOf(ServiceLoginFocusSlot.SECRET_FIELD)
                onFocusSlotChanged(ServiceLoginFocusSlot.SECRET_FIELD)
            }
            else -> {
                validationError = null
                localFailedSlots = emptySet()
                focusManager.clearFocus()
                keyboardController?.hide()
                onConnect(cleanPrimary, cleanSecret)
            }
        }
    }

    // Dismiss active editing focus cleanly when controller moves away from an editing field
    LaunchedEffect(focusedSlot) {
        if (focusedSlot != ServiceLoginFocusSlot.PRIMARY_FIELD && isPrimaryImeFocused) {
            focusManager.clearFocus()
            keyboardController?.hide()
        } else if (focusedSlot != ServiceLoginFocusSlot.SECRET_FIELD && isSecretImeFocused) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    // Handle controller A (CONFIRM) activations on the currently focused login slot
    LaunchedEffect(activationPulse) {
        if (activationPulse <= 0L) return@LaunchedEffect
        when (activatedSlot ?: focusedSlot) {
            ServiceLoginFocusSlot.PRIMARY_FIELD -> {
                primaryKeyboardPulse += 1L
            }
            ServiceLoginFocusSlot.SECRET_FIELD -> {
                secretKeyboardPulse += 1L
            }
            ServiceLoginFocusSlot.SECRET_EYE_TOGGLE -> {
                secretVisible = !secretVisible
            }
            ServiceLoginFocusSlot.CONNECT_BUTTON -> {
                submitConnect()
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(panelBg)
            .testTag("${testTagPrefix}_split_login_page")
    ) {
        // Left 40%: Full-bleed dark neon illustration with soft obsidian edge blending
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

            // Soft right-edge feather blending seamlessly into the obsidian login column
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

            // Bottom gradient scrim for crisp identity overlay legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.52f to Color.Transparent,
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
                        .background(accentColor.copy(alpha = 0.22f))
                        .border(1.dp, accentColor.copy(alpha = 0.72f), ConsolePlateShapes.Badge)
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
                        fontSize = 19.sp,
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

        // Right 60%: Unboxed open login form with controller-navigable slots & landscape Gboard scroll safety
        val loginFormScroll = rememberScrollState()
        val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        Box(
            modifier = Modifier
                .weight(0.60f)
                .fillMaxHeight()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                .imePadding()
                .padding(horizontal = 24.dp, vertical = if (isImeVisible) 8.dp else 12.dp),
            contentAlignment = if (isImeVisible) Alignment.TopCenter else Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .verticalScroll(loginFormScroll)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                .height(22.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(accentColor)
                        )
                        Text(
                            text = formTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = theme.textStrong,
                            maxLines = 2,
                            overflow = TextOverflow.Clip
                        )
                    }
                    Text(
                        text = formSubtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = theme.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Clip
                    )
                }
                ConsoleHairlineDivider()

                // Slot 1: Server URL or Username
                val primaryFocused = focusedSlot == ServiceLoginFocusSlot.PRIMARY_FIELD
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = primaryFieldLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp
                        ),
                        color = if (primaryFocused) theme.textStrong else accentColor
                    )
                    ConsoleDarkTextField(
                        value = primaryValue,
                        onValueChange = {
                            primaryValue = it
                            if (validationError != null) validationError = null
                            if (ServiceLoginFocusSlot.PRIMARY_FIELD in localFailedSlots) {
                                localFailedSlots = localFailedSlots - ServiceLoginFocusSlot.PRIMARY_FIELD
                            }
                        },
                        placeholder = primaryFieldPlaceholder,
                        keyboardTitle = primaryFieldLabel,
                        keyboardMode = primaryKeyboardMode,
                        accentColor = accentColor,
                        controllerFocused = primaryFocused,
                        isError = ServiceLoginFocusSlot.PRIMARY_FIELD in localFailedSlots,
                        openKeyboardPulse = primaryKeyboardPulse,
                        focusRequester = primaryFocusRequester,
                        onInputFocusChanged = { hasFocus ->
                            isPrimaryImeFocused = hasFocus
                            if (hasFocus) {
                                onFocusSlotChanged(ServiceLoginFocusSlot.PRIMARY_FIELD)
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(
                            onNext = {
                                onFocusSlotChanged(ServiceLoginFocusSlot.SECRET_FIELD)
                                secretKeyboardPulse += 1L
                            }
                        ),
                        leading = {
                            Icon(
                                imageVector = primaryFieldIcon,
                                contentDescription = null,
                                tint = when {
                                    ServiceLoginFocusSlot.PRIMARY_FIELD in localFailedSlots -> LauncherColors.StatusRed
                                    primaryFocused -> accentColor
                                    else -> theme.textSecondary
                                },
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        clearable = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTagPrefix}_primary_input")
                    )
                }

                // Slot 2 & 3: Masked Token / Web API Key + Show/Hide Eye Toggle
                val secretFocused = focusedSlot == ServiceLoginFocusSlot.SECRET_FIELD
                val eyeFocused = focusedSlot == ServiceLoginFocusSlot.SECRET_EYE_TOGGLE
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = secretFieldLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp
                        ),
                        color = when {
                            ServiceLoginFocusSlot.SECRET_FIELD in localFailedSlots -> LauncherColors.StatusRed
                            secretFocused || eyeFocused -> theme.textStrong
                            else -> accentColor
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ConsoleDarkTextField(
                            value = secretValue,
                            onValueChange = {
                                secretValue = it
                                if (validationError != null) validationError = null
                                if (ServiceLoginFocusSlot.SECRET_FIELD in localFailedSlots) {
                                    localFailedSlots = localFailedSlots - ServiceLoginFocusSlot.SECRET_FIELD
                                }
                            },
                            placeholder = secretFieldPlaceholder,
                            keyboardTitle = secretFieldLabel,
                            keyboardMode = secretKeyboardMode,
                            accentColor = accentColor,
                            controllerFocused = secretFocused,
                            isError = ServiceLoginFocusSlot.SECRET_FIELD in localFailedSlots,
                            openKeyboardPulse = secretKeyboardPulse,
                            focusRequester = secretFocusRequester,
                            onInputFocusChanged = { hasFocus ->
                                isSecretImeFocused = hasFocus
                                if (hasFocus) {
                                    onFocusSlotChanged(ServiceLoginFocusSlot.SECRET_FIELD)
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    onFocusSlotChanged(ServiceLoginFocusSlot.CONNECT_BUTTON)
                                }
                            ),
                            visualTransformation = if (secretVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            leading = {
                                Icon(
                                    imageVector = secretFieldIcon,
                                    contentDescription = null,
                                    tint = when {
                                        ServiceLoginFocusSlot.SECRET_FIELD in localFailedSlots -> LauncherColors.StatusRed
                                        secretFocused -> accentColor
                                        else -> theme.textSecondary
                                    },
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
                                .clip(ConsolePlateShapes.Control)
                                .background(
                                    if (eyeFocused) {
                                        accentColor.copy(alpha = if (theme.isLight) 0.16f else 0.24f)
                                    } else {
                                        theme.subtleFillColor()
                                    }
                                )
                                .border(
                                    width = if (eyeFocused) 2.dp else 1.dp,
                                    color = when {
                                        eyeFocused -> accentColor
                                        secretVisible -> accentColor.copy(alpha = 0.72f)
                                        else -> theme.hairlineBorder
                                    },
                                    shape = ConsolePlateShapes.Control
                                )
                                .consoleClickable {
                                    onFocusSlotChanged(ServiceLoginFocusSlot.SECRET_EYE_TOGGLE)
                                    secretVisible = !secretVisible
                                }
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
                                tint = when {
                                    eyeFocused -> theme.textStrong
                                    secretVisible -> accentColor
                                    else -> theme.textSecondary
                                },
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
                    color = theme.textMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Clip
                )

                // Prominent Inline Validation / Connection Error Banner
                if (activeError != null) {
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
                            text = activeError,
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

                // Slot 4: Primary Connect CTA with clear controller focus halo
                val connectFocused = focusedSlot == ServiceLoginFocusSlot.CONNECT_BUTTON
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(ConsolePlateShapes.Control)
                        .background(if (isBusy) accentColor.copy(alpha = 0.70f) else accentColor)
                        .border(
                            width = if (connectFocused) 2.5.dp else 0.dp,
                            color = if (connectFocused) theme.textStrong else Color.Transparent,
                            shape = ConsolePlateShapes.Control
                        )
                        .consoleClickable(enabled = !isBusy) {
                            onFocusSlotChanged(ServiceLoginFocusSlot.CONNECT_BUTTON)
                            submitConnect()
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
                                fontSize = 14.sp,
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
