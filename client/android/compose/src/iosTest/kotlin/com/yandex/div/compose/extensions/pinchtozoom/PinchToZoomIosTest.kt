package com.yandex.div.compose.extensions.pinchtozoom

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.PlatformContext
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.scene.CanvasLayersComposeScene
import androidx.compose.ui.scene.ComposeScene
import androidx.compose.ui.scene.ComposeSceneContext
import androidx.compose.ui.scene.ComposeScenePointer
import androidx.compose.ui.scene.PlatformLayersComposeScene
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actions.DivActionData
import com.yandex.div.compose.actions.DivActionHandlingContext
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.actions.DivExternalActionHandler
import com.yandex.div.compose.actions.actions
import com.yandex.div.compose.actions.observedActions
import com.yandex.div.compose.context.LocalDivViewContext
import com.yandex.div.compose.context.onComposition
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.di.WithLocalComponent
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.state.WithRootStatePath
import com.yandex.div.compose.utils.applyIfNotNull
import com.yandex.div.compose.utils.scroll.CrossAxisAlignment
import com.yandex.div.compose.utils.scroll.OrientedLazyList
import com.yandex.div.compose.utils.scroll.restrictParentScroll
import com.yandex.div.compose.views.DivContentDecorator
import com.yandex.div.compose.views.pager.PagerSwipeLimiter
import com.yandex.div.compose.views.pager.pagerSwipe
import com.yandex.div.compose.views.pager.rememberPagerFlingBehavior
import com.yandex.div.model.Div
import com.yandex.div.model.DivExtension
import com.yandex.div.render.common.animation.DivAnimationsEnabledProvider
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.data
import com.yandex.div.test.model.image
import com.yandex.div.test.model.text
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val EXTENSION_ID = "pinch-to-zoom"

@OptIn(InternalComposeUiApi::class, ExperimentalComposeUiApi::class)
class PinchToZoomIosTest {

    private val reporter = TestReporter()
    private val enabled = Variable.BooleanVariable("enabled", true)
    private val extensions = listOf(DivExtension(id = EXTENSION_ID))
    private val size = IntSize(240, 240)
    private val scroll = ScrollState(0)
    private val pages = LazyListState()
    private var settledPage = 0
    private val scheduler = TestCoroutineScheduler()
    private val status = Variable.StringVariable("status", "initial")
    private val actionSources = mutableListOf<DivActionSource>()
    private val target = ImageBitmap(size.width, size.height)
    private var time = 0L

    @Test
    fun `spreading two fingers enlarges the image around their midpoint`() = withScene {
        pinch()

        move(60f, 140f)

        assertPixel(30, 100, Color.Red)
        assertPixel(175, 100, Color.Red)
    }

    @Test
    fun `zooming around an off-center pinch keeps the midpoint fixed`() = withScene {
        pinch(70f, 110f)

        move(50f, 130f)

        assertPixel(25, 100, Color.Green)
        assertPixel(185, 100, Color.Red)
    }

    @Test
    fun `at one and a half scale the image moves by half the pan`() = withScene {
        pinch()
        move(70f, 130f)

        move(110f, 170f)

        assertPixel(50, 100, Color.Green)
        assertPixel(70, 100, Color.Red)
        assertPixel(170, 100, Color.Red)
        assertPixel(190, 100, Color.Green)
    }

    @Test
    fun `an image taller than the window stays aligned when zoom opens`() {
        withScene(content = { ImageContent(it, imageHeight = 320.dp) }) {
            pinch()

            assertPixel(100, 59, Color.Green)
            assertPixel(100, 60, Color.Red)
        }
    }

    @Test
    fun `zooming an image taller than the window keeps the pinch midpoint fixed`() {
        withScene(content = { ImageContent(it, imageHeight = 320.dp) }) {
            pinch()

            move(60f, 140f)

            assertPixel(100, 19, Color.Green)
            assertPixel(100, 20, Color.Red)
        }
    }

