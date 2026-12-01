package com.yandex.div.compose.di

import com.yandex.div.compose.custom.DivCustomViewFactory
import com.yandex.div.compose.extensions.DivExtensionHandler
import com.yandex.div.compose.images.transformations.TransformationFactory
import com.yandex.div.compose.network.NetworkRestorationController
import com.yandex.div.compose.video.DivVideoPlayerFactory
import com.yandex.div.core.expression.variables.DivVariableController
import com.yandex.div2.DivExtension
import dev.zacsweers.metro.Named

internal interface DivContextPlatformDependencies {

    val customViewFactories: Map<String, DivCustomViewFactory>
    val playerFactory: DivVideoPlayerFactory
    val networkRestorationController: NetworkRestorationController
    val transformationFactory: TransformationFactory
    val wildcardExtensions: List<Pair<DivExtension, DivExtensionHandler>>

    @get:Named(Names.HOST_VARIABLES)
    val variableController: DivVariableController
}
