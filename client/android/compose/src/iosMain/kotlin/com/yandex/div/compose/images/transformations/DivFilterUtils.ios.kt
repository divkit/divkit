package com.yandex.div.compose.images.transformations

import androidx.compose.runtime.Composable
import com.yandex.div.compose.images.ImageFilters
import com.yandex.div.compose.images.ImageRequestParams
import com.yandex.div.core.type.Url

// Skia applies both blur and mirroring at draw time, so Coil loads the original pixels.
@Composable
internal actual fun ImageFilters.observedImageRequestParams(url: Url): ImageRequestParams =
    ImageRequestParams(data = url)
