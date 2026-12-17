package com.yandex.div.compose.views.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertPositionInRootIsEqualTo
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.createStateStorage
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.mockLocalComponent
import com.yandex.div.compose.setContent
import com.yandex.div.compose.state.PermanentStateStorage
import com.yandex.div.compose.state.WithRootStatePath
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.model.Div
import com.yandex.div.model.DivAppearanceTransition
import com.yandex.div.model.DivFadeTransition
import com.yandex.div.model.DivState
import com.yandex.div.runtime.variable.DivVariableController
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
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(InternalApi::class)
@RunWith(AndroidJUnit4::class)
class DivStateViewTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val reporter = TestReporter()
    private val permanentStateStorage = PermanentStateStorage()
    private val cardData = data(text(text = "Card"))
    private val storage = newStateStorage()
    private val variableController = DivVariableController()

    private val localComponent = mockLocalComponent(
        reporter = reporter,
        stateStorage = storage,
        variableController = variableController,
    )

    @Test
    fun `resolves state by stateIdVariable`() {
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
        setContent { WithDivState(divState.value) { result = it } }

        assertEquals("second", result?.stateId)
    }

    @Test
    fun `fallback to defaultStateId when no variable`() {
        val divState = state(
            id = "menu",
            defaultStateId = constant("second"),
            states = listOf(
                state(stateId = "first"),
                state(stateId = "second"),
            )
        )

        var result by mutableStateOf<DivState.State?>(null)
        setContent { WithDivState(divState.value) { result = it } }

        assertEquals("second", result?.stateId)
    }

    @Test
    fun `fallback to first state when nothing specified`() {
        val divState = state(
            id = "menu",
            states = listOf(
                state(stateId = "first"),
                state(stateId = "second"),
            )
        )

        var result by mutableStateOf<DivState.State?>(null)
        setContent { WithDivState(divState.value) { result = it } }

        assertEquals("first", result?.stateId)
    }

    @Test
    fun `active div is centered and follows alignment expressions`() {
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

        val configuration = divConfiguration {
            reporter = this@DivStateViewTest.reporter
            variableController = this@DivStateViewTest.variableController
        }
        composeRule.setContent(
            configuration = configuration,
            data = data(divState),
        )

        composeRule.onNodeWithTag("content").assertPositionInRootIsEqualTo(40.dp, 40.dp)

        horizontalAlignment.set("start")
        verticalAlignment.set("top")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("content").assertPositionInRootIsEqualTo(0.dp, 0.dp)
    }

    @Test
    fun `active div with transition is centered and follows alignment expressions`() {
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

        val configuration = divConfiguration {
            reporter = this@DivStateViewTest.reporter
            variableController = this@DivStateViewTest.variableController
        }
        composeRule.setContent(
            configuration = configuration,
            data = data(divState),
        )

        composeRule.onNodeWithTag("content").assertPositionInRootIsEqualTo(40.dp, 40.dp)

        horizontalAlignment.set("start")
        verticalAlignment.set("top")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("content").assertPositionInRootIsEqualTo(0.dp, 0.dp)
    }

    @Test
    fun `variable change triggers state switch`() {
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
        setContent { WithDivState(divState.value) { result = it } }

        assertEquals("first", result?.stateId)

        stateVar.set("second")
        composeRule.waitForIdle()

        assertEquals("second", result?.stateId)
    }

    @Test
    fun `defaultStateId is not reactive`() {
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
        setContent { WithDivState(divState.value) { result = it } }

        assertEquals("first", result?.stateId)

        counterVar.set("second")
        composeRule.waitForIdle()

        assertEquals("first", result?.stateId)
    }

    @Test
    fun `reports error for unknown state id`() {
        reporter.failOnError = false
        variableController.declare(Variable.StringVariable("s", "missing"))

        val divState = state(
            id = "menu",
            stateIdVariable = "s",
            states = listOf(state(stateId = "first")),
        )

        var result by mutableStateOf<DivState.State?>(null)
        setContent { WithDivState(divState.value) { result = it } }

        assertEquals("State with id 'missing' not found", reporter.lastError)
        assertEquals("first", result?.stateId)
    }

    @Test
    fun `reports error for empty states array`() {
        reporter.failOnError = false

        val divState = state(id = "menu", stateIdVariable = "s", states = listOf())

        setContent { WithDivState(divState.value) { } }

        assertEquals("DivState has no states", reporter.lastError)
    }

    @Test
    fun `reports error when DivState id is missing`() {
        reporter.failOnError = false

        val divState = state(
            states = listOf(state(stateId = "first")),
        )

        setContent { WithDivState(divState.value) { } }

        assertEquals("DivState id is missing at path '0'", reporter.lastError)
    }

    @Test
    fun `reads active state from storage when id is set and no variable`() {
        storage.setActiveState(DivStatePath.parse("0/menu/second"))

        val divState = state(
            id = "menu",
            states = listOf(
                state(stateId = "first"),
                state(stateId = "second"),
            )
        )

        var result by mutableStateOf<DivState.State?>(null)
        setContent { WithDivState(divState.value) { result = it } }

        assertEquals("second", result?.stateId)
    }

    @Test
    fun `permanent state has priority over defaultStateId`() {
        val divState = state(
            id = "menu",
            defaultStateId = constant("first"),
            states = listOf(
                state(stateId = "first"),
                state(stateId = "second"),
            )
        )

        var result by mutableStateOf<DivState.State?>(null)
        setContent(localComponentWithPermanentState("0/menu/second")) {
            WithDivState(divState.value) { result = it }
        }

        assertEquals("second", result?.stateId)
    }

    @Test
    fun `permanent state is restored to stateIdVariable`() {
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

        val results = mutableListOf<String?>()
        setContent(localComponentWithPermanentState("0/menu/second")) {
            WithDivState(divState.value) { results += it?.stateId }
        }
        composeRule.waitForIdle()

        assertEquals(listOf("second"), results.distinct())
        assertEquals("second", stateVar.getValue())
    }

    @Test
    fun `stateIdVariable is not overridden after it took over the permanent state`() {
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
        setContent(localComponentWithPermanentState("0/menu/second")) {
            WithDivState(divState.value) { result = it }
        }
        composeRule.waitForIdle()

        stateVar.set("first")
        composeRule.waitForIdle()

        assertEquals("first", result?.stateId)
    }

    @Test
    fun `permanent state is not restored to stateIdVariable that has been changed`() {
        val stateVar = Variable.StringVariable("current_state", "first")
        variableController.declare(stateVar)
        stateVar.set("third")

        val divState = state(
            id = "menu",
            stateIdVariable = "current_state",
            states = listOf(
                state(stateId = "first"),
                state(stateId = "second"),
                state(stateId = "third"),
            )
        )

        val results = mutableListOf<String?>()
        setContent(localComponentWithPermanentState("0/menu/second")) {
            WithDivState(divState.value) { results += it?.stateId }
        }
        composeRule.waitForIdle()

        assertEquals(listOf("third"), results.distinct())
        assertEquals("third", stateVar.getValue())
    }

    @Test
    fun `stateIdVariable keeps its value when permanent state is not declared`() {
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
        setContent(localComponentWithPermanentState("0/menu/removed")) {
            WithDivState(divState.value) { result = it }
        }
        composeRule.waitForIdle()

        assertEquals("second", result?.stateId)
        assertEquals("second", stateVar.getValue())
    }

    @Test
    fun `fallback to defaultStateId when permanent state is not declared`() {
        val divState = state(
            id = "menu",
            defaultStateId = constant("second"),
            states = listOf(
                state(stateId = "first"),
                state(stateId = "second"),
            )
        )

        var result by mutableStateOf<DivState.State?>(null)
        setContent(localComponentWithPermanentState("0/menu/removed")) {
            WithDivState(divState.value) { result = it }
        }

        assertEquals("second", result?.stateId)
    }

    @Test
    fun `setActiveState triggers recomposition`() {
        val divState = state(
            id = "menu",
            states = listOf(
                state(stateId = "first"),
                state(stateId = "second"),
            )
        )

        var result by mutableStateOf<DivState.State?>(null)
        setContent { WithDivState(divState.value) { result = it } }

        assertEquals("first", result?.stateId)

        storage.setActiveState(DivStatePath.parse("0/menu/second"))
        composeRule.waitForIdle()

        assertEquals("second", result?.stateId)
    }

    @Test
    fun `setActiveState syncs bound stateIdVariable`() {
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

        setContent { WithDivState(divState.value) { } }

        storage.setActiveState(DivStatePath.parse("0/menu/second"))
        composeRule.waitForIdle()

        assertEquals("second", stateVar.getValue())
    }

    @Test
    fun `scoped action updates the visible state of its own repeated item`() {
        val item = state(
            id = "switch",
            defaultStateId = expression("@{it.getString('state')}"),
            states = listOf(
                state(stateId = "a", div = scopedCounter("a")),
                state(stateId = "b", div = scopedCounter("b")),
            ),
        )
        composeRule.setContent(
            configuration = divConfiguration { reporter = this@DivStateViewTest.reporter },
            data = data(container(itemBuilder = itemBuilder(
                data = jsonArray(jsonObject("state" to "a"), jsonObject("state" to "b")),
                prototypes = listOf(prototype(item)),
            ))),
        )

        composeRule.onNodeWithText("a:a").performClick()

        composeRule.onNodeWithText("a:after").assertExists()
        composeRule.onNodeWithText("b:b").assertTextEquals("b:b")
    }

    private fun scopedCounter(initial: String): Div = text(
        id = "target",
        text = expression("@{it.getString('state')}:@{counter}"),
        variables = listOf(variable("counter", initial)),
        action = action(scopeId = "target", typed = setVariableAction("counter", typedValue("after"))),
    )

    private fun localComponentWithPermanentState(path: String): DivLocalComponent {
        newStateStorage().setActiveState(DivStatePath.parse(path), temporary = false)
        return mockLocalComponent(
            reporter = reporter,
            stateStorage = newStateStorage(),
            variableController = variableController,
        )
    }

    private fun newStateStorage() = createStateStorage(
        data = cardData,
        permanentStateStorage = permanentStateStorage,
    )

    private fun setContent(
        localComponent: DivLocalComponent = this.localComponent,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            CompositionLocalProvider(LocalComponent provides localComponent) {
                WithRootStatePath(rootStateId = 0L) {
                    content()
                }
            }
        }
    }
}
