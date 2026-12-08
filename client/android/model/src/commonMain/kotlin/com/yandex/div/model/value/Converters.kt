package com.yandex.div.model.value

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import kotlin.jvm.JvmField
import com.yandex.div.evaluable.types.Url as EvaluableUrl

/**
 * Converts an evaluated value to the type of the field.
 */
public typealias Converter<T, R> = (T) -> R

/**
 * Converts the evaluator's result directly, before runtime adapts it to model types.
 * The resolver calls this converter even when the result already has the field's type.
 */
@InternalApi
public fun interface EvaluableValueConverter<T, R> : (T) -> R {
    override fun invoke(value: T): R
}

private val AS_IS: Converter<Any?, Any?> = { it }

@InternalApi
@Suppress("UNCHECKED_CAST")
public fun <T> doNotConvert(): Converter<T, T> = AS_IS as Converter<T, T>

@JvmField
public val NUMBER_TO_INT: Converter<Number, Long> = { it.toLong() }

@JvmField
public val NUMBER_TO_DOUBLE: Converter<Number, Double> = { it.toDouble() }

@JvmField
public val ANY_TO_BOOLEAN: Converter<Any, Boolean> = { value ->
    when (value) {
        is Boolean -> value
        is Double -> value.toBooleanOrNull()
        is Number -> value.toInt().toBooleanOrNull()
        else -> null
    } ?: throw ClassCastException("Received value of wrong type")
}

@JvmField
public val ANY_TO_URL: Converter<Any, Url> = { value ->
    when (value) {
        is String -> Url.create(value)
        is Url -> value
        is EvaluableUrl -> Url.create(value.value)
        else -> throw ClassCastException("Received value of wrong type")
    }
}

@JvmField
public val ANY_TO_COLOR: Converter<Any, Color> = { value ->
    when (value) {
        is String -> Color.parse(value)
        is Color -> value
        else -> throw ClassCastException("Received value of wrong type")
    }
}

private fun Int.toBooleanOrNull(): Boolean? = when (this) {
    0 -> false
    1 -> true
    else -> null
}

private fun Double.toBooleanOrNull(): Boolean? = when (this) {
    0.0 -> false
    1.0 -> true
    else -> null
}
