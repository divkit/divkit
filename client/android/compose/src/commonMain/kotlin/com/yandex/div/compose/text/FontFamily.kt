package com.yandex.div.compose.text

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.yandex.div.compose.font.FontFamilyProvider

@Composable
internal fun rememberFontFamily(font: FontParams, provider: FontFamilyProvider): FontFamily =
    remember(provider, font) {
        provider.getFontFamily(
            name = font.family,
            weight = font.weight ?: FontWeight.Normal,
            variations = buildFontVariationSettings(font),
        )
    }

private fun buildFontVariationSettings(font: FontParams): FontVariation.Settings? {
    val weight = font.weight
    val variations = font.variationSettings
    if (weight == null && variations?.isEmpty() != false) {
        return null
    }

    val settings = mutableListOf<FontVariation.Setting>()
    // An explicit axis suppresses the fallback even if its value is not numeric.
    if (weight != null && variations?.has(WEIGHT_AXIS) != true) {
        settings += FontVariation.weight(weight.weight)
    }

    for ((axis, value) in variations ?: emptyList()) {
        val raw = value as? Number ?: continue
        settings += if (axis == WEIGHT_AXIS) {
            FontVariation.weight(raw.toInt().coerceIn(1, 1000))
        } else {
            FontVariation.Setting(axis, raw.toFloat())
        }
    }

    return if (settings.isEmpty()) null else FontVariation.Settings(*settings.toTypedArray())
}

private const val WEIGHT_AXIS = "wght"
