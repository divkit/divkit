package com.yandex.div.compose.screenshot

import com.yandex.div.core.json.JsonObject
import com.yandex.div.test.crossplatform.InteractiveScreenshotTestData

class InteractiveScreenshotTestConfiguration(
    name: String,
    private val json: JsonObject
) {
    val baseConfiguration = ScreenshotTestConfiguration(
        name = name,
        json = json.getObject("div_data"),
        configurationJson = json.optObject("configuration"),
    )

    val steps by lazy { InteractiveScreenshotTestData.parse(json).steps }

    /** Runtime errors the scenario reports on purpose; null when the first runtime error fails it. */
    val runtimeErrorCount: Int? = json.optObject("configuration")
        ?.takeIf { it.has("runtime_error_count") }
        ?.getInt("runtime_error_count")

    override fun toString() = baseConfiguration.name
}
