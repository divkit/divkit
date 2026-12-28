package com.yandex.div.compose.screenshot

import androidx.compose.ui.text.font.FontWeight
import com.yandex.div.compose.font.DivFontSource
import com.yandex.div.compose.font.DivFontSourceProvider
import com.yandex.div.test.testFontName
import com.yandex.div.font.typeface.R as fontR
import com.yandex.div.test.R as testR

class TestFontSourceProvider : DivFontSourceProvider {

    override fun getFontSource(fontFamilyName: String?, weight: FontWeight): DivFontSource {
        return DivFontSource.Resource(fonts.getValue(testFontName(fontFamilyName, weight.weight)))
    }

    private companion object {
        val fonts = mapOf(
            "roboto_flex" to testR.font.roboto_flex,
            "ys_text_bold" to fontR.font.ys_text_bold,
            "ys_text_cond_bold" to testR.font.ys_text_cond_bold,
            "ys_text_cond_light" to testR.font.ys_text_cond_light,
            "ys_text_cond_medium" to testR.font.ys_text_cond_medium,
            "ys_text_cond_regular" to testR.font.ys_text_cond_regular,
            "ys_text_light" to fontR.font.ys_text_light,
            "ys_text_medium" to fontR.font.ys_text_medium,
            "ys_text_regular" to fontR.font.ys_text_regular,
        )
    }
}
