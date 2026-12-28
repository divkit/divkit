package com.yandex.div.compose.views.modifiers

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import com.yandex.div.compose.actions.usesLocalMenu
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.model.Div
import com.yandex.div.model.DivAccessibility
import com.yandex.div.model.DivAccessibility.Mode
import com.yandex.div.model.DivAccessibility.Type
import com.yandex.div.model.DivBase
import com.yandex.div.model.DivGifImage
import com.yandex.div.model.DivImage
import com.yandex.div.model.DivInput
import com.yandex.div.model.DivSelect
import com.yandex.div.model.DivSlider
import com.yandex.div.model.DivSwitch
import com.yandex.div.model.DivTabs
import com.yandex.div.model.DivText
import com.yandex.div.model.DivVisibility

@Composable
internal fun Modifier.accessibility(div: Div, visibility: DivVisibility): Modifier {
    val data = div.value()
    // The slider publishes its accessibility on its thumb nodes, see DivSliderView.
    if (data is DivSlider) return this
    val accessibility = data.accessibility ?: return this

    val mode = accessibility.mode.observedValue()
    if (mode == Mode.EXCLUDE) {
        return Modifier.clearAndSetSemantics {
            hideFromAccessibility()
            data.id?.let { testTag = it }
        }.then(this)
    }

    val type = if (accessibility.type != Type.AUTO) {
        accessibility.type
    } else {
        data.defaultAccessibilityType
    }
    val role = if (accessibility.type != Type.AUTO) type.role else data.defaultRole

    val isMerge = mode == Mode.MERGE
    val menu = accessibility.observeMenu(data, visibility.takeIf { div.usesLocalMenu })

    if (!accessibility.hasSemantics(type, role, isMerge) && menu.isEmpty()) {
        return this
    }

    val properties = accessibility.observeSemanticsProperties(type, role, menu)
    return when {
        !isMerge -> semantics(properties = properties)
        data.keepsControlSemanticsOnMerge -> semantics(mergeDescendants = true, properties = properties)
        else -> clearAndSetSemantics(properties = properties)
    }
}

@Composable
private fun DivAccessibility.observeSemanticsProperties(
    type: Type,
    role: Role?,
    menu: List<CustomAccessibilityAction>,
): SemanticsPropertyReceiver.() -> Unit {
    val contentDescription = observeContentDescription()
    val stateDescription = stateDescription?.observedValue()
    val isChecked = if (type.isCheckable) isChecked?.observedValue() else null
    return {
        if (menu.isNotEmpty()) {
            customActions = menu
        }
        contentDescription?.let { this.contentDescription = it }
        stateDescription?.let { this.stateDescription = it }
        isChecked?.let { toggleableState = if (it) ToggleableState.On else ToggleableState.Off }
        role?.let { this.role = it }
        if (type.isHeader) {
            heading()
        }
    }
}

@Composable
internal fun DivAccessibility.observeContentDescription(): String? {
    val description = description?.observedValue()
    val hint = hint?.observedValue()
    return when {
        description == null -> hint
        hint == null -> description
        description == hint -> description
        else -> "$description\n$hint"
    }
}

private fun DivAccessibility.hasSemantics(type: Type, role: Role?, isMerge: Boolean): Boolean {
    return description != null
            || hint != null
            || stateDescription != null
            || (isChecked != null && type.isCheckable)
            || role != null
            || type.isHeader
            || isMerge
}

/** Controls without nested elements: merging must not clear the control's own semantics. */
private val DivBase.keepsControlSemanticsOnMerge: Boolean
    get() = this is DivSwitch || this is DivSelect

private val DivBase.defaultRole: Role?
    get() = when (this) {
        is DivSwitch -> Role.Switch
        else -> defaultAccessibilityType.role
    }

private val DivBase.defaultAccessibilityType: Type
    get() {
        return when (this) {
            is DivInput -> Type.EDIT_TEXT
            is DivText -> Type.TEXT
            is DivTabs -> Type.TAB_BAR
            is DivSelect -> Type.SELECT
            is DivImage, is DivGifImage -> Type.IMAGE
            else -> Type.NONE
        }
    }

private val Type.role: Role?
    get() = when (this) {
        Type.BUTTON -> Role.Button
        Type.CHECKBOX -> Role.Checkbox
        Type.IMAGE -> Role.Image
        Type.RADIO -> Role.RadioButton
        Type.SELECT -> Role.DropdownList
        Type.TAB_BAR -> Role.Tab
        else -> null
    }

private val Type.isHeader: Boolean
    get() = this == Type.HEADER

private val Type.isCheckable: Boolean
    get() = when (this) {
        Type.CHECKBOX, Type.RADIO -> true
        else -> false
    }
