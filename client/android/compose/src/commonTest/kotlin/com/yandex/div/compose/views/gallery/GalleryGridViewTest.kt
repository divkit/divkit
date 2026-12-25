package com.yandex.div.compose.views.gallery

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeWithVelocity
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.DivContainer
import com.yandex.div.model.DivEdgeInsets
import com.yandex.div.model.DivGallery
import com.yandex.div.model.DivSize
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.gallery
import com.yandex.div.test.model.matchParent
import com.yandex.div.test.model.text
import com.yandex.div.test.model.wrapContent
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class GalleryGridViewTest : ComposeTestBase() {
    private val configuration = divConfiguration { reporter = TestReporter() }

    @Test
    fun `horizontal gallery puts next item in shortest lane when axes are bounded`() =
        runComposeUiTest {
            setGalleryContent(
                height = fixed(108),
                itemSizes = listOf(100L to 50L, 50L to 50L, 50L to 50L, 50L to 50L),
                orientation = DivGallery.Orientation.HORIZONTAL,
            )

            val bounds = List(4) { itemBounds(it) }
            val laneStarts = listOf(bounds[0].top, bounds[1].top)

            assertEquals(listOf(0, 1, 1, 0), bounds.map { laneStarts.indexOf(it.top) })
        }

    @Test
    fun `vertical wrap content gallery puts next item in shortest lane`() = runComposeUiTest {
        setGalleryContent(
            height = wrapContent(),
            itemSizes = listOf(50L to 100L, 50L to 50L, 50L to 50L, 50L to 50L),
            orientation = DivGallery.Orientation.VERTICAL,
        )

        val bounds = List(4) { itemBounds(it) }
        val laneStarts = listOf(bounds[0].left, bounds[1].left)

        assertEquals(listOf(0, 1, 1, 0), bounds.map { laneStarts.indexOf(it.left) })
    }

    @Test
    fun `match parent item fills resolved lane in wrap content gallery`() = runComposeUiTest {
        setDivContent(
            configuration,
            gallery(
                columnCount = 2,
                height = fixed(100),
                items = listOf(
                    text(
                        height = fixed(50),
                        id = "fixedItem",
                        text = constant("fixed"),
                        width = fixed(100),
                    ),
                    text(
                        height = fixed(50),
                        id = "matchParentItem",
                        text = constant(""),
                        width = matchParent(),
                    ),
                ),
                orientation = constant(DivGallery.Orientation.VERTICAL),
                width = wrapContent(),
            ),
        )

        assertEquals(itemBounds("fixedItem").width, itemBounds("matchParentItem").width)
    }

    @Test
    fun `gallery in wrap content container with match parent sibling shows items`() =
        runComposeUiTest {
            setDivContent(
                configuration,
                container(
                    items = listOf(
                        text(height = matchParent(), text = "stretched"),
                        text(height = fixed(100), text = "sizing"),
                        gallery(
                            columnCount = 2,
                            items = listOf(text(text = "item")),
                        ),
                    ),
                    orientation = DivContainer.Orientation.HORIZONTAL,
                ),
            )

            onNodeWithText("item").assertIsDisplayed()
        }

    @Test
    fun `default item keeps lanes assigned from the first item`() = runComposeUiTest {
        setGalleryContent(
            defaultItem = 5L,
            height = fixed(108),
            itemSizes = listOf(
                300L to 50L,
                400L to 50L,
                200L to 50L,
                300L to 50L,
                400L to 50L,
                200L to 50L,
                300L to 50L,
            ),
            orientation = DivGallery.Orientation.HORIZONTAL,
        )

        assertTrue(itemBounds(4).top < itemBounds(5).top)
    }

    @Test
    fun `wrap content grid supports nested gallery items`() = runComposeUiTest {
        setDivContent(
            configuration,
            gallery(
                columnCount = 2,
                height = wrapContent(),
                items = listOf(
                    gallery(
                        height = wrapContent(),
                        items = listOf(
                            text(
                                height = fixed(50),
                                id = "nestedItem",
                                text = constant("nested"),
                                width = fixed(100),
                            )
                        ),
                        width = fixed(100),
                    ),
                    text(
                        height = fixed(30),
                        text = constant("second lane"),
                        width = fixed(50),
                    ),
                ),
                width = fixed(300),
            ),
        )

        assertTrue(itemBounds("nestedItem").height > 0f)
    }

    @Test
    fun `empty wrap content grid does not reserve lane spacing`() = runComposeUiTest {
        setDivContent(
            configuration,
            gallery(
                columnCount = 2,
                height = wrapContent(),
                id = "emptyGallery",
                itemSpacing = constant(16L),
                width = fixed(300),
            ),
        )

        assertEquals(0f, itemBounds("emptyGallery").height)
    }

    @Test
    fun `vertical wrap content gallery places first lane on the right in rtl`() = runComposeUiTest {
        setGalleryContent(
            crossSpacing = 8L,
            height = fixed(200),
            itemSizes = listOf(40L to 50L, 40L to 50L),
            layoutDirection = LayoutDirection.Rtl,
            orientation = DivGallery.Orientation.VERTICAL,
            width = wrapContent(),
        )

        assertEquals(itemBounds("gallery").right, itemBounds(0).right)
        assertTrue(itemBounds(1).right < itemBounds(0).left)
    }

    @Test
    fun `horizontal wrap content gallery lays out each lane from the right in rtl`() =
        runComposeUiTest {
            setGalleryContent(
                height = wrapContent(),
                itemSizes = listOf(50L to 40L, 50L to 40L, 50L to 40L),
                layoutDirection = LayoutDirection.Rtl,
                orientation = DivGallery.Orientation.HORIZONTAL,
                width = wrapContent(),
            )

            assertEquals(itemBounds("gallery").right, itemBounds(0).right)
            assertTrue(itemBounds(2).right < itemBounds(0).left)
        }

    @Test
    fun `vertical wrap content gallery reserves all configured lanes`() = runComposeUiTest {
        setGalleryContent(
            columnCount = 3,
            crossSpacing = 8L,
            height = fixed(200),
            itemSizes = listOf(40L to 50L, 40L to 50L),
            orientation = DivGallery.Orientation.VERTICAL,
            width = wrapContent(),
        )

        val expectedWidth = with(density) { 3 * 40.dp.roundToPx() + 2 * 8.dp.roundToPx() }
        assertEquals(expectedWidth.toFloat(), itemBounds("gallery").width)
    }

    @Test
    fun `horizontal wrap content gallery reserves all configured lanes`() = runComposeUiTest {
        setGalleryContent(
            columnCount = 3,
            crossSpacing = 8L,
            height = wrapContent(),
            itemSizes = listOf(50L to 40L, 50L to 40L),
            orientation = DivGallery.Orientation.HORIZONTAL,
        )

        val expectedHeight = with(density) { 3 * 40.dp.roundToPx() + 2 * 8.dp.roundToPx() }
        assertEquals(expectedHeight.toFloat(), itemBounds("gallery").height)
    }

    @Test
    fun `horizontal wrap content gallery scrolls when its width is bounded`() = runComposeUiTest {
        setGalleryContent(
            height = wrapContent(),
            itemSizes = List(8) { 100L to 50L },
            orientation = DivGallery.Orientation.HORIZONTAL,
        )

        onNodeWithTag("gallery").performTouchInput {
            swipeWithVelocity(start = centerRight, end = centerLeft, endVelocity = 0f)
        }

        assertTrue(unclippedItemBounds(0).left < itemBounds("gallery").left)
        assertEquals(
            itemBounds("gallery").right,
            unclippedItemBounds(6).right,
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `vertical wrap content gallery scrolls when its height is bounded`() = runComposeUiTest {
        setGalleryContent(
            height = fixed(300),
            itemSizes = List(8) { 50L to 100L },
            orientation = DivGallery.Orientation.VERTICAL,
            width = wrapContent(),
        )

        onNodeWithTag("gallery").performTouchInput {
            swipeWithVelocity(start = bottomCenter, end = topCenter, endVelocity = 0f)
        }

        assertTrue(unclippedItemBounds(0).top < itemBounds("gallery").top)
        assertEquals(
            itemBounds("gallery").bottom,
            unclippedItemBounds(6).bottom,
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `match parent item fills bounded width of horizontal wrap content gallery`() =
        runComposeUiTest {
            setMatchParentGalleryContent(DivGallery.Orientation.HORIZONTAL)

            val padding = with(density) { 10.dp.toPx() }
            assertEquals(
                itemBounds("gallery").width - padding,
                itemBounds("item0").width,
                absoluteTolerance = 0.5f,
            )
        }

    @Test
    fun `match parent item fills bounded height of vertical wrap content gallery`() =
        runComposeUiTest {
            setMatchParentGalleryContent(DivGallery.Orientation.VERTICAL)

            val padding = with(density) { 10.dp.toPx() }
            assertEquals(
                itemBounds("gallery").height - padding,
                itemBounds("item0").height,
                absoluteTolerance = 0.5f,
            )
        }

    @Test
    fun `default item scrolls bounded horizontal wrap content gallery`() = runComposeUiTest {
        setGalleryContent(
            defaultItem = 5L,
            height = wrapContent(),
            itemSizes = List(12) { 100L to 50L },
            orientation = DivGallery.Orientation.HORIZONTAL,
        )

        assertEquals(
            itemBounds("gallery").left,
            unclippedItemBounds(5).left,
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `default item scrolls bounded vertical wrap content gallery`() = runComposeUiTest {
        setGalleryContent(
            defaultItem = 5L,
            height = fixed(300),
            itemSizes = List(12) { 50L to 100L },
            orientation = DivGallery.Orientation.VERTICAL,
            width = wrapContent(),
        )

        assertEquals(
            itemBounds("gallery").top,
            unclippedItemBounds(5).top,
            absoluteTolerance = 0.5f,
        )
    }

    @Test
    fun `paging wrap content gallery snaps an item to the center after fling`() = runComposeUiTest {
        setGalleryContent(
            height = wrapContent(),
            itemSizes = List(40) { 100L to 50L },
            orientation = DivGallery.Orientation.HORIZONTAL,
            scrollMode = DivGallery.ScrollMode.PAGING,
        )

        onNodeWithTag("gallery").performTouchInput {
            swipeWithVelocity(start = centerRight, end = centerLeft, endVelocity = 2000f)
        }
        waitForIdle()

        val galleryCenter = itemBounds("gallery").center.x
        val closestDistance = List(40) {
            abs(unclippedItemBounds(it).center.x - galleryCenter)
        }.min()
        assertTrue(unclippedItemBounds(0).left < itemBounds("gallery").left)
        assertEquals(0f, closestDistance, absoluteTolerance = 0.5f)
    }

    private fun ComposeUiTest.setMatchParentGalleryContent(orientation: DivGallery.Orientation) {
        val isHorizontal = orientation == DivGallery.Orientation.HORIZONTAL
        setDivContent(
            configuration,
            gallery(
                columnCount = 2,
                height = if (isHorizontal) wrapContent() else fixed(300),
                id = "gallery",
                items = listOf(
                    text(
                        height = if (isHorizontal) fixed(50) else matchParent(),
                        id = "item0",
                        text = constant("match parent"),
                        width = if (isHorizontal) matchParent() else fixed(50),
                    ),
                    text(
                        height = fixed(50),
                        id = "item1",
                        text = constant("fixed"),
                        width = fixed(50),
                    ),
                ),
                orientation = constant(orientation),
                paddings = if (isHorizontal) {
                    DivEdgeInsets(start = constant(10L))
                } else {
                    DivEdgeInsets(top = constant(10L))
                },
                width = if (isHorizontal) fixed(300) else wrapContent(),
            ),
        )
    }

    private fun ComposeUiTest.setGalleryContent(
        columnCount: Int = 2,
        crossSpacing: Long? = null,
        defaultItem: Long = 0L,
        height: DivSize,
        itemSizes: List<Pair<Long, Long>>,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        orientation: DivGallery.Orientation,
        scrollMode: DivGallery.ScrollMode = DivGallery.ScrollMode.DEFAULT,
        width: DivSize = fixed(300),
    ) {
        val galleryData = data(
            gallery(
                columnCount = columnCount,
                crossSpacing = crossSpacing?.let(::constant),
                defaultItem = constant(defaultItem),
                height = height,
                id = "gallery",
                items = itemSizes.mapIndexed { index, (width, itemHeight) ->
                    text(
                        height = fixed(constant(itemHeight)),
                        id = "item$index",
                        text = constant(index.toString()),
                        width = fixed(constant(width)),
                    )
                },
                orientation = constant(orientation),
                scrollMode = constant(scrollMode),
                width = width,
            )
        )
        setContentWithDivContext(configuration = configuration) {
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                DivView(data = galleryData)
            }
        }
    }

    private fun ComposeUiTest.itemBounds(index: Int) =
        itemBounds("item$index")

    private fun ComposeUiTest.itemBounds(tag: String) =
        onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun ComposeUiTest.unclippedItemBounds(index: Int): Rect = with(density) {
        onNodeWithTag("item$index").getUnclippedBoundsInRoot().toRect()
    }
}
