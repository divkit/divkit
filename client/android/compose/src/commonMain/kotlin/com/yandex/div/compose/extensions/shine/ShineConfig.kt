package com.yandex.div.compose.extensions.shine

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min

@Immutable
internal data class ShineConfig(
    val isEnabled: Boolean,
    val colorStops: List<Pair<Float, Color>>,
    val angle: Double,
    val durationMillis: Long,
    val repeatDelayMillis: Long,
    val startDelayMillis: Long,
    val cycleCount: Long,
) {
    val endValue: Float = 1f + (repeatDelayMillis / durationMillis).toFloat()
}

internal suspend fun ShineConfig.animate(
    paused: State<Boolean>,
    onCycleStart: () -> Unit,
    onProgress: (Float) -> Unit,
) {
    val durationScale = currentCoroutineContext()[MotionDurationScale]
    var playedMillis = 0.0
    var previousFrameMillis = -1L
    var startedCycles = 0L
    var time = -startDelayMillis
    while (!isFinishedAt(time)) {
        val frameMillis = withFrameMillis { it }
        val scale = durationScale?.scaleFactor ?: 1f
        if (scale <= 0f) {
            onProgress(0f)
            return
        }
        if (paused.value) {
            previousFrameMillis = -1L
            snapshotFlow { paused.value }.first { !it }
        } else {
            if (previousFrameMillis >= 0) {
                playedMillis += (frameMillis - previousFrameMillis) / scale
            }
            previousFrameMillis = frameMillis
            time = playedMillis.toLong() - startDelayMillis
            val cycles = startedCyclesAt(time)
            if (cycles > startedCycles) onCycleStart()
            startedCycles = cycles
            onProgress(progressAt(time))
        }
    }
}

private val ShineConfig.cycleMillis: Long
    get() = durationMillis + repeatDelayMillis

private fun ShineConfig.isFinishedAt(time: Long): Boolean {
    return cycleCount > 0 && time >= cycleCount * cycleMillis
}

private fun ShineConfig.startedCyclesAt(time: Long): Long {
    if (time < 0) return 0
    val cycles = time / cycleMillis + 1
    return if (cycleCount > 0) min(cycles, cycleCount) else cycles
}

private fun ShineConfig.progressAt(time: Long): Float {
    return when {
        time < 0 -> 0f
        isFinishedAt(time) -> endValue
        else -> accelerateDecelerate((time % cycleMillis).toFloat() / cycleMillis) * endValue
    }
}

private fun accelerateDecelerate(fraction: Float): Float {
    return ((1 - cos(fraction * PI)) / 2).toFloat()
}
