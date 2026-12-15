package com.yandex.div.test.model

import com.yandex.div.model.DivAction
import com.yandex.div.model.DivTimer
import com.yandex.div.model.expression.Expression

public fun timer(
    duration: Expression<Long> = constant(0),
    id: String,
    tickInterval: Expression<Long>? = null,
    valueVariable: String? = null
): DivTimer {
    return DivTimer(
        duration = duration,
        id = id,
        tickInterval = tickInterval,
        valueVariable = valueVariable
    )
}

public fun timer(
    duration: Int = 0,
    endActions: List<DivAction>? = null,
    id: String,
    tickActions: List<DivAction>? = null,
    tickInterval: Int? = null,
    valueVariable: String? = null
): DivTimer {
    return DivTimer(
        duration = constant(duration.toLong()),
        endActions = endActions,
        id = id,
        tickActions = tickActions,
        tickInterval = tickInterval?.let { constant(it.toLong()) },
        valueVariable = valueVariable
    )
}
