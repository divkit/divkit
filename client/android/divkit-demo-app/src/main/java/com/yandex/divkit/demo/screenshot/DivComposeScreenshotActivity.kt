package com.yandex.divkit.demo.screenshot

import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.view.ContextThemeWrapper
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import coil3.ComponentRegistry
import coil3.EventListener
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.decode.ImageSource
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.DivReporter
import com.yandex.div.compose.DivView
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.images.ImageLoaderConfiguration
import com.yandex.div.core.json.asJsonObject
import com.yandex.div.internal.coil.GifDecoderFactory
import com.yandex.div.model.DivData
import com.yandex.div.parser.json.context.DivParsingEnvironment
import com.yandex.div.parser.json.fromJson
import com.yandex.divkit.demo.R
import com.yandex.divkit.demo.font.ComposeFontSourceProvider
import okio.ByteString.Companion.encodeUtf8
import org.json.JSONObject

/**
 * Run:
adb shell am start -n com.yandex.divkit.demo/com.yandex.divkit.demo.screenshot.DivComposeScreenshotActivity \
-e DivComposeScreenshotActivity.EXTRA_DIV_ASSET_NAME snapshot_test_data/div-text/all_attributes.json
 */
class DivComposeScreenshotActivity : DivDataScreenshotActivity() {

    private lateinit var divContext: DivContext
    private lateinit var container: ViewGroup

    private lateinit var platformContext: ContextThemeWrapper

    val imageLoadingTracker = ComposeImageLoadingTracker()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = LinearLayout(this)
        setContentView(container)
    }

    override fun prepare() {
        platformContext = ContextThemeWrapper(this, R.style.Div_Theme_Demo)
        divContext = DivContext(
            baseContext = platformContext,
            configuration = divConfiguration {
                fontSourceProvider = ComposeFontSourceProvider()
                imageLoaderConfiguration = TestImageLoaderConfiguration(
                    eventListener = imageLoadingTracker
                )
                reporter = FailingReporter()
            }
        )
    }

    override fun setDivData(json: JSONObject) {
        val configuration = ScreenshotTestConfiguration.from(json)
        val templatesJson = json.optJSONObject("templates")
        val environment = DivParsingEnvironment(configuration.parsingErrorLogger::logError).apply {
            if (templatesJson != null) parseTemplates(templatesJson.asJsonObject())
        }
        val data = DivData.fromJson(environment, json.getJSONObject("card").asJsonObject())

        val view = ComposeView(platformContext).apply {
            tag = SCREENSHOT_VIEW_TAG
            configuration.applyTo(this)
            setContent {
                CompositionLocalProvider(LocalContext provides divContext) {
                    DivView(data = data)
                }
            }
            removeAutofocusForOldApis()
        }
        container.removeAllViews()
        container.addView(view)
    }

    companion object {
        const val SCREENSHOT_VIEW_TAG = "screenshot_view"
    }
}

/**
 * Decodes only the first frame of a GIF as a static bitmap.
 *
 * On API < 28 Coil's GIF decoder produces a MovieDrawable that animates via continuous Choreographer
 * frame callbacks on the main looper, which prevents Espresso from ever observing the looper as idle
 * (the snapshot then fails with AppNotIdleException). A static first frame is deterministic and lets
 * the looper settle.
 */
private class GifFirstFrameDecoder(
    private val source: ImageSource,
) : Decoder {

    override suspend fun decode(): DecodeResult {
        val bytes = source.source().use { it.readByteArray() }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: error("Unable to decode the first GIF frame")
        return DecodeResult(image = bitmap.asImage(), isSampled = false)
    }

    class Factory : Decoder.Factory {
        override fun create(
            result: SourceFetchResult,
            options: Options,
            imageLoader: ImageLoader,
        ): Decoder? {
            if (!result.source.source().rangeEquals(0, GIF_HEADER)) return null
            return GifFirstFrameDecoder(result.source)
        }

        private companion object {
            val GIF_HEADER = "GIF8".encodeUtf8()
        }
    }
}

private class TestImageLoaderConfiguration(
    override val eventListener: EventListener
) : ImageLoaderConfiguration {
    override fun applyComponents(builder: ComponentRegistry.Builder) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.add(GifDecoderFactory)
        } else {
            builder.add(GifFirstFrameDecoder.Factory())
        }
    }
}

private class FailingReporter : DivReporter() {
    override fun reportError(message: String) {
        throw RuntimeException(message)
    }

    override fun reportError(e: Exception) {
        throw e
    }
}
