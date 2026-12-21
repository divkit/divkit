package com.yandex.div.compose.actions

import com.yandex.div.model.DivActionSubmit

internal expect class SubmitActionHandler {
    fun handle(context: DivActionHandlingContext, action: DivActionSubmit)
}
