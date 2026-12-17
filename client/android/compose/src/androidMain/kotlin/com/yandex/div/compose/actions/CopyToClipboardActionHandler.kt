package com.yandex.div.compose.actions

import com.yandex.div.compose.system.ClipboardManager
import com.yandex.div.compose.utils.toAndroidUri
import com.yandex.div.model.DivActionCopyToClipboard
import com.yandex.div.model.DivActionCopyToClipboardContent
import com.yandex.div.runtime.expression.evaluate
import dev.zacsweers.metro.Inject

@Inject
internal class CopyToClipboardActionHandler(
    private val clipboardManager: ClipboardManager,
) {

    fun handle(context: DivActionHandlingContext, action: DivActionCopyToClipboard) {
        val expressionResolver = context.expressionResolver
        when (val content = action.content) {
            is DivActionCopyToClipboardContent.ContentTextCase ->
                clipboardManager.putText(content.value.value.evaluate(expressionResolver))

            is DivActionCopyToClipboardContent.ContentUrlCase -> {
                clipboardManager.putUri(content.value.value.evaluate(expressionResolver).toAndroidUri())
            }
        }
    }
}
