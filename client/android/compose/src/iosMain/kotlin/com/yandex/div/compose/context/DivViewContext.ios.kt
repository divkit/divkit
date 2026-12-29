package com.yandex.div.compose.context

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos

@Suppress("ComposableNaming")
@Composable
internal actual fun DivViewContext.onPlatformComposition() {
    val coordinator = component.patchCoordinator
    val revision = coordinator.revision
    if (revision == 0L) return

    LaunchedEffect(coordinator, revision) {
        // Let the recomposed card and its lazy children finish layout before releasing old scopes.
        withFrameNanos { }
        coordinator.onLayoutApplied(revision)
    }
}
