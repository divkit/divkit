package com.yandex.div.compose.images

import coil3.ComponentRegistry
import com.yandex.div.compose.di.DivContextScope
import com.yandex.div.compose.di.Names
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named
import platform.Foundation.NSBundle

@DivContextScope
@Inject
internal class IosImageLoaderConfiguration(
    @param:Named(Names.MAX_DISPLAY_SIZE)
    private val maxDisplaySize: Int,
) : PlatformImageLoaderConfiguration {

    override val assetRootUrl: String?
        get() = NSBundle.mainBundle.resourceURL
            ?.URLByAppendingPathComponent(ASSET_DIRECTORY, isDirectory = true)
            ?.absoluteString

    override fun applyComponents(builder: ComponentRegistry.Builder) {
        // Coil's Skia decoder holds no shared decode permits, so previews need no decoder
        // of their own.
        builder.add(SvgDecoderFactory(maxDisplaySize))
    }
}

private const val ASSET_DIRECTORY = "divkit"
