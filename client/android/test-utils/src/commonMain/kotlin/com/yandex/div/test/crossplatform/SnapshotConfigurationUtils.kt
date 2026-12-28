package com.yandex.div.test.crossplatform

import com.yandex.div.core.json.JsonObject

public val JsonObject.isForAndroid: Boolean
    get() = isForPlatform("android")

public val JsonObject.isForIos: Boolean
    get() = isForPlatform("ios")

public val JsonObject.androidSnapshotFontScale: Float?
    get() {
        val value = optObject("configuration")?.opt("font_scale") ?: return null
        val scale = (value as? Number)?.toFloat()
        require(scale != null && scale.isFinite() && scale > 0) {
            "font_scale must be a positive finite number"
        }
        return scale
    }

private fun JsonObject.isForPlatform(platform: String): Boolean {
    val platforms = optArray("platforms") ?: return true
    return (0 until platforms.length()).any { platforms.getString(it) == platform }
}
