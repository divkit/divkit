package com.yandex.div.compose.actions

import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.TextRange
import com.yandex.div.compose.createLocalComponent
import com.yandex.div.compose.focus.FocusBindingStorage
import com.yandex.div.model.Div
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.input
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.setCursorPositionAction
import com.yandex.div.test.model.text
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SetCursorPositionActionHandlerTest : ActionHandlerTestBase() {
    private val inputModel = input(id = "input", textVariable = "value")
    private val duplicateInputModel = input(id = "input", textVariable = "other")
    private val secondInputModel = input(id = "second", textVariable = "second")
    private val nonInputModel = text(id = "text", text = "Label")
    private val duplicateTextModel = text(id = "input", text = "Label with input ID")
    private val input = FakeInput(shownLength = 17)

    override val root = createLocalComponent(
        content = container(
            items = listOf(
                inputModel,
                duplicateInputModel,
                secondInputModel,
                nonInputModel,
                duplicateTextModel,
            )
        ),
    ) {
        reporter = this@SetCursorPositionActionHandlerTest.reporter
    }

    private val storage = root.focusBindingStorage

    @BeforeTest
    fun setUp() {
        registerInput(inputModel, input)
    }

    @Test
    fun `range of the shown text is selected`() {
        handle(action(typed = setCursorPositionAction("input", start = 7, end = 12)))

        assertEquals(TextRange(7, 12), input.selection)
    }

    @Test
    fun `end defaults to start`() {
        handle(action(typed = setCursorPositionAction("input", start = 7)))

        assertEquals(TextRange(7), input.selection)
    }

    @Test
    fun `minus one is the end of the text`() {
        handle(action(typed = setCursorPositionAction("input", start = 7, end = -1)))

        assertEquals(TextRange(7, 17), input.selection)
    }

    @Test
    fun `reversed range is selected as given`() {
        handle(action(typed = setCursorPositionAction("input", start = 12, end = 7)))

        assertEquals(TextRange(12, 7), input.selection)
    }

    @Test
    fun `start behind the text is rejected`() {
        reporter.failOnError = false

        handle(action(typed = setCursorPositionAction("input", start = 18)))

        assertEquals(listOf("Wrong start value 18"), reporter.errors)
        assertNull(input.selection)
    }

    @Test
    fun `negative start other than minus one is rejected`() {
        reporter.failOnError = false

        handle(action(typed = setCursorPositionAction("input", start = -2)))

        assertEquals(listOf("Wrong start value -2"), reporter.errors)
        assertNull(input.selection)
    }

    @Test
    fun `end behind the text is rejected`() {
        reporter.failOnError = false

        handle(action(typed = setCursorPositionAction("input", start = 7, end = 18)))

        assertEquals(listOf("Wrong end value 18"), reporter.errors)
        assertNull(input.selection)
    }

    @Test
    fun `missing input is reported`() {
        reporter.failOnError = false

        handle(action(typed = setCursorPositionAction("missing", start = 0)))

        assertEquals(listOf("Element with id 'missing' not found"), reporter.errors)
    }

    @Test
    fun `element that is not an input is not found`() {
        reporter.failOnError = false
        storage.register("text", FocusBindingStorage.Target(
            FocusRequester(), nonInputModel.value(), root.expressionResolver, null,
        ))

        handle(action(typed = setCursorPositionAction("text", start = 0)))

        assertEquals(listOf("Element with id 'text' not found"), reporter.errors)
    }

    @Test
    fun `input is found next to another element with its id`() {
        storage.register("input", FocusBindingStorage.Target(
            FocusRequester(), duplicateTextModel.value(), root.expressionResolver, null,
        ))

        handle(action(typed = setCursorPositionAction("input", start = 7, end = 12)))

        assertEquals(TextRange(7, 12), input.selection)
    }

    @Test
    fun `two inputs with one id are ambiguous`() {
        reporter.failOnError = false
        registerInput(duplicateInputModel, FakeInput(shownLength = 17))

        handle(action(typed = setCursorPositionAction("input", start = 7)))

        assertEquals(listOf("Element with id 'input' is ambiguous"), reporter.errors)
        assertNull(input.selection)
    }

    @Test
    fun `id is evaluated for each action`() {
        val target = Variable.StringVariable("target", "input")
        variableController.declare(target)
        val second = FakeInput(shownLength = 17)
        registerInput(secondInputModel, second)
        val action = action(typed = setCursorPositionAction(expression("@{target}"), constant(7L)))

        handle(action)
        target.setValueDirectly("second")
        handle(action)

        assertEquals(TextRange(7), input.selection)
        assertEquals(TextRange(7), second.selection)
    }

    @Test
    fun `positions are evaluated with the action context`() {
        variableController.declare(Variable.IntegerVariable("start", 7))

        val typed = setCursorPositionAction(
            id = constant("input"),
            start = intExpression("@{start}"),
            end = intExpression("@{start + 5}"),
        )

        handle(action(typed = typed))

        assertEquals(TextRange(7, 12), input.selection)
    }

    private fun registerInput(model: Div, input: FakeInput) {
        val data = model.value()
        val target = FocusBindingStorage.InputTarget(
            focusRequester = FocusRequester(),
            text = input,
            model = data,
            resolver = root.expressionResolver,
            namespace = null,
        )
        storage.register(requireNotNull(data.id), target)
    }

    private class FakeInput(private val shownLength: Int) : FocusBindingStorage.InputText {
        var selection: TextRange? = null

        override fun length(): Int = shownLength

        override fun moveCursorToEnd() = Unit

        override fun setCursorPosition(start: Int, end: Int) {
            selection = TextRange(start, end)
        }
    }
}
