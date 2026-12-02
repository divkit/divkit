package com.yandex.div.compose.font

import androidx.annotation.FontRes
import androidx.compose.ui.text.font.FontFamily as ComposeFontFamily

/**
 * Platform-specific font source supplied by [DivFontSourceProvider]. Shared font
 * selection and caching treat it as an opaque descriptor. The platform font factory
 * constructs the [androidx.compose.ui.text.font.Font] and applies weight / variation
 * settings.
 */
public actual sealed class DivFontSource {

    /**
     * Font is provided as a [androidx.compose.ui.text.font.FontFamily] instance.
     */
    public actual data class FontFamily actual constructor(
        actual val fontFamily: ComposeFontFamily,
    ) : DivFontSource()

    /**
     * Font is stored as an Android font resource. Supports variation settings.
     */
    public data class Resource(@FontRes val resId: Int) : DivFontSource()

    /**
     * Font is stored as an app asset. Supports variation settings.
     */
    public data class Asset(val path: String) : DivFontSource()
}
