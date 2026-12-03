package com.yandex.div.compose.actions

import com.yandex.div.compose.di.DivViewScope
import com.yandex.div.compose.focus.FocusBindingStorage
import com.yandex.div2.DivActionFocusElement
import dev.zacsweers.metro.Inject

@DivViewScope
@Inject
internal class FocusElementActionHandler(
    private val bindingStorage: FocusBindingStorage,
) {
    fun handle(context: DivActionHandlingContext, action: DivActionFocusElement, scopeId: String?) {
        val id = action.elementId.evaluate(context.expressionResolver)
        val target = context.findInScope(id, scopeId, unscoped = { bindingStorage.findTarget(id) }) {
            bindingStorage.getTarget(id, owner = it.div.value())
        }
        target?.focusRequester?.requestFocus()
    }
}
