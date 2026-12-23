package com.yandex.div.runtime.storedvalue

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.runtime.storedvalue.StoredValue.BooleanStoredValue
import com.yandex.div.runtime.storedvalue.StoredValue.ColorStoredValue
import com.yandex.div.runtime.storedvalue.StoredValue.DoubleStoredValue
import com.yandex.div.runtime.storedvalue.StoredValue.IntegerStoredValue
import com.yandex.div.runtime.storedvalue.StoredValue.StringStoredValue
import com.yandex.div.runtime.storedvalue.StoredValue.Type
import com.yandex.div.runtime.storedvalue.StoredValue.UrlStoredValue
import com.yandex.div.runtime.variable.toBooleanOrNull

/**
 * Parses stored values from the untyped `div-action://set_stored_value` action.
 */
@InternalApi
public class StoredValueActionParser(
    private val reportError: (String) -> Unit,
) {

    public fun parse(
        type: Type,
        name: String,
        value: String,
    ): StoredValue? {
        return when (type) {
            Type.STRING -> StringStoredValue(name, value)
            Type.BOOLEAN -> {
                val booleanValue = try {
                    value.toBooleanStrictOrNull() ?: value.toInt().toBooleanOrNull()
                } catch (_: NumberFormatException) {
                    null
                }
                if (booleanValue == null) {
                    reportError("Failed to parse stored value: $value")
                    null
                } else {
                    BooleanStoredValue(name, booleanValue)
                }
            }
            Type.COLOR ->
                try {
                    ColorStoredValue(name, Color.parse(value))
                } catch (_: IllegalArgumentException) {
                    reportError("Failed to parse stored value: $value")
                    null
                }
            Type.INTEGER -> {
                try {
                    IntegerStoredValue(name, value.toLong())
                } catch (_: NumberFormatException) {
                    reportError("Failed to parse stored value: $value")
                    null
                }
            }
            Type.NUMBER -> {
                try {
                    DoubleStoredValue(name, value.toDouble())
                } catch (_: NumberFormatException) {
                    reportError("Failed to parse stored value: $value")
                    null
                }
            }
            Type.URL -> {
                try {
                    UrlStoredValue(name, Url.absolute(value))
                } catch (_: IllegalArgumentException) {
                    reportError("Failed to parse stored value: $value")
                    null
                }
            }
            Type.ARRAY, Type.DICT -> {
                reportError("Invalid stored value type: $type")
                null
            }
        }
    }
}
