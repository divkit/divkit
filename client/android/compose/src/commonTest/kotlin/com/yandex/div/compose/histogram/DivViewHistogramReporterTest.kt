package com.yandex.div.compose.histogram

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.ComposeTestBase
import com.yandex.div.compose.DivView
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.drawFrame
import com.yandex.div.compose.setContentWithDivContext
import com.yandex.div.core.histogram.HistogramBridge
import com.yandex.div.core.histogram.HistogramFilter
import com.yandex.div.core.histogram.NoOpHistogramBridge
import com.yandex.div.test.model.data
import com.yandex.div.test.model.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.microseconds
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.DurationUnit
import kotlin.time.TestTimeSource
import kotlin.time.toDuration

@OptIn(ExperimentalTestApi::class)
class DivViewHistogramReporterTest : ComposeTestBase() {

    private val histogramBridge = RecordingHistogramBridge()
    private val timeSource = TestTimeSource()

    private val configuration = divConfiguration {
        histogramConfiguration = createConfiguration(isEnabled = true)
        reporter = TestReporter()
    }

    @Test
    fun `all cold metrics are reported`() = runComposeUiTest {
        val reporter = createReporter()

        setContent {
            reporter.measure(prepareDuration = 1.milliseconds) { modifier ->
                timeSource += 2.milliseconds
                Box(
                    modifier = modifier
                        .size(10.dp)
                        .then(OnAttachElement { timeSource += 8.milliseconds })
                        .drawWithContent {
                            drawContent()
                            timeSource += 128.milliseconds
                        }
                )
                remember {
                    timeSource += 4.milliseconds
                    Any()
                }
                SideEffect {
                    timeSource += 16.milliseconds
                }
                DisposableEffect(Unit) {
                    timeSource += 32.milliseconds
                    onDispose {}
                }
                LaunchedEffect(Unit) {
                    timeSource += 64.milliseconds
                }
            }
        }
        drawFrame()

        assertEquals(
            listOf(
                "DivCompose.Render.Prepare.Cold" to 1_000L,
                "DivCompose.Render.Composition.Cold" to 6_000L,
                "DivCompose.Render.ApplyChanges.Cold" to 8_000L,
                "DivCompose.Render.Effects.Cold" to 48_000L,
                "DivCompose.Render.Total.Cold" to 254_000L,
            ),
            histogramBridge.histograms
        )
    }

    @Test
    fun `total is not reported again when content is redrawn`() = runComposeUiTest {
        val reporter = createReporter()
        var drawDuration by mutableIntStateOf(8)

        setContent {
            reporter.measure(prepareDuration = 1.milliseconds) { modifier ->
                Box(
                    modifier = modifier
                        .size(10.dp)
                        .drawWithContent {
                            drawContent()
                            timeSource += drawDuration.milliseconds
                        }
                )
            }
        }
        drawFrame()

        runOnIdle { drawDuration = 16 }
        drawFrame()

        assertEquals(
            listOf("DivCompose.Render.Total.Cold" to 8_000L),
            histogramsWith("DivCompose.Render.Total.")
        )
    }

    @Test
    fun `all warm metrics are reported when modifier changes with the same data`() =
        runComposeUiTest {
            val data = data(text(text = "Text"))
            var modifier by mutableStateOf(Modifier.size(10.dp))

            setContentWithDivContext(configuration) {
                DivView(data = data, modifier = modifier)
            }
            drawFrame()

            runOnIdle {
                modifier = Modifier.size(20.dp)
            }
            drawFrame()

            assertEquals(
                listOf(
                    "DivCompose.Render.Prepare.Warm",
                    "DivCompose.Render.Composition.Warm",
                    "DivCompose.Render.ApplyChanges.Warm",
                    "DivCompose.Render.Effects.Warm",
                    "DivCompose.Render.Total.Warm",
                ),
                histogramsWith(".Warm").map { it.first }
            )
        }

    @Test
    fun `disposal of replaced content is reported in apply changes on recomposition`() =
        runComposeUiTest {
            val reporter = createReporter()

            setContent {
                reporter.measure(prepareDuration = 1.milliseconds) { modifier ->
                    Box(modifier = modifier.size(10.dp))
                    DisposableEffect(Unit) {
                        timeSource += 8.milliseconds
                        onDispose { timeSource += 4.milliseconds }
                    }
                }
            }
            drawFrame()

            histogramBridge.records.clear()

            reporter.forceRecomposition()
            drawFrame()

            assertEquals(
                listOf(
                    "DivCompose.Render.Prepare.Warm" to 1_000L,
                    "DivCompose.Render.Composition.Warm" to 0L,
                    "DivCompose.Render.ApplyChanges.Warm" to 4_000L,
                    "DivCompose.Render.Effects.Warm" to 8_000L,
                    "DivCompose.Render.Total.Warm" to 12_000L,
                ),
                histogramBridge.histograms
            )
        }

    @Test
    fun `prepare duration is reported for cold and warm renders`() = runComposeUiTest {
        val reporter = createReporter()
        var prepareDuration = 3.milliseconds

        setContent {
            reporter.measure(prepareDuration) { modifier ->
                Box(modifier = modifier.size(10.dp))
            }
        }
        drawFrame()

        prepareDuration = 5.milliseconds

        reporter.forceRecomposition()
        drawFrame()

        assertEquals(
            listOf(
                "DivCompose.Render.Prepare.Cold" to 3_000L,
                "DivCompose.Render.Prepare.Warm" to 5_000L,
            ),
            histogramsWith("DivCompose.Render.Prepare.")
        )
    }

