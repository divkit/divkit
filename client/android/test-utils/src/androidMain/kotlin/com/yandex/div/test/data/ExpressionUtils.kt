package com.yandex.div.test.data

import android.net.Uri
import com.yandex.div.internal.parser.STRING_TO_COLOR_INT
import com.yandex.div.internal.parser.STRING_TO_URI
import com.yandex.div.internal.parser.TYPE_HELPER_BOOLEAN
import com.yandex.div.internal.parser.TYPE_HELPER_COLOR
import com.yandex.div.internal.parser.TYPE_HELPER_DICT
import com.yandex.div.internal.parser.TYPE_HELPER_DOUBLE
import com.yandex.div.internal.parser.TYPE_HELPER_INT
import com.yandex.div.internal.parser.TYPE_HELPER_JSON_ARRAY
import com.yandex.div.internal.parser.TYPE_HELPER_STRING
import com.yandex.div.internal.parser.TYPE_HELPER_URI
import com.yandex.div.internal.parser.TypeHelper
import com.yandex.div.json.expressions.Expression
import com.yandex.div2.DivAlignmentHorizontal
import com.yandex.div2.DivAlignmentVertical
import com.yandex.div2.DivPager
import com.yandex.div2.DivTransitionSelector
import com.yandex.div2.DivTrigger
import com.yandex.div2.DivVisibility
import org.json.JSONArray
import org.json.JSONObject
import kotlin.test.fail

public fun <T : Any> constant(value: T): Expression.ConstantExpression<T> =
    Expression.ConstantExpression(value)

public fun expression(expression: String, failOnError: Boolean = true): Expression<String> {
    return Expression.MutableExpression<String, String>(
        expressionKey = "test",
        rawExpression = expression,
        converter = null,
        validator = { true },
        logger = { if (failOnError) fail(it.message) },
        typeHelper = TYPE_HELPER_STRING
    )
}

public fun booleanExpression(expression: String): Expression<Boolean> {
    return Expression.MutableExpression<Boolean, Boolean>(
        expressionKey = "test",
        rawExpression = expression,
        converter = { it },
        validator = { true },
        logger = throwingErrorLogger,
        typeHelper = TYPE_HELPER_BOOLEAN,
    )
}

public fun doubleExpression(expression: String): Expression<Double> {
    return Expression.MutableExpression<Double, Double>(
        expressionKey = "test",
        rawExpression = expression,
        converter = { it },
        validator = { true },
        logger = throwingErrorLogger,
        typeHelper = TYPE_HELPER_DOUBLE,
    )
}

public fun colorExpression(expression: String): Expression<Int> {
    return Expression.MutableExpression(
        expressionKey = "test",
        rawExpression = expression,
        converter = STRING_TO_COLOR_INT,
        validator = { true },
        logger = throwingErrorLogger,
        typeHelper = TYPE_HELPER_COLOR,
    )
}

public fun intExpression(
    expression: String,
    failOnError: Boolean = true
): Expression<Long> {
    return Expression.MutableExpression<Long, Long>(
        expressionKey = "test",
        rawExpression = expression,
        converter = { it },
        validator = { true },
        logger = { if (failOnError) fail(it.message) },
        typeHelper = TYPE_HELPER_INT,
    )
}

public fun dictExpression(expression: String): Expression<JSONObject> {
    return Expression.MutableExpression<JSONObject, JSONObject>(
        expressionKey = "test",
        rawExpression = expression,
        converter = { it },
        validator = { true },
        logger = throwingErrorLogger,
        typeHelper = TYPE_HELPER_DICT,
    )
}

public fun arrayExpression(expression: String): Expression<JSONArray> {
    return Expression.MutableExpression<JSONArray, JSONArray>(
        expressionKey = "test",
        rawExpression = expression,
        converter = { it },
        validator = { true },
        logger = throwingErrorLogger,
        typeHelper = TYPE_HELPER_JSON_ARRAY,
    )
}

public fun uriExpression(expression: String, failOnError: Boolean = true): Expression<Uri> {
    return Expression.MutableExpression(
        expressionKey = "test",
        rawExpression = expression,
        converter = STRING_TO_URI,
        validator = { true },
        logger = { if (failOnError) fail(it.message) },
        typeHelper = TYPE_HELPER_URI,
    )
}

public fun visibilityExpression(expression: String): Expression<DivVisibility> {
    return Expression.MutableExpression(
        expressionKey = "test",
        rawExpression = expression,
        converter = DivVisibility::fromString,
        validator = { true },
        logger = throwingErrorLogger,
        typeHelper = TypeHelper.from(default = DivVisibility.VISIBLE) { it is DivVisibility },
    )
}

public fun alignmentHorizontalExpression(expression: String): Expression<DivAlignmentHorizontal> {
    return Expression.MutableExpression(
        expressionKey = "test",
        rawExpression = expression,
        converter = DivAlignmentHorizontal::fromString,
        validator = { true },
        logger = throwingErrorLogger,
        typeHelper = TypeHelper.from(default = DivAlignmentHorizontal.START) { it is DivAlignmentHorizontal },
    )
}

public fun alignmentVerticalExpression(expression: String): Expression<DivAlignmentVertical> {
    return Expression.MutableExpression(
        expressionKey = "test",
        rawExpression = expression,
        converter = DivAlignmentVertical::fromString,
        validator = { true },
        logger = throwingErrorLogger,
        typeHelper = TypeHelper.from(default = DivAlignmentVertical.TOP) { it is DivAlignmentVertical },
    )
}

public fun itemAlignmentExpression(expression: String): Expression<DivPager.ItemAlignment> {
    return Expression.MutableExpression(
        expressionKey = "test",
        rawExpression = expression,
        converter = DivPager.ItemAlignment::fromString,
        validator = { true },
        logger = throwingErrorLogger,
        typeHelper = TypeHelper.from(default = DivPager.ItemAlignment.CENTER) { it is DivPager.ItemAlignment },
    )
}

public fun transitionSelectorExpression(expression: String): Expression<DivTransitionSelector> {
    return Expression.MutableExpression(
        expressionKey = "test",
        rawExpression = expression,
        converter = DivTransitionSelector::fromString,
        validator = { true },
        logger = throwingErrorLogger,
        typeHelper = TypeHelper.from(default = DivTransitionSelector.NONE) { it is DivTransitionSelector },
    )
}

public fun triggerModeExpression(
    expression: String,
    failOnError: Boolean = true
): Expression<DivTrigger.Mode> {
    return Expression.MutableExpression(
        expressionKey = "test",
        rawExpression = expression,
        converter = DivTrigger.Mode::fromString,
        validator = { true },
        logger = { if (failOnError) fail(it.message) },
        typeHelper = TypeHelper.from(default = DivTrigger.Mode.ON_CONDITION) {
            it is DivTrigger.Mode
        },
    )
}
