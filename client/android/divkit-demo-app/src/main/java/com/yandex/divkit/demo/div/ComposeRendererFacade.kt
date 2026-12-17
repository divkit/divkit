package com.yandex.divkit.demo.div

import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.yandex.div.DivDataTag
import com.yandex.div.compose.divConfiguration
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.extensions.pinchtozoom.PinchToZoomExtensionHandler
import com.yandex.div.compose.extensions.shimmer.ShimmerExtensionHandler
import com.yandex.div.compose.extensions.shine.ShineExtensionHandler
import com.yandex.div.compose.lottie.LottieExtensionHandler
import com.yandex.div.compose.video.viewbased.ViewBasedDivVideoPlayerFactory
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.expression.variables.DivVariableController
import com.yandex.div.core.json.asJsonObject
import com.yandex.div.model.Div
import com.yandex.div.model.DivGallery
import com.yandex.div.model.DivPager
import com.yandex.div.model.DivSize
import com.yandex.div.parser.json.DivKitJsonParser
import com.yandex.div.video.m3.ExoDivPlayerFactory
import com.yandex.div2.DivData
import com.yandex.div2.DivPatch
import com.yandex.divkit.demo.Container
import com.yandex.divkit.demo.R
import com.yandex.divkit.demo.font.ComposeFontSourceProvider
import kotlinx.coroutines.launch
import org.json.JSONException
import org.json.JSONObject
import com.yandex.div.compose.DivContext as ComposeDivContext
import com.yandex.div.compose.DivView as ComposeDivView
import com.yandex.div.model.DivData as ComposeData

@OptIn(InternalApi::class)
class ComposeRendererFacade(
    container: ViewGroup,
    variableController: DivVariableController
) : DemoRendererFacade {

    private val variables = ComposeHostVariables(variableController)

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
            networkClient = Container.ktorNetworkClient
            playerFactory = ViewBasedDivVideoPlayerFactory(ExoDivPlayerFactory(container.context))
            componentObserver = DemoComponentObserver()
            this.variableController = variables.controller
        }
    )

    private val composeView = ComposeView(platformContext).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        visibility = View.GONE
    }

    private val divData = mutableStateOf<ComposeData?>(null)

    init {
        container.addView(composeView, 0)
        composeView.setContent {
            DisposableEffect(Unit) {
                if (divData.value != null) variables.bind()
                onDispose { variables.unbind() }
            }
            CompositionLocalProvider(LocalContext provides divContext) {
                divData.value?.let { data ->
                    val scrollState =
                        rememberSaveable(data, saver = ScrollState.Saver) {
                            ScrollState(initial = 0)
                        }
                    val modifier =
                        if (divContext.needsOuterScroll(data)) {
                            Modifier.verticalScroll(scrollState)
                        } else {
                            Modifier
                        }
                    ComposeDivView(data = data, modifier = modifier)
                }
            }
        }
    }

    override val view: View = composeView

    override var currentData: DivData? = null
        private set

    override fun setData(data: DivData, tag: DivDataTag, document: JSONObject) {
        val parsed = document.parser().deserializeData(document.getJSONObject("card").asJsonObject())
        variables.bind()
        currentData = data
        divData.value = parsed
    }

    override fun performAction(action: String) {
        val data = divData.value ?: return
        val json = try {
            JSONObject(action)
        } catch (_: JSONException) {
            JSONObject().put("log_id", "menu_action").put("url", action)
        }
        val parsed = DivKitJsonParser.Builder().build().deserializeAction(json.asJsonObject())
        divContext.debugFeatures.performAction(data, parsed)
    }

    override fun applyPatch(
        divPatch: DivPatch,
        document: JSONObject,
        errorCallback: () -> Unit,
    ): Boolean {
        val data = divData.value ?: return false
        val scope = composeView.findViewTreeLifecycleOwner()?.lifecycleScope ?: return false
        scope.launch {
            if (divData.value !== data) return@launch
            val patch = document.parser().deserializePatch(document.getJSONObject("patch").asJsonObject())
            if (!divContext.patcher.applyPatch(data, patch)) errorCallback()
        }
        return true
    }

    override fun dismissTooltips() {
        // Not supported yet
    }

    override fun cleanup() {
        variables.unbind()
        currentData = null
        divData.value = null
    }
}

private fun JSONObject.parser(): DivKitJsonParser {
    val parser = DivKitJsonParser.Builder().build()
    optJSONObject("templates")?.let { parser.retainTemplates(it.asJsonObject()) }
    return parser
}

// The demo uses the same observable root and expression scope as DivView.
@Composable
@Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")
private fun ComposeDivContext.needsOuterScroll(data: ComposeData): Boolean {
    val viewContext = getViewContext(data)
    val root = viewContext.activeRootState?.div ?: return false
    val rootData = root.value()
    val height = rootData.height
    if (height is DivSize.MatchParent) return false
    val constrained = (height as? DivSize.WrapContent)?.value?.constrained ?: return true

    val component = viewContext.getOwnComponent(rootData, viewContext.rootLocalComponent)
    val isVerticalCollection =
        when (root) {
            is Div.Gallery ->
                root.value.orientation.observedValue(component) == DivGallery.Orientation.VERTICAL
            is Div.Pager ->
                root.value.orientation.observedValue(component) == DivPager.Orientation.VERTICAL
            else -> false
        }
    return !isVerticalCollection || !constrained.observedValue(component)
}
