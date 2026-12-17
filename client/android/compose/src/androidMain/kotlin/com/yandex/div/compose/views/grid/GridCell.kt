package com.yandex.div.compose.views.grid

import androidx.compose.runtime.Composable
import com.yandex.div.compose.di.DivLocalComponent
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.model.DivBase
import com.yandex.div.model.expression.Expression

/**
 * A grid child placed in the grid; [component] is the scope the properties of [base] are read in.
 */
internal data class Cell(
    val base: DivBase,
    val component: DivLocalComponent,
    val columnIndex: Int,
    val rowIndex: Int,
    val columnSpan: Int,
    val rowSpan: Int,
)

@Composable
internal fun DivBase.toCell(
    component: DivLocalComponent,
    freeAtRow: IntArray,
    columnCount: Int,
): Cell {
    val columnSpan = columnSpan.observedSpan(component)
    val rowSpan = rowSpan.observedSpan(component)
    val startColumn = freeAtRow.indexOfMin()
    val effectiveSpan = columnSpan.coerceAtMost(columnCount - startColumn)
    val rowAtColumn = freeAtRow[startColumn]
    for (column in startColumn until startColumn + effectiveSpan) {
        freeAtRow[column] = rowAtColumn + rowSpan
    }
    return Cell(this, component, startColumn, rowAtColumn, effectiveSpan, rowSpan)
}

@Composable
internal fun Expression<Long>.observedSpan(component: DivLocalComponent = LocalComponent.current): Int {
    return observedValue(component = component).toInt().coerceAtLeast(1)
}

private fun IntArray.indexOfMin(): Int {
    var minIndex = 0
    for (i in 1 until size) if (this[i] < this[minIndex]) minIndex = i
    return minIndex
}
