package com.yandex.div.test.model

import com.yandex.div.model.Div
import com.yandex.div.model.DivAccessibility
import com.yandex.div.model.DivAppearanceTransition
import com.yandex.div.model.DivSelect
import com.yandex.div.model.DivVisibility
import com.yandex.div.model.expression.Expression

public fun select(
    accessibility: DivAccessibility? = null,
    hintText: String? = null,
    id: String? = null,
    options: List<DivSelect.Option>,
    transitionOut: DivAppearanceTransition? = null,
    valueVariable: String,
    visibility: Expression<DivVisibility> = constant(DivVisibility.VISIBLE),
): Div.Select = Div.Select(
    DivSelect(
        accessibility = accessibility,
        hintText = hintText?.let { constant(it) },
        id = id,
        options = options,
        transitionOut = transitionOut,
        valueVariable = valueVariable,
        visibility = visibility,
    )
)

public fun selectOption(value: String, text: String? = null): DivSelect.Option = DivSelect.Option(
    value = constant(value),
    text = text?.let { constant(it) },
)
