package com.yandex.div.compose.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yandex.div.model.DivSizeUnit
import com.yandex.div.core.type.Color as DivColor

internal fun DivColor.toColor(): Color {
    return Color(toArgb())
}

internal fun Long.toDp(): Dp {
    return toFloat().dp
}

internal fun Double.toDp(): Dp {
    return toFloat().dp
}

@Composable
@ReadOnlyComposable
internal fun Float.toDp(unit: DivSizeUnit): Dp {
    return when (unit) {
        DivSizeUnit.DP -> dp
        DivSizeUnit.SP -> with(LocalDensity.current) { this@toDp.sp.toDp() }
        DivSizeUnit.PX -> with(LocalDensity.current) { this@toDp.toDp() }
    }
}

@Composable
@ReadOnlyComposable
internal fun Long.toDp(unit: DivSizeUnit): Dp {
    return toFloat().toDp(unit)
}

@Composable
@ReadOnlyComposable
internal fun Float.toPx(unit: DivSizeUnit): Float {
    return when (unit) {
        DivSizeUnit.DP -> dp.toPx()
        DivSizeUnit.SP -> with(LocalDensity.current) { this@toPx.sp.toPx() }
        DivSizeUnit.PX -> this
    }
}

@Composable
@ReadOnlyComposable
internal fun Long.toPx(unit: DivSizeUnit): Float {
    return toFloat().toPx(unit)
}

@Composable
@ReadOnlyComposable
internal fun Dp.toPx(): Float {
    return with(LocalDensity.current) {
        this@toPx.toPx()
    }
}

@Composable
@ReadOnlyComposable
internal fun Int.toTextUnit(unit: DivSizeUnit): TextUnit {
    return when (unit) {
        DivSizeUnit.SP -> sp
        DivSizeUnit.DP -> with(LocalDensity.current) { dp.toSp() }
        DivSizeUnit.PX -> with(LocalDensity.current) { this@toTextUnit.toSp() }
    }
}
