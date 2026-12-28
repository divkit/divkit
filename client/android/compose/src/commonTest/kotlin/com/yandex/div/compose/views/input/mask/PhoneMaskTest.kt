package com.yandex.div.compose.views.input.mask

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivInputMask
import com.yandex.div.model.DivPhoneInputMask
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.input
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PhoneMaskTest : ComposeTestBase() {
    private val rawVar = Variable.StringVariable("phone_raw", "")
    private val displayVar = Variable.StringVariable("phone_display", "")
    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = DivVariableController().apply { declare(rawVar, displayVar) }
    }
    private val ComposeUiTest.field
        get() = onNode(hasSetTextAction())

    @Test
    fun `typing digits writes raw and formats display`() = runComposeUiTest {
        setInputContent()

        field.performTextInput("70001234567")

        field.assertTextEquals("+7 (000) 123-45-67")
        assertEquals("70001234567", rawVar.getValue())
        assertEquals("+7 (000) 123-45-67", displayVar.getValue())
    }

    @Test
    fun `non-digit characters are dropped on`() = runComposeUiTest {
        setInputContent()

        field.performTextInput("+7 (000) 123-45-67")

        field.assertTextEquals("+7 (000) 123-45-67")
        assertEquals("70001234567", rawVar.getValue())
    }

    @Test
    fun `partial input keeps mask scaffolding for display`() = runComposeUiTest {
        setInputContent()

        field.performTextInput("7000")

        field.assertTextEquals("+7 (000) ")
    }

    @Test
    fun `external raw variable update reformats display`() = runComposeUiTest {
        setInputContent()

        rawVar.set("70001234567")

        field.assertTextEquals("+7 (000) 123-45-67")
        assertEquals("+7 (000) 123-45-67", displayVar.getValue())
    }

    @Test
    fun `removing trailing digit shrinks raw and formatted output`() = runComposeUiTest {
        setInputContent()
        field.performTextInput("70001234567")

        field.performKeyInput { pressKey(Key.Backspace) }

        field.assertTextEquals("+7 (000) 123-45-6")
        assertEquals("7000123456", rawVar.getValue())
    }

    @Test
    fun `digits beyond the mask are dropped`() = runComposeUiTest {
        setInputContent()

        field.performTextInput("700012345678901234")

        field.assertTextEquals("+7 (000) 123-45-6789")
        assertEquals("7000123456789", rawVar.getValue())
    }

    private fun ComposeUiTest.setInputContent() {
        setDivContent(
            configuration = configuration,
            content = input(
                mask = DivInputMask.Phone(DivPhoneInputMask(rawTextVariable = "phone_raw")),
                textVariable = "phone_display",
            ),
        )
    }
}
