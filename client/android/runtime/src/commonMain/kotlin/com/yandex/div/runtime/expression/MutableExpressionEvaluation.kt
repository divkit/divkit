package com.yandex.div.runtime.expression

import com.yandex.div.evaluable.Evaluable
import com.yandex.div.evaluable.EvaluableException
import com.yandex.div.model.expression.MutableExpression

internal fun <R, T : Any> MutableExpression<R, T>.evaluateMutable(resolver: ExpressionResolverImpl): T {
    try {
        val value = resolver.resolve(this)
        lastValidValue = value
        return value
    } catch (e: EvaluationException) {
        reportEvaluationError(e, resolver::reportError)
        lastValidValue?.let { return it }

        try {
            fieldDefaultValue?.evaluate(resolver)?.let {
                lastValidValue = it
                return it
            }
        } catch (e: EvaluationException) {
            reportEvaluationError(e, resolver::reportError)
            throw e
        }

        return typeHelper.typeDefault
    }
}

internal fun MutableExpression<*, *>.getVariableNames(
    resolver: ExpressionResolver,
    logger: EvaluationErrorLogger,
): List<String> {
    val evaluable = try {
        getEvaluable()
    } catch (e: EvaluationException) {
        reportEvaluationError(e, logger::logError)
        return emptyList()
    }
    val names = evaluable.variables
    val impl = resolver as? ExpressionResolverImpl ?: return names
    val dynamicNames = runCatching { evaluable.dynamicVariables }.getOrNull()?.mapNotNull(impl::resolveVariableName)
    return names + dynamicNames.orEmpty()
}

internal fun MutableExpression<*, *>.observeMutable(
    resolver: ExpressionResolverImpl,
    onChange: () -> Unit,
): AutoCloseable {
    val evaluable = try {
        getEvaluable()
    } catch (e: EvaluationException) {
        reportEvaluationError(e, resolver::reportError)
        return NoOpCloseable
    }
    val variableNames = evaluable.variables
    val dynamicVariables = try {
        evaluable.dynamicVariables
    } catch (_: EvaluableException) {
        // A syntax error cannot be fixed by changing the variables in the expression.
        return NoOpCloseable
    }
    if (dynamicVariables.isEmpty()) {
        return resolver.subscribeToVariables(variableNames, onChange)
    }

    return collectSubscriptions {
        val observation = DynamicVariableObservation(resolver, variableNames, dynamicVariables, onChange)
        add(observation)
        observation.refresh()
    }
}

private fun MutableExpression<*, *>.reportEvaluationError(error: EvaluationException, report: (Exception) -> Unit) {
    evaluationErrorHandler?.invoke(error)
    report(error)
}

private fun MutableExpression<*, *>.getEvaluable(): Evaluable {
    return try {
        evaluable
    } catch (e: EvaluableException) {
        throw resolveFailed(expressionKey, rawExpression, e)
    }
}

private class DynamicVariableObservation(
    private val resolver: ExpressionResolverImpl,
    private val variableNames: List<String>,
    private val dynamicVariables: List<Evaluable>,
    private val onChange: () -> Unit,
) : AutoCloseable {

    private val subscriptions = mutableMapOf<String, CompositeCloseable>()
    private var closed = false

    fun refresh() {
        val requiredNames = dynamicVariables.mapNotNullTo(variableNames.toMutableSet(), resolver::resolveVariableName)
        val namesToUnsubscribe = subscriptions.keys - requiredNames
        namesToUnsubscribe.forEach { name ->
            subscriptions.remove(name)?.close()
        }

        for (name in requiredNames) {
            if (closed) return
            if (name in subscriptions) continue

            val subscription = CompositeCloseable()
            subscriptions[name] = subscription
            subscription.add(resolver.subscribeToVariables(listOf(name)) {
                if (subscriptions[name] === subscription) {
                    refresh()
                    if (!closed) onChange()
                }
            })
        }
    }

    override fun close() {
        if (closed) return
        closed = true

        val closeables = CompositeCloseable()
        subscriptions.values.forEach(closeables::add)
        subscriptions.clear()
        closeables.close()
    }
}
