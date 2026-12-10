@file:JvmMultifileClass
@file:JvmName("BaseDivViewExtensionsKt")

package com.yandex.div.core.view2.divs

import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.annotation.MainThread
import androidx.core.graphics.withSave
import androidx.core.view.children
import androidx.core.view.doOnNextLayout
import com.yandex.div.core.Disposable
import com.yandex.div.core.expression.asImpl
import com.yandex.div.core.util.allAppearActions
import com.yandex.div.core.util.allDisappearActions
import com.yandex.div.core.util.allSightActions
import com.yandex.div.core.util.canBeReused
import com.yandex.div.core.util.evaluateGravity
import com.yandex.div.core.util.isBranch
import com.yandex.div.core.view2.Div2View
import com.yandex.div.core.view2.DivBinder
import com.yandex.div.core.view2.DivGestureListener
import com.yandex.div.core.view2.DivViewCreator
import com.yandex.div.core.view2.animations.asTouchListener
import com.yandex.div.core.view2.animations.cancelTouchAnimation
import com.yandex.div.core.view2.animations.disposeTouchAnimationBinding
import com.yandex.div.core.view2.divs.pager.DivPagerPageLayout
import com.yandex.div.core.view2.divs.widgets.DivBorderSupports
import com.yandex.div.core.view2.divs.widgets.DivHolderView
import com.yandex.div.core.view2.divs.widgets.DivStateLayout
import com.yandex.div.core.view2.divs.widgets.visitViewTree
import com.yandex.div.core.view2.reuse.InputFocusTracker
import com.yandex.div.core.widget.AspectView
import com.yandex.div.core.widget.DivViewWrapper
import com.yandex.div.internal.Log
import com.yandex.div.internal.core.DivBlock
import com.yandex.div.internal.core.ExpressionSubscriber
import com.yandex.div.internal.widget.DivLayoutParams
import com.yandex.div.json.expressions.Expression
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div.json.expressions.equalsToConstant
import com.yandex.div.json.expressions.isConstant
import com.yandex.div.json.expressions.isConstantOrNull
import com.yandex.div2.Div
import com.yandex.div2.DivAction
import com.yandex.div2.DivAlignmentHorizontal
import com.yandex.div2.DivAlignmentVertical
import com.yandex.div2.DivAnimation
import com.yandex.div2.DivAspect
import com.yandex.div2.DivBase
import com.yandex.div2.DivCollectionItemBuilder
import com.yandex.div2.DivEdgeInsets
import com.yandex.div2.DivPivot
import com.yandex.div2.DivPivotFixed
import com.yandex.div2.DivPivotPercentage
import com.yandex.div2.DivSizeUnit
import com.yandex.div2.DivTransform
import javax.inject.Provider

internal fun View.applyPaddings(insets: DivEdgeInsets?, resolver: ExpressionResolver) {
    if (insets == null) {
        setPadding(0, 0, 0, 0)
        return
    }

    val metrics = resources.displayMetrics
    val unit = insets.unit.evaluate(resolver)
    if (insets.start != null || insets.end != null) {
        setPaddingRelative(
            insets.start?.evaluate(resolver)?.toPx(unit, metrics) ?: 0,
            insets.top.evaluate(resolver).toPx(unit, metrics),
            insets.end?.evaluate(resolver)?.toPx(unit, metrics) ?: 0,
            insets.bottom.evaluate(resolver).toPx(unit, metrics)
        )
    } else {
        setPadding(
            insets.left.evaluate(resolver).toPx(unit, metrics),
            insets.top.evaluate(resolver).toPx(unit, metrics),
            insets.right.evaluate(resolver).toPx(unit, metrics),
            insets.bottom.evaluate(resolver).toPx(unit, metrics))
    }
}

