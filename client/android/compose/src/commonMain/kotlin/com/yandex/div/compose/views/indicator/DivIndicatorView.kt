package com.yandex.div.compose.views.indicator

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import com.yandex.div.compose.context.LocalDivViewContext
import com.yandex.div.compose.pager.findNearestPager
import com.yandex.div.compose.utils.isRtlLayout
import com.yandex.div.model.DivIndicator

@Composable
internal fun DivIndicatorView(modifier: Modifier, data: DivIndicator) {
    val style = data.observeIndicatorStyle()
    val viewContext = LocalDivViewContext.current
    val activeRootDiv = viewContext.activeRootState?.div
    val pager = remember(activeRootDiv, data) { activeRootDiv?.let { findNearestPager(it, data) } }
    val pagerState = pager?.let { viewContext.component.pagerStateStorage.get(it) }
    val itemsCount = pagerState?.pageCount ?: 0
    val isRtlLayout = isRtlLayout
    Layout(
        content = {},
        modifier = modifier.drawBehind {
            if (isRtlLayout) {
                scale(scaleX = -1f, scaleY = 1f) { drawIndicators(style, pagerState) }
            } else {
                drawIndicators(style, pagerState)
            }
        },
    ) { _, constraints ->
        val (desiredWidth, desiredHeight) = style.desiredSize(itemsCount)
        layout(
            width = constraints.constrainWidth(desiredWidth),
            height = constraints.constrainHeight(desiredHeight),
        ) {}
    }
}

private fun IndicatorStyle.desiredSize(itemsCount: Int): Pair<Int, Int> {
    val height = maxOf(activeShape.layoutHeight, inactiveShape.layoutHeight, minimumShape.layoutHeight)
    val width = when {
        isStretch -> 0f
        itemsCount > 0 -> spaceBetweenCenters * itemsCount + activeShape.layoutWidth
        else -> activeShape.layoutWidth
    }
    return width.toInt() to height.toInt()
}
