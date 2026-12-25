package com.yandex.div.runtime.expression

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.evaluable.Evaluable
import com.yandex.div.evaluable.EvaluableException
import com.yandex.div.evaluable.Evaluator
import com.yandex.div.evaluable.MissingVariableException
import com.yandex.div.evaluable.internal.LiteralsEscaper
import com.yandex.div.model.expression.ConstantExpression
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.MutableExpression
import com.yandex.div.model.expression.StringConstantExpression
import com.yandex.div.model.value.Converter
import com.yandex.div.model.value.EvaluableValueConverter
import com.yandex.div.model.value.TypeHelper
import com.yandex.div.model.value.ValueValidator

/**
 * Evaluates values for a card or element scope and owns its subscriptions.
 *
 * Use the resolver on the scope's thread and close it when the scope is disposed.
 */
@InternalApi
public open class ExpressionResolverImpl(
    scope: ExpressionScope,
) : ExpressionResolver, AutoCloseable {

    private val preparedValue = scope.preparedValue
    private val evaluator = Evaluator(scope.createEvaluationContext())
    private val logger = scope.logger::logError
    private val scopedSubscriptions = ExpressionSubscriptions(scope)
    private val subscriptions = mutableSetOf<AutoCloseable>()
    private var closed = false

    internal fun checkOpen() {
        if (closed) throw ClosedResolverException()
    }

    @Suppress("UNCHECKED_CAST")
    override fun <T : Any> evaluate(expression: Expression<T>): T {
        checkOpen()
        return when (expression) {
            is ConstantExpression -> expression.value
            is StringConstantExpression -> evaluateLiteral(expression) as T
            is MutableExpression<*, *> -> expression.evaluateMutable(this) as T
            else -> error("Unsupported expression implementation: ${expression::class.simpleName}")
        }
    }

    override fun <T : Any> observe(
        expression: Expression<T>,
        callback: (T) -> Unit,
    ): AutoCloseable = observeChanges(expression) { callback(evaluate(expression)) }

    internal fun observeChanges(expression: Expression<*>, onChange: () -> Unit): AutoCloseable {
        checkOpen()
        if (expression !is MutableExpression<*, *>) return NoOpCloseable
        val closeable = expression.observeMutable(this, onChange)
        if (closed) {
            closeable.close()
            return NoOpCloseable
        }
        if (closeable === NoOpCloseable) return closeable
        return object : AutoCloseable {
            override fun close() {
                if (subscriptions.remove(this)) closeable.close()
            }
        }.also(subscriptions::add)
    }

    override fun <T : Any> observeWithInitialValue(
        expression: Expression<T>,
        callback: (T) -> Unit,
    ): AutoCloseable {
        if (expression is StringConstantExpression) {
            checkOpen()
            // Legacy string literals deliver the original value through observation.
            @Suppress("UNCHECKED_CAST")
            callback(expression.value as T)
            return NoOpCloseable
        }
        return collectSubscriptions {
            add(observe(expression, callback))
            val value = try {
                evaluate(expression)
            } catch (_: EvaluationException) {
                // Evaluation reports the failure before propagating it.
                null
            }
            value?.let(callback)
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        val closeables = CompositeCloseable()
        subscriptions.forEach(closeables::add)
        closeables.add(scopedSubscriptions)
        closeables.close()
    }

    internal fun subscribeToVariables(names: List<String>, onChange: () -> Unit): AutoCloseable {
        if (closed || names.isEmpty()) return NoOpCloseable
        return scopedSubscriptions.observe(names) { if (!closed) onChange() }
    }

    internal fun reportError(error: Exception) {
        logger(error)
    }

    internal fun resolveVariableName(expression: Evaluable): String? {
        return try {
            evaluator.eval<Any>(expression) as? String
        } catch (_: EvaluableException) {
            null
        }
    }

    internal fun <R, T : Any> resolve(
        expression: MutableExpression<R, T>,
    ): T {
        checkOpen()
        val rawExpression = expression.rawExpression
        val result = try {
            preparedValue?.invoke(rawExpression) ?: evaluator.eval<Any>(expression.evaluable)
        } catch (e: EvaluableException) {
            throw when (e) {
                is MissingVariableException -> missingVariable(rawExpression, e.variableName, e)
                else -> e.cause as? EvaluationException
                    ?: resolveFailed(expression.expressionKey, rawExpression, e)
            }
        }
        return expression.convertResult(result)
    }

    private fun evaluateLiteral(expression: StringConstantExpression): String {
        return expression.cachedValue ?: try {
            LiteralsEscaper.process(expression.value).also { expression.cachedValue = it }
        } catch (e: EvaluableException) {
            (expression.evaluationErrorHandler ?: logger)(e)
            expression.cachedValue = expression.defaultValue
            expression.defaultValue
        }
    }
}

internal class ClosedResolverException : IllegalStateException("Expression resolver is closed")

private fun <R, T : Any> MutableExpression<R, T>.convertResult(result: Any): T {
    val usesEvaluableConverter = converter is EvaluableValueConverter<*, *>
    val adapted = if (usesEvaluableConverter) result else adaptEvaluableValue(result)
    val value = if (!usesEvaluableConverter && typeHelper.isTypeValid(adapted)) {
        adapted
    } else {
        safeConvert(expressionKey, rawExpression, converter, adapted, typeHelper)
            ?: throw invalidValue(expressionKey, rawExpression, adapted)
    }
    @Suppress("UNCHECKED_CAST")
    val convertedValue = value as T
    safeValidate(expressionKey, rawExpression, validator, convertedValue)
    if (!typeHelper.isTypeValid(convertedValue)) {
        throw typeMismatch(expressionKey, rawExpression, convertedValue)
    }
    return convertedValue
}

private fun MutableExpression<*, *>.adaptEvaluableValue(value: Any): Any {
    return try {
        value.evaluableValueToFieldValue(typeHelper, valueConversion.urlConverter)
    } catch (e: IllegalArgumentException) {
        throw invalidValue(expressionKey, rawExpression, value, e)
    }
}

@Suppress("TooGenericExceptionCaught")
private fun <R, T : Any> safeConvert(
    key: String,
    rawExpression: String,
    converter: Converter<R, T?>?,
    rawValue: Any,
    fieldType: TypeHelper<T>,
): Any? {
    val value = if (converter == null) {
        rawValue
    } else {
        try {
            @Suppress("UNCHECKED_CAST")
            converter(rawValue as R)
        } catch (e: ClassCastException) {
            throw typeMismatch(key, rawExpression, rawValue, e)
        } catch (e: Exception) {
            throw invalidValue(key, rawExpression, rawValue, e)
        }
    }
    return if (value != null && fieldType.typeDefault is String && !fieldType.isTypeValid(value)) {
        value.toString()
    } else {
        value
    }
}

private fun <T> safeValidate(
    key: String,
    rawExpression: String,
    validator: ValueValidator<T>,
    value: T,
) {
    try {
        if (!validator.isValid(value)) throw invalidValue(key, rawExpression, value)
    } catch (e: ClassCastException) {
        throw typeMismatch(key, rawExpression, value, e)
    }
}
