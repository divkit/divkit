package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

internal actual object LocalDivContext {
    private val local = staticCompositionLocalOf<DivContext> {
        error("DivContext not provided")
    }

    actual val current: DivContext
        @Composable
        @ReadOnlyComposable
        get() = local.current

    actual infix fun provides(context: DivContext): ProvidedValue<*> = local provides context
}
