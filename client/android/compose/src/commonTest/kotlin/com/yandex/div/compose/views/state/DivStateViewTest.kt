package com.yandex.div.compose.views.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertPositionInRootIsEqualTo
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.LocalComponentTestBase
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.compose.state.WithRootStatePath
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.model.Div
import com.yandex.div.model.DivAppearanceTransition
import com.yandex.div.model.DivFadeTransition
import com.yandex.div.model.DivState
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.alignmentHorizontalExpression
import com.yandex.div.test.model.alignmentVerticalExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.itemBuilder
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.prototype
import com.yandex.div.test.model.setVariableAction
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import com.yandex.div.test.model.typedValue
import com.yandex.div.test.model.variable
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class, InternalApi::class)
class DivStateViewTest : LocalComponentTestBase() {
    private val configuration = divConfiguration {
        reporter = this@DivStateViewTest.reporter
        variableController = this@DivStateViewTest.variableController
    }

    @Test
    fun `resolves state by stateIdVariable`() = runComposeUiTest {
        val stateVar = Variable.StringVariable("current_state", "second")
        variableController.declare(stateVar)

        val divState = state(
            id = "menu",
            stateIdVariable = "current_state",
            states = listOf(
                state(stateId = "first"),
                state(stateId = "second"),
            )
        )

        var result by mutableStateOf<DivState.State?>(null)
        setStateContent { WithDivState(divState.value) { result = it } }

        assertEquals("second", result?.stateId)
    }

    @Test
    fun `fallback to defaultStateId when no variable`() = runComposeUiTest {
        val divState = state(
            id = "menu",
            defaultStateId = constant("second"),
            states = listOf(
                state(stateId = "first"),
                state(stateId = "second"),
            )
        )

        var result by mutableStateOf<DivState.State?>(null)
        setStateContent { WithDivState(divState.value) { result = it } }

        assertEquals("second", result?.stateId)
    }

    @Test
    fun `fallback to first state when nothing specified`() = runComposeUiTest {
        val divState = state(
            id = "menu",
            states = listOf(
                state(stateId = "first"),
                state(stateId = "second"),
            )
        )

        var result by mutableStateOf<DivState.State?>(null)
        setStateContent { WithDivState(divState.value) { result = it } }

        assertEquals("first", result?.stateId)
    }

    @Test
    fun `active div is centered and follows alignment expressions`() = runComposeUiTest {
        val horizontalAlignment = Variable.StringVariable("horizontal_alignment", "center")
        val verticalAlignment = Variable.StringVariable("vertical_alignment", "center")
        variableController.declare(horizontalAlignment)
        variableController.declare(verticalAlignment)

        val content = text(
            alignmentHorizontal = alignmentHorizontalExpression("@{horizontal_alignment}"),
            alignmentVertical = alignmentVerticalExpression("@{vertical_alignment}"),
            height = fixed(20),
            id = "content",
            text = constant("Content"),
            width = fixed(20),
        )
        val divState = state(
            height = fixed(100),
            id = "state",
            states = listOf(state(div = content, stateId = "active")),
            width = fixed(100),
        )

        setDivContent(configuration, data(divState))

        onNodeWithTag("content").assertPositionInRootIsEqualTo(40.dp, 40.dp)

        horizontalAlignment.set("start")
        verticalAlignment.set("top")
        waitForIdle()

        onNodeWithTag("content").assertPositionInRootIsEqualTo(0.dp, 0.dp)
    }

    @Test
    fun `active div with transition is centered and follows alignment expressions`() = runComposeUiTest {
        val horizontalAlignment = Variable.StringVariable("horizontal_alignment", "center")
        val verticalAlignment = Variable.StringVariable("vertical_alignment", "center")
        variableController.declare(horizontalAlignment)
        variableController.declare(verticalAlignment)

        val content = text(
            alignmentHorizontal = alignmentHorizontalExpression("@{horizontal_alignment}"),
            alignmentVertical = alignmentVerticalExpression("@{vertical_alignment}"),
            height = fixed(20),
            id = "content",
            text = constant("Content"),
            transitionIn = DivAppearanceTransition.Fade(DivFadeTransition()),
            width = fixed(20),
        )
        val divState = state(
            height = fixed(100),
            id = "state",
            states = listOf(state(div = content, stateId = "active")),
            width = fixed(100),
        )

        setDivContent(configuration, data(divState))

        onNodeWithTag("content").assertPositionInRootIsEqualTo(40.dp, 40.dp)

        horizontalAlignment.set("start")
        verticalAlignment.set("top")
        waitForIdle()

        onNodeWithTag("content").assertPositionInRootIsEqualTo(0.dp, 0.dp)
    }

    @Test
    fun `variable change triggers state switch`() = runComposeUiTest {
        val stateVar = Variable.StringVariable("current_state", "first")
        variableController.declare(stateVar)

        val divState = state(
            id = "menu",
            stateIdVariable = "current_state",
            states = listOf(
                state(stateId = "first"),
                state(stateId = "second"),
            )
        )

        var result by mutableStateOf<DivState.State?>(null)
        setStateContent { WithDivState(divState.value) { result = it } }

        assertEquals("first", result?.stateId)

        stateVar.set("second")
        waitForIdle()

        assertEquals("second", result?.stateId)
    }

