package com.yandex.div.compose.views.image

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.FixedScale
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.times
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.invalidateMeasurement
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import coil3.compose.AsyncImagePainter
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.images.ImageFilters
import com.yandex.div.compose.images.drawFilteredImage
import kotlin.math.abs
import kotlin.math.roundToInt

private const val ASPECT_RATIO_EPSILON = 0.0000001f

internal fun Modifier.imageContent(model: DivImageModel): Modifier = then(
    ImageContentElement(
        imagePainter = model.imagePainter,
        previewPainter = model.previewPainter,
        placeholderColor = model.placeholderColor,
        contentScale = model.contentScale,
        alignment = model.alignment,
        colorFilter = model.colorFilter,
        filters = model.filters,
        scaleToDensity = model.contentScale is FixedScale || model.wrapsWidth && model.wrapsHeight,
        adjustViewBounds = model.adjustViewBounds,
        wrapsWidth = model.wrapsWidth,
        wrapsHeight = model.wrapsHeight,
    )
)

private data class ImageContentElement(
    val imagePainter: Painter?,
    val previewPainter: Painter?,
    val placeholderColor: Color?,
    val contentScale: ContentScale,
    val alignment: Alignment,
    val colorFilter: ColorFilter?,
    val filters: ImageFilters,
    val scaleToDensity: Boolean,
    val adjustViewBounds: Boolean,
    val wrapsWidth: Boolean,
    val wrapsHeight: Boolean,
) : ModifierNodeElement<ImageContentNode>() {

    override fun create() = ImageContentNode(this)

    override fun update(node: ImageContentNode) {
        val previous = node.params
        node.params = this
        if (hasDifferentSizeProperties(previous)) {
            node.invalidateMeasurement()
        }
        node.invalidateDraw()
    }

    private fun hasDifferentSizeProperties(previous: ImageContentElement): Boolean {
        if (imagePainter !== previous.imagePainter) return true
        if (previewPainter !== previous.previewPainter) return true
        if ((placeholderColor != null) != (previous.placeholderColor != null)) return true
        if (scaleToDensity != previous.scaleToDensity) return true
        if (adjustViewBounds != previous.adjustViewBounds) return true
        if (wrapsWidth != previous.wrapsWidth) return true
        return wrapsHeight != previous.wrapsHeight
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "imageContent"
    }
}

