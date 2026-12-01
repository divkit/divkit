package com.yandex.div.compose.visibility

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.TraversableNode.Companion.TraverseDescendantsAction
import androidx.compose.ui.node.UnplacedAwareModifierNode
import androidx.compose.ui.node.findNearestAncestor
import androidx.compose.ui.node.traverseDescendants
import androidx.compose.ui.platform.InspectorInfo
import com.yandex.div.core.annotations.InternalApi

/** Makes the visibility tracking nodes under this node check their visibility again. */
internal fun DelegatableNode.invalidateVisibilityTracking() {
    traverseDescendants(VisibilityTrackingTraverseKey) {
        (it as VisibilityTrackingNode).invalidate()
        TraverseDescendantsAction.ContinueTraversal
    }
}

private object VisibilityTrackingTraverseKey

/**
 * While [isEnabled] is false the element is reported as not visible. When it becomes true,
 * an element that is visible is reported again.
 */
@Composable
@ReadOnlyComposable
@InternalApi
public fun Modifier.onDivVisibilityChanged(
    minFractionVisible: Float,
    isEnabled: Boolean = true,
    onVisibilityChanged: (Boolean) -> Unit,
): Modifier = this then VisibilityTrackingElement(
    host = LocalVisibilityHost.current,
    minFractionVisible = minFractionVisible,
    isEnabled = isEnabled,
    onVisibilityChanged = onVisibilityChanged,
)

private class VisibilityTrackingElement(
    private val host: VisibilityHost?,
    private val minFractionVisible: Float,
    private val isEnabled: Boolean,
    private val onVisibilityChanged: (Boolean) -> Unit,
) : ModifierNodeElement<VisibilityTrackingNode>() {

    override fun create(): VisibilityTrackingNode {
        return VisibilityTrackingNode(
            host = host,
            minFractionVisible = minFractionVisible,
            isEnabled = isEnabled,
            onVisibilityChanged = onVisibilityChanged,
        )
    }

    override fun update(node: VisibilityTrackingNode) {
        node.host = host
        node.minFractionVisible = minFractionVisible
        node.isEnabled = isEnabled
        node.onVisibilityChanged = onVisibilityChanged
        node.onPropertiesUpdated()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "onDivVisibilityChanged"
        properties["minFractionVisible"] = minFractionVisible
        properties["isEnabled"] = isEnabled
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        other as VisibilityTrackingElement

        if (host != other.host) return false
        if (minFractionVisible != other.minFractionVisible) return false
        if (isEnabled != other.isEnabled) return false
        if (onVisibilityChanged !== other.onVisibilityChanged) return false

        return true
    }

    override fun hashCode(): Int {
        var result = host.hashCode()
        result = 31 * result + minFractionVisible.hashCode()
        result = 31 * result + isEnabled.hashCode()
        result = 31 * result + onVisibilityChanged.hashCode()
        return result
    }
}

private class VisibilityTrackingNode(
    host: VisibilityHost?,
    var minFractionVisible: Float,
    var isEnabled: Boolean,
    var onVisibilityChanged: (Boolean) -> Unit,
) : Modifier.Node(),
    GlobalPositionAwareModifierNode,
    UnplacedAwareModifierNode,
    TraversableNode {

    override val traverseKey = VisibilityTrackingTraverseKey

    var host: VisibilityHost? = host
        set(value) {
            if (field === value) return
            if (isAttached) field?.removeCallback(invalidateCallback)
            field = value
            if (isAttached) value?.addCallback(invalidateCallback)
        }

    private var isVisible = false
    private var lastCoordinates: LayoutCoordinates? = null

    private val invalidateCallback = object : VisibilityHost.Callback {
        override fun checkVisibility() = this@VisibilityTrackingNode.checkVisibility()
        override fun onContentUnbound() = this@VisibilityTrackingNode.handleContentUnbound()
    }

    override fun onAttach() {
        host?.addCallback(invalidateCallback)
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        lastCoordinates = coordinates
        checkVisibility()
    }

    override fun onUnplaced() {
        lastCoordinates = null
        checkVisibility()
    }

    override fun onDetach() {
        host?.removeCallback(invalidateCallback)
        lastCoordinates = null
        checkVisibility()
        super.onDetach()
    }

    fun onPropertiesUpdated() = checkVisibility()

    // The node that hides the subtree is still in its modifier chain while it is being detached.
    fun invalidate() = sideEffect {
        if (isAttached) checkVisibility()
    }

    private fun handleContentUnbound() {
        if (!isVisible) return
        isVisible = false
        onVisibilityChanged(false)
    }

    private fun checkVisibility() {
        val visible = isEnabled && isAboveThreshold() && findNearestAncestor(HiddenSubtreeTraverseKey) == null
        if (visible == isVisible) return
        isVisible = visible
        onVisibilityChanged(visible)
    }

    private fun isAboveThreshold(): Boolean {
        val currentFraction = calculateVisibilityFraction(lastCoordinates)
        return currentFraction >= minFractionVisible && currentFraction > 0f
    }

    private fun calculateVisibilityFraction(coordinates: LayoutCoordinates?): Float {
        if (coordinates == null || !coordinates.isAttached) {
            return 0f
        }

        val size = coordinates.size
        val area = size.width.toFloat() * size.height.toFloat()
        if (area <= 0f) {
            return 0f
        }

        val parentBounds = getParentBounds(coordinates) ?: return 0f

        val visibleBounds = coordinates.boundsInWindow().intersect(parentBounds)
        val visibleArea = if (visibleBounds.isEmpty) {
            0f
        } else {
            visibleBounds.width * visibleBounds.height
        }
        return (visibleArea / area).coerceIn(0f, 1f)
    }

    private fun getParentBounds(coordinates: LayoutCoordinates): Rect? {
        var currentParent = coordinates.parentLayoutCoordinates
        val host = host
        var clipBounds: Rect? = when {
            host != null -> host.getVisibleRectInWindow()
            else -> currentParent?.boundsInWindow()
        } ?: return null
        while (currentParent != null && currentParent.isAttached) {
            clipBounds = clipBounds?.intersect(currentParent.boundsInWindow())
            currentParent = currentParent.parentLayoutCoordinates
        }
        return clipBounds
    }
}
