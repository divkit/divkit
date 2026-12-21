package com.yandex.div.compose.actions

import com.yandex.div.model.DivActionHideTooltip
import com.yandex.div.model.DivActionShowTooltip
import com.yandex.div.runtime.action.DivUntypedAction

internal expect class TooltipActionHandler {
    fun handle(context: DivActionHandlingContext, action: DivActionShowTooltip)
    fun handle(context: DivActionHandlingContext, action: DivActionHideTooltip)
    fun handle(action: DivUntypedAction.ShowTooltip)
    fun handle(action: DivUntypedAction.HideTooltip)
}
