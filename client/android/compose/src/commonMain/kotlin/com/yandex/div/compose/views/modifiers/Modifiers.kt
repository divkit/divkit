package com.yandex.div.compose.views.modifiers

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.yandex.div.compose.actions.DivActions
import com.yandex.div.compose.actions.actions
import com.yandex.div.compose.layoutprovider.layoutProvider
import com.yandex.div.compose.tooltips.tooltipAnchors
import com.yandex.div.compose.tooltips.tooltipBringToTop
import com.yandex.div.compose.tooltips.tooltipInput
import com.yandex.div.compose.utils.applyIf
import com.yandex.div.compose.utils.applyIfNotNull
import com.yandex.div.compose.views.DivBlockLayoutParams
import com.yandex.div.compose.views.background.background
import com.yandex.div.compose.views.divVisibility
import com.yandex.div.compose.views.transition.RetainUnplacedContent
import com.yandex.div.compose.views.transition.StateChangeTransitionModifier
import com.yandex.div.compose.visibility.visibilityActions
import com.yandex.div.model.Div
import com.yandex.div.model.DivBorder
import com.yandex.div.model.DivSlider
import com.yandex.div.model.DivVisibility
import com.yandex.div.model.expression.Expression
import com.yandex.div.render.common.visibility.hasSightActions

@Composable
internal fun Modifier.apply(
    div: Div,
    layoutParams: DivBlockLayoutParams,
    actions: DivActions?,
    margins: PaddingValues?,
    visibility: DivVisibility,
    focusState: MutableState<Boolean>?,
    stateChangeTransition: StateChangeTransitionModifier = StateChangeTransitionModifier(),
): Modifier {
    val divBase = div.value()
    val focus = divBase.focus
    val focusBorder = focus?.border?.takeUnless { it.isConstantlyEmpty() }
    val hasFocusDecoration = focusBorder != null || !focus?.background.isNullOrEmpty()
    val isFocused = hasFocusDecoration && focusState?.value == true
    val border = focusBorder?.takeIf { isFocused } ?: divBase.border
    return this
        .applyIfNotNull(divBase.id) { tooltipBringToTop(it) }
        .divVisibility(visibility)
        .applyIf(visibility == DivVisibility.INVISIBLE) { then(RetainUnplacedContent) }
        .applyIfNotNull(margins) { padding(it) }
        .then(stateChangeTransition.boundsSizeModifier)
        .size(div, layoutParams, margins)
        .then(stateChangeTransition.modifier)
        .applyIf(divBase.hasSightActions) { visibilityActions(divBase) }
        .then(stateChangeTransition.snapshotModifier)
        .applyIfNotNull(divBase.layoutProvider) { layoutProvider(it) }
        .focus(div, focusState, hasActions = actions != null)
        .applyIfNotNull(divBase.transform) { transform(it) }
        .appearance(divBase, visibility, border, stateChangeTransition.appearanceAlpha)
        .applyIf(layoutParams.blockTapPropagation) { tooltipInput() }
        // The actions must be applied AFTER the transformations and the border clipping in order
        // to have correct touch and animation area.
        // The actions must be applied BEFORE the background so that the action animation is applied
        // to the background.
        .applyIfNotNull(actions) { actions(it, isFocusable = focus != null, actionOwner = divBase) }
        .applyIf(!divBase.background.isNullOrEmpty() || (isFocused && !focus?.background.isNullOrEmpty())) {
            background(divBase, isFocused)
        }
        .applyIfNotNull(divBase.id) { testTag(it) }
        .applyIf(divBase !is DivSlider && divBase.accessibility != null) { accessibility(div, visibility) }
        .applyIf(!divBase.tooltips.isNullOrEmpty()) { tooltipAnchors(divBase.tooltips) }
}

private fun DivBorder?.isConstantlyEmpty(): Boolean {
    this ?: return true
    return cornerRadius == null && cornersRadius == null && stroke == null && shadow == null
        && hasShadow == Expression.constant(false)
}
