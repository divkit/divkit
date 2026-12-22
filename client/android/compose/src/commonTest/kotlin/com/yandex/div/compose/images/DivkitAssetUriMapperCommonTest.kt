package com.yandex.div.compose.images

import coil3.request.Options
import coil3.toUri
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DivkitAssetUriMapperCommonTest {

    private val options = Options(imageRequestTestContext())
    private val mapper = DivkitAssetUriMapper(ROOT)

    @Test
    fun `keeps the encoded path and query under the root`() {
        val uri = "divkit-asset://images/preview%20one.png?bundle=main".toUri()

        val mapped = mapper.map(uri, options)

        assertEquals("file:///assets/divkit/images/preview%20one.png?bundle=main", mapped)
    }

    @Test
    fun `rejects asset URI that names no file or leaves the root`() {
        val urls = listOf(
            "divkit-asset://",
            "divkit-asset:///",
            "divkit-asset://../secret.png",
            "divkit-asset://images/../../secret.png",
            "divkit-asset://%2E%2E/secret.png",
            "divkit-asset://..%2Fsecret.png",
        )

        urls.forEach { url -> assertNull(mapper.map(url.toUri(), options), url) }
    }

    @Test
    fun `leaves asset URI unmapped on a platform without an asset root`() {
        val uri = "divkit-asset://images/preview.png".toUri()

        assertNull(DivkitAssetUriMapper(assetRootUrl = null).map(uri, options))
    }

    private companion object {
        const val ROOT = "file:///assets/divkit/"
    }
}
