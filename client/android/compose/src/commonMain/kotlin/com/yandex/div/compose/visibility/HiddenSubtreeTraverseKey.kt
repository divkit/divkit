package com.yandex.div.compose.visibility

/**
 * Traverse key of the nodes that hide their subtree, such as an element with `visibility: invisible`.
 * Elements under such a node are laid out, but [onDivVisibilityChanged] reports them as not visible.
 * The node calls [invalidateVisibilityTracking] when it is attached and detached.
 */
internal object HiddenSubtreeTraverseKey
