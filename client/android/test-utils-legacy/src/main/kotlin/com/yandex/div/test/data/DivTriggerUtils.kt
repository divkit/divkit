package com.yandex.div.test.data

import com.yandex.div.json.expressions.Expression
import com.yandex.div2.DivAction
import com.yandex.div2.DivTrigger
import com.yandex.div2.DivTrigger.Mode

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
