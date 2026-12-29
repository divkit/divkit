package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.ReadOnlyComposable

/**
 * Provides a [DivContext] to every [DivView] in the composition.
 *
 *    @Composable
 *    fun Card(divContext: DivContext, data: DivData) {
 *        CompositionLocalProvider(LocalDivContext provides divContext) {
 *            DivView(data = data)
 *        }
 *    }
 *
 * The [DivContext] is created in platform code. On iOS it requires only a configuration:
 *
 *    val divContext = remember(configuration) { DivContext(configuration) }
 *
 * On Android it also requires a base `Context`, and providing it here is the same as providing it
 * through `LocalContext`.
 *
 * If the [DivContext] outlives a card, call [DivContext.clearViewContext] after the last [DivView]
 * of the card is removed. Otherwise, the [DivContext] keeps the state of the card.
 */
public expect object LocalDivContext {
    internal val current: DivContext
        @Composable
        @ReadOnlyComposable
        get

    /**
     * Associates [context] with this local for `CompositionLocalProvider`.
     */
    public infix fun provides(context: DivContext): ProvidedValue<*>
}
