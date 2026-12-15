package com.yandex.div.test.model

import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color

public fun color(value: Long): Color = Color.create(value.toInt())

public fun jsonObject(vararg entries: Pair<String, Any>): JsonObject = JsonObject {
    entries.forEach { (key, value) -> put(key, value) }
}

public fun jsonArray(vararg elements: Any): JsonArray = JsonArray {
    elements.forEach { add(it) }
}
