package com.yandex.div.compose.actions

import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.timers.TimerStorage
import com.yandex.div.internal.actions.DivUntypedAction
import com.yandex.div.model.DivActionTimer
import dev.zacsweers.metro.Inject

@Inject
internal class TimerActionHandler(
    private val reporter: DivReporter,
    private val timerStorage: TimerStorage
) {

    fun handle(context: DivActionHandlingContext, action: com.yandex.div2.DivActionTimer) {
        val resolver = context.expressionResolver
        val id = action.id.evaluate(resolver)
        val command = DivActionTimer.Action.valueOf(action.action.evaluate(resolver).name)
        execute(id, action = command)
    }

    fun handle(action: DivUntypedAction.Timer) {
        val typedAction = DivActionTimer.Action.fromString(action.action)
        if (typedAction == null) {
            reporter.reportError("Invalid timer action: ${action.action}")
        } else {
            execute(id = action.id, action = typedAction)
        }
    }

    private fun execute(id: String, action: DivActionTimer.Action) {
        when (action) {
            DivActionTimer.Action.START -> timerStorage.start(id)
            DivActionTimer.Action.STOP -> timerStorage.stop(id)
            DivActionTimer.Action.PAUSE -> timerStorage.pause(id)
            DivActionTimer.Action.RESUME -> timerStorage.resume(id)
            DivActionTimer.Action.CANCEL -> timerStorage.cancel(id)
            DivActionTimer.Action.RESET -> timerStorage.reset(id)
        }
    }
}
