package com.yandex.div.compose.extensions.shine

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ShineAnimationTest {

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun `frame gap starts a single cycle`() = runTest {
        val frames = ArrayDeque(listOf(0L, 16L, 516L))
        val clock = object : MonotonicFrameClock {
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                val frameMillis = frames.removeFirstOrNull() ?: awaitCancellation()
                return onFrame(frameMillis * 1_000_000)
            }
        }
        val config = ShineConfig(
            isEnabled = true,
            colorStops = emptyList(),
            angle = 0.0,
            durationMillis = 50,
            repeatDelayMillis = 50,
            startDelayMillis = 0,
            cycleCount = 0,
        )
        var startedCycles = 0

        val job = launch(clock) {
            config.animate(mutableStateOf(false), { startedCycles++ }) {}
        }
        advanceUntilIdle()
        job.cancel()

        assertEquals(2, startedCycles)
    }
}
