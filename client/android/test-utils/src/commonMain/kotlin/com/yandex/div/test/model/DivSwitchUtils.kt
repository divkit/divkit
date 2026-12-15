package com.yandex.div.test.model

import com.yandex.div.model.Div
import com.yandex.div.model.DivAccessibility
import com.yandex.div.model.DivAppearanceTransition
import com.yandex.div.model.DivEdgeInsets
import com.yandex.div.model.DivExtension
import com.yandex.div.model.DivSize
import com.yandex.div.model.DivSwitch
import com.yandex.div.model.expression.Expression

public fun switch(
    accessibility: DivAccessibility? = null,
    extensions: List<DivExtension>? = null,
    height: DivSize = wrapContent(),
    id: String? = null,
    isEnabled: Expression<Boolean> = constant(true),
    isOnVariable: String,
    paddings: DivEdgeInsets? = null,
    transitionOut: DivAppearanceTransition? = null,
    width: DivSize = matchParent(),
): Div.Switch = Div.Switch(
    DivSwitch(
        accessibility = accessibility,
        extensions = extensions,
        height = height,
        id = id,
        isEnabled = isEnabled,
        isOnVariable = isOnVariable,
        paddings = paddings,
        transitionOut = transitionOut,
        width = width,
    )
)
