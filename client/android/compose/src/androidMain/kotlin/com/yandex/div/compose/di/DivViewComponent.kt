package com.yandex.div.compose.di

import com.yandex.div.compose.actions.ActionMenuHolder
import com.yandex.div.compose.context.DivLocalComponentStorage
import com.yandex.div.compose.context.DivViewContextStorage
import com.yandex.div.compose.context.RootFunctions
import com.yandex.div.compose.pager.DivPagerStateStorage
import com.yandex.div.compose.patch.DivPatchCoordinator
import com.yandex.div.compose.timers.TimerStorage
import com.yandex.div.compose.tooltips.TooltipStateStorage
import com.yandex.div.compose.variables.DivCardVariableController
import com.yandex.div.model.DivData
import dev.zacsweers.metro.GraphExtension
import dev.zacsweers.metro.Provides

@DivViewScope
@GraphExtension(
    bindingContainers = [DivViewModule::class]
)
internal actual interface DivViewComponent :
    DivViewComponentDependencies,
    DivViewPlatformDependencies {

    val actionMenuHolder: ActionMenuHolder
    val localComponentStorage: DivLocalComponentStorage
    val pagerStateStorage: DivPagerStateStorage
    val patchCoordinator: DivPatchCoordinator
    val timerStorage: TimerStorage
    val tooltipStateStorage: TooltipStateStorage
    val cardVariableController: DivCardVariableController
    val viewContextStorage: DivViewContextStorage

    fun localComponent(): DivLocalComponent.Builder

    @GraphExtension.Factory
    interface Builder {
        fun build(
            @Provides data: DivData,
            @Provides rootFunctions: RootFunctions,
        ): DivViewComponent
    }
}
