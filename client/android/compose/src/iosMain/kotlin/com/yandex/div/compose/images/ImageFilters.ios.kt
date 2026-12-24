package com.yandex.div.compose.images

import androidx.compose.runtime.Composable
import coil3.transform.Transformation

// Skia applies both blur and mirroring at draw time, so Coil loads the original pixels.
@Composable
internal actual fun ImageFilters.observedFallbackTransformations(): List<Transformation> = emptyList()
