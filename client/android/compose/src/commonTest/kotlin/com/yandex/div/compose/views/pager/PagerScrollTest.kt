package com.yandex.div.compose.views.pager

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.DivView
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.createDivContext
import com.yandex.div.compose.defaultComponentObserver
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.observer.DivComponentObserver
import com.yandex.div.compose.observer.RecordingComponentObserver
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivActionScrollDestination
import com.yandex.div.model.DivData
import com.yandex.div.model.DivPager
import com.yandex.div.model.IndexDestination
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.data
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.pager
import com.yandex.div.test.model.scrollToAction
import com.yandex.div.test.model.text
import com.yandex.div.test.model.visibilityExpression
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

private const val PAGER_SIZE = 300
private const val TOLERANCE = 0.5f
private const val MAX_SCROLL_START_FRAMES = 200

@OptIn(ExperimentalTestApi::class)
class PagerScrollTest : ComposeTestBase() {
    private val actionHandler = TestExternalActionHandler()
    private val reporter = TestReporter()
    private val hideAll = Variable.BooleanVariable("hide_all", false)
    private val hideSecond = Variable.BooleanVariable("hide_second", false)
    private lateinit var divContext: DivContext
    private lateinit var pagerData: DivData

    @Test
    fun `set_current_item moves to the page`() = runComposeUiTest {
        setPagerContent()

        perform(action(url = "div-action://set_current_item?id=pager&item=2&animated=false"))

        assertPageAtStart(2)
    }

    @Test
    fun `set_current_item animates to the page`() = runComposeUiTest {
        setPagerContent()

        performAnimated(action(url = "div-action://set_current_item?id=pager&item=2"))
        awaitScrollEnd(observedIndex = 0)

        assertPageAtStart(2)
    }

    @Test
    fun `set_next_item counts from the pending instant target`() = runComposeUiTest {
        setPagerContent()

        perform(
            action(url = "div-action://set_current_item?id=pager&item=2&animated=false"),
            action(url = "div-action://set_next_item?id=pager&animated=false"),
        )

        assertPageAtStart(3)
    }

    @Test
    fun `set_next_item counts from the target of a pending animated action`() = runComposeUiTest {
        setPagerContent()

        perform(
            action(url = "div-action://set_current_item?id=pager&item=2"),
            action(url = "div-action://set_next_item?id=pager&animated=false"),
        )

        assertPageAtStart(3)
    }

    @Test
    fun `set_next_item counts from the target of a running animation`() = runComposeUiTest {
        setPagerContent()

        performAnimated(action(url = "div-action://set_current_item?id=pager&item=2"))
        awaitScrollStart(observedIndex = 0)
        perform(action(url = "div-action://set_next_item?id=pager&animated=false"))
        finishAnimations()

        assertPageAtStart(3)
    }

    @Test
    fun `returning to the initial page before an animation settles does not report its cancelled target`() =
        runComposeUiTest {
            val observer = RecordingComponentObserver()
            setPagerContent(componentObserver = observer)
            performAnimated(action(url = "div-action://set_current_item?id=pager&item=4"))
            awaitScrollStart(observedIndex = 0)

            perform(action(url = "div-action://set_current_item?id=pager&item=0&animated=false"))
            finishAnimations()

            assertTrue(observer.events.isEmpty())
        }

    @Test
    fun `interrupted scroll with duration selects only the page it reaches`() = runComposeUiTest {
        setPagerContent(itemCount = 10)

        performAnimated(action(typed = scrollToAction(
            "pager", DivActionScrollDestination.Index(IndexDestination(constant(7L))), duration = constant(10_000L),
        )))
        awaitScrollStart(observedIndex = 0)
        perform(action(url = "div-action://set_previous_item?id=pager&step=6&animated=false"))
        finishAnimations()

        assertPageAtStart(1)
        assertEquals(listOf("0", "1"), selectedPages())
    }

    @Test
    fun `second action replaces a running animation`() = runComposeUiTest {
        setPagerContent()

        performAnimated(action(url = "div-action://set_current_item?id=pager&item=4"))
        awaitScrollStart(observedIndex = 0)
        perform(action(url = "div-action://set_current_item?id=pager&item=1&animated=false"))
        finishAnimations()

        assertPageAtStart(1)
    }

