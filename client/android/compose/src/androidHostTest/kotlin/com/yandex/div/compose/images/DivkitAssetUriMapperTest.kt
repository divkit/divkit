package com.yandex.div.compose.images

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.ComponentRegistry
import coil3.request.Options
import coil3.toUri
import com.yandex.div.compose.TestReporter
import com.yandex.div.core.type.Url
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

@RunWith(AndroidJUnit4::class)
class DivkitAssetUriMapperTest {

    private val assetRootUrl = AndroidImageLoaderConfiguration(maxDisplaySize = 512).assetRootUrl

    private val components = ComponentRegistry.Builder()
        .add(DivkitAssetUriMapper(assetRootUrl))
        .build()

    private val options = Options(ApplicationProvider.getApplicationContext())

    @Test
    fun `maps DivKit asset URL to bundled asset`() {
        val factory = ImageRequestFactory(options.context, mock(), maxDisplaySize = 512)
        val url = Url.absolute("divkit-asset://images/preview%20one.png")
        val request = factory.build(ImageRequestParams(data = url))

        val mapped = components.map(request.data, options)

        assertEquals("file:///android_asset/divkit/images/preview%20one.png", mapped)
    }

    @Test
    fun `maps asset preview URI to bundled asset`() {
        val preview = assertIs<ImagePreview.Url>(
            ImagePreviewDecoder(TestReporter()).decodePreview(
                "divkit-asset://images/preview%20one.png"
            )
        )

        val mapped = components.map(preview.uri, options)

        assertEquals("file:///android_asset/divkit/images/preview%20one.png", mapped)
    }

    @Test
    fun `leaves network URI unchanged`() {
        val uri = "https://divkit.tech/preview.png".toUri()

        val mapped = components.map(uri, options)

        assertSame(uri, mapped)
    }
}
