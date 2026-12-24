package com.yandex.div.compose.images

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import coil3.transform.Transformation
import com.yandex.div.compose.di.LocalComponent
import kotlin.math.roundToInt

/**
 * Observes the transformations that replace the filters the platform cannot apply while the image
 * is drawn: the blur below Android 12.
 */
@Composable
internal actual fun ImageFilters.observedFallbackTransformations(): List<Transformation> {
    if (blurRadius <= 0.dp || isBlurEffectSupported()) {
        return emptyList()
    }

    val factory = LocalComponent.current.transformationFactory
    val density = LocalDensity.current.density
    return listOf(factory.createBlur(blurRadius.value.roundToInt(), density))
}
