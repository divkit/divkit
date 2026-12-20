package com.yandex.div.compose.actions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.model.Div
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivAnimation
import com.yandex.div.model.expression.Expression

@Stable
internal data class DivActions(
    val tapActions: List<DivAction>,
    val doubleTapActions: List<DivAction>?,
    val longTapActions: List<DivAction>?,
    val hoverStartActions: List<DivAction>?,
    val hoverEndActions: List<DivAction>?,
    val pressStartActions: List<DivAction>?,
    val pressEndActions: List<DivAction>?,
    val animation: DivAnimation,
    val captureFocusOnAction: Expression<Boolean>,
)

internal inline fun DivActions.any(predicate: (List<DivAction>?) -> Boolean): Boolean {
    return predicate(tapActions)
            || predicate(doubleTapActions)
            || predicate(longTapActions)
            || predicate(hoverStartActions)
            || predicate(hoverEndActions)
            || predicate(pressStartActions)
            || predicate(pressEndActions)
}

@Suppress("LongMethod")
internal fun Div.observedActions(): DivActions? = when (this) {
    is Div.Container -> with(value) {
        observedActions(
            actions = actions,
            action = action,
            animation = actionAnimation,
            captureFocusOnAction = captureFocusOnAction,
            doubleTapActions = doubletapActions,
            longTapActions = longtapActions,
            hoverStartActions = hoverStartActions,
            hoverEndActions = hoverEndActions,
            pressStartActions = pressStartActions,
            pressEndActions = pressEndActions,
        )
    }

    is Div.Image -> with(value) {
        observedActions(
            actions = actions,
            action = action,
            animation = actionAnimation,
            captureFocusOnAction = captureFocusOnAction,
            doubleTapActions = doubletapActions,
            longTapActions = longtapActions,
            hoverStartActions = hoverStartActions,
            hoverEndActions = hoverEndActions,
            pressStartActions = pressStartActions,
            pressEndActions = pressEndActions,
        )
    }

    is Div.GifImage -> with(value) {
        observedActions(
            actions = actions,
            action = action,
            animation = actionAnimation,
            captureFocusOnAction = captureFocusOnAction,
            doubleTapActions = doubletapActions,
            longTapActions = longtapActions,
            hoverStartActions = hoverStartActions,
            hoverEndActions = hoverEndActions,
            pressStartActions = pressStartActions,
            pressEndActions = pressEndActions,
        )
    }

    is Div.Grid -> with(value) {
        observedActions(
            actions = actions,
            action = action,
            animation = actionAnimation,
            captureFocusOnAction = captureFocusOnAction,
            doubleTapActions = doubletapActions,
            longTapActions = longtapActions,
            hoverStartActions = hoverStartActions,
            hoverEndActions = hoverEndActions,
            pressStartActions = pressStartActions,
            pressEndActions = pressEndActions,
        )
    }

    is Div.Separator -> with(value) {
        observedActions(
            actions = actions,
            action = action,
            animation = actionAnimation,
            captureFocusOnAction = captureFocusOnAction,
            doubleTapActions = doubletapActions,
            longTapActions = longtapActions,
            hoverStartActions = hoverStartActions,
            hoverEndActions = hoverEndActions,
            pressStartActions = pressStartActions,
            pressEndActions = pressEndActions,
        )
    }

    is Div.State -> with(value) {
        observedActions(
            actions = actions,
            action = action,
            animation = actionAnimation,
            captureFocusOnAction = captureFocusOnAction,
            doubleTapActions = doubletapActions,
            longTapActions = longtapActions,
            hoverStartActions = hoverStartActions,
            hoverEndActions = hoverEndActions,
            pressStartActions = pressStartActions,
            pressEndActions = pressEndActions,
        )
    }

    is Div.Text -> with(value) {
        observedActions(
            actions = actions,
            action = action,
            animation = actionAnimation,
            captureFocusOnAction = captureFocusOnAction,
            doubleTapActions = doubletapActions,
            longTapActions = longtapActions,
            hoverStartActions = hoverStartActions,
            hoverEndActions = hoverEndActions,
            pressStartActions = pressStartActions,
            pressEndActions = pressEndActions,
        )
    }

    is Div.Custom,
    is Div.Gallery,
    is Div.Indicator,
    is Div.Input,
    is Div.Pager,
    is Div.Select,
    is Div.Slider,
    is Div.Switch,
    is Div.Tabs,
    is Div.Video -> null
}

@Suppress("ComplexCondition")
private fun observedActions(
    actions: List<DivAction>?,
    action: DivAction?,
    animation: DivAnimation,
    captureFocusOnAction: Expression<Boolean>,
    doubleTapActions: List<DivAction>?,
    longTapActions: List<DivAction>?,
    hoverStartActions: List<DivAction>?,
    hoverEndActions: List<DivAction>?,
    pressStartActions: List<DivAction>?,
    pressEndActions: List<DivAction>?,
): DivActions? {
    val tapActions = actions ?: action?.let { listOf(it) }
    if (tapActions.isNullOrEmpty() &&
        doubleTapActions.isNullOrEmpty() &&
        longTapActions.isNullOrEmpty() &&
        hoverStartActions.isNullOrEmpty() &&
        hoverEndActions.isNullOrEmpty() &&
        pressStartActions.isNullOrEmpty() &&
        pressEndActions.isNullOrEmpty()
    ) {
        return null
    }

    return DivActions(
        tapActions = tapActions.orEmpty(),
        doubleTapActions = doubleTapActions?.takeIf { it.isNotEmpty() },
        longTapActions = longTapActions?.takeIf { it.isNotEmpty() },
        hoverStartActions = hoverStartActions?.takeIf { it.isNotEmpty() },
        hoverEndActions = hoverEndActions?.takeIf { it.isNotEmpty() },
        pressStartActions = pressStartActions?.takeIf { it.isNotEmpty() },
        pressEndActions = pressEndActions?.takeIf { it.isNotEmpty() },
        animation = animation,
        captureFocusOnAction = captureFocusOnAction,
    )
}

@Composable
internal fun List<DivAction>?.observedEnabledActions(
    component: DivLocalComponent = LocalComponent.current,
): List<DivAction> {
    return this?.filter { it.isEnabled.observedValue(component) } ?: emptyList()
}
