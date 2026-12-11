package com.yandex.div.runtime.storedvalue

import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url

public sealed class StoredValue {
    public abstract val name: String

    public enum class Type(private val value: String) {
        STRING("string"),
        INTEGER("integer"),
        BOOLEAN("boolean"),
        NUMBER("number"),
        COLOR("color"),
        URL("url"),
        ARRAY("array"),
        DICT("dict");

        public companion object Converter {

            public fun toString(obj: Type): String {
                return obj.value
            }

            public fun fromString(string: String): Type? {
                return when (string) {
                    STRING.value -> STRING
                    INTEGER.value -> INTEGER
                    BOOLEAN.value -> BOOLEAN
                    NUMBER.value -> NUMBER
                    COLOR.value -> COLOR
                    URL.value -> URL
                    ARRAY.value -> ARRAY
                    DICT.value -> DICT
                    else -> null
                }
            }
        }
    }

    public data class StringStoredValue(
        override val name: String,
        val value: String,
    ) : StoredValue()

    public data class IntegerStoredValue(
        override val name: String,
        val value: Long,
    ) : StoredValue()

    public data class BooleanStoredValue(
        override val name: String,
        val value: Boolean,
    ) : StoredValue()

    public data class DoubleStoredValue(
        override val name: String,
        val value: Double,
    ) : StoredValue()

    public data class ColorStoredValue(
        override val name: String,
        val value: Color,
    ) : StoredValue()

    public data class UrlStoredValue(
        override val name: String,
        val value: Url,
    ) : StoredValue()

    public data class ArrayStoredValue(
        override val name: String,
        val value: JsonArray,
    ) : StoredValue()

    public data class DictStoredValue(
        override val name: String,
        val value: JsonObject,
    ) : StoredValue()

    public fun getValue(): Any = when (this) {
        is StringStoredValue -> value
        is IntegerStoredValue -> value
        is BooleanStoredValue -> value
        is DoubleStoredValue -> value
        is ColorStoredValue -> value
        is UrlStoredValue -> value
        is ArrayStoredValue -> value
        is DictStoredValue -> value
    }

    public fun getType(): Type = when (this) {
        is StringStoredValue -> Type.STRING
        is IntegerStoredValue -> Type.INTEGER
        is BooleanStoredValue -> Type.BOOLEAN
        is DoubleStoredValue -> Type.NUMBER
        is ColorStoredValue -> Type.COLOR
        is UrlStoredValue -> Type.URL
        is ArrayStoredValue -> Type.ARRAY
        is DictStoredValue -> Type.DICT
    }
}
