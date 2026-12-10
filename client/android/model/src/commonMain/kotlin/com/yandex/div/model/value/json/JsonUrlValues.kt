package com.yandex.div.model.value.json

import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.type.Url
import com.yandex.div.model.value.EvaluableValueConverter
import com.yandex.div.model.value.TypeHelper
import kotlin.jvm.JvmField
import com.yandex.div.evaluable.types.Url as EvaluableUrl

/**
 * Uses the empty URL as the fallback for expressions read from DivKit JSON.
 */
@InternalApi
@JvmField
public val TYPE_HELPER_URL_REFERENCE: TypeHelper<Url> = TypeHelper.from(Url.createUnchecked("")) { it is Url }

/**
 * Preserves the URL string used by DivKit JSON fields.
 */
@InternalApi
@JvmField
public val ANY_TO_URL_REFERENCE: EvaluableValueConverter<Any, Url> = EvaluableValueConverter { value ->
    when (value) {
        is String -> Url.createUnchecked(value)
        is Url -> value
        is EvaluableUrl -> Url.createUnchecked(value.value)
        else -> throw ClassCastException("Expected a URL")
    }
}
