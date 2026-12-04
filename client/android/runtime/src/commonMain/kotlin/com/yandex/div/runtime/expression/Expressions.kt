package com.yandex.div.runtime.expression

import com.yandex.div.model.expression.Expression

/** Evaluates this expression in the context of [resolver]. */
public fun <T : Any> Expression<T>.evaluate(resolver: ExpressionResolver): T =
    resolver.evaluate(this)

/** Observes updates until the returned subscription is closed. */
public fun <T : Any> Expression<T>.observe(
    resolver: ExpressionResolver,
    callback: (T) -> Unit,
): AutoCloseable = resolver.observe(this, callback)

/**
 * Delivers the current value when available and observes subsequent updates.
 * An escaped string literal delivers its original text, as in `div-data`.
 */
public fun <T : Any> Expression<T>.observeWithInitialValue(
    resolver: ExpressionResolver,
    callback: (T) -> Unit,
): AutoCloseable = resolver.observeWithInitialValue(this, callback)

@Deprecated("Use observeWithInitialValue() instead.", ReplaceWith("observeWithInitialValue(resolver, callback)"))
public fun <T : Any> Expression<T>.observeAndGet(
    resolver: ExpressionResolver,
    callback: (T) -> Unit,
): AutoCloseable = observeWithInitialValue(resolver, callback)
