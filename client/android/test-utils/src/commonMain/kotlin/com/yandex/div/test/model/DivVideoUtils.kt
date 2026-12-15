package com.yandex.div.test.model

import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Url
import com.yandex.div.model.Div
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivVideo
import com.yandex.div.model.DivVideoScale
import com.yandex.div.model.DivVideoSource
import com.yandex.div.model.expression.Expression

public fun video(
    autostart: Expression<Boolean> = constant(false),
    bufferingActions: List<DivAction>? = null,
    elapsedTimeVariable: String? = null,
    endActions: List<DivAction>? = null,
    fatalActions: List<DivAction>? = null,
    id: String? = null,
    muted: Expression<Boolean> = constant(false),
    pauseActions: List<DivAction>? = null,
    playbackSpeed: Expression<Double> = constant(1.0),
    playerSettingsPayload: Expression<JsonObject>? = null,
    preview: Expression<String>? = null,
    preloadRequired: Expression<Boolean> = constant(false),
    repeatable: Expression<Boolean> = constant(false),
    resumeActions: List<DivAction>? = null,
    scale: Expression<DivVideoScale> = constant(DivVideoScale.FIT),
    videoSources: List<DivVideoSource>? = null,
): Div.Video {
    return Div.Video(
        value = DivVideo(
            autostart = autostart,
            bufferingActions = bufferingActions,
            elapsedTimeVariable = elapsedTimeVariable,
            endActions = endActions,
            fatalActions = fatalActions,
            id = id,
            muted = muted,
            pauseActions = pauseActions,
            playbackSpeed = playbackSpeed,
            playerSettingsPayload = playerSettingsPayload,
            preview = preview,
            preloadRequired = preloadRequired,
            repeatable = repeatable,
            resumeActions = resumeActions,
            scale = scale,
            videoSources = videoSources,
        )
    )
}

public fun videoSource(
    url: Expression<Url> = constant(Url.createUnchecked("empty://")),
    mimeType: Expression<String> = constant("video/mp4"),
    bitrate: Expression<Long>? = null,
    resolution: DivVideoSource.Resolution? = null,
): DivVideoSource {
    return DivVideoSource(
        bitrate = bitrate,
        mimeType = mimeType,
        resolution = resolution,
        url = url,
    )
}
