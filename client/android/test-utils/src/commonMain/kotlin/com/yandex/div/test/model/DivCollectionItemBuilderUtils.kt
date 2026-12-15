package com.yandex.div.test.model

import com.yandex.div.core.json.JsonArray
import com.yandex.div.model.Div
import com.yandex.div.model.DivCollectionItemBuilder
import com.yandex.div.model.expression.Expression

public fun itemBuilder(
    data: Expression<JsonArray>,
    dataElementName: String? = null,
    prototypes: List<DivCollectionItemBuilder.Prototype>
): DivCollectionItemBuilder {
    if (dataElementName == null) {
        return DivCollectionItemBuilder(data = data, prototypes = prototypes)
    }
    return DivCollectionItemBuilder(
        data = data,
        dataElementName = dataElementName,
        prototypes = prototypes
    )
}

public fun itemBuilder(
    data: JsonArray,
    dataElementName: String? = null,
    prototypes: List<DivCollectionItemBuilder.Prototype>
): DivCollectionItemBuilder {
    return itemBuilder(
        data = constant(data),
        dataElementName = dataElementName,
        prototypes = prototypes
    )
}

public fun prototype(
    div: Div,
    id: Expression<String>? = null,
    selector: Expression<Boolean>? = null
): DivCollectionItemBuilder.Prototype {
    if (selector == null) {
        return DivCollectionItemBuilder.Prototype(div = div, id = id)
    }
    return DivCollectionItemBuilder.Prototype(div = div, id = id, selector = selector)
}
