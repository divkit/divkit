package com.yandex.div.compose.timers

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivActionTimer
import com.yandex.div.model.DivTimer
import com.yandex.div.model.DivVariable
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.text
import com.yandex.div.test.model.timer
import com.yandex.div.test.model.timerAction
import com.yandex.div.test.model.variable
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivViewWithTimersTest : ComposeTestBase() {
    private val elapsedTime = Variable.IntegerVariable("counter", 0)

    private val variableController = DivVariableController().apply {
        declare(elapsedTime)
    }

    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = this@DivViewWithTimersTest.variableController
    }

    private val testScope = TestScope()

    private val debugConfiguration = DivDebugConfiguration(
        coroutineScope = testScope,
        timeSource = testScope.testScheduler.timeSource
    )

    @Test
    fun `start timer action starts timer`() = runComposeUiTest {
        setTimerContent(
            text(
                action = startTimerAction(),
                id = "start_button",
                text = "Start timer"
            ),
            timer = timer(
                duration = 1000,
                id = "timer1",
                valueVariable = "counter"
            )
        )

        onNodeWithTag("start_button").performClick()
        advanceTimeBy(500)

        assertEquals(0L, elapsedTime.getValue())

        advanceTimeBy(500)

        assertEquals(1000L, elapsedTime.getValue())
    }

    @Test
    fun `timer updates a card variable`() = runComposeUiTest {
        setTimerContent(
            text(
                action = startTimerAction(),
                id = "counter",
                text = expression("@{card_counter}"),
            ),
            timer = timer(
                id = "timer1",
                duration = 1000,
                valueVariable = "card_counter",
            ),
            variables = listOf(variable("card_counter", 0)),
        )

        onNodeWithTag("counter").performClick()
        advanceTimeBy(1000)

        onNodeWithTag("counter").assertTextEquals("1000")
    }

    @Test
    fun `timer is paused when view leaves composition`() = runComposeUiTest {
        val data = data(
            text(
                action = startTimerAction(),
                id = "start_button",
                text = "Start timer"
            ),
            timers = listOf(
                timer(
                    id = "timer1",
                    tickInterval = 1000,
                    valueVariable = "counter"
                )
            )
        )

        var isVisible by mutableStateOf(true)

        setContentWithDivContext(
            configuration = configuration,
            debugConfiguration = debugConfiguration
        ) {
            if (isVisible) {
                DivView(data = data)
            }
        }

        onNodeWithTag("start_button").performClick()
        advanceTimeBy(1500)

        assertEquals(1000L, elapsedTime.getValue())

        isVisible = false
        waitForIdle()

        assertEquals(1500L, elapsedTime.getValue())

        advanceTimeBy(1000)

        assertEquals(1500L, elapsedTime.getValue())
    }

    @Test
    fun `timer is resumed when view reenters composition`() = runComposeUiTest {
        val data = data(
            text(
                action = startTimerAction(),
                id = "start_button",
                text = "Start timer"
            ),
            timers = listOf(
                timer(
                    id = "timer1",
                    tickInterval = 1000,
                    valueVariable = "counter"
                )
            )
        )

        var isVisible by mutableStateOf(true)

        setContentWithDivContext(
            configuration = configuration,
            debugConfiguration = debugConfiguration
        ) {
            if (isVisible) {
                DivView(data = data)
            }
        }

        onNodeWithTag("start_button").performClick()
        advanceTimeBy(1500)
        isVisible = false
        waitForIdle()

        assertEquals(1500L, elapsedTime.getValue())

        isVisible = true
        waitForIdle()

        assertEquals(1500L, elapsedTime.getValue())

        advanceTimeBy(500)

        assertEquals(2000L, elapsedTime.getValue())
    }

    private fun ComposeUiTest.setTimerContent(
        content: Div,
        timer: DivTimer,
        variables: List<DivVariable>? = null,
    ) {
        setDivContent(
            configuration = configuration,
            data = data(content, timers = listOf(timer), variables = variables),
            debugConfiguration = debugConfiguration,
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun advanceTimeBy(duration: Long) {
        testScope.testScheduler.advanceTimeBy(duration)
        testScope.testScheduler.runCurrent()
    }
}

private fun startTimerAction(): DivAction {
    return action(
        typed = timerAction(id = "timer1", action = DivActionTimer.Action.START)
    )
}
