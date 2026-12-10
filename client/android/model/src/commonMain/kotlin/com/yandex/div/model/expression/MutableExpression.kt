package com.yandex.div.model.expression

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.evaluable.Evaluable
import com.yandex.div.model.value.Converter
import com.yandex.div.model.value.ExpressionValueConversion
import com.yandex.div.model.value.TypeHelper
import com.yandex.div.model.value.ValueValidator

/**
 * Describes a field value computed from [rawExpression].
 *
 * Resolvers that evaluate the same instance share [evaluable] and [lastValidValue].
 * If evaluation fails, a resolver can reuse a fallback saved by another resolver even
 * after that resolver closes. With no saved fallback, the resolver evaluates
 * [fieldDefaultValue] when present or uses [TypeHelper.typeDefault].
 *
 * @param R The input type of [converter].
 * @param T The field's value type.
 * @property expressionKey The field identifier used during resolution and in diagnostics.
 * @property rawExpression The original expression text, including any `@{...}` markers.
 * @property converter The optional conversion from the evaluated result to the field type.
 * @property validator The field-specific constraints checked on the resolved value.
 * @property typeHelper The expected value type and its default.
 * @property fieldDefaultValue An optional expression that supplies the field's fallback value.
 * @property valueConversion Rules for result conversion and property getter retyping.
 * @property evaluationErrorHandler Receives evaluation errors for the parsing context, when present.
 */
@InternalApi
public class MutableExpression<R, T : Any>(
    public val expressionKey: String,
    public val rawExpression: String,
    public val converter: Converter<R, T?>?,
    public val validator: ValueValidator<T>,
    public val typeHelper: TypeHelper<T>,
    public val fieldDefaultValue: Expression<T>? = null,
    public val valueConversion: ExpressionValueConversion,
    public val evaluationErrorHandler: ((Exception) -> Unit)? = null,
) : Expression<T>() {

    public constructor(
        expressionKey: String,
        rawExpression: String,
        converter: Converter<R, T?>?,
        validator: ValueValidator<T>,
        typeHelper: TypeHelper<T>,
        fieldDefaultValue: Expression<T>? = null,
    ) : this(
        expressionKey, rawExpression, converter, validator, typeHelper, fieldDefaultValue,
        ExpressionValueConversion.DEFAULT,
    )

    public val evaluable: Evaluable by lazy { Evaluable.lazy(rawExpression) }

    public var lastValidValue: T? = null

    override val rawValue: Any
        get() = rawExpression
}
