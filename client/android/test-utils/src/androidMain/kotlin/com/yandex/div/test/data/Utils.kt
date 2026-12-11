package com.yandex.div.test.data

import com.yandex.div.core.type.Color
import com.yandex.div.json.ParsingErrorLogger
import org.json.JSONArray
import org.json.JSONObject

public val throwingErrorLogger: ParsingErrorLogger = ParsingErrorLogger { throw it }

public fun color(value: Long): Color = Color.create(value.toInt())

public fun jsonObject(vararg entries: Pair<String, Any>): JSONObject = JSONObject(mapOf(*entries))

public fun jsonArray(vararg elements: Any): JSONArray = JSONArray(elements.toList())
