package com.yandex.div.compose.text

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.core.json.asJsonObject
import com.yandex.div2.DivFontWeight
import org.json.JSONObject

@Composable
internal fun rememberFontFamily(font: FontParams): FontFamily =
    rememberFontFamily(font, LocalDivContext.current.component.fontFamilyProvider)

internal fun FontParams(
    family: String?,
    weight: DivFontWeight?,
    weightValue: Int?,
    variationSettings: JSONObject?,
): FontParams = FontParams(
    family = family,
    weight = weight.toFontWeight(weightValue),
    variationSettings = variationSettings?.asJsonObject(),
)
