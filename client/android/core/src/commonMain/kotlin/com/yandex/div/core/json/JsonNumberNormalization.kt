package com.yandex.div.core.json

import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.core.annotations.InternalApi
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonArray as KtxArray
import kotlinx.serialization.json.JsonElement as KtxElement
import kotlinx.serialization.json.JsonObject as KtxObject

/**
 * Restores the parser's Int, Long, and Double representation. Platform-backed JSON is returned as is.
 */
@ExperimentalApi
@InternalApi
public fun JsonObject.withNormalizedNumbers(): JsonObject {
    if (this !is KtxJsonObject) return this
    val source = asKtxJsonObject()
    val normalized = normalizeNumbers(source)
    return if (normalized === source) this else JsonObject(normalized as KtxObject)
}

/**
 * Restores the parser's Int, Long, and Double representation. Platform-backed JSON is returned as is.
 */
@ExperimentalApi
@InternalApi
public fun JsonArray.withNormalizedNumbers(): JsonArray {
    if (this !is KtxJsonArray) return this
    val source = asKtxJsonArray()
    val normalized = normalizeNumbers(source)
    return if (normalized === source) this else JsonArray(normalized as KtxArray)
}

private fun normalizeNumbers(source: KtxElement): KtxElement {
    val path = ArrayDeque<JsonContainer>()
    path.addLast(JsonContainer(source))
    while (true) {
        val container = path.last()
        when (val child = container.nextChild()) {
            is JsonPrimitive -> container.addChild(child.normalizedNumber())
            null -> {
                val value = path.removeLast().build()
                if (path.isEmpty()) return value
                path.last().addChild(value)
            }
            else -> path.addLast(JsonContainer(child))
        }
    }
}

private fun JsonPrimitive.normalizedNumber(): JsonPrimitive {
    val number = toPrimitiveValue() as? Number ?: return this
    val normalized = JsonPrimitive(requireFinite(number))
    return if (normalized == this) this else normalized
}

private class JsonContainer(private val source: KtxElement) {
    private val sourceChildren = when (source) {
        is KtxObject -> source.values.iterator()
        is KtxArray -> source.iterator()
        else -> error("Expected a JSON container")
    }
    private val normalized = ArrayList<KtxElement>()
    private var current: KtxElement? = null
    private var changed = false

    fun nextChild(): KtxElement? {
        current = if (sourceChildren.hasNext()) sourceChildren.next() else null
        return current
    }

    fun addChild(value: KtxElement) {
        normalized.add(value)
        changed = changed || value !== current
    }

    fun build(): KtxElement {
        if (!changed) return source
        return when (source) {
            is KtxObject -> KtxObject(buildMap(source.size) {
                val values = normalized.iterator()
                source.keys.forEach { put(it, values.next()) }
            })
            else -> KtxArray(normalized)
        }
    }
}
