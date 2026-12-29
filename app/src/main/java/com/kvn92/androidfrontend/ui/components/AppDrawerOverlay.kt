package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.data.model.AppLaunchScreen
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.PreferredAppScreen
import com.kvn92.androidfrontend.ui.screens.AppsScreen
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import com.kvn92.androidfrontend.viewmodel.AppsFilter
import com.kvn92.androidfrontend.viewmodel.AppsUiState

/**
 * Single-Screen full-screen App Drawer (SELECT or swipe up from bottom edge).
 * Glides up cleanly from the bottom preserving the exact AppsScreen curved rail + A-Z grid look.
 */
@Composable
fun SingleScreenAppDrawerOverlay(
    visible: Boolean,
    uiState: AppsUiState,
    onDismiss: () -> Unit,
    onToggleInlineSearch: () -> Unit,
    onInlineSearchQueryChange: (String) -> Unit,
    onAppClick: (Int) -> Unit,
    onAppLongPress: (Int) -> Unit,
    onSelectCategory: (AppsFilter, Boolean) -> Unit,
    onSelectAlphabetBucket: (Char) -> Unit,
    onAppLaunchFromMenu: (InstalledAppInfo) -> Unit,
    onAppLaunchOnScreen: (InstalledAppInfo, AppLaunchScreen) -> Unit,
    onSetAppPreferredScreen: (InstalledAppInfo, PreferredAppScreen) -> Unit,
    onTogglePinToHome: (InstalledAppInfo) -> Unit,
    onToggleAppInCollection: (String, String) -> Unit,
    onDismissAppMenu: () -> Unit,
    onRefreshClick: () -> Unit,
    isTouchOnlyMode: Boolean = false,
    showFloatingPrompts: Boolean = true,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val enterDuration = if (reduceMotion) 0 else 320
    val exitDuration = if (reduceMotion) 0 else 260

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            animationSpec = tween(enterDuration, easing = FastOutSlowInEasing),
            initialOffsetY = { it }
        ) + fadeIn(tween(if (reduceMotion) 0 else 200)),
        exit = slideOutVertically(
            animationSpec = tween(exitDuration, easing = FastOutSlowInEasing),
            targetOffsetY = { it }
        ) + fadeOut(tween(if (reduceMotion) 0 else 180)),
        modifier = modifier.fillMaxSize()
    ) {
        CompositionLocalProvider(LocalPlatformStyle provides ConsolePlatformPalette.appDrawerStyle) {
            val drawerBg = if (isOled) {
                Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF050811)))
            } else {
                Brush.verticalGradient(
                    listOf(
                        theme.background.copy(alpha = 0.98f),
                        theme.backgroundElevated.copy(alpha = 0.98f)
                    )
                )
            }
            var swipeDownAccum by remember { mutableFloatStateOf(0f) }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(drawerBg)
                    .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
                    .testTag("single_screen_app_drawer")
            ) {
                // Top drag handle bar for swipe-down to close
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = { swipeDownAccum = 0f },
                                onVerticalDrag = { _, dragAmount ->
                                    swipeDownAccum += dragAmount
                                    if (swipeDownAccum > 56f) {
                                        swipeDownAccum = -9999f
                                        onDismiss()
                                    }
                                }
                            )
                        }
                        .testTag("app_drawer_top_drag_bar"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.34f))
                    )
                }

                AppsScreen(
                    uiState = uiState,
                    onAppClick = onAppClick,
                    onAppLongPress = onAppLongPress,
                    onSelectCategory = onSelectCategory,
                    onSelectAlphabetBucket = onSelectAlphabetBucket,
                    onAppLaunchFromMenu = onAppLaunchFromMenu,
                    onAppLaunchOnScreen = onAppLaunchOnScreen,
                    onSetAppPreferredScreen = onSetAppPreferredScreen,
                    onTogglePinToHome = onTogglePinToHome,
                    onToggleAppInCollection = onToggleAppInCollection,
                    onDismissAppMenu = onDismissAppMenu,
                    onRefreshClick = onRefreshClick,
                    isTouchOnlyMode = isTouchOnlyMode,
                    showFloatingPrompts = showFloatingPrompts,
                    showDrawerControls = true,
                    onToggleInlineSearch = onToggleInlineSearch,
                    onInlineSearchQueryChange = onInlineSearchQueryChange,
                    onCloseDrawer = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
}

/**
 * Dual-Screen touch-only App Drawer rendered on Screen 2 (CompanionSurfaceMode.APP_DRAWER)
 * while Screen 1 retains full gamepad focus.
 */
@Composable
fun CompanionAppDrawerSurface(
    uiState: AppsUiState,
    onDismiss: () -> Unit,
    onToggleInlineSearch: () -> Unit,
    onInlineSearchQueryChange: (String) -> Unit,
    onAppClick: (Int) -> Unit,
    onAppLongPress: (Int) -> Unit,
    onSelectCategory: (AppsFilter, Boolean) -> Unit,
    onSelectAlphabetBucket: (Char) -> Unit,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    var swipeDownAccum by remember { mutableFloatStateOf(0f) }

    CompositionLocalProvider(LocalPlatformStyle provides ConsolePlatformPalette.appDrawerStyle) {
        val bgBrush = if (isOled) {
            Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF050811)))
        } else {
            Brush.verticalGradient(
                listOf(
                    theme.background.copy(alpha = 0.98f),
                    theme.backgroundElevated.copy(alpha = 0.98f)
                )
            )
        }
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(bgBrush)
                .testTag("companion_screen2_app_drawer")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { swipeDownAccum = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                swipeDownAccum += dragAmount
                                if (swipeDownAccum > 52f) {
                                    swipeDownAccum = -9999f
                                    onDismiss()
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.30f))
                )
            }

            AppsScreen(
                uiState = uiState,
                onAppClick = onAppClick,
                onAppLongPress = onAppLongPress,
                onSelectCategory = onSelectCategory,
                onSelectAlphabetBucket = onSelectAlphabetBucket,
                onRefreshClick = onRefreshClick,
                isTouchOnlyMode = true,
                showFloatingPrompts = false,
                showDrawerControls = true,
                onToggleInlineSearch = onToggleInlineSearch,
                onInlineSearchQueryChange = onInlineSearchQueryChange,
                onCloseDrawer = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

/**
 * Bottom-edge swipe-up touch zone for opening the Single-Screen App Drawer.
 */
@Composable
fun AppDrawerBottomSwipeTrigger(
    onOpenAppDrawer: () -> Unit,
    modifier: Modifier = Modifier
) {
    var swipeUpAccum by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
            .height(24.dp)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { swipeUpAccum = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        swipeUpAccum += dragAmount
                        if (swipeUpAccum < -34f) {
                            swipeUpAccum = 9999f
                            onOpenAppDrawer()
                        }
                    }
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onOpenAppDrawer
            )
            .testTag("app_drawer_bottom_swipe_trigger"),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .padding(bottom = 5.dp)
                .width(46.dp)
                .height(3.5.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.16f))
        )
    }
}
