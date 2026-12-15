package com.yandex.div.test.model

import com.yandex.div.model.Div
import com.yandex.div.model.DivPatch

public fun change(
    id: String,
    items: List<Div>? = null,
): DivPatch.Change {
    return DivPatch.Change(
        id = id,
        items = items,
    )
}
