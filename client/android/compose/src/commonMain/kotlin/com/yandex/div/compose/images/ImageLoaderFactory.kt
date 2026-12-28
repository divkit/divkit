package com.yandex.div.compose.images

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.annotation.ExperimentalCoilApi
import coil3.network.NetworkClient
import coil3.network.NetworkFetcher
import com.yandex.div.compose.di.DivContextScope
import dev.zacsweers.metro.Inject

@DivContextScope
@Inject
internal class ImageLoaderFactory(
    private val context: PlatformContext,
    private val externalImageLoaderConfiguration: ImageLoaderConfiguration,
    private val platformImageLoaderConfiguration: PlatformImageLoaderConfiguration,
    private val networkClient: Lazy<NetworkClient>,
) {

    @OptIn(ExperimentalCoilApi::class)
    fun createImageLoader(): ImageLoader {
        return ImageLoader.Builder(context)
            .also(platformImageLoaderConfiguration::applyOptions)
            .components {
                add(DivkitAssetUriMapper(platformImageLoaderConfiguration.assetRootUrl))
                platformImageLoaderConfiguration.applyComponents(this)
                externalImageLoaderConfiguration.applyComponents(this)
                add(NetworkFetcher.Factory(networkClient = { networkClient.value }))
            }
            .eventListener(externalImageLoaderConfiguration.eventListener)
            .build()
    }
}
