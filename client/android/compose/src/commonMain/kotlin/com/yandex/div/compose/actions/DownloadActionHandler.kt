package com.yandex.div.compose.actions

import com.yandex.div.model.DivActionDownload
import com.yandex.div.model.DivDownloadCallbacks
import com.yandex.div.runtime.action.DivUntypedAction

internal expect class DownloadActionHandler {
    fun handle(context: DivActionHandlingContext, action: DivActionDownload)

    fun handle(
        context: DivActionHandlingContext,
        action: DivUntypedAction.Download,
        callbacks: DivDownloadCallbacks?,
    )
}
