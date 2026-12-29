package com.yandex.div.compose.demo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.yandex.div.compose.DivConfiguration
import com.yandex.div.compose.DivContext

@Composable
internal actual fun rememberDivContext(configuration: DivConfiguration): DivContext {
    val context = LocalContext.current
    return remember(context, configuration) { DivContext(context, configuration) }
}
