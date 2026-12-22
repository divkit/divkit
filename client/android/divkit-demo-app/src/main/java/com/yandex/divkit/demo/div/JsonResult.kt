package com.yandex.divkit.demo.div

import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.divkit.regression.utils.AssetReader

/**
 * Use for parsing json when it's unknown to be {} or [].
 */
sealed class JsonResult {
    data class Array(val data: JsonArray) : JsonResult()
    data class Object(val data: JsonObject) : JsonResult()
    object Malformed : JsonResult()
}

fun String.parseJson(): JsonResult = try {
    when (firstOrNull { !it.isWhitespace() }) {
        '{' -> JsonResult.Object(JsonObject(this))
        '[' -> JsonResult.Array(JsonArray(this))
        else -> JsonResult.Malformed
    }
} catch (_: IllegalArgumentException) {
    JsonResult.Malformed
}

internal fun AssetReader.readJsonObject(fileName: String): JsonObject = JsonObject(readString(fileName))
