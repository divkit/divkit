package com.yandex.div.compose.video

import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Url
import com.yandex.div.model.DivVideoScale

/**
 * Input parameters supplied to a [DivVideoPlayer] via [DivVideoPlayer.Content].
 *
 * Fed into the player on every composition; the player observes changes between
 * subsequent values and reacts (e.g. starts a new source, mutes, changes speed).
 */
public data class DivVideoPlayerConfig(
    val sources: List<DivVideoSource> = emptyList(),
    val autoplay: Boolean = false,
    val repeatable: Boolean = false,
    val payload: JsonObject? = null,
    val muted: Boolean = false,
    val playbackSpeed: Float = 1f,
    val scale: DivVideoScale = DivVideoScale.FIT,
)

/**
 * Single source variant passed to a [DivVideoPlayer].
 */
public data class DivVideoSource(
    val url: Url,
    val mimeType: String = "",
    val resolution: DivVideoResolution? = null,
    val bitrate: Long? = null,
)

/**
 * Optional resolution metadata for a [DivVideoSource].
 */
public data class DivVideoResolution(
    val width: Int,
    val height: Int,
)