    @Test
    fun `the status bar inset does not shift the zoomed image`() {
        val platform = object : PlatformContext.Empty() {
            override val windowInsets = object : PlatformWindowInsets {
                override val systemBars = PlatformInsets(getTop = { 24 })
            }
        }
        withScene(scene = CanvasLayersComposeScene(size = size, platformContext = platform)) {
            pinch()

            move(60f, 140f)

            assertPixel(100, 19, Color.Green)
            assertPixel(100, 20, Color.Red)
        }
    }

    @Test
    fun `zoom stays over the source in RTL`() = withScene(direction = LayoutDirection.Rtl) {
        pinch()

        move(60f, 140f)

        assertPixel(30, 100, Color.Red)
        assertPixel(175, 100, Color.Red)
        assertPixel(210, 100, Color.Green)
    }

    @Test
    fun `a new pinch interrupts the return without losing its popup`() = withScene {
        releaseCenteredPinch()
        frames(2)

        pinch()
        move(60f, 140f)
        frames(16)

        assertPixel(30, 100, Color.Red)
    }

    @Test
    fun `a repeated pinch uses the current animation setting`() {
        val animations = MutableStateFlow(true)
        withScene(animations = animations) {
            releaseZoomedImage()
            frames(2)
            animations.value = false
            frames(2)

            pinch()
            move(60f, 140f)
            assertPixel(30, 100, Color.Red)
            send(
                PointerEventType.Release,
                finger(1, 60f, down = false),
                finger(2, 140f, down = false),
            )
            frames(2)

            assertPixel(30, 100, Color.Green)
            assertPixel(100, 100, Color.Red)
        }
    }

    @Test
    fun `a repeated pinch released between frames does not block scrolling`() = withScene {
        releaseCenteredPinch()
        frames(2)

        releaseCenteredPinch(renderBetweenEvents = false)
        renderUntilIdle()

        dragUp()
        assertTrue(scroll.value > 0)
    }

    @Test
    fun `an identical pinch between frames gets its own return animation`() = withScene {
        releaseCenteredPinch()
        frames(8)

        releaseCenteredPinch(renderBetweenEvents = false)
        frames(5)

        assertPixel(50, 100, Color.Red)
    }

    @Test
    fun `a pinch outside the returning source does not take over the popup`() = withScene {
        panZoomedImage()
        liftFirstFinger()
        send(PointerEventType.Release, finger(2, 180f, 60f, false))
        frames(2)

        pinch(170f, 210f)
        move(150f, 230f)

        assertPixel(30, 100, Color.Green)
        assertPixel(100, 100, Color.Red)
        assertPixel(200, 100, Color.Green)
    }

    @Test
    fun `touches on opposite sides of the source do not restart zoom`() = withScene {
        releaseCenteredPinch()
        frames(2)

        pinch(40f, 160f)
        move(10f, 190f)

        assertPixel(50, 100, Color.Green)
    }

    @Test
    fun `a pinch with one finger outside the source does not restart zoom`() = withScene {
        releaseCenteredPinch()
        frames(2)

        pinch(80f, 160f)
        move(40f, 200f)

        assertPixel(50, 100, Color.Green)
    }

    @Test
    fun `the parent scrolls again after a pinch`() = withScene {
        panZoomedImage()
        liftFirstFinger()
        send(PointerEventType.Release, finger(2, 180f, 60f, false))
        renderUntilIdle()

        dragUp()

        assertTrue(scroll.value > 0)
    }

    @Test
    fun `dragging with two fingers pans the image without scrolling the parent`() = withScene {
        pinch()
        move(60f, 140f)

        move(100f, 180f, 60f)

        assertPixel(30, 100, Color.Green)
        assertPixel(200, 60, Color.Red)
        assertEquals(0, scroll.value)
    }

    @Test
    fun `lifting one finger keeps the image enlarged`() = withScene {
        panZoomedImage()

        liftFirstFinger()

        assertPixel(200, 60, Color.Red)
    }

    @Test
    fun `the image returns to its source after the last finger is lifted`() = withScene {
        panZoomedImage()
        liftFirstFinger()

        send(PointerEventType.Release, finger(2, 180f, 60f, false))
        frames(2)
        assertPixel(160, 60, Color.Red)
        renderUntilIdle()

        assertPixel(160, 60, Color.Green)
        assertPixel(100, 100, Color.Red)
    }

