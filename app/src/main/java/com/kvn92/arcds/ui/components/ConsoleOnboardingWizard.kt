package com.kvn92.arcds.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.system.StorageUriUtils
import com.kvn92.arcds.core.system.SystemStatusSnapshot
import com.kvn92.arcds.data.model.ConsoleOnboardingNavigator
import com.kvn92.arcds.data.model.ControllerLayoutPreset
import com.kvn92.arcds.data.model.LauncherPermissionId
import com.kvn92.arcds.data.model.OnboardingContext
import com.kvn92.arcds.data.model.OnboardingStep
import com.kvn92.arcds.data.model.OnboardingUiState
import com.kvn92.arcds.data.model.RomDownloadTarget
import com.kvn92.arcds.data.model.ScreenModePreference
import com.kvn92.arcds.data.model.UiSoundPack
import com.kvn92.arcds.ui.screens.RetroAchievementsConfigFullScreenPage
import com.kvn92.arcds.ui.screens.RommConfigFullScreenPage
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalReduceMotion
import com.kvn92.arcds.viewmodel.SettingsUiEvent
import com.kvn92.arcds.viewmodel.SettingsUiState
import kotlinx.coroutines.flow.SharedFlow

/**
 * Callbacks for touch & controller interaction inside the 7-step Console-OS Onboarding Wizard.
 */
class OnboardingWizardActions(
    val onJumpToStep: (Int) -> Unit = {},
    val onFocusRow: (Int) -> Unit = {},
    val onConfirmRow: (OnboardingStep, Int) -> Unit = { _, _ -> },
    val onStepDelta: (OnboardingStep, Int, Boolean) -> Unit = { _, _, _ -> },
    val onPreviousStep: () -> Unit = {},
    val onContinueOrFinish: () -> Unit = {},
    val onSkip: () -> Unit = {},
    val onActivatePermission: (LauncherPermissionId) -> Unit = {},
    val onShizukuAutoGrantAll: () -> Unit = {},
    val onToggleAutoScrapeOnFinish: () -> Unit = {},
    val onSettingsEvent: (SettingsUiEvent) -> Unit = {}
)

/**
 * Full-screen 7-step Console-OS Onboarding Wizard overlay with dual-column hero schematic + live option list,
 * synchronized animated backdrop previews, Dual-Screen vs Single-Screen mode selector, and full controller support.
 */