internal fun View.applyMargins(insets: DivEdgeInsets?, resolver: ExpressionResolver) {
    val metrics = resources.displayMetrics
    val lp = layoutParams as? ViewGroup.MarginLayoutParams ?: return

    var leftMargin = 0
    var topMargin = 0
    var rightMargin = 0
    var bottomMargin = 0
    var startMargin : Int? = null
    var endMargin : Int? = null

    if (insets != null) {
        val unit = insets.unit.evaluate(resolver)
        leftMargin = insets.left.evaluate(resolver).unitToPx(metrics, unit)
        topMargin = insets.top.evaluate(resolver).unitToPx(metrics, unit)
        rightMargin = insets.right.evaluate(resolver).unitToPx(metrics, unit)
        bottomMargin = insets.bottom.evaluate(resolver).unitToPx(metrics, unit)
        insets.start?.let {
            startMargin = it.evaluate(resolver).unitToPx(metrics, unit)
        }
        insets.end?.let {
            endMargin = it.evaluate(resolver).unitToPx(metrics, unit)
        }
    }

    if (lp.leftMargin != leftMargin || lp.topMargin != topMargin
        || lp.rightMargin != rightMargin || lp.bottomMargin != bottomMargin
        || (startMargin != null && lp.marginStart != startMargin)
        || (endMargin != null && lp.marginEnd != endMargin)) {
        lp.topMargin = topMargin
        lp.bottomMargin = bottomMargin
        if (startMargin != null || endMargin != null) {
            lp.marginStart = startMargin ?: 0
            lp.marginEnd = endMargin ?: 0
        } else {
            lp.leftMargin = leftMargin
            lp.rightMargin = rightMargin
        }
        requestLayout()
    }
}

internal fun View.applyTransform(
    div: DivBase,
    resolver: ExpressionResolver,
) {
    val transform = div.transform
    if (transform == null) {
        rotation = 0.0f
        return
    }

    rotation = transform.rotation.evaluate(resolver).toFloat()
    applyTransformPivot(transform, resolver)
}

internal fun View.applyTransformPivot(transform: DivTransform, resolver: ExpressionResolver) {
    if (width != 0 || height != 0) {
        pivotX = getPivotValue(width, transform.pivotX, resolver)
        pivotY = getPivotValue(height, transform.pivotY, resolver)
    }
    // If dimensions are zero, pivot will be set on first layout via the OnLayoutChangeListener
    // registered in bindTransform.
}

internal fun View.observeTransformPivot(
    transform: DivTransform,
    resolver: ExpressionResolver
): Disposable {
    val listener = View.OnLayoutChangeListener { v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
        val newWidth = right - left
        val newHeight = bottom - top
        val oldWidth = oldRight - oldLeft
        val oldHeight = oldBottom - oldTop
        if (newWidth != oldWidth || newHeight != oldHeight) {
            v.pivotX = getPivotValue(newWidth, transform.pivotX, resolver)
            v.pivotY = getPivotValue(newHeight, transform.pivotY, resolver)
        }
    }
    addOnLayoutChangeListener(listener)
    return Disposable { removeOnLayoutChangeListener(listener) }
}

private fun View.getPivotValue(len: Int, divPivot: DivPivot, resolver: ExpressionResolver): Float {
    return when (val pivot = divPivot.value()) {
        is DivPivotFixed -> {
            val offset = pivot.value.evaluate(resolver).toFloat()
            when (pivot.unit.evaluate(resolver)) {
                DivSizeUnit.DP -> offset.dpToPxF(resources.displayMetrics)
                DivSizeUnit.PX -> offset
                DivSizeUnit.SP -> offset.spToPxF(resources.displayMetrics)
            }
        }
        is DivPivotPercentage -> pivot.value.evaluate(resolver).toFloat() / 100f * len
        else ->  len / 2f
    }
}

internal fun View.applyAlignment(
    horizontal: DivAlignmentHorizontal?,
    vertical: DivAlignmentVertical?
) {
    val gravity = (parent as? DivPagerPageLayout)?.getChildGravity(horizontal, vertical)
        ?: evaluateGravity(horizontal, vertical)
    applyGravity(gravity)
    applyBaselineAlignment(vertical == DivAlignmentVertical.BASELINE)
}

