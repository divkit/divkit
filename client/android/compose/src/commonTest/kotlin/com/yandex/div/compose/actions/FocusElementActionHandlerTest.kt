package com.yandex.div.compose.actions

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.DivView
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.getViewContext
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivFocus
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.focusElementAction
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class FocusElementActionHandlerTest : ActionHandlerTestBase() {
    private val localModel = text(
        id = "local",
        text = "Local target",
        focus = DivFocus(),
        variables = listOf(variable("target", "local")),
    )
    private val card = data(
        container(
            items = listOf(
                text(id = "first", text = "First", focus = DivFocus()),
                text(id = "second", text = "Second", focus = DivFocus()),
                text(id = "twice", text = "First match", focus = DivFocus()),
                text(id = "twice", text = "Second match", focus = DivFocus()),
                text(id = "gone", text = "Removed binding", focus = DivFocus()),
                localModel,
            )
        )
    )
    private val divContext = createDivContext(
        divConfiguration { reporter = this@FocusElementActionHandlerTest.reporter }
    )
    private val viewContext = divContext.getViewContext(card)
    override val root = viewContext.rootLocalComponent

    @Test
    fun `element id is evaluated again for each action`() = runComposeUiTest {
        val target = Variable.StringVariable("target", "first")
        variableController.declare(target)
        val action = action(typed = focusElementAction(expression("@{target}")))
        setDivContent(divContext, card)

        runOnIdle { handle(action) }
        onNodeWithTag("first").assertIsFocused()

        runOnIdle {
            target.setValueDirectly("second")
            handle(action)
        }

        onNodeWithTag("second").assertIsFocused()
    }

    @Test
    fun `element id uses the action context`() = runComposeUiTest {
        variableController.declare(Variable.StringVariable("target", "root"))
        setDivContent(divContext, card)

        runOnIdle {
            val local = viewContext.getOwnComponent(localModel.value(), root)
            root.actionHandler.handle(
                context = local.actionHandlingContext,
                action = action(typed = focusElementAction(expression("@{target}"))),
                source = DivActionSource.TAP,
            )
        }

        onNodeWithTag("local").assertIsFocused()
    }

    @Test
    fun `disabled action does not evaluate element id`() {
        handle(action(isEnabled = false, typed = focusElementAction(expression("@{missing}"))))

        assertEquals(emptyList(), reporter.errors)
    }

    @Test
    fun `missing target reports the requested id`() {
        reporter.failOnError = false

        handle(action(typed = focusElementAction("missing")))

        assertEquals(listOf("Element with id 'missing' not found"), reporter.errors)
    }

    @Test
    fun `ambiguous target reports the requested id and focuses nothing`() = runComposeUiTest {
        setDivContent(divContext, card)
        reporter.failOnError = false

        runOnIdle { handle(action(typed = focusElementAction("twice"))) }

        assertEquals(listOf("Element with id 'twice' is ambiguous"), reporter.errors)
        onNodeWithText("First match").assertIsNotFocused()
        onNodeWithText("Second match").assertIsNotFocused()
    }

    @Test
    fun `target that left the composition is not found`() = runComposeUiTest {
        val visible = mutableStateOf(true)
        setContent {
            CompositionLocalProvider(LocalDivContext provides divContext) {
                if (visible.value) DivView(card)
            }
        }
        val action = action(typed = focusElementAction("gone"))
        runOnIdle { handle(action) }
        onNodeWithTag("gone").assertIsFocused()

        runOnIdle { visible.value = false }
        reporter.failOnError = false
        runOnIdle { handle(action) }

        assertEquals(listOf("Element with id 'gone' not found"), reporter.errors)
    }
}
