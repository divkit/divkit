package com.yandex.div.compose.di

import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import coil3.ImageLoader
import com.yandex.div.compose.DivConfiguration
import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.extensions.DivExtensionHandler
import com.yandex.div.compose.images.ImageLoaderFactory
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.compose.preload.CoilImagePreloader
import com.yandex.div.compose.preload.ImagePreloader
import com.yandex.div.model.DivExtension
import com.yandex.div.runtime.expression.EvaluationErrorLogger
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provides
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@BindingContainer
internal interface DivContextModule {

    @Binds
    fun bindImagePreloader(impl: CoilImagePreloader): ImagePreloader

    companion object {
        @DivContextScope
        @OptIn(ExperimentalTime::class)
        @Provides
        fun provideClock(): Clock = Clock.System

        @DivContextScope
        @Provides
        @Named(Names.MAIN_COROUTINE_SCOPE)
        fun provideMainCoroutineScope(
            debugConfiguration: DivDebugConfiguration,
            lifecycleOwner: LifecycleOwner?,
        ): CoroutineScope {
            return debugConfiguration.coroutineScope
                ?: lifecycleOwner?.lifecycleScope
                ?: CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        }

        @DivContextScope
        @Provides
        fun provideImageLoader(factory: ImageLoaderFactory): ImageLoader {
            return factory.createImageLoader()
        }

        @DivContextScope
        @Provides
        fun provideEvaluationErrorLogger(reporter: DivReporter): EvaluationErrorLogger {
            return EvaluationErrorLogger { reporter.reportError(it) }
        }

        @DivContextScope
        @Provides
        fun provideWildcardExtensions(
            configuration: DivConfiguration,
        ): List<Pair<DivExtension, DivExtensionHandler>> {
            return configuration.wildcardExtensionHandlers
                .map { (id, handler) -> DivExtension(id = id) to handler }
        }
    }
}