    @Test
    fun `prepare is not reported by default`() = runComposeUiTest {
        val reporter = DivViewHistogramReporter(
            configuration = object : DivHistogramConfiguration {
                override val isEnabled = true
                override val componentName = ""
                override val histogramBridge = this@DivViewHistogramReporterTest.histogramBridge
            },
            timeSource = timeSource
        )

        setContent {
            reporter.measure(prepareDuration = 1.milliseconds) { modifier ->
                Box(modifier = modifier.size(10.dp))
            }
        }
        drawFrame()

        assertEquals(emptyList(), histogramsWith("DivCompose.Render.Prepare."))
    }

    @Test
    fun `prepare filter gets the component name`() = runComposeUiTest {
        val reporter = createReporter(
            componentName = "Card",
            prepareFilter = { it == "Card" }
        )

        setContent {
            reporter.measure(prepareDuration = 1.milliseconds) { modifier ->
                Box(modifier = modifier.size(10.dp))
            }
        }
        drawFrame()

        assertEquals(
            listOf("Card.DivCompose.Render.Prepare.Cold" to 1_000L),
            histogramsWith("DivCompose.Render.Prepare.")
        )
    }

    @Test
    fun `prepare filter gets null when component name is empty`() = runComposeUiTest {
        val reporter = createReporter(
            componentName = "",
            prepareFilter = { it == null }
        )

        setContent {
            reporter.measure(prepareDuration = 1.milliseconds) { modifier ->
                Box(modifier = modifier.size(10.dp))
            }
        }
        drawFrame()

        assertEquals(
            listOf("DivCompose.Render.Prepare.Cold" to 1_000L),
            histogramsWith("DivCompose.Render.Prepare.")
        )
    }

    @Test
    fun `content is composed without histograms when reporting is disabled`() = runComposeUiTest {
        val reporter = createReporter(isEnabled = false)

        setContent {
            reporter.measure(prepareDuration = 1.milliseconds) { modifier ->
                Box(
                    modifier = modifier
                        .size(10.dp)
                        .testTag("content")
                )
            }
        }
        drawFrame()

        reporter.forceRecomposition()
        drawFrame()

        onNodeWithTag("content").assertExists()
        assertEquals(emptyList(), histogramBridge.histograms)
    }

    @Test
    fun `HistogramBridge receives histogram bucket settings in microseconds`() = runComposeUiTest {
        val reporter = createReporter()

        setContent {
            reporter.measure(prepareDuration = 1234.microseconds) { modifier ->
                Box(modifier = modifier.size(10.dp))
            }
        }
        drawFrame()

        val name = "DivCompose.Render.Prepare.Cold"
        assertEquals(
            Histogram(
                name = name,
                duration = 1234,
                min = 1000,
                max = 10_000_000,
                unit = DurationUnit.MICROSECONDS,
                bucketCount = 50,
            ),
            histogramBridge.records.single { it.name == name },
        )
    }

    private fun histogramsWith(name: String): List<Pair<String, Long>> {
        return histogramBridge.histograms.filter { it.first.contains(name) }
    }

    private fun createReporter(
        isEnabled: Boolean = true,
        componentName: String = "",
        prepareFilter: HistogramFilter = HistogramFilter.ON,
    ): DivViewHistogramReporter {
        return DivViewHistogramReporter(
            configuration = createConfiguration(isEnabled, componentName, prepareFilter),
            timeSource = timeSource
        )
    }

    private fun createConfiguration(
        isEnabled: Boolean,
        componentName: String = "",
        prepareFilter: HistogramFilter = HistogramFilter.ON,
    ): DivHistogramConfiguration {
        return object : DivHistogramConfiguration {
            override val isEnabled = isEnabled
            override val componentName = componentName
            override val histogramBridge = this@DivViewHistogramReporterTest.histogramBridge
            override val prepareFilter = prepareFilter
        }
    }

    private data class Histogram(
        val name: String,
        val duration: Long,
        val min: Long,
        val max: Long,
        val unit: DurationUnit,
        val bucketCount: Int,
    )

    private class RecordingHistogramBridge : HistogramBridge by NoOpHistogramBridge() {
        val records = mutableListOf<Histogram>()
        val histograms: List<Pair<String, Long>>
            get() = records.map { it.name to it.duration.toDuration(it.unit).inWholeMicroseconds }

        override fun recordTimeHistogram(
            name: String,
            duration: Long,
            min: Long,
            max: Long,
            unit: DurationUnit,
            bucketCount: Int
        ) {
            records += Histogram(name, duration, min, max, unit, bucketCount)
        }
    }

    private data class OnAttachElement(
        private val onAttach: () -> Unit
    ) : ModifierNodeElement<OnAttachNode>() {
        override fun create() = OnAttachNode(onAttach)

        override fun update(node: OnAttachNode) = Unit
    }

    private class OnAttachNode(private val onAttach: () -> Unit) : Modifier.Node() {
        override fun onAttach() = onAttach.invoke()
    }
}
