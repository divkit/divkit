package com.yandex.div.compose.visibility

import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actionData
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.actions.DivActionSource.DISAPPEAR
import com.yandex.div.compose.actions.DivActionSource.VISIBILITY
import com.yandex.div.compose.createLocalComponent
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.disappearAction
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.visibilityAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class VisibilityActionTrackerTest : ComposeTestBase() {
    private val externalActionHandler = TestExternalActionHandler()
    private val testScope = TestScope()

    private val root = createLocalComponent {
        actionHandler = externalActionHandler
        reporter = TestReporter()
    }

    private val actionHandlingContext = root.actionHandlingContext

    private val tracker = VisibilityActionTracker(
        actionHandler = root.actionHandler,
        mainCoroutineScope = testScope,
    )

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher(testScope.testScheduler))
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `onVisibilityChanged triggers visibility action after delay`() = testScope.runTest {
        val action = visibilityAction(delayMs = 500)

        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
        wait(300)

        verifyNoActionsHandled()

        wait(200)

        verifyHandled(VISIBILITY)
    }

    @Test
    fun `short appearance queues one zero duration action`() = testScope.runTest {
        val action = visibilityAction(delayMs = 0, limit = 0)

        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = false)
        verifyNoActionsHandled()

        runCurrent()

        verifyHandled(VISIBILITY)
    }

    @Test
    fun `onVisibilityChanged does not trigger visibility action when limit is reached`() = testScope.runTest {
        val action = visibilityAction(delayMs = 100, limit = 3)

        repeat(5) {
            tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
            wait(100)
        }

        verifyHandled(VISIBILITY, times = 3)
    }

    @Test
    fun `onVisibilityChanged triggers visibility action every time if limit is zero`() = testScope.runTest {
        val action = visibilityAction(delayMs = 100, limit = 0)

        repeat(5) {
            tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
            wait(100)
        }

        verifyHandled(VISIBILITY, times = 5)
        assertTrue(actionHandlingContext.sightActionCounts.isEmpty())
    }

    @Test
    fun `onVisibilityChanged schedules multiple visibility actions`() = testScope.runTest {
        val action1 = visibilityAction(delayMs = 250, id = "action1")
        val action2 = visibilityAction(delayMs = 500, id = "action2")

        tracker.onVisibilityChanged(actionHandlingContext, action1, isVisible = true)
        tracker.onVisibilityChanged(actionHandlingContext, action2, isVisible = true)
        wait(300)

        verifyHandled(VISIBILITY, id = "action1")

        wait(300)

        verifyHandled(VISIBILITY, id = "action2")
    }

    @Test
    fun `onVisibilityChanged reschedules visibility action`() = testScope.runTest {
        val action = visibilityAction(delayMs = 500)

        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
        wait(250)
        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
        wait(250)

        verifyNoActionsHandled()

        wait(250)

        verifyHandled(VISIBILITY)
    }

    @Test
    fun `onVisibilityChanged does not affect other actions when reschedules visibility action`() = testScope.runTest {
        val action1 = visibilityAction(delayMs = 500, id = "action1")
        val action2 = visibilityAction(delayMs = 500, id = "action2")

        tracker.onVisibilityChanged(actionHandlingContext, action1, isVisible = true)
        tracker.onVisibilityChanged(actionHandlingContext, action2, isVisible = true)
        wait(250)
        tracker.onVisibilityChanged(actionHandlingContext, action1, isVisible = true)
        wait(250)

        verifyHandled(VISIBILITY, id = "action2")

        wait(250)

        verifyHandled(VISIBILITY, id = "action1")
    }

    @Test
    fun `isLimitReached is false for new visibility action`() {
        val action = visibilityAction(limit = 1)

        assertFalse(tracker.isLimitReached(actionHandlingContext, action, limit = 1))
    }

    @Test
    fun `isLimitReached is false for infinite visibility action`() {
        val action = visibilityAction(limit = 0)

        assertFalse(tracker.isLimitReached(actionHandlingContext, action, limit = 0))
    }

    @Test
    fun `isLimitReached is false for infinite disappear action`() {
        val action = disappearAction(limit = 0)

        assertFalse(tracker.isLimitReached(actionHandlingContext, action, limit = 0))
    }

    @Test
    fun `isLimitReached is true if limit reached`() = testScope.runTest {
        val action = visibilityAction(delayMs = 100, limit = 3)

        repeat(3) {
            tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
            wait(100)
        }

        assertTrue(tracker.isLimitReached(actionHandlingContext, action, limit = 3))
    }

    @Test
    fun `isLimitReached is false if limit not reached`() = testScope.runTest {
        val action = visibilityAction(delayMs = 100, limit = 5)

        repeat(3) {
            tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
            wait(100)
        }

        assertFalse(tracker.isLimitReached(actionHandlingContext, action, limit = 5))
    }

    @Test
    fun `onVisibilityChanged triggers disappear action after delay`() = testScope.runTest {
        val action = disappearAction(delayMs = 500)

        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = false)
        wait(300)

        verifyNoActionsHandled()

        wait(200)

        verifyHandled(DISAPPEAR)
    }

    @Test
    fun `onVisibilityChanged respects disappear action limit`() = testScope.runTest {
        val action = disappearAction(delayMs = 100, limit = 3)

        repeat(5) {
            tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = false)
            wait(100)
        }

        verifyHandled(DISAPPEAR, times = 3)
    }

    @Test
    fun `onVisibilityChanged schedules multiple disappear actions`() = testScope.runTest {
        val action1 = disappearAction(delayMs = 250, id = "action1")
        val action2 = disappearAction(delayMs = 500, id = "action2")

        tracker.onVisibilityChanged(actionHandlingContext, action1, isVisible = false)
        tracker.onVisibilityChanged(actionHandlingContext, action2, isVisible = false)
        wait(300)

        verifyHandled(DISAPPEAR, id = "action1")

        wait(300)

        verifyHandled(DISAPPEAR, id = "action2")
    }

    @Test
    fun `onVisibilityChanged reschedules disappear action`() = testScope.runTest {
        val action = disappearAction(delayMs = 500)

        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = false)
        wait(250)
        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = false)
        wait(250)

        verifyNoActionsHandled()

        wait(250)

        verifyHandled(DISAPPEAR)
    }

    @Test
    fun `onVisibilityChanged does not affect other actions when reschedules disappear action`() = testScope.runTest {
        val action1 = disappearAction(delayMs = 500, id = "action1")
        val action2 = disappearAction(delayMs = 500, id = "action2")

        tracker.onVisibilityChanged(actionHandlingContext, action1, isVisible = false)
        tracker.onVisibilityChanged(actionHandlingContext, action2, isVisible = false)
        wait(250)
        tracker.onVisibilityChanged(actionHandlingContext, action1, isVisible = false)
        wait(250)

        verifyHandled(DISAPPEAR, id = "action2")

        wait(250)

        verifyHandled(DISAPPEAR, id = "action1")
    }

    @Test
    fun `queued disappear preserves the next appearance`() = testScope.runTest {
        val action = disappearAction(delayMs = 0, limit = 0)
        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = false)
        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)

        verifyNoActionsHandled()
        runCurrent()
        verifyHandled(DISAPPEAR)

        tracker.onContentUnbound()

        verifyHandled(DISAPPEAR)
    }

    @Test
    fun `unbinding keeps a queued zero duration disappear action`() = testScope.runTest {
        val action = disappearAction(delayMs = 0, limit = 0)
        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = false)

        tracker.onContentUnbound()
        verifyNoActionsHandled()

        runCurrent()

        verifyHandled(DISAPPEAR)
    }

    @Test
    fun `onContentUnbound triggers visible disappear action immediately`() = testScope.runTest {
        val action = disappearAction(delayMs = 500)

        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
        tracker.onContentUnbound()

        verifyHandled(DISAPPEAR)
        wait(500)
        verifyNoActionsHandled()
    }

    @Test
    fun `onContentUnbound triggers pending disappear action immediately`() = testScope.runTest {
        val action = disappearAction(delayMs = 500, limit = 0)

        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = false)
        wait(300)
        tracker.onContentUnbound()

        verifyHandled(DISAPPEAR)
        wait(500)
        verifyNoActionsHandled()
    }

    @Test
    fun `the same action is tracked separately for each context`() = testScope.runTest {
        val otherRoot = createLocalComponent()
        root.variableController.declare(Variable.StringVariable("name", "first"))
        otherRoot.variableController.declare(Variable.StringVariable("name", "second"))
        val otherContext = otherRoot.actionHandlingContext
        val action = visibilityAction(delayMs = 500).copy(logId = expression("@{name}"))

        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
        tracker.onVisibilityChanged(otherContext, action, isVisible = true)
        wait(500)

        assertEquals(
            listOf(
                actionData(id = "first", source = VISIBILITY),
                actionData(id = "second", source = VISIBILITY),
            ),
            externalActionHandler.handledActions,
        )
        assertTrue(tracker.isLimitReached(actionHandlingContext, action, limit = 1))
        assertTrue(tracker.isLimitReached(otherContext, action, limit = 1))
    }

    private fun verifyHandled(source: DivActionSource, id: String? = null, times: Int = 1) {
        val expected = actionData(id = id, source = source)
        assertEquals(List(times) { expected }, externalActionHandler.handledActions)
        externalActionHandler.reset()
    }

    private fun verifyNoActionsHandled() {
        assertTrue(externalActionHandler.handledActions.isEmpty())
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun TestScope.wait(delayMs: Long) {
    advanceTimeBy(delayMs.milliseconds)
    runCurrent()
}
