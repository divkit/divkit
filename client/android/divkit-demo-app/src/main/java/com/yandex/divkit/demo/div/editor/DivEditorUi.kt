package com.yandex.divkit.demo.div.editor

import android.graphics.Bitmap
import android.view.View.GONE
import android.view.View.VISIBLE
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.yandex.div.DivDataTag
import com.yandex.div.core.json.JsonObject
import com.yandex.div2.DivData
import com.yandex.div2.DivPatch
import com.yandex.div2.DivSize
import com.yandex.divkit.demo.Container
import com.yandex.divkit.demo.databinding.ActivityDiv2ScenarioBinding
import com.yandex.divkit.demo.div.DemoGlobalVariablesController
import com.yandex.divkit.demo.div.DemoRendererFacade
import com.yandex.divkit.demo.div.Div2MetadataBottomSheet
import com.yandex.divkit.demo.div.editor.DivEditorScreenshot.takeScreenshot
import com.yandex.divkit.demo.div.editor.list.DivEditorAdapter
import com.yandex.divkit.demo.div.histogram.LoggingHistogramBridge

class DivEditorUi(
    private val activity: AppCompatActivity,
    private val binding: ActivityDiv2ScenarioBinding,
    private val globalVariables: DemoGlobalVariablesController,
    private val viewRenderer: DemoRendererFacade,
    private val composeRenderer: DemoRendererFacade,
    private val div2Adapter: DivEditorAdapter,
    private val metadataHost: Div2MetadataBottomSheet.MetadataHost,
    private val showRenderTime: Boolean,
) {

    private val metadataButton = binding.metadataButton
    private val failedTextMessage = binding.error
    private val divContainer = binding.singleContainer
    private val div2Recycler = binding.div2Recycler

    var onDiv2ViewDrawnListener: ((bitmap: Bitmap) -> Unit)? = null
    private var hasTemplates: Boolean = false

    private val composeActive: Boolean
        get() = isSingleCard && useComposeRenderer

    val activeRenderer: DemoRendererFacade
        get() = if (composeActive) composeRenderer else viewRenderer

    private val inactiveRenderer: DemoRendererFacade
        get() = if (composeActive) viewRenderer else composeRenderer

    var useComposeRenderer: Boolean = false
        set(value) {
            field = value
            if (!isSingleCard) return
            selectRenderer()
            activateSingleCard()
        }

    private var isSingleCard: Boolean = false
    private var lastDocument: JsonObject? = null
    private var lastDivData: DivData? = null
    private var lastDivDataTag: DivDataTag? = null

    private val debounceOnViewDrawObserver = DebounceOnViewDrawObserver {
        updateRenderTime()
        activity.takeScreenshot { screenshot: Bitmap ->
            onDiv2ViewDrawnListener?.invoke(screenshot)
        }
    }

    init {
        div2Recycler.layoutManager = LinearLayoutManager(activity)
        div2Recycler.adapter = div2Adapter
        viewRenderer.view.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val divData = viewRenderer.currentData ?: return@addOnLayoutChangeListener
            divContainer.doOnPreDraw { adjustContainerHeight(divData) }
        }
    }

    fun updateState(newState: DivEditorState) {
        when (newState) {
            is DivEditorState.InitialState -> showInitialState()
            is DivEditorState.LoadingState -> showLoadingState()
            is DivEditorState.DivReceivedState -> showDivReceivedState(newState)
            is DivEditorState.FailedState -> showFailedState(newState)
        }
    }

    fun setDivData(state: DivEditorState.DivReceivedState, tag: DivDataTag) {
        prepareDocument(state)
        val divData = state.divDataList.first()
        lastDocument = state.rawDiv
        lastDivData = divData
        lastDivDataTag = tag
        activeRenderer.setData(divData, tag, state.rawDiv)
        div2Adapter.clearList()
        activateSingleCard()
    }

    fun applyPatch(divPatch: DivPatch, document: JsonObject, errorCallback: () -> Unit) {
        if (isSingleCard) {
            activeRenderer.applyPatch(divPatch, document, errorCallback)
        } else {
            div2Adapter.applyPatch(divPatch, errorCallback)
        }
    }

    fun performAction(action: String) {
        if (isSingleCard) {
            activeRenderer.performAction(action)
        } else {
            div2Adapter.performAction(action)
        }
    }

    private fun activateSingleCard() {
        inactiveRenderer.deactivate()
        activeRenderer.activate(lastDivData, lastDivDataTag, lastDocument)
        activeRenderer.currentData?.let { adjustContainerHeight(it) }
    }

    private fun adjustContainerHeight(divData: DivData) {
        val rootHeight = divData.states.firstOrNull()?.div?.value()?.height
        val containerHeight = when (rootHeight) {
            is DivSize.MatchParent -> ViewGroup.LayoutParams.MATCH_PARENT
            else -> ViewGroup.LayoutParams.WRAP_CONTENT
        }
        if (divContainer.layoutParams.height != containerHeight) {
            divContainer.layoutParams.height = containerHeight
            divContainer.requestLayout()
        }
    }

    private fun showInitialState() {
        hideAll()
    }

    private fun updateRenderTime() {
        metadataHost.renderingTimeMessages.clear()
        val histogramBridge = Container.histogramConfiguration.histogramBridge.get()
            as LoggingHistogramBridge
        histogramBridge.getLastSavedHistogram("$DEMO_ACTIVITY_COMPONENT_NAME.$DIV_PARSING_DATA")?.let {
            metadataHost.renderingTimeMessages.put(DIV_PARSING_DATA, it)
        }
        if (hasTemplates) {
            histogramBridge.getLastSavedHistogram("$DEMO_ACTIVITY_COMPONENT_NAME.$DIV_PARSING_TEMPLATES")?.let {
                metadataHost.renderingTimeMessages.put(DIV_PARSING_TEMPLATES, it)
            }
        }
        histogramBridge.getLastSavedHistogram("$DEMO_ACTIVITY_COMPONENT_NAME.$DIV_RENDER_TOTAL")?.let {
            metadataHost.renderingTimeMessages.put(DIV_RENDER_TOTAL, it)
        }

        if (showRenderTime) {
            metadataButton.visibility = VISIBLE
        } else {
            metadataButton.visibility = GONE
            return
        }
    }

    private fun showLoadingState() {
        hideAll()
        failedTextMessage.visibility = VISIBLE
        metadataHost.renderingTimeMessages.clear()
        metadataButton.visibility = GONE
        failedTextMessage.text = "Loading..."
    }

    private fun showFailedState(failedState: DivEditorState.FailedState) {
        hideAll()
        failedTextMessage.visibility = VISIBLE
        failedTextMessage.text = failedState.message
        debounceOnViewDrawObserver.onDraw()
    }

    private fun showDivReceivedState(state: DivEditorState.DivReceivedState) {
        hideAll()

        if (state.isSingleCard) {
            setDivData(state, DivDataTag(state.divDataList.first().logId))
        } else {
            prepareDocument(state)
            viewRenderer.cleanup()
            composeRenderer.cleanup()
            div2Adapter.setList(state.divDataList)
            div2Recycler.viewTreeObserver.addOnDrawListener(debounceOnViewDrawObserver)
        }

        // Make sure onDiv2ViewDrawnListener called, even if div2View not going to be drawn.
        debounceOnViewDrawObserver.onDraw()
    }

    private fun prepareDocument(state: DivEditorState.DivReceivedState) {
        isSingleCard = state.isSingleCard
        hasTemplates = state.rawDiv.has("templates")
        selectRenderer()
        globalVariables.updateVariables(state.variables)
    }

    private fun selectRenderer() {
        globalVariables.selectRenderer(composeActive)
        binding.scrollView2.isVisible = !composeActive
        binding.composeContainer.isVisible = composeActive
        div2Recycler.isVisible = !isSingleCard
    }

    private fun hideAll() {
        metadataButton.visibility = GONE
        failedTextMessage.visibility = GONE
        viewRenderer.view.visibility = GONE
        composeRenderer.view.visibility = GONE
        divContainer.viewTreeObserver.removeOnDrawListener(debounceOnViewDrawObserver)
    }
}
