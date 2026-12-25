package com.yandex.div.compose.extensions.pinchtozoom

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.roundToIntSize
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.yandex.div.compose.utils.PlatformPopup
import com.yandex.div.compose.views.modifiers.fixedSizeWithAlignment

private const val RETURN_ANIMATION_DURATION = 200

@Composable
internal fun ZoomHost(
    gesture: PinchToZoomGesture,
    animationsEnabled: State<Boolean>,
    content: @Composable (Modifier) -> Unit,
) {
    val zoom = animatedZoomState(gesture) ?: return

    PlatformPopup(positionProvider = WindowPositionProvider, properties = zoomPopupProperties) {
        DisposableEffect(gesture) {
            onDispose(gesture::onPopupDisposed)
        }
        // The popup window can have a different density from the source composition.
        val density = LocalDensity.current
        val size = zoom.bounds.size.roundToIntSize()
        val width = with(density) { size.width.toDp() }
        val height = with(density) { size.height.toDp() }
        val zoomProgress = (zoom.scale - 1f).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(zoom.dimColor.copy(alpha = zoom.dimColor.alpha * zoomProgress))
                .onPlaced { gesture.onPopupReady() }
                // During the return the popup receives new touches instead of the source.
                .trackPinch(gesture) { center ->
                    val previous = gesture.state ?: return@trackPinch null
                    if (!previous.isFinishing) return@trackPinch null
                    val bounds = previous.bounds
                    if (currentEvent.changes.any { it.pressed && it.position !in bounds }) {
                        return@trackPinch null
                    }
                    PinchToZoomState(
                        bounds = bounds,
                        pivot = center - bounds.topLeft,
                        dimColor = previous.dimColor,
                        animationsEnabled = animationsEnabled.value,
                    )
                },
            contentAlignment = AbsoluteAlignment.TopLeft,
        ) {
            Box(
                Modifier
                    .fixedSizeWithAlignment(width, height, AbsoluteAlignment.TopLeft)
                    .graphicsLayer {
                        translationX = zoom.bounds.left + zoom.translation.x * zoomProgress
                        translationY = zoom.bounds.top + zoom.translation.y * zoomProgress
                        scaleX = zoom.scale
                        scaleY = zoom.scale
                        transformOrigin = TransformOrigin(
                            pivotFractionX = (zoom.pivot.x / zoom.bounds.width).coerceIn(0f, 1f),
                            pivotFractionY = (zoom.pivot.y / zoom.bounds.height).coerceIn(0f, 1f)
                        )
                    }
            ) {
                content(Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun animatedZoomState(gesture: PinchToZoomGesture): PinchToZoomState? {
    val current = gesture.state ?: return null
    if (!current.isFinishing) return current

    var progress by remember(current.gestureId) { mutableFloatStateOf(0f) }
    LaunchedEffect(current.gestureId) {
        animate(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = tween(RETURN_ANIMATION_DURATION, easing = FastOutSlowInEasing),
        ) { value, _ -> progress = value }
        if (gesture.state === current) gesture.state = null
    }
    return current.returning(progress)
}

private val zoomPopupProperties = PopupProperties(
    focusable = false,
    dismissOnBackPress = false,
    dismissOnClickOutside = false,
    clippingEnabled = false,
)

private object WindowPositionProvider : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset = IntOffset.Zero
}
