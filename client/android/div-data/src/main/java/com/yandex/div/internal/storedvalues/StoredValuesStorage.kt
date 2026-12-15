package com.yandex.div.internal.storedvalues

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.json.asJsonObject
import com.yandex.div.core.json.asOrgJsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.data.StoredValue
import com.yandex.div.data.StoredValue.ArrayStoredValue
import com.yandex.div.data.StoredValue.BooleanStoredValue
import com.yandex.div.data.StoredValue.ColorStoredValue
import com.yandex.div.data.StoredValue.DictStoredValue
import com.yandex.div.data.StoredValue.DoubleStoredValue
import com.yandex.div.data.StoredValue.IntegerStoredValue
import com.yandex.div.data.StoredValue.StringStoredValue
import com.yandex.div.data.StoredValue.Type.Converter
import com.yandex.div.data.StoredValue.UrlStoredValue
import com.yandex.div.storage.StoredValueEnvelopeStorage
import com.yandex.div.storage.StoredValuesRepository
import org.json.JSONException
import org.json.JSONObject
import com.yandex.div.storage.isStoredValueForCard as isStoredValueEnvelopeForCard

@InternalApi
class StoredValuesStorage(
    repository: StoredValuesRepository,
    currentTimeMillis: () -> Long = { System.currentTimeMillis() }
) {
    private val envelopes = StoredValueEnvelopeStorage(repository, currentTimeMillis)

    @Throws(StoredValueException::class)
    fun getValue(
        name: String,
        scope: StoredValueScope,
        cardId: String
    ): StoredValue? {
        val jsonValue = envelopes.get(
            name = name,
            cardId = cardId.takeIf { scope == StoredValueScope.Card },
            adaptEnvelope = JsonObject::asOrgJsonObject,
            readLong = JSONObject::getLong,
        ) ?: return null

        try {
            val typeName = jsonValue.getString(KEY_TYPE)
            val type = Converter.fromString(typeName)
                ?: throw StoredValueException("Invalid stored value type: $typeName")
            return jsonValue.toStoredValue(type, name)
        } catch (e: JSONException) {
            throw StoredValueException("Failed to load stored value: $name. ${e.message}")
        }
    }

    fun setValue(
        value: StoredValue,
        lifetime: Long,
        scope: StoredValueScope,
        cardId: String
    ) {
        envelopes.put(
            name = value.name,
            cardId = cardId.takeIf { scope == StoredValueScope.Card },
            lifetime = lifetime,
            envelope = value.toJSONObject().asJsonObject(),
        )
    }

    private fun StoredValue.toJSONObject(): JSONObject {
        val value = when (this) {
            is ArrayStoredValue,
            is BooleanStoredValue,
            is DictStoredValue,
            is DoubleStoredValue,
            is IntegerStoredValue,
            is StringStoredValue -> getValue()

            is ColorStoredValue,
            is UrlStoredValue -> getValue().toString()
        }

        return JSONObject().apply {
            put(KEY_TYPE, Converter.toString(getType()))
            put(KEY_VALUE, value)
        }
    }
}

@InternalApi
fun isStoredValueForCard(storedValueId: String, cardId: String): Boolean =
    isStoredValueEnvelopeForCard(storedValueId, cardId)

private const val KEY_TYPE = "type"
private const val KEY_VALUE = "value"

@Throws(JSONException::class)
private fun JSONObject.toStoredValue(type: StoredValue.Type, name: String): StoredValue {
    return when (type) {
        StoredValue.Type.ARRAY -> ArrayStoredValue(name, getJSONArray(KEY_VALUE))
        StoredValue.Type.BOOLEAN -> BooleanStoredValue(name, getBoolean(KEY_VALUE))
        StoredValue.Type.COLOR -> ColorStoredValue(name, Color.parse(getString(KEY_VALUE)))
        StoredValue.Type.DICT -> DictStoredValue(name, getJSONObject(KEY_VALUE))
        StoredValue.Type.INTEGER -> IntegerStoredValue(name, getLong(KEY_VALUE))
        StoredValue.Type.NUMBER -> DoubleStoredValue(name, getDouble(KEY_VALUE))
        StoredValue.Type.STRING -> StringStoredValue(name, getString(KEY_VALUE))
        StoredValue.Type.URL -> {
            val url = get(KEY_VALUE) as? String
                ?: throw StoredValueException("Expected a string for stored URL: $name")
            UrlStoredValue(name, Url.createUnchecked(url))
        }
    }
}

