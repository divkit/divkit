package com.yandex.divkit.demo.div

import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.yandex.div.DivDataTag
import com.yandex.div.compose.DivContext as ComposeDivContext
import com.yandex.div.compose.DivView as ComposeDivView
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.extensions.pinchtozoom.PinchToZoomExtensionHandler
import com.yandex.div.compose.extensions.shimmer.ShimmerExtensionHandler
import com.yandex.div.compose.extensions.shine.ShineExtensionHandler
import com.yandex.div.compose.lottie.LottieExtensionHandler
import com.yandex.div.compose.video.viewbased.ViewBasedDivVideoPlayerFactory
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.expression.variables.DivVariableController
import com.yandex.div.data.DivParsingEnvironment
import com.yandex.div.json.ParsingErrorLogger
import com.yandex.div.network.OkHttpDivNetworkClient
import com.yandex.div.video.m3.ExoDivPlayerFactory
import com.yandex.div2.DivAction
import com.yandex.div2.DivData
import com.yandex.div2.DivPatch
import com.yandex.divkit.demo.Container
import com.yandex.divkit.demo.R
import com.yandex.divkit.demo.font.ComposeFontSourceProvider
import kotlinx.coroutines.launch
import org.json.JSONException
import org.json.JSONObject

@OptIn(InternalApi::class)
class ComposeRendererFacade(
    container: ViewGroup,
    variableController: DivVariableController
) : DemoRendererFacade {

    private val hostVariableController = variableController

    private val platformContext = ContextThemeWrapper(container.context, R.style.Div_Theme_Demo)

    private val divContext = ComposeDivContext(
        baseContext = platformContext,
        configuration = divConfiguration {
            animationsEnabledProvider = Container.animationsEnabledProvider
            extensionHandlers = mapOf(
                "lottie" to LottieExtensionHandler(),
                "shimmer" to ShimmerExtensionHandler(),
                "shine" to ShineExtensionHandler(),
                "pinch-to-zoom" to PinchToZoomExtensionHandler(),
            )
            fontSourceProvider = ComposeFontSourceProvider()
            networkClient = OkHttpDivNetworkClient(Container.httpClient)
            playerFactory = ViewBasedDivVideoPlayerFactory(ExoDivPlayerFactory(container.context))
            componentObserver = DemoComponentObserver()
            this.variableController = hostVariableController
        }
    )

    private val composeView = ComposeView(platformContext).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        visibility = View.GONE
    }

    private val divData = mutableStateOf<DivData?>(null)

    init {
        container.addView(composeView, 0)
        composeView.setContent {
            CompositionLocalProvider(LocalContext provides divContext) {
                divData.value?.let { data ->
                    ComposeDivView(data = data)
                }
            }
        }
    }

    override val view: View = composeView

    override val currentData: DivData? get() = divData.value

    override fun setData(data: DivData, tag: DivDataTag) {
        divData.value = data
    }

    override fun performAction(action: String) {
        val data = divData.value ?: return
        try {
            val divAction = DivAction(parsingEnvironment, JSONObject(action))
            divContext.debugFeatures.performAction(data, divAction)
        } catch (_: JSONException) {
            val jsonAction = JSONObject().apply {
                put("log_id", "menu_action")
                put("url", action.toUri().toString())
            }
            val divAction = DivAction(parsingEnvironment, jsonAction)
            divContext.debugFeatures.performAction(data, divAction)
        }
    }

    override fun applyPatch(divPatch: DivPatch, errorCallback: () -> Unit): Boolean {
        val data = divData.value ?: return false
        val scope = composeView.findViewTreeLifecycleOwner()?.lifecycleScope ?: return false
        scope.launch {
            if (divData.value !== data) return@launch
            if (!divContext.patcher.applyPatch(data, divPatch)) errorCallback()
        }
        return true
    }

    override fun dismissTooltips() {
        // Not supported yet
    }

    override fun cleanup() {
        divData.value = null
    }
}

private val parsingEnvironment = DivParsingEnvironment(ParsingErrorLogger.LOG)