@Composable
fun ConsoleOnboardingWizardOverlay(
    onboardingState: OnboardingUiState,
    settingsUiState: SettingsUiState,
    actions: OnboardingWizardActions,
    modifier: Modifier = Modifier,
    settingsSubPageCommands: SharedFlow<ControllerCommand>? = null
) {
    val authModalOpen = settingsUiState.showRommDialog || settingsUiState.showRaDialog
    val effectiveSubPageCommands = settingsSubPageCommands
        ?: androidx.compose.runtime.remember { kotlinx.coroutines.flow.MutableSharedFlow<ControllerCommand>() }
    BackHandler(enabled = !authModalOpen) {
        actions.onPreviousStep()
    }

    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val prefs = settingsUiState.preferences
    val accent = ConsolePlatformPalette.spotlightStyleForConsoleOrSignature(null).primaryAccent
    val step = onboardingState.currentStep
    val hasSecondaryHardware = settingsUiState.displayState.hasSecondaryDisplay ||
        settingsUiState.displayState.activeMode == com.kvn92.arcds.data.model.ActiveScreenMode.REAL_DUAL_DISPLAY
    val permissions = settingsUiState.permissionsReadiness
    val canShizukuAutoGrant = settingsUiState.shizukuStatus.isReady && !permissions.allGranted
    val context = OnboardingContext(
        hasSecondaryDisplayHardware = hasSecondaryHardware,
        permissionsCount = permissions.items.size,
        shizukuAutoGrantAvailable = canShizukuAutoGrant,
        hasRemovableSdCard = settingsUiState.storageState.hasRemovableSdCard
    )
    val continueIdx = ConsoleOnboardingNavigator.continueIndex(step, context)
    val continueFocused = onboardingState.focusedRowIndex == continueIdx

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("console_onboarding_wizard")
    ) {
        // Live backdrop so Step 4 theme/backdrop/motion changes preview immediately behind the wizard
        AtmosphericBackdrop(
            artUrl = null,
            platformStyle = ConsolePlatformPalette.spotlightStyleForConsoleOrSignature(null),
            wallpaperUrl = null,
            animatedBackground = prefs.animatedBackground,
            backgroundMotion = prefs.backgroundMotionMode,
            pauseAnimation = reduceMotion || authModalOpen,
            backdropBrightnessPercent = if (theme.isLight) 100 else 86,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle console-glass veil ensuring legibility on OLED, Dark, and Light themes
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            theme.pageBackground.copy(alpha = if (theme.isLight) 0.72f else 0.78f),
                            theme.pageBackground.copy(alpha = if (theme.isLight) 0.80f else 0.86f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Top 7-segment progress bar + Skip/Close pill
            OnboardingTopProgressBar(
                stepIndex = onboardingState.stepIndex,
                isFirstRun = onboardingState.isFirstRun,
                accentColor = accent,
                onJumpToStep = actions.onJumpToStep,
                onSkip = actions.onSkip
            )

            // 2. Main Split Body (0.38f Hero Schematic | 0.62f Options List)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        if (reduceMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                                fadeOut(tween(130, easing = FastOutSlowInEasing))
                        }
                    },
                    modifier = Modifier
                        .weight(0.38f)
                        .fillMaxHeight(),
                    label = "onboardingHeroSchematic"
                ) { targetStep ->
                    OnboardingHeroSchematicCard(
                        step = targetStep,
                        onboardingState = onboardingState,
                        settingsUiState = settingsUiState,
                        accentColor = accent,
                        hasSecondaryHardware = hasSecondaryHardware,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(0.62f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = step.headline.uppercase(),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.1.sp
                        ),
                        color = theme.textStrong,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = step.subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp
                        ),
                        color = theme.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    OnboardingOptionsPane(
                        step = step,
                        onboardingState = onboardingState,
                        settingsUiState = settingsUiState,
                        context = context,
                        accentColor = accent,
                        actions = actions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }

            ConsoleHairlineDivider()

            // 3. Footer legend + Previous / Continue / Enter ArcDS CTAs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val legendItems = buildList {
                    add("LB/RB" to "Step")
                    add("DPAD" to "Select")
                    if (step == OnboardingStep.APPEARANCE_AMBIENCE || step == OnboardingStep.ARTWORK_MEDIA_SCRAPER) {
                        add("LR" to "Change")
                    }
                    if (step == OnboardingStep.PERMISSIONS_READINESS && canShizukuAutoGrant) {
                        add("Y" to "Auto-Grant")
                    } else if (step == OnboardingStep.LIBRARY_STORAGE) {
                        add("Y" to "Scan")
                    }
                    add("A" to if (onboardingState.isLastStep && continueFocused) "Enter" else "Apply")
                    add("B" to if (onboardingState.stepIndex > 0) "Back" else if (onboardingState.isFirstRun) "Next" else "Close")
                    add("SELECT" to if (onboardingState.isFirstRun) "Skip" else "Close")
                }
                ControllerLegendBar(items = legendItems)

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onboardingState.stepIndex > 0) {
                        ConsoleActionPillButton(
                            label = "Previous",
                            accentColor = accent,
                            onClick = actions.onPreviousStep,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("onboarding_prev_button")
                        )
                    }
                    val ctaLabel = if (onboardingState.isLastStep) "Enter ArcDS" else "Continue"
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(ConsolePlateShapes.Control)
                            .background(
                                if (continueFocused) {
                                    accent.copy(alpha = 0.28f)
                                } else {
                                    accent.copy(alpha = 0.16f)
                                }
                            )
                            .border(
                                width = if (continueFocused) 2.2.dp else 1.2.dp,
                                color = if (continueFocused) accent else accent.copy(alpha = 0.65f),
                                shape = ConsolePlateShapes.Control
                            )
                            .consoleClickable(onClick = actions.onContinueOrFinish)
                            .padding(horizontal = 18.dp, vertical = 9.dp)
                            .testTag("onboarding_continue_button"),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (onboardingState.isLastStep) Icons.Rounded.RocketLaunch else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = if (continueFocused) theme.textStrong else accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = ctaLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.5.sp
                            ),
                            color = if (continueFocused) theme.textStrong else accent,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 4. Reused full-screen login modals for Step 7 (RomM / RetroAchievements) so error states stay identical
        AnimatedVisibility(
            visible = settingsUiState.showRommDialog,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120)),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(40f)
        ) {
            val hasSecondaryRomFolder = !prefs.secondaryRomFolderUri.isNullOrBlank()
            val downloadTargetLabel = if (prefs.romDownloadTarget == RomDownloadTarget.SECONDARY_SD &&
                hasSecondaryRomFolder
            ) {
                "SD Card"
            } else {
                "Internal Storage"
            }
            RommConfigFullScreenPage(
                initialUrl = prefs.rommBaseUrl,
                initialUsername = prefs.rommUsername,
                initialPassword = prefs.rommPassword,
                initialToken = prefs.rommApiToken,
                initialAuthMode = prefs.rommAuthMode,
                isBusy = settingsUiState.rommLoginBusy,
                statusError = settingsUiState.rommLoginError,
                failedSlots = settingsUiState.rommLoginFailedSlots,
                errorFocusSlot = settingsUiState.rommLoginFocusSlot,
                errorPulse = settingsUiState.rommLoginErrorPulse,
                subPageCommands = effectiveSubPageCommands,
                onSave = { url, user, pass, token, mode ->
                    actions.onSettingsEvent(SettingsUiEvent.SaveRommConfig(url, user, pass, token, mode))
                },
                onDismiss = { actions.onSettingsEvent(SettingsUiEvent.DismissRommDialog) },
                showDownloadTargetRow = settingsUiState.storageState.hasRemovableSdCard,
                downloadTargetLabel = downloadTargetLabel,
                hasSecondaryRomFolder = hasSecondaryRomFolder,
                onToggleDownloadTarget = { actions.onSettingsEvent(SettingsUiEvent.ToggleRomDownloadTarget) },
                onHapticTick = { actions.onSettingsEvent(SettingsUiEvent.SubPageHapticTick) },
                onHapticConfirm = { actions.onSettingsEvent(SettingsUiEvent.SubPageHapticConfirm) },
                onHapticBoundary = { actions.onSettingsEvent(SettingsUiEvent.SubPageHapticBoundary) }
            )
        }

        AnimatedVisibility(
            visible = settingsUiState.showRaDialog,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120)),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(40f)
        ) {
            RetroAchievementsConfigFullScreenPage(
                initialUsername = prefs.raUsername,
                initialApiKey = prefs.raApiKey,
                isBusy = settingsUiState.raLoginBusy,
                statusError = settingsUiState.raLoginError,
                failedSlots = settingsUiState.raLoginFailedSlots,
                errorFocusSlot = settingsUiState.raLoginFocusSlot,
                errorPulse = settingsUiState.raLoginErrorPulse,
                subPageCommands = effectiveSubPageCommands,
                onSave = { user, key ->
                    actions.onSettingsEvent(SettingsUiEvent.SaveRaConfig(user, key))
                },
                onDismiss = { actions.onSettingsEvent(SettingsUiEvent.DismissRaDialog) },
                onHapticTick = { actions.onSettingsEvent(SettingsUiEvent.SubPageHapticTick) },
                onHapticConfirm = { actions.onSettingsEvent(SettingsUiEvent.SubPageHapticConfirm) },
                onHapticBoundary = { actions.onSettingsEvent(SettingsUiEvent.SubPageHapticBoundary) }
            )
        }
    }
}

@Composable
private fun OnboardingTopProgressBar(
    stepIndex: Int,
    isFirstRun: Boolean,
    accentColor: Color,
    onJumpToStep: (Int) -> Unit,
    onSkip: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val steps = OnboardingStep.entries
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // ArcDS brand + step counter
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.verticalGradient(listOf(accentColor, accentColor.copy(alpha = 0.35f)))
                    )
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "ARCDS SETUP",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp,
                        fontSize = 13.sp
                    ),
                    color = theme.textStrong,
                    maxLines = 1
                )
                Text(
                    text = "STEP ${stepIndex + 1} OF ${steps.size}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = accentColor,
                    maxLines = 1
                )
            }
        }

        // 7 interactive segment pills
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            steps.forEachIndexed { idx, step ->
                val isActive = idx == stepIndex
                val isDone = idx < stepIndex
                val barColor by animateColorAsState(
                    targetValue = when {
                        isActive -> accentColor
                        isDone -> accentColor.copy(alpha = 0.55f)
                        else -> theme.hairlineBorder
                    },
                    animationSpec = if (reduceMotion) snap() else tween(180),
                    label = "stepBarColor_$idx"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .consoleClickable { onJumpToStep(idx) }
                        .padding(vertical = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isActive) 4.dp else 3.dp)
                            .clip(CircleShape)
                            .background(barColor)
                    )
                    Text(
                        text = step.tabLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Medium
                        ),
                        color = when {
                            isActive -> theme.textStrong
                            isDone -> theme.textSecondary
                            else -> theme.textMuted
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        ConsoleActionPillButton(
            label = if (isFirstRun) "Skip Setup" else "Close",
            accentColor = accentColor,
            onClick = onSkip,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("onboarding_skip_button")
        )
    }
}

