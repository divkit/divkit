package com.yandex.div.compose

import coil3.ColorImage
import coil3.ComponentRegistry
import coil3.PlatformContext
import coil3.asImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.yandex.div.compose.images.ImageLoaderConfiguration
import com.yandex.div.compose.images.ImageRequestFactory
import com.yandex.div.compose.images.ImageRequestListener

class TestImageLoaderConfiguration(
    private val maxDisplaySize: Int = 1024,
) : ImageLoaderConfiguration {
    val capturedUrls = mutableSetOf<String>()
    val capturedRequests = mutableListOf<ImageRequest>()

    // Headless iOS tests have no screen. Inline images need a positive size
    // before Coil can pass the request to the interceptor.
    internal fun createRequestFactory(context: PlatformContext, reporter: DivReporter) =
        ImageRequestFactory(context, ImageRequestListener(this, reporter), maxDisplaySize)

    override fun applyComponents(builder: ComponentRegistry.Builder) {
        builder.add { chain ->
            capturedUrls.add(chain.request.data.toString())
            capturedRequests.add(chain.request)
            SuccessResult(
                image = ColorImage(color = 0, width = 1, height = 1).toBitmap().asImage(),
                request = chain.request
            )
        }
    }
}
