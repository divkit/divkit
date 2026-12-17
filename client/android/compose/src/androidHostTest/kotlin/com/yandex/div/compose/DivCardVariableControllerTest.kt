package com.yandex.div.compose

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.variables.DivCardVariableController
import com.yandex.div.core.annotations.ExperimentalApi
import com.yandex.div.model.DivData
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalApi::class)
@RunWith(AndroidJUnit4::class)
class DivCardVariableControllerTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val activity: ComponentActivity
        get() = rule.activity

    private val reporter = TestReporter()

    @Test
    fun `controller is unavailable before card context exists`() {
        val divContext = DivContext(
            activity,
            divConfiguration { reporter = this@DivCardVariableControllerTest.reporter },
        )

        assertNull(divContext.getVariableController(CARD_ID))
    }

    @Test
    fun `controller is unavailable for preloaded card`() {
        val divContext = setContent {}

        rule.runOnIdle { runBlocking { divContext.preload(card()) } }

        assertNull(divContext.getVariableController(CARD_ID))
    }

    @Test
    fun `preloaded card with same id does not take over controller`() {
        val divContext = setContent(card(label = "shown"))

        rule.runOnIdle { runBlocking { divContext.preload(card(label = "preloaded")) } }
        rule.runOnIdle { controller(divContext).set("counter", "42") }

        rule.onNodeWithText("shown = 42").assertIsDisplayed()
    }

    @Test
    fun `set updates card variable`() {
        val divContext = setContent(card())
        rule.onNodeWithText("value = 10").assertIsDisplayed()

        val result = rule.runOnIdle { controller(divContext).set("counter", "42") }

        assertTrue(result)
        rule.onNodeWithText("value = 42").assertIsDisplayed()
    }

    @Test
    fun `get returns card variable`() {
        val divContext = setContent(card())

        val variable = rule.runOnIdle { controller(divContext).get("counter") }

        assertEquals(10L, assertNotNull(variable).getValue())
    }

    @Test
    fun `card variable shadows host variable`() {
        val hostCounter = Variable.IntegerVariable("counter", 1L)
        val divContext = setContent(
            card(),
            hostVariables = DivVariableController().apply { declare(hostCounter) },
        )

        rule.runOnIdle { controller(divContext).set("counter", "42") }

        rule.onNodeWithText("value = 42").assertIsDisplayed()
        assertEquals(1L, hostCounter.getValue())
    }

    @Test
    fun `set updates host variable not declared in card`() {
        val hostCounter = Variable.IntegerVariable("counter", 1L)
        val divContext = setContent(
            data(text(text = expression("value = @{counter}"))),
            hostVariables = DivVariableController().apply { declare(hostCounter) },
        )

        rule.runOnIdle { controller(divContext).set("counter", "42") }

        rule.onNodeWithText("value = 42").assertIsDisplayed()
        assertEquals(42L, hostCounter.getValue())
    }

    @Test
    fun `set reports undeclared variable`() {
        reporter.failOnError = false
        val divContext = setContent(card())

        val result = rule.runOnIdle { controller(divContext).set("unknown", "1") }

        assertFalse(result)
        assertEquals(
            listOf("Variable 'unknown' is not declared in card '$CARD_ID'"),
            reporter.popErrors(),
        )
    }

    @Test
    fun `set reports invalid value and keeps previous value`() {
        reporter.failOnError = false
        val divContext = setContent(card())

        val result = rule.runOnIdle { controller(divContext).set("counter", "not a number") }

        assertFalse(result)
        assertEquals(listOf("Variable 'counter' mutation failed!"), reporter.popErrors())
        rule.onNodeWithText("value = 10").assertIsDisplayed()
    }

    @Test
    fun `controller is released after view context is cleared`() {
        reporter.failOnError = false
        val isComposed = mutableStateOf(true)
        val card = card()
        val divContext = setContent {
            if (isComposed.value) {
                DivView(card)
            }
        }
        val controller = controller(divContext)

        rule.runOnIdle { isComposed.value = false }
        rule.runOnIdle { divContext.clearViewContext(card) }

        assertNull(divContext.getVariableController(CARD_ID))
        assertNull(controller.get("counter"))
        assertFalse(rule.runOnIdle { controller.set("counter", "42") })
        assertEquals(
            listOf("Card '$CARD_ID' is released, variable 'counter' is not set"),
            reporter.popErrors(),
        )
    }

    @Test
    fun `clearing previous card keeps controller of newer card with same id`() {
        val isFirstComposed = mutableStateOf(true)
        val first = card(label = "first")
        val second = card(label = "second")
        val divContext = setContent {
            Column {
                if (isFirstComposed.value) {
                    DivView(first)
                }
                DivView(second)
            }
        }

        rule.runOnIdle { isFirstComposed.value = false }
        rule.runOnIdle { divContext.clearViewContext(first) }
        rule.runOnIdle { controller(divContext).set("counter", "42") }

        rule.onNodeWithText("second = 42").assertIsDisplayed()
        assertNotNull(divContext.getVariableController(CARD_ID))
    }

    @Test
    fun `clearing newer card restores controller of previous card with same id`() {
        val isSecondComposed = mutableStateOf(true)
        val first = card(label = "first")
        val second = card(label = "second")
        val divContext = setContent {
            Column {
                DivView(first)
                if (isSecondComposed.value) {
                    DivView(second)
                }
            }
        }

        rule.runOnIdle { isSecondComposed.value = false }
        rule.runOnIdle { divContext.clearViewContext(second) }
        rule.runOnIdle { controller(divContext).set("counter", "42") }

        rule.onNodeWithText("first = 42").assertIsDisplayed()
        assertNotNull(divContext.getVariableController(CARD_ID))
    }

    @Test
    fun `value set through controller by data before composition is shown`() {
        val card = card()
        val divContext = createDivContext()
        val controller = divContext.getVariableController(card)

        assertTrue(controller.set("counter", "42"))
        setContent(divContext) { DivView(card) }

        rule.onNodeWithText("value = 42").assertIsDisplayed()
        assertSame(controller, divContext.getVariableController(CARD_ID))
        assertSame(controller, divContext.getVariableController(card))
    }

    @Test
    fun `controller by data is released after view context is cleared`() {
        reporter.failOnError = false
        val card = card()
        val divContext = createDivContext()
        val controller = divContext.getVariableController(card)

        divContext.clearViewContext(card)

        assertNull(controller.get("counter"))
        assertFalse(controller.set("counter", "42"))
        assertEquals(
            listOf("Card '$CARD_ID' is released, variable 'counter' is not set"),
            reporter.popErrors(),
        )
        assertNotSame(controller, divContext.getVariableController(card))
    }

    private fun card(label: String = "value"): DivData = data(
        text(text = expression("$label = @{counter}")),
        variables = listOf(variable("counter", 10L)),
        logId = CARD_ID,
    )

    private fun setContent(
        data: DivData,
        hostVariables: DivVariableController = DivVariableController(),
    ): DivContext = setContent(hostVariables) { DivView(data) }

    private fun setContent(
        hostVariables: DivVariableController = DivVariableController(),
        content: @Composable () -> Unit,
    ): DivContext = setContent(createDivContext(hostVariables), content)

    private fun createDivContext(
        hostVariables: DivVariableController = DivVariableController(),
    ): DivContext = DivContext(
        activity,
        divConfiguration {
            reporter = this@DivCardVariableControllerTest.reporter
            variableController = hostVariables
        },
    )

    private fun setContent(
        divContext: DivContext,
        content: @Composable () -> Unit,
    ): DivContext {
        activity.setContentView(
            ComposeView(divContext.component.baseContext).apply {
                setContent {
                    CompositionLocalProvider(LocalDivContext provides divContext, content)
                }
            }
        )
        rule.waitForIdle()
        return divContext
    }

    private fun controller(divContext: DivContext): DivCardVariableController =
        requireNotNull(divContext.getVariableController(CARD_ID))

    private companion object {
        const val CARD_ID = "test"
    }
}
