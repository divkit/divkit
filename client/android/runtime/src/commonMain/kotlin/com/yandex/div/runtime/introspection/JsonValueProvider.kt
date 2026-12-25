package com.yandex.div.runtime.introspection

import com.yandex.div.core.introspection.ValueProvider
import com.yandex.div.core.introspection.ValueType
import com.yandex.div.core.json.JsonElement
import com.yandex.div.core.type.DataArray
import com.yandex.div.core.type.DataObject
import com.yandex.div.evaluable.EvaluableException
import com.yandex.div.evaluable.internal.LiteralsEscaper
import com.yandex.div.model.expression.MutableExpression
import com.yandex.div.model.value.EvaluableValueConverter
import com.yandex.div.model.value.TypeHelper
import com.yandex.div.model.value.alwaysValid
import com.yandex.div.runtime.expression.ClosedResolverException
import com.yandex.div.runtime.expression.EvaluationException
import com.yandex.div.runtime.expression.ExpressionResolverImpl
import com.yandex.div.runtime.expression.collectSubscriptions

// ValueType validates the evaluated value. Model defaults must not replace failures.
private val ANY_TYPE = TypeHelper.from<Any>(Unit) { true }

internal class JsonValueProvider(
    private val source: JsonElement?,
    private val resolver: ExpressionResolverImpl,
) : ValueProvider {

    override fun <T : Any> get(
        type: ValueType<T>,
        vararg keys: String,
    ): Result<T?> = valueResult(keys) { read(type, find(keys)) }

    override fun <T : Any> observe(
        type: ValueType<T>,
        vararg keys: String,
        onChanged: (Result<T?>) -> Unit,
    ): AutoCloseable = collectSubscriptions {
        var initializing = true
        val initial = valueResult(keys) {
            val field = find(keys)
            if (field is MutableExpression<*, *>) {
                add(resolver.observeChanges(field) {
                    // The initial read already includes variables declared during subscription.
                    if (initializing) return@observeChanges
                    onChanged(valueResult(keys) { read(type, field) })
                })
            }
            read(type, field)
        }
        initializing = false
        onChanged(initial)
    }

    private fun find(keys: Array<out String>): Any? {
        resolver.checkOpen()
        var current: Any? = source
        for (key in keys) {
            current = when (val container = current) {
                null -> return null
                is DataObject -> container.opt(key)
                is DataArray -> container.opt(key.toIndex())
                else -> throw IllegalArgumentException("Expected a container before '$key'")
            }
        }
        val value = current
        if (value !is String) return value
        if (!value.contains("@{")) return LiteralsEscaper.process(value)

        return MutableExpression<Any, Any>(
            expressionKey = keys.last(),
            rawExpression = value,
            converter = EvaluableValueConverter { it },
            validator = alwaysValid(),
            typeHelper = ANY_TYPE,
        )
    }

    private fun <T : Any> read(type: ValueType<T>, field: Any?): T? {
        val raw = when (field) {
            null -> return null
            is MutableExpression<*, *> -> resolver.resolve(field)
            else -> field
        }
        return requireNotNull(type.convert(raw)) {
            "Expected ${type::class.simpleName}, got ${raw::class.simpleName}"
        }
    }
}

private fun String.toIndex(): Int {
    val index = toIntOrNull()
    require(index != null && all { it in '0'..'9' }) { "Invalid array index '$this'" }
    return index
}

private inline fun <T> valueResult(keys: Array<out String>, block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: ClosedResolverException) {
        valueFailure(keys, e)
    } catch (e: EvaluationException) {
        valueFailure(keys, e)
    } catch (e: EvaluableException) {
        valueFailure(keys, e)
    } catch (e: IllegalArgumentException) {
        valueFailure(keys, e)
    }

private fun <T> valueFailure(keys: Array<out String>, cause: Exception): Result<T> {
    val path = if (keys.isEmpty()) "<root>" else keys.joinToString(".")
    return Result.failure(IllegalArgumentException("Cannot read '$path'. ${cause.message}", cause))
}
