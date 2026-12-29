package com.yandex.div.compose.views.pager

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.NativeGraphicsComposeTestBase
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivPager
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.matchParent
import com.yandex.div.test.model.pageSize
import com.yandex.div.test.model.pager
import com.yandex.div.test.model.state
import com.yandex.div.test.model.text
import com.yandex.div.test.model.visibilityExpression
import com.yandex.div.test.model.wrapContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Robolectric uses NATIVE graphics to measure the change in text height when the three-line
// limit is removed. The pager should grow to fit all five lines.
@OptIn(ExperimentalTestApi::class)
class PagerCrossAxisSizeTest : NativeGraphicsComposeTestBase() {
    private val actionHandler = TestExternalActionHandler()
    private val crossSize = Variable.IntegerVariable("cross_size", 100)
    private val contentSize = Variable.IntegerVariable("content_size", 0)
    private val firstContentSize = Variable.IntegerVariable("first_content_size", 0)
    private val tallPageVisibility = Variable.StringVariable("tall_page_visibility", "visible")

    @Test
    fun `wrap_content pager grows with its page`() = runComposeUiTest {
        setPagerContent(pagerWithMatchParentPage())

        crossSize.set(200)
        waitForIdle()

        onNodeWithTag("pager").assertHeightIsEqualTo(200.dp)
    }

    @Test
    fun `wrap_content pager shrinks with its page`() = runComposeUiTest {
        crossSize.set(200)
        setPagerContent(pagerWithMatchParentPage())

        crossSize.set(100)
        waitForIdle()

        onNodeWithTag("pager").assertHeightIsEqualTo(100.dp)
    }

    @Test
    fun `match_parent page stretches to the largest page`() = runComposeUiTest {
        setPagerContent(pagerWithMatchParentPage())

        onNodeWithTag("match_parent_page").assertHeightIsEqualTo(100.dp)
    }

    @Test
    fun `match_parent page content larger than the other pages grows the pager`() = runComposeUiTest {
        setPagerContent(pagerWithMatchParentPage())

        contentSize.set(150)
        waitForIdle()

        onNodeWithTag("pager").assertHeightIsEqualTo(150.dp)
    }

    @Test
    fun `match_parent page content shrinking after growth shrinks the pager`() = runComposeUiTest {
        setPagerContent(pagerWithMatchParentPage())
        contentSize.set(150)
        waitForIdle()

        contentSize.set(50)
        waitForIdle()

        onNodeWithTag("pager").assertHeightIsEqualTo(100.dp)
    }

    @Test
    fun `match_parent pages that expanded in turn shrink the pager to their content`() = runComposeUiTest {
        firstContentSize.set(50)
        contentSize.set(50)
        setPagerContent(pagerWithTwoMatchParentPages())
        for (size in listOf(firstContentSize, contentSize)) {
            size.set(200)
            waitForIdle()
            size.set(50)
            waitForIdle()
        }

        crossSize.set(10)
        waitForIdle()

        onNodeWithTag("pager").assertHeightIsEqualTo(50.dp)
    }

    @Test
    fun `expanding the text of the current page grows the pager`() = runComposeUiTest {
        setPagerContent(expandablePager())
        val collapsedHeight = heightOf("pager")

        onNodeWithTag("expand_2").performClick()
        waitForIdle()

        assertTrue(heightOf("pager") > collapsedHeight, "Pager height stays at $collapsedHeight px")
    }

    @Test
    fun `expanding the text of the current page grows the pager to fit the page`() = runComposeUiTest {
        setPagerContent(expandablePager())

        onNodeWithTag("expand_2").performClick()
        waitForIdle()

        val buttonBottom = unclippedBottomOf("collapse_2")
        val pagerBottom = unclippedBottomOf("pager")
        assertTrue(buttonBottom <= pagerBottom, "COLLAPSE ends at $buttonBottom px, below the pager bottom at $pagerBottom px")
    }

    @Test
    fun `collapsing the expanded text shrinks the pager back`() = runComposeUiTest {
        setPagerContent(expandablePager())
        val collapsedHeight = heightOf("pager")
        onNodeWithTag("expand_2").performClick()
        waitForIdle()

        onNodeWithTag("collapse_2").performClick()
        waitForIdle()

        assertEquals(collapsedHeight, heightOf("pager"))
    }

    @Test
    fun `expanding the text keeps the selected page`() = runComposeUiTest {
        setPagerContent(expandablePager())

        onNodeWithTag("expand_2").performClick()
        waitForIdle()

        assertEquals(listOf("2"), selectedPages())
    }

    @Test
    fun `wrap_content vertical pager grows with its page`() = runComposeUiTest {
        setPagerContent(verticalPagerWithMatchParentPage())

        crossSize.set(200)
        waitForIdle()

        onNodeWithTag("pager").assertWidthIsEqualTo(200.dp)
    }

    @Test
    fun `match_parent page of a vertical pager stretches to the widest page`() = runComposeUiTest {
        setPagerContent(verticalPagerWithMatchParentPage())

        onNodeWithTag("match_parent_page").assertWidthIsEqualTo(100.dp)
    }

