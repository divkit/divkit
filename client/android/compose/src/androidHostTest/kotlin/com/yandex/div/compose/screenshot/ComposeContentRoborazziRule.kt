package com.yandex.div.compose.screenshot

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider.getApplicationContext
import coil3.toAndroidUri
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.LosslessWebPImageIoFormat
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziRule
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.provideRoborazziContext
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.TestReporter
import com.yandex.div.compose.actions.DivActionData
import com.yandex.div.compose.actions.DivActionHandlingContext
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.actions.DivCustomActionData
import com.yandex.div.compose.actions.DivExternalActionHandler
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.extensions.DivExtensionEnvironment
import com.yandex.div.compose.extensions.DivExtensionHandler
import com.yandex.div.model.DivData
import com.yandex.div.runtime.expression.evaluate
import com.yandex.div.test.crossplatform.SightActionRecorder
import com.yandex.div.test.images.LocalImageLoader
import com.yandex.div.test.model.expression
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import java.io.File

class ComposeContentRoborazziRule(failOnError: Boolean = true) : TestRule {

    private val environment = ScreenshotTestEnvironment()

    private val localImageLoader = LocalImageLoader(getApplicationContext<Context>().assets)

    val reporter = TestReporter().also { it.failOnError = failOnError }
    val sightActionRecorder = SightActionRecorder()
    val testScope get() = environment.testScope

    val divContext = DivContext(
        baseContext = getApplicationContext(),
        configuration = divConfiguration {
            actionHandler = TestActionHandler(sightActionRecorder)
            customViewFactories = testCustomViewFactories
            extensionHandlers = mapOf("markdown" to SolidBackgroundExtensionHandler())
            fontSourceProvider = TestFontSourceProvider()
            imageLoaderConfiguration = LocalImageLoaderConfiguration { localImageLoader.load(it.toAndroidUri()) }
            networkClient = LocalNetworkClient(getApplicationContext())
            reporter = this@ComposeContentRoborazziRule.reporter
        },
        debugConfiguration = environment.debugConfiguration
    )

    val composeRule = createComposeRule().apply {
        registerIdlingResource(
            object : IdlingResource {
                override val isIdleNow get() = environment.painterTracker.isIdle
            }
        )
    }

    lateinit var viewConfiguration: ViewConfiguration
        private set

    @OptIn(ExperimentalRoborazziApi::class)
    private val options = RoborazziOptions(
        compareOptions = screenshotCompareOptions,
        recordOptions = RoborazziOptions.RecordOptions(imageIoFormat = LosslessWebPImageIoFormat())
    )

    private val ruleChain = RuleChain.outerRule(composeRule)
        .around(RoborazziRule(RoborazziRule.Options(roborazziOptions = options)))

    override fun apply(base: Statement, description: Description): Statement =
        ruleChain.apply(base, description)

    fun setContent(configuration: ScreenshotTestConfiguration): DivData {
        val data = configuration.parseDivData()
        composeRule.setContent {
            viewConfiguration = LocalViewConfiguration.current
            ScreenshotContent(divContext, configuration, data)
        }
        return data
    }

    fun waitForIdle() {
        composeRule.waitForIdle()
    }

    @OptIn(ExperimentalRoborazziApi::class)
    fun captureScreenshot(
        fileName: String,
        target: SemanticsNodeInteraction? = null,
        roborazziOptions: RoborazziOptions = provideRoborazziContext().options,
    ) {
        val file = File("src/androidHostTest/screenshots/$fileName.webp")
        file.parentFile?.mkdirs()

        val node = target ?: let {
            val emptyView = composeRule.onNodeWithTag(EMPTY_VIEW_TAG)
            if (emptyView.isDisplayed()) emptyView else composeRule.onRoot()
        }

        node.captureRoboImage(file.path, roborazziOptions)
    }
}

private class SolidBackgroundExtensionHandler : DivExtensionHandler {
    @Composable
    override fun Content(
        modifier: Modifier,
        environment: DivExtensionEnvironment,
        content: @Composable (Modifier) -> Unit
    ) = content(modifier.background(Color.Red))
}

/**
 * Records the sight actions and handles the custom actions of the test scenarios.
 */
private class TestActionHandler(
    private val recorder: SightActionRecorder,
) : DivExternalActionHandler {
    override fun onActionTriggered(context: DivActionHandlingContext, action: DivActionData) {
        when (action.source) {
            DivActionSource.VISIBILITY, DivActionSource.DISAPPEAR ->
                recorder.record(action.id.orEmpty())
            else -> Unit
        }
    }

    override fun handleCustomAction(context: DivActionHandlingContext, action: DivCustomActionData) {
        val payload = action.payload ?: return
        if (payload.optString("type") == "change_color") {
            val color = expression(payload.getString("color")).evaluate(context.expressionResolver)
            val scope = action.scopeVariableSource ?: context.variableSource
            scope.getMutableVariable("color")?.set(color)
        }
    }
}
