package com.yandex.div.compose.views.input.mask

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivCurrencyInputMask
import com.yandex.div.model.DivInputMask
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.input
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CurrencyMaskTest : ComposeTestBase() {
    private val rawVar = Variable.StringVariable("currency_raw", "")
    private val displayVar = Variable.StringVariable("currency_display", "")
    private val testReporter = TestReporter()
    private val configuration = divConfiguration {
        reporter = testReporter
        variableController = DivVariableController().apply { declare(rawVar, displayVar) }
    }
    private val ComposeUiTest.field
        get() = onNode(hasSetTextAction())

    @Test
    fun `normalized locale tag reports the original warning`() = runComposeUiTest {
        setInputContent("EN-us")

        field.performTextInput("1234.56")

        field.assertTextEquals("1,234.56")
        assertEquals(
            listOf("Original locale tag 'EN-us' is not equals to final one 'en-US'"),
            testReporter.warnings,
        )
    }

    @Test
    fun `canonical locale tag does not report a warning`() = runComposeUiTest {
        setInputContent("en-US")

        assertEquals(emptyList(), testReporter.warnings)
    }

    @Test
    fun `en-US typing digits groups by thousands`() = runComposeUiTest {
        setInputContent("en-US")

        field.performTextInput("1234567")

        field.assertTextEquals("1,234,567")
        assertEquals("1234567", rawVar.getValue())
        assertEquals("1,234,567", displayVar.getValue())
    }

    @Test
    fun `en-US decimal separator preserved`() = runComposeUiTest {
        setInputContent("en-US")

        field.performTextInput("1234.56")

        field.assertTextEquals("1,234.56")
        assertEquals("1,234.56", displayVar.getValue())
    }

    @Test
    fun `en-US extra fraction digits beyond maxFractionDigits are dropped`() = runComposeUiTest {
        setInputContent("en-US")

        field.performTextInput("12.3456")

        field.assertTextEquals("12.34")
        assertEquals("12.34", displayVar.getValue())
    }

    @Test
    fun `en-US second decimal separator is dropped`() = runComposeUiTest {
        setInputContent("en-US")

        field.performTextInput("1.2.3")

        field.assertTextEquals("1.23")
        assertEquals("1.23", rawVar.getValue())
    }

    @Test
    fun `en-US non-digit and non-separator chars are dropped`() = runComposeUiTest {
        setInputContent("en-US")

        field.performTextInput("$1a2b3.4c5")

        field.assertTextEquals("123.45")
        assertEquals("123.45", rawVar.getValue())
        assertEquals("123.45", displayVar.getValue())
    }

    @Test
    fun `en-US external raw variable update reformats display`() = runComposeUiTest {
        setInputContent("en-US")

        rawVar.set("9876543")

        field.assertTextEquals("9,876,543")
        assertEquals("9,876,543", displayVar.getValue())
    }

    @Test
    fun `ru-RU decimal separator is comma and grouping separator is nbsp`() = runComposeUiTest {
        setInputContent("ru-RU")

        field.performTextInput("1234567,89")

        field.assertTextEquals("1\u00A0234\u00A0567,89")
        assertEquals("1234567.89", rawVar.getValue())
        assertEquals("1\u00A0234\u00A0567,89", displayVar.getValue())
    }

    @Test
    fun `ru-RU typed dot is the decimal separator`() = runComposeUiTest {
        setInputContent("ru-RU")

        "123.45".forEach { field.performTextInput(it.toString()) }

        field.assertTextEquals("123,45")
        assertEquals("123.45", rawVar.getValue())
    }

    @Test
    fun `ru-RU external raw variable with a decimal point is shown with the locale separator`() =
        runComposeUiTest {
            setInputContent("ru-RU")

            rawVar.set("1234.5")

            field.assertTextEquals("1\u00A0234,5")
            assertEquals("1234.5", rawVar.getValue())
        }

    @Test
    fun `de-DE typed point is the decimal separator despite the point grouping`() =
        runComposeUiTest {
            setInputContent("de-DE")

            "1234.5".forEach { field.performTextInput(it.toString()) }

            field.assertTextEquals("1.234,5")
            assertEquals("1234.5", rawVar.getValue())
        }

    @Test
    fun `en-US typed comma is the decimal separator`() = runComposeUiTest {
        setInputContent("en-US")

        "1,5".forEach { field.performTextInput(it.toString()) }

        field.assertTextEquals("1.5")
        assertEquals("1.5", rawVar.getValue())
    }

    @Test
    fun `de-DE pasted integer with a thousands group keeps its digits`() = runComposeUiTest {
        setInputContent("de-DE")

        field.performTextInput("1.234")

        field.assertTextEquals("1.234")
        assertEquals("1234", rawVar.getValue())
    }

    @Test
    fun `de-DE pasted integer with several thousands groups keeps its digits`() = runComposeUiTest {
        setInputContent("de-DE")

        field.performTextInput("1.234.567")

        field.assertTextEquals("1.234.567")
        assertEquals("1234567", rawVar.getValue())
    }

    @Test
    fun `en-US pasted integer with a thousands group keeps its digits`() = runComposeUiTest {
        setInputContent("en-US")

        field.performTextInput("1,234")

        field.assertTextEquals("1,234")
        assertEquals("1234", rawVar.getValue())
    }

    @Test
    fun `en-US pasted integer with several thousands groups keeps its digits`() = runComposeUiTest {
        setInputContent("en-US")

        field.performTextInput("1,234,567")

        field.assertTextEquals("1,234,567")
        assertEquals("1234567", rawVar.getValue())
    }

    @Test
    fun `de-DE external raw variable with a decimal point is shown with the locale separator`() =
        runComposeUiTest {
            setInputContent("de-DE")

            rawVar.set("1234.5")

            field.assertTextEquals("1.234,5")
            assertEquals("1234.5", rawVar.getValue())
        }

    @Test
    fun `en-US external raw variable formatted with grouping keeps its decimal separator`() =
        runComposeUiTest {
            setInputContent("en-US")

            rawVar.set("1,234.56")

            field.assertTextEquals("1,234.56")
            assertEquals("1,234.56", rawVar.getValue())
        }

    @Test
    fun `de-DE external raw variable formatted with grouping keeps its decimal separator`() =
        runComposeUiTest {
            setInputContent("de-DE")

            rawVar.set("1.234,56")

            field.assertTextEquals("1.234,56")
            assertEquals("1.234,56", rawVar.getValue())
        }

    @Test
    fun `JPY no fractional part and decimal separator is rejected`() = runComposeUiTest {
        setInputContent("ja-JP")

        field.performTextInput("1234.56")

        field.assertTextEquals("123,456")
        assertEquals("123456", rawVar.getValue())
        assertEquals("123,456", displayVar.getValue())
    }

    @Test
    fun `en-US leading decimal separator is kept`() = runComposeUiTest {
        setInputContent("en-US")

        field.performTextInput(".5")

        field.assertTextEquals(".5")
        assertEquals(".5", rawVar.getValue())
    }

    @Test
    fun `long external raw variable is clipped to max length`() = runComposeUiTest {
        setInputContent("en-US", maxLength = 10)

        rawVar.set("1".repeat(20_000))

        field.assertTextEquals("11,111,111")
        assertEquals("11,111,111", displayVar.getValue())
    }

    @Test
    fun `long pasted text is clipped to max length`() = runComposeUiTest {
        setInputContent("en-US", maxLength = 10)

        field.performTextInput("1".repeat(20_000))

        field.assertTextEquals("11,111,111")
        assertEquals("11111111", rawVar.getValue())
    }

    private fun ComposeUiTest.setInputContent(localeTag: String, maxLength: Long? = null) {
        setDivContent(
            configuration = configuration,
            content = input(
                mask = DivInputMask.Currency(
                    DivCurrencyInputMask(
                        locale = constant(localeTag),
                        rawTextVariable = "currency_raw",
                    )
                ),
                maxLength = maxLength?.let(::constant),
                textVariable = "currency_display",
            ),
        )
    }
}
