package com.yandex.div.compose.di

import com.yandex.div.compose.collection.CollectionItemScopeStorage
import com.yandex.div.compose.state.DivStateStorage

internal interface DivViewPlatformDependencies : DivContextPlatformDependencies {

    val collectionItemScopeStorage: CollectionItemScopeStorage
    val stateStorage: DivStateStorage
}