    @Test
    fun `cancelling restores the source without animation`() {
        withScene(animations = MutableStateFlow(false)) {
            pinch()
            move(60f, 140f)
            assertPixel(30, 100, Color.Red)

            cancelPointerInput()
            frames(2)

            assertPixel(30, 100, Color.Green)
            assertPixel(100, 100, Color.Red)
        }
    }

    @Test
    fun `the parent scrolls again after a cancelled pinch`() = withScene {
        panZoomedImage()
        cancelPointerInput()
        renderUntilIdle()

        dragUp()

        assertTrue(scroll.value > 0)
    }

    @Test
    fun `dragging with one finger scrolls the parent`() = withScene {
        dragUp()

        assertTrue(scroll.value > 0)
    }

    @Test
    fun `an unsupported element reports an error and stays unzoomed`() {
        reporter.failOnError = false
        withScene(element = text(text = "Unsupported", extensions = extensions)) {
            pinch()
            move(60f, 140f)

            assertPixel(30, 100, Color.Green)
            assertPixel(100, 100, Color.Red)
            assertEquals(
                listOf("Extension pinch-to-zoom can be applied for images only."),
                reporter.errors,
            )
        }
    }

    @Test
    fun `the source stays visible while the popup is waiting for placement`() {
        val layers = CanvasLayersComposeScene(size = size)
        try {
            val source = PlatformLayersComposeScene(
                size = size,
                composeSceneContext = layers as ComposeSceneContext,
            )
            withScene(scene = source) {
                pinch()
                move(100f, 180f)

                assertPixel(70, 100, Color.Red)
                assertPixel(200, 100, Color.Green)
                layers.render(Canvas(target), time)
                assertPixel(200, 100, Color.Red)
            }
        } finally {
            layers.close()
        }
    }

    @Test
    fun `removing a placed popup restores the source during a pinch`() {
        val extension = DivExtension(id = EXTENSION_ID, isEnabled = booleanExpression("@{enabled}"))
        withScene(element = image(extensions = listOf(extension))) {
            pinch()
            move(100f, 180f)
            assertPixel(200, 100, Color.Red)
            move(120f, 200f)
            assertPixel(70, 100, Color.Green)

            enabled.set(false)
            renderUntilIdle()

            assertPixel(200, 100, Color.Green)
            assertPixel(70, 100, Color.Red)
        }
    }

    @Test
    fun `an image without the extension stays unzoomed`() = withScene(element = image()) {
        pinch()
        move(60f, 140f)

        assertPixel(30, 100, Color.Green)
        assertPixel(100, 100, Color.Red)
    }

    @Test
    fun `panning the enlarged image towards the next page keeps the pager still`() = withPager {
        pinch()
        move(60f, 140f)

        move(10f, 90f)

        assertPixel(8, 100, Color.Red)
        assertPixel(170, 100, Color.Green)
        assertEquals(0, pages.firstVisibleItemIndex)
        assertEquals(0, pages.firstVisibleItemScrollOffset)
    }

    @Test
    fun `a swipe turns the page after the pinch ends`() = withPager {
        releaseZoomedImage()
        renderUntilIdle()

        swipeLeft()

        assertNextPage()
    }

    @Test
    fun `a swipe turns the page after the pinch is cancelled`() = withPager {
        panZoomedImage()
        assertPixel(200, 60, Color.Red)
        cancelPointerInput()
        renderUntilIdle()

        swipeLeft()

        assertNextPage()
    }

    @Test
    fun `a swipe turns the page immediately after a pinch with animations disabled`() {
        withPager(animations = MutableStateFlow(false)) {
            releaseZoomedImage()
            frames(2)

            swipeLeft()

            assertNextPage()
        }
    }

    @Test
    fun `holding a pinch does not trigger the long tap action`() = withLongTapImage {
        pinch()

        scheduler.advanceUntilIdle()
        move(65f, 135f)
        assertPixel(45, 100, Color.Red)
        send(PointerEventType.Release, finger(1, 65f, down = false), finger(2, 135f, down = false))
        renderUntilIdle()

        assertEquals("initial", status.getValue())
        assertTrue(actionSources.isEmpty())
    }

