package com.yandex.div.compose.visibility

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.compose.setContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivActionTyped
import com.yandex.div.model.DivVariable
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.disappearAction
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.setVariableAction
import com.yandex.div.test.model.text
import com.yandex.div.test.model.typedValue
import com.yandex.div.test.model.visibilityAction
import com.yandex.div.test.model.visibilityExpression
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class DivViewWithVisibilityActionsTest {

    @get:Rule
    val rule = createComposeRule().apply {
        mainClock.autoAdvance = false
    }

    private val counter = Variable.IntegerVariable("counter", 0)
    private val enabled = Variable.BooleanVariable("enabled", true)
    private val visibility = Variable.StringVariable("visibility", "visible")
    private val viewHeight = Variable.IntegerVariable("view_height", 0)

    private val variableController = DivVariableController().apply {
        declare(counter, enabled, visibility, viewHeight)
    }

    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = this@DivViewWithVisibilityActionsTest.variableController
    }

    private val testScope = TestScope()

    private val debugConfiguration = DivDebugConfiguration(
        coroutineScope = testScope
    )

    @Test
    fun `visibility action is triggered after delay`() {
        setContent(
            text(
                id = "counter",
                text = expression("counter = @{counter}"),
                visibilityActions = listOf(
                    visibilityAction(delayMs = 500, typed = incrementCounterAction())
                )
            )
        )

        advanceTimeBy(250)

        assertEquals(0L, counter.getValue())

        advanceTimeBy(250)

        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `visibility action is triggered when visibility changes`() {
        setContent(
            text(
                id = "counter",
                text = expression("counter = @{counter}"),
                visibility = visibilityExpression("@{visibility}"),
                visibilityActions = listOf(
                    visibilityAction(delayMs = 500, limit = 0, typed = incrementCounterAction())
                )
            )
        )

        advanceTimeBy(500)

        assertEquals(1L, counter.getValue())

        hideCounter()
        showCounter()

        assertEquals(1L, counter.getValue())

        advanceTimeBy(500)

        assertEquals(2L, counter.getValue())
    }

    @Test
    fun `visibility action is cancelled when view disappears`() {
        setContent(
            text(
                id = "counter",
                text = expression("counter = @{counter}"),
                visibility = visibilityExpression("@{visibility}"),
                visibilityActions = listOf(
                    visibilityAction(delayMs = 500, typed = incrementCounterAction())
                )
            )
        )

        advanceTimeBy(400)

        hideCounter()
        showCounter()

        advanceTimeBy(250)

        assertEquals(0L, counter.getValue())

        advanceTimeBy(250)

        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `visibility action is not triggered when limit is reached`() {
        setContent(
            text(
                id = "counter",
                text = expression("counter = @{counter}"),
                visibility = visibilityExpression("@{visibility}"),
                visibilityActions = listOf(
                    visibilityAction(delayMs = 500, limit = 3, typed = incrementCounterAction())
                )
            )
        )

        repeat(5) {
            assertEquals(min(it, 3).toLong(), counter.getValue())
            hideCounter()
            showCounter()
            advanceTimeBy(500)
        }
    }

    @Test
    fun `visibility action is triggered every time if limit is 0`() {
        setContent(
            text(
                id = "counter",
                text = expression("counter = @{counter}"),
                visibility = visibilityExpression("@{visibility}"),
                visibilityActions = listOf(
                    visibilityAction(delayMs = 500, limit = 0, typed = incrementCounterAction())
                )
            )
        )

        repeat(5) {
            assertEquals(it.toLong(), counter.getValue())
            hideCounter()
            showCounter()
            advanceTimeBy(500)
        }
    }

    @Test
    fun `disappear action is triggered when visibility changes`() {
        setContent(
            text(
                id = "counter",
                text = expression("counter = @{counter}"),
                visibility = visibilityExpression("@{visibility}"),
                disappearActions = listOf(
                    disappearAction(delayMs = 500, typed = incrementCounterAction())
                )
            )
        )

        advanceTimeBy(500)

        hideCounter()

        assertEquals(0L, counter.getValue())

        advanceTimeBy(500)

        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `disappear action is not triggered when limit is reached`() {
        setContent(
            text(
                id = "counter",
                text = expression("counter = @{counter}"),
                visibility = visibilityExpression("@{visibility}"),
                disappearActions = listOf(
                    disappearAction(delayMs = 500, limit = 3, typed = incrementCounterAction())
                )
            )
        )

        repeat(5) {
            rule.onNodeWithTag("counter").assertTextEquals("counter = ${min(it, 3)}")
            hideCounter()
            advanceTimeBy(500)
            showCounter()
        }
    }

    @Test
    fun `disappear action is triggered every time when limit is 0`() {
        setContent(
            text(
                id = "counter",
                text = expression("counter = @{counter}"),
                visibility = visibilityExpression("@{visibility}"),
                disappearActions = listOf(
                    disappearAction(delayMs = 500, limit = 0, typed = incrementCounterAction())
                )
            )
        )

        repeat(5) {
            rule.onNodeWithTag("counter").assertTextEquals("counter = $it")
            hideCounter()
            advanceTimeBy(500)
            showCounter()
        }
    }

    @Test
    fun `disappear action is cancelled when view becomes visible`() {
        setContent(
            text(
                id = "counter",
                text = expression("counter = @{counter}"),
                visibility = visibilityExpression("@{visibility}"),
                disappearActions = listOf(
                    disappearAction(delayMs = 500, typed = incrementCounterAction())
                )
            )
        )

        hideCounter()

        advanceTimeBy(400)

        showCounter()
        hideCounter()

        advanceTimeBy(250)

        assertEquals(0L, counter.getValue())

        advanceTimeBy(250)

        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `visibility action with percentage is not triggered when view appears below threshold`() {
        setContent(
            container(
                id = "viewport",
                height = fixed(
                    value = constant(100),
                ),
                items = listOf(
                    text(
                        id = "counter",
                        text = expression("counter = @{counter}"),
                        height = fixed(
                            value = constant(200),
                        ),
                        visibilityActions = listOf(
                            visibilityAction(
                                delayMs = 500,
                                percentage = 50,
                                typed = incrementCounterAction()
                            )
                        )
                    )
                )
            )
        )

        advanceTimeBy(500)

        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `visibility action with percentage is triggered when view crosses threshold`() {
        viewHeight.set(200)

        setContent(
            container(
                id = "viewport",
                height = fixed(
                    value = constant(100),
                ),
                items = listOf(
                    text(
                        id = "counter",
                        text = expression("counter = @{counter}"),
                        height = fixed(
                            value = intExpression("@{view_height}"),
                        ),
                        visibilityActions = listOf(
                            visibilityAction(
                                delayMs = 500,
                                percentage = 60,
                                limit = 0,
                                typed = incrementCounterAction()
                            )
                        )
                    )
                )
            )
        )

        advanceTimeBy(500)
        assertEquals(0L, counter.getValue())

        updateHeight(70)

        advanceTimeBy(500)
        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `visibility action with percentage is cancelled when view drops below threshold`() {
        viewHeight.set(100)

        setContent(
            container(
                id = "viewport",
                height = fixed(
                    value = constant(100),
                ),
                items = listOf(
                    text(
                        id = "counter",
                        text = expression("counter = @{counter}"),
                        height = fixed(
                            value = intExpression("@{view_height}"),
                        ),
                        visibilityActions = listOf(
                            visibilityAction(
                                delayMs = 500,
                                percentage = 60,
                                typed = incrementCounterAction()
                            )
                        )
                    )
                )
            )
        )

        advanceTimeBy(300)

        updateHeight(200)

        advanceTimeBy(200)
        assertEquals(0L, counter.getValue())

        updateHeight(100)

        advanceTimeBy(500)
        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `disappear action with percentage is not triggered when view stays above threshold`() {
        setContent(
            container(
                id = "viewport",
                height = fixed(
                    value = constant(100),
                ),
                items = listOf(
                    text(
                        id = "counter",
                        text = expression("counter = @{counter}"),
                        height = fixed(
                            value = constant(200),
                        ),
                        disappearActions = listOf(
                            disappearAction(
                                delayMs = 500,
                                percentage = 40,
                                typed = incrementCounterAction()
                            )
                        )
                    )
                )
            )
        )

        advanceTimeBy(500)
        assertEquals(0L, counter.getValue())
    }

    @Test
    fun `disappear action with percentage is triggered when view crosses threshold`() {
        viewHeight.set(100)

        setContent(
            container(
                id = "viewport",
                height = fixed(
                    value = constant(100),
                ),
                items = listOf(
                    text(
                        id = "counter",
                        text = expression("counter = @{counter}"),
                        height = fixed(
                            value = intExpression("@{view_height}"),
                        ),
                        disappearActions = listOf(
                            disappearAction(
                                delayMs = 500,
                                percentage = 40,
                                limit = 0,
                                typed = incrementCounterAction()
                            )
                        )
                    )
                )
            )
        )

        advanceTimeBy(500)
        assertEquals(0L, counter.getValue())

        updateHeight(300)

        advanceTimeBy(500)
        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `disappear action with percentage is cancelled when view goes back above threshold`() {
        viewHeight.set(100)

        setContent(
            container(
                id = "viewport",
                height = fixed(
                    value = constant(100),
                ),
                items = listOf(
                    text(
                        id = "counter",
                        text = expression("counter = @{counter}"),
                        height = fixed(
                            value = intExpression("@{view_height}"),
                        ),
                        disappearActions = listOf(
                            disappearAction(
                                delayMs = 500,
                                percentage = 51,
                                typed = incrementCounterAction()
                            )
                        )
                    )
                )
            )
        )

        updateHeight(200)

        advanceTimeBy(300)

        updateHeight(100)

        advanceTimeBy(200)
        assertEquals(0L, counter.getValue())

        updateHeight(200)

        advanceTimeBy(500)
        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `visibility action of an element in an invisible container is triggered when the container is shown`() {
        visibility.set("invisible")
        setContent(
            container(
                visibility = visibilityExpression("@{visibility}"),
                items = listOf(
                    text(
                        id = "counter",
                        text = expression("counter = @{counter}"),
                        visibilityActions = listOf(
                            visibilityAction(delayMs = 500, typed = incrementCounterAction())
                        )
                    )
                )
            )
        )

        advanceTimeBy(500)

        assertEquals(0L, counter.getValue())

        setContainerVisibility("visible")
        advanceTimeBy(500)

        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `disappear action of an element is triggered when its container becomes invisible`() {
        setContent(
            container(
                visibility = visibilityExpression("@{visibility}"),
                items = listOf(
                    text(
                        id = "counter",
                        text = expression("counter = @{counter}"),
                        disappearActions = listOf(
                            disappearAction(delayMs = 500, typed = incrementCounterAction())
                        )
                    )
                )
            )
        )

        advanceTimeBy(500)
        setContainerVisibility("invisible")

        assertEquals(0L, counter.getValue())

        advanceTimeBy(500)

        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `visibility action that becomes enabled is triggered when another one of a visible element is disabled`() {
        setContent(
            text(
                id = "counter",
                text = expression("counter = @{counter}"),
                visibilityActions = listOf(
                    visibilityAction(delayMs = 500, typed = incrementCounterAction())
                        .copy(isEnabled = booleanExpression("@{enabled}")),
                    visibilityAction(delayMs = 500, typed = incrementCounterAction(by = 10))
                        .copy(isEnabled = booleanExpression("@{!enabled}"))
                )
            )
        )

        advanceTimeBy(500)

        assertEquals(1L, counter.getValue())

        setEnabled(false)
        advanceTimeBy(500)

        assertEquals(11L, counter.getValue())
    }

    @Test
    fun `disabling disappear action of a visible element does not spend its limit`() {
        setContent(textWithSwitchableDisappearAction())

        advanceTimeBy(500)
        setEnabled(false)
        advanceTimeBy(500)

        assertEquals(0L, counter.getValue())

        setEnabled(true)
        hideCounter()
        advanceTimeBy(500)

        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `disappear action disabled before its delay ends does not spend its limit`() {
        setContent(textWithSwitchableDisappearAction())

        advanceTimeBy(500)
        hideCounter()
        setEnabled(false)
        advanceTimeBy(500)

        assertEquals(0L, counter.getValue())

        setEnabled(true)
        showCounter()
        hideCounter()
        advanceTimeBy(500)

        assertEquals(1L, counter.getValue())
    }

    private fun textWithSwitchableDisappearAction(): Div {
        return text(
            id = "counter",
            text = expression("counter = @{counter}"),
            visibility = visibilityExpression("@{visibility}"),
            disappearActions = listOf(
                disappearAction(delayMs = 500, typed = incrementCounterAction())
                    .copy(isEnabled = booleanExpression("@{enabled}"))
            )
        )
    }

    private fun setContent(
        content: Div,
        variables: List<DivVariable>? = null
    ) {
        rule.setContent(
            configuration = configuration,
            debugConfiguration = debugConfiguration,
            data = data(content, variables = variables)
        )
    }

    private fun showCounter() {
        withAutoAdvance {
            visibility.set("visible")
            rule.onNodeWithTag("counter").assertIsDisplayed()
        }
    }

    private fun hideCounter() {
        withAutoAdvance {
            visibility.set("gone")
            rule.onNodeWithTag("counter").assertDoesNotExist()
        }
    }

    // An invisible container keeps its items laid out, so the counter stays in the tree.
    private fun setContainerVisibility(value: String) {
        withAutoAdvance {
            visibility.set(value)
            rule.onNodeWithTag("counter").assertExists()
        }
    }

    private fun setEnabled(value: Boolean) {
        withAutoAdvance {
            enabled.set(value)
            rule.waitForIdle()
        }
    }

    private fun updateHeight(height: Int) {
        withAutoAdvance {
            viewHeight.set(height.toLong())
            rule.onNodeWithTag("counter").assertIsDisplayed()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun advanceTimeBy(duration: Long) {
        testScope.testScheduler.advanceTimeBy(duration)
        testScope.testScheduler.runCurrent()
        rule.mainClock.advanceTimeBy(duration)
        rule.mainClock.advanceTimeByFrame()
    }

    private fun withAutoAdvance(block: () -> Unit) {
        rule.mainClock.autoAdvance = true
        block()
        rule.mainClock.autoAdvance = false
    }
}

private fun incrementCounterAction(by: Int = 1): DivActionTyped {
    return setVariableAction("counter", typedValue(intExpression("@{counter + $by}")))
}
