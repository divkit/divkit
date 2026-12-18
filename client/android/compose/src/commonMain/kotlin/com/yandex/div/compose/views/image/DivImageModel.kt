package com.yandex.div.compose.views.image

import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import com.yandex.div.compose.images.ImageFilters

@Stable
internal data class DivImageModel(
    val imagePainter: Painter?,
    val previewPainter: Painter?,
    val contentScale: ContentScale,
    val alignment: Alignment,
    val placeholderColor: Color?,
    val colorFilter: ColorFilter?,
    val filters: ImageFilters,
    val adjustViewBounds: Boolean,
    val wrapsWidth: Boolean,
    val wrapsHeight: Boolean,
)
