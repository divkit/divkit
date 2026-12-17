package com.yandex.div.compose.expressions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.utils.toColor
import com.yandex.div.model.expression.ConstantExpression
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.StringConstantExpression
import com.yandex.div.runtime.expression.evaluate
import kotlin.reflect.KClass
import com.yandex.div.core.type.Color as DivColor

@Composable
public inline fun <reified T : Any> Expression<T>?.observedValue(defaultValue: T): T {
    return observedValue(defaultValue, T::class)
}

@PublishedApi
@Composable
internal fun <T : Any> Expression<T>?.observedValue(
    defaultValue: T,
    valueType: KClass<T>
): T {
    return when (this) {
        null -> defaultValue
        is ConstantExpression, is StringConstantExpression -> evaluate(LocalComponent.current.expressionResolver)
        else -> cachedObservedValue(this, valueType, LocalComponent.current)
    }
}

@Composable
public fun Expression<Double>?.observedFloatValue(defaultValue: Float): Float {
    return observedValue(defaultValue.toDouble()).toFloat()
}

@Composable
public fun Expression<Long>?.observedIntValue(defaultValue: Int): Int {
    return observedValue(defaultValue.toLong()).toInt()
}

@Composable
public inline fun <reified T : Any> Expression<T>.observedValue(): T {
    return observedValue(T::class)
}

@PublishedApi
@Composable
internal fun <T : Any> Expression<T>.observedValue(valueType: KClass<T>): T {
    val component = LocalComponent.current
    return when (this) {
        is ConstantExpression, is StringConstantExpression -> evaluate(component.expressionResolver)
        else -> cachedObservedValue(this, valueType, component)
    }
}

@Composable
public fun Expression<DivColor>.observedColorValue(): Color {
    return observedValue().toColor()
}

@Composable
public fun Expression<Long>.observedIntValue(): Int {
    return observedValue().toInt()
}

@Composable
public fun Expression<Double>.observedFloatValue(): Float {
    return observedValue().toFloat()
}

@Composable
internal inline fun <reified T : Any, R> Expression<T>.observedValue(
    crossinline transform: (T) -> R
): R {
    val component = LocalComponent.current
    return when (this) {
        is ConstantExpression, is StringConstantExpression ->
            remember(this, component.expressionResolver) {
                transform(evaluate(component.expressionResolver))
            }

        else -> {
            val value = cachedObservedValue(this, T::class, component)
            remember(value) { transform(value) }
        }
    }
}
