package com.yandex.div.test.model

import com.yandex.div.model.Div
import com.yandex.div.model.DivEdgeInsets
import com.yandex.div.model.DivExtension
import com.yandex.div.model.DivSeparator
import com.yandex.div.model.DivSize

public fun separator(
    columnSpan: Int = 1,
    extensions: List<DivExtension>? = null,
    height: DivSize = wrapContent(),
    id: String? = null,
    margins: DivEdgeInsets? = null,
    rowSpan: Int = 1,
    width: DivSize = matchParent(),
): Div.Separator = Div.Separator(
    DivSeparator(
        columnSpan = constant(columnSpan.toLong()),
        extensions = extensions,
        height = height,
        id = id,
        margins = margins,
        rowSpan = constant(rowSpan.toLong()),
        width = width,
    )
)
