package com.yandex.div.compose.di

import coil3.PlatformContext
import com.yandex.div.compose.DivConfiguration
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Includes
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provides
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

@DivContextScope
@DependencyGraph(
    bindingContainers = [
        DivContextModule::class,
        DivContextPlatformModule::class,
    ]
)
internal interface DivContextComponent :
    DivContextDependencies,
    DivContextPlatformDependencies {

    val configuration: DivConfiguration

    @get:Named(Names.DEFAULT_DISPATCHER)
    val defaultDispatcher: CoroutineDispatcher

    @get:Named(Names.MAIN_COROUTINE_SCOPE)
    val mainCoroutineScope: CoroutineScope

    fun viewComponent(): DivViewComponent.Builder

    @DependencyGraph.Factory
    interface Builder {
        fun build(
            @Provides platformContext: PlatformContext,
            @Includes configuration: DivConfigurationModule,
        ): DivContextComponent
    }
}
