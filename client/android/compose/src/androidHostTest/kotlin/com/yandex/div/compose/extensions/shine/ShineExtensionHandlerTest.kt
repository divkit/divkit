package com.yandex.div.compose.extensions.shine

import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.ComponentRegistry
import coil3.asImage
import coil3.request.SuccessResult
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actionData
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.images.ImageLoaderConfiguration
import com.yandex.div.compose.setContent
import com.yandex.div.core.expression.variables.DivVariableController
import com.yandex.div.data.Variable
import com.yandex.div.test.data.container
import com.yandex.div.test.data.data
import com.yandex.div.test.data.image
import com.yandex.div.test.data.visibilityExpression
import com.yandex.div2.Div
import com.yandex.div2.DivExtension
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Rule
import org.junit.runner.RunWith
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class ShineExtensionHandlerTest {

    private val durationScale = object : MotionDurationScale {
        override var scaleFactor = 1f
    }

    @get:Rule
    val rule = createComposeRule(effectContext = durationScale)

    private val externalActionHandler = TestExternalActionHandler()
    private val isPaused = MutableStateFlow(false)
    private val visibility = Variable.StringVariable("visibility", "visible")

    private val imageLoaderConfiguration = object : ImageLoaderConfiguration {
        override fun applyComponents(builder: ComponentRegistry.Builder) {
            builder.add { chain ->
                SuccessResult(image = createBitmap(1, 1).asImage(), request = chain.request)
            }
        }
    }

    private val configuration = divConfiguration {
        actionHandler = externalActionHandler
        extensionHandlers = mapOf("shine" to ShineExtensionHandler(isPaused))
        imageLoaderConfiguration = this@ShineExtensionHandlerTest.imageLoaderConfiguration
        reporter = TestReporter()
        variableController = DivVariableController().apply { declare(visibility) }
    }

    @Test
    fun `cycle start actions run once per cycle`() {
        rule.setContent(
            configuration = configuration,
            data = data(shineImage(imageUrl = IMAGE_URL)),
        )

        rule.runOnIdle {
            assertEquals(List(CYCLE_COUNT) { cycleAction }, externalActionHandler.handledActions)
        }
    }

    @Test
    fun `shine starts on preview`() {
        rule.setContent(
            configuration = configuration,
            data = data(shineImage(preview = PREVIEW)),
        )

        rule.runOnIdle {
            assertEquals(List(CYCLE_COUNT) { cycleAction }, externalActionHandler.handledActions)
        }
    }

    @Test
    fun `paused shine does not start cycles until resumed`() {
        isPaused.value = true

        rule.setContent(
            configuration = configuration,
            data = data(shineImage(imageUrl = IMAGE_URL)),
        )

        rule.runOnIdle {
            assertEquals(emptyList(), externalActionHandler.handledActions)
            isPaused.value = false
        }
        rule.runOnIdle {
            assertEquals(List(CYCLE_COUNT) { cycleAction }, externalActionHandler.handledActions)
        }
    }

    @Test
    fun `zero duration scale does not start cycles`() {
        durationScale.scaleFactor = 0f

        rule.setContent(
            configuration = configuration,
            data = data(shineImage(imageUrl = IMAGE_URL)),
        )

        rule.runOnIdle {
            assertEquals(emptyList(), externalActionHandler.handledActions)
        }
    }

    @Test
    fun `shine does not start cycles while parent is invisible`() {
        visibility.set("invisible")

        rule.setContent(
            configuration = configuration,
            data = data(
                container(
                    visibility = visibilityExpression("@{visibility}"),
                    items = listOf(shineImage(imageUrl = IMAGE_URL)),
                )
            ),
        )

        rule.runOnIdle {
            assertEquals(emptyList(), externalActionHandler.handledActions)
            visibility.set("visible")
        }
        rule.runOnIdle {
            assertEquals(List(CYCLE_COUNT) { cycleAction }, externalActionHandler.handledActions)
        }
    }

    @Test
    fun `removing one copy of an image keeps shine on the other copy`() {
        isPaused.value = true
        val image = shineImage(imageUrl = IMAGE_URL)

        rule.setContent(
            configuration = configuration,
            data = data(
                container(
                    items = listOf(
                        container(
                            visibility = visibilityExpression("@{visibility}"),
                            items = listOf(image),
                        ),
                        image,
                    )
                )
            ),
        )

        rule.runOnIdle { visibility.set("gone") }
        rule.runOnIdle { isPaused.value = false }
        rule.runOnIdle {
            assertEquals(List(CYCLE_COUNT) { cycleAction }, externalActionHandler.handledActions)
        }
    }

    private fun shineImage(imageUrl: String? = null, preview: String? = null): Div {
        val params = JSONObject()
            .put("duration", 100)
            .put("interval", 100)
            .put("delay", 50)
            .put("cycle_count", CYCLE_COUNT)
            .put(
                "on_cycle_start_actions",
                JSONArray().put(JSONObject().put("log_id", "cycle").put("url", CYCLE_URL))
            )
        return image(
            extensions = listOf(DivExtension(id = "shine", params = params)),
            imageUrl = imageUrl,
            preview = preview,
        )
    }

    private val cycleAction = actionData(
        id = "cycle",
        source = DivActionSource.EXTERNAL,
        url = CYCLE_URL,
    )

    private companion object {
        const val CYCLE_COUNT = 2
        const val CYCLE_URL = "test://cycle"
        const val IMAGE_URL = "https://example.com/image.png"
        const val PREVIEW = "AAAA"
    }
}
