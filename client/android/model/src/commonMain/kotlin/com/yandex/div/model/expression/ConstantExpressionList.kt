package com.yandex.div.model.expression

import com.yandex.div.core.annotations.InternalApi
import kotlin.jvm.JvmField

/**
 * Represents an ordered list of constants. Evaluation returns [values] in their
 * stored order. String items retain their escape sequences.
 *
 * @param T The type of each list item.
 */
@InternalApi
public class ConstantExpressionList<T : Any>(
    @JvmField public val values: List<T>,
) : ExpressionList<T>() {

    override fun hashCode(): Int {
        return values.hashCode() * 16
    }

    override fun equals(other: Any?): Boolean {
        return other is ConstantExpressionList<*> && values == other.values
    }
}
