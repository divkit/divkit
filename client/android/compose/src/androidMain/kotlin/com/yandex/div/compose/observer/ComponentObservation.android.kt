package com.yandex.div.compose.observer

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.yandex.div.compose.context.LocalDivViewContext
import com.yandex.div.compose.defaultComponentObserver
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.views.tabs.LocalIsMeasurementPass

/**
 * The configured observer, or null when none is installed or the content is only measured.
 */
internal val activeComponentObserver: DivComponentObserver?
    @Composable
    @ReadOnlyComposable
    get() = if (LocalIsMeasurementPass.current) {
        null
    } else {
        LocalComponent.current.componentObserver.takeUnless { it === defaultComponentObserver }
    }

/**
 * Returns the observation of the pager's selected page, or null when it is not observed.
 * The observation outlives updates to the page list of the same pager.
 */
@Composable
internal fun rememberPagerPageObservation(
    pagerId: String?,
    listState: LazyListState,
): PagerPageObservation? {
    val observer = activeComponentObserver ?: return null
    val component = LocalDivViewContext.current.component
    return remember(component, listState) {
        PagerPageObservation(observer, component.data.logId, pagerId)
    }
}

/**
 * Returns the observation of the selected tab, or null when it is not observed.
 */
@Composable
internal fun rememberTabSelectionObservation(tabsId: String?): TabSelectionObservation? {
    val observer = activeComponentObserver ?: return null
    val component = LocalDivViewContext.current.component
    return remember(component, tabsId) {
        TabSelectionObservation(observer, component.data.logId, tabsId)
    }
}

@Composable
internal fun Modifier.observeTitleScroll(
    listState: LazyListState,
    pagerState: PagerState,
    tabsId: String?,
): Modifier {
    val observer = activeComponentObserver ?: return this
    val component = LocalDivViewContext.current.component
    return observeTitleScroll(
        listState = listState,
        pagerState = pagerState,
        tabsId = tabsId,
        observer = observer,
        cardId = component.data.logId,
        cardKey = component,
    )
}