@Composable
private fun OnboardingOptionsPane(
    step: OnboardingStep,
    onboardingState: OnboardingUiState,
    settingsUiState: SettingsUiState,
    context: OnboardingContext,
    accentColor: Color,
    actions: OnboardingWizardActions,
    modifier: Modifier = Modifier
) {
    val prefs = settingsUiState.preferences
    val listState = rememberLazyListState()
    val focusedRow = onboardingState.focusedRowIndex
    val continueIdx = ConsoleOnboardingNavigator.continueIndex(step, context)

    val scrollTarget = when {
        focusedRow >= continueIdx -> (continueIdx - 1).coerceAtLeast(0)
        step == OnboardingStep.PERMISSIONS_READINESS && context.shizukuAutoGrantAvailable ->
            (focusedRow + 1).coerceAtLeast(0)
        else -> focusedRow.coerceAtLeast(0)
    }
    KeepListItemVisible(state = listState, focusedIndex = scrollTarget)

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(top = 2.dp, bottom = 12.dp, end = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (step) {
            OnboardingStep.WELCOME_CONTROLS -> {
                val activePreset = ControllerLayoutPreset.resolve(prefs.buttonGlyphStyle, prefs.swapFaceButtons)
                ControllerLayoutPreset.entries.forEachIndexed { idx, preset ->
                    item(key = "preset_${preset.name}") {
                        val selected = preset == activePreset
                        OnboardingOptionCard(
                            icon = Icons.Rounded.Gamepad,
                            title = preset.displayName,
                            subtitle = preset.description,
                            focused = focusedRow == idx,
                            selected = selected,
                            accentColor = accentColor,
                            onClick = {
                                actions.onFocusRow(idx)
                                actions.onConfirmRow(step, idx)
                            },
                            trailing = {
                                OnboardingSelectedBadge(selected = selected, accentColor = accentColor)
                            }
                        )
                    }
                }
            }

            OnboardingStep.DISPLAY_TOPOLOGY -> {
                val currentMode = prefs.screenModePreference
                item(key = "display_dual") {
                    val selected = currentMode == ScreenModePreference.REAL_DUAL_DISPLAY
                    OnboardingOptionCard(
                        icon = Icons.Rounded.Devices,
                        title = if (context.hasSecondaryDisplayHardware) {
                            "Dual-Screen Mode (Recommended)"
                        } else {
                            "Dual-Screen Mode"
                        },
                        subtitle = "Dedicated Screen 2 companion for metadata, logo art, timers & keyboard while Screen 1 runs full-width.",
                        focused = focusedRow == ConsoleOnboardingNavigator.DISPLAY_DUAL_INDEX,
                        selected = selected,
                        accentColor = accentColor,
                        onClick = {
                            actions.onFocusRow(ConsoleOnboardingNavigator.DISPLAY_DUAL_INDEX)
                            actions.onConfirmRow(step, ConsoleOnboardingNavigator.DISPLAY_DUAL_INDEX)
                        },
                        trailing = {
                            OnboardingSelectedBadge(selected = selected, accentColor = accentColor)
                        }
                    )
                }
                item(key = "display_single") {
                    val selected = currentMode == ScreenModePreference.SINGLE_LANDSCAPE
                    OnboardingOptionCard(
                        icon = Icons.Rounded.Smartphone,
                        title = if (!context.hasSecondaryDisplayHardware) {
                            "Single-Screen Mode (Recommended)"
                        } else {
                            "Single-Screen Mode"
                        },
                        subtitle = "Clean 50/50 split landscape dashboard ideal for single-display handhelds and phones.",
                        focused = focusedRow == ConsoleOnboardingNavigator.DISPLAY_SINGLE_INDEX,
                        selected = selected,
                        accentColor = accentColor,
                        onClick = {
                            actions.onFocusRow(ConsoleOnboardingNavigator.DISPLAY_SINGLE_INDEX)
                            actions.onConfirmRow(step, ConsoleOnboardingNavigator.DISPLAY_SINGLE_INDEX)
                        },
                        trailing = {
                            OnboardingSelectedBadge(selected = selected, accentColor = accentColor)
                        }
                    )
                }
                item(key = "display_auto") {
                    val selected = currentMode == ScreenModePreference.AUTO
                    OnboardingOptionCard(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Auto-Detect Displays",
                        subtitle = "Automatically uses Dual-Screen whenever a secondary display is attached, or Single-Screen otherwise.",
                        focused = focusedRow == ConsoleOnboardingNavigator.DISPLAY_AUTO_INDEX,
                        selected = selected,
                        accentColor = accentColor,
                        onClick = {
                            actions.onFocusRow(ConsoleOnboardingNavigator.DISPLAY_AUTO_INDEX)
                            actions.onConfirmRow(step, ConsoleOnboardingNavigator.DISPLAY_AUTO_INDEX)
                        },
                        trailing = {
                            OnboardingSelectedBadge(selected = selected, accentColor = accentColor)
                        }
                    )
                }
                if (context.hasSecondaryDisplayHardware) {
                    item(key = "display_swap") {
                        OnboardingOptionCard(
                            icon = Icons.Rounded.SwapVert,
                            title = "Swap Primary & Companion Displays",
                            subtitle = "Flip which screen hosts the main launcher carousel vs. the Screen 2 showcase.",
                            focused = focusedRow == ConsoleOnboardingNavigator.DISPLAY_SWAP_INDEX,
                            selected = prefs.swapDisplays,
                            accentColor = accentColor,
                            onClick = {
                                actions.onFocusRow(ConsoleOnboardingNavigator.DISPLAY_SWAP_INDEX)
                                actions.onConfirmRow(step, ConsoleOnboardingNavigator.DISPLAY_SWAP_INDEX)
                            },
                            trailing = {
                                ConsolePillSwitch(checked = prefs.swapDisplays, accentColor = accentColor)
                            }
                        )
                    }
                }
            }

            OnboardingStep.PERMISSIONS_READINESS -> {
                val snapshot = settingsUiState.permissionsReadiness
                if (context.shizukuAutoGrantAvailable) {
                    item(key = "perm_shizuku_auto") {
                        val isFocused = focusedRow == ConsoleOnboardingNavigator.SHIZUKU_AUTO_GRANT_INDEX
                        OnboardingOptionCard(
                            icon = Icons.Rounded.Shield,
                            title = "Auto-Grant All via Shizuku",
                            subtitle = "Grant supported ArcDS permissions in one shot using your active Shizuku service.",
                            focused = isFocused,
                            selected = false,
                            accentColor = LauncherColors.StatusGreen,
                            onClick = actions.onShizukuAutoGrantAll,
                            trailing = {
                                ControllerGlyph(button = "Y", tint = LauncherColors.StatusGreen, scale = 0.85f)
                            }
                        )
                    }
                }
                snapshot.items.forEachIndexed { idx, perm ->
                    item(key = "perm_${perm.id.name}") {
                        OnboardingOptionCard(
                            icon = if (perm.granted) Icons.Rounded.CheckCircle else Icons.Rounded.Shield,
                            title = perm.title,
                            subtitle = if (perm.granted) "Granted & ready" else perm.flipHint,
                            focused = focusedRow == idx,
                            selected = perm.granted,
                            accentColor = if (perm.granted) LauncherColors.StatusGreen else accentColor,
                            onClick = {
                                actions.onFocusRow(idx)
                                actions.onActivatePermission(perm.id)
                            },
                            trailing = {
                                Text(
                                    text = if (perm.granted) "READY" else "ENABLE",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = if (perm.granted) LauncherColors.StatusGreen else accentColor
                                )
                            }
                        )
                    }
                }
            }

            OnboardingStep.APPEARANCE_AMBIENCE -> {
                item(key = "app_theme") {
                    OnboardingOptionCard(
                        icon = Icons.Rounded.Palette,
                        title = "Theme Polarity",
                        subtitle = prefs.themePack.tagline,
                        focused = focusedRow == ConsoleOnboardingNavigator.APPEARANCE_THEME_INDEX,
                        selected = false,
                        accentColor = accentColor,
                        onClick = {
                            actions.onFocusRow(ConsoleOnboardingNavigator.APPEARANCE_THEME_INDEX)
                            actions.onStepDelta(step, ConsoleOnboardingNavigator.APPEARANCE_THEME_INDEX, true)
                        },
                        trailing = {
                            ConsoleChevronStepper(
                                valueText = prefs.themePack.displayName,
                                focused = focusedRow == ConsoleOnboardingNavigator.APPEARANCE_THEME_INDEX,
                                accentColor = accentColor,
                                onStepPrev = { actions.onStepDelta(step, ConsoleOnboardingNavigator.APPEARANCE_THEME_INDEX, false) },
                                onStepNext = { actions.onStepDelta(step, ConsoleOnboardingNavigator.APPEARANCE_THEME_INDEX, true) }
                            )
                        }
                    )
                }
                item(key = "app_bg") {
                    OnboardingOptionCard(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Background Style",
                        subtitle = prefs.animatedBackground.description,
                        focused = focusedRow == ConsoleOnboardingNavigator.APPEARANCE_BACKGROUND_INDEX,
                        selected = false,
                        accentColor = accentColor,
                        onClick = {
                            actions.onFocusRow(ConsoleOnboardingNavigator.APPEARANCE_BACKGROUND_INDEX)
                            actions.onStepDelta(step, ConsoleOnboardingNavigator.APPEARANCE_BACKGROUND_INDEX, true)
                        },
                        trailing = {
                            ConsoleChevronStepper(
                                valueText = prefs.animatedBackground.displayName,
                                focused = focusedRow == ConsoleOnboardingNavigator.APPEARANCE_BACKGROUND_INDEX,
                                accentColor = accentColor,
                                onStepPrev = { actions.onStepDelta(step, ConsoleOnboardingNavigator.APPEARANCE_BACKGROUND_INDEX, false) },
                                onStepNext = { actions.onStepDelta(step, ConsoleOnboardingNavigator.APPEARANCE_BACKGROUND_INDEX, true) }
                            )
                        }
                    )
                }
                item(key = "app_motion") {
                    OnboardingOptionCard(
                        icon = Icons.Rounded.Sync,
                        title = "Background Motion",
                        subtitle = prefs.backgroundMotionMode.description,
                        focused = focusedRow == ConsoleOnboardingNavigator.APPEARANCE_MOTION_INDEX,
                        selected = false,
                        accentColor = accentColor,
                        onClick = {
                            actions.onFocusRow(ConsoleOnboardingNavigator.APPEARANCE_MOTION_INDEX)
                            actions.onStepDelta(step, ConsoleOnboardingNavigator.APPEARANCE_MOTION_INDEX, true)
                        },
                        trailing = {
                            ConsoleChevronStepper(
                                valueText = prefs.backgroundMotionMode.displayName,
                                focused = focusedRow == ConsoleOnboardingNavigator.APPEARANCE_MOTION_INDEX,
                                accentColor = accentColor,
                                onStepPrev = { actions.onStepDelta(step, ConsoleOnboardingNavigator.APPEARANCE_MOTION_INDEX, false) },
                                onStepNext = { actions.onStepDelta(step, ConsoleOnboardingNavigator.APPEARANCE_MOTION_INDEX, true) }
                            )
                        }
                    )
                }
                item(key = "app_sound") {
                    val activePack = if (prefs.uiSfxEnabled) prefs.uiSoundPack else UiSoundPack.MUTED
                    OnboardingOptionCard(
                        icon = Icons.Rounded.GraphicEq,
                        title = "UI Sound Pack",
                        subtitle = activePack.description,
                        focused = focusedRow == ConsoleOnboardingNavigator.APPEARANCE_SOUND_PACK_INDEX,
                        selected = false,
                        accentColor = accentColor,
                        onClick = {
                            actions.onFocusRow(ConsoleOnboardingNavigator.APPEARANCE_SOUND_PACK_INDEX)
                            actions.onStepDelta(step, ConsoleOnboardingNavigator.APPEARANCE_SOUND_PACK_INDEX, true)
                        },
                        trailing = {
                            ConsoleChevronStepper(
                                valueText = activePack.displayName,
                                focused = focusedRow == ConsoleOnboardingNavigator.APPEARANCE_SOUND_PACK_INDEX,
                                accentColor = accentColor,
                                onStepPrev = { actions.onStepDelta(step, ConsoleOnboardingNavigator.APPEARANCE_SOUND_PACK_INDEX, false) },
                                onStepNext = { actions.onStepDelta(step, ConsoleOnboardingNavigator.APPEARANCE_SOUND_PACK_INDEX, true) }
                            )
                        }
                    )
                }
            }

            OnboardingStep.LIBRARY_STORAGE -> {
                val primaryPath = prefs.romRootFolderUri?.let(StorageUriUtils::friendlyFolderName)
                val secondaryPath = prefs.secondaryRomFolderUri?.let(StorageUriUtils::friendlyFolderName)
                item(key = "lib_primary") {
                    OnboardingOptionCard(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Primary ROM Folder",
                        subtitle = primaryPath ?: "Not selected yet — choose your ES-DE or ROMs root folder",
                        focused = focusedRow == ConsoleOnboardingNavigator.LIBRARY_PRIMARY_FOLDER_INDEX,
                        selected = !primaryPath.isNullOrBlank(),
                        accentColor = accentColor,
                        onClick = {
                            actions.onFocusRow(ConsoleOnboardingNavigator.LIBRARY_PRIMARY_FOLDER_INDEX)
                            actions.onConfirmRow(step, ConsoleOnboardingNavigator.LIBRARY_PRIMARY_FOLDER_INDEX)
                        },
                        trailing = {
                            Text(
                                text = if (primaryPath != null) "CHANGE" else "CHOOSE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = accentColor
                            )
                        }
                    )
                }
                if (context.hasRemovableSdCard) {
                    val sdIdx = ConsoleOnboardingNavigator.secondaryRomFolderRowIndex(context)
                    item(key = "lib_secondary") {
                        OnboardingOptionCard(
                            icon = Icons.Rounded.SdStorage,
                            title = "SD Card ROM Folder",
                            subtitle = secondaryPath ?: "Optional second library on your removable microSD card",
                            focused = focusedRow == sdIdx,
                            selected = !secondaryPath.isNullOrBlank(),
                            accentColor = accentColor,
                            onClick = {
                                actions.onFocusRow(sdIdx)
                                actions.onConfirmRow(step, sdIdx)
                            },
                            trailing = {
                                Text(
                                    text = if (secondaryPath != null) "CHANGE" else "ADD",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = accentColor
                                )
                            }
                        )
                    }
                }
                val scanIdx = ConsoleOnboardingNavigator.scanRomsRowIndex(context)
                item(key = "lib_scan") {
                    val busy = settingsUiState.isScanningRoms
                    OnboardingOptionCard(
                        icon = Icons.Rounded.Sync,
                        title = if (busy) "Scanning ROM Library…" else "Scan ROM Library Now",
                        subtitle = settingsUiState.romScanSummary.ifBlank {
                            "Index installed consoles and ROMs immediately (or press Y anytime on this step)."
                        },
                        focused = focusedRow == scanIdx,
                        selected = false,
                        accentColor = LauncherColors.StatusGreen,
                        onClick = {
                            actions.onFocusRow(scanIdx)
                            actions.onConfirmRow(step, scanIdx)
                        },
                        trailing = {
                            if (busy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = accentColor
                                )
                            } else {
                                ControllerGlyph(button = "Y", tint = LauncherColors.StatusGreen, scale = 0.85f)
                            }
                        }
                    )
                }
            }

            OnboardingStep.ARTWORK_MEDIA_SCRAPER -> {
                item(key = "media_console_view") {
                    OnboardingOptionCard(
                        icon = Icons.Rounded.ViewCarousel,
                        title = "Console Menu View",
                        subtitle = "Choose Carousel, adaptive Grid, or List (incl. 3D Cylinder) for consoles.",
                        focused = focusedRow == ConsoleOnboardingNavigator.MEDIA_CONSOLE_VIEW_INDEX,
                        selected = false,
                        accentColor = accentColor,
                        onClick = {
                            actions.onFocusRow(ConsoleOnboardingNavigator.MEDIA_CONSOLE_VIEW_INDEX)
                            actions.onStepDelta(step, ConsoleOnboardingNavigator.MEDIA_CONSOLE_VIEW_INDEX, true)
                        },
                        trailing = {
                            ConsoleChevronStepper(
                                valueText = prefs.consoleViewMode.label,
                                focused = focusedRow == ConsoleOnboardingNavigator.MEDIA_CONSOLE_VIEW_INDEX,
                                accentColor = accentColor,
                                onStepPrev = { actions.onStepDelta(step, ConsoleOnboardingNavigator.MEDIA_CONSOLE_VIEW_INDEX, false) },
                                onStepNext = { actions.onStepDelta(step, ConsoleOnboardingNavigator.MEDIA_CONSOLE_VIEW_INDEX, true) }
                            )
                        }
                    )
                }
                item(key = "media_game_view") {
                    OnboardingOptionCard(
                        icon = Icons.Rounded.ViewCarousel,
                        title = "Game Library View",
                        subtitle = "Default presentation inside each console's game list.",
                        focused = focusedRow == ConsoleOnboardingNavigator.MEDIA_GAME_VIEW_INDEX,
                        selected = false,
                        accentColor = accentColor,
                        onClick = {
                            actions.onFocusRow(ConsoleOnboardingNavigator.MEDIA_GAME_VIEW_INDEX)
                            actions.onStepDelta(step, ConsoleOnboardingNavigator.MEDIA_GAME_VIEW_INDEX, true)
                        },
                        trailing = {
                            ConsoleChevronStepper(
                                valueText = prefs.gamesViewMode.label,
                                focused = focusedRow == ConsoleOnboardingNavigator.MEDIA_GAME_VIEW_INDEX,
                                accentColor = accentColor,
                                onStepPrev = { actions.onStepDelta(step, ConsoleOnboardingNavigator.MEDIA_GAME_VIEW_INDEX, false) },
                                onStepNext = { actions.onStepDelta(step, ConsoleOnboardingNavigator.MEDIA_GAME_VIEW_INDEX, true) }
                            )
                        }
                    )
                }
                item(key = "media_box_art") {
                    OnboardingOptionCard(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Preferred Box Art Style",
                        subtitle = "Use 3D rendered boxes in Grid/List/Details (Games Carousel always renders true 3D boxes).",
                        focused = focusedRow == ConsoleOnboardingNavigator.MEDIA_BOX_ART_INDEX,
                        selected = prefs.prefer3dBoxArt,
                        accentColor = accentColor,
                        onClick = {
                            actions.onFocusRow(ConsoleOnboardingNavigator.MEDIA_BOX_ART_INDEX)
                            actions.onConfirmRow(step, ConsoleOnboardingNavigator.MEDIA_BOX_ART_INDEX)
                        },
                        trailing = {
                            ConsoleChevronStepper(
                                valueText = if (prefs.prefer3dBoxArt) "3D Box" else "2D Flat",
                                focused = focusedRow == ConsoleOnboardingNavigator.MEDIA_BOX_ART_INDEX,
                                accentColor = accentColor,
                                onStepPrev = { actions.onStepDelta(step, ConsoleOnboardingNavigator.MEDIA_BOX_ART_INDEX, false) },
                                onStepNext = { actions.onStepDelta(step, ConsoleOnboardingNavigator.MEDIA_BOX_ART_INDEX, true) }
                            )
                        }
                    )
                }
                item(key = "media_video_preview") {
                    val enabled = prefs.launchBoxScraperConfig.videoPreview
                    OnboardingOptionCard(
                        icon = Icons.Rounded.Videocam,
                        title = "Scrape LaunchBox Video Previews",
                        subtitle = "Automatically resolve & cache muted trailer previews for Screen 2 idle playback.",
                        focused = focusedRow == ConsoleOnboardingNavigator.MEDIA_VIDEO_PREVIEW_INDEX,
                        selected = enabled,
                        accentColor = accentColor,
                        onClick = {
                            actions.onFocusRow(ConsoleOnboardingNavigator.MEDIA_VIDEO_PREVIEW_INDEX)
                            actions.onConfirmRow(step, ConsoleOnboardingNavigator.MEDIA_VIDEO_PREVIEW_INDEX)
                        },
                        trailing = {
                            ConsolePillSwitch(checked = enabled, accentColor = accentColor)
                        }
                    )
                }
                item(key = "media_auto_scrape") {
                    val enabled = onboardingState.autoScrapeOnFinish
                    OnboardingOptionCard(
                        icon = Icons.Rounded.Sync,
                        title = "Auto-Scrape Missing Media on Finish",
                        subtitle = "Kick off a background scan or missing-artwork scrape right after entering ArcDS.",
                        focused = focusedRow == ConsoleOnboardingNavigator.MEDIA_AUTO_SCRAPE_INDEX,
                        selected = enabled,
                        accentColor = accentColor,
                        onClick = {
                            actions.onFocusRow(ConsoleOnboardingNavigator.MEDIA_AUTO_SCRAPE_INDEX)
                            actions.onToggleAutoScrapeOnFinish()
                        },
                        trailing = {
                            ConsolePillSwitch(checked = enabled, accentColor = accentColor)
                        }
                    )
                }
            }

            OnboardingStep.SERVICES_IGNITION -> {
                val rommLinked = prefs.rommBaseUrl.isNotBlank()
                val raLinked = prefs.raUsername.isNotBlank() && prefs.raApiKey.isNotBlank()
                item(key = "svc_romm") {
                    OnboardingOptionCard(
                        icon = Icons.Rounded.CloudSync,
                        title = "RomM Cloud Server",
                        subtitle = if (rommLinked) "Connected to ${prefs.rommBaseUrl}" else "Optional — browse & download ROMs directly from your self-hosted RomM server.",
                        focused = focusedRow == ConsoleOnboardingNavigator.SERVICES_ROMM_INDEX,
                        selected = rommLinked,
                        accentColor = if (rommLinked) LauncherColors.StatusGreen else accentColor,
                        onClick = {
                            actions.onFocusRow(ConsoleOnboardingNavigator.SERVICES_ROMM_INDEX)
                            actions.onConfirmRow(step, ConsoleOnboardingNavigator.SERVICES_ROMM_INDEX)
                        },
                        trailing = {
                            Text(
                                text = if (rommLinked) "LINKED" else "SIGN IN",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = if (rommLinked) LauncherColors.StatusGreen else accentColor
                            )
                        }
                    )
                }
                item(key = "svc_ra") {
                    OnboardingOptionCard(
                        icon = Icons.Rounded.EmojiEvents,
                        title = "RetroAchievements",
                        subtitle = if (raLinked) "Signed in as ${prefs.raUsername}" else "Optional — track live achievements, badges, and mastery progress on Screen 2.",
                        focused = focusedRow == ConsoleOnboardingNavigator.SERVICES_RA_INDEX,
                        selected = raLinked,
                        accentColor = if (raLinked) LauncherColors.StatusGreen else accentColor,
                        onClick = {
                            actions.onFocusRow(ConsoleOnboardingNavigator.SERVICES_RA_INDEX)
                            actions.onConfirmRow(step, ConsoleOnboardingNavigator.SERVICES_RA_INDEX)
                        },
                        trailing = {
                            Text(
                                text = if (raLinked) "LINKED" else "SIGN IN",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = if (raLinked) LauncherColors.StatusGreen else accentColor
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    focused: Boolean,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val borderColor by animateColorAsState(
        targetValue = when {
            focused -> accentColor
            selected -> accentColor.copy(alpha = 0.50f)
            else -> theme.hairlineBorder
        },
        animationSpec = if (reduceMotion) snap() else tween(140),
        label = "onboardingCardBorder"
    )
    val bgColor = when {
        focused -> accentColor.copy(alpha = if (theme.isLight) 0.14f else 0.18f)
        selected -> theme.cardSurfaceStrong.copy(alpha = if (theme.isLight) 0.88f else 0.72f)
        else -> theme.cardSurface.copy(alpha = if (theme.isLight) 0.76f else 0.58f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(ConsolePlateShapes.Control)
            .background(bgColor)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = borderColor,
                shape = ConsolePlateShapes.Control
            )
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(accentColor.copy(alpha = if (focused || selected) 0.22f else 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (focused || selected) accentColor else theme.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontWeight = if (focused) FontWeight.ExtraBold else FontWeight.SemiBold,
                    fontSize = 13.5.sp
                ),
                color = if (focused) theme.textStrong else LauncherColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.2.sp,
                    lineHeight = 14.5.sp
                ),
                color = theme.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailing()
    }
}

@Composable
private fun OnboardingSelectedBadge(
    selected: Boolean,
    accentColor: Color
) {
    if (selected) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(accentColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
    } else {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .border(1.4.dp, LocalConsoleTheme.current.hairlineBorder, CircleShape)
        )
    }
}

@Composable
private fun OnboardingHeroSchematicCard(
    step: OnboardingStep,
    onboardingState: OnboardingUiState,
    settingsUiState: SettingsUiState,
    accentColor: Color,
    hasSecondaryHardware: Boolean,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val prefs = settingsUiState.preferences

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        theme.cardSurfaceStrong.copy(alpha = if (theme.isLight) 0.90f else 0.78f),
                        theme.cardSurface.copy(alpha = if (theme.isLight) 0.80f else 0.62f)
                    )
                )
            )
            .border(
                width = 1.2.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        accentColor.copy(alpha = 0.55f),
                        theme.hairlineBorder
                    )
                ),
                shape = RoundedCornerShape(18.dp)
            )
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = step.tabLabel.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    letterSpacing = 1.6.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = accentColor
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                when (step) {
                    OnboardingStep.WELCOME_CONTROLS -> {
                        val activePreset = ControllerLayoutPreset.resolve(prefs.buttonGlyphStyle, prefs.swapFaceButtons)
                        val previewPreset = ControllerLayoutPreset.entries.getOrNull(onboardingState.focusedRowIndex)
                            ?: activePreset
                        val previewStyle = previewPreset.glyphStyle
                        val diamond = ControllerGlyphSpecResolver.faceDiamondFor(previewStyle)
                        val confirmPosLabel = if (previewPreset.swapFaceButtons) "Bottom Confirm" else "Right Confirm"
                        val backPosLabel = if (previewPreset.swapFaceButtons) "Right Back" else "Bottom Back"
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                ControllerGlyph(
                                    button = "LB",
                                    scale = 1.05f,
                                    styleOverride = previewStyle,
                                    bypassSwap = true
                                )
                                ControllerGlyph(
                                    button = "RB",
                                    scale = 1.05f,
                                    styleOverride = previewStyle,
                                    bypassSwap = true
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                ControllerGlyph(
                                    button = diamond.topToken,
                                    scale = 1.25f,
                                    styleOverride = previewStyle,
                                    bypassSwap = true
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                                    ControllerGlyph(
                                        button = diamond.leftToken,
                                        scale = 1.25f,
                                        styleOverride = previewStyle,
                                        bypassSwap = true
                                    )
                                    ControllerGlyph(
                                        button = diamond.rightToken,
                                        scale = 1.25f,
                                        styleOverride = previewStyle,
                                        bypassSwap = true
                                    )
                                }
                                ControllerGlyph(
                                    button = diamond.bottomToken,
                                    scale = 1.25f,
                                    styleOverride = previewStyle,
                                    bypassSwap = true
                                )
                            }
                            Text(
                                text = previewPreset.displayName,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = theme.textStrong,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ControllerGlyph(
                                    button = "A",
                                    actionLabel = "Confirm",
                                    scale = 0.82f,
                                    styleOverride = previewStyle,
                                    bypassSwap = true
                                )
                                ControllerGlyph(
                                    button = "B",
                                    actionLabel = "Back",
                                    scale = 0.82f,
                                    styleOverride = previewStyle,
                                    bypassSwap = true
                                )
                            }
                            Text(
                                text = "$confirmPosLabel • $backPosLabel",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 9.5.sp
                                ),
                                color = theme.textMuted,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }

                    OnboardingStep.DISPLAY_TOPOLOGY -> {
                        val isDualSelected = prefs.screenModePreference == ScreenModePreference.REAL_DUAL_DISPLAY ||
                            (prefs.screenModePreference == ScreenModePreference.AUTO && hasSecondaryHardware)
                        DisplayTopologySchematicGraphic(
                            isDualMode = isDualSelected,
                            swapped = prefs.swapDisplays && hasSecondaryHardware,
                            accentColor = accentColor,
                            modifier = Modifier.size(width = 186.dp, height = 148.dp)
                        )
                    }

                    OnboardingStep.PERMISSIONS_READINESS -> {
                        val snap = settingsUiState.permissionsReadiness
                        val reduceMotion = LocalReduceMotion.current
                        val progress by animateFloatAsState(
                            targetValue = if (snap.totalCount == 0) 1f else snap.grantedCount.toFloat() / snap.totalCount,
                            animationSpec = if (reduceMotion) snap() else tween(260),
                            label = "permRing"
                        )
                        val ringColor = if (snap.allGranted) LauncherColors.StatusGreen else accentColor
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(134.dp)) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 9.dp.toPx()
                                drawArc(
                                    color = ringColor.copy(alpha = 0.16f),
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(stroke)
                                )
                                drawArc(
                                    color = ringColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * progress,
                                    useCenter = false,
                                    style = Stroke(stroke)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${snap.grantedCount}/${snap.totalCount}",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = ringColor
                                )
                                Text(
                                    text = if (snap.allGranted) "ALL READY" else "READY",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontSize = 10.sp
                                    ),
                                    color = theme.textSecondary
                                )
                            }
                        }
                    }

                    OnboardingStep.APPEARANCE_AMBIENCE -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 166.dp, height = 96.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                theme.pageBackground,
                                                accentColor.copy(alpha = 0.30f),
                                                theme.cardSurfaceStrong
                                            )
                                        )
                                    )
                                    .border(1.2.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = prefs.themePack.displayName.uppercase(),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = CollectorHudMonoFontFamily,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = theme.textStrong
                                    )
                                    Text(
                                        text = prefs.animatedBackground.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = theme.textSecondary
                                    )
                                }
                            }
                            Text(
                                text = "${prefs.backgroundMotionMode.displayName} • ${if (prefs.uiSfxEnabled) prefs.uiSoundPack.displayName else "Muted"}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                                color = theme.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    OnboardingStep.LIBRARY_STORAGE -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(62.dp)
                            )
                            Text(
                                text = prefs.romRootFolderUri?.let(StorageUriUtils::friendlyFolderName)
                                    ?: "No folder chosen",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = theme.textStrong,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    OnboardingStep.ARTWORK_MEDIA_SCRAPER -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box3DSchematicGraphic(
                                prefer3d = prefs.prefer3dBoxArt,
                                videoEnabled = prefs.launchBoxScraperConfig.videoPreview,
                                accentColor = accentColor,
                                modifier = Modifier.size(width = 160.dp, height = 112.dp)
                            )
                            Text(
                                text = "${prefs.consoleViewMode.label} / ${prefs.gamesViewMode.label}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = theme.textStrong
                            )
                        }
                    }

                    OnboardingStep.SERVICES_IGNITION -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RocketLaunch,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(58.dp)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SummaryChip(
                                    label = if (prefs.screenModePreference == ScreenModePreference.SINGLE_LANDSCAPE) "Single" else "Dual",
                                    accentColor = accentColor
                                )
                                SummaryChip(label = prefs.themePack.displayName, accentColor = accentColor)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SummaryChip(
                                    label = if (prefs.launchBoxScraperConfig.videoPreview) "Video ON" else "Video OFF",
                                    accentColor = if (prefs.launchBoxScraperConfig.videoPreview) LauncherColors.StatusGreen else theme.textMuted
                                )
                                SummaryChip(
                                    label = if (onboardingState.autoScrapeOnFinish) "Auto-Scrape" else "Manual",
                                    accentColor = accentColor
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = when (step) {
                    OnboardingStep.DISPLAY_TOPOLOGY ->
                        if (hasSecondaryHardware) "Secondary display detected" else "Single display detected"
                    OnboardingStep.PERMISSIONS_READINESS ->
                        if (settingsUiState.shizukuStatus.isReady) "Shizuku service ready" else "Standard Android flow"
                    OnboardingStep.SERVICES_IGNITION -> "Ready to launch ArcDS"
                    else -> "Change anytime in Settings"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 10.sp
                ),
                color = theme.textMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SummaryChip(label: String, accentColor: Color) {
    Text(
        text = label.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = CollectorHudMonoFontFamily,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold
        ),
        color = accentColor,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(accentColor.copy(alpha = 0.14f))
            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    )
}

