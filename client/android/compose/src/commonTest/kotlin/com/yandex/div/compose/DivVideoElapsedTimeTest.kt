package com.yandex.div.compose

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.context.LocalDivViewContext
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.views.video.DivVideoView
import com.yandex.div.model.Div
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.variable
import com.yandex.div.test.model.video
import com.yandex.div.test.model.videoSource
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DivVideoElapsedTimeTest : ComposeTestBase() {
    private val variables = DivVariableController()
    private val playerFactory = TestDivVideoPlayerFactory()
    private val visible = mutableStateOf(true)
    private val context = createDivContext(
        configuration = divConfiguration {
            playerFactory = this@DivVideoElapsedTimeTest.playerFactory
            variableController = variables
            reporter = TestReporter()
        },
    )
    private val content = mutableStateOf(video(elapsedTimeVariable = "elapsed", videoSources = listOf(videoSource())))
    private val viewContext = context.getViewContext(data(content.value))
    private val localComponent = mutableStateOf(viewContext.rootLocalComponent)
    private val player get() = requireNotNull(playerFactory.lastCreatedPlayer)

    @Test
    fun `initial elapsed variable seeks without being overwritten`() = runComposeUiTest {
        val elapsed = Variable.IntegerVariable("elapsed", 7_500L)
        variables.declare(elapsed)

        setVideoContent(video(elapsedTimeVariable = "elapsed", videoSources = listOf(videoSource())))

        assertEquals(listOf(7_500L), player.seekRequests)
        assertEquals(7_500L, elapsed.getValue())
    }

    @Test
    fun `elapsed position survives leaving composition`() = runComposeUiTest {
        val elapsed = Variable.IntegerVariable("elapsed", 0L)
        variables.declare(elapsed)
        setVideoContent(video(elapsedTimeVariable = "elapsed", videoSources = listOf(videoSource())))
        runOnIdle { player.currentTimeMsState.value = 8_000L }
        waitForIdle()

        reenterComposition()

        assertEquals(listOf(8_000L), player.seekRequests)
        assertEquals(8_000L, elapsed.getValue())
    }

    @Test
    fun `player progress does not seek back into the player`() = runComposeUiTest {
        val elapsed = Variable.IntegerVariable("elapsed", 0L)
        variables.declare(elapsed)
        setVideoContent(video(elapsedTimeVariable = "elapsed", videoSources = listOf(videoSource())))

        runOnIdle { player.currentTimeMsState.value = 1_000L }
        waitForIdle()

        assertEquals(1_000L, elapsed.getValue())
        assertEquals(listOf(0L), player.seekRequests)
    }

    @Test
    fun `external elapsed change seeks once without waiting for acknowledgement`() = runComposeUiTest {
        val elapsed = Variable.IntegerVariable("elapsed", 0L)
        variables.declare(elapsed)
        setVideoContent(video(elapsedTimeVariable = "elapsed", videoSources = listOf(videoSource())))
        player.acknowledgeSeek = false

        runOnIdle { elapsed.set(9_000L) }
        waitForIdle()

        assertEquals(listOf(0L, 9_000L), player.seekRequests)
        assertEquals(9_000L, elapsed.getValue())
    }

    @Test
    fun `changing elapsed variable seeks to the new variable`() = runComposeUiTest {
        variables.declare(Variable.IntegerVariable("elapsed", 1_000L))
        variables.declare(Variable.IntegerVariable("other", 6_000L))
        setVideoView()

        runOnIdle { content.value = video(elapsedTimeVariable = "other", videoSources = listOf(videoSource())) }
        waitForIdle()

        assertEquals(listOf(1_000L, 6_000L), player.seekRequests)
    }

    @Test
    fun `position clamped by the player updates the newly bound variable`() = runComposeUiTest {
        variables.declare(Variable.IntegerVariable("elapsed", 1_000L))
        val other = Variable.IntegerVariable("other", 9_000L)
        variables.declare(other)
        setVideoView()

        runOnIdle {
            player.durationMs = 5_000L
            content.value = video(elapsedTimeVariable = "other", videoSources = listOf(videoSource()))
        }
        waitForIdle()

        assertEquals(5_000L, other.getValue())
        assertEquals(listOf(1_000L, 9_000L), player.seekRequests)
    }

    @Test
    fun `progress writes only the newly bound elapsed variable`() = runComposeUiTest {
        val elapsed = Variable.IntegerVariable("elapsed", 1_000L)
        val other = Variable.IntegerVariable("other", 6_000L)
        variables.declare(elapsed)
        variables.declare(other)
        setVideoView()
        runOnIdle { content.value = video(elapsedTimeVariable = "other", videoSources = listOf(videoSource())) }
        waitForIdle()

        runOnIdle { player.currentTimeMsState.value = 9_000L }
        waitForIdle()

        assertEquals(1_000L, elapsed.getValue())
        assertEquals(9_000L, other.getValue())
    }

    @Test
    fun `same variable name in a new local scope restores its own position`() = runComposeUiTest {
        variables.declare(Variable.IntegerVariable("elapsed", 1_000L))
        setVideoView()
        val scopedComponent = viewContext.getLocalComponent(
            data = container(variables = listOf(variable("elapsed", 12_000L))).value(),
            parentComponent = viewContext.rootLocalComponent,
        )

        runOnIdle { localComponent.value = scopedComponent }
        waitForIdle()

        assertEquals(listOf(1_000L, 12_000L), player.seekRequests)
    }

    private fun ComposeUiTest.setVideoContent(div: Div) {
        setContent {
            CompositionLocalProvider(LocalDivContext provides context) {
                if (visible.value) DivView(data = data(div))
            }
        }
        waitForIdle()
    }

    /** Composes [DivVideoView] directly, so that tests can swap its model and local component in place. */
    private fun ComposeUiTest.setVideoView() {
        setContent {
            CompositionLocalProvider(
                LocalDivContext provides context,
                LocalDivViewContext provides viewContext,
                LocalComponent provides localComponent.value,
            ) {
                DivVideoView(Modifier, content.value.value)
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.reenterComposition() {
        runOnIdle { visible.value = false }
        waitForIdle()
        runOnIdle { visible.value = true }
        waitForIdle()
    }
}
