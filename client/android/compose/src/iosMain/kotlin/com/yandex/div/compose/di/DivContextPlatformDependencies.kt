package com.yandex.div.compose.di

import com.yandex.div.compose.network.NetworkRestorationController

internal actual interface DivContextPlatformDependencies {

    val networkRestorationController: NetworkRestorationController
}
