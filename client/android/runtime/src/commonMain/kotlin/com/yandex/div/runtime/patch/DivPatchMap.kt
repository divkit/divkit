package com.yandex.div.runtime.patch

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.model.Div
import com.yandex.div.model.DivPatch
import com.yandex.div.model.expression.Expression

@InternalApi
public class DivPatchMap(divPatch: DivPatch) {

    public val patches: Map<String, List<Div>> = divPatch.changes.associate {
        it.id to it.items.orEmpty()
    }

    public val mode: Expression<DivPatch.Mode> = divPatch.mode
}
