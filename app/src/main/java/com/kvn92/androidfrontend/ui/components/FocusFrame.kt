package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.ui.theme.LauncherColors

/**
 * Reusable console focus container rendering a crisp border OUTSIDE the content bounds
 * with zero Material ripple clutter and automatic scroll-into-view when focused.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FocusFrame(
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    accentColor: Color = LauncherColors.FocusCyan,
    surfaceColor: Color = LauncherColors.Surface,
    content: @Composable BoxScope.() -> Unit
) {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val interactionSource = remember { MutableInteractionSource() }

    LaunchedEffect(focused) {
        if (focused) {
            try {
                bringIntoViewRequester.bringIntoView()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {
            }
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .bringIntoViewRequester(bringIntoViewRequester)
            .padding(4.dp)
            .drawBehind {
                if (focused) {
                    val strokePx = 2.5.dp.toPx()
                    val outset = 3.dp.toPx()
                    val glowOutset = 5.dp.toPx()
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.24f),
                        topLeft = Offset(-glowOutset, -glowOutset),
                        size = Size(size.width + glowOutset * 2, size.height + glowOutset * 2),
                        cornerRadius = CornerRadius((cornerRadius + 5.dp).toPx()),
                        style = Stroke(width = 4.dp.toPx())
                    )
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(-outset, -outset),
                        size = Size(size.width + outset * 2, size.height + outset * 2),
                        cornerRadius = CornerRadius((cornerRadius + 3.dp).toPx()),
                        style = Stroke(width = strokePx)
                    )
                }
            }
            .clip(shape)
            .background(surfaceColor)
            .border(
                width = 1.dp,
                color = if (focused) Color.Transparent else LauncherColors.BorderSubtle,
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        content = content
    )
}
