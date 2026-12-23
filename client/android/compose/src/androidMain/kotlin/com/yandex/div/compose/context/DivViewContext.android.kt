package com.yandex.div.compose.context

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import com.yandex.div.compose.patch.onComposition

@Suppress("ComposableNaming")
@Composable
internal actual fun DivViewContext.onPlatformComposition() {
    DisposableEffect(this) {
        component.viewContextStorage.onComposed(this@onPlatformComposition)
        // The card stays addressable by id until its context is cleared.
        onDispose {}
    }
    component.patchCoordinator.onComposition(LocalView.current, component.patchLayoutObserver)
}
