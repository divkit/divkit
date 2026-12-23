package com.yandex.div.model.value

import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import kotlin.jvm.JvmField

/**
 * Describes the type of value a field expects: whether a value has it and what to use if evaluation
 * fails.
 */
public interface TypeHelper<T> {
    public val typeDefault: T

    public fun isTypeValid(value: Any): Boolean

    public companion object {

        public fun <T : Any> from(
            default: T,
            validator: (Any) -> Boolean
        ): TypeHelper<T> = object : TypeHelper<T> {
            override val typeDefault: T = default

            override fun isTypeValid(value: Any): Boolean = validator.invoke(value)
        }
    }
}

@JvmField
public val TYPE_HELPER_BOOLEAN: TypeHelper<Boolean> = TypeHelper.from(false) { it is Boolean }

@JvmField
public val TYPE_HELPER_INT: TypeHelper<Long> = TypeHelper.from(0L) { it is Long }

@JvmField
public val TYPE_HELPER_STRING: TypeHelper<String> = TypeHelper.from("") { it is String }

@JvmField
public val TYPE_HELPER_DOUBLE: TypeHelper<Double> = TypeHelper.from(0.0) { it is Double }

/**
 * Uses `about:blank` as the fallback for programmatic URL expressions.
 */
@JvmField
public val TYPE_HELPER_URL: TypeHelper<Url> =
    TypeHelper.from(Url.absolute("about:blank")) { it is Url }

@JvmField
public val TYPE_HELPER_COLOR: TypeHelper<Color> =
    TypeHelper.from(Color.create(0xFF000000.toInt())) { it is Color }

@JvmField
public val TYPE_HELPER_JSON_ARRAY: TypeHelper<JsonArray> =
    TypeHelper.from(JsonArray()) { it is JsonArray }

@JvmField
public val TYPE_HELPER_DICT: TypeHelper<JsonObject> =
    TypeHelper.from(JsonObject()) { it is JsonObject }
