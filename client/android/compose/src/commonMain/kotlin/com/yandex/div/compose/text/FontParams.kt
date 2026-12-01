package com.yandex.div.compose.text

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.font.FontWeight
import com.yandex.div.core.json.JsonObject

@Immutable
internal data class FontParams(
    val family: String?,
    val weight: FontWeight?,
    val variationSettings: JsonObject?,
)
