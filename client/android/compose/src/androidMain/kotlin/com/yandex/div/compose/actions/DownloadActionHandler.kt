package com.yandex.div.compose.actions

import com.yandex.div.compose.patch.PatchDownloader
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivActionDownload
import com.yandex.div.model.DivDownloadCallbacks
import com.yandex.div.runtime.action.DivUntypedAction
import com.yandex.div.runtime.expression.evaluate
import dev.zacsweers.metro.Inject

@Inject
internal actual class DownloadActionHandler(
    private val actionHandler: Lazy<DivActionHandler>,
    private val patchDownloader: PatchDownloader,
) {

    actual fun handle(
        context: DivActionHandlingContext,
        action: DivActionDownload,
    ) {
        download(
            context = context,
            url = action.url.evaluate(context.originExpressionResolver).toString(),
            onSuccessActions = action.onSuccessActions,
            onFailActions = action.onFailActions,
        )
    }

    actual fun handle(
        context: DivActionHandlingContext,
        action: DivUntypedAction.Download,
        callbacks: DivDownloadCallbacks?,
    ) {
        download(
            context = context,
            url = action.url,
            onSuccessActions = callbacks?.onSuccessActions,
            onFailActions = callbacks?.onFailActions,
        )
    }

    private fun download(
        context: DivActionHandlingContext,
        url: String,
        onSuccessActions: List<DivAction>?,
        onFailActions: List<DivAction>?,
    ) {
        patchDownloader.download(
            url,
            onSuccess = {
                actionHandler.value.handle(
                    context = context,
                    actions = onSuccessActions.orEmpty(),
                    source = DivActionSource.PATCH,
                )
            },
            onFail = {
                actionHandler.value.handle(
                    context = context,
                    actions = onFailActions.orEmpty(),
                    source = DivActionSource.PATCH,
                )
            }
        )
    }
}
