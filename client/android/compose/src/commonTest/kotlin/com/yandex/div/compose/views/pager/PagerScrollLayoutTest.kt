package com.yandex.div.compose.views.pager

import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableIntStateOf
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.render.common.pager.PagerItemWindow
import kotlin.test.Test
import kotlin.test.assertEquals

class PagerScrollLayoutTest : ComposeTestBase() {

    @Test
    fun `current page is the initial page before the first layout`() {
        // A centred page 2 of 100 px in a 300 px viewport starts the list at item 1.
        val listState = LazyListState(firstVisibleItemIndex = 1)
        val layout = PagerScrollLayout(
            listState = listState,
            itemWindow = PagerItemWindow(5),
            settledPage = mutableIntStateOf(2),
            snapPosition = SnapPosition.Center,
            pageSize = { null },
            selectedActionsHandler = {},
        )

        assertEquals(2, layout.currentPage)
    }
}
