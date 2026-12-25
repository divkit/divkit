package com.yandex.div.runtime.introspection

import com.yandex.div.core.introspection.ValueType
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.DataArray
import com.yandex.div.core.type.DataObject
import com.yandex.div.core.type.DateTime
import com.yandex.div.core.type.Url

@Suppress("UNCHECKED_CAST")
internal fun <T : Any> ValueType<T>.convert(value: Any): T? {
    val converted: Any? = when (this) {
        ValueType.String -> value as? String
        ValueType.Integer -> when (value) {
            is Int -> value.toLong()
            is Long -> value
            else -> null
        }
        ValueType.Number -> (value as? Number)?.toDouble()?.takeIf { it.isFinite() }
        ValueType.Boolean -> when (value) {
            is Boolean -> value
            is Double -> when (value) {
                0.0 -> false
                1.0 -> true
                else -> null
            }
            0, 0L -> false
            1, 1L -> true
            else -> null
        }
        ValueType.Url -> when (value) {
            is Url -> value
            is String -> Url.wrap(value)
            else -> null
        }
        ValueType.Color -> when (value) {
            is Color -> value
            is String -> Color.parse(value)
            else -> null
        }
        ValueType.DateTime -> value as? DateTime
        ValueType.Object -> value as? DataObject
        ValueType.Array -> value as? DataArray
    }
    return converted as T?
}
