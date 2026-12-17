package com.yandex.div.compose.visibility

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.core.view.updateLayoutParams
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.DivViewHost
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.model.Div
import com.yandex.div.model.DivActionTyped
import com.yandex.div.model.DivVisibility
import com.yandex.div.model.expression.Expression
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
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
import org.robolectric.shadows.ShadowLooper
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class DivViewHostWithVisibilityActionsTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>().apply {
        mainClock.autoAdvance = false
    }

    private val counter = Variable.IntegerVariable("counter", 0)
    private val contentHeight = Variable.IntegerVariable("content_height", 100)
    private val contentVisibility = Variable.StringVariable("content_visibility", "visible")

    private val variableController = DivVariableController().apply {
        declare(counter, contentHeight, contentVisibility)
    }

    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = this@DivViewHostWithVisibilityActionsTest.variableController
    }

    private val testScope = TestScope()

    private val debugConfiguration = DivDebugConfiguration(
        coroutineScope = testScope,
    )

    private lateinit var host: DivViewHost

    @Test
    fun `visibility action triggers when element is half visible in composeView`() {
        setClippedContent(
            counterWithVisibilityAction(elementHeightDp = 200, percentage = 50),
            composeViewHeightDp = 100,
        )

        advanceTimeBy(500)

        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `visibility action is not triggered below percentage threshold in clipped composeView`() {
        setClippedContent(
            counterWithVisibilityAction(elementHeightDp = 200, percentage = 60),
            composeViewHeightDp = 100,
        )

        advanceTimeBy(500)

        assertEquals(0L, counter.getValue())
    }

    @Test
    fun `visibility action triggers when composeView height increases`() {
        setClippedContent(
            counterWithVisibilityAction(elementHeightDp = 200, percentage = 60),
            composeViewHeightDp = 100,
        )

        advanceTimeBy(500)
        assertEquals(0L, counter.getValue())

        resizeComposeViewHeight(200)

        advanceTimeBy(500)
        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `visibility action is cancelled when composeView shrinks before delay completes`() {
        setClippedContent(
            counterWithVisibilityAction(elementHeightDp = 200, percentage = 60),
            composeViewHeightDp = 200,
        )

        advanceTimeBy(300)

        resizeComposeViewHeight(100)

        advanceTimeBy(500)
        assertEquals(0L, counter.getValue())

        resizeComposeViewHeight(200)

        advanceTimeBy(500)
        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `disappear action is not triggered while element stays above threshold in composeView`() {
        setClippedContent(
            counterWithDisappearAction(elementHeightDp = 200, percentage = 40),
            composeViewHeightDp = 200,
        )

        advanceTimeBy(500)

        assertEquals(0L, counter.getValue())
    }

    @Test
    fun `disappear action triggers when composeView height decreases`() {
        setClippedContent(
            counterWithDisappearAction(elementHeightDp = 200, percentage = 40),
            composeViewHeightDp = 100,
        )

        advanceTimeBy(500)
        assertEquals(0L, counter.getValue())

        resizeComposeViewHeight(50)

        advanceTimeBy(500)
        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `disappear action is cancelled when composeView height increases before delay completes`() {
        setClippedContent(
            counterWithDisappearAction(elementHeightDp = 200, percentage = 51),
            composeViewHeightDp = 200,
        )

        advanceTimeBy(500)
        assertEquals(0L, counter.getValue())

        resizeComposeViewHeight(100)
        advanceTimeBy(300)

        resizeComposeViewHeight(200)
        advanceTimeBy(200)
        assertEquals(0L, counter.getValue())

        resizeComposeViewHeight(100)
        advanceTimeBy(500)
        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `unbind triggers visible disappear action immediately`() {
        setClippedContent(
            counterWithDisappearAction(elementHeightDp = 200, percentage = 51, limit = 0),
            composeViewHeightDp = 200,
        )

        host.unbind()

        assertEquals(1L, counter.getValue())
        advanceTimeBy(500)
        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `unbind triggers pending disappear action after element is removed`() {
        setClippedContent(
            counterWithDisappearAction(
                elementHeightDp = 200,
                percentage = 51,
                limit = 0,
                visibility = visibilityExpression("@{content_visibility}"),
            ),
            composeViewHeightDp = 200,
        )

        updateContentVisibility("gone")
        composeRule.onNodeWithTag("counter").assertDoesNotExist()
        advanceTimeBy(300)
        assertEquals(0L, counter.getValue())

        host.unbind()

        assertEquals(1L, counter.getValue())
        advanceTimeBy(500)
        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `unbind does not trigger disappear action for invisible element`() {
        setClippedContent(
            counterWithDisappearAction(elementHeightDp = 200, percentage = 60),
            composeViewHeightDp = 100,
        )

        host.unbind()
        advanceTimeBy(500)

        assertEquals(0L, counter.getValue())
    }

    @Test
    fun `unbind cancels pending visibility action`() {
        setClippedContent(
            counterWithVisibilityAction(elementHeightDp = 200, percentage = 50),
            composeViewHeightDp = 200,
        )

        host.unbind()
        advanceTimeBy(500)

        assertEquals(0L, counter.getValue())
    }

    @Test
    fun `visibility action reacts to inner compose content resize with large composeView`() {
        contentHeight.set(100)

        setClippedContent(
            container(
                id = "viewport",
                height = fixed(value = intExpression("@{content_height}")),
                items = listOf(
                    counterWithVisibilityAction(
                        elementHeightDp = 200,
                        percentage = 60,
                    ),
                ),
            ),
            composeViewHeightDp = 400,
        )

        advanceTimeBy(500)
        assertEquals(0L, counter.getValue())

        updateContentHeight(160)

        advanceTimeBy(500)
        assertEquals(1L, counter.getValue())
    }

    private fun setClippedContent(
        content: Div,
        composeViewHeightDp: Int,
    ) {
        setContent(
            content = content,
            composeViewHeightDp = composeViewHeightDp,
        )
        composeRule.onNodeWithTag("counter").assertIsDisplayed()
    }

    private fun setContent(
        content: Div,
        composeViewHeightDp: Int,
    ) {
        val activity = composeRule.activity
        val divContext = DivContext(
            baseContext = activity,
            configuration = configuration,
            debugConfiguration = debugConfiguration,
        )
        host = DivViewHost(divContext)
        host.setContent(data(content))

        activity.setContentView(
            FrameLayout(activity).apply {
                addView(
                    host.composeView,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        viewportHeightPx(composeViewHeightDp),
                    ),
                )
            }
        )

        composeRule.waitForIdle()
    }

    private fun resizeComposeViewHeight(heightDp: Int) {
        host.composeView.updateLayoutParams {
            height = viewportHeightPx(heightDp)
        }
        (host.composeView.parent as? ViewGroup)?.requestLayout()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
    }

    private fun updateContentHeight(heightDp: Int) {
        withAutoAdvance {
            contentHeight.set(heightDp.toLong())
            composeRule.onNodeWithTag("counter").assertIsDisplayed()
        }
    }

    private fun updateContentVisibility(visibility: String) {
        withAutoAdvance {
            contentVisibility.set(visibility)
            composeRule.waitForIdle()
        }
    }

    private fun viewportHeightPx(dp: Int): Int {
        return (dp * composeRule.activity.resources.displayMetrics.density).toInt()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun advanceTimeBy(duration: Long) {
        testScope.testScheduler.advanceTimeBy(duration)
        testScope.testScheduler.runCurrent()
        composeRule.mainClock.advanceTimeBy(duration)
        composeRule.mainClock.advanceTimeByFrame()
    }

    private fun withAutoAdvance(block: () -> Unit) {
        composeRule.mainClock.autoAdvance = true
        block()
        composeRule.mainClock.autoAdvance = false
    }

    private fun counterWithVisibilityAction(
        elementHeightDp: Int,
        percentage: Int,
        delayMs: Int = 500,
    ): Div = text(
        id = "counter",
        text = expression("counter = @{counter}"),
        height = fixed(value = constant(elementHeightDp.toLong())),
        visibilityActions = listOf(
            visibilityAction(
                delayMs = delayMs.toLong(),
                percentage = percentage,
                typed = incrementCounterAction(),
            )
        ),
    )

    private fun counterWithDisappearAction(
        elementHeightDp: Int,
        percentage: Int,
        delayMs: Int = 500,
        limit: Int = 1,
        visibility: Expression<DivVisibility> = constant(DivVisibility.VISIBLE),
    ): Div = text(
        id = "counter",
        text = expression("counter = @{counter}"),
        height = fixed(value = constant(elementHeightDp.toLong())),
        visibility = visibility,
        disappearActions = listOf(
            disappearAction(
                delayMs = delayMs.toLong(),
                limit = limit,
                percentage = percentage,
                typed = incrementCounterAction(),
            )
        ),
    )

    private fun incrementCounterAction(): DivActionTyped {
        return setVariableAction("counter", typedValue(intExpression("@{counter + 1}")))
    }
}
