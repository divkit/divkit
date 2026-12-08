package com.yandex.div.runtime.variable

import com.yandex.div.core.type.Color
import com.yandex.div.evaluable.function.DateTime
import com.yandex.div.evaluable.types.DateTime
import com.yandex.div.model.DivEvaluableType
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.MutableExpression
import com.yandex.div.model.expression.StringConstantExpression
import com.yandex.div.model.value.ANY_TO_BOOLEAN
import com.yandex.div.model.value.ANY_TO_COLOR
import com.yandex.div.model.value.ANY_TO_URL
import com.yandex.div.model.value.Converter
import com.yandex.div.model.value.NUMBER_TO_DOUBLE
import com.yandex.div.model.value.NUMBER_TO_INT
import com.yandex.div.model.value.TYPE_HELPER_BOOLEAN
import com.yandex.div.model.value.TYPE_HELPER_COLOR
import com.yandex.div.model.value.TYPE_HELPER_DICT
import com.yandex.div.model.value.TYPE_HELPER_DOUBLE
import com.yandex.div.model.value.TYPE_HELPER_INT
import com.yandex.div.model.value.TYPE_HELPER_JSON_ARRAY
import com.yandex.div.model.value.TYPE_HELPER_STRING
import com.yandex.div.model.value.TYPE_HELPER_URL
import com.yandex.div.model.value.TypeHelper
import com.yandex.div.model.value.alwaysValid
import com.yandex.div.model.value.doNotConvert
import com.yandex.div.model.value.json.ANY_TO_URL_REFERENCE
import com.yandex.div.model.value.json.TYPE_HELPER_URL_REFERENCE
import com.yandex.div.runtime.expression.typeMismatch

private const val EXPR_OPEN_SYMBOLS = "@{"

/**
 * Reads a raw string, for example a property variable getter, as an expression of [expectedType].
 */
internal fun readTypedExpression(
    raw: String,
    key: String,
    expectedType: DivEvaluableType,
    isFromJson: Boolean,
): Expression<*> {
    @Suppress("UNCHECKED_CAST")
    fun <T, R : Any> readExpression(typeHelper: TypeHelper<R>, converter: Converter<T, R>): Expression<R> {
        if (raw.contains(EXPR_OPEN_SYMBOLS)) {
            return MutableExpression(key, raw, converter, alwaysValid(), typeHelper, isFromJson = isFromJson)
        }
        if (!typeHelper.isTypeValid(raw)) {
            throw typeMismatch(key, raw, raw)
        }
        return StringConstantExpression(raw) as Expression<R>
    }

    return when (expectedType) {
        DivEvaluableType.STRING -> readExpression(TYPE_HELPER_STRING, doNotConvert())
        DivEvaluableType.INTEGER -> readExpression(TYPE_HELPER_INT, NUMBER_TO_INT)
        DivEvaluableType.NUMBER -> readExpression(TYPE_HELPER_DOUBLE, NUMBER_TO_DOUBLE)
        DivEvaluableType.BOOLEAN -> readExpression(TYPE_HELPER_BOOLEAN, ANY_TO_BOOLEAN)
        DivEvaluableType.URL -> if (isFromJson) {
            readExpression(TYPE_HELPER_URL_REFERENCE, ANY_TO_URL_REFERENCE)
        } else {
            readExpression(TYPE_HELPER_URL, ANY_TO_URL)
        }
        DivEvaluableType.COLOR -> readExpression(
            if (isFromJson) TYPE_HELPER_JSON_PROPERTY_COLOR else TYPE_HELPER_COLOR,
            ANY_TO_COLOR,
        )
        DivEvaluableType.DICT -> readExpression(TYPE_HELPER_DICT, doNotConvert())
        DivEvaluableType.ARRAY -> readExpression(TYPE_HELPER_JSON_ARRAY, doNotConvert())
        DivEvaluableType.DATETIME -> readExpression(TYPE_HELPER_DATETIME, doNotConvert())
    }
}

private val TYPE_HELPER_JSON_PROPERTY_COLOR = TypeHelper.from(Color.create(0)) { it is Color }

private val TYPE_HELPER_DATETIME = object : TypeHelper<DateTime> {

    override val typeDefault: DateTime by lazy { DateTime(0L) }

    override fun isTypeValid(value: Any): Boolean = value is DateTime
}
