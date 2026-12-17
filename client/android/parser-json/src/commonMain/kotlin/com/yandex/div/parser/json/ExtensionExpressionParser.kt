package com.yandex.div.parser.json

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivCornersRadius
import com.yandex.div.model.expression.Expression
import com.yandex.div.model.expression.ExpressionList
import com.yandex.div.model.value.ANY_TO_BOOLEAN
import com.yandex.div.model.value.ANY_TO_COLOR
import com.yandex.div.model.value.NUMBER_TO_DOUBLE
import com.yandex.div.model.value.NUMBER_TO_INT
import com.yandex.div.model.value.TYPE_HELPER_BOOLEAN
import com.yandex.div.model.value.TYPE_HELPER_COLOR
import com.yandex.div.model.value.TYPE_HELPER_DOUBLE
import com.yandex.div.model.value.TYPE_HELPER_INT
import com.yandex.div.model.value.TYPE_HELPER_STRING
import com.yandex.div.model.value.ValueValidator
import com.yandex.div.model.value.json.ANY_TO_URL_REFERENCE
import com.yandex.div.model.value.json.TYPE_HELPER_URL_REFERENCE
import com.yandex.div.parser.json.context.ParsingContext

/**
 * Reads extension parameters with the same conversions and validation as generated fields.
 */
@InternalApi
public class ExtensionExpressionParser(
    private val context: ParsingContext,
    private val json: JsonObject,
) {
    public fun double(
        key: String,
        validator: ValueValidator<Double> = alwaysValid(),
    ): Expression<Double>? {
        return JsonExpressionParser.readOptionalExpression(
            context = context,
            jsonObject = json,
            key = key,
            typeHelper = TYPE_HELPER_DOUBLE,
            transform = NUMBER_TO_DOUBLE,
            validator = validator,
        )
    }

    public fun long(
        key: String,
        validator: ValueValidator<Long> = alwaysValid(),
    ): Expression<Long>? {
        return JsonExpressionParser.readOptionalExpression(
            context = context,
            jsonObject = json,
            key = key,
            typeHelper = TYPE_HELPER_INT,
            transform = NUMBER_TO_INT,
            validator = validator,
        )
    }

    public fun boolean(
        key: String,
        default: Expression<Boolean>? = null,
    ): Expression<Boolean>? {
        return JsonExpressionParser.readOptionalExpression(
            context = context,
            jsonObject = json,
            key = key,
            typeHelper = TYPE_HELPER_BOOLEAN,
            transform = ANY_TO_BOOLEAN,
            defaultValue = default,
        )
    }

    public fun string(key: String): Expression<String>? {
        return JsonExpressionParser.readOptionalExpression(
            context = context,
            jsonObject = json,
            key = key,
            typeHelper = TYPE_HELPER_STRING,
        )
    }

    public fun url(key: String): Expression<Url>? {
        return JsonExpressionParser.readOptionalExpression(
            context = context,
            jsonObject = json,
            key = key,
            typeHelper = TYPE_HELPER_URL_REFERENCE,
            transform = ANY_TO_URL_REFERENCE,
        )
    }

    public fun colors(key: String): ExpressionList<Color>? {
        return JsonExpressionParser.readOptionalExpressionList(
            context = context,
            jsonObject = json,
            key = key,
            typeHelper = TYPE_HELPER_COLOR,
            transform = ANY_TO_COLOR,
        )
    }

    public fun doubles(key: String): ExpressionList<Double>? {
        return JsonExpressionParser.readOptionalExpressionList(
            context = context,
            jsonObject = json,
            key = key,
            typeHelper = TYPE_HELPER_DOUBLE,
            transform = NUMBER_TO_DOUBLE,
        )
    }

    public fun cornersRadius(key: String): DivCornersRadius? {
        return JsonPropertyParser.readOptional(
            context = context,
            jsonObject = json,
            key = key,
            deserializer = builtInParserComponent.divCornersRadiusJsonEntityParser,
        )
    }

    public fun actions(key: String): List<DivAction>? {
        return JsonPropertyParser.readOptionalList(
            context = context,
            jsonObject = json,
            key = key,
            deserializer = builtInParserComponent.divActionJsonEntityParser,
        )
    }
}
