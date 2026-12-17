package com.yandex.div.compose.views.transition

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntSize
import com.yandex.div.compose.context.DivViewContext
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.views.DivVisibilityState
import com.yandex.div.model.Div
import com.yandex.div.model.DivBase
import com.yandex.div.model.DivTransitionTrigger
import com.yandex.div.model.DivVisibility
import com.yandex.div.model.expression.ConstantExpression
import com.yandex.div.runtime.expression.evaluate

internal class StateChangeTransitionScope(
    val enterScope: AnimatedVisibilityScope,
    val exitScope: AnimatedVisibilityScope,
    val enteringIds: Set<String>,
    val exitingIds: Set<String>,
    val boundaryVisibility: DivVisibilityState,
    val commonIds: Set<String> = emptySet(),
    val transitionState: StateChangeTransitionState = StateChangeTransitionState(),
    val scene: StateChangeTransitionScene = StateChangeTransitionScene(),
    val trigger: DivTransitionTrigger = DivTransitionTrigger.STATE_CHANGE,
)

internal class StateChangeTransitionState(val boundsMatching: StateChangeBoundsMatching? = null) {
    private val currentValues = mutableMapOf<String, StateChangeVisualState>()
    private val exitValues = mutableMapOf<String, StateChangeVisualState>()
    private val currentLayouts = mutableMapOf<String, StateChangeLayoutState>()
    private val exitLayouts = mutableMapOf<String, StateChangeLayoutState>()
    private val renderedIdCounts = mutableMapOf<String, Int>()
    private val overlayLayers = mutableStateListOf<StateChangeOverlay>()
    private val overlayIndices = mutableMapOf<Any, Int>()
    val snapshots = StateChangeSnapshotCache()

    fun updateCurrent(id: String, values: StateChangeVisualState) {
        currentValues[id] = values
    }

    fun captureExitValues(ids: Set<String>) {
        ids.forEach { id ->
            currentValues[id]?.let { exitValues[id] = it }
            (currentLayouts[id] ?: snapshots.layout(id))?.let { exitLayouts[id] = it }
        }
    }

    fun getExitValues(id: String): StateChangeVisualState? = exitValues[id]

    fun updateCurrentLayout(id: String, layout: StateChangeLayoutState) {
        currentLayouts[id] = layout
    }

    fun getExitLayout(id: String): StateChangeLayoutState? = exitLayouts[id]

    fun registerRenderedId(id: String) {
        val count = (renderedIdCounts[id] ?: 0) + 1
        renderedIdCounts[id] = count
        boundsMatching?.onTargetCountChanged(id, count)
    }

    fun unregisterRenderedId(id: String) {
        val remainingCount = (renderedIdCounts[id] ?: 0) - 1
        boundsMatching?.onTargetCountChanged(id, remainingCount)
        if (remainingCount > 0) {
            renderedIdCounts[id] = remainingCount
        } else {
            renderedIdCounts -= id
        }
    }

    val uniqueRenderedIds: Set<String> get() = renderedIdCounts.filterValues { it == 1 }.keys

    /** Settles bounds matching on the first placed tree, once no content defers it. */
    fun finishBoundsMatching() {
        val matching = boundsMatching?.takeUnless { it.isFinished || it.isDeferred } ?: return
        // The first placed incoming tree includes builder items.
        matching.finish(uniqueRenderedIds)
    }

    val renderedIds: Set<String> get() = renderedIdCounts.keys.toSet()

    fun registerOverlay(id: String, owner: Any, layer: GraphicsLayer, visualState: StateChangeVisualState) {
        val overlay = StateChangeOverlay(id, owner, layer, visualState)
        val index = overlayIndices[owner]
        if (index == null) {
            overlayIndices[owner] = overlayLayers.size
            overlayLayers += overlay
        } else {
            overlayLayers[index] = overlay
        }
    }

    fun unregisterOverlays(ids: Set<String>) {
        if (ids.isEmpty()) return

        overlayLayers.removeAll { it.id in ids }
        overlayIndices.clear()
        overlayLayers.forEachIndexed { index, overlay -> overlayIndices[overlay.owner] = index }
        snapshots.remove(ids)
    }

    fun overlayLayers(): List<StateChangeOverlay> = overlayLayers
}

internal data class StateChangeOverlay(
    val id: String,
    val owner: Any,
    val layer: GraphicsLayer,
    val visualState: StateChangeVisualState,
)

internal class StateChangeTransitionScene(val lookaheadScope: LookaheadScope? = null) {
    var coordinates: LayoutCoordinates? = null
        private set
    var size by mutableStateOf(IntSize.Zero)
        private set
    var positionInRoot = Offset.Zero
        private set

    fun update(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
        size = coordinates.size
        positionInRoot = coordinates.positionInRoot()
    }
}

