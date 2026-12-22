package com.yandex.div.compose.font

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.di.DivContextScope
import dev.zacsweers.metro.Inject

@DivContextScope
@Inject
internal class IosFontFamilyFactory(
    private val reporter: DivReporter,
) : FontFamilyFactory {

    override fun create(
        source: DivFontSource,
        weight: FontWeight,
        variations: FontVariation.Settings?,
    ): FontFamily {
        if (variations != null) {
            reporter.reportWarning("font_variation_settings is not supported on iOS.")
        }
        return when (source) {
            is DivFontSource.FontFamily -> source.fontFamily
        }
    }
}
