package com.yandex.div.compose.focus

import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.IntSize
import com.yandex.div.compose.di.DivContextScope
import dev.zacsweers.metro.Inject

/**
 * Focused text inputs of all views that share this registry.
 *
 * A select opened by touch calls [clear], causing the input to hide its keyboard and dispatch blur actions.
 * Clearing focus through each input's own [FocusManager] reaches other Compose roots and preserves focus
 * on other elements.
 */
@DivContextScope
@Inject
internal class InputFocus {
    private val focusedInputs = mutableSetOf<FocusedInput>()

    fun register(input: FocusedInput) {
        focusedInputs += input
    }

    fun unregister(input: FocusedInput) {
        focusedInputs -= input
    }

    fun clear() = clear(focusedInputs.toList())

    /**
     * Clears the focus of the inputs that the current gesture did not start on: a tap on an input,
     * its paddings included, is not a tap outside it.
     */
    fun clearOnTapOutside() = clear(focusedInputs.filterNot { it.isPressed })

    private fun clear(inputs: List<FocusedInput>) {
        // Clearing focus can synchronously unregister inputs through focus callbacks.
        inputs.forEach { input ->
            if (input in focusedInputs) input.clearFocus()
        }
    }

    fun interface FocusedInput {
        fun clearFocus()

        /**
         * Whether a pointer that went down on the input is still down or is being released.
         */
        val isPressed: Boolean
            get() = false
    }

    /**
     * A text input, kept in [focusedInputs] while it has focus. It clears the focus through the
     * [FocusManager] of its own window.
     *
     * It only watches the pointers on its area and consumes nothing, so that an element around the
     * input still handles a tap that the text field left unhandled.
     */
    internal class Input(
        private var findInputFocus: (CompositionLocalConsumerModifierNode) -> InputFocus,
    ) : Modifier.Node(),
        FocusEventModifierNode,
        PointerInputModifierNode,
        CompositionLocalConsumerModifierNode,
        FocusedInput {

        private var inputFocus: InputFocus? = null

        override var isPressed = false
            private set

        override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
            // The release is over after its last pass: the root reads isPressed in the main one.
            when {
                pointerEvent.changes.any { it.pressed } -> isPressed = true
                pass == PointerEventPass.Final -> isPressed = false
            }
        }

        override fun onCancelPointerInput() {
            isPressed = false
        }

        override fun onFocusEvent(focusState: FocusState) {
            updateRegistration(if (focusState.isFocused) findInputFocus(this) else null)
        }

        override fun onDetach() = updateRegistration(null)

        fun updateLookup(findInputFocus: (CompositionLocalConsumerModifierNode) -> InputFocus) {
            this.findInputFocus = findInputFocus
            if (inputFocus != null) updateRegistration(findInputFocus(this))
        }

        override fun clearFocus() {
            currentValueOf(LocalFocusManager).clearFocus(force = true)
        }

        private fun updateRegistration(inputFocus: InputFocus?) {
            if (this.inputFocus === inputFocus) return
            this.inputFocus?.unregister(this)
            inputFocus?.register(this)
            this.inputFocus = inputFocus
        }
    }
}

/**
 * Tracks this text input in the supplied registry while it has focus. The area of the input is what
 * the modifiers after this one occupy.
 */
internal fun Modifier.trackInputFocus(
    findInputFocus: (CompositionLocalConsumerModifierNode) -> InputFocus,
): Modifier = then(InputFocusElement(findInputFocus))

private data class InputFocusElement(
    val findInputFocus: (CompositionLocalConsumerModifierNode) -> InputFocus,
) : ModifierNodeElement<InputFocus.Input>() {
    override fun create() = InputFocus.Input(findInputFocus)

    override fun update(node: InputFocus.Input) = node.updateLookup(findInputFocus)

    override fun InspectorInfo.inspectableProperties() {
        name = "trackInputFocus"
    }
}
