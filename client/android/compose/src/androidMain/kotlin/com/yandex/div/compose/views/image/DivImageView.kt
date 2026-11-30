package com.yandex.div.compose.views.image

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.images.observedContentScale
import com.yandex.div.compose.images.transformations.observedTransformations
import com.yandex.div.compose.utils.createColorFilter
import com.yandex.div.compose.utils.observedAlignment
import com.yandex.div2.DivImage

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

@Composable
private fun DivImage.observedParams(): DivImageParams {
    return DivImageParams(
        imageUrl = imageUrl?.observedValue(),
        contentScale = scale.observedContentScale(),
        alignment = observedAlignment(contentAlignmentHorizontal, contentAlignmentVertical),
        transformations = filters.observedTransformations(),
        colorFilter = tintColor?.observedValue()?.let {
            createColorFilter(it, tintMode.observedValue())
        },
        highPriorityPreview = highPriorityPreviewShow,
        placeholderColor = placeholderColor,
        preview = preview,
        previewUrl = null,
    )
}
