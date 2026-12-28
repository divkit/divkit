package com.yandex.div.compose.screenshot

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalCursorBlinkEnabled
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.DivView
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.model.DivData

/**
 * Tag of the placeholder that is shown instead of a card with zero width or height.
 */
internal const val EMPTY_VIEW_TAG = "empty_view"

/**
 * Card of a snapshot test scenario.
 */
@Composable
internal fun ScreenshotContent(
    divContext: DivContext,
    configuration: ScreenshotTestConfiguration,
    data: DivData,
) {
    CompositionLocalProvider(
        LocalDivContext provides divContext,
        LocalLayoutDirection provides configuration.layoutDirection,
        LocalCursorBlinkEnabled provides false,
    ) {
        configuration.fontScale?.let { expected ->
            check(LocalDensity.current.fontScale == expected) {
                "Expected the Compose renderer to use font scale $expected"
            }
        }
        var isViewEmpty by remember { mutableStateOf(false) }
        Box(
            Modifier.onSizeChanged { isViewEmpty = it.width == 0 || it.height == 0 }
        ) { DivView(data = data) }
        if (isViewEmpty) {
            Text("<Empty>", modifier = Modifier.testTag(EMPTY_VIEW_TAG))
        }
    }
}
