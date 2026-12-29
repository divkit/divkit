package com.yandex.div.compose.views.gallery

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyHorizontalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeWithVelocity
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.DivView
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.rememberDivContext
import com.yandex.div.compose.setRestorableContent
import com.yandex.div.compose.views.gallery.scroll.GalleryScrollDestination
import com.yandex.div.compose.views.gallery.scroll.galleryScrollLayout
import com.yandex.div.model.Div
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivActionScrollBy
import com.yandex.div.model.DivActionScrollDestination
import com.yandex.div.model.DivData
import com.yandex.div.model.DivEdgeInsets
import com.yandex.div.model.DivGallery
import com.yandex.div.model.DivMatchParentSize
import com.yandex.div.model.DivSize
import com.yandex.div.model.DivSizeUnitValue
import com.yandex.div.model.EndDestination
import com.yandex.div.model.IndexDestination
import com.yandex.div.model.OffsetDestination
import com.yandex.div.model.expression.MutableExpression
import com.yandex.div.model.value.ExpressionValueConversion
import com.yandex.div.model.value.TypeHelper
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.gallery
import com.yandex.div.test.model.intExpression
import com.yandex.div.test.model.matchParent
import com.yandex.div.test.model.scrollByAction
import com.yandex.div.test.model.scrollToAction
import com.yandex.div.test.model.setVariableAction
import com.yandex.div.test.model.text
import com.yandex.div.test.model.throwingErrorHandler
import com.yandex.div.test.model.trigger
import com.yandex.div.test.model.typedValue
import com.yandex.div.test.model.variable
import com.yandex.div.test.model.visibilityExpression
import com.yandex.div.test.model.wrapContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

private const val MAX_SCROLL_START_FRAMES = 200

@OptIn(ExperimentalTestApi::class)
class GalleryScrollTest : ComposeTestBase() {
    private lateinit var restoreState: () -> Unit
    private lateinit var divContext: DivContext
    private lateinit var galleryData: DivData
    private lateinit var lazyGridState: LazyStaggeredGridState
    private lateinit var scrollScope: CoroutineScope
    private val measuredItems = mutableSetOf<Int>()
    private val alignment = Variable.StringVariable("alignment", "center")
    private val visibleItems = Variable.IntegerVariable("visible_items", 16)
    private val defaultItem = Variable.IntegerVariable("default_item", 8)
    private val paging = Variable.StringVariable("scroll_mode", "default")
    private val startPadding = Variable.IntegerVariable("start_padding", 0)
    private val galleryWidth = Variable.IntegerVariable("gallery_width", 0)
    private val configuration = divConfiguration {
        reporter = TestReporter()
        variableController = DivVariableController().apply {
            declare(alignment)
            declare(visibleItems)
            declare(defaultItem)
            declare(startPadding)
            declare(galleryWidth)
            declare(paging)
        }
    }

    @Test
    fun `list keeps user scroll position when alignment changes`() = runComposeUiTest {
        setGalleryContent()
        onNode(hasScrollToIndexAction()).performScrollToIndex(8)
        val itemStart = itemBounds(8).left

        alignment.set("end")
        waitForIdle()

        assertEquals(itemStart, itemBounds(8).left, absoluteTolerance = 0.5f)
    }

    @Test
    fun `grid keeps user scroll position when alignment changes`() = runComposeUiTest {
        setGalleryContent(columnCount = 2)
        onNode(hasScrollToIndexAction()).performScrollToIndex(8)
        val itemStart = itemBounds(8).left

        alignment.set("end")
        waitForIdle()

        assertEquals(itemStart, itemBounds(8).left, absoluteTolerance = 0.5f)
    }