    @Test
    fun `set_previous_item on the first page stays with clamp`() = runComposeUiTest {
        setPagerContent()

        perform(action(url = "div-action://set_previous_item?id=pager&animated=false"))

        assertPageAtStart(0)
    }

    @Test
    fun `set_previous_item on the first page wraps with ring`() = runComposeUiTest {
        setPagerContent()

        perform(action(url = "div-action://set_previous_item?id=pager&overflow=ring&animated=false"))

        assertPageAtStart(4)
    }

    @Test
    fun `set_next_item with a step clamps at the last page`() = runComposeUiTest {
        setPagerContent()

        perform(
            action(url = "div-action://set_current_item?id=pager&item=4&animated=false"),
            action(url = "div-action://set_next_item?id=pager&step=2&animated=false"),
        )

        assertPageAtStart(4)
    }

    @Test
    fun `set_next_item with a step wraps with ring`() = runComposeUiTest {
        setPagerContent()

        perform(
            action(url = "div-action://set_current_item?id=pager&item=4&animated=false"),
            action(url = "div-action://set_next_item?id=pager&step=2&overflow=ring&animated=false"),
        )

        assertPageAtStart(1)
    }

    @Test
    fun `scroll_to_end moves to the last page`() = runComposeUiTest {
        setPagerContent()

        perform(action(url = "div-action://scroll_to_end?id=pager&animated=false"))

        assertPageAtStart(4)
    }

    @Test
    fun `scroll_to_start returns to the first page`() = runComposeUiTest {
        setPagerContent()

        perform(
            action(url = "div-action://scroll_to_end?id=pager&animated=false"),
            action(url = "div-action://scroll_to_start?id=pager&animated=false"),
        )

        assertPageAtStart(0)
    }

    @Test
    fun `scroll_to_item_id moves to the page with the id`() = runComposeUiTest {
        setPagerContent()

        perform(action(url = "div-action://scroll_to_item_id?id=pager&item_id=item3&animated=false"))

        assertPageAtStart(3)
    }

    @Test
    fun `offset destination keeps the page and warns`() = runComposeUiTest {
        setPagerContent()

        perform(action(url = "div-action://scroll_to_position?id=pager&step=100&animated=false"))

        assertPageAtStart(0)
        assertEquals("Pager 'pager' scrolls by pages, offset 100 is ignored", reporter.lastWarning)
    }

    @Test
    fun `scroll_forward keeps the page and warns`() = runComposeUiTest {
        setPagerContent()

        perform(action(url = "div-action://scroll_forward?id=pager&step=100&animated=false"))

        assertPageAtStart(0)
        assertEquals("Pager 'pager' scrolls by pages, offset 100 is ignored", reporter.lastWarning)
    }

    @Test
    fun `infinite scroll set_previous_item on the first page shows the last page`() = runComposeUiTest {
        setPagerContent(infiniteScroll = true)

        perform(action(url = "div-action://set_previous_item?id=pager&animated=false"))

        assertPageAtStart(4)
    }

    @Test
    fun `infinite scroll set_current_item reaches the nearest copy of the page`() = runComposeUiTest {
        setPagerContent(infiniteScroll = true)

        performAnimated(action(url = "div-action://set_current_item?id=pager&item=4"))
        awaitScrollStart(observedIndex = 0)

        // The copy before the first page is one page away, so the content moves towards the end.
        assertTrue(pageBounds(0).left > pagerBounds().left, "The first page moves towards the end")
        finishAnimations()
        assertPageAtStart(4)
    }

    @Test
    fun `vertical pager set_current_item moves to the page`() = runComposeUiTest {
        setPagerContent(orientation = DivPager.Orientation.VERTICAL)

        perform(action(url = "div-action://set_current_item?id=pager&item=2&animated=false"))

        assertEquals(pagerBounds().top, pageBounds(2).top, absoluteTolerance = TOLERANCE)
    }

    @Test
    fun `rtl pager set_current_item moves to the page`() = runComposeUiTest {
        setPagerContent(layoutDirection = LayoutDirection.Rtl)

        perform(action(url = "div-action://set_current_item?id=pager&item=2&animated=false"))

        assertEquals(pagerBounds().right, pageBounds(2).right, absoluteTolerance = TOLERANCE)
    }

