package com.yandex.div.compose.di

import com.yandex.div.compose.patch.DivPatchCoordinator
import com.yandex.div.compose.state.DivStateStorage

internal actual interface DivViewPlatformDependencies : DivContextPlatformDependencies {
    val patchCoordinator: DivPatchCoordinator
    val stateStorage: DivStateStorage
}
