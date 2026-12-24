package com.yandex.div.compose.di

import androidx.compose.runtime.MutableState
import com.yandex.div.compose.actions.ActionMenuHolder
import com.yandex.div.compose.actions.DivActionHandler
import com.yandex.div.compose.animation.AnimatorStorage
import com.yandex.div.compose.context.CompositionKeyStorage
import com.yandex.div.compose.context.DivViewCoroutineScopeProvider
import com.yandex.div.compose.focus.FocusBindingStorage
import com.yandex.div.compose.focus.RootFocusBindingStorage
import com.yandex.div.compose.images.ImageStateStorage
import com.yandex.div.compose.layoutprovider.LayoutProviderStorage
import com.yandex.div.compose.observer.DivComponentObserver
import com.yandex.div.compose.pager.DivPagerStateStorage
import com.yandex.div.compose.patch.DivPatchCoordinator
import com.yandex.div.compose.scroll.ScrollTargetStorage
import com.yandex.div.compose.state.DivStateStorage
import com.yandex.div.compose.storedvalues.DivStoredValuesStorage
import com.yandex.div.compose.text.LabelTextStorage
import com.yandex.div.compose.tooltips.TooltipDrawObserverFactory
import com.yandex.div.compose.tooltips.TooltipStateStorage
import com.yandex.div.compose.video.VideoPlayerStorage
import com.yandex.div.compose.visibility.VisibilityActionTracker
import com.yandex.div.compose.visibility.VisibilityTransitionStorage
import com.yandex.div.model.DivData

internal interface DivViewDependencies : DivContextDependencies, DivViewPlatformDependencies {

    val actionHandler: DivActionHandler
    val actionMenuHolder: ActionMenuHolder
    val animatorStorage: AnimatorStorage
    val componentObserver: DivComponentObserver
    val compositionKeyStorage: CompositionKeyStorage
    val coroutineScopeProvider: DivViewCoroutineScopeProvider
    val data: DivData
    val focusBindingStorage: FocusBindingStorage
    val imageStateStorage: ImageStateStorage
    val labelTextStorage: LabelTextStorage
    val layoutProviderStorage: LayoutProviderStorage
    val pagerStateStorage: DivPagerStateStorage
    val patchCoordinator: DivPatchCoordinator
    val rootFocusBindingStorage: RootFocusBindingStorage
    val scrollTargetStorage: ScrollTargetStorage
    val states: MutableState<List<DivData.State>>
    val stateStorage: DivStateStorage
    val storedValuesStorage: DivStoredValuesStorage
    val tooltipDrawObserverFactory: TooltipDrawObserverFactory
    val tooltipStateStorage: TooltipStateStorage
    val videoPlayerStorage: VideoPlayerStorage
    val visibilityActionTracker: VisibilityActionTracker
    val visibilityTransitionStorage: VisibilityTransitionStorage
}
