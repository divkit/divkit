package com.yandex.div.model.expression

/**
 * Represents an ordered list of values. Each item can be a constant or a value
 * computed from an [Expression].
 *
 * With the `:runtime` module, call `evaluate(resolver)` to get a `List<T>` in item order.
 * All items use the context supplied by the same `ExpressionResolver`.
 * Use `observe(resolver, callback)` to receive updated lists, or
 * `observeWithInitialValue(resolver, callback)` to also receive the current list when available.
 * Close the returned subscription when updates are no longer needed.
 *
 * @param T The type of each evaluated item.
 */
public abstract class ExpressionList<T : Any> internal constructor()

/**
 * Returns unevaluated items without creating an execution context.
 */
public fun <T : Any> ExpressionList<T>.getRawExpressions(): List<Expression<T>> = when (this) {
    is ConstantExpressionList -> values.map { Expression.constant(it) }
    is MutableExpressionList -> expressions
    else -> throw IllegalArgumentException(
        "Unsupported expression list implementation: ${this::class.simpleName}"
    )
}
