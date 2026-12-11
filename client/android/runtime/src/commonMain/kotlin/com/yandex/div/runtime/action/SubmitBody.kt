package com.yandex.div.runtime.action

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.evaluable.MissingVariableException
import com.yandex.div.model.DivVariable
import com.yandex.div.runtime.variable.VariableSource
import com.yandex.div.runtime.variable.name

@InternalApi
public fun createSubmitBody(
    variables: List<DivVariable>?,
    variableSource: VariableSource,
    reportError: (Exception) -> Unit,
): String {
    if (variables.isNullOrEmpty()) {
        return ""
    }

    val values = buildMap {
        variables.forEach {
            val name = it.name
            val variable = variableSource.getMutableVariable(name)
            if (variable == null) {
                reportError(MissingVariableException(name))
            } else {
                put(name, variable.getValue())
            }
        }
    }
    return JsonObject {
        values.forEach { (name, value) ->
            put(name, value.toJsonValue())
        }
    }.toString()
}

private fun Any.toJsonValue(): Any = when (this) {
    is String, is Boolean, is Int, is Long, is Float, is Double, is JsonObject, is JsonArray -> this
    else -> toString()
}
