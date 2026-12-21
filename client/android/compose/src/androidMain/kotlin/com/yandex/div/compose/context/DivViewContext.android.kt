package com.yandex.div.compose.context

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import com.yandex.div.compose.animation.onComposition
import com.yandex.div.compose.layoutprovider.onComposition
import com.yandex.div.compose.system.onComposition
import com.yandex.div.compose.timers.onComposition
import com.yandex.div.compose.triggers.onComposition
import com.yandex.div.compose.visibility.onComposition

@Suppress("ComposableNaming")
@Composable
internal fun DivViewContext.onComposition() {
    DisposableEffect(this) {
        enterComposition()
        component.viewContextStorage.onComposed(this@onComposition)
        onDispose(::leaveComposition)
    }

    component.apply {
        // Other components may need the coroutine scope as soon as they attach.
        coroutineScopeProvider.onComposition()
        animatorStorage.onComposition()
        hapticFeedbackStorage.onComposition()
        layoutProviderStorage.onComposition()
        patchCoordinator.onComposition(LocalView.current)
        timerStorage.onComposition()
        visibilityActionTracker.onComposition()
    }
    rootLocalComponent.triggerStorage.onComposition()
}
