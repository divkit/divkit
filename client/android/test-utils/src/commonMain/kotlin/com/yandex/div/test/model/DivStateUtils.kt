package com.yandex.div.test.model

import com.yandex.div.model.Div
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivAppearanceTransition
import com.yandex.div.model.DivExtension
import com.yandex.div.model.DivSize
import com.yandex.div.model.DivState
import com.yandex.div.model.DivTransitionSelector
import com.yandex.div.model.expression.Expression

public fun state(
    defaultStateId: Expression<String>? = null,
    height: DivSize = wrapContent(),
    extensions: List<DivExtension>? = null,
    id: String? = null,
    stateIdVariable: String? = null,
    states: List<DivState.State>,
    transitionAnimationSelector: DivTransitionSelector = DivTransitionSelector.STATE_CHANGE,
    transitionOut: DivAppearanceTransition? = null,
    width: DivSize = matchParent(),
    divId: String? = null,
): Div.State {
    return Div.State(
        DivState(
            defaultStateId = defaultStateId,
            divId = divId,
            height = height,
            extensions = extensions,
            id = id,
            stateIdVariable = stateIdVariable,
            states = states,
            transitionAnimationSelector = constant(transitionAnimationSelector),
            transitionOut = transitionOut,
            width = width,
        )
    )
}

public fun state(
    div: Div? = null,
    stateId: String,
    swipeOutActions: List<DivAction>? = null,
): DivState.State {
    return DivState.State(
        div = div,
        stateId = stateId,
        swipeOutActions = swipeOutActions,
    )
}
