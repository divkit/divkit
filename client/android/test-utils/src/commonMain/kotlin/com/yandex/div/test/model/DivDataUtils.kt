package com.yandex.div.test.model

import com.yandex.div.model.Div
import com.yandex.div.model.DivData
import com.yandex.div.model.DivFunction
import com.yandex.div.model.DivTimer
import com.yandex.div.model.DivTransitionSelector
import com.yandex.div.model.DivTrigger
import com.yandex.div.model.DivVariable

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
