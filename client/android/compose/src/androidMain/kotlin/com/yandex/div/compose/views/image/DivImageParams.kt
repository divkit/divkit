package com.yandex.div.compose.views.image

import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import coil3.transform.Transformation
import com.yandex.div.core.type.Url
import com.yandex.div.model.DivGifImage
import com.yandex.div.model.DivImage
import com.yandex.div.model.expression.Expression
import com.yandex.div.core.type.Color as DivColor

/**
 * Represents the similar properties of [DivImage] and [DivGifImage] in a common form
 * so both can use the same rendering code.
 */
@Stable
internal data class DivImageParams(
    val imageUrl: Uri?,
    val contentScale: ContentScale,
    val alignment: Alignment,
    val transformations: List<Transformation>,
    val colorFilter: ColorFilter?,
    val highPriorityPreview: Expression<Boolean>?,
    val placeholderColor: Expression<DivColor>,
    val preview: Expression<String>?,
    val previewUrl: Expression<Url>?,
)
