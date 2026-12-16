package com.yandex.div.test.data

import com.yandex.div.json.expressions.Expression
import com.yandex.div2.Div
import com.yandex.div2.DivAccessibility
import com.yandex.div2.DivCollectionItemBuilder
import com.yandex.div2.DivEdgeInsets
import com.yandex.div2.DivExtension
import com.yandex.div2.DivGallery
import com.yandex.div2.DivSize

public fun gallery(
    accessibility: DivAccessibility? = null,
    columnCount: Int = 1,
    crossSpacing: Expression<Long>? = null,
    defaultItem: Expression<Long> = constant(0L),
    extensions: List<DivExtension>? = null,
    height: DivSize = wrapContent(),
    id: String? = null,
    itemBuilder: DivCollectionItemBuilder? = null,
    itemSpacing: Expression<Long> = constant(8L),
    items: List<Div>? = emptyList(),
    orientation: Expression<DivGallery.Orientation> = constant(DivGallery.Orientation.HORIZONTAL),
    paddings: DivEdgeInsets? = null,
    scrollContentAlignment: Expression<DivGallery.ContentAlignment>? = null,
    scrollMode: Expression<DivGallery.ScrollMode> = constant(DivGallery.ScrollMode.DEFAULT),
    width: DivSize = matchParent(),
): Div {
    return Div.Gallery(
        value = DivGallery(
            accessibility = accessibility,
            columnCount = constant(columnCount.toLong()),
            crossSpacing = crossSpacing,
            defaultItem = defaultItem,
            extensions = extensions,
            height = height,
            id = id,
            itemBuilder = itemBuilder,
            itemSpacing = itemSpacing,
            items = items,
            orientation = orientation,
            paddings = paddings,
            scrollContentAlignment = scrollContentAlignment,
            scrollMode = scrollMode,
            width = width,
        )
    )
}
