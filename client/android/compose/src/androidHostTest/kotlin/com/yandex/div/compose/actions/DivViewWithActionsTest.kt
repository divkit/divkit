package com.yandex.div.compose.actions

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actionData
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivVariable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class DivViewWithActionsTest {

    @get:Rule
    val rule = createComposeRule()

    private val actionHandler = TestExternalActionHandler()
    private val reporter = TestReporter()

    private val handledActions: List<DivActionData>
        get() = actionHandler.handledActions

    private val configuration = divConfiguration {
        actionHandler = this@DivViewWithActionsTest.actionHandler
        reporter = this@DivViewWithActionsTest.reporter
    }

    @Test
    fun `text changes when element with set_variable action is clicked`() {
        setContent(
            text(
                action = action(url = "div-action://set_variable?name=var&value=new value"),
                id = "button",
                text = expression("var = @{var}"),
                variables = listOf(variable("var", "initial value"))
            )
        )

        rule.onNodeWithTag("button").apply {
            assertTextEquals("var = initial value")
            performClick()
            assertTextEquals("var = new value")
        }
    }

    @Test
    fun `text changes when element with set_variable action with local variable is clicked`() {
        setContent(
            container(
                items = listOf(
                    text(
                        action = action(url = "div-action://set_variable?name=var&value=new value"),
                        id = "button",
                        text = expression("var = @{var}")
                    )
                )
            ),
            variables = listOf(variable("var", "initial value"))
        )

        rule.onNodeWithTag("button").apply {
            assertTextEquals("var = initial value")
            performClick()
            assertTextEquals("var = new value")
        }
    }

    @Test
    fun `disabled actions are ignored`() {
        setContent(
            text(
                actions = listOf(
                    action(url = "test://action_1"),
                    action(isEnabled = false, url = "test://disabled_action"),
                    action(url = "test://action_2"),
                ),
                text = constant("button")
            )
        )

        rule.onNodeWithText("button").performClick()

        assertEquals(
            listOf(
                actionData(url = "test://action_1"),
                actionData(url = "test://action_2")
            ),
            handledActions
        )
    }

    @Test
    fun `tap on element with actions does not trigger container actions`() {
        setContent(
            container(
                action = action(url = "test://container_tap"),
                items = listOf(
                    text(
                        text = "Button",
                        action = action(url = "test://tap"),
                    )
                )
            )
        )

        rule.onNodeWithText("Button").performClick()

        assertEquals(
            listOf(actionData(source = DivActionSource.TAP, url = "test://tap")),
            handledActions
        )
    }

    @Test
    fun `long tap on element with tap actions does not trigger container longTapActions`() {
        setContent(
            container(
                items = listOf(
                    text(
                        text = "Button",
                        action = action(url = "test://tap"),
                    )
                ),
                longTapActions = listOf(action(url = "test://container_long_tap")),
            )
        )

        rule.onNodeWithText("Button").performTouchInput { longClick() }

        assertEquals(
            listOf(actionData(source = DivActionSource.TAP, url = "test://tap")),
            handledActions
        )
    }

    @Test
    fun `cancel does not trigger tap actions`() {
        setContent(
            text(
                action = action(url = "test://tap"),
                text = constant("button"),
            )
        )

        rule.onNodeWithText("button").performTouchInput {
            down(center)
            cancel()
        }

        assertEquals(emptyList(), handledActions)
    }

    @Test
    fun `double tap triggers doubleTapActions`() {
        setContent(
            text(
                doubleTapActions = listOf(action(url = "test://double_tap")),
                text = constant("button")
            )
        )

        rule.onNodeWithText("button").performClick()

        assertEquals(emptyList(), handledActions)

        rule.onNodeWithText("button").performTouchInput { doubleClick() }

        assertEquals(
            listOf(
                actionData(
                    source = DivActionSource.DOUBLE_TAP,
                    url = "test://double_tap"
                )
            ),
            handledActions
        )
    }

    @Test
    fun `double tap does not trigger tap actions`() {
        setContent(
            text(
                action = action(url = "test://tap"),
                doubleTapActions = listOf(action(url = "test://double_tap")),
                text = constant("button")
            )
        )

        rule.onNodeWithText("button").performTouchInput { doubleClick() }

        assertEquals(
            listOf(
                actionData(
                    source = DivActionSource.DOUBLE_TAP,
                    url = "test://double_tap"
                )
            ),
            handledActions
        )
    }

    @Test
    fun `tap triggers tap actions on element with actions and doubleTapActions`() {
        setContent(
            text(
                action = action(url = "test://tap"),
                doubleTapActions = listOf(action(url = "test://double_tap")),
                text = constant("button")
            )
        )

        rule.onNodeWithText("button").performClick()

        // action is triggered with a delay necessary to distinguish a single tap from a double tap
        rule.mainClock.advanceTimeUntil {
            handledActions.isNotEmpty()
        }

        assertEquals(
            listOf(
                actionData(
                    source = DivActionSource.TAP,
                    url = "test://tap"
                )
            ),
            handledActions
        )
    }

    @Test
    fun `long tap triggers longTapActions`() {
        setContent(
            text(
                longTapActions = listOf(action(url = "test://long_tap")),
                text = constant("button")
            )
        )

        rule.onNodeWithText("button").performClick()

        assertEquals(emptyList(), handledActions)

        rule.onNodeWithText("button").performTouchInput { longClick() }

        assertEquals(
            listOf(
                actionData(
                    source = DivActionSource.LONG_TAP,
                    url = "test://long_tap"
                )
            ),
            handledActions
        )
    }

    private fun setContent(
        content: Div,
        variables: List<DivVariable>? = null
    ) {
        rule.setContent(
            configuration = configuration,
            data = data(content, variables = variables)
        )
    }
}
