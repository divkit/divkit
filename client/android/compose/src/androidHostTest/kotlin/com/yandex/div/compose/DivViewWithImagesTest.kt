package com.yandex.div.compose

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.core.graphics.createBitmap
import androidx.core.view.drawToBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.ComponentRegistry
import coil3.asImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.extensions.DivExtensionEnvironment
import com.yandex.div.compose.extensions.DivExtensionHandler
import com.yandex.div.compose.images.ImageLoaderConfiguration
import com.yandex.div.compose.images.rememberState
import com.yandex.div.compose.views.image.DivImageView
import com.yandex.div.compose.views.image.observedImageModel
import com.yandex.div.compose.views.image.observedParams
import com.yandex.div.core.type.Url
import com.yandex.div.model.Div
import com.yandex.div.model.DivData
import com.yandex.div.model.DivGifImage
import com.yandex.div.model.DivImage
import com.yandex.div.model.expression.MutableExpression
import com.yandex.div.model.value.TYPE_HELPER_STRING
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.constant
import com.yandex.div.test.model.data
import com.yandex.div.test.model.fixed
import com.yandex.div.test.model.image
import com.yandex.div.test.model.state
import com.yandex.div.test.model.uriExpression
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class DivViewWithImagesTest {

    @get:Rule
    val rule = createComposeRule()

    private val variableController = DivVariableController()
    private val requests = mutableListOf<ImageRequest>()
    private val blockedRequests = mutableMapOf<String, CompletableDeferred<Unit>>()

    private var observedImageId: String? = null
    private var imageLoaded = false

    private val imageLoaderConfiguration = object : ImageLoaderConfiguration {
        override fun applyComponents(builder: ComponentRegistry.Builder) {
            builder.add { chain ->
                val request = chain.request
                requests.add(request)
                blockedRequests[request.data.toString()]?.await()
                SuccessResult(image = createBitmap(1, 1).asImage(), request = request)
            }
        }
    }

    private val imageStateObserver = object : DivExtensionHandler {
        @Composable
        override fun Content(
            modifier: Modifier,
            environment: DivExtensionEnvironment,
            content: @Composable (Modifier) -> Unit,
        ) {
            val image = environment.data.value()
            val isLoaded = LocalComponent.current.imageStateStorage.rememberState(image).isLoaded
            SideEffect {
                observedImageId = image.id
                imageLoaded = isLoaded
            }
            content(modifier)
        }
    }

    private val configuration = divConfiguration {
        imageLoaderConfiguration = this@DivViewWithImagesTest.imageLoaderConfiguration
        reporter = TestReporter()
        variableController = this@DivViewWithImagesTest.variableController
        wildcardExtensionHandlers = mapOf("image_state" to imageStateObserver)
    }

    @Test
    fun `loading an image recomposes only its own model`() {
        val firstLoaded = blockRequest(IMAGE_URL)
        val secondLoaded = blockRequest(REPLACEMENT_URL)
        val first = (image(imageUrl = IMAGE_URL) as Div.Image).value
        val second = (image(imageUrl = REPLACEMENT_URL) as Div.Image).value
        val composed = mutableListOf<String>()
        rule.setContentWithDivContext(configuration) {
            ObserveImageModel(first) { composed.add("first") }
            ObserveImageModel(second) { composed.add("second") }
        }
        assertEquals(listOf("first", "second"), composed)
        composed.clear()

        firstLoaded.complete(Unit)
        rule.waitForIdle()
        assertEquals(listOf("first"), composed)

        secondLoaded.complete(Unit)
        rule.waitForIdle()
        assertEquals(listOf("first", "second"), composed)
    }

    @Test
    fun `loading a second copy does not recompose a loaded image without preview`() {
        val image = (image(imageUrl = IMAGE_URL) as Div.Image).value
        val showCopy = mutableStateOf(false)
        var compositions = 0
        rule.setContentWithDivContext(configuration) {
            ObserveImageModel(image) { compositions++ }
            if (showCopy.value) DivImageView(Modifier, image)
        }
        val copyLoaded = blockRequest(IMAGE_URL)
        showCopy.value = true
        rule.waitForIdle()
        assertEquals(2, requests.size)
        val beforeLoad = compositions

        copyLoaded.complete(Unit)
        rule.waitForIdle()

        assertEquals(beforeLoad, compositions)
    }

    @Test
    fun `gif loads preview URL when preview is absent`() {
        val card = data(Div.GifImage(DivGifImage(previewUrl = constant(Url.absolute(PREVIEW_URL)))))

        rule.setContent(configuration, data = card)

        assertEquals(listOf(PREVIEW_URL), requests.map { it.data.toString() })
    }

    @Test
    fun `retained success is observed by extension after data rebind`() {
        val currentData = mutableStateOf(data(image(id = "initial", imageUrl = IMAGE_URL)))
        val replacement = data(
            image(id = "replacement", imageUrl = IMAGE_URL),
            logId = "replacement",
        )
        setContent(currentData)
        rule.runOnIdle {
            assertTrue(imageLoaded)
            assertEquals(1, requests.size)
        }

        rule.runOnIdle { currentData.value = replacement }

        rule.runOnIdle {
            assertEquals("replacement", observedImageId)
            assertTrue(imageLoaded)
            assertEquals(listOf(IMAGE_URL), requests.map { it.data.toString() })
        }
    }

    @Test
    fun `replacement shows preview until its own request succeeds`() {
        val url = Variable.StringVariable("url", IMAGE_URL)
        variableController.declare(url)
        val replacementLoaded = blockRequest(REPLACEMENT_URL)
        var previewEvaluatedBeforeRequest: Boolean? = null
        val preview = MutableExpression<String, String>(
            expressionKey = "preview",
            rawExpression = "@{'$PREVIEW_URL'}",
            converter = null,
            validator = {
                previewEvaluatedBeforeRequest = requests.none { it.data.toString() == REPLACEMENT_URL }
                true
            },
            typeHelper = TYPE_HELPER_STRING,
        )
        val card = data(image(id = "image", imageUrl = uriExpression("@{url}"), preview = preview))
        setContent(mutableStateOf(card))
        val initialPreviewRequests = rule.runOnIdle {
            assertTrue(imageLoaded)
            previewEvaluatedBeforeRequest = null
            requests.count { it.data.toString() == PREVIEW_URL }
        }

        rule.runOnIdle { url.set(REPLACEMENT_URL) }

        rule.runOnIdle {
            assertEquals(true, previewEvaluatedBeforeRequest)
            assertEquals("image", observedImageId)
            assertFalse(imageLoaded)
            assertTrue(requests.any { it.data.toString() == REPLACEMENT_URL })
            assertEquals(
                initialPreviewRequests + 1,
                requests.count { it.data.toString() == PREVIEW_URL },
            )
        }
        rule.runOnIdle { replacementLoaded.complete(Unit) }
        rule.runOnIdle { assertTrue(imageLoaded) }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `image of a new state does not show the placeholder when its image is in the memory cache`() {
        val stateId = Variable.StringVariable("state_id", "first")
        variableController.declare(stateId)
        val card = data(
            state(
                id = "state",
                stateIdVariable = "state_id",
                states = listOf(
                    state(div = image(imageUrl = IMAGE_URL, height = fixed(32)), stateId = "first"),
                    state(div = image(imageUrl = IMAGE_URL, height = fixed(32)), stateId = "second"),
                ),
            )
        )
        lateinit var view: View
        rule.setContentWithDivContext(configuration) {
            val currentView = LocalView.current
            SideEffect { view = currentView }
            DivView(card)
        }
        fun pixel() = rule.runOnIdle { view.drawToBitmap().getPixel(4, 4) }
        val loaded = pixel()
        rule.mainClock.autoAdvance = false

        rule.runOnIdle { stateId.set("second") }
        val frames = List(3) {
            rule.mainClock.advanceTimeByFrame()
            pixel()
        }

        assertEquals(List(3) { loaded }, frames)
    }

    private fun blockRequest(url: String): CompletableDeferred<Unit> {
        return CompletableDeferred<Unit>().also { blockedRequests[url] = it }
    }

    @Composable
    private fun ObserveImageModel(image: DivImage, onComposed: () -> Unit) {
        observedImageModel(image, image.observedParams())
        SideEffect(onComposed)
    }

    private fun setContent(data: State<DivData>) {
        rule.setContentWithDivContext(configuration) {
            DivView(data.value)
        }
    }
}

private const val IMAGE_URL = "https://divkit.tech/image.png"
private const val REPLACEMENT_URL = "https://divkit.tech/replacement.png"
private const val PREVIEW_URL = "https://divkit.tech/preview.png"
