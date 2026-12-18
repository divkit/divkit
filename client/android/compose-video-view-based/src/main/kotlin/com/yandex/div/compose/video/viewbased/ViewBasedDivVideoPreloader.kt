package com.yandex.div.compose.video.viewbased

import com.yandex.div.compose.preload.PreloadResult
import com.yandex.div.compose.video.DivVideoPreloader
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.player.DivPlayerPreloader
import com.yandex.div.core.preload.CompositeResult
import com.yandex.div.core.preload.filterErrorResults
import com.yandex.div.core.type.Url
import com.yandex.div.core.type.toAndroidUri
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Wraps a callback-based [DivPlayerPreloader] into the coroutine-friendly [DivVideoPreloader].
 *
 * Usage:
 * ```
 * val exoFactory = ExoDivPlayerFactory(context)
 * val configuration = divConfiguration {
 *     playerFactory = ViewBasedDivVideoPlayerFactory(exoFactory)
 *     videoPreloader = ViewBasedDivVideoPreloader(exoFactory.makePreloader())
 * }
 * ```
 */
class ViewBasedDivVideoPreloader(
    private val delegate: DivPlayerPreloader,
) : DivVideoPreloader {

    @Deprecated(
        message = "Use preloadVideoWithResult instead.",
        replaceWith = ReplaceWith("preloadVideoWithResult(sources)"),
    )
    override suspend fun preloadVideo(sources: List<Url>) {
        preloadVideoWithResult(sources)
    }

    @OptIn(InternalApi::class)
    override suspend fun preloadVideoWithResult(sources: List<Url>): PreloadResult {
        if (sources.isEmpty()) return PreloadResult(true)
        return suspendCancellableCoroutine { cont ->
            val ref = delegate.preloadVideo(sources.map(Url::toAndroidUri)) { results ->
                if (cont.isActive) {
                    cont.resume(PreloadResult(
                        CompositeResult(results).filterErrorResults().firstOrNull() == null
                    ))
                }
            }
            cont.invokeOnCancellation { ref.cancel() }
        }
    }
}
