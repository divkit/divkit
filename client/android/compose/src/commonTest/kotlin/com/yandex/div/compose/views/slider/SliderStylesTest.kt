package com.yandex.div.compose.views.slider

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.font.DivFontSource
import com.yandex.div.compose.font.DivFontSourceProvider
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivFontWeight
import com.yandex.div.model.DivSlider
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.slider
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SliderStylesTest : ComposeTestBase() {
    private val fontSourceProvider = RecordingFontSourceProvider()
    private val family = Variable.StringVariable("family", "display")
    private val variableController = DivVariableController().apply {
        declare(
            Variable.IntegerVariable("value", 30),
            Variable.IntegerVariable("secondary_value", 70),
            family,
        )
    }

    private val configuration = divConfiguration {
        fontSourceProvider = this@SliderStylesTest.fontSourceProvider
        reporter = TestReporter()
        variableController = this@SliderStylesTest.variableController
    }

    @Test
    fun `thumb text font is requested from the font source provider with the family and weight`() =
        runComposeUiTest {
            setSliderContent(
                thumbTextStyle = DivSlider.TextStyle(
                    fontFamily = constant("display"),
                    fontWeight = constant(DivFontWeight.BOLD),
                ),
            )

            assertEquals(
                listOf<Pair<String?, FontWeight>>("display" to FontWeight.Bold),
                fontSourceProvider.requests,
            )
        }

    @Test
    fun `thumb text font weight value takes precedence over font weight`() = runComposeUiTest {
        setSliderContent(
            thumbTextStyle = DivSlider.TextStyle(
                fontWeight = constant(DivFontWeight.BOLD),
                fontWeightValue = constant(600L),
            ),
        )

        assertEquals(
            listOf<Pair<String?, FontWeight>>(null to FontWeight(600)),
            fontSourceProvider.requests,
        )
    }

    @Test
    fun `secondary thumb text font is requested separately`() = runComposeUiTest {
        setSliderContent(
            thumbTextStyle = DivSlider.TextStyle(fontFamily = constant("display")),
            thumbSecondaryValueVariable = "secondary_value",
            thumbSecondaryTextStyle = DivSlider.TextStyle(
                fontFamily = constant("caption"),
                fontWeight = constant(DivFontWeight.MEDIUM),
            ),
        )

        assertEquals(
            listOf<Pair<String?, FontWeight>>(
                "display" to FontWeight.Normal,
                "caption" to FontWeight.Medium,
            ),
            fontSourceProvider.requests,
        )
    }

    @Test
    fun `secondary thumb text font is not requested without a secondary thumb`() =
        runComposeUiTest {
            setSliderContent(
                thumbTextStyle = DivSlider.TextStyle(fontFamily = constant("display")),
                thumbSecondaryTextStyle = DivSlider.TextStyle(fontFamily = constant("caption")),
            )

            assertEquals(
                listOf<Pair<String?, FontWeight>>("display" to FontWeight.Normal),
                fontSourceProvider.requests,
            )
        }

    @Test
    fun `thumb text font is requested again when the font family expression changes`() =
        runComposeUiTest {
            setSliderContent(
                thumbTextStyle = DivSlider.TextStyle(fontFamily = expression("@{family}")),
            )

            family.set("caption")
            waitForIdle()

            assertEquals(
                listOf<Pair<String?, FontWeight>>(
                    "display" to FontWeight.Normal,
                    "caption" to FontWeight.Normal,
                ),
                fontSourceProvider.requests,
            )
        }

    private fun ComposeUiTest.setSliderContent(
        thumbTextStyle: DivSlider.TextStyle? = null,
        thumbSecondaryValueVariable: String? = null,
        thumbSecondaryTextStyle: DivSlider.TextStyle? = null,
    ) {
        setDivContent(
            configuration = configuration,
            content = slider(
                thumbValueVariable = "value",
                thumbTextStyle = thumbTextStyle,
                thumbSecondaryValueVariable = thumbSecondaryValueVariable,
                thumbSecondaryTextStyle = thumbSecondaryTextStyle,
            ),
        )
    }

    private class RecordingFontSourceProvider : DivFontSourceProvider {
        val requests = mutableListOf<Pair<String?, FontWeight>>()

        override fun getFontSource(fontFamilyName: String?, weight: FontWeight): DivFontSource {
            requests += fontFamilyName to weight
            return DivFontSource.FontFamily(FontFamily.Default)
        }
    }
}