    @Test
    fun `wrap_content pager shrinks when its tallest page is hidden`() = runComposeUiTest {
        setPagerContent(
            pager(
                id = "pager",
                items = listOf(
                    text(height = fixed(100), text = constant("0")),
                    text(
                        height = fixed(200),
                        text = constant("1"),
                        visibility = visibilityExpression("@{tall_page_visibility}"),
                    ),
                ),
            )
        )

        tallPageVisibility.set("gone")
        waitForIdle()

        onNodeWithTag("pager").assertHeightIsEqualTo(100.dp)
    }

    @Test
    fun `wrap_content pager counts the page next to the viewport`() = runComposeUiTest {
        setPagerContent(
            pager(
                id = "pager",
                items = listOf(100, 100, 300).mapIndexed { index, height ->
                    text(height = fixed(height), text = constant(index.toString()))
                },
                layoutMode = pageSize(80.0),
                scrollAxisAlignment = DivPager.ItemAlignment.START,
            )
        )

        onNodeWithTag("pager").assertHeightIsEqualTo(300.dp)
    }

    @Test
    fun `page resize keeps the selected page`() = runComposeUiTest {
        setPagerContent(
            pager(
                defaultItem = 1,
                id = "pager",
                items = List(3) { index ->
                    text(
                        height = if (index == 1) fixed(intExpression("@{cross_size}")) else fixed(100),
                        selectedActions = listOf(action(url = "divkit-test://select?page=$index")),
                        text = constant(index.toString()),
                    )
                },
            )
        )

        crossSize.set(200)
        waitForIdle()

        assertEquals(listOf("1"), selectedPages())
    }

    private fun pagerWithMatchParentPage(): Div = pager(
        id = "pager",
        items = listOf(
            text(height = fixed(intExpression("@{cross_size}")), text = constant("0")),
            container(
                height = matchParent(),
                id = "match_parent_page",
                items = listOf(
                    text(height = fixed(intExpression("@{content_size}")), text = constant("1")),
                ),
            ),
        ),
    )

    private fun pagerWithTwoMatchParentPages(): Div = pager(
        defaultItem = 1,
        id = "pager",
        items = listOf(
            text(height = fixed(intExpression("@{cross_size}")), text = constant("0")),
            matchParentPage(contentSize = "first_content_size"),
            matchParentPage(contentSize = "content_size"),
        ),
    )

    private fun matchParentPage(contentSize: String): Div = container(
        height = matchParent(),
        items = listOf(
            text(height = fixed(intExpression("@{$contentSize}")), text = constant(contentSize)),
        ),
    )

    private fun expandablePager(): Div = pager(
        defaultItem = 2,
        id = "pager",
        infiniteScroll = true,
        items = List(3) { index ->
            container(
                items = listOf(
                    state(
                        id = "content_$index",
                        states = listOf(
                            state(stateId = "collapsed", div = text(maxLines = 3, text = constant(PAGE_TEXT))),
                            state(stateId = "expanded", div = text(text = constant(PAGE_TEXT))),
                        ),
                    ),
                    text(
                        actions = listOf(action(url = "div-action://set_state?state_id=0/content_$index/expanded")),
                        id = "expand_$index",
                        text = constant("EXPAND"),
                    ),
                    text(
                        actions = listOf(action(url = "div-action://set_state?state_id=0/content_$index/collapsed")),
                        id = "collapse_$index",
                        text = constant("COLLAPSE"),
                    ),
                ),
                selectedActions = listOf(action(url = "divkit-test://select?page=$index")),
            )
        },
        layoutMode = pageSize(80.0),
    )

    private fun verticalPagerWithMatchParentPage(): Div = pager(
        height = fixed(300),
        id = "pager",
        items = listOf(
            text(height = fixed(120), text = constant("0"), width = fixed(intExpression("@{cross_size}"))),
            container(height = fixed(120), id = "match_parent_page"),
        ),
        orientation = DivPager.Orientation.VERTICAL,
        width = wrapContent(),
    )

    private fun ComposeUiTest.setPagerContent(pager: Div) {
        val configuration = divConfiguration {
            actionHandler = this@PagerCrossAxisSizeTest.actionHandler
            reporter = TestReporter()
            variableController = DivVariableController().apply {
                declare(crossSize)
                declare(contentSize)
                declare(firstContentSize)
                declare(tallPageVisibility)
            }
        }
        setDivContent(configuration, pager)
    }

    private fun ComposeUiTest.unclippedBottomOf(tag: String): Float {
        val node = onNodeWithTag(tag).fetchSemanticsNode()
        return node.positionInRoot.y + node.size.height
    }

    private fun ComposeUiTest.heightOf(tag: String): Int = onNodeWithTag(tag).fetchSemanticsNode().size.height

    private fun selectedPages(): List<String?> = actionHandler.handledActions
        .filter { it.source == DivActionSource.SELECTION }
        .map { it.url?.getQueryParameter("page") }
}

private const val PAGE_TEXT = "First line\nSecond line\nThird line\nFourth line\nFifth line"
