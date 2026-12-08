package com.yandex.div.parser.json.serialization

import com.yandex.div.model.entity.EntityTemplate
import com.yandex.div.parser.json.ParsingException
import com.yandex.div.parser.json.context.ParsingContext

internal interface TemplateDeserializer<D, T : EntityTemplate<*>> : Deserializer<D, T> {

    @Throws(ParsingException::class)
    override fun deserialize(context: ParsingContext, data: D): T {
        return deserialize(context, null, data)
    }

    @Throws(ParsingException::class)
    fun deserialize(context: ParsingContext, parent: T?, data: D): T
}
