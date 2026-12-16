package com.yandex.div.test.model

import com.yandex.div.model.Div
import com.yandex.div.model.DivGrid
import com.yandex.div.model.DivSize
import com.yandex.div.model.expression.Expression

public fun grid(
    columnCount: Expression<Long>,
    height: DivSize = wrapContent(),
    id: String? = null,
    items: List<Div>? = emptyList(),
    width: DivSize = matchParent(),
): Div.Grid = Div.Grid(
    DivGrid(
        columnCount = columnCount,
        height = height,
        id = id,
        items = items,
        width = width,
    )
)
