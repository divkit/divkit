package com.yandex.div.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yandex.div.compose.actions.DivActionData
import com.yandex.div.compose.actions.DivActionHandlingContext
import com.yandex.div.compose.actions.DivExternalActionHandler
import com.yandex.div.compose.video.DivVideoPlayer
import com.yandex.div.compose.video.DivVideoPlayerConfig
import com.yandex.div.compose.video.DivVideoPlayerFactory
import com.yandex.div.compose.video.DivVideoSource
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.type.Url
import com.yandex.div.model.Div
import com.yandex.div.model.DivData
import com.yandex.div.model.expression.Expression
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.action
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.expression
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.gallery
import com.yandex.div.test.model.itemBuilder
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.pageSize
import com.yandex.div.test.model.pager
import com.yandex.div.test.model.prototype
import com.yandex.div.test.model.setStateAction
import com.yandex.div.test.model.state
import com.yandex.div.test.model.tabItem
import com.yandex.div.test.model.tabs
import com.yandex.div.test.model.text
import com.yandex.div.test.model.variable
import com.yandex.div.test.model.video
import com.yandex.div.test.model.videoSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class DivViewWithVideoTest {

    @get:Rule
    val rule = createComposeRule()

    private val reporter = TestReporter()
    private val variableController = DivVariableController()
    private val playerFactory = FakeDivVideoPlayerFactory()
    private val externalActionHandler = RecordingExternalActionHandler()

    private val configuration = divConfiguration {
        actionHandler = externalActionHandler
        playerFactory = this@DivViewWithVideoTest.playerFactory
        reporter = this@DivViewWithVideoTest.reporter
        variableController = this@DivViewWithVideoTest.variableController
    }

    @Test
    fun `error is reported if no sources and no payload`() {
        reporter.failOnError = false

        setContent(
            video(id = "video")
        )

        assertEquals(
            "Neither 'video_source' nor 'player_settings_payload' are specified for video with id 'video'",
            reporter.lastError
        )
    }

    @Test
    fun `player receives the original settings payload without video sources`() {
        val payload = jsonObject("id" to "video")

        setContent(video(playerSettingsPayload = constant(payload)))
        rule.waitForIdle()

        assertNull(reporter.lastError)
        assertSame(payload, playerFactory.lastCreatedPlayer!!.lastConfig!!.payload)
    }

    @Test
    fun `no error reported when only video_sources is set`() {
        setContent(
            video(videoSources = listOf(videoSource()))
        )

        assertNull(reporter.lastError)
    }

    @Test
    fun `release is called when video leaves composition`() {
        val visible = mutableStateOf(true)
        val divData = data(video(videoSources = listOf(videoSource())))
        rule.setContent {
            val divContext = DivContext(
                baseContext = LocalContext.current,
                configuration = configuration,
            )
            CompositionLocalProvider(LocalDivContext provides divContext) {
                Box {
                    if (visible.value) {
                        DivView(data = divData)
                    }
                }
            }
        }

        rule.waitForIdle()
        val player = playerFactory.lastCreatedPlayer!!
        assertFalse(player.released)

        visible.value = false
        rule.waitForIdle()

        assertTrue(player.released)
    }

    @Test
    fun `config sources reflect sources from data`() {
        val url = Url.absolute("https://divkit.tech/video%20clip.webm?start=5")
        val source = videoSource(url = constant(url), mimeType = constant("video/webm"))

        setContent(video(videoSources = listOf(source)))
        rule.waitForIdle()

        val sources = playerFactory.lastCreatedPlayer!!.lastConfig!!.sources
        assertEquals(listOf(DivVideoSource(url = url, mimeType = "video/webm")), sources)
    }

    @Test
    fun `config muted reflects muted value from data`() {
        setContent(
            video(
                muted = constant(true),
                videoSources = listOf(videoSource()),
            )
        )

        rule.waitForIdle()

        assertEquals(true, playerFactory.lastCreatedPlayer!!.lastConfig!!.muted)
    }

    @Test
    fun `config playbackSpeed reflects speed from data`() {
        setContent(
            video(
                playbackSpeed = constant(1.5),
                videoSources = listOf(videoSource()),
            )
        )

        rule.waitForIdle()

        assertEquals(1.5f, playerFactory.lastCreatedPlayer!!.lastConfig!!.playbackSpeed)
    }

    @Test
    fun `resume actions are invoked when player starts playing`() {
        setContent(
            video(
                resumeActions = listOf(action(id = "resume", url = "test://resume")),
                videoSources = listOf(videoSource()),
            )
        )

        rule.waitForIdle()
        playerFactory.lastCreatedPlayer!!.isPlayingState.value = true
        rule.waitForIdle()

        assertEquals("resume", externalActionHandler.lastAction?.id)
    }

    @Test
    fun `pause actions are invoked when player pauses without ending`() {
        setContent(
            video(
                pauseActions = listOf(action(id = "pause", url = "test://pause")),
                videoSources = listOf(videoSource()),
            )
        )

        rule.waitForIdle()
        val player = playerFactory.lastCreatedPlayer!!
        player.isPlayingState.value = true
        rule.waitForIdle()
        player.isPlayingState.value = false
        rule.waitForIdle()

        assertEquals("pause", externalActionHandler.lastAction?.id)
    }

    @Test
    fun `pause actions are not invoked when player has ended`() {
        setContent(
            video(
                pauseActions = listOf(action(id = "pause", url = "test://pause")),
                videoSources = listOf(videoSource()),
            )
        )

        rule.waitForIdle()
        val player = playerFactory.lastCreatedPlayer!!
        player.isPlayingState.value = true
        rule.waitForIdle()
        player.isEndedState.value = true
        player.isPlayingState.value = false
        rule.waitForIdle()

        assertNull(externalActionHandler.lastAction)
    }

    @Test
    fun `buffering actions are invoked when player buffers`() {
        setContent(
            video(
                bufferingActions = listOf(action(id = "buffer", url = "test://buffer")),
                videoSources = listOf(videoSource()),
            )
        )

        rule.waitForIdle()
        playerFactory.lastCreatedPlayer!!.isBufferingState.value = true
        rule.waitForIdle()

        assertEquals("buffer", externalActionHandler.lastAction?.id)
    }

    @Test
    fun `end actions are invoked when player ends`() {
        setContent(
            video(
                endActions = listOf(action(id = "end", url = "test://end")),
                videoSources = listOf(videoSource()),
            )
        )

        rule.waitForIdle()
        playerFactory.lastCreatedPlayer!!.isEndedState.value = true
        rule.waitForIdle()

        assertEquals("end", externalActionHandler.lastAction?.id)
    }

    @Test
    fun `fatal actions are invoked when player errors out`() {
        reporter.failOnError = false

        setContent(
            video(
                id = "video",
                fatalActions = listOf(action(id = "fatal", url = "test://fatal")),
                videoSources = listOf(videoSource()),
            )
        )

        rule.waitForIdle()
        playerFactory.lastCreatedPlayer!!.errorState.value = IllegalStateException("boom")
        rule.waitForIdle()

        assertEquals("fatal", externalActionHandler.lastAction?.id)
    }

    @Test
    fun `error is reported when player encounters an error`() {
        reporter.failOnError = false

        setContent(
            video(
                id = "video",
                videoSources = listOf(videoSource()),
            )
        )

        rule.waitForIdle()
        playerFactory.lastCreatedPlayer!!.errorState.value = IllegalStateException("boom")
        rule.waitForIdle()

        assertEquals(
            "Playback in div with id 'video' encountered an error: boom",
            reporter.lastError
        )
    }

    @Test
    fun `elapsed_time_variable is updated from player time`() {
        val elapsed = Variable.IntegerVariable("elapsed", 0)
        variableController.declare(elapsed)

        setContent(
            video(
                elapsedTimeVariable = "elapsed",
                videoSources = listOf(videoSource()),
            )
        )

        rule.waitForIdle()
        playerFactory.lastCreatedPlayer!!.currentTimeMsState.value = 5_000L
        rule.waitForIdle()

        assertEquals(5_000L, elapsed.getValue())
    }

    @Test
    fun `player seeks when elapsed_time_variable changes`() {
        val elapsed = Variable.IntegerVariable("elapsed", 0)
        variableController.declare(elapsed)

        setContent(
            video(
                elapsedTimeVariable = "elapsed",
                videoSources = listOf(videoSource()),
            )
        )

        rule.waitForIdle()
        elapsed.set(7_500L)
        rule.waitForIdle()

        assertEquals(7_500L, playerFactory.lastCreatedPlayer!!.currentTimeMs.value)
    }

    @Test
    fun `video start action plays the targeted player`() {
        setContent(
            container(
                items = listOf(
                    video(id = "video", videoSources = listOf(videoSource())),
                    text(
                        action = action(url = "div-action://video?id=video&action=start"),
                        text = constant("button"),
                    ),
                )
            )
        )

        rule.waitForIdle()
        val player = playerFactory.lastCreatedPlayer!!
        assertEquals(0, player.playCount)

        rule.onNodeWithText("button").performClick()

        assertEquals(1, player.playCount)
    }

    @Test
    fun `video start in tabs plays only the displayed video`() {
        val videoTab = tabItem(
            div = video(id = "video", videoSources = listOf(videoSource())),
            title = "Video",
        )
        val start = text(
            action = action(url = "div-action://video?id=video&action=start"),
            text = constant("Start"),
        )
        setContent(container(items = listOf(tabs(items = listOf(videoTab)), start)))

        rule.onNodeWithText("Start").performClick()

        rule.runOnIdle {
            assertEquals(listOf(1), playerFactory.players.filter { it.wasPlaced }.map { it.playCount })
            assertTrue(playerFactory.players.filterNot { it.wasPlaced }.all { it.playCount == 0 })
        }
    }

    @Test
    fun `video start in an infinite pager plays one copy of the page`() {
        val pages = pager(
            height = fixed(100),
            infiniteScroll = true,
            items = listOf(video(id = "video", videoSources = listOf(videoSource())), text(text = "Other page")),
            layoutMode = pageSize(25.0),
        )
        val start = text(
            action = action(url = "div-action://video?id=video&action=start"),
            text = constant("Start"),
        )
        setContent(container(items = listOf(pages, start)))

        rule.onNodeWithText("Start").performClick()

        rule.runOnIdle {
            assertEquals(1, playerFactory.players.sumOf { it.playCount })
        }
    }

    @Test
    fun `video start ignores an offscreen unregistered video with the same id`() {
        val videos = gallery(
            height = fixed(100),
            width = fixed(200),
            items = listOf(
                videoPage(),
                container(width = fixed(500)),
                videoPage(),
            ),
        )
        val start = text(
            action = action(url = "div-action://video?id=video&action=start"),
            text = constant("Start"),
        )
        setContent(container(items = listOf(videos, start)))

        rule.onNodeWithText("Start").performClick()

        rule.runOnIdle {
            assertEquals(1, playerFactory.players.single().playCount)
        }
    }

    @Test
    fun `video pause action pauses the targeted player`() {
        setContent(
            container(
                items = listOf(
                    video(id = "video", videoSources = listOf(videoSource())),
                    text(
                        action = action(url = "div-action://video?id=video&action=pause"),
                        text = constant("button"),
                    ),
                )
            )
        )

        rule.waitForIdle()
        val player = playerFactory.lastCreatedPlayer!!
        assertEquals(0, player.pauseCount)

        rule.onNodeWithText("button").performClick()

        assertEquals(1, player.pauseCount)
    }

    @Test
    fun `scoped video command skips a state that has never been active`() {
        // Arrange
        reporter.failOnError = false
        val deferredVideo = videosFromItems(constant(jsonArray(jsonObject("id" to "hidden"))))
        val switch = state(
            id = "switch",
            states = listOf(
                state(stateId = "initial", div = text(text = "Initial")),
                state(stateId = "show_video", div = deferredVideo),
            ),
        )
        setContent(container(items = listOf(
            switch,
            startVideoButton(scopeId = "hidden"),
            text(text = "Reveal", action = action(typed = setStateAction("0/switch/show_video"))),
        )))

        // Act
        rule.onNodeWithText("Start").performClick()
        assertEquals("Element with id 'video' not found", reporter.lastError)
        rule.onNodeWithText("Reveal").performClick()
        rule.waitForIdle()

        // Assert
        assertEquals(0, requireNotNull(playerFactory.lastCreatedPlayer).playCount)
    }

    @Test
    fun `video start before player registration is ignored`() {
        val switch = state(id = "switch", states = listOf(
            state(stateId = "initial", div = text(text = "Initial")),
            state(stateId = "video", div = video(id = "video", videoSources = listOf(videoSource()))),
        ))
        val start = text(text = constant("Reveal and start"), actions = listOf(
            action(typed = setStateAction("0/switch/video")),
            action(url = "div-action://video?id=video&action=start"),
        ))
        setContent(container(items = listOf(switch, start)))

        rule.onNodeWithText("Reveal and start").performClick()

        rule.runOnIdle {
            assertEquals(0, requireNotNull(playerFactory.lastCreatedPlayer).playCount)
        }
    }

    @Test
    fun `pauses the registered video when an earlier action switches its state`() {
        val switch = state(id = "switch", states = listOf(
            state(stateId = "video", div = video(id = "video", videoSources = listOf(videoSource()))),
            state(stateId = "empty", div = text(text = "Empty")),
        ))
        val stop = text(text = constant("Leave and pause"), actions = listOf(
            action(typed = setStateAction("0/switch/empty")),
            action(scopeId = "switch", url = "div-action://video?id=video&action=pause"),
        ))
        setContent(container(items = listOf(switch, stop)))
        rule.waitForIdle()
        val player = requireNotNull(playerFactory.lastCreatedPlayer)

        rule.onNodeWithText("Leave and pause").performClick()

        assertEquals(1, player.pauseCount)
    }

    @Test
    fun `pauses the registered video when an earlier action switches its root state`() {
        val stop = text(text = constant("Leave and pause"), actions = listOf(
            action(typed = setStateAction("1")),
            action(url = "div-action://video?id=video&action=pause"),
        ))
        val first = container(items = listOf(video(id = "video", videoSources = listOf(videoSource())), stop))
        rule.setContent(configuration = configuration, data = data(listOf(
            DivData.State(stateId = 0, div = first),
            DivData.State(stateId = 1, div = text(text = "Empty")),
        )))
        rule.waitForIdle()
        val player = requireNotNull(playerFactory.lastCreatedPlayer)

        rule.onNodeWithText("Leave and pause").performClick()

        assertEquals(1, player.pauseCount)
    }

    @Test
    fun `video lookup ignores scopes in inactive states`() {
        val switch = state(id = "switch", states = listOf(
            state(stateId = "shown", div = video(id = "video", videoSources = listOf(videoSource()))),
            state(stateId = "first", div = container(id = "scope", items = listOf(video(id = "video")))),
            state(stateId = "second", div = container(id = "scope", items = listOf(video(id = "video")))),
        ))
        setContent(container(items = listOf(switch, startVideoButton(scopeId = "scope"))))

        rule.onNodeWithText("Start").performClick()

        assertEquals(1, playerFactory.lastCreatedPlayer?.playCount)
        assertEquals(listOf("Scope with id 'scope' not found"), reporter.warnings)
    }

    @Test
    fun `missing video scope warns when the global target is unique`() {
        setContent(container(items = listOf(
            video(id = "video", videoSources = listOf(videoSource())),
            startVideoButton(scopeId = "missing"),
        )))

        rule.onNodeWithText("Start").performClick()

        assertEquals(1, playerFactory.lastCreatedPlayer?.playCount)
        assertEquals(listOf("Scope with id 'missing' not found"), reporter.warnings)
    }

    @Test
    fun `missing scope does not resolve to the nearer of two registered videos`() {
        reporter.failOnError = false
        val nearby = container(
            variables = listOf(variable("local", "nearby")),
            items = listOf(
                video(id = "video", videoSources = listOf(videoSource())),
                startVideoButton(scopeId = "missing"),
            ),
        )
        val other = video(id = "video", videoSources = listOf(videoSource()))
        setContent(container(items = listOf(nearby, other)))

        rule.onNodeWithText("Start").performClick()

        rule.runOnIdle {
            assertEquals(listOf(0, 0), playerFactory.players.map { it.playCount })
            assertEquals("Element with id 'video' is ambiguous", reporter.lastError)
        }
    }

    @Test
    fun `missing video scope does not warn when a global target is absent`() {
        reporter.failOnError = false
        setContent(startVideoButton(scopeId = "missing"))

        rule.onNodeWithText("Start").performClick()

        assertEquals(listOf("Element with id 'video' not found"), reporter.errors)
        assertEquals(emptyList(), reporter.warnings)
    }

    @Test
    fun `error is reported when video action targets unknown id`() {
        reporter.failOnError = false

        setContent(
            container(
                items = listOf(
                    video(id = "video", videoSources = listOf(videoSource())),
                    text(
                        action = action(url = "div-action://video?id=unknown&action=start"),
                        text = constant("button"),
                    ),
                )
            )
        )

        rule.waitForIdle()
        rule.onNodeWithText("button").performClick()

        assertEquals(
            "No video with id 'unknown' found for video action 'START'",
            reporter.lastError
        )
        assertEquals(0, playerFactory.lastCreatedPlayer!!.playCount)
    }

    private fun videoPage(): Div = container(
        width = fixed(200),
        items = listOf(video(id = "video", videoSources = listOf(videoSource()))),
    )

    private fun videosFromItems(items: Expression<JsonArray>): Div = container(
        itemBuilder = itemBuilder(
            data = items,
            prototypes = listOf(prototype(
                id = expression("@{getStringFromDict(it, 'id')}"),
                div = container(items = listOf(video(id = "video", videoSources = listOf(videoSource())))),
            )),
        ),
    )

    private fun startVideoButton(scopeId: String): Div = text(
        text = "Start",
        action = action(scopeId = scopeId, url = "div-action://video?id=video&action=start"),
    )

    private fun setContent(content: Div) {
        rule.setContent(
            configuration = configuration,
            data = data(content)
        )
    }
}

