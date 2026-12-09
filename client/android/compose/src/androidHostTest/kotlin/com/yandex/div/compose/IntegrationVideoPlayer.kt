package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import com.yandex.div.compose.internal.VideoEventSource
import com.yandex.div.compose.video.DivVideoPlayer
import com.yandex.div.compose.video.DivVideoPlayerConfig
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Simulates playback for JSON integration tests that assert variables updated by video events.
 * Emits each play or pause transition without starting a real media player.
 */
internal class IntegrationVideoPlayer : DivVideoPlayer, VideoEventSource {
    private val events = Channel<VideoEventSource.Event>(Channel.UNLIMITED)
    private var playbackRequested: Boolean? = null

    override val videoEvents = events.receiveAsFlow()
    override val isReady = MutableStateFlow(true)
    override val isPlaying = MutableStateFlow(false)
    override val isBuffering = MutableStateFlow(false)
    override val isEnded = MutableStateFlow(false)
    override val currentTimeMs = MutableStateFlow(0L)
    override val error = MutableStateFlow<Throwable?>(null)

    override fun play() {
        playbackRequested = true
        updatePlayback(playing = true)
    }

    override fun pause() {
        playbackRequested = false
        updatePlayback(playing = false)
    }

    override fun seek(timeMs: Long) {
        currentTimeMs.value = timeMs
    }

    override fun release() {
        events.close()
    }

    @Composable
    override fun Content(config: DivVideoPlayerConfig, modifier: Modifier) {
        SideEffect { updatePlayback(playbackRequested ?: config.autoplay) }
    }

    private fun updatePlayback(playing: Boolean) {
        if (isPlaying.value == playing) {
            return
        }
        isPlaying.value = playing
        val event = if (playing) {
            VideoEventSource.Event.Play
        } else {
            VideoEventSource.Event.Pause
        }
        events.trySend(event)
    }
}
