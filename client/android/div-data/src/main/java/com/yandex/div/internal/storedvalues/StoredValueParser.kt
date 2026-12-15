package com.yandex.div.internal.storedvalues

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.data.StoredValue
import com.yandex.div.data.VariableMutationException
import com.yandex.div.internal.util.ParsingValueUtils

@InternalApi
class StoredValueParser(
    private val reportError: (String) -> Unit
) {

    fun parse(
        type: StoredValue.Type,
        name: String,
        value: String,
    ): StoredValue? {
        val parsed = try {
            with(ParsingValueUtils) {
                when (type) {
                    StoredValue.Type.STRING -> StoredValue.StringStoredValue(name, value)
                    StoredValue.Type.BOOLEAN ->
                        StoredValue.BooleanStoredValue(name, value.parseAsBoolean())
                    StoredValue.Type.COLOR ->
                        StoredValue.ColorStoredValue(name, value.parseAsColor())
                    StoredValue.Type.INTEGER ->
                        StoredValue.IntegerStoredValue(name, value.parseAsLong())
                    StoredValue.Type.NUMBER ->
                        StoredValue.DoubleStoredValue(name, value.parseAsDouble())
                    StoredValue.Type.URL ->
                        StoredValue.UrlStoredValue(name, value.parseAsUrl())
                    StoredValue.Type.ARRAY, StoredValue.Type.DICT -> null
                }
            }
        } catch (_: VariableMutationException) {
            reportError("Failed to parse stored value: $value")
            return null
        }
        if (parsed == null) reportError("Invalid stored value type: $type")
        return parsed
    }
}