    @Test
    fun `center aligned pager centers the page`() = runComposeUiTest {
        setPagerContent(pageSize = 100, alignment = DivPager.ItemAlignment.CENTER)

        perform(action(url = "div-action://set_current_item?id=pager&item=2&animated=false"))

        assertEquals(pagerBounds().center.x, pageBounds(2).center.x, absoluteTolerance = TOLERANCE)
    }

    @Test
    fun `center aligned pager selects the pages that share the snap position one by one`() = runComposeUiTest {
        setPagerContent(pageSize = 100, alignment = DivPager.ItemAlignment.CENTER)

        perform(action(url = "div-action://set_next_item?id=pager&animated=false"))
        perform(action(url = "div-action://set_next_item?id=pager&animated=false"))

        assertEquals(listOf("0", "1", "2"), selectedPages())
    }

    @Test
    fun `programmatic scroll selects the target page`() = runComposeUiTest {
        setPagerContent()

        perform(action(url = "div-action://set_current_item?id=pager&item=2&animated=false"))

        assertEquals(listOf("0", "2"), selectedPages())
    }

    @Test
    fun `interrupted animation selects both target pages in order`() = runComposeUiTest {
        setPagerContent()

        performAnimated(action(url = "div-action://set_current_item?id=pager&item=2"))
        awaitScrollStart(observedIndex = 0)
        perform(action(url = "div-action://set_current_item?id=pager&item=3&animated=false"))
        finishAnimations()

        assertEquals(listOf("0", "2", "3"), selectedPages())
    }

    @Test
    fun `scroll with duration reaches the page at the deadline`() = runComposeUiTest {
        setPagerContent()

        performAnimated(action(typed = scrollToAction(
            "pager", DivActionScrollDestination.Index(IndexDestination(constant(2L))), duration = constant(10_000L),
        )))
        awaitScrollStart(observedIndex = 0)
        mainClock.advanceTimeBy(5_000)

        assertFalse(isPageAtStart(2))
        mainClock.advanceTimeBy(5_500)
        assertTrue(isPageAtStart(2))
    }

    @Test
    fun `scroll with duration covers the whole distance to a distant page`() = runComposeUiTest {
        setPagerContent(itemCount = 10)

        performAnimated(action(typed = scrollToAction(
            "pager", DivActionScrollDestination.Index(IndexDestination(constant(9L))), duration = constant(10_000L),
        )))
        awaitScrollStart(observedIndex = 0)

        assertTrue(pageStarts(0).isNotEmpty(), "The first page is dragged away instead of being skipped")
        finishAnimations()
        assertPageAtStart(9)
    }

    @Test
    fun `scroll without duration animates to a distant page`() = runComposeUiTest {
        setPagerContent(itemCount = 10)

        performAnimated(action(url = "div-action://set_current_item?id=pager&item=9"))
        awaitScrollEnd(observedIndex = 0)

        assertPageAtStart(9)
    }

    @Test
    fun `scroll_to_item_id addresses the pages left after one is hidden`() = runComposeUiTest {
        setPagerContent()
        hideSecond.set(true)
        waitForIdle()

        perform(action(url = "div-action://scroll_to_item_id?id=pager&item_id=item3&animated=false"))

        assertPageAtStart(3)
    }

    @Test
    fun `pager shown after all pages were hidden accepts actions`() = runComposeUiTest {
        hideAll.set(true)
        setPagerContent()
        hideAll.set(false)
        waitForIdle()

        perform(action(url = "div-action://set_current_item?id=pager&item=2&animated=false"))

        assertPageAtStart(2)
    }

    @Test
    fun `pager without visible pages reports the index`() = runComposeUiTest {
        reporter.failOnError = false
        hideAll.set(true)
        setPagerContent()

        perform(action(url = "div-action://set_current_item?id=pager&item=0&animated=false"))

        assertEquals("Scroll index 0 is not in range [0, 0) for 'pager'", reporter.lastError)
    }

