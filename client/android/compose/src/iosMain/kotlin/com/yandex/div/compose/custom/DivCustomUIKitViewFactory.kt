package com.yandex.div.compose.custom

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.viewinterop.remeasureRequester
import androidx.compose.ui.viewinterop.rememberUIKitInteropRemeasureRequester
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGFLOAT_MAX
import platform.CoreGraphics.CGSizeMake
import platform.UIKit.UILayoutFittingCompressedSize
import platform.UIKit.UIView

/**
 * Abstract [DivCustomViewFactory] that wraps a UIKit [UIView]
 * with [androidx.compose.ui.viewinterop.UIKitView].
 *
 * Subclasses provide [createView] / [bindView] callbacks and optionally override [release]
 * to clean up resources when the view leaves the composition.
 *
 * A `wrap_content` size is the Auto Layout fitting size of the view (its `intrinsicContentSize`
 * and constraints). A view that has no such size is asked for `sizeThatFits`.
 */
public abstract class DivCustomUIKitViewFactory : DivCustomViewFactory {

    public abstract fun createView(environment: DivCustomEnvironment): UIView

    public open fun bindView(view: UIView, environment: DivCustomEnvironment): Unit = Unit

    public open fun release(view: UIView): Unit = Unit

    @OptIn(ExperimentalComposeUiApi::class)
    @Composable
    final override fun Content(modifier: Modifier, environment: DivCustomEnvironment) {
        key(environment.data.customType) {
            val viewReference = remember { ViewReference() }
            val remeasureRequester = rememberUIKitInteropRemeasureRequester()
            UIKitView(
                factory = { createView(environment).also { viewReference.view = it } },
                modifier = modifier
                    .sizeThatFitsFallback(viewReference)
                    .remeasureRequester(remeasureRequester),
                update = {
                    bindView(it, environment)
                    // UIKit does not tell Compose that binding has changed the size of the view.
                    remeasureRequester.requestRemeasure()
                },
                onRelease = {
                    viewReference.view = null
                    release(it)
                },
                properties = interopProperties,
            )
        }
    }
}

/**
 * Compose sees a touch on the view first and keeps it only if a scrollable consumes the movement,
 * so a `div-gallery` scrolls when dragged by the view; every other touch goes to the view.
 */
private val interopProperties = UIKitInteropProperties(
    interactionMode = UIKitInteropInteractionMode.Cooperative(),
)

private class ViewReference {
    var view: UIView? = null
}

private fun Modifier.sizeThatFitsFallback(viewReference: ViewReference) =
    layout { measurable, constraints ->
        val view = viewReference.view
        val placeable = measurable.measure(
            if (view == null) constraints else resolveConstraints(view, constraints)
        )
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

/**
 * Returns the constraints to measure the interop view with. `UIKitView` measures with Auto Layout
 * only, which gives an empty size to a view sized by `sizeThatFits`. Such a view gets constraints
 * fixed to the size it reports.
 */
@OptIn(ExperimentalForeignApi::class)
internal fun Density.resolveConstraints(view: UIView, constraints: Constraints): Constraints {
    val wrapsWidth = !constraints.hasFixedWidth
    val wrapsHeight = !constraints.hasFixedHeight
    if (!wrapsWidth && !wrapsHeight) return constraints

    val hasAutoLayoutSize = view
        .systemLayoutSizeFittingSize(UILayoutFittingCompressedSize.readValue())
        .useContents { (!wrapsWidth || width > 0.0) && (!wrapsHeight || height > 0.0) }
    if (hasAutoLayoutSize) return constraints

    val availableSize = CGSizeMake(
        width = toPoints(constraints.maxWidth),
        height = toPoints(constraints.maxHeight),
    )
    return view.sizeThatFits(availableSize).useContents {
        val fixedWidth = toPixels(width, constraints.minWidth, constraints.maxWidth)
        val fixedHeight = toPixels(height, constraints.minHeight, constraints.maxHeight)
        // Unlike `Constraints.fixed`, limits a size that constraints cannot hold.
        Constraints.fitPrioritizingWidth(
            minWidth = fixedWidth,
            maxWidth = fixedWidth,
            minHeight = fixedHeight,
            maxHeight = fixedHeight,
        )
    }
}

private fun Density.toPoints(pixels: Int) =
    if (pixels == Constraints.Infinity) CGFLOAT_MAX else pixels.toDp().value.toDouble()

private fun Density.toPixels(points: Double, min: Int, max: Int): Int {
    val pixels = points.dp.roundToPx().coerceIn(min, max)
    // A view that takes all the available space has no size of its own in an unbounded axis.
    return if (pixels == Constraints.Infinity) min else pixels
}