private fun View.applyGravity(newGravity: Int) {
    when (val lp = layoutParams) {
        is DivLayoutParams -> if (lp.gravity != newGravity) {
            lp.gravity = newGravity
            requestLayout()
        }
        else -> Log.e("DivView", "tag=$tag: Can't cast $lp to get gravity")
    }
}

private fun View.applyBaselineAlignment(baselineAligned: Boolean) {
    val lp = layoutParams as? DivLayoutParams ?: return
    if (lp.isBaselineAligned != baselineAligned) {
        lp.isBaselineAligned = baselineAligned
        requestLayout()
    }
}

internal fun View.applyDivActions(
    action: DivAction?,
    actions: List<DivAction>?,
    longTapActions: List<DivAction>?,
    doubleTapActions: List<DivAction>?,
    hoverStartActions: List<DivAction>?,
    hoverEndActions: List<DivAction>?,
    pressStartActions: List<DivAction>?,
    pressEndActions: List<DivAction>?,
    actionAnimation: DivAnimation,
    captureFocusOnAction: Expression<Boolean>,
    resolver: ExpressionResolver,
    divView: Div2View,
) {
    val actionBinder = divView.div2Component.actionBinder
    val tapActions = if (actions.isNullOrEmpty()) {
        action?.let { listOf(it) }
    } else {
        actions
    }
    actionBinder.bindDivActions(
        this,
        tapActions,
        longTapActions,
        doubleTapActions,
        hoverStartActions,
        hoverEndActions,
        pressStartActions,
        pressEndActions,
        actionAnimation,
        captureFocusOnAction,
        resolver,
        divView,
    )
}

internal fun View.createAnimatedTouchListener(
    divAnimation: DivAnimation?,
    divGestureListener: DivGestureListener?,
    resolver: ExpressionResolver,
    divView: Div2View,
    preserveGesture: Boolean,
): ((View, MotionEvent) -> Boolean)? {
    val animations = if (divAnimation != null) {
        divAnimation.asTouchListener(resolver, this, preserveGesture)
    } else {
        disposeTouchAnimationBinding()
        null
    }

    // Avoid creating GestureDetector if unnecessary cause it's expensive.
    val gestureDetector = divGestureListener
        ?.takeUnless { it.onSingleTapListener == null && it.onDoubleTapListener == null }
        ?.let { GestureDetector(divView.context, divGestureListener, Handler(Looper.getMainLooper())) }

    return if (animations != null || gestureDetector != null) {
        { v, event ->
            if (divView.div2Component.animationsEnabledController.isEnabled()) {
                animations?.onTouch(v, event)
            } else {
                cancelTouchAnimation()
            }
            gestureDetector?.onTouchEvent(event) ?: false
        }
    } else {
        null
    }
}

/**
 * Binds all descendants of [this] which are [DivStateLayout]s corresponding to DivStates in [div]
 */
internal fun View.bindStates(binder: DivBinder, divView: Div2View) {
    traverseViewHierarchy(this) { currentView ->
        if (currentView !is DivStateLayout) return@traverseViewHierarchy true
        val divBlock = currentView.divBlock ?: return@traverseViewHierarchy false
        binder.bind(currentView, divBlock, divView)
        false
    }
}

private fun traverseViewHierarchy(view: View, action: (View) -> Boolean) {
    if (!action(view) || view !is ViewGroup) {
        return
    }
    view.children.forEach {
        traverseViewHierarchy(it, action)
    }
}