    private fun ComposeUiTest.setPagerContent(
        itemCount: Int = 5,
        pageSize: Int = PAGER_SIZE,
        infiniteScroll: Boolean = false,
        orientation: DivPager.Orientation = DivPager.Orientation.HORIZONTAL,
        alignment: DivPager.ItemAlignment = DivPager.ItemAlignment.START,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        componentObserver: DivComponentObserver = defaultComponentObserver,
    ) {
        val isHorizontal = orientation == DivPager.Orientation.HORIZONTAL
        pagerData = data(pager(
            id = "pager",
            items = List(itemCount) { index ->
                text(
                    height = fixed(if (isHorizontal) 100 else pageSize),
                    id = "item$index",
                    selectedActions = listOf(action(url = "divkit-test://select?page=$index")),
                    text = constant(index.toString()),
                    visibility = visibilityExpression(
                        if (index == 1) "@{hide_all || hide_second ? 'gone' : 'visible'}" else "@{hide_all ? 'gone' : 'visible'}"
                    ),
                    width = fixed(if (isHorizontal) pageSize else 100),
                )
            },
            height = fixed(if (isHorizontal) 100 else PAGER_SIZE),
            width = fixed(if (isHorizontal) PAGER_SIZE else 100),
            infiniteScroll = infiniteScroll,
            orientation = orientation,
            scrollAxisAlignment = alignment,
        ))
        val configuration = divConfiguration {
            actionHandler = this@PagerScrollTest.actionHandler
            reporter = this@PagerScrollTest.reporter
            this.componentObserver = componentObserver
            variableController = DivVariableController().apply {
                declare(hideAll)
                declare(hideSecond)
            }
        }
        divContext = createDivContext(configuration)
        setContent {
            CompositionLocalProvider(
                LocalDivContext provides divContext,
                LocalLayoutDirection provides layoutDirection,
            ) {
                DivView(data = pagerData)
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.perform(vararg actions: DivAction) {
        runOnIdle {
            actions.forEach { divContext.debugFeatures.performAction(pagerData, it) }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.performAnimated(action: DivAction) {
        mainClock.autoAdvance = false
        perform(action)
    }

    private fun ComposeUiTest.awaitScrollStart(observedIndex: Int) {
        val start = pageStarts(observedIndex)
        repeat(MAX_SCROLL_START_FRAMES) {
            mainClock.advanceTimeByFrame()
            waitForIdle()
            if (pageStarts(observedIndex) != start) return
        }
        fail("The scroll has not started")
    }

    // Returns the animation time in milliseconds after the scroll has started.
    private fun ComposeUiTest.awaitScrollEnd(observedIndex: Int): Long {
        awaitScrollStart(observedIndex)
        val startedAt = mainClock.currentTime
        finishAnimations()
        return mainClock.currentTime - startedAt
    }

    private fun ComposeUiTest.finishAnimations() {
        mainClock.autoAdvance = true
        waitForIdle()
    }

    private fun selectedPages(): List<String?> = actionHandler.handledActions
        .filter { it.source == DivActionSource.SELECTION }
        .map { it.url?.getQueryParameter("page") }

    private fun ComposeUiTest.assertPageAtStart(index: Int) {
        assertTrue(
            isPageAtStart(index),
            "Page $index starts at ${pageStarts(index)}, the pager at ${pagerBounds().left}",
        )
    }

    private fun ComposeUiTest.isPageAtStart(index: Int): Boolean =
        pageStarts(index).any { abs(it - pagerBounds().left) <= TOLERANCE }

    private fun ComposeUiTest.pagerBounds(): Rect = onNodeWithTag("pager").fetchSemanticsNode().boundsInRoot

    /** Unlike boundsInRoot, these bounds are not clipped by the pager. */
    private fun ComposeUiTest.pageBounds(index: Int): Rect {
        val node = onNodeWithTag("item$index", useUnmergedTree = true).fetchSemanticsNode()
        return Rect(node.positionInRoot, node.size.toSize())
    }

    /** Start positions of every laid out copy of the page: a cyclic pager composes several. */
    private fun ComposeUiTest.pageStarts(index: Int): List<Float> =
        onAllNodesWithTag("item$index", useUnmergedTree = true).fetchSemanticsNodes()
            .map { it.positionInRoot.x }
}
