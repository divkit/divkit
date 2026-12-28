package com.yandex.div.compose.di

import android.content.Context
import com.yandex.div.compose.async.AsyncDivViewBindingStorage
import com.yandex.div.compose.images.transformations.TransformationFactory

internal actual interface DivContextPlatformDependencies {

    val asyncViewBindingStorage: AsyncDivViewBindingStorage
    val baseContext: Context
    val transformationFactory: TransformationFactory
}
