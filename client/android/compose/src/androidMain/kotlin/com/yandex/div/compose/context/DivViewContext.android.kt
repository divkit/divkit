package com.yandex.div.compose.context

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalView
import com.yandex.div.compose.patch.onComposition

@Suppress("ComposableNaming")
@Composable
internal actual fun DivViewContext.onPlatformComposition() {
    component.patchCoordinator.onComposition(LocalView.current, component.patchLayoutObserver)
}