@Composable
private fun DisplayTopologySchematicGraphic(
    isDualMode: Boolean,
    swapped: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    Canvas(modifier = modifier) {
        val strokeColor = theme.textSecondary.copy(alpha = 0.55f)
        if (isDualMode) {
            val w = size.width * 0.72f
            val h = size.height * 0.40f
            val left = (size.width - w) / 2f
            val topTop = size.height * 0.06f
            val btmTop = size.height * 0.54f
            // Top screen
            drawRoundRect(
                color = (if (swapped) Color.Transparent else accentColor.copy(alpha = 0.24f)),
                topLeft = Offset(left, topTop),
                size = Size(w, h),
                cornerRadius = CornerRadius(10.dp.toPx())
            )
            drawRoundRect(
                color = if (swapped) strokeColor else accentColor,
                topLeft = Offset(left, topTop),
                size = Size(w, h),
                cornerRadius = CornerRadius(10.dp.toPx()),
                style = Stroke(2.4.dp.toPx())
            )
            // Hinge line
            drawLine(
                color = strokeColor,
                start = Offset(left + 12f, size.height * 0.50f),
                end = Offset(left + w - 12f, size.height * 0.50f),
                strokeWidth = 3f
            )
            // Bottom companion screen
            drawRoundRect(
                color = (if (swapped) accentColor.copy(alpha = 0.24f) else accentColor.copy(alpha = 0.12f)),
                topLeft = Offset(left, btmTop),
                size = Size(w, h),
                cornerRadius = CornerRadius(10.dp.toPx())
            )
            drawRoundRect(
                color = if (swapped) accentColor else strokeColor,
                topLeft = Offset(left, btmTop),
                size = Size(w, h),
                cornerRadius = CornerRadius(10.dp.toPx()),
                style = Stroke(2.2.dp.toPx())
            )
        } else {
            val w = size.width * 0.88f
            val h = size.height * 0.62f
            val left = (size.width - w) / 2f
            val top = (size.height - h) / 2f
            drawRoundRect(
                color = accentColor.copy(alpha = 0.22f),
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = CornerRadius(12.dp.toPx())
            )
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = CornerRadius(12.dp.toPx()),
                style = Stroke(2.6.dp.toPx())
            )
            // 50/50 split divider
            drawLine(
                color = accentColor.copy(alpha = 0.6f),
                start = Offset(left + w * 0.5f, top + 12f),
                end = Offset(left + w * 0.5f, top + h - 12f),
                strokeWidth = 2f
            )
        }
    }
}