    @Test
    fun `defaultStateId is not reactive`() = runComposeUiTest {
        val counterVar = Variable.StringVariable("default_id", "first")
        variableController.declare(counterVar)

        val divState = state(
            id = "menu",
            defaultStateId = expression("@{default_id}"),
            states = listOf(
                state(stateId = "first"),
                state(stateId = "second"),
            )
        )

        var result by mutableStateOf<DivState.State?>(null)
        setStateContent { WithDivState(divState.value) { result = it } }

        assertEquals("first", result?.stateId)

        counterVar.set("second")
        waitForIdle()

        assertEquals("first", result?.stateId)
    }

    @Test
    fun `reports error for unknown state id`() = runComposeUiTest {
        reporter.failOnError = false
        variableController.declare(Variable.StringVariable("s", "missing"))

        val divState = state(
            id = "menu",
            stateIdVariable = "s",
            states = listOf(state(stateId = "first")),
        )

        var result by mutableStateOf<DivState.State?>(null)
        setStateContent { WithDivState(divState.value) { result = it } }

        assertEquals("State with id 'missing' not found", reporter.lastError)
        assertEquals("first", result?.stateId)
    }

    @Test
    fun `reports error for empty states array`() = runComposeUiTest {
        reporter.failOnError = false

        val divState = state(id = "menu", stateIdVariable = "s", states = listOf())

        setStateContent { WithDivState(divState.value) { } }

        assertEquals("DivState has no states", reporter.lastError)
    }

    @Test
    fun `reports error when DivState id is missing`() = runComposeUiTest {
        reporter.failOnError = false

        val divState = state(
            states = listOf(state(stateId = "first")),
        )

        setStateContent { WithDivState(divState.value) { } }

        assertEquals("DivState id is missing at path '0'", reporter.lastError)
    }

    @Test
    fun `reads active state from storage when id is set and no variable`() = runComposeUiTest {
        localComponent.stateStorage.setActiveState(DivStatePath.parse("0/menu/second"))

        val divState = state(
            id = "menu",
            states = listOf(
                state(stateId = "first"),
                state(stateId = "second"),
            )
        )

        var result by mutableStateOf<DivState.State?>(null)
        setStateContent { WithDivState(divState.value) { result = it } }

        assertEquals("second", result?.stateId)
    }

    @Test
    fun `setActiveState triggers recomposition`() = runComposeUiTest {
        val divState = state(
            id = "menu",
            states = listOf(
                state(stateId = "first"),
                state(stateId = "second"),
            )
        )

        var result by mutableStateOf<DivState.State?>(null)
        setStateContent { WithDivState(divState.value) { result = it } }

        assertEquals("first", result?.stateId)

        localComponent.stateStorage.setActiveState(DivStatePath.parse("0/menu/second"))
        waitForIdle()

        assertEquals("second", result?.stateId)
    }

    @Test
    fun `setActiveState syncs bound stateIdVariable`() = runComposeUiTest {
        val stateVar = Variable.StringVariable("current_state", "first")
        variableController.declare(stateVar)

        val divState = state(
            id = "menu",
            stateIdVariable = "current_state",
            states = listOf(
                state(stateId = "first"),
                state(stateId = "second"),
            )
        )

        setStateContent { WithDivState(divState.value) { } }

        localComponent.stateStorage.setActiveState(DivStatePath.parse("0/menu/second"))
        waitForIdle()

        assertEquals("second", stateVar.getValue())
    }

    @Test
    fun `scoped action updates the visible state of its own repeated item`() = runComposeUiTest {
        val item = state(
            id = "switch",
            defaultStateId = expression("@{it.getString('state')}"),
            states = listOf(
                state(stateId = "a", div = scopedCounter("a")),
                state(stateId = "b", div = scopedCounter("b")),
            ),
        )
        setDivContent(
            configuration = configuration,
            data = data(container(itemBuilder = itemBuilder(
                data = jsonArray(jsonObject("state" to "a"), jsonObject("state" to "b")),
                prototypes = listOf(prototype(item)),
            ))),
        )

        onNodeWithText("a:a").performClick()

        onNodeWithText("a:after").assertExists()
        onNodeWithText("b:b").assertTextEquals("b:b")
    }

    private fun scopedCounter(initial: String): Div = text(
        id = "target",
        text = expression("@{it.getString('state')}:@{counter}"),
        variables = listOf(variable("counter", initial)),
        action = action(scopeId = "target", typed = setVariableAction("counter", typedValue("after"))),
    )

    private fun ComposeUiTest.setStateContent(content: @Composable () -> Unit) {
        setContentWithLocalComponent {
            WithRootStatePath(rootStateId = 0L, content = content)
        }
    }
}
