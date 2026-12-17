package com.yandex.div.compose.custom

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import com.yandex.div.compose.storedvalues.DivStoredValuesStorage
import com.yandex.div.model.DivCustom
import com.yandex.div.runtime.expression.ExpressionResolver

/**
 * Context for composing a `div-custom` element.
 *
 * Passed to [DivCustomViewFactory.Content] and provides access to the current
 * [DivCustom] data, the [ExpressionResolver] that should be used to resolve expressions inside the
 * custom element, [storedValuesStorage] bound to the current card, and helpers for rendering
 * `items` declared on the `div-custom`.
 */
@ConsistentCopyVisibility
@Stable
public data class DivCustomEnvironment internal constructor(
    val data: DivCustom,
    val expressionResolver: ExpressionResolver,
    val items: @Composable () -> Unit,
    val item: @Composable (index: Int, modifier: Modifier) -> Unit,
    val storedValuesStorage: DivStoredValuesStorage,
)
