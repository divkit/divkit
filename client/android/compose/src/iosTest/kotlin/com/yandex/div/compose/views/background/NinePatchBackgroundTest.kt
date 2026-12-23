package com.yandex.div.compose.views.background

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.renderComposeScene
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.use
import coil3.ComponentRegistry
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePainter
import coil3.network.NetworkFetcher
import coil3.request.CachePolicy
import com.yandex.div.compose.DivConfiguration
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.context.DivViewContext
import com.yandex.div.compose.context.LocalDivViewContext
import com.yandex.div.compose.context.RootFunctions
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.di.WithLocalComponent
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.images.ImageLoaderConfiguration
import com.yandex.div.compose.images.KtorImageNetworkClient
import com.yandex.div.compose.internal.DivDebugConfiguration
import com.yandex.div.compose.network.NetworkRestorationController
import com.yandex.div.compose.network.NetworkRetryScheduler
import com.yandex.div.model.DivAbsoluteEdgeInsets
import com.yandex.div.model.DivData
import com.yandex.div.test.model.blurFilter
import com.yandex.div.test.model.color
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.data
import com.yandex.div.test.model.imageBackground
import com.yandex.div.test.model.ninePatchBackground
import com.yandex.div.test.model.solidBackground
import com.yandex.div.test.model.text
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.DarwinHttpRequestException
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Color
import org.jetbrains.skia.IRect
import org.jetbrains.skia.Image
import org.jetbrains.skia.impl.use
import platform.Foundation.NSError
import platform.Foundation.NSURLErrorDomain
import platform.Foundation.NSURLErrorNotConnectedToInternet
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalComposeUiApi::class)
class NinePatchBackgroundTest {

    private val results = Channel<AsyncImagePainter.State>(Channel.UNLIMITED)
    private val insets = NinePatchInsets(left = 2, top = 4, right = 4, bottom = 2)
    private val source = pixels(left = 2, center = 4, right = 4, top = 4, middle = 4, bottom = 2)

    @Test
    fun `matching scales preserve asymmetric edges without bleeding into the center`() = runTest {
        val actual = draw(width = 21, height = 17, displayScale = 1f)

        assertEquals(
            pixels(left = 2, center = 15, right = 4, top = 4, middle = 11, bottom = 2),
            actual,
        )
    }

    @Test
    fun `drawing with the 3x to 2x density ratio scales fixed edges by one and a half`() {
        val actual = sourceBitmap().use { bitmap ->
            val ninePatch = NinePatchImage(bitmap.asImage(), insets)
            renderComposeScene(21, 17) {
                Box(Modifier.fillMaxSize().drawBehind { ninePatch.draw(this, densityScale = 1.5f) })
            }.pixels()
        }

        assertEquals(
            pixels(left = 3, center = 12, right = 6, top = 6, middle = 8, bottom = 3),
            actual,
        )
    }

    @Test
    fun `an untagged image uses the display scale for its fixed edges`() = runTest {
        val actual = draw(width = 21, height = 17, displayScale = 2f)

        assertEquals(
            pixels(left = 4, center = 9, right = 8, top = 8, middle = 5, bottom = 4),
            actual,
        )
    }

    @Test
    fun `the model loads a PNG and shrinks only the edges that overflow at display density`() = runTest {
        val actual = draw(width = 12, height = 24, displayScale = 3f)

        assertEquals(
            pixels(left = 4, center = 0, right = 8, top = 12, middle = 6, bottom = 6),
            actual,
        )
    }

    @Test
    fun `a small container shrinks the edges proportionally and hides the center`() = runTest {
        val actual = draw(width = 3, height = 3, displayScale = 3f)

        assertEquals(
            pixels(left = 1, center = 0, right = 2, top = 2, middle = 0, bottom = 1),
            actual,
        )
    }

    @Test
    fun `a narrow container shrinks only the horizontal edges`() = runTest {
        val actual = draw(width = 3, height = 17, displayScale = 1.5f)

        assertEquals(
            pixels(left = 1, center = 0, right = 2, top = 6, middle = 8, bottom = 3),
            actual,
        )
    }

    @Test
    fun `overlapping insets draw the original image as a single patch`() = runTest {
        val invalid = NinePatchInsets(left = 8, top = 4, right = 4, bottom = 2)

        assertEquals(source, draw(width = 10, height = 10, displayScale = 3f, slices = invalid))
    }

