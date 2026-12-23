package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.ReadOnlyComposable

internal expect object LocalDivContext {
    val current: DivContext
        @Composable
        @ReadOnlyComposable
        get

    infix fun provides(context: DivContext): ProvidedValue<*>
}
