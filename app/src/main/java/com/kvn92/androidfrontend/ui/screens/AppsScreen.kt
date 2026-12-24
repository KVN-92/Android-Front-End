package com.kvn92.androidfrontend.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.data.model.AppsGridLayoutMath
import com.kvn92.androidfrontend.ui.components.AppActionMenuDialog
import com.kvn92.androidfrontend.ui.components.AppShortcutCard
import com.kvn92.androidfrontend.ui.components.StylizedPageTitle
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.viewmodel.AppsFilter
import com.kvn92.androidfrontend.viewmodel.AppsUiState

@Composable
fun AppsScreen(
    uiState: AppsUiState,
    onAppClick: (Int) -> Unit,
    onAppLaunchFromMenu: (InstalledAppInfo) -> Unit = {},
    onTogglePinToHome: (InstalledAppInfo) -> Unit = {},
    onToggleAppInCollection: (collectionId: String, packageName: String) -> Unit = { _, _ -> },
    onDismissAppMenu: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val columns = AppsGridLayoutMath.COLUMNS
    val rows = AppsGridLayoutMath.VISIBLE_ROWS
    val itemsPerPage = AppsGridLayoutMath.ITEMS_PER_PAGE
    val totalPages = AppsGridLayoutMath.pageCount(uiState.filteredApps.size)
    val focusedPage = AppsGridLayoutMath.pageForIndex(uiState.focusedIndex).coerceIn(0, totalPages - 1)

    // Keep paged display synced with controller focus, while also allowing touch swipes/dots.
    var displayPage by remember(uiState.activeFilter, totalPages) {
        mutableIntStateOf(focusedPage)
    }
    LaunchedEffect(focusedPage) {
        displayPage = focusedPage
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StylizedPageTitle(
                title = "Apps",
                accentColor = accent,
                trailing = if (!uiState.isLoading && totalPages > 1) {
                    {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (p in 0 until totalPages) {
                                val selected = p == displayPage
                                Box(
                                    modifier = Modifier
                                        .size(if (selected) 8.dp else 6.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) accent else LauncherColors.TextMuted.copy(alpha = 0.45f))
                                        .clickable { displayPage = p }
                                )
                            }
                            Text(
                                text = "${displayPage + 1} / $totalPages",
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.TextSecondary,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                    }
                } else {
                    null
                }
            )

            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = accent)
                    }
                }
                uiState.filteredApps.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (uiState.activeFilter == AppsFilter.GAMES) {
                                "No installed apps are marked as games by Android."
                            } else {
                                "No launchable installed apps were found."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = LauncherColors.TextMuted
                        )
                    }
                }
                else -> {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .pointerInput(totalPages, displayPage) {
                                var dragAccum = 0f
                                detectVerticalDragGestures(
                                    onDragStart = { dragAccum = 0f },
                                    onVerticalDrag = { _, dragAmount -> dragAccum += dragAmount },
                                    onDragEnd = {
                                        if (dragAccum < -42f && displayPage < totalPages - 1) {
                                            displayPage += 1
                                        } else if (dragAccum > 42f && displayPage > 0) {
                                            displayPage -= 1
                                        }
                                    }
                                )
                            }
                    ) {
                        val spacingDp = 8f
                        // Reserve padding so focused card lift/glow border is never clipped.
                        val innerPaddingDp = 6f
                        val metrics = AppsGridLayoutMath.computeMetrics(
                            viewportHeightDp = maxHeight.value,
                            spacingDp = spacingDp,
                            innerPaddingDp = innerPaddingDp
                        )

                        AnimatedContent(
                            targetState = displayPage,
                            transitionSpec = {
                                val movingDown = targetState > initialState
                                (fadeIn(tween(150)) + slideInVertically(tween(180)) { h ->
                                    if (movingDown) h / 5 else -h / 5
                                }).togetherWith(
                                    fadeOut(tween(110)) + slideOutVertically(tween(140)) { h ->
                                        if (movingDown) -h / 6 else h / 6
                                    }
                                )
                            },
                            modifier = Modifier.fillMaxSize(),
                            label = "appsPagedGridTransition"
                        ) { page ->
                            val startIndex = AppsGridLayoutMath.pageStartIndex(page)
                            val pageApps = uiState.filteredApps.drop(startIndex).take(itemsPerPage)

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(vertical = innerPaddingDp.dp, horizontal = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(spacingDp.dp)
                            ) {
                                for (row in 0 until rows) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(metrics.tileHeightDp.dp),
                                        horizontalArrangement = Arrangement.spacedBy(spacingDp.dp)
                                    ) {
                                        for (col in 0 until columns) {
                                            val localIndex = row * columns + col
                                            val app = pageApps.getOrNull(localIndex)
                                            if (app != null) {
                                                val globalIndex = startIndex + localIndex
                                                AppShortcutCard(
                                                    appInfo = app,
                                                    focused = globalIndex == uiState.focusedIndex,
                                                    onClick = { onAppClick(globalIndex) },
                                                    tileHeight = metrics.tileHeightDp.dp,
                                                    cleanConsoleTile = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            } else {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        uiState.actionMenuApp?.let { app ->
            AppActionMenuDialog(
                app = app,
                collections = uiState.collections,
                onLaunch = { onAppLaunchFromMenu(app) },
                onTogglePinToHome = { onTogglePinToHome(app) },
                onToggleInCollection = { colId -> onToggleAppInCollection(colId, app.shortcut.packageName) },
                onDismiss = onDismissAppMenu
            )
        }
    }
}
