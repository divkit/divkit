package com.yandex.div.compose.views.tabs

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivSize
import com.yandex.div.model.DivSizeUnitValue
import com.yandex.div.model.DivWrapContentSize
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.matchParent
import com.yandex.div.test.model.separator
import com.yandex.div.test.model.tabItem
import com.yandex.div.test.model.tabs
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The rest of the height behaviour is covered by snapshot cases: `div-tabs/wrap-content-max-size`
 * and `div-tabs/wrap-content-max-size-dynamic-height` show pages wrapping under a bounded tabs
 * height, `div-tabs/match-parent-height-with-paddings` shows an exact height stretching
 * `match_parent` pages. The cap has no golden: the tabs themselves stay within `max_size` either
 * way, only the height the pages are measured with differs.
 */
@OptIn(ExperimentalTestApi::class)
class DivTabsHeightTest : ComposeTestBase() {

    @Test
    fun `max_size caps the height match_parent pages are measured with`() = runComposeUiTest {
        setDivContent(
            configuration = divConfiguration { reporter = TestReporter() },
            content = tabs(
                height = wrapContentUpTo(MAX_SIZE_DP),
                items = listOf(100, 200).mapIndexed { index, contentHeight ->
                    tabItem(
                        div = container(
                            height = matchParent(),
                            id = "page$index",
                            items = listOf(separator(height = fixed(contentHeight)))
                        ),
                        title = "Tab $index"
                    )
                }
            )
        )

        val firstPage = onNode(hasTestTag("page0") and isPlaced()).fetchSemanticsNode()
        val expected = with(density) { (MAX_SIZE_DP - TITLE_ROW_HEIGHT_DP).dp.roundToPx() }
        assertEquals(expected, firstPage.size.height, "first page height")
    }
}

private const val MAX_SIZE_DP = 100

// Default tab_title_style: 12 sp * 1.3 line height + 6 + 6 paddings, plus
// title_paddings.bottom = 8.
private const val TITLE_ROW_HEIGHT_DP = 35

private fun wrapContentUpTo(maxSizeDp: Int): DivSize = DivSize.WrapContent(
    DivWrapContentSize(maxSize = DivSizeUnitValue(value = constant(maxSizeDp.toLong())))
)

// TabsContent subcomposes every measured page a second time without placing that copy.
private fun isPlaced() = SemanticsMatcher("is placed") { it.layoutInfo.isPlaced }
