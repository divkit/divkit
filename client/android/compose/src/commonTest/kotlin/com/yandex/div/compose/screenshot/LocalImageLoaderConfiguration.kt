package com.yandex.div.compose.screenshot

import coil3.ComponentRegistry
import coil3.Uri
import com.yandex.div.compose.images.ImageLoaderConfiguration

/**
 * [ImageLoaderConfiguration] for Roborazzi screenshot tests.
 *
 * Takes the images from [loadImage] instead of the network. It returns `null` for the URIs
 * that are not loaded from the network.
 */
internal class LocalImageLoaderConfiguration(
    private val loadImage: (uri: Uri) -> ByteArray?
) : ImageLoaderConfiguration {

    override fun applyComponents(builder: ComponentRegistry.Builder) {
        builder.add { chain ->
            val uri = chain.request.data as? Uri
            val bytes = uri?.let(loadImage)
            if (bytes == null) {
                chain.proceed()
            } else {
                val request = chain.request.newBuilder().data(bytes).build()
                chain.withRequest(request).proceed()
            }
        }
    }
}
