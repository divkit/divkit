package com.yandex.div.compose.di

import android.content.Context
import com.yandex.div.compose.async.AsyncDivViewBindingStorage
import com.yandex.div.compose.images.transformations.TransformationFactory
import com.yandex.div.compose.network.NetworkRestorationController
import com.yandex.div.compose.patch.DivPatcher
import com.yandex.div.compose.preload.DivPreloader
import com.yandex.div.compose.storedvalues.DivStoredValuesStorageFactory

internal actual interface DivContextPlatformDependencies {

    val asyncViewBindingStorage: AsyncDivViewBindingStorage
    val baseContext: Context
    val networkRestorationController: NetworkRestorationController
    val patcher: DivPatcher
    val preloader: DivPreloader
    val storedValuesStorageFactory: DivStoredValuesStorageFactory
    val transformationFactory: TransformationFactory
}
