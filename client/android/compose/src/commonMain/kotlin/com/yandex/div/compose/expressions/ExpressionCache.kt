package com.yandex.div.compose.expressions

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.mutableStateOf
import com.yandex.div.compose.di.DivLocalScope
import com.yandex.div.model.expression.Expression
import com.yandex.div.runtime.expression.ExpressionResolver
import com.yandex.div.runtime.expression.evaluate
import com.yandex.div.runtime.expression.observe
import dev.zacsweers.metro.Inject
import kotlin.reflect.KClass

/**
 * Shares an observed value within one resolver scope. Each key must identify both the expression
 * and its result type. A subscription stays active while any pending or remembered reference
 * remains. Cache access and updates are confined to the UI thread.
 */
@DivLocalScope
@Inject
internal class ExpressionCache(private val expressionResolver: ExpressionResolver) {

    data class Key<T : Any>(
        val rawExpression: String,
        val valueType: KClass<T>,
    )

    class Entry<T : Any>(
        val key: Key<T>,
        initialValue: T
    ) {
        val state: MutableState<T> = mutableStateOf(initialValue)
        var subscription: AutoCloseable? = null
        var pendingRefCount: Int = 0
        var refCount: Int = 0
    }

    private val entries = HashMap<Key<*>, Entry<*>>()

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> getOrCreate(
        expression: Expression<T>,
        valueType: KClass<T>,
    ): ExpressionCacheRef<T> {
        val key = Key(expression.rawValue.toString(), valueType)
        val entry = entries.getOrPut(key) {
            Entry(
                key = key,
                initialValue = expression.evaluate(expressionResolver),
            ).also { entry ->
                entry.subscription = expression.observe(expressionResolver) { value ->
                    entry.state.value = value
                }
            }
        } as Entry<T>
        entry.pendingRefCount++
        return ExpressionCacheRef(this, entry)
    }

    /**
     * Promotes a pending reference to the [entry] created and subscribed by [getOrCreate].
     */
    fun <T : Any> retain(entry: Entry<T>) {
        if (entry.pendingRefCount <= 0) {
            return
        }
        entry.pendingRefCount--
        entry.refCount++
    }

    fun <T : Any> release(entry: Entry<T>) {
        if (entry.refCount <= 0) {
            return
        }
        entry.refCount--
        removeIfUnused(entry)
    }

    fun <T : Any> abandon(entry: Entry<T>) {
        if (entry.pendingRefCount <= 0) {
            return
        }
        entry.pendingRefCount--
        removeIfUnused(entry)
    }

    private fun <T : Any> removeIfUnused(entry: Entry<T>) {
        if (entry.pendingRefCount == 0 && entry.refCount == 0) {
            entry.subscription?.close()
            entry.subscription = null
            entries.remove(entry.key)
        }
    }
}

/**
 * A [RememberObserver] that manages one reference in [ExpressionCache].
 *
 * [onRemembered] promotes a pending reference; [onForgotten] releases
 * a remembered reference; [onAbandoned] releases one that never reached the apply phase.
 */
internal class ExpressionCacheRef<T : Any>(
    private val cache: ExpressionCache,
    private val entry: ExpressionCache.Entry<T>,
) : RememberObserver {

    val value: T get() = entry.state.value

    override fun onRemembered() {
        cache.retain(entry)
    }

    override fun onForgotten() {
        cache.release(entry)
    }

    override fun onAbandoned() {
        cache.abandon(entry)
    }
}
