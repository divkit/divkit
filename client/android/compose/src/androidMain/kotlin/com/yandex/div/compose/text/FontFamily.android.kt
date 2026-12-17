package com.yandex.div.compose.text

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.core.json.JsonObject
import com.yandex.div.model.DivFontWeight

@Composable
internal fun rememberFontFamily(font: FontParams): FontFamily {
    return rememberFontFamily(font, LocalComponent.current.fontFamilyProvider)
}

internal fun FontParams(
    family: String?,
    weight: DivFontWeight?,
    weightValue: Int?,
    variationSettings: JsonObject?,
): FontParams = FontParams(
    family = family,
    weight = weight.toFontWeight(weightValue),
    variationSettings = variationSettings,
)
