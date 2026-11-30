package com.yandex.div.compose.views.separator

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun DivSeparatorLayout(
    modifier: Modifier,
    model: DivSeparatorModel,
) {
    Box(modifier = modifier) {
        val lineSize = if (model.isHorizontal) {
            Modifier.fillMaxWidth().height(1.dp)
        } else {
            Modifier.width(1.dp).fillMaxHeight()
        }
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .then(lineSize)
                .background(model.color)
        )
    }
}
