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
        val target = bindingStorage.findTarget(context, id, scopeId) ?: return
        // An `on_focus` action may set another cursor position, so the cursor is moved before the focus.
        if (target is FocusBindingStorage.InputTarget) target.text.moveCursorToEnd()
        target.focusRequester.requestFocus()
    }
}
