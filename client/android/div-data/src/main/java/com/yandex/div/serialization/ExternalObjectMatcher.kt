package com.yandex.div.serialization

import com.yandex.div.core.annotations.ExperimentalApi
import org.json.JSONObject

/**
 * Selects a deserializer for a JSON property.
 * Callbacks run on the parsing thread, possibly concurrently, and must not modify source JSON.
 * Deserializers must return immutable models with value-based equals/hashCode,
 * so equal results can reuse views.
 */
@ExperimentalApi
fun interface ExternalObjectMatcher<T : Any> {
    /**
     * [parent] is the model that owns the property, with template values resolved:
     * [DivCustom][com.yandex.div2.DivCustom] for `custom_props`, or
     * [DivExtension][com.yandex.div2.DivExtension] for `params`.
     * [externalObjectKey] and [externalObject] are the property's JSON name and value.
     *
     * For example, to select a parser for an ad's `custom_props`:
     * ```kotlin
     * parent is DivCustom && parent.customType == "ad" && externalObjectKey == "custom_props"
     * ```
     */
    fun matches(
        parser: Deserializer<JSONObject, T>,
        parent: Any,
        externalObjectKey: String,
        externalObject: JSONObject,
    ): Boolean
}