    @Test
    fun `resizing a loaded background stretches the middle and preserves the corners`() = runTest {
        withNinePatchScene(width = 21, height = 17, displayScale = 1f) { scene ->
            val expanded = pixels(
                left = 2, center = 15, right = 4, top = 4, middle = 11, bottom = 2,
            )
            assertEquals(expanded, scene.render().pixels())

            scene.constraints = Constraints.fixed(10, 10)
            // The scene keeps its original surface when the layout shrinks.
            val compact = List(17) { y ->
                List(21) { x -> source.getOrNull(y)?.getOrNull(x) ?: Color.TRANSPARENT }
            }
            assertEquals(compact, scene.render().pixels())

            scene.constraints = Constraints.fixed(21, 17)
            assertEquals(expanded, scene.render().pixels())
        }
    }

    @Test
    fun `removing the background from the card clears the loaded pixels`() = runTest {
        val background = ninePatchBackground(pngDataUrl())
        val card = data(text(text = "Card", backgrounds = listOf(background)))
        withCardScene(card) { scene, view ->
            scene.awaitImage()
            assertEquals(source, scene.render().pixels())

            view.component.states.value = data(text(text = "Card")).states

            assertEquals(List(10) { List(10) { Color.TRANSPARENT } }, scene.render().pixels())
        }
    }

    @Test
    fun `a regular image background blurs the edge between yellow and magenta`() = runTest {
        val backgrounds = listOf(imageBackground(pngDataUrl(), filters = listOf(blurFilter(3))))
        val card = data(text(text = "Card", backgrounds = backgrounds))

        withCardScene(card) { scene, _ ->
            scene.awaitImage()

            val pixel = scene.render().pixels()[5][5]
            assertEquals(255, Color.getA(pixel))
            assertTrue(Color.getB(pixel) in 1..254)
        }
    }

    @Test
    fun `restoring connectivity loads the nine-patch once above the solid layer`() = runTest {
        val url = "https://divkit.tech/nine-patch.png"
        val backgrounds = listOf(solidBackground(color(0xFFFFFFFF)), ninePatchBackground(url))
        val card = data(text(text = "Card", backgrounds = backgrounds))

        withOfflineCard(card) { scene, _, network ->
            assertEquals(List(10) { List(10) { Color.WHITE } }, scene.render().pixels())

            network.online.value = true
            testScheduler.runCurrent()
            scene.awaitImage()

            assertEquals(source, scene.render().pixels())
            assertEquals(listOf(url, url), network.requests)
        }
    }

    @Test
    fun `only the current background retries when its URL changed while offline`() = runTest {
        val oldUrl = "https://divkit.tech/old.png"
        val newUrl = "https://divkit.tech/new.png"
        val card = data(text(text = "Card", backgrounds = listOf(ninePatchBackground(oldUrl))))
        val updated = text(text = "Card", backgrounds = listOf(ninePatchBackground(newUrl)))

        withOfflineCard(card) { scene, view, network ->
            view.component.states.value = data(updated).states
            scene.render().close()
            awaitOfflineError()

            network.online.value = true
            testScheduler.runCurrent()
            scene.awaitImage()

            assertEquals(listOf(oldUrl, newUrl, newUrl), network.requests)
            assertEquals(source, scene.render().pixels())
        }
    }

    private suspend fun TestScope.withOfflineCard(
        card: DivData,
        capture: suspend (ImageComposeScene, DivViewContext, NetworkImages) -> Unit,
    ) {
        NetworkImages(pngBytes()).use { network ->
            val config = divConfiguration {
                reporter = TestReporter()
                imageLoaderConfiguration = network
            }
            withCardScene(
                card,
                configuration = config,
                retries = NetworkRestorationController(backgroundScope, network.online),
            ) { scene, view ->
                awaitOfflineError()
                capture(scene, view, network)
            }
        }
    }

    private suspend fun TestScope.awaitOfflineError() {
        val error = assertIs<AsyncImagePainter.State.Error>(results.receive())
        assertIs<DarwinHttpRequestException>(error.result.throwable)
        testScheduler.runCurrent()
    }

    private suspend fun draw(
        width: Int,
        height: Int,
        displayScale: Float,
        slices: NinePatchInsets = insets,
    ): List<List<Int>> = withNinePatchScene(width, height, displayScale, slices) { scene ->
        scene.render().pixels()
    }

    private suspend fun <T> withNinePatchScene(
        width: Int,
        height: Int,
        displayScale: Float,
        slices: NinePatchInsets = insets,
        capture: (ImageComposeScene) -> T,
    ): T {
        val background = ninePatchBackground(
            imageUrl = pngDataUrl(),
            insets = DivAbsoluteEdgeInsets(
                left = constant(slices.left.toLong()),
                top = constant(slices.top.toLong()),
                right = constant(slices.right.toLong()),
                bottom = constant(slices.bottom.toLong()),
            ),
        )
        val card = data(text(text = "Card", backgrounds = listOf(background)))
        return withCardScene(card, IntSize(width, height), displayScale) { scene, _ ->
            scene.awaitImage()
            capture(scene)
        }
    }