    @Test
    fun `a separate long press after a pinch triggers the action once`() = withLongTapImage {
        releaseZoomedImage()
        renderUntilIdle()

        send(PointerEventType.Press, finger(1, 100f))
        scheduler.advanceUntilIdle()
        send(PointerEventType.Release, finger(1, 100f, down = false))
        renderUntilIdle()

        assertEquals("long_tap", status.getValue())
        assertEquals(listOf(DivActionSource.LONG_TAP), actionSources)
    }

    private fun withLongTapImage(test: ComposeScene.() -> Unit) {
        val longTap = action(
            id = "longtap_actions",
            url = "div-action://set_variable?name=status&value=long_tap",
        )
        withScene(
            element = image(extensions = extensions, longTapActions = listOf(longTap)),
            scene = CanvasLayersComposeScene(
                size = size,
                coroutineContext = StandardTestDispatcher(scheduler),
            ),
            test = test,
        )
    }

    private fun withPager(animations: StateFlow<Boolean>? = null, test: ComposeScene.() -> Unit) {
        withScene(animations = animations, content = { Pager(it) }, test = test)
    }

    private fun withScene(
        animations: StateFlow<Boolean>? = null,
        element: Div = image(extensions = extensions),
        direction: LayoutDirection = LayoutDirection.Ltr,
        scene: ComposeScene = CanvasLayersComposeScene(size = size, layoutDirection = direction),
        content: @Composable (Div) -> Unit = { ImageContent(it) },
        test: ComposeScene.() -> Unit,
    ) {
        val configuration = divConfiguration {
            reporter = this@PinchToZoomIosTest.reporter
            extensionHandlers = mapOf(EXTENSION_ID to PinchToZoomExtensionHandler())
            variableController.declare(enabled)
            variableController.declare(status)
            actionHandler = object : DivExternalActionHandler {
                override fun onActionTriggered(
                    context: DivActionHandlingContext,
                    action: DivActionData,
                ) {
                    actionSources += action.source
                }
            }
            animations?.let { flow ->
                animationsEnabledProvider = object : DivAnimationsEnabledProvider {
                    override val animationsEnabled = flow
                }
            }
        }
        val context = DivContext(configuration)
        val card = data(element)
        val view = context.component.viewContextFactory.getOrCreate(card)
        try {
            scene.setContent {
                view.onComposition()
                CompositionLocalProvider(
                    LocalDivViewContext provides view,
                    LocalComponent provides view.rootLocalComponent,
                ) {
                    val state = checkNotNull(view.activeRootState)
                    WithRootStatePath(state.stateId) {
                        WithLocalComponent(state.div.value()) {
                            content(state.div)
                        }
                    }
                }
            }
            scene.renderUntilIdle()
            scene.test()
        } finally {
            scene.close()
            context.clearViewContext(card)
            context.component.imageLoader.shutdown()
            context.component.mainCoroutineScope.cancel()
        }
    }

    @Composable
    private fun ImageContent(root: Div, imageHeight: Dp = 80.dp) {
        Box(Modifier.fillMaxSize().background(Color.Green).verticalScroll(scroll)) {
            Box(
                modifier = Modifier.fillMaxWidth().height(480.dp),
                contentAlignment = AbsoluteAlignment.TopLeft,
            ) {
                ZoomableImage(root, imageHeight)
            }
        }
    }

    @Composable
    private fun ZoomableImage(root: Div, height: Dp) {
        val decoration = Modifier.applyIfNotNull(root.observedActions()) {
            actions(it, isFocusable = false, actionOwner = root.value())
        }
        DivContentDecorator(root, decoration).Content(Modifier.absoluteOffset(60.dp, 60.dp)) {
            Box(it.size(width = 80.dp, height = height).background(Color.Red))
        }
    }

