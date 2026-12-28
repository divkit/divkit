package com.yandex.div.compose.screenshot

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import com.yandex.div.compose.font.DivFontSource
import com.yandex.div.compose.font.DivFontSourceProvider
import com.yandex.div.test.testFontName

/**
 * Uses the same font files as the Android screenshot tests.
 */
internal class IosTestFontSourceProvider : DivFontSourceProvider {

    override fun getFontSource(fontFamilyName: String?, weight: FontWeight): DivFontSource {
        val name = testFontName(fontFamilyName, weight.weight)
        val isExtraFont = name == "roboto_flex" || name.startsWith("ys_text_cond")
        val directory = if (isExtraFont) "test-utils/src/androidMain" else "fonts/src/main"
        val font = Font(
            identity = name,
            data = readTestFile("../$directory/res/font/$name.ttf"),
            weight = weight,
        )
        return DivFontSource.FontFamily(FontFamily(font))
    }
}
