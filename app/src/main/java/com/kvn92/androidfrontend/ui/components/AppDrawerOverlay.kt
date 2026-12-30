package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Velocity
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
import kotlinx.coroutines.launch

/**
 * Single-Screen full-screen App Drawer (X button or swipe up from bottom edge).
 * Opens by sliding smoothly from bottom up, supports smooth 60 FPS continuous touch scrolling,
 * and closes by sliding smoothly from top to bottom (including live finger-tracking pull-down).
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
    val enterDuration = if (reduceMotion) 0 else 300
    val exitDuration = if (reduceMotion) 0 else 260

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            animationSpec = tween(enterDuration, easing = FastOutSlowInEasing),
            initialOffsetY = { fullHeight -> fullHeight }
        ),
        exit = slideOutVertically(
            animationSpec = tween(exitDuration, easing = FastOutSlowInEasing),
            targetOffsetY = { fullHeight -> fullHeight }
        ),
        modifier = modifier.fillMaxSize()
    ) {
        val density = LocalDensity.current
        val dismissThresholdPx = with(density) { 82.dp.toPx() }
        val coroutineScope = rememberCoroutineScope()
        val gridState = rememberLazyGridState()
        val pullDownOffsetPx = remember { Animatable(0f) }

        LaunchedEffect(visible) {
            if (visible) {
                pullDownOffsetPx.snapTo(0f)
            }
        }

        val pullDownNestedConnection = remember(gridState, dismissThresholdPx) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    // When already pulled down partially, dragging back upward pushes the sheet back up first.
                    if (source == NestedScrollSource.UserInput && available.y < 0f && pullDownOffsetPx.value > 0f) {
                        val consumedY = available.y.coerceAtLeast(-pullDownOffsetPx.value)
                        coroutineScope.launch {
                            pullDownOffsetPx.snapTo((pullDownOffsetPx.value + consumedY).coerceAtLeast(0f))
                        }
                        return Offset(0f, consumedY)
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    // Pulling downward when the app grid is at the very top slides the drawer down smoothly.
                    val atTop = gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
                    if (source == NestedScrollSource.UserInput && atTop && available.y > 0f) {
                        coroutineScope.launch {
                            pullDownOffsetPx.snapTo((pullDownOffsetPx.value + available.y * 0.85f).coerceAtLeast(0f))
                        }
                        return Offset(0f, available.y)
                    }
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (pullDownOffsetPx.value > 0f) {
                        if (pullDownOffsetPx.value >= dismissThresholdPx || available.y > 900f) {
                            onDismiss()
                        } else {
                            pullDownOffsetPx.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                            )
                        }
                        return available
                    }
                    return Velocity.Zero
                }
            }
        }

        CompositionLocalProvider(LocalPlatformStyle provides ConsolePlatformPalette.appDrawerStyle) {
            val drawerBg = if (isOled) {
                Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF050811)))
            } else {
                Brush.verticalGradient(
                    listOf(
                        theme.background.copy(alpha = 0.99f),
                        theme.backgroundElevated.copy(alpha = 0.99f)
                    )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = pullDownOffsetPx.value
                    }
                    .nestedScroll(pullDownNestedConnection)
                    .background(drawerBg)
                    .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
                    .testTag("single_screen_app_drawer")
            ) {
                // Top drag handle bar for live finger-tracking slide-down to close
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .pointerInput(dismissThresholdPx) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { _, dragAmount ->
                                    coroutineScope.launch {
                                        pullDownOffsetPx.snapTo((pullDownOffsetPx.value + dragAmount).coerceAtLeast(0f))
                                    }
                                },
                                onDragEnd = {
                                    coroutineScope.launch {
                                        if (pullDownOffsetPx.value >= dismissThresholdPx * 0.7f) {
                                            onDismiss()
                                        } else {
                                            pullDownOffsetPx.animateTo(
                                                targetValue = 0f,
                                                animationSpec = tween(180, easing = FastOutSlowInEasing)
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    coroutineScope.launch {
                                        pullDownOffsetPx.animateTo(0f, tween(160))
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
                    gridState = gridState,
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
 * while Screen 1 retains full gamepad focus. Supports smooth 60 FPS continuous touch scrolling
 * and interactive top-to-bottom pull-down dismissal.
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
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 74.dp.toPx() }
    val coroutineScope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    val pullDownOffsetPx = remember { Animatable(0f) }

    val pullDownNestedConnection = remember(gridState, dismissThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y < 0f && pullDownOffsetPx.value > 0f) {
                    val consumedY = available.y.coerceAtLeast(-pullDownOffsetPx.value)
                    coroutineScope.launch {
                        pullDownOffsetPx.snapTo((pullDownOffsetPx.value + consumedY).coerceAtLeast(0f))
                    }
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                val atTop = gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
                if (source == NestedScrollSource.UserInput && atTop && available.y > 0f) {
                    coroutineScope.launch {
                        pullDownOffsetPx.snapTo((pullDownOffsetPx.value + available.y * 0.85f).coerceAtLeast(0f))
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pullDownOffsetPx.value > 0f) {
                    if (pullDownOffsetPx.value >= dismissThresholdPx || available.y > 850f) {
                        onDismiss()
                    } else {
                        pullDownOffsetPx.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                        )
                    }
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    CompositionLocalProvider(LocalPlatformStyle provides ConsolePlatformPalette.appDrawerStyle) {
        val bgBrush = if (isOled) {
            Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF050811)))
        } else {
            Brush.verticalGradient(
                listOf(
                    theme.background.copy(alpha = 0.99f),
                    theme.backgroundElevated.copy(alpha = 0.99f)
                )
            )
        }
        Column(
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = pullDownOffsetPx.value
                }
                .nestedScroll(pullDownNestedConnection)
                .background(bgBrush)
                .testTag("companion_screen2_app_drawer")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .pointerInput(dismissThresholdPx) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, dragAmount ->
                                coroutineScope.launch {
                                    pullDownOffsetPx.snapTo((pullDownOffsetPx.value + dragAmount).coerceAtLeast(0f))
                                }
                            },
                            onDragEnd = {
                                coroutineScope.launch {
                                    if (pullDownOffsetPx.value >= dismissThresholdPx * 0.65f) {
                                        onDismiss()
                                    } else {
                                        pullDownOffsetPx.animateTo(
                                            targetValue = 0f,
                                            animationSpec = tween(180, easing = FastOutSlowInEasing)
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                coroutineScope.launch {
                                    pullDownOffsetPx.animateTo(0f, tween(160))
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.32f))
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
                gridState = gridState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

/**
 * Bottom-edge swipe-up touch zone for opening the App Drawer cleanly from bottom up.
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
