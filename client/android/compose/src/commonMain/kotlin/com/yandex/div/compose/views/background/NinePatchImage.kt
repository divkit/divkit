package com.yandex.div.compose.views.background

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntRect
import coil3.BitmapImage
import kotlin.math.roundToInt

internal class NinePatchImage(image: BitmapImage, insets: NinePatchInsets) {
    private val stretch = insets.stretchBounds(image.width, image.height)

    private val xs = intArrayOf(0, stretch.left, stretch.right, image.width)
    private val ys = intArrayOf(0, stretch.top, stretch.bottom, image.height)
    private val dstX = FloatArray(xs.size)
    private val dstY = FloatArray(ys.size)

    private val patches = buildList {
        for (row in 0 until ys.lastIndex) {
            for (col in 0 until xs.lastIndex) {
                val rect = IntRect(xs[col], ys[row], xs[col + 1], ys[row + 1])
                if (!rect.isEmpty) add(Patch(row, col, image.crop(rect)))
            }
        }
    }

    private val paint = Paint().apply {
        isAntiAlias = false
        filterQuality = FilterQuality.Low
    }

    fun draw(scope: DrawScope, densityScale: Float) = with(scope) {
        xs.updateNinePatchDestination(dstX, size.width.roundToInt(), densityScale)
        ys.updateNinePatchDestination(dstY, size.height.roundToInt(), densityScale)
        for (index in patches.indices) {
            val (row, col, bitmap) = patches[index]
            val width = dstX[col + 1] - dstX[col]
            val height = dstY[row + 1] - dstY[row]
            if (width <= 0f || height <= 0f) {
                continue
            }
            withTransform({
                translate(dstX[col], dstY[row])
                scale(width / bitmap.width, height / bitmap.height, Offset.Zero)
            }) {
                drawContext.canvas.drawImageRect(bitmap, paint = paint)
            }
        }
    }

    private data class Patch(val row: Int, val column: Int, val bitmap: ImageBitmap)
}

internal data class NinePatchInsets(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    fun stretchBounds(width: Int, height: Int): IntRect {
        val bounds = IntRect(0, 0, width, height)
        val center = IntRect(left, top, width - right, height - bottom)
        // Invalid slice boundaries stretch the whole image.
        return center.takeIf { !it.isEmpty && bounds.intersect(it) == it } ?: bounds
    }
}

internal fun IntArray.updateNinePatchDestination(destination: FloatArray, target: Int, scale: Float) {
    val first = this[1]
    val last = this[3] - this[2]
    val fixed = first + last
    if (fixed * scale > target) {
        // The borders share all available space and the middle disappears
        val split = target.toFloat() * first / fixed
        destination[1] = split
        destination[2] = split
    } else {
        destination[1] = first * scale
        destination[2] = target - last * scale
    }
    destination[destination.lastIndex] = target.toFloat()
}
