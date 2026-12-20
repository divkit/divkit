package com.yandex.div.compose.di

import com.yandex.div.compose.actions.DivActionHandler
import com.yandex.div.compose.animation.AnimatorStorage
import com.yandex.div.compose.collection.CollectionItemScopeStorage
import com.yandex.div.compose.focus.FocusBindingStorage
import com.yandex.div.compose.state.DivStateStorage
import com.yandex.div.compose.visibility.VisibilityActionTracker

internal interface DivViewPlatformDependencies : DivContextPlatformDependencies {

    val actionHandler: DivActionHandler
    val animatorStorage: AnimatorStorage
    val collectionItemScopeStorage: CollectionItemScopeStorage
    val focusBindingStorage: FocusBindingStorage
    val stateStorage: DivStateStorage
    val visibilityActionTracker: VisibilityActionTracker
}
