package com.yandex.divkit.demo.screenshot

import androidx.appcompat.app.AppCompatActivity
import com.yandex.div.core.json.JsonObject

abstract class DivDataScreenshotActivity : AppCompatActivity() {

    abstract fun prepare()

    abstract fun setDivData(json: JsonObject)

    open fun cleanup() = Unit
}
