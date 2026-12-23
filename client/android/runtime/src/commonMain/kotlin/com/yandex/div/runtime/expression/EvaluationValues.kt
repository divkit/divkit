@file:Suppress("DEPRECATION")

package com.yandex.div.runtime.expression

import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.DataArray
import com.yandex.div.core.type.DataObject
import com.yandex.div.core.type.Url
import com.yandex.div.model.value.Converter
import com.yandex.div.model.value.TypeHelper
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonArray as KtxArray
import kotlinx.serialization.json.JsonObject as KtxObject

internal fun Any.evaluableValueToFieldValue(
    fieldType: TypeHelper<*>,
    urlConverter: Converter<Any, Url>,
): Any = when (this) {
    is Url if fieldType.typeDefault is String -> urlConverter(this)
    is Url -> Url.absolute(toString())
    is DataObject if fieldType.typeDefault is JsonObject ->
        this as? JsonObject ?: JsonObject(toKtxObject())
    is DataArray if fieldType.typeDefault is JsonArray ->
        this as? JsonArray ?: JsonArray(toKtxArray())
    else -> this
}

private fun DataObject.toKtxObject(): KtxObject = KtxObject(associate { (key, value) ->
    key to value.toJsonElement()
})

private fun DataArray.toKtxArray(): KtxArray = KtxArray(map { it.toJsonElement() })

private fun Any?.toJsonElement(): JsonElement = when (this) {
    null -> JsonNull
    is JsonObject -> asKtxJsonObject()
    is JsonArray -> asKtxJsonArray()
    is DataObject -> toKtxObject()
    is DataArray -> toKtxArray()
    is Boolean -> JsonPrimitive(this)
    is Number -> JsonPrimitive(this)
    else -> JsonPrimitive(toString())
}