    private suspend fun <T> withCardScene(
        card: DivData,
        size: IntSize = IntSize(10, 10),
        displayScale: Float = 1f,
        configuration: DivConfiguration = divConfiguration { reporter = TestReporter() },
        retries: NetworkRetryScheduler? = null,
        capture: suspend (ImageComposeScene, DivViewContext) -> T,
    ): T {
        val debug = DivDebugConfiguration(
            imagePainterStateListener = { state ->
                when (state) {
                    is AsyncImagePainter.State.Success,
                    is AsyncImagePainter.State.Error -> results.trySend(state)
                    else -> Unit
                }
            },
        )
        val context = DivContext(configuration, debug).component
        val view = DivViewContext(context.viewComponent().build(card, RootFunctions.OnDemand))
        val local = retries?.let { scheduler ->
            object : DivLocalComponent by view.rootLocalComponent {
                override val networkRetryScheduler = scheduler
            }
        } ?: view.rootLocalComponent
        try {
            return ImageComposeScene(size.width, size.height, Density(displayScale)) {
                CompositionLocalProvider(
                    LocalDivViewContext provides view,
                    LocalComponent provides local,
                ) {
                    val root = checkNotNull(view.activeRootState).div.value()
                    WithLocalComponent(root) {
                        Box(Modifier.fillMaxSize().background(root, isFocused = false))
                    }
                }
            }.use { scene ->
                scene.render().close()
                capture(scene, view)
            }
        } finally {
            view.release()
            context.imageLoader.shutdown()
            context.mainCoroutineScope.cancel()
        }
    }

    private suspend fun ImageComposeScene.awaitImage() {
        val state = results.receive()
        if (state is AsyncImagePainter.State.Error) throw state.result.throwable
        render().close()
    }

    private fun pngDataUrl(): String = "data:image/png;base64,${Base64.encode(pngBytes())}"

    private fun pngBytes(): ByteArray = sourceBitmap().use { bitmap ->
        Image.makeFromBitmap(bitmap).use { image ->
            checkNotNull(image.encodeToData()).use { it.bytes }
        }
    }

    private fun sourceBitmap(): Bitmap {
        val bitmap = Bitmap()
        check(bitmap.allocN32Pixels(source.first().size, source.size))
        source.forEachIndexed { y, row ->
            row.forEachIndexed { x, color -> bitmap.erase(color, IRect.makeXYWH(x, y, 1, 1)) }
        }
        return bitmap.setImmutable()
    }

    private fun Image.pixels(): List<List<Int>> = use { image ->
        Bitmap.makeFromImage(image).use { bitmap ->
            List(height) { y -> List(width) { x -> bitmap.getColor(x, y) } }
        }
    }

    private fun pixels(
        left: Int,
        center: Int,
        right: Int,
        top: Int,
        middle: Int,
        bottom: Int,
    ): List<List<Int>> {
        fun row(start: Int, fill: Int, end: Int) =
            List(left) { start } + List(center) { fill } + List(right) { end }

        return List(top) { row(Color.RED, Color.GREEN, Color.BLUE) } +
            List(middle) { row(Color.CYAN, Color.YELLOW, Color.MAGENTA) } +
            List(bottom) { row(Color.BLACK, Color.WHITE, 0xFF336699.toInt()) }
    }

    private class NetworkImages(png: ByteArray) : ImageLoaderConfiguration, AutoCloseable {
        val online = MutableStateFlow(false)
        val requests = mutableListOf<String>()
        private val engine = MockEngine { request ->
            requests += request.url.toString()
            if (!online.value) {
                val error = NSError.errorWithDomain(
                    domain = NSURLErrorDomain,
                    code = NSURLErrorNotConnectedToInternet,
                    userInfo = null,
                )
                throw DarwinHttpRequestException(error)
            }
            respond(png)
        }
        private val client = HttpClient(engine)

        override val reportErrors = false

        @OptIn(ExperimentalCoilApi::class)
        override fun applyComponents(builder: ComponentRegistry.Builder) {
            val networkClient = KtorImageNetworkClient(client)
            builder.add { chain ->
                val request = chain.request.newBuilder()
                    .diskCachePolicy(CachePolicy.DISABLED)
                    .build()
                chain.withRequest(request).proceed()
            }
            builder.add(NetworkFetcher.Factory(networkClient = { networkClient }))
        }

        override fun close() {
            client.close()
            engine.close()
        }
    }
}
