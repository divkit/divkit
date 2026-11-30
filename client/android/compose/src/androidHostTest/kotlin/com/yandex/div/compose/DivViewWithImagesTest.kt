package com.yandex.div.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.ComponentRegistry
import coil3.asImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.extensions.DivExtensionEnvironment
import com.yandex.div.compose.extensions.DivExtensionHandler
import com.yandex.div.compose.images.ImageLoaderConfiguration
import com.yandex.div.core.expression.variables.DivVariableController
import com.yandex.div.data.Variable
import com.yandex.div.json.expressions.Expression
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div.test.data.data
import com.yandex.div.test.data.image
import com.yandex.div.test.data.uriExpression
import com.yandex.div2.DivData
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.runner.RunWith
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
    private val replacementLoaded = CompletableDeferred<Unit>()

    private var blockedUrl: String? = null
    private var observedImageId: String? = null
    private var imageLoaded = false

    private val imageLoaderConfiguration = object : ImageLoaderConfiguration {
        override fun applyComponents(builder: ComponentRegistry.Builder) {
            builder.add { chain ->
                val request = chain.request
                requests.add(request)
                if (request.data.toString() == blockedUrl) replacementLoaded.await()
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
            val loaded = LocalComponent.current.imageStateStorage.isLoaded(image)
            SideEffect {
                observedImageId = image.id
                imageLoaded = loaded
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
        blockedUrl = REPLACEMENT_URL
        var previewEvaluatedBeforeRequest: Boolean? = null
        val preview = object : Expression.ConstantExpression<String>(PREVIEW_URL) {
            override fun evaluate(resolver: ExpressionResolver): String {
                previewEvaluatedBeforeRequest = requests.none {
                    it.data.toString() == REPLACEMENT_URL
                }
                return super.evaluate(resolver)
            }
        }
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

    private fun setContent(data: State<DivData>) {
        rule.setContentWithDivContext(configuration) {
            DivView(data.value)
        }
    }
}

private const val IMAGE_URL = "https://divkit.tech/image.png"
private const val REPLACEMENT_URL = "https://divkit.tech/replacement.png"
private const val PREVIEW_URL = "https://divkit.tech/preview.png"
