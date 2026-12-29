package com.yandex.div.compose.views.state

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertPositionInRootIsEqualTo
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivView
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actionData
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.cancelTouch
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.divConfiguration
import com.yandex.div.model.Div
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivData
import com.yandex.div.model.DivPatch
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.change
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.itemBuilder
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.matchParent
import com.yandex.div.test.model.prototype
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SwipeOutBoxTest : ComposeTestBase() {
    private val actionHandler = TestExternalActionHandler()
    private val currentState = Variable.StringVariable("current_state", "visible")

    private val variables = DivVariableController().apply {
        declare(currentState)
    }

    private val actions = listOf(
        action(url = "test://first"),
        action(url = "test://second"),
    )

    private val expectedActions = listOf(
        actionData(url = "test://first", source = DivActionSource.GESTURE),
        actionData(url = "test://second", source = DivActionSource.GESTURE),
    )

    private val mounted = mutableStateOf(true)

    private val divContext = createDivContext(
        configuration = divConfiguration {
            actionHandler = this@SwipeOutBoxTest.actionHandler
            reporter = TestReporter()
            variableController = variables
        }
    )

    @Test
    fun `long right swipe dispatches every action once in order`() = runComposeUiTest {
        showState()

        swipe(from = 0.1f, to = 0.9f, duration = 1000)

        assertEquals(expectedActions, actionHandler.handledActions)
    }

    @Test
    fun `long left swipe dispatches actions`() = runComposeUiTest {
        showState()

        swipe(from = 0.9f, to = 0.1f, duration = 1000)

        assertEquals(expectedActions, actionHandler.handledActions)
    }

    @Test
    fun `short fast swipe dispatches actions`() = runComposeUiTest {
        showState()

        swipe(from = 0.2f, to = 0.3f, duration = 50)

        assertEquals(expectedActions, actionHandler.handledActions)
    }

    @Test
    fun `short slow swipe restores position without actions`() = runComposeUiTest {
        showState()

        swipe(from = 0.2f, to = 0.3f, duration = 4000)

        assertEquals(emptyList(), actionHandler.handledActions)
        onNodeWithTag("content").assertPositionInRootIsEqualTo(0.dp, 0.dp)
    }

    @Test
    fun `cancelled drag past threshold completes dismissal`() = runComposeUiTest {
        showState()
        val state = onNodeWithTag("state")
        state.performTouchInput {
            down(Offset(width * 0.1f, centerY))
            moveBy(Offset(width * 0.75f, 0f))
        }

        cancelTouch(state)
        waitForIdle()

        assertEquals(expectedActions, actionHandler.handledActions)
        onNodeWithTag("content").assertDoesNotExist()
    }

    @Test
    fun `swipeable state shares parent height with its sibling`() = runComposeUiTest {
        showCard(
            data(
                container(
                    height = fixed(100),
                    items = listOf(
                        state(
                            id = "state",
                            height = matchParent(),
                            states = listOf(
                                state(
                                    stateId = "visible",
                                    div = text(text = "Swipe me"),
                                    swipeOutActions = actions,
                                ),
                            ),
                        ),
                        text(id = "footer", text = "After state", height = fixed(20)),
                    ),
                ),
            ),
        )

        onNodeWithTag("footer").assertPositionInRootIsEqualTo(0.dp, 80.dp)
    }

    @Test
    fun `vertical swipe does not dispatch actions`() = runComposeUiTest {
        showState()

        onNodeWithTag("state").performTouchInput {
            swipe(
                start = Offset(centerX, height * 0.1f),
                end = Offset(centerX, height * 0.9f),
                durationMillis = 50,
            )
        }

        assertEquals(emptyList(), actionHandler.handledActions)
    }

    @Test
    fun `state without swipe actions does not move`() = runComposeUiTest {
        showState(swipeActions = null)

        onNodeWithTag("state").performTouchInput {
            down(center)
            moveBy(Offset(width * 0.3f, 0f))
        }

        onNodeWithTag("content").assertPositionInRootIsEqualTo(0.dp, 0.dp)
    }

    @Test
    fun `state switch cancels pending swipe actions`() = runComposeUiTest {
        showState()
        mainClock.autoAdvance = false
        swipe(from = 0.1f, to = 0.9f, duration = 1000)

        currentState.set("other")
        mainClock.autoAdvance = true
        waitForIdle()

        assertEquals(emptyList(), actionHandler.handledActions)
        onNodeWithTag("other").assertPositionInRootIsEqualTo(0.dp, 0.dp)
    }

    @Test
    fun `completed swipe hides content when action leaves state unchanged`() = runComposeUiTest {
        showState()

        swipe(from = 0.1f, to = 0.9f, duration = 1000)

        onNodeWithTag("state").assertDoesNotExist()
        onNodeWithTag("content").assertDoesNotExist()
    }

    @Test
    fun `switching away and back restores dismissed state`() = runComposeUiTest {
        showState()
        swipe(from = 0.1f, to = 0.9f, duration = 1000)
        currentState.set("other")
        waitForIdle()

        currentState.set("visible")
        waitForIdle()

        onNodeWithTag("content").assertPositionInRootIsEqualTo(0.dp, 0.dp)
    }

    @Test
    fun `dismissal collapses the space before the following element`() = runComposeUiTest {
        showState()
        onNodeWithTag("footer").assertPositionInRootIsEqualTo(0.dp, 100.dp)

        swipe(from = 0.1f, to = 0.9f, duration = 1000)

        onNodeWithTag("footer").assertPositionInRootIsEqualTo(0.dp, 0.dp)
    }

    @Test
    fun `dismissal survives leaving and returning to composition`() = runComposeUiTest {
        showState()
        swipe(from = 0.1f, to = 0.9f, duration = 1000)
        runOnIdle { mounted.value = false }
        waitForIdle()

        runOnIdle { mounted.value = true }

        onNodeWithTag("content").assertDoesNotExist()
        onNodeWithTag("footer").assertPositionInRootIsEqualTo(0.dp, 0.dp)
    }

    @Test
    fun `swipe action can switch to another state`() = runComposeUiTest {
        showState(
            swipeActions = listOf(
                action(url = "div-action://set_state?state_id=0/state/other")
            )
        )

        swipe(from = 0.1f, to = 0.9f, duration = 1000)

        onNodeWithTag("other").assertPositionInRootIsEqualTo(0.dp, 0.dp)
        onNodeWithTag("footer").assertPositionInRootIsEqualTo(0.dp, 100.dp)
    }

    @Test
    fun `replacing a dismissed element creates visible content`() = runComposeUiTest {
        val card = showState()
        swipe(from = 0.1f, to = 0.9f, duration = 1000)

        runOnIdle {
            runBlocking {
                assertTrue(
                    divContext.patcher.applyPatch(
                        data = card,
                        patch = DivPatch(
                            listOf(
                                change(id = "state", items = listOf(swipeState(actions))),
                            )
                        )
                    )
                )
            }
        }
        waitForIdle()

        onNodeWithTag("content").assertPositionInRootIsEqualTo(0.dp, 0.dp)
    }

    private fun ComposeUiTest.showState(swipeActions: List<DivAction>? = actions): DivData {
        val card = data(
            container(
                items = listOf(
                    swipeState(swipeActions),
                    text(id = "footer", text = "After state", height = fixed(20)),
                )
            )
        )
        showCard(card)
        return card
    }

    @Test
    fun `swiping one of two states with equal ids leaves the other visible`() = runComposeUiTest {
        showCard(
            data(
                container(
                    itemBuilder = itemBuilder(
                        data = jsonArray(jsonObject(), jsonObject()),
                        prototypes = listOf(
                            prototype(
                                id = expression("row_@{index}"),
                                div = container(items = listOf(swipeState(actions))),
                            )
                        ),
                    )
                )
            )
        )

        onAllNodesWithTag("state")[0].performTouchInput {
            swipe(
                start = Offset(width * 0.1f, centerY),
                end = Offset(width * 0.9f, centerY),
                durationMillis = 1000
            )
        }
        waitForIdle()

        onAllNodesWithTag("state").assertCountEquals(1)
        assertEquals(expectedActions, actionHandler.handledActions)
    }

    private fun ComposeUiTest.showCard(card: DivData) {
        setContent {
            CompositionLocalProvider(LocalDivContext provides divContext) {
                if (mounted.value) {
                    DivView(card)
                }
            }
        }
    }

    private fun swipeState(swipeActions: List<DivAction>?): Div.State = state(
        id = "state",
        width = fixed(300),
        height = fixed(100),
        stateIdVariable = "current_state",
        states = listOf(
            state(
                stateId = "visible",
                div = text(id = "content", text = "Swipe me"),
                swipeOutActions = swipeActions,
            ),
            state(stateId = "other", div = text(id = "other", text = "Other")),
        ),
    )

    private fun ComposeUiTest.swipe(from: Float, to: Float, duration: Long) {
        onNodeWithTag("state").performTouchInput {
            swipe(
                start = Offset(width * from, centerY),
                end = Offset(width * to, centerY),
                durationMillis = duration,
            )
        }
        waitForIdle()
    }
}
