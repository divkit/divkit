package com.yandex.div.compose.di

import com.yandex.div.compose.collection.CollectionItemScopeStorage
import com.yandex.div.compose.context.DivLocalComponentStorage
import com.yandex.div.compose.context.RootFunctions
import com.yandex.div.compose.histogram.DivViewHistogramReporter
import com.yandex.div.compose.state.RootStateProvider
import com.yandex.div.compose.system.HapticFeedbackStorage
import com.yandex.div.compose.timers.TimerStorage
import com.yandex.div.compose.variables.DivCardVariableController
import com.yandex.div.model.DivData
import dev.zacsweers.metro.GraphExtension
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provides

@DivViewScope
@GraphExtension(
    bindingContainers = [
        DivViewModule::class,
        DivViewPlatformModule::class,
    ]
)
internal interface DivViewComponent : DivViewDependencies {

    val cardVariableController: DivCardVariableController
    val collectionItemScopeStorage: CollectionItemScopeStorage
    val data: DivData
    val hapticFeedbackStorage: HapticFeedbackStorage
    val histogramReporter: DivViewHistogramReporter
    val localComponentStorage: DivLocalComponentStorage
    val rootStateProvider: RootStateProvider
    val timerStorage: TimerStorage

    @get:Named(Names.ROOT_LOCAL_COMPONENT)
    val rootLocalComponent: Lazy<DivLocalComponent>

    fun localComponent(): DivLocalComponent.Builder

    @GraphExtension.Factory
    interface Builder {
        fun build(
            @Provides data: DivData,
            @Provides rootFunctions: RootFunctions,
        ): DivViewComponent
    }
}
