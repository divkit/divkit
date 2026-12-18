package com.yandex.div.compose.views.image

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.yandex.div.compose.expressions.observedValue
import com.yandex.div.compose.images.ImageFilters
import com.yandex.div.compose.images.observedContentScale
import com.yandex.div.compose.utils.observedAlignment
import com.yandex.div.compose.utils.toAndroidUri
import com.yandex.div.model.DivGifImage

@Composable
internal fun DivGifImageView(
    modifier: Modifier,
    data: DivGifImage,
) {
    DivImageBaseView(
        modifier = modifier,
        data = data,
        params = data.observedParams(),
    )
}

@Composable
private fun DivGifImage.observedParams(): DivImageParams {
    return DivImageParams(
        imageUrl = gifUrl?.observedValue()?.toAndroidUri(),
        contentScale = scale.observedContentScale(),
        alignment = observedAlignment(contentAlignmentHorizontal, contentAlignmentVertical),
        filters = ImageFilters.None,
        colorFilter = null,
        highPriorityPreview = null,
        placeholderColor = placeholderColor,
        preview = preview,
        previewUrl = previewUrl,
    )
}
