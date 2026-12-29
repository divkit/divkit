package com.yandex.div.compose

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextRange
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivData
import com.yandex.div.model.DivFocus
import com.yandex.div.model.DivPatch
import com.yandex.div.test.model.action
import com.yandex.div.test.model.clearFocusAction
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.focusElementAction
import com.yandex.div.test.model.input
import com.yandex.div.test.model.setCursorPositionAction
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DivViewFocusElementTest : ComposeTestBase() {
    private val actions = TestExternalActionHandler()
    private val reporter = TestReporter()
    private val focus = DivFocus(
        onFocus = listOf(action(id = "focus")),
        onBlur = listOf(action(id = "blur")),
    )
    private val card = data(
        container(items = listOf(
            input(id = "input", textVariable = "value", focus = focus),
            text(id = "text", text = "Text", focus = focus),
        )),
        variables = listOf(variable("value", "Input")),
    )
    private val divContext = createDivContext(
        divConfiguration {
            actionHandler = actions
            reporter = this@DivViewFocusElementTest.reporter
        },
    )

    @Test
    fun `focus action focuses an input`() = runComposeUiTest {
        setDivContent(divContext, card)

        perform(action(typed = focusElementAction("input")))

        onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun `focus action moves the cursor of an unfocused input to the end`() = runComposeUiTest {
        setDivContent(divContext, card)
        perform(action(typed = setCursorPositionAction("input", start = 2)))
        perform(action(typed = focusElementAction("text")))

        perform(action(typed = focusElementAction("input")))

        assertSelection(TextRange(5))
    }

    @Test
    fun `focus action moves the cursor of a focused input to the end`() = runComposeUiTest {
        setDivContent(divContext, card)
        perform(action(typed = setCursorPositionAction("input", start = 2)))

        perform(action(typed = focusElementAction("input")))

        assertSelection(TextRange(5))
    }

    @Test
    fun `focus action keeps the cursor position set on focus`() = runComposeUiTest {
        val onFocus = listOf(action(typed = setCursorPositionAction("input", start = 2)))
        val card = data(
            input(id = "input", textVariable = "value", focus = DivFocus(onFocus = onFocus)),
            variables = listOf(variable("value", "Input")),
        )
        setDivContent(divContext, card)

        perform(action(typed = focusElementAction("input")), card)

        assertSelection(TextRange(2))
    }

    @Test
    fun `tap on a focus button selects all text of a focused input`() = runComposeUiTest {
        val card = data(
            container(items = listOf(
                input(id = "input", selectAllOnFocus = constant(true), textVariable = "value"),
                text(id = "button", text = "Focus", action = action(typed = focusElementAction("input"))),
            )),
            variables = listOf(variable("value", "Input")),
        )
        setDivContent(divContext, card)
        perform(action(typed = setCursorPositionAction("input", start = 2)), card)

        onNodeWithTag("button").performTouchInput { click() }

        onNode(hasSetTextAction()).assertIsFocused()
        assertSelection(TextRange(0, 5))
    }

    @Test
    fun `focus moves from input to text and dispatches callbacks`() = runComposeUiTest {
        setDivContent(divContext, card)
        perform(action(typed = focusElementAction("input")))
        actions.reset()

        perform(action(typed = focusElementAction("text")))

        onNodeWithTag("text").assertIsFocused()
        assertEquals(listOf("blur", "focus"), actions.handledActions.map { it.id })
    }

    @Test
    fun `clear focus clears the focused input`() = runComposeUiTest {
        setDivContent(divContext, card)
        perform(action(typed = focusElementAction("input")))

        perform(action(typed = clearFocusAction()))

        onNode(hasSetTextAction()).assertIsNotFocused()
    }

    @Test
    fun `focus action uses the replacement target after patch`() = runComposeUiTest {
        setDivContent(divContext, card)
        patch(DivPatch.Change("input", listOf(input(id = "input", textVariable = "value"))))

        perform(action(typed = focusElementAction("input")))

        onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun `patch removal unregisters the old target`() = runComposeUiTest {
        setDivContent(divContext, card)
        patch(DivPatch.Change("input"))
        reporter.failOnError = false

        perform(action(typed = focusElementAction("input")))

        assertEquals(listOf("Element with id 'input' not found"), reporter.errors)
    }

    private fun ComposeUiTest.perform(action: DivAction, card: DivData = this@DivViewFocusElementTest.card) {
        runOnIdle { divContext.debugFeatures.performAction(card, action) }
    }

    private fun ComposeUiTest.assertSelection(selection: TextRange) {
        onNode(hasSetTextAction()).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, selection),
        )
    }

    private fun ComposeUiTest.patch(change: DivPatch.Change) {
        runOnIdle {
            runBlocking {
                assertTrue(divContext.patcher.applyPatch(card, DivPatch(listOf(change))))
            }
        }
        waitForIdle()
    }
}
