package com.yandex.div.compose.views.transition

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.IntSize
import com.yandex.div.compose.views.DivVisibilityState
import com.yandex.div.compose.views.observeDivVisibility
import com.yandex.div.model.DivContainer
import com.yandex.div.model.DivExtension
import com.yandex.div.model.DivTransitionSelector
import com.yandex.div.model.DivTransitionTrigger
import com.yandex.div.model.DivVisibility
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.setVariableAction
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import com.yandex.div.test.model.trigger
import com.yandex.div.test.model.typedValue
import com.yandex.div.test.model.visibilityExpression
import com.yandex.div.test.model.wrapContent
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DivStateChangeVisibilityTest : StateChangeTransitionTestBase() {
    @Test
    fun `common id visible to gone runs transition out`() = runComposeUiTest {
        val composedIds = mutableSetOf<String>()
        val extension = DivExtension(id = TRACKING_EXTENSION_ID)
        val handler = TrackingExtensionHandler(composedIds)
        val state = renderStateChange(
            selector = DivTransitionSelector.STATE_CHANGE,
            outgoing = text(
                text = OUTGOING,
                id = PERSISTENT_ID,
                extensions = listOf(extension),
                transitionOut = fade(duration = TRANSITION_DURATION_MS),
            ),
            incoming = text(
                text = INCOMING,
                id = PERSISTENT_ID,
                visibility = constant(DivVisibility.GONE),
            ),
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
            val snapshot = handler.transitionStateOf(PERSISTENT_ID).snapshots.exiting.single()
            assertEquals(PERSISTENT_ID, snapshot.id)
            assertFalse(snapshot.overlayLayer.isReleased)
            assertTrue(snapshot.overlayLayer.alpha in 0.01f..0.99f)
            snapshot.overlayLayer
        }
        onNodeWithText(INCOMING).assertDoesNotExist()

        mainClock.advanceTimeBy(TRANSITION_DURATION_MS)
        mainClock.advanceTimeByFrame()
        waitForIdle()

        runOnIdle {
            assertEquals(emptySet(), composedIds)
            assertTrue(layer.isReleased)
        }
    }

    @Test
    fun `rendered visible id runs transition out when visibility and state change together`() = runComposeUiTest {
        val composedIds = mutableSetOf<String>()
        val extension = DivExtension(id = TRACKING_EXTENSION_ID)
        val handler = TrackingExtensionHandler(composedIds)
        val visibility = Variable.StringVariable(VISIBILITY_VARIABLE, "visible")
        val state = renderStateChange(
            selector = DivTransitionSelector.STATE_CHANGE,
            outgoing = text(
                text = OUTGOING,
                id = PERSISTENT_ID,
                visibility = visibilityExpression("@{$VISIBILITY_VARIABLE}"),
                extensions = listOf(extension),
                transitionOut = fade(duration = TRANSITION_DURATION_MS),
            ),
            incoming = text(
                text = INCOMING,
                id = PERSISTENT_ID,
                visibility = constant(DivVisibility.GONE),
            ),
            extraVariables = listOf(visibility),
            extensionHandlers = mapOf(
                TRACKING_EXTENSION_ID to handler
            ),
        )

        visibility.set("gone")
        state.set(INCOMING)
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()

        mainClock.advanceTimeBy(TRANSITION_DURATION_MS / 2)
        val layer = runOnIdle {
            assertEquals(emptySet(), composedIds)
            val snapshot = handler.transitionStateOf(PERSISTENT_ID).snapshots.exiting.single()
            assertEquals(PERSISTENT_ID, snapshot.id)
            assertFalse(snapshot.overlayLayer.isReleased)
            assertTrue(snapshot.overlayLayer.alpha in 0.01f..0.99f)
            snapshot.overlayLayer
        }
        onNodeWithText(INCOMING).assertDoesNotExist()

        mainClock.advanceTimeBy(TRANSITION_DURATION_MS)
        mainClock.advanceTimeByFrame()
        waitForIdle()

        runOnIdle {
            assertEquals(emptySet(), composedIds)
            assertTrue(layer.isReleased)
        }
    }

    @Test
    fun `common descendant releases outgoing ancestor capture`() = runComposeUiTest {
        val common = text(
            text = INCOMING,
            id = PERSISTENT_ID,
            transitionTriggers = listOf(DivTransitionTrigger.DATA_CHANGE),
        ).value()
        val descendant = text(
            text = OUTGOING,
            id = DESCENDANT,
            transitionOut = fade(duration = TRANSITION_DURATION_MS),
        ).value()
        val transitionState = StateChangeTransitionState().apply {
            updateCurrentLayout(
                DESCENDANT,
                StateChangeLayoutState(
                    sceneSize = IntSize(100, 100),
                    bounds = ElementBounds(Offset.Zero, IntSize(40, 40)),
                    positionInRoot = Offset.Zero,
                ),
            )
            captureExitValues(setOf(DESCENDANT))
        }
        var commonTransition: StateChangeTransitionModifier? = null
        var descendantTransition: StateChangeTransitionModifier? = null
        setContentWithLocalComponent {
            AnimatedVisibility(visible = true) {
                val boundaryVisibility = remember { DivVisibilityState() }
                CompositionLocalProvider(
                    LocalStateChangeTransitionContext provides StateChangeTransitionContext(
                        scope = StateChangeTransitionScope(
                            enterScope = this,
                            exitScope = this,
                            enteringIds = emptySet(),
                            exitingIds = setOf(DESCENDANT),
                            commonIds = setOf(PERSISTENT_ID),
                            transitionState = transitionState,
                            boundaryVisibility = boundaryVisibility,
                        ),
                        contentActive = false,
                        overlayCaptured = true,
                    )
                ) {
                    val commonResult = Modifier.applyStateChangeTransition(
                        common,
                        DivVisibility.VISIBLE,
                    )
                    Box(commonResult.modifier.observeDivVisibility(boundaryVisibility)) {
                        val transitionContext = LocalStateChangeTransitionContext.current
                        CompositionLocalProvider(
                            LocalStateChangeTransitionContext provides transitionContext.copy(
                                overlayCaptured =
                                    !commonResult.releasesOverlayCapture || commonResult.capturesOverlay,
                            )
                        ) {
                            val descendantResult = Modifier.applyStateChangeTransition(
                                descendant,
                                DivVisibility.VISIBLE,
                            )
                            SideEffect { descendantTransition = descendantResult }
                            Box(descendantResult.modifier)
                        }
                    }
                    SideEffect { commonTransition = commonResult }
                }
            }
        }

        waitForIdle()
        val commonResult = requireNotNull(commonTransition)
        assertEquals(0f, commonResult.appearanceAlpha)
        assertTrue(commonResult.releasesOverlayCapture)
        assertFalse(commonResult.capturesOverlay)
        assertTrue(requireNotNull(descendantTransition).capturesOverlay)
    }

    @Test
    fun `rapid retarget keeps each outgoing state until its fade finishes`() = runComposeUiTest {
        val composedIds = mutableSetOf<String>()
        val extension = DivExtension(id = TRACKING_EXTENSION_ID)
        val handler = TrackingExtensionHandler(composedIds)
        val state = renderStates(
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
                    stateId = MIDDLE,
                    div = text(
                        text = MIDDLE,
                        id = MIDDLE_ID,
                        extensions = listOf(extension),
                        transitionIn = fade(duration = TRANSITION_DURATION_MS),
                        transitionOut = fade(duration = TRANSITION_DURATION_MS),
                    ),
                ),
                state(
                    stateId = INCOMING,
                    div = text(
                        text = INCOMING,
                        id = INCOMING_ID,
                        extensions = listOf(extension),
                        transitionIn = fade(duration = TRANSITION_DURATION_MS),
                    ),
                ),
            ),
            extensionHandlers = mapOf(
                TRACKING_EXTENSION_ID to handler
            ),
        )

        state.set(MIDDLE)
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(300L)
        val outgoingLayer = runOnIdle {
            handler.transitionStateOf(OUTGOING_ID).snapshots.exiting.single().overlayLayer
        }
        state.set(INCOMING)
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()

        val middleLayer = runOnIdle {
            assertEquals(setOf(INCOMING_ID), composedIds)
            val middleSnapshot = handler.transitionStateOf(MIDDLE_ID).snapshots.exiting.single()
            assertEquals(MIDDLE_ID, middleSnapshot.id)
            assertFalse(outgoingLayer.isReleased)
            assertFalse(middleSnapshot.overlayLayer.isReleased)
            assertTrue(outgoingLayer !== middleSnapshot.overlayLayer)
            assertTrue(outgoingLayer.alpha in 0.01f..0.99f)
            middleSnapshot.overlayLayer
        }

        mainClock.advanceTimeBy(700L)
        waitForIdle()
        runOnIdle {
            assertEquals(setOf(INCOMING_ID), composedIds)
            assertTrue(outgoingLayer.isReleased)
            assertFalse(middleLayer.isReleased)
            assertTrue(middleLayer.alpha in 0.001f..0.99f)
        }

        mainClock.advanceTimeBy(400L)
        waitForIdle()
        runOnIdle {
            assertEquals(setOf(INCOMING_ID), composedIds)
            assertTrue(middleLayer.isReleased)
        }
    }

    @Test
    fun `visibility fade inside a state draws the transition alpha in the state snapshot`() = runComposeUiTest {
        val handler = TrackingExtensionHandler(mutableSetOf())
        val visibility = Variable.StringVariable(VISIBILITY_VARIABLE, "gone")
        renderStates(
            states = listOf(state(
                stateId = OUTGOING,
                div = text(
                    text = MIDDLE,
                    id = MIDDLE_ID,
                    alpha = constant(BASE_ALPHA.toDouble()),
                    extensions = listOf(DivExtension(id = TRACKING_EXTENSION_ID)),
                    visibility = visibilityExpression("@{$VISIBILITY_VARIABLE}"),
                    transitionIn = linearFade(TRANSITION_DURATION_MS, TRANSITION_ALPHA.toDouble()),
                ),
            )),
            extraVariables = listOf(visibility),
            extensionHandlers = mapOf(TRACKING_EXTENSION_ID to handler),
        )

        runOnIdle { visibility.set("visible") }
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        val enterAlpha = runOnIdle { handler.snapshotAlphaOf(MIDDLE_ID) }
        mainClock.advanceTimeBy(TRANSITION_DURATION_MS + 100)
        val finalAlpha = runOnIdle { handler.snapshotAlphaOf(MIDDLE_ID) }

        assertEquals(TRANSITION_ALPHA, enterAlpha, 0.03f)
        assertEquals(BASE_ALPHA, finalAlpha, 0.01f)
    }

    private fun TrackingExtensionHandler.snapshotAlphaOf(id: String): Float =
        requireNotNull(transitionStateOf(id).snapshots.snapshot(id)).baseAlpha

    @Test
    fun `rapid retarget continues fade from current alpha`() = runComposeUiTest {
        val data = text(
            text = MIDDLE,
            id = MIDDLE_ID,
            transitionIn = fade(duration = TRANSITION_DURATION_MS),
            transitionOut = fade(duration = TRANSITION_DURATION_MS),
        ).value()
        val exiting = mutableStateOf(false)
        val transitionState = StateChangeTransitionState()
        lateinit var exitVisibility: MutableTransitionState<Boolean>
        var appearanceAlpha: Float? = null
        mainClock.autoAdvance = false
        setContentWithLocalComponent {
            exitVisibility = remember { MutableTransitionState(true) }
            AnimatedVisibility(
                visibleState = exitVisibility,
                enter = EnterTransition.None,
                exit = ExitTransition.None,
            ) exitContent@ {
                val enterVisibility = remember {
                    MutableTransitionState(false).apply { targetState = true }
                }
                AnimatedVisibility(
                    visibleState = enterVisibility,
                    enter = EnterTransition.None,
                    exit = ExitTransition.None,
                ) enterContent@ {
                    val boundaryVisibility = remember { DivVisibilityState() }
                    CompositionLocalProvider(
                        LocalStateChangeTransitionContext provides StateChangeTransitionContext(
                            scope = StateChangeTransitionScope(
                                enterScope = this@enterContent,
                                exitScope = this@exitContent,
                                enteringIds = if (exiting.value) emptySet() else setOf(MIDDLE_ID),
                                exitingIds = if (exiting.value) setOf(MIDDLE_ID) else emptySet(),
                                transitionState = transitionState,
                                boundaryVisibility = boundaryVisibility,
                            )
                        )
                    ) {
                        val transition = Modifier.applyStateChangeTransition(
                            data,
                            DivVisibility.VISIBLE,
                        )
                        SideEffect { appearanceAlpha = transition.appearanceAlpha }
                        Box(transition.modifier.observeDivVisibility(boundaryVisibility))
                    }
                }
            }
        }

        waitForIdle()
        mainClock.advanceTimeBy(TRANSITION_DURATION_MS / 3)
        waitForIdle()
        var alphaBeforeRetarget = 0f
        runOnIdle {
            alphaBeforeRetarget = requireNotNull(appearanceAlpha)
            transitionState.captureExitValues(setOf(MIDDLE_ID))
            exiting.value = true
            exitVisibility.targetState = false
        }
        mainClock.advanceTimeByFrame()
        waitForIdle()

        val alphaAfterRetarget = requireNotNull(appearanceAlpha)
        assertTrue(alphaBeforeRetarget < 0.8f, "Enter transition did not reach a partial alpha")
        assertTrue(
            abs(alphaBeforeRetarget - alphaAfterRetarget) < 0.1f,
            "Alpha jumped from $alphaBeforeRetarget to $alphaAfterRetarget",
        )
    }

    @Test
    fun `returning to retained state starts a fresh enter lifecycle`() = runComposeUiTest {
        val composedIds = mutableSetOf<String>()
        val extension = DivExtension(id = TRACKING_EXTENSION_ID)
        val handler = TrackingExtensionHandler(composedIds)
        val state = renderStates(
            states = listOf(
                state(
                    stateId = OUTGOING,
                    div = text(
                        text = OUTGOING,
                        id = OUTGOING_ID,
                        extensions = listOf(extension),
                        transitionIn = fade(duration = TRANSITION_DURATION_MS),
                        transitionOut = fade(duration = TRANSITION_DURATION_MS),
                    ),
                ),
                state(
                    stateId = INCOMING,
                    div = text(
                        text = INCOMING,
                        id = INCOMING_ID,
                        extensions = listOf(extension),
                        transitionIn = fade(duration = TRANSITION_DURATION_MS),
                        transitionOut = fade(duration = TRANSITION_DURATION_MS),
                    ),
                ),
            ),
            extensionHandlers = mapOf(TRACKING_EXTENSION_ID to handler),
        )

        state.set(INCOMING)
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(TRANSITION_DURATION_MS / 3)
        val outgoingLayer = runOnIdle {
            handler.transitionStateOf(OUTGOING_ID).snapshots.exiting.single().overlayLayer
        }
        state.set(OUTGOING)
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()

        val incomingLayer = runOnIdle {
            assertEquals(2, handler.compositionsOf(OUTGOING_ID))
            assertEquals(setOf(OUTGOING_ID), composedIds)
            assertTrue(outgoingLayer.isReleased)
            val snapshot = handler.transitionStateOf(INCOMING_ID).snapshots.exiting.single()
            assertEquals(INCOMING_ID, snapshot.id)
            assertFalse(snapshot.overlayLayer.isReleased)
            snapshot.overlayLayer
        }

        mainClock.advanceTimeBy(TRANSITION_DURATION_MS / 2)
        runOnIdle {
            val current = handler.transitionStateOf(OUTGOING_ID)
            current.captureExitValues(setOf(OUTGOING_ID))
            assertTrue(requireNotNull(current.getExitValues(OUTGOING_ID)).alpha in 0.01f..0.99f)
        }

        mainClock.advanceTimeBy(TRANSITION_DURATION_MS)
        mainClock.advanceTimeByFrame()
        runOnIdle {
            assertTrue(incomingLayer.isReleased)
            assertEquals(setOf(OUTGOING_ID), composedIds)
        }
    }

    @Test
    fun `retained outgoing state does not affect active wrap content size`() = runComposeUiTest {
        val state = renderStateChange(
            selector = DivTransitionSelector.STATE_CHANGE,
            outgoing = text(
                text = constant(OUTGOING),
                id = OUTGOING_ID,
                width = fixed(OUTGOING_WIDTH_DP),
                transitionOut = fade(duration = TRANSITION_DURATION_MS),
            ),
            incoming = text(
                text = constant(INCOMING),
                id = INCOMING_ID,
                width = fixed(CONTENT_WIDTH_DP),
            ),
            stateWidth = wrapContentUpTo(MAX_STATE_WIDTH_DP),
        )

        assertStateWidth(OUTGOING_WIDTH_DP)
        state.set(INCOMING)
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()

        assertStateWidth(CONTENT_WIDTH_DP)
    }

    @Test
    fun `retained outgoing state stops observing variable triggers`() = runComposeUiTest {
        val condition = Variable.BooleanVariable(CONDITION_VARIABLE, false)
        val counter = Variable.IntegerVariable(COUNTER_VARIABLE, 1L)
        val outgoing = text(
            text = OUTGOING,
            id = OUTGOING_ID,
            transitionOut = fade(duration = TRANSITION_DURATION_MS),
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
        val state = renderStateChange(
            selector = DivTransitionSelector.STATE_CHANGE,
            outgoing = outgoing,
            extraVariables = listOf(condition, counter),
        )

        state.set(INCOMING)
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        waitForIdle()
        condition.set(true)
        waitForIdle()

        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `retained match parent overlap child stops observing variable triggers`() = runComposeUiTest {
        val condition = Variable.BooleanVariable(CONDITION_VARIABLE, false)
        val counter = Variable.IntegerVariable(COUNTER_VARIABLE, 1L)
        val outgoing = container(
            width = wrapContent(),
            orientation = DivContainer.Orientation.OVERLAP,
            items = listOf(
                text(
                    text = OUTGOING,
                    id = OUTGOING_ID,
                    transitionOut = fade(duration = TRANSITION_DURATION_MS),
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
            ),
        )
        val state = renderStateChange(
            selector = DivTransitionSelector.STATE_CHANGE,
            outgoing = outgoing,
            extraVariables = listOf(condition, counter),
        )

        state.set(INCOMING)
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        condition.set(true)
        waitForIdle()

        assertEquals(1L, counter.getValue())
    }

    @Test
    fun `shared local component stays active after retained owners are disposed`() = runComposeUiTest {
        val condition = Variable.BooleanVariable(CONDITION_VARIABLE, false)
        val counter = Variable.IntegerVariable(COUNTER_VARIABLE, 1L)
        val shared = text(
            text = "shared",
            id = PERSISTENT_ID,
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
        val state = renderStateChange(
            selector = DivTransitionSelector.STATE_CHANGE,
            outgoing = container(
                items = listOf(
                    text(
                        text = OUTGOING,
                        id = OUTGOING_ID,
                        transitionOut = fade(duration = TRANSITION_DURATION_MS),
                    ),
                    shared,
                ),
            ),
            incoming = container(
                items = listOf(
                    text(
                        text = INCOMING,
                        id = INCOMING_ID,
                        transitionIn = fade(duration = TRANSITION_DURATION_MS),
                        transitionOut = fade(duration = TRANSITION_DURATION_MS),
                    ),
                    shared,
                ),
            ),
            extraVariables = listOf(condition, counter),
        )

        state.set(INCOMING)
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(TRANSITION_DURATION_MS / 3)
        state.set(OUTGOING)
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(TRANSITION_DURATION_MS)
        waitForIdle()
        condition.set(true)
        waitForIdle()

        assertEquals(2L, counter.getValue())
    }
}
