package com.yandex.div.compose.di

import android.view.View
import com.yandex.div.compose.patch.PatchLayoutObserver
import com.yandex.div.compose.state.DivStateStorage

internal actual interface DivViewPlatformDependencies : DivContextPlatformDependencies {
    val patchLayoutObserver: PatchLayoutObserver<View>
    val stateStorage: DivStateStorage
}
