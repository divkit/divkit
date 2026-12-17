package com.yandex.div.compose.visibility

import com.yandex.div.compose.actions.ActionHandlerEnvironment
import com.yandex.div.compose.actions.DivActionHandler
import com.yandex.div.compose.actions.DivActionHandlingContext
import com.yandex.div.model.DivSightAction
import com.yandex.div.test.model.disappearAction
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
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class VisibilityActionTrackerTest {
    private val actionHandlingContext = ActionHandlerEnvironment().context
    private val handledActions = mutableListOf<DivSightAction>()
    private val testScope = TestScope()

    private val actionHandler = mock<DivActionHandler> {
        on { handle(any<DivActionHandlingContext>(), any<DivSightAction>()) } doAnswer {
            handledActions.add(it.getArgument(1))
            Unit
        }
    }

    private val tracker = VisibilityActionTracker(
        actionHandler = actionHandler,
        mainCoroutineScope = testScope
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
    fun `onVisibilityChanged() triggers visibility action after delay`() = testScope.runTest {
        val action = visibilityAction(delayMs = 500)

        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
        wait(300)

        verifyNoActionsHandled()

        wait(200)

        verifyHandled(action)
    }

    @Test
    fun `short appearance queues one zero duration action`() = testScope.runTest {
        val action = visibilityAction(delayMs = 0, limit = 0)

        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = false)
        verifyNoActionsHandled()

        runCurrent()

        verifyHandled(action)
    }

    @Test
    fun `onVisibilityChanged() does not trigger visibility action when limit is reached`() = testScope.runTest {
        val action = visibilityAction(delayMs = 100, limit = 3)

        repeat(5) {
            tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
            wait(100)
        }

        verifyHandled(action, times = 3)
    }

    @Test
    fun `onVisibilityChanged() triggers visibility action every time if limit is zero`() = testScope.runTest {
        val action = visibilityAction(delayMs = 100, limit = 0)

        repeat(5) {
            tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
            wait(100)
        }

        verifyHandled(action, times = 5)
        assertTrue(actionHandlingContext.sightActionCounts.isEmpty())
    }

    @Test
    fun `onVisibilityChanged() schedules multiple visibility actions`() = testScope.runTest {
        val action1 = visibilityAction(delayMs = 250, id = "action1")
        val action2 = visibilityAction(delayMs = 500, id = "action2")

        tracker.onVisibilityChanged(actionHandlingContext, action1, isVisible = true)
        tracker.onVisibilityChanged(actionHandlingContext, action2, isVisible = true)
        wait(300)

        verifyHandled(action1)

        wait(300)

        verifyHandled(action2)
    }

    @Test
    fun `onVisibilityChanged() reschedules visibility action`() = testScope.runTest {
        val action = visibilityAction(delayMs = 500)

        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
        wait(250)
        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
        wait(250)

        verifyNoActionsHandled()

        wait(250)

        verifyHandled(action)
    }

    @Test
    fun `onVisibilityChanged() does not affect other actions when reschedules visibility action`() = testScope.runTest {
        val action1 = visibilityAction(delayMs = 500, id = "action1")
        val action2 = visibilityAction(delayMs = 500, id = "action2")

        tracker.onVisibilityChanged(actionHandlingContext, action1, isVisible = true)
        tracker.onVisibilityChanged(actionHandlingContext, action2, isVisible = true)
        wait(250)
        tracker.onVisibilityChanged(actionHandlingContext, action1, isVisible = true)
        wait(250)

        verifyHandled(action2)

        wait(250)

        verifyHandled(action1)
    }

    @Test
    fun `isLimitReached() is false for new visibility action`() {
        val action = visibilityAction(limit = 1)

        assertFalse(tracker.isLimitReached(actionHandlingContext, action, limit = 1))
    }

    @Test
    fun `isLimitReached() is false for infinite visibility action`() {
        val action = visibilityAction(limit = 0)

        assertFalse(tracker.isLimitReached(actionHandlingContext, action, limit = 0))
    }

    @Test
    fun `isLimitReached() is false for infinite disappear action`() {
        val action = disappearAction(limit = 0)

        assertFalse(tracker.isLimitReached(actionHandlingContext, action, limit = 0))
    }

    @Test
    fun `isLimitReached() is true if limit reached`() = testScope.runTest {
        val action = visibilityAction(delayMs = 100, limit = 3)

        repeat(3) {
            tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
            wait(100)
        }

        assertTrue(tracker.isLimitReached(actionHandlingContext, action, limit = 3))
    }

    @Test
    fun `isLimitReached() is false if limit not reached`() = testScope.runTest {
        val action = visibilityAction(delayMs = 100, limit = 5)

        repeat(3) {
            tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
            wait(100)
        }

        assertFalse(tracker.isLimitReached(actionHandlingContext, action, limit = 5))
    }

    @Test
    fun `onVisibilityChanged() triggers disappear action after delay`() = testScope.runTest {
        val action = disappearAction(delayMs = 500)

        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = false)
        wait(300)

        verifyNoActionsHandled()

        wait(200)

        verifyHandled(action)
    }

    @Test
    fun `onVisibilityChanged() respects disappear action limit`() = testScope.runTest {
        val action = disappearAction(delayMs = 100, limit = 3)

        repeat(5) {
            tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = false)
            wait(100)
        }

        verifyHandled(action, times = 3)
    }

    @Test
    fun `onVisibilityChanged() schedules multiple disappear actions`() = testScope.runTest {
        val action1 = disappearAction(delayMs = 250, id = "action1")
        val action2 = disappearAction(delayMs = 500, id = "action2")

        tracker.onVisibilityChanged(actionHandlingContext, action1, isVisible = false)
        tracker.onVisibilityChanged(actionHandlingContext, action2, isVisible = false)
        wait(300)

        verifyHandled(action1)

        wait(300)

        verifyHandled(action2)
    }

    @Test
    fun `onVisibilityChanged() reschedules disappear action`() = testScope.runTest {
        val action = disappearAction(delayMs = 500)

        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = false)
        wait(250)
        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = false)
        wait(250)

        verifyNoActionsHandled()

        wait(250)

        verifyHandled(action)
    }

    @Test
    fun `onVisibilityChanged() does not affect other actions when reschedules disappear action`() = testScope.runTest {
        val action1 = disappearAction(delayMs = 500, id = "action1")
        val action2 = disappearAction(delayMs = 500, id = "action2")

        tracker.onVisibilityChanged(actionHandlingContext, action1, isVisible = false)
        tracker.onVisibilityChanged(actionHandlingContext, action2, isVisible = false)
        wait(250)
        tracker.onVisibilityChanged(actionHandlingContext, action1, isVisible = false)
        wait(250)

        verifyHandled(action2)

        wait(250)

        verifyHandled(action1)
    }

    @Test
    fun `queued disappear preserves the next appearance`() = testScope.runTest {
        val action = disappearAction(delayMs = 0, limit = 0)
        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = false)
        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)

        verifyNoActionsHandled()
        runCurrent()
        verifyHandled(action)

        tracker.onContentUnbound()

        verifyHandled(action)
    }

    @Test
    fun `unbinding keeps a queued zero duration disappear action`() = testScope.runTest {
        val action = disappearAction(delayMs = 0, limit = 0)
        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = false)

        tracker.onContentUnbound()
        verifyNoActionsHandled()

        runCurrent()

        verifyHandled(action)
    }

    @Test
    fun `onContentUnbound() triggers visible disappear action immediately`() = testScope.runTest {
        val action = disappearAction(delayMs = 500)

        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
        tracker.onContentUnbound()

        verifyHandled(action)
        wait(500)
        verifyNoActionsHandled()
    }

    @Test
    fun `onContentUnbound() triggers pending disappear action immediately`() = testScope.runTest {
        val action = disappearAction(delayMs = 500, limit = 0)

        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = false)
        wait(300)
        tracker.onContentUnbound()

        verifyHandled(action)
        wait(500)
        verifyNoActionsHandled()
    }

    @Test
    fun `the same action is tracked separately for each context`() = testScope.runTest {
        val action = visibilityAction(delayMs = 500)
        val otherContext = ActionHandlerEnvironment().context

        tracker.onVisibilityChanged(actionHandlingContext, action, isVisible = true)
        tracker.onVisibilityChanged(otherContext, action, isVisible = true)
        wait(500)

        verifyHandled(action, times = 2)
        assertTrue(tracker.isLimitReached(actionHandlingContext, action, limit = 1))
        assertTrue(tracker.isLimitReached(otherContext, action, limit = 1))
    }

    private fun verifyHandled(action: DivSightAction, times: Int = 1) {
        assertEquals(List(times) { action }, handledActions)
        handledActions.clear()
    }

    private fun verifyNoActionsHandled() {
        assertEquals(emptyList(), handledActions)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun TestScope.wait(delayMs: Long) {
    advanceTimeBy(delayMs.milliseconds)
    runCurrent()
}
