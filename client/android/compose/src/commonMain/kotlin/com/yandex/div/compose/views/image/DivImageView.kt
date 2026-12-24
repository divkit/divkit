package com.yandex.div.compose.views.image

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.yandex.div.model.DivImage

@Composable
internal fun DivImageView(
    modifier: Modifier,
    data: DivImage,
) {
    DivImageBaseView(
        modifier = modifier,
        data = data,
        params = data.observedParams(),
    )
}
