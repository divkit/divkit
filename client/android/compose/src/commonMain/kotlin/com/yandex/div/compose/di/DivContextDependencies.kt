package com.yandex.div.compose.di

import coil3.ImageLoader
import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.TapActionDispatchMode
import com.yandex.div.compose.animation.AnimationConfiguration
import com.yandex.div.compose.context.DivViewContextFactory
import com.yandex.div.compose.context.DivViewContextStorage
import com.yandex.div.compose.custom.DivCustomViewFactory
import com.yandex.div.compose.extensions.DivExtensionHandler
import com.yandex.div.compose.focus.InputFocus
import com.yandex.div.compose.font.FontFamilyProvider
import com.yandex.div.compose.font.LineMetricsCache
import com.yandex.div.compose.images.ImagePreviewDecoder
import com.yandex.div.compose.images.ImageRequestFactory
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.compose.internal.DivDebugFeatures
import com.yandex.div.compose.network.NetworkRetryScheduler
import com.yandex.div.compose.patch.DivPatcher
import com.yandex.div.compose.preload.DivPreloader
import com.yandex.div.compose.storedvalues.DivStoredValuesStorageFactory
import com.yandex.div.compose.tooltips.DivTooltipController
import com.yandex.div.compose.video.DivVideoPlayerFactory
import com.yandex.div.model.DivExtension
import com.yandex.div.runtime.variable.DivVariableController
import dev.zacsweers.metro.Named

internal interface DivContextDependencies {

    val animationConfiguration: AnimationConfiguration
    val customViewFactories: Map<String, DivCustomViewFactory>
    val debugConfiguration: DivDebugConfiguration
    val debugFeatures: DivDebugFeatures
    val extensionHandlers: Map<String, DivExtensionHandler>
    val fontFamilyProvider: FontFamilyProvider
    val imageLoader: ImageLoader
    val imagePreviewDecoder: ImagePreviewDecoder
    val imageRequestFactory: ImageRequestFactory
    val inputFocus: InputFocus
    val lineMetricsCache: LineMetricsCache
    val networkRetryScheduler: NetworkRetryScheduler
    val patcher: DivPatcher
    val playerFactory: DivVideoPlayerFactory
    val preloader: DivPreloader
    val reporter: DivReporter
    val storedValuesStorageFactory: DivStoredValuesStorageFactory
    val tapActionDispatchMode: TapActionDispatchMode
    val tooltipController: DivTooltipController
    val viewContextFactory: DivViewContextFactory
    val viewContextStorage: DivViewContextStorage
    val wildcardExtensions: List<Pair<DivExtension, DivExtensionHandler>>

    @get:Named(Names.HOST_VARIABLES)
    val variableController: DivVariableController
}
