package com.yandex.div.compose.views.pager

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivPageContentSize
import com.yandex.div.model.DivPager
import com.yandex.div.model.DivPagerLayoutMode
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.itemAlignmentExpression
import com.yandex.div.test.model.text
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PagerDefaultItemTest : ComposeTestBase() {
    private val alignment = Variable.StringVariable("alignment", "center")
    private val defaultItem = Variable.IntegerVariable("default_item", 1)

    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = DivVariableController().apply {
            declare(alignment)
            declare(defaultItem)
        }
    }

    @Test
    fun `default item expression is only used for initial position`() = runComposeUiTest {
        setPagerContent()

        val pagerBounds = onNodeWithTag("pager").fetchSemanticsNode().boundsInRoot
        val initialItem = onNodeWithTag("item1")
        val initialItemBounds = initialItem.fetchSemanticsNode().boundsInRoot
        assertEquals(pagerBounds.center.x, initialItemBounds.center.x, absoluteTolerance = 0.5f)

        defaultItem.set(0)
        alignment.set("start")
        waitForIdle()

        alignment.set("center")
        waitForIdle()

        val unchangedItemBounds = initialItem.fetchSemanticsNode().boundsInRoot
        assertEquals(pagerBounds.center.x, unchangedItemBounds.center.x, absoluteTolerance = 0.5f)
    }

    @Test
    fun `alignment changes do not return to an offscreen default item after user scroll`() =
        runComposeUiTest {
            setPagerContent()
            onNode(hasScrollToIndexAction()).performScrollToIndex(6)
            val itemStart = onNodeWithTag("item6").fetchSemanticsNode().boundsInRoot.left

            alignment.set("start")
            waitForIdle()

            alignment.set("center")
            waitForIdle()

            assertEquals(
                itemStart,
                onNodeWithTag("item6").fetchSemanticsNode().boundsInRoot.left,
                absoluteTolerance = 0.5f,
            )
        }

    private fun ComposeUiTest.setPagerContent() {
        setDivContent(
            configuration = configuration,
            content = Div.Pager(
                value = DivPager(
                    defaultItem = intExpression("@{default_item}"),
                    height = fixed(100),
                    id = "pager",
                    items = List(10) { index ->
                        text(
                            height = fixed(100),
                            id = "item$index",
                            text = constant(index.toString()),
                            width = fixed(100),
                        )
                    },
                    layoutMode = DivPagerLayoutMode.PageContentSize(DivPageContentSize()),
                    scrollAxisAlignment = itemAlignmentExpression("@{alignment}"),
                    width = fixed(300),
                )
            ),
        )
    }
}
