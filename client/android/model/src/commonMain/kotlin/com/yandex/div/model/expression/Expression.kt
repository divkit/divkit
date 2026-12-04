package com.yandex.div.model.expression

import kotlin.jvm.JvmStatic

/**
 * Represents a single typed value. It can hold a [constant] value or expression text
 * that refers to variables or calls functions. For example, `Profile: @{name} (@{team})`
 * can evaluate to `Profile: John (Design)`.
 *
 * With the `:runtime` module, call `evaluate(resolver)` to get the value in the context
 * supplied by an `ExpressionResolver`. Use `observe(resolver, callback)` to receive
 * subsequent updates, or `observeWithInitialValue(resolver, callback)` to also receive the current
 * value when available. Close the returned subscription when updates are no longer needed.
 *
 * @param T The type of the evaluated value.
 */
public abstract class Expression<T : Any> internal constructor() {

    /** The underlying constant or expression text used for equality and hashing. */
    public abstract val rawValue: Any

    override fun equals(other: Any?): Boolean {
        if (other !is Expression<*>) {
            return false
        }

        return rawValue == other.rawValue
    }

    override fun hashCode(): Int {
        return rawValue.hashCode() * 16
    }

    public companion object {

        @JvmStatic
        public fun <T : Any> constant(value: T): Expression<T> = ConstantExpression(value)
    }
}
