package com.yandex.div.compose.views.transition

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.extensions.DivExtensionEnvironment
import com.yandex.div.compose.extensions.DivExtensionHandler
import com.yandex.div.model.DivAppearanceTransition
import com.yandex.div.model.DivExtension
import com.yandex.div.model.DivScaleTransition
import com.yandex.div.model.DivTransitionSelector
import com.yandex.div.model.DivVisibility
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.setVariableAction
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import com.yandex.div.test.model.trigger
import com.yandex.div.test.model.typedValue
import com.yandex.div.test.model.visibilityExpression
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DivStateChangeNestedStateTest : StateChangeTransitionTestBase() {
    private val ancestorVisibility = Variable.StringVariable(VISIBILITY_VARIABLE, "visible")
    private val nestedStateVariable = Variable.StringVariable(NESTED_STATE_VARIABLE, OUTGOING)
    private val boundaryComposedIds = mutableSetOf<String>()
    private val boundaryTracker = TrackingExtensionHandler(boundaryComposedIds)

    @Test
    fun `initially invisible wrapped state has no rendered transition ids`() = runComposeUiTest {
        ancestorVisibility.set("invisible")
        renderWrappedNestedState()

        runOnIdle {
            assertEquals(
                emptySet(),
                boundaryTracker.transitionStateOf(OUTGOING_ID).renderedIds,
            )
        }
    }

    @Test
    fun `hiding wrapped state in same update does not retain outgoing snapshot`() = runComposeUiTest {
        renderWrappedNestedState()

        runOnIdle {
            ancestorVisibility.set("invisible")
            nestedStateVariable.set(INCOMING)
        }
        settleNestedStateChange()

        runOnIdle {
            assertTrue(boundaryTracker.transitionStateOf(OUTGOING_ID).snapshots.exiting.isEmpty())
            assertEquals(
                emptySet(),
                boundaryTracker.transitionStateOf(INCOMING_ID).renderedIds,
            )
        }
    }

    @Test
    fun `showing wrapped state in same update retains only visible incoming ids`() = runComposeUiTest {
        ancestorVisibility.set("invisible")
        renderWrappedNestedState()

        runOnIdle {
            ancestorVisibility.set("visible")
            nestedStateVariable.set(INCOMING)
        }
        settleNestedStateChange()

        runOnIdle {
            assertTrue(boundaryTracker.transitionStateOf(OUTGOING_ID).snapshots.exiting.isEmpty())
            assertEquals(
                setOf(INCOMING_ID),
                boundaryTracker.transitionStateOf(INCOMING_ID).renderedIds,
            )
        }
    }

    @Test
    fun `hidden wrapped state drops previously rendered transition ids`() = runComposeUiTest {
        renderWrappedNestedState()
        runOnIdle { ancestorVisibility.set("invisible") }
        waitForIdle()

        nestedStateVariable.set(INCOMING)
        settleNestedStateChange()

        runOnIdle {
            assertTrue(boundaryTracker.transitionStateOf(OUTGOING_ID).snapshots.exiting.isEmpty())
        }
    }

    @Test
    fun `regular nested state isolates outer scope and starts its own incoming transition`() = runComposeUiTest {
        var nestedScope: StateChangeTransitionScope? = null
        val handler = object : DivExtensionHandler {
            @Composable
            override fun Content(
                modifier: Modifier,
                environment: DivExtensionEnvironment,
                content: @Composable (Modifier) -> Unit,
            ) {
                val scope = LocalStateChangeTransitionContext.current.scope
                SideEffect { nestedScope = scope }
                content(modifier)
            }
        }
        val extension = DivExtension(id = TRACKING_EXTENSION_ID)
        renderStateChange(
            selector = DivTransitionSelector.STATE_CHANGE,
            outgoing = container(items = listOf(
                text(text = "Sibling", transitionOut = fade(TRANSITION_DURATION_MS)),
                state(
                    id = "nested",
                    stateIdVariable = NESTED_STATE_VARIABLE,
                    states = listOf(
                        state(
                            stateId = OUTGOING,
                            div = text(text = OUTGOING, extensions = listOf(extension)),
                        ),
                        state(stateId = INCOMING, div = text(
                            text = INCOMING,
                            id = INCOMING_ID,
                            extensions = listOf(extension),
                            transitionIn = fade(TRANSITION_DURATION_MS),
                        )),
                    ),
                ),
            )),
            extraVariables = listOf(nestedStateVariable),
            extensionHandlers = mapOf(TRACKING_EXTENSION_ID to handler),
        )
        assertNull(nestedScope)

        nestedStateVariable.set(INCOMING)
        settleNestedStateChange()

        assertEquals(setOf(INCOMING_ID), assertNotNull(nestedScope).enteringIds)
    }

    private fun ComposeUiTest.renderWrappedNestedState() {
        val extension = DivExtension(id = TRACKING_EXTENSION_ID)
        val nested = state(
            id = "nested",
            stateIdVariable = NESTED_STATE_VARIABLE,
            states = listOf(
                state(stateId = OUTGOING, div = text(
                    text = OUTGOING,
                    id = OUTGOING_ID,
                    extensions = listOf(extension),
                    transitionOut = fade(TRANSITION_DURATION_MS),
                )),
                state(stateId = INCOMING, div = text(
                    text = INCOMING,
                    id = INCOMING_ID,
                    extensions = listOf(extension),
                    transitionIn = fade(TRANSITION_DURATION_MS),
                )),
            ),
        )
        renderStateChange(
            selector = DivTransitionSelector.STATE_CHANGE,
            outgoing = container(
                visibility = visibilityExpression("@{$VISIBILITY_VARIABLE}"),
                items = listOf(container(items = listOf(container(items = listOf(nested))))),
            ),
            extraVariables = listOf(ancestorVisibility, nestedStateVariable),
            extensionHandlers = mapOf(TRACKING_EXTENSION_ID to boundaryTracker),
        )
    }

    private fun ComposeUiTest.settleNestedStateChange() {
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        waitForIdle()
    }

    @Test
    fun `new nested content in retained state does not start variable triggers`() = runComposeUiTest {
        val composedIds = mutableSetOf<String>()
        val extension = DivExtension(id = TRACKING_EXTENSION_ID)
        val nestedState = Variable.StringVariable(NESTED_STATE_VARIABLE, OUTGOING)
        val condition = Variable.BooleanVariable(CONDITION_VARIABLE, true)
        val counter = Variable.IntegerVariable(COUNTER_VARIABLE, 1L)
        val triggerBearingChild = text(
            text = INCOMING,
            id = NESTED_TRANSITION_ID,
            extensions = listOf(extension),
            triggers = listOf(
                trigger(
                    action = action(
                        typed = setVariableAction(
                            name = COUNTER_VARIABLE,
                            value = typedValue(intExpression("@{$COUNTER_VARIABLE + 1}")),
                        )
                    ),
                    condition = "@{$CONDITION_VARIABLE}",
                )
            ),
        )
        val nested = state(
            id = "nested",
            stateIdVariable = NESTED_STATE_VARIABLE,
            states = listOf(
                state(stateId = OUTGOING, div = text(text = OUTGOING)),
                state(stateId = INCOMING, div = triggerBearingChild),
            ),
        )
        val outgoing = container(
            items = listOf(
                text(
                    text = OUTGOING,
                    id = OUTGOING_ID,
                    transitionOut = fade(duration = TRANSITION_DURATION_MS),
                ),
                nested,
            ),
        )
        val outerState = renderStateChange(
            selector = DivTransitionSelector.STATE_CHANGE,
            outgoing = outgoing,
            extraVariables = listOf(nestedState, condition, counter),
            extensionHandlers = mapOf(
                TRACKING_EXTENSION_ID to TrackingExtensionHandler(composedIds)
            ),
        )

        outerState.set(INCOMING)
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        nestedState.set(INCOMING)
        waitForIdle()

        assertEquals(1L, counter.getValue())
        assertEquals(emptySet(), composedIds)
    }

    @Test
    fun `nested state isolates outer transition scope`() = runComposeUiTest {
        val composedIds = mutableSetOf<String>()
        val extension = DivExtension(id = TRACKING_EXTENSION_ID)
        val nestedState = state(
            id = "nested",
            states = listOf(
                state(
                    stateId = "content",
                    div = text(
                        text = OUTGOING,
                        transitionOut = DivAppearanceTransition.Scale(DivScaleTransition()),
                        id = NESTED_TRANSITION_ID,
                        extensions = listOf(extension),
                    ),
                )
            ),
        )
        val state = renderStateChange(
            selector = DivTransitionSelector.STATE_CHANGE,
            outgoing = nestedState,
            incoming = text(text = INCOMING, id = INCOMING_ID),
            extensionHandlers = mapOf(
                TRACKING_EXTENSION_ID to TrackingExtensionHandler(composedIds)
            ),
        )

        state.set(INCOMING)
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()

        waitForIdle()
        assertEquals(emptySet(), composedIds)
        onNodeWithText(INCOMING).assertExists()
    }

    @Test
    fun `nested state boundary runs its own transition out`() = runComposeUiTest {
        val composedIds = mutableSetOf<String>()
        val extension = DivExtension(id = TRACKING_EXTENSION_ID)
        val handler = TrackingExtensionHandler(composedIds)
        val nestedState = state(
            extensions = listOf(extension),
            id = NESTED_TRANSITION_ID,
            states = listOf(
                state(
                    stateId = OUTGOING,
                    div = text(
                        text = OUTGOING,
                        id = OUTGOING_ID,
                        extensions = listOf(extension),
                    ),
                )
            ),
            transitionOut = fade(duration = TRANSITION_DURATION_MS),
        )
        val state = renderStateChange(
            selector = DivTransitionSelector.STATE_CHANGE,
            outgoing = nestedState,
            incoming = text(text = INCOMING, id = INCOMING_ID),
            extensionHandlers = mapOf(
                TRACKING_EXTENSION_ID to handler
            ),
        )

        state.set(INCOMING)
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()

        mainClock.advanceTimeBy(TRANSITION_DURATION_MS / 2)
        val layer = runOnIdle {
            assertEquals(emptySet(), composedIds)
            val snapshot = handler.transitionStateOf(NESTED_TRANSITION_ID).snapshots.exiting.single()
            assertEquals(NESTED_TRANSITION_ID, snapshot.id)
            assertFalse(snapshot.overlayLayer.isReleased)
            assertTrue(snapshot.overlayLayer.alpha in 0.01f..0.99f)
            snapshot.overlayLayer
        }
        mainClock.advanceTimeBy(TRANSITION_DURATION_MS)
        mainClock.advanceTimeByFrame()
        waitForIdle()
        runOnIdle {
            assertEquals(emptySet(), composedIds)
            assertTrue(layer.isReleased)
        }
    }

    @Test
    fun `nested state under invisible ancestor does not retain outgoing content`() = runComposeUiTest {
        val composedIds = mutableSetOf<String>()
        val extension = DivExtension(id = TRACKING_EXTENSION_ID)
        val nestedState = Variable.StringVariable(NESTED_STATE_VARIABLE, OUTGOING)
        val nested = state(
            id = "nested",
            stateIdVariable = NESTED_STATE_VARIABLE,
            states = listOf(
                state(
                    stateId = OUTGOING,
                    div = text(
                        text = OUTGOING,
                        id = OUTGOING_ID,
                        extensions = listOf(extension),
                        transitionOut = fade(duration = TRANSITION_DURATION_MS),
                    ),
                ),
                state(
                    stateId = INCOMING,
                    div = text(text = INCOMING, id = INCOMING_ID),
                ),
            ),
        )
        renderStateChange(
            selector = DivTransitionSelector.STATE_CHANGE,
            outgoing = container(
                visibility = constant(DivVisibility.INVISIBLE),
                items = listOf(nested),
            ),
            extraVariables = listOf(nestedState),
            extensionHandlers = mapOf(
                TRACKING_EXTENSION_ID to TrackingExtensionHandler(composedIds)
            ),
        )

        assertEquals(setOf(OUTGOING_ID), composedIds)
        nestedState.set(INCOMING)
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()

        waitForIdle()
        assertEquals(emptySet(), composedIds)
    }
}
