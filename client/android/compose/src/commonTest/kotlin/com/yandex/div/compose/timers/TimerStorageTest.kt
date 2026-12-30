package com.yandex.div.compose.timers

import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actionData
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.getViewContext
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.model.DivTimer
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.data
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.timer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class TimerStorageTest : ComposeTestBase() {
    private val reporter = TestReporter()
    private val actionHandler = TestExternalActionHandler()
    private val testScope = TestScope()
    private val elapsedTime = Variable.IntegerVariable("counter", 0)
    private val variableController = DivVariableController().apply { declare(elapsedTime) }

    private val divContext = createDivContext(
        configuration = divConfiguration {
            actionHandler = this@TimerStorageTest.actionHandler
            reporter = this@TimerStorageTest.reporter
            variableController = this@TimerStorageTest.variableController
        },
        debugConfiguration = DivDebugConfiguration(
            coroutineScope = testScope,
            timeSource = testScope.testScheduler.timeSource,
        ),
    )

    @Test
    fun `constructor reports an error when adding timers with non unique ids`() {
        reporter.failOnError = false

        createStorage(timer(id = "timer1"), timer(id = "timer1"))

        assertEquals("Timer with the same id is already exist: timer1", reporter.lastError)
    }

    @Test
    fun `constructor reports an error when adding timers with unknown variable`() {
        reporter.failOnError = false

        createStorage(timer(id = "timer1", valueVariable = "unknown"))

        assertEquals("Timer variable is not declared: unknown", reporter.lastError)
    }

    @Test
    fun `constructor reports an error when adding timers with invalid variable`() {
        reporter.failOnError = false

        variableController.putOrUpdate(
            Variable.StringVariable(name = "string_var", defaultValue = "value")
        )

        createStorage(timer(id = "timer1", valueVariable = "string_var"))

        assertEquals("Timer variable must be an integer variable: string_var", reporter.lastError)
    }

    @Test
    fun `start reports an error if timer with the given id not found`() {
        reporter.failOnError = false

        val timerStorage = createStorage(timer(id = "timer1"))

        timerStorage.start("unknown")

        assertEquals("Timer does not exist: unknown", reporter.lastError)
    }

    @Test
    fun `start reports an error if timer is paused`() {
        val timerStorage = createStorage(
            timer(
                duration = 5000,
                id = "timer1"
            )
        )

        timerStorage.start("timer1")
        timerStorage.pause("timer1")

        reporter.failOnError = false
        timerStorage.start("timer1")

        assertEquals("Timer is already started: timer1", reporter.lastError)
    }

    @Test
    fun `start is ignored if isEnabled=false`() {
        val timerStorage = createStorage(
            timer(
                duration = 1000,
                endActions = listOf(action(url = "action://end")),
                id = "timer1",
                valueVariable = "counter"
            )
        )

        timerStorage.isEnabled = false
        timerStorage.start("timer1")
        advanceTimeBy(1000)

        assertEquals(0L, elapsedTime.getValue())
        assertActions()
    }

    @Test
    fun `isEnabled=false pauses timer`() {
        val timerStorage = createStorage(
            timer(
                duration = 1000,
                endActions = listOf(action(url = "action://end")),
                id = "timer1",
                valueVariable = "counter"
            )
        )

        timerStorage.start("timer1")
        advanceTimeBy(500)
        timerStorage.isEnabled = false
        advanceTimeBy(500)

        assertEquals(500L, elapsedTime.getValue())
        assertActions()
    }

    @Test
    fun `isEnabled=true resumes timer`() {
        val timerStorage = createStorage(
            timer(
                duration = 1000,
                endActions = listOf(action(url = "action://end")),
                id = "timer1",
                valueVariable = "counter"
            )
        )

        timerStorage.start("timer1")
        advanceTimeBy(500)
        timerStorage.isEnabled = false
        advanceTimeBy(500)
        timerStorage.isEnabled = true

        assertEquals(500L, elapsedTime.getValue())
        assertActions()

        advanceTimeBy(500)

        assertEquals(1000L, elapsedTime.getValue())
        assertActions("action://end")
    }

    @Test
    fun `endActions are triggered after duration`() {
        val timerStorage = createStorage(
            timer(
                duration = 1000,
                endActions = listOf(action(url = "action://end")),
                id = "timer1"
            )
        )

        timerStorage.start("timer1")
        advanceTimeBy(500)

        assertActions()

        advanceTimeBy(500)

        assertActions("action://end")

        advanceTimeBy(1000)

        assertActions()
    }

    @Test
    fun `both endActions and tickActions are triggered after duration`() {
        val timerStorage = createStorage(
            timer(
                duration = 1000,
                endActions = listOf(action(url = "action://end")),
                id = "timer1",
                tickActions = listOf(action(url = "action://tick")),
                tickInterval = 1000
            )
        )

        timerStorage.start("timer1")
        advanceTimeBy(1000)

        assertActions("action://tick", "action://end")
    }

    @Test
    fun `stop triggers endActions`() {
        val timerStorage = createStorage(
            timer(
                duration = 1000,
                id = "timer1",
                endActions = listOf(action(url = "action://tick"))
            )
        )

        timerStorage.start("timer1")
        advanceTimeBy(500)

        assertActions()

        timerStorage.stop("timer1")

        assertActions("action://tick")
    }

    @Test
    fun `stop triggers endActions if timer is paused`() {
        val timerStorage = createStorage(
            timer(
                duration = 1000,
                id = "timer1",
                endActions = listOf(action(url = "action://tick"))
            )
        )

        timerStorage.start("timer1")
        advanceTimeBy(500)
        timerStorage.pause("timer1")

        assertActions()

        timerStorage.stop("timer1")

        assertActions("action://tick")
    }

    @Test
    fun `tickActions are triggered after each interval for infinite timer`() {
        val timerStorage = createStorage(
            timer(
                id = "timer1",
                tickActions = listOf(action(url = "action://tick")),
                tickInterval = 1000
            )
        )

        timerStorage.start("timer1")

        assertActions()

        repeat(10) {
            advanceTimeBy(1000)
            assertActions("action://tick")
        }
    }

    @Test
    fun `tickActions are not triggered for the last diminished tick`() {
        val timerStorage = createStorage(
            timer(
                duration = 1500,
                endActions = listOf(action(url = "action://end")),
                id = "timer1",
                tickActions = listOf(action(url = "action://tick")),
                tickInterval = 1000
            )
        )

        timerStorage.start("timer1")
        advanceTimeBy(1000)

        assertActions("action://tick")

        advanceTimeBy(1000)

        assertActions("action://end")
    }

    @Test
    fun `tickActions does not trigger after duration`() {
        val timerStorage = createStorage(
            timer(
                duration = 5000,
                id = "timer1",
                tickActions = listOf(action(url = "action://tick")),
                tickInterval = 1000
            )
        )

        timerStorage.start("timer1")

        assertActions()

        repeat(5) {
            advanceTimeBy(1000)
            assertActions("action://tick")
        }

        repeat(5) {
            advanceTimeBy(1000)
            assertActions()
        }
    }

    @Test
    fun `start restarts timer after stop`() {
        val timerStorage = createStorage(
            timer(
                id = "timer1",
                tickInterval = 1000,
                valueVariable = "counter"
            )
        )

        timerStorage.start("timer1")
        advanceTimeBy(1500)
        timerStorage.stop("timer1")

        assertEquals(1000L, elapsedTime.getValue())

        timerStorage.start("timer1")

        assertEquals(0L, elapsedTime.getValue())

        advanceTimeBy(500)

        assertEquals(0L, elapsedTime.getValue())

        advanceTimeBy(500)

        assertEquals(1000L, elapsedTime.getValue())
    }

    @Test
    fun `start restarts timer after cancel`() {
        val timerStorage = createStorage(
            timer(
                duration = 1000,
                id = "timer1",
                endActions = listOf(action(url = "action://end")),
                valueVariable = "counter"
            )
        )

        timerStorage.start("timer1")
        advanceTimeBy(500)
        timerStorage.cancel("timer1")
        advanceTimeBy(500)

        assertEquals(0L, elapsedTime.getValue())
        assertActions()

        timerStorage.start("timer1")
        advanceTimeBy(500)

        assertEquals(0L, elapsedTime.getValue())
        assertActions()

        advanceTimeBy(500)

        assertEquals(1000L, elapsedTime.getValue())
        assertActions("action://end")
    }

    @Test
    fun `reset restarts timer`() {
        val timerStorage = createStorage(
            timer(
                duration = 1000,
                id = "timer1",
                endActions = listOf(action(url = "action://end")),
                valueVariable = "counter"
            )
        )

        timerStorage.start("timer1")
        advanceTimeBy(500)
        timerStorage.reset("timer1")
        advanceTimeBy(500)

        assertEquals(0L, elapsedTime.getValue())
        assertActions()

        advanceTimeBy(500)

        assertEquals(1000L, elapsedTime.getValue())
        assertActions("action://end")
    }

    @Test
    fun `resume does not reset timer duration`() {
        val timerStorage = createStorage(
            timer(
                id = "timer1",
                tickActions = listOf(action(url = "action://tick")),
                tickInterval = 1000
            )
        )

        timerStorage.start("timer1")
        advanceTimeBy(500)
        timerStorage.pause("timer1")
        advanceTimeBy(500)

        assertActions()

        timerStorage.resume("timer1")

        assertActions()

        advanceTimeBy(500)

        assertActions("action://tick")
    }

    @Test
    fun `variable is updated every tick`() {
        val timerStorage = createStorage(
            timer(
                id = "timer1",
                tickInterval = 1000,
                valueVariable = "counter"
            )
        )

        timerStorage.start("timer1")
        advanceTimeBy(500)

        assertEquals(0L, elapsedTime.getValue())

        advanceTimeBy(500)

        repeat(10) {
            assertEquals((it + 1L) * 1000, elapsedTime.getValue())
            advanceTimeBy(1000)
        }
    }

    @Test
    fun `variable is updated after duration`() {
        val timerStorage = createStorage(
            timer(
                duration = 5000,
                id = "timer1",
                valueVariable = "counter"
            )
        )

        timerStorage.start("timer1")
        advanceTimeBy(2500)

        assertEquals(0L, elapsedTime.getValue())

        advanceTimeBy(2500)

        assertEquals(5000L, elapsedTime.getValue())
    }

    @Test
    fun `stop does not update variable`() {
        val timerStorage = createStorage(
            timer(
                id = "timer1",
                tickInterval = 1000,
                valueVariable = "counter"
            )
        )

        timerStorage.start("timer1")
        advanceTimeBy(2500)

        assertEquals(2000L, elapsedTime.getValue())

        timerStorage.stop("timer1")

        assertEquals(2000L, elapsedTime.getValue())
    }

    @Test
    fun `pause updates variable with current value`() {
        val timerStorage = createStorage(
            timer(
                duration = 5000,
                id = "timer1",
                valueVariable = "counter"
            )
        )

        timerStorage.start("timer1")
        advanceTimeBy(2500)

        assertEquals(0L, elapsedTime.getValue())

        timerStorage.pause("timer1")

        assertEquals(2500L, elapsedTime.getValue())
    }

    @Test
    fun `cancel cancels started timer`() {
        val timerStorage = createStorage(
            timer(
                id = "timer1",
                tickInterval = 1000,
                valueVariable = "counter"
            )
        )

        timerStorage.start("timer1")
        advanceTimeBy(2000)

        assertEquals(2000L, elapsedTime.getValue())

        timerStorage.cancel("timer1")

        assertEquals(2000L, elapsedTime.getValue())

        advanceTimeBy(1000)

        assertEquals(2000L, elapsedTime.getValue())
    }

    @Test
    fun `cancel cancels paused timer`() {
        val timerStorage = createStorage(
            timer(
                id = "timer1",
                tickInterval = 1000,
                valueVariable = "counter"
            )
        )

        timerStorage.start("timer1")
        advanceTimeBy(2000)
        timerStorage.pause("timer1")
        timerStorage.cancel("timer1")

        assertEquals(2000L, elapsedTime.getValue())

        timerStorage.start("timer1")

        assertEquals(0L, elapsedTime.getValue())

        advanceTimeBy(1000)

        assertEquals(1000L, elapsedTime.getValue())
    }

    @Test
    fun `updated duration is applied after reset`() {
        val duration = Variable.IntegerVariable("duration", 5000)
        variableController.putOrUpdate(duration)

        val timerStorage = createStorage(
            timer(
                duration = intExpression("@{duration}"),
                id = "timer1",
                valueVariable = "counter"
            )
        )

        timerStorage.start("timer1")
        duration.set(4000)
        advanceTimeBy(5000)

        assertEquals(5000L, elapsedTime.getValue())

        timerStorage.reset("timer1")
        advanceTimeBy(5000)

        assertEquals(4000L, elapsedTime.getValue())
    }

    @Test
    fun `updated tickInterval is applied after reset`() {
        val tickInterval = Variable.IntegerVariable("tick_interval", 1000)
        variableController.putOrUpdate(tickInterval)

        val timerStorage = createStorage(
            timer(
                id = "timer1",
                tickInterval = intExpression("@{tick_interval}"),
                valueVariable = "counter"
            )
        )

        timerStorage.start("timer1")
        tickInterval.set(500)
        advanceTimeBy(500)

        assertEquals(0L, elapsedTime.getValue())

        advanceTimeBy(500)

        assertEquals(1000L, elapsedTime.getValue())

        timerStorage.reset("timer1")
        advanceTimeBy(500)

        assertEquals(500L, elapsedTime.getValue())
    }

    private fun createStorage(vararg timers: DivTimer): TimerStorage {
        val card = data(states = emptyList(), timers = timers.asList())
        val storage = divContext.getViewContext(card).component.timerStorage
        storage.isEnabled = true
        return storage
    }

    private fun advanceTimeBy(duration: Long) {
        testScope.testScheduler.advanceTimeBy(duration)
        testScope.testScheduler.runCurrent()
    }

    private fun assertActions(vararg urls: String) {
        val expected = urls.map { actionData(source = DivActionSource.TIMER, url = it) }
        assertEquals(expected, actionHandler.handledActions)
        actionHandler.reset()
    }
}
