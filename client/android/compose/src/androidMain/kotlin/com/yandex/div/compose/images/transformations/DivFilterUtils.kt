package com.yandex.div.compose.images.transformations

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import coil3.transform.Transformation
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.expressions.observedIntValue
import com.yandex.div.compose.images.ImageFilters
import com.yandex.div.compose.images.isBlurEffectSupported
import com.yandex.div.compose.images.toImageFilters
import com.yandex.div.compose.utils.isRtlLayout
import com.yandex.div.model.DivFilter
import kotlin.math.roundToInt

/**
 * Observes the filters to apply while the image is drawn. See [toImageFilters] for how several
 * filters are combined.
 */
@Composable
internal fun List<DivFilter>?.observedImageFilters(): ImageFilters {
    return toImageFilters(isRtl = isRtlLayout) { blur -> blur.radius.observedIntValue() }
}

/**
 * Observes the transformations that replace the filters the platform cannot apply while the image
 * is drawn: the blur below Android 12.
 */
@Composable
internal fun ImageFilters.observedFallbackTransformations(): List<Transformation> {
    if (blurRadius <= 0.dp || isBlurEffectSupported()) {
        return emptyList()
    }

    val factory = LocalComponent.current.transformationFactory
    val density = LocalDensity.current.density
    return listOf(factory.createBlur(blurRadius.value.roundToInt(), density))
}
