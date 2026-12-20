package com.yandex.div.compose.video

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.model.DivActionVideo
import com.yandex.div.model.DivVideo
import dev.zacsweers.metro.Inject

/** Tracks the players currently registered for each video model. */
@DivViewScope
@Inject
internal class VideoPlayerStorage {

    private val players = mutableMapOf<DivVideo, MutableSet<DivVideoPlayer>>()

    fun register(video: DivVideo, player: DivVideoPlayer) {
        players.getOrPut(video) { mutableSetOf() }.add(player)
    }

    fun unregister(video: DivVideo, player: DivVideoPlayer) {
        val currentPlayers = players[video] ?: return
        currentPlayers.remove(player)
        if (currentPlayers.isEmpty()) {
            players.remove(video)
        }
    }

    fun hasPlayer(video: DivVideo): Boolean = video in players

    fun applyCommand(video: DivVideo, command: DivActionVideo.Action) {
        players[video]?.lastOrNull()?.applyCommand(command)
    }

    private fun DivVideoPlayer.applyCommand(command: DivActionVideo.Action) {
        when (command) {
            DivActionVideo.Action.START -> play()
            DivActionVideo.Action.PAUSE -> pause()
        }
    }
}

@Suppress("ComposableNaming")
@Composable
internal fun VideoPlayerStorage.registerPlayer(video: DivVideo, player: DivVideoPlayer) {
    DisposableEffect(this, video, player) {
        register(video, player)
        onDispose { unregister(video, player) }
    }
}
