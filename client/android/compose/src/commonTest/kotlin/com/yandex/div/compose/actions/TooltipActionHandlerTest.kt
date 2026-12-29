package com.yandex.div.compose.actions

import com.yandex.div.compose.createLocalComponent
import com.yandex.div.compose.tooltips.DivTooltipRestrictor
import com.yandex.div.compose.tooltips.DivTooltipShowDecision
import com.yandex.div.compose.tooltips.DivTooltipShowParams
import com.yandex.div.test.model.action
import com.yandex.div.test.model.hideTooltipAction
import com.yandex.div.test.model.showTooltipAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TooltipActionHandlerTest : ActionHandlerTestBase() {
    private var restrictor = DivTooltipRestrictor {
        DivTooltipShowDecision(allowsShow = true)
    }

    override val root = createLocalComponent {
        reporter = this@TooltipActionHandlerTest.reporter
        tooltipRestrictor = DivTooltipRestrictor { restrictor.decideShow(it) }
    }

    private val tooltipStateStorage = root.tooltipStateStorage

    @Test
    fun `show tooltip action shows tooltip`() {
        handle(
            action(typed = showTooltipAction(id = "tooltip1"))
        )

        assertEquals(listOf("tooltip1"), tooltipStateStorage.shownTooltipIds())
    }

    @Test
    fun `hide tooltip action hides tooltip`() {
        tooltipStateStorage.show("tooltip1")
        tooltipStateStorage.show("tooltip2")

        handle(
            action(typed = hideTooltipAction(id = "tooltip1"))
        )

        assertEquals(listOf("tooltip2"), tooltipStateStorage.shownTooltipIds())
    }

    @Test
    fun `show_tooltip div-action shows tooltip`() {
        handle(
            action(url = "div-action://show_tooltip?id=tooltip1")
        )

        assertEquals(listOf("tooltip1"), tooltipStateStorage.shownTooltipIds())
    }

    @Test
    fun `hide_tooltip div-action hides tooltip`() {
        tooltipStateStorage.show("tooltip1")
        tooltipStateStorage.show("tooltip2")

        handle(
            action(url = "div-action://hide_tooltip?id=tooltip1")
        )

        assertEquals(listOf("tooltip2"), tooltipStateStorage.shownTooltipIds())
    }

    @Test
    fun `typed action without multiple does not repeat a shown tooltip`() {
        tooltipStateStorage.onShown("tooltip1")

        handle(action(typed = showTooltipAction(id = "tooltip1")))

        assertEquals(emptyList(), tooltipStateStorage.shownTooltipIds())
    }

    @Test
    fun `typed multiple false does not repeat a shown tooltip`() {
        tooltipStateStorage.onShown("tooltip1")

        handle(action(typed = showTooltipAction(id = "tooltip1", multiple = false)))

        assertEquals(emptyList(), tooltipStateStorage.shownTooltipIds())
    }

    @Test
    fun `url without multiple does not repeat a shown tooltip`() {
        tooltipStateStorage.onShown("tooltip1")

        handle(action(url = "div-action://show_tooltip?id=tooltip1"))

        assertEquals(emptyList(), tooltipStateStorage.shownTooltipIds())
    }

    @Test
    fun `url multiple true repeats a shown tooltip`() {
        tooltipStateStorage.onShown("tooltip1")

        handle(action(url = "div-action://show_tooltip?id=tooltip1&multiple=true"))

        assertEquals(listOf("tooltip1"), tooltipStateStorage.shownTooltipIds())
    }

    @Test
    fun `typed show tooltip honors host veto`() {
        val requestedIds = mutableListOf<String>()
        restrictor = DivTooltipRestrictor {
            requestedIds.add(it.tooltipId)
            DivTooltipShowDecision(allowsShow = false)
        }

        handle(action(typed = showTooltipAction(id = "tooltip1")))

        assertEquals(listOf("tooltip1"), requestedIds)
        assertEquals(emptyList(), tooltipStateStorage.shownTooltipIds())
    }

    @Test
    fun `url show tooltip forwards multiple to host policy`() {
        val requests = mutableListOf<DivTooltipShowParams>()
        restrictor = DivTooltipRestrictor {
            requests.add(it)
            DivTooltipShowDecision(allowsShow = false)
        }

        handle(action(url = "div-action://show_tooltip?id=tooltip1&multiple=true"))

        assertTrue(requests.single().multiple)
        assertFalse(tooltipStateStorage.isShown("tooltip1"))
    }
}