    @Composable
    private fun Pager(root: Div) {
        val direction = LocalLayoutDirection.current
        val pageWidth = 212.dp
        val pageWidthPx = with(LocalDensity.current) { pageWidth.roundToPx() }
        val limiter = remember(direction, pageWidthPx) {
            PagerSwipeLimiter(
                listState = pages,
                snapPosition = SnapPosition.Center,
                neighbourSize = { pageWidthPx },
                layoutDirection = direction,
                multiPageScroll = { false },
                settledPage = { settledPage },
                onTargetPageCalculated = { settledPage = it },
            )
        }
        OrientedLazyList(
            isHorizontal = true,
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Green)
                .restrictParentScroll(isHorizontal = true)
                .pagerSwipe(limiter),
            listState = pages,
            contentPadding = PaddingValues(horizontal = 4.dp),
            itemSpacing = 4.dp,
            crossAxisAlignment = CrossAxisAlignment.START,
            flingBehavior = rememberPagerFlingBehavior(limiter),
        ) {
            items(4) {
                Box(Modifier.width(pageWidth).fillMaxHeight()) {
                    ZoomableImage(root, height = 80.dp)
                }
            }
        }
    }

    private fun ComposeScene.releaseCenteredPinch(renderBetweenEvents: Boolean = true) {
        send(PointerEventType.Press, finger(1, 80f))
        send(PointerEventType.Press, finger(1, 80f), finger(2, 120f))
        if (renderBetweenEvents) renderUntilIdle()

        send(PointerEventType.Move, finger(1, 60f), finger(2, 140f))
        if (renderBetweenEvents) renderUntilIdle()

        send(PointerEventType.Release, finger(1, 60f, down = false), finger(2, 140f, down = false))
    }

    private fun ComposeScene.releaseZoomedImage() {
        panZoomedImage()
        assertPixel(200, 60, Color.Red)
        liftFirstFinger()
        send(PointerEventType.Release, finger(2, 180f, 60f, false))
    }

    private fun ComposeScene.swipeLeft() {
        send(PointerEventType.Press, finger(1, 135f))
        send(PointerEventType.Move, finger(1, 90f))
        send(PointerEventType.Move, finger(1, 45f))
        send(PointerEventType.Move, finger(1, 5f))
        send(PointerEventType.Release, finger(1, 5f, down = false))
        renderUntilIdle()
    }

    private fun assertNextPage() {
        assertEquals(1, settledPage)
        val next = pages.layoutInfo.visibleItemsInfo.single { it.index == 1 }
        assertEquals(10, next.offset)
    }

    private fun ComposeScene.pinch(left: Float = 80f, right: Float = 120f) {
        send(PointerEventType.Press, finger(1, left))
        send(PointerEventType.Press, finger(1, left), finger(2, right))
        renderUntilIdle()
    }

    private fun ComposeScene.dragUp() {
        send(PointerEventType.Press, finger(1, 100f, 130f))
        send(PointerEventType.Move, finger(1, 100f, 80f))
        send(PointerEventType.Move, finger(1, 100f, 30f))
        renderUntilIdle()
        cancelPointerInput()
    }

    private fun ComposeScene.panZoomedImage() {
        pinch()
        move(60f, 140f)
        move(100f, 180f, 60f)
    }

    private fun ComposeScene.liftFirstFinger() {
        send(PointerEventType.Release, finger(1, 100f, 60f, false), finger(2, 180f, 60f))
        renderUntilIdle()
    }

    private fun ComposeScene.move(x1: Float, x2: Float, y: Float = 100f) {
        send(PointerEventType.Move, finger(1, x1, y), finger(2, x2, y))
        renderUntilIdle()
    }

    private fun finger(id: Long, x: Float, y: Float = 100f, down: Boolean = true) =
        ComposeScenePointer(PointerId(id), Offset(x, y), down, PointerType.Touch)

    private fun ComposeScene.send(type: PointerEventType, vararg touches: ComposeScenePointer) {
        time += 16_000_000L
        sendPointerEvent(type, touches.toList(), timeMillis = time / 1_000_000L)
    }

    private fun ComposeScene.renderUntilIdle() {
        var rendered = 0
        do {
            frames(1)
            rendered++
            assertTrue(rendered <= 60, "Zoom still has pending frames")
        } while (hasInvalidations())
    }

    private fun ComposeScene.frames(count: Int) {
        repeat(count) {
            time += 16_000_000L
            render(Canvas(target), time)
        }
    }

    private fun assertPixel(x: Int, y: Int, expected: Color) {
        assertEquals(expected, target.toPixelMap()[x, y], "Pixel ($x, $y)")
    }
}
