package com.yandex.div.compose.actions

import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.timers.TimerStorage
import com.yandex.div.model.DivActionTimer
import dev.zacsweers.metro.Inject

@Inject
internal class TimerActionHandler(
    private val reporter: DivReporter,
    private val timerStorage: TimerStorage
) {

    fun handle(id: String, action: String) {
        when (DivActionTimer.Action.fromString(action)) {
            DivActionTimer.Action.START -> timerStorage.start(id)
            DivActionTimer.Action.STOP -> timerStorage.stop(id)
            DivActionTimer.Action.PAUSE -> timerStorage.pause(id)
            DivActionTimer.Action.RESUME -> timerStorage.resume(id)
            DivActionTimer.Action.CANCEL -> timerStorage.cancel(id)
            DivActionTimer.Action.RESET -> timerStorage.reset(id)
            null -> reporter.reportError("Invalid timer action: $action")
        }
    }
}