@MainThread
internal fun ViewGroup.trackVisibilityActions(
    divView: Div2View,
    newItems: List<DivBlock>,
    oldItems: List<DivBlock>?,
) {
    val visibilityActionTracker = divView.div2Component.visibilityActionTracker
    if (!oldItems.isNullOrEmpty()) {
        val newLogIds = newItems.flatMap { it.div.value().allSightActions }.mapTo(HashSet()) { it.logId }

        for (oldItem in oldItems) {
            val appearActionsToRemove = oldItem.div.value().allAppearActions.filter { it.logId !in newLogIds }
            val disappearActionsToRemove = oldItem.div.value().allDisappearActions.filter { it.logId !in newLogIds }
            visibilityActionTracker.trackVisibilityActionsOf(
                divView,
                oldItem.expressionResolver,
                null,
                oldItem.div,
                appearActionsToRemove,
                disappearActionsToRemove
            )
        }
    }

    if (newItems.isNotEmpty()) {
        doOnNextLayout {  // Shortcut to check children are laid out at once
            for ((view, item) in children zip newItems.asSequence()) {
                visibilityActionTracker.trackVisibilityActionsOf(
                    divView,
                    item.expressionResolver,
                    view,
                    item.div
                )
            }
        }
    }
}

internal fun View.drawShadow(canvas: Canvas) {
    canvas.withSave {
        translate(x, y)
        rotate(rotation, pivotX, pivotY)
        (this@drawShadow as? DivBorderSupports)?.getDivBorderDrawer()?.drawShadow(canvas)
    }
}

internal fun View.bindAspectRatio(newAspect: DivAspect?, oldAspect: DivAspect?, resolver: ExpressionResolver) {
    if (this !is AspectView) {
        return
    }

    if (newAspect?.ratio.equalsToConstant(oldAspect?.ratio)) {
        return
    }

    applyAspectRatio(newAspect?.ratio?.evaluate(resolver))

    if (newAspect?.ratio.isConstantOrNull() || this !is ExpressionSubscriber) {
        return
    }

    addSubscription(newAspect?.ratio?.observe(resolver) { ratio -> applyAspectRatio(ratio) })
}

private fun AspectView.applyAspectRatio(ratio: Double?) {
    aspectRatio = ratio?.toFloat() ?: AspectView.DEFAULT_ASPECT_RATIO
}

internal fun View.clearFocusOnClick(focusTracker: InputFocusTracker) {
    if (this.isFocused || !this.isInTouchMode) return
    focusTracker.removeFocusFromFocusedInput()
}

internal val View.asDivHolderView: DivHolderView<*>? get() {
    if (this is DivHolderView<*>) return this

    val divViewWrapper = this as? DivViewWrapper ?: return null

    return divViewWrapper.child as? DivHolderView<*>
}

internal val View.divBlock: DivBlock? get() = asDivHolderView?.divBlock

internal fun ExpressionSubscriber.bindItemBuilder(
    builder: DivCollectionItemBuilder,
    resolver: ExpressionResolver,
    callback: (Any) -> Unit,
) {
    addSubscription(builder.data.observe(resolver, callback))
    builder.prototypes.forEach {
        addSubscription(it.selector.observe(resolver, callback))
    }
}

internal fun View.gainAccessibilityFocus() {
    performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
    sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_CLICKED)
}

internal fun ViewGroup.bindClipChildren(
    newClipToBounds: Expression<Boolean>,
    oldClipToBounds: Expression<Boolean>?,
    resolver: ExpressionResolver
) {
    if (newClipToBounds.equalsToConstant(oldClipToBounds)) {
        return
    }

    applyClipChildren(newClipToBounds.evaluate(resolver))

    if (newClipToBounds.isConstant()) {
        return
    }

    (this as? DivHolderView<*>)?.addSubscription(
        newClipToBounds.observe(resolver) { clip -> applyClipChildren(clip) }
    )
}

private fun ViewGroup.applyClipChildren(clip: Boolean) {
    (this as? DivHolderView<*>)?.needClipping = clip
    val parent = parent
    if (!clip && parent is ViewGroup) {
        parent.clipChildren = false
    }
}

internal fun View.wrapsContent() = layoutParams?.let { wrapsSize(it.width) && wrapsSize(it.height) } ?: false

