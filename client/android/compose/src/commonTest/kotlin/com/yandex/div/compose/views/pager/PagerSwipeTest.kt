package com.yandex.div.compose.views.pager

import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.toSize
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.model.Div
import com.yandex.div.model.DivFocus
import com.yandex.div.model.DivPageContentSize
import com.yandex.div.model.DivPager
import com.yandex.div.model.DivPagerLayoutMode
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.data
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.text
import kotlin.test.Test
import kotlin.test.assertEquals

private const val PAGER_WIDTH = 300
private const val TOLERANCE = 0.5f

// Long enough for the first swipe to start settling, short enough to interrupt it.
private const val SETTLING_PART_MS = 32L

private const val DRAG_STEPS = 10
private const val DRAG_STEP_MS = 16L
private const val DRAG_HOLD_MS = 200L

@OptIn(ExperimentalTestApi::class)
class PagerSwipeTest : ComposeTestBase() {
    private val actionHandler = TestExternalActionHandler()
    private lateinit var inputModeManager: InputModeManager

    @Test
    fun `fast swipe settles on the adjacent page`() = runComposeUiTest {
        setPagerContent(pageWidth = PAGER_WIDTH)

        swipe()

        assertEquals(pagerBounds().left, itemBounds(1).left, absoluteTolerance = TOLERANCE)
    }

    @Test
    fun `drag stops at the adjacent page`() = runComposeUiTest {
        setPagerContent(pageWidth = PAGER_WIDTH / 2)
        val pager = pagerBounds()

        drag(-pager.width / 5)
        drag(-pager.width * 2)

        assertEquals(pager.left, itemBounds(1).left, absoluteTolerance = TOLERANCE)
        release()
    }

    @Test
    fun `dragging by the pager width turns one page`() = runComposeUiTest {
        setPagerContent(pageWidth = PAGER_WIDTH / 2)
        val pager = pagerBounds()
        drag(-pager.width / 5)
        val start = itemBounds(0).left

        drag(-pager.width / 3)

        assertEquals(start - pager.width / 6, itemBounds(0).left, absoluteTolerance = TOLERANCE)
        release()
    }

    @Test
    fun `page keys turn one page per press`() = runComposeUiTest {
        setPagerContent(pageWidth = PAGER_WIDTH, focusablePages = true)
        val pager = pagerBounds()
        // Focusable pages take focus only in the keyboard input mode, as with a hardware keyboard.
        runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        onNodeWithTag("item0").requestFocus()

        pressKey(Key.PageDown)
        pressKey(Key.PageDown)

        assertEquals(pager.left, itemBounds(2).left, absoluteTolerance = TOLERANCE)

        pressKey(Key.PageUp)

        assertEquals(pager.left, itemBounds(1).left, absoluteTolerance = TOLERANCE)
    }

    @Test
    fun `swipe that interrupts settling selects every passed page in order`() = runComposeUiTest {
        setPagerContent(pageWidth = PAGER_WIDTH)
        mainClock.autoAdvance = false

        swipe()
        mainClock.advanceTimeBy(SETTLING_PART_MS)
        swipe()
        mainClock.autoAdvance = true
        waitForIdle()

        assertEquals(listOf("0", "1", "2"), selectedPages())
    }

    @Test
    fun `slow drag by most of the pager selects the page that shares the snap position`() = runComposeUiTest {
        setTiedPagesContent(multiPageScroll = false)

        drag(pagerBounds().width * 0.75f)
        release()

        assertEquals(listOf("1", "0"), selectedPages())
    }

    @Test
    fun `slow drag by a quarter of the pager keeps the page that shares the snap position`() = runComposeUiTest {
        setTiedPagesContent(multiPageScroll = false)

        drag(pagerBounds().width * 0.25f)
        release()

        assertEquals(listOf("1"), selectedPages())
    }

