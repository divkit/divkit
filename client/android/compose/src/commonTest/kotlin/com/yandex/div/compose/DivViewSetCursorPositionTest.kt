package com.yandex.div.compose

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextRange
import com.yandex.div.model.Div
import com.yandex.div.model.DivActionTyped
import com.yandex.div.model.DivData
import com.yandex.div.model.DivFixedLengthInputMask
import com.yandex.div.model.DivFocus
import com.yandex.div.model.DivInputMask
import com.yandex.div.model.DivPatch
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.focusElementAction
import com.yandex.div.test.model.input
import com.yandex.div.test.model.setCursorPositionAction
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DivViewSetCursorPositionTest : ComposeTestBase() {
    private val divContext = createDivContext(
        divConfiguration {
            reporter = TestReporter()
            variableController = DivVariableController().apply {
                declare(
                    Variable.StringVariable("value", "Sample input text"),
                    Variable.StringVariable("phone", ""),
                    Variable.StringVariable("phone_raw", "1234567890"),
                    Variable.StringVariable("short", "ab"),
                )
            }
        },
    )
    private val editable = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)
    private val ComposeUiTest.field
        get() = onNode(editable)

    @Test
    fun `input is focused with the range selected`() = runComposeUiTest {
        val card = setInputContent(input(id = "input", textVariable = "value"))

        perform(card, setCursorPositionAction("input", start = 7, end = 12))

        field.assertIsFocused()
        field.assertSelection(TextRange(7, 12))
    }

    @Test
    fun `masked input positions address the shown text`() = runComposeUiTest {
        val card = setInputContent(input(id = "phone", mask = digitsMask(), textVariable = "phone"))
        field.assertTextEquals("(123) 456-7890")

        perform(card, setCursorPositionAction("phone", start = 6, end = 9))

        field.performTextInput("0")
        field.assertTextEquals("(123) 078-90")
    }

    @Test
    fun `masked input minus one is the end of the shown text`() = runComposeUiTest {
        val card = setInputContent(input(id = "phone", mask = digitsMask(), textVariable = "phone"))

        perform(card, setCursorPositionAction("phone", start = 6, end = -1))

        field.performTextInput("0")
        field.assertTextEquals("(123) 0")
    }

    @Test
    fun `selection wins over select all on focus`() = runComposeUiTest {
        val card = setInputContent(
            input(id = "input", selectAllOnFocus = constant(true), textVariable = "value")
        )

        perform(card, setCursorPositionAction("input", start = 7, end = 12))

        field.assertSelection(TextRange(7, 12))
    }

    @Test
    fun `select all on focus applies again to a cursor whose focus moved on`() = runComposeUiTest {
        val card = setInputContent(container(items = listOf(
            input(id = "input", selectAllOnFocus = constant(true), textVariable = "value"),
            input(id = "other", textVariable = "phone"),
        )))
        runOnIdle {
            divContext.debugFeatures.performAction(
                card,
                action(typed = setCursorPositionAction("input", start = 5)),
            )
            divContext.debugFeatures.performAction(
                card,
                action(typed = focusElementAction("other")),
            )
        }
        waitForIdle()

        perform(card, focusElementAction("input"))

        onAllNodes(editable).onFirst().assertSelection(TextRange(0, 17))
    }

    @Test
    fun `text written by a preceding action of the list is addressed`() = runComposeUiTest {
        val card = setInputContent(input(id = "input", textVariable = "short"))

        runOnIdle {
            divContext.debugFeatures.performAction(
                card, action(url = "div-action://set_variable?name=short&value=abcd")
            )
            divContext.debugFeatures.performAction(
                card,
                action(typed = setCursorPositionAction("input", start = 3)),
            )
        }
        waitForIdle()

        field.assertTextEquals("abcd")
        field.assertSelection(TextRange(3))
    }

    @Test
    fun `text written on focus is addressed`() = runComposeUiTest {
        val card = setInputContent(input(
            id = "input",
            focus = DivFocus(
                onFocus = listOf(
                    action(url = "div-action://set_variable?name=value&value=Replaced on focus"),
                ),
            ),
            textVariable = "value",
        ))

        perform(card, setCursorPositionAction("input", start = 9, end = -1))

        field.assertTextEquals("Replaced on focus")
        field.assertSelection(TextRange(9, 17))
    }

    @Test
    fun `range behind a text shortened on focus ends at its end`() = runComposeUiTest {
        val card = setInputContent(input(
            id = "input",
            focus = DivFocus(
                onFocus = listOf(action(url = "div-action://set_variable?name=value&value=Short")),
            ),
            textVariable = "value",
        ))

        perform(card, setCursorPositionAction("input", start = 7, end = 12))

        field.assertTextEquals("Short")
        field.assertSelection(TextRange(5))
    }

    @Test
    fun `disabled input is selected without focus`() = runComposeUiTest {
        val card = setInputContent(
            input(id = "input", isEnabled = constant(false), textVariable = "value")
        )

        perform(card, setCursorPositionAction("input", start = 7, end = 12))

        field.assertSelection(TextRange(7, 12))
        field.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Focused))
    }

    @Test
    fun `replacement input after patch is selected`() = runComposeUiTest {
        val card = setInputContent(input(id = "input", textVariable = "value"))
        runOnIdle {
            runBlocking {
                val change = DivPatch.Change(
                    "input",
                    listOf(input(id = "input", textVariable = "value")),
                )
                assertTrue(divContext.patcher.applyPatch(card, DivPatch(listOf(change))))
            }
        }
        waitForIdle()

        perform(card, setCursorPositionAction("input", start = 7, end = 12))

        field.assertSelection(TextRange(7, 12))
    }

    private fun ComposeUiTest.setInputContent(div: Div): DivData {
        val card = data(div)
        setDivContent(divContext, card)
        return card
    }

    private fun ComposeUiTest.perform(card: DivData, typed: DivActionTyped) {
        runOnIdle { divContext.debugFeatures.performAction(card, action(typed = typed)) }
        waitForIdle()
    }

    private fun digitsMask() = DivInputMask.FixedLength(
        DivFixedLengthInputMask(
            pattern = constant("(###) ###-####"),
            patternElements = listOf(
                DivFixedLengthInputMask.PatternElement(
                    key = constant("#"),
                    placeholder = constant("_"),
                    regex = constant("[0-9]"),
                ),
            ),
            rawTextVariable = "phone_raw",
        ),
    )
}

private fun SemanticsNodeInteraction.assertSelection(range: TextRange) =
    assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, range))
