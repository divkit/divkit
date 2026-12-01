package com.yandex.div.render.common.text

import android.icu.text.BreakIterator
import com.yandex.div.core.annotations.InternalApi
import java.util.Locale

@InternalApi
public actual fun TextTruncation(text: String): TextTruncation {
    return TextTruncation(text, Locale.getDefault())
}

/**
 * Creates truncation using the platform's locale-aware grapheme and line boundaries.
 */
@InternalApi
public fun TextTruncation(
    text: String,
    locale: Locale,
): TextTruncation = TextTruncation(text) { character ->
    val iterator = if (character) {
        BreakIterator.getCharacterInstance(locale)
    } else {
        BreakIterator.getLineInstance(locale)
    }
    iterator.setText(text)
    IcuTextBoundaryIterator(iterator)
}

private class IcuTextBoundaryIterator(
    private val iterator: BreakIterator,
) : TextBoundaryIterator {
    override fun isBoundary(offset: Int): Boolean = iterator.isBoundary(offset)

    override fun preceding(offset: Int): Int = iterator.preceding(offset)
}

internal actual fun isTrimmableWhitespace(codePoint: Int): Boolean =
    Character.isWhitespace(codePoint)

internal actual fun isCombiningMark(codePoint: Int): Boolean = when (Character.getType(codePoint)) {
    Character.NON_SPACING_MARK.toInt(),
    Character.COMBINING_SPACING_MARK.toInt(),
    Character.ENCLOSING_MARK.toInt() -> true
    else -> false
}
