package com.yandex.div.test.model

import com.yandex.div.model.Div
import com.yandex.div.model.DivAccessibility
import com.yandex.div.model.DivCollectionItemBuilder
import com.yandex.div.model.DivEdgeInsets
import com.yandex.div.model.DivExtension
import com.yandex.div.model.DivGallery
import com.yandex.div.model.DivSize
import com.yandex.div.model.expression.Expression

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
): Div.Gallery {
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
