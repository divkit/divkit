package com.yandex.div.compose.demo.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Shows a screen while [opened] is `null` and the screen opened from it otherwise.
 * The opened screen slides in over the previous one and slides away when it is closed.
 */
@Composable
internal fun <T> ScreenTransition(
    opened: T?,
    modifier: Modifier = Modifier,
    content: @Composable (T?) -> Unit,
) {
    AnimatedContent(
        targetState = opened,
        modifier = modifier,
        transitionSpec = {
            if (targetState != null) {
                slideInHorizontally { it } togetherWith slideOutHorizontally { -it / PARALLAX }
            } else {
                // The screen that returns stays under the one that is closed.
                (slideInHorizontally { -it / PARALLAX } togetherWith slideOutHorizontally { it })
                    .apply { targetContentZIndex = -1f }
            }
        },
        label = "screen",
    ) { content(it) }
}

private const val PARALLAX = 4
