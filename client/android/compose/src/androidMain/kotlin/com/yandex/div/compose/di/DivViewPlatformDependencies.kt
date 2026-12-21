package com.yandex.div.compose.di

import com.yandex.div.compose.context.DivViewContextStorage
import com.yandex.div.compose.patch.DivPatchCoordinator
import com.yandex.div.compose.state.DivStateStorage
import com.yandex.div.compose.tooltips.TooltipStateStorage

internal actual interface DivViewPlatformDependencies : DivContextPlatformDependencies {
    val patchCoordinator: DivPatchCoordinator
    val stateStorage: DivStateStorage
    val tooltipStateStorage: TooltipStateStorage
    val viewContextStorage: DivViewContextStorage
}