@Immutable
internal data class StateChangeTransitionContext(
    val scope: StateChangeTransitionScope? = null,
    val contentActive: Boolean = true,
    val contentVisible: Boolean = true,
    val overlayCaptured: Boolean = false,
    val snapshotParent: StateChangeSnapshotNode? = null,
)

internal val LocalStateChangeTransitionContext =
    compositionLocalOf { StateChangeTransitionContext() }

internal fun Div?.containsStateChangeTransitions(): Boolean {
    val div = this ?: return false
    with(div.value()) {
        if (transitionIn != null || transitionOut != null) return true
    }
    return when (div) {
        is Div.Container -> div.value.items.orEmpty().any { it.containsStateChangeTransitions() }
        is Div.Grid -> div.value.items.orEmpty().any { it.containsStateChangeTransitions() }
        is Div.Custom,
        is Div.Gallery,
        is Div.GifImage,
        is Div.Image,
        is Div.Indicator,
        is Div.Input,
        is Div.Pager,
        is Div.Select,
        is Div.Separator,
        is Div.Slider,
        is Div.State,
        is Div.Switch,
        is Div.Tabs,
        is Div.Text,
        is Div.Video -> false
    }
}

@Immutable
internal data class StateChangeVisualState(
    val alpha: Float,
    val scale: Float = 1f,
    val pivotX: Float = 0.5f,
    val pivotY: Float = 0.5f,
    val translationX: Float = 0f,
    val translationY: Float = 0f,
)

internal data class SlideGeometry(
    val sceneSize: IntSize,
    val bounds: ElementBounds,
)

internal data class StateChangeLayoutState(
    val sceneSize: IntSize,
    val bounds: ElementBounds,
    val positionInRoot: Offset,
) {
    val slideGeometry = SlideGeometry(sceneSize, bounds)
}

internal data class ElementBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
) {
    constructor(position: Offset, size: IntSize) : this(
        left = position.x,
        top = position.y,
        width = size.width.toFloat(),
        height = size.height.toFloat(),
    )

    val right: Float get() = left + width
    val bottom: Float get() = top + height

    companion object {
        val Zero = ElementBounds(0f, 0f, 0f, 0f)
    }
}

internal fun Div?.visibleStateTransitionIds(
    divViewContext: DivViewContext,
    parentComponent: DivLocalComponent,
): Set<String> = buildSet {
    this@visibleStateTransitionIds?.collectVisibleStateTransitionIds(
        destination = this,
        divViewContext = divViewContext,
        parentComponent = { parentComponent },
    )
}

private fun Div.collectVisibleStateTransitionIds(
    destination: MutableSet<String>,
    divViewContext: DivViewContext,
    parentComponent: () -> DivLocalComponent,
) {
    val data = value()
    val localComponent = data.stateTransitionComponentProvider(divViewContext, parentComponent)
    val visibility = when (val expression = data.visibility) {
        is ConstantExpression -> expression.value
        else -> expression.evaluate(localComponent().expressionResolver)
    }
    if (visibility != DivVisibility.VISIBLE) return

    data.id?.let(destination::add)

    when (this) {
        is Div.Container -> value.items.orEmpty().forEach {
            it.collectVisibleStateTransitionIds(destination, divViewContext, localComponent)
        }
        is Div.Gallery -> value.items.orEmpty().forEach {
            it.collectVisibleStateTransitionIds(destination, divViewContext, localComponent)
        }
        is Div.Grid -> value.items.orEmpty().forEach {
            it.collectVisibleStateTransitionIds(destination, divViewContext, localComponent)
        }
        is Div.Pager -> value.items.orEmpty().forEach {
            it.collectVisibleStateTransitionIds(destination, divViewContext, localComponent)
        }
        is Div.Tabs -> value.items.forEach {
            it.div.collectVisibleStateTransitionIds(destination, divViewContext, localComponent)
        }
        is Div.Custom,
        is Div.GifImage,
        is Div.Image,
        is Div.Indicator,
        is Div.Input,
        is Div.Select,
        is Div.Separator,
        is Div.Slider,
        is Div.State,
        is Div.Switch,
        is Div.Text,
        is Div.Video -> Unit
    }
}

private fun DivBase.stateTransitionComponentProvider(
    divViewContext: DivViewContext,
    parentComponent: () -> DivLocalComponent,
): () -> DivLocalComponent {
    if (functions.isNullOrEmpty() && variables.isNullOrEmpty() && variableTriggers.isNullOrEmpty()) {
        return parentComponent
    }

    var component: DivLocalComponent? = null
    return {
        component ?: divViewContext.getLocalComponent(this, parentComponent()).also { component = it }
    }
}

internal fun Modifier.disableRetainedStateInteractions(): Modifier {
    return clearAndSetSemantics { }
        .focusProperties { canFocus = false }
}
