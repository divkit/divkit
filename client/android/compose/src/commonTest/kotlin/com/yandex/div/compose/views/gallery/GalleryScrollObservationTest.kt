package com.yandex.div.compose.views.gallery

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ScrollWheel
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeWithVelocity
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.DivView
import com.yandex.div.compose.LocalDivContext
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.observer.RecordingComponentObserver
import com.yandex.div.compose.observer.RecordingComponentObserver.ScrollCompleted
import com.yandex.div.compose.observer.RecordingComponentObserver.SignificantScroll
import com.yandex.div.compose.observer.events.DivGalleryScrollEvent
import com.yandex.div.compose.observer.events.DivScrollDirection
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.model.Div
import com.yandex.div.model.DivData
import com.yandex.div.model.DivEdgeInsets
import com.yandex.div.model.DivGallery
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.data
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.gallery
import com.yandex.div.test.model.scrollByAction
import com.yandex.div.test.model.text
import com.yandex.div.test.model.wrapContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class GalleryScrollObservationTest : ComposeTestBase() {
    private val observer = RecordingComponentObserver()
    private lateinit var divContext: DivContext
    private lateinit var gallery: Div.Gallery
    private lateinit var card: DivData
    private val content = mutableStateOf<DivData?>(null)

    @Test
    fun `instant list scroll logs visible items on completion`() = runComposeUiTest {
        setGalleryContent()

        scrollBy(100, animated = false)

        verifyScroll(first = 1, last = 3)
    }

    @Test
    fun `animated grid scroll logs visible items on completion`() = runComposeUiTest {
        setGalleryContent(columns = 2)

        scrollBy(100, animated = true)

        verifyScroll(first = 2, last = 7)
    }

    @Test
    fun `measured lanes scroll logs visible items on completion`() = runComposeUiTest {
        setGalleryContent(columns = 2, wrapHeight = true)

        scrollBy(100, animated = false)

        verifyScroll(first = 2, last = 7)
    }

    @Test
    fun `grid scroll that stops between rows logs completion without visible items`() = runComposeUiTest {
        gallery = gallery(
            id = "gallery",
            columnCount = 2,
            orientation = constant(DivGallery.Orientation.VERTICAL),
            width = fixed(200),
            height = fixed(100),
            itemSpacing = constant(200L),
            items = List(12) { index -> text(text = constant(index.toString()), height = fixed(40)) },
        )
        showGallery(LayoutDirection.Ltr)
        scrollBy(240, animated = false)
        observer.reset()

        scrollBy(-130, animated = false)

        verifyScroll(first = -1, last = -1, direction = DivScrollDirection.BACKWARD)
    }

    @Test
    fun `movement below the significant threshold only reports completion`() = runComposeUiTest {
        setGalleryContent()

        scrollBy(5, animated = false)

        val event = DivGalleryScrollEvent(card.logId, gallery.value.id, 0, 3, DivScrollDirection.FORWARD)
        assertEquals(listOf(ScrollCompleted(event)), observer.events)
    }

    @Test
    fun `significant event describes items at threshold crossing before the action finishes`() = runComposeUiTest {
        setGalleryContent()

        scrollBy(600, animated = true, duration = 1_000)

        val first = DivGalleryScrollEvent(card.logId, gallery.value.id, 0, 3, DivScrollDirection.FORWARD)
        val last = DivGalleryScrollEvent(card.logId, gallery.value.id, 6, 8, DivScrollDirection.FORWARD)
        assertEquals(listOf(SignificantScroll(first), ScrollCompleted(last)), observer.events)
    }

    @Test
    fun `scroll clamped at start does not log movement`() = runComposeUiTest {
        setGalleryContent()

        scrollBy(-100, animated = false)

        assertTrue(observer.events.isEmpty())
    }

    @Test
    fun `backward scroll logs backward direction`() = runComposeUiTest {
        setGalleryContent(defaultItem = 3)

        scrollBy(-100, animated = false)

        verifyScroll(first = 2, last = 4, direction = DivScrollDirection.BACKWARD)
    }

    @Test
    fun `horizontal RTL scroll reports logical direction`() = runComposeUiTest {
        setGalleryContent(layoutDirection = LayoutDirection.Rtl)

        scrollBy(100, animated = false)

        verifyScroll(first = 1, last = 3, direction = DivScrollDirection.FORWARD)
    }

    @Test
    fun `visible range includes item partly shown through start padding`() = runComposeUiTest {
        setGalleryContent(padding = 20)

        scrollBy(100, animated = false)

        onNodeWithText("0").assertIsDisplayed()
        verifyScroll(first = 0, last = 3)
    }

    @Test
    fun `grid default item alignment does not log a scroll`() = runComposeUiTest {
        setGalleryContent(columns = 2, defaultItem = 4)

        assertTrue(observer.events.isEmpty())
    }

    @Test
    fun `measured lanes default alignment does not log a scroll`() = runComposeUiTest {
        setGalleryContent(columns = 2, wrapHeight = true, defaultItem = 4)

        assertTrue(observer.events.isEmpty())
    }

    @Test
    fun `swipe logs gallery without an id`() = runComposeUiTest {
        setGalleryContent(galleryId = null)

        onNode(hasScrollToIndexAction()).performTouchInput {
            swipeWithVelocity(centerRight, centerLeft, endVelocity = 0f)
        }
        waitForIdle()

        assertEquals(2, observer.events.size)
        val first = assertIs<SignificantScroll>(observer.events.first()).event
        val last = assertIs<ScrollCompleted>(observer.events.last()).event
        for (event in listOf(first, last)) {
            assertEquals(card.logId, event.cardId)
            assertEquals(null, event.galleryId)
            assertEquals(DivScrollDirection.FORWARD, event.scrollDirection)
            assertTrue(event.lastVisibleItem > event.firstVisibleItem)
        }
        assertTrue(last.firstVisibleItem > 0)
    }

    @Test
    fun `mouse wheel moving gallery reports final visible items`() = runComposeUiTest {
        setGalleryContent(vertical = true)

        onNode(hasScrollToIndexAction()).performMouseInput {
            moveTo(center)
            scroll(20f)
        }
        waitForIdle()

        onNodeWithText("11").assertIsDisplayed()
        verifyScroll(first = 6, last = 11)
    }

    @Test
    fun `mouse wheel clamped at start does not report movement`() = runComposeUiTest {
        setGalleryContent(vertical = true)

        onNode(hasScrollToIndexAction()).performMouseInput {
            moveTo(center)
            scroll(-20f)
        }
        waitForIdle()

        assertTrue(observer.events.isEmpty())
    }

    @Test
    fun `nested swipe reports both galleries when the outer gallery consumes the remainder`() = runComposeUiTest {
        setNestedContent(innerCount = 4)

        swipeInnerGallery()

        val events = observer.completedScrolls
        assertEquals(2, events.size)
        assertEquals(setOf("inner", "outer"), events.map { it.galleryId }.toSet())
        assertTrue(events.all { it.scrollDirection == DivScrollDirection.FORWARD })
    }

    @Test
    fun `nested wheel scroll completes once for each gallery that moved`() = runComposeUiTest {
        setNestedContent(innerCount = 4)

        val inner = hasScrollToIndexAction() and hasAnyAncestor(hasScrollToIndexAction())
        onNode(inner).performMouseInput {
            moveTo(center)
            scroll(20f, ScrollWheel.Horizontal)
        }
        waitForIdle()
        mainClock.advanceTimeBy(200)
        waitForIdle()

        val events = observer.completedScrolls
        assertEquals(2, events.size)
        assertEquals(setOf("inner", "outer"), events.map { it.galleryId }.toSet())
    }

    @Test
    fun `nested wheel completion waits for the last input`() = runComposeUiTest {
        setNestedContent(innerCount = 3)
        mainClock.autoAdvance = false
        val inner = hasScrollToIndexAction() and hasAnyAncestor(hasScrollToIndexAction())

        onNode(inner).performMouseInput {
            moveTo(center)
            scroll(1f, ScrollWheel.Horizontal)
        }
        mainClock.advanceTimeBy(48)
        onNode(inner).performMouseInput { scroll(1f, ScrollWheel.Horizontal) }
        mainClock.advanceTimeBy(48)
        waitForIdle()

        assertTrue(observer.completedScrolls.isEmpty())
        mainClock.advanceTimeBy(200)
        waitForIdle()

        verifyScroll(first = 0, last = 1)
    }

    @Test
    fun `outer gallery stays silent while inner gallery consumes the swipe`() = runComposeUiTest {
        setNestedContent(innerCount = 12)

        swipeInnerGallery()

        assertEquals("inner", observer.completedScrolls.single().galleryId)
    }

    @Test
    fun `fling logs one completion with the final visible items`() = runComposeUiTest {
        setGalleryContent()

        onNode(hasScrollToIndexAction()).performTouchInput {
            swipeWithVelocity(centerRight, centerLeft, endVelocity = 8_000f)
        }
        waitForIdle()

        verifyScroll(first = 9, last = 11)
    }

    @Test
    fun `mouse wheel completes after an action cancels a fling`() = runComposeUiTest {
        setGalleryContent()
        mainClock.autoAdvance = false
        val scrollable = onNode(hasScrollToIndexAction())
        scrollable.performTouchInput {
            swipeWithVelocity(centerRight, centerLeft, endVelocity = 8_000f)
        }
        mainClock.advanceTimeByFrame()
        val scrollRange = scrollable.fetchSemanticsNode()
            .config[SemanticsProperties.HorizontalScrollAxisRange]
        val flingPosition = scrollRange.value()
        mainClock.advanceTimeByFrame()
        assertTrue(scrollRange.value() > flingPosition)
        scrollBy(-10_000, animated = false)
        mainClock.advanceTimeByFrame()
        waitForIdle()
        observer.reset()

        scrollable.performMouseInput {
            moveTo(center)
            scroll(20f, ScrollWheel.Horizontal)
        }
        mainClock.autoAdvance = true
        waitForIdle()

        onNodeWithText("11").assertIsDisplayed()
        verifyScroll(first = 9, last = 11)
    }

    @Test
    fun `URL action jumping beyond visible items logs one completion`() = runComposeUiTest {
        setGalleryContent()

        runOnIdle {
            divContext.debugFeatures.performAction(
                card,
                action(url = "div-action://set_current_item?id=gallery&item=8&animated=false"),
            )
        }
        waitForIdle()

        verifyScroll(first = 8, last = 10)
    }

    @Test
    fun `replacement card logs its own card and gallery ids`() = runComposeUiTest {
        setGalleryContent()
        gallery = gallery(
            id = "replacement_gallery",
            width = fixed(300),
            height = fixed(100),
            itemSpacing = constant(0L),
            items = List(12) { index ->
                text(text = constant(index.toString()), width = fixed(100), height = fixed(50))
            },
        )
        card = data(gallery, logId = "replacement_card")
        runOnIdle { content.value = card }
        waitForIdle()

        scrollBy(100, animated = false)

        verifyScroll(first = 1, last = 3)
    }

    private fun ComposeUiTest.setGalleryContent(
        columns: Int = 1,
        wrapHeight: Boolean = false,
        galleryId: String? = "gallery",
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        vertical: Boolean = false,
        defaultItem: Int = 0,
        padding: Int = 0,
    ) {
        gallery = gallery(
            id = galleryId,
            columnCount = columns,
            defaultItem = constant(defaultItem.toLong()),
            orientation = constant(if (vertical) DivGallery.Orientation.VERTICAL else DivGallery.Orientation.HORIZONTAL),
            width = fixed(if (vertical) 100 else 300),
            height = if (wrapHeight) wrapContent() else fixed(if (vertical) 300 else 100),
            paddings = DivEdgeInsets(left = constant(padding.toLong()), right = constant(padding.toLong())),
            itemSpacing = constant(0L),
            items = List(12) { index ->
                text(text = constant(index.toString()), width = fixed(100), height = fixed(50))
            },
        )
        showGallery(layoutDirection)
    }

    private fun ComposeUiTest.setNestedContent(innerCount: Int) {
        val child = gallery(
            id = "inner", width = fixed(300), height = fixed(100), itemSpacing = constant(0L),
            items = List(innerCount) { text(text = constant("inner $it"), width = fixed(100)) },
        )
        gallery = gallery(
            id = "outer", width = fixed(300), height = fixed(100), itemSpacing = constant(0L),
            items = listOf(child, text(text = constant("outer"), width = fixed(300))),
        )
        showGallery(LayoutDirection.Ltr)
    }

    private fun ComposeUiTest.swipeInnerGallery() {
        val inner = hasScrollToIndexAction() and hasAnyAncestor(hasScrollToIndexAction())
        onNode(inner).performTouchInput {
            swipeWithVelocity(centerRight, centerLeft, endVelocity = 0f)
        }
        waitForIdle()
    }

    private fun ComposeUiTest.showGallery(layoutDirection: LayoutDirection) {
        card = data(gallery)
        content.value = card
        val configuration = divConfiguration {
            reporter = TestReporter()
            componentObserver = observer
        }
        setContentWithDivContext(configuration) {
            divContext = LocalDivContext.current
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                content.value?.let { DivView(data = it) }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.scrollBy(offset: Int, animated: Boolean, duration: Long? = null) {
        runOnIdle {
            divContext.debugFeatures.performAction(
                card,
                action(typed = scrollByAction(
                    checkNotNull(gallery.value.id),
                    offset = offset.toLong(),
                    animated = animated,
                    duration = duration?.let { constant(it) },
                )),
            )
        }
        waitForIdle()
    }

    private fun verifyScroll(first: Int, last: Int, direction: DivScrollDirection = DivScrollDirection.FORWARD) {
        assertEquals(2, observer.events.size, observer.events.toString())
        val significant = assertIs<SignificantScroll>(observer.events.first()).event
        assertEquals(card.logId, significant.cardId)
        assertEquals(gallery.value.id, significant.galleryId)
        assertEquals(direction, significant.scrollDirection)
        val completed = DivGalleryScrollEvent(card.logId, gallery.value.id, first, last, direction)
        assertEquals(ScrollCompleted(completed), observer.events.last())
    }
}
