package com.yandex.div.compose.actions

import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.actionData
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.getViewContext
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.model.DivActionTimer
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.data
import com.yandex.div.test.model.timer
import com.yandex.div.test.model.timerAction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class TimerActionHandlerTest : ActionHandlerTestBase() {
    private val testScope = TestScope()
    private val elapsedTime = Variable.IntegerVariable("elapsed", 0)
    private val externalActionHandler = TestExternalActionHandler()

    private val timer = timer(
        id = "timer1",
        duration = 1000,
        valueVariable = "elapsed",
        endActions = listOf(action(url = "action://end")),
    )

    private val viewContext = createDivContext(
        configuration = divConfiguration {
            actionHandler = externalActionHandler
            reporter = this@TimerActionHandlerTest.reporter
            variableController = DivVariableController().apply { declare(elapsedTime) }
        },
        debugConfiguration = DivDebugConfiguration(
            coroutineScope = testScope,
            timeSource = testScope.testScheduler.timeSource,
        ),
    ).getViewContext(data(states = emptyList(), timers = listOf(timer)))

    private val timerStorage = viewContext.component.timerStorage.apply { isEnabled = true }

    override val root = viewContext.rootLocalComponent

    @Test
    fun `start action starts timer`() {
        handle(action(typed = timerAction(id = "timer1", action = DivActionTimer.Action.START)))

        advanceTimeBy(1000)

        assertEquals(1000L, elapsedTime.getValue())
    }

    @Test
    fun `stop action stops timer`() {
        timerStorage.start("timer1")

        handle(action(typed = timerAction(id = "timer1", action = DivActionTimer.Action.STOP)))

        assertEquals(
            actionData(source = DivActionSource.TIMER, url = "action://end"),
            externalActionHandler.handledAction,
        )
    }

    @Test
    fun `pause action pauses timer`() {
        timerStorage.start("timer1")
        advanceTimeBy(500)

        handle(action(typed = timerAction(id = "timer1", action = DivActionTimer.Action.PAUSE)))
        advanceTimeBy(1000)

        assertEquals(500L, elapsedTime.getValue())
    }

    @Test
    fun `resume action resumes timer`() {
        timerStorage.start("timer1")
        advanceTimeBy(500)
        timerStorage.pause("timer1")

        handle(action(typed = timerAction(id = "timer1", action = DivActionTimer.Action.RESUME)))
        advanceTimeBy(500)

        assertEquals(1000L, elapsedTime.getValue())
    }

    @Test
    fun `start div-action starts timer`() {
        handle(action(url = "div-action://timer?id=timer1&action=start"))

        advanceTimeBy(1000)

        assertEquals(1000L, elapsedTime.getValue())
    }

    @Test
    fun `error is reported for invalid div-action`() {
        reporter.failOnError = false

        handle(action(url = "div-action://timer?id=timer1&action=invalid"))

        assertEquals("Invalid timer action: invalid", reporter.lastError)
    }

    private fun advanceTimeBy(duration: Long) {
        testScope.testScheduler.advanceTimeBy(duration)
        testScope.testScheduler.runCurrent()
    }
}
