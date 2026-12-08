package com.yandex.div.parser.json.serialization

import com.yandex.div.parser.json.ParsingException
import com.yandex.div.parser.json.context.ParsingContext

internal interface Deserializer<D, V> {
    @Throws(ParsingException::class)
    fun deserialize(context: ParsingContext, data: D): V
}