private class RecordingExternalActionHandler : DivExternalActionHandler {
    var lastAction: DivActionData? = null
        private set

    override fun handle(context: DivActionHandlingContext, action: DivActionData) {
        lastAction = action
    }
}

private class FakeDivVideoPlayerFactory : DivVideoPlayerFactory {

    private val createdPlayers = mutableListOf<FakeDivVideoPlayer>()
    val players: List<FakeDivVideoPlayer> get() = createdPlayers
    val lastCreatedPlayer: FakeDivVideoPlayer? get() = players.lastOrNull()

    override fun makePlayer(): DivVideoPlayer {
        return FakeDivVideoPlayer().also(createdPlayers::add)
    }
}

private class FakeDivVideoPlayer : DivVideoPlayer {
    val isReadyState = MutableStateFlow(false)
    val isPlayingState = MutableStateFlow(false)
    val isBufferingState = MutableStateFlow(false)
    val isEndedState = MutableStateFlow(false)
    val currentTimeMsState = MutableStateFlow(0L)
    val errorState = MutableStateFlow<Throwable?>(null)

    override val isReady: StateFlow<Boolean> = isReadyState
    override val isPlaying: StateFlow<Boolean> = isPlayingState
    override val isBuffering: StateFlow<Boolean> = isBufferingState
    override val isEnded: StateFlow<Boolean> = isEndedState
    override val currentTimeMs: StateFlow<Long> = currentTimeMsState
    override val error: StateFlow<Throwable?> = errorState

    var lastConfig: DivVideoPlayerConfig? = null
        private set
    var released: Boolean = false
        private set
    var wasPlaced: Boolean = false
        private set
    var playCount: Int = 0
        private set
    var pauseCount: Int = 0
        private set

    override fun play() {
        playCount++
        isPlayingState.value = true
    }

    override fun pause() {
        pauseCount++
    }

    override fun seek(timeMs: Long) {
        currentTimeMsState.value = timeMs
    }

    override fun release() {
        released = true
    }

    @Composable
    override fun Content(config: DivVideoPlayerConfig, modifier: Modifier) {
        lastConfig = config
        Box(modifier.onGloballyPositioned { wasPlaced = it.isAttached })
    }
}