@Composable
private fun Box3DSchematicGraphic(
    prefer3d: Boolean,
    videoEnabled: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    Canvas(modifier = modifier) {
        val boxW = size.width * 0.48f
        val boxH = size.height * 0.82f
        val left = size.width * 0.28f
        val top = size.height * 0.09f
        if (prefer3d) {
            val spineW = 14.dp.toPx()
            drawRoundRect(
                color = accentColor.copy(alpha = 0.34f),
                topLeft = Offset(left - spineW, top + 4f),
                size = Size(spineW, boxH - 8f),
                cornerRadius = CornerRadius(4.dp.toPx())
            )
        }
        drawRoundRect(
            color = accentColor.copy(alpha = 0.20f),
            topLeft = Offset(left, top),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(8.dp.toPx())
        )
        drawRoundRect(
            color = accentColor,
            topLeft = Offset(left, top),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(8.dp.toPx()),
            style = Stroke(2.2.dp.toPx())
        )
        if (videoEnabled) {
            drawCircle(
                color = LauncherColors.StatusGreen,
                radius = 12.dp.toPx(),
                center = Offset(left + boxW - 6.dp.toPx(), top + boxH - 6.dp.toPx())
            )
            drawCircle(
                color = theme.pageBackground,
                radius = 12.dp.toPx(),
                center = Offset(left + boxW - 6.dp.toPx(), top + boxH - 6.dp.toPx()),
                style = Stroke(2.dp.toPx())
            )
        }
    }
}

