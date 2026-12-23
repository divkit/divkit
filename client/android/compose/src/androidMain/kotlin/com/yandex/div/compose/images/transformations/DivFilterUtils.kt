package com.yandex.div.compose.images.transformations

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import coil3.transform.Transformation
import com.yandex.div.compose.di.LocalComponent
import com.yandex.div.compose.images.ImageFilters
import com.yandex.div.compose.images.ImageRequestParams
import com.yandex.div.compose.images.isBlurEffectSupported
import com.yandex.div.core.type.Url
import kotlin.math.roundToInt

@Composable
internal actual fun ImageFilters.observedImageRequestParams(url: Url): ImageRequestParams =
    ImageRequestParams(data = url, transformations = observedFallbackTransformations())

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
