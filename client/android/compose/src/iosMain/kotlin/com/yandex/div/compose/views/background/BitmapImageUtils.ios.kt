package com.yandex.div.compose.views.background

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntRect
import coil3.BitmapImage
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.IRect

// Skia bitmaps have no UIImage.scale. Treat untagged network PNGs as 1x, like UIImage(data:).
// Insets crop source pixels. Only the fixed destination edges use display scale / source scale.
internal actual fun DrawScope.ninePatchScale(image: BitmapImage): Float = density

internal actual fun BitmapImage.crop(rect: IntRect): ImageBitmap {
    if (rect.width == width && rect.height == height) return bitmap.asComposeImageBitmap()

    // A subset shares storage, but clamps filtering to the slice's own pixel bounds.
    val slice = Bitmap()
    check(bitmap.extractSubset(slice, IRect.makeXYWH(rect.left, rect.top, rect.width, rect.height)))
    return slice.asComposeImageBitmap()
}
