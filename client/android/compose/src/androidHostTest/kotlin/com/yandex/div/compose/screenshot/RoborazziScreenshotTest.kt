package com.yandex.div.compose.screenshot

import com.yandex.div.test.SNAPSHOT_TEST_CASES_PATH
import com.yandex.div.test.ScreenshotTests
import com.yandex.div.test.chain
import com.yandex.div.test.composeDeviceScreenshotCases
import com.yandex.div.test.composeIgnoredScreenshotCases
import com.yandex.div.test.crossplatform.ParsingResult
import com.yandex.div.test.crossplatform.ParsingUtils
import org.junit.Rule
import org.junit.experimental.categories.Category
import org.junit.rules.ExternalResource
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test

/**
 * JVM-based snapshot test for the DivKit Compose renderer using Roborazzi.
 *
 * Verify against goldens:
 * ```
 * ./gradlew :compose:verifyRoborazziAndroidHostTest -Proborazzi-tests --tests "*.RoborazziScreenshotTest"
 * ```
 *
 * Record golden screenshots:
 * ```
 * ./gradlew :compose:verifyAndRecordRoborazziAndroidHostTest -Proborazzi-tests --tests "*.RoborazziScreenshotTest"
 * ```
 *
 * Use `-PdivkitTestFilter=div-text/font_weight.json` to select a single scenario.
 *
 * Goldens are stored in `src/androidHostTest/screenshots/RoborazziScreenshotTest/`
 * and committed to the repository.
 */
@Config(sdk = [35], qualifiers = "w360dp-h728dp-xxhdpi")
@Category(ScreenshotTests::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(ParameterizedRobolectricTestRunner::class)
class RoborazziScreenshotTest(
    parsingResult: ParsingResult<ScreenshotTestConfiguration>
) {
    private val configuration = parsingResult.getOrThrow()

    private val contentRule = ComposeContentRoborazziRule()

    @get:Rule
    val rules: TestRule = object : ExternalResource() {
        override fun before() {
            configuration.fontScale?.let(RuntimeEnvironment::setFontScale)
        }
    }.chain(contentRule)

    @Test
    fun test() {
        contentRule.run {
            setContent(configuration)
            waitForIdle()
            captureScreenshot("RoborazziScreenshotTest/${configuration.name}")
        }
    }

    companion object {

        // Cache cases because ParameterizedRobolectricTestRunner calls the provider repeatedly.
        private val cases =
            ParsingUtils.parseJsonFiles(SNAPSHOT_TEST_CASES_PATH) { file, json ->
                val fileName = file.getRelativeFileName(SNAPSHOT_TEST_CASES_PATH)
                if (fileName in composeDeviceScreenshotCases || fileName in composeIgnoredScreenshotCases) {
                    return@parseJsonFiles emptyList()
                }
                val configuration = ScreenshotTestConfiguration(
                    name = fileName.removeSuffix(".json"),
                    json = json
                )
                listOf(ParsingResult.Success(configuration))
            }

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        @Suppress("unused")
        fun cases() = cases
    }
}
