package com.kvn92.arcds.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Shared choreographed Folder Depth Zoom transition between the Console Shelf
 * and Detail Game Grid/List views in Library and RomM.
 */
@Composable
fun LibraryFolderDepthTransition(
    isInDetailView: Boolean,
    reduceMotion: Boolean,
    isSingleScreenMode: Boolean,
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable (inDetail: Boolean) -> Unit
) {
    AnimatedContent(
        targetState = isInDetailView,
        transitionSpec = {
            if (reduceMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else if (!initialState && targetState) {
                (fadeIn(tween(200)) +
                    scaleIn(tween(220, easing = FastOutSlowInEasing), initialScale = 0.94f) +
                    slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { if (isSingleScreenMode) it / 14 else 0 })
                    .togetherWith(
                        fadeOut(tween(135)) +
                            scaleOut(tween(170), targetScale = 1.05f) +
                            slideOutHorizontally(tween(170)) { if (isSingleScreenMode) -it / 18 else 0 }
                    )
            } else {
                (fadeIn(tween(180)) +
                    scaleIn(tween(200, easing = FastOutSlowInEasing), initialScale = 1.05f) +
                    slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { if (isSingleScreenMode) -it / 18 else 0 })
                    .togetherWith(
                        fadeOut(tween(130)) +
                            scaleOut(tween(160), targetScale = 0.94f) +
                            slideOutHorizontally(tween(160)) { if (isSingleScreenMode) it / 14 else 0 }
                    )
            }
        },
        modifier = modifier
            .fillMaxSize()
            .padding(
                start = if (isInDetailView) 10.dp else 0.dp,
                end = if (isInDetailView) 10.dp else 0.dp,
                top = if (isInDetailView) 6.dp else 0.dp,
                bottom = if (isInDetailView) 4.dp else 0.dp
            ),
        label = label
    ) { inDetail ->
        content(inDetail)
    }
}
