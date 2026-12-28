package com.yandex.div.compose.views.pager

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.model.Div
import com.yandex.div.model.DivEdgeInsets
import com.yandex.div.model.DivFixedSize
import com.yandex.div.model.DivPageContentSize
import com.yandex.div.model.DivPageSize
import com.yandex.div.model.DivPager
import com.yandex.div.model.DivPagerLayoutMode
import com.yandex.div.model.DivPercentageSize
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.data
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.matchParent
import com.yandex.div.test.model.text
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PagerPageResizeTest : ComposeTestBase() {
    private val actionHandler = TestExternalActionHandler()
    private val resizedPageWidth = Variable.IntegerVariable("resized_page_width", 100)
    private val itemSpacing = Variable.IntegerVariable("item_spacing", 0)
    private val startPadding = Variable.IntegerVariable("start_padding", 0)
    private val pagerWidth = Variable.IntegerVariable("pager_width", 300)

    @Test
    fun `resized current page returns to the snap position`() = runComposeUiTest {
        setPagerContent(pageCount = 5, defaultItem = 2, resizedPage = 2)

        resizedPageWidth.set(160)
        waitForIdle()

        assertEquals(0f, distanceToPagerCenter("item2"), absoluteTolerance = 0.5f)
    }

    @Test
    fun `resize that brings the next page closer to the snap position keeps the selected page`() =
        runComposeUiTest {
            resizedPageWidth.set(200)
            setPagerContent(pageCount = 3, defaultItem = 0, resizedPage = 0)

            resizedPageWidth.set(100)
            waitForIdle()

            assertTrue(distanceToPagerCenter("item1") < distanceToPagerCenter("item0"))
            assertEquals(listOf("0"), selectedPages())
        }

    @Test
    fun `previous page that shrinks out of the viewport keeps the selected page at the snap position`() =
        runComposeUiTest {
            resizedPageWidth.set(250)
            itemSpacing.set(10)
            setPagerContent(pageCount = 5, defaultItem = 1, resizedPage = 0)

            resizedPageWidth.set(100)
            waitForIdle()

            assertEquals(0f, distanceToPagerCenter("item1"), absoluteTolerance = 0.5f)
            assertEquals(listOf("1"), selectedPages())
        }

    @Test
    fun `scroll without animation frames reaches a page resized while it was out of the composition`() =
        runComposeUiTest {
            setPagerContent(pageCount = 12, defaultItem = 0, resizedPage = 0)
            onNode(hasScrollToIndexAction()).performScrollToIndex(6)
            waitForIdle()
            resizedPageWidth.set(250)
            waitForIdle()

            onNode(hasScrollToIndexAction()).performScrollToIndex(0)
            waitForIdle()

            assertEquals(listOf("0", "7", "0"), selectedPages())
        }

    @Test
    fun `scrolled current page stays centered and selected when item spacing changes`() =
        runComposeUiTest {
            scrollToMiddlePage(DivPagerLayoutMode.PageContentSize(DivPageContentSize()))

            itemSpacing.set(120)
            waitForIdle()

            assertEquals(0f, distanceToPagerCenter("item2"), absoluteTolerance = 0.5f)
            assertEquals(listOf("1", "2"), selectedPages())
        }

    @Test
    fun `spacing change before layout preserves the scrolled page and selected actions`() =
        runComposeUiTest {
            val measurePager = mutableStateOf(true)
            scrollToMiddlePage(
                DivPagerLayoutMode.PageContentSize(DivPageContentSize()),
                measurePager,
            )

            runOnIdle { measurePager.value = false }
            waitForIdle()
            runOnIdle { itemSpacing.set(120) }
            waitForIdle()
            runOnIdle { measurePager.value = true }
            waitForIdle()

            assertEquals(0f, distanceToPagerCenter("item2"), absoluteTolerance = 0.5f)
            assertEquals(listOf("1", "2"), selectedPages())
        }

    @Test
    fun `scrolled current page stays centered and selected when padding changes`() =
        runComposeUiTest {
            scrollToMiddlePage()

            startPadding.set(120)
            waitForIdle()

            assertEquals(0f, distanceToPagerCenter("item2"), absoluteTolerance = 0.5f)
            assertEquals(listOf("1", "2"), selectedPages())
        }

    @Test
    fun `scrolled current page stays centered and selected when pager size changes`() =
        runComposeUiTest {
            scrollToMiddlePage()

            pagerWidth.set(200)
            waitForIdle()

            assertEquals(0f, distanceToPagerCenter("item2"), absoluteTolerance = 0.5f)
            assertEquals(listOf("1", "2"), selectedPages())
        }

    private fun ComposeUiTest.scrollToMiddlePage(
        layoutMode: DivPagerLayoutMode = DivPagerLayoutMode.PageSize(
            DivPageSize(pageWidth = DivPercentageSize(value = constant(50.0)))
        ),
        measurePager: State<Boolean>? = null,
    ) {
        setPagerContent(
            pageCount = 7,
            defaultItem = 1,
            resizedPage = 2,
            layoutMode = layoutMode,
            measurePager = measurePager,
        )
        onNodeWithTag("pager").performTouchInput { swipeLeft() }
        waitForIdle()
        assertEquals(listOf("1", "2"), selectedPages())
    }

    private fun ComposeUiTest.setPagerContent(
        pageCount: Int,
        defaultItem: Int,
        resizedPage: Int,
        layoutMode: DivPagerLayoutMode = DivPagerLayoutMode.PageContentSize(DivPageContentSize()),
        measurePager: State<Boolean>? = null,
    ) {
        val data = data(
            Div.Pager(
                value = DivPager(
                    defaultItem = constant(defaultItem.toLong()),
                    height = fixed(100),
                    id = "pager",
                    itemSpacing = DivFixedSize(value = intExpression("@{item_spacing}")),
                    paddings = DivEdgeInsets(left = intExpression("@{start_padding}")),
                    items = List(pageCount) { index ->
                        text(
                            height = fixed(100),
                            id = "item$index",
                            selectedActions = listOf(
                                action(url = "divkit-test://select?page=$index"),
                            ),
                            text = constant(index.toString()),
                            width = if (layoutMode is DivPagerLayoutMode.PageSize) {
                                matchParent()
                            } else if (index == resizedPage) {
                                fixed(intExpression("@{resized_page_width}"))
                            } else {
                                fixed(100)
                            },
                        )
                    },
                    layoutMode = layoutMode,
                    scrollAxisAlignment = constant(DivPager.ItemAlignment.CENTER),
                    width = fixed(intExpression("@{pager_width}")),
                )
            )
        )
        val configuration = divConfiguration {
            actionHandler = this@PagerPageResizeTest.actionHandler
            reporter = TestReporter()
            variableController = DivVariableController().apply {
                declare(resizedPageWidth)
                declare(itemSpacing)
                declare(startPadding)
                declare(pagerWidth)
            }
        }
        setContentWithDivContext(configuration) {
            if (measurePager == null) {
                DivView(data = data)
            } else {
                Layout(
                    modifier = Modifier.size(300.dp, 100.dp),
                    content = { DivView(data = data) },
                ) { measurables, constraints ->
                    val pager = if (measurePager.value) {
                        measurables.single().measure(constraints)
                    } else {
                        null
                    }
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        pager?.placeRelative(0, 0)
                    }
                }
            }
        }
    }

    private fun ComposeUiTest.distanceToPagerCenter(tag: String): Float {
        val pagerCenter = onNodeWithTag("pager").fetchSemanticsNode().boundsInRoot.center.x
        return abs(onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.center.x - pagerCenter)
    }

    private fun selectedPages(): List<String?> = actionHandler.handledActions
        .filter { it.source == DivActionSource.SELECTION }
        .map { it.url?.getQueryParameter("page") }
}
