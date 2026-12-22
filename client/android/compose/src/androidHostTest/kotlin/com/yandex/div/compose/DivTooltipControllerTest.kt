package com.yandex.div.compose

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.di.handleActions
import com.yandex.div.compose.tooltips.DivTooltipController
import com.yandex.div.compose.tooltips.DivTooltipEvent
import com.yandex.div.compose.tooltips.DivTooltipRestrictor
import com.yandex.div.compose.tooltips.DivTooltipShowDecision
import com.yandex.div.compose.tooltips.DivTooltipShowParams
import com.yandex.div.model.Div
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivData
import com.yandex.div.model.DivTooltip
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.data
import com.yandex.div.test.model.hideTooltipAction
import com.yandex.div.test.model.showTooltipAction
import com.yandex.div.test.model.text
import com.yandex.div.test.model.visibilityExpression
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class DivTooltipControllerTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val activity: ComponentActivity
        get() = rule.activity

    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @AfterTest
    fun tearDown() {
        mainScope.cancel()
    }

    @Test
    fun `commands reject an unknown card`() {
        val divContext = DivContext(activity, divConfiguration { reporter = TestReporter() })
        val controller = divContext.tooltipController

        assertFalse(controller.hasTooltip(CARD_ID, TOOLTIP_ID))
        assertFalse(onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) })
        assertFalse(controller.hideTooltip(CARD_ID, TOOLTIP_ID))
        assertFalse(controller.cancelTooltips(CARD_ID))
    }

    @Test
    fun `hasTooltip finds composed anchor`() {
        val divContext = setControlledContent(data(anchor()))
        rule.onNodeWithText("Anchor").assertIsDisplayed()

        assertTrue(divContext.tooltipController.hasTooltip(CARD_ID, TOOLTIP_ID))
    }

    @Test
    fun `hasTooltip is card local`() {
        val firstCard = data(
            anchor(
                label = "First anchor",
                tooltips = listOf(tooltip(FIRST_TOOLTIP_ID, "First tooltip")),
            ),
            logId = FIRST_CARD_ID,
        )
        val secondCard = data(
            anchor(
                label = "Second anchor",
                tooltips = listOf(tooltip(SECOND_TOOLTIP_ID, "Second tooltip")),
            ),
            logId = SECOND_CARD_ID,
        )
        val divContext = setControlledContent(firstCard, secondCard)
        rule.onNodeWithText("First anchor").assertIsDisplayed()
        rule.onNodeWithText("Second anchor").assertIsDisplayed()
        val controller = divContext.tooltipController

        assertTrue(controller.hasTooltip(FIRST_CARD_ID, FIRST_TOOLTIP_ID))
        assertFalse(controller.hasTooltip(FIRST_CARD_ID, SECOND_TOOLTIP_ID))
        assertTrue(controller.hasTooltip(SECOND_CARD_ID, SECOND_TOOLTIP_ID))
        assertFalse(controller.hasTooltip(SECOND_CARD_ID, FIRST_TOOLTIP_ID))
    }

    @Test
    fun `hasTooltip is false after card disposal`() {
        val isComposed = mutableStateOf(true)
        val card = data(anchor())
        val divContext = setControlledContent {
            if (isComposed.value) {
                DivView(card)
            }
        }
        rule.onNodeWithText("Anchor").assertIsDisplayed()
        val controller = divContext.tooltipController

        rule.runOnIdle {
            isComposed.value = false
        }
        rule.onNodeWithText("Anchor").assertDoesNotExist()

        assertFalse(controller.hasTooltip(CARD_ID, TOOLTIP_ID))
    }

    @Test
    fun `hasTooltip is false when anchor leaves composition`() {
        val variableController = DivVariableController()
        val visibility = Variable.StringVariable("visibility", "visible")
        variableController.declare(visibility)
        val divContext = DivContext(
            activity,
            divConfiguration {
                reporter = TestReporter()
                this.variableController = variableController
            },
        )
        activity.setContentView(
            ComposeView(divContext.component.baseContext).apply {
                setContent {
                    CompositionLocalProvider(LocalDivContext provides divContext) {
                        DivView(
                            data(
                                text(
                                    text = "Anchor",
                                    visibility = visibilityExpression("@{visibility}"),
                                    tooltips = listOf(tooltip(TOOLTIP_ID, "Tooltip text")),
                                )
                            )
                        )
                    }
                }
            }
        )
        rule.onNodeWithText("Anchor").assertIsDisplayed()
        assertTrue(divContext.tooltipController.hasTooltip(CARD_ID, TOOLTIP_ID))

        visibility.set("gone")
        rule.onNodeWithText("Anchor").assertDoesNotExist()

        assertFalse(divContext.tooltipController.hasTooltip(CARD_ID, TOOLTIP_ID))
    }

    @Test
    fun `cancel cancels a show before anchor layout`() {
        val card = data(anchor())
        var shown: Boolean? = null
        withTooltipBeforeLayout(card) { divContext ->
            val controller = divContext.tooltipController
            val show = mainScope.launch {
                shown = controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false)
            }
            assertTrue(show.isActive)
            assertTrue(controller.hasTooltip(CARD_ID, TOOLTIP_ID))
            assertTrue(controller.cancelTooltips(CARD_ID))
        }

        rule.onNodeWithText("Tooltip text").assertDoesNotExist()
        rule.runOnIdle { assertFalse(assertNotNull(shown)) }
    }

    @Test
    fun `show result reflects anchor availability`() {
        val divContext = setControlledContent(data(anchor()))
        rule.onNodeWithText("Anchor").assertIsDisplayed()

        val controller = divContext.tooltipController
        assertTrue(onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) })
        assertFalse(onMain { controller.showTooltip(CARD_ID, "missing", multiple = false) })
    }

    @Test
    fun `multiple false rejects a tooltip after it was shown and hidden`() {
        val divContext = setControlledContent(data(anchor()))
        val controller = divContext.tooltipController
        showAndHideTooltip(controller)

        assertFalse(onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) })

        rule.onNodeWithText("Tooltip text").assertDoesNotExist()
    }

    @Test
    fun `multiple true shows a tooltip after it was shown and hidden`() {
        val divContext = setControlledContent(data(anchor()))
        val controller = divContext.tooltipController
        showAndHideTooltip(controller)

        assertTrue(onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = true) })

        rule.onNodeWithText("Tooltip text").assertIsDisplayed()
    }

    @Test
    fun `multiple false rejects a tooltip previously shown with multiple true`() {
        val divContext = setControlledContent(data(anchor()))
        val controller = divContext.tooltipController
        showAndHideTooltip(controller, multiple = true)

        assertFalse(onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) })
    }

    @Test
    fun `showing an active one-time tooltip is accepted without duplication`() {
        val divContext = setControlledContent(data(anchor()))
        val controller = divContext.tooltipController
        onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) }
        rule.onNodeWithText("Tooltip text").assertIsDisplayed()

        assertTrue(onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) })

        rule.onAllNodesWithText("Tooltip text").assertCountEquals(1)
    }

    @Test
    fun `cancel does not allow another one-time show`() {
        val divContext = setControlledContent(data(anchor()))
        val controller = divContext.tooltipController
        onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) }
        rule.onNodeWithText("Tooltip text").assertIsDisplayed()
        onMain { controller.cancelTooltips(CARD_ID) }
        rule.onNodeWithText("Tooltip text").assertDoesNotExist()

        assertFalse(onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) })
    }

    @Test
    fun `request hidden before display does not consume one-time show`() {
        val divContext = setControlledContent(data(anchor()))
        val controller = divContext.tooltipController
        rule.runOnIdle {
            mainScope.launch {
                controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false)
                controller.hideTooltip(CARD_ID, TOOLTIP_ID)
            }
        }
        rule.waitForIdle()

        assertTrue(onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) })

        rule.onNodeWithText("Tooltip text").assertIsDisplayed()
    }

    @Test
    fun `one-time show history is card local`() {
        val firstCard = data(anchor(), logId = FIRST_CARD_ID)
        val secondCard = data(anchor(), logId = SECOND_CARD_ID)
        val divContext = setControlledContent(firstCard, secondCard)
        showAndHideTooltip(divContext.tooltipController, cardId = FIRST_CARD_ID)

        assertTrue(onMain {
            divContext.tooltipController.showTooltip(SECOND_CARD_ID, TOOLTIP_ID, multiple = false)
        })

        rule.onNodeWithText("Tooltip text").assertIsDisplayed()
    }

    @Test
    fun `multiple true keeps tooltip visible when requested during exit`() {
        val divContext = setControlledContent(data(anchor()))
        val controller = divContext.tooltipController
        onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) }
        rule.onNodeWithText("Tooltip text").assertIsDisplayed()
        rule.mainClock.autoAdvance = false
        onMain { controller.hideTooltip(CARD_ID, TOOLTIP_ID) }
        rule.mainClock.advanceTimeByFrame()

        onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = true) }
        rule.mainClock.advanceTimeBy(1000)
        rule.mainClock.autoAdvance = true

        rule.onNodeWithText("Tooltip text").assertIsDisplayed()
        rule.onAllNodesWithText("Tooltip text").assertCountEquals(1)
    }

    @Test
    fun `one-time tooltip is not restored when card returns to composition`() {
        val isComposed = mutableStateOf(true)
        val card = data(anchor())
        val divContext = setControlledContent {
            if (isComposed.value) {
                DivView(card)
            }
        }
        onMain { divContext.tooltipController.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) }
        rule.onNodeWithText("Tooltip text").assertIsDisplayed()
        rule.runOnIdle { isComposed.value = false }
        rule.onNodeWithText("Tooltip text").assertDoesNotExist()

        rule.runOnIdle { isComposed.value = true }

        rule.onNodeWithText("Anchor").assertIsDisplayed()
        rule.onNodeWithText("Tooltip text").assertDoesNotExist()
    }

    @Test
    fun `one-time tooltip is not restored when anchor becomes visible again`() {
        val variableController = DivVariableController()
        val visibility = Variable.StringVariable("visibility", "visible")
        variableController.declare(visibility)
        val divContext = DivContext(
            activity,
            divConfiguration {
                reporter = TestReporter()
                this.variableController = variableController
            },
        )
        val card = data(text(
            text = "Anchor",
            visibility = visibilityExpression("@{visibility}"),
            tooltips = listOf(tooltip(TOOLTIP_ID, "Tooltip text")),
        ))
        activity.setContentView(ComposeView(divContext.component.baseContext).apply {
            setContent {
                CompositionLocalProvider(LocalDivContext provides divContext) { DivView(card) }
            }
        })
        rule.onNodeWithText("Anchor").assertIsDisplayed()
        onMain { divContext.tooltipController.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) }
        rule.onNodeWithText("Tooltip text").assertIsDisplayed()
        visibility.set("gone")
        rule.onNodeWithText("Tooltip text").assertDoesNotExist()

        visibility.set("visible")

        rule.onNodeWithText("Anchor").assertIsDisplayed()
        rule.onNodeWithText("Tooltip text").assertDoesNotExist()
    }

    @Test
    fun `show targets matching card`() {
        val firstCard = data(
            anchor(
                label = "First anchor",
                tooltips = listOf(tooltip(TOOLTIP_ID, "First tooltip")),
            ),
            logId = FIRST_CARD_ID,
        )
        val secondCard = data(
            anchor(
                label = "Second anchor",
                tooltips = listOf(tooltip(TOOLTIP_ID, "Second tooltip")),
            ),
            logId = SECOND_CARD_ID,
        )
        val divContext = setControlledContent(firstCard, secondCard)
        rule.onNodeWithText("First anchor").assertIsDisplayed()
        rule.onNodeWithText("Second anchor").assertIsDisplayed()

        onMain {
            divContext.tooltipController.showTooltip(FIRST_CARD_ID, TOOLTIP_ID, multiple = false)
        }

        rule.onNodeWithText("First tooltip").assertIsDisplayed()
        rule.onNodeWithText("Second tooltip").assertDoesNotExist()
    }

    @Test
    fun `hide removes requested tooltip`() {
        val divContext = setControlledContent(data(anchor()))
        rule.onNodeWithText("Anchor").assertIsDisplayed()
        onMain { divContext.tooltipController.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) }
        rule.onNodeWithText("Tooltip text").assertIsDisplayed()

        onMain { divContext.tooltipController.hideTooltip(CARD_ID, TOOLTIP_ID) }

        rule.onNodeWithText("Tooltip text").assertDoesNotExist()
    }

    @Test
    fun `hide reports whether request was removed`() {
        val divContext = setControlledContent(data(anchor()))
        rule.onNodeWithText("Anchor").assertIsDisplayed()

        val controller = divContext.tooltipController
        onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) }

        assertTrue(onMain { controller.hideTooltip(CARD_ID, TOOLTIP_ID) })
        assertFalse(onMain { controller.hideTooltip(CARD_ID, TOOLTIP_ID) })
    }

    @Test
    fun `cancel removes all requested tooltips`() {
        val divContext = setControlledContent(
            data(
                anchor(
                    tooltips = listOf(
                        tooltip("first", "First tooltip"),
                        tooltip("second", "Second tooltip"),
                    )
                )
            )
        )
        rule.onNodeWithText("Anchor").assertIsDisplayed()
        onMain { divContext.tooltipController.showTooltip(CARD_ID, "first", multiple = true) }
        onMain { divContext.tooltipController.showTooltip(CARD_ID, "second", multiple = true) }
        rule.onNodeWithText("First tooltip").assertIsDisplayed()
        rule.onNodeWithText("Second tooltip").assertIsDisplayed()

        onMain { divContext.tooltipController.cancelTooltips(CARD_ID) }

        rule.onNodeWithText("First tooltip").assertDoesNotExist()
        rule.onNodeWithText("Second tooltip").assertDoesNotExist()
    }

    @Test
    fun `cancel is accepted for a composed card`() {
        val divContext = setControlledContent(data(anchor()))
        rule.onNodeWithText("Anchor").assertIsDisplayed()

        assertTrue(onMain { divContext.tooltipController.cancelTooltips(CARD_ID) })
    }

    @Test
    fun `show fails after card disposal`() {
        val isComposed = mutableStateOf(true)
        val card = data(anchor())
        val divContext = setControlledContent {
            if (isComposed.value) {
                DivView(card)
            }
        }
        rule.onNodeWithText("Anchor").assertIsDisplayed()
        val controller = divContext.tooltipController

        rule.runOnIdle {
            isComposed.value = false
        }
        rule.onNodeWithText("Anchor").assertDoesNotExist()

        assertFalse(onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) })
    }

    @Test
    fun `commands reject a card after its view context is cleared`() {
        val isComposed = mutableStateOf(true)
        val card = data(anchor())
        val divContext = setControlledContent {
            if (isComposed.value) {
                DivView(card)
            }
        }
        rule.onNodeWithText("Anchor").assertIsDisplayed()
        val controller = divContext.tooltipController
        rule.runOnIdle { isComposed.value = false }
        rule.onNodeWithText("Anchor").assertDoesNotExist()

        rule.runOnIdle { divContext.clearViewContext(card) }

        assertFalse(controller.hasTooltip(CARD_ID, TOOLTIP_ID))
        assertFalse(onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) })
        assertFalse(controller.hideTooltip(CARD_ID, TOOLTIP_ID))
        assertFalse(controller.cancelTooltips(CARD_ID))
    }

    @Test
    fun `dismissed event is emitted when controller hides tooltip`() {
        val divContext = setControlledContent(data(anchor()))
        rule.onNodeWithText("Anchor").assertIsDisplayed()
        val controller = divContext.tooltipController
        onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) }
        rule.onNodeWithText("Tooltip text").assertIsDisplayed()
        val events = collectEvents(controller)

        onMain { controller.hideTooltip(CARD_ID, TOOLTIP_ID) }
        rule.waitForIdle()

        assertEquals(listOf(DivTooltipEvent.Dismissed(CARD_ID, TOOLTIP_ID)), events)
    }

    @Test
    fun `controller returns false and publishes no event when host vetoes the show`() {
        val configuration = divConfiguration {
            reporter = TestReporter()
            tooltipRestrictor = DivTooltipRestrictor {
                DivTooltipShowDecision(allowsShow = false)
            }
        }
        val divContext = setControlledContent(configuration) { DivView(data(anchor())) }
        val controller = divContext.tooltipController
        val events = collectEvents(controller)

        assertFalse(onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) })

        rule.onNodeWithText("Tooltip text").assertDoesNotExist()
        assertEquals(emptyList(), events)
    }

    @Test
    fun `controller forwards show parameters and publishes the usual shown event`() {
        val requests = mutableListOf<DivTooltipShowParams>()
        val configuration = divConfiguration {
            reporter = TestReporter()
            tooltipRestrictor = DivTooltipRestrictor {
                requests.add(it)
                DivTooltipShowDecision(allowsShow = true)
            }
        }
        val divContext = setControlledContent(configuration) { DivView(data(anchor())) }
        val controller = divContext.tooltipController
        val events = collectEvents(controller)

        assertTrue(onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = true) })

        rule.onNodeWithText("Tooltip text").assertIsDisplayed()
        val params = requests.single()
        assertEquals(CARD_ID, params.cardId)
        assertEquals(TOOLTIP_ID, params.tooltipId)
        assertTrue(params.multiple)
        assertEquals(listOf(DivTooltipEvent.Shown(CARD_ID, TOOLTIP_ID)), events)
    }

    @Test
    fun `observes show and dismissal for a card mounted after subscribing`() {
        val isComposed = mutableStateOf(false)
        val card = data(anchor(action = action(typed = showTooltipAction(id = TOOLTIP_ID))))
        val tooltips = setControlledContent {
            if (isComposed.value) {
                DivView(card)
            }
        }.tooltipController
        val events = mutableListOf<DivTooltipEvent>()
        rule.runOnIdle {
            mainScope.launch {
                tooltips.events.collect { events.add(it) }
            }
            isComposed.value = true
        }

        rule.onNodeWithText("Anchor").performClick()
        rule.onNodeWithText("Tooltip text").assertIsDisplayed()
        rule.runOnIdle { isComposed.value = false }
        rule.waitForIdle()

        assertEquals(
            listOf(
                DivTooltipEvent.Shown(CARD_ID, TOOLTIP_ID),
                DivTooltipEvent.Dismissed(CARD_ID, TOOLTIP_ID),
            ),
            events,
        )
    }

    @Test
    fun `show waits for the layout of a composed anchor`() {
        val card = data(anchor())
        setControlledContent {
            val tooltips = LocalDivContext.current.tooltipController
            DivView(card)
            DisposableEffect(Unit) {
                val show = mainScope.launch {
                    assertTrue(tooltips.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false))
                }
                assertTrue(show.isActive)
                onDispose { show.cancel() }
            }
        }

        rule.onNodeWithText("Tooltip text").assertIsDisplayed()
    }

    @Test
    fun `show completes immediately when the anchor is missing`() {
        val card = data(anchor(tooltips = emptyList()))
        val tooltips = setControlledContent { DivView(card) }.tooltipController
        var shown: Boolean? = null

        rule.runOnIdle {
            mainScope.launch {
                shown = tooltips.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false)
            }
            assertFalse(assertNotNull(shown))
        }
    }

    @Test
    fun `hide cancels a show before anchor layout`() {
        val card = data(anchor())
        var shown: Boolean? = null
        setControlledContent {
            val tooltips = LocalDivContext.current.tooltipController
            DivView(card)
            DisposableEffect(Unit) {
                val show = mainScope.launch {
                    shown = tooltips.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false)
                }
                assertTrue(tooltips.hideTooltip(CARD_ID, TOOLTIP_ID))
                onDispose { show.cancel() }
            }
        }

        rule.onNodeWithText("Tooltip text").assertDoesNotExist()
        rule.runOnIdle { assertFalse(assertNotNull(shown)) }
    }

    @Test
    fun `hide tooltip action cancels a show before anchor layout`() {
        val card = data(anchor())
        val hide = action(typed = hideTooltipAction(TOOLTIP_ID))
        var shown: Boolean? = null
        withTooltipBeforeLayout(card) { divContext ->
            val controller = divContext.tooltipController
            val show = mainScope.launch {
                shown = controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false)
            }
            assertTrue(show.isActive)
            divContext.getViewContext(card).rootLocalComponent.handleActions(
                listOf(hide),
                source = DivActionSource.TRIGGER,
            )
        }

        rule.onNodeWithText("Tooltip text").assertDoesNotExist()
        rule.runOnIdle { assertFalse(assertNotNull(shown)) }
    }

    @Test
    fun `cancelling a repeated show keeps the first request before anchor layout`() {
        val card = data(anchor())
        var shown: Boolean? = null
        withTooltipBeforeLayout(card) { divContext ->
            val tooltips = divContext.tooltipController
            val first = mainScope.launch {
                shown = tooltips.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false)
            }
            assertTrue(first.isActive)
            val second = mainScope.launch {
                tooltips.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false)
            }
            assertTrue(second.isActive)

            second.cancel()
        }

        rule.onNodeWithText("Tooltip text").assertIsDisplayed()
        rule.runOnIdle { assertTrue(assertNotNull(shown)) }
    }

    @Test
    fun `cancel accepts a card context after its view leaves composition`() {
        val isComposed = mutableStateOf(true)
        val card = data(anchor())
        val tooltips = setControlledContent {
            if (isComposed.value) {
                DivView(card)
            }
        }.tooltipController
        rule.onNodeWithText("Anchor").assertIsDisplayed()

        rule.runOnIdle { isComposed.value = false }
        rule.onNodeWithText("Anchor").assertDoesNotExist()

        assertTrue(rule.runOnIdle { tooltips.cancelTooltips(CARD_ID) })
    }

    @Test
    fun `hasDisplayedTooltips is true during the exit animation`() {
        val controller = setControlledContent(data(anchor())).tooltipController
        onMain { controller.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false) }
        rule.onNodeWithText("Tooltip text").assertIsDisplayed()
        rule.mainClock.autoAdvance = false

        onMain { controller.hideTooltip(CARD_ID, TOOLTIP_ID) }
        rule.mainClock.advanceTimeByFrame()

        assertTrue(rule.runOnIdle { controller.hasDisplayedTooltips(CARD_ID) })
    }

    @Test
    fun `hasDisplayedTooltips is false after the tooltip is dismissed`() {
        val controller = setControlledContent(data(anchor())).tooltipController

        showAndHideTooltip(controller)

        assertFalse(rule.runOnIdle { controller.hasDisplayedTooltips(CARD_ID) })
    }

    @Test
    fun `hasDisplayedTooltips is false after the card leaves composition`() {
        val isComposed = mutableStateOf(true)
        val card = data(anchor(action = action(typed = showTooltipAction(id = TOOLTIP_ID))))
        val tooltips = setControlledContent {
            if (isComposed.value) {
                DivView(card)
            }
        }.tooltipController
        rule.onNodeWithText("Anchor").performClick()
        rule.onNodeWithText("Tooltip text").assertIsDisplayed()

        rule.runOnIdle { isComposed.value = false }

        assertFalse(rule.runOnIdle { tooltips.hasDisplayedTooltips(CARD_ID) })
    }

    @Test
    fun `hasDisplayedTooltips is false when an action shows a tooltip without an anchor`() {
        val card = data(anchor(action = action(typed = showTooltipAction(id = "missing"))))
        val controller = setControlledContent(card).tooltipController

        rule.onNodeWithText("Anchor").performClick()

        assertFalse(rule.runOnIdle { controller.hasDisplayedTooltips(CARD_ID) })
    }

    private fun withTooltipBeforeLayout(card: DivData, action: (DivContext) -> Unit) {
        setControlledContent {
            val divContext = LocalDivContext.current
            DivView(card)
            DisposableEffect(Unit) {
                action(divContext)
                onDispose { }
            }
        }
    }

    private fun showAndHideTooltip(
        controller: DivTooltipController,
        multiple: Boolean = false,
        cardId: String = CARD_ID,
    ) {
        onMain { controller.showTooltip(cardId, TOOLTIP_ID, multiple) }
        rule.onNodeWithText("Tooltip text").assertIsDisplayed()
        onMain { controller.hideTooltip(cardId, TOOLTIP_ID) }
        rule.onNodeWithText("Tooltip text").assertDoesNotExist()
    }

    private fun onMain(action: suspend () -> Boolean): Boolean = rule.runOnIdle {
        var result: Boolean? = null
        mainScope.launch {
            result = action()
        }
        assertNotNull(result)
    }

    private fun setControlledContent(vararg data: DivData): DivContext {
        return setControlledContent {
            Column {
                data.forEach { DivView(it) }
            }
        }
    }

    private fun setControlledContent(
        configuration: DivConfiguration = divConfiguration { reporter = TestReporter() },
        content: @Composable () -> Unit,
    ): DivContext {
        val divContext = DivContext(activity, configuration)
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

    private fun collectEvents(controller: DivTooltipController): List<DivTooltipEvent> {
        val events = mutableListOf<DivTooltipEvent>()
        rule.runOnIdle {
            mainScope.launch {
                controller.events.collect { events.add(it) }
            }
        }
        return events
    }

    private fun anchor(
        label: String = "Anchor",
        action: DivAction? = null,
        tooltips: List<DivTooltip> = listOf(tooltip(TOOLTIP_ID, "Tooltip text")),
    ): Div = text(
        text = label,
        action = action,
        tooltips = tooltips,
    )

    private fun tooltip(id: String, label: String) = DivTooltip(
        id = id,
        position = constant(DivTooltip.Position.CENTER),
        div = text(text = label),
        duration = constant(0L),
    )

    private companion object {
        const val CARD_ID = "test"
        const val FIRST_CARD_ID = "first"
        const val FIRST_TOOLTIP_ID = "first_tooltip"
        const val SECOND_CARD_ID = "second"
        const val SECOND_TOOLTIP_ID = "second_tooltip"
        const val TOOLTIP_ID = "tooltip"
    }
}
