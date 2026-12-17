package com.yandex.div.compose.actions

import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.compose.focus.FocusBindingStorage
import com.yandex.div.model.DivActionFocusElement
import com.yandex.div.runtime.expression.evaluate
import dev.zacsweers.metro.Inject

@DivViewScope
@Inject
internal class FocusElementActionHandler(
    private val bindingStorage: FocusBindingStorage,
) {
    fun handle(context: DivActionHandlingContext, action: DivActionFocusElement, scopeId: String?) {
        val id = action.elementId.evaluate(context.expressionResolver)
        bindingStorage.findTarget(context, id, scopeId)?.focusRequester?.requestFocus()
    }
}
