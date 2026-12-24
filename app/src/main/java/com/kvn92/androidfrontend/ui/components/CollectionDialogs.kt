package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.data.model.AppLaunchScreen
import com.kvn92.androidfrontend.data.model.GameCollection
import com.kvn92.androidfrontend.data.model.PreferredAppScreen
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle

@Composable
fun CreateCollectionDialog(
    onCreate: (name: String, pinToHome: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var nameDraft by remember { mutableStateOf("") }
    var pinToHome by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Collection") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text("Playlist Name (e.g., Co-Op, RPGs)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { pinToHome = !pinToHome }
                ) {
                    Checkbox(checked = pinToHome, onCheckedChange = { pinToHome = it })
                    Text("Pin collection to front", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(nameDraft, pinToHome) },
                enabled = nameDraft.isNotBlank()
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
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
    focusedActionIndex: Int = 0,
    onLaunchOnScreen: (AppLaunchScreen) -> Unit = { onLaunch() },
    onSetPreferredScreen: (PreferredAppScreen) -> Unit = {}
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val appKey = "app:${app.shortcut.packageName}"
    val preferred = app.shortcut.preferredScreen
    val effectiveDefault = preferred.resolveEffective(defaultAppLaunchScreen)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.74f))
            .clickable(onClick = onDismiss)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(LauncherColors.GlassSurfaceStrong)
                .border(1.5.dp, accent.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                .clickable(onClick = {})
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(app.shortcut.label, style = MaterialTheme.typography.titleMedium, color = LauncherColors.TextPrimary)
                    Text(app.shortcut.packageName, style = MaterialTheme.typography.labelSmall, color = LauncherColors.TextMuted)
                }
                ControllerGlyph(button = "B", actionLabel = "Close", tint = accent)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val topFocused = focusedActionIndex == 0
                val topLabel = if (effectiveDefault == AppLaunchScreen.TOP_PRIMARY) {
                    "Open on Top Screen (Default)"
                } else {
                    "Open on Top Screen"
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (topFocused) accent.copy(alpha = 0.28f) else accent.copy(alpha = 0.14f))
                        .border(if (topFocused) 1.6.dp else 1.dp, accent, RoundedCornerShape(999.dp))
                        .clickable { onLaunchOnScreen(AppLaunchScreen.TOP_PRIMARY) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(topLabel, style = MaterialTheme.typography.labelMedium, color = LauncherColors.TextPrimary)
                }

                val bottomFocused = focusedActionIndex == 1
                val bottomLabel = buildString {
                    append("Open on Bottom Screen")
                    if (effectiveDefault == AppLaunchScreen.BOTTOM_SECONDARY) append(" (Default)")
                    if (!hasSecondaryDisplay) append(" *")
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (bottomFocused) accent.copy(alpha = 0.28f) else LauncherColors.Surface)
                        .border(
                            if (bottomFocused) 1.6.dp else 1.dp,
                            if (bottomFocused) accent else LauncherColors.GlassBorder,
                            RoundedCornerShape(999.dp)
                        )
                        .clickable { onLaunchOnScreen(AppLaunchScreen.BOTTOM_SECONDARY) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(bottomLabel, style = MaterialTheme.typography.labelMedium, color = LauncherColors.TextPrimary)
                }

                val pinFocused = focusedActionIndex == 3
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            when {
                                pinFocused -> LauncherColors.AccentAmber.copy(alpha = 0.28f)
                                app.shortcut.isPinnedToHome -> LauncherColors.AccentAmber.copy(alpha = 0.2f)
                                else -> LauncherColors.Surface
                            }
                        )
                        .border(
                            if (pinFocused) 1.6.dp else 1.dp,
                            if (pinFocused || app.shortcut.isPinnedToHome) LauncherColors.AccentAmber else LauncherColors.GlassBorder,
                            RoundedCornerShape(999.dp)
                        )
                        .clickable(onClick = onTogglePinToHome)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (app.shortcut.isPinnedToHome) "Unpin App" else "Pin App",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (app.shortcut.isPinnedToHome || pinFocused) LauncherColors.AccentAmber else LauncherColors.TextSecondary
                    )
                }
            }

            val prefRowFocused = focusedActionIndex == 2
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = if (prefRowFocused) "ALWAYS OPEN ON  (PRESS A TO CYCLE)" else "ALWAYS OPEN ON",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (prefRowFocused) accent else LauncherColors.TextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PreferredAppScreen.entries.forEach { option ->
                        val selected = option == preferred
                        val optionLabel = if (option == PreferredAppScreen.DEFAULT) {
                            "Default (${if (defaultAppLaunchScreen == AppLaunchScreen.BOTTOM_SECONDARY) "Bottom" else "Top"})"
                        } else {
                            option.label
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) accent.copy(alpha = 0.24f) else LauncherColors.Surface)
                                .border(
                                    if (selected && prefRowFocused) 1.6.dp else 1.dp,
                                    if (selected) accent else LauncherColors.GlassBorder,
                                    RoundedCornerShape(999.dp)
                                )
                                .clickable { onSetPreferredScreen(option) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (selected) "✓ $optionLabel" else optionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextSecondary
                            )
                        }
                    }
                }
                if (!hasSecondaryDisplay) {
                    Text(
                        text = "* Single-screen mode right now. Bottom screen takes effect on dual-screen hardware.",
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.TextMuted
                    )
                }
            }

            Text("COLLECTIONS", style = MaterialTheme.typography.labelSmall, color = accent)
            if (collections.isEmpty()) {
                Text(
                    text = "Create a custom collection in Library to add Android games and apps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LauncherColors.TextMuted
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    collections.forEach { col ->
                        val member = appKey in col.itemKeys
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (member) accent.copy(alpha = 0.24f) else LauncherColors.Surface)
                                .border(1.dp, if (member) accent else LauncherColors.GlassBorder, RoundedCornerShape(999.dp))
                                .clickable { onToggleInCollection(col.id) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (member) "✓ ${col.name}" else col.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (member) LauncherColors.TextPrimary else LauncherColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
