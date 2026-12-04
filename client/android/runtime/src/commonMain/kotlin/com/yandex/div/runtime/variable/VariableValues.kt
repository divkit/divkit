package com.yandex.div.runtime.variable

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.evaluable.types.DateTime
import com.yandex.div.model.DivEvaluableType

@InternalApi
@Throws(VariableMutationException::class)
public fun Variable.castAndSetValue(value: Any) {
    when (this) {
        is Variable.ArrayVariable -> set(
            checkValueAndCast<JsonArray>(variableName = name, value = value)
        )
        is Variable.BooleanVariable -> set(
            checkValueAndCast<Boolean>(variableName = name, value = value)
        )
        is Variable.ColorVariable -> set(
            checkValueAndCast<Color>(variableName = name, value = value)
        )
        is Variable.DictVariable -> set(
            checkValueAndCast<JsonObject>(variableName = name, value = value)
        )
        is Variable.DoubleVariable -> set(
            checkValueAndCast<Double>(variableName = name, value = value)
        )
        is Variable.IntegerVariable -> set(
            checkValueAndCast<Long>(variableName = name, value = value)
        )
        is Variable.StringVariable -> set(
            checkValueAndCast<String>(variableName = name, value = value)
        )
        is Variable.UrlVariable -> set(checkValueAndCast<Url>(variableName = name, value = value))
        is Variable.PropertyVariable -> set(checkValueAndCast(value))
    }
}

private fun Variable.PropertyVariable.checkValueAndCast(value: Any): Any {
    return when (valueType) {
        DivEvaluableType.ARRAY -> checkValueAndCast<JsonArray>(variableName = name, value = value)
        DivEvaluableType.BOOLEAN -> checkValueAndCast<Boolean>(variableName = name, value = value)
        DivEvaluableType.COLOR -> checkValueAndCast<Color>(variableName = name, value = value)
        DivEvaluableType.DATETIME -> checkValueAndCast<DateTime>(variableName = name, value = value)
        DivEvaluableType.DICT -> checkValueAndCast<JsonObject>(variableName = name, value = value)
        DivEvaluableType.INTEGER -> checkValueAndCast<Long>(variableName = name, value = value)
        DivEvaluableType.NUMBER -> checkValueAndCast<Double>(variableName = name, value = value)
        DivEvaluableType.STRING -> checkValueAndCast<String>(variableName = name, value = value)
        DivEvaluableType.URL -> checkValueAndCast<Url>(variableName = name, value = value)
    }
}

private inline fun <reified T : Any> checkValueAndCast(variableName: String, value: Any): T {
    (value as? T)?.let {
        return it
    }

    val valueType = when (value) {
        is Double -> "number"
        is JsonArray -> "array"
        is JsonObject -> "dict"
        else -> value::class.simpleName?.lowercase()
    }
    throw VariableMutationException(
        "Trying to set value with invalid type ($valueType) to variable $variableName"
    )
}
