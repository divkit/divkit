package com.yandex.div.compose.tooltips

import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.createLocalComponent
import com.yandex.div.model.DivTooltip
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TooltipStateStorageTest : ComposeTestBase() {
    private val requests = mutableListOf<DivTooltipShowParams>()
    private val storage = TooltipStateStorage(
        cardId = "card",
        tooltipRestrictor = {
            requests.add(it)
            DivTooltipShowDecision(allowsShow = true)
        },
    )

    @Test
    fun `showing another tooltip keeps the first requested`() {
        storage.show(TOOLTIP_ID)
        storage.onShown(TOOLTIP_ID)

        storage.show("second")

        assertEquals(setOf(TOOLTIP_ID, "second"), storage.shownTooltipIds().toSet())
    }

    @Test
    fun `cancelling an unshown request does not consume its first show`() {
        storage.show(TOOLTIP_ID)
        storage.cancelAll()

        assertTrue(storage.show(TOOLTIP_ID))
    }

    @Test
    fun `unregister keeps replacement entry`() {
        val original = entry()
        val replacement = entry()
        storage.register(original)
        storage.register(replacement)

        storage.unregister(original)

        assertSame(replacement, storage.getAnchor(TOOLTIP_ID))
    }

    @Test
    fun `host policy cannot override one-time show history`() {
        storage.onShown(TOOLTIP_ID)

        assertFalse(storage.show(TOOLTIP_ID, multiple = false))
        assertEquals(emptyList(), requests)
    }

    private fun entry() = TooltipAnchorEntry(
        tooltip = DivTooltip(
            id = TOOLTIP_ID,
            position = constant(DivTooltip.Position.CENTER),
            div = text(text = "Tooltip"),
        ),
        localComponent = createLocalComponent(),
    )

    private companion object {
        const val TOOLTIP_ID = "tooltip"
    }
}
