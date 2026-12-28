package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.data.model.ActionDrawerTab
import com.kvn92.androidfrontend.data.model.AppLaunchScreen
import com.kvn92.androidfrontend.data.model.AppQuickDrawerRow
import com.kvn92.androidfrontend.data.model.CREATE_COLLECTION_PRESETS
import com.kvn92.androidfrontend.data.model.GameCollection
import com.kvn92.androidfrontend.data.model.PreferredAppScreen
import com.kvn92.androidfrontend.data.model.buildAppQuickDrawerRows
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle

@Composable
fun CreateCollectionDialog(
    onCreate: (name: String, pinToHome: Boolean) -> Unit,
    onDismiss: () -> Unit,
    presetNames: List<String> = CREATE_COLLECTION_PRESETS,
    presetIndex: Int = 0,
    pinToHome: Boolean = false,
    focusedRow: Int = 0,
    draftName: String? = null,
    openKeyboardPulse: Long = 0L,
    onDraftNameChange: (String) -> Unit = {},
    onCyclePreset: (Int) -> Unit = {},
    onTogglePin: () -> Unit = {},
    onKeyboardDone: () -> Unit = {}
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val safePreset = presetNames.getOrElse(presetIndex.coerceIn(0, (presetNames.size - 1).coerceAtLeast(0))) { "Favorites+" }
    var localDraft by remember { mutableStateOf(draftName ?: safePreset) }
    var lastPresetIndex by remember { mutableStateOf(presetIndex) }
    LaunchedEffect(presetIndex) {
        if (presetIndex != lastPresetIndex) {
            lastPresetIndex = presetIndex
            val nextPreset = presetNames.getOrElse(presetIndex) { safePreset }
            localDraft = nextPreset
            onDraftNameChange(nextPreset)
        }
    }
    val effectiveDraft = draftName ?: localDraft

    val isTouchOnlyMode = LocalIsTouchOnlyMode.current
    ConsoleModalFrame(
        title = "New Collection",
        subtitle = if (isTouchOnlyMode) {
            "Pick a preset or type a custom collection name."
        } else {
            "◀/▶ cycle preset • Y type name • B Cancel • A Create"
        },
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 460.dp,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ConsoleModalActionButton(
                    glyphButton = "B",
                    label = "Cancel",
                    accentColor = LauncherColors.TextSecondary,
                    focused = focusedRow == 3,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                ConsoleModalActionButton(
                    glyphButton = "A",
                    label = "Create",
                    accentColor = accent,
                    focused = focusedRow == 2,
                    onClick = { onCreate(effectiveDraft.ifBlank { safePreset }, false) },
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    ) {
        DrawerStepperRow(
            title = "Preset Name",
            valueText = safePreset,
            accentColor = accent,
            focused = focusedRow == 0,
            onStepPrev = { onCyclePreset(-1) },
            onStepNext = { onCyclePreset(1) }
        )
        ConsoleDarkTextField(
            value = effectiveDraft,
            onValueChange = {
                localDraft = it
                onDraftNameChange(it)
            },
            placeholder = "Custom collection name...",
            keyboardTitle = "New Collection Name",
            accentColor = accent,
            singleLine = true,
            clearable = true,
            leading = if (isTouchOnlyMode) null else {
                { ControllerGlyph(button = "Y", tint = accent, scale = 0.80f) }
            },
            controllerFocused = focusedRow == 1,
            openKeyboardPulse = openKeyboardPulse,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onKeyboardDone() }),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun ManageCollectionDialog(
    collection: GameCollection,
    draftName: String,
    focusedRow: Int = 0,
    openKeyboardPulse: Long = 0L,
    onDraftNameChange: (String) -> Unit,
    onSaveName: (String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    onKeyboardDone: () -> Unit = {}
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    ConsoleModalFrame(
        title = "Manage Collection",
        subtitle = "Rename '${collection.name}' or delete this folder from Library.",
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 460.dp,
        footer = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ConsoleModalActionButton(
                        glyphButton = "X",
                        label = "Delete",
                        accentColor = LauncherColors.StatusRed,
                        focused = focusedRow == 2,
                        onClick = onDelete,
                        modifier = Modifier.weight(1f)
                    )
                    ConsoleModalActionButton(
                        glyphButton = "B",
                        label = "Cancel",
                        accentColor = LauncherColors.TextSecondary,
                        focused = focusedRow == 3,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                }
                ConsoleModalActionButton(
                    glyphButton = "A",
                    label = "Save Name",
                    accentColor = accent,
                    focused = focusedRow == 1,
                    onClick = { onSaveName(draftName) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    ) {
        val isTouchOnlyMode = LocalIsTouchOnlyMode.current
        ConsoleDarkTextField(
            value = draftName,
            onValueChange = onDraftNameChange,
            placeholder = "Collection name...",
            keyboardTitle = "Rename Collection",
            accentColor = accent,
            singleLine = true,
            clearable = true,
            leading = if (isTouchOnlyMode) null else {
                { ControllerGlyph(button = "Y", tint = accent, scale = 0.80f) }
            },
            controllerFocused = focusedRow == 0,
            openKeyboardPulse = openKeyboardPulse,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onKeyboardDone() }),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun AppActionMenuDialog(
    app: InstalledAppInfo,
    collections: List<GameCollection>,
    onLaunch: () -> Unit,
    onTogglePinToHome: () -> Unit,
    onToggleInCollection: (collectionId: String) -> Unit,
    onDismiss: () -> Unit,
    defaultAppLaunchScreen: AppLaunchScreen = AppLaunchScreen.TOP_PRIMARY,
    hasSecondaryDisplay: Boolean = false,
    hasDualScreen: Boolean = true,
    focusedActionIndex: Int = 0,
    onLaunchOnScreen: (AppLaunchScreen) -> Unit = { onLaunch() },
    onSetPreferredScreen: (PreferredAppScreen) -> Unit = {},
    resolvedCategory: com.kvn92.androidfrontend.viewmodel.AppsFilter? = null,
    onSetCustomCategory: (com.kvn92.androidfrontend.data.model.AppCategoryOverride) -> Unit = {},
    activeTab: ActionDrawerTab = ActionDrawerTab.QUICK,
    onSelectTab: (ActionDrawerTab) -> Unit = {},
    onRefreshApps: () -> Unit = {},
    showScrim: Boolean = true,
    showTouchCloseButton: Boolean = false
) {
    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val appKey = "app:${app.shortcut.packageName}"
    val preferred = app.shortcut.preferredScreen
    val categoryOverride = app.shortcut.categoryOverride
    val effectiveCategoryLabel = resolvedCategory?.label
        ?: if (app.shortcut.isGame) "Games" else "Utilities"
    val effectiveDefault = preferred.resolveEffective(defaultAppLaunchScreen)
    val quickRows = remember(collections, hasDualScreen) {
        buildAppQuickDrawerRows(collections.map { it.id }, hasDualScreen = hasDualScreen)
    }
    val collectionsById = remember(collections) { collections.associateBy { it.id } }

    val listState = rememberLazyListState()
    val headerOffset = if (activeTab == ActionDrawerTab.DETAILS) 1 else 0
    KeepListItemVisible(state = listState, focusedIndex = headerOffset + focusedActionIndex)

    ConsoleRightActionDrawer(
        title = app.shortcut.label,
        subtitle = if (categoryOverride == com.kvn92.androidfrontend.data.model.AppCategoryOverride.AUTO) {
            "Android App • $effectiveCategoryLabel"
        } else {
            "Android App • ${categoryOverride.label}"
        },
        accentColor = accent,
        activeTab = activeTab,
        onSelectTab = onSelectTab,
        onDismiss = onDismiss,
        showScrim = showScrim,
        showTouchCloseButton = showTouchCloseButton
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp, end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
            when (activeTab) {
                ActionDrawerTab.QUICK -> {
                    itemsIndexed(quickRows) { index, row ->
                        val focused = index == focusedActionIndex
                        when (row) {
                            AppQuickDrawerRow.LaunchSingle -> DrawerActionRow(
                                title = "Launch",
                                valuePill = "Open",
                                accentColor = accent,
                                focused = focused,
                                highlighted = true,
                                onClick = onLaunch
                            )
                            AppQuickDrawerRow.LaunchTop -> DrawerActionRow(
                                title = "Open on Top Screen",
                                valuePill = if (effectiveDefault == AppLaunchScreen.TOP_PRIMARY) "Default" else "Launch",
                                accentColor = accent,
                                focused = focused,
                                highlighted = effectiveDefault == AppLaunchScreen.TOP_PRIMARY,
                                onClick = { onLaunchOnScreen(AppLaunchScreen.TOP_PRIMARY) }
                            )
                            AppQuickDrawerRow.LaunchBottom -> DrawerActionRow(
                                title = "Open on Bottom Screen",
                                subtitle = if (!hasSecondaryDisplay) "Active on dual-screen hardware" else null,
                                valuePill = if (effectiveDefault == AppLaunchScreen.BOTTOM_SECONDARY) "Default" else "Launch",
                                accentColor = accent,
                                focused = focused,
                                highlighted = effectiveDefault == AppLaunchScreen.BOTTOM_SECONDARY,
                                onClick = { onLaunchOnScreen(AppLaunchScreen.BOTTOM_SECONDARY) }
                            )
                            AppQuickDrawerRow.AlwaysOpenOn -> {
                                val entries = PreferredAppScreen.entries
                                val curIdx = entries.indexOf(preferred).coerceAtLeast(0)
                                val displayLabel = if (preferred == PreferredAppScreen.DEFAULT) {
                                    "Default (${if (defaultAppLaunchScreen == AppLaunchScreen.BOTTOM_SECONDARY) "Bottom" else "Top"})"
                                } else {
                                    preferred.label
                                }
                                DrawerStepperRow(
                                    title = "Always Open On",
                                    valueText = displayLabel,
                                    accentColor = accent,
                                    focused = focused,
                                    onStepPrev = {
                                        onSetPreferredScreen(entries[(curIdx - 1 + entries.size) % entries.size])
                                    },
                                    onStepNext = {
                                        onSetPreferredScreen(entries[(curIdx + 1) % entries.size])
                                    }
                                )
                            }
                            AppQuickDrawerRow.Category -> {
                                val entries = com.kvn92.androidfrontend.data.model.AppCategoryOverride.entries
                                val curIdx = entries.indexOf(categoryOverride).coerceAtLeast(0)
                                val displayLabel = if (categoryOverride == com.kvn92.androidfrontend.data.model.AppCategoryOverride.AUTO) {
                                    "Auto ($effectiveCategoryLabel)"
                                } else {
                                    categoryOverride.label
                                }
                                DrawerStepperRow(
                                    title = "Category",
                                    valueText = displayLabel,
                                    accentColor = accent,
                                    focused = focused,
                                    onStepPrev = {
                                        onSetCustomCategory(entries[(curIdx - 1 + entries.size) % entries.size])
                                    },
                                    onStepNext = {
                                        onSetCustomCategory(entries[(curIdx + 1) % entries.size])
                                    }
                                )
                            }
                            AppQuickDrawerRow.PinApp -> DrawerSwitchRow(
                                title = "Pin App to Front",
                                checked = app.shortcut.isPinnedToHome,
                                accentColor = LauncherColors.AccentAmber,
                                focused = focused,
                                onToggle = onTogglePinToHome
                            )
                            is AppQuickDrawerRow.Collection -> {
                                val col = collectionsById[row.collectionId]
                                if (col != null) {
                                    val member = appKey in col.itemKeys
                                    DrawerSwitchRow(
                                        title = col.name,
                                        subtitle = "Collection",
                                        checked = member,
                                        accentColor = accent,
                                        focused = focused,
                                        onLabel = "IN",
                                        offLabel = "ADD",
                                        onToggle = { onToggleInCollection(col.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                ActionDrawerTab.DETAILS -> {
                    item(key = "app_details_summary") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.glassSurface)
                                .border(0.8.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            val typeLabel = if (app.shortcut.isGame) "Android Game" else "Android App"
                            val mins = app.shortcut.playTimeMinutes
                            val timeLabel = if (mins > 0) {
                                val h = mins / 60
                                val m = mins % 60
                                if (h > 0) "${h}h ${m}m played" else "${m}m played"
                            } else {
                                "No play time yet"
                            }
                            Text(
                                text = "$typeLabel • $effectiveCategoryLabel • $timeLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (hasDualScreen) {
                                val ruleLabel = when (preferred) {
                                    PreferredAppScreen.DEFAULT -> "Follows global default (${defaultAppLaunchScreen.label})"
                                    PreferredAppScreen.TOP_PRIMARY -> "Always opens on Top Screen"
                                    PreferredAppScreen.BOTTOM_SECONDARY -> "Always opens on Bottom Screen"
                                }
                                Text(
                                    text = ruleLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = LauncherColors.TextSecondary,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                    if (hasDualScreen) {
                        item(key = "app_detail_0") {
                            DrawerActionRow(
                                title = "Reset Display Rule to Default",
                                valuePill = if (preferred == PreferredAppScreen.DEFAULT) "Default" else "Reset",
                                accentColor = accent,
                                focused = focusedActionIndex == 0,
                                onClick = { onSetPreferredScreen(PreferredAppScreen.DEFAULT) }
                            )
                        }
                    }
                    val refreshIdx = if (hasDualScreen) 1 else 0
                    item(key = "app_detail_1") {
                        DrawerActionRow(
                            title = "Refresh Installed Apps",
                            subtitle = "Rescan device shortcuts & banners",
                            accentColor = accent,
                            focused = focusedActionIndex == refreshIdx,
                            onClick = onRefreshApps
                        )
                    }
                }
            }
            }
            ConsoleLazyColumnScrollbar(
                state = listState,
                accentColor = accent,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
    }
}
