package com.yandex.div.model.expression

import com.yandex.div.core.annotations.InternalApi
import kotlin.jvm.JvmField

/**
 * Represents a constant value. Evaluation returns [value] as supplied, including
 * any escape sequences in a string.
 *
 * @param T The type of the constant value.
 */
@InternalApi
public class ConstantExpression<T : Any>(
    @JvmField public val value: T
) : Expression<T>() {

    override val rawValue: Any
        get() = value
}
