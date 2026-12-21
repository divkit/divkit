package com.yandex.div.compose.actions

import com.yandex.div.model.DivActionSetState
import com.yandex.div.runtime.action.DivUntypedAction

internal expect class SetStateActionHandler {
    fun handle(context: DivActionHandlingContext, action: DivActionSetState)
    fun handle(action: DivUntypedAction.SetState)
}
