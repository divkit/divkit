package com.yandex.div.compose.di

import android.content.Context
import com.yandex.div.compose.context.DivViewContextFactory
import com.yandex.div.compose.context.DivViewContextStorage
import com.yandex.div.compose.images.transformations.TransformationFactory
import com.yandex.div.compose.internal.DivDebugFeatures
import com.yandex.div.compose.network.NetworkRestorationController
import com.yandex.div.compose.patch.DivPatcher
import com.yandex.div.compose.preload.DivPreloader
import com.yandex.div.compose.storedvalues.DivStoredValuesStorageFactory

internal actual interface DivContextPlatformDependencies {

    val baseContext: Context
    val debugFeatures: DivDebugFeatures
    val networkRestorationController: NetworkRestorationController
    val patcher: DivPatcher
    val preloader: DivPreloader
    val storedValuesStorageFactory: DivStoredValuesStorageFactory
    val transformationFactory: TransformationFactory
    val viewContextFactory: DivViewContextFactory
    val viewContextStorage: DivViewContextStorage
}
