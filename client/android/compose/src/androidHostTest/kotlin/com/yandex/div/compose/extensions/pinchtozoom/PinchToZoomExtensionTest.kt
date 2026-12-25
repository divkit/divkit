package com.yandex.div.compose.extensions.pinchtozoom

import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setContent
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.compose.views.DivContentDecorator
import com.yandex.div.model.DivExtension
import com.yandex.div.render.common.animation.DivAnimationsEnabledProvider
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.booleanExpression
import com.yandex.div.test.model.data
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.image
import com.yandex.div.test.model.text
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class PinchToZoomExtensionTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val reporter = TestReporter()
    private val enabled = Variable.BooleanVariable("enabled", true)
    private val extensions = listOf(DivExtension(id = EXTENSION_ID))
    private val toggleableExtensions = listOf(
        DivExtension(id = EXTENSION_ID, isEnabled = booleanExpression("@{enabled}"))
    )
    private var sourceDrawn = false
    private val source get() = rule.onNodeWithTag(SOURCE_TAG)
    private val popup get() = rule.onNode(isPopup())
    private val zoomed get() = rule.onNode(
        hasContentDescription("Zoom image") and hasAnyAncestor(isPopup())
    )

    @Test
    fun `a single pointer does not open the zoom popup`() {
        setImage()

        source.performTouchInput { down(0, center - Offset(20f, 0f)) }

        popup.assertDoesNotExist()
    }

    @Test
    fun `the second pointer opens the popup`() {
        setImage()
        source.performTouchInput { down(0, center - Offset(20f, 0f)) }

        source.performTouchInput { down(1, center + Offset(20f, 0f)) }

        popup.assertExists()
    }

    @Test
    fun `a tall image stays visible when its rotated bounds cannot fit in the popup`() {
        pinchTallImage(rotation = -45f)

        popup.assertDoesNotExist()
        assertTrue(isSourceDrawn())
    }

    @Test
    fun `a tall image opens the popup when its rotated bounds fit in constraints`() {
        pinchTallImage(rotation = -1f)

        popup.assertExists()
        assertFalse(isSourceDrawn())
    }

    @Test
    fun `the popup keeps a tall image within constraints when the source overrides density`() {
        pinchTallImage(rotation = -15f, densityScale = 0.5f)

        assertEquals(46_416, zoomed.fetchSemanticsNode().size.height)
        assertFalse(isSourceDrawn())
    }

    @Test
    fun `the popup stays open until the last pointer is released`() {
        setImage()
        source.startPinch()
        source.spreadFingers()

        source.performTouchInput { up(0) }

        popup.assertExists()
    }

    @Test
    fun `releasing the last pointer keeps the popup until the return animation ends`() {
        setImage()
        source.startPinch()
        source.spreadFingers()
        source.performTouchInput { up(0) }
        rule.mainClock.autoAdvance = false

        source.performTouchInput { up(1) }
        rule.mainClock.advanceTimeBy(64)
        popup.assertExists()
        rule.mainClock.autoAdvance = true

        popup.assertDoesNotExist()
        source.assertIsDisplayed()
    }

    @Test
    fun `cancelling a pinch with animations disabled immediately closes the popup`() {
        setImage(animationsEnabled = false)
        source.startPinch()
        popup.assertExists()

        rule.mainClock.autoAdvance = false
        source.performTouchInput {
            move()
            cancel()
        }
        repeat(2) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }

        popup.assertDoesNotExist()
        source.assertIsDisplayed()
    }

    @Test
    fun `the original image draws while the popup is waiting for placement`() {
        setImage(animationsEnabled = false)
        rule.mainClock.autoAdvance = false

        source.startPinch()

        popup.assertDoesNotExist()
        assertTrue(isSourceDrawn())
    }

    @Test
    fun `the original image stops drawing when the popup is placed`() {
        setImage(animationsEnabled = false)
        rule.mainClock.autoAdvance = false
        source.startPinch()
        assertTrue(isSourceDrawn())

        rule.mainClock.autoAdvance = true

        popup.assertExists()
        assertFalse(isSourceDrawn())
    }

    @Test
    fun `the popup image grows when the fingers move apart`() {
        openZoomPopup()
        val originalWidth = zoomed.fetchSemanticsNode().boundsInRoot.width

        source.spreadFingers()

        assertTrue(zoomed.fetchSemanticsNode().boundsInRoot.width > originalWidth)
    }

    @Test
    fun `moving both fingers right pans the enlarged image`() {
        openZoomPopup()
        source.spreadFingers()
        val scaledRight = zoomed.fetchSemanticsNode().boundsInRoot.right

        source.performTouchInput {
            updatePointerTo(0, center - Offset(15f, 0f))
            updatePointerTo(1, center + Offset(60f, 0f))
            move()
        }

        assertTrue(zoomed.fetchSemanticsNode().boundsInRoot.right > scaledRight)
    }

    @Test
    fun `removing the popup restores the original image during the gesture`() {
        setImage(animationsEnabled = false, extensions = toggleableExtensions)
        source.startPinch()
        popup.assertExists()
        assertFalse(isSourceDrawn())

        rule.runOnIdle { enabled.set(false) }

        popup.assertDoesNotExist()
        assertTrue(isSourceDrawn())
    }

    @Test
    fun `ending a pinch restores the original image after popup replacement`() {
        setImage(animationsEnabled = false, extensions = toggleableExtensions)
        source.startPinch()
        popup.assertExists()
        rule.runOnIdle { enabled.set(false) }
        popup.assertDoesNotExist()
        source.performTouchInput { cancel() }
        rule.runOnIdle { enabled.set(true) }
        source.startPinch()
        popup.assertExists()
        assertFalse(isSourceDrawn())

        source.performTouchInput {
            up(0)
            up(1)
        }

        popup.assertDoesNotExist()
        assertTrue(isSourceDrawn())
    }

    @Test
    fun `unsupported element reports the error and renders the source content`() {
        reporter.failOnError = false
        rule.setContent(
            configuration = configuration(animationsEnabled = true),
            data = data(text(text = "Unsupported", extensions = extensions)),
        )

        rule.onNodeWithText("Unsupported").assertIsDisplayed()
        assertEquals(
            listOf("Extension pinch-to-zoom can be applied for images only."),
            reporter.errors,
        )
    }

    private fun setImage(
        animationsEnabled: Boolean = true,
        extensions: List<DivExtension> = this.extensions,
    ) {
        val card = data(image(id = SOURCE_TAG, height = fixed(120), extensions = extensions))
        rule.setContentWithDivContext(configuration(animationsEnabled)) {
            DivView(data = card, modifier = Modifier.drawBehind { sourceDrawn = true })
        }
    }

    private fun configuration(animationsEnabled: Boolean) = divConfiguration {
        extensionHandlers = mapOf(EXTENSION_ID to PinchToZoomExtensionHandler())
        reporter = this@PinchToZoomExtensionTest.reporter
        variableController.declare(enabled)
        if (!animationsEnabled) {
            animationsEnabledProvider = object : DivAnimationsEnabledProvider {
                override val animationsEnabled = MutableStateFlow(false)
            }
        }
    }

    private fun SemanticsNodeInteraction.startPinch() {
        performTouchInput {
            down(0, center - Offset(20f, 0f))
            down(1, center + Offset(20f, 0f))
        }
    }

    private fun SemanticsNodeInteraction.spreadFingers() {
        performTouchInput {
            updatePointerTo(0, center - Offset(30f, 0f))
            updatePointerTo(1, center + Offset(45f, 0f))
            move()
        }
    }

    private fun pinchTallImage(rotation: Float, densityScale: Float = 1f) {
        val decorator = DivContentDecorator(image(extensions = extensions))
        rule.setContentWithDivContext(configuration(animationsEnabled = false)) {
            val density = LocalDensity.current
            Box(
                Modifier
                    .testTag(SOURCE_TAG)
                    .wrapContentSize(AbsoluteAlignment.TopLeft, unbounded = true)
                    .size(with(density) { 200.toDp() }, with(density) { 48_000.toDp() })
                    .graphicsLayer {
                        rotationZ = rotation
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
            ) {
                val sourceDensity = Density(density.density * densityScale)
                CompositionLocalProvider(LocalDensity provides sourceDensity) {
                    decorator.Content(Modifier) { modifier ->
                        Box(
                            modifier
                                .fillMaxSize()
                                .drawBehind { sourceDrawn = true }
                                .semantics { contentDescription = "Zoom image" }
                        )
                    }
                }
            }
        }

        source.performTouchInput {
            down(0, Offset(80f, 40f))
            down(1, Offset(120f, 40f))
        }
    }

    private fun openZoomPopup() {
        val decorator = DivContentDecorator(image(extensions = extensions))
        rule.setContentWithDivContext(configuration(animationsEnabled = false)) {
            decorator.Content(Modifier.testTag(SOURCE_TAG)) { modifier ->
                Box(modifier.size(120.dp).semantics { contentDescription = "Zoom image" })
            }
        }
        source.startPinch()
        popup.assertExists()
    }

    private fun isSourceDrawn(): Boolean = rule.runOnIdle {
        val view = rule.activity.window.decorView
        val bitmap = createBitmap(view.width, view.height)
        try {
            sourceDrawn = false
            view.draw(Canvas(bitmap))
            sourceDrawn
        } finally {
            bitmap.recycle()
        }
    }

    private companion object {
        const val EXTENSION_ID = "pinch-to-zoom"
        const val SOURCE_TAG = "source"
    }
}
