package com.yandex.div.test.model

import com.yandex.div.model.Div
import com.yandex.div.model.DivAccessibility
import com.yandex.div.model.DivAction
import com.yandex.div.model.DivEdgeInsets
import com.yandex.div.model.DivFocus
import com.yandex.div.model.DivInput
import com.yandex.div.model.DivInput.Autocapitalization
import com.yandex.div.model.DivInput.KeyboardType
import com.yandex.div.model.DivInputFilter
import com.yandex.div.model.DivInputMask
import com.yandex.div.model.DivInputValidator
import com.yandex.div.model.DivVisibility
import com.yandex.div.model.expression.Expression

public fun input(
    autocapitalization: Expression<Autocapitalization> = constant(Autocapitalization.AUTO),
    enterKeyActions: List<DivAction>? = null,
    enterKeyType: Expression<DivInput.EnterKeyType> = constant(DivInput.EnterKeyType.DEFAULT),
    filters: List<DivInputFilter>? = null,
    focus: DivFocus? = null,
    hintText: Expression<String>? = null,
    id: String? = null,
    isEnabled: Expression<Boolean> = constant(true),
    keyboardType: Expression<KeyboardType> = constant(KeyboardType.MULTI_LINE_TEXT),
    mask: DivInputMask? = null,
    maxLength: Expression<Long>? = null,
    paddings: DivEdgeInsets? = null,
    selectAllOnFocus: Expression<Boolean> = constant(false),
    textVariable: String,
    validators: List<DivInputValidator>? = null,
    visibility: Expression<DivVisibility> = constant(DivVisibility.VISIBLE),
    accessibility: DivAccessibility? = null,
): Div.Input = Div.Input(
    DivInput(
        accessibility = accessibility,
        autocapitalization = autocapitalization,
        enterKeyActions = enterKeyActions,
        enterKeyType = enterKeyType,
        filters = filters,
        focus = focus,
        hintText = hintText,
        id = id,
        isEnabled = isEnabled,
        keyboardType = keyboardType,
        mask = mask,
        maxLength = maxLength,
        paddings = paddings,
        selectAllOnFocus = selectAllOnFocus,
        textVariable = textVariable,
        validators = validators,
        visibility = visibility,
    )
)
