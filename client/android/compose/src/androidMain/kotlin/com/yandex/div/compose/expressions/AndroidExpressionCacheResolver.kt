package com.yandex.div.compose.expressions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.model.expression.ConstantExpression
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.StringConstantExpression
import com.yandex.div.runtime.expression.ExpressionResolver
import com.yandex.div.runtime.expression.evaluate
import com.yandex.div.runtime.expression.observe
import dev.zacsweers.metro.Inject
import kotlin.reflect.KClass

@Inject
internal class AndroidExpressionCacheResolver(
    private val resolver: ExpressionResolver,
) : ExpressionCache.Resolver {
    override fun <T : Any> evaluate(key: ExpressionCache.Key<T>): T =
        (key as ModelExpressionKey<T>).expression.evaluate(resolver)

    override fun <T : Any> observe(
        key: ExpressionCache.Key<T>,
        onChange: (T) -> Unit,
    ): AutoCloseable = (key as ModelExpressionKey<T>).expression.observe(resolver, onChange)
}

@Composable
internal fun <T : Any> cachedObservedValue(
    expression: Expression<T>,
    valueType: KClass<T>,
    component: DivLocalComponent
): T {
    val cache = component.expressionCache
    val ref = remember(expression, cache) {
        cache.getOrCreate(expression, valueType)
    }
    return ref.value
}

internal fun <T : Any> ExpressionCache.getOrCreate(
    expression: Expression<T>,
    valueType: KClass<T>,
): ExpressionCacheRef<T> = getOrCreate(ModelExpressionKey(expression, valueType))

private class ModelExpressionKey<T : Any>(
    val expression: Expression<T>,
    private val valueType: KClass<T>,
) : ExpressionCache.Key<T> {
    private val rawExpression = expression.rawValue.toString()

    override fun equals(other: Any?): Boolean =
        other is ModelExpressionKey<*> &&
            rawExpression == other.rawExpression && valueType == other.valueType

    override fun hashCode(): Int = 31 * rawExpression.hashCode() + valueType.hashCode()
}

/**
 * Observes the expression in the scope of the given [component] instead of the current
 * composition local — for reads made on behalf of a child element from its parent's composition,
 * e.g. the container layout pre-pass over collection items.
 */
@Composable
internal inline fun <reified T : Any> Expression<T>.observedValue(component: DivLocalComponent): T =
    observedValue(component, T::class)

@Composable
internal fun <T : Any> Expression<T>.observedValue(
    component: DivLocalComponent,
    valueType: KClass<T>,
): T = when (this) {
    is ConstantExpression, is StringConstantExpression -> evaluate(component.expressionResolver)
    else -> cachedObservedValue(this, valueType, component)
}
