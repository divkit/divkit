package com.yandex.div.compose.images

import coil3.ComponentRegistry
import coil3.ImageLoader

internal interface PlatformImageLoaderConfiguration {

    /**
     * URL of the directory with `divkit-asset://` files, ending with a slash. `null` if the
     * platform has no such directory.
     */
    val assetRootUrl: String?

    /**
     * Sets the loader options that exist only on this platform.
     */
    fun applyOptions(builder: ImageLoader.Builder): Unit = Unit

    /**
     * Registers the components that are implemented differently on each platform.
     */
    fun applyComponents(builder: ComponentRegistry.Builder)
}
