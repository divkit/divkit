package com.yandex.div.compose.views.input

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivData
import com.yandex.div.model.DivInputValidator
import com.yandex.div.model.DivInputValidatorExpression
import com.yandex.div.model.DivInputValidatorRegex
import com.yandex.div.model.DivPatch
import com.yandex.div.model.expression.Expression
import com.yandex.div.parser.json.missingVariable
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.change
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.input
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import com.yandex.div.test.model.visibilityExpression
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DivInputValidatorLabelTest : ComposeTestBase() {
    private val reporter = TestReporter()
    private val textVariable = Variable.StringVariable("text", "")
    private val labelText = Variable.StringVariable("label_text", "Enter digits")
    private val labelId = Variable.StringVariable("label_id", "first")
    private val labelVisibility = Variable.StringVariable("label_visibility", "visible")
    private val divContext = createDivContext(
        divConfiguration {
            reporter = this@DivInputValidatorLabelTest.reporter
            variableController = DivVariableController().apply {
                declare(
                    textVariable,
                    Variable.BooleanVariable("digits", true),
                    Variable.BooleanVariable("condition", true),
                    labelText,
                    labelId,
                    labelVisibility,
                )
            }
        },
    )
    private val ComposeUiTest.field
        get() = onNode(hasSetTextAction())

    @Test
    fun `failed validator exposes the label text as the error of the input`() = runComposeUiTest {
        setDivContent(divContext, card(label(), input()))

        field.performTextInput("abc")

        field.assert(hasError("Enter digits"))
    }

    @Test
    fun `input invalid at the first composition exposes the error`() = runComposeUiTest {
        textVariable.set("abc")

        setDivContent(divContext, card(label(), input()))

        field.assert(hasError("Enter digits"))
    }

    @Test
    fun `label that follows the input is found`() = runComposeUiTest {
        setDivContent(divContext, card(input(), label()))

        field.performTextInput("abc")

        field.assert(hasError("Enter digits"))
    }

    @Test
    fun `passing validator leaves the input without an error`() = runComposeUiTest {
        setDivContent(divContext, card(label(), input()))
        field.performTextInput("abc")
        field.assert(hasError("Enter digits"))

        field.performTextReplacement("123")

        field.assert(hasNoError())
    }

    @Test
    fun `validator without a variable still exposes its label`() = runComposeUiTest {
        reporter.failOnError = false
        setDivContent(
            divContext,
            card(label(), input(validators = listOf(digitsValidator(variable = "unknown")))),
        )

        field.performTextInput("abc")

        field.assert(hasError("Enter digits"))
        assertEquals(listOf(missingVariable("unknown").message), reporter.errors)
    }

    @Test
    fun `label text change updates the error`() = runComposeUiTest {
        setDivContent(
            divContext,
            card(text(id = "first", text = expression("@{label_text}")), input()),
        )
        field.performTextInput("abc")

        labelText.set("Digits only")

        field.assert(hasError("Digits only"))
    }

    @Test
    fun `errors of several failed validators are joined`() = runComposeUiTest {
        setDivContent(
            divContext,
            card(
                label(),
                text(id = "second", text = "Condition failed"),
                input(
                    validators = listOf(
                        digitsValidator(),
                        conditionValidator(false, labelId = "second"),
                    ),
                ),
            )
        )

        field.performTextInput("abc")

        field.assert(hasError("Enter digits. Condition failed"))
    }

    @Test
    fun `label id change switches the label`() = runComposeUiTest {
        setDivContent(
            divContext,
            card(
                label(),
                text(id = "second", text = "Second label"),
                input(validators = listOf(digitsValidator(labelId = expression("@{label_id}")))),
            )
        )
        field.performTextInput("abc")

        labelId.set("second")

        field.assert(hasError("Second label"))
    }

    @Test
    fun `missing label is reported`() = runComposeUiTest {
        reporter.failOnError = false

        setDivContent(
            divContext,
            card(input(validators = listOf(digitsValidator(labelId = constant("missing"))))),
        )

        field.performTextInput("abc")

        field.assert(hasNoError())
        assertEquals(listOf("Can't find label with id 'missing'"), reporter.errors)
    }

    @Test
    fun `validators sharing a missing label report it once`() = runComposeUiTest {
        reporter.failOnError = false
        val validators = listOf(
            digitsValidator(labelId = constant("missing")),
            conditionValidator(false, "missing"),
        )
        setDivContent(divContext, card(input(validators = validators)))

        field.performTextInput("abc")

        assertEquals(listOf("Can't find label with id 'missing'"), reporter.errors)
    }

    @Test
    fun `initially gone label of a passing validator is not reported`() = runComposeUiTest {
        labelVisibility.set("gone")

        setDivContent(
            divContext,
            card(
                text(
                    id = "first",
                    text = "Enter digits",
                    visibility = visibilityExpression("@{label_visibility}"),
                ),
                input(),
            ),
        )

        waitForIdle()
        assertEquals(emptyList<String>(), reporter.errors)
    }

    @Test
    fun `gone label of a failed validator leaves the input without an error`() = runComposeUiTest {
        labelVisibility.set("gone")
        setDivContent(
            divContext,
            card(
                text(
                    id = "first",
                    text = "Enter digits",
                    visibility = visibilityExpression("@{label_visibility}"),
                ),
                input(),
            ),
        )

        field.performTextInput("abc")

        field.assert(hasNoError())
    }

    @Test
    fun `gone label withdraws its text until it is visible again`() = runComposeUiTest {
        val visibility = visibilityExpression("@{label_visibility}")
        setDivContent(
            divContext,
            card(text(id = "first", text = "Enter digits", visibility = visibility), input()),
        )
        field.performTextInput("abc")
        field.assert(hasError("Enter digits"))

        labelVisibility.set("gone")
        field.assert(hasNoError())

        labelVisibility.set("visible")
        field.assert(hasError("Enter digits"))
    }

    @Test
    fun `label leaving the composition clears the error until it returns`() = runComposeUiTest {
        val data = card(
            state(
                id = "labels",
                states = listOf(
                    state(stateId = "shown", div = label()),
                    state(stateId = "hidden", div = text(text = "No label")),
                ),
            ),
            input(),
        )
        setDivContent(divContext, data)
        field.performTextInput("abc")
        field.assert(hasError("Enter digits"))

        performAction(data, "div-action://set_state?state_id=0/labels/hidden")
        field.assert(hasNoError())

        performAction(data, "div-action://set_state?state_id=0/labels/shown")
        field.assert(hasError("Enter digits"))
    }

    @Test
    fun `label with a duplicate id leaving the composition hands over to the other one`() =
        runComposeUiTest {
            val data = card(
                state(
                    id = "labels",
                    states = listOf(
                        state(stateId = "shown", div = label()),
                        state(stateId = "hidden", div = text(text = "No label")),
                    ),
                ),
                text(id = "first", text = "Fallback"),
                input(),
            )
            setDivContent(divContext, data)
            field.performTextInput("abc")
            field.assert(hasError("Enter digits"))

            performAction(data, "div-action://set_state?state_id=0/labels/hidden")

            field.assert(hasError("Fallback"))
        }

    @Test
    fun `patched label and input keep the error`() = runComposeUiTest {
        val data = card(label(), input())
        setDivContent(divContext, data)
        field.performTextInput("abc")

        assertTrue(applyPatch(data, patch("first", text(id = "first", text = "Patched"))))
        field.assert(hasError("Patched"))

        assertTrue(applyPatch(data, patch("input", input())))
        field.assert(hasError("Patched"))
    }

    private fun hasError(message: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.Error, message)

    private fun hasNoError() = SemanticsMatcher.keyNotDefined(SemanticsProperties.Error)

    private fun card(vararg items: Div): DivData = data(container(items = items.toList()))

    private fun label() = text(id = "first", text = "Enter digits")

    private fun input(validators: List<DivInputValidator> = listOf(digitsValidator())) =
        input(id = "input", textVariable = "text", validators = validators)

    private fun digitsValidator(
        labelId: Expression<String> = constant("first"),
        variable: String = "digits",
    ) = DivInputValidator.Regex(
        DivInputValidatorRegex(labelId = labelId, pattern = constant("[0-9]*"), variable = variable)
    )

    private fun conditionValidator(
        condition: Boolean,
        labelId: String,
    ) = DivInputValidator.Expression(
        DivInputValidatorExpression(
            condition = constant(condition),
            labelId = constant(labelId),
            variable = "condition",
        )
    )

    private fun patch(id: String, item: Div) = DivPatch(changes = listOf(change(id, listOf(item))))

    private fun ComposeUiTest.performAction(data: DivData, url: String) = runOnIdle {
        divContext.debugFeatures.performAction(data, action(url = url))
    }

    private fun ComposeUiTest.applyPatch(data: DivData, patch: DivPatch): Boolean = runOnIdle {
        runBlocking { divContext.patcher.applyPatch(data, patch) }
    }
}
