package com.yandex.div.compose.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.model.DivDimension

@Composable
internal fun DivDimension.observedDpValue(): Dp {
    return value.observedDpValue(unit)
}

@Composable
internal fun DivDimension.observedPxValue(component: DivLocalComponent = LocalComponent.current): Float {
    return value.observedPxValue(unit, component)
}
