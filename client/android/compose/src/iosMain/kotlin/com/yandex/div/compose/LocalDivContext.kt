package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

public actual object LocalDivContext {
    private val local = staticCompositionLocalOf<DivContext> {
        error("DivContext not provided. Supply it through LocalDivContext.")
    }

    internal actual val current: DivContext
        @Composable
        @ReadOnlyComposable
        get() = local.current

    public actual infix fun provides(context: DivContext): ProvidedValue<*> =
        local provides context
}
