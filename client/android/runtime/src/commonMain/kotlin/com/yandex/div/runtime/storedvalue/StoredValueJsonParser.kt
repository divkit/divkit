package com.yandex.div.runtime.storedvalue

import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.runtime.storedvalue.StoredValue.ArrayStoredValue
import com.yandex.div.runtime.storedvalue.StoredValue.BooleanStoredValue
import com.yandex.div.runtime.storedvalue.StoredValue.ColorStoredValue
import com.yandex.div.runtime.storedvalue.StoredValue.DictStoredValue
import com.yandex.div.runtime.storedvalue.StoredValue.DoubleStoredValue
import com.yandex.div.runtime.storedvalue.StoredValue.IntegerStoredValue
import com.yandex.div.runtime.storedvalue.StoredValue.StringStoredValue
import com.yandex.div.runtime.storedvalue.StoredValue.UrlStoredValue

private const val KEY_TYPE = "type"
private const val KEY_VALUE = "value"
private const val KEY_TIMESTAMP = "timestamp"
private const val KEY_LIFETIME = "lifetime"
private const val KEY_EXPIRATION_TIME = "expiration_time"

internal object StoredValueJsonParser {

    fun readValue(jsonObject: JsonObject, name: String): StoredValue {
        val typeName = jsonObject.getString(KEY_TYPE)
        val type = StoredValue.Type.fromString(typeName)
            ?: throw StoredValueException("Invalid stored value type: $typeName")
        return when (type) {
            StoredValue.Type.ARRAY -> ArrayStoredValue(name, jsonObject.getArray(KEY_VALUE))
            StoredValue.Type.BOOLEAN -> BooleanStoredValue(name, jsonObject.getBoolean(KEY_VALUE))
            StoredValue.Type.COLOR -> ColorStoredValue(name, Color.parse(jsonObject.getString(KEY_VALUE)))
            StoredValue.Type.DICT -> DictStoredValue(name, jsonObject.getObject(KEY_VALUE))
            StoredValue.Type.INTEGER -> IntegerStoredValue(name, jsonObject.getLong(KEY_VALUE))
            StoredValue.Type.NUMBER -> DoubleStoredValue(name, jsonObject.getDouble(KEY_VALUE))
            StoredValue.Type.STRING -> StringStoredValue(name, jsonObject.getString(KEY_VALUE))
            StoredValue.Type.URL -> {
                val url = jsonObject.get(KEY_VALUE) as String
                UrlStoredValue(name, Url.createUnchecked(url))
            }
        }
    }

    fun writeValue(value: StoredValue, lifetime: StoredValueLifetime): JsonObject {
        val rawValue = when (value) {
            is ColorStoredValue, is UrlStoredValue -> value.getValue().toString()
            else -> value.getValue()
        }
        return JsonObject {
            put(KEY_TYPE, StoredValue.Type.toString(value.getType()))
            put(KEY_VALUE, rawValue)
            put(KEY_TIMESTAMP, lifetime.timestampSeconds)
            put(KEY_LIFETIME, lifetime.lifetimeSeconds)
        }
    }

    fun readLifetime(jsonObject: JsonObject): StoredValueLifetime? {
        if (!jsonObject.has(KEY_TIMESTAMP) || !jsonObject.has(KEY_LIFETIME)) {
            return null
        }
        return StoredValueLifetime(
            timestampSeconds = jsonObject.getLong(KEY_TIMESTAMP),
            lifetimeSeconds = jsonObject.getLong(KEY_LIFETIME),
        )
    }

    fun readExpirationTime(jsonObject: JsonObject): Long? {
        return if (jsonObject.has(KEY_EXPIRATION_TIME)) {
            jsonObject.getLong(KEY_EXPIRATION_TIME)
        } else {
            null
        }
    }
}
