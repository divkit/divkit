package com.yandex.divkit.demo.regression

import android.app.Activity
import android.content.Context
import android.view.ContextThemeWrapper
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import com.yandex.div.compose.DivContext
import com.yandex.div.compose.DivView as ComposeDivView
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.extensions.pinchtozoom.PinchToZoomExtensionHandler
import com.yandex.div.compose.extensions.shimmer.ShimmerExtensionHandler
import com.yandex.div.compose.extensions.shine.ShineExtensionHandler
import com.yandex.div.compose.histogram.DivHistogramConfiguration
import com.yandex.div.compose.lottie.LottieExtensionHandler
import com.yandex.div.compose.video.viewbased.ViewBasedDivVideoPlayerFactory
import com.yandex.div.lottie.CompositeDivLottieResourceLoader
import com.yandex.div.lottie.DivLottieAssetResourceLoader
import com.yandex.div.lottie.DivLottieRawResResourceLoader
import com.yandex.div.network.OkHttpDivNetworkClient
import com.yandex.div.video.m3.ExoDivPlayerFactory
import com.yandex.divkit.demo.Container
import com.yandex.divkit.demo.R
import com.yandex.divkit.demo.div.ChronometerViewFactory
import com.yandex.divkit.demo.div.CustomContainerViewFactory
import com.yandex.divkit.demo.div.CustomTextViewFactory
import com.yandex.divkit.demo.div.DemoComponentObserver
import com.yandex.divkit.demo.div.DemoDivLottieRawResProvider
import com.yandex.divkit.demo.div.NestedScrollViewFactory
import com.yandex.divkit.demo.div.histogram.LoggingHistogramBridge
import com.yandex.divkit.demo.font.ComposeFontSourceProvider
import com.yandex.divkit.regression.ScenarioLogDelegate
import com.yandex.divkit.regression.utils.AssetReader

class RegressionComposeViewCreator(context: Context) {
    private val assetReader = AssetReader(context)

    fun createView(
        activity: Activity,
        scenarioPath: String,
        logDelegate: ScenarioLogDelegate,
        onBound: (View) -> Unit,
    ) {
        val (templatesJson, cardJson) = assetReader.readScenarioJson(scenarioPath)
        val divData = mutableStateOf(parseDivData(templatesJson, cardJson))
        val platformContext = ContextThemeWrapper(activity, R.style.Div_Theme_Demo)
        val divContext = DivContext(
            baseContext = platformContext,
            configuration = divConfiguration {
                actionHandler = RegressionComposeActionHandler(assetReader, divData)
                animationsEnabledProvider = Container.animationsEnabledProvider
                customViewFactories = mapOf(
                    "old_custom_card_1" to CustomTextViewFactory(text = "Hi! I'm old card!"),
                    "old_custom_card_2" to CustomTextViewFactory(text = "Hi! I'm old as well!"),
                    "custom_card_with_min_size" to CustomTextViewFactory(text = "Text is placed in frame"),
                    "new_custom_card_1" to ChronometerViewFactory(),
                    "new_custom_card_2" to ChronometerViewFactory(),
                    "new_custom_container_1" to CustomContainerViewFactory(),
                    "nested_scroll_view" to NestedScrollViewFactory()
                )
                extensionHandlers = mapOf(
                    "lottie" to LottieExtensionHandler(
                        resourceLoader = CompositeDivLottieResourceLoader(
                            DivLottieAssetResourceLoader(
                                context = activity,
                                assetMapper = DemoDivLottieRawResProvider::provideAssetFile,
                            ),
                            DivLottieRawResResourceLoader(
                                context = activity,
                                rawResMapper = DemoDivLottieRawResProvider::provideRes,
                            ),
                        )
                    ),
                    "shimmer" to ShimmerExtensionHandler(),
                    "shine" to ShineExtensionHandler(),
                    "pinch-to-zoom" to PinchToZoomExtensionHandler(),
                )
                fontSourceProvider = ComposeFontSourceProvider()
                histogramConfiguration = DemoHistogramConfiguration
                componentObserver = DemoComponentObserver(logDelegate)
                networkClient = OkHttpDivNetworkClient(Container.httpClient)
                playerFactory = ViewBasedDivVideoPlayerFactory(ExoDivPlayerFactory(activity))
            }
        )
        val view = ComposeView(platformContext).apply {
            setContent {
                CompositionLocalProvider(LocalContext provides divContext) {
                    ComposeDivView(data = divData.value)
                }
            }
        }
        onBound(view)
    }
}

private object DemoHistogramConfiguration : DivHistogramConfiguration {
    override val isEnabled = true
    override val componentName = ""
    override val histogramBridge = LoggingHistogramBridge()
}
