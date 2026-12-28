package com.yandex.div.compose

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextRange
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.model.DivActionTyped
import com.yandex.div.model.DivFocus
import com.yandex.div.test.model.action
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.focusElementAction
import com.yandex.div.test.model.input
import com.yandex.div.test.model.setCursorPositionAction
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * `focus_element` and `set_cursor_position` with `scope_id`.
 */
@OptIn(ExperimentalTestApi::class)
class DivViewFocusScopeTest : ComposeTestBase() {
    private val actions = TestExternalActionHandler()
    private val reporter = TestReporter()
    private val branch = container(
        id = "branch",
        variables = listOf(variable("local", "value")),
        items = listOf(target("near")),
    )
    private val firstTwin = container(
        id = "twin",
        variables = listOf(variable("local", "first")),
        items = listOf(
            input(id = "in_twin", textVariable = "value", focus = reportFocus("first_twin")),
        ),
    )
    private val card = data(
        container(items = listOf(
            container(id = "outer", items = listOf(target("outside"), branch)),
            input(id = "single", textVariable = "value", focus = reportFocus("single")),
            container(id = "first", items = listOf(target("first"))),
            container(id = "second", items = listOf(target("second"))),
            container(id = "pair", items = listOf(target("pair_1"), target("pair_2"))),
            firstTwin,
            container(
                id = "twin",
                variables = listOf(variable("local", "second")),
                items = listOf(input(id = "in_twin", textVariable = "value")),
            ),
        )),
        variables = listOf(variable("value", "Sample input text")),
    )
    private val divContext = createDivContext(
        divConfiguration {
            actionHandler = actions
            reporter = this@DivViewFocusScopeTest.reporter
        },
    )

    @Test
    fun `focus_element focuses the element inside the scope`() = runComposeUiTest {
        setDivContent(divContext, card)

        perform(focusElementAction("target"), scopeId = "second")

        assertEquals(listOf("second"), focused())
    }

    @Test
    fun `set_cursor_position selects the text of the input inside the scope`() = runComposeUiTest {
        setDivContent(divContext, card)

        perform(setCursorPositionAction("target", start = 7, end = 12), scopeId = "second")

        assertEquals(listOf("second"), focused())
        onNode(isFocused())
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.TextSelectionRange,
                    TextRange(7, 12),
                ),
            )
    }

    @Test
    fun `element outside the scope is not found`() = runComposeUiTest {
        setDivContent(divContext, card)
        reporter.failOnError = false

        perform(focusElementAction("single"), scopeId = "first")

        assertEquals(listOf("Element with id 'single' not found in scope"), reporter.errors)
        assertEquals(emptyList(), focused())
    }

    @Test
    fun `ambiguous element inside the scope is an error and focuses nothing`() = runComposeUiTest {
        setDivContent(divContext, card)
        reporter.failOnError = false

        perform(focusElementAction("target"), scopeId = "pair")

        assertEquals(listOf("Element with id 'target' is ambiguous in scope"), reporter.errors)
        assertEquals(emptyList(), focused())
    }

    @Test
    fun `missing scope is a warning and the element is found in the whole card`() =
        runComposeUiTest {
            setDivContent(divContext, card)

            perform(focusElementAction("single"), scopeId = "missing")

            assertEquals(listOf("Scope with id 'missing' not found"), reporter.warnings)
            assertEquals(listOf("single"), focused())
        }

    @Test
    fun `missing scope leaves an ambiguous element ambiguous`() = runComposeUiTest {
        setDivContent(divContext, card)
        reporter.failOnError = false
        val action = action(scopeId = "missing", typed = focusElementAction("target"))

        // The action comes from the branch, which has one of the elements with the id.
        runOnIdle {
            val view = divContext.getViewContext(card)
            val source = view.getOwnComponent(branch.value(), view.rootLocalComponent)
            source.actionHandler.handle(
                source.actionHandlingContext,
                action,
                DivActionSource.EXTERNAL,
            )
        }
        waitForIdle()

        assertEquals(listOf("Element with id 'target' is ambiguous"), reporter.errors)
        assertEquals(emptyList(), focused())
    }

    @Test
    fun `ambiguous scope is an error and focuses nothing`() = runComposeUiTest {
        setDivContent(divContext, card)
        reporter.failOnError = false

        perform(focusElementAction("in_twin"), scopeId = "twin")

        assertEquals(listOf("Scope with id 'twin' is ambiguous"), reporter.errors)
        onAllNodes(isFocused()).assertCountEquals(0)
    }

    @Test
    fun `focus selects the matching scope closest to the action source`() = runComposeUiTest {
        setDivContent(divContext, card)
        val action = action(scopeId = "twin", typed = focusElementAction("in_twin"))

        runOnIdle {
            val view = divContext.getViewContext(card)
            val source = view.getOwnComponent(firstTwin.value(), view.rootLocalComponent)
            source.actionHandler.handle(
                source.actionHandlingContext,
                action,
                DivActionSource.EXTERNAL,
            )
        }

        assertEquals(listOf("first_twin"), focused())
    }

    @Test
    fun `tap selects the nearest scope even when both branches share a resolver`() =
        runComposeUiTest {
            val source = text(text = "Focus near", action = action(
                scopeId = "branch",
                typed = focusElementAction("target"),
            ))
            setDivContent(divContext, data(container(items = listOf(
                container(id = "branch", items = listOf(target("near"), source)),
                container(id = "branch", items = listOf(target("far"))),
            )), variables = listOf(variable("value", "Sample input text"))))

            onNodeWithText("Focus near").performClick()

            assertEquals(listOf("near"), focused().filterNotNull())
        }

    @Test
    fun `focus selects the matching input closest to the action source inside the scope`() =
        runComposeUiTest {
            setDivContent(divContext, card)
            val action = action(scopeId = "outer", typed = focusElementAction("target"))

            runOnIdle {
                val view = divContext.getViewContext(card)
                val source = view.getOwnComponent(branch.value(), view.rootLocalComponent)
                source.actionHandler.handle(
                    source.actionHandlingContext,
                    action,
                    DivActionSource.EXTERNAL,
                )
            }

            assertEquals(listOf("near"), focused())
        }

    @Test
    fun `cursor action finds the only input when the scope is missing`() = runComposeUiTest {
        setDivContent(divContext, card)

        perform(setCursorPositionAction("single", start = 1), scopeId = "missing")

        assertEquals(listOf("Scope with id 'missing' not found"), reporter.warnings)
        onNode(isFocused())
            .assert(
                SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(1)),
            )
    }

    /**
     * An input with the id that the elements of the scopes share; [name] is reported on its focus.
     */
    private fun target(name: String) = input(
        id = "target",
        textVariable = "value",
        focus = reportFocus(name),
    )

    private fun reportFocus(name: String) = DivFocus(onFocus = listOf(action(id = name)))

    private fun ComposeUiTest.focused(): List<String?> =
        runOnIdle { actions.handledActions.map { it.id } }

    private fun ComposeUiTest.perform(typed: DivActionTyped, scopeId: String) {
        runOnIdle {
            divContext.debugFeatures.performAction(card, action(scopeId = scopeId, typed = typed))
        }
        waitForIdle()
    }
}
