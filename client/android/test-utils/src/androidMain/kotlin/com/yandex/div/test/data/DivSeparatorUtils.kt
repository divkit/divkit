package com.yandex.div.test.data

import com.yandex.div2.Div
import com.yandex.div2.DivEdgeInsets
import com.yandex.div2.DivExtension
import com.yandex.div2.DivSeparator
import com.yandex.div2.DivSize

public fun separator(
    columnSpan: Int = 1,
    extensions: List<DivExtension>? = null,
    height: DivSize = wrapContent(),
    id: String? = null,
    margins: DivEdgeInsets? = null,
    rowSpan: Int = 1,
    width: DivSize = matchParent(),
): Div = Div.Separator(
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
