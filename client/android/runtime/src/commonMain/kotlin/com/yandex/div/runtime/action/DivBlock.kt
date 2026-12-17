package com.yandex.div.runtime.action

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.model.Div
import com.yandex.div.runtime.expression.ExpressionResolver
import com.yandex.div.runtime.variable.VariableSource

@InternalApi
public class DivBlock(
    public val div: Div,
    public val expressionResolver: ExpressionResolver,
    public val variableSource: VariableSource,
    public val path: DivStatePath,
) {
    /** A popup changes namespace for binding identity but remains below its anchor in the search tree. */
    public fun isInActionSubtreeOf(scope: DivBlock): Boolean {
        val scopePath = path.namespace?.let(scope.path::withNamespace) ?: scope.path
        return scopePath.isSubsetOf(path)
    }
}