    @Test
    fun `list keeps user scroll offset when padding changes`() = runComposeUiTest {
        setGalleryContent()
        onNode(hasScrollToIndexAction()).performScrollToIndex(8)

        startPadding.set(32)
        waitForIdle()

        assertEquals(
            32f * density.density,
            itemBounds(8).left - galleryBounds().left,
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `grid keeps user scroll offset when padding changes`() = runComposeUiTest {
        setGalleryContent(columnCount = 2)
        onNode(hasScrollToIndexAction()).performScrollToIndex(8)

        startPadding.set(32)
        waitForIdle()

        assertEquals(
            32f * density.density,
            itemBounds(8).left - galleryBounds().left,
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `list applies original default when initially empty items appear`() = runComposeUiTest {
        visibleItems.set(0)
        setGalleryContent()
        defaultItem.set(2)
        waitForIdle()

        visibleItems.set(16)
        waitForIdle()

        assertDefaultItemCentered()
    }

    @Test
    fun `grid applies original default when initially empty items appear`() = runComposeUiTest {
        visibleItems.set(0)
        setGalleryContent(columnCount = 2)
        defaultItem.set(2)
        waitForIdle()

        visibleItems.set(16)
        waitForIdle()

        assertDefaultItemCentered()
    }

    @Test
    fun `default item is applied once to the items present`() = runComposeUiTest {
        visibleItems.set(2)
        setGalleryContent()
        val itemStart = itemBounds(1).left

        visibleItems.set(16)
        waitForIdle()

        assertEquals(itemStart, itemBounds(1).left, absoluteTolerance = 0.5f)
    }

    @Test
    fun `list default item waits for the gallery to get a size`() = runComposeUiTest {
        setZeroWidthGalleryContent(columnCount = 1, height = fixed(108))

        galleryWidth.set(300)
        waitForIdle()

        assertDefaultItemCentered()
    }

    @Test
    fun `wrap content grid default item waits for the gallery to get a size`() = runComposeUiTest {
        setZeroWidthGalleryContent(columnCount = 2, height = wrapContent())

        galleryWidth.set(300)
        waitForIdle()

        assertDefaultItemCentered()
    }

    private fun ComposeUiTest.setZeroWidthGalleryContent(columnCount: Int, height: DivSize) {
        galleryData = data(gallery(
            columnCount = columnCount,
            defaultItem = constant(8L),
            height = height,
            id = "gallery",
            items = List(16) { index ->
                text(id = "item$index", text = constant(index.toString()), width = fixed(100), height = fixed(50))
            },
            scrollContentAlignment = constant(DivGallery.ContentAlignment.CENTER),
            width = fixed(intExpression("@{gallery_width}")),
        ))
        showGallery()
    }

    @Test
    fun `list does not reapply default after user scroll and items arrive`() = runComposeUiTest {
        visibleItems.set(6)
        setGalleryContent()
        onNode(hasScrollToIndexAction()).performScrollToIndex(0)

        visibleItems.set(16)
        waitForIdle()

        assertEquals(galleryBounds().left, itemBounds(0).left, absoluteTolerance = 0.5f)
    }

    @Test
    fun `grid does not reapply default after user scroll and items arrive`() = runComposeUiTest {
        visibleItems.set(6)
        setGalleryContent(columnCount = 2)
        onNode(hasScrollToIndexAction()).performScrollToIndex(0)

        visibleItems.set(16)
        waitForIdle()

        assertEquals(galleryBounds().left, itemBounds(0).left, absoluteTolerance = 0.5f)
    }

    @Test
    fun `list keeps restored user scroll position when more items arrive`() = runComposeUiTest {
        visibleItems.set(6)
        setGalleryContent()
        onNode(hasScrollToIndexAction()).performScrollToIndex(0)

        restoreState()
        assertEquals(galleryBounds().left, itemBounds(0).left, absoluteTolerance = 0.5f)

        visibleItems.set(16)
        waitForIdle()

        assertEquals(galleryBounds().left, itemBounds(0).left, absoluteTolerance = 0.5f)
    }

    @Test
    fun `grid keeps restored user scroll position when more items arrive`() = runComposeUiTest {
        visibleItems.set(8)
        setGalleryContent(columnCount = 2)
        onNode(hasScrollToIndexAction()).performScrollToIndex(0)

        restoreState()
        assertEquals(galleryBounds().left, itemBounds(0).left, absoluteTolerance = 0.5f)

        visibleItems.set(16)
        waitForIdle()

        assertEquals(galleryBounds().left, itemBounds(0).left, absoluteTolerance = 0.5f)
    }

    @Test
    fun `paging fling centers an item in the full viewport with asymmetric padding`() = runComposeUiTest {
        startPadding.set(32)
        setGalleryContent(scrollMode = DivGallery.ScrollMode.PAGING)

        onNode(hasScrollToIndexAction()).performTouchInput {
            swipeWithVelocity(start = center, end = centerLeft, endVelocity = 0f)
        }
        waitForIdle()

        assertSnappedItemCentered()
    }

    @Test
    fun `rtl paging fling centers an item in the full viewport with asymmetric padding`() = runComposeUiTest {
        startPadding.set(32)
        setGalleryContent(
            scrollMode = DivGallery.ScrollMode.PAGING,
            layoutDirection = LayoutDirection.Rtl,
        )

        onNode(hasScrollToIndexAction()).performTouchInput {
            swipeWithVelocity(start = center, end = centerRight, endVelocity = 0f)
        }
        waitForIdle()

        assertSnappedItemCentered()
    }

    @Test
    fun `grid paging drag centers an item with asymmetric padding`() = runComposeUiTest {
        startPadding.set(32)
        setGalleryContent(columnCount = 2, scrollMode = DivGallery.ScrollMode.PAGING)

        onNode(hasScrollToIndexAction()).performTouchInput {
            swipeWithVelocity(start = center, end = centerLeft, endVelocity = 0f)
        }

        assertSnappedItemCentered()
    }

    @Test
    fun `rtl grid paging drag centers an item with asymmetric padding`() = runComposeUiTest {
        startPadding.set(32)
        setGalleryContent(
            columnCount = 2,
            scrollMode = DivGallery.ScrollMode.PAGING,
            layoutDirection = LayoutDirection.Rtl,
        )

        onNode(hasScrollToIndexAction()).performTouchInput {
            swipeWithVelocity(start = center, end = centerRight, endVelocity = 0f)
        }

        assertSnappedItemCentered()
    }

    @Test
    fun `vertical grid paging drag centers an item with asymmetric padding`() = runComposeUiTest {
        startPadding.set(32)
        setGalleryContent(
            columnCount = 2,
            scrollMode = DivGallery.ScrollMode.PAGING,
            orientation = DivGallery.Orientation.VERTICAL,
        )

        onNode(hasScrollToIndexAction()).performTouchInput {
            swipeWithVelocity(start = center, end = center.copy(y = centerY - 100.dp.toPx()), endVelocity = 0f)
        }
        waitForIdle()

        assertEquals(
            galleryBounds().center.y,
            itemBounds(10).center.y,
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `grid paging drag uses updated start alignment`() = runComposeUiTest {
        startPadding.set(32)
        setGalleryContent(columnCount = 2, scrollMode = DivGallery.ScrollMode.PAGING)
        alignment.set("start")
        waitForIdle()

        onNode(hasScrollToIndexAction()).performTouchInput {
            swipeWithVelocity(start = center, end = centerLeft, endVelocity = 0f)
        }

        assertEquals(
            galleryBounds().left + 32f * density.density,
            itemBounds(10).left,
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `grid paging drag uses updated end alignment`() = runComposeUiTest {
        setGalleryContent(columnCount = 2, scrollMode = DivGallery.ScrollMode.PAGING)
        alignment.set("end")
        waitForIdle()

        onNode(hasScrollToIndexAction()).performTouchInput {
            swipeWithVelocity(start = center, end = center.copy(x = centerX - 100.dp.toPx()), endVelocity = 0f)
        }
        waitForIdle()

        assertEquals(galleryBounds().right, itemBounds(12).right, absoluteTolerance = 0.5f)
    }

    @Test
    fun `paging fling decays over a viewport at most`() = runComposeUiTest {
        visibleItems.set(40)
        setGalleryContent(scrollMode = DivGallery.ScrollMode.PAGING, itemsCount = 40)

        onNode(hasScrollToIndexAction()).performTouchInput {
            swipeWithVelocity(start = center, end = centerLeft, endVelocity = 7_000f)
        }

        // The default item 8 was centered and the drag moves one item and a half; a viewport holds three.
        val centeredItem = (0 until 40).single { isItemCentered(it) }
        assertTrue(centeredItem in 10..13, "Item $centeredItem is centered")
    }

    @Test
    fun `grid fling snaps to an item in its direction`() = runComposeUiTest {
        visibleItems.set(40)
        setGalleryContent(columnCount = 2, scrollMode = DivGallery.ScrollMode.PAGING, itemsCount = 40)

        onNode(hasScrollToIndexAction()).performTouchInput {
            swipeWithVelocity(start = center, end = centerLeft, endVelocity = 1000f)
        }

        assertSnappedItemCentered()
        // The default item, centered before the fling, is left behind.
        val galleryCenter = galleryBounds().center.x
        assertTrue(
            onAllNodesWithTag("item8").fetchSemanticsNodes().all { it.boundsInRoot.center.x < galleryCenter }
        )
    }

    @Test
    fun `grid backward fling snaps to an item in its direction`() = runComposeUiTest {
        visibleItems.set(40)
        setGalleryContent(columnCount = 2, scrollMode = DivGallery.ScrollMode.PAGING, itemsCount = 40)

        onNode(hasScrollToIndexAction()).performTouchInput {
            swipeWithVelocity(start = center, end = centerRight, endVelocity = 1000f)
        }

        assertSnappedItemCentered()
        val galleryCenter = galleryBounds().center.x
        assertTrue(
            onAllNodesWithTag("item8").fetchSemanticsNodes().all { it.boundsInRoot.center.x > galleryCenter }
        )
    }

    @Test
    fun `grid starts snapping when scroll mode changes to paging`() = runComposeUiTest {
        setGalleryContent(columnCount = 2)
        paging.set("paging")
        waitForIdle()

        onNode(hasScrollToIndexAction()).performTouchInput {
            swipeWithVelocity(start = center, end = centerLeft, endVelocity = 0f)
        }

        assertSnappedItemCentered()
    }

    @Test
    fun `grid stops snapping when scroll mode changes to default`() = runComposeUiTest {
        setGalleryContent(columnCount = 2, scrollMode = DivGallery.ScrollMode.PAGING)
        paging.set("default")
        waitForIdle()

        onNode(hasScrollToIndexAction()).performTouchInput {
            swipeWithVelocity(start = center, end = centerLeft, endVelocity = 0f)
        }

        assertTrue(abs(itemBounds(10).center.x - galleryBounds().center.x) > 1f)
    }

    @Test
    fun `match parent item fills horizontal gallery content viewport`() = runComposeUiTest {
        defaultItem.set(0)
        startPadding.set(32)
        setGalleryContent(matchParentScrollAxis = true)

        assertEquals(
            galleryBounds().width - 32f * density.density,
            itemBounds(0).width,
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `match parent item fills vertical gallery content viewport`() = runComposeUiTest {
        defaultItem.set(0)
        startPadding.set(32)
        setGalleryContent(orientation = DivGallery.Orientation.VERTICAL, matchParentScrollAxis = true)

        assertEquals(
            galleryBounds().height - 32f * density.density,
            itemBounds(0).height,
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `min size with margins may exceed horizontal gallery viewport`() = runComposeUiTest {
        defaultItem.set(0)
        setGalleryContent(matchParentScrollAxis = true, itemMinSize = 400, itemMargins = DivEdgeInsets(
            left = constant(10L), right = constant(10L),
        ))

        assertEquals(
            400f * density.density,
            onNodeWithTag("item0").fetchSemanticsNode().size.width.toFloat(),
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `min size with margins may exceed vertical gallery viewport`() = runComposeUiTest {
        defaultItem.set(0)
        setGalleryContent(
            orientation = DivGallery.Orientation.VERTICAL,
            matchParentScrollAxis = true,
            itemMinSize = 400,
            itemMargins = DivEdgeInsets(top = constant(10L), bottom = constant(10L)),
        )

        assertEquals(
            400f * density.density,
            onNodeWithTag("item0").fetchSemanticsNode().size.height.toFloat(),
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `match parent item excludes margins from horizontal gallery viewport`() = runComposeUiTest {
        defaultItem.set(0)
        setGalleryContent(matchParentScrollAxis = true, itemMargins = DivEdgeInsets(
            left = constant(10L), right = constant(10L),
        ))

        assertEquals(
            galleryBounds().width - 20f * density.density,
            itemBounds(0).width,
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `match parent item excludes margins from vertical gallery viewport`() = runComposeUiTest {
        defaultItem.set(0)
        setGalleryContent(
            orientation = DivGallery.Orientation.VERTICAL,
            matchParentScrollAxis = true,
            itemMargins = DivEdgeInsets(top = constant(10L), bottom = constant(10L)),
        )

        assertEquals(
            galleryBounds().height - 20f * density.density,
            itemBounds(0).height,
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `match parent item fills horizontal grid gallery content viewport`() = runComposeUiTest {
        defaultItem.set(0)
        startPadding.set(32)
        setGalleryContent(columnCount = 2, matchParentScrollAxis = true)

        assertEquals(
            galleryBounds().width - 32f * density.density,
            itemBounds(0).width,
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `match parent item fills vertical grid gallery content viewport`() = runComposeUiTest {
        defaultItem.set(0)
        startPadding.set(32)
        setGalleryContent(columnCount = 2, orientation = DivGallery.Orientation.VERTICAL, matchParentScrollAxis = true)

        assertEquals(
            galleryBounds().height - 32f * density.density,
            itemBounds(0).height,
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `min size may exceed horizontal grid gallery viewport`() = runComposeUiTest {
        defaultItem.set(0)
        setGalleryContent(columnCount = 2, matchParentScrollAxis = true, itemMinSize = 400)

        assertEquals(
            400f * density.density,
            onNodeWithTag("item0").fetchSemanticsNode().size.width.toFloat(),
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `horizontal min size uses the child variable scope`() = runComposeUiTest {
        galleryData = data(
            gallery(
                id = "gallery",
                width = fixed(300),
                height = fixed(108),
                items = listOf(text(
                    id = "item0",
                    text = constant("0"),
                    width = DivSize.MatchParent(DivMatchParentSize(
                        minSize = DivSizeUnitValue(value = intExpression("@{size}")),
                    )),
                    height = fixed(50),
                    variables = listOf(variable("size", 400)),
                )),
            ),
            variables = listOf(variable("size", 100)),
        )

        showGallery()

        assertEquals(
            400f * density.density,
            onNodeWithTag("item0").fetchSemanticsNode().size.width.toFloat(),
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `vertical max size uses the child variable scope`() = runComposeUiTest {
        galleryData = data(
            gallery(
                id = "gallery",
                orientation = constant(DivGallery.Orientation.VERTICAL),
                width = fixed(108),
                height = fixed(300),
                items = listOf(text(
                    id = "item0",
                    text = constant("0"),
                    width = fixed(50),
                    height = DivSize.MatchParent(DivMatchParentSize(
                        maxSize = DivSizeUnitValue(value = intExpression("@{size}")),
                    )),
                    variables = listOf(variable("size", 200)),
                )),
            ),
            variables = listOf(variable("size", 100)),
        )

        showGallery()

        assertEquals(
            200f * density.density,
            onNodeWithTag("item0").fetchSemanticsNode().size.height.toFloat(),
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `item visible by its local variable is shown`() = runComposeUiTest {
        galleryData = data(
            scopedItemGallery(
                text(
                    height = fixed(50),
                    id = "item0",
                    text = constant("0"),
                    variables = listOf(variable("hidden", false)),
                    visibility = visibilityExpression("@{hidden ? 'gone' : 'visible'}"),
                    width = fixed(100),
                )
            ),
            variables = listOf(variable("hidden", true)),
        )

        showGallery()

        onNodeWithTag("item0").assertIsDisplayed()
    }

    @Test
    fun `trigger of a scoped item keeps firing while the item is scrolled out and back`() = runComposeUiTest {
        val condition = Variable.BooleanVariable("condition", false)
        val firings = Variable.IntegerVariable("firings", 0)
        configuration.variableController.declare(condition, firings)
        galleryData = data(scopedItemGallery(
            text(
                height = fixed(50),
                id = "item0",
                text = constant("0"),
                triggers = listOf(trigger(
                    action = action(
                        typed = setVariableAction(
                            name = "firings",
                            value = typedValue(intExpression("@{firings + 1}")),
                        )
                    ),
                    condition = "@{condition}",
                )),
                width = fixed(100),
            )
        ))
        showGallery()
        val gallery = onNode(hasScrollToIndexAction())

        gallery.performScrollToIndex(15)
        onNodeWithTag("item0").assertDoesNotExist()
        runOnIdle { condition.set(true) }
        runOnIdle { condition.set(false) }
        gallery.performScrollToIndex(0)
        runOnIdle { condition.set(true) }

        runOnIdle { assertEquals(2L, firings.getValue()) }
    }

    @Test
    fun `scoped item keeps its local variable after it is scrolled out and back`() = runComposeUiTest {
        galleryData = data(scopedItemGallery(
            text(
                actions = listOf(action(typed = setVariableAction("label", typedValue("changed")))),
                height = fixed(50),
                id = "item0",
                text = expression("@{label}"),
                variables = listOf(variable("label", "initial")),
                width = fixed(100),
            )
        ))
        showGallery()
        val gallery = onNode(hasScrollToIndexAction())
        onNodeWithTag("item0").performClick()

        gallery.performScrollToIndex(15)
        gallery.performScrollToIndex(0)

        onNodeWithTag("item0").assertTextEquals("changed")
    }

    @Test
    fun `offset scrolls list to an absolute position in dp`() = runComposeUiTest {
        defaultItem.set(0)
        setGalleryContent()

        perform(offsetAction(54))

        assertEquals(54f * density.density, itemBounds(1).left - galleryBounds().left, 0.5f)
    }

    @Test
    fun `offset scrolls rtl list from its logical start`() = runComposeUiTest {
        defaultItem.set(0)
        setGalleryContent(layoutDirection = LayoutDirection.Rtl)

        perform(offsetAction(54))

        assertEquals(54f * density.density, galleryBounds().right - itemBounds(1).right, 0.5f)
    }

    @Test
    fun `offset scrolls vertical grid in dp`() = runComposeUiTest {
        defaultItem.set(0)
        setGalleryContent(columnCount = 2, orientation = DivGallery.Orientation.VERTICAL)

        perform(offsetAction(54))

        assertEquals(54f * density.density, itemBounds(2).top - galleryBounds().top, 0.5f)
    }

    @Test
    fun `offset does not move paging gallery`() = runComposeUiTest {
        setGalleryContent(scrollMode = DivGallery.ScrollMode.PAGING)
        val previousStart = itemBounds(8).left

        perform(offsetAction(54))

        assertEquals(previousStart, itemBounds(8).left, absoluteTolerance = 0.5f)
    }

    @Test
    fun `relative item count advances from the aligned item`() = runComposeUiTest {
        setGalleryContent()

        perform(action(typed = scrollByAction("gallery", itemCount = 2, animated = false)))

        assertEquals(galleryBounds().center.x, itemBounds(10).center.x, absoluteTolerance = 0.5f)
    }

    @Test
    fun `relative item count moves backwards in rtl`() = runComposeUiTest {
        setGalleryContent(layoutDirection = LayoutDirection.Rtl)

        perform(action(typed = scrollByAction("gallery", itemCount = -2, animated = false)))

        assertEquals(galleryBounds().center.x, itemBounds(6).center.x, absoluteTolerance = 0.5f)
    }

    @Test
    fun `grid relative item count advances from the aligned item`() = runComposeUiTest {
        setGalleryContent(columnCount = 2)

        perform(action(typed = scrollByAction("gallery", itemCount = 2, animated = false)))

        assertEquals(galleryBounds().center.x, itemBounds(10).center.x, absoluteTolerance = 0.5f)
    }

    @Test
    fun `vertical grid relative item count moves backwards from the aligned item`() = runComposeUiTest {
        setGalleryContent(columnCount = 2, orientation = DivGallery.Orientation.VERTICAL)

        perform(action(typed = scrollByAction("gallery", itemCount = -2, animated = false)))

        assertEquals(galleryBounds().center.y, itemBounds(7).center.y, absoluteTolerance = 0.5f)
    }

    @Test
    fun `grid ring wraps relative item scrolling from the current item`() = runComposeUiTest {
        setGalleryContent(columnCount = 2)

        perform(action(typed = scrollByAction(
            "gallery", itemCount = 10, overflow = DivActionScrollBy.Overflow.RING, animated = false,
        )))

        assertEquals(galleryBounds().center.x, itemBounds(2).center.x, absoluteTolerance = 0.5f)
    }

    @Test
    fun `rtl grid ring wraps backwards from the current item`() = runComposeUiTest {
        setGalleryContent(columnCount = 2, layoutDirection = LayoutDirection.Rtl)

        perform(action(typed = scrollByAction(
            "gallery", itemCount = -12, overflow = DivActionScrollBy.Overflow.RING, animated = false,
        )))

        assertEquals(galleryBounds().center.x, itemBounds(13).center.x, absoluteTolerance = 0.5f)
    }

    @Test
    fun `rtl relative item count advances after an intermediate offset`() = runComposeUiTest {
        setGalleryContent(layoutDirection = LayoutDirection.Rtl)
        perform(action(typed = scrollByAction("gallery", offset = 54, animated = false)))

        perform(action(typed = scrollByAction("gallery", itemCount = 2, animated = false)))

        assertEquals(galleryBounds().center.x, itemBounds(10).center.x, absoluteTolerance = 0.5f)
    }

    @Test
    fun `rtl relative item count moves backwards after an intermediate offset`() = runComposeUiTest {
        setGalleryContent(layoutDirection = LayoutDirection.Rtl)
        perform(action(typed = scrollByAction("gallery", offset = 54, animated = false)))

        perform(action(typed = scrollByAction("gallery", itemCount = -2, animated = false)))

        assertEquals(galleryBounds().center.x, itemBounds(7).center.x, absoluteTolerance = 0.5f)
    }

    @Test
    fun `rtl relative item count reaches an offscreen next item`() = runComposeUiTest {
        defaultItem.set(0)
        alignment.set("start")
        setGalleryContent(
            layoutDirection = LayoutDirection.Rtl,
            matchParentScrollAxis = true,
            itemMinSize = 400,
        )
        perform(offsetAction(54))

        perform(action(typed = scrollByAction("gallery", itemCount = 1, animated = false)))

        assertEquals(galleryBounds().right, itemBounds(1).right, absoluteTolerance = 0.5f)
    }

    @Test
    fun `relative item count reaches an offscreen previous item`() = runComposeUiTest {
        alignment.set("end")
        setGalleryContent(matchParentScrollAxis = true, itemMinSize = 400)
        perform(action(typed = scrollByAction("gallery", offset = -54, animated = false)))

        perform(action(typed = scrollByAction("gallery", itemCount = -1, animated = false)))

        assertEquals(galleryBounds().right, itemBounds(7).right, absoluteTolerance = 0.5f)
    }

    @Test
    fun `clamp stops relative item scrolling at the start`() = runComposeUiTest {
        alignment.set("start")
        setGalleryContent()

        perform(action(typed = scrollByAction("gallery", itemCount = -100, animated = false)))

        assertEquals(galleryBounds().left, itemBounds(0).left, absoluteTolerance = 0.5f)
    }

    @Test
    fun `ring wraps relative item scrolling to the end`() = runComposeUiTest {
        defaultItem.set(0)
        alignment.set("start")
        setGalleryContent()

        perform(action(typed = scrollByAction(
            "gallery", itemCount = -1, overflow = DivActionScrollBy.Overflow.RING, animated = false,
        )))

        assertEquals(galleryBounds().right, itemBounds(15).right, absoluteTolerance = 0.5f)
    }

    @Test
    fun `relative offset scrolls in dp from the current position`() = runComposeUiTest {
        defaultItem.set(0)
        setGalleryContent()

        perform(action(typed = scrollByAction("gallery", offset = 54, animated = false)))

        assertEquals(54f * density.density, itemBounds(1).left - galleryBounds().left, 0.5f)
    }

    @Test
    fun `ring offset is a no op when content fits in the viewport`() = runComposeUiTest {
        defaultItem.set(0)
        visibleItems.set(2)
        alignment.set("start")
        setGalleryContent()

        perform(action(typed = scrollByAction(
            "gallery", offset = 54, overflow = DivActionScrollBy.Overflow.RING, animated = false,
        )))

        assertEquals(galleryBounds().left, itemBounds(0).left, absoluteTolerance = 0.5f)
    }

    @Test
    fun `new command cancels an animated grid scroll`() = runComposeUiTest {
        defaultItem.set(0)
        setGalleryContent(columnCount = 2)
        mainClock.autoAdvance = false
        perform(action(url = "div-action://set_current_item?id=gallery&item=14"))
        mainClock.advanceTimeBy(64)

        perform(action(url = "div-action://set_current_item?id=gallery&item=4&animated=false"))
        mainClock.advanceTimeBy(2_000)

        assertEquals(galleryBounds().center.x, itemBounds(4).center.x, absoluteTolerance = 0.5f)
    }

    @Test
    fun `distant grid scroll skips intermediate items`() = runComposeUiTest {
        setLazyGridContent()

        scrollGridTo(index = 900, animated = false)

        assertEquals(galleryBounds().center.x, itemBounds(900).center.x, absoluteTolerance = 0.5f)
        assertTrue(measuredItems.size < 100, "Measured ${measuredItems.size} items")
    }

    @Test
    fun `backward grid scroll does not traverse items from the start`() = runComposeUiTest {
        setLazyGridContent(initialIndex = 900)

        scrollGridTo(index = 890, animated = false)

        assertEquals(galleryBounds().center.x, itemBounds(890).center.x, absoluteTolerance = 0.5f)
        assertTrue(measuredItems.size < 100, "Measured ${measuredItems.size} items")
    }

    @Test
    fun `distant backward grid animation completes within a bounded time`() = runComposeUiTest {
        setLazyGridContent(initialIndex = 900)
        mainClock.autoAdvance = false

        scrollGridTo(index = 100, animated = true)
        mainClock.advanceTimeBy(5_000)

        assertEquals(galleryBounds().center.x, itemBounds(100).center.x, absoluteTolerance = 0.5f)
    }

    @Test
    fun `scroll action centers a distant rtl grid item`() = runComposeUiTest {
        defaultItem.set(0)
        visibleItems.set(1_000)
        setGalleryContent(columnCount = 2, itemsCount = 1_000, layoutDirection = LayoutDirection.Rtl)

        perform(action(url = "div-action://set_current_item?id=gallery&item=900&animated=false"))

        assertEquals(galleryBounds().center.x, itemBounds(900).center.x, absoluteTolerance = 0.5f)
    }

    @Test
    fun `list end animation finishes for an oversized last item`() = runComposeUiTest {
        lateinit var state: LazyListState
        setContent {
            state = rememberLazyListState()
            scrollScope = rememberCoroutineScope()
            LazyRow(Modifier.size(300.dp, 108.dp), state = state) {
                item { Box(Modifier.size(10_000.dp, 50.dp)) }
            }
        }
        waitForIdle()
        mainClock.autoAdvance = false

        runOnIdle {
            scrollScope.launch {
                state.galleryScrollLayout().scrollToItem(
                    GalleryScrollDestination(index = 0, toEnd = true),
                    animated = true,
                    alignment = DivGallery.ContentAlignment.CENTER,
                )
            }
        }
        mainClock.advanceTimeBy(5_000)

        runOnIdle { assertFalse(state.canScrollForward) }
    }

    @Test
    fun `vertical grid end action includes padding after the longest lane`() = runComposeUiTest {
        galleryData = data(gallery(
            id = "gallery",
            width = fixed(108),
            height = fixed(300),
            orientation = constant(DivGallery.Orientation.VERTICAL),
            columnCount = 2,
            paddings = DivEdgeInsets(bottom = constant(32L)),
            items = listOf(
                text(id = "item0", text = constant("0"), width = fixed(50), height = fixed(400)),
                text(id = "item1", text = constant("1"), width = fixed(50), height = fixed(100)),
            ),
        ))
        showGallery()

        perform(action(url = "div-action://scroll_to_end?id=gallery&animated=false"))

        assertEquals(
            galleryBounds().bottom - 32f * density.density,
            itemBounds(0).bottom,
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `rtl list end action includes end padding`() = runComposeUiTest {
        galleryData = data(gallery(
            id = "gallery",
            width = fixed(300),
            height = fixed(108),
            paddings = DivEdgeInsets(start = constant(16L), end = constant(32L)),
            items = listOf(text(
                id = "item0", text = constant("0"), width = fixed(1_000), height = fixed(50),
            )),
        ))
        showGallery(LayoutDirection.Rtl)

        perform(action(url = "div-action://scroll_to_end?id=gallery&animated=false"))

        assertEquals(
            galleryBounds().left + 32f * density.density,
            itemBounds(0).left,
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `distant grid end action reaches the end of a long earlier lane`() = runComposeUiTest {
        setLazyGridContent(itemWidths = listOf(20_000) + List(120) { 100 })

        scrollGridTo(index = 120, animated = false, toEnd = true)

        assertItemEndsAtGalleryEnd(0)
    }

    @Test
    fun `distant grid end animation reaches the end of a long earlier lane`() = runComposeUiTest {
        setLazyGridContent(itemWidths = listOf(20_000) + List(120) { 100 })

        scrollGridTo(index = 120, animated = true, toEnd = true)

        assertItemEndsAtGalleryEnd(0)
    }

    @Test
    fun `distant grid end animation completes within a bounded time`() = runComposeUiTest {
        setLazyGridContent()
        mainClock.autoAdvance = false

        scrollGridTo(index = 999, animated = true, toEnd = true)
        mainClock.advanceTimeByFrame()
        runOnIdle { assertTrue(lazyGridState.canScrollForward) }
        mainClock.advanceTimeBy(5_000)

        runOnIdle { assertFalse(lazyGridState.canScrollForward) }
    }

    @Test
    fun `scroll with duration reaches the item at the deadline`() = runComposeUiTest {
        defaultItem.set(0)
        setGalleryContent()

        performAnimated(action(typed = scrollToAction(
            "gallery", DivActionScrollDestination.Index(IndexDestination(constant(4L))), duration = constant(10_000L),
        )))
        awaitScrollStart(observedIndex = 1)
        mainClock.advanceTimeBy(5_000)

        assertFalse(isItemCentered(4))
        mainClock.advanceTimeBy(5_500)
        assertTrue(isItemCentered(4))
    }

    @Test
    fun `scroll without duration uses the default scroll animation`() = runComposeUiTest {
        defaultItem.set(0)
        setGalleryContent()

        performAnimated(action(url = "div-action://set_current_item?id=gallery&item=4"))
        val elapsed = awaitScrollEnd(observedIndex = 1)

        assertTrue(isItemCentered(4))
        assertTrue(elapsed in 100..1_000, "Scrolled in $elapsed ms")
    }

    @Test
    fun `grid end scroll with duration reaches the end at the deadline`() = runComposeUiTest {
        setGalleryContent(columnCount = 2)

        performAnimated(action(typed = scrollToAction(
            "gallery", DivActionScrollDestination.End(EndDestination()), duration = constant(10_000L),
        )))
        awaitScrollStart(observedIndex = 8)
        mainClock.advanceTimeBy(5_000)

        assertFalse(isItemEndAligned(15))
        mainClock.advanceTimeBy(5_500)
        assertTrue(isItemEndAligned(15))
    }

    @Test
    fun `scroll action aligns an item in a wrap content grid`() = runComposeUiTest {
        setLanesGalleryContent()

        perform(action(url = "div-action://set_current_item?id=gallery&item=5&animated=false"))

        assertEquals(galleryBounds().left, itemBounds(5).left, absoluteTolerance = 0.5f)
    }

    @Test
    fun `relative item scroll advances in a wrap content grid`() = runComposeUiTest {
        setLanesGalleryContent()

        perform(action(typed = scrollByAction("gallery", itemCount = 3, animated = false)))

        assertEquals(galleryBounds().left, itemBounds(3).left, absoluteTolerance = 0.5f)
    }

    @Test
    fun `end action reaches the end of a wrap content grid`() = runComposeUiTest {
        setLanesGalleryContent()

        perform(action(url = "div-action://scroll_to_end?id=gallery&animated=false"))

        assertEquals(galleryBounds().right, itemBounds(11).right, absoluteTolerance = 0.5f)
    }

    @Test
    fun `animated scroll in a wrap content grid reaches the item`() = runComposeUiTest {
        setLanesGalleryContent()

        performAnimated(action(url = "div-action://set_current_item?id=gallery&item=5"))
        val elapsed = awaitScrollEnd(observedIndex = 5)

        assertEquals(galleryBounds().left, itemBounds(5).left, absoluteTolerance = 0.5f)
        assertTrue(elapsed in 50..1_000, "Scrolled in $elapsed ms")
    }

    private fun ComposeUiTest.setLanesGalleryContent(itemsCount: Int = 12) {
        galleryData = data(gallery(
            id = "gallery",
            columnCount = 2,
            width = fixed(300),
            height = wrapContent(),
            items = List(itemsCount) { index ->
                text(id = "item$index", text = constant(index.toString()), width = fixed(100), height = fixed(50))
            },
        ))
        showGallery()
    }

    private fun ComposeUiTest.performAnimated(action: DivAction) {
        mainClock.autoAdvance = false
        perform(action)
    }

    // The observed item must stay fully visible: clipped bounds hide the movement of an edge item.
    private fun ComposeUiTest.awaitScrollStart(observedIndex: Int) {
        val start = itemBounds(observedIndex).left
        repeat(MAX_SCROLL_START_FRAMES) {
            mainClock.advanceTimeByFrame()
            waitForIdle()
            if (abs(itemBounds(observedIndex).left - start) >= 1f) return
        }
        fail("The scroll has not started")
    }

    // Returns the animation time in milliseconds after the scroll has started.
    private fun ComposeUiTest.awaitScrollEnd(observedIndex: Int): Long {
        awaitScrollStart(observedIndex)
        val startedAt = mainClock.currentTime
        mainClock.autoAdvance = true
        waitForIdle()
        return mainClock.currentTime - startedAt
    }

    private fun ComposeUiTest.isItemEndAligned(index: Int): Boolean {
        val galleryRight = galleryBounds().right
        val itemWidth = 100f * density.density
        return onAllNodesWithTag("item$index").fetchSemanticsNodes().any {
            abs(it.boundsInRoot.right - galleryRight) <= 0.5f && it.boundsInRoot.width >= itemWidth - 0.5f
        }
    }

    private fun ComposeUiTest.isItemCentered(index: Int): Boolean {
        val galleryCenter = galleryBounds().center.x
        return onAllNodesWithTag("item$index").fetchSemanticsNodes().any {
            abs(it.boundsInRoot.center.x - galleryCenter) <= 0.5f
        }
    }

    private fun ComposeUiTest.setLazyGridContent(
        initialIndex: Int = 0,
        itemWidths: List<Int> = List(1_000) { if (it % 2 == 0) 100 else 150 },
    ) {
        setContent {
            lazyGridState = rememberLazyStaggeredGridState(initialFirstVisibleItemIndex = initialIndex)
            scrollScope = rememberCoroutineScope()
            LazyHorizontalStaggeredGrid(
                rows = StaggeredGridCells.Fixed(2),
                modifier = Modifier.size(300.dp, 108.dp).testTag("gallery"),
                state = lazyGridState,
            ) {
                items(itemWidths.size) { index ->
                    Box(
                        Modifier
                            .size(itemWidths[index].dp, 50.dp)
                            .testTag("item$index")
                            .layout { measurable, constraints ->
                                measuredItems.add(index)
                                val placeable = measurable.measure(constraints)
                                layout(placeable.width, placeable.height) {
                                    placeable.placeRelative(0, 0)
                                }
                            }
                    )
                }
            }
        }
        waitForIdle()
        measuredItems.clear()
    }

    private fun ComposeUiTest.scrollGridTo(index: Int, animated: Boolean, toEnd: Boolean = false) {
        runOnIdle {
            scrollScope.launch {
                lazyGridState.galleryScrollLayout().scrollToItem(
                    GalleryScrollDestination(index, toEnd),
                    animated = animated,
                    alignment = DivGallery.ContentAlignment.CENTER,
                )
            }
        }
    }

    private fun ComposeUiTest.perform(action: DivAction) {
        runOnIdle {
            divContext.debugFeatures.performAction(galleryData, action)
        }
    }

    private fun offsetAction(offset: Long) = action(typed = scrollToAction(
        "gallery", DivActionScrollDestination.Offset(OffsetDestination(constant(offset))), animated = false,
    ))

    private fun ComposeUiTest.setGalleryContent(
        columnCount: Int = 1,
        scrollMode: DivGallery.ScrollMode = DivGallery.ScrollMode.DEFAULT,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        orientation: DivGallery.Orientation = DivGallery.Orientation.HORIZONTAL,
        matchParentScrollAxis: Boolean = false,
        itemMinSize: Int? = null,
        itemMargins: DivEdgeInsets? = null,
        itemsCount: Int = 16,
    ) {
        paging.set(scrollMode.name.lowercase())
        val isHorizontal = orientation == DivGallery.Orientation.HORIZONTAL
        galleryData = data(
            gallery(
                columnCount = columnCount,
                defaultItem = intExpression("@{default_item}"),
                height = fixed(if (isHorizontal) 108 else 300),
                id = "gallery",
                items = List(itemsCount) { index ->
                    text(
                        height = if (!isHorizontal && matchParentScrollAxis) matchParent(minSize = itemMinSize) else fixed(if (isHorizontal) 50 else 100),
                        id = "item$index",
                        margins = itemMargins,
                        text = constant(index.toString()),
                        visibility = visibilityExpression("@{visible_items > $index ? 'visible' : 'gone'}"),
                        width = if (isHorizontal && matchParentScrollAxis) matchParent(minSize = itemMinSize) else fixed(if (isHorizontal) 100 else 50),
                    )
                },
                orientation = constant(orientation),
                paddings = if (isHorizontal) {
                    DivEdgeInsets(start = intExpression("@{start_padding}"))
                } else {
                    DivEdgeInsets(top = intExpression("@{start_padding}"))
                },
                scrollContentAlignment = MutableExpression(
                    expressionKey = "test",
                    rawExpression = "@{alignment}",
                    converter = DivGallery.ContentAlignment::fromString,
                    validator = { true },
                    valueConversion = ExpressionValueConversion.DEFAULT,
                    evaluationErrorHandler = throwingErrorHandler,
                    typeHelper = TypeHelper.from(default = DivGallery.ContentAlignment.CENTER) {
                        it is DivGallery.ContentAlignment
                    },
                ),
                scrollMode = MutableExpression(
                    expressionKey = "test",
                    rawExpression = "@{scroll_mode}",
                    converter = DivGallery.ScrollMode::fromString,
                    validator = { true },
                    valueConversion = ExpressionValueConversion.DEFAULT,
                    evaluationErrorHandler = throwingErrorHandler,
                    typeHelper = TypeHelper.from(default = DivGallery.ScrollMode.DEFAULT) {
                        it is DivGallery.ScrollMode
                    },
                ),
                width = fixed(if (isHorizontal) 300 else 108),
            ),
        )
        showGallery(layoutDirection)
    }

    private fun scopedItemGallery(scopedItem: Div): Div = gallery(
        height = fixed(108),
        id = "gallery",
        items = listOf(scopedItem) + List(15) { index ->
            text(
                height = fixed(50),
                id = "item${index + 1}",
                text = constant("${index + 1}"),
                width = fixed(100),
            )
        },
    )

    private fun ComposeUiTest.showGallery(layoutDirection: LayoutDirection = LayoutDirection.Ltr) {
        restoreState = setRestorableContent {
            divContext = rememberDivContext(configuration)
            CompositionLocalProvider(
                LocalDivContext provides divContext,
                LocalLayoutDirection provides layoutDirection,
            ) {
                DivView(data = galleryData)
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.assertDefaultItemCentered() {
        assertEquals(galleryBounds().center.x, itemBounds(8).center.x, absoluteTolerance = 0.5f)
    }

    private fun ComposeUiTest.assertSnappedItemCentered() {
        val galleryCenter = galleryBounds().center.x
        val closestDistance = onAllNodes(
            SemanticsMatcher("gallery item") {
                it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("item") == true
            }
        ).fetchSemanticsNodes().minOf { abs(it.boundsInRoot.center.x - galleryCenter) }

        assertEquals(0f, closestDistance, absoluteTolerance = 0.5f)
    }

    private fun ComposeUiTest.assertItemEndsAtGalleryEnd(index: Int) {
        val item = onNodeWithTag("item$index").fetchSemanticsNode()
        assertEquals(galleryBounds().right, item.positionInRoot.x + item.size.width, absoluteTolerance = 0.5f)
    }

    private fun ComposeUiTest.galleryBounds() = onNodeWithTag("gallery").fetchSemanticsNode().boundsInRoot

    private fun ComposeUiTest.itemBounds(index: Int) = onNodeWithTag("item$index").fetchSemanticsNode().boundsInRoot
}