/**
 * Synchronized Screen 2 Companion Onboarding Showcase rendered on the bottom display
 * while the 7-step Onboarding Wizard is open on Screen 1.
 */
@Composable
fun CompanionOnboardingShowcase(
    onboardingState: OnboardingUiState,
    settingsUiState: SettingsUiState,
    systemStatus: SystemStatusSnapshot,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val prefs = settingsUiState.preferences
    val accent = ConsolePlatformPalette.spotlightStyleForConsoleOrSignature(null).primaryAccent
    val step = onboardingState.currentStep
    val hasSecondaryHardware = settingsUiState.displayState.hasSecondaryDisplay ||
        settingsUiState.displayState.activeMode == com.kvn92.arcds.data.model.ActiveScreenMode.REAL_DUAL_DISPLAY

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("companion_onboarding_showcase")
    ) {
        AtmosphericBackdrop(
            artUrl = null,
            platformStyle = ConsolePlatformPalette.spotlightStyleForConsoleOrSignature(null),
            wallpaperUrl = null,
            animatedBackground = prefs.animatedBackground,
            backgroundMotion = prefs.backgroundMotionMode,
            pauseAnimation = prefs.reduceMotion,
            backdropBrightnessPercent = if (theme.isLight) 100 else 86,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(theme.pageBackground.copy(alpha = if (theme.isLight) 0.56f else 0.62f))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ARCDS COMPANION • STEP ${onboardingState.stepIndex + 1}/${OnboardingStep.entries.size}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp
                    ),
                    color = accent
                )
                Text(
                    text = "${systemStatus.batteryPercent}% • ${systemStatus.clockText}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = theme.textSecondary
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(0.72f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OnboardingHeroSchematicCard(
                    step = step,
                    onboardingState = onboardingState,
                    settingsUiState = settingsUiState,
                    accentColor = accent,
                    hasSecondaryHardware = hasSecondaryHardware,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                )
                Text(
                    text = step.headline,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = theme.textStrong,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "This Companion display hosts live metadata, logo art, achievement tracking, timers, and the controller keyboard.",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OnboardingStep.entries.forEachIndexed { idx, _ ->
                    Box(
                        modifier = Modifier
                            .size(width = if (idx == onboardingState.stepIndex) 24.dp else 7.dp, height = 5.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    idx == onboardingState.stepIndex -> accent
                                    idx < onboardingState.stepIndex -> accent.copy(alpha = 0.50f)
                                    else -> theme.hairlineBorder
                                }
                            )
                    )
                }
            }
        }
    }
}
