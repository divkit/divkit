package com.yandex.div.parser.json

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.json.withNormalizedNumbers
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.DataArray
import com.yandex.div.core.type.DataObject
import com.yandex.div.core.type.Url
import com.yandex.div.model.value.Converter
import com.yandex.div.model.value.EvaluableValueConverter
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlin.jvm.JvmField
import kotlinx.serialization.json.JsonArray as KtxArray
import kotlinx.serialization.json.JsonElement as KtxElement
import kotlinx.serialization.json.JsonObject as KtxObject

internal typealias Transform<T, R> = Converter<T, R>

@JvmField
internal val COLOR_TO_STRING: Transform<Color, String> = Color::toString

@JvmField
internal val URL_TO_STRING: Transform<Url, String> = Url::toString

@OptIn(InternalApi::class)
@JvmField
internal val ANY_TO_JSON_OBJECT: Transform<Any, JsonObject> = EvaluableValueConverter { value ->
    when (value) {
        is JsonObject -> value.withNormalizedNumbers()
        is DataObject -> JsonObject(value.toKtxObject())
        else -> throw ClassCastException("Expected a JSON object")
    }
}

@OptIn(InternalApi::class)
@JvmField
internal val ANY_TO_JSON_ARRAY: Transform<Any, JsonArray> = EvaluableValueConverter { value ->
    when (value) {
        is JsonArray -> value.withNormalizedNumbers()
        is DataArray -> JsonArray(value.toKtxArray())
        else -> throw ClassCastException("Expected a JSON array")
    }
}

private fun DataObject.toKtxObject(): KtxObject = KtxObject(associate { (key, value) -> key to value.toKtxElement() })

private fun DataArray.toKtxArray(): KtxArray = KtxArray(map { it.toKtxElement() })

@OptIn(InternalApi::class)
private fun Any?.toKtxElement(): KtxElement = when (this) {
    null -> JsonNull
    is JsonObject -> withNormalizedNumbers().asKtxJsonObject()
    is JsonArray -> withNormalizedNumbers().asKtxJsonArray()
    is DataObject -> toKtxObject()
    is DataArray -> toKtxArray()
    is String -> JsonPrimitive(this)
    is Boolean -> JsonPrimitive(this)
    is Number -> {
        require(toDouble().isFinite()) { "JSON does not allow non-finite numbers: $this" }
        JsonPrimitive(this)
    }
    else -> throw ClassCastException("Expected a JSON value, got ${this::class.simpleName}")
}
