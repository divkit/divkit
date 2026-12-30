package com.yandex.div.compose.actions

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.PressGestureScope
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.yandex.div.compose.TapActionDispatchMode
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.state.LocalDivStatePath
import com.yandex.div.compose.utils.applyIfNotNull
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivAnimation
import com.yandex.div.model.DivBase
import com.yandex.div.runtime.expression.evaluate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch

@Composable
internal fun Modifier.actions(
    actions: DivActions,
    isFocusable: Boolean,
    actionOwner: DivBase,
): Modifier {
    val focusRequester = if (isFocusable) remember { FocusRequester() } else null
    var modifier = applyIfNotNull(focusRequester) { focusRequester(it) }

    val localComponent = LocalComponent.current
    val namespace = LocalDivStatePath.current.namespace
    val handler = remember(actions, localComponent, focusRequester, actionOwner, namespace) {
        val context = localComponent.actionHandlingContext.wrap(
            actionOwner = actionOwner,
            actionNamespace = namespace,
        )
        GestureHandler(actions, localComponent, focusRequester, context)
    }
    val pressState = remember { PressState() }
    modifier = modifier.hoverActions(handler, pressState)

    val hasTapActions = actions.tapActions.isNotEmpty() ||
            !actions.doubleTapActions.isNullOrEmpty() ||
            !actions.longTapActions.isNullOrEmpty()
    if (!hasTapActions && actions.pressStartActions == null && actions.pressEndActions == null) {
        return modifier.focusable(enabled = isFocusable)
    }

    val animation = actions.animation
    val name = if (localComponent.animationConfiguration.isEnabled) {
        animation.name.observedValue()
    } else {
        DivAnimation.Name.NO_ANIMATION
    }
    val interactionSource = if (name == DivAnimation.Name.NO_ANIMATION) {
        null
    } else {
        remember { MutableInteractionSource() }
    }
    if (interactionSource != null) {
        modifier = modifier.actionAnimation(animation, name, interactionSource)
    }

    modifier = if (hasTapActions) {
        // The inner detector consumes touch; combinedClickable provides semantics and keys.
        modifier.combinedClickable(
            indication = null,
            interactionSource = interactionSource,
            onClick = handler.onClick,
            onDoubleClick = handler.onDoubleClick,
            onLongClick = handler.onLongClick,
        )
    } else {
        modifier.focusable(
            enabled = isFocusable,
            interactionSource = interactionSource,
        )
    }
    return modifier.gestures(
        handler = handler,
        interactionSource = interactionSource,
        pressState = pressState,
    )
}

@Composable
private fun Modifier.hoverActions(handler: GestureHandler, pressState: PressState): Modifier {
    if (handler.onHoverStart == null && handler.onHoverEnd == null) return this
    val currentHandler by rememberUpdatedState(handler)
    val coordinates = remember { mutableStateOf<LayoutCoordinates?>(null) }
    return onGloballyPositioned { coordinates.value = it }.pointerInput(Unit) {
        val hoverState = HoverState()
        awaitPointerEventScope {
            while (true) {
                val hovered = awaitHoverState(pressState, coordinates, hoverState) ?: continue
                if (hoverState.isHovered != hovered) {
                    hoverState.isHovered = hovered
                    val onHover = if (hovered) currentHandler.onHoverStart else currentHandler.onHoverEnd
                    onHover?.invoke()
                }
            }
        }
    }
}

private suspend fun AwaitPointerEventScope.awaitHoverState(
    pressState: PressState,
    coordinates: State<LayoutCoordinates?>,
    hoverState: HoverState,
): Boolean? {
    // Compose can suppress stationary hover re-entry after release. Capture it before consumption,
    // then finish tap and press callbacks before restoring hover.
    val event = awaitPointerEvent(PointerEventPass.Initial)
    if (event.type == PointerEventType.Press) return false
    val hoverRelease = event.changes.firstOrNull {
        (it.type == PointerType.Mouse || it.id == hoverState.pointerId) &&
                it.changedToUp() && !it.isOutOfBounds(size, Size.Zero)
    }
    awaitPointerEvent(PointerEventPass.Main)
    return when (event.type) {
        PointerEventType.Enter, PointerEventType.Move -> {
            val hovering = event.changes.none { it.pressed }
            if (hovering) hoverState.pointerId = event.changes.firstOrNull()?.id
            hovering
        }
        PointerEventType.Exit -> {
            if (event.changes.none { it.pressed }) hoverState.pointerId = null
            false
        }
        PointerEventType.Release -> {
            awaitPointerEvent(PointerEventPass.Final)
            val currentCoordinates = coordinates.value?.takeIf { it.isAttached }
            val hoverReleasedInside = hoverRelease != null && currentCoordinates != null &&
                    currentCoordinates.boundsInWindow().contains(
                        currentCoordinates.localToWindow(hoverRelease.position)
                    )
            if (!hoverReleasedInside && event.changes.none { it.id == hoverState.pointerId && it.pressed }) {
                hoverState.pointerId = null
            }
            if (hoverReleasedInside) pressState.finish(true)
            hoverReleasedInside
        }
        else -> null
    }
}

private class HoverState {
    var isHovered = false
    var pointerId: PointerId? = null
}

