package com.yandex.div.compose.pager

import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.model.Div
import com.yandex.div.model.DivBase
import com.yandex.div.model.DivIndicator
import com.yandex.div.model.DivPager
import com.yandex.div.render.common.tree.NearestItemSearch
import dev.zacsweers.metro.Inject

@DivViewScope
@Inject
internal class DivPagerStateStorage {

    private val states: SnapshotStateMap<DivPager, DivPagerState> = mutableStateMapOf()

    fun get(pager: DivPager): DivPagerState? = states[pager]

    fun put(pager: DivPager, state: DivPagerState) {
        states[pager] = state
    }

    fun retain(divs: Set<DivBase>) {
        states.keys.retainAll(divs)
    }

    fun remove(divs: Set<DivBase>) {
        states.keys.removeAll(divs)
    }
}

@Suppress("ComposableNaming")
@Composable
internal fun DivPagerStateStorage.rememberAndStoreState(
    pager: DivPager,
    pageCount: Int,
    listState: LazyListState?,
    snapPosition: SnapPosition,
    initialPage: Int,
    infiniteScroll: Boolean,
    settledPage: IntState? = null,
) {
    val pagerState = remember(pager, pageCount, listState, snapPosition, initialPage, infiniteScroll, settledPage) {
        DivPagerState(pageCount, listState, snapPosition, initialPage, infiniteScroll, settledPage)
    }

    put(pager, pagerState)
}

internal fun findNearestPager(root: Div, indicator: DivIndicator): DivPager? {
    val search = NearestItemSearch<DivPager>()
    root.visitPagers(indicator, search)
    return search.nearestItems().firstOrNull()
}

private fun Div.visitPagers(indicator: DivIndicator, search: NearestItemSearch<DivPager>) {
    val children = when (this) {
        is Div.Container -> value.items.orEmpty()
        is Div.Custom -> value.items.orEmpty()
        is Div.Gallery -> value.items.orEmpty()
        is Div.Grid -> value.items.orEmpty()
        is Div.Pager -> value.items.orEmpty()
        is Div.State -> value.states.mapNotNull { it.div }
        is Div.Tabs -> value.items.map { it.div }
        is Div.GifImage, is Div.Image, is Div.Indicator, is Div.Input,
        is Div.Select, is Div.Separator, is Div.Slider, is Div.Switch,
        is Div.Text, is Div.Video -> null
    }

    if (children != null) search.onEnter()
    if (value() === indicator) search.onSeeker()
    if (this is Div.Pager && (indicator.pagerId == null || value.id == indicator.pagerId)) {
        search.onItem(value)
    }
    if (children != null) {
        children.forEach { it.visitPagers(indicator, search) }
        search.onLeave()
    }
}
