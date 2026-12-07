package com.yandex.div.compose.views.modifiers

import androidx.compose.foundation.focusable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.yandex.div.compose.actions.DivActionSource
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.di.handleActions
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.focus.FocusBindingStorage
import com.yandex.div.compose.focus.InputFocus
import com.yandex.div.compose.utils.applyIf
import com.yandex.div.compose.views.inheritFocusVisibility
import com.yandex.div2.Div
import com.yandex.div2.DivBase
import com.yandex.div2.DivFocus

@Composable
internal fun Modifier.bindRootFocus(component: DivLocalComponent): Modifier {
    val focusBindingStorage = component.focusBindingStorage
    val inputFocus = component.inputFocus
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val binding = remember { FocusBindingStorage.Binding() }
    DisposableEffect(focusBindingStorage, focusManager, keyboardController) {
        focusBindingStorage.register(binding, focusManager, keyboardController)
        onDispose { focusBindingStorage.unregister(binding) }
    }
    return Modifier
        .onFocusChanged { binding.hasFocus = it.hasFocus }
        .focusProperties {
            onEnter = { if (focusBindingStorage.isClearing) cancelFocusChange() }
        }
        .focusGroup()
        // A pointer input takes the touches of its area from the host of the card, so it is
        // there only while the card has a focus to clear.
        .applyIf(binding.hasFocus) {
            pointerInput(focusBindingStorage, binding, inputFocus) {
                clearInputFocusOnUnhandledTap(focusBindingStorage, binding, inputFocus)
            }
        }
        .then(this)
}

/**
 * Clears the focus of a text input on a tap that no element handled. An element with actions
 * consumes its taps and decides about the focus itself, see `capture_focus_on_action`; a tap on
 * the input itself keeps its focus, see [InputFocus.clearOnTapOutside].
 */
private suspend fun PointerInputScope.clearInputFocusOnUnhandledTap(
    focusBindingStorage: FocusBindingStorage,
    binding: FocusBindingStorage.Binding,
    inputFocus: InputFocus,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val up = waitForUpOrCancellation() ?: return@awaitEachGesture
        // A pointer released farther than the touch slop made a swipe, not a tap.
        val isTap = (up.position - down.position).getDistance() <= viewConfiguration.touchSlop
        if (isTap && binding.hasFocus) {
            // The root must not hand the cleared focus back to its first focusable element.
            val wasClearing = focusBindingStorage.isClearing
            focusBindingStorage.isClearing = true
            try {
                inputFocus.clearOnTapOutside()
            } finally {
                focusBindingStorage.isClearing = wasClearing
            }
        }
    }
}

@Composable
internal fun rememberFocusState(data: DivBase): MutableState<Boolean>? {
    if (data.focus == null) return null
    return remember { mutableStateOf(false) }
}

@Composable
internal fun Modifier.focus(
    data: Div,
    state: MutableState<Boolean>?,
    hasActions: Boolean,
): Modifier {
    val focus = data.value().focus

    // Inputs bind their text field as the focus target themselves.
    val isTarget = data.value().id != null && data !is Div.Input
    val modifier = observeFocusChanges(data, state)
        .inheritFocusVisibility()
        .nextFocusIds(focus?.nextFocusIds)
        .let { if (isTarget) it.bindFocusTarget(data.value()) else it }
    return when {
        hasActions || data is Div.Select -> modifier.focusProperties { canFocus = focus != null }
        focus == null || data.isFocusable -> modifier
        else -> modifier.focusable()
    }
}

@Composable
private fun Modifier.nextFocusIds(ids: DivFocus.NextFocusIds?): Modifier {
    if (ids == null) return this

    val storage = LocalComponent.current.focusBindingStorage
    val forward = ids.forward?.observedValue()
    val right = ids.right?.observedValue()
    val down = ids.down?.observedValue()
    val left = ids.left?.observedValue()
    val up = ids.up?.observedValue()
    return focusProperties {
        next = forward?.let(storage::getFocusRequester) ?: FocusRequester.Default
        this.right = right?.let(storage::getFocusRequester) ?: FocusRequester.Default
        this.down = down?.let(storage::getFocusRequester) ?: FocusRequester.Default
        this.left = left?.let(storage::getFocusRequester) ?: FocusRequester.Default
        this.up = up?.let(storage::getFocusRequester) ?: FocusRequester.Default
    }
}

/**
 * Makes the element the target of the actions that address an element by [DivBase.id]; an element
 * without an id only gets the [requester].
 */
@Composable
internal fun Modifier.bindFocusTarget(
    data: DivBase,
    requester: FocusRequester = remember { FocusRequester() },
    input: FocusBindingStorage.InputText? = null,
): Modifier {
    val id = data.id ?: return focusRequester(requester)

    val storage = LocalComponent.current.focusBindingStorage
    DisposableEffect(storage, data, requester, input) {
        val target = if (input == null) {
            FocusBindingStorage.Target(requester, owner = data)
        } else {
            FocusBindingStorage.InputTarget(requester, input, owner = data)
        }
        storage.register(id, target)
        onDispose { storage.unregister(id, target) }
    }
    return focusRequester(requester)
}

private val Div.isFocusable: Boolean
    get() = this is Div.Input || this is Div.Slider || this is Div.Switch

@Composable
private fun Modifier.observeFocusChanges(data: Div, state: MutableState<Boolean>?): Modifier {
    if (state == null) return this

    val focus = data.value().focus
    val component = LocalComponent.current
    val onFocusChanged: (Boolean) -> Unit = { isFocused ->
        if (state.value != isFocused) {
            state.value = isFocused
            val actions = if (isFocused) focus?.onFocus else focus?.onBlur
            actions?.let {
                component.handleActions(
                    actions = it,
                    source = if (isFocused) DivActionSource.FOCUS else DivActionSource.BLUR,
                )
            }
        }
    }
    val currentOnFocusChanged by rememberUpdatedState(onFocusChanged)
    DisposableEffect(state) {
        onDispose { currentOnFocusChanged(false) }
    }
    return onFocusChanged { onFocusChanged(it.isFocused) }
}
