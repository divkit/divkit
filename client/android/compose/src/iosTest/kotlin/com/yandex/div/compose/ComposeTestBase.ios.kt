package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.yandex.div.compose.internal.DivDebugConfiguration

actual abstract class ComposeTestBase actual constructor()

internal actual fun createDivContext(
    configuration: DivConfiguration,
    debugConfiguration: DivDebugConfiguration,
): DivContext = DivContext(configuration, debugConfiguration)

@Composable
internal actual fun rememberDivContext(
    configuration: DivConfiguration,
    debugConfiguration: DivDebugConfiguration,
): DivContext {
    return remember(configuration, debugConfiguration) {
        createDivContext(configuration, debugConfiguration)
    }
}
