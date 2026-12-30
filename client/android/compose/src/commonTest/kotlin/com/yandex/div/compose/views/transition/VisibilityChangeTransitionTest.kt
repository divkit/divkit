package com.yandex.div.compose.views.transition

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.createLocalComponent
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.visibility.observeRenderedVisibility
import com.yandex.div.model.DivAnimationInterpolator
import com.yandex.div.model.DivAppearanceSetTransition
import com.yandex.div.model.DivAppearanceTransition
import com.yandex.div.model.DivBase
import com.yandex.div.model.DivDimension
import com.yandex.div.model.DivFadeTransition
import com.yandex.div.model.DivScaleTransition
import com.yandex.div.model.DivSlideTransition
import com.yandex.div.model.DivVisibility
import com.yandex.div.render.common.animation.DivAnimationsEnabledProvider
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.doubleExpression
import com.yandex.div.test.model.text
import com.yandex.div.test.model.visibilityExpression
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class VisibilityChangeTransitionTest : ComposeTestBase() {
    private val visibilityVariable = Variable.StringVariable("visibility", "visible")
    private val variableController = DivVariableController().apply { declare(visibilityVariable) }
    private val animationsEnabled = MutableStateFlow(true)
    private val component = createLocalComponent {
        variableController = this@VisibilityChangeTransitionTest.variableController
        animationsEnabledProvider = object : DivAnimationsEnabledProvider {
            override val animationsEnabled = this@VisibilityChangeTransitionTest.animationsEnabled
        }
        reporter = TestReporter()
    }
    private val mounted = mutableStateOf(true)
    private val visibility = mutableStateOf(DivVisibility.VISIBLE)
    private var appearance: StateChangeTransitionModifier? = null
    private val appearanceAlpha: Float? get() = appearance?.appearanceAlpha
    private var renderedVisibility: DivVisibility? = null
    private var containerVisibility: DivVisibility? = null

    @Test
    fun `remounting gone content does not restart a disposed exit`() = runComposeUiTest {
        setContent(text(text = "Content", transitionOut = fade()).value())
        setVisibility(DivVisibility.GONE)
        mainClock.advanceTimeBy(320)
        setMounted(false)
        onNodeWithTag("content").assertDoesNotExist()

        setMounted(true)

        assertEquals(DivVisibility.GONE, renderedVisibility)
    }

    @Test
    fun `content hidden while unmounted does not animate on remount`() = runComposeUiTest {
        setContent(text(text = "Content", transitionOut = fade()).value())
        setMounted(false)
        onNodeWithTag("content").assertDoesNotExist()
        setVisibility(DivVisibility.GONE)

        setMounted(true)

        assertEquals(DivVisibility.GONE, renderedVisibility)
    }

    @Test
    fun `content shown while unmounted does not animate on remount`() = runComposeUiTest {
        visibility.value = DivVisibility.GONE
        setContent(text(text = "Content", transitionIn = fade()).value())
        setMounted(false)
        setVisibility(DivVisibility.VISIBLE)

        setMounted(true)

        assertNull(appearance)
    }

    @Test
    fun `content shown while its container is unmounted does not animate on remount`() = runComposeUiTest {
        visibilityVariable.set("gone")
        setContainerContent(containerChild(transitionIn = fade()))
        setMounted(false)
        setVisibilityVariable("visible")

        setMounted(true)

        assertNull(appearance)
    }

    @Test
    fun `content shown after its container remounts with it hidden animates`() = runComposeUiTest {
        setContainerContent(containerChild(transitionIn = fade()))
        setMounted(false)
        setVisibilityVariable("gone")
        setMounted(true)

        setVisibilityVariable("visible")

        assertEquals(0f, appearanceAlpha)
    }

    @Test
    fun `container retains hidden content while its exit is running`() = runComposeUiTest {
        setContainerContent(containerChild(transitionOut = fade()))

        setVisibilityVariable("gone")

        assertEquals(DivVisibility.VISIBLE, containerVisibility)
    }

    @Test
    fun `container releases hidden content that has no exit transition`() = runComposeUiTest {
        setContainerContent(containerChild(transitionIn = fade()))

        setVisibilityVariable("gone")

        assertEquals(DivVisibility.GONE, containerVisibility)
    }

    @Test
    fun `container releases hidden content when animations are disabled`() = runComposeUiTest {
        animationsEnabled.value = false
        setContainerContent(containerChild(transitionOut = fade()))

        setVisibilityVariable("gone")

        assertEquals(DivVisibility.GONE, containerVisibility)
    }

    @Test
    fun `visibility alpha is not applied on top of a state snapshot`() = runComposeUiTest {
        val stateTransition = StateChangeTransitionModifier(
            appearanceAlpha = 1f,
            snapshotNode = createSnapshotNode(component),
        )

        val combined = stateTransition.withVisibilityTransition(runningTransition(), blocksPointerInput = false)

        assertEquals(1f, combined.appearanceAlpha)
    }

    @Test
    fun `visibility alpha replaces the element alpha outside a state snapshot`() {
        val combined = StateChangeTransitionModifier()
            .withVisibilityTransition(runningTransition(), blocksPointerInput = false)

        assertEquals(0.8f, combined.appearanceAlpha)
    }

    @Test
    fun `initially visible content has no enter animation`() = runComposeUiTest {
        setContent(text(text = "Content", transitionIn = fade()).value())

        mainClock.advanceTimeBy(100)

        assertNull(appearanceAlpha)
    }

    @Test
    fun `enter fade starts at absolute transition alpha`() = runComposeUiTest {
        visibility.value = DivVisibility.GONE
        setContent(text(
            text = "Content",
            alpha = constant(0.5),
            transitionIn = fade(alpha = 0.8),
        ).value())

        setVisibility(DivVisibility.VISIBLE)

        assertEquals(0.8f, requireNotNull(appearanceAlpha), 0.01f)
    }

    @Test
    fun `finished enter releases appearance override`() = runComposeUiTest {
        visibility.value = DivVisibility.GONE
        setContent(text(
            text = "Content",
            alpha = constant(0.5),
            transitionIn = fade(alpha = 0.8),
        ).value())

        setVisibility(DivVisibility.VISIBLE)
        mainClock.advanceTimeBy(1_100)

        assertNull(appearance)
    }

    @Test
    fun `alpha update after completed enter leaves appearance override released`() = runComposeUiTest {
        val alpha = Variable.DoubleVariable("alpha", 0.5)
        variableController.declare(alpha)
        visibility.value = DivVisibility.GONE
        setContent(text(
            text = "Content",
            alpha = doubleExpression("@{alpha}"),
            transitionIn = fade(),
        ).value())
        setVisibility(DivVisibility.VISIBLE)
        mainClock.advanceTimeBy(1_100)

        runOnIdle { alpha.set(0.8) }
        waitForIdle()

        assertNull(appearance)
    }

    @Test
    fun `enter fade preserves starting alpha during delay`() = runComposeUiTest {
        visibility.value = DivVisibility.GONE
        setContent(text(text = "Content", transitionIn = fade(startDelay = 320)).value())

        setVisibility(DivVisibility.VISIBLE)
        mainClock.advanceTimeBy(160)

        assertEquals(0f, appearanceAlpha)
    }

    @Test
    fun `linear enter reaches midpoint after its delay`() = runComposeUiTest {
        visibility.value = DivVisibility.GONE
        setContent(text(
            text = "Content",
            transitionIn = fade(duration = 640, startDelay = 320),
        ).value())

        setVisibility(DivVisibility.VISIBLE)
        mainClock.advanceTimeBy(640)

        assertEquals(0.5f, requireNotNull(appearanceAlpha), 0.03f)
    }

    @Test
    fun `finished exit fade stays transparent while longer scale runs`() = runComposeUiTest {
        setContent(text(text = "Content", transitionOut = exitSet()).value())

        setVisibility(DivVisibility.GONE)
        mainClock.advanceTimeBy(600)

        assertEquals(0f, appearanceAlpha)
    }

    @Test
    fun `finished exit scale keeps its factor and pivot while longer fade runs`() = runComposeUiTest {
        setContent(text(text = "Content", transitionOut = DivAppearanceTransition.Set(
            DivAppearanceSetTransition(items = listOf(
                DivAppearanceTransition.Scale(DivScaleTransition(
                    duration = constant(400L),
                    pivotX = constant(0.2),
                )),
                fade(),
            ))
        )).value())

        setVisibility(DivVisibility.GONE)
        mainClock.advanceTimeBy(600)

        val left = onNodeWithTag("content").getUnclippedBoundsInRoot().left
        assertTrue(left in 19.dp..21.dp, "Completed scale pivot position: $left")
    }

    @Test
    fun `finished exit slide keeps its offset while longer fade runs`() = runComposeUiTest {
        setContent(text(text = "Content", transitionOut = DivAppearanceTransition.Set(
            DivAppearanceSetTransition(items = listOf(
                DivAppearanceTransition.Slide(DivSlideTransition(
                    duration = constant(400L),
                    distance = DivDimension(value = constant(100.0)),
                    edge = constant(DivSlideTransition.Edge.RIGHT),
                )),
                fade(),
            ))
        )).value())

        setVisibility(DivVisibility.GONE)
        mainClock.advanceTimeBy(600)

        val left = onNodeWithTag("content").getUnclippedBoundsInRoot().left
        assertTrue(left in 99.dp..101.dp, "Completed slide position: $left")
    }

    @Test
    fun `completed scale keeps an earlier pivot reset while longer fade runs`() = runComposeUiTest {
        setContent(text(text = "Content", transitionOut = DivAppearanceTransition.Set(
            DivAppearanceSetTransition(items = listOf(
                DivAppearanceTransition.Scale(DivScaleTransition(
                    scale = constant(0.5),
                    duration = constant(400L),
                    pivotX = constant(0.0),
                )),
                DivAppearanceTransition.Scale(DivScaleTransition(
                    scale = constant(0.25),
                    duration = constant(200L),
                    pivotX = constant(1.0),
                )),
                fade(),
            ))
        )).value())

        setVisibility(DivVisibility.GONE)
        mainClock.advanceTimeBy(600)

        val left = onNodeWithTag("content").getUnclippedBoundsInRoot().left
        assertTrue(left in 24.dp..26.dp, "Completed scale position after earlier pivot reset: $left")
    }

    @Test
    fun `scales finishing together keep the last active pivot while longer fade runs`() = runComposeUiTest {
        setContent(text(text = "Content", transitionOut = DivAppearanceTransition.Set(
            DivAppearanceSetTransition(items = listOf(
                DivAppearanceTransition.Scale(DivScaleTransition(
                    scale = constant(0.5),
                    duration = constant(400L),
                    pivotX = constant(0.0),
                )),
                DivAppearanceTransition.Scale(DivScaleTransition(
                    scale = constant(0.25),
                    duration = constant(400L),
                    pivotX = constant(1.0),
                )),
                fade(),
            ))
        )).value())

        setVisibility(DivVisibility.GONE)
        mainClock.advanceTimeBy(600)

        val left = onNodeWithTag("content").getUnclippedBoundsInRoot().left
        assertTrue(left in 74.dp..76.dp, "Completed simultaneous scale position: $left")
    }

    @Test
    fun `exit set retains content while longer scale is running`() = runComposeUiTest {
        setContent(text(text = "Content", transitionOut = exitSet()).value())

        setVisibility(DivVisibility.GONE)
        mainClock.advanceTimeBy(600)

        assertEquals(DivVisibility.VISIBLE, renderedVisibility)
    }

    @Test
    fun `exit set releases content after longest transition finishes`() = runComposeUiTest {
        setContent(text(text = "Content", transitionOut = exitSet()).value())

        setVisibility(DivVisibility.GONE)
        mainClock.advanceTimeBy(1_100)

        assertEquals(DivVisibility.GONE, renderedVisibility)
    }

    @Test
    fun `exit continues from partially entered alpha`() = runComposeUiTest {
        visibility.value = DivVisibility.GONE
        setContent(text(text = "Content", transitionIn = fade(), transitionOut = fade()).value())
        setVisibility(DivVisibility.VISIBLE)
        mainClock.advanceTimeBy(320)
        val alphaBeforeExit = requireNotNull(appearanceAlpha)

        setVisibility(DivVisibility.GONE)

        assertEquals(alphaBeforeExit, requireNotNull(appearanceAlpha), 0.03f)
    }

    @Test
    fun `completed reversal releases appearance override`() = runComposeUiTest {
        setContent(text(
            text = "Content",
            alpha = constant(0.5),
            transitionIn = fade(),
            transitionOut = fade(),
        ).value())
        setVisibility(DivVisibility.GONE)
        mainClock.advanceTimeBy(320)

        setVisibility(DivVisibility.VISIBLE)
        mainClock.advanceTimeBy(1_100)

        assertNull(appearance)
    }

    private fun fade(
        alpha: Double = 0.0,
        duration: Long = 1_000,
        startDelay: Long = 0,
    ) = DivAppearanceTransition.Fade(DivFadeTransition(
        alpha = constant(alpha),
        duration = constant(duration),
        startDelay = constant(startDelay),
        interpolator = constant(DivAnimationInterpolator.LINEAR),
    ))

    private fun exitSet() = DivAppearanceTransition.Set(DivAppearanceSetTransition(
        items = listOf(
            fade(duration = 400),
            DivAppearanceTransition.Scale(DivScaleTransition(duration = constant(1_000L))),
        )
    ))

    private fun ComposeUiTest.setContent(data: DivBase) {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalComponent provides component) {
                if (!mounted.value) return@CompositionLocalProvider
                val transition = rememberVisibilityChangeTransition(data, visibility.value)
                SideEffect {
                    appearance = transition.appearance
                    renderedVisibility = transition.visibility
                }
                Box((transition.appearance?.modifier ?: Modifier).size(100.dp).testTag("content"))
            }
        }
        mainClock.advanceTimeByFrame()
        waitForIdle()
    }

    private fun runningTransition() = VisibilityChangeTransition(
        visibility = DivVisibility.VISIBLE,
        appearance = StateChangeTransitionModifier(appearanceAlpha = 0.8f),
    )

    private fun containerChild(
        transitionIn: DivAppearanceTransition? = null,
        transitionOut: DivAppearanceTransition? = null,
    ) = text(
        text = "Content",
        visibility = visibilityExpression("@{visibility}"),
        transitionIn = transitionIn,
        transitionOut = transitionOut,
    ).value()

    private fun ComposeUiTest.setContainerContent(data: DivBase) {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalComponent provides component) {
                if (!mounted.value) return@CompositionLocalProvider
                val retainedVisibility = data.observeRenderedVisibility()
                SideEffect { containerVisibility = retainedVisibility }
                if (retainedVisibility == DivVisibility.GONE) return@CompositionLocalProvider
                val transition = rememberVisibilityChangeTransition(data, data.visibility.observedValue())
                SideEffect { appearance = transition.appearance }
            }
        }
        mainClock.advanceTimeByFrame()
        waitForIdle()
    }

    private fun ComposeUiTest.setVisibilityVariable(value: String) {
        runOnIdle { visibilityVariable.set(value) }
        waitForIdle()
        mainClock.advanceTimeByFrame()
        waitForIdle()
    }

    private fun ComposeUiTest.setMounted(value: Boolean) {
        runOnIdle { mounted.value = value }
        waitForIdle()
        mainClock.advanceTimeByFrame()
        waitForIdle()
    }

    private fun ComposeUiTest.setVisibility(value: DivVisibility) {
        runOnIdle { visibility.value = value }
        waitForIdle()
        mainClock.advanceTimeByFrame()
        waitForIdle()
    }
}
