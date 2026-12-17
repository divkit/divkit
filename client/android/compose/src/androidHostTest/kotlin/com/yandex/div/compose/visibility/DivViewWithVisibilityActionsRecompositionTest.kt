package com.yandex.div.compose.visibility

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.DivView
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.model.DivActionTyped
import com.yandex.div.model.DivData
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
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
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class DivViewWithVisibilityActionsRecompositionTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>().apply {
        mainClock.autoAdvance = false
    }

    private val activity: ComponentActivity
        get() = rule.activity

    private val counter = Variable.IntegerVariable("counter", 0)
    private val visibility = Variable.StringVariable("visibility", "visible")

    private val variableController = DivVariableController().apply {
        declare(counter, visibility)
    }

    private val testScope = TestScope()

    private lateinit var divContext: DivContext

    @BeforeTest
    fun setUp() {
        divContext = DivContext(
            baseContext = activity,
            configuration = divConfiguration {
                reporter = TestReporter()
                variableController =
                    this@DivViewWithVisibilityActionsRecompositionTest.variableController
            },
            debugConfiguration = DivDebugConfiguration(
                coroutineScope = testScope
            )
        )
    }

    @Test
    fun `visibility action limit does not reset when ComposeView is recreated with the same context`() {
        val data = data(
            content = text(
                id = "counter",
                text = expression("counter = @{counter}"),
                visibility = visibilityExpression("@{visibility}"),
                visibilityActions = listOf(
                    visibilityAction(delayMs = 500, limit = 2, typed = incrementCounterAction())
                )
            )
        )

        setContent(data)

        assertEquals(0L, counter.getValue())
        advanceTimeBy(500)
        assertEquals(1L, counter.getValue())

        activity.setContentView(View(activity))
        setContent(data)

        assertEquals(1L, counter.getValue())
        advanceTimeBy(500)

        repeat(5) {
            assertEquals(2L, counter.getValue())
            hideCounter()
            showCounter()
            advanceTimeBy(500)
        }
    }

    @Test
    fun `visibility action limit resets when the view context was cleared`() {
        val data = data(
            content = text(
                id = "counter",
                text = expression("counter = @{counter}"),
                visibility = visibilityExpression("@{visibility}"),
                visibilityActions = listOf(
                    visibilityAction(delayMs = 500, limit = 3, typed = incrementCounterAction())
                )
            )
        )

        setContent(data)

        assertEquals(0L, counter.getValue())
        advanceTimeBy(500)
        assertEquals(1L, counter.getValue())

        activity.setContentView(View(activity))
        divContext.clearViewContext(data)
        counter.set(0)
        setContent(data)

        repeat(5) {
            assertEquals(min(it, 3).toLong(), counter.getValue())
            hideCounter()
            showCounter()
            advanceTimeBy(500)
        }
    }

    private fun setContent(data: DivData) {
        activity.setContentView(
            ComposeView(divContext.component.baseContext).apply {
                setContent {
                    CompositionLocalProvider(LocalDivContext provides divContext) {
                        DivView(data)
                    }
                }
            }
        )
        showCounter()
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

private fun incrementCounterAction(): DivActionTyped {
    return setVariableAction("counter", typedValue(intExpression("@{counter + 1}")))
}
