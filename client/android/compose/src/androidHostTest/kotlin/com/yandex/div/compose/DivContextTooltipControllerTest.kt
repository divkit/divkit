package com.yandex.div.compose

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.di.handleActions
import com.yandex.div.compose.tooltips.DivTooltipEvent
import com.yandex.div.test.data.action
import com.yandex.div.test.data.constant
import com.yandex.div.test.data.data
import com.yandex.div.test.data.hideTooltipAction
import com.yandex.div.test.data.showTooltipAction
import com.yandex.div.test.data.text
import com.yandex.div2.DivAction
import com.yandex.div2.DivData
import com.yandex.div2.DivTooltip
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
class DivContextTooltipControllerTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val requestScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val tooltip = DivTooltip(
        id = TOOLTIP_ID,
        position = constant(DivTooltip.Position.CENTER),
        div = text(text = TOOLTIP_TEXT),
        duration = constant(0L),
    )

    @AfterTest
    fun tearDown() {
        requestScope.cancel()
    }

    @Test
    fun `observes show and dismissal for a card mounted after subscribing`() {
        val isComposed = mutableStateOf(false)
        val card = tooltipCard(action = action(typed = showTooltipAction(id = TOOLTIP_ID)))
        val tooltips = setControlledContent {
            if (isComposed.value) {
                DivView(card)
            }
        }.tooltipController
        val events = mutableListOf<DivTooltipEvent>()
        rule.runOnIdle {
            requestScope.launch(start = CoroutineStart.UNDISPATCHED) {
                tooltips.events.collect { events.add(it) }
            }
            isComposed.value = true
        }

        rule.onNodeWithText(ANCHOR_TEXT).performClick()
        rule.onNodeWithText(TOOLTIP_TEXT).assertIsDisplayed()
        rule.runOnIdle { isComposed.value = false }
        rule.waitForIdle()

        assertEquals(
            listOf(DivTooltipEvent.Shown(CARD_ID, TOOLTIP_ID), DivTooltipEvent.Dismissed(CARD_ID, TOOLTIP_ID)),
            events,
        )
    }

    @Test
    fun `show waits for the layout of a composed anchor`() {
        val card = tooltipCard()
        setControlledContent {
            val tooltips = LocalDivContext.current.tooltipController
            DivView(card)
            DisposableEffect(Unit) {
                val show = requestScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    assertTrue(tooltips.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false))
                }
                assertTrue(show.isActive)
                onDispose { show.cancel() }
            }
        }

        rule.onNodeWithText(TOOLTIP_TEXT).assertIsDisplayed()
    }

    @Test
    fun `show completes immediately when the anchor is missing`() {
        val card = tooltipCard(tooltips = emptyList())
        val tooltips = setControlledContent { DivView(card) }.tooltipController
        var shown: Boolean? = null

        rule.runOnIdle {
            requestScope.launch(start = CoroutineStart.UNDISPATCHED) {
                shown = tooltips.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false)
            }
            assertFalse(assertNotNull(shown))
        }
    }

    @Test
    fun `hide cancels a show before anchor layout`() {
        val card = tooltipCard()
        var shown: Boolean? = null
        setControlledContent {
            val tooltips = LocalDivContext.current.tooltipController
            DivView(card)
            DisposableEffect(Unit) {
                val show = requestScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    shown = tooltips.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false)
                }
                assertTrue(tooltips.hideTooltip(CARD_ID, TOOLTIP_ID))
                onDispose { show.cancel() }
            }
        }

        rule.onNodeWithText(TOOLTIP_TEXT).assertDoesNotExist()
        rule.runOnIdle { assertFalse(assertNotNull(shown)) }
    }

    @Test
    fun `hide tooltip action cancels a show before anchor layout`() {
        val card = tooltipCard()
        val hide = action(typed = hideTooltipAction(TOOLTIP_ID))
        var shown: Boolean? = null
        withTooltipBeforeLayout(card) { divContext ->
            val show = requestScope.launch(start = CoroutineStart.UNDISPATCHED) {
                shown = divContext.tooltipController.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false)
            }
            assertTrue(show.isActive)
            divContext.getViewContext(card).rootLocalComponent.handleActions(
                listOf(hide),
                source = DivActionSource.TRIGGER,
            )
        }

        rule.onNodeWithText(TOOLTIP_TEXT).assertDoesNotExist()
        rule.runOnIdle { assertFalse(assertNotNull(shown)) }
    }

    @Suppress("DEPRECATION")
    @Test
    fun `card controller hide cancels a show before anchor layout`() {
        val card = tooltipCard()
        var shown: Boolean? = null
        withTooltipBeforeLayout(card) { divContext ->
            val show = requestScope.launch(start = CoroutineStart.UNDISPATCHED) {
                shown = divContext.tooltipController.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false)
            }
            assertTrue(show.isActive)
            val cardController = assertNotNull(divContext.getTooltipController(CARD_ID))
            assertTrue(cardController.hideTooltip(TOOLTIP_ID))
        }

        rule.onNodeWithText(TOOLTIP_TEXT).assertDoesNotExist()
        rule.runOnIdle { assertFalse(assertNotNull(shown)) }
    }

    @Test
    fun `cancelling a repeated show keeps the first request before anchor layout`() {
        val card = tooltipCard()
        var shown: Boolean? = null
        withTooltipBeforeLayout(card) { divContext ->
            val tooltips = divContext.tooltipController
            val first = requestScope.launch(start = CoroutineStart.UNDISPATCHED) {
                shown = tooltips.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false)
            }
            assertTrue(first.isActive)
            val second = requestScope.launch(start = CoroutineStart.UNDISPATCHED) {
                tooltips.showTooltip(CARD_ID, TOOLTIP_ID, multiple = false)
            }
            assertTrue(second.isActive)

            second.cancel()
        }

        rule.onNodeWithText(TOOLTIP_TEXT).assertIsDisplayed()
        rule.runOnIdle { assertTrue(assertNotNull(shown)) }
    }

    @Test
    fun `cancel accepts a card context after its view leaves composition`() {
        val isComposed = mutableStateOf(true)
        val card = tooltipCard()
        val tooltips = setControlledContent {
            if (isComposed.value) {
                DivView(card)
            }
        }.tooltipController
        rule.onNodeWithText(ANCHOR_TEXT).assertIsDisplayed()

        rule.runOnIdle { isComposed.value = false }
        rule.onNodeWithText(ANCHOR_TEXT).assertDoesNotExist()

        assertTrue(rule.runOnIdle { tooltips.cancelTooltips(CARD_ID) })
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

    private fun setControlledContent(content: @Composable () -> Unit): DivContext {
        val divContext = DivContext(rule.activity, divConfiguration { reporter = TestReporter() })
        rule.activity.setContentView(
            ComposeView(divContext.component.baseContext).apply {
                setContent {
                    CompositionLocalProvider(LocalDivContext provides divContext, content)
                }
            }
        )
        rule.waitForIdle()
        return divContext
    }

    private fun tooltipCard(
        action: DivAction? = null,
        tooltips: List<DivTooltip> = listOf(tooltip),
    ): DivData = data(
        text(text = ANCHOR_TEXT, action = action, tooltips = tooltips),
        logId = CARD_ID,
    )

    private companion object {
        const val CARD_ID = "test"
        const val TOOLTIP_ID = "tooltip"
        const val ANCHOR_TEXT = "Anchor"
        const val TOOLTIP_TEXT = "Tooltip text"
    }
}
