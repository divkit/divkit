package com.yandex.divkit.demo.screenshot

import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams
import android.widget.Chronometer
import android.widget.EditText
import androidx.core.view.children
import com.yandex.div.core.Div2Context
import com.yandex.div.core.DivKit
import com.yandex.div.core.DivViewFacade
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.json.asOrgJsonObject
import com.yandex.div.core.view2.Div2View
import com.yandex.div.data.DivParsingEnvironment
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div.render.common.animation.DivAnimationsEnabledProvider
import com.yandex.div.test.crossplatform.SightActionRecorder
import com.yandex.div2.DivData
import com.yandex.div2.DivSightAction
import com.yandex.divkit.demo.Container
import com.yandex.divkit.demo.div.DemoDivActionHandler
import com.yandex.divkit.demo.div.divContext
import com.yandex.divkit.demo.settings.Preferences
import kotlinx.coroutines.flow.MutableStateFlow

class DivScreenshotActivity : DivDataScreenshotActivity() {

    private lateinit var divContext: Div2Context
    private var assertionsEnabled = false

    var imageLoaderName = IMAGE_LOADER_LOCAL

    lateinit var divView: Div2View
        private set

    lateinit var sightActionRecorder: SightActionRecorder
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        assertionsEnabled = DivKit.isAssertionsEnabled()
        DivKit.enableAssertions(false)
    }

    override fun prepare() {
        setImageLoader()
        sightActionRecorder = SightActionRecorder()
        divContext = divContext(activity = this, isRiveEnabled = false) {
            actionHandler(SightActionRecordingHandler(sightActionRecorder))
            animationsEnabledProvider(DisabledAnimationsProvider)
        }
        divView = Div2View(divContext)
        setContentView(divView)
    }

    override fun setDivData(json: JsonObject) {
        val divData = parseScreenshotCard(json)
        Div2ViewFactory(divContext).bindViewByConfig(divView, divData) { it.onBound(json) }
    }

    override fun cleanup() {
        divView.cleanup()
        Container.imageLoaderOverride = null
        LocalNetworkInterceptor.stop()
    }

    override fun onDestroy() {
        super.onDestroy()
        DivKit.enableAssertions(assertionsEnabled)
    }

    private fun setImageLoader() {
        val loader = when (imageLoaderName) {
            IMAGE_LOADER_COIL, IMAGE_LOADER_LOCAL -> Preferences.ImageLoaderOption.COIL
            IMAGE_LOADER_GLIDE -> Preferences.ImageLoaderOption.GLIDE
            else -> return
        }
        val local = imageLoaderName == IMAGE_LOADER_LOCAL
        Container.imageLoaderOverride = Container.createImageLoader(
            loader = loader,
            useOnlyLocalImages = local,
        )
        if (local) LocalNetworkInterceptor.start(applicationContext.assets) else LocalNetworkInterceptor.stop()
    }

    private fun Div2View.onBound(testCase: JsonObject) {
        val matchParentWidth = getChildAt(0)?.layoutParams?.width == LayoutParams.MATCH_PARENT
        layoutParams?.width = if (matchParentWidth) {
            LayoutParams.MATCH_PARENT
        } else {
            LayoutParams.WRAP_CONTENT
        }

        val matchParentHeight = getChildAt(0)?.layoutParams?.height == LayoutParams.MATCH_PARENT
        layoutParams?.height = if (matchParentHeight) {
            LayoutParams.MATCH_PARENT
        } else {
            LayoutParams.WRAP_CONTENT
        }

        tag = SCREENSHOT_VIEW_TAG
        removeAutofocusForOldApis()
        hideCursor()
        stopChronometers()
        applyConfiguration(testCase)
        requestLayout()
    }

    private fun ViewGroup.stopChronometers() {
        for (child in children) {
            (child as? Chronometer)?.stop()
            (child as? ViewGroup)?.stopChronometers()
        }
    }

    private fun ViewGroup.hideCursor() {
        for (child in children) {
            if (child is EditText) {
                child.isCursorVisible = false
                // Preserve the key listener that input masks restore when updating.
                child.setRawInputType(child.inputType or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
            } else {
                (child as? ViewGroup)?.hideCursor()
            }
        }
    }

    private fun View.applyConfiguration(testCase: JsonObject) {
        ScreenshotTestConfiguration.from(testCase).applyTo(this)
    }

    companion object {
        const val SCREENSHOT_VIEW_TAG = "screenshot_view"

        const val IMAGE_LOADER_GLIDE = "glide"
        const val IMAGE_LOADER_COIL = "coil"
        const val IMAGE_LOADER_LOCAL = "local"
    }
}

internal fun parseScreenshotCard(json: JsonObject): DivData {
    val configuration = ScreenshotTestConfiguration.from(json)
    val divJson = json.optObject("div_data") ?: json
    val cardJson = divJson.getObject("card")
    val environment = DivParsingEnvironment(configuration.parsingErrorLogger)
    divJson.optObject("templates")?.let { environment.parseTemplates(it.asOrgJsonObject()) }
    return DivData(environment, cardJson.asOrgJsonObject())
}

private object DisabledAnimationsProvider : DivAnimationsEnabledProvider {
    override val animationsEnabled = MutableStateFlow(false)
}

// Div2Logger receives only sight actions that no handler handled, so record them here.
// DivVisibilityActionDispatcher calls this overload because useActionUid is false.
private class SightActionRecordingHandler(
    private val recorder: SightActionRecorder,
) : DemoDivActionHandler(Container.uriHandler) {
    override fun handleAction(
        action: DivSightAction,
        view: DivViewFacade,
        resolver: ExpressionResolver,
    ): Boolean {
        recorder.record(action.logId?.evaluate(resolver).orEmpty())
        return super.handleAction(action, view, resolver)
    }
}
