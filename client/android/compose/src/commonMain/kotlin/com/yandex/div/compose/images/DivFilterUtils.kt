package com.yandex.div.compose.images

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.yandex.div.compose.expressions.observedIntValue
import com.yandex.div.compose.utils.isRtlLayout
import com.yandex.div.model.DivBlur
import com.yandex.div.model.DivFilter
import kotlin.math.sqrt

/**
 * Observes the filters to apply while the image is drawn. See [toImageFilters] for how several
 * filters are combined.
 */
@Composable
internal fun List<DivFilter>?.observedImageFilters(): ImageFilters {
    return toImageFilters(isRtl = isRtlLayout) { blur -> blur.radius.observedIntValue() }
}

/**
 * Combines the DivKit filters of an image into the filters applied while the image is drawn.
 * [blurRadius] returns the radius of a blur in dp.
 *
 * Several blurs are combined into one with the radius of the root of the sum of their squared
 * radii, and each `rtl_mirror` flips the image again when [isRtl].
 */
internal inline fun List<DivFilter>?.toImageFilters(
    isRtl: Boolean,
    blurRadius: (DivBlur) -> Int,
): ImageFilters {
    if (isNullOrEmpty()) {
        return ImageFilters.None
    }

    var squaredBlurRadius = 0f
    var mirror = false
    forEach { filter ->
        when (filter) {
            is DivFilter.Blur -> {
                val radius = blurRadius(filter.value).toFloat()
                squaredBlurRadius += radius * radius
            }

            is DivFilter.RtlMirror -> mirror = mirror != isRtl
        }
    }
    return ImageFilters(blurRadius = sqrt(squaredBlurRadius).dp, mirror = mirror)
}
