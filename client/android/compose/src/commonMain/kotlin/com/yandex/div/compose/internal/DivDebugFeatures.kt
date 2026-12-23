package com.yandex.div.compose.internal

import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.context.DivViewContext
import com.yandex.div.compose.context.DivViewContextStorage
import com.yandex.div.compose.di.DivContextScope
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivData
import com.yandex.div.runtime.expression.ExpressionResolver
import com.yandex.div.runtime.variable.VariableSource
import dev.zacsweers.metro.Inject

/**
 * Provides access to the features not intended to be used in production environment.
 *
 * @see com.yandex.div.compose.DivContext.debugFeatures
 */
@DivContextScope
@InternalApi
@Inject
public class DivDebugFeatures internal constructor(
    private val viewContextStorage: DivViewContextStorage
) {

    /**
     * Returns [ExpressionResolver] associated with the given [DivData].
     */
    public fun getExpressionResolver(data: DivData): ExpressionResolver? {
        return getViewContext(data)?.rootLocalComponent?.expressionResolver
    }

    public fun getVariableSource(data: DivData): VariableSource? {
        return getViewContext(data)?.rootLocalComponent?.expressionResolver?.variableSource
    }

    /**
     * Performs action in the context of [com.yandex.div.compose.DivView] associated with
     * the given [DivData].
     */
    public fun performAction(data: DivData, action: DivAction) {
        getViewContext(data)?.let {
            it.component.actionHandler.handle(
                context = it.rootLocalComponent.actionHandlingContext,
                action = action,
                source = DivActionSource.EXTERNAL
            )
        }
    }

    /**
     * Forces recomposition of [com.yandex.div.compose.DivView] associated with the given [DivData].
     *
     * Has no effect if histograms are disabled.
     *
     * @see com.yandex.div.compose.histogram.DivHistogramConfiguration
     */
    public fun forceRecomposition(data: DivData) {
        getViewContext(data)?.component?.histogramReporter?.forceRecomposition()
    }

    private fun getViewContext(data: DivData): DivViewContext? {
        return viewContextStorage.get(data)
    }
}
