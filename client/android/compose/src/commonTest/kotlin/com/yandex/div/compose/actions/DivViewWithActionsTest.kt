package com.yandex.div.compose.actions

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actionData
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivViewWithActionsTest : ComposeTestBase() {
    private val actionHandler = TestExternalActionHandler()
    private val reporter = TestReporter()

    private val handledActions: List<DivActionData>
        get() = actionHandler.handledActions

    private val configuration = divConfiguration {
        actionHandler = this@DivViewWithActionsTest.actionHandler
        reporter = this@DivViewWithActionsTest.reporter
    }

    @Test
    fun `text changes when element with set_variable action is clicked`() = runComposeUiTest {
        setDivContent(
            configuration = configuration,
            content = text(
                action = action(url = "div-action://set_variable?name=var&value=new value"),
                id = "button",
                text = expression("var = @{var}"),
                variables = listOf(variable("var", "initial value"))
            )
        )

        onNodeWithTag("button").apply {
            assertTextEquals("var = initial value")
            performClick()
            assertTextEquals("var = new value")
        }
    }

    @Test
    fun `text changes when element with set_variable action with local variable is clicked`() =
        runComposeUiTest {
            setDivContent(
                configuration = configuration,
                content = container(
                    items = listOf(
                        text(
                            action = action(
                                url = "div-action://set_variable?name=var&value=new value",
                            ),
                            id = "button",
                            text = expression("var = @{var}")
                        )
                    )
                ),
                variables = listOf(variable("var", "initial value"))
            )

            onNodeWithTag("button").apply {
                assertTextEquals("var = initial value")
                performClick()
                assertTextEquals("var = new value")
            }
        }

    @Test
    fun `disabled actions are ignored`() = runComposeUiTest {
        setDivContent(
            configuration = configuration,
            content = text(
                actions = listOf(
                    action(url = "test://action_1"),
                    action(isEnabled = false, url = "test://disabled_action"),
                    action(url = "test://action_2"),
                ),
                text = constant("button")
            )
        )

        onNodeWithText("button").performClick()

        assertEquals(
            listOf(
                actionData(url = "test://action_1"),
                actionData(url = "test://action_2")
            ),
            handledActions
        )
    }

    @Test
    fun `tap on element with actions does not trigger container actions`() = runComposeUiTest {
        setDivContent(
            configuration = configuration,
            content = container(
                action = action(url = "test://container_tap"),
                items = listOf(
                    text(
                        text = "Button",
                        action = action(url = "test://tap"),
                    )
                )
            )
        )

        onNodeWithText("Button").performClick()

        assertEquals(
            listOf(actionData(source = DivActionSource.TAP, url = "test://tap")),
            handledActions
        )
    }

    @Test
    fun `long tap on element with tap actions does not trigger container longTapActions`() =
        runComposeUiTest {
            setDivContent(
                configuration = configuration,
                content = container(
                    items = listOf(
                        text(
                            text = "Button",
                            action = action(url = "test://tap"),
                        )
                    ),
                    longTapActions = listOf(action(url = "test://container_long_tap")),
                )
            )

            onNodeWithText("Button").performTouchInput { longClick() }

            assertEquals(
                listOf(actionData(source = DivActionSource.TAP, url = "test://tap")),
                handledActions
            )
        }

    @Test
    fun `cancel does not trigger tap actions`() = runComposeUiTest {
        setDivContent(
            configuration = configuration,
            content = text(
                action = action(url = "test://tap"),
                text = constant("button"),
            )
        )

        onNodeWithText("button").performTouchInput {
            down(center)
            cancel()
        }

        assertEquals(emptyList(), handledActions)
    }

    @Test
    fun `double tap triggers doubleTapActions`() = runComposeUiTest {
        setDivContent(
            configuration = configuration,
            content = text(
                doubleTapActions = listOf(action(url = "test://double_tap")),
                text = constant("button")
            )
        )

        onNodeWithText("button").performClick()

        assertEquals(emptyList(), handledActions)

        onNodeWithText("button").performTouchInput { doubleClick() }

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
    fun `double tap does not trigger tap actions`() = runComposeUiTest {
        setDivContent(
            configuration = configuration,
            content = text(
                action = action(url = "test://tap"),
                doubleTapActions = listOf(action(url = "test://double_tap")),
                text = constant("button")
            )
        )

        onNodeWithText("button").performTouchInput { doubleClick() }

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
    fun `tap triggers tap actions on element with actions and doubleTapActions`() =
        runComposeUiTest {
            setDivContent(
                configuration = configuration,
                content = text(
                    action = action(url = "test://tap"),
                    doubleTapActions = listOf(action(url = "test://double_tap")),
                    text = constant("button")
                )
            )

            onNodeWithText("button").performClick()

            // action is triggered with a delay necessary to distinguish a single tap from a
            // double tap
            mainClock.advanceTimeUntil {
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
    fun `long tap triggers longTapActions`() = runComposeUiTest {
        setDivContent(
            configuration = configuration,
            content = text(
                longTapActions = listOf(action(url = "test://long_tap")),
                text = constant("button")
            )
        )

        onNodeWithText("button").performClick()

        assertEquals(emptyList(), handledActions)

        onNodeWithText("button").performTouchInput { longClick() }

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
}
