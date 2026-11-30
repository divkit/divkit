package com.yandex.div.compose.views.image

import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import coil3.transform.Transformation
import com.yandex.div.json.expressions.Expression
import com.yandex.div2.DivGifImage
import com.yandex.div2.DivImage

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
    val placeholderColor: Expression<Int>,
    val preview: Expression<String>?,
    val previewUrl: Expression<Uri>?,
)
