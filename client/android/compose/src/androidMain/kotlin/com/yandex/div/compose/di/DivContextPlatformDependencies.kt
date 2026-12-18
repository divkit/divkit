package com.yandex.div.compose.di

import com.yandex.div.compose.images.transformations.TransformationFactory
import com.yandex.div.compose.network.NetworkRestorationController
import com.yandex.div.compose.video.DivVideoPlayerFactory

internal interface DivContextPlatformDependencies {

    val playerFactory: DivVideoPlayerFactory
    val networkRestorationController: NetworkRestorationController
    val transformationFactory: TransformationFactory
}
