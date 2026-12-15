package com.yandex.div.test.model

import com.yandex.div.model.Div
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivSize
import com.yandex.div.model.DivTabs
import com.yandex.div.model.expression.Expression

public fun tabs(
    dynamicHeight: Expression<Boolean> = constant(false),
    height: DivSize = wrapContent(),
    id: String? = null,
    items: List<DivTabs.Item>,
    restrictParentScroll: Expression<Boolean> = constant(false),
    selectedTab: Expression<Long> = constant(0L),
    switchTabsByContentSwipeEnabled: Expression<Boolean> = constant(true),
    tabTitleStyle: DivTabs.TabTitleStyle? = null,
    width: DivSize = matchParent(),
): Div.Tabs {
    return Div.Tabs(
        value = DivTabs(
            dynamicHeight = dynamicHeight,
            height = height,
            id = id,
            items = items,
            restrictParentScroll = restrictParentScroll,
            selectedTab = selectedTab,
            switchTabsByContentSwipeEnabled = switchTabsByContentSwipeEnabled,
            tabTitleStyle = tabTitleStyle,
            width = width
        )
    )
}

public fun tabItem(
    div: Div,
    title: String,
    titleClickAction: DivAction? = null,
): DivTabs.Item = DivTabs.Item(
    div = div,
    title = constant(title),
    titleClickAction = titleClickAction
)
