package com.yandex.div.test.model

import com.yandex.div.model.Div
import com.yandex.div.model.DivCollectionItemBuilder
import com.yandex.div.model.DivExtension
import com.yandex.div.model.DivFixedSize
import com.yandex.div.model.DivPageContentSize
import com.yandex.div.model.DivPageSize
import com.yandex.div.model.DivPager
import com.yandex.div.model.DivPagerLayoutMode
import com.yandex.div.model.DivPercentageSize
import com.yandex.div.model.DivSize
import com.yandex.div.model.expression.Expression

public fun pager(
    defaultItem: Long = 0,
    extensions: List<DivExtension>? = null,
    height: DivSize = wrapContent(),
    id: String? = null,
    infiniteScroll: Boolean = false,
    itemBuilder: DivCollectionItemBuilder? = null,
    itemCountVariable: String? = null,
    itemSpacing: Expression<Long> = constant(0L),
    items: List<Div>? = emptyList(),
    layoutMode: DivPagerLayoutMode = DivPagerLayoutMode.PageContentSize(DivPageContentSize()),
    orientation: DivPager.Orientation = DivPager.Orientation.HORIZONTAL,
    restrictParentScroll: Expression<Boolean> = constant(false),
    scrollAxisAlignment: DivPager.ItemAlignment = DivPager.ItemAlignment.CENTER,
    width: DivSize = matchParent(),
): Div.Pager {
    return Div.Pager(
        DivPager(
            defaultItem = constant(defaultItem),
            extensions = extensions,
            height = height,
            id = id,
            infiniteScroll = constant(infiniteScroll),
            itemCountVariable = itemCountVariable,
            itemBuilder = itemBuilder,
            itemSpacing = DivFixedSize(value = itemSpacing),
            items = items,
            width = width,
            layoutMode = layoutMode,
            orientation = constant(orientation),
            restrictParentScroll = restrictParentScroll,
            scrollAxisAlignment = constant(scrollAxisAlignment),
        )
    )
}

public fun pageSize(percentage: Double): DivPagerLayoutMode {
    return DivPagerLayoutMode.PageSize(
        DivPageSize(pageWidth = DivPercentageSize(value = constant(percentage)))
    )
}
