package com.yandex.divkit.benchmark

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Choreographer
import android.view.FrameMetrics
import android.view.MotionEvent
import android.view.View
import android.view.Window
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.yandex.divkit.benchmark.perf.PerfMetricReporter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.ceil

private const val SCROLL_TIMEOUT_MS = 30_000L
private const val DRAG_COUNT = 8
private const val STEPS_PER_DRAG = 36
private const val DRAG_START = 0.85f
private const val DRAG_END = 0.15f
private const val MIN_SCROLL_FRACTION = 0.4f
private const val MIN_FRAME_COUNT = 120
private const val PERCENT_SCALE = 100
private const val BASIS_POINTS_SCALE = 10_000L
private val frameTimePercentiles = listOf(50, 95, 99)

internal class ScrollBenchmark : NestedScrollConnection {
    private val viewport = CompletableDeferred<Rect>()
    private var distance = 0f

    val modifier = Modifier.nestedScroll(this).onGloballyPositioned {
        val bounds = it.boundsInWindow()
        if (!bounds.isEmpty) viewport.complete(bounds)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        distance -= consumed.y
        return Offset.Zero
    }

    suspend fun run(window: Window) = withTimeout(SCROLL_TIMEOUT_MS) {
        val bounds = viewport.await()
        val view = window.decorView
        val frames = ScrollFrames()
        var travelled = 0f
        window.addOnFrameMetricsAvailableListener(frames, Handler(Looper.getMainLooper()))
        try {
            frames.start = awaitFrame()
            repeat(DRAG_COUNT) {
                val before = distance
                drag(view, bounds)
                val consumed = distance - before
                check(consumed > bounds.height * MIN_SCROLL_FRACTION) {
                    "Scroll stalled on drag $it: $consumed px of ${bounds.height} px"
                }
                travelled += consumed
            }
            frames.end = awaitFrame()
            // Force a later frame so the asynchronous listener drains the measured interval.
            view.invalidate()
            frames.drained.await()
        } finally {
            window.removeOnFrameMetricsAvailableListener(frames)
        }
        frames.report(travelled / bounds.height)
    }

    private suspend fun drag(view: View, bounds: Rect) {
        val down = SystemClock.uptimeMillis()

        fun dispatch(action: Int, fraction: Float) {
            val y = bounds.top + bounds.height * fraction
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, bounds.center.x, y, 0)
            try {
                view.dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
        }

        dispatch(MotionEvent.ACTION_DOWN, DRAG_START)
        try {
            for (step in 1..STEPS_PER_DRAG) {
                awaitFrame()
                dispatch(MotionEvent.ACTION_MOVE, DRAG_START - (DRAG_START - DRAG_END) * step / STEPS_PER_DRAG)
            }
        } finally {
            // End without a velocity-dependent fling between drags.
            dispatch(MotionEvent.ACTION_CANCEL, DRAG_END)
        }
    }
}

private suspend fun awaitFrame(): Long = suspendCancellableCoroutine { continuation ->
    val choreographer = Choreographer.getInstance()
    val callback = Choreographer.FrameCallback { continuation.resume(it) }
    continuation.invokeOnCancellation { choreographer.removeFrameCallback(callback) }
    choreographer.postFrameCallback(callback)
}

private class ScrollFrames : Window.OnFrameMetricsAvailableListener {
    var start = Long.MAX_VALUE
    var end = Long.MAX_VALUE
    val drained = CompletableDeferred<Unit>()
    private val durations = mutableListOf<Long>()
    private var droppedReports = 0
    private var deadlines = 0
    private var late = 0

    override fun onFrameMetricsAvailable(window: Window, metrics: FrameMetrics, dropped: Int) {
        val vsync = metrics.getMetric(FrameMetrics.VSYNC_TIMESTAMP)
        if (vsync < start || drained.isCompleted) return

        // The first callback after the interval can report losses from its tail.
        droppedReports += dropped
        if (vsync >= end) {
            drained.complete(Unit)
            return
        }
        val duration = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
        if (duration <= 0) return
        durations.add(duration)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val deadline = metrics.getMetric(FrameMetrics.DEADLINE)
            if (deadline > 0) {
                deadlines++
                if (duration > deadline) late++
            }
        }
    }

    fun report(screens: Float) {
        check(droppedReports == 0) { "Incomplete scroll sample: $droppedReports frame reports dropped" }
        check(durations.size >= MIN_FRAME_COUNT) { "Only ${durations.size} scroll frames" }
        durations.sort()
        for (percentile in frameTimePercentiles) {
            val rank = ceil(durations.size.toDouble() * percentile / PERCENT_SCALE).toInt()
            PerfMetricReporter.reportTimeMetric(
                "DivCompose.Scroll.FrameTime.P$percentile",
                TimeUnit.MICROSECONDS,
                TimeUnit.NANOSECONDS.toMicros(durations[rank - 1])
            )
        }
        PerfMetricReporter.reportCountMetric("DivCompose.Scroll.TotalFrames", durations.size.toLong())
        PerfMetricReporter.reportCountMetric("DivCompose.Scroll.ViewportsX100", (screens * PERCENT_SCALE).toLong())
        if (deadlines > 0) {
            val lateBasisPoints = late * BASIS_POINTS_SCALE / deadlines
            PerfMetricReporter.reportCountMetric("DivCompose.Scroll.LateBasisPoints", lateBasisPoints)
        }
    }
}
