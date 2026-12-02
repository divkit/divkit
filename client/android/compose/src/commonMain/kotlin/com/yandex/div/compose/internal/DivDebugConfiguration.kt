package com.yandex.div.compose.internal

import coil3.compose.AsyncImagePainter
import com.yandex.div.core.annotations.InternalApi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlin.time.TimeSource

/**
 * Provides debug configuration for [com.yandex.div.compose.DivContext].
 *
 * This class is intended for debugging and testing only. Do not use it in the production
 * environment.
 *
 * @see com.yandex.div.compose.DivContext
 */
@InternalApi
public class DivDebugConfiguration(

    /**
     * Overrides the main coroutine scope for debugging and testing.
     */
    public val coroutineScope: CoroutineScope? = null,

    /**
     * Overrides the default [Dispatchers.IO].
     */
    public val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,

    /**
     * Listens for [AsyncImagePainter] state changes while rendering a card.
     */
    public val imagePainterStateListener: ((AsyncImagePainter.State) -> Unit)? = null,

    /**
     * [TimeSource] used by card components to track time.
     *
     * Provide custom value (e.g. TestCoroutineScheduler.timeSource) to mock the time source in
     * tests.
     */
    public val timeSource: TimeSource = TimeSource.Monotonic,

    /**
     * Overrides the dispatcher for loading and preparing asynchronous DivKit cards.
     */
    public val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    public companion object {
        public val Default: DivDebugConfiguration = DivDebugConfiguration()
    }
}
