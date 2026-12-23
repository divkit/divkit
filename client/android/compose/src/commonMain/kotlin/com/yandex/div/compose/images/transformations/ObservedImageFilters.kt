package com.yandex.div.compose.images.transformations

import androidx.compose.runtime.Composable
import com.yandex.div.compose.expressions.observedIntValue
import com.yandex.div.compose.images.ImageFilters
import com.yandex.div.compose.images.ImageRequestParams
import com.yandex.div.compose.images.toImageFilters
import com.yandex.div.compose.utils.isRtlLayout
import com.yandex.div.core.type.Url
import com.yandex.div.model.DivFilter

/**
 * Observes the filters to apply while the image is drawn. See [toImageFilters] for how several
 * filters are combined.
 */
@Composable
internal fun List<DivFilter>?.observedImageFilters(): ImageFilters {
    return toImageFilters(isRtl = isRtlLayout) { blur -> blur.radius.observedIntValue() }
}

@Composable
internal expect fun ImageFilters.observedImageRequestParams(url: Url): ImageRequestParams
