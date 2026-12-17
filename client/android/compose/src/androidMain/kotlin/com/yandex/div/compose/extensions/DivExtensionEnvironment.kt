package com.yandex.div.compose.extensions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.storedvalues.DivStoredValuesStorage
import com.yandex.div.model.Div
import com.yandex.div.model.DivExtension
import com.yandex.div.runtime.expression.ExpressionResolver

/**
 * Context for applying a `div-extension` to the element.
 *
 * [storedValuesStorage] provides access to stored values bound to the current card.
 *
 * @see DivExtensionHandler
 */
@ConsistentCopyVisibility
@Stable
@Suppress("ComposableNaming")
public data class DivExtensionEnvironment internal constructor(
    val data: Div,
    val extension: DivExtension,
    val expressionResolver: ExpressionResolver,
    val reporter: DivReporter,
    val animationsEnabled: Boolean,
    val storedValuesStorage: DivStoredValuesStorage,
) {
    @Composable
    public fun reportError(message: String) {
        LaunchedEffect(message) {
            reporter.reportError(message)
        }
    }
}
