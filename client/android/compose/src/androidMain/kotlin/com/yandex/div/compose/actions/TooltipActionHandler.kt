package com.yandex.div.compose.actions

import com.yandex.div.compose.tooltips.TooltipStateStorage
import com.yandex.div.model.DivActionHideTooltip
import com.yandex.div.model.DivActionShowTooltip
import com.yandex.div.runtime.action.DivUntypedAction
import com.yandex.div.runtime.expression.evaluate
import dev.zacsweers.metro.Inject

@Inject
internal actual class TooltipActionHandler(
    private val tooltipStateStorage: TooltipStateStorage
) {

    actual fun handle(context: DivActionHandlingContext, action: DivActionShowTooltip) {
        val id = action.id.evaluate(context.expressionResolver)
        val multiple = action.multiple?.evaluate(context.expressionResolver) ?: false
        tooltipStateStorage.show(id, multiple = multiple)
    }

    actual fun handle(context: DivActionHandlingContext, action: DivActionHideTooltip) {
        val id = action.id.evaluate(context.expressionResolver)
        tooltipStateStorage.hide(id)
    }

    actual fun handle(action: DivUntypedAction.ShowTooltip) {
        tooltipStateStorage.show(action.id, multiple = action.isMultiple)
    }

    actual fun handle(action: DivUntypedAction.HideTooltip) {
        tooltipStateStorage.hide(action.id)
    }
}
