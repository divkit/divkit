package com.yandex.div.core.actions

import com.yandex.div.core.view2.Div2View
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div.model.DivActionTimer
import com.yandex.div2.DivActionTyped
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class DivActionTypedTimerHandler @Inject constructor()
    : DivActionTypedHandler {
    override fun handleAction(
        scopeId: String?,
        action: DivActionTyped,
        view: Div2View,
        resolver: ExpressionResolver
    ): Boolean = when(action) {
        is DivActionTyped.Timer -> {
            val id = action.value.id.evaluate(resolver)
            val command = DivActionTimer.Action.valueOf(action.value.action.evaluate(resolver).name)
            view.applyTimerCommand(id, DivActionTimer.Action.toString(command))
            true
        }
        else -> false
    }
}