@Composable
private fun Modifier.gestures(
    handler: GestureHandler,
    interactionSource: MutableInteractionSource?,
    pressState: PressState,
): Modifier {
    val currentHandler = rememberUpdatedState(handler)
    val currentSource by rememberUpdatedState(interactionSource)
    val hasDoubleTap = handler.onDoubleClick != null
    val hasLongTap = handler.onLongClick != null
    // Another card can take over the element's slot. The key cancels a deferred tap of the
    // previous card.
    val deferredTapScope = handler.deferredTapScope
    return pointerInput(pressState, hasDoubleTap, hasLongTap, deferredTapScope) {
        val tapScope = CoroutineScope(currentCoroutineContext())
        detectTapGestures(
            onPress = { position ->
                handlePress(position, currentSource, pressState, currentHandler)
            },
            onTap = {
                // onPress may resume after onTap; finish synchronously to preserve action order.
                pressState.finish(true)
                tapScope.dispatchTap(deferredTapScope != null) { currentHandler.value.onClick }
            },
            onDoubleTap = if (hasDoubleTap) {
                {
                    pressState.finish(true)
                    tapScope.dispatchTap(deferredTapScope != null) {
                        currentHandler.value.onDoubleClick
                    }
                }
            } else {
                null
            },
            onLongPress = if (hasLongTap) {
                {
                    currentHandler.value.onLongClick?.invoke()
                }
            } else {
                null
            },
        )
    }
}

/**
 * Captures the focus, then runs the actions of a tap in place or, when [deferred], after the next
 * frame. Deferred actions are cancelled together with the gesture detector, so they never run for
 * an element that left composition or was replaced by an element of another card.
 */
private fun CoroutineScope.dispatchTap(deferred: Boolean, handler: () -> GestureActions?) {
    // An input under the finger keeps its focus only until the touch event ends.
    handler()?.captureFocus?.invoke()
    if (!deferred) {
        handler()?.runActions?.invoke()
        return
    }
    launch(start = CoroutineStart.UNDISPATCHED) {
        withFrameNanos { }
        handler()?.runActions?.invoke()
    }
}

private suspend fun PressGestureScope.handlePress(
    position: Offset,
    source: MutableInteractionSource?,
    pressState: PressState,
    handler: State<GestureHandler>,
) {
    val press = source?.let { PressInteraction.Press(position) }
    var finished = false
    fun finish(released: Boolean) {
        if (finished) {
            return
        }
        finished = true
        if (source != null && press != null) {
            source.tryEmit(
                if (released) {
                    PressInteraction.Release(press)
                } else {
                    PressInteraction.Cancel(press)
                }
            )
        }
        handler.value.onPressEnd?.invoke()
    }
    pressState.finish = ::finish
    var released = false
    try {
        if (source != null && press != null) source.emit(press)
        handler.value.onPressStart?.invoke()
        released = tryAwaitRelease()
    } finally {
        finish(released)
    }
}

private class PressState {
    var finish: (Boolean) -> Unit = {}
}

private class GestureActions(
    val captureFocus: () -> Unit,
    val runActions: () -> Unit,
) : () -> Unit {
    override fun invoke() {
        captureFocus()
        runActions()
    }
}

private class GestureHandler(
    private val actions: DivActions,
    private val localComponent: DivLocalComponent,
    private val focusRequester: FocusRequester?,
    private val actionContext: DivActionHandlingContext,
) {
    private val hasPressActions = actions.pressStartActions != null || actions.pressEndActions != null

    /** The scope that owns deferred taps, or `null` when taps run immediately. */
    val deferredTapScope: DivLocalComponent? = localComponent.takeIf {
        it.tapActionDispatchMode == TapActionDispatchMode.AFTER_NEXT_FRAME
    }

    // Press actions capture the focus themselves. A repeated capture on tap would undo their focus changes.
    val onClick: GestureActions = createHandler(
        actions = actions.tapActions,
        source = DivActionSource.TAP,
        requestFocus = actions.tapActions.isNotEmpty() ||
                (actions.doubleTapActions == null && !hasPressActions),
    ) ?: GestureActions(captureFocus = {}, runActions = {})

    val onDoubleClick = createHandler(
        actions = actions.doubleTapActions,
        source = DivActionSource.DOUBLE_TAP
    )

    val onLongClick = createHandler(
        actions = actions.longTapActions,
        source = DivActionSource.LONG_TAP
    )

    val onHoverStart = createHandler(
        actions = actions.hoverStartActions,
        source = DivActionSource.GESTURE,
        requestFocus = false,
    )

    val onHoverEnd = createHandler(
        actions = actions.hoverEndActions,
        source = DivActionSource.GESTURE,
        requestFocus = false,
    )

    val onPressStart = createHandler(
        actions = actions.pressStartActions,
        source = DivActionSource.GESTURE,
    )

    val onPressEnd = createHandler(
        actions = actions.pressEndActions,
        source = DivActionSource.GESTURE,
    )

    private fun createHandler(
        actions: List<DivAction>?,
        source: DivActionSource,
        requestFocus: Boolean = true,
    ): GestureActions? {
        if (actions == null) {
            return null
        }
        return GestureActions(
            captureFocus = {
                if (requestFocus &&
                    this.actions.captureFocusOnAction.evaluate(localComponent.expressionResolver)
                ) {
                    captureFocus()
                }
            },
            runActions = { localComponent.actionHandler.handle(actionContext, actions, source) },
        )
    }

    private fun captureFocus() {
        if (focusRequester != null) {
            focusRequester.requestFocus()
        } else {
            // An element without focus settings cannot take the focus, but still takes it from an input.
            localComponent.rootFocusBindingStorage.runClearing {
                localComponent.inputFocus.clearOnTapOutside()
            }
        }
    }
}
