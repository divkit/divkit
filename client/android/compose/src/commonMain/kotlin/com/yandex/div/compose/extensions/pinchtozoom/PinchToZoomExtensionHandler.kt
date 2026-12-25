package com.yandex.div.compose.extensions.pinchtozoom

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.roundToIntSize
import com.yandex.div.compose.extensions.DivExtensionEnvironment
import com.yandex.div.compose.extensions.DivExtensionHandler
import com.yandex.div.model.Div

/**
 * A [DivExtensionHandler] that adds pinch-to-zoom gesture support to `image` elements.
 */
public class PinchToZoomExtensionHandler(
    private val configuration: PinchToZoomConfiguration = PinchToZoomConfiguration()
) : DivExtensionHandler {

    @Composable
    override fun Content(
        modifier: Modifier,
        environment: DivExtensionEnvironment,
        content: @Composable (Modifier) -> Unit
    ) {
        if (environment.data !is Div.Image) {
            environment.reportError("Extension pinch-to-zoom can be applied for images only.")
            content(modifier)
            return
        }

        val gesture = remember { PinchToZoomGesture() }
        var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
        val dimColor by rememberUpdatedState(configuration.dimColor)
        val animationsEnabled = rememberUpdatedState(environment.animationsEnabled)

        content(
            Modifier
                .drawWithContent {
                    if (gesture.sourceVisible) drawContent()
                }
                .then(modifier)
                .onGloballyPositioned { coordinates = it }
                .trackPinch(gesture) { centroid ->
                    val source = coordinates ?: return@trackPinch null
                    if (!source.isAttached) return@trackPinch null
                    val bounds = source.boundsInWindow(clipBounds = false)
                    if (!canMeasureZoom(bounds)) return@trackPinch null
                    PinchToZoomState(
                        bounds = bounds,
                        pivot = source.localToWindow(centroid) - bounds.topLeft,
                        dimColor = dimColor,
                        animationsEnabled = animationsEnabled.value,
                    )
                }
        )
        ZoomHost(gesture, animationsEnabled, content)
    }
}

internal fun Modifier.trackPinch(
    gesture: PinchToZoomGesture,
    start: AwaitPointerEventScope.(Offset) -> PinchToZoomState?,
): Modifier = pointerInput(gesture) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        val center = awaitPinch() ?: return@awaitEachGesture
        gesture.state = start(center) ?: return@awaitEachGesture
        currentEvent.changes.forEach { it.consume() }
        try {
            do {
                val event = awaitPointerEvent()
                gesture.update(event.calculateZoom(), event.calculatePan())
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        } finally {
            gesture.finish()
        }
    }
}

private fun canMeasureZoom(bounds: Rect): Boolean {
    if (bounds.isEmpty || !bounds.isFinite) return false

    val (width, height) = bounds.size.roundToIntSize()
    val fitted = Constraints.fitPrioritizingWidth(width, width, height, height)
    return fitted.minWidth == width && fitted.minHeight == height
}

private suspend fun AwaitPointerEventScope.awaitPinch(): Offset? {
    var event = currentEvent
    while (true) {
        val count = event.changes.count { it.pressed }
        if (count == 0) return null
        if (count >= 2) {
            // calculateCentroid excludes a finger on its first down event.
            val sum = event.changes.fold(Offset.Zero) { sum, change ->
                if (change.pressed) sum + change.position else sum
            }
            return sum / count.toFloat()
        }
        event = awaitPointerEvent()
    }
}
