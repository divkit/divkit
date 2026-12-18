package com.yandex.div.compose.images

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.yandex.div.model.DivBlur
import com.yandex.div.model.DivFilter
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Filters of a DivKit image that are applied while the image is drawn.
 */
@Immutable
internal data class ImageFilters(
    val blurRadius: Dp = 0.dp,
    val mirror: Boolean = false,
) {

    /**
     * Whether drawing with these filters requires a graphics layer for the blur.
     */
    val needsBlurLayer: Boolean
        get() = blurRadius > 0.dp && isBlurEffectSupported()

    companion object {
        val None = ImageFilters()
    }
}

/**
 * Combines the DivKit filters of an image into the filters applied while the image is drawn.
 * [blurRadius] returns the radius of a blur in dp.
 *
 * Several blurs are combined into one with the radius of the root of the sum of their squared
 * radii, and each `rtl_mirror` flips the image again when [isRtl].
 */
internal inline fun List<DivFilter>?.toImageFilters(
    isRtl: Boolean,
    blurRadius: (DivBlur) -> Int,
): ImageFilters {
    if (isNullOrEmpty()) {
        return ImageFilters.None
    }

    var squaredBlurRadius = 0f
    var mirror = false
    forEach { filter ->
        when (filter) {
            is DivFilter.Blur -> {
                val radius = blurRadius(filter.value).toFloat()
                squaredBlurRadius += radius * radius
            }

            is DivFilter.RtlMirror -> mirror = mirror != isRtl
        }
    }
    return ImageFilters(blurRadius = sqrt(squaredBlurRadius).dp, mirror = mirror)
}

/**
 * Returns whether the platform can blur a graphics layer. Android supports it since API 31.
 */
internal fun isBlurEffectSupported(): Boolean = BlurEffect(1f, 1f).isSupported()

/**
 * Draws an image of [imageSize] with [filters] applied. [drawImage] draws the image into
 * the size it receives.
 *
 * The blur is applied to the image recorded into [blurLayer], which must not be shared with
 * another image. The layer has the pixel size of the image and is clipped to it, and the pixels
 * outside take the color of the nearest edge pixel ([TileMode.Clamp]), so the image keeps sharp
 * and opaque edges. Without a layer the image is drawn without the blur.
 */
internal fun DrawScope.drawFilteredImage(
    filters: ImageFilters,
    imageSize: Size,
    blurLayer: GraphicsLayer?,
    drawImage: DrawScope.(size: Size) -> Unit,
) {
    val layerSize = IntSize(imageSize.width.roundToInt(), imageSize.height.roundToInt())
    val radius = filters.blurRadius.toPx() / BLUR_RADIUS_DIVIDER
    val hasPixels = layerSize.width > 0 && layerSize.height > 0
    if (blurLayer == null || radius <= 0f || !hasPixels) {
        drawMirroredImage(filters.mirror, imageSize, drawImage)
        return
    }

    blurLayer.record(layerSize) { drawMirroredImage(filters.mirror, size, drawImage) }
    blurLayer.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
    blurLayer.clip = true
    drawLayer(blurLayer)
}

private fun DrawScope.drawMirroredImage(
    mirror: Boolean,
    imageSize: Size,
    drawImage: DrawScope.(size: Size) -> Unit,
) {
    if (mirror) {
        val pivot = Offset(imageSize.width / 2f, imageSize.height / 2f)
        scale(scaleX = -1f, scaleY = 1f, pivot = pivot) { drawImage(imageSize) }
    } else {
        drawImage(imageSize)
    }
}

/**
 * The blur effect of a graphics layer is stronger than the RenderScript blur of the same radius.
 * The radius is lowered by the factor the View renderer uses for the same purpose.
 */
private const val BLUR_RADIUS_DIVIDER = 1.5f
