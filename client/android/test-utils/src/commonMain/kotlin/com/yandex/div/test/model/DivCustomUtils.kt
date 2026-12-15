package com.yandex.div.test.model

import com.yandex.div.core.json.JsonObject
import com.yandex.div.model.Div
import com.yandex.div.model.DivAppearanceTransition
import com.yandex.div.model.DivCustom
import com.yandex.div.model.DivSize

public fun custom(
    type: String,
    customProps: JsonObject? = null,
    height: DivSize = wrapContent(),
    id: String? = null,
    items: List<Div>? = null,
    transitionOut: DivAppearanceTransition? = null,
    width: DivSize = matchParent(),
): Div.Custom {
    return Div.Custom(
        DivCustom(
            customProps = customProps,
            customType = type,
            height = height,
            id = id,
            items = items,
            transitionOut = transitionOut,
            width = width,
        )
    )
}