private fun wrapsSize(size: Int?): Boolean {
    return when (size) {
        ViewGroup.LayoutParams.WRAP_CONTENT, DivLayoutParams.WRAP_CONTENT_CONSTRAINED -> true
        else -> false
    }
}

internal val View.availableWidth get() = (width - paddingLeft - paddingRight).coerceAtLeast(0)

internal val View.availableHeight get() = (height - paddingTop - paddingBottom).coerceAtLeast(0)

internal fun View.performClickOnAncestors(): Boolean {
    var current: View = this
    do {
        current = current.parent as? ViewGroup ?: return false
        if (current.parent == null) return false
    } while (!current.performClick())
    return true
}

internal fun View.performLongClickOnAncestors(): Boolean {
    var current: View = this
    do {
        current = current.parent as? ViewGroup ?: return false
        if (current.parent == null) return false
    } while (!current.performLongClick())
    return true
}

internal fun ViewGroup.replaceWithReuse(
    divView: Div2View,
    divViewCreator: Provider<DivViewCreator>,
    oldItems: List<DivBlock>,
    newItems: List<DivBlock>,
) {
    val strictItemBuilderViewReuseEnabled =
        divView.div2Component.isStrictItemBuilderViewReuseEnabled
    val oldChildren = mutableMapOf<Div, Pair<DivBlock, View>>()
    oldItems.zip(children.toList()) { childDiv, child ->
        oldChildren[childDiv.div] = childDiv to child
    }

    removeAllViews()

    val createViewIndices = mutableListOf<Int>()

    newItems.forEachIndexed { index, newChild ->
        val oldViewDiv = oldChildren.keys.firstOrNull { oldChildDiv ->
            oldChildren.getValue(oldChildDiv).first.canReuseViewFor(
                newChild,
                strictItemBuilderViewReuseEnabled,
            )
        }

        oldChildren.remove(oldViewDiv)?.second?.let { addView(it) }
            ?: run { createViewIndices += index }
    }

    createViewIndices.forEach { index ->
        val newChild = newItems[index]

        val oldViewDiv = oldChildren.keys.firstOrNull { oldChildDiv ->
            oldChildren.getValue(oldChildDiv).first.canRecycleViewFor(
                newChild,
                strictItemBuilderViewReuseEnabled,
            )
        }

        val childView = oldChildren.remove(oldViewDiv)?.second
            ?: divViewCreator.get().create(newChild.div, newChild.expressionResolver)

        addView(childView, index)
    }

    oldChildren.values.forEach { (_, view) ->
        divView.viewComponent.releaseViewVisitor.visitViewTree(view)
    }
}

internal fun DivBlock.canReuseViewFor(
    newItem: DivBlock,
    strictItemBuilderViewReuseEnabled: Boolean,
): Boolean {
    if (strictItemBuilderViewReuseEnabled && !hasCompatibleItemBuilderData(newItem)) {
        return false
    }

    return if (div.isBranch) {
        hasSameViewType(newItem)
    } else {
        div.canBeReused(newItem.div, newItem.expressionResolver)
    }
}

internal fun DivBlock.canRecycleViewFor(
    newItem: DivBlock,
    strictItemBuilderViewReuseEnabled: Boolean,
): Boolean {
    if (strictItemBuilderViewReuseEnabled && hasItemBuilderDataWith(newItem)) {
        return false
    }

    return hasSameViewType(newItem)
}

private fun DivBlock.hasSameViewType(newItem: DivBlock): Boolean =
    DivViewCreator.viewTag(div, expressionResolver) ==
        DivViewCreator.viewTag(newItem.div, newItem.expressionResolver)

private fun DivBlock.hasCompatibleItemBuilderData(newItem: DivBlock): Boolean =
    expressionResolver.asImpl?.itemBuilderData ==
        newItem.expressionResolver.asImpl?.itemBuilderData

private fun DivBlock.hasItemBuilderDataWith(newItem: DivBlock): Boolean =
    expressionResolver.asImpl?.itemBuilderData != null ||
        newItem.expressionResolver.asImpl?.itemBuilderData != null
