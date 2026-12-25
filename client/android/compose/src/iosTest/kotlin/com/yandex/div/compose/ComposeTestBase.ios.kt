package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

actual abstract class ComposeTestBase actual constructor()

@Composable
internal actual fun rememberTestDivContext(configuration: DivConfiguration): DivContext {
    return remember(configuration) { DivContext(configuration) }
}
