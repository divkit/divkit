package com.yandex.div.compose.views.background

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize
import com.yandex.div.compose.expressions.observedFloatValue
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.images.ImageRequestParams
import com.yandex.div.compose.images.drawFilteredImage
import com.yandex.div.compose.images.observedContentScale
import com.yandex.div.compose.images.rememberImageRequest
import com.yandex.div.compose.images.rememberNetworkRestoringImagePainter
import com.yandex.div.compose.images.transformations.observedFallbackTransformations
import com.yandex.div.compose.images.transformations.observedImageFilters
import com.yandex.div.compose.utils.observedAlignment
import com.yandex.div.compose.utils.toAndroidUri
import com.yandex.div.model.DivImageBackground
import kotlin.math.roundToInt

@Composable
internal fun Modifier.imageBackground(data: DivImageBackground): Modifier {
    val imageAlpha = data.alpha.observedFloatValue()
    val contentScale = data.scale.observedContentScale()

    val alignment = observedAlignment(
        data.contentAlignmentHorizontal,
        data.contentAlignmentVertical
    )

    val filters = data.filters.observedImageFilters()
    val blurLayer = if (filters.needsBlurLayer) rememberGraphicsLayer() else null
    val painter = rememberNetworkRestoringImagePainter(
        model = rememberImageRequest(
            ImageRequestParams(
                data = data.imageUrl.observedValue().toAndroidUri(),
                transformations = filters.observedFallbackTransformations()
            )
        )
    )

    return drawBehind {
        val srcSize = painter.intrinsicSize
        if (!srcSize.isSpecified || srcSize == Size.Zero) return@drawBehind

        clipRect {
            val scaleFactor = contentScale.computeScaleFactor(srcSize, size)
            val scaledWidth = srcSize.width * scaleFactor.scaleX
            val scaledHeight = srcSize.height * scaleFactor.scaleY

            val alignedOffset = alignment.align(
                IntSize(scaledWidth.roundToInt(), scaledHeight.roundToInt()),
                IntSize(size.width.roundToInt(), size.height.roundToInt()),
                layoutDirection
            )

            translate(alignedOffset.x.toFloat(), alignedOffset.y.toFloat()) {
                val scaledSize = Size(scaledWidth, scaledHeight)
                drawFilteredImage(filters, scaledSize, blurLayer) { imageSize ->
                    with(painter) { draw(size = imageSize, alpha = imageAlpha) }
                }
            }
        }
    }
}
