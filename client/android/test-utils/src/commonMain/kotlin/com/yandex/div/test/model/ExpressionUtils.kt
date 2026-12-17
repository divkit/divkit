package com.yandex.div.test.model

import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.model.DivAlignmentHorizontal
import com.yandex.div.model.DivAlignmentVertical
import com.yandex.div.model.DivPager
import com.yandex.div.model.DivTransitionSelector
import com.yandex.div.model.DivTrigger
import com.yandex.div.model.DivVisibility
import com.yandex.div.model.expression.ConstantExpression
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.MutableExpression
import com.yandex.div.model.value.ANY_TO_COLOR
import com.yandex.div.model.value.ExpressionValueConversion
import com.yandex.div.model.value.TYPE_HELPER_BOOLEAN
import com.yandex.div.model.value.TYPE_HELPER_COLOR
import com.yandex.div.model.value.TYPE_HELPER_DICT
import com.yandex.div.model.value.TYPE_HELPER_DOUBLE
import com.yandex.div.model.value.TYPE_HELPER_INT
import com.yandex.div.model.value.TYPE_HELPER_JSON_ARRAY
import com.yandex.div.model.value.TYPE_HELPER_STRING
import com.yandex.div.model.value.TypeHelper
import com.yandex.div.model.value.alwaysValid
import com.yandex.div.model.value.doNotConvert
import com.yandex.div.model.value.json.ANY_TO_URL_REFERENCE
import com.yandex.div.model.value.json.TYPE_HELPER_URL_REFERENCE

public val throwingErrorHandler: (Exception) -> Unit = { throw it }

public fun <T : Any> constant(value: T): ConstantExpression<T> = ConstantExpression(value)

public fun expression(expression: String, failOnError: Boolean = true): Expression<String> =
    mutableExpression<String, String>(
        expression,
        TYPE_HELPER_STRING,
        converter = null,
        onError = assertionOnError(failOnError),
    )

public fun booleanExpression(expression: String): Expression<Boolean> =
    mutableExpression(expression, TYPE_HELPER_BOOLEAN, doNotConvert())

public fun doubleExpression(expression: String): Expression<Double> =
    mutableExpression(expression, TYPE_HELPER_DOUBLE, doNotConvert())

public fun colorExpression(expression: String): Expression<Color> =
    mutableExpression(expression, TYPE_HELPER_COLOR, ANY_TO_COLOR)

public fun intExpression(expression: String, failOnError: Boolean = true): Expression<Long> =
    mutableExpression(
        expression,
        TYPE_HELPER_INT,
        doNotConvert(),
        onError = assertionOnError(failOnError),
    )

public fun dictExpression(expression: String): Expression<JsonObject> =
    mutableExpression(expression, TYPE_HELPER_DICT, doNotConvert())

public fun arrayExpression(expression: String): Expression<JsonArray> =
    mutableExpression(expression, TYPE_HELPER_JSON_ARRAY, doNotConvert())

public fun uriExpression(expression: String, failOnError: Boolean = true): Expression<Url> =
    mutableExpression(
        expression,
        TYPE_HELPER_URL_REFERENCE,
        ANY_TO_URL_REFERENCE,
        onError = assertionOnError(failOnError),
    )

public fun visibilityExpression(expression: String): Expression<DivVisibility> =
    enumExpression(expression, DivVisibility.VISIBLE, DivVisibility::fromString)

public fun alignmentHorizontalExpression(expression: String): Expression<DivAlignmentHorizontal> =
    enumExpression(expression, DivAlignmentHorizontal.START, DivAlignmentHorizontal::fromString)

public fun alignmentVerticalExpression(expression: String): Expression<DivAlignmentVertical> =
    enumExpression(expression, DivAlignmentVertical.TOP, DivAlignmentVertical::fromString)

public fun itemAlignmentExpression(expression: String): Expression<DivPager.ItemAlignment> =
    enumExpression(expression, DivPager.ItemAlignment.CENTER, DivPager.ItemAlignment::fromString)

public fun transitionSelectorExpression(expression: String): Expression<DivTransitionSelector> =
    enumExpression(expression, DivTransitionSelector.NONE, DivTransitionSelector::fromString)

public fun triggerModeExpression(
    expression: String,
    failOnError: Boolean = true,
): Expression<DivTrigger.Mode> = enumExpression(
    expression,
    DivTrigger.Mode.ON_CONDITION,
    DivTrigger.Mode::fromString,
    onError = assertionOnError(failOnError),
)

internal inline fun <reified T : Enum<T>> enumExpression(
    expression: String,
    default: T,
    noinline converter: (String) -> T?,
    key: String = "test",
    noinline onError: (Exception) -> Unit = throwingErrorHandler,
): Expression<T> = mutableExpression(
    expression,
    TypeHelper.from(default) { it is T },
    converter,
    key,
    onError,
)

private fun <R, T : Any> mutableExpression(
    expression: String,
    typeHelper: TypeHelper<T>,
    converter: ((R) -> T?)?,
    key: String = "test",
    onError: (Exception) -> Unit = throwingErrorHandler,
): Expression<T> = MutableExpression(
    expressionKey = key,
    rawExpression = expression,
    converter = converter,
    validator = alwaysValid(),
    typeHelper = typeHelper,
    valueConversion = ExpressionValueConversion.DEFAULT,
    evaluationErrorHandler = onError,
)

private fun assertionOnError(failOnError: Boolean): (Exception) -> Unit = { error ->
    if (failOnError) throw AssertionError(error.message)
}
