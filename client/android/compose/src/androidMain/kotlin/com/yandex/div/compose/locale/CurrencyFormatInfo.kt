package com.yandex.div.compose.locale

import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.Locale

internal actual fun CurrencyFormatInfo(languageTag: String?): CurrencyFormatInfo {
    val locale = if (languageTag == null) {
        Locale.getDefault()
    } else {
        Locale.forLanguageTag(languageTag)
    }
    val formatter = NumberFormat.getCurrencyInstance(locale) as DecimalFormat
    val symbols = formatter.decimalFormatSymbols
    return CurrencyFormatInfo(
        languageTag = locale.toLanguageTag(),
        decimalSeparator = symbols.decimalSeparator,
        groupingSeparator = symbols.groupingSeparator,
        groupingSize = if (formatter.isGroupingUsed) formatter.groupingSize else 0,
        maxFractionDigits = formatter.maximumFractionDigits,
    )
}
