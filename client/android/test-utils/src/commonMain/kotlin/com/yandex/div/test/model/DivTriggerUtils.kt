package com.yandex.div.test.model

import com.yandex.div.model.DivAction
import com.yandex.div.model.DivTrigger
import com.yandex.div.model.DivTrigger.Mode
import com.yandex.div.model.expression.Expression

public fun trigger(
    action: DivAction,
    condition: String,
    mode: Mode = Mode.ON_CONDITION
): DivTrigger {
    return trigger(action, condition, constant(mode))
}

public fun trigger(
    action: DivAction,
    condition: String,
    mode: Expression<Mode>,
): DivTrigger {
    return DivTrigger(
        actions = listOf(action),
        condition = booleanExpression(condition),
        mode = mode
    )
}
