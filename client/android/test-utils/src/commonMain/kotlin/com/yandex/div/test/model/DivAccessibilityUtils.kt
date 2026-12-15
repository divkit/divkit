package com.yandex.div.test.model

import com.yandex.div.model.DivAccessibility
import com.yandex.div.model.DivAccessibility.Mode
import com.yandex.div.model.DivAccessibility.Type
import com.yandex.div.model.DivAccessibilityMenuItem
import com.yandex.div.model.DivAction
import com.yandex.div.model.expression.Expression

public fun accessibility(
    description: String? = null,
    hint: String? = null,
    isChecked: Boolean? = null,
    mode: Mode = Mode.DEFAULT,
    stateDescription: String? = null,
    type: Type = Type.AUTO,
    menu: List<DivAccessibilityMenuItem>? = null,
): DivAccessibility {
    return DivAccessibility(
        description = description?.let { constant(it) },
        hint = hint?.let { constant(it) },
        isChecked = isChecked?.let { constant(it) },
        menu = menu,
        mode = constant(mode),
        stateDescription = stateDescription?.let { constant(it) },
        type = type
    )
}

public fun accessibilityMenuItem(
    label: String,
    actions: List<DivAction>,
): DivAccessibilityMenuItem {
    return DivAccessibilityMenuItem(label = constant(label), actions = actions)
}

public fun accessibilityMode(expression: String): Expression<Mode> =
    enumExpression(expression, Mode.DEFAULT, Mode::fromString, key = "mode")
