package com.yandex.div.compose.views.background

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntRect
import coil3.BitmapImage

internal expect fun BitmapImage.crop(rect: IntRect): ImageBitmap

internal expect fun DrawScope.ninePatchScale(image: BitmapImage): Float

internal fun ninePatchDensityScale(source: Int, target: Int): Float =
    if (source == 0 || target == 0) 1f else target.toFloat() / source
