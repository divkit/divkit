@file:OptIn(ExperimentalCoroutinesApi::class)

package com.yandex.div.compose.screenshot

import com.yandex.div.compose.internal.DivDebugConfiguration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher

/**
 * Test coroutines, clock and image tracking of one snapshot test scenario.
 */
internal class ScreenshotTestEnvironment {
    private val dispatcher = UnconfinedTestDispatcher()

    val painterTracker = ImagePainterTracker()
    val testScope = TestScope(dispatcher)

    val debugConfiguration = DivDebugConfiguration(
        coroutineScope = testScope,
        imagePainterStateListener = painterTracker::onStateChanged,
        ioDispatcher = dispatcher,
        timeSource = testScope.testScheduler.timeSource,
    )
}
