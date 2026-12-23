package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.data.model.ActiveScreenMode
import com.kvn92.androidfrontend.ui.components.VirtualControllerStrip

/**
 * Root layout switcher supporting:
 * - SINGLE_LANDSCAPE: Full-screen Primary surface
 * - REAL_DUAL_DISPLAY: Primary surface (or swapped Companion surface when swapDisplays = true)
 * - SIMULATED_DUAL_PORTRAIT: 42% Primary / 38% shared Companion / 20% Virtual Controller strip
 */
@Composable
fun LauncherRootScaffold(
    activeMode: ActiveScreenMode,
    swapDisplays: Boolean,
    primaryContent: @Composable (compact: Boolean, modifier: Modifier) -> Unit,
    companionContent: @Composable (modifier: Modifier) -> Unit,
    onVirtualCommand: (ControllerCommand) -> Unit,
    modifier: Modifier = Modifier
) {
    when (activeMode) {
        ActiveScreenMode.SIMULATED_DUAL_PORTRAIT -> {
            Column(modifier = modifier.fillMaxSize()) {
                if (swapDisplays) {
                    companionContent(
                        Modifier
                            .fillMaxWidth()
                            .weight(0.42f)
                    )
                    primaryContent(
                        true,
                        Modifier
                            .fillMaxWidth()
                            .weight(0.38f)
                    )
                } else {
                    primaryContent(
                        true,
                        Modifier
                            .fillMaxWidth()
                            .weight(0.42f)
                    )
                    companionContent(
                        Modifier
                            .fillMaxWidth()
                            .weight(0.38f)
                    )
                }
                VirtualControllerStrip(
                    onCommand = onVirtualCommand,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.20f)
                )
            }
        }
        ActiveScreenMode.REAL_DUAL_DISPLAY -> {
            if (swapDisplays) {
                companionContent(modifier.fillMaxSize())
            } else {
                primaryContent(false, modifier.fillMaxSize())
            }
        }
        ActiveScreenMode.SINGLE_LANDSCAPE -> {
            primaryContent(false, modifier.fillMaxSize())
        }
    }
}
