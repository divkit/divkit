package com.yandex.div.model.value

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url

/**
 * Conversion rules used when evaluating expressions and resolving typed property variables.
 *
 * @property urlConverter Converts evaluated URLs for string fields and URL property getters.
 * @property urlTypeHelper Supplies the fallback for URL property getters.
 * @property colorTypeHelper Supplies the fallback for color property getters.
 * @property propertyUrlParser Parses a string passed to a URL property setter.
 */
@InternalApi
public class ExpressionValueConversion(
    public val urlConverter: Converter<Any, Url>,
    public val urlTypeHelper: TypeHelper<Url>,
    public val colorTypeHelper: TypeHelper<Color>,
    public val propertyUrlParser: (String) -> Url,
) {
    public companion object {
        public val DEFAULT: ExpressionValueConversion = ExpressionValueConversion(
            urlConverter = ANY_TO_URL,
            urlTypeHelper = TYPE_HELPER_URL,
            colorTypeHelper = TYPE_HELPER_COLOR,
            propertyUrlParser = Url::create,
        )
    }
}
