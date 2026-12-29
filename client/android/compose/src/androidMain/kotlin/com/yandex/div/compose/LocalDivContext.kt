package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext

/**
 * Android bridge for the renderer's context access. Reuses the platform local's key instead of
 * introducing a computed local, so reads perform a single lookup and follow nested providers.
 */
public actual object LocalDivContext {
    internal actual val current: DivContext
        @Composable
        @ReadOnlyComposable
        inline get() {
            return LocalContext.current as? DivContext
                ?: error("DivContext not provided. Supply it through LocalContext or use DivViewHost.")
        }

    public actual infix fun provides(context: DivContext): ProvidedValue<*> =
        LocalContext provides context
}