    @Test
    fun `slow drag back to the origin keeps the page that shares the snap position`() = runComposeUiTest {
        setTiedPagesContent(multiPageScroll = false)

        drag(pagerBounds().width * 0.75f)
        drag(-pagerBounds().width * 0.75f)
        release()

        assertEquals(listOf("1"), selectedPages())
    }

    @Test
    fun `slow multi-page drag selects the page that shares the snap position`() = runComposeUiTest {
        setTiedPagesContent(multiPageScroll = true)

        drag(pagerBounds().width * 0.75f)
        release()

        assertEquals(listOf("1", "0"), selectedPages())
    }

    /** Centred pages a third of the pager wide: the first two share the snap position at the list start. */
    private fun ComposeUiTest.setTiedPagesContent(multiPageScroll: Boolean) {
        setPagerContent(
            pageWidth = PAGER_WIDTH / 3,
            alignment = DivPager.ItemAlignment.CENTER,
            defaultItem = 1,
            multiPageScroll = multiPageScroll,
        )
    }

    private fun ComposeUiTest.setPagerContent(
        pageWidth: Int,
        focusablePages: Boolean = false,
        alignment: DivPager.ItemAlignment = DivPager.ItemAlignment.START,
        defaultItem: Long = 0,
        multiPageScroll: Boolean = false,
    ) {
        val data = data(
            Div.Pager(
                value = DivPager(
                    height = fixed(100),
                    id = "pager",
                    items = List(5) { index ->
                        text(
                            height = fixed(100),
                            id = "item$index",
                            selectedActions = listOf(action(url = "divkit-test://select?page=$index")),
                            text = constant(index.toString()),
                            focus = if (focusablePages) DivFocus() else null,
                            width = fixed(pageWidth),
                        )
                    },
                    layoutMode = DivPagerLayoutMode.PageContentSize(DivPageContentSize()),
                    defaultItem = constant(defaultItem),
                    multiPageScroll = constant(multiPageScroll),
                    scrollAxisAlignment = constant(alignment),
                    width = fixed(PAGER_WIDTH),
                )
            )
        )
        val configuration = divConfiguration {
            actionHandler = this@PagerSwipeTest.actionHandler
            reporter = TestReporter()
        }
        setContentWithDivContext(configuration) {
            inputModeManager = LocalInputModeManager.current
            // At the list edge the pager handles the drag between pages sharing a snap position.
            CompositionLocalProvider(LocalOverscrollFactory provides null) {
                DivView(data = data)
            }
        }
    }

    private fun ComposeUiTest.swipe() {
        onNodeWithTag("pager").performTouchInput {
            swipeLeft(startX = right - 1f, endX = left + 1f, durationMillis = 50)
        }
    }

    private fun ComposeUiTest.pressKey(key: Key) {
        onNode(isFocused()).performKeyInput { pressKey(key) }
        waitForIdle()
    }

    /** Moves the pointer in small steps and holds it, so that a release has no fling velocity. */
    private fun ComposeUiTest.drag(dx: Float) {
        onNodeWithTag("pager").performTouchInput {
            if (currentPosition() == null) down(center)
            repeat(DRAG_STEPS) { moveBy(Offset(dx / DRAG_STEPS, 0f), delayMillis = DRAG_STEP_MS) }
            moveBy(Offset.Zero, delayMillis = DRAG_HOLD_MS)
        }
    }

    private fun ComposeUiTest.release() {
        onNodeWithTag("pager").performTouchInput { up() }
        waitForIdle()
    }

    private fun selectedPages(): List<String?> = actionHandler.handledActions
        .filter { it.source == DivActionSource.SELECTION }
        .map { it.url?.getQueryParameter("page") }

    private fun ComposeUiTest.pagerBounds(): Rect = onNodeWithTag("pager").fetchSemanticsNode().boundsInRoot

    /** Unlike boundsInRoot, these bounds are not clipped by the pager. */
    private fun ComposeUiTest.itemBounds(index: Int): Rect {
        val node = onNodeWithTag("item$index", useUnmergedTree = true).fetchSemanticsNode()
        return Rect(node.positionInRoot, node.size.toSize())
    }
}
