package com.yandex.div.compose.di

import com.yandex.div.compose.images.transformations.TransformationFactory
import com.yandex.div.compose.network.NetworkRestorationController

internal interface DivContextPlatformDependencies {

    val networkRestorationController: NetworkRestorationController
    val transformationFactory: TransformationFactory
}
