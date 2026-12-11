package com.yandex.div.runtime.action

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.runtime.variable.Variable

/**
 * Sets a value at a path inside an array or dict variable. Containers are immutable,
 * so every container on the path is replaced with an updated copy.
 */
@InternalApi
public class UpdateStructureHelper(
    private val reportError: (message: String) -> Unit,
) {

    public fun updateArrayStructure(
        variable: Variable.ArrayVariable,
        path: String,
        newValue: Any,
    ) {
        val segments = getPathSegments(path) ?: return
        val updated = update(variable.getValue() as JsonArray, segments, newValue) ?: return
        variable.set(updated as JsonArray)
    }

    public fun updateDictStructure(
        variable: Variable.DictVariable,
        path: String,
        newValue: Any,
    ) {
        val segments = getPathSegments(path) ?: return
        val updated = update(variable.getValue() as JsonObject, segments, newValue) ?: return
        variable.set(updated as JsonObject)
    }

    private fun getPathSegments(path: String): List<String>? {
        val segments = path.split("/").filter { it.isNotEmpty() }
        if (path.isNotEmpty() && segments.isEmpty()) {
            reportError("Malformed path '$path': all path segments are empty")
            return null
        }
        return segments
    }

    /**
     * Returns a copy of [root] with [newValue] at [segments] or `null` if the path is invalid.
     */
    private fun update(root: Any, segments: List<String>, newValue: Any): Any? {
        val containers = mutableListOf(root)
        segments.dropLast(1).forEachIndexed { index, segment ->
            val child = try {
                containers.last().child(segment)
            } catch (_: NumberFormatException) {
                reportError("Unable to use '$segment' as array index")
                return null
            }

            val errorPath = segments.take(index + 1).joinToString(separator = "/")
            when (child) {
                null -> {
                    reportError("Element with path '$errorPath' is not found")
                    return null
                }
                is JsonArray, is JsonObject -> containers.add(child)
                else -> {
                    reportError("Element with path '$errorPath' is not a structure")
                    return null
                }
            }
        }

        var updated = setValue(containers.last(), segments.last(), newValue) ?: return null
        for (index in containers.lastIndex - 1 downTo 0) {
            updated = containers[index].withChild(segments[index], updated)
        }
        return updated
    }

    private fun setValue(target: Any, segment: String, newValue: Any): Any? {
        return when (target) {
            is JsonArray -> {
                val index = segment.toIntOrNull()
                if (index == null) {
                    reportError("Unable to use '$segment' as array index")
                    return null
                }
                if (index !in 0..target.length()) {
                    reportError("Position '$segment' is out of array bounds")
                    return null
                }
                runCatching { target.modify { put(index, newValue) } }.getOrDefault(target)
            }
            is JsonObject -> runCatching { target.modify { put(
                segment,
                newValue
            ) } }.getOrDefault(target)
            else -> null
        }
    }
}

private fun Any.child(segment: String): Any? = when (this) {
    is JsonArray -> opt(segment.toInt())
    is JsonObject -> opt(segment)
    else -> null
}

private fun Any.withChild(segment: String, child: Any): Any = when (this) {
    is JsonArray -> modify { put(segment.toInt(), child) }
    is JsonObject -> modify { put(segment, child) }
    else -> this
}
