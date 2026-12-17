package com.yandex.div.compose.views.image

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.yandex.div.compose.utils.applyIfNotNull
import com.yandex.div.model.DivBase

@Composable
internal fun DivImageBaseView(
    modifier: Modifier,
    data: DivBase,
    params: DivImageParams,
) {
    val model = observedImageModel(data, params)
    Box(
        modifier = modifier
            .applyIfNotNull(model.placeholderColor) { background(it) }
            .imageContent(model)
    )
}
