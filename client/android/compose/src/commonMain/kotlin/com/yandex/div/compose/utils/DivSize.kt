package com.yandex.div.compose.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.model.DivFixedSize
import com.yandex.div.model.DivSize
import com.yandex.div.model.DivSizeUnitValue

internal val DivSize.isWrapContent: Boolean
    get() = this is DivSize.WrapContent

internal val DivSize.isMatchParent: Boolean
    get() = this is DivSize.MatchParent

@Composable
internal fun DivSize.observeIsConstrained(): Boolean = when (this) {
    is DivSize.WrapContent -> value.constrained?.observedValue() == true
    is DivSize.Fixed, is DivSize.MatchParent -> true
}

@Composable
internal fun DivFixedSize.observedValue(
    component: DivLocalComponent = LocalComponent.current,
): Dp {
    val value = value.observedValue(component = component)
    return value.toDp(unit.observedValue(component = component))
}

@Composable
internal fun DivFixedSize.observedPxValue(
    component: DivLocalComponent = LocalComponent.current,
): Float {
    val value = value.observedValue(component = component)
    return value.toPx(unit.observedValue(component = component))
}

@Composable
internal fun DivSizeUnitValue.observedValue(): Dp {
    return value.observedDpValue(unit)
}
