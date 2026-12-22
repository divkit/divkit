package com.yandex.div.compose.views

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.modifier.modifierLocalConsumer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.expressions.observedColorValue
import com.yandex.div.compose.expressions.observedIntValue
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.text.observeBaseTextStyle
import com.yandex.div.compose.utils.applyIf
import com.yandex.div.compose.utils.reportWarning
import com.yandex.div.compose.variables.mutableStateFromVariable
import com.yandex.div.compose.views.modifiers.padding
import com.yandex.div.model.DivAlignmentHorizontal
import com.yandex.div.model.DivEdgeInsets
import com.yandex.div.model.DivSelect

private const val POPUP_ANCHOR_OVERLAP_FRACTION = 0.5f

@Composable
internal fun DivSelectView(
    modifier: Modifier,
    data: DivSelect,
) {
    val valueState = mutableStateFromVariable(data.valueVariable, defaultValue = "")
    val options = data.options.observeOptions()

    val textStyle = observeBaseTextStyle(
        fontSize = data.fontSize.observedIntValue(),
        textAlignmentHorizontal = DivAlignmentHorizontal.START,
        fontSizeUnit = data.fontSizeUnit.observedValue(),
        textColor = data.textColor,
        fontWeight = data.fontWeight,
        fontWeightValue = data.fontWeightValue,
        fontFamily = data.fontFamily,
        letterSpacing = data.letterSpacing,
        lineHeight = data.lineHeight?.observedIntValue(),
        fontVariationSettings = data.fontVariationSettings
    )
    val value = valueState.value
    val displayText = options.firstOrNull { it.value == value }?.displayText
    if (displayText == null && value.isNotEmpty()) {
        reportWarning("No option found with value = \"$value\"")
    }

    val hintText = data.hintText?.observedValue()
    val hintColor = data.hintColor.observedColorValue()

    val showHint = displayText.isNullOrEmpty() && !hintText.isNullOrEmpty()
    val text = if (showHint) hintText.orEmpty() else displayText.orEmpty()
    val color = if (showHint) hintColor else textStyle.color

    SelectView(
        modifier = modifier.applyIf(data.accessibility == null) {
            semantics { role = Role.DropdownList }
        },
        valueState = valueState,
        text = text,
        textStyle = textStyle.copy(color = color),
        options = options,
        paddings = data.paddings,
    )
}

@Composable
private fun SelectView(
    modifier: Modifier,
    valueState: MutableState<String>,
    text: String,
    textStyle: TextStyle,
    options: List<Option>,
    paddings: DivEdgeInsets?,
) {
    var expanded by remember { mutableStateOf(false) }
    var isVisible by remember { mutableStateOf(true) }
    var isFocused by remember { mutableStateOf(false) }
    var selectSize by remember { mutableStateOf(IntSize.Zero) }
    val focusRequester = remember { FocusRequester() }
    val inputFocus = LocalComponent.current.inputFocus
    val inputModeManager = LocalInputModeManager.current
    val density = LocalDensity.current
    val selectWidthDp = with(density) { selectSize.width.toDp() }
    val selectHeightDp = with(density) { selectSize.height.toDp() }

    val openPopup = {
        if (inputModeManager.inputMode == InputMode.Touch) inputFocus.clear()
        expanded = true
    }

    val modifier = modifier
        .modifierLocalConsumer {
            isVisible = LocalDivVisibilityModifier.current
            if (!isVisible) expanded = false
        }
        .focusRequester(focusRequester)
        .onFocusChanged { isFocused = it.isFocused }
        // Accessibility clicks open the popup at once, as performClick() of the View select does.
        .semantics {
            onClick {
                if (isVisible) openPopup()
                isVisible
            }
        }
        .clickable(enabled = isVisible, indication = null, interactionSource = null) {
            // As in a View focusable in touch mode, the first tap only focuses a select with focus settings.
            val shouldRequestFocus = inputModeManager.inputMode == InputMode.Touch && !isFocused
            if (shouldRequestFocus && focusRequester.requestFocus()) return@clickable
            openPopup()
        }

    Box(modifier.onSizeChanged { selectSize = it }) {
        BasicText(
            modifier = Modifier.padding(paddings),
            text = text,
            style = textStyle
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.width(selectWidthDp),
            offset = DpOffset(x = 0.dp, y = -selectHeightDp * POPUP_ANCHOR_OVERLAP_FRACTION),
            containerColor = Color.White,
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.displayText) },
                    onClick = {
                        valueState.value = option.value
                        expanded = false
                    }
                )
            }
        }
    }
}

private data class Option(val value: String, val displayText: String)

@Composable
private fun List<DivSelect.Option>.observeOptions(): List<Option> {
    return map {
        val optionValue = it.value.observedValue()
        val optionText = it.text?.observedValue() ?: optionValue
        Option(value = optionValue, displayText = optionText)
    }
}