private class ImageContentNode(
    var params: ImageContentElement,
) : Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    DrawModifierNode,
    LayoutModifierNode {
    private var reportedSize: IntSize? = null
    private val blurLayers = BlurLayers()

    // Drawing-only changes (alignment, scaling and tint) do not affect the resolved layout size.
    override val shouldAutoInvalidate = false

    override fun onDetach() {
        blurLayers.release(requireGraphicsContext())
    }

    override fun ContentDrawScope.draw() {
        val placeholderColor = params.placeholderColor
        val isLoaded = params.imagePainter.isLoaded() || params.previewPainter.isLoaded()
        if (placeholderColor != null && !isLoaded) drawRect(placeholderColor)
        if (params.imagePainter == null && params.previewPainter == null) {
            drawContent()
            return
        }
        val blurContext = if (params.filters.needsBlurLayer) requireGraphicsContext() else null
        // Keep clipping local to drawing, without introducing a layer or a semantics shape.
        clipRect {
            params.previewPainter?.let { drawPainter(it, blurLayers.preview(blurContext)) }
            params.imagePainter?.let { drawPainter(it, blurLayers.image(blurContext)) }
            this@draw.drawContent()
        }
    }

    private fun DrawScope.drawPainter(painter: Painter, blurLayer: GraphicsLayer?) {
        val intrinsicSize = painter.intrinsicSize
        val sourceWidth = if (intrinsicSize.isSpecified && intrinsicSize.width.isFinite()) {
            intrinsicSize.width
        } else {
            size.width
        }
        val sourceHeight = if (intrinsicSize.isSpecified && intrinsicSize.height.isFinite()) {
            intrinsicSize.height
        } else {
            size.height
        }
        val sourceSize = Size(sourceWidth, sourceHeight)
        val scaledSize = if (size.width != 0f && size.height != 0f) {
            sourceSize * params.contentScale.computeScaleFactor(sourceSize, size)
        } else {
            Size.Zero
        }
        val position = params.alignment.align(
            IntSize(scaledSize.width.roundToInt(), scaledSize.height.roundToInt()),
            IntSize(size.width.roundToInt(), size.height.roundToInt()),
            layoutDirection,
        )
        translate(position.x.toFloat(), position.y.toFloat()) {
            drawFilteredImage(params.filters, scaledSize, blurLayer) { imageSize ->
                with(painter) { draw(size = imageSize, colorFilter = params.colorFilter) }
            }
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val childConstraints = if (constraints.hasFixedWidth && constraints.hasFixedHeight) {
            constraints
        } else {
            val size = resolveSize(constraints)
            val fixedConstraints = Constraints.fitPrioritizingWidth(
                minWidth = size.width,
                maxWidth = size.width,
                minHeight = size.height,
                maxHeight = size.height,
            )
            if (fixedConstraints.maxWidth != size.width ||
                fixedConstraints.maxHeight != size.height
            ) {
                if (reportedSize != size) {
                    val reporter = currentValueOf(LocalComponent).reporter
                    reporter.reportWarning("Image intrinsic size exceeds Compose layout limits: $size")
                    reportedSize = size
                }
            } else {
                reportedSize = null
            }
            fixedConstraints
        }
        val placeable = measurable.measure(childConstraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeRelative(0, 0)
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(
        measurable: IntrinsicMeasurable,
        height: Int
    ) = intrinsicWidth(height)

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(
        measurable: IntrinsicMeasurable,
        height: Int
    ) = intrinsicWidth(height)

    override fun IntrinsicMeasureScope.minIntrinsicHeight(
        measurable: IntrinsicMeasurable,
        width: Int
    ) = intrinsicHeight(width)

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(
        measurable: IntrinsicMeasurable,
        width: Int
    ) = intrinsicHeight(width)

    private fun Density.intrinsicWidth(height: Int): Int = resolveSize(
        Constraints.fitPrioritizingHeight(
            minWidth = 0,
            maxWidth = Constraints.Infinity,
            minHeight = if (!params.wrapsHeight && height != Constraints.Infinity) height else 0,
            maxHeight = height,
        )
    ).width

    private fun Density.intrinsicHeight(width: Int): Int = resolveSize(
        Constraints.fitPrioritizingWidth(
            minWidth = if (!params.wrapsWidth && width != Constraints.Infinity) width else 0,
            maxWidth = width,
            minHeight = 0,
            maxHeight = Constraints.Infinity,
        )
    ).height

    private fun Density.resolveSize(constraints: Constraints): IntSize {
        val painterSize = params.imagePainter?.finiteIntrinsicSize()
            ?: params.previewPainter?.finiteIntrinsicSize()
        // ImageView treats a ColorDrawable placeholder as 1x1 px for adjustViewBounds.
        val intrinsicSize = painterSize
            ?: if (params.placeholderColor != null) Size(1f, 1f) else Size.Zero
        val scale = if (painterSize != null && params.scaleToDensity) density else 1f
        val intrinsicWidth = (intrinsicSize.width * scale)
            .roundToInt()
            .coerceIn(0, MAX_LAYOUT_SIZE)
        val intrinsicHeight = (intrinsicSize.height * scale)
            .roundToInt()
            .coerceIn(0, MAX_LAYOUT_SIZE)
        val width = constraints.constrainWidth(intrinsicWidth)
        val height = constraints.constrainHeight(intrinsicHeight)
        if (!params.adjustViewBounds || intrinsicWidth == 0 || intrinsicHeight == 0) {
            return IntSize(width, height)
        }

        val ratio = intrinsicWidth.toFloat() / intrinsicHeight
        return if (abs(width.toFloat() / height - ratio) > ASPECT_RATIO_EPSILON) {
            adjustToAspectRatio(constraints, width, height, ratio)
        } else {
            IntSize(width, height)
        }
    }
}

/**
 * Graphics layers that blur the preview and the image of one node. They are separate, because
 * the preview and the image can be drawn in one pass.
 */
private class BlurLayers {
    private var preview: GraphicsLayer? = null
    private var image: GraphicsLayer? = null

    fun preview(context: GraphicsContext?): GraphicsLayer? {
        if (context == null) return null
        return preview ?: context.createGraphicsLayer().also { preview = it }
    }

    fun image(context: GraphicsContext?): GraphicsLayer? {
        if (context == null) return null
        return image ?: context.createGraphicsLayer().also { image = it }
    }

    fun release(context: GraphicsContext) {
        preview?.let(context::releaseGraphicsLayer)
        image?.let(context::releaseGraphicsLayer)
        preview = null
        image = null
    }
}

private fun adjustToAspectRatio(
    constraints: Constraints,
    width: Int,
    height: Int,
    ratio: Float,
): IntSize {
    var adjustedWidth = width
    var adjustedHeight = height
    var widthAdjusted = false
    if (!constraints.hasFixedWidth) {
        val desiredWidth = (ratio * height).toInt()
        if (constraints.hasFixedHeight) {
            adjustedWidth = constraints.constrainWidth(desiredWidth)
        }
        if (desiredWidth <= adjustedWidth) {
            adjustedWidth = constraints.constrainWidth(desiredWidth)
            widthAdjusted = true
        }
    }
    if (!widthAdjusted && !constraints.hasFixedHeight) {
        val desiredHeight = (adjustedWidth / ratio).toInt()
        if (constraints.hasFixedWidth) {
            adjustedHeight = constraints.constrainHeight(desiredHeight)
        }
        if (desiredHeight <= adjustedHeight) {
            adjustedHeight = constraints.constrainHeight(desiredHeight)
        }
    }
    return IntSize(adjustedWidth, adjustedHeight)
}

private fun Painter?.isLoaded(): Boolean =
    (this as? AsyncImagePainter)?.state?.value is AsyncImagePainter.State.Success

private fun Painter.finiteIntrinsicSize(): Size? = intrinsicSize.takeIf {
    it.isSpecified && it.width.isFinite() && it.height.isFinite()
}
