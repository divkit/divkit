package com.yandex.div.test

/**
 * Returns the name of the font file, without an extension, that snapshot tests use for
 * the `font_family` and the numeric font weight on all platforms.
 */
public fun testFontName(fontFamilyName: String?, weight: Int): String = when (fontFamilyName) {
    "text", null -> "ys_text_${weightSuffix(weight)}"
    "condensed" -> "ys_text_cond_${weightSuffix(weight)}"
    "roboto_flex" -> "roboto_flex"
    else -> throw IllegalArgumentException("Invalid font_family: $fontFamilyName")
}

private fun weightSuffix(weight: Int): String = when {
    weight <= 300 -> "light"
    weight <= 400 -> "regular"
    weight <= 500 -> "medium"
    else -> "bold"
}
