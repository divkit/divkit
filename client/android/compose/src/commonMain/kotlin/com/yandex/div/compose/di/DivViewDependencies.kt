package com.yandex.div.compose.di

import com.yandex.div.compose.context.DivViewCoroutineScopeProvider
import com.yandex.div.compose.focus.RootFocusBindingStorage
import com.yandex.div.compose.observer.DivComponentObserver
import com.yandex.div.compose.storedvalues.DivStoredValuesStorage

internal interface DivViewDependencies : DivContextDependencies {

    val componentObserver: DivComponentObserver
    val coroutineScopeProvider: DivViewCoroutineScopeProvider
    val rootFocusBindingStorage: RootFocusBindingStorage
    val storedValuesStorage: DivStoredValuesStorage
}
