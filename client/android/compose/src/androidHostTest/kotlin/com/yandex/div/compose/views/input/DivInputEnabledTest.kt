package com.yandex.div.compose.views.input

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actionData
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContent
import com.yandex.div.model.DivFocus
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.data
import com.yandex.div.test.model.input
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class DivInputEnabledTest {

    @get:Rule
    val rule = createComposeRule()

    private val actionHandler = TestExternalActionHandler()
    private val enabled = Variable.BooleanVariable("enabled", true)
    private val configuration = divConfiguration {
        actionHandler = this@DivInputEnabledTest.actionHandler
        reporter = TestReporter()
        variableController = DivVariableController().apply {
            declare(enabled, Variable.StringVariable("text", ""))
        }
    }
    private val field get() = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText))

    @Test
    fun `disabling focused input clears focus and dispatches blur`() {
        setContent()
        field.performSemanticsAction(SemanticsActions.RequestFocus)
        field.assertIsFocused()
        actionHandler.reset()

        enabled.set(false)

        rule.runOnIdle {
            assertEquals(actionData(id = "blur", source = DivActionSource.BLUR), actionHandler.handledAction)
        }
    }

    @Test
    fun `disabled input does not take focus`() {
        enabled.set(false)
        setContent()

        field.performClick()

        rule.runOnIdle { assertEquals(emptyList(), actionHandler.handledActions) }
    }

    @Test
    fun `enabled input takes focus again`() {
        enabled.set(false)
        setContent()
        enabled.set(true)

        field.performClick()

        field.assertIsFocused()
    }

    private fun setContent() {
        rule.setContent(
            configuration = configuration,
            data = data(
                input(
                    focus = DivFocus(
                        onBlur = listOf(action(id = "blur")),
                        onFocus = listOf(action(id = "focus")),
                    ),
                    isEnabled = booleanExpression("@{enabled}"),
                    textVariable = "text",
                )
            ),
        )
    }
}
