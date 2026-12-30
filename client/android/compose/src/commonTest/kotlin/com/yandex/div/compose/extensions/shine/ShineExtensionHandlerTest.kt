package com.yandex.div.compose.extensions.shine

import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.TestExternalActionHandler
import com.yandex.div.compose.TestImageLoaderConfiguration
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actionData
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.setDivContent
import com.yandex.div.model.Div
import com.yandex.div.model.DivExtension
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import com.yandex.div.test.model.container
import com.yandex.div.test.model.data
import com.yandex.div.test.model.image
import com.yandex.div.test.model.jsonArray
import com.yandex.div.test.model.jsonObject
import com.yandex.div.test.model.visibilityExpression
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ShineExtensionHandlerTest : ComposeTestBase() {

    private val durationScale = object : MotionDurationScale {
        override var scaleFactor = 1f
    }

    private val externalActionHandler = TestExternalActionHandler()
    private val isPaused = MutableStateFlow(false)
    private val visibility = Variable.StringVariable("visibility", "visible")

    private val configuration = divConfiguration {
        actionHandler = externalActionHandler
        extensionHandlers = mapOf("shine" to ShineExtensionHandler(isPaused))
        imageLoaderConfiguration = TestImageLoaderConfiguration()
        reporter = TestReporter()
        variableController = DivVariableController().apply { declare(visibility) }
    }

    @Test
    fun `cycle start actions run once per cycle`() = runShineTest {
        setDivContent(
            configuration = configuration,
            data = data(shineImage(imageUrl = IMAGE_URL)),
        )

        runOnIdle {
            assertEquals(List(CYCLE_COUNT) { cycleAction }, externalActionHandler.handledActions)
        }
    }

    @Test
    fun `shine starts on preview`() = runShineTest {
        setDivContent(
            configuration = configuration,
            data = data(shineImage(preview = PREVIEW)),
        )

        runOnIdle {
            assertEquals(List(CYCLE_COUNT) { cycleAction }, externalActionHandler.handledActions)
        }
    }

    @Test
    fun `paused shine does not start cycles until resumed`() = runShineTest {
        isPaused.value = true

        setDivContent(
            configuration = configuration,
            data = data(shineImage(imageUrl = IMAGE_URL)),
        )

        runOnIdle {
            assertEquals(emptyList(), externalActionHandler.handledActions)
            isPaused.value = false
        }
        runOnIdle {
            assertEquals(List(CYCLE_COUNT) { cycleAction }, externalActionHandler.handledActions)
        }
    }

    @Test
    fun `zero duration scale does not start cycles`() = runShineTest {
        durationScale.scaleFactor = 0f

        setDivContent(
            configuration = configuration,
            data = data(shineImage(imageUrl = IMAGE_URL)),
        )

        runOnIdle {
            assertEquals(emptyList(), externalActionHandler.handledActions)
        }
    }

    @Test
    fun `shine does not start cycles while parent is invisible`() = runShineTest {
        visibility.set("invisible")

        setDivContent(
            configuration = configuration,
            data = data(
                container(
                    visibility = visibilityExpression("@{visibility}"),
                    items = listOf(shineImage(imageUrl = IMAGE_URL)),
                )
            ),
        )

        runOnIdle {
            assertEquals(emptyList(), externalActionHandler.handledActions)
            visibility.set("visible")
        }
        runOnIdle {
            assertEquals(List(CYCLE_COUNT) { cycleAction }, externalActionHandler.handledActions)
        }
    }

    @Test
    fun `removing one copy of an image keeps shine on the other copy`() = runShineTest {
        isPaused.value = true
        val image = shineImage(imageUrl = IMAGE_URL)

        setDivContent(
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

        runOnIdle { visibility.set("gone") }
        runOnIdle { isPaused.value = false }
        runOnIdle {
            assertEquals(List(CYCLE_COUNT) { cycleAction }, externalActionHandler.handledActions)
        }
    }

    private fun runShineTest(block: ComposeUiTest.() -> Unit) =
        runComposeUiTest(effectContext = durationScale) { block() }

    private fun shineImage(imageUrl: String? = null, preview: String? = null): Div {
        val params = jsonObject(
            "duration" to 100,
            "interval" to 100,
            "delay" to 50,
            "cycle_count" to CYCLE_COUNT,
            "on_cycle_start_actions" to jsonArray(jsonObject("log_id" to "cycle", "url" to CYCLE_URL)),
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
