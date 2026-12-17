package com.yandex.div.compose.tooltips

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.yandex.div.compose.context.LocalDivViewContext
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.model.DivTooltip

@Composable
internal fun Modifier.tooltipAnchors(tooltips: List<DivTooltip>?): Modifier {
    if (tooltips.isNullOrEmpty()) {
        return this
    }

    val tooltipStateStorage = LocalDivViewContext.current.component.tooltipStateStorage
    val localComponent = LocalComponent.current
    val entries = remember(tooltips, localComponent) {
        TooltipAnchorEntries(tooltips, localComponent, tooltipStateStorage)
    }
    return onGloballyPositioned { coordinates ->
        entries.updateBounds(coordinates.boundsInWindow())
    }
}
