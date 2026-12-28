package com.yandex.div.compose.locale

/**
 * Resolves currency input rules for [languageTag], using the platform default locale when null.
 */
internal expect fun CurrencyFormatInfo(languageTag: String?): CurrencyFormatInfo

/**
 * Currency input rules for the resolved [languageTag]. A zero [groupingSize] disables grouping.
 */
internal data class CurrencyFormatInfo(
    val languageTag: String,
    val decimalSeparator: Char,
    val groupingSeparator: Char,
    val groupingSize: Int,
    val maxFractionDigits: Int,
)
