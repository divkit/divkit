package com.yandex.div.compose.views.transition

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.custom.DivCustomEnvironment
import com.yandex.div.compose.custom.DivCustomViewFactory
import com.yandex.div.compose.views.state.RetainedStateInteractionBarrier
import com.yandex.div.compose.views.text.DivTextView
import com.yandex.div.model.DivExtension
import com.yandex.div.model.DivTransitionSelector
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.custom
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.setVariableAction
import com.yandex.div.test.model.switch
import com.yandex.div.test.model.text
import com.yandex.div.test.model.textRange
import com.yandex.div.test.model.typedValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DivStateChangeInteractionTest : StateChangeTransitionTestBase() {
    @Test
    fun `retained content clears semantics`() = runComposeUiTest {
        setContent {
            Box(
                Modifier
                    .size(100.dp)
                    .disableRetainedStateInteractions()
            ) {
                Box(
                    Modifier
                        .size(100.dp)
                        .semantics { contentDescription = OUTGOING }
                )
            }
        }

        onNodeWithContentDescription(OUTGOING).assertDoesNotExist()
    }

    @Test
    fun `retained barrier blocks content and allows pointer input to reach parent`() = runComposeUiTest {
        var parentClicked = false
        var retainedClicked = false
        setContent {
            Box(
                Modifier
                    .size(100.dp)
                    .clickable { parentClicked = true }
            ) {
                Box(
                    Modifier.size(100.dp)
                ) {
                    Box(
                        Modifier
                            .size(100.dp)
                            .clickable { retainedClicked = true }
                    )
                    RetainedStateInteractionBarrier()
                }
            }
        }

        onRoot().performTouchInput { click(Offset(50f, 50f)) }
        assertFalse(retainedClicked)
        assertTrue(parentClicked)
    }

    @Test
    fun `retained custom does not receive pointer input`() = runComposeUiTest {
        var clicked = false
        val factory = object : DivCustomViewFactory {
            @Composable
            override fun Content(modifier: Modifier, environment: DivCustomEnvironment) {
                Box(modifier.clickable { clicked = true })
            }
        }
        val state = renderStateChange(
            selector = DivTransitionSelector.STATE_CHANGE,
            customViewFactories = mapOf("clickable" to factory),
            outgoing = custom(
                type = "clickable",
                height = fixed(100),
                id = OUTGOING_ID,
                transitionOut = fade(duration = TRANSITION_DURATION_MS),
                width = fixed(100),
            ),
            incoming = text(
                text = constant(INCOMING),
                height = fixed(100),
                id = INCOMING_ID,
                width = fixed(100),
            ),
        )

        state.set(INCOMING)
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        onRoot().performTouchInput { click(Offset(50f, 50f)) }

        assertFalse(clicked)
    }

    @Test
    fun `retained switch does not toggle and allows pointer input to reach parent`() = runComposeUiTest {
        val checked = Variable.BooleanVariable(CLICKED_VARIABLE, false)
        val composedIds = mutableSetOf<String>()
        val handler = TrackingExtensionHandler(composedIds)
        var parentClicked = false
        val state = renderStateChange(
            selector = DivTransitionSelector.STATE_CHANGE,
            outgoing = switch(
                extensions = listOf(DivExtension(id = TRACKING_EXTENSION_ID)),
                id = OUTGOING_ID,
                isOnVariable = CLICKED_VARIABLE,
                transitionOut = fade(duration = TRANSITION_DURATION_MS),
                width = fixed(100),
                height = fixed(100),
            ),
            incoming = text(text = constant(INCOMING), width = fixed(100), height = fixed(100)),
            extraVariables = listOf(checked),
            extensionHandlers = mapOf(TRACKING_EXTENSION_ID to handler),
            modifier = Modifier.size(100.dp).clickable { parentClicked = true },
        )

        state.set(INCOMING)
        waitForIdle()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        runOnIdle {
            assertEquals(emptySet(), composedIds)
            assertFalse(handler.transitionStateOf(OUTGOING_ID).snapshots.exiting.single().layer.isReleased)
        }

        onRoot().performTouchInput { click(Offset(50f, 50f)) }
        assertEquals(false, checked.getValue())
        assertTrue(parentClicked)
    }

    @Test
    fun `retained text range link does not block active pointer input`() = runComposeUiTest {
        val outgoingClicked = Variable.BooleanVariable(OUTGOING_CLICKED_VARIABLE, false)
        variableController.declare(outgoingClicked)
        val textData = text(
            text = constant(OUTGOING),
            ranges = listOf(
                textRange(
                    start = 0,
                    end = OUTGOING.length.toLong(),
                    actions = listOf(
                        action(
                            typed = setVariableAction(
                                name = OUTGOING_CLICKED_VARIABLE,
                                value = typedValue(true),
                            )
                        )
                    )
                )
            ),
        ).value
        var parentClicked = false
        setContentWithLocalComponent {
            CompositionLocalProvider(
                LocalStateChangeTransitionContext provides StateChangeTransitionContext(
                    contentActive = false,
                ),
            ) {
                Box(
                    Modifier
                        .size(100.dp)
                        .clickable { parentClicked = true }
                ) {
                    DivTextView(
                        modifier = Modifier
                            .size(100.dp)
                            .disableRetainedStateInteractions(),
                        data = textData,
                        focusState = null,
                    )
                }
            }
        }

        onRoot().performTouchInput { click(Offset(50f, 50f)) }

        assertEquals(false, outgoingClicked.getValue())
        assertTrue(parentClicked)
    }

    @Test
    fun `retained selectable text does not block active long tap`() = runComposeUiTest {
        val textData = text(
            text = constant(OUTGOING),
            selectable = true,
        ).value
        var parentLongClicked = false
        setContentWithLocalComponent {
            CompositionLocalProvider(
                LocalStateChangeTransitionContext provides StateChangeTransitionContext(
                    contentActive = false,
                ),
            ) {
                Box(
                    Modifier
                        .size(100.dp)
                        .combinedClickable(
                            onClick = {},
                            onLongClick = { parentLongClicked = true },
                        )
                ) {
                    DivTextView(
                        modifier = Modifier
                            .size(100.dp)
                            .disableRetainedStateInteractions(),
                        data = textData,
                        focusState = null,
                    )
                }
            }
        }

        onRoot().performTouchInput { longClick(Offset(50f, 50f)) }
        assertTrue(parentLongClicked)
    }
}
