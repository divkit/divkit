package com.yandex.div.compose.screenshot

import androidx.compose.ui.unit.LayoutDirection
import com.yandex.div.core.json.JsonObject
import com.yandex.div.model.DivData
import com.yandex.div.parser.json.context.DivParsingEnvironment
import com.yandex.div.parser.json.fromJson
import com.yandex.div.test.crossplatform.androidSnapshotFontScale
import kotlin.test.fail

class ScreenshotTestConfiguration(
    val name: String,
    private val json: JsonObject,
    private val configurationJson: JsonObject? = json.optObject("configuration")
) {
    val fontScale = json.androidSnapshotFontScale
    val failOnParsingError = configurationJson?.optBoolean("fail_on_parsing_error", true) ?: true

    val layoutDirection: LayoutDirection
        get() {
            return if (configurationJson?.optString("layout_direction") == "rtl") {
                LayoutDirection.Rtl
            } else {
                LayoutDirection.Ltr
            }
        }

    fun parseDivData(): DivData {
        return DivData.fromJson(
            DivParsingEnvironment(
                logger = {
                    if (failOnParsingError) {
                        fail(it.message)
                    }
                }
            ).apply {
                json.optObject("templates")?.let(::parseTemplates)
            },
            json.getObject("card")
        )
    }

    override fun toString() = name
}
