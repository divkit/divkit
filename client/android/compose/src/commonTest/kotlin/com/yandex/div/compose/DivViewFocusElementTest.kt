package com.yandex.div.compose

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivFocus
import com.yandex.div.model.DivPatch
import com.yandex.div.test.model.action
import com.yandex.div.test.model.clearFocusAction
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.focusElementAction
import com.yandex.div.test.model.input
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

    private fun ComposeUiTest.perform(action: DivAction) {
        runOnIdle { divContext.debugFeatures.performAction(card, action) }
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
