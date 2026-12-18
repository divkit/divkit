package com.yandex.div.compose.video

import com.yandex.div.compose.preload.PreloadResult
import com.yandex.div.core.type.Url

/**
 * Suspend-based interface for preloading video resources before playback.
 *
 * @see com.yandex.div.compose.DivConfiguration
 */
public interface DivVideoPreloader {
    /**
     * Preloads the requested video resources.
     */
    @Deprecated(
        message = "Use preloadVideoWithResult instead.",
        replaceWith = ReplaceWith("preloadVideoWithResult(sources)"),
    )
    public suspend fun preloadVideo(sources: List<Url>): Unit = Unit

    /**
     * @return result of preloading requested video resources.
     */
    @Suppress("DEPRECATION")
    public suspend fun preloadVideoWithResult(sources: List<Url>): PreloadResult {
        preloadVideo(sources)
        return PreloadResult(true)
    }
}
