package com.yandex.div.compose.demo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.yandex.div.compose.DivConfiguration
import com.yandex.div.compose.DivContext

@Composable
internal actual fun rememberDivContext(configuration: DivConfiguration): DivContext =
    remember(configuration) { DivContext(configuration) }
