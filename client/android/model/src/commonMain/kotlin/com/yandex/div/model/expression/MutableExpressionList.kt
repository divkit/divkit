package com.yandex.div.model.expression

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.model.value.ListValidator

/**
 * Holds expressions whose evaluated values are validated together as a list.
 *
 * Resolvers that evaluate the same instance share [lastValidValues]. They can reuse it
 * when a later evaluation or validation fails.
 *
 * @param T The type of each evaluated item.
 * @property key The list identifier used in evaluation diagnostics.
 * @property expressions A copy of the item expressions in list order.
 * @property validator Checks the complete list of evaluated values.
 * @property evaluationErrorHandler Receives list validation errors for the parsing context, when present.
 */
@InternalApi
public class MutableExpressionList<T : Any>(
    public val key: String,
    expressions: List<Expression<T>>,
    public val validator: ListValidator<T>,
    public val evaluationErrorHandler: ((Exception) -> Unit)?,
) : ExpressionList<T>() {

    public constructor(
        key: String,
        expressions: List<Expression<T>>,
        validator: ListValidator<T>,
    ) : this(key, expressions, validator, evaluationErrorHandler = null)

    public val expressions: List<Expression<T>> = expressions.toList()

    public var lastValidValues: List<T>? = null

    override fun equals(other: Any?): Boolean =
        other is MutableExpressionList<*> && expressions == other.expressions

    override fun hashCode(): Int = expressions.hashCode() * 16
}
