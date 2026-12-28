package com.yandex.div.compose.visibility

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivActionTyped
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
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
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivViewWithVisibilityActionsTest : ComposeTestBase() {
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
    fun `visibility action is triggered after delay`() = runComposeUiTest {
        setVisibilityContent(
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
    fun `visibility action is triggered when visibility changes`() = runComposeUiTest {
        setVisibilityContent(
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
    fun `visibility action is cancelled when view disappears`() = runComposeUiTest {
        setVisibilityContent(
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
    fun `visibility action is not triggered when limit is reached`() = runComposeUiTest {
        setVisibilityContent(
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
    fun `visibility action is triggered every time if limit is 0`() = runComposeUiTest {
        setVisibilityContent(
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
    fun `disappear action is triggered when visibility changes`() = runComposeUiTest {
        setVisibilityContent(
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
    fun `disappear action is not triggered when limit is reached`() = runComposeUiTest {
        setVisibilityContent(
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
            onNodeWithTag("counter").assertTextEquals("counter = ${min(it, 3)}")
            hideCounter()
            advanceTimeBy(500)
            showCounter()
        }
    }

    @Test
    fun `disappear action is triggered every time when limit is 0`() = runComposeUiTest {
        setVisibilityContent(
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
            onNodeWithTag("counter").assertTextEquals("counter = $it")
            hideCounter()
            advanceTimeBy(500)
            showCounter()
        }
    }

    @Test
    fun `disappear action is cancelled when view becomes visible`() = runComposeUiTest {
        setVisibilityContent(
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
    fun `visibility action with percentage is not triggered when view appears below threshold`() =
        runComposeUiTest {
            setVisibilityContent(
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
    fun `visibility action with percentage is triggered when view crosses threshold`() =
        runComposeUiTest {
            viewHeight.set(200)

            setVisibilityContent(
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
    fun `visibility action with percentage is cancelled when view drops below threshold`() =
        runComposeUiTest {
            viewHeight.set(100)

            setVisibilityContent(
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
    fun `disappear action with percentage is not triggered when view stays above threshold`() =
        runComposeUiTest {
            setVisibilityContent(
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
    fun `disappear action with percentage is triggered when view crosses threshold`() =
        runComposeUiTest {
            viewHeight.set(100)

            setVisibilityContent(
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
    fun `disappear action with percentage is cancelled when view goes back above threshold`() =
        runComposeUiTest {
            viewHeight.set(100)

            setVisibilityContent(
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
    fun `visibility action of an element in an invisible container is triggered when the container is shown`() =
        runComposeUiTest {
            visibility.set("invisible")
            setVisibilityContent(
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
    fun `disappear action of an element is triggered when its container becomes invisible`() =
        runComposeUiTest {
            setVisibilityContent(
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
    fun `visibility action that becomes enabled is triggered when another one of a visible element is disabled`() =
        runComposeUiTest {
            setVisibilityContent(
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
    fun `disabling disappear action of a visible element does not spend its limit`() =
        runComposeUiTest {
            setVisibilityContent(textWithSwitchableDisappearAction())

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
    fun `disappear action disabled before its delay ends does not spend its limit`() =
        runComposeUiTest {
            setVisibilityContent(textWithSwitchableDisappearAction())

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

    private fun ComposeUiTest.setVisibilityContent(content: Div) {
        mainClock.autoAdvance = false
        setDivContent(
            configuration = configuration,
            content = content,
            debugConfiguration = debugConfiguration,
        )
    }

    private fun ComposeUiTest.showCounter() {
        withAutoAdvance {
            visibility.set("visible")
            onNodeWithTag("counter").assertIsDisplayed()
        }
    }

    private fun ComposeUiTest.hideCounter() {
        withAutoAdvance {
            visibility.set("gone")
            onNodeWithTag("counter").assertDoesNotExist()
        }
    }

    // An invisible container keeps its items laid out, so the counter stays in the tree.
    private fun ComposeUiTest.setContainerVisibility(value: String) {
        withAutoAdvance {
            visibility.set(value)
            onNodeWithTag("counter").assertExists()
        }
    }

    private fun ComposeUiTest.setEnabled(value: Boolean) {
        withAutoAdvance {
            enabled.set(value)
            waitForIdle()
        }
    }

    private fun ComposeUiTest.updateHeight(height: Int) {
        withAutoAdvance {
            viewHeight.set(height.toLong())
            onNodeWithTag("counter").assertIsDisplayed()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun ComposeUiTest.advanceTimeBy(duration: Long) {
        testScope.testScheduler.advanceTimeBy(duration)
        testScope.testScheduler.runCurrent()
        mainClock.advanceTimeBy(duration)
        mainClock.advanceTimeByFrame()
    }

    private fun ComposeUiTest.withAutoAdvance(block: () -> Unit) {
        val previous = mainClock.autoAdvance
        mainClock.autoAdvance = true
        try {
            block()
        } finally {
            mainClock.autoAdvance = previous
        }
    }
}

private fun incrementCounterAction(by: Int = 1): DivActionTyped {
    return setVariableAction("counter", typedValue(intExpression("@{counter + $by}")))
}
