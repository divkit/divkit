@file:OptIn(ExperimentalRoborazziApi::class, ExperimentalTestApi::class)

package com.yandex.div.compose.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.divConfiguration
import com.yandex.div.core.json.JsonObject
import com.yandex.div.test.SNAPSHOT_TEST_CASES_PATH
import com.yandex.div.test.composeIgnoredScreenshotCases
import com.yandex.div.test.composeIosIgnoredScreenshotCases
import com.yandex.div.test.crossplatform.isForIos
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.fail

// Window background of the Android screenshot tests.
private val windowBackground = Color(0xFFFAFAFA)

/**
 * Snapshot test for the DivKit Compose renderer on the iOS Simulator.
 *
 * Verify against goldens:
 * ```
 * ./gradlew :compose:verifyRoborazziIosSimulatorArm64
 * ```
 *
 * Record golden screenshots:
 * ```
 * ./gradlew :compose:recordRoborazziIosSimulatorArm64
 * ```
 *
 * Use `-PdivkitTestFilter=div-slider/with_stroke.json` to select a single scenario. These tasks
 * run the other iOS tests of the module too, because Roborazzi ignores `--tests` on iOS.
 *
 * Goldens are stored in `src/iosTest/screenshots/RoborazziScreenshotTest/`, with the same layout
 * as the Android ones in `src/androidHostTest/screenshots/`. They are separate, because the
 * platforms rasterize text differently.
 */
class RoborazziScreenshotTest {

    // kotlin.test has no parameterized tests, so one test runs all scenarios and reports
    // every failure at once.
    @Test
    fun test() {
        val filter = testEnvironment("DIVKIT_TEST_FILTER")
        val cases = findTestFiles(TEST_CASES_DIR)
            .filter { filter == null || it == filter }
            .filter { it !in composeIgnoredScreenshotCases && it !in composeIosIgnoredScreenshotCases }

        var executedCount = 0
        val failures = cases.mapNotNull { case ->
            runCatching {
                val json = JsonObject(readTestFile("$TEST_CASES_DIR/$case").decodeToString())
                if (json.isForIos) {
                    executedCount++
                    verify(case, json)
                }
            }.exceptionOrNull()?.let { "$case: ${it.message ?: it}" }
        }
        if (executedCount == 0 && failures.isEmpty()) fail("No scenarios match filter: $filter")
        if (failures.isNotEmpty()) {
            val summary = "${failures.size} scenarios failed, $executedCount executed"
            fail(failures.joinToString(separator = "\n\n", prefix = "$summary\n\n"))
        }
    }

    private fun verify(case: String, json: JsonObject) {
        val configuration = ScreenshotTestConfiguration(case.removeSuffix(".json"), json)
        val data = configuration.parseDivData()
        val environment = ScreenshotTestEnvironment()
        val divContext = DivContext(
            configuration = divConfiguration {
                fontSourceProvider = IosTestFontSourceProvider()
                imageLoaderConfiguration = LocalImageLoaderConfiguration(::loadTestImage)
                reporter = TestReporter()
            },
            debugConfiguration = environment.debugConfiguration,
        )

        // Matches the "w360dp-h728dp-xxhdpi" configuration of the Android screenshot tests.
        val density = Density(density = 3f, fontScale = configuration.fontScale ?: 1f)
        runSkikoComposeUiTest(size = Size(1080f, 2184f), density = density) {
            setContent {
                Box(Modifier.background(windowBackground)) {
                    ScreenshotContent(divContext, configuration, data)
                }
            }
            // Compose UI tests have no idling resources on iOS.
            waitUntil(timeoutMillis = IMAGE_TIMEOUT_MS) { environment.painterTracker.isIdle }
            waitForIdle()

            val name = "RoborazziScreenshotTest/${configuration.name}"
            val golden = testFilePath("src/iosTest/screenshots/$name.webp")
            val isEmpty = onAllNodes(hasTestTag(EMPTY_VIEW_TAG)).fetchSemanticsNodes().isNotEmpty()
            val node = if (isEmpty) onNodeWithTag(EMPTY_VIEW_TAG) else onRoot()
            node.captureRoboImage(this, golden, options(name.substringBeforeLast('/')))
        }
    }

    private fun options(directory: String) = RoborazziOptions(
        compareOptions = screenshotCompareOptions.copy(
            // Comparison images are named after the golden file only, without its directory.
            outputDirectoryPath = "build/outputs/roborazzi/ios/$directory",
        )
    )

    private companion object {
        const val TEST_CASES_DIR = "../../../test_data/$SNAPSHOT_TEST_CASES_PATH"
        const val IMAGE_TIMEOUT_MS = 10_000L
    }
}
