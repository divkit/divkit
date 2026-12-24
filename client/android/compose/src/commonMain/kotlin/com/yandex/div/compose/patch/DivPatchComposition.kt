package com.yandex.div.compose.patch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

@Suppress("ComposableNaming")
@Composable
internal fun <Host> DivPatchCoordinator.onComposition(
    host: Host,
    layoutObserver: PatchLayoutObserver<Host>,
) {
    val revision = revision
    if (revision == 0L) return

    DisposableEffect(this, revision, host, layoutObserver) {
        val handle = layoutObserver.observe(host) { onLayoutApplied(revision) }
        onDispose(handle::close)
    }
}
