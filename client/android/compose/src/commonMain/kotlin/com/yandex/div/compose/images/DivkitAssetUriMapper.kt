package com.yandex.div.compose.images

import coil3.Uri
import coil3.map.Mapper
import coil3.request.Options

/**
 * Maps `divkit-asset://<path>` to `<path>` under [assetRootUrl].
 */
internal class DivkitAssetUriMapper(private val assetRootUrl: String?) : Mapper<Uri, String> {

    override fun map(data: Uri, options: Options): String? {
        if (data.scheme != ASSET_SCHEME || assetRootUrl == null) return null

        // The parts of a parsed URI are percent-decoded, so an encoded `..` or `/` shows up here.
        val segments = (data.authority.orEmpty() + data.path.orEmpty()).split('/')
        // An asset must not resolve outside the root.
        if (segments.all { it.isEmpty() } || ".." in segments) return null

        return assetRootUrl + data.toString().removePrefix("$ASSET_SCHEME://")
    }
}

private const val ASSET_SCHEME = "divkit-asset"
