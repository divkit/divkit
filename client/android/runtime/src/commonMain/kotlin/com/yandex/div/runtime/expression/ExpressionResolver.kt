package com.yandex.div.runtime.expression

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.model.expression.Expression

/** Evaluates expressions in the context of a card or element. */
public interface ExpressionResolver {

    @InternalApi
    public fun <T : Any> evaluate(expression: Expression<T>): T

    @InternalApi
    public fun <T : Any> observe(expression: Expression<T>, callback: (T) -> Unit): AutoCloseable

    @InternalApi
    public fun <T : Any> observeWithInitialValue(expression: Expression<T>, callback: (T) -> Unit): AutoCloseable
}
