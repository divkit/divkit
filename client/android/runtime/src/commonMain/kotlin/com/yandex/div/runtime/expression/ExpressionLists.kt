package com.yandex.div.runtime.expression

import com.yandex.div.model.expression.ConstantExpressionList
import com.yandex.div.model.expression.ExpressionList
import com.yandex.div.model.expression.MutableExpressionList

/** Evaluates the items in order using [resolver]. */
public fun <T : Any> ExpressionList<T>.evaluate(resolver: ExpressionResolver): List<T> =
    when (this) {
        is ConstantExpressionList -> values
        is MutableExpressionList -> evaluateMutableList(resolver).getOrThrow()
        else -> error("Unsupported expression list implementation: ${this::class.simpleName}")
    }

/** Observes updates to the evaluated list until the subscription is closed. */
public fun <T : Any> ExpressionList<T>.observe(
    resolver: ExpressionResolver,
    callback: (List<T>) -> Unit,
): AutoCloseable {
    if (this is ConstantExpressionList) return NoOpCloseable
    check(this is MutableExpressionList)
    val itemCallback: (T) -> Unit = {
        evaluateMutableList(resolver).getOrNull()?.let(callback)
    }
    if (expressions.size == 1) {
        return expressions.first().observe(resolver, itemCallback)
    }
    return collectSubscriptions {
        expressions.forEach { add(it.observe(resolver, itemCallback)) }
    }
}

/** Delivers the current list when available and observes subsequent updates. */
public fun <T : Any> ExpressionList<T>.observeWithInitialValue(
    resolver: ExpressionResolver,
    callback: (List<T>) -> Unit,
): AutoCloseable {
    if (this is ConstantExpressionList) {
        callback(values)
        return NoOpCloseable
    }
    check(this is MutableExpressionList)
    return collectSubscriptions {
        add(observe(resolver, callback))
        evaluateMutableList(resolver).getOrNull()?.let(callback)
    }
}

@Deprecated("Use observeWithInitialValue() instead.", ReplaceWith("observeWithInitialValue(resolver, callback)"))
public fun <T : Any> ExpressionList<T>.observeAndGet(
    resolver: ExpressionResolver,
    callback: (List<T>) -> Unit,
): AutoCloseable = observeWithInitialValue(resolver, callback)

private fun <T : Any> MutableExpressionList<T>.evaluateMutableList(
    resolver: ExpressionResolver,
): Result<List<T>> {
    try {
        val values = expressions.map { it.evaluate(resolver) }
        if (!validator.isValid(values)) throw invalidValue(key, values)
        lastValidValues = values
        return Result.success(values)
    } catch (e: EvaluationException) {
        evaluationErrorHandler?.invoke(e) ?: resolver.reportEvaluationError(e)
        return lastValidValues?.let { Result.success(it) } ?: Result.failure(e)
    }
}

private fun ExpressionResolver.reportEvaluationError(error: Exception) {
    val resolver = this as? ExpressionResolverImpl
    if (resolver != null) resolver.reportError(error) else logEvaluationError(error)
}
