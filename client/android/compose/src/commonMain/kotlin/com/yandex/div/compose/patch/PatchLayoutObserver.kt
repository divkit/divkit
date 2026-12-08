package com.yandex.div.compose.patch

internal fun interface PatchLayoutObserver<in Host> {
    /**
     * Schedules a single callback after layout and measure-time composition effects.
     * Closing the returned handle cancels the wait.
     */
    fun observe(host: Host, onLayoutApplied: () -> Unit): AutoCloseable
}
