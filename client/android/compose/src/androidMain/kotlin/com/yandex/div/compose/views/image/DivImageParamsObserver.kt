package com.yandex.div.compose.views.image

import androidx.compose.runtime.Composable
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.images.observedContentScale
import com.yandex.div.compose.images.transformations.observedTransformations
import com.yandex.div.compose.utils.createColorFilter
import com.yandex.div.compose.utils.observedAlignment
import com.yandex.div.compose.utils.toAndroidUri
import com.yandex.div.model.DivImage

@Composable
internal fun DivImage.observedParams(): DivImageParams {
    return DivImageParams(
        imageUrl = imageUrl?.observedValue()?.toAndroidUri(),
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
