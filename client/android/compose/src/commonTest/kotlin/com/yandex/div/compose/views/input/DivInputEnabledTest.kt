package com.yandex.div.compose.views.input

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actionData
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivFocus
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.input
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivInputEnabledTest : ComposeTestBase() {
    private val actionHandler = TestExternalActionHandler()
    private val enabled = Variable.BooleanVariable("enabled", true)
    private val configuration = divConfiguration {
        actionHandler = this@DivInputEnabledTest.actionHandler
        reporter = TestReporter()
        variableController = DivVariableController().apply {
            declare(enabled, Variable.StringVariable("text", ""))
        }
    }
    private val ComposeUiTest.field
        get() = onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText))

    @Test
    fun `disabling focused input clears focus and dispatches blur`() = runComposeUiTest {
        setInputContent()
        field.performSemanticsAction(SemanticsActions.RequestFocus)
        field.assertIsFocused()
        actionHandler.reset()

        enabled.set(false)

        runOnIdle {
            assertEquals(
                actionData(id = "blur", source = DivActionSource.BLUR),
                actionHandler.handledAction,
            )
        }
    }

    @Test
    fun `disabled input does not take focus`() = runComposeUiTest {
        enabled.set(false)
        setInputContent()

        field.performClick()

        runOnIdle { assertEquals(emptyList(), actionHandler.handledActions) }
    }

    @Test
    fun `enabled input takes focus again`() = runComposeUiTest {
        enabled.set(false)
        setInputContent()
        enabled.set(true)

        field.performClick()

        field.assertIsFocused()
    }

    private fun ComposeUiTest.setInputContent() {
        setDivContent(
            configuration = configuration,
            content = input(
                focus = DivFocus(
                    onBlur = listOf(action(id = "blur")),
                    onFocus = listOf(action(id = "focus")),
                ),
                isEnabled = booleanExpression("@{enabled}"),
                textVariable = "text",
            ),
        )
    }
}
