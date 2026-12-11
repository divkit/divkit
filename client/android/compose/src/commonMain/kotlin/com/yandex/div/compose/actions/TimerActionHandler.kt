package com.yandex.div.compose.actions

import com.yandex.div.compose.DivReporter
import com.yandex.div.model.DivActionTimer
import dev.zacsweers.metro.Inject

@Inject
internal class TimerActionHandler(
    private val reporter: DivReporter,
    private val timerCommandExecutor: TimerCommandExecutor
) {

    fun handle(id: String, action: String) {
        when (DivActionTimer.Action.fromString(action)) {
            DivActionTimer.Action.START -> timerCommandExecutor.start(id)
            DivActionTimer.Action.STOP -> timerCommandExecutor.stop(id)
            DivActionTimer.Action.PAUSE -> timerCommandExecutor.pause(id)
            DivActionTimer.Action.RESUME -> timerCommandExecutor.resume(id)
            DivActionTimer.Action.CANCEL -> timerCommandExecutor.cancel(id)
            DivActionTimer.Action.RESET -> timerCommandExecutor.reset(id)
            null -> reporter.reportError("Invalid timer action: $action")
        }
    }
}

internal interface TimerCommandExecutor {
    fun start(id: String)
    fun stop(id: String)
    fun pause(id: String)
    fun resume(id: String)
    fun cancel(id: String)
    fun reset(id: String)
}
