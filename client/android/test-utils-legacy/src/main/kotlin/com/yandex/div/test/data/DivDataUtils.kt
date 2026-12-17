package com.yandex.div.test.data

import com.yandex.div2.Div
import com.yandex.div2.DivData
import com.yandex.div2.DivFunction
import com.yandex.div2.DivTimer
import com.yandex.div2.DivTransitionSelector
import com.yandex.div2.DivTrigger
import com.yandex.div2.DivVariable

public fun data(
    content: Div,
    functions: List<DivFunction>? = null,
    timers: List<DivTimer>? = null,
    triggers: List<DivTrigger>? = null,
    variables: List<DivVariable>? = null,
    logId: String = "test",
    transitionAnimationSelector: DivTransitionSelector = DivTransitionSelector.NONE,
): DivData {
    return DivData(
        functions = functions,
        logId = logId,
        states = listOf(
            DivData.State(
                stateId = 0,
                div = content
            )
        ),
        timers = timers,
        transitionAnimationSelector = constant(transitionAnimationSelector),
        variables = variables,
        variableTriggers = triggers,
    )
}

public fun data(
    states: List<DivData.State>,
    functions: List<DivFunction>? = null,
    timers: List<DivTimer>? = null,
    triggers: List<DivTrigger>? = null,
    variables: List<DivVariable>? = null,
    logId: String = "test",
): DivData {
    return DivData(
        functions = functions,
        logId = logId,
        states = states,
        timers = timers,
        variables = variables,
        variableTriggers = triggers,
    )
}
