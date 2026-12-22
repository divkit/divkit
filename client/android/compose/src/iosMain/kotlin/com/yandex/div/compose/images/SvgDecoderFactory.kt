package com.yandex.div.compose.images

import coil3.Extras
import coil3.ImageLoader
import coil3.decode.Decoder
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import coil3.request.maxBitmapSize
import coil3.request.transformations
import coil3.size.Size
import coil3.size.pxOrElse
import coil3.svg.SvgDecoder

/**
 * Decodes SVG the way the Android renderer does: a vector keeps its intrinsic size, and only
 * rasterizing for transformations is limited to [maxDisplaySize].
 */
internal class SvgDecoderFactory(private val maxDisplaySize: Int) : Decoder.Factory {

    private val vectorDecoderFactory = SvgDecoder.Factory(
        useViewBoundsAsIntrinsicSize = false,
        renderToBitmap = false,
    )

    private val bitmapDecoderFactory = SvgDecoder.Factory(
        useViewBoundsAsIntrinsicSize = false,
        renderToBitmap = true,
    )

    override fun create(
        result: SourceFetchResult,
        options: Options,
        imageLoader: ImageLoader,
    ): Decoder? {
        if (options.transformations.isEmpty()) {
            val extras = options.extras.newBuilder()
                .set(Extras.Key.maxBitmapSize, Size.ORIGINAL)
                .build()
            return vectorDecoderFactory.create(
                result,
                options.copy(size = Size.ORIGINAL, extras = extras),
                imageLoader,
            )
        }

        // Coil applies transformations to bitmaps only.
        val maxSize = options.maxBitmapSize
        val extras = options.extras.newBuilder()
            .set(
                Extras.Key.maxBitmapSize,
                Size(
                    maxSize.width.pxOrElse { maxDisplaySize }.coerceAtMost(maxDisplaySize),
                    maxSize.height.pxOrElse { maxDisplaySize }.coerceAtMost(maxDisplaySize),
                )
            )
            .build()
        return bitmapDecoderFactory.create(result, options.copy(extras = extras), imageLoader)
    }
}
