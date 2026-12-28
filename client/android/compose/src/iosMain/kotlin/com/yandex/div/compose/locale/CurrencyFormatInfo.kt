package com.yandex.div.compose.locale

import platform.Foundation.NSLocale
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterCurrencyStyle
import platform.Foundation.canonicalLanguageIdentifierFromString
import platform.Foundation.currentLocale
import platform.Foundation.localeIdentifier

internal actual fun CurrencyFormatInfo(languageTag: String?): CurrencyFormatInfo {
    val locale = if (languageTag == null) {
        NSLocale.currentLocale
    } else {
        NSLocale(localeIdentifier = languageTag)
    }
    val formatter = NSNumberFormatter().apply {
        this.locale = locale
        numberStyle = NSNumberFormatterCurrencyStyle
    }
    return CurrencyFormatInfo(
        languageTag = NSLocale.canonicalLanguageIdentifierFromString(locale.localeIdentifier),
        decimalSeparator = formatter.decimalSeparator.firstOrNull() ?: '.',
        groupingSeparator = formatter.groupingSeparator.firstOrNull() ?: ',',
        groupingSize = if (formatter.usesGroupingSeparator) formatter.groupingSize.toInt() else 0,
        maxFractionDigits = formatter.maximumFractionDigits.toInt(),
    )
}
